# Requirement Specification: Persistent Remaining-Sets Live Timer Adjustment

- **Status:** Draft Requirement (Approved Discovery — Ready for Refinement / Implementation Planning)
- **Created:** 2026-11-30
- **Target Repository:** `AntaresAndBharani/crosstrainingapp` (Android Jetpack Compose)
- **Design System & Governance References:**
  - [`design-system/crosstraining/MASTER.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/MASTER.md)
  - [`design-system/crosstraining/pages/routine-timer-queue.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/pages/routine-timer-queue.md)
  - [`design-system/crosstraining/pages/remaining-sets-timer-adjustment.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/pages/remaining-sets-timer-adjustment.md)
  - [`.agents/rules/03_compose_ui_standards.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/.agents/rules/03_compose_ui_standards.md)
  - [`.specify/memory/constitution.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/.specify/memory/constitution.md)

---

## 1. Problem Statement & Current Codebase Gaps

When an athlete is logging a workout session in `Log Session` and running an active multi-set block timer (e.g., `E3MOM 180s × 9 sets`), they frequently adapt their target interval pace mid-block based on fatigue, barbell loading changes, or gym floor pacing. For example:
- The athlete starts a block as **E3MOM (`180s` / `03:00`) × 9 sets**.
- During **Set 3**, the athlete increases the upcoming set duration by **`+30s`** (`210s` / `03:30`) using the live adjustment controls in the timer sheet. **Sets 4 through 9** should now all run at **`210s`** (`03:30`), while Set 3 finishes its ongoing countdown unchanged.
- Later, during **Set 6**, the athlete decreases the upcoming set duration by **`-15s`** (`195s` / `03:15`). **Sets 7 through 9** should now run cumulatively at **`195s`** (`03:15`) rather than snapping back to the original `180s` baseline.

Today, the live adjustment engine and UI implement a **single-round one-shot override** for `currentRound + 1` only, which silently discards the athlete's pacing adjustment after a single set completes. Inspection of the current codebase reveals five concrete gaps:

1. **One-Shot Override Consumption in `TimerEngine.advanceToNextWorkRound` ([`TimerEngine.kt#L835-L864`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/timer/TimerEngine.kt#L835-L864)):**
   - When advancing from `R3` to `R4`, `advanceToNextWorkRound` reads `current.nextRoundOverrideSeconds` for `R4` (`210s`) and then unconditionally resets `nextRoundOverrideSeconds = null` and `nextRoundRestOverrideSeconds = null` in the emitted `TimerSnapshot`. When `R4` finishes, `R5..R9` revert to `config.baseWorkDurationSeconds()` (`180s`).
2. **Single-Round Remaining-Time Math in `TimerEngine.calculateTotalSecondsRemaining` ([`TimerEngine.kt#L1103-L1113`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/timer/TimerEngine.kt#L1103-L1113)):**
   - `futureAfter(roundIndex)` applies `nextRoundOverrideSeconds` and `nextRoundRestOverrideSeconds` strictly to `roundIndex + 1` and multiplies the remaining `safeRounds - (roundIndex + 1)` rounds by `config.singleRoundTotalSeconds()`. Adding `+30s` during Set 3 of 9 only increases `Total Remaining` by `+30s` instead of `6 × 30s = +180s`.
3. **Premature Override Purging in `setTotalRounds` & `previousRound` ([`TimerEngine.kt#L216-L261`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/timer/TimerEngine.kt#L216-L261), [`TimerEngine.kt#L565-L590`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/timer/TimerEngine.kt#L565-L590)):**
   - `setTotalRounds` clears `nextRoundOverrideSeconds = null` whenever `totalRounds` shrinks down to `currentRound`, so subsequently adding a round back (`+1` round) loses the athlete's adjusted block pace.
   - `previousRound` resets `nextRoundOverrideSeconds = null` when rewinding to an earlier round within the active block, discarding the adjusted interval pace on rewind.
4. **Misleading Single-Round UI Copy & Inconsistent Duration Formatting ([`ContinuousTimerComponents.kt#L1555-L1591`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/components/ContinuousTimerComponents.kt#L1555-L1591), [`ContinuousTimerComponents.kt#L1837-L1844`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/components/ContinuousTimerComponents.kt#L1837-L1844), [`ContinuousTimerUiResolver.kt#L99-L106`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/timer/ContinuousTimerUiResolver.kt#L99-L106)):**
   - `ActiveContinuousTimerCard` labels the control `"Next Round (R4)"` and `LiveStepperRow` renders `"Custom single-round override"`, contradicting persistent remaining-set behavior.
   - `ContinuousTimerUiResolver.formatDurationChip` switches awkwardly between `"03:00"` (`>= 120 && % 60 == 0`) and `"195s"` / `"210s"` (non-whole minutes `>= 120s`), making cumulative `+15s`/`+30s` adjustments on `E3MOM` harder to scan mid-workout.
5. **Tight Touch Spacing & `360dp` Row Crowding in `LiveStepperRow` ([`ContinuousTimerComponents.kt#L1824-L1908`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/components/ContinuousTimerComponents.kt#L1824-L1908)):**
   - `LiveStepperRow` squeezes label + `-15s` + chip + `+15s` into a single horizontal `Row` with `Arrangement.spacedBy(4.dp)`, violating [`MASTER.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/MASTER.md) `>= 8.dp` target spacing and starving the label text on `360dp` screens at `fontScale >= 1.3f`.

---

## 2. Locked Product & UX Decisions

| Decision Area | Locked Specification |
|---|---|
| **Carry-Forward Block Scope** | Any live adjustment made via the duration stepper or tap-to-type dialog during an active block (`PREP`, `WORK`, or `REST`) applies persistently to **all remaining sets of the current block (`R{c+1} .. totalRounds`)**, not only to `R{c+1}`. |
| **Current Set Immutability** | Modifying remaining-set duration **never alters the active countdown (`roundSecondsRemaining` / `roundTotalSeconds`) of the currently executing set (`R{c}`)** so the active set timer never jumps mid-rep. (For `TABATA` in `WORK` of `R{c}`, `R{c}`'s already-active `activeRoundRestSeconds` finishes at its entered value; the new rest duration takes effect starting at `R{c+1}`.) |
| **Cumulative Adjustments** | Sequential adjustments during the same block operate cumulatively on the **current effective remaining-set duration** (e.g., `180s` -> `+30s` during Set 3 = `210s` for Sets 4–9 -> `-15s` during Set 6 = `195s` for Sets 7–9). |
| **Block-Boundary Isolation** | Live adjustments apply strictly to the **active block/stage** (`TimerEngine.config` / `activeConfig`) and automatically clear (`null`) when the active stage finishes or promotes into the next block in `queuedStages`. Subsequent blocks keep their own queued configurations intact. |
| **Universal Mode & Surface Parity** | Persistent carry-forward applies uniformly across **all multi-round modes** (`EMOM`, `DEATH_BY`, `TABATA` Work & Rest independently, `AMRAP`, `TIME_CAP`, `REST`) on both **`InSessionTimerSheet`** (`Log Session`) and standalone **`TimerScreen`**. Setting `TABATA` remaining rest to `0s` skips `REST` for all remaining sets `R{c+1}..totalRounds`. |
| **Round Add/Remove & Rewind Continuity** | Adding rounds (`+1`) or shrinking rounds (`-1`) preserves the active carry-forward pace override. Rewinding (`previousRound()`) mid-block within the active stage preserves the carry-forward override so the athlete's adjusted pace continues cleanly; rewinding from `FINISHED` clears overrides back to the block's baseline. |
| **Stage Restart vs. Baseline Reset** | `restartCurrentStage()` restarts the active block from Round 1 at its **original configured baseline** (clearing live overrides while preserving `queuedStages`). In-card **`Reset`** buttons restore remaining sets (`R{c+1}..totalRounds`) back to `activeConfig`'s baseline (`03:00`) mid-block without restarting the timer. |
| **Clear Range/Delta UI & 1-Tap Reset** | Replace `"Next Round (R4)"` / `"Custom single-round override"` with an explicit two-tier `LiveStepperRow`: scope label (`"Remaining Sets (R4–R9)"` or `"Remaining Set (R9)"`), signed delta sub-label (`"+30s from 03:00"`, `"-15s from 03:00"`), contextual 1-tap **`Reset`** button, and `>= 8.dp` stepper button spacing. |
| **Duration Chip Formatting** | Update `ContinuousTimerUiResolver.formatDurationChip(seconds)` to render `"0s"` for `0`, `"${s}s"` for `1..119`, and `MM:SS` (`formatClock`) for all durations `>= 120s` (e.g., `180s` -> `"03:00"`, `195s` -> `"03:15"`, `210s` -> `"03:30"`). |
| **Database & Sync Impact** | **Zero Room SQLite schema migration**, **zero Firestore rule/collection changes**, and **zero `DailyRoutine` template mutation** — purely runtime state inside `TimerEngine` / `TimerSnapshot`. |

---

## 3. Pure Domain Models, Engine State Machine & Remaining-Time Math Specification

### 3.1 Immutable Snapshot State ([`WorkoutTimer.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/timer/WorkoutTimer.kt#L194-L213))
Replace single-round override property names cleanly across `WorkoutTimer.kt`, `TimerEngine.kt`, `ContinuousTimerUiResolver.kt`, `ContinuousTimerComponents.kt`, and `ContinuousTimerTest.kt`:

```kotlin
@Immutable
data class TimerSnapshot(
    // ... existing fields unchanged ...
    val activeConfig: WorkoutTimerConfig = WorkoutTimerConfig(), // Immutable original block baseline
    val activeRoundRestSeconds: Int = 0,
    val remainingRoundsDurationOverrideSeconds: Int? = null, // Carry-forward work/interval duration for R(c+1)..totalRounds
    val remainingRoundsRestOverrideSeconds: Int? = null,     // Carry-forward Tabata rest duration for R(c+1)..totalRounds
    val queuedStages: List<QueuedTimerStage> = emptyList(),
    val completedStagesCount: Int = 0
)
```

**Design Invariant:** `TimerEngine.config` / `TimerSnapshot.activeConfig` remains the **immutable initial baseline** of the running block (`180s` for `E3MOM`). Keeping `remainingRoundsDurationOverrideSeconds` and `remainingRoundsRestOverrideSeconds` separate from `activeConfig` allows:
1. Displaying the exact signed baseline delta (`+30s from 03:00`, `195s` = `+15s from 03:00`),
2. Exposing a 1-tap **`Reset`** action back to the initial block configuration (`activeConfig`), and
3. Clearing live overrides cleanly on `restartCurrentStage()`, `previousRound()` from `FINISHED`, and `promoteToConfig()`.

### 3.2 `TimerEngine` Live Adjustment API & State Transitions ([`TimerEngine.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/timer/TimerEngine.kt))

1. **Public Adjustment Methods:**
   - `adjustRemainingRoundsDuration(deltaSeconds: Int)`:
     - Guarded by `canEditRemainingRounds(current)` (`phase in {PREP, WORK, REST} && currentRound < totalRounds`).
     - Computes `baseline = current.remainingRoundsDurationOverrideSeconds ?: config.baseWorkDurationSeconds().coerceAtLeast(5)` and delegates to `setRemainingRoundsDuration(baseline + deltaSeconds)`.
   - `setRemainingRoundsDuration(newSeconds: Int)`:
     - Guarded by `canEditRemainingRounds(current)`.
     - Clamps `clamped = newSeconds.coerceIn(5, 86400)`.
     - Normalizes back to `null` when equal to original baseline: `effectiveOverride = if (clamped == config.baseWorkDurationSeconds()) null else clamped`.
     - Calls `updateOverrides(effectiveOverride, current.remainingRoundsRestOverrideSeconds)`.
   - `adjustRemainingRoundsRestDuration(deltaSeconds: Int)`:
     - Guarded by `canEditRemainingRounds(current) && config.mode == TimerMode.TABATA`.
     - Computes `baseline = current.remainingRoundsRestOverrideSeconds ?: config.baseRestDurationSeconds()` and delegates to `setRemainingRoundsRestDuration(baseline + deltaSeconds)`.
   - `setRemainingRoundsRestDuration(newSeconds: Int)`:
     - Guarded by `canEditRemainingRounds(current) && config.mode == TimerMode.TABATA`.
     - Clamps `clamped = newSeconds.coerceIn(0, 3600)`.
     - Normalizes: `effectiveOverride = if (clamped == config.baseRestDurationSeconds()) null else clamped`.
     - Calls `updateOverrides(current.remainingRoundsDurationOverrideSeconds, effectiveOverride)`.
   - `resetRemainingRoundsDuration()` / `resetRemainingRoundsRestDuration()` / `clearRemainingRoundsOverrides()`:
     - Independent resets for Work vs. Tabata Rest, plus full clear (`null, null`).

2. **Persistent Carry-Forward in `advanceToNextWorkRound`:**
   - When transitioning from `R{c}` to `R{c+1}` (`nextRound = current.currentRound + 1`):
     - `nextWorkSecs = (current.remainingRoundsDurationOverrideSeconds ?: config.baseWorkDurationSeconds()).coerceAtLeast(1)`
     - `nextRestSecs = (current.remainingRoundsRestOverrideSeconds ?: config.baseRestDurationSeconds()).coerceAtLeast(0)`
     - **Persist overrides across all remaining rounds:**
       - Retain `remainingRoundsDurationOverrideSeconds = current.remainingRoundsDurationOverrideSeconds` and `remainingRoundsRestOverrideSeconds = current.remainingRoundsRestOverrideSeconds` in the emitted `TimerSnapshot` (do **NOT** reset to `null`).
       - *Note on final round (`nextRound == totalRounds`):* Retaining the override property in `TimerSnapshot` while on `R{totalRounds}` keeps the block's active pace intact if the athlete immediately taps `+` on `Rounds` to add `R{totalRounds + 1}` (since `canEditRemainingRounds` checks `currentRound < totalRounds`). Once the final round finishes (`handleStageEnd` -> `FINISHED` or `TRANSITION` -> `promoteToConfig`), overrides clear to `null`.

3. **Exact Remaining-Time Calculation (`calculateTotalSecondsRemaining`):**
   - Update `futureAfter(roundIndex: Int)` inside `TimerEngine.Companion.calculateTotalSecondsRemaining`:
     ```kotlin
     fun futureAfter(roundIndex: Int): Int {
         if (roundIndex >= safeRounds) return 0
         val remainingCount = (safeRounds - roundIndex).coerceAtLeast(0)
         val perRoundWork = (remainingRoundsDurationOverrideSeconds ?: config.baseWorkDurationSeconds()).coerceAtLeast(0)
         val perRoundRest = if (config.mode == TimerMode.TABATA) {
             (remainingRoundsRestOverrideSeconds ?: config.baseRestDurationSeconds()).coerceAtLeast(0)
         } else {
             0
         }
         return remainingCount * (perRoundWork + perRoundRest)
     }
     ```
   - **Verification on User's E3MOM Scenario (`180s × 9`):**
     - Initially (`R1` at `180s`): `180 + 8 * 180 = 1620s` (`27:00`).
     - During `R3` with `100s` left, athlete adds `+30s` (`210s` override):
       - Remaining rounds `R4..R9` = `6` rounds × `210s` = `1260s`.
       - `totalSecondsRemaining` immediately becomes `100 + 1260 = 1360s` (`+180s` delta).
     - During `R6` with `100s` left, athlete removes `-15s` (`195s` override):
       - Remaining rounds `R7..R9` = `3` rounds × `195s` = `585s`.
       - `totalSecondsRemaining` immediately becomes `100 + 585 = 685s` (`-45s` delta).

4. **Round Edits (`setTotalRounds`), Rewind (`previousRound`), Stage Restart (`restartCurrentStage`), and Boundary Clear:**
   - `setTotalRounds(newTotal)`: Keep `remainingRoundsDurationOverrideSeconds` and `remainingRoundsRestOverrideSeconds` whenever `current.phase != TimerPhase.IDLE` (including when `clampedTotal == current.currentRound`, so shrinking `9 -> 3` and later adding `+1` to `4` continues at `210s` instead of reverting to `180s`).
   - `previousRound()`:
     - When rewinding mid-block (`WORK` or `TABATA REST` within the active stage), apply the active carry-forward duration `(current.remainingRoundsDurationOverrideSeconds ?: config.baseWorkDurationSeconds())` and `(current.remainingRoundsRestOverrideSeconds ?: config.baseRestDurationSeconds())` to the restored round and preserve both overrides in `TimerSnapshot`.
     - When rewinding from `TimerPhase.FINISHED`, restore the final round at the block's original baseline (`null` overrides), matching `FINISHED` completion state.
   - `restartCurrentStage()`: Explicitly resets `remainingRoundsDurationOverrideSeconds = null` and `remainingRoundsRestOverrideSeconds = null` while preserving `queuedStages` and `completedStagesCount`.
   - `handleStageEnd` (`TRANSITION` entry), `promoteToConfig`, `replaceTimerQueue`, `continueFromFinished`, and `resetInternal`: Clear overrides to `null` so Stage `k+1` always starts cleanly with its own configured parameters.

### 3.3 Pure UI State Projection & Formatting ([`ContinuousTimerUiResolver.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/timer/ContinuousTimerUiResolver.kt))

```kotlin
@Immutable
data class LiveAdjustmentUiState(
    val showRoundControls: Boolean = false,
    val canDecrementRounds: Boolean = false,
    val canIncrementRounds: Boolean = false,
    val canEditRemainingRounds: Boolean = false,
    val isLastRound: Boolean = false,
    val nextRoundIndex: Int = 2,
    val totalRounds: Int = 1,
    val remainingRoundsCount: Int = 0,
    val stepSeconds: Int = 15,
    val baseWorkSeconds: Int = 60,
    val effectiveRemainingWorkSeconds: Int = 60,
    val isRemainingWorkCustomized: Boolean = false,
    val workDeltaFromBaseSeconds: Int = 0,
    val showTabataRemainingRestRow: Boolean = false,
    val baseRestSeconds: Int = 0,
    val effectiveRemainingRestSeconds: Int = 0,
    val isRemainingRestCustomized: Boolean = false,
    val restDeltaFromBaseSeconds: Int = 0,
    val lastRoundHint: String? = null
)
```

- `formatRemainingOverrideDelta(deltaSeconds: Int, baseSeconds: Int): String?`:
  - Returns `null` when `deltaSeconds == 0`, otherwise `"${if (deltaSeconds > 0) "+" else ""}${deltaSeconds}s from ${formatDurationChip(baseSeconds)}"` (e.g., `"+30s from 03:00"`, `"+15s from 03:00"`, `"-15s from 03:00"`, `"+5s from 20s"`).
- `formatDurationChip(seconds: Int): String`:
  - `0` -> `"0s"`, `1..119` -> `"${clamped}s"`, `>= 120` -> `formatClock(clamped)`.

### 3.4 Walkthrough State Flow (User's `E3MOM 180s × 9` Example)

```mermaid
flowchart TD
    Start["Start Block 1\nE3MOM 180s (03:00) x 9 sets\nBlock 2 queued: E3MOM 180s x 4"] --> S13["Sets 1-3 execute at 180s (03:00)\nOverride: null"]
    S13 -->|"During Set 3: tap +15s twice (+30s)"| Adj1["Set 3 keeps finishing current countdown\nRemaining Sets R4-R9 set to 210s (03:30)\nDelta label: +30s from 03:00 | Total Rem +180s"]
    Adj1 --> S46["Sets 4, 5, and 6 execute at 210s (03:30)\nOverride persists across round boundaries"]
    S46 -->|"During Set 6: tap -15s"| Adj2["Set 6 keeps finishing current countdown\nRemaining Sets R7-R9 set to 195s (03:15)\nDelta label: +15s from 03:00 | Total Rem -45s"]
    Adj2 --> S79["Sets 7, 8, and 9 execute at 195s (03:15)\nSet 9 shows Last round hint"]
    S79 -->|"Set 9 completes"| Trans["TimerPhase.TRANSITION (01:00)\nOverrides cleared (null)"]
    Trans -->|"Transition completes"| B2["Block 2 starts at its own configured 180s (03:00)"]
```

---

## 4. User Stories & Acceptance Criteria

### US-1: Carry-Forward Duration Adjustment for All Remaining Sets in a Block
**As an** athlete executing a multi-set block timer (e.g., `E3MOM × 9`) while logging my workout,
**I want** any `+` / `-` or typed duration adjustment I make for the upcoming set to persist across **all remaining sets of the current block**,
**So that** I do not have to re-tap `+30s` before every single remaining round when I decide to lengthen or shorten my rest/interval pace.

**Acceptance Criteria:**
- **Given** a running `E3MOM` block configured for `180s` (`03:00`) × `9` rounds and currently in **Round 3** (`roundSecondsRemaining = 100`), **When** the athlete increases the remaining-sets duration by `+30s` (`210s` / `03:30`), **Then**:
  - Round 3's active countdown (`roundSecondsRemaining = 100`, `roundTotalSeconds = 180`) continues uninterrupted.
  - `remainingRoundsDurationOverrideSeconds` equals `210` (`03:30`).
  - `totalSecondsRemaining` updates immediately to `100 + (6 × 210) = 1360s` (`+180s`).
  - As the timer naturally ticks through (or skips) Round 3 -> 4 -> 5 -> 6 -> 7 -> 8 -> 9, **every set R4 through R9** launches with `roundSecondsRemaining = 210` and `roundTotalSeconds = 210`.

---

### US-2: Cumulative Sequential Adjustments & Reverting to Original Pace
**As an** athlete dynamically tuning my pace multiple times during a long block,
**I want** subsequent adjustments to add onto or subtract from the current remaining-sets duration—and be able to revert cleanly to the original configured pace,
**So that** progressive pacing changes (`+30s` early, `-15s` later) work predictably without snapping back to Round 1's interval.

**Acceptance Criteria:**
- **Given** the block from US-1 is now executing **Round 6** at `210s` (`remainingRoundsDurationOverrideSeconds = 210`), **When** the athlete taps `-15s`, **Then**:
  - Round 6 finishes its current `210s` countdown unchanged.
  - `remainingRoundsDurationOverrideSeconds` updates cumulatively to `195` (`03:15`).
  - `totalSecondsRemaining` adjusts by `3 × (-15s) = -45s`.
  - **Sets 7, 8, and 9** all run at `195s` (`03:15`).
- **Given** `remainingRoundsDurationOverrideSeconds` is customized (`210s` vs base `180s`), **When** the athlete either steps back to `180s`, enters `180` in `DurationTapToTypeDialog`, or taps the row's **`Reset`** button, **Then** `remainingRoundsDurationOverrideSeconds` normalizes to `null`, the delta sub-label and `Reset` button hide, and all remaining sets revert to `180s` (`03:00`).

---

### US-3: Mode Parity (`TABATA`, `DEATH_BY`, Multi-Round Modes) & Block-Boundary Isolation
**As an** athlete running Tabata intervals or multi-block queued sessions (`Block 1 → Transition → Block 2`),
**I want** persistent remaining-set adjustments to work independently for Tabata Work and Rest and never bleed into subsequent queued blocks,
**So that** each workout block runs at its intended pace while multi-stage transitions stay accurate.

**Acceptance Criteria:**
- **Given** a `TABATA` block (`20s` work / `10s` rest × `8` rounds) in Round 2, **When** the athlete changes Remaining Work to `30s` and Remaining Rest to `15s`, **Then** Rounds `3..8` all execute `30s` Work / `15s` Rest; tapping `Reset` on Rest restores Rest to `10s` while leaving Remaining Work at `30s`.
- **Given** `TABATA` Remaining Rest is adjusted down to `0s` during Round 2, **Then** `REST` phases are skipped directly (`WORK R3 → WORK R4 → ... → R8`) for all remaining rounds `3..8`.
- **Given** a multi-block queue (`Block 1: E3MOM 180s × 4` -> `60s Transition` -> `Block 2: E3MOM 180s × 4`), **When** the athlete adjusts Block 1 remaining sets to `210s` during Round 2, **Then** `totalSecondsRemaining` adds `+60s` (`2 × 30s`) for Block 1's remaining rounds `R3..R4` while Block 2 stays `4 × 180s`; once Block 1 finishes and transitions into Block 2, `remainingRoundsDurationOverrideSeconds` is `null` and Block 2 runs at `180s`.

---

### US-4: Mid-Block Round Edits, Rewind (`previousRound`), and Stage Restart Continuity
**As an** athlete adding or removing sets mid-block or rewinding an accidentally skipped round,
**I want** my adjusted block interval pace to remain active when adding/removing rounds or rewinding mid-block—and reset cleanly if I restart the block from Round 1,
**So that** live pacing never gets wiped accidentally by round count changes.

**Acceptance Criteria:**
- **Given** an `EMOM` block (`180s × 5`) running Round 3 with an active `210s` override, **When** the athlete increases `Total Rounds` (`5 -> 7`), **Then** newly added Rounds `6` and `7` inherit `210s` (`totalSecondsRemaining` increases by `2 × 210 = 420s`).
- **Given** the block is on Round 5 of 5 (where `Round 5` is executing at `210s`), **When** the athlete taps `+` on `Rounds` to add Round 6, **Then** `remainingRoundsDurationOverrideSeconds` (`210s`) is still retained and Round 6 defaults to `210s`.
- **Given** Round 3 of 5 is running with an active `210s` override, **When** the athlete shrinks `Total Rounds` down to `3` and immediately taps `+` back to `4`, **Then** Round 4 preserves `210s` instead of reverting to `180s`.
- **Given** Round 4 is running with an active `210s` override, **When** `previousRound()` is invoked (e.g., via `SubBlockInlineTimer`), **Then** Round 3 resumes with `210s` and preserves the `210s` override for Round 4+.
- **Given** a multi-stage block has an active `210s` override and the athlete invokes `restartCurrentStage()`, **Then** Round 1 restarts at the original configured baseline (`180s`, `remainingRoundsDurationOverrideSeconds = null`) while preserving `queuedStages`.

---

### US-5: Clear Remaining-Sets UI Ergonomics, Duration Formatting & Accessibility
**As an** athlete glancing at the timer between heavy sets,
**I want** clear `"Remaining Sets (R4–R9)"` labeling, steady `MM:SS` formatting, generous `>= 48.dp` buttons with `>= 8.dp` gaps, and 1-tap `Reset`,
**So that** I immediately know which sets my change affects and never mis-tap mid-workout.

**Acceptance Criteria:**
- **Given** `InSessionTimerSheet` or `TimerScreen` renders `ActiveContinuousTimerCard` during Round 3 of 9 (`E3MOM 180s`), **Then**:
  - The stepper header reads **`Remaining Sets (R4–R9)`** (or **`Remaining Set (R9)`** during Round 8 of 9).
  - The duration chip displays **`03:00`** (and **`03:30`** after `+30s`, **`03:15`** after `-15s`), never toggling between `03:00` and `210s`.
  - When customized, the header displays the signed baseline delta (`"+30s from 03:00"` / `"+15s from 03:00"` / `"-15s from 03:00"`), the duration chip highlights with `primaryContainer` + `1.dp` `primary` border, and a `>= 48.dp` **`Reset`** button appears.
  - All `-step`, chip, `+step` controls have `>= 48.dp` touch height and `>= 8.dp` horizontal spacing, with zero text clipping or wrapping on `360dp` viewports up to `fontScale = 1.3f` across all 4 `AppThemeMode`s.
  - Stepper buttons at min/max domain bounds (`5s` / `0s` / `86400s` / `3600s`) expose native disabled state (`enabled = false`).
  - Tapping the duration chip opens `DurationTapToTypeDialog` titled `"Remaining Sets (R4–R9)"` with explicit copy (`"Applies to remaining sets R4–R9 (current set R3 continues unchanged). Minimum 5s."`) and a live `MM:SS` preview for inputs `>= 60s`.

---

## 5. UI/UX, Design System & Accessibility Requirements

All UI implementation MUST comply with [`MASTER.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/MASTER.md), [`pages/routine-timer-queue.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/pages/routine-timer-queue.md), and [`pages/remaining-sets-timer-adjustment.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/pages/remaining-sets-timer-adjustment.md):

1. **Two-Tier `LiveStepperRow` Layout & `>= 8.dp` Spacing:** Replace the cramped single-line `4.dp`-spaced row with Tier 1 (scope label + signed baseline delta + contextual `Reset` `TextButton`) and Tier 2 (`-step` / duration chip / `+step` across full card width with `Arrangement.spacedBy(8.dp)` and `defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)`).
2. **4-Theme Tokens & Non-Color Redundancy:** Use `MaterialTheme.colorScheme.primaryContainer` / `onPrimaryContainer` / `primary` border when customized and `surfaceVariant` / `onSurface` when default across `DARK`, `LIGHT`, `DARK_HIGH_CONTRAST`, and `LIGHT_HIGH_CONTRAST`. Always pair tint with range (`R4–R9`), signed delta text (`+30s from 03:00`), and `Reset`.
3. **Tabular Numerals & Material Typography:** Apply `fontFeatureSettings = "tnum"` on every range label, delta string, `-step`/`+step` label, duration chip, and `DurationTapToTypeDialog` preview using `MaterialTheme.typography.*` scale tokens (never hardcoded hex colors or arbitrary pixel text sizes).
4. **360dp & Dynamic Type (`1.3x` – `2.0x`):** Keep `-step`, duration chip, and `+step` single-line (`maxLines = 1, softWrap = false`) inside weighted full-width columns while allowing the Tier 1 label to wrap cleanly up to `2` lines on narrow phones or large fonts.
5. **Accessibility Semantics & Polite Feedback:** Expose descriptive `contentDescription` on `-step`, duration chip, `+step`, and `Reset`; mark boundary-disabled pills with `enabled = false`; emit `LiveRegionMode.Polite` confirmation strictly on explicit user adjustments (never on 1Hz countdown ticks).

---

## 6. Architectural Impact Map (Reference Only — Zero Schema Migration)

| Layer / File | Expected Responsibility |
|---|---|
| `app/.../ui/timer/WorkoutTimer.kt` | Rename `TimerSnapshot.nextRoundOverrideSeconds` & `nextRoundRestOverrideSeconds` to `remainingRoundsDurationOverrideSeconds` & `remainingRoundsRestOverrideSeconds` on the `@Immutable` snapshot model. |
| `app/.../ui/timer/TimerEngine.kt` | Implement `adjustRemainingRoundsDuration`, `setRemainingRoundsDuration`, `adjustRemainingRoundsRestDuration`, `setRemainingRoundsRestDuration`, `resetRemainingRoundsDuration`, `resetRemainingRoundsRestDuration`, and `clearRemainingRoundsOverrides`; retain overrides across `advanceToNextWorkRound`, `setTotalRounds`, and mid-block `previousRound`; clear overrides on `restartCurrentStage`, `FINISHED` rewind, and stage promotion/end; update `calculateTotalSecondsRemaining` (`futureAfter`) to apply override duration to all `safeRounds - roundIndex` remaining sets. |
| `app/.../ui/timer/ContinuousTimerUiResolver.kt` | Expand `@Immutable LiveAdjustmentUiState` with remaining-set range (`nextRoundIndex..totalRounds`), base vs. effective seconds, and delta; update `formatDurationChip` (`>= 120s` -> `MM:SS`); add `formatRemainingOverrideDelta`. |
| `app/.../ui/components/ContinuousTimerComponents.kt` | Refactor `LiveStepperRow` into a two-tier `>= 8.dp`-spaced control with contextual 1-tap `Reset` and native boundary `enabled` states; update `ActiveContinuousTimerCard` wiring & `LiveRegionMode.Polite` confirmation; enhance `DurationTapToTypeDialog` with optional scope helper text and live `MM:SS` preview. |
| `app/.../ui/components/InSessionTimerBar.kt`, `SubBlockInlineTimer.kt`, `TimerNotificationFormatter.kt`, `InSessionTimerSheet.kt`, `TimerScreen.kt` | No direct contract changes required — all surfaces observe `TimerEngine.snapshot` and automatically reflect updated `roundTotalSeconds`, `roundSecondsRemaining`, `totalSecondsRemaining`, and persistent round progression. |
| `app/src/test/.../ui/timer/ContinuousTimerTest.kt` & `TimerEngineTest.kt` | Update Group 4, Group 5, and Group 7 tests for carry-forward semantics and `formatDurationChip`; add explicit tests for the `E3MOM 180s × 9` (`+30s` at R3, `-15s` at R6) scenario, Tabata Work/Rest carry-forward + `0s` rest skip + independent resets, queued Stage 2 isolation, `setTotalRounds` shrink/re-expand, mid-block `previousRound`, and `restartCurrentStage`. |

---

## 7. Edge Cases & Guardrails

| Edge Case | Required Behavior |
|---|---|
| **Last Round (`currentRound == totalRounds`)** | `canEditRemainingRounds = false`; `LiveStepperRow` hides and displays `"Last round — tap + on Rounds to add R{N+1}"`. If the athlete then taps `+` on `Rounds` to add `R{N+1}`, any prior carry-forward override from earlier in this block remains active on `R{N+1}` (starting from that adjusted pace instead of reverting silently). |
| **Shrinking `totalRounds` down to `currentRound`, then adding a round back** | `setTotalRounds` preserves `remainingRoundsDurationOverrideSeconds` and `remainingRoundsRestOverrideSeconds` while `phase != TimerPhase.IDLE`; re-expanding `totalRounds` restores the athlete's adjusted block pace. |
| **Adjusting during `TimerPhase.PREP`** | Allowed when `totalRounds > 1` (`currentRound = 1 < totalRounds`). Applies to `R2..totalRounds`, while `PREP` countdown and Round 1 keep their initial configured lengths. (On single-round blocks `totalRounds == 1`, `currentRound == totalRounds` hides the remaining-sets stepper cleanly.) |
| **Adjusting back to exact original baseline (`210s -> 180s`)** | `setRemainingRoundsDuration` normalizes `remainingRoundsDurationOverrideSeconds` to `null` whenever `clamped == config.baseWorkDurationSeconds()`, hiding the delta label and `Reset` button cleanly. |
| **Domain Clamps (`5s` / `0s` / `86400s` / `3600s`)** | Work duration clamps to `[5, 86400]`; Tabata rest duration clamps to `[0, 3600]`. `-step` / `+step` buttons become `enabled = false` when already at the floor/ceiling so controls never look tappable while doing nothing. |
| **Tabata `0s` Remaining Rest** | Setting remaining rest to `0s` during Round `c` skips `TimerPhase.REST` across **every** remaining round `c+1 .. totalRounds`. Re-increasing remaining rest above `0s` restores `REST` for subsequent rounds. |
| **Tabata Independent Work vs. Rest Reset** | Tapping `Reset` on `Remaining Work` clears only `remainingRoundsDurationOverrideSeconds`; tapping `Reset` on `Remaining Rest` clears only `remainingRoundsRestOverrideSeconds`. |
| **Rewinding (`previousRound()`)** | Mid-block rewind (`R4 -> R3` or `TABATA REST -> WORK`) preserves the active carry-forward override so the athlete's live block pace continues uninterrupted; rewinding from `TimerPhase.FINISHED` restores the last round at `activeConfig` baseline (`null` overrides). |
| **Restarting Active Stage (`restartCurrentStage()`)** | Clears live carry-forward overrides back to the original block configuration (`180s`) while keeping `queuedStages` and `completedStagesCount` intact. |
| **Next Queued Block (`queuedStages`)** | Carry-forward overrides strictly govern the active block (`activeConfig`) and are cleared at `TRANSITION` / stage promotion; Block 2 begins at its own queued `WorkoutTimerConfig`. |
| **Foreground Notification & `InSessionTimerBar`** | `TimerNotificationFormatter` and `InSessionTimerBar` continue displaying accurate `roundSecondsRemaining` and updated `totalSecondsRemaining` automatically without stealing keyboard focus in `Log Session`. |

---

## 8. Out of Scope

- Modifying the **currently executing set's** remaining countdown (`roundSecondsRemaining` of `R{c}`) via the Remaining Sets stepper.
- Mutating subsequent queued blocks (`queuedStages`) when adjusting the active block's remaining sets (later queued blocks remain editable individually via `NextModeConfigSheet`).
- Persisting ad-hoc mid-workout live pace changes back into saved `DailyRoutine` / `AvailableBlock` templates or workout history schemas.
- Any Room SQLite database migration or Cloud Firestore security rules / collection changes.
- Adding a UI toggle between "next round only" and "all remaining sets" (persistent remaining-sets carry-forward is the unified behavior).

---

## 9. Verification & Definition of Done (for Future Implementation)

1. **Android JVM Unit Tests (`.\gradlew.bat testDebugUnitTest --no-daemon`):**
   - `ContinuousTimerTest`:
     - Exact user scenario (`E3MOM 180s × 9`): Set 3 `+30s` -> Sets `4..9` execute `210s` (`totalSecondsRemaining` updates by `+180s`); Set 6 `-15s` -> Sets `7..9` execute `195s` (`totalSecondsRemaining` updates by `-45s`).
     - Tabata carry-forward (`WORK` + `REST` independent overrides, `0s` rest skip across `R2..R4`, independent Work vs. Rest resets).
     - Multi-stage queue boundary isolation (`Block 1` override does not leak into `Block 2`).
     - `setTotalRounds` expand/shrink + last-round `+1` retention, `previousRound` mid-block retention vs. `FINISHED` baseline reset, and `restartCurrentStage` clearing overrides while preserving queue.
     - `ContinuousTimerUiResolver`: `formatDurationChip` (`0s`, `60s`, `90s`, `120s -> 02:00`, `195s -> 03:15`, `210s -> 03:30`), `formatRemainingOverrideDelta`, and `LiveAdjustmentUiState` ranges (`R4–R9`, `R9`, `lastRoundHint`).
   - `TimerEngineTest`: Verify `previousRound` continuity with and without overrides across `EMOM`, `TABATA`, and `DEATH_BY`.
2. **Android Lint & Script Regression Tests:**
   - `.\gradlew.bat lintDebug --no-daemon` passes with `0` errors.
   - `.\scripts\tests\Invoke-ScriptTests.ps1` passes at `100%`.
3. **Pre-Delivery UI Audit:**
   - Verified against [`MASTER.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/MASTER.md), [`pages/routine-timer-queue.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/pages/routine-timer-queue.md), and [`pages/remaining-sets-timer-adjustment.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/pages/remaining-sets-timer-adjustment.md) across all 4 `AppThemeMode`s, `360dp` compact width, and `fontScale = 1.3f`.
4. **Changelog & Remote CI:**
   - Update `CHANGELOG.md` under `## [Unreleased]` during implementation PR and ensure all GitHub Actions CI checks pass at `100%` prior to merge.
