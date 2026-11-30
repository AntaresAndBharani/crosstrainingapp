# Phase 0 Research: Persistent Remaining-Sets Live Timer Adjustment

- **Feature:** `035-remaining-sets-timer-adjustment` (`SPEC-035`)
- **Date:** 2026-11-30

## Technical Decisions

### 1. Carry-Forward Overrides Separate from `WorkoutTimerConfig` Baseline
- **Decision:** Rename `TimerSnapshot.nextRoundOverrideSeconds` and `nextRoundRestOverrideSeconds` to `remainingRoundsDurationOverrideSeconds` and `remainingRoundsRestOverrideSeconds`, while keeping `TimerEngine.config` / `TimerSnapshot.activeConfig` immutable during active execution (`totalRounds` updates aside).
- **Rationale:** Keeping `activeConfig` as the initial block baseline allows computing signed baseline deltas (`+30s from 03:00`), normalizing adjustments back to `null` when returning to baseline (`180s`), exposing independent 1-tap `Reset` actions for Work and Tabata Rest, and cleanly resetting overrides on `restartCurrentStage()` or stage transitions without losing the original block setup.
- **Alternatives Considered:** Mutating `config.intervalSeconds` / `config.workSeconds` / `config.restSeconds` directly mid-block (would lose the initial baseline, break `Reset` / signed delta UI, and silently alter `restartCurrentStage()`).

### 2. Clean Method & Property Renames Across 5 Internal Files
- **Decision:** Rename all internal live-adjustment symbols (`remainingRoundsDurationOverrideSeconds`, `remainingRoundsRestOverrideSeconds`, `adjustRemainingRoundsDuration`, `setRemainingRoundsDuration`, `adjustRemainingRoundsRestDuration`, `setRemainingRoundsRestDuration`, `resetRemainingRoundsDuration`, `resetRemainingRoundsRestDuration`, `clearRemainingRoundsOverrides`) across `WorkoutTimer.kt`, `TimerEngine.kt`, `ContinuousTimerUiResolver.kt`, `ContinuousTimerComponents.kt`, and `ContinuousTimerTest.kt`.
- **Rationale:** Codebase search (`Select-String`) verified zero external callers outside those 5 files (`InSessionTimerBar`, `SubBlockInlineTimer`, `InSessionTimerSheet`, `TimerScreen`, and `TimerNotificationFormatter` observe `TimerSnapshot` clock/round fields only). Clean renaming prevents stale "single-round" terminology from misleading future maintainers.
- **Alternatives Considered:** Keeping `nextRoundOverrideSeconds` names with changed semantics (creates cognitive mismatch between property names and carry-forward behavior).

### 3. Preserve Carry-Forward Overrides Across `setTotalRounds` & Mid-Block `previousRound`
- **Decision:** Retain overrides in `setTotalRounds` whenever `phase != TimerPhase.IDLE` (including shrinking down to `currentRound` or adding a round from the final round) and retain overrides across mid-block `previousRound()` (`WORK` and `TABATA REST`), while clearing on `FINISHED` rewind, `restartCurrentStage()`, `handleStageEnd`, and `promoteToConfig`.
- **Rationale:** Athletes frequently add an extra set on the final round or rewind an accidental skip; clearing the adjusted block pace in those cases would unexpectedly revert to Round 1's baseline. Clearing at `TRANSITION` / `promoteToConfig` guarantees zero leakage into queued Stage 2+.

### 4. Two-Tier `LiveStepperRow` Layout (`>= 8.dp` Spacing) & Consistent `MM:SS` Chip Formatting
- **Decision:** Refactor `LiveStepperRow` in `ContinuousTimerComponents.kt` into a two-tier `Column` (Tier 1: scope label + signed baseline delta + contextual `Reset` `TextButton`; Tier 2: full-width `-step` / duration chip / `+step` row with `Arrangement.spacedBy(8.dp)` and `defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)`) and update `ContinuousTimerUiResolver.formatDurationChip` to format all `seconds >= 120` via `formatClock(seconds)` (`03:15`, `03:30`).
- **Rationale:** Fixes the pre-existing `4.dp` button spacing violation (`MASTER.md` requires `>= 8.dp`), prevents label starvation on `360dp` screens at `fontScale = 1.3f`, and removes the jarring `03:00` → `195s` → `210s` → `04:00` chip format flip.
