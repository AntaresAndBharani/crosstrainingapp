# Feature Specification: Persistent Remaining-Sets Live Timer Adjustment

**Feature Branch**: `feat/035-remaining-sets-timer-adjustment`

**Created**: 2026-11-30

**Status**: Approved Specification (Ready for Implementation)

**Input**: User description: "When logging a workout session and adjusting the duration for the upcoming set in an active multi-set block timer (e.g., E3MOM x 9 sets: adding +30s during set 3 makes all remaining sets run every 210s instead of 180s; removing 15s during set 6 makes remaining sets 15s shorter at 195s), carry the change forward cumulatively across all remaining sets of the active block, with clear remaining-sets UI/UX and zero leakage into subsequent blocks."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Carry-Forward Duration Adjustment Across All Remaining Sets (Priority: P1)

As an athlete executing a multi-set interval block (such as E3MOM × 9 sets) while logging a workout session, I want any time increase or decrease I make for the upcoming set to apply persistently across **all remaining sets of the current block**, so that I do not have to re-enter the same adjustment before every remaining round when I adjust my rest or interval pace.

**Why this priority**: This delivers the core behavioral fix requested by the user: changing the upcoming interval once during Set 3 immediately configures Sets 4 through 9 to run at the updated pace while letting Set 3 finish its current countdown undisturbed.

**Independent Test**: Can be fully tested by starting a 9-round 180-second interval block, adding 30 seconds during Round 3, verifying Round 3 finishes uninterrupted while total remaining workout time increases by 180 seconds (6 remaining sets × 30 seconds), and advancing through Rounds 4–9 to confirm every remaining round starts at 210 seconds.

**Acceptance Scenarios**:

1. **Given** an active 9-round interval block configured at 180 seconds (`03:00`) per set currently executing Round 3 with 100 seconds left, **When** the athlete increases the upcoming set duration by `+30s` (`210s` / `03:30`), **Then** Round 3 continues its active countdown without interruption (`100s` remaining out of `180s`), and total remaining block time immediately reflects the `+30s` increase across all 6 remaining rounds (`100 + 6 × 210 = 1360s`).
2. **Given** the adjustment from Scenario 1 is active, **When** Round 3 completes and the timer advances sequentially through Rounds 4, 5, 6, 7, 8, and 9, **Then** every single round from Round 4 through Round 9 begins with a 210-second (`03:30`) duration.

---

### User Story 2 - Cumulative Sequential Adjustments & One-Tap Reset to Baseline (Priority: P1)

As an athlete adapting my pacing multiple times during a long block, I want subsequent adjustments to accumulate relative to my current remaining-sets duration—and to be able to revert remaining sets back to the block's original configured duration cleanly—so that progressive fatigue adjustments (`+30s` early, `-15s` later) behave predictably without snapping back to Round 1's pace.

**Why this priority**: Real workouts often involve multiple mid-block pacing changes (`+30s` during Set 3, `-15s` during Set 6); failing to accumulate relative to the active adjusted pace would cause unexpected jumps back toward Round 1's baseline.

**Independent Test**: Can be tested independently by adjusting remaining sets from `180s` to `210s` in Round 3, advancing to Round 6, adjusting by `-15s` to `195s`, confirming Sets 7–9 run at `195s`, and verifying both stepping back to `180s` and invoking Reset restore the original `180s` pace.

**Acceptance Scenarios**:

1. **Given** the 9-round block from User Story 1 is currently running Round 6 at `210s`, **When** the athlete subtracts `15s` using the live adjustment control, **Then** Round 6 finishes its current `210s` countdown unchanged, the remaining-sets pace updates cumulatively to `195s` (`03:15`), total remaining time decreases by `45s` (`3 × 15s`), and Rounds 7, 8, and 9 all execute for `195s`.
2. **Given** remaining sets are customized away from the block's original configured duration (`210s` vs. `180s` baseline), **When** the athlete either steps/types back to `180s` or triggers the inline Reset control, **Then** the custom remaining-sets adjustment clears, the customization indicator hides, and all remaining rounds revert to `180s`.

---

### User Story 3 - Universal Mode Parity & Multi-Block Queue Isolation (Priority: P2)

As an athlete running interval formats with alternating work/rest phases or multi-block workout queues (`Block 1 → Transition → Block 2`), I want persistent remaining-set adjustments to apply across all multi-round timer modes (including independent Work and Rest durations) while resetting cleanly at block boundaries so later blocks in the session queue retain their planned pacing.

**Why this priority**: In-session queues chain multiple blocks automatically; a mid-block pace change during Block 1 must never bleed into Block 2, and interval modes with both work and rest segments need the same carry-forward clarity.

**Independent Test**: Can be tested independently by adjusting Work and Rest (including setting Rest to `0s`) across remaining rounds in an interval workout, and by running a 2-block queued session where Block 1's adjusted remaining sets clear upon entering the inter-block transition and Block 2 starts at its own configured interval.

**Acceptance Scenarios**:

1. **Given** a multi-round interval session with alternating Work (`20s`) and Rest (`10s`) across 8 rounds currently in Round 2, **When** the athlete changes remaining Work to `30s` and remaining Rest to `15s`, **Then** Rounds 3 through 8 all execute `30s` Work and `15s` Rest; resetting Rest restores `10s` Rest while keeping `30s` Work intact.
2. **Given** remaining Rest in an alternating Work/Rest session is reduced to `0s` during Round 2, **When** Round 3 through Round 8 execute, **Then** Rest phases are skipped automatically across every remaining round until Rest is increased above `0s` or reset.
3. **Given** a multi-block queued workout (`Block 1: 180s × 4` followed by `60s` transition and `Block 2: 180s × 4`), **When** the athlete sets Block 1 remaining sets to `210s` during Round 2, **Then** total remaining time adds `+60s` (`2 × 30s`) strictly for Block 1's Rounds 3–4 while Block 2 remains `4 × 180s`, and when Block 1 finishes and transitions into Block 2, Block 2 starts cleanly at `180s`.

---

### User Story 4 - Round Count Edits, Rewind & Stage Restart Continuity (Priority: P2)

As an athlete adding or removing rounds mid-block, rewinding a round, or restarting the current block from Round 1, I want the timer to preserve my adjusted remaining-sets pace during mid-block round edits or rewinds, while restoring the block's original baseline if I explicitly restart the stage.

**Why this priority**: Athletes frequently add an extra set (`+1` round) on the final round or adjust total rounds mid-block; silently wiping their adjusted pace during round edits or rewinds creates frustrating regressions.

**Independent Test**: Can be tested independently by verifying round addition/shrink-then-expand retains the active remaining-set adjustment, mid-block rewind retains the adjusted pace, rewind from finished restores original baseline, and stage restart restores original baseline while preserving the upcoming stage queue.

**Acceptance Scenarios**:

1. **Given** a 5-round block executing Round 3 with remaining sets adjusted to `210s`, **When** the athlete increases total rounds from `5` to `7`, **Then** Rounds 6 and 7 also inherit `210s` (`+420s` added to remaining time).
2. **Given** a block executing its final round (`Round 5 of 5`) at an adjusted pace of `210s`, **When** the athlete taps `+` to add Round 6, **Then** Round 6 inherits the active `210s` pace instead of reverting to `180s`.
3. **Given** Round 3 of 5 is running with a `210s` remaining-sets adjustment, **When** the athlete reduces total rounds to `3` and immediately taps `+` back to `4`, **Then** Round 4 preserves `210s`.
4. **Given** Round 4 is running with a `210s` remaining-sets adjustment, **When** the athlete rewinds to Round 3 mid-block, **Then** Round 3 resumes at `210s` and Round 4+ continue at `210s`; **When** the athlete rewinds from `Done!` after completing the block, **Then** the restored final round uses the block's original baseline (`180s`).
5. **Given** a multi-block queued session has a live adjustment on the current block, **When** the athlete restarts the current block from Round 1, **Then** Round 1 restarts at the block's original configured duration (`180s`) while retaining all upcoming queued blocks.

---

### User Story 5 - Clear Remaining-Sets Controls, Formatting & Accessibility (Priority: P3)

As an athlete glancing at the workout timer between heavy sets on a mobile phone, I want explicit remaining-sets range labels, consistent `MM:SS` duration formatting, accessible `48dp`-minimum controls with generous spacing, signed baseline delta indicators, and one-tap Reset, so that I always know which sets will change and never mis-tap while fatigued.

**Why this priority**: Clear visual scoping (`Remaining Sets (R4–R9)` vs. misleading `Next Round (R4)`), steady `MM:SS` formatting (`03:00` → `03:30` → `03:15`), and ergonomic touch targets eliminate user confusion and accidental mis-taps in the gym.

**Independent Test**: Can be tested independently by verifying resolved UI state labels (`Remaining Sets (R4–R9)`, `Remaining Set (R9)`, signed baseline delta strings, consistent `03:15` / `03:30` chip formatting), `48dp` target sizing with `>= 8dp` gaps across compact `360dp` viewports up to `1.3x` font scale, 4-theme contrast compliance, and screen-reader announcements on live adjustments.

**Acceptance Scenarios**:

1. **Given** an active 9-round `180s` block in Round 3, **When** viewing the live adjustment row, **Then** the header reads `Remaining Sets (R4–R9)` (or `Remaining Set (R9)` during Round 8), the chip displays `03:00`, and all `-step`, duration chip, and `+step` targets have at least `48dp` touch height separated by at least `8dp` horizontal spacing.
2. **Given** the athlete adjusts remaining sets to `210s` (`+30s`) and later to `195s` (`-15s`), **Then** the duration chip displays `03:30` and `03:15` consistently (without flipping to raw seconds like `210s` or `195s`), a signed baseline delta indicator (`+30s from 03:00`, then `+15s from 03:00`) appears alongside a one-tap `Reset` action, and the customized chip uses distinct themed container/border emphasis paired with non-color text indicators across all 4 theme modes.
3. **Given** the remaining-sets duration is at a minimum or maximum clamp (`5s` work floor or `0s` rest floor), **Then** the `-step` or `+step` button presents a clear disabled state (`enabled = false`), and tapping the duration chip opens a direct numeric entry dialog clearly stating the affected set range (`Remaining Sets (R4–R9)` — current set unchanged) with a live `MM:SS` preview for values `>= 60s`.
4. **Given** an athlete adjusts remaining sets while a screen reader is active, **Then** a concise polite status update announces the updated range and duration without stealing focus or announcing per-second countdown ticks.

---

### Edge Cases

- **Last Round (`currentRound == totalRounds`)**: No remaining sets exist in the current block, so the remaining-sets adjustment stepper hides and displays a hint (`Last round — tap + on Rounds to add R{N+1}`); adding a new round immediately retains any carry-forward pace established earlier in the block.
- **Adjusting during Prep Countdown (`Get Ready!`)**: When `totalRounds > 1`, adjusting during Prep configures Sets `2..totalRounds` while Prep and Set 1 run at their initial configured durations; when `totalRounds == 1`, no remaining sets exist so the stepper remains hidden.
- **Adjusting back to original baseline (`210s → 180s`)**: Stepping or typing the duration back to the block's initial baseline automatically clears the override, hiding the delta label and `Reset` button.
- **Minimum & maximum duration clamps**: Work/interval remaining durations clamp to `[5s, 86400s]`; alternating Rest and Transition durations clamp to `[0s, 3600s]`.
- **Standalone Timer vs. In-Session Timer**: Both the in-session timer sheet (during `Log Session`) and standalone `Workout Timers` screen share the same live timer engine and adjustment controls, so behavior is identical on both surfaces.
- **Docked Bar & Foreground Notification Continuity**: Total remaining time displayed on the docked in-session timer bar and foreground lock-screen notification updates immediately to match the adjusted remaining sets without stealing input focus from logged weight/rep fields.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: During an active multi-round timer stage (`PREP`, `WORK`, or `REST` where `currentRound < totalRounds`), adjusting the remaining-sets work/interval duration (via `-step`, `+step`, or numeric dialog) MUST apply persistently to **all remaining sets (`currentRound + 1 .. totalRounds`)** of the current block rather than only the single next set.
- **FR-002**: During an active alternating Work/Rest stage (`TABATA` where `currentRound < totalRounds`), adjusting remaining Rest duration MUST apply persistently to **all remaining sets (`currentRound + 1 .. totalRounds`)** independently of the remaining Work duration.
- **FR-003**: Adjusting remaining-set durations MUST NOT modify the ongoing countdown or total duration of the currently active set (`currentRound`) or the current set's already-active rest interval.
- **FR-004**: Sequential adjustments within the same block MUST accumulate relative to the current effective remaining-set duration rather than reverting to the block's initial configured baseline between sets or edits.
- **FR-005**: When an adjusted duration equals the block's original configured baseline, or when the athlete triggers an explicit one-tap Reset control for Work or Rest, the system MUST clear that axis's override and revert remaining sets on that axis to the block's original configured duration without altering the other axis.
- **FR-006**: Total remaining workout time calculations MUST reflect the persisted remaining-set work and rest durations across every remaining round of the active block (`safeRounds - currentRound`) plus all untouched subsequent queued blocks and transitions.
- **FR-007**: Live remaining-set overrides MUST apply strictly to the active block/stage and MUST automatically clear when entering an inter-block transition, promoting the next queued block, completing the stage, or restarting the current stage from Round 1.
- **FR-008**: Adding or reducing `totalRounds` mid-block and rewinding mid-block (`previousRound` within an active stage) MUST preserve the active block's carry-forward remaining-set pace; rewinding from a finished stage (`Done!`) MUST restore the final round at the block's original baseline.
- **FR-009**: Setting remaining Rest duration to `0s` in alternating Work/Rest mode MUST skip `REST` phases across all remaining sets (`currentRound + 1 .. totalRounds`) until raised above `0s` or reset.
- **FR-010**: The live adjustment row MUST clearly label the affected round range (`Remaining Sets (R4–R9)` / `Remaining Set (R9)` / `Remaining Work (...)` / `Remaining Rest (...)`), display signed baseline deltas (`+30s from 03:00`, `-15s from 03:00`), expose a contextual one-tap `Reset` button when customized, and format all chip durations `>= 120s` consistently as `MM:SS` (`03:15`, `03:30`).
- **FR-011**: The direct numeric entry dialog for remaining-set durations MUST state the target round range and note that the active set continues unchanged, while displaying a live `MM:SS` preview for values `>= 60s`.
- **FR-012**: All live stepper controls MUST provide minimum `48dp` interactive targets separated by at least `8dp` horizontal spacing, tabular numeric formatting (`tnum`), disabled button states at min/max domain bounds, 4-theme parity with non-color-only state cues, clean `360dp` layout up to `1.3x` font scale, and polite boundary-only screen-reader confirmation on user adjustments without per-second tick announcements.

### Key Entities

- **Active Block Baseline**: Immutable starting configuration of the currently executing workout block (`WorkoutTimerConfig`), preserved throughout execution so signed deltas and 1-tap Reset always have an exact reference point.
- **Remaining-Sets Carry-Forward Overrides**: Runtime state on the active timer snapshot (`remainingRoundsDurationOverrideSeconds`, `remainingRoundsRestOverrideSeconds`) storing any athlete-adjusted work or rest duration applied across all remaining sets `R{c+1}..totalRounds` of the active block until block completion, restart, or reset.
- **Live Adjustment UI Projection**: Immutable presentation model (`LiveAdjustmentUiState`) mapping active round index, total rounds, base vs. effective remaining work/rest durations, signed baseline deltas, affected round range (`R4–R9`), and boundary enablement for rendering.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: In a 9-set `180s` block, a single `+30s` adjustment during Set 3 causes **100%** of remaining Sets `4..9` (6 of 6 sets) to run at `210s` (`03:30`), and a subsequent `-15s` adjustment during Set 6 causes **100%** of remaining Sets `7..9` (3 of 3 sets) to run at `195s` (`03:15`), with zero manual re-entry between sets.
- **SC-002**: Total remaining time updates instantaneously (`0` ticks lag) by the exact aggregate delta (`remainingSetsCount × perSetDelta`) upon every stepper tap, numeric dialog confirmation, or Reset tap.
- **SC-003**: **0%** of mid-block pacing adjustments leak into subsequent blocks in a multi-stage queue or persist after explicitly restarting a block from Round 1.
- **SC-004**: **100%** of live adjustment controls satisfy `>= 48dp` touch target height and `>= 8dp` adjacent spacing with zero text clipping or button overlap on `360dp` viewports up to `1.3x` font scale across all 4 theme modes.
- **SC-005**: All updated and new unit tests covering carry-forward pacing, cumulative edits, Tabata/multi-block isolation, round/rewind/restart retention, UI formatting/state resolution, Android lint, and PowerShell script regression checks pass at **100%**.

## Assumptions

- Applying live adjustments to all remaining sets of the active block replaces the previous single-round (`R{c+1}`-only) behavior everywhere rather than introducing an extra mode toggle, keeping in-workout gym interactions fast and unambiguous.
- Ad-hoc live pace adjustments made during a workout remain runtime-only and do not alter saved routine templates, Room SQLite tables, or Cloud Firestore collections.
- Approved UI/UX design tokens and visual specs are documented in [`design-system/crosstraining/pages/remaining-sets-timer-adjustment.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/pages/remaining-sets-timer-adjustment.md).
