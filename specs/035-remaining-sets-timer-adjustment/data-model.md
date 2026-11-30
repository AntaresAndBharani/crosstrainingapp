# Phase 1 Data Model: Persistent Remaining-Sets Live Timer Adjustment

- **Feature:** `035-remaining-sets-timer-adjustment` (`SPEC-035`)
- **Database Migrations Required:** `0` (Room SQLite schema, `DailyRoutine`, and Firestore collections unchanged)

## 1. Runtime Snapshot & UI Projection Models

### `TimerSnapshot` (`app/.../ui/timer/WorkoutTimer.kt`)
| Field | Type | Default | Semantics & Lifecycle |
|---|---|---|---|
| `activeConfig` | `WorkoutTimerConfig` | `WorkoutTimerConfig()` | Immutable initial baseline for the active stage (`baseWorkDurationSeconds()`, `baseRestDurationSeconds()`). Only `totalRounds` updates on live round edits. |
| `remainingRoundsDurationOverrideSeconds` | `Int?` | `null` | Carry-forward work/interval duration applied to all remaining rounds `currentRound + 1 .. totalRounds`. Normalized to `null` when equal to `activeConfig.baseWorkDurationSeconds()`. Clamped to `5..86400`. |
| `remainingRoundsRestOverrideSeconds` | `Int?` | `null` | Carry-forward `TABATA` rest duration applied to all remaining rounds `currentRound + 1 .. totalRounds`. Normalized to `null` when equal to `activeConfig.baseRestDurationSeconds()`. Clamped to `0..3600` (`0` skips `REST`). |

### `@Immutable LiveAdjustmentUiState` (`app/.../ui/timer/ContinuousTimerUiResolver.kt`)
| Field | Type | Description |
|---|---|---|
| `showRoundControls` | `Boolean` | `true` during `PREP`, `WORK`, `REST` |
| `canDecrementRounds` / `canIncrementRounds` | `Boolean` | `totalRounds > currentRound` / `totalRounds < 999` |
| `canEditRemainingRounds` | `Boolean` | `true` when `showRoundControls && currentRound < totalRounds` |
| `isLastRound` | `Boolean` | `currentRound >= totalRounds` |
| `nextRoundIndex` / `totalRounds` / `remainingRoundsCount` | `Int` | `(currentRound + 1)` / `totalRounds` / `(totalRounds - currentRound).coerceAtLeast(0)` |
| `stepSeconds` | `Int` | `activeConfig.mode.liveStepSeconds` (`15s` EMOM/DEATH_BY/REST, `30s` AMRAP/TIME_CAP, `5s` TABATA) |
| `baseWorkSeconds` / `effectiveRemainingWorkSeconds` / `workDeltaFromBaseSeconds` | `Int` | Baseline vs. effective remaining work duration (`effective - base`) |
| `isRemainingWorkCustomized` | `Boolean` | `remainingRoundsDurationOverrideSeconds != null` |
| `showTabataRemainingRestRow` | `Boolean` | `canEditRemainingRounds && activeConfig.mode == TimerMode.TABATA` |
| `baseRestSeconds` / `effectiveRemainingRestSeconds` / `restDeltaFromBaseSeconds` | `Int` | Baseline vs. effective remaining `TABATA` rest duration (`effective - base`) |
| `isRemainingRestCustomized` | `Boolean` | `remainingRoundsRestOverrideSeconds != null` |
| `remainingRangeLabel` / `remainingRangeSpokenLabel` | `String` | `"R4–R9"` / `"R4 to R9"` when multi-round remaining; `"R9"` when single remaining round |
| `lastRoundHint` | `String?` | `"Last round — tap + on Rounds to add R{totalRounds + 1}"` when `isLastRound` |

## 2. State Transitions & Carry-Forward Lifecycle

```text
TimerPhase.PREP / WORK / REST (currentRound < totalRounds)
 ├── User adjusts Work (+30s on R3 of 9, base 180s)
 │    └── remainingRoundsDurationOverrideSeconds = 210
 │         ├── R3 countdown continues untouched (roundSecondsRemaining unchanged)
 │         ├── totalSecondsRemaining adds (9 - 3) * (+30s) = +180s
 │         └── advanceToNextWorkRound(): R4..R9 start at 210s, override KEPT = 210
 ├── User adjusts cumulatively (-15s on R6 of 9)
 │    └── remainingRoundsDurationOverrideSeconds = 195
 │         ├── R6 countdown continues at 210s
 │         ├── totalSecondsRemaining changes by (9 - 6) * (-15s) = -45s
 │         └── advanceToNextWorkRound(): R7..R9 start at 195s, override KEPT = 195
 ├── User taps Reset (Work or Rest) or steps back to baseline (180s)
 │    └── Respective override normalizes to null; remaining sets revert to activeConfig baseline
 ├── User calls setTotalRounds(...) or mid-block previousRound()
 │    └── Active overrides preserved across rounds in the current block
 └── Stage ends (handleStageEnd -> TRANSITION/FINISHED), promotes next block, or restartCurrentStage()
      └── Both overrides cleared to null (Block 2 starts clean at its own config)
```
