---

description: "Actionable, dependency-ordered tasks for Persistent Remaining-Sets Live Timer Adjustment (SPEC-035)"
---

# Tasks: Persistent Remaining-Sets Live Timer Adjustment

**Input**: Design documents from `/specs/035-remaining-sets-timer-adjustment/`
**Prerequisites**: `plan.md`, `spec.md`, `research.md`, `data-model.md`, `contracts/remaining-sets-timer-adjustment-contract.md`

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies on incomplete tasks)
- **[Story]**: Maps task to User Story (`US1`..`US5`)

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Verify branch, Spec-Kit configuration, and clean baseline

- [X] T001 Initialize `feat/035-remaining-sets-timer-adjustment` branch from `origin/main` and configure `.specify/feature.json` for `specs/035-remaining-sets-timer-adjustment`

---

## Phase 2: Foundational (Core Runtime Snapshot Model)

**Purpose**: Rename and define carry-forward override fields on the immutable timer snapshot model

- [X] T002 Rename `TimerSnapshot.nextRoundOverrideSeconds` and `TimerSnapshot.nextRoundRestOverrideSeconds` to `remainingRoundsDurationOverrideSeconds: Int? = null` and `remainingRoundsRestOverrideSeconds: Int? = null` in `app/src/main/java/com/fractanomics/crosstraining/ui/timer/WorkoutTimer.kt`

**Checkpoint**: Foundational `TimerSnapshot` carry-forward properties ready for `TimerEngine`, `ContinuousTimerUiResolver`, and `ContinuousTimerComponents`

---

## Phase 3: User Story 1 - Carry-Forward Duration Adjustment Across All Remaining Sets (Priority: P1) 🎯 MVP

**Goal**: Adjusting upcoming set duration (`adjustRemainingRoundsDuration` / `setRemainingRoundsDuration`) carries forward persistently across `currentRound + 1 .. totalRounds` without altering the active set countdown, and scales `calculateTotalSecondsRemaining` across all remaining sets

**Independent Test**: Run `E3MOM 180s × 9` test scenario in `ContinuousTimerTest` (Set 3 `+30s` leaves Set 3 at `180s`, updates `totalSecondsRemaining` by `+180s`, and launches Sets `4..9` at `210s`)

### Implementation & Tests for User Story 1

- [X] T003 [US1] Implement `adjustRemainingRoundsDuration`, `setRemainingRoundsDuration`, persistent `advanceToNextWorkRound` carry-forward retention, and full-remaining-rounds `futureAfter` calculation inside `calculateTotalSecondsRemaining` in `app/src/main/java/com/fractanomics/crosstraining/ui/timer/TimerEngine.kt`
- [X] T004 [P] [US1] Update Group 4 tests in `app/src/test/java/com/fractanomics/crosstraining/ui/timer/ContinuousTimerTest.kt` to verify carry-forward pacing (`E3MOM 180s × 9` Set 3 `+30s` -> Sets `4..9` at `210s`), untouched active round, and exact `totalSecondsRemaining` updates

**Checkpoint**: Single live adjustment persists across all remaining rounds of the active block with exact total remaining clock math

---

## Phase 4: User Story 2 - Cumulative Sequential Adjustments & One-Tap Reset to Baseline (Priority: P1)

**Goal**: Subsequent edits accumulate on top of active carry-forward overrides (`210s` -> `-15s` = `195s`), stepping back to baseline normalizes to `null`, and explicit `resetRemainingRoundsDuration` / `resetRemainingRoundsRestDuration` / `clearRemainingRoundsOverrides` revert cleanly

**Independent Test**: Advance US1's `E3MOM 180s × 9` to Round 6 (`210s`), apply `-15s`, verify Round 6 finishes at `210s`, Sets `7..9` run at `195s`, `totalSecondsRemaining` decreases by `-45s`, and stepping back to `180s` or calling `resetRemainingRoundsDuration()` clears override to `null`

### Implementation & Tests for User Story 2

- [X] T005 [US2] Implement baseline normalization in `setRemainingRoundsDuration` / `setRemainingRoundsRestDuration` and add `resetRemainingRoundsDuration()`, `resetRemainingRoundsRestDuration()`, and `clearRemainingRoundsOverrides()` in `app/src/main/java/com/fractanomics/crosstraining/ui/timer/TimerEngine.kt`
- [X] T006 [P] [US2] Extend Group 4 tests in `app/src/test/java/com/fractanomics/crosstraining/ui/timer/ContinuousTimerTest.kt` to cover sequential cumulative edits (`+30s` at R3 then `-15s` at R6 -> `195s` for `R7..R9`), baseline auto-normalization (`210s -> 180s`), domain min clamp (`5s`), and `resetRemainingRoundsDuration()`

**Checkpoint**: Cumulative adjustments and independent Work/Rest baseline resets behave deterministically

---

## Phase 5: User Story 3 - Universal Mode Parity & Multi-Block Queue Isolation (Priority: P2)

**Goal**: Independent Work and Rest carry-forward (`adjustRemainingRoundsRestDuration`, `setRemainingRoundsRestDuration`, `0s` Rest skip across all remaining rounds) works in `TABATA` and all multi-round modes while clearing overrides cleanly at block boundaries (`TRANSITION`, `promoteToConfig`, `FINISHED`)

**Independent Test**: Verify `TABATA` Work/Rest carry-forward + `0s` Rest skip across `R2..R4` + independent Rest reset in Group 4, and verify multi-stage `Block 1` overrides clear upon entering `TRANSITION` so `Block 2` executes at its own `180s` in Group 13

### Implementation & Tests for User Story 3

- [X] T007 [US3] Implement `adjustRemainingRoundsRestDuration` / `setRemainingRoundsRestDuration` (`0..3600s`) and verify stage-boundary clearing across `handleStageEnd`, `promoteToConfig`, `finishTimer`, `replaceTimerQueue`, `continueFromFinished`, `runPrepPhase`, and `resetInternal` in `app/src/main/java/com/fractanomics/crosstraining/ui/timer/TimerEngine.kt`
- [X] T008 [P] [US3] Extend Group 4 (Tabata Work/Rest carry-forward, `0s` Rest skipping across all remaining sets, independent `resetRemainingRoundsRestDuration`) and add Group 13 (multi-stage queue isolation & `PREP`-phase override) in `app/src/test/java/com/fractanomics/crosstraining/ui/timer/ContinuousTimerTest.kt`

**Checkpoint**: Tabata dual-axis carry-forward and multi-block isolation verified across all modes and transitions

---

## Phase 6: User Story 4 - Round Count Edits, Rewind & Stage Restart Continuity (Priority: P2)

**Goal**: `setTotalRounds` (`+1` / `-1`, including shrinking down to `currentRound` or adding from final round) and mid-block `previousRound()` preserve active block overrides, while `previousRound()` from `FINISHED` and `restartCurrentStage()` restore original baseline (`null`)

**Independent Test**: Verify Group 5 (`setTotalRounds` shrink/re-expand + last-round `+1` retention) and Group 13 (`restartCurrentStage` resets override while keeping `queuedStages`) in `ContinuousTimerTest`, plus mid-block vs. `FINISHED` `previousRound()` in `TimerEngineTest`

### Implementation & Tests for User Story 4

- [X] T009 [US4] Update `setTotalRounds` (`keepOverrides = current.phase != TimerPhase.IDLE`) and mid-block `previousRound` branches (`WORK` and `TABATA REST`) to apply and preserve carry-forward overrides while keeping `FINISHED` rewind and `restartCurrentStage` baseline-clearing in `app/src/main/java/com/fractanomics/crosstraining/ui/timer/TimerEngine.kt`
- [X] T010 [P] [US4] Update Group 5 (`setTotalRounds` shrink-to-current and re-expand retention + final-round `+1` retention) and Group 13 (`restartCurrentStage` clearing overrides) in `app/src/test/java/com/fractanomics/crosstraining/ui/timer/ContinuousTimerTest.kt`, and add mid-block vs. `FINISHED` `previousRound` override tests in `app/src/test/java/com/fractanomics/crosstraining/ui/timer/TimerEngineTest.kt`

**Checkpoint**: Mid-block round changes and rewinds never wipe live pacing unexpectedly, while restarts restore the initial configuration

---

## Phase 7: User Story 5 - Clear Remaining-Sets Controls, Formatting & Accessibility (Priority: P3)

**Goal**: Surface `@Immutable LiveAdjustmentUiState` (`Remaining Sets (R4–R9)` / `Remaining Set (R9)`, signed baseline deltas, `>= 120s` `MM:SS` chip formatting), refactor `LiveStepperRow` into a two-tier `>= 48.dp` / `>= 8.dp`-spaced control with 1-tap `Reset` and boundary `enabled` states, enhance `DurationTapToTypeDialog` with target range helper text + live `MM:SS` preview, and emit adjustment-only polite TalkBack announcements

**Independent Test**: Verify `LiveAdjustmentUiState`, `formatDurationChip`, and `formatRemainingOverrideDelta` assertions in `ContinuousTimerTest` Group 7, and audit `LiveStepperRow` / `ActiveContinuousTimerCard` / `DurationTapToTypeDialog` against `design-system/crosstraining/pages/remaining-sets-timer-adjustment.md`

### Implementation & Tests for User Story 5

- [X] T011 [US5] Update `@Immutable LiveAdjustmentUiState` (`remainingRangeLabel`, `remainingRangeSpokenLabel`, base/effective/delta fields), `resolveLiveAdjustmentUiState`, `formatDurationChip` (`>= 120s` -> `MM:SS`), and add `formatRemainingOverrideDelta` in `app/src/main/java/com/fractanomics/crosstraining/ui/timer/ContinuousTimerUiResolver.kt`
- [X] T012 [US5] Refactor `LiveStepperRow` into the two-tier `>= 8.dp`-spaced control (`>= 48.dp` targets, `Reset` `TextButton`, 4-theme `primaryContainer`/`primary` customized chip paired with delta text, native `enabled` bounds, descriptive `contentDescription`), update `ActiveContinuousTimerCard` wiring + `LiveRegionMode.Polite` adjustment confirmations, and add scope `helperText` + live `MM:SS` preview in `DurationTapToTypeDialog` in `app/src/main/java/com/fractanomics/crosstraining/ui/components/ContinuousTimerComponents.kt`
- [X] T013 [P] [US5] Update Group 7 in `app/src/test/java/com/fractanomics/crosstraining/ui/timer/ContinuousTimerTest.kt` to assert `formatDurationChip` (`0s`, `60s`, `90s`, `120s -> 02:00`, `195s -> 03:15`, `210s -> 03:30`), `formatRemainingOverrideDelta`, and `LiveAdjustmentUiState` range labels (`R4–R9`, `R9`) and deltas

**Checkpoint**: UI labels, formatting, touch spacing (`>= 8.dp`), 4-theme contrast pairing, and accessibility announcements align 100% with `pages/remaining-sets-timer-adjustment.md`

---

## Phase 8: Polish, Convergence & Release Verification

**Purpose**: Full verification suite, Spec-Kit convergence check, changelog maintenance, and PR creation

- [X] T014 Run `.\gradlew.bat testDebugUnitTest --no-daemon`, `.\scripts\tests\Invoke-ScriptTests.ps1`, and `.\gradlew.bat lintDebug --no-daemon` and confirm 100% passing checks
- [X] T015 Update `CHANGELOG.md` under `## [Unreleased]` summarizing `SPEC-035` (`Persistent Remaining-Sets Live Timer Adjustment`)
- [X] T016 Stage feature files explicitly, commit on `feat/035-remaining-sets-timer-adjustment`, authenticate via `C:\Users\rogal\workspaces\Set-GhToken-Antares.ps1`, push, open Pull Request against `main`, and verify remote GitHub Actions CI passes 100% green

---

## Dependencies & Execution Order

- **Phase 1–2 (`T001` -> `T002`)**: Sequential foundation; `T002` renames snapshot properties required by all downstream files.
- **Phases 3–6 (`T003`..`T010`)**: `TimerEngine.kt` changes (`T003`, `T005`, `T007`, `T009`) execute cleanly in sequence on `TimerEngine.kt`, followed by comprehensive test assertions across `ContinuousTimerTest.kt` and `TimerEngineTest.kt`.
- **Phase 7 (`T011` -> `T012`, `T013`)**: `ContinuousTimerUiResolver.kt` (`T011`) precedes `ContinuousTimerComponents.kt` (`T012`) and resolver unit tests (`T013`).
- **Phase 8 (`T014` -> `T015` -> `T016`)**: Full test & lint verification before changelog/commit/PR/remote CI gate.
