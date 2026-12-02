package com.fractanomics.crosstraining.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.fractanomics.crosstraining.R
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.Routine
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
): Pair<Int, Int>? {
    if (delta == 0 || index !in items.indices) return null
    val targetIndex = index + delta
    if (targetIndex !in items.indices) return null
    val moved = items.removeAt(index)
    items.add(targetIndex, moved)
    return index to targetIndex
}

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
): DragSwapDecision? {
    if (itemStepPx <= 0f || itemCount <= 1 || currentIndex !in 0 until itemCount) return null
    val thresholdPx = itemStepPx * 0.5f
    return when {
        dragOffsetPx > thresholdPx && currentIndex < itemCount - 1 -> DragSwapDecision(
            fromIndex = currentIndex,
            toIndex = currentIndex + 1,
            adjustedOffsetPx = dragOffsetPx - itemStepPx
        )
        dragOffsetPx < -thresholdPx && currentIndex > 0 -> DragSwapDecision(
            fromIndex = currentIndex,
            toIndex = currentIndex - 1,
            adjustedOffsetPx = dragOffsetPx + itemStepPx
        )
        else -> null
    }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WorkoutOrderAndRecoveryBar(
    canReorder: Boolean,
    removedCount: Int,
    onOpenReorder: () -> Unit,
    onOpenRecentlyRemoved: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!canReorder && removedCount <= 0) return

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.workout_order_label),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .align(Alignment.CenterVertically)
                .padding(end = 4.dp)
        )
        if (canReorder) {
            AssistChip(
                onClick = onOpenReorder,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.SwapVert,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.workout_action_reorder),
                        maxLines = 1,
                        softWrap = false
                    )
                },
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .defaultMinSize(minHeight = 48.dp)
            )
        }
        if (removedCount > 0) {
            AssistChip(
                onClick = onOpenRecentlyRemoved,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Restore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.workout_recently_removed_chip, removedCount),
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        softWrap = false
                    )
                },
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .defaultMinSize(minHeight = 48.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReorderWorkoutItemsSheet(
    items: List<LoadedAvailableBlockState>,
    onDismiss: () -> Unit,
    onApplyOrder: (List<String>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialKeys = remember(items) { items.map { it.uiKey } }
    val workingItems = remember(items) { items.toMutableStateList() }
    val rowHeightsPx = remember(items) { mutableStateMapOf<String, Int>() }
    var draggedKey by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    val view = LocalView.current
    val density = LocalDensity.current
    val spacingPx = remember(density) { with(density) { 8.dp.toPx() } }
    val fallbackRowHeightPx = remember(density) { with(density) { 76.dp.toPx() } }

    val hasOrderChanged = workingItems.map { it.uiKey } != initialKeys

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.workout_reorder_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close reorder sheet"
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.workout_reorder_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    workingItems.forEachIndexed { idx, item ->
                        key(item.uiKey) {
                            val isDragged = draggedKey == item.uiKey
                            val isExercise = item.itemKind == SessionItemKind.EXERCISE
                            val title = resolveSimplifiedItemTitle(item)
                            val setsCount = if (item.isCompactComplex) {
                                item.complexSetCount
                            } else {
                                item.exerciseSections.firstOrNull()?.weights?.size?.coerceAtLeast(1) ?: 1
                            }
                            val kindLabel = if (isExercise) "EXERCISE" else "COMPLEX"
                            val badgeContainer = if (isExercise) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            }
                            val badgeContent = if (isExercise) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            }

                            OutlinedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .zIndex(if (isDragged) 1f else 0f)
                                    .graphicsLayer {
                                        translationY = if (isDragged) dragOffsetY else 0f
                                    }
                                    .onGloballyPositioned { coords ->
                                        rowHeightsPx[item.uiKey] = coords.size.height
                                    },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.outlinedCardColors(
                                    containerColor = if (isDragged) {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainer
                                    }
                                ),
                                border = BorderStroke(
                                    width = if (isDragged) 1.5.dp else 1.dp,
                                    color = if (isDragged) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .semantics {
                                                contentDescription = "Drag handle for $title"
                                            }
                                            .pointerInput(item.uiKey) {
                                                detectDragGestures(
                                                    onDragStart = {
                                                        draggedKey = item.uiKey
                                                        dragOffsetY = 0f
                                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                    },
                                                    onDragEnd = {
                                                        draggedKey = null
                                                        dragOffsetY = 0f
                                                    },
                                                    onDragCancel = {
                                                        draggedKey = null
                                                        dragOffsetY = 0f
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        dragOffsetY += dragAmount.y
                                                        val stepPx = (rowHeightsPx[item.uiKey]?.toFloat()
                                                            ?.takeIf { it > 0f } ?: fallbackRowHeightPx) + spacingPx
                                                        var steps = 0
                                                        while (steps < workingItems.size) {
                                                            val liveIdx = workingItems.indexOfFirst { it.uiKey == item.uiKey }
                                                            if (liveIdx < 0) break
                                                            val decision = computeDragSwapStep(
                                                                currentIndex = liveIdx,
                                                                itemCount = workingItems.size,
                                                                dragOffsetPx = dragOffsetY,
                                                                itemStepPx = stepPx
                                                            ) ?: break
                                                            moveWorkoutItemByDelta(
                                                                items = workingItems,
                                                                index = decision.fromIndex,
                                                                delta = decision.toIndex - decision.fromIndex
                                                            )
                                                            dragOffsetY = decision.adjustedOffsetPx
                                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                            steps++
                                                        }
                                                    }
                                                )
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DragHandle,
                                            contentDescription = null,
                                            tint = if (isDragged) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "#${idx + 1}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Surface(
                                                color = badgeContainer,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = kindLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = badgeContent,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "$setsCount ${if (setsCount == 1) "set" else "sets"}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = {
                                                val liveIdx = workingItems.indexOfFirst { it.uiKey == item.uiKey }
                                                if (liveIdx > 0 && moveWorkoutItemByDelta(workingItems, liveIdx, -1) != null) {
                                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                }
                                            },
                                            enabled = idx > 0,
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ArrowUpward,
                                                contentDescription = "Move $title up",
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                val liveIdx = workingItems.indexOfFirst { it.uiKey == item.uiKey }
                                                if (liveIdx in 0 until workingItems.lastIndex &&
                                                    moveWorkoutItemByDelta(workingItems, liveIdx, 1) != null
                                                ) {
                                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                }
                                            },
                                            enabled = idx < workingItems.lastIndex,
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ArrowDownward,
                                                contentDescription = "Move $title down",
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.workout_action_cancel),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Button(
                        onClick = { onApplyOrder(workingItems.map { it.uiKey }) },
                        enabled = hasOrderChanged,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.workout_reorder_apply),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RecentlyRemovedItemsSheet(
    entries: List<RemovedWorkoutItemEntry>,
    onDismiss: () -> Unit,
    onRestore: (String) -> Unit,
    onClearAll: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val fontScale = LocalConfiguration.current.fontScale
    val stackVertically = fontScale >= 1.3f

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.workout_recently_removed_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (entries.isNotEmpty()) {
                        TextButton(
                            onClick = onClearAll,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.workout_recently_removed_clear),
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close recently removed sheet"
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.workout_recently_removed_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    entries.forEach { entry ->
                        key(entry.removalId) {
                            val badgeLabel = when (entry.kind) {
                                RemovedWorkoutItemKind.SIMPLIFIED_COMPLEX -> "COMPLEX"
                                RemovedWorkoutItemKind.SIMPLIFIED_EXERCISE -> "EXERCISE"
                                RemovedWorkoutItemKind.LEGACY_BLOCK -> "BLOCK"
                            }
                            val badgeContainer = when (entry.kind) {
                                RemovedWorkoutItemKind.SIMPLIFIED_COMPLEX -> MaterialTheme.colorScheme.primaryContainer
                                RemovedWorkoutItemKind.SIMPLIFIED_EXERCISE -> MaterialTheme.colorScheme.tertiaryContainer
                                RemovedWorkoutItemKind.LEGACY_BLOCK -> MaterialTheme.colorScheme.secondaryContainer
                            }
                            val badgeContent = when (entry.kind) {
                                RemovedWorkoutItemKind.SIMPLIFIED_COMPLEX -> MaterialTheme.colorScheme.onPrimaryContainer
                                RemovedWorkoutItemKind.SIMPLIFIED_EXERCISE -> MaterialTheme.colorScheme.onTertiaryContainer
                                RemovedWorkoutItemKind.LEGACY_BLOCK -> MaterialTheme.colorScheme.onSecondaryContainer
                            }
                            val setCount = entry.loggedSetsCount
                            val metaSummary = buildString {
                                append("Was #${entry.originalIndex + 1}")
                                if (setCount > 0) {
                                    append(" · $setCount ${if (setCount == 1) "set" else "sets"} logged")
                                }
                            }

                            OutlinedCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.outlinedCardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                if (stackVertically) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        RemovedItemSummaryColumn(
                                            badgeLabel = badgeLabel,
                                            badgeContainer = badgeContainer,
                                            badgeContent = badgeContent,
                                            displayTitle = entry.displayTitle,
                                            metaSummary = metaSummary
                                        )
                                        FilledTonalButton(
                                            onClick = { onRestore(entry.removalId) },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .semantics {
                                                    contentDescription = "Restore ${entry.displayTitle}"
                                                }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Restore,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = stringResource(R.string.workout_action_restore),
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RemovedItemSummaryColumn(
                                            badgeLabel = badgeLabel,
                                            badgeContainer = badgeContainer,
                                            badgeContent = badgeContent,
                                            displayTitle = entry.displayTitle,
                                            metaSummary = metaSummary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        FilledTonalButton(
                                            onClick = { onRestore(entry.removalId) },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .semantics {
                                                    contentDescription = "Restore ${entry.displayTitle}"
                                                }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Restore,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = stringResource(R.string.workout_action_restore),
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun RemovedItemSummaryColumn(
    badgeLabel: String,
    badgeContainer: androidx.compose.ui.graphics.Color,
    badgeContent: androidx.compose.ui.graphics.Color,
    displayTitle: String,
    metaSummary: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            color = badgeContainer,
            shape = RoundedCornerShape(6.dp)
        ) {
            Text(
                text = badgeLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = badgeContent,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        Text(
            text = displayTitle,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = metaSummary,
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
