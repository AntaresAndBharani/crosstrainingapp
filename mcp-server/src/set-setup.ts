import { z } from "zod";

/**
 * Shared byte-for-byte codec for bodybuilding / Heavy Duty `ExerciseSetSetup` (`[dr_setup=...]`)
 * and logged per-set metadata (`[set_meta=...]`), mirroring Android `SetSetupCodec.kt`.
 */

export const DR_SETUP_HEADER_LINE_REGEX = /^\[dr_setup=([^\r\n\]]*)\](?:\r?\n)?/i;
export const DR_SETUP_SEARCH_REGEX = /\[dr_setup=([^\]]*)\]/i;
export const SET_META_HEADER_LINE_REGEX = /^\[set_meta=([^\r\n\]]*)\](?:\r?\n)?/i;
export const SET_META_SEARCH_REGEX = /\[set_meta=([^\]]*)\]/gi;

export const SetPatternSchema = z.enum([
  "STRAIGHT",
  "TOP_AND_BACKOFF",
  "ASCENDING_PYRAMID",
  "DESCENDING_PYRAMID",
  "DOUBLE_PYRAMID",
  "REVERSE_PYRAMID",
  "LOAD_WAVE",
  "HEAVY_DUTY_HIT",
  "CUSTOM",
]);

export const SetRoleSchema = z.enum([
  "WARM_UP",
  "FEEDER",
  "TOP",
  "WORKING",
  "BACK_OFF",
  "AMRAP",
]);

export const LoadBasisSchema = z.enum([
  "AUTOREGULATED",
  "RELATIVE_TO_TOP",
  "PERCENT_OF_1RM",
  "FIXED_WEIGHT",
]);

export const EffortScaleSchema = z.enum(["RIR", "RPE"]);

export const makeRepTargetSchema = () =>
  z.object({
    k: z.enum(["F", "R", "A", "H"]).describe("F=Fixed, R=Range, A=AMRAP, H=IsometricHold"),
    n: z.number().int().min(0).max(500).optional(),
    mn: z.number().int().min(0).max(500).optional(),
    mx: z.number().int().min(0).max(500).optional(),
    sec: z.number().int().min(1).max(3600).optional(),
  });

export const makeLoadPrescriptionSchema = () =>
  z.object({
    k: z.string().min(1),
    f: z.number().finite().min(0.01).max(2.5).optional(),
    off: z.boolean().optional(),
    pct: z.number().finite().min(0.01).max(150).optional(),
    val: z.number().finite().min(0).optional(),
  });

export const makeStructuralModifierSchema = () =>
  z.object({
    k: z.string().min(1),
    tr: z.number().int().min(0).max(120).optional(),
    st: z
      .array(
        z.object({
          pct: z.number().finite().min(0.01).max(99.9).optional(),
          cue: z.string().max(120).optional(),
          n: z.number().int().min(1).max(200).optional(),
        })
      )
      .max(6)
      .optional(),
    bc: z.number().int().min(1).max(10).optional(),
    ir: z.number().int().min(1).max(300).optional(),
    rb: z.number().int().min(1).max(200).optional(),
    sd: z.number().int().min(0).max(50).optional(),
  });

export const makeExecutionTagSchema = () =>
  z.object({
    k: z.string().min(1),
    n: z.number().int().min(1).max(100).optional(),
    sec: z.number().int().min(1).max(600).optional(),
    z: z.string().optional(),
    sup: z.boolean().optional(),
  });

export const makePrescribedSetSchema = () =>
  z.object({
    id: z.string().min(1).max(64),
    r: z.string().min(1), // SetRole or unknown future token preserved losslessly
    rp: makeRepTargetSchema(),
    ld: makeLoadPrescriptionSchema().optional(),
    ef: z
      .object({
        rir: z.number().finite().min(0).max(6).optional(),
        bf: z.boolean().optional(),
      })
      .optional(),
    tmp: z.string().max(24).optional(),
    rs: z.number().int().min(0).max(1800).optional(),
    sm: makeStructuralModifierSchema().optional(),
    et: z.array(makeExecutionTagSchema()).max(2).optional(),
  });

export const makeExerciseSetSetupSchema = () =>
  z.object({
    v: z.number().int().min(1).default(1),
    p: z.string().min(1), // SetPattern or unknown future token preserved losslessly
    d: z
      .object({
        lb: z.enum(["AUTOREGULATED", "RELATIVE_TO_TOP", "PERCENT_OF_1RM", "FIXED_WEIGHT"]).default("AUTOREGULATED"),
        es: z.enum(["RIR", "RPE"]).default("RIR"),
        t: z.string().max(24).optional(),
      })
      .optional(),
    s: z.array(makePrescribedSetSchema()).min(1).max(30),
  });

export const makeLoggedSetMetadataSchema = () =>
  z.object({
    role: z.string().min(1).default("WORK"),
    rir: z.number().finite().min(0).max(6).optional(),
    bf: z.boolean().optional(),
    sub: z.string().min(1).max(24).optional(),
    idx: z.number().int().min(1).max(20).optional(),
    tmp: z.string().max(24).optional(),
    tags: z.array(z.string().min(1).max(64)).max(4).optional(),
  });

export const RepTargetSchema = makeRepTargetSchema();
export const LoadPrescriptionSchema = makeLoadPrescriptionSchema();
export const StructuralModifierSchema = makeStructuralModifierSchema();
export const ExecutionTagSchema = makeExecutionTagSchema();
export const PrescribedSetSchema = makePrescribedSetSchema();
export const ExerciseSetSetupSchema = makeExerciseSetSetupSchema();
export type ExerciseSetSetupDto = z.infer<typeof ExerciseSetSetupSchema>;
export const LoggedSetMetadataSchema = makeLoggedSetMetadataSchema();
export type LoggedSetMetadataDto = z.infer<typeof LoggedSetMetadataSchema>;

function toBase64Url(str: string): string {
  return Buffer.from(str, "utf8")
    .toString("base64")
    .replace(/\+/g, "-")
    .replace(/\//g, "_")
    .replace(/=+$/g, "");
}

function fromBase64Url(raw: string): string {
  const norm = raw.replace(/\s+/g, "").replace(/-/g, "+").replace(/_/g, "/");
  const pad = norm.length % 4 === 0 ? "" : "=".repeat(4 - (norm.length % 4));
  return Buffer.from(norm + pad, "base64").toString("utf8");
}

export function isAdvancedSetSetup(setup?: ExerciseSetSetupDto | null): boolean {
  if (!setup || !Array.isArray(setup.s) || setup.s.length === 0) return false;
  if (setup.p.trim().toUpperCase() !== "STRAIGHT") return true;
  if (setup.d?.lb && setup.d.lb !== "AUTOREGULATED") return true;
  if (setup.d?.t) return true;
  return setup.s.some((s) => {
    const role = s.r.trim().toUpperCase();
    return (
      (role !== "WORKING" && role !== "WORK") ||
      s.rp.k !== "F" ||
      (s.ld != null && s.ld.k.toUpperCase() !== "AUTO" && s.ld.k.toUpperCase() !== "AUTOREGULATED") ||
      s.ef != null ||
      s.tmp != null ||
      s.rs != null ||
      s.sm != null ||
      (Array.isArray(s.et) && s.et.length > 0)
    );
  });
}

export function encodeRoutineSetSetupHeader(
  setup?: ExerciseSetSetupDto | null
): string {
  if (!setup || !isAdvancedSetSetup(setup)) return "";
  return `[dr_setup=${toBase64Url(JSON.stringify(setup))}]`;
}

export function decodeRoutineSetSetupHeader(
  notes?: string | null
): ExerciseSetSetupDto | null {
  if (!notes) return null;
  const match = DR_SETUP_SEARCH_REGEX.exec(notes);
  if (!match || !match[1]) return null;
  try {
    const parsed = JSON.parse(fromBase64Url(match[1]));
    const result = ExerciseSetSetupSchema.safeParse(parsed);
    return result.success ? result.data : null;
  } catch {
    return null;
  }
}

export function encodeSetMetaHeader(meta?: LoggedSetMetadataDto | null): string {
  if (!meta) return "";
  const role = (meta.role ?? "WORK").trim().toUpperCase();
  const hasContent =
    (role !== "WORK" && role !== "WORKING") ||
    meta.rir != null ||
    meta.bf === true ||
    (meta.sub != null && meta.sub.trim().length > 0) ||
    (meta.tmp != null && meta.tmp.trim().length > 0) ||
    (Array.isArray(meta.tags) && meta.tags.length > 0);
  if (!hasContent) return "";
  const compact: Record<string, unknown> = { role: meta.role };
  if (meta.rir != null && Number.isFinite(meta.rir)) compact.rir = meta.rir;
  if (meta.bf) compact.bf = true;
  if (meta.sub) compact.sub = meta.sub.trim().toUpperCase();
  if (meta.idx != null && meta.idx > 0) compact.idx = meta.idx;
  if (meta.tmp) compact.tmp = meta.tmp.trim();
  if (Array.isArray(meta.tags) && meta.tags.length > 0) compact.tags = meta.tags;
  return `[set_meta=${toBase64Url(JSON.stringify(compact))}]`;
}

export function decodeSetMeta(notes?: string | null): LoggedSetMetadataDto | null {
  if (!notes) return null;
  const match = /\[set_meta=([^\]]*)\]/i.exec(notes);
  if (!match || !match[1]) return null;
  try {
    const parsed = JSON.parse(fromBase64Url(match[1]));
    const result = LoggedSetMetadataSchema.safeParse(parsed);
    return result.success ? result.data : null;
  } catch {
    return null;
  }
}

export function stripSetMeta(notes?: string | null): string {
  if (!notes) return "";
  return notes.replace(SET_META_SEARCH_REGEX, "").trim();
}

export function encodeSetNotesWithMeta(
  cleanNote: string,
  meta?: LoggedSetMetadataDto | null
): string {
  const clean = stripSetMeta(cleanNote);
  const header = encodeSetMetaHeader(meta);
  return [header, clean].filter((s) => s.length > 0).join("\n");
}

export function isSubBoutMeta(meta?: LoggedSetMetadataDto | null): boolean {
  return Boolean(meta?.sub && meta.sub.trim().length > 0);
}

export function isWarmupOrFeederMeta(meta?: LoggedSetMetadataDto | null): boolean {
  const r = meta?.role?.trim().toUpperCase();
  return r === "WU" || r === "WARM_UP" || r === "FD" || r === "FEEDER";
}
