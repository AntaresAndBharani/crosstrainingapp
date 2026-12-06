package com.fractanomics.crosstraining.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.fractanomics.crosstraining.R
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.Routine
import com.fractanomics.crosstraining.ui.components.OrderAndRecoveryChipBar
import com.fractanomics.crosstraining.ui.components.RecentlyRemovedSheet
import com.fractanomics.crosstraining.ui.components.RecoveryBadgeTone
import com.fractanomics.crosstraining.ui.components.RemovedRecoveryRowItem
import com.fractanomics.crosstraining.ui.components.ReorderItemsSheet
import com.fractanomics.crosstraining.ui.components.ReorderableRowItem
import com.fractanomics.crosstraining.ui.components.computeGenericDragSwapStep
import com.fractanomics.crosstraining.ui.components.moveListItemByDelta
import com.fractanomics.crosstraining.ui.draft.ActiveLegacyBlockSnapshot
import com.fractanomics.crosstraining.ui.draft.ActiveLoadedBlockSnapshot
import com.fractanomics.crosstraining.ui.draft.ActiveRemovedWorkoutItemSnapshot
import com.fractanomics.crosstraining.ui.timer.QueuedTimerStage
import com.fractanomics.crosstraining.util.AvailableBlock
import java.util.UUID

internal const val MAX_RECENTLY_REMOVED_WORKOUT_ITEMS = 10

internal enum class RemovedWorkoutItemKind {
    SIMPLIFIED_COMPLEX,
    SIMPLIFIED_EXERCISE,
    LEGACY_BLOCK
}

internal data class RemovedWorkoutItemEntry(
    val removalId: String,
    val originalIndex: Int,
    val kind: RemovedWorkoutItemKind,
    val displayTitle: String,
    val loggedSetsCount: Int,
    val removedAtEpochMillis: Long,
    val loadedBlockState: LoadedAvailableBlockState? = null,
    val loadedBlockSnapshot: ActiveLoadedBlockSnapshot? = null,
    val legacyBlockState: BlockState? = null,
    val legacyBlockSnapshot: ActiveLegacyBlockSnapshot? = null,
    val removedTimerStage: QueuedTimerStage? = null
)

internal sealed class WorkoutItemRestoreOutcome {
    data class RestoredSimplified(
        val restoredIndex: Int,
        val blockState: LoadedAvailableBlockState,
        val removedTimerStage: QueuedTimerStage?
    ) : WorkoutItemRestoreOutcome()

    data class RestoredLegacy(
        val restoredIndex: Int,
        val blockState: BlockState,
        val snapshotForRefResolution: ActiveLegacyBlockSnapshot?,
        val removedTimerStage: QueuedTimerStage?
    ) : WorkoutItemRestoreOutcome()

    data class DuplicateSavedComplex(val displayTitle: String) : WorkoutItemRestoreOutcome()

    data object NotFound : WorkoutItemRestoreOutcome()
}

internal data class DragSwapDecision(
    val fromIndex: Int,
    val toIndex: Int,
    val adjustedOffsetPx: Float
)

internal fun resolveSimplifiedItemTitle(state: LoadedAvailableBlockState): String =
    if (state.itemKind == SessionItemKind.EXERCISE) {
        state.exerciseSections.firstOrNull()?.exerciseName
            ?.ifBlank { state.block.title }
            ?: state.block.title.ifBlank { "Untitled Exercise" }
    } else {
        state.block.title.ifBlank { "Untitled Complex" }
    }

internal fun resolveLegacyItemTitle(block: BlockState, fallbackIndex: Int = 0): String =
    block.exercise?.name?.takeIf { it.isNotBlank() }
        ?: block.newExerciseName.takeIf { it.isNotBlank() }
        ?: block.name.takeIf { it.isNotBlank() }
        ?: "Block ${fallbackIndex + 1}"

internal fun pushRecentlyRemovedEntry(
    history: MutableList<RemovedWorkoutItemEntry>,
    entry: RemovedWorkoutItemEntry,
    maxSize: Int = MAX_RECENTLY_REMOVED_WORKOUT_ITEMS
) {
    if (maxSize <= 0) return
    history.removeAll { it.removalId == entry.removalId }
    history.add(0, entry)
    while (history.size > maxSize) {
        history.removeAt(history.lastIndex)
    }
}

internal fun <T> moveWorkoutItemByDelta(
    items: MutableList<T>,
    index: Int,
    delta: Int
): Pair<Int, Int>? = moveListItemByDelta(items, index, delta)

internal fun applyWorkoutItemOrderByKeys(
    items: MutableList<LoadedAvailableBlockState>,
    orderedUiKeys: List<String>
): Boolean {
    if (items.size <= 1 || orderedUiKeys.isEmpty()) return false
    val currentKeys = items.map { it.uiKey }
    val byKey = items.associateBy { it.uiKey }
    val seen = hashSetOf<String>()
    val reordered = ArrayList<LoadedAvailableBlockState>(items.size)
    orderedUiKeys.forEach { key ->
        val match = byKey[key]
        if (match != null && seen.add(key)) {
            reordered += match
        }
    }
    items.forEach { item ->
        if (seen.add(item.uiKey)) {
            reordered += item
        }
    }
    val newKeys = reordered.map { it.uiKey }
    if (newKeys == currentKeys) return false
    items.clear()
    items.addAll(reordered)
    return true
}

internal fun isSimplifiedWorkoutStructureOrOrderDirty(
    initialUiKeys: List<String>,
    currentUiKeys: List<String>,
    hasStickyStructuralChange: Boolean,
    anyBlockMutated: Boolean
): Boolean = hasStickyStructuralChange || anyBlockMutated || currentUiKeys != initialUiKeys

internal fun computeDragSwapStep(
    currentIndex: Int,
    itemCount: Int,
    dragOffsetPx: Float,
    itemStepPx: Float
): DragSwapDecision? = computeGenericDragSwapStep(
    currentIndex = currentIndex,
    itemCount = itemCount,
    dragOffsetPx = dragOffsetPx,
    itemStepPx = itemStepPx
)?.let {
    DragSwapDecision(
        fromIndex = it.fromIndex,
        toIndex = it.toIndex,
        adjustedOffsetPx = it.adjustedOffsetPx
    )
}

internal fun removeSimplifiedWorkoutItem(
    loadedBlocks: MutableList<LoadedAvailableBlockState>,
    recentlyRemoved: MutableList<RemovedWorkoutItemEntry>,
    index: Int,
    removedTimerStage: QueuedTimerStage? = null,
    removalId: String = UUID.randomUUID().toString(),
    removedAtEpochMillis: Long = System.currentTimeMillis()
): RemovedWorkoutItemEntry? {
    if (index !in loadedBlocks.indices) return null
    val removed = loadedBlocks.removeAt(index)
    val snapshot = removed.toActiveLoadedBlockSnapshot()
    val kind = if (removed.itemKind == SessionItemKind.EXERCISE) {
        RemovedWorkoutItemKind.SIMPLIFIED_EXERCISE
    } else {
        RemovedWorkoutItemKind.SIMPLIFIED_COMPLEX
    }
    val entry = RemovedWorkoutItemEntry(
        removalId = removalId,
        originalIndex = index,
        kind = kind,
        displayTitle = resolveSimplifiedItemTitle(removed),
        loggedSetsCount = snapshot.countLoggedSets(),
        removedAtEpochMillis = removedAtEpochMillis,
        loadedBlockState = removed,
        loadedBlockSnapshot = snapshot,
        removedTimerStage = removedTimerStage
    )
    pushRecentlyRemovedEntry(recentlyRemoved, entry)
    return entry
}

internal fun removeLegacyWorkoutItem(
    legacyBlocks: MutableList<BlockState>,
    recentlyRemoved: MutableList<RemovedWorkoutItemEntry>,
    index: Int,
    preservedLegacySnapshot: ActiveLegacyBlockSnapshot? = null,
    removedTimerStage: QueuedTimerStage? = null,
    removalId: String = UUID.randomUUID().toString(),
    removedAtEpochMillis: Long = System.currentTimeMillis()
): RemovedWorkoutItemEntry? {
    if (index !in legacyBlocks.indices) return null
    val removed = legacyBlocks.removeAt(index)
    val baseSnapshot = removed.toActiveLegacyBlockSnapshot()
    val snapshot = preservedLegacySnapshot?.let { baseSnapshot.withPreservedLibraryRefs(it) } ?: baseSnapshot
    val entry = RemovedWorkoutItemEntry(
        removalId = removalId,
        originalIndex = index,
        kind = RemovedWorkoutItemKind.LEGACY_BLOCK,
        displayTitle = resolveLegacyItemTitle(removed, index),
        loggedSetsCount = snapshot.countLoggedSets(),
        removedAtEpochMillis = removedAtEpochMillis,
        legacyBlockState = removed,
        legacyBlockSnapshot = snapshot,
        removedTimerStage = removedTimerStage
    )
    pushRecentlyRemovedEntry(recentlyRemoved, entry)
    return entry
}

internal fun restoreRemovedWorkoutItemById(
    removalId: String,
    loadedBlocks: MutableList<LoadedAvailableBlockState>,
    legacyBlocks: MutableList<BlockState>,
    recentlyRemoved: MutableList<RemovedWorkoutItemEntry>,
    exercises: List<Exercise>,
    availableBlocks: List<AvailableBlock>,
    routines: List<Routine>
): WorkoutItemRestoreOutcome {
    val entryIdx = recentlyRemoved.indexOfFirst { it.removalId == removalId }
    if (entryIdx < 0) return WorkoutItemRestoreOutcome.NotFound
    val entry = recentlyRemoved[entryIdx]

    return when (entry.kind) {
        RemovedWorkoutItemKind.LEGACY_BLOCK -> {
            val restoredBlock = entry.legacyBlockState
                ?: entry.legacyBlockSnapshot?.let { restoreLegacyBlockState(it, exercises, routines) }
            if (restoredBlock == null) {
                recentlyRemoved.removeAt(entryIdx)
                return WorkoutItemRestoreOutcome.NotFound
            }
            val insertAt = entry.originalIndex.coerceIn(0, legacyBlocks.size)
            legacyBlocks.add(insertAt, restoredBlock)
            recentlyRemoved.removeAt(entryIdx)
            WorkoutItemRestoreOutcome.RestoredLegacy(
                restoredIndex = insertAt,
                blockState = restoredBlock,
                snapshotForRefResolution = entry.legacyBlockSnapshot,
                removedTimerStage = entry.removedTimerStage
            )
        }

        RemovedWorkoutItemKind.SIMPLIFIED_COMPLEX,
        RemovedWorkoutItemKind.SIMPLIFIED_EXERCISE -> {
            val restoredState = entry.loadedBlockState
                ?: entry.loadedBlockSnapshot?.let {
                    restoreLoadedAvailableBlockState(it, exercises, availableBlocks)
                }
            if (restoredState == null) {
                recentlyRemoved.removeAt(entryIdx)
                return WorkoutItemRestoreOutcome.NotFound
            }
            if (restoredState.itemKind == SessionItemKind.BLOCK &&
                restoredState.block.id > 0L &&
                loadedBlocks.any { it.block.id == restoredState.block.id }
            ) {
                recentlyRemoved.removeAt(entryIdx)
                return WorkoutItemRestoreOutcome.DuplicateSavedComplex(entry.displayTitle)
            }
            if (loadedBlocks.any { it.uiKey == restoredState.uiKey }) {
                recentlyRemoved.removeAt(entryIdx)
                return WorkoutItemRestoreOutcome.NotFound
            }
            val insertAt = entry.originalIndex.coerceIn(0, loadedBlocks.size)
            loadedBlocks.add(insertAt, restoredState)
            recentlyRemoved.removeAt(entryIdx)
            WorkoutItemRestoreOutcome.RestoredSimplified(
                restoredIndex = insertAt,
                blockState = restoredState,
                removedTimerStage = entry.removedTimerStage
            )
        }
    }
}

internal fun RemovedWorkoutItemEntry.toDraftSnapshot(): ActiveRemovedWorkoutItemSnapshot =
    ActiveRemovedWorkoutItemSnapshot(
        removalId = removalId,
        originalIndex = originalIndex,
        kind = kind.name,
        displayTitle = displayTitle,
        loggedSetsCount = loggedSetsCount,
        removedAtEpochMillis = removedAtEpochMillis,
        loadedBlock = loadedBlockSnapshot ?: loadedBlockState?.toActiveLoadedBlockSnapshot(),
        legacyBlock = legacyBlockSnapshot ?: legacyBlockState?.toActiveLegacyBlockSnapshot()
    )

internal fun ActiveRemovedWorkoutItemSnapshot.toRemovedEntry(): RemovedWorkoutItemEntry? {
    val parsedKind = runCatching { RemovedWorkoutItemKind.valueOf(kind) }
        .getOrDefault(RemovedWorkoutItemKind.SIMPLIFIED_COMPLEX)
    return when (parsedKind) {
        RemovedWorkoutItemKind.LEGACY_BLOCK -> {
            val legacySnap = legacyBlock ?: return null
            RemovedWorkoutItemEntry(
                removalId = removalId,
                originalIndex = originalIndex.coerceAtLeast(0),
                kind = parsedKind,
                displayTitle = displayTitle.ifBlank { legacySnap.name.ifBlank { "Block" } },
                loggedSetsCount = loggedSetsCount.coerceAtLeast(0),
                removedAtEpochMillis = removedAtEpochMillis.coerceAtLeast(0L),
                legacyBlockSnapshot = legacySnap
            )
        }

        RemovedWorkoutItemKind.SIMPLIFIED_COMPLEX,
        RemovedWorkoutItemKind.SIMPLIFIED_EXERCISE -> {
            val loadedSnap = loadedBlock ?: return null
            RemovedWorkoutItemEntry(
                removalId = removalId,
                originalIndex = originalIndex.coerceAtLeast(0),
                kind = parsedKind,
                displayTitle = displayTitle.ifBlank { loadedSnap.blockTitle.ifBlank { "Workout Item" } },
                loggedSetsCount = loggedSetsCount.coerceAtLeast(0),
                removedAtEpochMillis = removedAtEpochMillis.coerceAtLeast(0L),
                loadedBlockSnapshot = loadedSnap
            )
        }
    }
}

@Composable
internal fun WorkoutOrderAndRecoveryBar(
    canReorder: Boolean,
    removedCount: Int,
    onOpenReorder: () -> Unit,
    onOpenRecentlyRemoved: () -> Unit,
    modifier: Modifier = Modifier
) {
    OrderAndRecoveryChipBar(
        sectionLabel = stringResource(R.string.workout_order_label),
        canReorder = canReorder,
        removedCount = removedCount,
        onOpenReorder = onOpenReorder,
        onOpenRecentlyRemoved = onOpenRecentlyRemoved,
        modifier = modifier
    )
}

@Composable
internal fun ReorderWorkoutItemsSheet(
    items: List<LoadedAvailableBlockState>,
    onDismiss: () -> Unit,
    onApplyOrder: (List<String>) -> Unit
) {
    ReorderItemsSheet(
        title = stringResource(R.string.workout_reorder_title),
        subtitle = stringResource(R.string.workout_reorder_subtitle),
        items = items.map { item ->
            val isExercise = item.itemKind == SessionItemKind.EXERCISE
            val setsCount = if (item.isCompactComplex) {
                item.complexSetCount
            } else {
                item.exerciseSections.firstOrNull()?.weights?.size?.coerceAtLeast(1) ?: 1
            }
            ReorderableRowItem(
                key = item.uiKey,
                title = resolveSimplifiedItemTitle(item),
                badgeLabel = if (isExercise) "EXERCISE" else "COMPLEX",
                badgeTone = if (isExercise) RecoveryBadgeTone.TERTIARY else RecoveryBadgeTone.PRIMARY,
                subtitle = "$setsCount ${if (setsCount == 1) "set" else "sets"}"
            )
        },
        onDismiss = onDismiss,
        onApplyOrder = onApplyOrder
    )
}

@Composable
internal fun RecentlyRemovedItemsSheet(
    entries: List<RemovedWorkoutItemEntry>,
    onDismiss: () -> Unit,
    onRestore: (String) -> Unit,
    onClearAll: () -> Unit
) {
    RecentlyRemovedSheet(
        title = stringResource(R.string.workout_recently_removed_title),
        subtitle = stringResource(R.string.workout_recently_removed_subtitle),
        entries = entries.map { entry ->
            val badgeLabel = when (entry.kind) {
                RemovedWorkoutItemKind.SIMPLIFIED_COMPLEX -> "COMPLEX"
                RemovedWorkoutItemKind.SIMPLIFIED_EXERCISE -> "EXERCISE"
                RemovedWorkoutItemKind.LEGACY_BLOCK -> "BLOCK"
            }
            val badgeTone = when (entry.kind) {
                RemovedWorkoutItemKind.SIMPLIFIED_COMPLEX -> RecoveryBadgeTone.PRIMARY
                RemovedWorkoutItemKind.SIMPLIFIED_EXERCISE -> RecoveryBadgeTone.TERTIARY
                RemovedWorkoutItemKind.LEGACY_BLOCK -> RecoveryBadgeTone.SECONDARY
            }
            val setCount = entry.loggedSetsCount
            val metaSummary = buildString {
                append("Was #${entry.originalIndex + 1}")
                if (setCount > 0) {
                    append(" · $setCount ${if (setCount == 1) "set" else "sets"} logged")
                }
            }
            RemovedRecoveryRowItem(
                id = entry.removalId,
                title = entry.displayTitle,
                badgeLabel = badgeLabel,
                badgeTone = badgeTone,
                metaSummary = metaSummary
            )
        },
        onDismiss = onDismiss,
        onRestore = onRestore,
        onClearAll = onClearAll
    )
}
