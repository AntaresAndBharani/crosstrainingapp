# Feature Specification: Configurable Default Pre-Workout Warm-up Stage in Workout Timer Queue

**Feature Branch**: `feat/034-workout-warmup-timer`

**Created**: 2026-11-29

**Status**: Approved Specification (Ready for Implementation)

**Input**: User description: "When we are logging a workout and we start the timer, we see 'Start Queue From Block' giving the option to start from each block or exercise. Add by default the option to have a previous warm up for the whole workout (default Time Cap of 15 minutes, configurable), scoped strictly to active Log Session workouts when enabled by default."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Default Pre-Workout Warm-up Queue Generation (Priority: P1)

As an athlete logging an active workout in `Log Session`, I want the workout timer queue to include a pre-workout **Warm-up** stage defaulting to a **15-minute Time Cap** followed by a **1:00 transition** into Block 1 and all subsequent workout blocks, so that my entire training session flows seamlessly from general warm-up through every workout block.

**Why this priority**: This delivers the core end-to-end value requested: athletes immediately start their session timer with a 15-minute warm-up cap that chains directly into Block 1..N without manually running separate timers.

**Independent Test**: Can be fully tested by opening a multi-block workout in `Log Session`, launching the timer queue from the Top-Bar Timer icon with factory defaults, and verifying that Stage 1 is a 15-minute Time Cap named `Warm-up` followed by a 1:00 transition and all workout blocks `1..N`.

**Acceptance Scenarios**:

1. **Given** an active `Log Session` workout with 3 workout blocks (`Front Squat: 6 sets`, `Romanian Deadlift: 4 sets`, `Bulgarian Split Squat: 3 sets`) and factory defaults (`enabled = true`, `15 min Time Cap`, `1:00` transition), **When** the athlete taps the Top-Bar Timer icon with no timer running, **Then** the timer setup sheet opens anchored at `Warm-up` (`Time Cap 15:00 × 1`) with all 3 workout blocks queued after a `01:00` transition into Block 1 (`57:00` total planned duration).
2. **Given** a `Log Session` workout with `0` workout blocks/exercises (empty workout), **When** the athlete taps the Top-Bar Timer icon, **Then** no workout-block Warm-up queue is constructed and the standalone timer view opens instead.
3. **Given** an athlete is viewing or editing a past workout in History (`Edit Session`), **When** the timer sheet is opened, **Then** the pre-workout Warm-up anchor and Warm-up pre-selection are NOT injected.

---

### User Story 2 - Leading `Warm-up` Anchor Pill & One-Tap Skip or Opt-In (Priority: P1)

As an athlete using the timer queue in `Log Session`, I want a dedicated `Warm-up` chip placed at the front of `Start Queue From:` alongside my numbered workout blocks (`1..N`), so that Top-Bar launches default to Warm-up while tapping a specific block card opens at that block, and switching between Warm-up and Block 1 takes a single tap.

**Why this priority**: Preserves fast gym-floor control: athletes can skip Warm-up in one tap or opt in from any card launch without shifting workout block numbering (`1..N`).

**Independent Test**: Can be tested independently by opening the timer sheet from the Top-Bar Timer vs. Block 1 / Block 2 card timer icons, toggling between `Warm-up` and `1. <Block 1>`, and verifying anchor selection, block numbering, and queued stages.

**Acceptance Scenarios**:

1. **Given** an active `Log Session` workout with `>= 1` block, **When** `InSessionTimerSheet` opens from either the Top-Bar or any block card, **Then** `Warm-up` appears as the leading pill in `Start Queue From:` immediately before `1. <Block 1>`, and workout block numbers remain 1-based (`1..N`).
2. **Given** the sheet is anchored on `Warm-up`, **When** the athlete taps `1. <Block 1>`, **Then** Warm-up is omitted from the queue in one tap and Block 1 becomes Stage 1 (`E3MOM × sets`) followed by Blocks `2..N`.
3. **Given** the athlete taps the Timer icon directly on Block 1 or Block 2 on a workout card, **When** the timer sheet opens, **Then** it anchors at that tapped block (`Block 1` or `Block 2`), keeping the `Warm-up` pill visible at the start of the strip for one-tap opt-in.
4. **Given** `Pre-select Warm-up by default` has been turned OFF by the athlete, **When** the athlete taps the Top-Bar Timer icon in future `Log Session` workouts, **Then** the sheet opens anchored on Block 1 by default while still showing the leading `Warm-up` pill for manual selection.

---

### User Story 3 - Configurable Warm-up Mode, Transition & Persistent Defaults (Priority: P2)

As an athlete whose warm-up routine varies (e.g., 10-minute Time Cap, 12-minute EMOM, or 30-second transition to the barbell), I want to configure the Warm-up mode, duration, rounds, and transition time inline and optionally save those Warm-up settings as my default for future `Log Session` workouts.

**Why this priority**: Ensures the default 15-minute Time Cap never locks athletes into one style, while separating quick one-session adjustments from explicit persistent defaults.

**Independent Test**: Can be tested independently by editing Warm-up settings with and without tapping `Save as Default`, toggling `Pre-select Warm-up by default`, restarting/re-opening preferences, and using `Reset (15m Cap)`.

**Acceptance Scenarios**:

1. **Given** `Warm-up` is anchored in the timer setup sheet, **When** the athlete selects modes and parameters, **Then** all 6 timer modes are available, `Time Cap` displays Warm-up presets (`5 min Cap`, `10 min Cap`, `15 min Cap`, `20 min Cap`), and `Transition to Block 1:` quick options (`0s (Direct)`, `30s`, `60s`, `90s`, `2m`) stay synchronized with Block 1's upcoming stage transition.
2. **Given** the athlete changes Warm-up to `10 min Cap` with `30s` transition and starts the timer without tapping `Save as Default`, **When** they start another `Log Session` workout later, **Then** previously saved defaults remain untouched.
3. **Given** the athlete adjusts Warm-up settings (e.g., `10m EMOM` or `30s` transition) and taps `Save as Default`, **When** saved, **Then** Warm-up mode, duration/interval/work/rest, rounds, `Transition to Block 1`, and `Pre-select Warm-up by default` persist across app restarts (leaving prep countdown, audio beeps, and vibration shared with general timer settings), and `Reset (15m Cap)` restores factory defaults.

---

### User Story 4 - Active Warm-up Execution, Early Advance & Context Sync (Priority: P2)

As an athlete actively warming up before heavy sets, I want the active timer card, docked timer bar, notifications, and workout cards to identify Warm-up clearly and let me advance early into the transition toward Block 1 as soon as I am ready.

**Why this priority**: Keeps athletes oriented during warm-up and ensures zero false `"Timer Active"` highlights appear on Block 1 until Block 1 actually starts.

**Independent Test**: Can be tested independently by starting a Warm-up + blocks queue, verifying stage headers, bar subtitles, `Log Session` card badges, and advancing via `Next Stage` into `Transition` and Block 1.

**Acceptance Scenarios**:

1. **Given** a queue anchored on `Warm-up` (`Time Cap 15:00`) + 4 blocks is started, **When** Warm-up is running, **Then** the active timer card displays a `WARM-UP` badge, `Warm-up • Stage 1 of 5` header, counts UP (`00:00` → `15:00`) with `Cap 15:00 • Rem MM:SS`, and shows `Next Stage` as the advance action.
2. **Given** Warm-up is running and the athlete finishes warming up at `08:30`, **When** the athlete taps `Next Stage`, **Then** Warm-up completes immediately and enters the `01:00` (or configured) transition countdown showing `Up Next: <Block 1>`.
3. **Given** Warm-up is minimized to `Log Session`, **When** viewing the workout cards and docked bar, **Then** the docked bar shows a `Warm-up` badge and `Cap 15:00 • 1/5` without stealing keyboard focus, zero workout block cards display `Timer Active` during Warm-up, Block 1 displays `Up Next` during the post-warmup transition, and Block 1 displays `Timer Active` once Block 1 starts.

---

### User Story 5 - Safe Conflict Prompts, Draft Ownership & Reset Controls (Priority: P3)

As an athlete interacting with tabs, workout cards, or draft discard while Warm-up is running, I want accurate workout ownership, non-destructive conflict dialogs, and safe reset choices.

**Why this priority**: Prevents orphaned timers when discarding an active workout draft or accidental loss of an in-progress warm-up queue when tapping another card.

**Independent Test**: Can be tested independently by verifying workout-draft ownership resolution while Warm-up is active with queued draft blocks, tapping Top-Bar vs. another block card during active Warm-up, and tapping Reset.

**Acceptance Scenarios**:

1. **Given** Warm-up is actively running for the current `Log Session` draft, **When** the athlete taps the Top-Bar Timer icon, **Then** the running timer sheet opens directly without a conflict dialog; **When** the athlete taps a workout block card's timer icon, **Then** a confirmation prompt asks whether to replace the active timer and rebuild the queue.
2. **Given** Warm-up is actively running with queued `Log Session` blocks, **When** the athlete navigates to another tab or discards the active workout draft, **Then** the system recognizes the Warm-up queue as belonging to the active workout draft and stops/clears it on confirmed discard.
3. **Given** Warm-up is running with queued blocks and the athlete taps Reset, **When** prompted, **Then** the athlete can choose between restarting only the current stage (preserving the queue) or stopping and clearing the full queue.

---

### Edge Cases

- **Routine block already named `"Warm-up"`**: The pre-workout Warm-up anchor uses a dedicated internal identity that never collides with user-authored workout blocks, so both remain distinct in `Start Queue From:` and the timeline.
- **All workout blocks removed from queue while Warm-up is anchored**: Warm-up transitions gracefully to single-stage mode (`START TIMER`) with no trailing transition and finishes cleanly into `Done!`.
- **Direct (`0s`) transition after Warm-up**: Setting `Transition to Block 1` to `0s (Direct)` bypasses `Transition` and enters Block 1 work immediately upon Warm-up completion or `Next Stage`.
- **Corrupt or missing stored preferences**: Any invalid persisted Warm-up preference falls back cleanly to factory defaults (`enabledByDefault = true`, `Time Cap 15 min`, `60s` transition) without errors.
- **Historical `Edit Session` mode or standalone drawer `Timer`**: Warm-up option and pre-selection are strictly omitted (`Log Session` only).

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: During active `Log Session` workouts with at least one workout block/exercise, the timer setup sheet MUST render a leading `Warm-up` anchor chip before `1. <Block 1>` inside `Start Queue From:`, preserving 1-based numbering (`1..N`) for all workout blocks.
- **FR-002**: Standalone timer access (navigation drawer or empty `Log Session` with `0` blocks) and historical session edit mode MUST NOT inject or pre-select the pre-workout Warm-up stage.
- **FR-003**: Factory defaults for the pre-workout Warm-up MUST be enabled (`Pre-select Warm-up by default = ON`), `Time Cap / For Time`, `15` minutes, `1` round, and `60` seconds transition before Block 1.
- **FR-004**: When `Log Session` has `>= 1` workout block and no timer is actively running, tapping the Top-Bar Timer icon MUST open the timer sheet pre-anchored on `Warm-up` if `Pre-select Warm-up by default` is enabled, or pre-anchored on `1. <Block 1>` if disabled.
- **FR-005**: Tapping the Timer icon directly on any workout block or exercise card `#k` (including Block 1) MUST open the timer sheet anchored on Block `#k`, while keeping the leading `Warm-up` chip available for one-tap opt-in.
- **FR-006**: When `Warm-up` is anchored, the queue builder MUST place Warm-up as Stage 1 and queue every workout block `1..N` (`E3MOM 180s × {sets}`), applying the configured `Transition to Block 1` wait before Block 1 and `60s` transitions before Blocks `2..N`.
- **FR-007**: When `Warm-up` is anchored, the user MUST be able to select any of the 6 supported timer modes, use Warm-up `Time Cap` quick presets (`5 / 10 / 15 / 20 min Cap`), edit durations/rounds, adjust `Transition to Block 1` (`0s (Direct)`, `30s`, `60s`, `90s`, `2m` or custom seconds) bidirectionally synced with Block 1's queued stage, and toggle prep countdown/audio/vibration.
- **FR-008**: Athletes MUST be able to skip Warm-up in one tap by selecting any block chip `1..N` in `Start Queue From:`.
- **FR-009**: Inside the `Warm-up Defaults` panel, athletes MUST be able to toggle `Pre-select Warm-up by default` on/off for future `Log Session` workouts, tap `Save as Default` to persist Warm-up mode, duration/interval/work/rest, rounds, and `Transition to Block 1` across app restarts (leaving prep countdown, audio beeps, and vibration shared with general timer settings), and tap `Reset (15m Cap)` to restore factory defaults.
- **FR-010**: Ad-hoc Warm-up adjustments made before starting a timer MUST NOT overwrite persisted defaults unless the athlete explicitly taps `Save as Default`.
- **FR-011**: During active Warm-up execution, the active timer card, docked timer bar, and notifications MUST identify Warm-up distinctly (Warm-up badge/label, `Warm-up • Stage 1 of N` header, Burnished Ochre non-color-only visual styling across all 4 theme modes), support early advancement via `Next Stage` into the post-warmup transition, and emit boundary-only screen-reader announcements without per-second tick spam.
- **FR-012**: While Warm-up is running, zero workout cards in `Log Session` may display `Timer Active`; during the post-warmup transition, Block 1 MUST display `Up Next`.
- **FR-013**: Session dock arbitration and draft-discard checks MUST treat an active Warm-up timer whose remaining queue references blocks in the active draft as linked to that workout draft so cross-tab docking and draft-discard timer cleanup behave consistently.
- **FR-014**: Tapping Top-Bar Timer while Warm-up runs MUST re-open the active timer sheet without a replacement dialog; tapping a workout card's Timer icon while Warm-up runs MUST prompt for confirmation before replacing and rebuilding the queue.
- **FR-015**: All interactive chips, switches, buttons, and controls MUST satisfy minimum `48dp` touch targets with `>= 8dp` spacing, tabular numeric formatting (`tnum`) on clocks/estimates, material vector icons only (zero emojis), and clean rendering on `360dp` viewports up to `1.3x` font scale.

### Key Entities

- **Workout Warm-up Defaults**: Local user preference object storing whether Warm-up is pre-selected by default on `Log Session` Top-Bar launches (`enabledByDefault`), preferred mode, duration/interval/work/rest parameters, round count, and `Transition to Block 1` seconds.
- **Timer Queue Anchor**: Sealed selection state identifying whether the timer queue starts from the pre-workout `Warm-up` stage or a 0-based workout block index (`Block(index)`).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: In active `Log Session` workouts with `>= 1` block and default settings, opening the Top-Bar Timer requires **1 tap** to review and **1 tap** (`START QUEUE`) to launch a `15:00` Warm-up chained into all workout blocks.
- **SC-002**: Switching between `Warm-up` and Block 1 requires **1 tap** in `Start Queue From:` with zero modal prompts or loss of 1-based block numbering (`1..N`).
- **SC-003**: Toggling `Pre-select Warm-up by default` OFF or saving custom Warm-up defaults persists across cold app restarts with **100% deterministic restoration** (and safe fallback to `15 min Time Cap` + `60s` transition on corrupted data), requiring **0 database schema migrations**.
- **SC-004**: During Warm-up execution, **0%** of workout block cards display false `Timer Active` indicators, and **100%** of post-warmup transitions target Block 1 accurately.
- **SC-005**: All new domain, queue-building, preference persistence, dock-ownership, and UI-formatting paths achieve **100% passing unit tests**, lint checks, and script regression checks with zero horizontal overflow on `360dp` viewports at `1.3x` font scale.

## Assumptions

- General alert and countdown preferences (`3-2-1 Prep Countdown`, `Audio Beeps`, `Vibration`) remain shared via `TimerEngine`'s active config rather than duplicated inside Warm-up-only defaults.
- Local preference persistence in `SharedPreferences` (`DataModeManager`) is sufficient for v1 without cloud profile synchronization or per-routine Warm-up overrides.
- Design tokens and UI specifications defined in [`workout-warmup-timer.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/pages/workout-warmup-timer.md) and [`workout-warmup-timer-mockup.html`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/docs/draft-requisites/mockups/workout-warmup-timer-mockup.html) represent the approved visual target.
