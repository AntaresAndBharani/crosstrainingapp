# Phase 0 Research: Configurable Default Pre-Workout Warm-up Stage

- **Feature:** `034-workout-warmup-timer` (`SPEC-034`)
- **Date:** 2026-11-29

## Technical Decisions

### 1. Pure-Kotlin JSON Serialization in `WorkoutWarmupDefaults`
- **Decision:** Serialize `WorkoutWarmupDefaults` using hand-rolled JSON (`StringBuilder`) and deserialize via `ActiveWorkoutDraftCodec.parseJsonRoot(raw)` inside `runCatching { ... }.getOrDefault(FACTORY_DEFAULT)`.
- **Rationale:** Android JVM unit tests run with `unitTests.isReturnDefaultValues = true` where `org.json.JSONObject` returns stub defaults on JVM. Reusing `ActiveWorkoutDraftCodec.parseJsonRoot` guarantees 100% deterministic pure-JVM unit test execution for `WorkoutWarmupDefaults` and `DataModeManagerTest`.
- **Alternatives Considered:** `org.json.JSONObject` (fails on JVM unit tests without Robolectric), adding kotlinx-serialization dependency (unnecessary build churn for a single flat preference object).

### 2. Log-Session-Only Warm-up Scoping (`showWarmupOption = !isEditMode`)
- **Decision:** Gate the leading `Warm-up` anchor pill and default Warm-up pre-selection strictly via `showWarmupOption = !isEditMode && sessionBlocks.isNotEmpty()` passed from `SessionEditor.kt` into `InSessionTimerSheet.kt`.
- **Rationale:** `SessionEditorContent` serves both active `Log Session` (`isEditMode == false`) and `History -> Edit Session` (`isEditMode == true`). Gating via `showWarmupOption = !isEditMode` cleanly keeps `Edit Session` and standalone `TimerScreen` untouched without duplicating `InSessionTimerSheet`.
- **Alternatives Considered:** Global toggle inside `InSessionTimerSheet` unconditionally shown whenever `sessionBlocks.isNotEmpty()` (would inject pre-workout warm-ups while inspecting/editing historical sessions).

### 3. Dock & Draft-Discard Ownership via Queued Block Keys
- **Decision:** Extend `LiveSessionDockResolver.resolve(...)` and `LiveSessionDockResolver.shouldStopTimerOnDraftReset(...)` to evaluate both `activeConfig.sourceBlockKey` and `queuedStages.mapNotNull { it.config.sourceBlockKey }` against the active draft's `blockKeys`.
- **Rationale:** While Warm-up executes, `activeConfig.sourceBlockKey` is `"__workout_warmup__"` (not a logged exercise card key), whereas `queuedStages` holds all workout blocks `1..N`. Checking queued block keys preserves accurate `isTimerLinkedToWorkout` cross-tab docking and cleanly stops the Warm-up queue if the athlete discards their active draft, while still keeping `titleOnly` (block-less) drafts and standalone timers isolated.
- **Alternatives Considered:** Treating `"__workout_warmup__"` as always linked to any draft (violates SPEC-032 invariant that unrelated or block-less drafts never claim/stop timers from another context).

### 4. Burnished Ochre Warm-up Styling Without Phase Enum Churn
- **Decision:** Retain existing `TimerPhase` enum values (`IDLE`, `PREP`, `WORK`, `REST`, `TRANSITION`, `FINISHED`) and pass `isWarmupStage: Boolean = snapshot.activeConfig.isWarmupStage` into `resolveTimerPhaseColor`, `resolveTimerPhaseBadgeContainer`, `resolveTimerPhaseBadgeContent`, and `ContinuousTimerUiResolver.resolvePhaseBadgeLabel`.
- **Rationale:** Preserves backward compatibility with existing `TimerEngine`, notifications, and tests while giving active Warm-up stages full Burnished Ochre visual styling and `"WARM-UP"` / `"Warm-up"` non-color labels across all 4 `AppThemeMode`s.
- **Alternatives Considered:** Adding `TimerPhase.WARMUP` to the enum (unnecessary ripple across every `when (phase)` exhaustiveness site in `TimerEngine`, `TimerService`, `TimerNotificationFormatter`, and tests).
