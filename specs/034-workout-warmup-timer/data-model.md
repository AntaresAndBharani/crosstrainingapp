# Phase 1 Data Model: Configurable Default Pre-Workout Warm-up Stage

- **Feature:** `034-workout-warmup-timer` (`SPEC-034`)
- **Database Migrations Required:** `0` (Room SQLite schema and Firestore collections unchanged)

## 1. Domain & Preference Entities

### `WorkoutWarmupDefaults` (`app/.../ui/timer/WorkoutTimer.kt`)
Immutable representation of the user's persistent pre-workout Warm-up defaults for `Log Session`:

| Field | Type | Default | Constraint / Validation (`sanitized()`) |
|---|---|---|---|
| `enabledByDefault` | `Boolean` | `true` | `true` pre-selects `Warm-up` on Top-Bar launch in `Log Session`; `false` pre-selects Block 1 |
| `mode` | `TimerMode` | `TimerMode.TIME_CAP` | Any of the 6 `TimerMode` entries; unknown names fall back to `TIME_CAP` |
| `targetMinutes` | `Int` | `15` | Clamped to `1..1440` |
| `intervalSeconds` | `Int` | `60` | Clamped to `5..3600` |
| `workSeconds` | `Int` | `20` | Clamped to `5..3600` |
| `restSeconds` | `Int` | `10` | Clamped to `0..3600` |
| `totalRounds` | `Int` | `1` | Clamped to `1..999` |
| `transitionAfterSeconds` | `Int` | `60` | Clamped to `0..3600` (`0` = Direct transition into Block 1) |

- **Excluded from `WorkoutWarmupDefaults`:** `prepCountdownSeconds`, `soundEnabled`, and `vibrationEnabled` remain shared with general timer settings (`TimerEngine.currentConfig`).
- **Storage Key (`DataModeManager.kt`):** `SharedPreferences("crosstraining-prefs")` key `"workoutWarmupDefaults"` storing compact pure-Kotlin JSON (`schemaVersion = 1`).
- **Fallback Behavior:** Missing, blank, or malformed JSON safely decodes to `WorkoutWarmupDefaults.FACTORY_DEFAULT`.

### `TimerQueueAnchor` (`app/.../ui/timer/WorkoutTimer.kt`)
Sealed anchor selection inside `InSessionTimerSheet`:

- `TimerQueueAnchor.Warmup`: Pre-workout Warm-up is Stage 1, followed by all `entries[0..lastIndex]`.
- `TimerQueueAnchor.Block(val index: Int)`: Workout block `entries[index]` is Stage 1, followed by `entries.drop(index + 1)`.

### `WorkoutTimerConfig.isWarmupStage` (`app/.../ui/timer/WorkoutTimer.kt`)
- Computed boolean property: `sourceBlockKey == WorkoutTimerQueueBuilder.WARMUP_BLOCK_KEY` (`"__workout_warmup__"`).
- Guarantees zero collision even if a workout routine contains a block titled `"Warm-up"`.

### `TimerDockMeta` (`app/.../ui/navigation/AppNavigation.kt`)
- Extended with `val queuedBlockKeys: Set<String> = emptySet()` so `LiveSessionDockResolver` evaluates ownership across active and queued stages.

## 2. State Transitions & Queue Construction

```text
SessionEditor (Log Session, !isEditMode, entries.isNotEmpty())
 ├── Top-Bar Timer icon (idle)
 │    └── resolveDefaultAnchor(showWarmupOption = true, warmupDefaults)
 │         ├── enabledByDefault == true  --> TimerQueueAnchor.Warmup  --> buildFromWarmup(...)
 │         └── enabledByDefault == false --> TimerQueueAnchor.Block(0) --> buildFromAnchor(0)
 └── Block #k Card Timer icon (idle)
      └── TimerQueueAnchor.Block(k) --> buildFromAnchor(k) (Warm-up pill stays at index 0)

InSessionTimerSheet (active Warm-up execution)
 ├── TimerPhase.PREP (only if prepCountdownSeconds > 0 on Warm-up)
 ├── TimerPhase.WORK (isWarmupStage = true -> Ochre "WARM-UP" badge, "Warm-up • Stage 1 of N")
 ├── TimerPhase.TRANSITION ("Up Next: <Block 1 Title>", Block 1 card shows "Up Next")
 └── TimerPhase.WORK (Block 1, isWarmupStage = false -> "Block 2 of N • <Block 1 Title>")
```
