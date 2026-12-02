# Contracts: Workout Undo Recovery, Item Reordering & Live Timer Queue Sync

**Feature**: `036-workout-undo-and-reorder` | **Date**: 2026-12-02

## 1. Pure Undo & Reorder State Contract (`SessionWorkoutOrderAndUndo.kt`)

```kotlin
internal const val MAX_RECENTLY_REMOVED_WORKOUT_ITEMS = 10

internal fun pushRecentlyRemovedEntry(
    history: MutableList<RemovedWorkoutItemEntry>,
    entry: RemovedWorkoutItemEntry,
    maxSize: Int = MAX_RECENTLY_REMOVED_WORKOUT_ITEMS
)

internal fun moveWorkoutItemByDelta(
    items: MutableList<T>,
    index: Int,
    delta: Int
): Pair<Int, Int>?

internal fun applyWorkoutItemOrderByKeys(
    items: MutableList<LoadedAvailableBlockState>,
    orderedUiKeys: List<String>
): Boolean

internal fun computeDragSwapStep(
    currentIndex: Int,
    itemCount: Int,
    dragOffsetPx: Float,
    itemStepPx: Float
): DragSwapDecision?

internal fun removeSimplifiedWorkoutItem(
    loadedBlocks: MutableList<LoadedAvailableBlockState>,
    recentlyRemoved: MutableList<RemovedWorkoutItemEntry>,
    index: Int,
    removedTimerStage: QueuedTimerStage? = null,
    removalId: String = UUID.randomUUID().toString(),
    removedAtEpochMillis: Long = System.currentTimeMillis()
): RemovedWorkoutItemEntry?

internal fun removeLegacyWorkoutItem(
    legacyBlocks: MutableList<BlockState>,
    recentlyRemoved: MutableList<RemovedWorkoutItemEntry>,
    index: Int,
    removedTimerStage: QueuedTimerStage? = null,
    removalId: String = UUID.randomUUID().toString(),
    removedAtEpochMillis: Long = System.currentTimeMillis()
): RemovedWorkoutItemEntry?

internal fun restoreRemovedWorkoutItemById(
    removalId: String,
    loadedBlocks: MutableList<LoadedAvailableBlockState>,
    legacyBlocks: MutableList<BlockState>,
    recentlyRemoved: MutableList<RemovedWorkoutItemEntry>,
    exercises: List<Exercise>,
    availableBlocks: List<AvailableBlock>,
    routines: List<Routine>
): WorkoutItemRestoreOutcome
```

### Behavioral Invariants
1. `pushRecentlyRemovedEntry` inserts at index `0` (LIFO) and truncates any tail beyond `maxSize`.
2. `moveWorkoutItemByDelta` returns `null` when `index` or `index + delta` is out of bounds or `delta == 0`.
3. `applyWorkoutItemOrderByKeys` preserves every element in `items`, orders items matching `orderedUiKeys` first, appends any remaining items in their existing order, and returns `true` only when the sequence actually changed.
4. `computeDragSwapStep` swaps when `dragOffsetPx > itemStepPx * 0.5f` (downward) or `dragOffsetPx < -itemStepPx * 0.5f` (upward) within `[0, itemCount - 1]` and compensates `adjustedOffsetPx` by `∓itemStepPx`.
5. `restoreRemovedWorkoutItemById`:
   - Rejects saved complexes (`block.id > 0L`) when `loadedBlocks.any { it.block.id == candidate.block.id }` with `DuplicateSavedComplex` and removes the stale entry from `recentlyRemoved`.
   - Allows standalone exercises (`block.id == 0L`) to restore even if another exercise card uses the same `exerciseId`.
   - Inserts at `entry.originalIndex.coerceIn(0, targetList.size)` and removes `entry` from `recentlyRemoved` (idempotent on repeat calls via `NotFound`).

## 2. Live Workout Timer Queue Sync Contract (`WorkoutTimerQueueBuilder.kt`)

```kotlin
fun isTimerQueueLinkedToWorkout(
    snapshot: TimerSnapshot,
    workoutBlockKeys: Set<String>
): Boolean

fun syncQueuedStagesForWorkoutReorder(
    snapshot: TimerSnapshot,
    orderedEntries: List<SessionTimerBlockEntry>
): List<QueuedTimerStage>?

fun syncQueuedStagesForWorkoutRemoval(
    snapshot: TimerSnapshot,
    removedBlockKey: String
): Pair<List<QueuedTimerStage>, QueuedTimerStage>?

fun syncQueuedStagesForWorkoutRestore(
    snapshot: TimerSnapshot,
    restoredEntry: SessionTimerBlockEntry,
    orderedEntries: List<SessionTimerBlockEntry>,
    capturedStage: QueuedTimerStage? = null,
    isActiveLogTab: Boolean = false
): List<QueuedTimerStage>?
```

### Behavioral Invariants
1. **Never Interrupt Active Stage**: None of the sync methods mutate `snapshot.activeConfig`, `currentRound`, or `roundSecondsRemaining`.
2. **Isolation**: When `snapshot.phase` is `IDLE` or `FINISHED`, or the timer has zero linkage to the workout's block keys (except Warm-up recovery when `isActiveLogTab && activeConfig.isWarmupStage && capturedStage != null`), all sync functions return `null`.
3. **Manual Stage Pinning**: On `syncQueuedStagesForWorkoutReorder`, stages whose `sourceBlockKey` is null or absent from `orderedEntries` remain fixed at their original queue indices while workout-linked stages permute within the remaining linked slots in `orderedEntries` order.
4. **Mid-Transition Termination**: Passing the result of `syncQueuedStagesForWorkoutRemoval` (`emptyList()`) into `TimerEngine.setQueuedStages` while in `TimerPhase.TRANSITION` transitions cleanly to `FINISHED` per existing `TimerEngine` contract.
