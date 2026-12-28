package com.fractanomics.crosstraining.ui.screens

import android.content.Intent
import android.net.Uri
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fractanomics.crosstraining.data.computeExerciseDeleteImpact
import com.fractanomics.crosstraining.data.firebase.FirebaseSyncManager
import com.fractanomics.crosstraining.data.firebase.SharedWorkoutPayload
import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.data.model.RoutineBlock
import com.fractanomics.crosstraining.ui.AppViewModel
import com.fractanomics.crosstraining.ui.components.DestructiveConfirmationDialog
import com.fractanomics.crosstraining.ui.components.DiscardLibraryDraftDialog
import com.fractanomics.crosstraining.ui.components.Dropdown
import com.fractanomics.crosstraining.ui.components.EmptyState
import com.fractanomics.crosstraining.ui.components.ExerciseIllustrationThumbnail
import com.fractanomics.crosstraining.ui.components.LibraryDraftBanner
import com.fractanomics.crosstraining.ui.components.LibraryDraftConflictDialog
import com.fractanomics.crosstraining.ui.components.OrderAndRecoveryChipBar
import com.fractanomics.crosstraining.ui.components.RecentlyRemovedSheet
import com.fractanomics.crosstraining.ui.components.RecoveryBadgeTone
import com.fractanomics.crosstraining.ui.components.RemovedRecoveryRowItem
import com.fractanomics.crosstraining.ui.components.ReorderItemsSheet
import com.fractanomics.crosstraining.ui.components.ReorderableRowItem
import com.fractanomics.crosstraining.ui.components.ScreenList
import com.fractanomics.crosstraining.ui.components.SelectedMovementOrderSection
import com.fractanomics.crosstraining.ui.components.WorkoutJourneyAssistantSheet
import com.fractanomics.crosstraining.ui.components.moveListItemByDelta
import com.fractanomics.crosstraining.ui.components.showUndoSnackbar
import com.fractanomics.crosstraining.ui.draft.ComplexDraftSnapshot
import com.fractanomics.crosstraining.ui.draft.ExerciseDraftSnapshot
import com.fractanomics.crosstraining.ui.draft.LibraryDraftBannerItem
import com.fractanomics.crosstraining.ui.draft.LibraryDraftConflictAction
import com.fractanomics.crosstraining.ui.draft.LibraryDraftKind
import com.fractanomics.crosstraining.ui.draft.RoutineDraftSnapshot
import com.fractanomics.crosstraining.ui.draft.resolveLibraryDraftOpenAction
import com.fractanomics.crosstraining.ui.draft.toActiveSnapshot
import com.fractanomics.crosstraining.ui.draft.toDailyRoutineItem
import com.fractanomics.crosstraining.ui.theme.OchreContainerDark
import com.fractanomics.crosstraining.ui.theme.OchreContainerLight
import com.fractanomics.crosstraining.ui.theme.OchreOnContainerDark
import com.fractanomics.crosstraining.ui.theme.OchreOnContainerLight
import com.fractanomics.crosstraining.ui.theme.isAppDarkTheme
import com.fractanomics.crosstraining.util.AvailableBlock
import com.fractanomics.crosstraining.util.AvailableBlockCodec
import com.fractanomics.crosstraining.util.DailyRoutine
import com.fractanomics.crosstraining.util.DailyRoutineAlternative
import com.fractanomics.crosstraining.util.DailyRoutineCodec
import com.fractanomics.crosstraining.util.DailyRoutineItem
import com.fractanomics.crosstraining.util.DailyRoutineItemType
import com.fractanomics.crosstraining.util.DailyRoutineTimerSpec
import com.fractanomics.crosstraining.util.ExerciseTargetMetric
import com.fractanomics.crosstraining.util.RoutineExerciseTargetSpec
import com.fractanomics.crosstraining.util.RoutineTargetCodec
import com.fractanomics.crosstraining.util.TargetMode
import com.fractanomics.crosstraining.util.TrackedPrSlot
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

internal const val DAILY_ROUTINE_VISIBLE_CHIPS_LIMIT = 6

internal fun formatLibraryTabLabels(
    routinesCount: Int,
    blocksCount: Int,
    exercisesCount: Int,
    isometricsCount: Int = 0,
    footRehabCount: Int = 0
): List<String> = listOf(
    "Routines ($routinesCount)",
    "Complexes ($blocksCount)",
    "Exercises ($exercisesCount)",
    "Isometrics ($isometricsCount)",
    "Foot Strength ($footRehabCount)"
)

internal fun formatLibraryTabContentDescription(
    index: Int,
    count: Int,
    hasDraft: Boolean = false
): String {
    val base = when (index) {
        0 -> "Routines, $count items, Tab 1 of 5"
        1 -> "Complexes, $count items, Tab 2 of 5"
        2 -> "Exercises, $count items, Tab 3 of 5"
        3 -> "Isometrics, $count items, Tab 4 of 5"
        else -> "Foot Strength, $count items, Tab 5 of 5"
    }
    return if (hasDraft) "$base, unsaved draft" else base
}

internal fun shouldUseScrollableLibraryTabs(fontScale: Float): Boolean = fontScale >= 1.2f

internal fun shouldStackCompactActions(fontScale: Float): Boolean = fontScale >= 1.4f

internal fun librarySearchPlaceholder(tabIndex: Int): String = when (tabIndex) {
    0 -> "Search routines..."
    1 -> "Search complexes..."
    2 -> "Search exercises..."
    3 -> "Search isometric exercises..."
    else -> "Search foot strength exercises..."
}

/**
 * Complex Name inputs wrap visually up to 2 lines (`singleLine = false`), so the IME Enter key
 * would otherwise insert literal line breaks into persisted titles. Collapse any CR/LF runs to a
 * single space so names stay single-line in storage, `[dr_item=...]` refs, and title matching.
 */
internal fun sanitizeComplexNameInput(raw: String): String =
    raw.replace(Regex("[\\r\\n]+"), " ")

internal fun canSaveComplexEditor(
    title: String,
    selectedExerciseCount: Int
): Boolean = title.trim().isNotEmpty() && selectedExerciseCount > 0

internal fun complexEditorValidationError(
    title: String,
    selectedExerciseCount: Int,
    showValidation: Boolean
): String? = if (showValidation && !canSaveComplexEditor(title, selectedExerciseCount)) {
    "Enter a complex name and select at least 1 exercise."
} else {
    null
}

internal fun formatDailyRoutineItemChipLabel(item: DailyRoutineItem): String {
    val base = when (item) {
        is DailyRoutineItem.BlockRef -> {
            if (!item.hasConfiguredTargets) {
                "COMPLEX: ${item.blockTitle}"
            } else {
                val sets = (item.targetSetsCount ?: 1).coerceAtLeast(1)
                val resolvedSpecs = item.resolvedBlock?.exercises.orEmpty().mapNotNull { ex ->
                    resolveBlockExerciseTargetSpec(ex, item.exerciseTargets, item.exerciseTargetsByName)
                }
                val singleSpec = resolvedSpecs.singleOrNull()
                    ?: item.exerciseTargets.values.singleOrNull()
                    ?: item.exerciseTargetsByName.values.singleOrNull()
                if (singleSpec != null) {
                    "COMPLEX: ${item.blockTitle} (${formatCompactChipTargetSummary(sets, singleSpec)})"
                } else {
                    "COMPLEX: ${item.blockTitle} (${sets} sets)"
                }
            }
        }
        is DailyRoutineItem.StandaloneExercise -> {
            val targetPart = if (item.hasConfiguredTarget && item.targetSpec != null) {
                formatCompactChipTargetSummary(item.targetSetsCount ?: 1, item.targetSpec)
            } else {
                null
            }
            val notePart = item.note.takeIf { it.isNotBlank() }
            val details = listOfNotNull(targetPart, notePart).joinToString(" · ")
            if (details.isNotEmpty()) {
                "EX: ${item.exerciseName} ($details)"
            } else {
                "EX: ${item.exerciseName}"
            }
        }
    }
    val altCount = item.alternatives.size
    return if (altCount > 0) {
        "$base · +$altCount ${if (altCount == 1) "alt" else "alts"}"
    } else {
        base
    }
}

internal fun visibleRoutineChips(
    items: List<DailyRoutineItem>,
    expanded: Boolean
): Pair<List<DailyRoutineItem>, Int> {
    if (expanded || items.size <= DAILY_ROUTINE_VISIBLE_CHIPS_LIMIT) {
        return items to 0
    }
    return items.take(DAILY_ROUTINE_VISIBLE_CHIPS_LIMIT) to (items.size - DAILY_ROUTINE_VISIBLE_CHIPS_LIMIT)
}

internal fun formatDailyRoutineTelemetry(
    routine: DailyRoutine,
    lastDateFormatted: String?
): String {
    val blockLabel = if (routine.blockCount == 1) "1 Complex" else "${routine.blockCount} Complexes"
    val exLabel = if (routine.exerciseCount == 1) "1 Exercise" else "${routine.exerciseCount} Exercises"
    val lastPart = if (!lastDateFormatted.isNullOrBlank()) "Last: $lastDateFormatted" else "Not logged yet"
    return "$blockLabel · $exLabel · $lastPart"
}

internal data class ComposerRoutineItem(
    val uid: String = UUID.randomUUID().toString(),
    val item: DailyRoutineItem
)

internal data class RemovedRoutineComposerItem(
    val entry: ComposerRoutineItem,
    val originalIndex: Int,
    val wasTargetExpanded: Boolean = false,
    val expandedBlockExKey: String? = null
)

internal class DailyRoutineComposerState(
    initialTitle: String = "",
    initialNotes: String = "",
    initialItems: List<DailyRoutineItem> = emptyList()
) {
    companion object {
        const val MAX_RECENTLY_REMOVED = 10
    }

    var title by mutableStateOf(initialTitle)
    var notes by mutableStateOf(initialNotes)
    val items = initialItems.map { ComposerRoutineItem(item = it) }.toMutableStateList()
    val recentlyRemoved = mutableStateListOf<RemovedRoutineComposerItem>()
    var attemptedSubmit by mutableStateOf(false)
    val expandedTargetUids = mutableStateMapOf<String, Boolean>()
    val expandedWaveTimerUids = mutableStateMapOf<String, Boolean>()
    val expandedBlockExerciseKeys = mutableStateMapOf<String, String?>()
    val expandedAlternativesUids = mutableStateMapOf<String, Boolean>()
    val expandedAltTargetKeys = mutableStateMapOf<String, Boolean>()
    val expandedAltBlockExerciseKeys = mutableStateMapOf<String, String?>()
    private val exerciseMetricCaches = mutableMapOf<String, MutableMap<ExerciseTargetMetric, MetricValueCache>>()

    val hasInvalidTargets: Boolean
        get() = items.any { !isDailyRoutineItemTargetValid(it.item) }

    val hasInvalidTimers: Boolean
        get() = items.any { entry ->
            !isDailyRoutineTimerSpecValid(entry.item.timerSpec) ||
                entry.item.alternatives.any { !isDailyRoutineTimerSpecValid(it.timerSpec) }
        }

    val hasInvalidSetSetups: Boolean
        get() = items.any { !isDailyRoutineItemSetSetupValid(it.item) }

    val canSave: Boolean
        get() = title.trim().isNotEmpty() && items.isNotEmpty() && !hasInvalidTargets && !hasInvalidTimers && !hasInvalidSetSetups

    val validationErrorMessage: String?
        get() = when {
            hasInvalidSetSetups -> "Fix blocking set setup validation errors before saving."
            hasInvalidTargets -> DAILY_ROUTINE_ALL_ZERO_TARGET_ERROR
            hasInvalidTimers -> DAILY_ROUTINE_INVALID_WAVE_TIMER_ERROR
            attemptedSubmit && (title.trim().isEmpty() || items.isEmpty()) ->
                "Add a routine title and at least 1 complex or exercise."
            else -> null
        }

    fun addBlock(block: AvailableBlock) {
        items.add(
            ComposerRoutineItem(
                item = DailyRoutineItem.BlockRef(
                    blockId = block.id,
                    blockTitle = block.title,
                    resolvedBlock = block
                )
            )
        )
    }

    fun addExercise(exercise: Exercise, note: String = "") {
        items.add(
            ComposerRoutineItem(
                item = DailyRoutineItem.StandaloneExercise(
                    exerciseId = exercise.id,
                    exerciseName = exercise.name,
                    note = note.trim(),
                    defaultTrackedPrs = emptyList(),
                    resolvedExercise = exercise
                )
            )
        )
    }

    fun updateExerciseNote(uid: String, newNote: String) {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return
        val current = items[idx]
        val payload = current.item as? DailyRoutineItem.StandaloneExercise ?: return
        items[idx] = current.copy(item = payload.copy(note = newNote))
    }

    fun toggleTargetExpanded(uid: String) {
        expandedTargetUids[uid] = !(expandedTargetUids[uid] ?: false)
    }

    fun toggleBlockExerciseExpanded(uid: String, exKey: String) {
        expandedBlockExerciseKeys[uid] = if (expandedBlockExerciseKeys[uid] == exKey) null else exKey
    }

    fun toggleAlternativesExpanded(uid: String) {
        expandedAlternativesUids[uid] = !(expandedAlternativesUids[uid] ?: false)
    }

    fun altTargetKey(uid: String, altIndex: Int): String = "$uid#alt:$altIndex"

    fun toggleAltTargetExpanded(uid: String, altIndex: Int) {
        val key = altTargetKey(uid, altIndex)
        expandedAltTargetKeys[key] = !(expandedAltTargetKeys[key] ?: false)
    }

    fun toggleAltBlockExerciseExpanded(uid: String, altIndex: Int, exKey: String) {
        val key = altTargetKey(uid, altIndex)
        expandedAltBlockExerciseKeys[key] = if (expandedAltBlockExerciseKeys[key] == exKey) null else exKey
    }

    private fun DailyRoutineItem.withAlternatives(alts: List<DailyRoutineAlternative>): DailyRoutineItem = when (this) {
        is DailyRoutineItem.BlockRef -> copy(alternatives = alts)
        is DailyRoutineItem.StandaloneExercise -> copy(alternatives = alts)
    }

    fun addAlternativesToItem(uid: String, newAlts: List<DailyRoutineAlternative>): Int {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0 || newAlts.isEmpty()) return 0
        val current = items[idx]
        val beforeCount = current.item.alternatives.size
        val merged = DailyRoutineCodec.deduplicateAlternatives(
            current.item,
            current.item.alternatives + newAlts
        )
        val addedCount = (merged.size - beforeCount).coerceAtLeast(0)
        if (addedCount > 0) {
            items[idx] = current.copy(item = current.item.withAlternatives(merged))
            expandedAlternativesUids[uid] = true
        }
        return addedCount
    }

    fun removeAlternativeWithSnapshot(uid: String, altIndex: Int): ComposerRoutineItem? {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return null
        val current = items[idx]
        if (altIndex !in current.item.alternatives.indices) return null
        val nextAlts = current.item.alternatives.toMutableList().apply { removeAt(altIndex) }
        items[idx] = current.copy(item = current.item.withAlternatives(nextAlts))
        clearAlternativeTransientUiState(uid)
        return current
    }

    fun moveAlternativeUp(uid: String, altIndex: Int): Boolean =
        moveAlternativeByDelta(uid, altIndex, -1)

    fun moveAlternativeDown(uid: String, altIndex: Int): Boolean =
        moveAlternativeByDelta(uid, altIndex, +1)

    private fun moveAlternativeByDelta(uid: String, altIndex: Int, delta: Int): Boolean {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return false
        val current = items[idx]
        val list = current.item.alternatives.toMutableList()
        val targetIndex = altIndex + delta
        if (altIndex !in list.indices || targetIndex !in list.indices) return false
        val tmp = list[altIndex]
        list[altIndex] = list[targetIndex]
        list[targetIndex] = tmp
        items[idx] = current.copy(item = current.item.withAlternatives(list))
        val keyA = altTargetKey(uid, altIndex)
        val keyB = altTargetKey(uid, targetIndex)
        val expA = expandedAltTargetKeys.remove(keyA)
        val expB = expandedAltTargetKeys.remove(keyB)
        if (expA != null) expandedAltTargetKeys[keyB] = expA
        if (expB != null) expandedAltTargetKeys[keyA] = expB
        val blkA = expandedAltBlockExerciseKeys.remove(keyA)
        val blkB = expandedAltBlockExerciseKeys.remove(keyB)
        if (blkA != null) expandedAltBlockExerciseKeys[keyB] = blkA
        if (blkB != null) expandedAltBlockExerciseKeys[keyA] = blkB
        return true
    }

    fun promoteAlternativeToPrimaryWithSnapshot(uid: String, altIndex: Int): ComposerRoutineItem? {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return null
        val current = items[idx]
        if (altIndex !in current.item.alternatives.indices) return null
        val promoted = DailyRoutineCodec.promoteAlternativeToPrimary(current.item, altIndex)
        items[idx] = current.copy(item = promoted)
        clearAlternativeTransientUiState(uid)
        return current
    }

    private fun clearAlternativeTransientUiState(uid: String) {
        expandedAltTargetKeys.keys.filter { it.startsWith("$uid#alt:") }.toList().forEach {
            expandedAltTargetKeys.remove(it)
        }
        expandedAltBlockExerciseKeys.keys.filter { it.startsWith("$uid#alt:") }.toList().forEach {
            expandedAltBlockExerciseKeys.remove(it)
        }
        exerciseMetricCaches.keys.filter { it.startsWith("$uid#alt:") }.toList().forEach {
            exerciseMetricCaches.remove(it)
        }
    }

    fun updateAlternativeExerciseNote(uid: String, altIndex: Int, newNote: String) {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return
        val current = items[idx]
        val alts = current.item.alternatives.toMutableList()
        val alt = alts.getOrNull(altIndex) as? DailyRoutineAlternative.StandaloneExercise ?: return
        alts[altIndex] = alt.copy(note = newNote)
        items[idx] = current.copy(item = current.item.withAlternatives(alts))
    }

    fun enableAltExerciseTargets(uid: String, altIndex: Int, defaultSetsCount: Int = 4) {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return
        val current = items[idx]
        val alts = current.item.alternatives.toMutableList()
        val alt = alts.getOrNull(altIndex) as? DailyRoutineAlternative.StandaloneExercise ?: return
        if (!alt.hasConfiguredTarget) {
            val effective = DailyRoutineCodec.resolveEffectiveExerciseAlternativeTarget(current.item, alt)
            if (effective.isInherited && effective.setsCount != null && effective.targetSpec != null) {
                alts[altIndex] = alt.copy(
                    targetSetsCount = effective.setsCount,
                    targetSpec = effective.targetSpec
                )
            } else {
                val sets = defaultSetsCount.coerceAtLeast(1)
                val defaultMetric = alt.resolvedExercise?.let {
                    ExerciseTargetMetric.fromLibraryMetricType(it.metricType)
                } ?: ExerciseTargetMetric.REPS
                alts[altIndex] = alt.copy(
                    targetSetsCount = sets,
                    targetSpec = defaultTargetSpecForMetric(defaultMetric, sets)
                )
            }
            items[idx] = current.copy(item = current.item.withAlternatives(alts))
        }
        expandedAlternativesUids[uid] = true
        expandedAltTargetKeys[altTargetKey(uid, altIndex)] = true
    }

    fun clearAltTargetsWithSnapshot(uid: String, altIndex: Int): ComposerRoutineItem? {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return null
        val current = items[idx]
        val alts = current.item.alternatives.toMutableList()
        val alt = alts.getOrNull(altIndex) ?: return null
        val cleared = when (alt) {
            is DailyRoutineAlternative.StandaloneExercise -> {
                if (!alt.hasConfiguredTarget) return null
                alt.copy(targetSetsCount = null, targetSpec = null)
            }
            is DailyRoutineAlternative.BlockRef -> {
                if (!alt.hasConfiguredTargets) return null
                alt.copy(
                    targetSetsCount = null,
                    exerciseTargets = emptyMap(),
                    exerciseTargetsByName = emptyMap()
                )
            }
        }
        alts[altIndex] = cleared
        items[idx] = current.copy(item = current.item.withAlternatives(alts))
        val key = altTargetKey(uid, altIndex)
        expandedAltTargetKeys.remove(key)
        expandedAltBlockExerciseKeys.remove(key)
        exerciseMetricCaches.keys.filter { it.startsWith("$key#") || it == key }.toList().forEach {
            exerciseMetricCaches.remove(it)
        }
        return current
    }

    fun updateAltExerciseSetsCount(uid: String, altIndex: Int, newSetsCount: Int) {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return
        val current = items[idx]
        val alts = current.item.alternatives.toMutableList()
        val alt = alts.getOrNull(altIndex) as? DailyRoutineAlternative.StandaloneExercise ?: return
        val spec = alt.targetSpec ?: return
        val cleanSets = newSetsCount.coerceIn(1, 50)
        alts[altIndex] = alt.copy(
            targetSetsCount = cleanSets,
            targetSpec = resizeTargetSpecSetsCount(spec, cleanSets)
        )
        items[idx] = current.copy(item = current.item.withAlternatives(alts))
    }

    private inline fun transformAltStandaloneSpec(
        uid: String,
        altIndex: Int,
        transform: (setsCount: Int, spec: RoutineExerciseTargetSpec) -> RoutineExerciseTargetSpec
    ) {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return
        val current = items[idx]
        val alts = current.item.alternatives.toMutableList()
        val alt = alts.getOrNull(altIndex) as? DailyRoutineAlternative.StandaloneExercise ?: return
        val spec = alt.targetSpec ?: return
        val sets = (alt.targetSetsCount ?: 4).coerceAtLeast(1)
        alts[altIndex] = alt.copy(
            targetSetsCount = sets,
            targetSpec = transform(sets, spec)
        )
        items[idx] = current.copy(item = current.item.withAlternatives(alts))
    }

    fun updateAltExerciseMetric(uid: String, altIndex: Int, newMetric: ExerciseTargetMetric) {
        val cache = exerciseMetricCaches.getOrPut(altTargetKey(uid, altIndex)) { mutableMapOf() }
        transformAltStandaloneSpec(uid, altIndex) { sets, spec ->
            switchSpecMetricWithCache(spec, newMetric, sets, cache)
        }
    }

    fun updateAltExerciseTargetMode(uid: String, altIndex: Int, newMode: TargetMode) {
        transformAltStandaloneSpec(uid, altIndex) { sets, spec -> switchSpecMode(spec, newMode, sets) }
    }

    fun updateAltExerciseFixedValue(uid: String, altIndex: Int, newValue: Int) {
        transformAltStandaloneSpec(uid, altIndex) { sets, spec -> updateSpecFixedValue(spec, newValue, sets) }
    }

    fun updateAltExercisePerSetValue(uid: String, altIndex: Int, setIndex: Int, newValue: Int) {
        transformAltStandaloneSpec(uid, altIndex) { sets, spec -> updateSpecPerSetValue(spec, setIndex, newValue, sets) }
    }

    fun applyAltExercisePattern(uid: String, altIndex: Int, pattern: ExerciseSetPattern) {
        transformAltStandaloneSpec(uid, altIndex) { sets, spec -> applyPatternToTargetSpec(spec, pattern, sets) }
    }

    fun enableAltBlockTargets(
        uid: String,
        altIndex: Int,
        exercisesById: Map<Long, Exercise> = emptyMap(),
        defaultSetsCount: Int = 4
    ) {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return
        val current = items[idx]
        val alts = current.item.alternatives.toMutableList()
        val alt = alts.getOrNull(altIndex) as? DailyRoutineAlternative.BlockRef ?: return
        val blockExercises = alt.resolvedBlock?.exercises.orEmpty()
        if (blockExercises.isEmpty()) return
        val key = altTargetKey(uid, altIndex)
        if (!alt.hasConfiguredTargets) {
            val sets = defaultSetsCount.coerceAtLeast(1)
            val byId = linkedMapOf<Long, RoutineExerciseTargetSpec>()
            val byName = linkedMapOf<String, RoutineExerciseTargetSpec>()
            blockExercises.forEach { abEx ->
                val metric = exercisesById[abEx.id]?.let {
                    ExerciseTargetMetric.fromLibraryMetricType(it.metricType)
                } ?: ExerciseTargetMetric.REPS
                val spec = defaultTargetSpecForMetric(metric, sets)
                if (abEx.id > 0L) byId[abEx.id] = spec
                val lower = abEx.name.trim().lowercase()
                if (lower.isNotEmpty()) byName[lower] = spec
            }
            alts[altIndex] = alt.copy(
                targetSetsCount = sets,
                exerciseTargets = byId,
                exerciseTargetsByName = byName
            )
            items[idx] = current.copy(item = current.item.withAlternatives(alts))
            val firstEx = blockExercises.first()
            expandedAltBlockExerciseKeys[key] =
                if (firstEx.id > 0L) "id:${firstEx.id}" else "name:${firstEx.name.trim().lowercase()}"
        }
        expandedAlternativesUids[uid] = true
        expandedAltTargetKeys[key] = true
    }

    fun updateAltBlockSetsCount(uid: String, altIndex: Int, newSetsCount: Int) {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return
        val current = items[idx]
        val alts = current.item.alternatives.toMutableList()
        val alt = alts.getOrNull(altIndex) as? DailyRoutineAlternative.BlockRef ?: return
        val cleanSets = newSetsCount.coerceIn(1, 50)
        alts[altIndex] = alt.copy(
            targetSetsCount = cleanSets,
            exerciseTargets = alt.exerciseTargets.mapValues { (_, s) -> resizeTargetSpecSetsCount(s, cleanSets) },
            exerciseTargetsByName = alt.exerciseTargetsByName.mapValues { (_, s) -> resizeTargetSpecSetsCount(s, cleanSets) }
        )
        items[idx] = current.copy(item = current.item.withAlternatives(alts))
    }

    private inline fun transformAltBlockExerciseSpec(
        uid: String,
        altIndex: Int,
        exerciseId: Long,
        exerciseName: String,
        transform: (setsCount: Int, spec: RoutineExerciseTargetSpec) -> RoutineExerciseTargetSpec
    ) {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return
        val current = items[idx]
        val alts = current.item.alternatives.toMutableList()
        val alt = alts.getOrNull(altIndex) as? DailyRoutineAlternative.BlockRef ?: return
        val sets = (alt.targetSetsCount ?: 4).coerceAtLeast(1)
        val lower = exerciseName.trim().lowercase()
        val existingSpec = (if (exerciseId > 0L) alt.exerciseTargets[exerciseId] else null)
            ?: alt.exerciseTargetsByName[lower]
            ?: defaultTargetSpecForMetric(ExerciseTargetMetric.REPS, sets)
        val updatedSpec = transform(sets, existingSpec)
        val nextById = alt.exerciseTargets.toMutableMap()
        val nextByName = alt.exerciseTargetsByName.toMutableMap()
        if (exerciseId > 0L) nextById[exerciseId] = updatedSpec
        if (lower.isNotEmpty()) nextByName[lower] = updatedSpec
        alts[altIndex] = alt.copy(
            targetSetsCount = sets,
            exerciseTargets = nextById,
            exerciseTargetsByName = nextByName
        )
        items[idx] = current.copy(item = current.item.withAlternatives(alts))
    }

    fun updateAltBlockExerciseMetric(
        uid: String,
        altIndex: Int,
        exerciseId: Long,
        exerciseName: String,
        newMetric: ExerciseTargetMetric
    ) {
        val prefix = altTargetKey(uid, altIndex)
        val cacheKey = if (exerciseId > 0L) "$prefix#id:$exerciseId" else "$prefix#name:${exerciseName.trim().lowercase()}"
        val cache = exerciseMetricCaches.getOrPut(cacheKey) { mutableMapOf() }
        transformAltBlockExerciseSpec(uid, altIndex, exerciseId, exerciseName) { sets, spec ->
            switchSpecMetricWithCache(spec, newMetric, sets, cache)
        }
    }

    fun updateAltBlockExerciseTargetMode(
        uid: String,
        altIndex: Int,
        exerciseId: Long,
        exerciseName: String,
        newMode: TargetMode
    ) {
        transformAltBlockExerciseSpec(uid, altIndex, exerciseId, exerciseName) { sets, spec ->
            switchSpecMode(spec, newMode, sets)
        }
    }

    fun updateAltBlockExerciseFixedValue(
        uid: String,
        altIndex: Int,
        exerciseId: Long,
        exerciseName: String,
        newValue: Int
    ) {
        transformAltBlockExerciseSpec(uid, altIndex, exerciseId, exerciseName) { sets, spec ->
            updateSpecFixedValue(spec, newValue, sets)
        }
    }

    fun updateAltBlockExercisePerSetValue(
        uid: String,
        altIndex: Int,
        exerciseId: Long,
        exerciseName: String,
        setIndex: Int,
        newValue: Int
    ) {
        transformAltBlockExerciseSpec(uid, altIndex, exerciseId, exerciseName) { sets, spec ->
            updateSpecPerSetValue(spec, setIndex, newValue, sets)
        }
    }

    fun applyAltBlockExercisePattern(
        uid: String,
        altIndex: Int,
        exerciseId: Long,
        exerciseName: String,
        pattern: ExerciseSetPattern
    ) {
        transformAltBlockExerciseSpec(uid, altIndex, exerciseId, exerciseName) { sets, spec ->
            applyPatternToTargetSpec(spec, pattern, sets)
        }
    }

    fun enableExerciseTargets(uid: String, defaultSetsCount: Int = 4) {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return
        val current = items[idx]
        val payload = current.item as? DailyRoutineItem.StandaloneExercise ?: return
        if (!payload.hasConfiguredTarget) {
            val sets = defaultSetsCount.coerceAtLeast(1)
            val defaultMetric = payload.resolvedExercise?.let {
                ExerciseTargetMetric.fromLibraryMetricType(it.metricType)
            } ?: ExerciseTargetMetric.REPS
            items[idx] = current.copy(
                item = payload.copy(
                    targetSetsCount = sets,
                    targetSpec = defaultTargetSpecForMetric(defaultMetric, sets)
                )
            )
        }
        expandedTargetUids[uid] = true
    }

    fun clearExerciseTargets(uid: String) {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return
        val current = items[idx]
        val payload = current.item as? DailyRoutineItem.StandaloneExercise ?: return
        items[idx] = current.copy(
            item = payload.copy(targetSetsCount = null, targetSpec = null, setSetup = null)
        )
        expandedTargetUids.remove(uid)
        exerciseMetricCaches.remove(uid)
    }

    fun updateExerciseSetSetup(uid: String, setup: com.fractanomics.crosstraining.data.model.ExerciseSetSetup?) {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return
        val current = items[idx]
        val payload = current.item as? DailyRoutineItem.StandaloneExercise ?: return
        if (setup == null) {
            items[idx] = current.copy(item = payload.copy(setSetup = null))
            return
        }
        val (fallbackSets, fallbackSpec) = com.fractanomics.crosstraining.util.SetSetupCodec.toLegacyTargetFallback(setup)
        val resizedTimer = payload.timerSpec?.resizedTo(setup.sets.size.coerceAtLeast(1))
        items[idx] = current.copy(
            item = payload.copy(
                targetSetsCount = fallbackSets,
                targetSpec = fallbackSpec,
                setSetup = setup.takeIf { it.isAdvanced() },
                timerSpec = resizedTimer
            )
        )
    }

    fun updateAltExerciseSetSetup(
        uid: String,
        altIndex: Int,
        setup: com.fractanomics.crosstraining.data.model.ExerciseSetSetup?
    ) {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return
        val current = items[idx]
        val alts = current.item.alternatives.toMutableList()
        if (altIndex !in alts.indices) return
        val alt = alts[altIndex] as? DailyRoutineAlternative.StandaloneExercise ?: return
        alts[altIndex] = if (setup == null) {
            alt.copy(setSetup = null)
        } else {
            val (fallbackSets, fallbackSpec) = com.fractanomics.crosstraining.util.SetSetupCodec.toLegacyTargetFallback(setup)
            alt.copy(
                targetSetsCount = fallbackSets,
                targetSpec = fallbackSpec,
                setSetup = setup.takeIf { it.isAdvanced() },
                timerSpec = alt.timerSpec?.resizedTo(setup.sets.size.coerceAtLeast(1))
            )
        }
        items[idx] = current.copy(item = current.item.withAlternatives(alts))
    }

    private fun DailyRoutineItem.withTimerSpec(timerSpec: DailyRoutineTimerSpec?): DailyRoutineItem = when (this) {
        is DailyRoutineItem.BlockRef -> copy(timerSpec = timerSpec)
        is DailyRoutineItem.StandaloneExercise -> copy(timerSpec = timerSpec)
    }

    private fun DailyRoutineItem.effectiveWaveSetCount(): Int = when (this) {
        is DailyRoutineItem.BlockRef -> targetSetsCount ?: timerSpec?.waveIntervalSeconds?.size ?: DailyRoutineTimerSpec.DEFAULT_WAVE.size
        is DailyRoutineItem.StandaloneExercise -> setSetup?.sets?.size?.takeIf { it > 0 }
            ?: targetSetsCount
            ?: timerSpec?.waveIntervalSeconds?.size
            ?: DailyRoutineTimerSpec.DEFAULT_WAVE.size
    }

    fun toggleWaveTimerExpanded(uid: String) {
        expandedWaveTimerUids[uid] = !(expandedWaveTimerUids[uid] ?: false)
    }

    fun setWaveTimerEnabled(uid: String, enabled: Boolean) {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return
        val current = items[idx]
        if (!enabled) {
            items[idx] = current.copy(item = current.item.withTimerSpec(null))
            expandedWaveTimerUids.remove(uid)
            return
        }
        val setCount = current.item.effectiveWaveSetCount().coerceAtLeast(1)
        val existing = current.item.timerSpec?.takeIf { it.waveIntervalSeconds.isNotEmpty() }
        val nextSpec = existing?.resizedTo(setCount) ?: DailyRoutineTimerSpec.defaultFor(setCount)
        items[idx] = current.copy(item = current.item.withTimerSpec(nextSpec))
        expandedWaveTimerUids[uid] = true
    }

    fun updateWaveTimerSetDuration(uid: String, setIndex: Int, newSeconds: Int) {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return
        val current = items[idx]
        val existing = current.item.timerSpec ?: return
        if (setIndex !in existing.waveIntervalSeconds.indices) return
        val clamped = newSeconds.coerceIn(DailyRoutineTimerSpec.MIN_SECONDS, DailyRoutineTimerSpec.MAX_SECONDS)
        val nextList = existing.waveIntervalSeconds.toMutableList().apply { set(setIndex, clamped) }
        items[idx] = current.copy(item = current.item.withTimerSpec(DailyRoutineTimerSpec(nextList)))
    }

    fun resetWaveTimerToDefault(uid: String) {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return
        val current = items[idx]
        val setCount = current.item.effectiveWaveSetCount().coerceAtLeast(1)
        items[idx] = current.copy(item = current.item.withTimerSpec(DailyRoutineTimerSpec.defaultFor(setCount)))
        expandedWaveTimerUids[uid] = true
    }

    fun updateExerciseSetsCount(uid: String, newSetsCount: Int) {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return
        val current = items[idx]
        val payload = current.item as? DailyRoutineItem.StandaloneExercise ?: return
        val spec = payload.targetSpec ?: return
        val cleanSets = newSetsCount.coerceIn(1, 50)
        items[idx] = current.copy(
            item = payload.copy(
                targetSetsCount = cleanSets,
                targetSpec = resizeTargetSpecSetsCount(spec, cleanSets),
                timerSpec = payload.timerSpec?.resizedTo(cleanSets)
            )
        )
    }

    private inline fun transformStandaloneSpec(
        uid: String,
        transform: (setsCount: Int, spec: RoutineExerciseTargetSpec) -> RoutineExerciseTargetSpec
    ) {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return
        val current = items[idx]
        val payload = current.item as? DailyRoutineItem.StandaloneExercise ?: return
        val spec = payload.targetSpec ?: return
        val sets = (payload.targetSetsCount ?: 4).coerceAtLeast(1)
        items[idx] = current.copy(
            item = payload.copy(
                targetSetsCount = sets,
                targetSpec = transform(sets, spec)
            )
        )
    }

    fun updateExerciseMetric(uid: String, newMetric: ExerciseTargetMetric) {
        val cache = exerciseMetricCaches.getOrPut(uid) { mutableMapOf() }
        transformStandaloneSpec(uid) { sets, spec ->
            switchSpecMetricWithCache(spec, newMetric, sets, cache)
        }
    }

    fun updateExerciseTargetMode(uid: String, newMode: TargetMode) {
        transformStandaloneSpec(uid) { sets, spec -> switchSpecMode(spec, newMode, sets) }
    }

    fun updateExerciseFixedValue(uid: String, newValue: Int) {
        transformStandaloneSpec(uid) { sets, spec -> updateSpecFixedValue(spec, newValue, sets) }
    }

    fun updateExercisePerSetValue(uid: String, setIndex: Int, newValue: Int) {
        transformStandaloneSpec(uid) { sets, spec -> updateSpecPerSetValue(spec, setIndex, newValue, sets) }
    }

    fun applyExercisePattern(uid: String, pattern: ExerciseSetPattern) {
        transformStandaloneSpec(uid) { sets, spec -> applyPatternToTargetSpec(spec, pattern, sets) }
    }

    fun enableBlockTargets(
        uid: String,
        exercisesById: Map<Long, Exercise> = emptyMap(),
        defaultSetsCount: Int = 4
    ) {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return
        val current = items[idx]
        val payload = current.item as? DailyRoutineItem.BlockRef ?: return
        val blockExercises = payload.resolvedBlock?.exercises.orEmpty()
        if (blockExercises.isEmpty()) return

        if (!payload.hasConfiguredTargets) {
            val sets = defaultSetsCount.coerceAtLeast(1)
            val byId = linkedMapOf<Long, RoutineExerciseTargetSpec>()
            val byName = linkedMapOf<String, RoutineExerciseTargetSpec>()
            blockExercises.forEach { abEx ->
                val metric = exercisesById[abEx.id]?.let {
                    ExerciseTargetMetric.fromLibraryMetricType(it.metricType)
                } ?: ExerciseTargetMetric.REPS
                val spec = defaultTargetSpecForMetric(metric, sets)
                if (abEx.id > 0L) byId[abEx.id] = spec
                val lower = abEx.name.trim().lowercase()
                if (lower.isNotEmpty()) byName[lower] = spec
            }
            items[idx] = current.copy(
                item = payload.copy(
                    targetSetsCount = sets,
                    exerciseTargets = byId,
                    exerciseTargetsByName = byName
                )
            )
            val firstEx = blockExercises.first()
            expandedBlockExerciseKeys[uid] = if (firstEx.id > 0L) "id:${firstEx.id}" else "name:${firstEx.name.trim().lowercase()}"
        }
        expandedTargetUids[uid] = true
    }

    fun clearBlockTargets(uid: String) {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return
        val current = items[idx]
        val payload = current.item as? DailyRoutineItem.BlockRef ?: return
        items[idx] = current.copy(
            item = payload.copy(
                targetSetsCount = null,
                exerciseTargets = emptyMap(),
                exerciseTargetsByName = emptyMap()
            )
        )
        expandedTargetUids.remove(uid)
        expandedBlockExerciseKeys.remove(uid)
        exerciseMetricCaches.keys.filter { it.startsWith("$uid#") && !it.startsWith("$uid#alt:") }.toList().forEach {
            exerciseMetricCaches.remove(it)
        }
    }

    fun updateBlockSetsCount(uid: String, newSetsCount: Int) {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return
        val current = items[idx]
        val payload = current.item as? DailyRoutineItem.BlockRef ?: return
        val cleanSets = newSetsCount.coerceIn(1, 50)
        items[idx] = current.copy(
            item = payload.copy(
                targetSetsCount = cleanSets,
                exerciseTargets = payload.exerciseTargets.mapValues { (_, s) ->
                    resizeTargetSpecSetsCount(s, cleanSets)
                },
                exerciseTargetsByName = payload.exerciseTargetsByName.mapValues { (_, s) ->
                    resizeTargetSpecSetsCount(s, cleanSets)
                },
                timerSpec = payload.timerSpec?.resizedTo(cleanSets)
            )
        )
    }

    private inline fun transformBlockExerciseSpec(
        uid: String,
        exerciseId: Long,
        exerciseName: String,
        transform: (setsCount: Int, spec: RoutineExerciseTargetSpec) -> RoutineExerciseTargetSpec
    ) {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return
        val current = items[idx]
        val payload = current.item as? DailyRoutineItem.BlockRef ?: return
        val sets = (payload.targetSetsCount ?: 4).coerceAtLeast(1)
        val lower = exerciseName.trim().lowercase()
        val existingSpec = (if (exerciseId > 0L) payload.exerciseTargets[exerciseId] else null)
            ?: payload.exerciseTargetsByName[lower]
            ?: defaultTargetSpecForMetric(ExerciseTargetMetric.REPS, sets)
        val updatedSpec = transform(sets, existingSpec)
        val nextById = payload.exerciseTargets.toMutableMap()
        val nextByName = payload.exerciseTargetsByName.toMutableMap()
        if (exerciseId > 0L) nextById[exerciseId] = updatedSpec
        if (lower.isNotEmpty()) nextByName[lower] = updatedSpec
        items[idx] = current.copy(
            item = payload.copy(
                targetSetsCount = sets,
                exerciseTargets = nextById,
                exerciseTargetsByName = nextByName
            )
        )
    }

    fun updateBlockExerciseMetric(
        uid: String,
        exerciseId: Long,
        exerciseName: String,
        newMetric: ExerciseTargetMetric
    ) {
        val cacheKey = if (exerciseId > 0L) "$uid#id:$exerciseId" else "$uid#name:${exerciseName.trim().lowercase()}"
        val cache = exerciseMetricCaches.getOrPut(cacheKey) { mutableMapOf() }
        transformBlockExerciseSpec(uid, exerciseId, exerciseName) { sets, spec ->
            switchSpecMetricWithCache(spec, newMetric, sets, cache)
        }
    }

    fun updateBlockExerciseTargetMode(
        uid: String,
        exerciseId: Long,
        exerciseName: String,
        newMode: TargetMode
    ) {
        transformBlockExerciseSpec(uid, exerciseId, exerciseName) { sets, spec ->
            switchSpecMode(spec, newMode, sets)
        }
    }

    fun updateBlockExerciseFixedValue(
        uid: String,
        exerciseId: Long,
        exerciseName: String,
        newValue: Int
    ) {
        transformBlockExerciseSpec(uid, exerciseId, exerciseName) { sets, spec ->
            updateSpecFixedValue(spec, newValue, sets)
        }
    }

    fun updateBlockExercisePerSetValue(
        uid: String,
        exerciseId: Long,
        exerciseName: String,
        setIndex: Int,
        newValue: Int
    ) {
        transformBlockExerciseSpec(uid, exerciseId, exerciseName) { sets, spec ->
            updateSpecPerSetValue(spec, setIndex, newValue, sets)
        }
    }

    fun applyBlockExercisePattern(
        uid: String,
        exerciseId: Long,
        exerciseName: String,
        pattern: ExerciseSetPattern
    ) {
        transformBlockExerciseSpec(uid, exerciseId, exerciseName) { sets, spec ->
            applyPatternToTargetSpec(spec, pattern, sets)
        }
    }

    fun moveUp(index: Int) {
        moveListItemByDelta(items, index, -1)
    }

    fun moveDown(index: Int) {
        moveListItemByDelta(items, index, +1)
    }

    fun moveDelta(index: Int, delta: Int): Pair<Int, Int>? =
        moveListItemByDelta(items, index, delta)

    fun applyOrderByUids(orderedUids: List<String>) {
        if (items.size <= 1) return
        val byUid = items.associateBy { it.uid }
        val seen = HashSet<String>(orderedUids.size)
        val reordered = buildList {
            orderedUids.forEach { uid ->
                if (seen.add(uid)) {
                    byUid[uid]?.let { add(it) }
                }
            }
            items.forEach { existing ->
                if (seen.add(existing.uid)) add(existing)
            }
        }
        items.clear()
        items.addAll(reordered)
    }

    fun removeAtWithSnapshot(index: Int): RemovedRoutineComposerItem? {
        if (index !in items.indices) return null
        val removed = items.removeAt(index)
        val wasExpanded = expandedTargetUids.remove(removed.uid) == true
        val expandedBlockExKey = expandedBlockExerciseKeys.remove(removed.uid)
        expandedAlternativesUids.remove(removed.uid)
        val snapshot = RemovedRoutineComposerItem(
            entry = removed,
            originalIndex = index,
            wasTargetExpanded = wasExpanded,
            expandedBlockExKey = expandedBlockExKey
        )
        recentlyRemoved.add(0, snapshot)
        while (recentlyRemoved.size > MAX_RECENTLY_REMOVED) {
            val evicted = recentlyRemoved.removeAt(recentlyRemoved.lastIndex)
            exerciseMetricCaches.remove(evicted.entry.uid)
            exerciseMetricCaches.keys.filter { it.startsWith("${evicted.entry.uid}#") }.toList().forEach {
                exerciseMetricCaches.remove(it)
            }
        }
        return snapshot
    }

    fun removeAt(index: Int) {
        removeAtWithSnapshot(index)
    }

    fun restoreRemovedItem(uid: String): Boolean {
        val idx = recentlyRemoved.indexOfFirst { it.entry.uid == uid }
        if (idx < 0) return false
        val snap = recentlyRemoved.removeAt(idx)
        if (items.any { it.uid == snap.entry.uid }) return false
        val targetIndex = snap.originalIndex.coerceIn(0, items.size)
        items.add(targetIndex, snap.entry)
        if (snap.wasTargetExpanded) {
            expandedTargetUids[snap.entry.uid] = true
        }
        if (snap.expandedBlockExKey != null) {
            expandedBlockExerciseKeys[snap.entry.uid] = snap.expandedBlockExKey
        }
        return true
    }

    fun clearRecentlyRemoved() {
        recentlyRemoved.forEach { evicted ->
            exerciseMetricCaches.remove(evicted.entry.uid)
            exerciseMetricCaches.keys.filter { it.startsWith("${evicted.entry.uid}#") }.toList().forEach {
                exerciseMetricCaches.remove(it)
            }
        }
        recentlyRemoved.clear()
    }

    fun clearBlockTargetsWithSnapshot(uid: String): ComposerRoutineItem? {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return null
        val current = items[idx]
        val payload = current.item as? DailyRoutineItem.BlockRef ?: return null
        if (!payload.hasConfiguredTargets) return null
        clearBlockTargets(uid)
        return current
    }

    fun clearExerciseTargetsWithSnapshot(uid: String): ComposerRoutineItem? {
        val idx = items.indexOfFirst { it.uid == uid }
        if (idx < 0) return null
        val current = items[idx]
        val payload = current.item as? DailyRoutineItem.StandaloneExercise ?: return null
        if (!payload.hasConfiguredTarget && !payload.hasAdvancedSetSetup) return null
        clearExerciseTargets(uid)
        return current
    }

    fun restoreItemPayload(snapshot: ComposerRoutineItem): Boolean {
        val idx = items.indexOfFirst { it.uid == snapshot.uid }
        if (idx < 0) return false
        items[idx] = snapshot
        expandedTargetUids[snapshot.uid] = true
        return true
    }

    fun refreshResolvedReferences(
        availableBlocks: List<AvailableBlock>,
        exercises: List<Exercise>
    ) {
        val blocksById = availableBlocks.associateBy { it.id }
        val blocksByLower = availableBlocks.associateBy { it.title.trim().lowercase() }
        val exById = exercises.associateBy { it.id }
        val exByLower = exercises.associateBy { it.name.trim().lowercase() }
        for (idx in items.indices) {
            val entry = items[idx]
            val payload = entry.item
            val resolvedAlts = payload.alternatives.map { alt ->
                when (alt) {
                    is DailyRoutineAlternative.BlockRef -> {
                        val resolved = alt.blockId.takeIf { it > 0L }?.let { blocksById[it] }
                            ?: blocksByLower[alt.blockTitle.trim().lowercase()]
                        if (resolved != null && resolved != alt.resolvedBlock) {
                            alt.copy(resolvedBlock = resolved)
                        } else {
                            alt
                        }
                    }
                    is DailyRoutineAlternative.StandaloneExercise -> {
                        val resolved = alt.exerciseId.takeIf { it > 0L }?.let { exById[it] }
                            ?: exByLower[alt.exerciseName.trim().lowercase()]
                        if (resolved != null && resolved != alt.resolvedExercise) {
                            alt.copy(resolvedExercise = resolved)
                        } else {
                            alt
                        }
                    }
                }
            }
            val altsChanged = resolvedAlts != payload.alternatives
            when (payload) {
                is DailyRoutineItem.BlockRef -> {
                    val resolved = payload.blockId.takeIf { it > 0L }?.let { blocksById[it] }
                        ?: blocksByLower[payload.blockTitle.trim().lowercase()]
                    if ((resolved != null && resolved != payload.resolvedBlock) || altsChanged) {
                        items[idx] = entry.copy(
                            item = payload.copy(
                                resolvedBlock = resolved ?: payload.resolvedBlock,
                                alternatives = resolvedAlts
                            )
                        )
                    }
                }
                is DailyRoutineItem.StandaloneExercise -> {
                    val resolved = payload.exerciseId.takeIf { it > 0L }?.let { exById[it] }
                        ?: exByLower[payload.exerciseName.trim().lowercase()]
                    if ((resolved != null && resolved != payload.resolvedExercise) || altsChanged) {
                        items[idx] = entry.copy(
                            item = payload.copy(
                                resolvedExercise = resolved ?: payload.resolvedExercise,
                                alternatives = resolvedAlts
                            )
                        )
                    }
                }
            }
        }
    }

    fun toDailyRoutineItems(): List<DailyRoutineItem> =
        items.map { entry ->
            val cleanAlts = entry.item.alternatives.map { alt ->
                when (alt) {
                    is DailyRoutineAlternative.BlockRef -> alt
                    is DailyRoutineAlternative.StandaloneExercise -> alt.copy(note = alt.note.trim())
                }
            }
            when (val payload = entry.item) {
                is DailyRoutineItem.BlockRef -> payload.copy(alternatives = cleanAlts)
                is DailyRoutineItem.StandaloneExercise -> payload.copy(
                    note = payload.note.trim(),
                    alternatives = cleanAlts
                )
            }
        }
}

private enum class RoutineComposerPickerMode {
    MAIN,
    PICK_BLOCKS,
    PICK_EXERCISES,
    PICK_ALTERNATIVES
}

private sealed interface PendingLibraryConflict {
    val kind: LibraryDraftKind
    val existingTitle: String
    val existingIsEdit: Boolean
    val requestedActionLabel: String

    data class RoutineConflict(
        override val existingTitle: String,
        override val existingIsEdit: Boolean,
        val requestedRoutine: DailyRoutine?
    ) : PendingLibraryConflict {
        override val kind = LibraryDraftKind.ROUTINE
        override val requestedActionLabel =
            if (requestedRoutine == null) "a new routine" else "\"${requestedRoutine.title}\""
    }

    data class ComplexConflict(
        override val existingTitle: String,
        override val existingIsEdit: Boolean,
        val requestedBlock: AvailableBlock?
    ) : PendingLibraryConflict {
        override val kind = LibraryDraftKind.COMPLEX
        override val requestedActionLabel =
            if (requestedBlock == null) "a new complex" else "\"${requestedBlock.title}\""
    }

    data class ExerciseConflict(
        override val existingTitle: String,
        override val existingIsEdit: Boolean,
        val requestedExercise: Exercise?
    ) : PendingLibraryConflict {
        override val kind = LibraryDraftKind.EXERCISE
        override val requestedActionLabel =
            if (requestedExercise == null) "a new exercise" else "\"${requestedExercise.name}\""
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    viewModel: AppViewModel,
    outerPadding: PaddingValues,
    onOpenDrawer: () -> Unit = {},
    onOpenTimer: () -> Unit = {},
    onLogBlock: (Long) -> Unit = {},
    onLogRoutine: (Long) -> Unit = {}
) {
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val isometricLogs by viewModel.isometricLogs.collectAsStateWithLifecycle()
    val availableBlocks by viewModel.availableBlocks.collectAsStateWithLifecycle()
    val dailyRoutines by viewModel.dailyRoutines.collectAsStateWithLifecycle()
    val routinesWithBlocks by viewModel.routinesWithBlocks.collectAsStateWithLifecycle()
    val repMaxes by viewModel.repMaxes.collectAsStateWithLifecycle()
    val cycleGoals by viewModel.cycleGoals.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val weightUnit by viewModel.weightUnit.collectAsStateWithLifecycle()
    val demoMode by viewModel.demoMode.collectAsStateWithLifecycle()
    val pendingLibraryTab by viewModel.pendingLibraryTab.collectAsStateWithLifecycle()
    val libraryDrafts by viewModel.libraryDrafts.collectAsStateWithLifecycle()
    val libraryDraftsSummary by viewModel.libraryDraftsSummary.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var selectedIsometricExerciseId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedFootRehabExerciseId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedStandardExerciseId by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(pendingLibraryTab) {
        val target = viewModel.consumePendingLibraryTab()
        if (target != null && target in 0..3) {
            tab = target
        }
    }

    var openEditorKindName by rememberSaveable { mutableStateOf<String?>(null) }
    var openEditorTargetId by rememberSaveable { mutableStateOf<Long?>(null) }
    var openEditorNonce by rememberSaveable { mutableIntStateOf(0) }
    val openEditorKind = remember(openEditorKindName) {
        openEditorKindName?.let { runCatching { LibraryDraftKind.valueOf(it) }.getOrNull() }
    }
    var pendingConflict by remember { mutableStateOf<PendingLibraryConflict?>(null) }
    var pendingBannerDiscard by remember { mutableStateOf<LibraryDraftBannerItem?>(null) }

    var lastSeenDemoMode by remember { mutableStateOf(demoMode) }
    LaunchedEffect(demoMode) {
        if (demoMode != lastSeenDemoMode) {
            lastSeenDemoMode = demoMode
            openEditorKindName = null
            openEditorTargetId = null
            selectedIsometricExerciseId = null
            selectedFootRehabExerciseId = null
            selectedStandardExerciseId = null
            pendingConflict = null
            pendingBannerDiscard = null
        }
    }

    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var pendingCloudDeletes by remember { mutableIntStateOf(0) }
    var pendingDeleteExercise by remember { mutableStateOf<Exercise?>(null) }
    var showResetDemoConfirm by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            if (pendingCloudDeletes > 0) {
                pendingCloudDeletes = 0
                viewModel.commitDeferredCloudUpload()
            }
        }
    }

    val resumeDraftForKind: (LibraryDraftKind) -> Unit = { kind ->
        tab = kind.tabIndex
        val liveDrafts = viewModel.libraryDrafts.value
        val targetId = when (kind) {
            LibraryDraftKind.ROUTINE -> liveDrafts.routineDraft?.editingRoutineId
            LibraryDraftKind.COMPLEX -> liveDrafts.complexDraft?.editingComplexId
            LibraryDraftKind.EXERCISE -> liveDrafts.exerciseDraft?.editingExerciseId
        }
        openEditorKindName = kind.name
        openEditorTargetId = targetId
        openEditorNonce += 1
    }

    val showMinimizedDraftSnackbar: (LibraryDraftKind) -> Unit = { kind ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val res = snackbar.showSnackbar(
                message = "${kind.titleLabel} draft saved",
                actionLabel = "Resume",
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) {
                val liveSummary = viewModel.libraryDraftsSummary.value
                if (liveSummary.hasDraftForTab(kind.tabIndex)) {
                    resumeDraftForKind(kind)
                }
            }
        }
    }

    val openRoutineEditor: (DailyRoutine?) -> Unit = { requested ->
        val existing = libraryDrafts.routineDraft
        when (resolveLibraryDraftOpenAction(existing?.editingRoutineId, existing?.hasUnsavedChanges() == true, requested?.id)) {
            LibraryDraftConflictAction.OPEN_FRESH,
            LibraryDraftConflictAction.RESUME_EXISTING -> {
                openEditorKindName = LibraryDraftKind.ROUTINE.name
                openEditorTargetId = requested?.id
                openEditorNonce += 1
            }
            LibraryDraftConflictAction.PROMPT_CONFLICT -> {
                val banner = existing?.toBannerItem()
                pendingConflict = PendingLibraryConflict.RoutineConflict(
                    existingTitle = banner?.title.orEmpty(),
                    existingIsEdit = existing?.editingRoutineId != null,
                    requestedRoutine = requested
                )
            }
        }
    }

    val openComplexEditor: (AvailableBlock?) -> Unit = { requested ->
        val existing = libraryDrafts.complexDraft
        when (resolveLibraryDraftOpenAction(existing?.editingComplexId, existing?.hasUnsavedChanges() == true, requested?.id)) {
            LibraryDraftConflictAction.OPEN_FRESH,
            LibraryDraftConflictAction.RESUME_EXISTING -> {
                openEditorKindName = LibraryDraftKind.COMPLEX.name
                openEditorTargetId = requested?.id
                openEditorNonce += 1
            }
            LibraryDraftConflictAction.PROMPT_CONFLICT -> {
                val banner = existing?.toBannerItem()
                pendingConflict = PendingLibraryConflict.ComplexConflict(
                    existingTitle = banner?.title.orEmpty(),
                    existingIsEdit = existing?.editingComplexId != null,
                    requestedBlock = requested
                )
            }
        }
    }

    val openExerciseEditor: (Exercise?) -> Unit = { requested ->
        val existing = libraryDrafts.exerciseDraft
        when (resolveLibraryDraftOpenAction(existing?.editingExerciseId, existing?.hasUnsavedChanges() == true, requested?.id)) {
            LibraryDraftConflictAction.OPEN_FRESH,
            LibraryDraftConflictAction.RESUME_EXISTING -> {
                openEditorKindName = LibraryDraftKind.EXERCISE.name
                openEditorTargetId = requested?.id
                openEditorNonce += 1
            }
            LibraryDraftConflictAction.PROMPT_CONFLICT -> {
                val banner = existing?.toBannerItem()
                pendingConflict = PendingLibraryConflict.ExerciseConflict(
                    existingTitle = banner?.title.orEmpty(),
                    existingIsEdit = existing?.editingExerciseId != null,
                    requestedExercise = requested
                )
            }
        }
    }
    var showMenu by remember { mutableStateOf(false) }
    var showImportConfirm by remember { mutableStateOf(false) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        uri?.let {
            viewModel.exportBackup(context.contentResolver, it) { ok ->
                scope.launch { snackbar.showSnackbar(if (ok) "Backup exported" else "Export failed") }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingImportUri = uri
            showImportConfirm = true
        }
    }

    var routineSearch by remember { mutableStateOf("") }
    var exerciseSearch by remember { mutableStateOf("") }
    var exerciseCategoryFilter by remember { mutableStateOf<ExerciseCategory?>(null) }
    var blockSearch by remember { mutableStateOf("") }

    var activeShareCode by remember { mutableStateOf<String?>(null) }
    var showImportModal by remember { mutableStateOf(false) }
    var showCommunityModal by remember { mutableStateOf(false) }
    var showWorkoutAssistantSheet by remember { mutableStateOf(false) }

    val filteredDailyRoutines = remember(dailyRoutines, routineSearch) {
        DailyRoutineCodec.filterDailyRoutines(dailyRoutines, routineSearch)
    }
    val standardExercises = remember(exercises) {
        exercises.filter { !it.category.isCompletionOnly }
    }
    val isometricExercises = remember(exercises) {
        exercises.filter { it.category == ExerciseCategory.ISOMETRIC }
    }
    val footRehabExercises = remember(exercises) {
        exercises.filter { it.category == ExerciseCategory.FOOT_REHAB }
    }
    val filteredExercises = remember(standardExercises, exerciseSearch, exerciseCategoryFilter) {
        standardExercises.filter { ex ->
            val matchesCategory = exerciseCategoryFilter == null || ex.category == exerciseCategoryFilter
            val matchesSearch = exerciseSearch.isBlank() || ex.name.lowercase().contains(exerciseSearch.trim().lowercase())
            matchesCategory && matchesSearch
        }
    }
    val filteredAvailableBlocks = remember(availableBlocks, blockSearch) {
        AvailableBlockCodec.filterAvailableBlocks(availableBlocks, blockSearch)
    }

    val userRole by viewModel.userRole.collectAsStateWithLifecycle()
    val tabLabels = remember(dailyRoutines.size, availableBlocks.size, standardExercises.size, isometricExercises.size, footRehabExercises.size) {
        formatLibraryTabLabels(dailyRoutines.size, availableBlocks.size, standardExercises.size, isometricExercises.size, footRehabExercises.size)
    }

    Scaffold(
        modifier = Modifier.padding(bottom = outerPadding.calculateBottomPadding()),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Library", fontWeight = FontWeight.Bold)
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (userRole.isCoach) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                if (userRole.isCoach) "COACH" else "ATHLETE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Filled.Menu, contentDescription = "Open Menu")
                    }
                },
                actions = {
                    IconButton(onClick = onOpenTimer) {
                        Icon(Icons.Filled.Timer, contentDescription = "Quick Timer")
                    }
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "More")
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Import from Notes") },
                            leadingIcon = { Icon(Icons.Filled.ContentPaste, contentDescription = null) },
                            onClick = { showMenu = false; showWorkoutAssistantSheet = true }
                        )
                        DropdownMenuItem(
                            text = { Text("Import Code") },
                            leadingIcon = { Icon(Icons.Filled.CloudDownload, contentDescription = null) },
                            onClick = { showMenu = false; showImportModal = true }
                        )
                        DropdownMenuItem(
                            text = { Text("Community Library") },
                            leadingIcon = { Icon(Icons.Filled.Public, contentDescription = null) },
                            onClick = { showMenu = false; showCommunityModal = true }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Export backup (CSV)") },
                            onClick = {
                                showMenu = false
                                exportLauncher.launch("crosstraining-backup-${LocalDate.now()}.csv")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Import backup (CSV)") },
                            onClick = {
                                showMenu = false
                                importLauncher.launch(arrayOf("text/*", "application/octet-stream"))
                            }
                        )
                        if (demoMode) {
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Reset demo data") },
                                onClick = {
                                    showMenu = false
                                    showResetDemoConfirm = true
                                }
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (tab != 3 && tab != 4) {
                FloatingActionButton(onClick = {
                    when (tab) {
                        0 -> openRoutineEditor(null)
                        1 -> openComplexEditor(null)
                        else -> openExerciseEditor(null)
                    }
                }) { Icon(Icons.Filled.Add, contentDescription = "Add") }
            }
        }
    ) { pad ->
        Column(modifier = Modifier.padding(pad)) {
            val tabCounts = listOf(dailyRoutines.size, availableBlocks.size, standardExercises.size, isometricExercises.size, footRehabExercises.size)
            val renderTab: @Composable (Int, String) -> Unit = { index, label ->
                val tabHasDraft = libraryDraftsSummary.hasDraftForTab(index)
                val tabSemantics = formatLibraryTabContentDescription(index, tabCounts[index], hasDraft = tabHasDraft)
                Tab(
                    selected = tab == index,
                    onClick = { tab = index },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = tabSemantics },
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 13.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                fontWeight = if (tab == index) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (tabHasDraft) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                    }
                )
            }
            // Always use ScrollableTabRow for 5 tabs so labels never clip on narrow phones
            ScrollableTabRow(selectedTabIndex = tab, edgePadding = 12.dp) {
                tabLabels.forEachIndexed { index, label -> renderTab(index, label) }
            }
            val currentTabBanner = libraryDraftsSummary.bannerForTab(tab)
            var lastTabBanner by remember(tab) { mutableStateOf<LibraryDraftBannerItem?>(null) }
            if (currentTabBanner != null) {
                lastTabBanner = currentTabBanner
            }
            AnimatedVisibility(
                visible = currentTabBanner != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                lastTabBanner?.let { banner ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        LibraryDraftBanner(
                            item = banner,
                            onResume = { resumeDraftForKind(banner.kind) },
                            onRequestDiscard = { pendingBannerDiscard = banner }
                        )
                    }
                }
            }
            when (tab) {
                0 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = routineSearch,
                            onValueChange = { routineSearch = it },
                            placeholder = {
                                Text(
                                    librarySearchPlaceholder(0),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = {
                                if (routineSearch.isNotEmpty()) {
                                    IconButton(onClick = { routineSearch = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (filteredDailyRoutines.isEmpty()) {
                        EmptyState(
                            if (routineSearch.isNotBlank()) "No daily routines match '$routineSearch'."
                            else "No daily routines yet. Tap + to combine your Complexes and Exercises into a Daily Routine, or create one via MCP."
                        )
                    } else {
                        ScreenList {
                            items(filteredDailyRoutines, key = { it.id }) { routine ->
                                val lastDateFormatted = remember(routine.id, routine.title, sessions) {
                                    DailyRoutineCodec.resolveLastDailyRoutineSessionDate(routine, sessions)
                                }
                                DailyRoutineCard(
                                    routine = routine,
                                    lastDateFormatted = lastDateFormatted,
                                    hasUnsavedDraft = libraryDraftsSummary.editingRoutineId == routine.id,
                                    onLogRoutine = { onLogRoutine(routine.id) },
                                    onEdit = { openRoutineEditor(routine) },
                                    onDuplicate = { viewModel.duplicateDailyRoutine(routine) },
                                    onDelete = {
                                        pendingCloudDeletes += 1
                                        scope.launch {
                                            var completedNormally = false
                                            try {
                                                val backup = viewModel.deleteDailyRoutineWithUndo(routine)
                                                if (backup == null) {
                                                    completedNormally = true
                                                    return@launch
                                                }
                                                val undone = snackbar.showUndoSnackbar("Removed \"${routine.title}\"")
                                                completedNormally = true
                                                if (undone) {
                                                    viewModel.restoreRoutineBackup(backup)
                                                } else {
                                                    viewModel.commitDeferredCloudUpload()
                                                }
                                            } finally {
                                                if (completedNormally) {
                                                    pendingCloudDeletes = (pendingCloudDeletes - 1).coerceAtLeast(0)
                                                }
                                            }
                                        }
                                    },
                                    onCleanMissingBlocks = {
                                        viewModel.cleanMissingBlocksFromDailyRoutine(routine)
                                    }
                                )
                            }
                        }
                    }
                }

                1 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = blockSearch,
                            onValueChange = { blockSearch = it },
                            placeholder = {
                                Text(
                                    librarySearchPlaceholder(1),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = {
                                if (blockSearch.isNotEmpty()) {
                                    IconButton(onClick = { blockSearch = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (filteredAvailableBlocks.isEmpty()) {
                        EmptyState(
                            if (blockSearch.isNotBlank()) "No complexes match '$blockSearch'."
                            else "No complexes yet. Sync via MCP or tap + to add one."
                        )
                    } else {
                        ScreenList {
                            items(filteredAvailableBlocks, key = { it.id }) { block ->
                                val lastSummary = remember(block.id, block.title, sessions, exercises, weightUnit) {
                                    AvailableBlockCodec.resolveLastBlockSession(block, sessions, exercises, weightUnit)
                                }
                                AvailableBlockCard(
                                    block = block,
                                    lastSessionSummary = lastSummary,
                                    hasUnsavedDraft = libraryDraftsSummary.editingComplexId == block.id,
                                    onLogBlock = { onLogBlock(block.id) },
                                    onEdit = { openComplexEditor(block) },
                                    onDuplicate = { viewModel.duplicateAvailableBlock(block) },
                                    onDelete = {
                                        pendingCloudDeletes += 1
                                        scope.launch {
                                            var completedNormally = false
                                            try {
                                                val backup = viewModel.deleteAvailableBlockWithUndo(block)
                                                if (backup == null) {
                                                    completedNormally = true
                                                    return@launch
                                                }
                                                val undone = snackbar.showUndoSnackbar("Removed \"${block.title}\"")
                                                completedNormally = true
                                                if (undone) {
                                                    viewModel.restoreRoutineBackup(backup)
                                                } else {
                                                    viewModel.commitDeferredCloudUpload()
                                                }
                                            } finally {
                                                if (completedNormally) {
                                                    pendingCloudDeletes = (pendingCloudDeletes - 1).coerceAtLeast(0)
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                2 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = exerciseSearch,
                            onValueChange = { exerciseSearch = it },
                            placeholder = { Text(librarySearchPlaceholder(2)) },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        )

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = exerciseCategoryFilter == null,
                                onClick = { exerciseCategoryFilter = null },
                                label = { Text("All", style = MaterialTheme.typography.labelSmall) }
                            )
                            ExerciseCategory.entries
                                .filter { !it.isCompletionOnly }
                                .forEach { cat ->
                                FilterChip(
                                    selected = exerciseCategoryFilter == cat,
                                    onClick = {
                                        exerciseCategoryFilter = if (exerciseCategoryFilter == cat) null else cat
                                    },
                                    label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }

                    if (filteredExercises.isEmpty()) {
                        EmptyState(
                            if (exerciseSearch.isNotBlank() || exerciseCategoryFilter != null) "No exercises match your filter."
                            else "No exercises yet. Tap + to add one."
                        )
                    } else {
                        ScreenList {
                            items(filteredExercises, key = { it.id }) { ex ->
                                CompactExerciseCard(
                                    exercise = ex,
                                    hasUnsavedDraft = libraryDraftsSummary.editingExerciseId == ex.id,
                                    onClick = { selectedStandardExerciseId = ex.id },
                                    onEdit = { openExerciseEditor(ex) },
                                    onDelete = {
                                        val impact = computeExerciseDeleteImpact(
                                            exerciseId = ex.id,
                                            repMaxes = repMaxes,
                                            cycleGoals = cycleGoals,
                                            routinesWithBlocks = routinesWithBlocks,
                                            sessions = sessions,
                                            exerciseName = ex.name
                                        )
                                        if (impact.hasImpact) {
                                            pendingDeleteExercise = ex
                                        } else {
                                            viewModel.deleteExercise(ex)
                                            scope.launch {
                                                val undone = snackbar.showUndoSnackbar("Removed \"${ex.name}\"")
                                                if (undone) {
                                                    viewModel.restoreExercise(ex)
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
                4 -> {
                    FootRehabLibraryTab(
                        exercises = footRehabExercises,
                        footRehabLogs = isometricLogs,
                        onExerciseClick = { ex -> selectedFootRehabExerciseId = ex.id },
                        onQuickLog = { ex ->
                            val logId = viewModel.logIsometric(
                                exerciseId = ex.id,
                                sourceType = com.fractanomics.crosstraining.data.model.IsometricLogSource.STANDALONE,
                                onError = {
                                    scope.launch {
                                        snackbar.showSnackbar("Couldn't save log. Try again.")
                                    }
                                }
                            )
                            val nowTime = java.time.LocalTime.now().format(
                                java.time.format.DateTimeFormatter.ofPattern("HH:mm")
                            )
                            scope.launch {
                                val undone = snackbar.showUndoSnackbar("Logged ${ex.name} · $nowTime")
                                if (undone) {
                                    viewModel.softDeleteIsometricLog(logId)
                                }
                            }
                        }
                    )
                }
                3 -> {
                    IsometricsLibraryTab(
                        exercises = isometricExercises,
                        isometricLogs = isometricLogs,
                        onExerciseClick = { ex -> selectedIsometricExerciseId = ex.id },
                        onQuickLog = { ex ->
                            val logId = viewModel.logIsometric(
                                exerciseId = ex.id,
                                sourceType = com.fractanomics.crosstraining.data.model.IsometricLogSource.STANDALONE,
                                onError = {
                                    scope.launch {
                                        snackbar.showSnackbar("Couldn't save log. Try again.")
                                    }
                                }
                            )
                            val nowTime = java.time.LocalTime.now().format(
                                java.time.format.DateTimeFormatter.ofPattern("HH:mm")
                            )
                            scope.launch {
                                val undone = snackbar.showUndoSnackbar("Logged ${ex.name} · $nowTime")
                                if (undone) {
                                    viewModel.softDeleteIsometricLog(logId)
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    val activeIsometricExercise = remember(selectedIsometricExerciseId, exercises) {
        selectedIsometricExerciseId?.let { id -> exercises.firstOrNull { it.id == id } }
    }
    if (activeIsometricExercise != null) {
        val routineNamesById = remember(dailyRoutines) {
            dailyRoutines.associate { it.id to it.title }
        }
        IsometricDetailSheet(
            exercise = activeIsometricExercise,
            logs = isometricLogs,
            routineNamesById = routineNamesById,
            onDismiss = { selectedIsometricExerciseId = null },
            onLogDone = {
                val logId = viewModel.logIsometric(
                    exerciseId = activeIsometricExercise.id,
                    sourceType = com.fractanomics.crosstraining.data.model.IsometricLogSource.STANDALONE,
                    onError = {
                        scope.launch {
                            snackbar.showSnackbar("Couldn't save log. Try again.")
                        }
                    }
                )
                val nowTime = java.time.LocalTime.now().format(
                    java.time.format.DateTimeFormatter.ofPattern("HH:mm")
                )
                scope.launch {
                    val undone = snackbar.showUndoSnackbar("Logged ${activeIsometricExercise.name} · $nowTime")
                    if (undone) {
                        viewModel.softDeleteIsometricLog(logId)
                    }
                }
            },
            onDeleteLog = { log ->
                viewModel.softDeleteIsometricLog(log.id)
                scope.launch {
                    val undone = snackbar.showUndoSnackbar("Removed isometric log")
                    if (undone) {
                        viewModel.restoreIsometricLog(log.id)
                    }
                }
            },
            onStartTimer = { workSec, restSec ->
                viewModel.requestIsometricTimerLaunch(
                    com.fractanomics.crosstraining.ui.IsometricTimerLaunchRequest(
                        exerciseId = activeIsometricExercise.id,
                        exerciseName = activeIsometricExercise.name,
                        workSeconds = workSec,
                        restSeconds = restSec,
                        totalRounds = com.fractanomics.crosstraining.data.IsometricCatalog.DEFAULT_TIMER_ROUNDS,
                        sourceType = com.fractanomics.crosstraining.data.model.IsometricLogSource.STANDALONE
                    )
                )
                selectedIsometricExerciseId = null
                onOpenTimer()
            }
        )
    }

    val activeFootRehabExercise = remember(selectedFootRehabExerciseId, exercises) {
        selectedFootRehabExerciseId?.let { id -> exercises.firstOrNull { it.id == id } }
    }
    if (activeFootRehabExercise != null) {
        val routineNamesById = remember(dailyRoutines) {
            dailyRoutines.associate { it.id to it.title }
        }
        FootRehabDetailSheet(
            exercise = activeFootRehabExercise,
            logs = isometricLogs,
            routineNamesById = routineNamesById,
            onDismiss = { selectedFootRehabExerciseId = null },
            onLogDone = {
                val logId = viewModel.logIsometric(
                    exerciseId = activeFootRehabExercise.id,
                    sourceType = com.fractanomics.crosstraining.data.model.IsometricLogSource.STANDALONE,
                    onError = {
                        scope.launch {
                            snackbar.showSnackbar("Couldn't save log. Try again.")
                        }
                    }
                )
                val nowTime = java.time.LocalTime.now().format(
                    java.time.format.DateTimeFormatter.ofPattern("HH:mm")
                )
                scope.launch {
                    val undone = snackbar.showUndoSnackbar("Logged ${activeFootRehabExercise.name} · $nowTime")
                    if (undone) {
                        viewModel.softDeleteIsometricLog(logId)
                    }
                }
            },
            onDeleteLog = { log ->
                viewModel.softDeleteIsometricLog(log.id)
                scope.launch {
                    val undone = snackbar.showUndoSnackbar("Removed foot strength log")
                    if (undone) {
                        viewModel.restoreIsometricLog(log.id)
                    }
                }
            },
            onStartTimer = { workSec, restSec ->
                viewModel.requestIsometricTimerLaunch(
                    com.fractanomics.crosstraining.ui.IsometricTimerLaunchRequest(
                        exerciseId = activeFootRehabExercise.id,
                        exerciseName = activeFootRehabExercise.name,
                        workSeconds = workSec,
                        restSeconds = restSec,
                        totalRounds = com.fractanomics.crosstraining.data.FootRehabCatalog.DEFAULT_TIMER_ROUNDS,
                        sourceType = com.fractanomics.crosstraining.data.model.IsometricLogSource.STANDALONE
                    )
                )
                selectedFootRehabExerciseId = null
                onOpenTimer()
            }
        )
    }

    val activeStandardExercise = remember(selectedStandardExerciseId, exercises) {
        selectedStandardExerciseId?.let { id -> exercises.firstOrNull { it.id == id } }
    }
    if (activeStandardExercise != null) {
        ExerciseDetailSheet(
            exercise = activeStandardExercise,
            repMaxes = repMaxes,
            onDismiss = { selectedStandardExerciseId = null },
            onEdit = {
                val target = activeStandardExercise
                selectedStandardExerciseId = null
                openExerciseEditor(target)
            }
        )
    }

    if (activeShareCode != null) {
        ShareWorkoutModalDialog(
            shareCode = activeShareCode!!,
            onDismiss = { activeShareCode = null }
        )
    }

    if (showImportModal) {
        ImportWorkoutModalDialog(
            onDismiss = { showImportModal = false },
            onImportCode = { code ->
                showImportModal = false
                scope.launch {
                    val payload = FirebaseSyncManager.getSharedWorkout(code)
                    if (payload != null) {
                        viewModel.importSharedWorkout(payload) { ok ->
                            scope.launch {
                                snackbar.showSnackbar(if (ok) "Imported '${payload.routineName}'!" else "Import failed")
                            }
                        }
                    } else {
                        snackbar.showSnackbar("Invalid or expired share code '$code'")
                    }
                }
            }
        )
    }

    if (showCommunityModal) {
        CommunityWorkoutsModalDialog(
            viewModel = viewModel,
            onDismiss = { showCommunityModal = false },
            onImportPayload = { payload ->
                viewModel.importSharedWorkout(payload) { ok ->
                    scope.launch {
                        snackbar.showSnackbar(if (ok) "Imported '${payload.routineName}' to library!" else "Import failed")
                    }
                }
            }
        )
    }

    if (showWorkoutAssistantSheet) {
        WorkoutJourneyAssistantSheet(
            viewModel = viewModel,
            onDismiss = { showWorkoutAssistantSheet = false },
            onSuccess = { routine, session ->
                scope.launch {
                    val msg = buildString {
                        append("Workout journey saved")
                        if (routine != null) append(" (Complex '${routine.name}')")
                        if (session != null) append(" (Session recorded)")
                    }
                    snackbar.showSnackbar(msg)
                }
            }
        )
    }

    val editorDemoMode = remember(openEditorKind, openEditorTargetId, openEditorNonce) { demoMode }
    when (openEditorKind) {
        LibraryDraftKind.EXERCISE -> {
            val seed = remember(openEditorKind, openEditorTargetId, openEditorNonce) {
                val parked = viewModel.libraryDrafts.value.exerciseDraft
                if (parked != null && parked.editingExerciseId == openEditorTargetId) {
                    parked
                } else {
                    ExerciseDraftSnapshot.fromExercise(
                        openEditorTargetId?.let { id -> exercises.firstOrNull { it.id == id } }
                    )
                }
            }
            ExerciseEditorSheet(
                sheetInstanceKey = "${openEditorTargetId ?: "new"}#$openEditorNonce#$editorDemoMode",
                initialSeed = seed,
                editorDemoMode = editorDemoMode,
                onDraftChanged = { snap, expectedMode ->
                    viewModel.updateExerciseDraft(snap, expectedDemoMode = expectedMode)
                },
                onFlushOnDispose = { snap, expectedMode ->
                    viewModel.flushExerciseDraftNow(snap, expectedDemoMode = expectedMode)
                },
                onMinimize = { snap, expectedMode ->
                    openEditorKindName = null
                    openEditorTargetId = null
                    if (snap.hasUnsavedChanges()) {
                        viewModel.flushExerciseDraftNow(snap, expectedDemoMode = expectedMode)
                        showMinimizedDraftSnackbar(LibraryDraftKind.EXERCISE)
                    } else {
                        viewModel.clearExerciseDraft()
                    }
                },
                onDiscard = {
                    viewModel.clearExerciseDraft()
                    openEditorKindName = null
                    openEditorTargetId = null
                },
                onSave = { name, category, metric, usesBodyWeight, editingExerciseId ->
                    val liveOriginal = editingExerciseId?.let { id ->
                        exercises.firstOrNull { it.id == id }
                    }
                    val effectiveUsesBw = metric == MetricType.WEIGHT || metric == MetricType.REPS
                    val resolvedUsesBw = effectiveUsesBw && usesBodyWeight
                    val toSave = if (liveOriginal != null) {
                        liveOriginal.copy(
                            name = name.trim(),
                            category = category,
                            metricType = metric,
                            unit = metric.defaultUnit,
                            tracksRepMax = metric.tracksRepMax,
                            usesBodyWeight = resolvedUsesBw
                        )
                    } else {
                        Exercise(
                            id = 0L,
                            name = name.trim(),
                            category = category,
                            metricType = metric,
                            unit = metric.defaultUnit,
                            tracksRepMax = metric.tracksRepMax,
                            usesBodyWeight = resolvedUsesBw
                        )
                    }
                    viewModel.saveExercise(toSave)
                    viewModel.clearExerciseDraft()
                    openEditorKindName = null
                    openEditorTargetId = null
                }
            )
        }

        LibraryDraftKind.COMPLEX -> {
            val seed = remember(openEditorKind, openEditorTargetId, openEditorNonce) {
                val parked = viewModel.libraryDrafts.value.complexDraft
                if (parked != null && parked.editingComplexId == openEditorTargetId) {
                    parked
                } else {
                    ComplexDraftSnapshot.fromAvailableBlock(
                        openEditorTargetId?.let { id -> availableBlocks.firstOrNull { it.id == id } }
                    )
                }
            }
            QuickCreateBlockSheet(
                sheetInstanceKey = "${openEditorTargetId ?: "new"}#$openEditorNonce#$editorDemoMode",
                initialSeed = seed,
                editorDemoMode = editorDemoMode,
                exercises = exercises,
                onCreateExercise = { name, onCreated ->
                    viewModel.getOrCreateExerciseForRoutine(
                        name = name,
                        category = ExerciseCategory.BARBELL,
                        metricType = MetricType.WEIGHT,
                        onCreated = onCreated
                    )
                },
                onDraftChanged = { snap, expectedMode ->
                    viewModel.updateComplexDraft(snap, expectedDemoMode = expectedMode)
                },
                onFlushOnDispose = { snap, expectedMode ->
                    viewModel.flushComplexDraftNow(snap, expectedDemoMode = expectedMode)
                },
                onMinimize = { snap, expectedMode ->
                    openEditorKindName = null
                    openEditorTargetId = null
                    if (snap.hasUnsavedChanges()) {
                        viewModel.flushComplexDraftNow(snap, expectedDemoMode = expectedMode)
                        showMinimizedDraftSnackbar(LibraryDraftKind.COMPLEX)
                    } else {
                        viewModel.clearComplexDraft()
                    }
                },
                onDiscard = {
                    viewModel.clearComplexDraft()
                    openEditorKindName = null
                    openEditorTargetId = null
                },
                onSave = { title, instructions, selectedExerciseIds, editingComplexId ->
                    val liveOriginal = editingComplexId?.let { id ->
                        availableBlocks.firstOrNull { it.id == id }
                    }
                    val resolvedExistingId = liveOriginal?.id ?: 0L
                    val resolvedTrackedPrs = liveOriginal?.trackedPrs
                        ?: seed.trackedPrs.map { TrackedPrSlot(it.movementId, it.movementName, it.rmReps) }
                    viewModel.saveAvailableBlock(
                        title = title,
                        instructions = instructions,
                        exerciseIds = selectedExerciseIds,
                        existingId = resolvedExistingId,
                        trackedPrs = resolvedTrackedPrs
                    )
                    viewModel.clearComplexDraft()
                    openEditorKindName = null
                    openEditorTargetId = null
                }
            )
        }

        LibraryDraftKind.ROUTINE -> {
            val seed = remember(openEditorKind, openEditorTargetId, openEditorNonce) {
                val parked = viewModel.libraryDrafts.value.routineDraft
                if (parked != null && parked.editingRoutineId == openEditorTargetId) {
                    parked
                } else {
                    RoutineDraftSnapshot.fromDailyRoutine(
                        openEditorTargetId?.let { id -> dailyRoutines.firstOrNull { it.id == id } }
                    )
                }
            }
            DailyRoutineComposerSheet(
                sheetInstanceKey = "${openEditorTargetId ?: "new"}#$openEditorNonce#$editorDemoMode",
                initialSeed = seed,
                editorDemoMode = editorDemoMode,
                availableBlocks = availableBlocks,
                exercises = exercises,
                onCreateExercise = { name, onCreated ->
                    viewModel.getOrCreateExerciseForRoutine(
                        name = name,
                        category = ExerciseCategory.BARBELL,
                        metricType = MetricType.WEIGHT,
                        onCreated = onCreated
                    )
                },
                onDraftChanged = { snap, expectedMode ->
                    viewModel.updateRoutineDraft(snap, expectedDemoMode = expectedMode)
                },
                onFlushOnDispose = { snap, expectedMode ->
                    viewModel.flushRoutineDraftNow(snap, expectedDemoMode = expectedMode)
                },
                onMinimize = { snap, expectedMode ->
                    openEditorKindName = null
                    openEditorTargetId = null
                    if (snap.hasUnsavedChanges()) {
                        viewModel.flushRoutineDraftNow(snap, expectedDemoMode = expectedMode)
                        showMinimizedDraftSnackbar(LibraryDraftKind.ROUTINE)
                    } else {
                        viewModel.clearRoutineDraft()
                    }
                },
                onDiscard = {
                    viewModel.clearRoutineDraft()
                    openEditorKindName = null
                    openEditorTargetId = null
                },
                onSave = { title, notes, items, editingRoutineId ->
                    val resolvedExistingId = editingRoutineId?.takeIf { id ->
                        dailyRoutines.any { it.id == id }
                    } ?: 0L
                    viewModel.saveDailyRoutine(
                        title = title,
                        notes = notes,
                        items = items,
                        existingId = resolvedExistingId
                    )
                    viewModel.clearRoutineDraft()
                    openEditorKindName = null
                    openEditorTargetId = null
                }
            )
        }

        null -> Unit
    }

    pendingBannerDiscard?.let { discardItem ->
        DiscardLibraryDraftDialog(
            kind = discardItem.kind,
            title = discardItem.title,
            isEditMode = discardItem.isEditMode,
            onDismiss = { pendingBannerDiscard = null },
            onConfirmDiscard = {
                pendingBannerDiscard = null
                when (discardItem.kind) {
                    LibraryDraftKind.ROUTINE -> viewModel.clearRoutineDraft()
                    LibraryDraftKind.COMPLEX -> viewModel.clearComplexDraft()
                    LibraryDraftKind.EXERCISE -> viewModel.clearExerciseDraft()
                }
            }
        )
    }

    pendingConflict?.let { conflict ->
        LibraryDraftConflictDialog(
            kind = conflict.kind,
            existingTitle = conflict.existingTitle,
            existingIsEdit = conflict.existingIsEdit,
            requestedActionLabel = conflict.requestedActionLabel,
            onResumeExisting = {
                pendingConflict = null
                resumeDraftForKind(conflict.kind)
            },
            onReplace = {
                pendingConflict = null
                when (conflict) {
                    is PendingLibraryConflict.RoutineConflict -> {
                        viewModel.clearRoutineDraft()
                        openEditorKindName = LibraryDraftKind.ROUTINE.name
                        openEditorTargetId = conflict.requestedRoutine?.id
                        openEditorNonce += 1
                    }
                    is PendingLibraryConflict.ComplexConflict -> {
                        viewModel.clearComplexDraft()
                        openEditorKindName = LibraryDraftKind.COMPLEX.name
                        openEditorTargetId = conflict.requestedBlock?.id
                        openEditorNonce += 1
                    }
                    is PendingLibraryConflict.ExerciseConflict -> {
                        viewModel.clearExerciseDraft()
                        openEditorKindName = LibraryDraftKind.EXERCISE.name
                        openEditorTargetId = conflict.requestedExercise?.id
                        openEditorNonce += 1
                    }
                }
            },
            onCancel = { pendingConflict = null }
        )
    }
    if (showImportConfirm) {
        AlertDialog(
            onDismissRequest = { showImportConfirm = false; pendingImportUri = null },
            title = { Text("Replace all data?") },
            text = {
                Text(
                    "Importing this backup will replace all current cycles, exercises, " +
                        "routines and sessions on this device. This cannot be undone."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val uri = pendingImportUri
                    showImportConfirm = false
                    pendingImportUri = null
                    if (uri != null) {
                        viewModel.importBackup(context.contentResolver, uri) { ok ->
                            scope.launch {
                                snackbar.showSnackbar(if (ok) "Backup imported" else "Import failed — check the file")
                            }
                        }
                    }
                }) { Text("Replace") }
            },
            dismissButton = {
                TextButton(onClick = { showImportConfirm = false; pendingImportUri = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    val exToDelete = pendingDeleteExercise
    if (exToDelete != null) {
        val impact = remember(exToDelete.id, exToDelete.name, repMaxes, cycleGoals, routinesWithBlocks, sessions) {
            computeExerciseDeleteImpact(
                exerciseId = exToDelete.id,
                repMaxes = repMaxes,
                cycleGoals = cycleGoals,
                routinesWithBlocks = routinesWithBlocks,
                sessions = sessions,
                exerciseName = exToDelete.name
            )
        }
        val bullets = buildList {
            if (impact.repMaxCount > 0) {
                add("${impact.repMaxCount} ${if (impact.repMaxCount == 1) "RepMax PR" else "RepMax PRs"} (permanently deleted)")
            }
            if (impact.cycleGoalCount > 0) {
                add("${impact.cycleGoalCount} ${if (impact.cycleGoalCount == 1) "cycle goal" else "cycle goals"} (permanently deleted)")
            }
            if (impact.routineUsageCount > 0) {
                add("${impact.routineUsageCount} ${if (impact.routineUsageCount == 1) "routine or complex template" else "routine and complex templates"} referencing it")
            }
            if (impact.sessionUsageCount > 0) {
                add("${impact.sessionUsageCount} ${if (impact.sessionUsageCount == 1) "logged session" else "logged sessions"} (exercise link cleared from history)")
            }
        }
        DestructiveConfirmationDialog(
            title = "Delete \"${exToDelete.name}\"?",
            body = "Deleting a referenced exercise permanently removes its linked PRs and goals across your training history.",
            blastRadiusItems = bullets,
            confirmLabel = "Delete Exercise",
            onConfirm = {
                pendingDeleteExercise = null
                viewModel.deleteExercise(exToDelete)
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    snackbar.showSnackbar("Deleted \"${exToDelete.name}\"")
                }
            },
            onDismiss = { pendingDeleteExercise = null }
        )
    }

    if (showResetDemoConfirm) {
        DestructiveConfirmationDialog(
            title = "Reset demo data?",
            body = "Replaces all sessions, cycles, routines, and weight entries inside the demo sandbox with seeded defaults.",
            confirmLabel = "Reset Demo Data",
            onConfirm = {
                showResetDemoConfirm = false
                viewModel.resetDemoData()
                scope.launch { snackbar.showSnackbar("Demo data reset") }
            },
            onDismiss = { showResetDemoConfirm = false }
        )
    }
}

@Composable
private fun LibraryCardDraftPill(
    label: String = "Draft"
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun LibrarySheetHeader(
    title: String,
    subtitle: String? = null,
    isDirty: Boolean,
    isEditMode: Boolean,
    onRequestDiscard: () -> Unit,
    onMinimize: () -> Unit
) {
    var showOverflow by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isDirty) {
                    LibraryCardDraftPill(label = if (isEditMode) "Unsaved edit" else "Draft")
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isDirty) {
                Box {
                    IconButton(
                        onClick = { showOverflow = true },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "More options")
                    }
                    DropdownMenu(
                        expanded = showOverflow,
                        onDismissRequest = { showOverflow = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Discard draft") },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                showOverflow = false
                                onRequestDiscard()
                            }
                        )
                    }
                }
            }
            IconButton(
                onClick = onMinimize,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Close")
            }
        }
    }
}

@Composable
private fun CompactExerciseCard(
    exercise: Exercise,
    hasUnsavedDraft: Boolean = false,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    ElevatedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ExerciseIllustrationThumbnail(
                exercise = exercise,
                size = 48.dp,
                cornerRadius = 8.dp
            )

            // Exercise Title & Details
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        exercise.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (exercise.usesBodyWeight) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "BW",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (hasUnsavedDraft) {
                        LibraryCardDraftPill()
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        exercise.category.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("·", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                    Text(
                        "${exercise.metricType.label} (${exercise.unit})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (exercise.tracksRepMax) {
                        Text("·", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                        Text(
                            "Tracks PR 🔥",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }

            // Actions (`48.dp` accessible targets with overflow menu matching Routines & Complexes)
            var showExOverflow by remember { mutableStateOf(false) }
            IconButton(
                onClick = onEdit,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Filled.Edit, contentDescription = "Edit ${exercise.name}", modifier = Modifier.size(20.dp))
            }
            Box {
                IconButton(
                    onClick = { showExOverflow = true },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Exercise options for ${exercise.name}"
                    )
                }
                DropdownMenu(
                    expanded = showExOverflow,
                    onDismissRequest = { showExOverflow = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Edit") },
                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                        onClick = { showExOverflow = false; onEdit() }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = { showExOverflow = false; onDelete() }
                    )
                }
            }
        }
    }
}

internal sealed class RoutineBlockItem {
    data class Standalone(val index: Int, val block: RoutineBlock) : RoutineBlockItem()
    data class SubBlockGroup(
        val subBlockName: String,
        val format: String,
        val items: List<Pair<Int, RoutineBlock>>
    ) : RoutineBlockItem() {
        val totalSetsCount: Int
            get() = items.maxOfOrNull { it.second.setsCount } ?: 0
    }
}

internal fun groupRoutineBlocks(blocks: List<RoutineBlock>): List<RoutineBlockItem> {
    val result = mutableListOf<RoutineBlockItem>()
    var i = 0
    while (i < blocks.size) {
        val currentBlock = blocks[i]
        val trimmedSub = currentBlock.subBlock.trim()
        val trimmedSection = currentBlock.section.trim()
        val trimmedScheme = currentBlock.targetRepsScheme.trim()

        val effectiveSub = if (trimmedSub.isNotBlank()) {
            trimmedSub
        } else if (trimmedScheme.startsWith("TRISET", ignoreCase = true) ||
            trimmedScheme.startsWith("SUPERSET", ignoreCase = true) ||
            trimmedScheme.startsWith("BISET", ignoreCase = true)
        ) {
            trimmedScheme
        } else {
            ""
        }

        if (effectiveSub.isBlank()) {
            result.add(RoutineBlockItem.Standalone(i, currentBlock))
            i++
        } else {
            val groupItems = mutableListOf<Pair<Int, RoutineBlock>>()
            groupItems.add(i to currentBlock)
            var j = i + 1
            while (j < blocks.size) {
                val nextBlock = blocks[j]
                val nextSub = nextBlock.subBlock.trim()
                val nextSection = nextBlock.section.trim()
                val nextScheme = nextBlock.targetRepsScheme.trim()

                val nextEffectiveSub = if (nextSub.isNotBlank()) {
                    nextSub
                } else if (nextScheme.startsWith("TRISET", ignoreCase = true) ||
                    nextScheme.startsWith("SUPERSET", ignoreCase = true) ||
                    nextScheme.startsWith("BISET", ignoreCase = true)
                ) {
                    nextScheme
                } else {
                    ""
                }

                if (nextEffectiveSub.equals(effectiveSub, ignoreCase = true) &&
                    nextSection.equals(trimmedSection, ignoreCase = true)
                ) {
                    groupItems.add(j to nextBlock)
                    j++
                } else {
                    break
                }
            }
            val groupFormat = groupItems.firstOrNull { it.second.format.isNotBlank() }?.second?.format ?: ""
            result.add(
                RoutineBlockItem.SubBlockGroup(
                    subBlockName = effectiveSub,
                    format = groupFormat,
                    items = groupItems
                )
            )
            i = j
        }
    }
    return result
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DailyRoutineCard(
    routine: DailyRoutine,
    lastDateFormatted: String?,
    hasUnsavedDraft: Boolean = false,
    onLogRoutine: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onCleanMissingBlocks: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    var showOverflow by remember(routine.id) { mutableStateOf(false) }
    var chipsExpanded by remember(routine.id) { mutableStateOf(false) }

    val blockChipBg = MaterialTheme.colorScheme.primaryContainer
    val blockChipText = MaterialTheme.colorScheme.onPrimaryContainer
    val exChipBg = MaterialTheme.colorScheme.secondaryContainer
    val exChipText = MaterialTheme.colorScheme.onSecondaryContainer
    val prChipBg = MaterialTheme.colorScheme.tertiaryContainer
    val prChipText = MaterialTheme.colorScheme.onTertiaryContainer

    val (visibleItems, overflowCount) = visibleRoutineChips(routine.items, chipsExpanded)

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (hasUnsavedDraft) {
                        LibraryCardDraftPill()
                    }
                    Text(
                        text = routine.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onLogRoutine()
                    },
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        "Log Routine ▸",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                Box {
                    IconButton(
                        onClick = { showOverflow = true },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = "Routine options for ${routine.title}"
                        )
                    }
                    DropdownMenu(
                        expanded = showOverflow,
                        onDismissRequest = { showOverflow = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit") },
                            leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                            onClick = { showOverflow = false; onEdit() }
                        )
                        DropdownMenuItem(
                            text = { Text("Duplicate") },
                            leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                            onClick = { showOverflow = false; onDuplicate() }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete") },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = { showOverflow = false; onDelete() }
                        )
                    }
                }
            }

            if (routine.notes.isNotBlank()) {
                Text(
                    text = routine.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (visibleItems.isNotEmpty() || routine.missingBlockCount > 0) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    visibleItems.forEach { item ->
                        val isBlock = item is DailyRoutineItem.BlockRef
                        val label = formatDailyRoutineItemChipLabel(item)
                        val altSuffix = when (item.alternatives.size) {
                            0 -> ""
                            1 -> ", with 1 alternative"
                            else -> ", with ${item.alternatives.size} alternatives"
                        }
                        val spoken = when (item) {
                            is DailyRoutineItem.BlockRef -> "Complex: ${item.blockTitle}$altSuffix"
                            is DailyRoutineItem.StandaloneExercise ->
                                if (item.note.isNotBlank()) "Exercise: ${item.exerciseName}, ${item.note}$altSuffix"
                                else "Exercise: ${item.exerciseName}$altSuffix"
                        }
                        Surface(
                            color = if (isBlock) blockChipBg else exChipBg,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.semantics(mergeDescendants = true) {
                                contentDescription = spoken
                            }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isBlock) blockChipText else exChipText,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (overflowCount > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .clickable { chipsExpanded = true }
                                .minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = "+$overflowCount more",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    } else if (chipsExpanded && routine.items.size > DAILY_ROUTINE_VISIBLE_CHIPS_LIMIT) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .clickable { chipsExpanded = false }
                                .minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = "Show less",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (routine.missingBlockCount > 0) {
                        val warningLabel = if (routine.missingBlockCount == 1) {
                            "1 removed complex hidden"
                        } else {
                            "${routine.missingBlockCount} removed complexes hidden"
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.clickable(onClick = onCleanMissingBlocks)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = warningLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Dismiss removed complex notice",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatDailyRoutineTelemetry(routine, lastDateFormatted),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = if (lastDateFormatted != null) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (routine.totalTrackedPrCount > 0) {
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        color = prChipBg,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "🔥 ${routine.totalTrackedPrCount} tracked PR(s)",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = prChipText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DailyRoutineComposerSheet(
    sheetInstanceKey: String,
    initialSeed: RoutineDraftSnapshot,
    editorDemoMode: Boolean,
    availableBlocks: List<AvailableBlock>,
    exercises: List<Exercise>,
    onCreateExercise: (String, (Exercise) -> Unit) -> Unit,
    onDraftChanged: (RoutineDraftSnapshot, Boolean) -> Unit,
    onFlushOnDispose: (RoutineDraftSnapshot, Boolean) -> Unit,
    onMinimize: (RoutineDraftSnapshot, Boolean) -> Unit,
    onDiscard: () -> Unit,
    onSave: (title: String, notes: String, items: List<DailyRoutineItem>, editingRoutineId: Long?) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember(sheetInstanceKey) { SnackbarHostState() }
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    var scrollRestored by remember(sheetInstanceKey) { mutableStateOf(false) }
    var skipFlushOnDispose by remember(sheetInstanceKey) { mutableStateOf(false) }
    var showDiscardDialog by remember(sheetInstanceKey) { mutableStateOf(false) }
    var showReorderSheet by remember(sheetInstanceKey) { mutableStateOf(false) }
    var showRecentlyRemovedSheet by remember(sheetInstanceKey) { mutableStateOf(false) }

    val state = remember(sheetInstanceKey) {
        DailyRoutineComposerState(
            initialTitle = initialSeed.title,
            initialNotes = initialSeed.notes,
            initialItems = initialSeed.items.map { it.toDailyRoutineItem(availableBlocks, exercises) }
        )
    }
    var pickerMode by remember(sheetInstanceKey) { mutableStateOf(RoutineComposerPickerMode.MAIN) }
    var blockPickerQuery by remember { mutableStateOf("") }
    val pickedBlockIds = remember { mutableStateListOf<Long>() }
    var exercisePickerQuery by remember { mutableStateOf("") }
    var exerciseCategoryFilter by remember { mutableStateOf<ExerciseCategory?>(null) }
    val pickedExerciseIds = remember { mutableStateListOf<Long>() }
    var newExerciseName by remember { mutableStateOf("") }
    val locallyCreatedExercises = remember { mutableStateListOf<Exercise>() }
    var activeAltPickerUid by remember(sheetInstanceKey) { mutableStateOf<String?>(null) }
    var altPickerTabIsComplex by remember { mutableStateOf(false) }
    var altPickerQuery by remember { mutableStateOf("") }
    var altExerciseCategoryFilter by remember { mutableStateOf<ExerciseCategory?>(null) }
    val pickedAltBlockIds = remember { mutableStateListOf<Long>() }
    val pickedAltExerciseIds = remember { mutableStateListOf<Long>() }
    var altNewExerciseName by remember { mutableStateOf("") }
    var activeSetSetupUid by remember(sheetInstanceKey) { mutableStateOf<String?>(null) }
    var activeSetSetupAltIndex by remember(sheetInstanceKey) { mutableStateOf<Int?>(null) }

    val allExercises = remember(exercises, locallyCreatedExercises.size) {
        (exercises + locallyCreatedExercises).distinctBy { it.id }
    }

    LaunchedEffect(availableBlocks, allExercises) {
        state.refreshResolvedReferences(availableBlocks, allExercises)
    }

    fun buildDraftSnapshot(): RoutineDraftSnapshot = initialSeed.copy(
        title = state.title,
        notes = state.notes,
        items = state.items.map { it.item.toActiveSnapshot() },
        scrollOffsetPx = if (scrollRestored) scrollState.value else initialSeed.scrollOffsetPx,
        updatedAtEpochMillis = 0L
    )

    LaunchedEffect(sheetInstanceKey) {
        val target = initialSeed.scrollOffsetPx
        if (target > 0) {
            withFrameNanos { }
            scrollState.scrollTo(target.coerceAtMost(scrollState.maxValue))
        }
        scrollRestored = true
    }

    LaunchedEffect(sheetInstanceKey, editorDemoMode) {
        snapshotFlow { buildDraftSnapshot() }
            .distinctUntilChanged()
            .collect { snap ->
                if (!skipFlushOnDispose) {
                    onDraftChanged(snap, editorDemoMode)
                }
            }
    }

    DisposableEffect(sheetInstanceKey, editorDemoMode) {
        onDispose {
            if (!skipFlushOnDispose) {
                onFlushOnDispose(buildDraftSnapshot(), editorDemoMode)
            }
        }
    }

    val handleMinimize: () -> Unit = {
        val snap = buildDraftSnapshot()
        skipFlushOnDispose = true
        onMinimize(snap, editorDemoMode)
    }

    val currentSnapshot = buildDraftSnapshot()
    val isDirty = currentSnapshot.hasUnsavedChanges()
    val isEditMode = initialSeed.editingRoutineId != null

    val blockBadgeBg = MaterialTheme.colorScheme.primaryContainer
    val blockBadgeText = MaterialTheme.colorScheme.onPrimaryContainer
    val exBadgeBg = MaterialTheme.colorScheme.secondaryContainer
    val exBadgeText = MaterialTheme.colorScheme.onSecondaryContainer

    BackHandler(enabled = pickerMode != RoutineComposerPickerMode.MAIN) {
        activeAltPickerUid = null
        pickerMode = RoutineComposerPickerMode.MAIN
    }

    ModalBottomSheet(
        onDismissRequest = handleMinimize,
        sheetState = sheetState
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (pickerMode) {
                RoutineComposerPickerMode.MAIN -> {
                    LibrarySheetHeader(
                        title = if (isEditMode) "Edit Daily Routine" else "New Daily Routine",
                        subtitle = "Combine reusable Complexes and standalone Exercises.",
                        isDirty = isDirty,
                        isEditMode = isEditMode,
                        onRequestDiscard = { showDiscardDialog = true },
                        onMinimize = handleMinimize
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 460.dp)
                            .verticalScroll(scrollState),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = state.title,
                            onValueChange = { state.title = it },
                            label = { Text("Routine Title *") },
                            placeholder = { Text("e.g. Monday Full Session") },
                            singleLine = true,
                            isError = state.attemptedSubmit && state.title.trim().isEmpty(),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = state.notes,
                            onValueChange = { state.notes = it },
                            label = { Text("Routine Notes (optional)") },
                            placeholder = { Text("e.g. Heavy clean complex + squat strength & upper pull") },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OrderAndRecoveryChipBar(
                            sectionLabel = "ROUTINE ORDER (${state.items.size})",
                            canReorder = state.items.size >= 2,
                            removedCount = state.recentlyRemoved.size,
                            onOpenReorder = { showReorderSheet = true },
                            onOpenRecentlyRemoved = { showRecentlyRemovedSheet = true }
                        )

                        if (state.items.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (state.recentlyRemoved.isNotEmpty()) {
                                        "All routine items removed. Tap Removed (${state.recentlyRemoved.size}) above to restore, or add new complexes/exercises."
                                    } else {
                                        "No items yet. Tap + Add Complex or + Add Exercise to build this routine."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        } else {
                            state.items.forEachIndexed { idx, entry ->
                                key(entry.uid) {
                                    val isBlock = entry.item is DailyRoutineItem.BlockRef
                                    val itemTitle = when (val p = entry.item) {
                                        is DailyRoutineItem.BlockRef -> p.blockTitle
                                        is DailyRoutineItem.StandaloneExercise -> p.exerciseName
                                    }
                                    OutlinedCard(
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        text = "${idx + 1}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Surface(
                                                        color = if (isBlock) blockBadgeBg else exBadgeBg,
                                                        shape = RoundedCornerShape(6.dp)
                                                    ) {
                                                        Text(
                                                            text = if (isBlock) "COMPLEX" else "EXERCISE",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (isBlock) blockBadgeText else exBadgeText,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                    if (state.items.size >= 2) {
                                                        IconButton(
                                                            onClick = {
                                                                val liveIdx = state.items.indexOfFirst { it.uid == entry.uid }
                                                                if (liveIdx > 0) {
                                                                    state.moveUp(liveIdx)
                                                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                                }
                                                            },
                                                            enabled = idx > 0,
                                                            modifier = Modifier.minimumInteractiveComponentSize()
                                                        ) {
                                                            Icon(
                                                                Icons.Filled.ArrowUpward,
                                                                contentDescription = "Move $itemTitle up",
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                        IconButton(
                                                            onClick = {
                                                                val liveIdx = state.items.indexOfFirst { it.uid == entry.uid }
                                                                if (liveIdx in 0 until state.items.lastIndex) {
                                                                    state.moveDown(liveIdx)
                                                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                                }
                                                            },
                                                            enabled = idx < state.items.lastIndex,
                                                            modifier = Modifier.minimumInteractiveComponentSize()
                                                        ) {
                                                            Icon(
                                                                Icons.Filled.ArrowDownward,
                                                                contentDescription = "Move $itemTitle down",
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                IconButton(
                                                    onClick = {
                                                        val liveIdx = state.items.indexOfFirst { it.uid == entry.uid }
                                                        if (liveIdx >= 0) {
                                                            val removedSnapshot = state.removeAtWithSnapshot(liveIdx)
                                                            if (removedSnapshot != null) {
                                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                coroutineScope.launch {
                                                                    if (snackbarHostState.showUndoSnackbar(
                                                                            message = "Removed $itemTitle",
                                                                            duration = SnackbarDuration.Long
                                                                        )
                                                                    ) {
                                                                        state.restoreRemovedItem(removedSnapshot.entry.uid)
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    },
                                                    modifier = Modifier.minimumInteractiveComponentSize()
                                                ) {
                                                    Icon(
                                                        Icons.Filled.Close,
                                                        contentDescription = "Remove $itemTitle",
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        Text(
                                            text = itemTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        when (val p = entry.item) {
                                            is DailyRoutineItem.BlockRef -> {
                                                val preview = p.resolvedBlock?.instructions
                                                    ?.takeIf { it.isNotBlank() }
                                                    ?: p.resolvedBlock?.exercises?.joinToString(" + ") { it.name }.orEmpty()
                                                if (preview.isNotBlank()) {
                                                    Text(
                                                        text = preview,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                val blockExercises = p.resolvedBlock?.exercises.orEmpty()
                                                if (blockExercises.isNotEmpty()) {
                                                    val exercisesById = remember(allExercises) { allExercises.associateBy { it.id } }
                                                    val isInvalid = !isDailyRoutineItemTargetValid(p)
                                                    val isTargetExpanded = state.expandedTargetUids[entry.uid] == true || isInvalid
                                                    if (!p.hasConfiguredTargets) {
                                                        TextButton(
                                                            onClick = { state.enableBlockTargets(entry.uid, exercisesById) },
                                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                            modifier = Modifier.heightIn(min = 48.dp)
                                                        ) {
                                                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                                            Spacer(Modifier.width(4.dp))
                                                            Text("Set targets (optional)", style = MaterialTheme.typography.labelLarge)
                                                        }
                                                    } else {
                                                        val summaryText = formatBlockRoutineTargetsSummary(
                                                            setsCount = p.targetSetsCount ?: 4,
                                                            exercises = blockExercises,
                                                            targetsById = p.exerciseTargets,
                                                            targetsByName = p.exerciseTargetsByName
                                                        )
                                                        Surface(
                                                            shape = RoundedCornerShape(10.dp),
                                                            color = if (isInvalid) {
                                                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                                                            } else {
                                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                                            },
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .clickable { state.toggleTargetExpanded(entry.uid) }
                                                        ) {
                                                            Row(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .heightIn(min = 48.dp)
                                                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.SpaceBetween
                                                            ) {
                                                                Text(
                                                                    text = "Targets: $summaryText",
                                                                    style = MaterialTheme.typography.labelMedium,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = if (isInvalid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                                                    maxLines = 2,
                                                                    overflow = TextOverflow.Ellipsis,
                                                                    modifier = Modifier.weight(1f)
                                                                )
                                                                Icon(
                                                                    imageVector = if (isTargetExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                                                    contentDescription = if (isTargetExpanded) "Collapse targets" else "Expand targets"
                                                                )
                                                            }
                                                        }
                                                        AnimatedVisibility(
                                                            visible = isTargetExpanded,
                                                            enter = expandVertically() + fadeIn(),
                                                            exit = shrinkVertically() + fadeOut()
                                                        ) {
                                                            InlineBlockTargetsConfigPanel(
                                                                setsCount = p.targetSetsCount ?: 4,
                                                                exercises = blockExercises,
                                                                targetsById = p.exerciseTargets,
                                                                targetsByName = p.exerciseTargetsByName,
                                                                expandedExerciseKey = state.expandedBlockExerciseKeys[entry.uid],
                                                                onToggleExerciseExpanded = { exKey -> state.toggleBlockExerciseExpanded(entry.uid, exKey) },
                                                                onUpdateSetsCount = { count -> state.updateBlockSetsCount(entry.uid, count) },
                                                                onSelectMetric = { exId, exName, m -> state.updateBlockExerciseMetric(entry.uid, exId, exName, m) },
                                                                onSelectMode = { exId, exName, mode -> state.updateBlockExerciseTargetMode(entry.uid, exId, exName, mode) },
                                                                onUpdateFixed = { exId, exName, v -> state.updateBlockExerciseFixedValue(entry.uid, exId, exName, v) },
                                                                onUpdatePerSet = { exId, exName, setIdx, v -> state.updateBlockExercisePerSetValue(entry.uid, exId, exName, setIdx, v) },
                                                                onApplyPattern = { exId, exName, pat -> state.applyBlockExercisePattern(entry.uid, exId, exName, pat) },
                                                                onClearTargets = {
                                                                    val targetSnapshot = state.clearBlockTargetsWithSnapshot(entry.uid)
                                                                    if (targetSnapshot != null) {
                                                                        coroutineScope.launch {
                                                                            if (snackbarHostState.showUndoSnackbar(
                                                                                    message = "Cleared targets for $itemTitle",
                                                                                    duration = SnackbarDuration.Long
                                                                                )
                                                                            ) {
                                                                                state.restoreItemPayload(targetSnapshot)
                                                                            }
                                                                        }
                                                                    }
                                                                },
                                                                onDone = { state.expandedTargetUids[entry.uid] = false }
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            is DailyRoutineItem.StandaloneExercise -> {
                                                val isIsometric = p.resolvedExercise?.category?.isCompletionOnly == true
                                                val isInvalid = !isDailyRoutineItemTargetValid(p) || !isDailyRoutineItemSetSetupValid(p)
                                                val isTargetExpanded = state.expandedTargetUids[entry.uid] == true || isInvalid
                                                val activeSetup = p.setSetup?.takeIf { it.isAdvanced() }
                                                val setupValidation = remember(activeSetup, p.timerSpec) {
                                                    activeSetup?.let {
                                                        com.fractanomics.crosstraining.util.SetSetupValidator.validate(
                                                            setup = it,
                                                            waveIntervalSeconds = p.timerSpec?.waveIntervalSeconds
                                                        )
                                                    }
                                                }
                                                val openPrimarySetSetup: () -> Unit = {
                                                    activeSetSetupUid = entry.uid
                                                    activeSetSetupAltIndex = null
                                                }

                                                if (activeSetup != null) {
                                                    val (line1, line2) = com.fractanomics.crosstraining.util.SetSetupSummaryFormatter.formatCollapsedLines(activeSetup)
                                                    val hasOverrun = setupValidation?.hasWaveOverrun == true
                                                    Surface(
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = if (isInvalid) {
                                                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                                                        } else {
                                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                                        },
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable { state.toggleTargetExpanded(entry.uid) }
                                                    ) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .heightIn(min = 48.dp)
                                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text(
                                                                    text = line1,
                                                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = if (isInvalid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                                                    maxLines = 2,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                                if (!line2.isNullOrBlank()) {
                                                                    Text(
                                                                        text = line2,
                                                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                }
                                                            }
                                                            if (hasOverrun) {
                                                                Surface(
                                                                    shape = RoundedCornerShape(6.dp),
                                                                    color = if (isAppDarkTheme()) OchreContainerDark else OchreContainerLight,
                                                                    modifier = Modifier.padding(end = 4.dp)
                                                                ) {
                                                                    Text(
                                                                        text = "Rest > Wave",
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        fontWeight = FontWeight.SemiBold,
                                                                        color = if (isAppDarkTheme()) OchreOnContainerDark else OchreOnContainerLight,
                                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                                    )
                                                                }
                                                            }
                                                            Icon(
                                                                imageVector = if (isTargetExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                                                contentDescription = if (isTargetExpanded) "Collapse set setup" else "Expand set setup"
                                                            )
                                                        }
                                                    }
                                                    AnimatedVisibility(
                                                        visible = isTargetExpanded,
                                                        enter = expandVertically() + fadeIn(),
                                                        exit = shrinkVertically() + fadeOut()
                                                    ) {
                                                        AdvancedSetSetupAccordionBody(
                                                            setup = activeSetup,
                                                            waveTimerOn = p.timerSpec != null,
                                                            onEditSetSetup = openPrimarySetSetup,
                                                            onResetToStraight = { state.updateExerciseSetSetup(entry.uid, null) }
                                                        )
                                                    }
                                                } else if (!p.hasConfiguredTarget || p.targetSpec == null) {
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        TextButton(
                                                            onClick = { state.enableExerciseTargets(entry.uid) },
                                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                            modifier = Modifier.heightIn(min = 48.dp)
                                                        ) {
                                                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                                            Spacer(Modifier.width(4.dp))
                                                            Text("Set targets (optional)", style = MaterialTheme.typography.labelLarge)
                                                        }
                                                        if (!isIsometric) {
                                                            TextButton(
                                                                onClick = openPrimarySetSetup,
                                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                                modifier = Modifier.heightIn(min = 48.dp)
                                                            ) {
                                                                Text("Set setup →", style = MaterialTheme.typography.labelLarge)
                                                            }
                                                        }
                                                    }
                                                } else {
                                                    val summaryText = formatDailyRoutineTargetSummary(
                                                        setsCount = p.targetSetsCount ?: 4,
                                                        spec = p.targetSpec
                                                    )
                                                    Surface(
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = if (isInvalid) {
                                                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                                                        } else {
                                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                                        },
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable { state.toggleTargetExpanded(entry.uid) }
                                                    ) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .heightIn(min = 48.dp)
                                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Text(
                                                                text = summaryText,
                                                                style = MaterialTheme.typography.labelMedium,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = if (isInvalid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                                                maxLines = 2,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                            Icon(
                                                                imageVector = if (isTargetExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                                                contentDescription = if (isTargetExpanded) "Collapse targets" else "Expand targets"
                                                            )
                                                        }
                                                    }
                                                    AnimatedVisibility(
                                                        visible = isTargetExpanded,
                                                        enter = expandVertically() + fadeIn(),
                                                        exit = shrinkVertically() + fadeOut()
                                                    ) {
                                                        InlineExerciseTargetConfigPanel(
                                                            setsCount = p.targetSetsCount ?: 4,
                                                            spec = p.targetSpec,
                                                            showSetsControl = true,
                                                            onUpdateSetsCount = { count -> state.updateExerciseSetsCount(entry.uid, count) },
                                                            onSelectMetric = { m -> state.updateExerciseMetric(entry.uid, m) },
                                                            onSelectMode = { mode -> state.updateExerciseTargetMode(entry.uid, mode) },
                                                            onUpdateFixed = { v -> state.updateExerciseFixedValue(entry.uid, v) },
                                                            onUpdatePerSet = { setIdx, v -> state.updateExercisePerSetValue(entry.uid, setIdx, v) },
                                                            onApplyPattern = { pat -> state.applyExercisePattern(entry.uid, pat) },
                                                            onClearTargets = {
                                                                val targetSnapshot = state.clearExerciseTargetsWithSnapshot(entry.uid)
                                                                if (targetSnapshot != null) {
                                                                    coroutineScope.launch {
                                                                        if (snackbarHostState.showUndoSnackbar(
                                                                                message = "Cleared targets for $itemTitle",
                                                                                duration = SnackbarDuration.Long
                                                                            )
                                                                        ) {
                                                                            state.restoreItemPayload(targetSnapshot)
                                                                        }
                                                                    }
                                                                }
                                                            },
                                                            onDone = { state.expandedTargetUids[entry.uid] = false },
                                                            onOpenSetSetup = if (!isIsometric) openPrimarySetSetup else null
                                                        )
                                                    }
                                                }
                                                OutlinedTextField(
                                                    value = p.note,
                                                    onValueChange = { state.updateExerciseNote(entry.uid, it) },
                                                    label = { Text("Note (optional)") },
                                                    placeholder = { Text("e.g. 4x8 @ RPE 8") },
                                                    singleLine = true,
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }

                                        val itemTargetSets = when (val item = entry.item) {
                                            is DailyRoutineItem.BlockRef -> item.targetSetsCount
                                                ?: item.timerSpec?.waveIntervalSeconds?.size
                                                ?: DailyRoutineTimerSpec.DEFAULT_WAVE.size
                                            is DailyRoutineItem.StandaloneExercise -> item.setSetup?.sets?.size?.takeIf { it > 0 }
                                                ?: item.targetSetsCount
                                                ?: item.timerSpec?.waveIntervalSeconds?.size
                                                ?: DailyRoutineTimerSpec.DEFAULT_WAVE.size
                                        }
                                        val itemSetSetupTimerSummary = (entry.item as? DailyRoutineItem.StandaloneExercise)
                                            ?.setSetup
                                            ?.let { com.fractanomics.crosstraining.ui.timer.WorkoutTimerQueueBuilder.resolveSetSetupSchedule(it) }
                                            ?.formatSummary()
                                        RoutineItemWaveTimerEditor(
                                            timerSpec = entry.item.timerSpec,
                                            targetSetsCount = itemTargetSets,
                                            expanded = state.expandedWaveTimerUids[entry.uid] == true,
                                            onToggleExpanded = { state.toggleWaveTimerExpanded(entry.uid) },
                                            onToggleEnabled = { enabled -> state.setWaveTimerEnabled(entry.uid, enabled) },
                                            onUpdateSetDuration = { setIdx, sec ->
                                                state.updateWaveTimerSetDuration(entry.uid, setIdx, sec)
                                            },
                                            onResetDefaultWave = { state.resetWaveTimerToDefault(entry.uid) },
                                            setSetupTimerSummary = itemSetSetupTimerSummary
                                        )

                                        RoutineItemAlternativesSection(
                                            entry = entry,
                                            state = state,
                                            allExercises = allExercises,
                                            snackbarHostState = snackbarHostState,
                                            coroutineScope = coroutineScope,
                                            blockBadgeBg = blockBadgeBg,
                                            blockBadgeText = blockBadgeText,
                                            exBadgeBg = exBadgeBg,
                                            exBadgeText = exBadgeText,
                                            onOpenAltPicker = {
                                                activeAltPickerUid = entry.uid
                                                altPickerTabIsComplex = entry.item is DailyRoutineItem.BlockRef
                                                altPickerQuery = ""
                                                altExerciseCategoryFilter = null
                                                pickedAltBlockIds.clear()
                                                pickedAltExerciseIds.clear()
                                                altNewExerciseName = ""
                                                pickerMode = RoutineComposerPickerMode.PICK_ALTERNATIVES
                                            },
                                            onOpenAltSetSetup = { altIdx ->
                                                activeSetSetupUid = entry.uid
                                                activeSetSetupAltIndex = altIdx
                                            }
                                        )
                                    }
                                    }
                                }
                            }
                        }
                    }

                    state.validationErrorMessage?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    val fontScale = LocalDensity.current.fontScale
                    val addComplexButton: @Composable (Modifier) -> Unit = { btnMod ->
                        OutlinedButton(
                            onClick = {
                                blockPickerQuery = ""
                                pickedBlockIds.clear()
                                pickerMode = RoutineComposerPickerMode.PICK_BLOCKS
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = btnMod.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Complex", maxLines = 1, softWrap = false)
                        }
                    }
                    val addExerciseButton: @Composable (Modifier) -> Unit = { btnMod ->
                        OutlinedButton(
                            onClick = {
                                exercisePickerQuery = ""
                                exerciseCategoryFilter = null
                                pickedExerciseIds.clear()
                                pickerMode = RoutineComposerPickerMode.PICK_EXERCISES
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = btnMod.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Exercise", maxLines = 1, softWrap = false)
                        }
                    }
                    if (shouldStackCompactActions(fontScale)) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            addComplexButton(Modifier.fillMaxWidth())
                            addExerciseButton(Modifier.fillMaxWidth())
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            addComplexButton(Modifier.weight(1f))
                            addExerciseButton(Modifier.weight(1f))
                        }
                    }

                    Button(
                        onClick = {
                            state.attemptedSubmit = true
                            if (state.canSave) {
                                skipFlushOnDispose = true
                                onSave(
                                    state.title.trim(),
                                    state.notes.trim(),
                                    state.toDailyRoutineItems(),
                                    initialSeed.editingRoutineId
                                )
                            }
                        },
                        enabled = state.canSave,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Save Daily Routine", fontWeight = FontWeight.Bold)
                    }
                }

                RoutineComposerPickerMode.PICK_BLOCKS -> {
                    val filteredBlocks = remember(availableBlocks, blockPickerQuery) {
                        AvailableBlockCodec.filterAvailableBlocks(availableBlocks, blockPickerQuery)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = { pickerMode = RoutineComposerPickerMode.MAIN },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to routine")
                        }
                        Text(
                            text = "Add Complexes to Routine",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = blockPickerQuery,
                        onValueChange = { blockPickerQuery = it },
                        placeholder = { Text("Search complexes...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (filteredBlocks.isEmpty()) {
                        Text(
                            text = if (availableBlocks.isEmpty()) {
                                "No complexes yet. Create complexes in Library → Complexes first."
                            } else {
                                "No complexes matching \"$blockPickerQuery\"."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 340.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            filteredBlocks.forEach { block ->
                                val isChecked = block.id in pickedBlockIds
                                OutlinedCard(
                                    onClick = {
                                        if (isChecked) pickedBlockIds.remove(block.id)
                                        else pickedBlockIds.add(block.id)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = { checked ->
                                                if (checked) {
                                                    if (block.id !in pickedBlockIds) pickedBlockIds.add(block.id)
                                                } else {
                                                    pickedBlockIds.remove(block.id)
                                                }
                                            }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = block.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            val subtitle = block.exercises.joinToString(", ") { it.name }
                                                .ifBlank { block.instructions.lines().firstOrNull().orEmpty() }
                                            if (subtitle.isNotBlank()) {
                                                Text(
                                                    text = subtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { pickerMode = RoutineComposerPickerMode.MAIN },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                pickedBlockIds.forEach { id ->
                                    availableBlocks.firstOrNull { it.id == id }?.let { state.addBlock(it) }
                                }
                                pickerMode = RoutineComposerPickerMode.MAIN
                            },
                            enabled = pickedBlockIds.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                if (pickedBlockIds.size <= 1) "Add ${pickedBlockIds.size.coerceAtLeast(1)} Complex"
                                else "Add ${pickedBlockIds.size} Complexes"
                            )
                        }
                    }
                }

                RoutineComposerPickerMode.PICK_EXERCISES -> {
                    val filteredMovements = remember(allExercises, exercisePickerQuery, exerciseCategoryFilter) {
                        val needle = exercisePickerQuery.trim().lowercase()
                        allExercises.filter { ex ->
                            val matchesCat = exerciseCategoryFilter == null || ex.category == exerciseCategoryFilter
                            val matchesQ = needle.isEmpty() || ex.name.lowercase().contains(needle)
                            matchesCat && matchesQ
                        }.sortedBy { it.name.lowercase() }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = { pickerMode = RoutineComposerPickerMode.MAIN },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to routine")
                        }
                        Text(
                            text = "Add Exercises to Routine",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = exercisePickerQuery,
                        onValueChange = { exercisePickerQuery = it },
                        placeholder = { Text("Search exercises...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = exerciseCategoryFilter == null,
                            onClick = { exerciseCategoryFilter = null },
                            label = { Text("All", style = MaterialTheme.typography.labelSmall) }
                        )
                        ExerciseCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = exerciseCategoryFilter == cat,
                                onClick = {
                                    exerciseCategoryFilter = if (exerciseCategoryFilter == cat) null else cat
                                },
                                label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        filteredMovements.forEach { ex ->
                            val isChecked = ex.id in pickedExerciseIds
                            OutlinedCard(
                                onClick = {
                                    if (isChecked) pickedExerciseIds.remove(ex.id)
                                    else pickedExerciseIds.add(ex.id)
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            if (checked) {
                                                if (ex.id !in pickedExerciseIds) pickedExerciseIds.add(ex.id)
                                            } else {
                                                pickedExerciseIds.remove(ex.id)
                                            }
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ex.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${ex.category.label} · ${ex.metricType.label}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newExerciseName,
                            onValueChange = { newExerciseName = it },
                            placeholder = { Text("New movement name") },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            enabled = newExerciseName.trim().isNotEmpty(),
                            onClick = {
                                val targetName = newExerciseName.trim()
                                newExerciseName = ""
                                onCreateExercise(targetName) { created ->
                                    if (locallyCreatedExercises.none { it.id == created.id }) {
                                        locallyCreatedExercises.add(created)
                                    }
                                    if (created.id !in pickedExerciseIds) {
                                        pickedExerciseIds.add(created.id)
                                    }
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("+ Add")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { pickerMode = RoutineComposerPickerMode.MAIN },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                pickedExerciseIds.forEach { id ->
                                    allExercises.firstOrNull { it.id == id }?.let { state.addExercise(it) }
                                }
                                pickerMode = RoutineComposerPickerMode.MAIN
                            },
                            enabled = pickedExerciseIds.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                if (pickedExerciseIds.size <= 1) "Add ${pickedExerciseIds.size.coerceAtLeast(1)} Exercise"
                                else "Add ${pickedExerciseIds.size} Exercises"
                            )
                        }
                    }
                }

                RoutineComposerPickerMode.PICK_ALTERNATIVES -> {
                    val targetEntry = state.items.firstOrNull { it.uid == activeAltPickerUid }
                    if (targetEntry == null) {
                        LaunchedEffect(Unit) {
                            activeAltPickerUid = null
                            pickerMode = RoutineComposerPickerMode.MAIN
                        }
                    } else {
                        val slotPrimaryTitle = when (val p = targetEntry.item) {
                            is DailyRoutineItem.BlockRef -> p.blockTitle
                            is DailyRoutineItem.StandaloneExercise -> p.exerciseName
                        }
                        val existingOptionKeys = remember(targetEntry.item) {
                            buildSet {
                                add(DailyRoutineCodec.primaryIdentityKey(targetEntry.item))
                                targetEntry.item.alternatives.forEach { add(DailyRoutineCodec.alternativeIdentityKey(it)) }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    activeAltPickerUid = null
                                    pickerMode = RoutineComposerPickerMode.MAIN
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to routine")
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Add Alternatives",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "For: $slotPrimaryTitle",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = !altPickerTabIsComplex,
                                onClick = { altPickerTabIsComplex = false },
                                label = { Text("Exercises") },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            )
                            FilterChip(
                                selected = altPickerTabIsComplex,
                                onClick = { altPickerTabIsComplex = true },
                                label = { Text("Complexes") },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            )
                        }

                        OutlinedTextField(
                            value = altPickerQuery,
                            onValueChange = { altPickerQuery = it },
                            placeholder = { Text(if (altPickerTabIsComplex) "Search complexes..." else "Search exercises...") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (!altPickerTabIsComplex) {
                            val filteredAltExercises = remember(allExercises, altPickerQuery, altExerciseCategoryFilter) {
                                val needle = altPickerQuery.trim().lowercase()
                                allExercises.filter { ex ->
                                    val matchesCat = altExerciseCategoryFilter == null || ex.category == altExerciseCategoryFilter
                                    val matchesQ = needle.isEmpty() || ex.name.lowercase().contains(needle)
                                    matchesCat && matchesQ
                                }.sortedBy { it.name.lowercase() }
                            }

                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = altExerciseCategoryFilter == null,
                                    onClick = { altExerciseCategoryFilter = null },
                                    label = { Text("All", style = MaterialTheme.typography.labelSmall) }
                                )
                                ExerciseCategory.entries.forEach { cat ->
                                    FilterChip(
                                        selected = altExerciseCategoryFilter == cat,
                                        onClick = {
                                            altExerciseCategoryFilter = if (altExerciseCategoryFilter == cat) null else cat
                                        },
                                        label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 240.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                filteredAltExercises.forEach { ex ->
                                    val optionKey = DailyRoutineCodec.slotOptionIdentityKey(
                                        DailyRoutineItemType.EXERCISE,
                                        ex.id,
                                        ex.name
                                    )
                                    val alreadyInSlot = optionKey in existingOptionKeys
                                    val isChecked = !alreadyInSlot && (ex.id in pickedAltExerciseIds)
                                    OutlinedCard(
                                        onClick = {
                                            if (!alreadyInSlot) {
                                                if (isChecked) pickedAltExerciseIds.remove(ex.id)
                                                else pickedAltExerciseIds.add(ex.id)
                                            }
                                        },
                                        enabled = !alreadyInSlot,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Checkbox(
                                                checked = isChecked || alreadyInSlot,
                                                enabled = !alreadyInSlot,
                                                onCheckedChange = { checked ->
                                                    if (!alreadyInSlot) {
                                                        if (checked) {
                                                            if (ex.id !in pickedAltExerciseIds) pickedAltExerciseIds.add(ex.id)
                                                        } else {
                                                            pickedAltExerciseIds.remove(ex.id)
                                                        }
                                                    }
                                                }
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(ex.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                Text(
                                                    text = if (alreadyInSlot) {
                                                        "${ex.category.label} · Already in this slot"
                                                    } else {
                                                        "${ex.category.label} · ${ex.metricType.label}"
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = altNewExerciseName,
                                    onValueChange = { altNewExerciseName = it },
                                    placeholder = { Text("New movement name") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    enabled = altNewExerciseName.trim().isNotEmpty(),
                                    onClick = {
                                        val targetName = altNewExerciseName.trim()
                                        altNewExerciseName = ""
                                        onCreateExercise(targetName) { created ->
                                            if (locallyCreatedExercises.none { it.id == created.id }) {
                                                locallyCreatedExercises.add(created)
                                            }
                                            val createdKey = DailyRoutineCodec.slotOptionIdentityKey(
                                                DailyRoutineItemType.EXERCISE,
                                                created.id,
                                                created.name
                                            )
                                            if (createdKey !in existingOptionKeys && created.id !in pickedAltExerciseIds) {
                                                pickedAltExerciseIds.add(created.id)
                                            }
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("+ Add")
                                }
                            }
                        } else {
                            val filteredAltBlocks = remember(availableBlocks, altPickerQuery) {
                                AvailableBlockCodec.filterAvailableBlocks(availableBlocks, altPickerQuery)
                            }
                            if (filteredAltBlocks.isEmpty()) {
                                Text(
                                    text = if (availableBlocks.isEmpty()) {
                                        "No complexes yet. Create complexes in Library → Complexes first."
                                    } else {
                                        "No complexes matching \"$altPickerQuery\"."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 300.dp)
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    filteredAltBlocks.forEach { block ->
                                        val optionKey = DailyRoutineCodec.slotOptionIdentityKey(
                                            DailyRoutineItemType.BLOCK,
                                            block.id,
                                            block.title
                                        )
                                        val alreadyInSlot = optionKey in existingOptionKeys
                                        val isChecked = !alreadyInSlot && (block.id in pickedAltBlockIds)
                                        OutlinedCard(
                                            onClick = {
                                                if (!alreadyInSlot) {
                                                    if (isChecked) pickedAltBlockIds.remove(block.id)
                                                    else pickedAltBlockIds.add(block.id)
                                                }
                                            },
                                            enabled = !alreadyInSlot,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Checkbox(
                                                    checked = isChecked || alreadyInSlot,
                                                    enabled = !alreadyInSlot,
                                                    onCheckedChange = { checked ->
                                                        if (!alreadyInSlot) {
                                                            if (checked) {
                                                                if (block.id !in pickedAltBlockIds) pickedAltBlockIds.add(block.id)
                                                            } else {
                                                                pickedAltBlockIds.remove(block.id)
                                                            }
                                                        }
                                                    }
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = block.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    val subtitle = if (alreadyInSlot) {
                                                        "Already in this slot"
                                                    } else {
                                                        block.exercises.joinToString(", ") { it.name }
                                                            .ifBlank { block.instructions.lines().firstOrNull().orEmpty() }
                                                    }
                                                    if (subtitle.isNotBlank()) {
                                                        Text(
                                                            text = subtitle,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        val totalPickedCount = pickedAltExerciseIds.size + pickedAltBlockIds.size
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    activeAltPickerUid = null
                                    pickerMode = RoutineComposerPickerMode.MAIN
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Cancel")
                            }
                            Button(
                                onClick = {
                                    val newAlts = buildList {
                                        pickedAltExerciseIds.forEach { exId ->
                                            allExercises.firstOrNull { it.id == exId }?.let { ex ->
                                                add(
                                                    DailyRoutineAlternative.StandaloneExercise(
                                                        exerciseId = ex.id,
                                                        exerciseName = ex.name,
                                                        resolvedExercise = ex
                                                    )
                                                )
                                            }
                                        }
                                        pickedAltBlockIds.forEach { blkId ->
                                            availableBlocks.firstOrNull { it.id == blkId }?.let { blk ->
                                                add(
                                                    DailyRoutineAlternative.BlockRef(
                                                        blockId = blk.id,
                                                        blockTitle = blk.title,
                                                        resolvedBlock = blk
                                                    )
                                                )
                                            }
                                        }
                                    }
                                    state.addAlternativesToItem(targetEntry.uid, newAlts)
                                    activeAltPickerUid = null
                                    pickerMode = RoutineComposerPickerMode.MAIN
                                },
                                enabled = totalPickedCount > 0,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(
                                    if (totalPickedCount <= 1) "Add ${totalPickedCount.coerceAtLeast(1)} Alternative"
                                    else "Add $totalPickedCount Alternatives"
                                )
                            }
                        }
                    }
                }
            }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }

    if (showReorderSheet) {
        val reorderItems = state.items.map { entry ->
            when (val p = entry.item) {
                is DailyRoutineItem.BlockRef -> ReorderableRowItem(
                    key = entry.uid,
                    title = p.blockTitle,
                    badgeLabel = "COMPLEX",
                    badgeTone = RecoveryBadgeTone.PRIMARY,
                    subtitle = p.targetSetsCount?.let { "$it sets configured" }
                )
                is DailyRoutineItem.StandaloneExercise -> ReorderableRowItem(
                    key = entry.uid,
                    title = p.exerciseName,
                    badgeLabel = "EXERCISE",
                    badgeTone = RecoveryBadgeTone.SECONDARY,
                    subtitle = p.targetSetsCount?.let { "$it sets configured" }
                        ?: p.note.takeIf { it.isNotBlank() }
                )
            }
        }
        ReorderItemsSheet(
            title = "Reorder Routine",
            subtitle = "Drag handles or tap arrows to set complex & exercise order.",
            items = reorderItems,
            onDismiss = { showReorderSheet = false },
            onApplyOrder = { orderedUids ->
                state.applyOrderByUids(orderedUids)
                showReorderSheet = false
                coroutineScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar("Routine order updated", duration = SnackbarDuration.Short)
                }
            }
        )
    }

    if (showRecentlyRemovedSheet) {
        val removedEntries = state.recentlyRemoved.map { removed ->
            when (val p = removed.entry.item) {
                is DailyRoutineItem.BlockRef -> RemovedRecoveryRowItem(
                    id = removed.entry.uid,
                    title = p.blockTitle,
                    badgeLabel = "COMPLEX",
                    badgeTone = RecoveryBadgeTone.PRIMARY,
                    metaSummary = p.targetSetsCount?.let { "$it sets · targets preserved" } ?: "Complex item"
                )
                is DailyRoutineItem.StandaloneExercise -> RemovedRecoveryRowItem(
                    id = removed.entry.uid,
                    title = p.exerciseName,
                    badgeLabel = "EXERCISE",
                    badgeTone = RecoveryBadgeTone.SECONDARY,
                    metaSummary = p.targetSetsCount?.let { "$it sets · targets preserved" }
                        ?: p.note.takeIf { it.isNotBlank() }
                        ?: "Standalone exercise"
                )
            }
        }
        RecentlyRemovedSheet(
            title = "Recently Removed",
            subtitle = "Tap Restore to recover an item with its notes and targets.",
            entries = removedEntries,
            onDismiss = { showRecentlyRemovedSheet = false },
            onRestore = { uid ->
                state.restoreRemovedItem(uid)
                if (state.recentlyRemoved.isEmpty()) {
                    showRecentlyRemovedSheet = false
                }
            },
            onClearAll = {
                state.clearRecentlyRemoved()
                showRecentlyRemovedSheet = false
            }
        )
    }

    if (showDiscardDialog) {
        DiscardLibraryDraftDialog(
            kind = LibraryDraftKind.ROUTINE,
            title = state.title.ifBlank { initialSeed.originalTitle },
            isEditMode = isEditMode,
            onDismiss = { showDiscardDialog = false },
            onConfirmDiscard = {
                showDiscardDialog = false
                skipFlushOnDispose = true
                onDiscard()
            }
        )
    }

    activeSetSetupUid?.let { targetUid ->
        val entry = state.items.firstOrNull { it.uid == targetUid }
        val altIdx = activeSetSetupAltIndex
        if (entry != null) {
            val primaryEx = entry.item as? DailyRoutineItem.StandaloneExercise
            val altEx = altIdx?.let { entry.item.alternatives.getOrNull(it) as? DailyRoutineAlternative.StandaloneExercise }
            val activeExName = altEx?.exerciseName ?: primaryEx?.exerciseName
            if (activeExName != null) {
                val contextBadge = if (altEx != null) "ALT · CUSTOM" else "PRIMARY"
                val waveSpec = altEx?.timerSpec ?: primaryEx?.timerSpec
                val initialSetup = if (altEx != null) {
                    val effectiveSetup = DailyRoutineCodec.resolveEffectiveExerciseAlternativeSetSetup(entry.item, altEx)
                    effectiveSetup.setSetup ?: com.fractanomics.crosstraining.util.SetSetupCodec.fromLegacyTarget(
                        setsCount = altEx.targetSetsCount ?: primaryEx?.targetSetsCount,
                        targetSpec = altEx.targetSpec ?: primaryEx?.targetSpec
                    )
                } else {
                    primaryEx?.setSetup ?: com.fractanomics.crosstraining.util.SetSetupCodec.fromLegacyTarget(
                        setsCount = primaryEx?.targetSetsCount,
                        targetSpec = primaryEx?.targetSpec
                    )
                }
                SetSetupDialog(
                    exerciseName = activeExName,
                    contextBadge = contextBadge,
                    initialSetup = initialSetup,
                    waveTimerSpec = waveSpec,
                    onDismiss = {
                        activeSetSetupUid = null
                        activeSetSetupAltIndex = null
                    },
                    onApply = { updatedSetup ->
                        if (altIdx != null && altEx != null) {
                            state.updateAltExerciseSetSetup(targetUid, altIdx, updatedSetup)
                        } else {
                            state.updateExerciseSetSetup(targetUid, updatedSetup)
                        }
                        activeSetSetupUid = null
                        activeSetSetupAltIndex = null
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutineItemAlternativesSection(
    entry: ComposerRoutineItem,
    state: DailyRoutineComposerState,
    allExercises: List<Exercise>,
    snackbarHostState: SnackbarHostState,
    coroutineScope: kotlinx.coroutines.CoroutineScope,
    blockBadgeBg: androidx.compose.ui.graphics.Color,
    blockBadgeText: androidx.compose.ui.graphics.Color,
    exBadgeBg: androidx.compose.ui.graphics.Color,
    exBadgeText: androidx.compose.ui.graphics.Color,
    onOpenAltPicker: () -> Unit,
    onOpenAltSetSetup: (Int) -> Unit = {}
) {
    val alts = entry.item.alternatives
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current

    if (alts.isEmpty()) {
        TextButton(
            onClick = onOpenAltPicker,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Icon(
                Icons.Filled.SwapHoriz,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text("Add alternative (optional)", style = MaterialTheme.typography.labelLarge)
        }
        return
    }

    val hasAnyInvalidAlt = alts.any { !isDailyRoutineAlternativeTargetValid(it) }
    val isSectionExpanded = (state.expandedAlternativesUids[entry.uid] == true) || hasAnyInvalidAlt

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (hasAnyInvalidAlt) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable { state.toggleAlternativesExpanded(entry.uid) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Filled.SwapHoriz,
                contentDescription = null,
                tint = if (hasAnyInvalidAlt) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Alternatives (${alts.size})",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = if (hasAnyInvalidAlt) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = if (isSectionExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (isSectionExpanded) "Collapse alternatives" else "Expand alternatives"
            )
        }
    }

    AnimatedVisibility(
        visible = isSectionExpanded,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            alts.forEachIndexed { altIdx, alt ->
                val isAltBlock = alt is DailyRoutineAlternative.BlockRef
                val altTitle = when (alt) {
                    is DailyRoutineAlternative.BlockRef -> alt.blockTitle
                    is DailyRoutineAlternative.StandaloneExercise -> alt.exerciseName
                }
                val altKey = state.altTargetKey(entry.uid, altIdx)

                OutlinedCard(
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    color = if (isAltBlock) blockBadgeBg else exBadgeBg,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = if (isAltBlock) "COMPLEX" else "EXERCISE",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isAltBlock) blockBadgeText else exBadgeText,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = "Alt #${altIdx + 1}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (alts.size >= 2) {
                                    IconButton(
                                        onClick = {
                                            state.moveAlternativeUp(entry.uid, altIdx)
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        },
                                        enabled = altIdx > 0,
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            Icons.Filled.ArrowUpward,
                                            contentDescription = "Move alternative $altTitle up",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            state.moveAlternativeDown(entry.uid, altIdx)
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        },
                                        enabled = altIdx < alts.lastIndex,
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            Icons.Filled.ArrowDownward,
                                            contentDescription = "Move alternative $altTitle down",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        val prev = state.promoteAlternativeToPrimaryWithSnapshot(entry.uid, altIdx)
                                        if (prev != null) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            coroutineScope.launch {
                                                if (snackbarHostState.showUndoSnackbar(
                                                        message = "Promoted \"$altTitle\" to Primary",
                                                        duration = SnackbarDuration.Long
                                                    )
                                                ) {
                                                    state.restoreItemPayload(prev)
                                                }
                                            }
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Make Primary", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                                }
                                IconButton(
                                    onClick = {
                                        val prev = state.removeAlternativeWithSnapshot(entry.uid, altIdx)
                                        if (prev != null) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            coroutineScope.launch {
                                                if (snackbarHostState.showUndoSnackbar(
                                                        message = "Removed alternative \"$altTitle\"",
                                                        duration = SnackbarDuration.Long
                                                    )
                                                ) {
                                                    state.restoreItemPayload(prev)
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Remove alternative $altTitle",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = altTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )

                        when (alt) {
                            is DailyRoutineAlternative.BlockRef -> {
                                val resolved = alt.resolvedBlock
                                if (resolved == null) {
                                    Text(
                                        text = "Complex not found in Library",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                } else {
                                    val preview = resolved.instructions.takeIf { it.isNotBlank() }
                                        ?: resolved.exercises.joinToString(" + ") { it.name }
                                    if (preview.isNotBlank()) {
                                        Text(
                                            text = preview,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    val altExercises = resolved.exercises
                                    if (altExercises.isNotEmpty()) {
                                        val exercisesById = remember(allExercises) { allExercises.associateBy { it.id } }
                                        val isInvalid = !isDailyRoutineAlternativeTargetValid(alt)
                                        val isTargetExpanded = state.expandedAltTargetKeys[altKey] == true || isInvalid
                                        if (!alt.hasConfiguredTargets) {
                                            TextButton(
                                                onClick = { state.enableAltBlockTargets(entry.uid, altIdx, exercisesById) },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Set targets (optional)", style = MaterialTheme.typography.labelLarge)
                                            }
                                        } else {
                                            val summaryText = formatBlockRoutineTargetsSummary(
                                                setsCount = alt.targetSetsCount ?: 4,
                                                exercises = altExercises,
                                                targetsById = alt.exerciseTargets,
                                                targetsByName = alt.exerciseTargetsByName
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (isInvalid) {
                                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { state.toggleAltTargetExpanded(entry.uid, altIdx) }
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = 48.dp)
                                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = "Targets: $summaryText",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (isInvalid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Icon(
                                                        imageVector = if (isTargetExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                                        contentDescription = if (isTargetExpanded) "Collapse alternative targets" else "Expand alternative targets"
                                                    )
                                                }
                                            }
                                            AnimatedVisibility(
                                                visible = isTargetExpanded,
                                                enter = expandVertically() + fadeIn(),
                                                exit = shrinkVertically() + fadeOut()
                                            ) {
                                                InlineBlockTargetsConfigPanel(
                                                    setsCount = alt.targetSetsCount ?: 4,
                                                    exercises = altExercises,
                                                    targetsById = alt.exerciseTargets,
                                                    targetsByName = alt.exerciseTargetsByName,
                                                    expandedExerciseKey = state.expandedAltBlockExerciseKeys[altKey],
                                                    onToggleExerciseExpanded = { exKey ->
                                                        state.toggleAltBlockExerciseExpanded(entry.uid, altIdx, exKey)
                                                    },
                                                    onUpdateSetsCount = { count -> state.updateAltBlockSetsCount(entry.uid, altIdx, count) },
                                                    onSelectMetric = { exId, exName, m -> state.updateAltBlockExerciseMetric(entry.uid, altIdx, exId, exName, m) },
                                                    onSelectMode = { exId, exName, mode -> state.updateAltBlockExerciseTargetMode(entry.uid, altIdx, exId, exName, mode) },
                                                    onUpdateFixed = { exId, exName, v -> state.updateAltBlockExerciseFixedValue(entry.uid, altIdx, exId, exName, v) },
                                                    onUpdatePerSet = { exId, exName, setIdx, v -> state.updateAltBlockExercisePerSetValue(entry.uid, altIdx, exId, exName, setIdx, v) },
                                                    onApplyPattern = { exId, exName, pat -> state.applyAltBlockExercisePattern(entry.uid, altIdx, exId, exName, pat) },
                                                    onClearTargets = {
                                                        val snap = state.clearAltTargetsWithSnapshot(entry.uid, altIdx)
                                                        if (snap != null) {
                                                            coroutineScope.launch {
                                                                if (snackbarHostState.showUndoSnackbar(
                                                                        message = "Cleared targets for $altTitle",
                                                                        duration = SnackbarDuration.Long
                                                                    )
                                                                ) {
                                                                    state.restoreItemPayload(snap)
                                                                }
                                                            }
                                                        }
                                                    },
                                                    onDone = { state.expandedAltTargetKeys[altKey] = false }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            is DailyRoutineAlternative.StandaloneExercise -> {
                                val isInvalid = !isDailyRoutineAlternativeTargetValid(alt)
                                val isTargetExpanded = state.expandedAltTargetKeys[altKey] == true || isInvalid
                                if (!alt.hasConfiguredTarget || alt.targetSpec == null) {
                                    val inheritedStatus = formatAlternativeTargetStatus(entry.item, alt)
                                    if (inheritedStatus != null) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = inheritedStatus,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                TextButton(
                                                    onClick = { state.enableAltExerciseTargets(entry.uid, altIdx) },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                ) {
                                                    Text("Customize", style = MaterialTheme.typography.labelLarge)
                                                }
                                            }
                                        }
                                    } else {
                                        TextButton(
                                            onClick = { state.enableAltExerciseTargets(entry.uid, altIdx) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Set targets (optional)", style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                } else {
                                    val summaryText = formatDailyRoutineTargetSummary(
                                        setsCount = alt.targetSetsCount ?: 4,
                                        spec = alt.targetSpec
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isInvalid) {
                                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { state.toggleAltTargetExpanded(entry.uid, altIdx) }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Targets: $summaryText",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isInvalid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Icon(
                                                imageVector = if (isTargetExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                                contentDescription = if (isTargetExpanded) "Collapse alternative targets" else "Expand alternative targets"
                                            )
                                        }
                                    }
                                    AnimatedVisibility(
                                        visible = isTargetExpanded,
                                        enter = expandVertically() + fadeIn(),
                                        exit = shrinkVertically() + fadeOut()
                                    ) {
                                        InlineExerciseTargetConfigPanel(
                                            setsCount = alt.targetSetsCount ?: 4,
                                            spec = alt.targetSpec,
                                            showSetsControl = true,
                                            onUpdateSetsCount = { count -> state.updateAltExerciseSetsCount(entry.uid, altIdx, count) },
                                            onSelectMetric = { m -> state.updateAltExerciseMetric(entry.uid, altIdx, m) },
                                            onSelectMode = { mode -> state.updateAltExerciseTargetMode(entry.uid, altIdx, mode) },
                                            onUpdateFixed = { v -> state.updateAltExerciseFixedValue(entry.uid, altIdx, v) },
                                            onUpdatePerSet = { setIdx, v -> state.updateAltExercisePerSetValue(entry.uid, altIdx, setIdx, v) },
                                            onApplyPattern = { pat -> state.applyAltExercisePattern(entry.uid, altIdx, pat) },
                                            onClearTargets = {
                                                val snap = state.clearAltTargetsWithSnapshot(entry.uid, altIdx)
                                                if (snap != null) {
                                                    coroutineScope.launch {
                                                        if (snackbarHostState.showUndoSnackbar(
                                                                message = "Cleared targets for $altTitle",
                                                                duration = SnackbarDuration.Long
                                                            )
                                                        ) {
                                                            state.restoreItemPayload(snap)
                                                        }
                                                    }
                                                }
                                            },
                                            onDone = { state.expandedAltTargetKeys[altKey] = false }
                                        )
                                    }
                                }

                                val altIsIsometric = alt.resolvedExercise?.category?.isCompletionOnly == true
                                if (!altIsIsometric) {
                                    val effAltSetup = DailyRoutineCodec.resolveEffectiveExerciseAlternativeSetSetup(entry.item, alt)
                                    val isCustomSetup = alt.setSetup != null && !effAltSetup.isInherited
                                    run {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = if (isCustomSetup) {
                                                        MaterialTheme.colorScheme.tertiaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.secondaryContainer
                                                    }
                                                ) {
                                                    Text(
                                                        text = when {
                                                            isCustomSetup -> "Custom sets"
                                                            effAltSetup.setSetup != null -> "Inherited"
                                                            else -> "Straight sets"
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (isCustomSetup) {
                                                            MaterialTheme.colorScheme.onTertiaryContainer
                                                        } else {
                                                            MaterialTheme.colorScheme.onSecondaryContainer
                                                        },
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    if (isCustomSetup) {
                                                        TextButton(
                                                            onClick = { state.updateAltExerciseSetSetup(entry.uid, altIdx, null) },
                                                            modifier = Modifier.heightIn(min = 48.dp)
                                                        ) {
                                                            Text("Reset", style = MaterialTheme.typography.labelMedium)
                                                        }
                                                    }
                                                    TextButton(
                                                        onClick = { onOpenAltSetSetup(altIdx) },
                                                        modifier = Modifier.heightIn(min = 48.dp)
                                                    ) {
                                                        Text(
                                                            if (isCustomSetup) "Edit sets" else "Customize sets",
                                                            style = MaterialTheme.typography.labelLarge
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = alt.note,
                                    onValueChange = { state.updateAlternativeExerciseNote(entry.uid, altIdx, it) },
                                    label = { Text("Alternative note (optional)") },
                                    placeholder = { Text("e.g. Sub on cable stack") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onOpenAltPicker,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add alternative", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AvailableBlockCard(
    block: AvailableBlock,
    lastSessionSummary: com.fractanomics.crosstraining.util.LastBlockSessionSummary?,
    hasUnsavedDraft: Boolean = false,
    onLogBlock: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    var showOverflow by remember(block.id) { mutableStateOf(false) }
    var instructionsExpanded by remember(block.id) { mutableStateOf(false) }
    var hasInstructionsOverflow by remember(block.id, block.instructions) {
        mutableStateOf(block.instructions.lines().size > 4 || block.instructions.length > 160)
    }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val fontScale = LocalDensity.current.fontScale
            val logComplexButton: @Composable () -> Unit = {
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onLogBlock()
                    },
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        "Log Complex ▸",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (hasUnsavedDraft) {
                        LibraryCardDraftPill()
                    }
                    Text(
                        text = block.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!shouldStackCompactActions(fontScale)) {
                    logComplexButton()
                }

                Box {
                    IconButton(
                        onClick = { showOverflow = true },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = "Complex options for ${block.title}"
                        )
                    }
                    DropdownMenu(
                        expanded = showOverflow,
                        onDismissRequest = { showOverflow = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit") },
                            leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                            onClick = { showOverflow = false; onEdit() }
                        )
                        DropdownMenuItem(
                            text = { Text("Duplicate") },
                            leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                            onClick = { showOverflow = false; onDuplicate() }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete") },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = { showOverflow = false; onDelete() }
                        )
                    }
                }
            }

            if (shouldStackCompactActions(fontScale)) {
                logComplexButton()
            }

            if (block.instructions.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = block.instructions,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (instructionsExpanded) Int.MAX_VALUE else 4,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { layoutResult ->
                            if (layoutResult.hasVisualOverflow) {
                                hasInstructionsOverflow = true
                            }
                        }
                    )
                    if (hasInstructionsOverflow || instructionsExpanded) {
                        Text(
                            text = if (instructionsExpanded) "Show less" else "Show more",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable { instructionsExpanded = !instructionsExpanded }
                                .padding(vertical = 2.dp)
                        )
                    }
                }
            }

            if (block.exercises.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    block.exercises.forEach { ex ->
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = ex.name,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (lastSessionSummary != null) {
                        "Last: ${lastSessionSummary.setWeightsSummary}"
                    } else {
                        "Not logged yet"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = if (lastSessionSummary != null) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (block.trackedPrs.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "🔥 ${block.trackedPrs.size} tracked PR(s)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun QuickCreateBlockSheet(
    sheetInstanceKey: String,
    initialSeed: ComplexDraftSnapshot,
    editorDemoMode: Boolean,
    exercises: List<Exercise>,
    onCreateExercise: (String, (Exercise) -> Unit) -> Unit,
    onDraftChanged: (ComplexDraftSnapshot, Boolean) -> Unit,
    onFlushOnDispose: (ComplexDraftSnapshot, Boolean) -> Unit,
    onMinimize: (ComplexDraftSnapshot, Boolean) -> Unit,
    onDiscard: () -> Unit,
    onSave: (title: String, instructions: String, selectedExerciseIds: List<Long>, editingComplexId: Long?) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember(sheetInstanceKey) { SnackbarHostState() }
    var scrollRestored by remember(sheetInstanceKey) { mutableStateOf(false) }
    var skipFlushOnDispose by remember(sheetInstanceKey) { mutableStateOf(false) }
    var showDiscardDialog by remember(sheetInstanceKey) { mutableStateOf(false) }
    var showReorderSheet by remember(sheetInstanceKey) { mutableStateOf(false) }

    var title by remember(sheetInstanceKey) { mutableStateOf(initialSeed.title) }
    var instructions by remember(sheetInstanceKey) { mutableStateOf(initialSeed.instructions) }
    var movementQuery by remember(sheetInstanceKey) { mutableStateOf("") }
    var newMovementName by remember(sheetInstanceKey) { mutableStateOf("") }
    val selectedIds = remember(sheetInstanceKey) {
        mutableStateListOf<Long>().apply {
            addAll(initialSeed.selectedExerciseIds)
        }
    }
    val locallyCreatedExercises = remember(sheetInstanceKey) { mutableStateListOf<Exercise>() }
    var hasInteracted by remember(sheetInstanceKey) {
        mutableStateOf(initialSeed.editingComplexId != null || initialSeed.hasUnsavedChanges())
    }
    val canSave = canSaveComplexEditor(title, selectedIds.size)
    val validationError = complexEditorValidationError(title, selectedIds.size, hasInteracted)

    val allExercises = remember(exercises, locallyCreatedExercises.size) {
        (exercises + locallyCreatedExercises).distinctBy { it.id }
    }

    val orderedSelectedExercises = remember(selectedIds.toList(), allExercises) {
        val byId = allExercises.associateBy { it.id }
        selectedIds.mapNotNull { byId[it] }
    }

    fun removeSelectedMovementAt(index: Int) {
        if (index !in selectedIds.indices) return
        val removedId = selectedIds.removeAt(index)
        hasInteracted = true
        val removedName = allExercises.firstOrNull { it.id == removedId }?.name ?: "movement"
        coroutineScope.launch {
            if (snackbarHostState.showUndoSnackbar("Removed $removedName", duration = SnackbarDuration.Long)) {
                if (removedId !in selectedIds) {
                    selectedIds.add(index.coerceIn(0, selectedIds.size), removedId)
                }
            }
        }
    }

    val filteredMovements = remember(allExercises, movementQuery) {
        val needle = movementQuery.trim().lowercase()
        val sorted = allExercises.sortedBy { it.name.lowercase() }
        if (needle.isEmpty()) sorted
        else sorted.filter { it.name.lowercase().contains(needle) }
    }

    fun buildDraftSnapshot(): ComplexDraftSnapshot = initialSeed.copy(
        title = title,
        instructions = instructions,
        selectedExerciseIds = selectedIds.toList(),
        scrollOffsetPx = if (scrollRestored) scrollState.value else initialSeed.scrollOffsetPx,
        updatedAtEpochMillis = 0L
    )

    LaunchedEffect(sheetInstanceKey) {
        val target = initialSeed.scrollOffsetPx
        if (target > 0) {
            withFrameNanos { }
            scrollState.scrollTo(target.coerceAtMost(scrollState.maxValue))
        }
        scrollRestored = true
    }

    LaunchedEffect(sheetInstanceKey, editorDemoMode) {
        snapshotFlow { buildDraftSnapshot() }
            .distinctUntilChanged()
            .collect { snap ->
                if (!skipFlushOnDispose) {
                    onDraftChanged(snap, editorDemoMode)
                }
            }
    }

    DisposableEffect(sheetInstanceKey, editorDemoMode) {
        onDispose {
            if (!skipFlushOnDispose) {
                onFlushOnDispose(buildDraftSnapshot(), editorDemoMode)
            }
        }
    }

    val handleMinimize: () -> Unit = {
        val snap = buildDraftSnapshot()
        skipFlushOnDispose = true
        onMinimize(snap, editorDemoMode)
    }

    val currentSnapshot = buildDraftSnapshot()
    val isDirty = currentSnapshot.hasUnsavedChanges()
    val isEditMode = initialSeed.editingComplexId != null

    ModalBottomSheet(
        onDismissRequest = handleMinimize,
        sheetState = sheetState
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LibrarySheetHeader(
                    title = if (isEditMode) "Edit Complex" else "New Complex",
                isDirty = isDirty,
                isEditMode = isEditMode,
                onRequestDiscard = { showDiscardDialog = true },
                onMinimize = handleMinimize
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 460.dp)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = sanitizeComplexNameInput(it)
                        hasInteracted = true
                    },
                    label = { Text("Complex Name") },
                    placeholder = { Text("e.g. Clean Complex") },
                    singleLine = false,
                    minLines = 1,
                    maxLines = 2,
                    isError = hasInteracted && title.trim().isEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("Instructions") },
                    placeholder = { Text("e.g. Every 90s x 6 sets: 1 Clean Pull + 1 Clean + 1 Jerk") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Exercises (${selectedIds.size} selected)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (hasInteracted && selectedIds.isEmpty()) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )

                if (orderedSelectedExercises.isNotEmpty()) {
                    SelectedMovementOrderSection(
                        orderedExercises = orderedSelectedExercises,
                        onMoveDelta = { idx, delta ->
                            val targetEx = orderedSelectedExercises.getOrNull(idx)
                            val actualIdx = if (targetEx != null) selectedIds.indexOf(targetEx.id) else idx
                            if (actualIdx in selectedIds.indices &&
                                moveListItemByDelta(selectedIds, actualIdx, delta) != null
                            ) {
                                hasInteracted = true
                            }
                        },
                        onOpenReorderSheet = { showReorderSheet = true },
                        onRemoveAt = { idx ->
                            val targetEx = orderedSelectedExercises.getOrNull(idx)
                            val actualIdx = if (targetEx != null) selectedIds.indexOf(targetEx.id) else idx
                            removeSelectedMovementAt(actualIdx)
                        }
                    )
                }

                OutlinedTextField(
                    value = movementQuery,
                    onValueChange = { movementQuery = it },
                    placeholder = { Text("Filter exercises...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    filteredMovements.forEach { ex ->
                        val isSelected = ex.id in selectedIds
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                hasInteracted = true
                                if (isSelected) {
                                    val idx = selectedIds.indexOf(ex.id)
                                    if (idx >= 0) removeSelectedMovementAt(idx)
                                } else {
                                    selectedIds.add(ex.id)
                                }
                            },
                            leadingIcon = if (isSelected) {
                                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            label = { Text(ex.name) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newMovementName,
                        onValueChange = { newMovementName = it },
                        placeholder = { Text("New movement name") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        enabled = newMovementName.trim().isNotEmpty(),
                        onClick = {
                            val nameToCreate = newMovementName.trim()
                            newMovementName = ""
                            onCreateExercise(nameToCreate) { created ->
                                hasInteracted = true
                                if (locallyCreatedExercises.none { it.id == created.id }) {
                                    locallyCreatedExercises.add(created)
                                }
                                if (created.id !in selectedIds) {
                                    selectedIds.add(created.id)
                                }
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("+ Add")
                    }
                }
            }

            validationError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Medium
                )
            }

            Button(
                enabled = canSave,
                onClick = {
                    hasInteracted = true
                    if (canSave) {
                        skipFlushOnDispose = true
                        onSave(
                            title.trim(),
                            instructions.trim(),
                            selectedIds.toList(),
                            initialSeed.editingComplexId
                        )
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text(
                    text = if (isEditMode) "Save Complex" else "Create Complex",
                    fontWeight = FontWeight.Bold
                )
            }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }

    if (showReorderSheet) {
        val reorderRows = orderedSelectedExercises.map { ex ->
            ReorderableRowItem(
                key = ex.id.toString(),
                title = ex.name,
                badgeLabel = ex.category.label.uppercase(),
                badgeTone = RecoveryBadgeTone.SECONDARY
            )
        }
        ReorderItemsSheet(
            title = "Reorder Complex Movements",
            subtitle = "Set the exact movement order for this complex.",
            items = reorderRows,
            onDismiss = { showReorderSheet = false },
            onApplyOrder = { orderedKeys ->
                val reorderedIds = orderedKeys.mapNotNull { it.toLongOrNull() }
                val remaining = selectedIds.filter { it !in reorderedIds }
                selectedIds.clear()
                selectedIds.addAll(reorderedIds + remaining)
                hasInteracted = true
                showReorderSheet = false
                coroutineScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar("Movement order updated", duration = SnackbarDuration.Short)
                }
            }
        )
    }

    if (showDiscardDialog) {
        DiscardLibraryDraftDialog(
            kind = LibraryDraftKind.COMPLEX,
            title = title.ifBlank { initialSeed.originalTitle },
            isEditMode = isEditMode,
            onDismiss = { showDiscardDialog = false },
            onConfirmDiscard = {
                showDiscardDialog = false
                skipFlushOnDispose = true
                onDiscard()
            }
        )
    }
}

internal fun formatRoutineBlockCardExercises(
    blk: RoutineBlock,
    exercises: List<Exercise>
): List<String> {
    val exercisesById = exercises.associateBy { it.id }
    return RoutineTargetCodec.decodeBlockExercises(blk, exercisesById).map { (exId, spec) ->
        val exName = exercisesById[exId]?.name ?: "Exercise #$exId"
        "$exName · ${RoutineTargetCodec.formatExerciseTargetBadge(spec, blk.setsCount)}"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutineBlockCard(
    idx: Int,
    blk: RoutineBlock,
    exercises: List<Exercise>
) {
    val isStructuredV2 = RoutineTargetCodec.hasStructuredHeader(blk.notes)
    val cleanNotes = RoutineTargetCodec.extractCleanNotes(blk.notes)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${idx + 1}. ${blk.name.ifBlank { blk.kind.label }}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f, fill = false)
            )
            Box(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    blk.kind.shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        val detailLine = if (isStructuredV2) {
            listOfNotNull(
                blk.format.takeIf { it.isNotBlank() }?.let { "Format: $it" },
                "${blk.setsCount} ${if (blk.setsCount == 1) "set" else "sets"}"
            ).joinToString(" · ")
        } else {
            listOfNotNull(
                blk.format.takeIf { it.isNotBlank() }?.let { "Format: $it" },
                if (blk.targetRepsScheme.isNotBlank()) "Reps: ${blk.targetRepsScheme}" else null,
                if (blk.setsCount > 1) "${blk.setsCount} sets" else null
            ).joinToString(" · ")
        }

        if (detailLine.isNotBlank()) {
            Text(detailLine, style = MaterialTheme.typography.bodySmall)
        }

        val (wInt, rInt, sMetric) = parseMetabolicNotes(cleanNotes)
        if (wInt.isNotBlank() || rInt.isNotBlank()) {
            val metaSummary = listOfNotNull(
                if (wInt.isNotBlank()) "Work: $wInt" else null,
                if (rInt.isNotBlank()) "Rest: $rInt" else null,
                "Score: ${sMetric.label}"
            ).joinToString("  ·  ")
            Text(
                text = metaSummary,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        if (isStructuredV2) {
            val formattedPills = remember(blk, exercises) { formatRoutineBlockCardExercises(blk, exercises) }
            if (formattedPills.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    formattedPills.forEach { badgeText ->
                        Box(
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
            if (cleanNotes.isNotBlank() && wInt.isBlank() && rInt.isBlank()) {
                Text(
                    text = cleanNotes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        } else {
            val targetExNames = blk.exerciseIdsCsv.split(",")
                .mapNotNull { idStr -> idStr.trim().toLongOrNull() }
                .mapNotNull { id -> exercises.firstOrNull { it.id == id }?.name }

            if (targetExNames.isNotEmpty()) {
                if (targetExNames.size > 1 || blk.kind == BlockKind.COMPLEX || blk.kind == BlockKind.SUPERSET) {
                    val seqText = formatExerciseSequence(targetExNames, blk.targetRepsScheme)
                    Text(
                        text = "Sequence: $seqText",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        targetExNames.forEach { exName ->
                            Box(
                                modifier = Modifier
                                    .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(exName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }
                    }
                }
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExerciseEditorSheet(
    sheetInstanceKey: String,
    initialSeed: ExerciseDraftSnapshot,
    editorDemoMode: Boolean,
    onDraftChanged: (ExerciseDraftSnapshot, Boolean) -> Unit,
    onFlushOnDispose: (ExerciseDraftSnapshot, Boolean) -> Unit,
    onMinimize: (ExerciseDraftSnapshot, Boolean) -> Unit,
    onDiscard: () -> Unit,
    onSave: (name: String, category: ExerciseCategory, metricType: MetricType, usesBodyWeight: Boolean, editingExerciseId: Long?) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var skipFlushOnDispose by remember(sheetInstanceKey) { mutableStateOf(false) }
    var showDiscardDialog by remember(sheetInstanceKey) { mutableStateOf(false) }

    var name by remember(sheetInstanceKey) { mutableStateOf(initialSeed.name) }
    var category by remember(sheetInstanceKey) { mutableStateOf(initialSeed.resolvedCategory()) }
    var metric by remember(sheetInstanceKey) { mutableStateOf(initialSeed.resolvedMetricType()) }
    var usesBodyWeight by remember(sheetInstanceKey) { mutableStateOf(initialSeed.usesBodyWeight) }

    val supportsBodyWeight = metric == MetricType.WEIGHT || metric == MetricType.REPS

    fun buildDraftSnapshot(): ExerciseDraftSnapshot = initialSeed.copy(
        name = name,
        category = category.name,
        metricType = metric.name,
        usesBodyWeight = supportsBodyWeight && usesBodyWeight,
        updatedAtEpochMillis = 0L
    )

    LaunchedEffect(sheetInstanceKey, editorDemoMode) {
        snapshotFlow { buildDraftSnapshot() }
            .distinctUntilChanged()
            .collect { snap ->
                if (!skipFlushOnDispose) {
                    onDraftChanged(snap, editorDemoMode)
                }
            }
    }

    DisposableEffect(sheetInstanceKey, editorDemoMode) {
        onDispose {
            if (!skipFlushOnDispose) {
                onFlushOnDispose(buildDraftSnapshot(), editorDemoMode)
            }
        }
    }

    val handleMinimize: () -> Unit = {
        val snap = buildDraftSnapshot()
        skipFlushOnDispose = true
        onMinimize(snap, editorDemoMode)
    }

    val currentSnapshot = buildDraftSnapshot()
    val isDirty = currentSnapshot.hasUnsavedChanges()
    val isEditMode = initialSeed.editingExerciseId != null

    ModalBottomSheet(
        onDismissRequest = handleMinimize,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LibrarySheetHeader(
                title = if (isEditMode) "Edit Exercise" else "New Exercise",
                isDirty = isDirty,
                isEditMode = isEditMode,
                onRequestDiscard = { showDiscardDialog = true },
                onMinimize = handleMinimize
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Exercise Name *") },
                    placeholder = { Text("e.g. Front Squat") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Dropdown(
                    label = "Category",
                    options = ExerciseCategory.entries.filter { !it.isCompletionOnly },
                    selected = category,
                    labelOf = { it.label },
                    onSelect = { category = it }
                )
                Dropdown(
                    label = "Tracked metric",
                    options = MetricType.entries,
                    selected = metric,
                    labelOf = { "${it.label} (${it.defaultUnit})" + if (it.tracksRepMax) " · RM" else "" },
                    onSelect = { metric = it }
                )
                if (supportsBodyWeight) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Load Tracking",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .toggleable(
                                        value = usesBodyWeight,
                                        role = androidx.compose.ui.semantics.Role.Switch,
                                        onValueChange = { usesBodyWeight = it }
                                    )
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Uses body weight",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Auto-fills your latest body weight when logging sets. Past sessions won't change.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                androidx.compose.material3.Switch(
                                    checked = usesBodyWeight,
                                    onCheckedChange = null
                                )
                            }
                        }
                    }
                }
            }

            Button(
                enabled = name.trim().isNotEmpty(),
                onClick = {
                    if (name.trim().isNotEmpty()) {
                        skipFlushOnDispose = true
                        onSave(
                            name.trim(),
                            category,
                            metric,
                            supportsBodyWeight && usesBodyWeight,
                            initialSeed.editingExerciseId
                        )
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text(
                    text = if (isEditMode) "Save Exercise" else "Create Exercise",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showDiscardDialog) {
        DiscardLibraryDraftDialog(
            kind = LibraryDraftKind.EXERCISE,
            title = name.ifBlank { initialSeed.originalName },
            isEditMode = isEditMode,
            onDismiss = { showDiscardDialog = false },
            onConfirmDiscard = {
                showDiscardDialog = false
                skipFlushOnDispose = true
                onDiscard()
            }
        )
    }
}

fun formatExerciseSequence(exNames: List<String>, repScheme: String): String {
    if (exNames.isEmpty()) return ""
    if (exNames.size == 1) return exNames.first()
    val repParts = repScheme.split(Regex("[+/\\-,]")).map { it.trim() }.filter { it.isNotBlank() }
    return exNames.mapIndexed { idx, name ->
        val reps = repParts.getOrNull(idx) ?: repParts.lastOrNull()
        if (reps != null && reps.isNotBlank()) "$name ($reps reps)" else name
    }.joinToString("  ➔  ")
}

fun parseMetabolicNotes(notes: String): Triple<String, String, MetricType> {
    var work = ""
    var rest = ""
    var metric = MetricType.TIME
    notes.lines().firstOrNull()?.split("|")?.forEach { part ->
        val trimmed = part.trim()
        when {
            trimmed.startsWith("Work:", ignoreCase = true) -> work = trimmed.substringAfter("Work:").trim()
            trimmed.startsWith("Rest:", ignoreCase = true) -> rest = trimmed.substringAfter("Rest:").trim()
            trimmed.startsWith("Score:", ignoreCase = true) -> {
                val mStr = trimmed.substringAfter("Score:").trim()
                metric = runCatching { MetricType.valueOf(mStr.uppercase()) }.getOrDefault(MetricType.TIME)
            }
        }
    }
    return Triple(work, rest, metric)
}

fun formatMetabolicNotes(work: String, rest: String, metric: MetricType, notes: String): String {
    val metaParts = mutableListOf<String>()
    if (work.isNotBlank()) metaParts.add("Work: ${work.trim()}")
    if (rest.isNotBlank()) metaParts.add("Rest: ${rest.trim()}")
    metaParts.add("Score: ${metric.name}")
    val metaHeader = metaParts.joinToString(" | ")
    val userCustomNotes = notes.lines().filter { !it.contains("Score:") && !it.contains("Work:") && !it.contains("Rest:") }.joinToString("\n").trim()
    return if (userCustomNotes.isNotBlank()) "$metaHeader\n$userCustomNotes" else metaHeader
}

@Composable
private fun ShareWorkoutModalDialog(shareCode: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val shareLink = "https://crosstraining.app/w/$shareCode"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share Workout") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Share this 6-character code with gym partners to let them import your workout:")
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        shareCode,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Text("Or send the share link via WhatsApp, Email, or SMS:", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(
                    onClick = {
                        val sendIntent = Intent().apply {
                            action = Intent.ACTION_SEND
                            putExtra(Intent.EXTRA_TEXT, "Check out my workout in CrossTraining! Share Code: $shareCode\nLink: $shareLink")
                            type = "text/plain"
                        }
                        val shareIntent = Intent.createChooser(sendIntent, "Share Workout via")
                        context.startActivity(shareIntent)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Share via App...")
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
private fun ImportWorkoutModalDialog(
    onDismiss: () -> Unit,
    onImportCode: (String) -> Unit
) {
    var codeInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import Shared Workout") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Enter the 6-character Share Code provided by a gym partner or coach:")
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it.uppercase() },
                    label = { Text("Share Code (e.g. FRAN21)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = codeInput.trim().length >= 4,
                onClick = { onImportCode(codeInput.trim()) }
            ) { Text("Import Workout") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun CommunityWorkoutsModalDialog(
    viewModel: AppViewModel,
    onDismiss: () -> Unit,
    onImportPayload: (SharedWorkoutPayload) -> Unit
) {
    val communityWorkouts by viewModel.communityWorkouts.collectAsStateWithLifecycle()
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        viewModel.fetchCommunityWorkouts()
        isLoading = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Community Shared Workouts") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isLoading) {
                    Text("Loading community workouts...", style = MaterialTheme.typography.bodyMedium)
                } else if (communityWorkouts.isEmpty()) {
                    Text(
                        "No community workouts shared yet. Be the first to share your daily routine!",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    communityWorkouts.forEach { workout ->
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(workout.routineName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Box(
                                        modifier = Modifier
                                            .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(4.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(workout.shareCode, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                }

                                if (workout.description.isNotBlank()) {
                                    Text(workout.description, style = MaterialTheme.typography.bodySmall)
                                }

                                Text(
                                    "Blocks: ${workout.blocks.size} · Format: ${workout.defaultFormat.ifBlank { "Custom" }}",
                                    style = MaterialTheme.typography.labelMedium
                                )

                                Button(
                                    onClick = { onImportPayload(workout) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Import to My Library")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
