# Contracts: Persistent Remaining-Sets Live Timer Adjustment

## 1. `TimerEngine` Public Live-Adjustment Contract (`app/.../ui/timer/TimerEngine.kt`)

- `adjustRemainingRoundsDuration(deltaSeconds: Int)`:
  - No-op unless `phase in {PREP, WORK, REST} && currentRound < totalRounds`.
  - Baseline = `snapshot.remainingRoundsDurationOverrideSeconds ?: config.baseWorkDurationSeconds().coerceAtLeast(5)`.
  - Delegates to `setRemainingRoundsDuration(baseline + deltaSeconds)`.
- `setRemainingRoundsDuration(newSeconds: Int)`:
  - Clamps `newSeconds` to `5..86400`.
  - Sets `remainingRoundsDurationOverrideSeconds = if (clamped == config.baseWorkDurationSeconds()) null else clamped`.
  - Preserves `remainingRoundsRestOverrideSeconds` and recalculates `totalSecondsRemaining`.
- `adjustRemainingRoundsRestDuration(deltaSeconds: Int)`:
  - No-op unless `phase in {PREP, WORK, REST} && currentRound < totalRounds && config.mode == TimerMode.TABATA`.
  - Baseline = `snapshot.remainingRoundsRestOverrideSeconds ?: config.baseRestDurationSeconds()`.
  - Delegates to `setRemainingRoundsRestDuration(baseline + deltaSeconds)`.
- `setRemainingRoundsRestDuration(newSeconds: Int)`:
  - Clamps `newSeconds` to `0..3600`.
  - Sets `remainingRoundsRestOverrideSeconds = if (clamped == config.baseRestDurationSeconds()) null else clamped`.
  - Preserves `remainingRoundsDurationOverrideSeconds` and recalculates `totalSecondsRemaining`.
- `resetRemainingRoundsDuration()` / `resetRemainingRoundsRestDuration()` / `clearRemainingRoundsOverrides()`:
  - Clears Work override only, Rest override only, or both (`null`) during `{PREP, WORK, REST}` and recalculates `totalSecondsRemaining`.

## 2. Engine Carry-Forward & Remaining-Time Invariants

- **`advanceToNextWorkRound`:** Reads `remainingRoundsDurationOverrideSeconds` (`>= 1`) and `remainingRoundsRestOverrideSeconds` (`>= 0`) and **retains both override values** on `TimerSnapshot` for subsequent rounds of the same stage.
- **`calculateTotalSecondsRemaining` (`futureAfter(roundIndex)`):**
  - `remainingCount = (safeRounds - roundIndex).coerceAtLeast(0)`
  - `perRoundWork = (remainingRoundsDurationOverrideSeconds ?: config.baseWorkDurationSeconds()).coerceAtLeast(0)`
  - `perRoundRest = if (config.mode == TimerMode.TABATA) (remainingRoundsRestOverrideSeconds ?: config.baseRestDurationSeconds()).coerceAtLeast(0) else 0`
  - Returns `remainingCount * (perRoundWork + perRoundRest)`.
- **`setTotalRounds`:** Preserves overrides whenever `current.phase != TimerPhase.IDLE`.
- **`previousRound`:** Preserves active overrides mid-block (`WORK` and `TABATA REST`); clears overrides to `null` when rewinding from `TimerPhase.FINISHED`.
- **Stage Boundaries & Restart:** `restartCurrentStage`, `handleStageEnd` (`TRANSITION` entry), `promoteToConfig`, `finishTimer`, `replaceTimerQueue`, `continueFromFinished`, `runPrepPhase`, and `resetInternal` all set both overrides to `null`.

## 3. Presentation & Accessibility Contract (`ContinuousTimerUiResolver` + `ContinuousTimerComponents`)

- `formatDurationChip(seconds)`: `0 -> "0s"`, `1..119 -> "${seconds}s"`, `>= 120 -> formatClock(seconds)` (`"02:00"`, `"03:15"`, `"03:30"`).
- `formatRemainingOverrideDelta(deltaSeconds, baseSeconds)`: returns `null` if `deltaSeconds == 0`, else `"${sign}${if (absDelta >= 120) formatClock(absDelta) else "${absDelta}s"} from ${formatDurationChip(baseSeconds)}"`.
- `resolveLiveAdjustmentUiState(snapshot)`: exposes `@Immutable LiveAdjustmentUiState` with `remainingRangeLabel` (`"R4–R9"` or `"R9"`), signed baseline deltas, and base/effective values.
- `LiveStepperRow` enforces a two-tier layout with `>= 48.dp` targets, `Arrangement.spacedBy(8.dp)` between `-step`, duration chip, and `+step`, contextual 1-tap `Reset`, `enabled` boundary states, 4-theme `primaryContainer` / `primary` border pairing with text deltas, `fontFeatureSettings = "tnum"`, and `LiveRegionMode.Polite` adjustment confirmations.
