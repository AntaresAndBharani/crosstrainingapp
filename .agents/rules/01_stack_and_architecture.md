# Architecture & Tech Stack Guidelines

## 1. Clean Architecture & Layering
- **System & Infrastructure Map:** See [`docs/architecture.md`](../../docs/architecture.md) for the canonical runtime, cloud/MCP, and CI/CD diagrams, system inventory, and feature-to-system call matrix.
- **UI Layer (`com.fractanomics.crosstraining.ui`):**
  - Jetpack Compose screens and reusable components.
  - ViewModels orchestrate UI state and handle user events. No direct database or network access in UI.
- **Data Layer (`com.fractanomics.crosstraining.data`):**
  - **Local:** Room database, DAOs, Entities.
  - **Remote:** Firebase Firestore, Authentication, Google Credential Manager.
  - **Repository Pattern:** Expose domain models via `Flow` or `suspend` functions.
- **Utility Layer (`com.fractanomics.crosstraining.util`):**
  - Pure helper functions, extensions, formatters, and math/time calculations.

## 2. Kotlin & Coroutines Standards
- Target: Kotlin JVM 17.
- Use structured concurrency (`viewModelScope`, `coroutineScope`).
- Avoid `GlobalScope` or blocking `runBlocking` in production code.
- Prefer immutable data structures (`List`, `val`, `data class`).

## 3. Core Project Principles
_Carried over from the retired Spec-Kit constitution (`.specify/memory/constitution.md`)._

- **Display-Unit Arithmetic Consistency:** Domain calculations (weight trends, rolling averages, pace velocities, required-pace targets, forecasts) must be pure, deterministic functions with explicit date injection (`referenceDate` / `today`). Displayed metrics, deltas, and projections round with `BigDecimal` `HALF_UP` in the active display unit (`kg` / `lbs`) so displayed numbers reconcile without hidden floating-point drift.
- **Offline-First, Idempotent Sync:** Local Room is the source of truth. Cloud sync (`Sync Now`, upload, download), remote MCP mutations, and repository persistence must be idempotent by natural entity identity (`CycleGoal`, `Exercise`, `Routine`, `Session`, `RepMax`, `WeightEntry`, `DailyLog`): repeated syncs never duplicate records, remote deletions propagate via tombstones without resurrection, and pre-existing duplicates are deduplicated locally and in Cloud Firestore.
- **Schema Discipline:** Room schema changes require explicit migrations; features derivable from existing entities must avoid unnecessary schema changes.
- **Environment Isolation:** `gradle.properties` must never contain machine-specific paths (such as `org.gradle.java.home`).
- **MCP Server Compatibility (`mcp-server/`):** Every tool declares accurate MCP `ToolAnnotations` (`readOnlyHint`, `destructiveHint`, `idempotentHint`, `openWorldHint`); input JSON Schemas stay flat and free of `$ref` and `exclusiveMinimum` for Gemini/Claude/ChatGPT clients; multi-item user requests are supported via single-call batch mutations; whole-document Firestore collection writes are serialized/transactional to prevent lost updates; and the user's active cycle is resolved dynamically rather than hardcoded.
