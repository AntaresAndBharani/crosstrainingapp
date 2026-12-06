package com.fractanomics.crosstraining.ui.components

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
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.graphics.Color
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
import com.fractanomics.crosstraining.ui.theme.OchreContainerDark
import com.fractanomics.crosstraining.ui.theme.OchreContainerLight
import com.fractanomics.crosstraining.ui.theme.OchreOnContainerDark
import com.fractanomics.crosstraining.ui.theme.OchreOnContainerLight
import com.fractanomics.crosstraining.ui.theme.isAppDarkTheme

/**
 * Displays a standardized Undo [androidx.compose.material3.Snackbar] after dismissing any queued
 * predecessor so rapid removals never pile up stale Undo prompts.
 */
internal suspend fun SnackbarHostState.showUndoSnackbar(
    message: String,
    actionLabel: String = "Undo",
    duration: SnackbarDuration = SnackbarDuration.Long
): Boolean {
    currentSnackbarData?.dismiss()
    return showSnackbar(
        message = message,
        actionLabel = actionLabel,
        withDismissAction = duration == SnackbarDuration.Long,
        duration = duration
    ) == SnackbarResult.ActionPerformed
}

internal enum class RecoveryBadgeTone {
    PRIMARY,
    SECONDARY,
    TERTIARY,
    WARNING
}

@Immutable
internal data class ReorderableRowItem(
    val key: String,
    val title: String,
    val badgeLabel: String? = null,
    val badgeTone: RecoveryBadgeTone = RecoveryBadgeTone.PRIMARY,
    val subtitle: String? = null
)

@Immutable
internal data class RemovedRecoveryRowItem(
    val id: String,
    val title: String,
    val badgeLabel: String,
    val badgeTone: RecoveryBadgeTone = RecoveryBadgeTone.PRIMARY,
    val metaSummary: String
)

internal data class DragSwapStepDecision(
    val fromIndex: Int,
    val toIndex: Int,
    val adjustedOffsetPx: Float
)

internal fun <T> moveListItemByDelta(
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

internal fun computeGenericDragSwapStep(
    currentIndex: Int,
    itemCount: Int,
    dragOffsetPx: Float,
    itemStepPx: Float
): DragSwapStepDecision? {
    if (itemStepPx <= 0f || itemCount <= 1 || currentIndex !in 0 until itemCount) return null
    val thresholdPx = itemStepPx * 0.5f
    return when {
        dragOffsetPx > thresholdPx && currentIndex < itemCount - 1 -> DragSwapStepDecision(
            fromIndex = currentIndex,
            toIndex = currentIndex + 1,
            adjustedOffsetPx = dragOffsetPx - itemStepPx
        )
        dragOffsetPx < -thresholdPx && currentIndex > 0 -> DragSwapStepDecision(
            fromIndex = currentIndex,
            toIndex = currentIndex - 1,
            adjustedOffsetPx = dragOffsetPx + itemStepPx
        )
        else -> null
    }
}

@Composable
private fun resolveBadgeColors(tone: RecoveryBadgeTone): Pair<Color, Color> = when (tone) {
    RecoveryBadgeTone.PRIMARY -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    RecoveryBadgeTone.SECONDARY -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    RecoveryBadgeTone.TERTIARY -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    RecoveryBadgeTone.WARNING -> {
        if (isAppDarkTheme()) OchreContainerDark to OchreOnContainerDark
        else OchreContainerLight to OchreOnContainerLight
    }
}

/**
 * Compact utility bar surfacing [Reorder] and [Removed (N)] chips across screens.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OrderAndRecoveryChipBar(
    sectionLabel: String,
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
            text = sectionLabel,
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

/**
 * Shared modal bottom sheet for reordering any ordered list via isolated `48.dp` drag handles or
 * `↑`/`↓` arrow buttons with haptic feedback and atomic Apply Order confirmation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReorderItemsSheet(
    title: String,
    subtitle: String,
    items: List<ReorderableRowItem>,
    onDismiss: () -> Unit,
    onApplyOrder: (List<String>) -> Unit,
    applyButtonLabel: String = stringResource(R.string.workout_reorder_apply)
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialKeys = remember(items) { items.map { it.key } }
    val workingItems = remember(items) { items.toMutableStateList() }
    val rowHeightsPx = remember(items) { mutableStateMapOf<String, Int>() }
    var draggedKey by remember(items) { mutableStateOf<String?>(null) }
    var dragOffsetY by remember(items) { mutableFloatStateOf(0f) }

    val view = LocalView.current
    val density = LocalDensity.current
    val spacingPx = remember(density) { with(density) { 8.dp.toPx() } }
    val fallbackRowHeightPx = remember(density) { with(density) { 76.dp.toPx() } }

    val hasOrderChanged = workingItems.map { it.key } != initialKeys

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
                        text = title,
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
                    text = subtitle,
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
                        key(item.key) {
                            val isDragged = draggedKey == item.key
                            val (badgeContainer, badgeContent) = resolveBadgeColors(item.badgeTone)

                            OutlinedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .zIndex(if (isDragged) 1f else 0f)
                                    .graphicsLayer {
                                        translationY = if (isDragged) dragOffsetY else 0f
                                    }
                                    .onGloballyPositioned { coords ->
                                        rowHeightsPx[item.key] = coords.size.height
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
                                                contentDescription = "Drag handle for ${item.title}"
                                            }
                                            .pointerInput(item.key) {
                                                detectDragGestures(
                                                    onDragStart = {
                                                        draggedKey = item.key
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
                                                        val stepPx = (rowHeightsPx[item.key]?.toFloat()
                                                            ?.takeIf { it > 0f } ?: fallbackRowHeightPx) + spacingPx
                                                        var steps = 0
                                                        while (steps < workingItems.size) {
                                                            val liveIdx = workingItems.indexOfFirst { it.key == item.key }
                                                            if (liveIdx < 0) break
                                                            val decision = computeGenericDragSwapStep(
                                                                currentIndex = liveIdx,
                                                                itemCount = workingItems.size,
                                                                dragOffsetPx = dragOffsetY,
                                                                itemStepPx = stepPx
                                                            ) ?: break
                                                            moveListItemByDelta(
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
                                            if (!item.badgeLabel.isNullOrBlank()) {
                                                Surface(
                                                    color = badgeContainer,
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = item.badgeLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = badgeContent,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!item.subtitle.isNullOrBlank()) {
                                            Text(
                                                text = item.subtitle,
                                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = {
                                                val liveIdx = workingItems.indexOfFirst { it.key == item.key }
                                                if (liveIdx > 0 && moveListItemByDelta(workingItems, liveIdx, -1) != null) {
                                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                }
                                            },
                                            enabled = idx > 0,
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ArrowUpward,
                                                contentDescription = "Move ${item.title} up",
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                val liveIdx = workingItems.indexOfFirst { it.key == item.key }
                                                if (liveIdx in 0 until workingItems.lastIndex &&
                                                    moveListItemByDelta(workingItems, liveIdx, 1) != null
                                                ) {
                                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                }
                                            },
                                            enabled = idx < workingItems.lastIndex,
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ArrowDownward,
                                                contentDescription = "Move ${item.title} down",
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
                        onClick = { onApplyOrder(workingItems.map { it.key }) },
                        enabled = hasOrderChanged,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = applyButtonLabel,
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

/**
 * Shared LIFO recovery modal sheet supporting `fontScale >= 1.3f` reflow and 1-tap restore.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RecentlyRemovedSheet(
    title: String,
    subtitle: String,
    entries: List<RemovedRecoveryRowItem>,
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
                        text = title,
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
                    text = subtitle,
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
                        key(entry.id) {
                            val (badgeContainer, badgeContent) = resolveBadgeColors(entry.badgeTone)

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
                                        RecoveryRowSummary(
                                            badgeLabel = entry.badgeLabel,
                                            badgeContainer = badgeContainer,
                                            badgeContent = badgeContent,
                                            displayTitle = entry.title,
                                            metaSummary = entry.metaSummary
                                        )
                                        FilledTonalButton(
                                            onClick = { onRestore(entry.id) },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .semantics {
                                                    contentDescription = "Restore ${entry.title}"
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
                                        RecoveryRowSummary(
                                            badgeLabel = entry.badgeLabel,
                                            badgeContainer = badgeContainer,
                                            badgeContent = badgeContent,
                                            displayTitle = entry.title,
                                            metaSummary = entry.metaSummary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        FilledTonalButton(
                                            onClick = { onRestore(entry.id) },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .semantics {
                                                    contentDescription = "Restore ${entry.title}"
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
private fun RecoveryRowSummary(
    badgeLabel: String,
    badgeContainer: Color,
    badgeContent: Color,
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

/**
 * Confirmation dialog for irreversible high-cascade deletions (`Cycle`, referenced `Exercise`, or
 * demo data reset), surfacing exact affected item counts before deleting.
 */
@Composable
internal fun DestructiveConfirmationDialog(
    title: String,
    body: String,
    blastRadiusItems: List<String> = emptyList(),
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (blastRadiusItems.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            blastRadiusItems.forEach { bullet ->
                                Text(
                                    text = "• $bullet",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(confirmLabel, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.workout_action_cancel))
            }
        }
    )
}

/**
 * Displays the active complex movement sequence (`#1`, `#2`, `#3`) with inline `↑`/`↓` arrows,
 * optional full-sheet reorder when `>= 3` movements are chosen, and `48.dp` removal with Undo.
 */
@Composable
internal fun SelectedMovementOrderSection(
    orderedExercises: List<Exercise>,
    onMoveDelta: (Int, Int) -> Unit,
    onOpenReorderSheet: () -> Unit,
    onRemoveAt: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (orderedExercises.isEmpty()) return
    val view = LocalView.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.complex_movement_order_header, orderedExercises.size),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            if (orderedExercises.size >= 3) {
                AssistChip(
                    onClick = onOpenReorderSheet,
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
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                )
            }
        }

        orderedExercises.forEachIndexed { idx, ex ->
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.outlinedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "#${idx + 1}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = ex.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (orderedExercises.size >= 2) {
                                IconButton(
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        onMoveDelta(idx, -1)
                                    },
                                    enabled = idx > 0,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ArrowUpward,
                                        contentDescription = "Move ${ex.name} earlier",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        onMoveDelta(idx, 1)
                                    },
                                    enabled = idx < orderedExercises.lastIndex,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ArrowDownward,
                                        contentDescription = "Move ${ex.name} later",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = { onRemoveAt(idx) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Remove ${ex.name} from complex",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
