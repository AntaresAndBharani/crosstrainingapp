# Research Findings: Workout Undo Recovery, Item Reordering & Live Timer Queue Sync

**Feature**: `036-workout-undo-and-reorder` | **Date**: 2026-12-02

## 1. Shared Session Editor Surface (`Log Session` vs `Edit/Copy Session`)
- Both `LogSessionScreen` and `SessionEditorScreen` (`Edit Session` / `Copy Session`) delegate to `SessionEditorBody` in `SessionEditor.kt`.
- Simplified workout items live in `loadedAvailableBlocks: SnapshotStateList<LoadedAvailableBlockState>` (covering both `SessionItemKind.BLOCK` rendered via `SimplifiedBlockLogCard` / `CompactComplexLogCard` and `SessionItemKind.EXERCISE` rendered via `SimplifiedExerciseLogCard`), while residual/ad-hoc legacy blocks live in `blocks: SnapshotStateList<BlockState>`.
- On Save/Update, `SessionEditorBody` converts `loadedAvailableBlocks.flatMap { it.toBlockDrafts(...) } + legacyDrafts`, so the order of `loadedAvailableBlocks` directly determines saved `SessionBlock.position`.

## 2. `360dp @ 1.3f` Header & Top-Bar Width Budget
- `SessionItemHeaderRow` (`SimplifiedBlockLogComponents.kt`) currently hosts a title `Text` plus `Timer` and `Delete` `IconButton`s. Adding `↑` and `↓` (`48.dp` minimum targets each) inline beside the title on a `360dp` screen (`360 - 32` screen padding `- 28` card padding = `300dp`) would leave `< 76dp` for titles and risk clipping at `fontScale = 1.3f`.
- **Decision**: Keep the single-row header when `showReorderControls == false`, and switch to a clean 2-row header when `showReorderControls == true` (`loadedAvailableBlocks.size > 1`):
  - Row 1: Full `300dp` width title (`maxLines = 2`, `TextOverflow.Ellipsis`, `tnum`).
  - Row 2: Left action pair (`↑`, `↓`, `48.dp` targets with `8.dp` gap) — `SpaceBetween` (~`92dp` safety gap) — Right action pair (`Timer`, `Delete`, `48.dp` targets with `8.dp` gap).
- Top-Bar `actions` already holds 3–4 icons (`ContentPaste`, `AutoAwesome`, `Timer`, `MoreVert`). Keeping `Reorder workout` and `Recently removed (N)` inside `MoreVert`'s `DropdownMenu` PLUS the compact `WorkoutOrderAndRecoveryBar` strip (`Reorder` + `Removed (N)` `AssistChip`s) avoids Top-Bar crowding while providing 1-tap access.

## 3. Lossless Active Draft Persistence (Zero Room Schema Migration)
- `ActiveWorkoutDraftSnapshot` (`ActiveWorkoutDraft.kt`) uses `ActiveWorkoutDraftCodec` (`ActiveWorkoutDraftCodec.kt`) — a pure-Kotlin JSON serializer that reads `schemaVersion = 1` and safely falls back on unknown/missing keys.
- **Decision**: Append `val recentlyRemovedItems: List<ActiveRemovedWorkoutItemSnapshot> = emptyList()` as the **last parameter** of `ActiveWorkoutDraftSnapshot` (keeping existing positional callers compatible and `CURRENT_SCHEMA_VERSION = 1`).
- Keep `isMeaningfullyActive()` independent of `recentlyRemovedItems`: an active draft only triggers `isCurrentDraftActive` if actual blocks/metadata remain, while a non-empty `recentlyRemovedItems` still serializes whenever any draft content is active. (Wait: if the athlete removes the *sole* remaining block in `Log Session`, the Undo Snackbar + in-memory `recentlyRemovedItems` remain available in the live editor session; clearing/saving clears `recentlyRemovedItems`.)

## 4. Daily Routine Template Sync & `Edit Session` Dirty Tracking
- `DailyRoutineCodec.routineItemsSignature(items)` joins items sequentially in order (`B:<id>` / `E:<id>`), so reordering `loadedAvailableBlocks` automatically flips `hasStructuralDiffFromRoutine` to `true` (revealing `"Also update '<Routine>' routine template"`), and moving items back returns it to `false`.
- In `SessionEditorBody`, `isEditMode` currently tracks `simplifiedStructuralDirty` as a sticky boolean (`true` on add/remove).
- **Decision**: Compute order drift (`loadedAvailableBlocks.map { it.uiKey } != initialSimplifiedOrderKeys`) and track structural item-set changes separately or allow undo/restore of removed items to restore the original `initialSimplifiedOrderKeys` and `initialSimplifiedUiKeys`, so removing + undoing or reordering + moving back returns `isDirty` to `false` when no field edits occurred.

## 5. Live Workout Timer Queue Auto-Sync (`TimerEngine` & `WorkoutTimerQueueBuilder`)
- `TimerSnapshot` stores `activeConfig: WorkoutTimerConfig` and `queuedStages: List<QueuedTimerStage>`. Each stage carries `config.sourceBlockKey` (`availState.uiKey` or `legacy_N` / `legacy_sub_...`).
- `TimerEngine.setQueuedStages(stages)` already recalculates `totalSecondsRemaining` safely across any active phase (`PREP`, `WORK`, `REST`, `TRANSITION`) and finishes cleanly if `queuedStages` becomes empty mid-`TRANSITION`.
- **Decision**: Implement pure deterministic queue-sync functions on `WorkoutTimerQueueBuilder`:
  - `isTimerQueueLinkedToWorkout`
  - `syncQueuedStagesForWorkoutReorder` (permutes only linked slots while pinning manual/unlinked stages at their original positions and preserving custom stage configs/transitions)
  - `syncQueuedStagesForWorkoutRemoval` (removes upcoming stage matching `removedBlockKey` without touching `activeConfig` and returns the captured `QueuedTimerStage`)
  - `syncQueuedStagesForWorkoutRestore` (re-inserts captured or extrapolated stage in the current workout order slot, including Warm-up active recovery when the sole queued block was removed & undone).

## 6. Drag-and-Drop Physics in `ReorderWorkoutItemsSheet`
- Placing `pointerInput(item.uiKey) { detectDragGestures(...) }` exclusively on the `48.dp` `DragHandle` icon keeps the parent `verticalScroll` unobstructed anywhere else on the card.
- Because Compose `key(item.uiKey)` captures variables from composition, the drag gesture resolves `val currentIndex = workingItems.indexOfFirst { it.uiKey == item.uiKey }` dynamically on every delta event and offsets `dragOffsetY` by `±itemStepPx` across swaps using pure `computeDragSwapStep(currentIndex, itemCount, dragOffsetPx, itemStepPx)` (`threshold = 0.5f * itemStepPx`).
