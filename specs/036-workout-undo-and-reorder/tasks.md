---

description: "Actionable, dependency-ordered tasks for Workout Undo Recovery, Item Reordering & Live Timer Queue Sync (SPEC-036)"
---

# Tasks: Workout Undo Recovery, Item Reordering & Live Timer Queue Sync

**Input**: Design documents from `/specs/036-workout-undo-and-reorder/`  
**Prerequisites**: `plan.md`, `spec.md`, `research.md`, `data-model.md`, `contracts/workout-undo-and-reorder-contract.md`, `quickstart.md`

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies on incomplete tasks)
- **[Story]**: Maps task to User Story (`US1`..`US4`)

---

## Phase 1: Setup (Shared Resources & String Tokens)

**Purpose**: Ensure branch, feature configuration, and user-facing strings are ready before implementation

- [X] T001 Verify `feat/036-workout-undo-and-reorder` branch from `origin/main` and configure `.specify/feature.json` for `specs/036-workout-undo-and-reorder`
- [X] T002 Add SPEC-036 Undo, Recently Removed, and Reorder string resources in `app/src/main/res/values/strings.xml`

---

## Phase 2: Foundational (Draft Persistence Schema & Core Pure State Models)

**Purpose**: Add zero-migration JSON draft persistence for removed items and create pure state models shared by US1–US4

**⚠️ CRITICAL**: Must complete before wiring UI components or tests against the new models

- [X] T003 [P] Add `@Immutable ActiveRemovedWorkoutItemSnapshot` and trailing `recentlyRemovedItems` property on `ActiveWorkoutDraftSnapshot` in `app/src/main/java/com/fractanomics/crosstraining/ui/draft/ActiveWorkoutDraft.kt`
- [X] T004 Serialize and backward-compatibly deserialize `recentlyRemovedItems` in `app/src/main/java/com/fractanomics/crosstraining/ui/draft/ActiveWorkoutDraftCodec.kt`
- [X] T005 Create pure recovery, reordering, drag-physics, and snapshot-conversion models/functions (`RemovedWorkoutItemEntry`, `WorkoutItemRestoreOutcome`, `DragSwapDecision`, `pushRecentlyRemovedEntry`, `moveWorkoutItemByDelta`, `applyWorkoutItemOrderByKeys`, `computeDragSwapStep`, `removeSimplifiedWorkoutItem`, `removeLegacyWorkoutItem`, `restoreRemovedWorkoutItemById`) in `app/src/main/java/com/fractanomics/crosstraining/ui/screens/SessionWorkoutOrderAndUndo.kt`

**Checkpoint**: Persistent draft schema and pure state engine ready for UI integration and JVM tests

---

## Phase 3: User Story 1 - Immediate 1-Tap Undo of Accidental Workout Item Removal (Priority: P1) 🎯 MVP

**Goal**: Removing any simplified complex, standalone exercise, or legacy block immediately shows a `SnackbarDuration.Long` Undo Snackbar restoring the item to its original position with all logged data intact

**Independent Test**: Remove a complex (with weights, skips, PR overrides), standalone exercise, or legacy block, trigger `Undo`, and assert original index + lossless data restoration in `SessionWorkoutOrderAndUndoTest`

- [X] T006 [US1] Wire `handleRemoveSimplifiedItem`, `handleRemoveLegacyItem`, `handleRestoreRemovedItem`, and `SnackbarDuration.Long` Undo Snackbar in `app/src/main/java/com/fractanomics/crosstraining/ui/screens/SessionEditor.kt`
- [X] T007 [US1] Preserve `Edit Session` dirty accuracy on remove + undo (including `initialSimplifiedUiKeys` / `initialSimplifiedOrderKeys` tracking and `unresolvedLegacyRefs` restoration) in `app/src/main/java/com/fractanomics/crosstraining/ui/screens/SessionEditor.kt`
- [X] T008 [P] [US1] Write unit tests for simplified complex, standalone exercise, legacy block removal/undo, and `Edit Session` restoration invariants in `app/src/test/java/com/fractanomics/crosstraining/ui/screens/SessionWorkoutOrderAndUndoTest.kt`

**Checkpoint**: Single accidental removals across all 3 item types are immediately recoverable via 1-tap Undo Snackbar

---

## Phase 4: User Story 2 - Session-Scoped "Recently Removed" Recovery Stack Across Snackbar Timeout & App Restarts (Priority: P1)

**Goal**: Maintain a persistent LIFO recovery stack (max 10) accessible via `Removed (N)` chip and Top-Bar `⋮ -> Recently removed (N)` opening `RecentlyRemovedItemsSheet`, surviving Snackbar replacement, tab switches, and cold restarts

**Independent Test**: Remove multiple items, encode/decode `ActiveWorkoutDraftSnapshot` with `recentlyRemovedItems`, test duplicate saved-complex and double-restore guards, and verify `RecentlyRemovedItemsSheet` recovery

- [X] T009 [US2] Build `WorkoutOrderAndRecoveryBar` (`Removed (N)` chip) and `RecentlyRemovedItemsSheet` (LIFO list, metadata, `Restore`, `Clear all`, `48.dp` targets, `imePadding()`, `tnum`) in `app/src/main/java/com/fractanomics/crosstraining/ui/screens/SessionWorkoutOrderAndUndo.kt`
- [X] T010 [US2] Persist `recentlyRemovedItems` in `buildCurrentDraftSnapshot`, hydrate on `LogSessionScreen` restore, clear on Save/Discard/Routine-replace, and wire Top-Bar `⋮ -> Recently removed (N)` + `RecentlyRemovedItemsSheet` in `app/src/main/java/com/fractanomics/crosstraining/ui/screens/SessionEditor.kt`
- [X] T011 [P] [US2] Add `recentlyRemovedItems` round-trip and legacy v1 backward-compatibility tests in `app/src/test/java/com/fractanomics/crosstraining/ui/draft/ActiveWorkoutDraftCodecTest.kt`
- [X] T012 [P] [US2] Add LIFO cap-10 eviction, clamped out-of-order recovery, duplicate saved-complex guard, unrestricted standalone exercise restore, and idempotent double-restore tests in `app/src/test/java/com/fractanomics/crosstraining/ui/screens/SessionWorkoutOrderAndUndoTest.kt`

**Checkpoint**: Multi-removal recovery persists cleanly across tabs/restarts and enforces duplicate saved-complex safety

---

## Phase 5: User Story 3 - Reordering Workout Complexes & Exercises Inline and via Compact Reorder Sheet (Priority: P1)

**Goal**: Reorder workout complexes and exercises seamlessly using inline `↑` / `↓` card controls AND a compact drag-and-drop + `↑`/`↓` `ReorderWorkoutItemsSheet`

**Independent Test**: Append an item to the end of a workout, move it via inline arrows and `applyWorkoutItemOrderByKeys`, verify `toBlockDrafts` position order, `buildSessionTimerBlockEntries` order, `hasStructuralDiffFromRoutine`, and `computeDragSwapStep` physics

- [X] T013 [P] [US3] Upgrade `SessionItemHeaderRow` to support responsive 2-row reorder controls (`↑` / `↓` left, `Timer` / `Delete` right, `48.dp` targets, `>= 8.dp` gaps) and thread optional reorder params through `SimplifiedBlockLogCard` and `SimplifiedExerciseLogCard` in `app/src/main/java/com/fractanomics/crosstraining/ui/screens/SimplifiedBlockLogComponents.kt`
- [X] T014 [P] [US3] Thread optional reorder params (`showReorderControls`, `canMoveUp`, `canMoveDown`, `onMoveUp`, `onMoveDown`) through `CompactComplexLogCard` into `SessionItemHeaderRow` in `app/src/main/java/com/fractanomics/crosstraining/ui/screens/CompactComplexLogComponents.kt`
- [X] T015 [US3] Build `ReorderWorkoutItemsSheet` (`48.dp` `DragHandle` drag gestures with live `uiKey` lookup and `CLOCK_TICK` haptics + `↑`/`↓` arrows + `Apply Order` / `Cancel`) and `Reorder` chip in `WorkoutOrderAndRecoveryBar` in `app/src/main/java/com/fractanomics/crosstraining/ui/screens/SessionWorkoutOrderAndUndo.kt`
- [X] T016 [US3] Wire inline `handleMoveSimplifiedItem` (with `CLOCK_TICK` haptic + `pendingScrollTargetKey` auto-scroll), Top-Bar `⋮ -> Reorder workout`, `ReorderWorkoutItemsSheet`, and `Edit Session` order dirty tracking in `app/src/main/java/com/fractanomics/crosstraining/ui/screens/SessionEditor.kt`
- [X] T017 [P] [US3] Add unit tests for `moveWorkoutItemByDelta`, `applyWorkoutItemOrderByKeys` (verifying `toBlockDrafts`, `buildSessionTimerBlockEntries`, and `hasStructuralDiffFromRoutine` round-trip), and `computeDragSwapStep` in `app/src/test/java/com/fractanomics/crosstraining/ui/screens/SessionWorkoutOrderAndUndoTest.kt`

**Checkpoint**: Athletes can move any appended exercise or complex smoothly via inline taps or compact drag-and-drop sheet on both `Log Session` and `Edit Session`

---

## Phase 6: User Story 4 - Automatic Live Workout Timer Queue Synchronization (Priority: P2)

**Goal**: Automatically sync upcoming (not-yet-started) queued timer stages in `TimerEngine` on workout item reorder, removal, and undo/restore without interrupting the active stage or unrelated timers

**Independent Test**: Verify `isTimerQueueLinkedToWorkout`, `syncQueuedStagesForWorkoutReorder`, `syncQueuedStagesForWorkoutRemoval`, and `syncQueuedStagesForWorkoutRestore` across active `WORK`, `TRANSITION`, `Warm-up`, manual-stage pinning, and unrelated standalone timers in `WorkoutTimerQueueBuilderTest`

- [X] T018 [US4] Implement `isTimerQueueLinkedToWorkout`, `syncQueuedStagesForWorkoutReorder`, `syncQueuedStagesForWorkoutRemoval`, and `syncQueuedStagesForWorkoutRestore` in `app/src/main/java/com/fractanomics/crosstraining/ui/timer/WorkoutTimerQueueBuilder.kt`
- [X] T019 [US4] Integrate live timer queue sync into `syncTimerForCurrentOrder`, `handleRemoveSimplifiedItem`, `handleRemoveLegacyItem`, and `handleRestoreRemovedItem` (via `timerEngine.setQueuedStages`) in `app/src/main/java/com/fractanomics/crosstraining/ui/screens/SessionEditor.kt`
- [X] T020 [P] [US4] Extend `app/src/test/java/com/fractanomics/crosstraining/ui/timer/WorkoutTimerQueueBuilderTest.kt` covering live timer reorder (with custom configs and pinned manual stages), removal (including mid-`TRANSITION` empty queue), Warm-up active undo recovery, and unrelated timer isolation

**Checkpoint**: Active workout-linked timer queues stay 100% synchronized with workout edits without interrupting the live stage

---

## Phase 7: Polish, Convergence & Release Verification

**Purpose**: Final Spec-Kit convergence check, full pre-PR verification suite, changelog entry, and Pull Request creation

- [X] T021 Audit `spec.md`, `plan.md`, `tasks.md`, `design-system/crosstraining/pages/workout-undo-and-reorder.md`, and `.specify/memory/constitution.md` for full convergence (`speckit-converge`)
- [X] T022 Execute full pre-PR verification suite (`.\gradlew.bat testDebugUnitTest --no-daemon`, `.\scripts\tests\Invoke-ScriptTests.ps1`, `.\gradlew.bat lintDebug --no-daemon`) and fix any failures
- [X] T023 Add `SPEC-036` entry under `## [Unreleased]` in `CHANGELOG.md`
- [ ] T024 Stage SPEC-036 files explicitly (leaving unrelated untracked files untouched), commit, authenticate with `C:\Users\rogal\workspaces\Set-GhToken-Antares.ps1`, push `feat/036-workout-undo-and-reorder`, open PR against `main`, and verify remote CI checks pass 100% green

---

## Dependencies & Execution Order

- **Phase 1–2 (`T001`..`T005`)**: Foundation (`ActiveRemovedWorkoutItemSnapshot`, codec, and `SessionWorkoutOrderAndUndo.kt` models/helpers) must exist before editor integration.
- **Phase 3–4 (`T006`..`T012`)**: US1 Undo Snackbar and US2 Recently Removed recovery build sequentially on `SessionWorkoutOrderAndUndo.kt` and `SessionEditor.kt`, with parallel codec/unit tests (`T008`, `T011`, `T012`).
- **Phase 5 (`T013`..`T017`)**: `SimplifiedBlockLogComponents.kt` (`T013`) and `CompactComplexLogComponents.kt` (`T014`) run in parallel before `SessionEditor.kt` wiring (`T016`) and unit tests (`T017`).
- **Phase 6 (`T018`..`T020`)**: `WorkoutTimerQueueBuilder.kt` (`T018`) precedes `SessionEditor.kt` sync wiring (`T019`) and `WorkoutTimerQueueBuilderTest.kt` (`T020`).
- **Phase 7 (`T021`..`T024`)**: Convergence, full test/lint suite, changelog, commit, PR, and remote CI gate.
