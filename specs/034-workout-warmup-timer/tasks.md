---

description: "Actionable, dependency-ordered tasks for Configurable Default Pre-Workout Warm-up Stage (SPEC-034)"
---

# Tasks: Configurable Default Pre-Workout Warm-up Stage

**Input**: Design documents from `/specs/034-workout-warmup-timer/`
**Prerequisites**: `plan.md`, `spec.md`, `research.md`, `data-model.md`, `contracts/workout-warmup-timer-contract.md`

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies on incomplete tasks)
- **[Story]**: Maps task to User Story (`US1`..`US5`)

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Verify branch, Spec-Kit configuration, and clean baseline

- [X] T001 Initialize `feat/034-workout-warmup-timer` branch and configure `.specify/feature.json` for `specs/034-workout-warmup-timer`

---

## Phase 2: Foundational (Core Domain Models & Constants)

**Purpose**: Immutable models, clamps, JSON serialization, and Warm-up anchor primitives required across stories

- [X] T002 Add `WorkoutTimerConfig.isWarmupStage`, `@Immutable WorkoutWarmupDefaults` (with `sanitized()`, `toStartingConfig()`, `encodeJson()`, `FACTORY_DEFAULT`, `decodeJsonOrDefault()` using `ActiveWorkoutDraftCodec.parseJsonRoot`), and `@Immutable TimerQueueAnchor` in `app/src/main/java/com/fractanomics/crosstraining/ui/timer/WorkoutTimer.kt`

**Checkpoint**: Foundational Warm-up models compile cleanly with pure-Kotlin serialization ready for queue building and preferences

---

## Phase 3: User Story 1 - Default Pre-Workout Warm-up Queue Generation (Priority: P1)

**Goal**: Build deterministic pre-workout Warm-up + extrapolated workout block queues and route active `Log Session` Top-Bar launches cleanly while omitting Warm-up in `Edit Session` and empty sessions

**Independent Test**: Verify `WorkoutTimerQueueBuilder.buildFromWarmup`, `resolveDefaultAnchor`, and unit tests for default `15m Time Cap`, custom transitions, empty entries, and duplicate `"Warm-up"` block keys

### Implementation & Tests for User Story 1

- [X] T003 [US1] Add `WARMUP_BLOCK_KEY`, `WARMUP_TITLE`, `resolveDefaultAnchor(...)`, and `buildFromWarmup(...)` in `app/src/main/java/com/fractanomics/crosstraining/ui/timer/WorkoutTimerQueueBuilder.kt`
- [X] T004 [P] [US1] Add unit tests for `buildFromWarmup`, `resolveDefaultAnchor`, `WorkoutWarmupDefaults` JSON round-trip/clamps/corrupt fallback, empty entries, and duplicate `"Warm-up"` block title separation in `app/src/test/java/com/fractanomics/crosstraining/ui/timer/WorkoutTimerQueueBuilderTest.kt`

**Checkpoint**: Queue builder deterministically builds `Warm-up -> Block 1..N` queues and passes all unit tests

---

## Phase 4: User Story 2 - Leading `Warm-up` Anchor Pill & One-Tap Skip or Opt-In (Priority: P1)

**Goal**: Surface leading `Warm-up` pill in `Start Queue From:` strictly inside `Log Session` (`!isEditMode`), honor Top-Bar vs. per-block card anchor rules, and support 1-tap switching between Warm-up and `1..N` blocks

**Independent Test**: Verify anchor strip ordering, leading `Warm-up` `48.dp` chip with `Icons.Filled.LocalFireDepartment`, Top-Bar default resolution (`enabledByDefault`), per-block anchor preservation, and `showWarmupOption = !isEditMode` gating

### Implementation for User Story 2

- [X] T005 [US2] Extend `InSessionTimerSheet` with `showWarmupOption`, `initialAnchor`, leading `Warm-up` `FilterChip` (`heightIn(min = 48.dp)`, `Icons.Filled.LocalFireDepartment`), `"Start Queue From:"` title, 1-tap re-anchoring between `TimerQueueAnchor.Warmup` and `TimerQueueAnchor.Block(idx)`, and `"PRE-WORKOUT"` header pill in `app/src/main/java/com/fractanomics/crosstraining/ui/components/InSessionTimerSheet.kt`
- [X] T006 [US2] Gate `allowWarmupOption = !isEditMode && sessionTimerEntries.isNotEmpty()`, route `openTimerFromTopBar` via `WorkoutTimerQueueBuilder.resolveDefaultAnchor(...)`, keep `openTimerQueueForIndex(idx)` anchored at `TimerQueueAnchor.Block(idx)`, and pass `warmupDefaults` + callbacks to `InSessionTimerSheet` in `app/src/main/java/com/fractanomics/crosstraining/ui/screens/SessionEditor.kt`

**Checkpoint**: Leading `Warm-up` chip and entry-point routing behave per specification strictly inside `Log Session`

---

## Phase 5: User Story 3 - Configurable Warm-up Mode, Transition & Persistent Defaults (Priority: P2)

**Goal**: Provide inline 6-mode Warm-up setup with Warm-up `Time Cap` quick presets (`5 / 10 / 15 / 20 min Cap`), bidirectional `Transition to Block 1:` chips, and persistent `Warm-up Defaults` (`SharedPreferences` via `DataModeManager` & `AppViewModel`)

**Independent Test**: Verify `DataModeManagerTest` persistence/fallback/reset, `ContinuousTimerUiResolver.formatWarmupDefaultsSummary`, inline transition sync, and `Save as Default` / `Reset (15m Cap)` UI controls

### Implementation & Tests for User Story 3

- [X] T007 [P] [US3] Add `KEY_WORKOUT_WARMUP_DEFAULTS`, `workoutWarmupDefaults: StateFlow<WorkoutWarmupDefaults>`, `setWorkoutWarmupDefaults(...)`, and `resetWorkoutWarmupDefaults()` in `app/src/main/java/com/fractanomics/crosstraining/data/DataModeManager.kt`
- [X] T008 [US3] Expose `workoutWarmupDefaults: StateFlow<WorkoutWarmupDefaults>`, `setWorkoutWarmupDefaults(...)`, and `resetWorkoutWarmupDefaults()` in `app/src/main/java/com/fractanomics/crosstraining/ui/AppViewModel.kt`
- [X] T009 [P] [US3] Add `WARMUP_TIME_CAP_PRESET_MINUTES` and `formatWarmupDefaultsSummary(...)` in `app/src/main/java/com/fractanomics/crosstraining/ui/timer/ContinuousTimerUiResolver.kt`
- [X] T010 [US3] Add `isWarmupMode: Boolean = false` parameter to `TimerModeSetupForm` rendering `5 / 10 / 15 / 20 min Cap` quick presets when `isWarmupMode && config.mode == TimerMode.TIME_CAP` in `app/src/main/java/com/fractanomics/crosstraining/ui/components/ContinuousTimerComponents.kt`
- [X] T011 [US3] Render `Transition to Block 1:` quick chips (`QUICK_TRANSITION_SECONDS`, synced bidirectionally with `draftQueuedStages.first().transitionSeconds`) and compact `Warm-up Defaults` `OutlinedCard` (`Pre-select Warm-up by default` `Switch`, `Save as Default`, `Reset (15m Cap)`, `"Defaults saved"` feedback) in `app/src/main/java/com/fractanomics/crosstraining/ui/components/InSessionTimerSheet.kt`
- [X] T012 [P] [US3] Add `DataModeManager` Warm-up preference persistence, reload, reset, and corrupt-JSON fallback tests in `app/src/test/java/com/fractanomics/crosstraining/data/DataModeManagerTest.kt`

**Checkpoint**: Custom Warm-up configuration and persistent defaults (`Save as Default`, `Reset`, `enabledByDefault`) work cleanly across restarts

---

## Phase 6: User Story 4 - Active Warm-up Execution, Early Advance & Context Sync (Priority: P2)

**Goal**: Surface distinct Burnished Ochre `"WARM-UP"` styling, `"Warm-up • Stage 1 of N"` header, docked bar `Cap MM:SS • 1/N`, boundary TalkBack announcements, and `Next Stage` early advancement without false block card highlights

**Independent Test**: Verify `ContinuousTimerTest` covering `TIME_CAP` Warm-up → `skipRound()` → `TRANSITION` → Block 1 promotion, plus `ContinuousTimerUiResolver` Warm-up headers, bar subtitles, badge labels, and TalkBack strings

### Implementation & Tests for User Story 4

- [X] T013 [P] [US4] Add `resolvePhaseBadgeLabel(...)` and Warm-up branches in `formatStagePositionHeader(...)`, `formatInSessionBarSubtitle(...)`, and `resolvePoliteBoundaryAnnouncement(...)` in `app/src/main/java/com/fractanomics/crosstraining/ui/timer/ContinuousTimerUiResolver.kt`
- [X] T014 [P] [US4] Update `resolveTimerPhaseColor`, `resolveTimerPhaseBadgeContainer`, `resolveTimerPhaseBadgeContent` (`isWarmupStage: Boolean = false`) and `ActiveContinuousTimerCard` badge text in `app/src/main/java/com/fractanomics/crosstraining/ui/components/ContinuousTimerComponents.kt`
- [X] T015 [P] [US4] Pass `snapshot.activeConfig.isWarmupStage` and render `"Warm-up"` phase badge in `app/src/main/java/com/fractanomics/crosstraining/ui/components/InSessionTimerBar.kt` and `app/src/main/java/com/fractanomics/crosstraining/ui/components/LiveSessionDock.kt`
- [X] T016 [P] [US4] Add Warm-up `TIME_CAP` early advance (`Next Stage`), stage promotion, and `ContinuousTimerUiResolver` Warm-up formatting/TalkBack unit tests in `app/src/test/java/com/fractanomics/crosstraining/ui/timer/ContinuousTimerTest.kt`

**Checkpoint**: Active Warm-up execution, notifications/bars/docks, and transitions execute seamlessly with Burnished Ochre visual parity

---

## Phase 7: User Story 5 - Safe Conflict Prompts, Draft Ownership & Reset Controls (Priority: P3)

**Goal**: Ensure `LiveSessionDockResolver` and `AppNavigation` recognize Warm-up ownership through queued workout block keys so cross-tab docking and draft-discard cleanup behave safely

**Independent Test**: Verify `LiveSessionDockResolverTest` covering Warm-up linked via `queuedStages`, draft discard stopping linked Warm-up queue, and unlinked/empty-draft isolation

### Implementation & Tests for User Story 5

- [X] T017 [US5] Update `LiveSessionDockResolver.resolve(...)` and `shouldStopTimerOnDraftReset(...)` to evaluate queued stage `sourceBlockKey` values in `app/src/main/java/com/fractanomics/crosstraining/ui/draft/LiveSessionDockResolver.kt`
- [X] T018 [US5] Extend `TimerDockMeta` with `queuedBlockKeys` and pass `timerQueuedBlockKeys` into `LiveSessionDockResolver.resolve(...)` in `app/src/main/java/com/fractanomics/crosstraining/ui/navigation/AppNavigation.kt`
- [X] T019 [P] [US5] Add unit tests verifying Warm-up workout linkage and discard-timer cleanup via `queuedStages` (plus foreign/title-only isolation) in `app/src/test/java/com/fractanomics/crosstraining/ui/draft/LiveSessionDockResolverTest.kt`

**Checkpoint**: Dock arbitration and draft discard safety handle Warm-up queues identically to block-anchored queues

---

## Phase 8: Polish, Convergence & Release Readiness

**Purpose**: Run full verification gates, convergence check, changelog, and Pull Request lifecycle

- [X] T020 Run `speckit-converge` audit against `spec.md`, `plan.md`, `tasks.md`, and `.specify/memory/constitution.md`
- [X] T021 Execute full local verification suite (`.\gradlew.bat testDebugUnitTest --no-daemon`, `.\scripts\tests\Invoke-ScriptTests.ps1`, `.\gradlew.bat lintDebug --no-daemon`)
- [X] T022 Update `CHANGELOG.md` under `## [Unreleased]` with `SPEC-034` summary
- [X] T023 Commit scoped files on `feat/034-workout-warmup-timer`, authenticate via `Set-GhToken-Antares.ps1`, push, open PR against `main`, and verify 100% green remote CI (`gh pr checks --watch`)

---

## Dependencies & Execution Order

- **Phase 1 → Phase 2**: Must complete first (`WorkoutTimer.kt` models unblock all user stories).
- **Phase 3 (US1)** & **Phase 5 (US3 domain T007/T009)** & **Phase 6 (US4 resolver T013)** & **Phase 7 (US5)** can run cleanly in parallel once Phase 2 is complete.
- **Phase 4 (US2)** integrates `WorkoutTimerQueueBuilder` and `AppViewModel` state into `InSessionTimerSheet.kt` and `SessionEditor.kt`.
- **Phase 8** runs after all implementation and unit test tasks pass.
