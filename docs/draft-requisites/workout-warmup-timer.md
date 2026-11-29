# Requirement Specification: Configurable Default Pre-Workout Warm-up Stage in Workout Timer Queue

- **Status:** Draft Requirement (Approved Discovery — Ready for Refinement / Implementation Planning)
- **Created:** 2026-11-29
- **Target Repository:** `AntaresAndBharani/crosstrainingapp` (Android Jetpack Compose)
- **Interactive HTML Mockup:** [`workout-warmup-timer-mockup.html`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/docs/draft-requisites/mockups/workout-warmup-timer-mockup.html)
- **Design System & Governance References:**
  - [`design-system/crosstraining/MASTER.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/MASTER.md)
  - [`design-system/crosstraining/pages/routine-timer-queue.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/pages/routine-timer-queue.md)
  - [`design-system/crosstraining/pages/workout-warmup-timer.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/pages/workout-warmup-timer.md)
  - [`.agents/rules/03_compose_ui_standards.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/.agents/rules/03_compose_ui_standards.md)
  - [`.specify/memory/constitution.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/.specify/memory/constitution.md)

---

## 1. Problem Statement & Current Codebase Gaps

When an athlete logs a workout in `Log Session` and starts the workout timer, [`InSessionTimerSheet.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/components/InSessionTimerSheet.kt) currently opens straight into the workout's lifted blocks or exercises (e.g., `1. Front Squat`, `2. Romanian Deadlift`, …). Before beginning Block 1, athletes routinely perform a general session-wide warm-up (mobility, activation, dynamic stretches, ramp-up sets) on a **15-minute Time Cap** by default, or customize the warm-up timer format (e.g., 10 min Cap, 12 min EMOM, 8 min AMRAP, Tabata) for the day.

Inspection of the current timer queue architecture reveals five concrete gaps:

1. **No Pre-Workout Warm-up Anchor in `InSessionTimerSheet` ([`InSessionTimerSheet.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/components/InSessionTimerSheet.kt#L218-L245)):**
   - The `Start Queue From Block:` strip only renders items from `sessionBlocks` (`1. <Block 1> … N. <Block N>`). There is no leading session-wide `Warm-up` option preceding Block 1.
2. **Block-Only Queue Extrapolation ([`WorkoutTimerQueueBuilder.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/timer/WorkoutTimerQueueBuilder.kt#L43-L84)):**
   - `WorkoutTimerQueueBuilder.buildFromAnchor` only accepts an integer `anchorIndex` into `entries` and defaults every starting stage to `E3MOM (180s) × defaultSetCount`. It cannot build a queue whose Stage 1 is a pre-workout `Warm-up` (`Time Cap 15 min` by default) followed by all blocks `entries[0..lastIndex]`.
3. **Top-Bar Timer Always Starts at Block 1 ([`SessionEditor.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/screens/SessionEditor.kt#L1733-L1743)):**
   - `openTimerFromTopBar` unconditionally calls `openTimerQueueForIndex(0)`, requiring athletes to manually run a separate timer or manually prepend a stage every session before running Block 1.
4. **Warm-up Ownership Gap in Dock Arbitration ([`LiveSessionDockResolver.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/draft/LiveSessionDockResolver.kt#L56-L59)):**
   - `isTimerLinkedToWorkout` and `shouldStopTimerOnDraftReset` ([`LiveSessionDockResolver.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/draft/LiveSessionDockResolver.kt#L118-L123)) only check `timerSnapshot.activeConfig.sourceBlockKey in draftBlockKeys`. A Warm-up stage using a synthetic key (`__workout_warmup__`) would fail to register as linked to the active `Log Session` draft while running, and discarding the workout draft mid-warmup would leave the timer orphaned.
5. **No Persistent Warm-up Default Preferences ([`DataModeManager.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/data/DataModeManager.kt#L24-L87)):**
   - While `DataModeManager` already persists app preferences in `SharedPreferences("crosstraining-prefs")`, there is no `WorkoutWarmupDefaults` preference allowing athletes to persist a custom Warm-up mode/duration/transition or toggle whether Warm-up is pre-selected by default.

---

## 2. Locked Product & UX Decisions

| Decision Area | Locked Specification |
|---|---|
| **Warm-up Anchor Pill (Log Session Only)** | Always render **`Warm-up`** (with Material vector icon `Icons.Filled.LocalFireDepartment`) as the **leading pill** before `1. <Block 1>` inside the `Start Queue From:` strip strictly during active **`Log Session`** workouts (`!isEditMode && sessionBlocks.isNotEmpty()`). Standalone `TimerScreen` and historical session edit mode (`isEditMode == true`) do **not** inject or pre-select Warm-up. Workout block numbering stays 1-based (`1..N`) unchanged. |
| **Factory Default Warm-up** | **Enabled by default** (`enabledByDefault = true`), configured as **`TimerMode.TIME_CAP`**, **`15 min`** (`targetMinutes = 15`, `totalRounds = 1`), and **`60s` (`01:00`)** transition into Block 1 (`entries[0]`). |
| **Top-Bar Timer Entry Point** | Tapping the Top-Bar Timer icon in **`Log Session`** (`!isEditMode`, when `>= 1` workout block exists and no timer is actively running) opens `InSessionTimerSheet` pre-anchored at **`Warm-up`** when `enabledByDefault == true`, or at **Block 1** (`entries[0]`) when `enabledByDefault == false` (while keeping the `Warm-up` chip available in `Start Queue From:` for manual opt-in). Empty `Log Session` (`0` blocks) continues routing to standalone `TimerScreen`. |
| **Per-Block Timer Icon Entry Point** | Tapping the Timer icon directly on block/exercise card `#k` (including Block 1) opens `InSessionTimerSheet` anchored at **Block `#k`** (honoring explicit block tap intent), with the `Warm-up` pill immediately visible at the start of the `Start Queue From:` strip in `Log Session` (`!isEditMode`) for 1-tap inclusion. |
| **In-Sheet Customization & One-Tap Skip** | When `Warm-up` is selected, the full 6-mode `TimerModeSetupForm` renders inline (`TIME_CAP` shows Warm-up quick presets `5 min Cap`, `10 min Cap`, `15 min Cap`, `20 min Cap`), plus **`Transition to Block 1:`** quick chips (`0s (Direct)`, `30s`, `60s`, `90s`, `2m`) synced with Block 1's transition pill, prep countdown, and audio/vibration toggles. Tapping `1. <Block 1>` (or any block `#k`) skips Warm-up in 1 tap. |
| **Persistent Custom Defaults** | A compact `Warm-up Defaults` panel inside Warm-up setup provides a **`Pre-select Warm-up by default`** `Switch` (default `ON`), a contextual **`Save as Default`** button (persisting `enabledByDefault`, Warm-up `mode`, duration/interval/work/rest, `totalRounds`, and `transitionAfterSeconds` to `DataModeManager` `SharedPreferences`), and **`Reset (15m Cap)`** to restore factory defaults. `3-2-1 Prep Countdown`, `Audio Beeps`, and `Vibration` remain shared with general timer settings (`TimerEngine.currentConfig`). When `enabledByDefault` is switched OFF, future `Log Session` workouts do not pre-select Warm-up by default, while the `Warm-up` chip remains visible in `Start Queue From:` for manual opt-in. Ad-hoc per-session tweaks do not mutate saved defaults unless `Save as Default` is tapped. |
| **Remaining Blocks Extrapolation** | Unchanged from [`routine-timer-queue.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/docs/draft-requisites/routine-timer-queue.md): when anchored at `Warm-up`, **all** workout blocks `1..N` (`entries[0..lastIndex]`) are auto-extrapolated as **`E3MOM (180s) × {sets}`** (ignoring block notes/instructions), with `transitionAfterSeconds` before Block 1 and `60s` (`01:00`) transitions between subsequent blocks. |
| **Prep Countdown Policy** | `prepCountdownSeconds` runs **only once** at the start of Stage 1 (`Warm-up` when anchored at Warm-up). Block 1 and all later stages enter `WORK` directly after their `TRANSITION` countdown with `prepCountdownSeconds = 0`. |
| **Active Execution & Early Finish** | Active Warm-up uses Burnished Ochre phase styling and `"WARM-UP"` badge (Stage 1 of `N+1`). During `TIME_CAP`, the hero clock counts UP (`00:00` → `15:00`) with `Cap 15:00 • Rem MM:SS`, and the right transport button reads **`Next Stage`** so athletes finishing warm-up early advance directly into the `01:00` transition to Block 1. |
| **Dock Ownership & Card Highlight** | `LiveSessionDockResolver` recognizes active workout linkage via `activeConfig.sourceBlockKey in draftBlockKeys || queuedStages.any { it.config.sourceBlockKey in draftBlockKeys }`. No workout card in `Log Session` falsely displays `"Timer Active"` while Warm-up executes; Block 1 displays `"Up Next"` during the post-warmup transition. |
| **Database & Sync Impact** | **Zero Room SQLite schema migration** and **zero Cloud Firestore security rule / collection changes**. Preferences persist locally via `DataModeManager` (`SharedPreferences("crosstraining-prefs")`). |

---

## 3. Pure Domain Models, Preferences & Queue Builder Specification

### 3.1 Warm-up Defaults & Anchor Models (`WorkoutWarmupDefaults`, `TimerQueueAnchor`)
Pure immutable domain types decoupled from Compose UI state:

```kotlin
@Immutable
data class WorkoutWarmupDefaults(
    val enabledByDefault: Boolean = true,
    val mode: TimerMode = TimerMode.TIME_CAP,
    val targetMinutes: Int = 15,
    val intervalSeconds: Int = 60,
    val workSeconds: Int = 20,
    val restSeconds: Int = 10,
    val totalRounds: Int = 1,
    val transitionAfterSeconds: Int = WorkoutTimerQueueBuilder.DEFAULT_TRANSITION_SECONDS
) {
    fun sanitized(): WorkoutWarmupDefaults = copy(
        targetMinutes = targetMinutes.coerceIn(1, 1440),
        intervalSeconds = intervalSeconds.coerceIn(5, 3600),
        workSeconds = workSeconds.coerceIn(5, 3600),
        restSeconds = restSeconds.coerceIn(0, 3600),
        totalRounds = totalRounds.coerceIn(1, 999),
        transitionAfterSeconds = transitionAfterSeconds.coerceIn(0, 3600)
    )

    fun toStartingConfig(baseConfig: WorkoutTimerConfig): WorkoutTimerConfig {
        val clean = sanitized()
        return WorkoutTimerConfig(
            mode = clean.mode,
            intervalSeconds = clean.intervalSeconds,
            workSeconds = clean.workSeconds,
            restSeconds = clean.restSeconds,
            totalRounds = clean.totalRounds,
            targetMinutes = clean.targetMinutes,
            prepCountdownSeconds = baseConfig.prepCountdownSeconds.coerceAtLeast(0),
            soundEnabled = baseConfig.soundEnabled,
            vibrationEnabled = baseConfig.vibrationEnabled,
            workoutLabel = WorkoutTimerQueueBuilder.WARMUP_TITLE,
            sourceBlockKey = WorkoutTimerQueueBuilder.WARMUP_BLOCK_KEY
        )
    }

    companion object {
        val FACTORY_DEFAULT = WorkoutWarmupDefaults()
    }
}

sealed interface TimerQueueAnchor {
    data object Warmup : TimerQueueAnchor
    data class Block(val index: Int) : TimerQueueAnchor
}
```

And on `WorkoutTimerConfig` in [`WorkoutTimer.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/timer/WorkoutTimer.kt#L32-L67):

```kotlin
val isWarmupStage: Boolean
    get() = sourceBlockKey == WorkoutTimerQueueBuilder.WARMUP_BLOCK_KEY
```

### 3.2 Pure Queue Builder Extension (`WorkoutTimerQueueBuilder.buildFromWarmup`)
Extend [`WorkoutTimerQueueBuilder.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/timer/WorkoutTimerQueueBuilder.kt):

```kotlin
object WorkoutTimerQueueBuilder {
    const val DEFAULT_EXMOM_INTERVAL_SECONDS = 180 // E3MOM
    const val DEFAULT_TRANSITION_SECONDS = 60      // 1:00 transition
    const val WARMUP_BLOCK_KEY = "__workout_warmup__"
    const val WARMUP_TITLE = "Warm-up"

    fun buildFromWarmup(
        entries: List<SessionTimerBlockEntry>,
        warmupDefaults: WorkoutWarmupDefaults = WorkoutWarmupDefaults.FACTORY_DEFAULT,
        baseConfig: WorkoutTimerConfig = WorkoutTimerConfig()
    ): BuiltWorkoutTimerQueue? {
        if (entries.isEmpty()) return null
        val cleanDefaults = warmupDefaults.sanitized()
        val startingConfig = cleanDefaults.toStartingConfig(baseConfig)

        val queuedStages = entries.mapIndexed { idx, entry ->
            val transitionSecs = if (idx == 0) {
                cleanDefaults.transitionAfterSeconds
            } else {
                DEFAULT_TRANSITION_SECONDS
            }
            QueuedTimerStage(
                config = WorkoutTimerConfig(
                    mode = TimerMode.EMOM,
                    intervalSeconds = DEFAULT_EXMOM_INTERVAL_SECONDS,
                    totalRounds = entry.defaultSetCount.coerceAtLeast(1),
                    prepCountdownSeconds = 0,
                    soundEnabled = baseConfig.soundEnabled,
                    vibrationEnabled = baseConfig.vibrationEnabled,
                    workoutLabel = entry.title.trim(),
                    sourceBlockKey = entry.blockKey
                ),
                transitionSeconds = transitionSecs
            )
        }

        return BuiltWorkoutTimerQueue(
            anchorIndex = 0,
            startingConfig = startingConfig,
            queuedStages = queuedStages
        )
    }
}
```

**Deterministic Queue Rules:**
1. **`buildFromWarmup` Returns `null` on Empty `entries`:** Matches `buildFromAnchor` behavior (empty sessions route to standalone `TimerScreen`).
2. **Full Block Inclusion:** Unlike `buildFromAnchor(entries, 0, ...)`, which places `entries[0]` as `startingConfig` and `entries.drop(1)` into `queuedStages`, `buildFromWarmup` places the Warm-up stage as `startingConfig` and **all** `entries[0..lastIndex]` into `queuedStages`.
3. **Transition Wiring:** `queuedStages[0]` (Workout Block 1) receives `warmupDefaults.transitionAfterSeconds` (`60s` by default); `queuedStages[1..lastIndex]` receive `DEFAULT_TRANSITION_SECONDS` (`60s`).
4. **Total Stage Count & Labels:** With `N` workout blocks and Warm-up anchored, `totalPlannedStages = 1 + N`. Warm-up is Stage `1 of N+1`, Block 1 becomes Stage `2 of N+1`, etc.

### 3.3 Preference Persistence (`DataModeManager` & `AppViewModel`)
Extend [`DataModeManager.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/data/DataModeManager.kt) using the existing `SharedPreferences("crosstraining-prefs")`:
- Store serialized JSON under `KEY_WORKOUT_WARMUP_DEFAULTS = "workoutWarmupDefaults"` (or versioned fields), persisting strictly `enabledByDefault`, Warm-up `mode`, duration/interval/work/rest, `totalRounds`, and `transitionAfterSeconds` (`3-2-1 Prep Countdown`, `Audio Beeps`, and `Vibration` stay shared with `TimerEngine.currentConfig`).
- Expose `workoutWarmupDefaults: StateFlow<WorkoutWarmupDefaults>` via `DataModeManager` and [`AppViewModel.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/AppViewModel.kt) with `setWorkoutWarmupDefaults(defaults: WorkoutWarmupDefaults)` and `resetWorkoutWarmupDefaults()`.
- **Log-Session-Only Activation:** Only `Log Session` (`!isEditMode && sessionBlocks.isNotEmpty()`) surfaces `Warm-up` in `InSessionTimerSheet` (`showWarmupOption = !isEditMode`) and consults `workoutWarmupDefaults.enabledByDefault` when launching from the Top-Bar Timer. Standalone `TimerScreen` and historical edit mode (`isEditMode == true`) never inject Warm-up.
- **Corrupt / Legacy Fallback:** Any invalid JSON, unknown `TimerMode` enum name, or out-of-range duration safely falls back to `WorkoutWarmupDefaults.FACTORY_DEFAULT` (`enabledByDefault = true`, `TIME_CAP`, `15 min`, `60s` transition) without throwing.

### 3.4 Dock Ownership, Resolvers & Notification Formatting
- **[`LiveSessionDockResolver.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/draft/LiveSessionDockResolver.kt):**
  - Update `isTimerLinkedToWorkout` and `shouldStopTimerOnDraftReset` to check whether **either** `activeConfig.sourceBlockKey in draftBlockKeys` **or** `queuedStages.any { it.config.sourceBlockKey in draftBlockKeys }`.
  - Pass `queuedBlockKeys: Set<String>` through `TimerDockMeta` in [`AppNavigation.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/navigation/AppNavigation.kt#L151-L184) so switching tabs while Warm-up runs retains accurate workout linkage and discarding a draft cleanly stops the Warm-up + extrapolated queue.
- **[`ContinuousTimerUiResolver.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/timer/ContinuousTimerUiResolver.kt):**
  - `formatStagePositionHeader`: when `snapshot.activeConfig.isWarmupStage && snapshot.totalPlannedStages > 1`, return `"Warm-up • Stage ${snapshot.currentStageIndex} of ${snapshot.totalPlannedStages}"` (avoiding `"Block 1 of 5 • Warm-up"` confusion with workout block 1).
  - `formatInSessionBarSubtitle`: when `snapshot.activeConfig.isWarmupStage && snapshot.mode == TimerMode.TIME_CAP && snapshot.phase == TimerPhase.WORK`, show `"Cap ${formatClock(snapshot.roundTotalSeconds)} • ${snapshot.currentStageIndex}/${snapshot.totalPlannedStages}"`.
  - `resolvePoliteBoundaryAnnouncement`: announce `"Warm-up, stage 1 of N. ..."` at stage/phase boundaries without per-second chatter.
- **[`TimerNotificationFormatter.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/timer/TimerNotificationFormatter.kt):**
  - Renders `"Warm-up • Work - Round 1/1"` (or `"Warm-up • Get Ready! - Round 1/1"`) while Warm-up executes, and `"Transition - Up Next: <Block 1 Title>"` once Warm-up completes.

```mermaid
flowchart TD
    TopBar["Tap Top-Bar Timer Icon\n(Log Session, >=1 block)"] --> CheckDef{"enabledByDefault\n== true?"}
    CheckDef -->|"Yes (Factory Default)"| AnchorWarm["Open InSessionTimerSheet\nAnchor: Warm-up\n(Time Cap 15m, 1:00 -> Block 1)"]
    CheckDef -->|"No"| AnchorB1["Open InSessionTimerSheet\nAnchor: Block 1 (E3MOM)"]
    BlockTap["Tap Card #k Timer Icon"] --> AnchorBk["Open InSessionTimerSheet\nAnchor: Block #k (Warm-up pill visible)"]

    AnchorWarm -->|"Tap 1. Block 1 pill"| AnchorB1
    AnchorBk -->|"Tap Warm-up pill"| AnchorWarm
    AnchorWarm -->|"Tap START QUEUE"| PrepOrWork{"Prep > 0?"}
    PrepOrWork -->|"Yes"| Prep["TimerPhase.PREP (Stage 1 only)"]
    PrepOrWork -->|"No"| WarmWork["TimerPhase.WORK (WARM-UP)\nCounts UP 00:00 -> 15:00\nNext Stage exits early"]
    Prep --> WarmWork

    WarmWork -->|"15:00 reached or\nNext Stage tapped"| Trans["TimerPhase.TRANSITION (01:00)\nUp Next: Block 1 (E3MOM)"]
    Trans -->|"Countdown 0 or Start Now"| Block1["Block 1..N (E3MOM x sets)\n01:00 transitions between blocks"]
    Block1 --> Done["TimerPhase.FINISHED"]
```

---

## 4. User Stories & Acceptance Criteria

### US-1: Default Pre-Workout Warm-up Queue Generation (`WorkoutTimerQueueBuilder`)
**As an** athlete starting my workout timer from `Log Session`,
**I want** the timer queue to include a pre-workout `Warm-up` stage defaulting to a **15-minute Time Cap** followed by a `1:00` transition into **Block 1**,
**So that** I can time my warm-up and seamlessly roll into every block of my workout without restarting timers.

**Acceptance Criteria:**
- **Given** a session with 3 workout blocks (`[Front Squat: 6 sets, RDL: 4 sets, Split Squat: 3 sets]`) and factory defaults (`WorkoutWarmupDefaults.FACTORY_DEFAULT`), **When** `WorkoutTimerQueueBuilder.buildFromWarmup` is called, **Then**:
  - `startingConfig` uses `TimerMode.TIME_CAP`, `targetMinutes = 15`, `totalRounds = 1`, `workoutLabel = "Warm-up"`, `sourceBlockKey = "__workout_warmup__"`.
  - `queuedStages` contains all 3 workout blocks: `[60s transition → Front Squat (E3MOM 180s × 6), 60s transition → RDL (E3MOM 180s × 4), 60s transition → Split Squat (E3MOM 180s × 3)]`.
  - `calculateQueueTotalSeconds` equals `15:00 + 01:00 + 18:00 + 01:00 + 12:00 + 01:00 + 09:00` (`57:00`).
- **Given** an empty session (`entries = emptyList()`), **When** `buildFromWarmup` is called, **Then** it returns `null` (preserving standalone `TimerScreen` fallback).

---

### US-2: Leading `Warm-up` Anchor Pill & One-Tap Inclusion / Skip
**As an** athlete opening `InSessionTimerSheet`,
**I want** a prominent `Warm-up` pill at the front of `Start Queue From:` alongside my numbered workout blocks,
**So that** I start with Warm-up automatically from the Top-Bar Timer, or can include/skip it in one tap regardless of which entry point I used.

**Acceptance Criteria:**
- **Given** `Log Session` has `>= 1` block, no timer is running, and `enabledByDefault == true`, **When** the athlete taps the **Top-Bar Timer** icon, **Then** `InSessionTimerSheet` opens anchored at **`Warm-up`** (`Start Queue From:` shows `[Warm-up (selected)]`, `[1. Front Squat]`, `[2. RDL]`, …) with **`Time Cap 15 min`** active and all workout blocks listed in `Upcoming Queue`.
- **Given** the athlete taps the Timer icon directly on Block `2` (`Romanian Deadlift`), **When** `InSessionTimerSheet` opens, **Then** Block `2` is selected by default (honoring explicit card intent), while the leading **`Warm-up`** pill remains immediately visible for 1-tap inclusion.
- **Given** `InSessionTimerSheet` is anchored at `Warm-up`, **When** the athlete taps **`1. Front Squat`**, **Then** Warm-up is skipped in 1 tap, `startingConfig` switches to `Front Squat (E3MOM 180s × 6)`, and `queuedStages` contains blocks `2..N` with `1:00` transitions.
- **Given** `enabledByDefault == false`, **When** the athlete taps the Top-Bar Timer icon, **Then** `InSessionTimerSheet` opens anchored at **Block `1`** with the `Warm-up` pill still available for manual 1-tap selection.

---

### US-3: Configurable Warm-up Mode, Transition & Persistent Defaults
**As an** athlete who sometimes modifies my warm-up (e.g., 10-minute Time Cap, 10-minute EMOM, or 30s transition) or prefers a custom permanent default,
**I want** to configure the Warm-up mode/duration/transition inline and optionally save my preferred defaults across sessions,
**So that** both one-off adjustments and long-term warm-up routines work effortlessly.

**Acceptance Criteria:**
- **Given** `Warm-up` is anchored in `InSessionTimerSheet`, **When** the athlete views the configurator, **Then**:
  - All 6 `TimerMode`s are selectable; in `TIME_CAP`, quick presets show `5 min Cap`, `10 min Cap`, `15 min Cap`, and `20 min Cap` alongside editable `Duration (min)` and `Total Rounds`.
  - `Transition to Block 1:` chips (`0s (Direct)`, `30s`, `60s`, `90s`, `2m`) stay bidirectionally synchronized with Block 1's transition badge and `NextModeConfigSheet`.
- **Given** the athlete changes Warm-up to `10 min Cap` with `30s` transition and starts the timer **without** tapping `Save as Default`, **When** they open a future workout session, **Then** saved defaults remain unchanged (`15 min Cap`, `60s` transition).
- **Given** the athlete changes Warm-up to `10 min Cap` (or toggles `Pre-select Warm-up by default` OFF) and taps **`Save as Default`**, **When** `DataModeManager` persists `WorkoutWarmupDefaults` and the app restarts, **Then** future sessions initialize with the persisted defaults; tapping **`Reset (15m Cap)`** restores factory defaults.

---

### US-4: Active Warm-up Execution, Early Finish & Context Sync
**As an** athlete executing a Warm-up stage,
**I want** clear Warm-up visual identity, an early `Next Stage` advance when ready for Block 1, and accurate card/bar synchronization,
**So that** I know I am in Warm-up rather than Block 1 and can transition into lifting immediately when warm.

**Acceptance Criteria:**
- **Given** a Warm-up queue (`15m Time Cap` + 4 blocks) is running, **When** Warm-up is active, **Then**:
  - `ActiveContinuousTimerCard` displays a Burnished Ochre **`WARM-UP`** badge, header **`Warm-up • Stage 1 of 5`**, an Ochre hero gauge counting UP (`00:00` → `15:00`), sub-line `Cap 15:00 • Rem MM:SS`, and right transport pill **`Next Stage`**.
  - Tapping **`Next Stage`** immediately ends Warm-up and starts the `01:00` (or configured) `TimerPhase.TRANSITION` countdown with `"Up Next: Front Squat"`.
  - Collapsing to `Log Session` renders `InSessionTimerBar` with `"Warm-up"` badge and `Cap 15:00 • 1/5` without stealing keyboard focus (`focusProperties { canFocus = false }`), while **zero** workout cards show `"Timer Active"`.
  - Once Warm-up enters `TRANSITION`, Block 1 (`1. Front Squat`) displays `"Up Next"`; once Block 1 begins, Block 1 displays `"Timer Active"`.

---

### US-5: Safe Conflict Handling, Draft Discard & Reset Semantics
**As an** athlete interacting with cards or drafts while Warm-up is running,
**I want** safe conflict prompts and draft lifecycle synchronization,
**So that** discarding a workout cleans up the Warm-up queue and switching blocks mid-warmup never wipes my timer silently.

**Acceptance Criteria:**
- **Given** Warm-up is actively running for the current `Log Session` draft, **When** the athlete taps the Top-Bar Timer icon, **Then** `InSessionTimerSheet` opens directly to the running Warm-up (no conflict dialog).
- **Given** Warm-up is actively running and the athlete taps the Timer icon on Block 1 or Block 2, **When** handled by `SessionEditor`, **Then** a confirmation dialog prompts **"Replace active timer?"** (`Rebuild Queue` vs `Cancel`).
- **Given** Warm-up is actively running and `queuedStages` holds blocks in `Log Session`, **When** the athlete navigates to another tab or discards the active workout draft, **Then** `LiveSessionDockResolver` accurately links the Warm-up timer to the active draft and stops/clears it on confirmed discard.
- **Given** Warm-up is running with queued blocks and the athlete taps **Reset**, **Then** `ResetTimerConfirmDialog` offers **"Restart Current Stage (Keep Queue)"** vs **"Stop & Clear Full Queue"** vs **"Cancel"**.

---

## 5. UI/UX, Design System & Accessibility Requirements

All UI implementation MUST comply with [`MASTER.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/MASTER.md), [`pages/routine-timer-queue.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/pages/routine-timer-queue.md), and [`pages/workout-warmup-timer.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/pages/workout-warmup-timer.md):

1. **Burnished Ochre Tokens (`Color.kt`) & 4-Theme Parity:** Resolve Warm-up accents and containers exclusively via `OchreWarning*` / `OchreContainer*` / `OchreOnContainer*` + `isAppDarkTheme()` across `DARK`, `LIGHT`, `DARK_HIGH_CONTRAST`, and `LIGHT_HIGH_CONTRAST`. Never hardcode hex values in composables.
2. **Non-Color Redundancy & Vector Icons:** Pair Burnished Ochre with explicit `"WARM-UP"` / `"PRE-WORKOUT"` labels and `Icons.Filled.LocalFireDepartment` (`18.dp`, `contentDescription = null` alongside text). Zero structural emojis.
3. **Touch Ergonomics & Tabular Numerals:** All chips, `Switch`, `Save as Default`, `Reset (15m Cap)`, Edit/Remove buttons, and transport pills maintain `>= 48.dp` hit targets and `>= 8.dp` spacing. All clocks, estimates, and round counts use `fontFeatureSettings = "tnum"`.
4. **360dp & Dynamic Type (`1.3x` – `2.0x`):** Zero horizontal clipping or text overlap on `360dp` viewports up to `fontScale = 1.3f` (graceful multi-line reflow up to `2.0f`).
5. **TalkBack & State Stability:** `@Immutable` state models, `key = stage.id` on queued lists, `rememberSaveable` on UI-only toggles, `Modifier.semantics(mergeDescendants = true)` on stage cards, and boundary-only `LiveRegionMode.Polite` announcements.

---

## 6. Architectural Impact Map (Reference Only — Zero Schema Migration)

| Layer / File | Expected Responsibility |
|---|---|
| `app/.../ui/timer/WorkoutTimer.kt` | Add `WorkoutWarmupDefaults`, `TimerQueueAnchor` (`Warmup` / `Block(index)`), and computed `WorkoutTimerConfig.isWarmupStage`. |
| `app/.../ui/timer/WorkoutTimerQueueBuilder.kt` | Add `WARMUP_BLOCK_KEY`, `WARMUP_TITLE`, and pure `buildFromWarmup(entries, warmupDefaults, baseConfig)`. |
| `app/.../data/DataModeManager.kt` | Persist/read `WorkoutWarmupDefaults` in `SharedPreferences("crosstraining-prefs")` with safe factory fallback (`KEY_WORKOUT_WARMUP_DEFAULTS`). |
| `app/.../ui/AppViewModel.kt` | Expose `workoutWarmupDefaults: StateFlow<WorkoutWarmupDefaults>`, `updateWorkoutWarmupDefaults(...)`, and `resetWorkoutWarmupDefaults()`. |
| `app/.../ui/draft/LiveSessionDockResolver.kt` & `AppNavigation.kt` | Pass `queuedBlockKeys` and treat a running Warm-up whose queue references draft blocks as workout-linked (`isTimerLinkedToWorkout`, `shouldStopTimerOnDraftReset`). |
| `app/.../ui/timer/ContinuousTimerUiResolver.kt` | Stage header `"Warm-up • Stage 1 of N"`, bar subtitle `"Cap 15:00 • 1/N"`, and Warm-up boundary TalkBack phrasing. |
| `app/.../ui/components/ContinuousTimerComponents.kt` | Warm-up quick presets (`5 / 10 / 15 / 20 min Cap`) in `TimerModeSetupForm`, Burnished Ochre `"WARM-UP"` active phase styling in `ActiveContinuousTimerCard`. |
| `app/.../ui/components/InSessionTimerSheet.kt` | Accept `showWarmupOption: Boolean`, `initialAnchor: TimerQueueAnchor`, and `warmupDefaults`; render `Start Queue From:` with leading `Warm-up` chip (only when `showWarmupOption == true`), `Transition to Block 1:` chips, and compact `Warm-up Defaults` footer card. |
| `app/.../ui/components/InSessionTimerBar.kt` | Render Burnished Ochre `"Warm-up"` phase badge when `snapshot.activeConfig.isWarmupStage && snapshot.phase == TimerPhase.WORK`. |
| `app/.../ui/screens/SessionEditor.kt` | Gate Warm-up strictly to `Log Session` (`showWarmupOption = !isEditMode`); route Top-Bar Timer to `TimerQueueAnchor.Warmup` when `!isEditMode && warmupDefaults.enabledByDefault == true` (else `Block(0)`); route per-block Timer (including Block 1) to `Block(entryIndex)`. |

---

## 7. Edge Cases & Guardrails

| Edge Case | Required Behavior |
|---|---|
| **Empty `Log Session` (`0` workout blocks)** | Top-Bar Timer icon continues routing to standalone `TimerScreen` (no `InSessionTimerSheet` Warm-up queue). |
| **Historical session edit (`isEditMode == true`) or standalone `TimerScreen`** | `showWarmupOption = false`; Warm-up anchor pill and pre-selection are omitted outside active `Log Session` workouts. |
| **Routine already has a block titled `"Warm-up"` or `"Mobility"`** | Synthetic key `WARMUP_BLOCK_KEY = "__workout_warmup__"` never collides with routine block keys (`availState.uiKey` / `legacy_*`). Both remain uniquely keyed in `LazyRow` and `queuedStages`. |
| **Athlete taps `Reset` or edits Block 1's transition in `NextModeConfigSheet`** | Block 1's `transitionSeconds` and the `Transition to Block 1:` quick chips stay synchronized; setting `0s` transition advances straight from Warm-up completion into Block 1 `WORK`. |
| **Athlete removes all workout blocks from `Upcoming Queue` while Warm-up is anchored** | Warm-up remains playable as a single-stage timer (`START TIMER`), with no trailing transition, finishing cleanly into `TimerPhase.FINISHED`. |
| **Finishing Warm-up early** | Tapping `Next Stage` immediately completes Warm-up and launches the `01:00` (or configured) `TRANSITION` into Block 1 (or finishes if `queuedStages` is empty). |
| **Athlete taps a block card while Warm-up is running** | Prompts `"Replace active timer?"` (`Rebuild Queue` vs `Cancel`); tapping Top-Bar Timer while Warm-up is running opens `InSessionTimerSheet` directly to inspect/control the active timer. |
| **`enabledByDefault == false` saved by user** | Top-Bar Timer opens `InSessionTimerSheet` anchored at `1. <Block 1>`, while the `Warm-up` pill remains at index 0 of `Start Queue From:` for manual 1-tap activation. |
| **Corrupted / missing `SharedPreferences` payload** | `DataModeManager` safely deserializes or returns `WorkoutWarmupDefaults.FACTORY_DEFAULT` (`15m Time Cap`, `60s` transition, `enabledByDefault = true`) with zero crashes. |
| **Discarding `Log Session` draft while Warm-up runs** | `LiveSessionDockResolver.shouldStopTimerOnDraftReset` inspects both `activeConfig.sourceBlockKey` and `queuedStages` keys so the Warm-up + extrapolated queue is stopped cleanly alongside the draft. |

---

## 8. Out of Scope

- Any Room SQLite schema migration or Cloud Firestore security rules / remote preference sync.
- Automatically saving ad-hoc warm-up blocks as logged strength/metcon blocks in `Session History` or `Progress`.
- Per-routine saved warm-up overrides stored inside `DailyRoutine` entities (all defaults are app-level via `DataModeManager` in v1).
- Cooldown stage extrapolation at the end of a workout (athletes can continue appending finishers via `+ Add Stage`).

---

## 9. Verification & Definition of Done (for Future Implementation)

1. **Interactive Mockup Sign-Off:** Review [`workout-warmup-timer-mockup.html`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/docs/draft-requisites/mockups/workout-warmup-timer-mockup.html) across Light, Dark, Light HC, and Dark HC themes, `360dp` compact width, and `1.3x` Dynamic Type.
2. **Android JVM Unit Tests (`.\gradlew.bat testDebugUnitTest --no-daemon`):**
   - `WorkoutTimerQueueBuilderTest`: `buildFromWarmup` default `15m Time Cap` + all `N` blocks `E3MOM`, custom `transitionAfterSeconds` (`0s`, `30s`, `60s`, `120s`), custom modes (`EMOM`, `AMRAP`, `TABATA`), empty entries returning `null`, and `isWarmupStage` uniqueness vs blocks named `"Warm-up"`.
   - `DataModeManagerTest`: persistence, retrieval, and corrupt-JSON fallback of `WorkoutWarmupDefaults` (`enabledByDefault`, mode, durations, reset to `FACTORY_DEFAULT`).
   - `LiveSessionDockResolverTest`: `isTimerLinkedToWorkout` and `shouldStopTimerOnDraftReset` returning `true` during Warm-up when `queuedStages` contains draft block keys, and `false` for unrelated standalone timers.
   - `ContinuousTimerUiResolverTest` & `TimerNotificationFormatterTest`: `"Warm-up • Stage 1 of N"`, `InSessionTimerBar` `Cap 15:00 • 1/N`, and boundary-only TalkBack announcements.
3. **Android Lint & Script Tests:**
   - `.\gradlew.bat lintDebug --no-daemon` passes with `0` errors.
   - `.\scripts\tests\Invoke-ScriptTests.ps1` passes at `100%`.
4. **Pre-Delivery UI Audit:**
   - Verified against [`MASTER.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/MASTER.md), [`pages/routine-timer-queue.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/pages/routine-timer-queue.md), and [`pages/workout-warmup-timer.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/pages/workout-warmup-timer.md).
5. **Changelog & Remote CI:**
   - Update `CHANGELOG.md` under `## [Unreleased]` during implementation PR and ensure all GitHub Actions CI checks pass at `100%` before merge.
