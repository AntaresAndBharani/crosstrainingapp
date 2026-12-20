import crypto from "node:crypto";
import { fileURLToPath } from "node:url";
import cors from "cors";
import express, { type Express, type NextFunction, type Request, type Response } from "express";
import rateLimit from "express-rate-limit";
import { initializeApp, getApps } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore } from "firebase-admin/firestore";
import { SSEServerTransport } from "@modelcontextprotocol/sdk/server/sse.js";
import { StdioServerTransport } from "@modelcontextprotocol/sdk/server/stdio.js";
import { StreamableHTTPServerTransport } from "@modelcontextprotocol/sdk/server/streamableHttp.js";
import { createCrossTrainingMcpServer } from "./mcp.js";
import { OAuthServer, type OAuthConfig } from "./oauth.js";
import {
  type HorizonWeights,
  isValidIsoDate,
  parseHorizonWeightsString,
  type WeightSubcycleType,
  WeightSubcycleTypeValues,
} from "./schemas.js";
import { buildSheetsExport } from "./sheets-export.js";
import {
  type AppEnv,
  FirestoreBackingStore,
  type RawDocumentBackingStore,
  type UserContext,
  WorkoutDomainService,
} from "./store.js";

export interface SheetsExportConfig {
  /** Dedicated static Bearer token (>= 32 chars) scoped solely to `GET /export/sheets`. */
  token?: string;
  /** Target Firebase user UID exported when `GET /export/sheets` is invoked. */
  defaultUid?: string;
  /** Default Firestore environment (`production` or `snapshot`). */
  defaultEnv?: AppEnv;
  /** Optional default weight subcycle corridor (`FAT_LOSS`, `RECOMPOSITION`, `MUSCLE_GAIN`). */
  defaultSubcycleType?: WeightSubcycleType;
  /** Per-minute request limit on `/export/sheets` (defaults to 60). */
  rateLimitMaxPerMinute?: number;
}

export interface CreateAppOptions {
  backingStore: RawDocumentBackingStore;
  oauthConfig: OAuthConfig;
  /** Optional configuration for the read-only Google Sheets export endpoint (`GET /export/sheets`). */
  sheetsExportConfig?: SheetsExportConfig;
  /** Per-authenticated-user MCP request ceiling per minute (defaults to 180). */
  rateLimitMaxPerMinute?: number;
  /** Per-IP unauthenticated/proxy request ceiling per minute (defaults to max(rateLimitMaxPerMinute * 3, 300)). */
  ipRateLimitMaxPerMinute?: number;
}

function isValidSheetsBearerToken(
  authHeader: string | undefined,
  expectedToken: string
): boolean {
  const match = /^Bearer\s+(.+)$/i.exec((authHeader ?? "").trim());
  if (!match) return false;
  const provided = match[1].trim();
  const a = Buffer.from(provided, "utf8");
  const b = Buffer.from(expectedToken, "utf8");
  return a.length === b.length && crypto.timingSafeEqual(a, b);
}

/**
 * Normalizes `Accept` headers on stateless JSON-mode `POST /mcp` requests so MCP clients
 * that send `Accept: application/json` or wildcard Accept headers (omitting `text/event-stream`)
 * are not rejected with HTTP 406 by `@modelcontextprotocol/sdk`'s StreamableHTTPServerTransport.
 */
function normalizeMcpAcceptHeader(req: Request, _res: Response, next: NextFunction): void {
  const accept = req.headers.accept ?? "";
  const hasJson = accept.includes("application/json");
  const hasSse = accept.includes("text/event-stream");
  if (!hasJson || !hasSse) {
    req.headers.accept = "application/json, text/event-stream";
  }
  next();
}

export function createMcpExpressApp(options: CreateAppOptions): Express {
  const app = express();
  app.set("trust proxy", 1);

  app.use(
    cors({
      origin: "*",
      methods: ["GET", "HEAD", "POST", "DELETE", "OPTIONS"],
      allowedHeaders: [
        "Content-Type",
        "Authorization",
        "Accept",
        "Mcp-Session-Id",
        "Mcp-Protocol-Version",
        "Last-Event-ID",
        "X-App-Env",
      ],
      exposedHeaders: [
        "Mcp-Session-Id",
        "Mcp-Protocol-Version",
        "WWW-Authenticate",
        "Retry-After",
      ],
    })
  );

  const userMaxPerMin = options.rateLimitMaxPerMinute ?? 180;
  const ipMaxPerMin =
    options.ipRateLimitMaxPerMinute ?? Math.max(userMaxPerMin * 3, 300);

  // Layer 4a Anti-Bill Protection: High-ceiling IP guard for unauthenticated endpoints & DDoS safety,
  // sized so shared cloud AI egress proxies (e.g. Google 66.249.83.*) are not prematurely throttled.
  const ipLimiter = rateLimit({
    windowMs: 60 * 1000,
    max: ipMaxPerMin,
    standardHeaders: true,
    legacyHeaders: false,
    skip: (req) => req.path === "/health" || req.path === "/healthz",
    handler: (_req, res) => {
      res.setHeader("Retry-After", "60");
      res.status(429).json({
        error: "too_many_requests",
        error_description: `IP rate limit exceeded (max ${ipMaxPerMin} requests/minute).`,
      });
    },
  });
  app.use(ipLimiter);

  // Layer 4b Per-User Quota: Authenticated MCP traffic is isolated per `env:uid` rather than IP.
  const userLimiter = rateLimit({
    windowMs: 60 * 1000,
    max: userMaxPerMin,
    standardHeaders: true,
    legacyHeaders: false,
    keyGenerator: (req, res) => {
      const user = res.locals?.user as UserContext | undefined;
      if (user?.uid) {
        return `user:${user.env}:${user.uid}`;
      }
      return `ip:${req.ip ?? "unknown"}`;
    },
    handler: (_req, res) => {
      res.setHeader("Retry-After", "60");
      res.status(429).json({
        error: "too_many_requests",
        error_description: `User rate limit exceeded (max ${userMaxPerMin} requests/minute).`,
      });
    },
  });

  const domain = new WorkoutDomainService(options.backingStore);
  const oauth = new OAuthServer(options.oauthConfig);

  // Health check endpoints (unauthenticated for Cloud Run startup/liveness probes)
  app.get(["/health", "/healthz"], (_req, res) => {
    res.json({
      status: "ok",
      service: "crosstraining-mcp-server",
      version: "1.1.0",
    });
  });

  // Mount OAuth 2.1 + RFC 7591 DCR endpoints
  app.use(oauth.createRouter());

  // ==========================================================================
  // Streamable HTTP Transport (/mcp) — Used by Gemini, Claude, and ChatGPT
  // ==========================================================================

  app.post(
    "/mcp",
    oauth.requireAuth,
    userLimiter,
    normalizeMcpAcceptHeader,
    express.json({ limit: "1mb" }),
    async (req: Request, res: Response) => {
      const user = res.locals.user as UserContext;
      const protocolVersion = req.headers["mcp-protocol-version"];
      if (typeof protocolVersion === "string" && protocolVersion.length <= 32) {
        res.setHeader("Mcp-Protocol-Version", protocolVersion);
      }
      try {
        const server = createCrossTrainingMcpServer(domain, () => user);
        const transport = new StreamableHTTPServerTransport({
          sessionIdGenerator: undefined, // Stateless per-request JSON-RPC mode for Cloud Run scale-to-zero
          enableJsonResponse: true,
        });
        res.on("close", () => {
          void transport.close();
          void server.close();
        });
        await server.connect(transport);
        await transport.handleRequest(req, res, req.body);
      } catch (err) {
        if (!res.headersSent) {
          res.status(500).json({
            jsonrpc: "2.0",
            error: {
              code: -32603,
              message: err instanceof Error ? err.message : "Internal MCP error",
            },
            id: null,
          });
        }
      }
    }
  );

  app.head("/mcp", oauth.requireAuth, userLimiter, (_req: Request, res: Response) => {
    res.setHeader("Allow", "POST, DELETE");
    res.status(200).end();
  });

  app.get("/mcp", oauth.requireAuth, userLimiter, (_req: Request, res: Response) => {
    res.setHeader("Allow", "POST, DELETE");
    res.status(405).json({
      jsonrpc: "2.0",
      error: {
        code: -32000,
        message: "Method not allowed in stateless Streamable HTTP mode; use POST /mcp or GET /sse",
      },
      id: null,
    });
  });

  app.delete("/mcp", oauth.requireAuth, userLimiter, (_req: Request, res: Response) => {
    res.status(204).end();
  });

  // ==========================================================================
  // Legacy SSE Transport (/sse + /messages) — For SSE-based MCP Clients
  // ==========================================================================

  const sseTransports = new Map<
    string,
    { transport: SSEServerTransport; user: UserContext }
  >();

  app.get("/sse", oauth.requireAuth, userLimiter, async (_req: Request, res: Response) => {
    const user = res.locals.user as UserContext;
    const transport = new SSEServerTransport("/messages", res);
    const server = createCrossTrainingMcpServer(domain, () => user);

    sseTransports.set(transport.sessionId, { transport, user });
    res.on("close", () => {
      sseTransports.delete(transport.sessionId);
      void server.close();
    });

    await server.connect(transport);
  });

  app.post(
    "/messages",
    oauth.requireAuth,
    userLimiter,
    express.json({ limit: "1mb" }),
    async (req: Request, res: Response) => {
      const sessionId = String(req.query.sessionId || "");
      const entry = sseTransports.get(sessionId);
      if (!entry) {
        res.status(404).json({ error: "Unknown SSE sessionId" });
        return;
      }
      // Bind the SSE session to the user who opened it.
      const caller = res.locals.user as UserContext;
      if (caller.uid !== entry.user.uid || caller.env !== entry.user.env) {
        res.status(403).json({ error: "SSE session belongs to a different user" });
        return;
      }
      await entry.transport.handlePostMessage(req, res, req.body);
    }
  );

  // ==========================================================================
  // Read-Only Google Sheets Export Bridge (GET /export/sheets)
  // ==========================================================================

  const sheetsMaxPerMin = options.sheetsExportConfig?.rateLimitMaxPerMinute ?? 60;
  const sheetsExportLimiter = rateLimit({
    windowMs: 60 * 1000,
    max: sheetsMaxPerMin,
    standardHeaders: true,
    legacyHeaders: false,
    handler: (_req, res) => {
      res.setHeader("Retry-After", "60");
      res.status(429).json({
        error: "too_many_requests",
        error_description: `Sheets export rate limit exceeded (max ${sheetsMaxPerMin} requests/minute).`,
      });
    },
  });

  app.get("/export/sheets", sheetsExportLimiter, async (req: Request, res: Response) => {
    res.setHeader("Cache-Control", "no-store");

    const cfg = options.sheetsExportConfig;
    const expectedToken = cfg?.token?.trim() ?? "";
    const defaultUid = cfg?.defaultUid?.trim() ?? "";
    if (expectedToken.length < 32 || !defaultUid) {
      res.status(503).json({
        error: "sheets_export_not_configured",
        error_description: "Sheets export endpoint is not configured on this server.",
      });
      return;
    }

    if (!isValidSheetsBearerToken(req.headers.authorization, expectedToken)) {
      res.status(401).json({
        error: "unauthorized",
        error_description: "Invalid or missing Sheets export Bearer token.",
      });
      return;
    }

    let targetEnv: AppEnv = cfg?.defaultEnv === "snapshot" ? "snapshot" : "production";
    if (req.query.env !== undefined) {
      if (req.query.env !== "production" && req.query.env !== "snapshot") {
        res.status(400).json({
          error: "invalid_request",
          error_description: "Invalid 'env' query parameter (expected 'production' or 'snapshot').",
        });
        return;
      }
      targetEnv = req.query.env;
    }

    let subcycleType: WeightSubcycleType | undefined = cfg?.defaultSubcycleType;
    if (req.query.subcycleType !== undefined) {
      const rawSubcycle = req.query.subcycleType;
      if (
        typeof rawSubcycle !== "string" ||
        !(WeightSubcycleTypeValues as readonly string[]).includes(rawSubcycle)
      ) {
        res.status(400).json({
          error: "invalid_request",
          error_description: `Invalid 'subcycleType' query parameter (expected one of ${WeightSubcycleTypeValues.join(", ")}).`,
        });
        return;
      }
      subcycleType = rawSubcycle as WeightSubcycleType;
    }

    const parseOptionalDateQuery = (paramName: "cycleStartDate" | "cycleFinishDate" | "asOfDate"): string | undefined | null => {
      const raw = req.query[paramName];
      if (raw === undefined) return undefined;
      if (typeof raw !== "string" || !isValidIsoDate(raw)) {
        res.status(400).json({
          error: "invalid_request",
          error_description: `Invalid '${paramName}' query parameter (expected YYYY-MM-DD).`,
        });
        return null;
      }
      return raw;
    };

    const cycleStartDate = parseOptionalDateQuery("cycleStartDate");
    if (cycleStartDate === null) return;
    const cycleFinishDate = parseOptionalDateQuery("cycleFinishDate");
    if (cycleFinishDate === null) return;
    const asOfDate = parseOptionalDateQuery("asOfDate");
    if (asOfDate === null) return;

    let horizonWeights: HorizonWeights | undefined = undefined;
    if (req.query.weights !== undefined) {
      const rawWeights = req.query.weights;
      const parsed = typeof rawWeights === "string" ? parseHorizonWeightsString(rawWeights) : null;
      if (!parsed) {
        res.status(400).json({
          error: "invalid_request",
          error_description:
            "Invalid 'weights' query parameter (expected 'w7:w14:w21:w28' integers in 0..10 with sum > 0).",
        });
        return;
      }
      horizonWeights = parsed;
    }

    try {
      const payload = await buildSheetsExport(
        options.backingStore,
        { uid: defaultUid, env: targetEnv },
        { subcycleType, cycleStartDate, cycleFinishDate, asOfDate, horizonWeights }
      );
      res.status(200).json(payload);
    } catch (err) {
      console.error("Failed to build sheets export:", err);
      res.status(500).json({
        error: "export_failed",
        error_description: "Failed to build sheets export.",
      });
    }
  });

  return app;
}

/** Parses a positive integer env var, falling back when unset or malformed (avoids a `NaN` rate limit). */
function parsePositiveIntEnv(raw: string | undefined, fallback: number): number {
  const parsed = Number(raw);
  return Number.isInteger(parsed) && parsed > 0 ? parsed : fallback;
}

async function main() {
  const projectId = process.env.FIREBASE_PROJECT_ID || "virgymia-c2cc7";
  if (getApps().length === 0) {
    initializeApp({ projectId });
  }
  const db = getFirestore();
  // Defense-in-depth: optional record fields left `undefined` must never make a whole-list set() throw.
  db.settings({ ignoreUndefinedProperties: true });
  const backingStore = new FirestoreBackingStore(db);

  // Support local --stdio mode for Antigravity / Claude Code direct workspace mounting
  if (process.argv.includes("--stdio")) {
    const uid = process.env.MCP_DEFAULT_UID || "";
    const env = process.env.MCP_DEFAULT_ENV === "snapshot" ? "snapshot" : "production";
    if (!uid) {
      console.error("Error: MCP_DEFAULT_UID environment variable is required in --stdio mode.");
      process.exit(1);
    }
    const domain = new WorkoutDomainService(backingStore);
    const server = createCrossTrainingMcpServer(domain, () => ({ uid, env }));
    const transport = new StdioServerTransport();
    await server.connect(transport);
    return;
  }

  // The signing secret MUST come from the environment (Secret Manager on Cloud Run). Never derive it
  // from public values such as the project ID — anyone could then forge Bearer tokens for any uid.
  const jwtSecret = process.env.MCP_JWT_SECRET || "";
  if (jwtSecret.length < 32) {
    console.error(
      "Error: MCP_JWT_SECRET must be set to a random value of at least 32 characters " +
        "(e.g. `openssl rand -base64 48`)."
    );
    process.exit(1);
  }

  const rawSheetsSubcycle = process.env.SHEETS_EXPORT_SUBCYCLE_TYPE?.trim();
  const sheetsDefaultSubcycle =
    rawSheetsSubcycle &&
    (WeightSubcycleTypeValues as readonly string[]).includes(rawSheetsSubcycle)
      ? (rawSheetsSubcycle as WeightSubcycleType)
      : undefined;
  if (rawSheetsSubcycle && !sheetsDefaultSubcycle) {
    console.warn(
      `Ignoring invalid SHEETS_EXPORT_SUBCYCLE_TYPE='${rawSheetsSubcycle}' (expected one of ${WeightSubcycleTypeValues.join(", ")}); inferring corridor from active cycle name.`
    );
  }

  const app = createMcpExpressApp({
    backingStore,
    rateLimitMaxPerMinute: parsePositiveIntEnv(process.env.MCP_RATE_LIMIT_PER_MIN, 180),
    oauthConfig: {
      issuerUrl: process.env.MCP_ISSUER_URL,
      jwtSecret,
      firebaseApiKey: process.env.FIREBASE_WEB_API_KEY,
      firebaseProjectId: projectId,
      devBearerToken: process.env.MCP_DEV_BEARER_TOKEN,
      devDefaultUid: process.env.MCP_DEFAULT_UID,
      verifyFirebaseIdToken: async (idToken: string) => {
        const decoded = await getAuth().verifyIdToken(idToken);
        return { uid: decoded.uid, email: decoded.email };
      },
    },
    sheetsExportConfig: {
      token: process.env.SHEETS_EXPORT_TOKEN?.trim(),
      defaultUid: process.env.SHEETS_EXPORT_UID?.trim(),
      defaultEnv:
        process.env.SHEETS_EXPORT_ENV?.trim() === "snapshot" ? "snapshot" : "production",
      defaultSubcycleType: sheetsDefaultSubcycle,
      rateLimitMaxPerMinute: parsePositiveIntEnv(
        process.env.SHEETS_EXPORT_RATE_LIMIT_PER_MIN,
        60
      ),
    },
  });

  const port = Number(process.env.PORT || "8080");
  app.listen(port, "0.0.0.0", () => {
    console.log(`CrossTraining Remote MCP Server listening on port ${port}`);
  });
}

const isDirectRun =
  process.argv[1] !== undefined &&
  fileURLToPath(import.meta.url) === process.argv[1];

if (isDirectRun) {
  main().catch((err) => {
    console.error("Fatal MCP server startup error:", err);
    process.exit(1);
  });
}
