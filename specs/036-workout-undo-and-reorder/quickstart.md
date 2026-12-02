# Quickstart & Verification Guide: SPEC-036

**Feature**: `036-workout-undo-and-reorder` | **Date**: 2026-12-02

## Pre-PR Verification Commands

Run from repository root (`c:\Users\rogal\workspaces\ws-gym\crosstrainingapp`):

```powershell
.\gradlew.bat testDebugUnitTest --no-daemon
.\scripts\tests\Invoke-ScriptTests.ps1
.\gradlew.bat lintDebug --no-daemon
```

> **Note (`GEMINI.md` Rule 4)**: Do NOT launch an Android emulator or run Maestro E2E visual tests (`run-e2e-tests.ps1`). Verify exclusively through pure JVM unit tests, script tests, and Android Lint.

## Covered Test Scenarios

1. **Undo & Recently Removed Recovery (`SessionWorkoutOrderAndUndoTest.kt`)**:
   - Remove simplified complex with weights, skipped flags, and custom PR override → Undo restores exact position, `uiKey`, and data.
   - Remove multi-metric standalone exercise → Undo restores exact position and metric cache/inputs.
   - Remove legacy `BlockState` → Undo restores sets and metadata at exact legacy index.
   - Sequential removals maintain LIFO order capped at 10; out-of-order restoration clamps indices cleanly.
   - Restoring a saved complex (`block.id > 0L`) already re-added returns `DuplicateSavedComplex`; standalone exercises restore without collision; repeat restore returns `NotFound`.
2. **Draft Serialization Round-Trip (`ActiveWorkoutDraftCodecTest.kt`)**:
   - Encoding & decoding `ActiveWorkoutDraftSnapshot` preserves `recentlyRemovedItems` across cold restarts.
   - Decoding legacy v1 JSON lacking `recentlyRemovedItems` succeeds with `emptyList()`.
3. **Inline & Sheet Reordering (`SessionWorkoutOrderAndUndoTest.kt`)**:
   - `moveWorkoutItemByDelta` swaps adjacent cards and enforces top/bottom boundaries.
   - `applyWorkoutItemOrderByKeys` reorders added end-of-workout exercises/complexes into any slot, updates `toBlockDrafts` order, updates `buildSessionTimerBlockEntries`, and triggers `hasStructuralDiffFromRoutine` (clearing when reverted).
   - `computeDragSwapStep` handles downward/upward thresholds (`0.5f * itemStepPx`), offset adjustment, and bounds.
4. **Live Workout Timer Queue Auto-Sync (`WorkoutTimerQueueBuilderTest.kt`)**:
   - `syncQueuedStagesForWorkoutReorder` reorders workout-linked upcoming stages while preserving custom stage overrides and pinning manual stages.
   - `syncQueuedStagesForWorkoutRemoval` removes matching upcoming stage and returns captured `QueuedTimerStage`, never mutating active stage.
   - `syncQueuedStagesForWorkoutRestore` re-inserts captured or extrapolated stage at the correct workout slot (including Warm-up recovery) without duplicating active/queued stages or affecting standalone timers.
