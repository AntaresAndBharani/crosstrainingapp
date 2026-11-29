# Contracts: Configurable Default Pre-Workout Warm-up Stage

## 1. Queue Builder Contract (`WorkoutTimerQueueBuilder`)

- **Constants:**
  - `WARMUP_BLOCK_KEY = "__workout_warmup__"`
  - `WARMUP_TITLE = "Warm-up"`
- **`resolveDefaultAnchor(showWarmupOption: Boolean, warmupDefaults: WorkoutWarmupDefaults): TimerQueueAnchor`**
  - Returns `TimerQueueAnchor.Warmup` iff `showWarmupOption && warmupDefaults.enabledByDefault`, else `TimerQueueAnchor.Block(0)`.
- **`buildFromWarmup(entries: List<SessionTimerBlockEntry>, warmupDefaults: WorkoutWarmupDefaults, baseConfig: WorkoutTimerConfig): BuiltWorkoutTimerQueue?`**
  - Returns `null` if `entries.isEmpty()`.
  - `startingConfig` uses sanitized `warmupDefaults` (`workoutLabel = "Warm-up"`, `sourceBlockKey = "__workout_warmup__"`), inheriting `prepCountdownSeconds`, `soundEnabled`, and `vibrationEnabled` from `baseConfig`.
  - `queuedStages` contains `entries.size` items (every workout block `1..N`), each forced to `E3MOM (180s) × defaultSetCount.coerceAtLeast(1)` with `prepCountdownSeconds = 0`; `entries[0]` uses `warmupDefaults.sanitized().transitionAfterSeconds` while `entries[1..lastIndex]` use `DEFAULT_TRANSITION_SECONDS` (`60`).

## 2. Preference Persistence Contract (`DataModeManager` & `AppViewModel`)

- `DataModeManager.workoutWarmupDefaults: StateFlow<WorkoutWarmupDefaults>`
  - Cold-start reads `SharedPreferences("crosstraining-prefs")` key `"workoutWarmupDefaults"` via `WorkoutWarmupDefaults.decodeJsonOrDefault(...)`.
  - `setWorkoutWarmupDefaults(defaults)` persists sanitized JSON and updates `StateFlow`.
  - `resetWorkoutWarmupDefaults()` clears the key and emits `WorkoutWarmupDefaults.FACTORY_DEFAULT`.
- `AppViewModel` forwards `workoutWarmupDefaults`, `setWorkoutWarmupDefaults`, and `resetWorkoutWarmupDefaults`.

## 3. Dock Arbitration Contract (`LiveSessionDockResolver`)

- `isTimerLinkedToWorkout` evaluates `true` iff `isTimerActive && isWorkoutActive` AND either `timerSourceBlockKey in summary.blockKeys` OR `timerQueuedBlockKeys.any { it in summary.blockKeys }`.
- `shouldStopTimerOnDraftReset` returns `true` on discard/save when `activeConfig.sourceBlockKey in draftBlockKeys` OR `queuedStages.any { !it.config.sourceBlockKey.isNullOrBlank() && it.config.sourceBlockKey in draftBlockKeys }` (plus `isSaveCompletion && phase == FINISHED`), and strictly `false` when `draftBlockKeys.isEmpty()`.

## 4. Presentation & Accessibility Contract (`ContinuousTimerUiResolver` + Compose UI)

- `resolvePhaseBadgeLabel(phase, isWarmupStage)` returns `"Warm-up"` when `phase == TimerPhase.WORK && isWarmupStage`.
- `formatStagePositionHeader(snapshot)` returns `"Warm-up • Stage ${snapshot.currentStageIndex} of ${snapshot.totalPlannedStages}"` during active Warm-up in multi-stage queues.
- `formatInSessionBarSubtitle(snapshot)` returns `"Cap ${formatClock(roundTotalSeconds)} • ${currentStageIndex}/${totalPlannedStages}"` for `TIME_CAP` Warm-up `WORK`.
- `resolvePoliteBoundaryAnnouncement(previous, current)` formats `"Warm-up, stage X of Y. ..."` strictly on boundary changes.
- All interactive Warm-up controls enforce `>= 48.dp` hit targets, `>= 8.dp` spacing, `fontFeatureSettings = "tnum"`, Burnished Ochre tokens paired with explicit `"WARM-UP"` / `"PRE-WORKOUT"` text, and `Icons.Filled.LocalFireDepartment` (zero structural emojis).
