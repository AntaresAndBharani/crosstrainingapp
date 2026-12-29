package com.fractanomics.crosstraining.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.fractanomics.crosstraining.ui.theme.OchreOnWarningDark
import com.fractanomics.crosstraining.ui.theme.OchreOnWarningLight
import com.fractanomics.crosstraining.ui.theme.OchreWarningDark
import com.fractanomics.crosstraining.ui.theme.OchreWarningLight
import com.fractanomics.crosstraining.ui.theme.isAppDarkTheme
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fractanomics.crosstraining.data.analytics.FatLossAnalytics
import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.BlockWithSets
import com.fractanomics.crosstraining.data.model.CycleType
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.data.model.RepMax
import com.fractanomics.crosstraining.data.model.Routine
import com.fractanomics.crosstraining.data.model.RoutineWithBlocks
import com.fractanomics.crosstraining.data.model.SessionWithBlocks
import com.fractanomics.crosstraining.data.model.ActiveSessionTimingDraft
import com.fractanomics.crosstraining.data.model.ManualTimingResult
import com.fractanomics.crosstraining.data.model.SessionTimingCodec
import com.fractanomics.crosstraining.data.model.SessionTimingData
import com.fractanomics.crosstraining.data.model.SessionTimingFormatter
import com.fractanomics.crosstraining.data.model.SessionTimingRules
import com.fractanomics.crosstraining.ui.components.ForgottenSaveTimingDialog
import com.fractanomics.crosstraining.ui.components.SessionTimeEditDialog
import com.fractanomics.crosstraining.ui.components.SessionTimingSummaryCard
import com.fractanomics.crosstraining.ui.timer.TimerOrigin
import com.fractanomics.crosstraining.ui.AppViewModel
import com.fractanomics.crosstraining.ui.BlockDraft
import com.fractanomics.crosstraining.ui.RepMaxDraft
import com.fractanomics.crosstraining.ui.SessionDraft
import com.fractanomics.crosstraining.ui.SetDraft
import com.fractanomics.crosstraining.ui.components.DailyCheckInBottomSheet
import com.fractanomics.crosstraining.ui.components.DailyCheckInCard
import com.fractanomics.crosstraining.ui.WORKOUT_FORMATS
import com.fractanomics.crosstraining.ui.components.AppNumericTextField
import com.fractanomics.crosstraining.ui.components.DateField
import com.fractanomics.crosstraining.ui.components.Dropdown
import com.fractanomics.crosstraining.ui.components.EmptyState
import com.fractanomics.crosstraining.ui.components.QuickAddWorkoutDialog
import com.fractanomics.crosstraining.ui.components.WorkoutJourneyAssistantSheet
import com.fractanomics.crosstraining.ui.trimmed
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.derivedStateOf
import com.fractanomics.crosstraining.R
import com.fractanomics.crosstraining.ui.components.InSessionTimerBar
import com.fractanomics.crosstraining.ui.components.InSessionTimerSheet
import com.fractanomics.crosstraining.ui.components.SubBlockInlineTimer
import com.fractanomics.crosstraining.ui.components.resolveTransitionAccentColor
import com.fractanomics.crosstraining.ui.components.resolveTransitionContainerColor
import com.fractanomics.crosstraining.ui.components.showUndoSnackbar
import com.fractanomics.crosstraining.ui.draft.ActiveLegacyBlockSnapshot
import com.fractanomics.crosstraining.ui.draft.ActiveLegacySetSnapshot
import com.fractanomics.crosstraining.ui.draft.ActiveWorkoutDraftSnapshot
import com.fractanomics.crosstraining.ui.draft.LiveSessionDockResolver
import com.fractanomics.crosstraining.ui.formatShort
import com.fractanomics.crosstraining.ui.theme.OchreOnContainerDark
import com.fractanomics.crosstraining.ui.theme.OchreOnContainerLight
import com.fractanomics.crosstraining.ui.timer.NotificationPermissionHelper
import com.fractanomics.crosstraining.ui.timer.SessionTimerBlockEntry
import com.fractanomics.crosstraining.ui.timer.TimerEngine
import com.fractanomics.crosstraining.ui.timer.TimerEngineProvider
import com.fractanomics.crosstraining.ui.timer.TimerPhase
import com.fractanomics.crosstraining.ui.timer.WorkoutFinishEtaResolver
import com.fractanomics.crosstraining.ui.timer.ResolvedPerRoundSchedule
import com.fractanomics.crosstraining.ui.timer.TimerPerRoundSource
import com.fractanomics.crosstraining.ui.timer.TimerQueueAnchor
import com.fractanomics.crosstraining.ui.timer.TimerService
import com.fractanomics.crosstraining.ui.timer.WorkoutTimerQueueBuilder
import com.fractanomics.crosstraining.data.StagedRoutineAlternativeAddition
import com.fractanomics.crosstraining.util.AvailableBlock
import com.fractanomics.crosstraining.util.AvailableBlockCodec
import com.fractanomics.crosstraining.util.AvailableBlockExercise
import com.fractanomics.crosstraining.util.DailyRoutine
import com.fractanomics.crosstraining.util.DailyRoutineAlternative
import com.fractanomics.crosstraining.util.DailyRoutineCodec
import com.fractanomics.crosstraining.util.DailyRoutineItem
import com.fractanomics.crosstraining.util.DailyRoutineItemType
import com.fractanomics.crosstraining.util.DailyRoutineTimerSpec
import com.fractanomics.crosstraining.util.SessionBlockHydrationResult
import com.fractanomics.crosstraining.util.EvaluatedPrChip
import com.fractanomics.crosstraining.util.ExerciseTargetMetric
import com.fractanomics.crosstraining.util.RepScheme
import com.fractanomics.crosstraining.util.RoutineExerciseTargetSpec
import com.fractanomics.crosstraining.util.RoutineTargetCodec
import com.fractanomics.crosstraining.util.STANDARD_RM_REPS
import com.fractanomics.crosstraining.util.TargetMode
import com.fractanomics.crosstraining.util.TrackedPrSlot
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

internal enum class AddBlockSheetOpenMode {
    PREFER_SAVED,
    SMART_DEFAULT
}

internal fun canRemoveResidualLegacyBlock(
    loadedSimplifiedCount: Int,
    legacyBlockCount: Int
): Boolean = loadedSimplifiedCount > 0 || legacyBlockCount >= 1

internal fun canMoveStandaloneLegacyBlock(
    blocks: List<BlockState>,
    index: Int,
    delta: Int
): Boolean {
    if (delta == 0 || index !in blocks.indices) return false
    val current = blocks[index]
    if (current.subBlock.isNotBlank() || current.isBlankLegacyPlaceholder()) return false
    val targetIndex = index + delta
    if (targetIndex !in blocks.indices) return false
    val neighbor = blocks[targetIndex]
    return neighbor.subBlock.isBlank() && !neighbor.isBlankLegacyPlaceholder()
}

internal fun expandDailyRoutineForSession(
    routine: DailyRoutine,
    availableBlocks: List<AvailableBlock>,
    sessions: List<SessionWithBlocks>,
    exercises: List<Exercise>,
    repMaxes: List<RepMax>,
    weightUnit: String,
    isEditMode: Boolean = false,
    editingSessionId: Long? = null
): List<LoadedAvailableBlockState> {
    val blocksById = availableBlocks.associateBy { it.id }
    val exercisesById = exercises.associateBy { it.id }
    val exercisesByLowerName = exercises.associateBy { it.name.trim().lowercase() }
    val slotOccurrences = DailyRoutineCodec.computeItemSlotOccurrences(routine.items)

    return routine.items.mapIndexedNotNull { idx, item ->
        val (occIdx, totalOcc) = slotOccurrences[idx]
        when (item) {
            is DailyRoutineItem.BlockRef -> {
                val block = item.resolvedBlock
                    ?: item.blockId.takeIf { it > 0L }?.let { blocksById[it] }
                    ?: availableBlocks.firstOrNull { it.title.equals(item.blockTitle, ignoreCase = true) }
                    ?: return@mapIndexedNotNull null
                buildLoadedAvailableBlockState(
                    block = block,
                    sessions = sessions,
                    exercises = exercises,
                    weightUnit = weightUnit,
                    isEditMode = isEditMode,
                    editingSessionId = editingSessionId,
                    routineTargetSetsCount = item.targetSetsCount,
                    routineExerciseTargets = item.exerciseTargets,
                    routineExerciseTargetsByName = item.exerciseTargetsByName,
                    sourceRoutineItem = item,
                    routineFilter = routine,
                    occurrenceIndex = occIdx,
                    totalOccurrences = totalOcc
                )
            }

            is DailyRoutineItem.StandaloneExercise -> {
                val ex = item.resolvedExercise
                    ?: item.exerciseId.takeIf { it > 0L }?.let { exercisesById[it] }
                    ?: exercisesByLowerName[item.exerciseName.trim().lowercase()]
                    ?: Exercise(id = item.exerciseId, name = item.exerciseName)
                buildLoadedStandaloneExerciseState(
                    exercise = ex,
                    note = item.note,
                    defaultTrackedPrs = item.defaultTrackedPrs,
                    sessions = sessions,
                    repMaxes = repMaxes,
                    weightUnit = weightUnit,
                    isEditMode = isEditMode,
                    editingSessionId = editingSessionId,
                    targetSetsCount = item.targetSetsCount,
                    targetSpec = item.targetSpec,
                    sourceRoutineItem = item,
                    routineFilter = routine,
                    occurrenceIndex = occIdx,
                    totalOccurrences = totalOcc,
                    setSetup = item.setSetup
                )
            }
        }
    }
}

internal fun reassignSessionDailyRoutine(
    targetRoutine: DailyRoutine?,
    blocks: List<LoadedAvailableBlockState>,
    legacyBlocks: List<BlockState> = emptyList()
): Pair<Long?, String> {
    val newId = targetRoutine?.id?.takeIf { it > 0L }
    val newTitle = targetRoutine?.title.orEmpty()
    blocks.forEach { blk ->
        if (newId == null) {
            blk.sourceDailyRoutineId = null
            blk.sourceDailyRoutineTitle = ""
            blk.originDailyRoutineId = null
            blk.originDailyRoutineTitle = ""
            blk.sourceRoutineItem = null
            blk.activeSwapOptionKey = null
            blk.saveAsAlternativeChecked = false
        } else if (!blk.isOneOffAdHocSwap) {
            blk.sourceDailyRoutineId = newId
            blk.sourceDailyRoutineTitle = newTitle
        }
    }
    legacyBlocks.forEach { blk ->
        blk.dailyRoutineId = newId
    }
    return newId to newTitle
}

internal fun resolveAppendedSessionRoutineLink(
    appendedRoutine: DailyRoutine,
    blocks: List<LoadedAvailableBlockState>,
    legacyBlocks: List<BlockState> = emptyList()
): Pair<Long?, String> {
    val distinctIds = (
        blocks.mapNotNull { it.sourceDailyRoutineId } +
            legacyBlocks.filter { !it.isBlankLegacyPlaceholder() }.mapNotNull { it.dailyRoutineId }
        ).distinct()
    return if (distinctIds.size == 1 && distinctIds.first() == appendedRoutine.id && appendedRoutine.id > 0L) {
        appendedRoutine.id to appendedRoutine.title
    } else {
        null to ""
    }
}

private fun LoadedAvailableBlockState.toCurrentActiveAlternative(): DailyRoutineAlternative? =
    when (itemKind) {
        SessionItemKind.BLOCK -> {
            if (block.id <= 0L) null
            else DailyRoutineAlternative.BlockRef(
                blockId = block.id,
                blockTitle = block.title,
                resolvedBlock = block
            )
        }

        SessionItemKind.EXERCISE -> {
            val exSection = exerciseSections.firstOrNull()
            val exId = exSection?.exerciseId ?: block.exercises.firstOrNull()?.id ?: 0L
            val exName = exSection?.exerciseName?.ifBlank { block.title } ?: block.title
            if (exName.isBlank()) null
            else DailyRoutineAlternative.StandaloneExercise(
                exerciseId = exId,
                exerciseName = exName,
                note = block.instructions.trim(),
                defaultTrackedPrs = AvailableBlockCodec.normalizeTrackedPrSlots(trackedPrSlots.toList())
            )
        }
    }

internal fun deriveRoutineItemsFromSessionStates(
    states: List<LoadedAvailableBlockState>,
    includeStagedAlternatives: Boolean = true
): List<DailyRoutineItem>? {
    val items = mutableListOf<DailyRoutineItem>()
    for (state in states) {
        val src = state.sourceRoutineItem
        if (src != null && state.originDailyRoutineId != null) {
            val swapKey = state.activeSwapOptionKey
            val resolvedSlotItem = when {
                swapKey == null -> when (src) {
                    is DailyRoutineItem.BlockRef -> src
                    is DailyRoutineItem.StandaloneExercise -> src.copy(
                        note = state.block.instructions,
                        defaultTrackedPrs = AvailableBlockCodec.normalizeTrackedPrSlots(state.trackedPrSlots.toList())
                    )
                }

                includeStagedAlternatives && swapKey.startsWith("adhoc:") && state.saveAsAlternativeChecked -> {
                    val stagedAlt = state.toCurrentActiveAlternative()
                    if (stagedAlt != null) {
                        val merged = DailyRoutineCodec.deduplicateAlternatives(
                            primary = src,
                            alternatives = src.alternatives + stagedAlt
                        )
                        when (src) {
                            is DailyRoutineItem.BlockRef -> src.copy(alternatives = merged)
                            is DailyRoutineItem.StandaloneExercise -> src.copy(alternatives = merged)
                        }
                    } else {
                        src
                    }
                }

                else -> src
            }
            items += resolvedSlotItem
            continue
        }
        when (state.itemKind) {
            SessionItemKind.BLOCK -> {
                if (state.block.id <= 0L) return null
                val srcBlock = state.sourceRoutineItem as? DailyRoutineItem.BlockRef
                items += DailyRoutineItem.BlockRef(
                    blockId = state.block.id,
                    blockTitle = state.block.title,
                    resolvedBlock = state.block,
                    targetSetsCount = srcBlock?.targetSetsCount,
                    exerciseTargets = srcBlock?.exerciseTargets.orEmpty(),
                    exerciseTargetsByName = srcBlock?.exerciseTargetsByName.orEmpty(),
                    alternatives = srcBlock?.alternatives.orEmpty(),
                    timerSpec = srcBlock?.timerSpec
                )
            }

            SessionItemKind.EXERCISE -> {
                val exSection = state.exerciseSections.firstOrNull()
                val exId = exSection?.exerciseId ?: state.block.exercises.firstOrNull()?.id ?: 0L
                val exName = exSection?.exerciseName?.ifBlank { state.block.title } ?: state.block.title
                val srcExercise = state.sourceRoutineItem as? DailyRoutineItem.StandaloneExercise
                items += DailyRoutineItem.StandaloneExercise(
                    exerciseId = exId,
                    exerciseName = exName,
                    note = state.block.instructions,
                    defaultTrackedPrs = AvailableBlockCodec.normalizeTrackedPrSlots(state.trackedPrSlots.toList()),
                    resolvedExercise = srcExercise?.resolvedExercise,
                    targetSetsCount = srcExercise?.targetSetsCount,
                    targetSpec = srcExercise?.targetSpec,
                    setSetup = srcExercise?.setSetup,
                    alternatives = srcExercise?.alternatives.orEmpty(),
                    timerSpec = srcExercise?.timerSpec
                )
            }
        }
    }
    return items
}

internal fun collectStagedRoutineAlternativesByRoutine(
    dailyRoutines: List<DailyRoutine>,
    states: List<LoadedAvailableBlockState>
): Map<Long, List<StagedRoutineAlternativeAddition>> {
    val result = linkedMapOf<Long, MutableList<StagedRoutineAlternativeAddition>>()
    val routinesById = dailyRoutines.associateBy { it.id }
    for (state in states) {
        val drId = state.originDailyRoutineId ?: continue
        if (state.activeSwapOptionKey?.startsWith("adhoc:") != true || !state.saveAsAlternativeChecked) continue
        val src = state.sourceRoutineItem ?: continue
        val routine = routinesById[drId] ?: continue
        val alt = state.toCurrentActiveAlternative() ?: continue
        val expectedPrimaryKey = DailyRoutineCodec.primaryIdentityKey(src)
        val matchingSlotIndices = routine.items.mapIndexedNotNull { index, item ->
            index.takeIf { DailyRoutineCodec.primaryIdentityKey(item) == expectedPrimaryKey }
        }
        val targetSlotIndex = matchingSlotIndices.getOrNull(state.originSlotOccurrenceIndex)
            ?: matchingSlotIndices.firstOrNull()
            ?: continue
        result.getOrPut(drId) { mutableListOf() }.add(
            StagedRoutineAlternativeAddition(
                slotIndex = targetSlotIndex,
                expectedPrimaryKey = expectedPrimaryKey,
                alternative = alt
            )
        )
    }
    return result
}

internal fun hasStructuralDiffFromRoutine(
    initialSignature: String,
    states: List<LoadedAvailableBlockState>
): Boolean {
    if (initialSignature.isBlank()) return false
    val currentItems = deriveRoutineItemsFromSessionStates(
        states = states,
        includeStagedAlternatives = false
    ) ?: return true
    return DailyRoutineCodec.routineItemsSignature(currentItems) != initialSignature
}

internal data class ResolvedSessionSaveAttribution(
    val sessionDailyRoutineId: Long?,
    val sessionTitle: String,
    val blocks: List<BlockDraft>
)

internal fun resolveSessionSaveAttribution(
    loadedRoutineId: Long?,
    loadedRoutineTitle: String,
    rawTitle: String,
    blockDrafts: List<BlockDraft>,
    syncTemplateId: Long?,
    isEditMode: Boolean = false,
    preserveLegacySessionOnlyRoutineLink: Boolean = false
): ResolvedSessionSaveAttribution {
    val trimmedTitle = rawTitle.trim()
    if (syncTemplateId != null && syncTemplateId > 0L) {
        val promotedBlocks = blockDrafts.map { bd ->
            if (bd.dailyRoutineId == null && !bd.isolateFromRoutineTemplateSync) {
                bd.copy(dailyRoutineId = syncTemplateId)
            } else {
                bd
            }
        }
        // When every remaining block is an isolated one-off ad-hoc swap, no block carries an explicit
        // routine id; keeping the session-level link would let `blockBelongsToDailyRoutine` fall back
        // to it (or to a matching title) and leak the isolated blocks into routine progress/pre-fill.
        // Fall through to the dropped-link guard below instead.
        val anyPromotedBlockLinked = promotedBlocks.any { it.dailyRoutineId != null }
        if (promotedBlocks.isEmpty() || anyPromotedBlockLinked) {
            return ResolvedSessionSaveAttribution(
                sessionDailyRoutineId = loadedRoutineId ?: syncTemplateId,
                sessionTitle = trimmedTitle,
                blocks = promotedBlocks
            )
        }
    }
    if (loadedRoutineId != null) {
        val anyBlockMatchesLoadedRoutine = blockDrafts.any { it.dailyRoutineId == loadedRoutineId }
        if (!anyBlockMatchesLoadedRoutine && !preserveLegacySessionOnlyRoutineLink) {
            val fallbackTitle = if (
                !isEditMode &&
                loadedRoutineTitle.isNotBlank() &&
                trimmedTitle.equals(loadedRoutineTitle.trim(), ignoreCase = true)
            ) {
                blockDrafts.firstOrNull()?.let { it.subBlock.trim().ifBlank { it.name.trim() } }.orEmpty()
            } else {
                trimmedTitle
            }
            return ResolvedSessionSaveAttribution(
                sessionDailyRoutineId = null,
                sessionTitle = fallbackTitle,
                blocks = blockDrafts
            )
        }
    }
    return ResolvedSessionSaveAttribution(
        sessionDailyRoutineId = loadedRoutineId,
        sessionTitle = trimmedTitle,
        blocks = blockDrafts
    )
}

// --- Plain seeds used to (re)initialise the editor form ----------------------

data class SetSeed(
    val reps: String = "",
    val value: String = "",
    val group: String = "",
    val warm: Boolean = false,
    val failed: Boolean = false,
    val notes: String = "",
    val bodyWeightKgSnapshot: Double? = null,
    val bandMode: com.fractanomics.crosstraining.data.model.BandModifierMode? = null,
    val bandLabel: String? = null
)

data class BlockSeed(
    val name: String = "",
    val kind: BlockKind = BlockKind.STRENGTH,
    val format: String = "",
    val scheme: String = "",
    val exerciseId: Long? = null,
    val routineId: Long? = null,
    val sequenceExerciseIds: List<Long> = emptyList(),
    val description: String = "",
    val resultText: String = "",
    val resultValue: String = "",
    val sets: List<SetSeed> = listOf(SetSeed()),
    val section: String = "",
    val exerciseIdsCsv: String = "",
    val subBlock: String = "",
    val isCompleted: Boolean? = null,
    val dailyRoutineId: Long? = null
)

data class SessionSeed(
    val cycleId: Long? = null,
    val date: LocalDate = LocalDate.now(),
    val title: String = "",
    val notes: String = "",
    val blocks: List<BlockSeed> = listOf(BlockSeed()),
    val timing: SessionTimingData = SessionTimingData(),
    /** Original breakdown JSON, retained when it cannot be decoded so Edit never silently drops it. */
    val timingRawJson: String? = null,
    val dailyRoutineId: Long? = null
)

fun emptySessionSeed(): SessionSeed = SessionSeed()

fun sessionSeed(
    s: SessionWithBlocks,
    dateOverride: LocalDate? = null,
    bodyWeightKgOverrideForCopy: Double? = null
): SessionSeed =
    SessionSeed(
        cycleId = s.session.cycleId,
        date = dateOverride ?: s.session.date,
        title = s.session.title,
        notes = s.session.notes,
        // Edit keeps the saved timing; Copy (dateOverride set) always starts untimed.
        timing = if (dateOverride == null) SessionTimingData.fromSession(s.session) else SessionTimingData(),
        timingRawJson = if (dateOverride == null) s.session.timingBreakdownJson else null,
        dailyRoutineId = s.session.dailyRoutineId,
        blocks = s.blocks.sortedBy { it.block.position }.map { bws ->
            BlockSeed(
                name = bws.block.name,
                kind = bws.block.kind,
                format = bws.block.format,
                scheme = bws.block.scheme,
                exerciseId = bws.block.mainExerciseId,
                routineId = bws.block.routineId,
                description = bws.block.description,
                resultText = bws.block.resultText,
                resultValue = bws.block.resultValue?.trimmed() ?: "",
                sets = bws.sets.sortedBy { it.position }.map { st ->
                    val resolvedBw = if (dateOverride != null && st.bodyWeightKgSnapshot != null) {
                        // A non-positive override (e.g. resolved from a not-yet-loaded weigh-in list)
                        // must not clobber the source set's real snapshot with `0 kg`.
                        bodyWeightKgOverrideForCopy?.takeIf { it > 0.0 } ?: st.bodyWeightKgSnapshot
                    } else {
                        st.bodyWeightKgSnapshot
                    }
                    SetSeed(
                        reps = st.reps.toString(),
                        value = (st.weight ?: st.metricValue)?.trimmed() ?: "",
                        group = st.groupIndex?.toString() ?: "",
                        warm = st.isWarmup,
                        failed = st.isFailed,
                        notes = st.notes,
                        bodyWeightKgSnapshot = resolvedBw,
                        bandMode = st.bandMode,
                        bandLabel = st.bandLabel
                    )
                }.ifEmpty { listOf(SetSeed()) },
                section = bws.block.section,
                exerciseIdsCsv = bws.block.exerciseIdsCsv,
                subBlock = bws.block.subBlock,
                isCompleted = bws.block.isCompleted,
                dailyRoutineId = bws.block.dailyRoutineId
            )
        }.ifEmpty { listOf(BlockSeed()) }
    )

/**
 * Seeds the residual legacy (non-simplified) blocks of a hydrated session.
 *
 * Mirrors [AvailableBlockCodec.hydrateSessionBlocksForEditor]'s `sourceDailyRoutineId` fallback:
 * when **no** block in the full [source] session carries an explicit `dailyRoutineId` (legacy
 * session-level attribution), residual blocks inherit `session.dailyRoutineId` so that saving an
 * Edit / Copy does not silently demote them to ad-hoc once sibling simplified cards persist an
 * explicit routine id. In genuinely mixed sessions (any explicit block id), residual `null`s stay
 * `null` (ad-hoc). The explicit-id check must run over the full session, not the residual subset.
 */
internal fun residualLegacyBlockSeeds(
    source: SessionWithBlocks,
    residualBlocks: List<BlockWithSets>
): List<BlockSeed> {
    if (residualBlocks.isEmpty()) return emptyList()
    val sessionHasAnyExplicitBlockRoutine = source.blocks.any { it.block.dailyRoutineId != null }
    val inheritedRoutineId = if (sessionHasAnyExplicitBlockRoutine) null else source.session.dailyRoutineId
    return sessionSeed(source.copy(blocks = residualBlocks)).blocks.map { seed ->
        if (seed.dailyRoutineId == null && inheritedRoutineId != null) {
            seed.copy(dailyRoutineId = inheritedRoutineId)
        } else {
            seed
        }
    }
}

// --- Mutable form state holders ----------------------------------------------

internal class SetState(
    reps: String = "", value: String = "", group: String = "",
    warm: Boolean = false, failed: Boolean = false,
    notes: String = "",
    bodyWeightKgSnapshot: Double? = null,
    bandMode: com.fractanomics.crosstraining.data.model.BandModifierMode? = null,
    bandLabel: String? = null
) {
    var reps by mutableStateOf(reps)
    var value by mutableStateOf(value)
    var group by mutableStateOf(group)
    var isWarmup by mutableStateOf(warm)
    var isFailed by mutableStateOf(failed)
    var notes by mutableStateOf(notes)
    var bodyWeightKgSnapshot by mutableStateOf(bodyWeightKgSnapshot)
    var bandMode by mutableStateOf(bandMode)
    var bandLabel by mutableStateOf(bandLabel)
}

internal class BlockState(
    name: String = "", kind: BlockKind = BlockKind.STRENGTH, format: String = "", scheme: String = "",
    exercise: Exercise? = null, newExerciseName: String = "", routine: Routine? = null,
    sequenceExercises: List<Exercise> = emptyList(),
    description: String = "", resultText: String = "", resultValue: String = "",
    sets: List<SetState> = listOf(SetState()),
    section: String = "", exerciseIdsCsv: String = "", subBlock: String = "",
    isCompleted: Boolean = true,
    dailyRoutineId: Long? = null,
    bodyWeightKgSnapshot: Double? = null,
    isBodyWeightOverridden: Boolean = false
) {
    var name by mutableStateOf(name)
    var kind by mutableStateOf(kind)
    var format by mutableStateOf(format)
    var scheme by mutableStateOf(scheme)
    var exercise by mutableStateOf(exercise)
    var newExerciseName by mutableStateOf(newExerciseName)
    var routine by mutableStateOf(routine)
    val sequenceExercises: SnapshotStateList<Exercise> = sequenceExercises.toMutableStateList()
    var description by mutableStateOf(description)
    var resultText by mutableStateOf(resultText)
    var resultValue by mutableStateOf(resultValue)
    var recordRm by mutableStateOf(false)
    var rmReps by mutableStateOf("1")
    var rmWeight by mutableStateOf("")
    var isExpanded by mutableStateOf(false)
    val sets: SnapshotStateList<SetState> = sets.toMutableStateList()
    var section by mutableStateOf(section)
    var exerciseIdsCsv by mutableStateOf(exerciseIdsCsv)
    var subBlock by mutableStateOf(subBlock)
    var isCompleted by mutableStateOf(isCompleted)
    var dailyRoutineId by mutableStateOf(dailyRoutineId)
    var bodyWeightKgSnapshot by mutableStateOf(bodyWeightKgSnapshot)
    var isBodyWeightOverridden by mutableStateOf(isBodyWeightOverridden)
}

internal fun buildBlockState(
    seed: BlockSeed,
    exercises: List<Exercise>,
    routines: List<Routine>,
    defaultCompleted: Boolean = true
) =
    BlockState(
        name = seed.name,
        kind = seed.kind,
        format = seed.format,
        scheme = seed.scheme,
        exercise = exercises.firstOrNull { it.id == seed.exerciseId },
        routine = routines.firstOrNull { it.id == seed.routineId },
        sequenceExercises = seed.sequenceExerciseIds.mapNotNull { id -> exercises.firstOrNull { it.id == id } },
        description = seed.description,
        resultText = seed.resultText,
        resultValue = seed.resultValue,
        sets = seed.sets.map {
            SetState(
                reps = it.reps,
                value = it.value,
                group = it.group,
                warm = it.warm,
                failed = it.failed,
                notes = it.notes,
                bodyWeightKgSnapshot = it.bodyWeightKgSnapshot,
                bandMode = it.bandMode,
                bandLabel = it.bandLabel
            )
        },
        section = seed.section,
        exerciseIdsCsv = seed.exerciseIdsCsv,
        subBlock = seed.subBlock,
        isCompleted = seed.isCompleted ?: defaultCompleted,
        dailyRoutineId = seed.dailyRoutineId,
        bodyWeightKgSnapshot = seed.sets.firstOrNull { it.bodyWeightKgSnapshot != null }?.bodyWeightKgSnapshot
    )

internal fun BlockState.toDraftOrNull(): BlockDraft? {
    val metric = exercise?.metricType ?: MetricType.WEIGHT
    val usesBw = exercise?.usesBodyWeight == true
    val treatsValueAsWeight = metric == MetricType.WEIGHT || (usesBw && metric == MetricType.REPS)
    val setDrafts = sets.mapNotNull { ss ->
        val reps = ss.reps.toIntOrNull() ?: return@mapNotNull null
        val v = ss.value.replace(',', '.').toDoubleOrNull()?.let { parsed ->
            if (usesBw && parsed < 0.0) 0.0 else parsed
        }
        val cleanBandMode = ss.bandMode?.takeIf { it != com.fractanomics.crosstraining.data.model.BandModifierMode.NONE }
        val cleanBandLabel = if (cleanBandMode != null) {
            com.fractanomics.crosstraining.data.analytics.BodyweightLoadAnalytics.sanitizeBandLabel(ss.bandLabel)
        } else {
            null
        }
        SetDraft(
            reps = reps,
            weight = if (treatsValueAsWeight) v?.takeIf { it > 0.0 } else null,
            metricValue = if (!treatsValueAsWeight) v else null,
            groupIndex = ss.group.toIntOrNull(),
            isWarmup = ss.isWarmup,
            isFailed = ss.isFailed,
            notes = ss.notes,
            bodyWeightKgSnapshot = ss.bodyWeightKgSnapshot ?: if (usesBw) bodyWeightKgSnapshot else null,
            bandMode = cleanBandMode,
            bandLabel = cleanBandLabel
        )
    }
    val hasContent = name.isNotBlank() || exercise != null || newExerciseName.isNotBlank() ||
        setDrafts.isNotEmpty() || description.isNotBlank() || resultText.isNotBlank()
    if (!hasContent) return null
    return BlockDraft(
        name = name.trim(),
        kind = kind,
        format = format.trim(),
        scheme = scheme.trim(),
        existingExerciseId = exercise?.id,
        newExerciseName = newExerciseName.ifBlank { null },
        routineId = routine?.id,
        description = description.trim(),
        resultText = resultText.trim(),
        resultValue = resultValue.replace(',', '.').toDoubleOrNull(),
        sets = setDrafts,
        newRepMaxReps = if (recordRm) rmReps.toIntOrNull() else null,
        newRepMaxWeight = if (recordRm) rmWeight.replace(',', '.').toDoubleOrNull() else null,
        section = section.trim(),
        exerciseIdsCsv = exerciseIdsCsv.trim(),
        subBlock = subBlock.trim(),
        isCompleted = isCompleted,
        dailyRoutineId = dailyRoutineId
    )
}

internal fun BlockState.isBlankLegacyPlaceholder(): Boolean =
    name.isBlank() &&
        exercise == null &&
        newExerciseName.isBlank() &&
        description.isBlank() &&
        resultText.isBlank() &&
        sets.all { it.reps.isBlank() && it.value.isBlank() }

internal sealed class EditorBlockItem {
    data class Standalone(val index: Int, val block: BlockState) : EditorBlockItem()
    data class SubBlockGroup(
        val subBlockName: String,
        val format: String,
        val items: List<Pair<Int, BlockState>>
    ) : EditorBlockItem() {
        val totalRounds: Int
            get() = items.maxOfOrNull { (_, blk) ->
                val maxGroup = blk.sets.mapNotNull { it.group.toIntOrNull() }.maxOrNull() ?: 0
                maxOf(blk.sets.size, maxGroup)
            } ?: 0
    }
}

private fun buildSessionSetStatesForTarget(
    spec: RoutineExerciseTargetSpec,
    setsCount: Int,
    preserveGroupAlways: Boolean,
    exercise: Exercise?
): List<SetState> {
    val perRoundValues = spec.effectiveValues(setsCount.coerceAtLeast(1))
    val hasSkippedRound = perRoundValues.any { it <= 0 }
    val includeGroup = preserveGroupAlways || hasSkippedRound
    // `BlockState.toDraftOrNull()` persists `SetState.value` as `weight` for WEIGHT (or unresolved)
    // exercises, so a Calories / Time / Meters target must never be written into `value` there
    // (e.g. "250 m" on a weight-tracked Row would otherwise be logged as a 250 kg set).
    val valueHoldsMetric = (exercise?.metricType ?: MetricType.WEIGHT) != MetricType.WEIGHT

    val activeSets = perRoundValues.mapIndexedNotNull { roundIdx, target ->
        if (target <= 0) return@mapIndexedNotNull null
        val groupLabel = if (includeGroup) (roundIdx + 1).toString() else ""
        when {
            spec.metric == ExerciseTargetMetric.REPS || !valueHoldsMetric -> SetState(
                reps = target.toString(),
                value = "",
                group = groupLabel
            )
            else -> SetState(
                reps = "1",
                value = target.toString(),
                group = groupLabel
            )
        }
    }

    return activeSets.ifEmpty { listOf(SetState()) }
}

/**
 * Expands a [RoutineWithBlocks] into ordered [BlockState] items for the Session Editor (`Load Routine...`).
 *
 * - Multi-exercise routine blocks expand into a shared [EditorBlockItem.SubBlockGroup] container
 *   (one [BlockState] per exercise slot in sequence order, preserving intentional repeated exercises).
 * - `0 (Skip)` sets are omitted while preserving 1-based round indices in [SetState.group].
 * - Mixed metrics (`REPS`, `CALORIES`, `TIME_SECONDS`, `METERS`) pre-populate [SetState.reps] and [SetState.value].
 */
internal fun expandRoutineIntoSessionBlocks(
    rwb: RoutineWithBlocks,
    exercises: List<Exercise>,
    defaultCompleted: Boolean = true
): List<BlockState> {
    val exercisesById = exercises.associateBy { it.id }
    val expanded = mutableListOf<BlockState>()
    val usedAutoSubBlockNames = mutableSetOf<String>()

    rwb.blocks.sortedBy { it.position }.forEachIndexed { blockIdx, blk ->
        val cleanNotes = RoutineTargetCodec.extractCleanNotes(blk.notes)
        val isStructured = RoutineTargetCodec.hasStructuredHeader(blk.notes)
        val decoded = RoutineTargetCodec.decodeBlockExercises(blk, exercisesById)

        when {
            decoded.size >= 2 -> {
                val baseSubName = blk.subBlock.trim().ifBlank {
                    blk.name.trim().ifBlank { "Block ${blockIdx + 1}" }
                }
                val resolvedSubName = if (blk.subBlock.isNotBlank()) {
                    baseSubName
                } else if (usedAutoSubBlockNames.add(baseSubName.lowercase())) {
                    baseSubName
                } else {
                    "$baseSubName (${blockIdx + 1})".also { usedAutoSubBlockNames.add(it.lowercase()) }
                }

                decoded.forEachIndexed { seqIdx, (exId, spec) ->
                    val exObj = exercisesById[exId]
                    val movementTitle = exObj?.name ?: "${blk.name.ifBlank { blk.kind.label }} #${seqIdx + 1}"
                    expanded.add(
                        BlockState(
                            name = movementTitle,
                            kind = blk.kind,
                            format = blk.format,
                            scheme = RoutineTargetCodec.formatExerciseTargetBadge(spec, blk.setsCount),
                            exercise = exObj,
                            routine = rwb.routine,
                            sequenceExercises = listOfNotNull(exObj),
                            description = cleanNotes,
                            sets = buildSessionSetStatesForTarget(
                                spec = spec,
                                setsCount = if (isStructured) blk.setsCount else spec.perSetValues.size,
                                preserveGroupAlways = true,
                                exercise = exObj
                            ),
                            section = blk.section,
                            exerciseIdsCsv = exId.toString(),
                            subBlock = resolvedSubName,
                            isCompleted = defaultCompleted
                        )
                    )
                }
            }

            decoded.size == 1 -> {
                val (exId, decodedSpec) = decoded.first()
                val exObj = exercisesById[exId]
                // Legacy (non-`[rb_v2=...]`) blocks keep the exact pre-redesign `RepScheme.parse` set
                // expansion ("5,5,3", "5x3" with setsCount = 1, 12-set waves stored with setsCount = 4).
                val legacyReps = if (isStructured) null else RepScheme.parse(blk.targetRepsScheme, blk.setsCount)
                val spec = if (legacyReps == null) {
                    decodedSpec
                } else {
                    decodedSpec.copy(mode = TargetMode.PER_SET, perSetValues = legacyReps)
                }
                val effectiveSets = legacyReps?.size ?: blk.setsCount
                val schemeLabel = if (isStructured) {
                    RoutineTargetCodec.formatExerciseTargetBadge(spec, blk.setsCount)
                } else {
                    blk.targetRepsScheme
                }
                expanded.add(
                    BlockState(
                        name = blk.name.ifBlank { exObj?.name ?: blk.kind.label },
                        kind = blk.kind,
                        format = blk.format,
                        scheme = schemeLabel,
                        exercise = exObj,
                        routine = rwb.routine,
                        sequenceExercises = listOfNotNull(exObj),
                        description = cleanNotes,
                        sets = buildSessionSetStatesForTarget(
                            spec = spec,
                            setsCount = effectiveSets,
                            preserveGroupAlways = blk.subBlock.isNotBlank(),
                            exercise = exObj
                        ),
                        section = blk.section,
                        exerciseIdsCsv = blk.exerciseIdsCsv,
                        subBlock = blk.subBlock,
                        isCompleted = defaultCompleted
                    )
                )
            }

            else -> {
                val targetEx = exercises.firstOrNull { it.id == rwb.routine.mainExerciseId }
                val parsedRepsList = RepScheme.parse(blk.targetRepsScheme, blk.setsCount)
                expanded.add(
                    BlockState(
                        name = blk.name.ifBlank { blk.kind.label },
                        kind = blk.kind,
                        format = blk.format,
                        scheme = blk.targetRepsScheme,
                        exercise = targetEx,
                        routine = rwb.routine,
                        sequenceExercises = listOfNotNull(targetEx),
                        description = cleanNotes,
                        sets = parsedRepsList.map { reps ->
                            SetState(reps = reps.toString(), value = "")
                        },
                        section = blk.section,
                        exerciseIdsCsv = blk.exerciseIdsCsv,
                        subBlock = blk.subBlock,
                        isCompleted = defaultCompleted
                    )
                )
            }
        }
    }

    return expanded
}

internal fun legacyEditorItemBlockKey(item: EditorBlockItem): String = when (item) {
    is EditorBlockItem.Standalone -> "legacy_${item.index}"
    is EditorBlockItem.SubBlockGroup ->
        "legacy_sub_${item.items.firstOrNull()?.first ?: 0}_${item.subBlockName.trim()}"
}

/**
 * Resolves the live per-round EMOM timer schedule for a session block from [dailyRoutines], falling
 * back to the block's hydrated [LoadedAvailableBlockState.sourceRoutineItem] (and live exercise
 * `setSetup` when present).
 *
 * Precedence:
 * 1. Valid Wave Timer (`timerSpec`) — for swapped `alt:` blocks, prefers the alternative's wave
 *    if set, otherwise inherits the primary item's wave; for `adhoc:` swaps, inherits primary wave.
 * 2. Advanced `ExerciseSetSetup` with at least one explicit `restSec` (Auto → 180s).
 * 3. `null` (flat E3MOM 180s fallback).
 */
internal fun resolveLiveTimerScheduleForBlock(
    availState: LoadedAvailableBlockState,
    dailyRoutines: List<DailyRoutine>,
    claimedByRoutine: MutableMap<Long, MutableSet<Int>> = mutableMapOf()
): ResolvedPerRoundSchedule? {
    val drId = availState.originDailyRoutineId ?: availState.sourceDailyRoutineId
    val fallbackPrimary = availState.sourceRoutineItem
    val liveRoutine = drId?.let { id -> dailyRoutines.firstOrNull { it.id == id } }
    val resolvedItem: DailyRoutineItem? = if (liveRoutine != null) {
        val claimed = claimedByRoutine.getOrPut(liveRoutine.id) { mutableSetOf() }
        val targetPrimaryKey = fallbackPrimary?.let { DailyRoutineCodec.primaryIdentityKey(it) }
            ?: when (availState.itemKind) {
                SessionItemKind.EXERCISE -> {
                    val ex = availState.exerciseSections.firstOrNull()
                    val exId = ex?.exerciseId ?: 0L
                    val exName = ex?.exerciseName.orEmpty().ifBlank { availState.block.title }
                    DailyRoutineCodec.slotOptionIdentityKey(DailyRoutineItemType.EXERCISE, exId, exName)
                }
                SessionItemKind.BLOCK ->
                    DailyRoutineCodec.slotOptionIdentityKey(
                        DailyRoutineItemType.BLOCK,
                        availState.block.id,
                        availState.block.title
                    )
            }
        val matchingIndices = liveRoutine.items.indices.filter { idx ->
            DailyRoutineCodec.primaryIdentityKey(liveRoutine.items[idx]) == targetPrimaryKey
        }
        val preferredIdx = matchingIndices.getOrNull(availState.originSlotOccurrenceIndex)
            ?.takeIf { it !in claimed }
        val slotIdx = preferredIdx
            ?: matchingIndices.firstOrNull { it !in claimed }
            ?: matchingIndices.firstOrNull()
        if (slotIdx != null) {
            claimed.add(slotIdx)
            liveRoutine.items[slotIdx]
        } else {
            fallbackPrimary
        }
    } else {
        fallbackPrimary
    }

    val hydratedSetSetup = if (availState.itemKind == SessionItemKind.EXERCISE) {
        availState.exerciseSections.firstOrNull()?.setSetup
    } else {
        null
    }

    if (resolvedItem == null) {
        return WorkoutTimerQueueBuilder.resolveSetSetupSchedule(hydratedSetSetup)
    }

    val swapKey = availState.activeSwapOptionKey
    val timerSpec: DailyRoutineTimerSpec?
    val effectiveSetSetup: com.fractanomics.crosstraining.data.model.ExerciseSetSetup?
    if (swapKey != null) {
        val matchedAlt = if (swapKey.startsWith("alt:")) {
            val bareKey = swapKey.removePrefix("alt:")
            resolvedItem.alternatives.firstOrNull { alt ->
                DailyRoutineCodec.alternativeIdentityKey(alt) == bareKey
            }
        } else {
            null
        }
        timerSpec = matchedAlt?.timerSpec ?: resolvedItem.timerSpec
        effectiveSetSetup = when {
            swapKey.startsWith("alt:") -> when (matchedAlt) {
                // Complex alternatives never inherit an exercise Set Setup.
                is DailyRoutineAlternative.BlockRef -> null
                is DailyRoutineAlternative.StandaloneExercise -> matchedAlt.setSetup ?: hydratedSetSetup
                // Alternative no longer present in the live routine (e.g. deleted mid-session):
                // keep the hydrated setup the card is still rendering (null for complexes).
                null -> hydratedSetSetup
            }
            else -> hydratedSetSetup
        }
    } else {
        timerSpec = resolvedItem.timerSpec
        effectiveSetSetup = (resolvedItem as? DailyRoutineItem.StandaloneExercise)?.setSetup
            ?: hydratedSetSetup
    }

    return WorkoutTimerQueueBuilder.resolveEffectiveSchedule(
        timerSpec = timerSpec,
        setSetup = effectiveSetSetup
    )
}

internal fun buildSessionTimerBlockEntries(
    loadedAvailableBlocks: List<LoadedAvailableBlockState>,
    legacyBlocks: List<BlockState>,
    dailyRoutines: List<DailyRoutine> = emptyList()
): List<SessionTimerBlockEntry> {
    val entries = mutableListOf<SessionTimerBlockEntry>()
    val claimedByRoutine = mutableMapOf<Long, MutableSet<Int>>()

    loadedAvailableBlocks.forEach { availState ->
        val title = if (availState.itemKind == SessionItemKind.EXERCISE) {
            availState.exerciseSections.firstOrNull()?.exerciseName.orEmpty()
                .ifBlank { availState.block.title }
                .ifBlank { "Exercise ${entries.size + 1}" }
        } else {
            availState.block.title.ifBlank { "Complex ${entries.size + 1}" }
        }
        val schedule = resolveLiveTimerScheduleForBlock(
            availState = availState,
            dailyRoutines = dailyRoutines,
            claimedByRoutine = claimedByRoutine
        )
        entries += SessionTimerBlockEntry(
            blockKey = availState.uiKey,
            positionIndex = entries.size,
            title = title.trim(),
            defaultSetCount = availState.complexSetCount.coerceAtLeast(1),
            waveIntervalSeconds = schedule?.intervalSeconds,
            perRoundLabels = schedule?.labels,
            schedulePatternLabel = schedule?.patternLabel,
            perRoundScheduleSource = schedule?.source
        )
    }

    val showLegacyBlocks = legacyBlocks.any { !it.isBlankLegacyPlaceholder() }
    if (showLegacyBlocks) {
        groupEditorBlocks(legacyBlocks).forEach { item ->
            when (item) {
                is EditorBlockItem.Standalone -> {
                    if (!item.block.isBlankLegacyPlaceholder()) {
                        val title = item.block.exercise?.name.orEmpty()
                            .ifBlank { item.block.name }
                            .ifBlank { "Movement ${entries.size + 1}" }
                        entries += SessionTimerBlockEntry(
                            blockKey = legacyEditorItemBlockKey(item),
                            positionIndex = entries.size,
                            title = title.trim(),
                            defaultSetCount = item.block.sets.size.coerceAtLeast(1)
                        )
                    }
                }
                is EditorBlockItem.SubBlockGroup -> {
                    val title = item.subBlockName.ifBlank { "Sub-Block ${entries.size + 1}" }
                    entries += SessionTimerBlockEntry(
                        blockKey = legacyEditorItemBlockKey(item),
                        positionIndex = entries.size,
                        title = title.trim(),
                        defaultSetCount = item.totalRounds.coerceAtLeast(1)
                    )
                }
            }
        }
    }

    return entries
}

internal fun groupEditorBlocks(blocks: List<BlockState>): List<EditorBlockItem> {
    val result = mutableListOf<EditorBlockItem>()
    var i = 0
    while (i < blocks.size) {
        val currentBlock = blocks[i]
        val trimmedSub = currentBlock.subBlock.trim()
        val trimmedSection = currentBlock.section.trim()

        if (trimmedSub.isBlank()) {
            result.add(EditorBlockItem.Standalone(i, currentBlock))
            i++
        } else {
            val groupItems = mutableListOf<Pair<Int, BlockState>>()
            groupItems.add(i to currentBlock)
            var j = i + 1
            while (j < blocks.size) {
                val nextBlock = blocks[j]
                if (nextBlock.subBlock.trim().equals(trimmedSub, ignoreCase = true) &&
                    nextBlock.section.trim().equals(trimmedSection, ignoreCase = true)
                ) {
                    groupItems.add(j to nextBlock)
                    j++
                } else {
                    break
                }
            }
            val groupFormat = groupItems.firstOrNull { it.second.format.isNotBlank() }?.second?.format ?: ""
            result.add(
                EditorBlockItem.SubBlockGroup(
                    subBlockName = trimmedSub,
                    format = groupFormat,
                    items = groupItems
                )
            )
            i = j
        }
    }
    return result
}

// --- Shared editor body ------------------------------------------------------

internal fun managedRepMaxIdsOf(hydration: SessionBlockHydrationResult?): Set<Long> =
    hydration?.simplifiedBlocks
        ?.flatMap { it.persistedRepMaxes }
        ?.map { it.id }
        ?.filter { it > 0L }
        ?.toSet()
        .orEmpty()

private fun blocksSignature(blocks: List<BlockState>): String =
    blocks.joinToString("|") { blk ->
        "${blk.name}#${blk.kind}#${blk.format}#${blk.scheme}#${blk.description}#${blk.resultText}#" +
            "${blk.exercise?.id}#${blk.newExerciseName}#${blk.routine?.id}#${blk.dailyRoutineId}#${blk.recordRm}#${blk.rmReps}#${blk.rmWeight}#${blk.bodyWeightKgSnapshot}#" +
            blk.sets.joinToString(",") {
                "${it.reps}:${it.value}:${it.isWarmup}:${it.isFailed}:${it.group}:${it.bodyWeightKgSnapshot}:${it.bandMode?.name}:${it.bandLabel}:${it.notes}"
            }
    }

internal fun BlockState.toActiveLegacyBlockSnapshot(): ActiveLegacyBlockSnapshot =
    ActiveLegacyBlockSnapshot(
        name = name,
        kind = kind.name,
        format = format,
        scheme = scheme,
        exerciseId = exercise?.id,
        newExerciseName = newExerciseName,
        routineId = routine?.id,
        sequenceExerciseIds = sequenceExercises.map { it.id },
        description = description,
        resultText = resultText,
        resultValue = resultValue,
        recordRm = recordRm,
        rmReps = rmReps,
        rmWeight = rmWeight,
        isExpanded = isExpanded,
        section = section,
        exerciseIdsCsv = exerciseIdsCsv,
        subBlock = subBlock,
        isCompleted = isCompleted,
        dailyRoutineId = dailyRoutineId,
        sets = sets.map {
            ActiveLegacySetSnapshot(
                reps = it.reps,
                value = it.value,
                group = it.group,
                isWarmup = it.isWarmup,
                isFailed = it.isFailed,
                notes = it.notes,
                bodyWeightKgSnapshot = it.bodyWeightKgSnapshot,
                bandMode = it.bandMode?.name,
                bandLabel = it.bandLabel
            )
        }
    )

internal fun restoreLegacyBlockState(
    snap: ActiveLegacyBlockSnapshot,
    exercises: List<Exercise>,
    routines: List<Routine>
): BlockState =
    BlockState(
        name = snap.name,
        kind = runCatching { BlockKind.valueOf(snap.kind) }.getOrDefault(BlockKind.STRENGTH),
        format = snap.format,
        scheme = snap.scheme,
        exercise = snap.exerciseId?.let { id -> exercises.firstOrNull { it.id == id } },
        newExerciseName = snap.newExerciseName,
        routine = snap.routineId?.let { id -> routines.firstOrNull { it.id == id } },
        sequenceExercises = snap.sequenceExerciseIds.mapNotNull { id -> exercises.firstOrNull { it.id == id } },
        description = snap.description,
        resultText = snap.resultText,
        resultValue = snap.resultValue,
        sets = snap.sets.map {
            SetState(
                reps = it.reps,
                value = it.value,
                group = it.group,
                warm = it.isWarmup,
                failed = it.isFailed,
                notes = it.notes,
                bodyWeightKgSnapshot = it.bodyWeightKgSnapshot,
                bandMode = com.fractanomics.crosstraining.data.model.BandModifierMode.fromToken(it.bandMode),
                bandLabel = it.bandLabel
            )
        }.ifEmpty { listOf(SetState()) },
        section = snap.section,
        exerciseIdsCsv = snap.exerciseIdsCsv,
        subBlock = snap.subBlock,
        isCompleted = snap.isCompleted,
        dailyRoutineId = snap.dailyRoutineId,
        bodyWeightKgSnapshot = snap.sets.firstOrNull { it.bodyWeightKgSnapshot != null }?.bodyWeightKgSnapshot
    ).apply {
        recordRm = snap.recordRm
        rmReps = snap.rmReps
        rmWeight = snap.rmWeight
        isExpanded = snap.isExpanded
    }

/** True while a restored legacy block still lacks library objects its snapshot referenced. */
internal fun ActiveLegacyBlockSnapshot.hasUnresolvedLibraryRefs(state: BlockState): Boolean =
    (exerciseId != null && state.exercise == null) ||
        (routineId != null && state.routine == null) ||
        state.sequenceExercises.size < sequenceExerciseIds.size

/** Keeps [original]'s library ids for references the live [BlockState] could not resolve yet. */
internal fun ActiveLegacyBlockSnapshot.withPreservedLibraryRefs(
    original: ActiveLegacyBlockSnapshot
): ActiveLegacyBlockSnapshot =
    copy(
        exerciseId = exerciseId ?: original.exerciseId,
        routineId = routineId ?: original.routineId,
        sequenceExerciseIds = if (sequenceExerciseIds.size < original.sequenceExerciseIds.size) {
            original.sequenceExerciseIds
        } else {
            sequenceExerciseIds
        }
    )

/** Fills still-missing library references from [snap] without overriding athlete edits. */
internal fun BlockState.resolveLibraryRefs(
    snap: ActiveLegacyBlockSnapshot,
    exercises: List<Exercise>,
    routines: List<Routine>
) {
    if (exercise == null && snap.exerciseId != null) {
        exercises.firstOrNull { it.id == snap.exerciseId }?.let { exercise = it }
    }
    if (routine == null && snap.routineId != null) {
        routines.firstOrNull { it.id == snap.routineId }?.let { routine = it }
    }
    if (sequenceExercises.size < snap.sequenceExerciseIds.size) {
        val resolved = snap.sequenceExerciseIds.mapNotNull { id -> exercises.firstOrNull { it.id == id } }
        if (resolved.size > sequenceExercises.size) {
            sequenceExercises.clear()
            sequenceExercises.addAll(resolved)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SessionEditorBody(
    viewModel: AppViewModel,
    outerPadding: PaddingValues,
    screenTitle: String,
    seed: SessionSeed,
    seedKey: Any,
    saveLabel: String,
    clearAfterSave: Boolean,
    onBack: (() -> Unit)?,
    onOpenDrawer: (() -> Unit)? = null,
    onOpenTimer: (() -> Unit)? = null,
    onNavigateToCycles: (openCreateDialog: Boolean) -> Unit = {},
    editingSessionTarget: SessionWithBlocks? = null,
    hydrationSourceSession: SessionWithBlocks? = editingSessionTarget,
    isEditMode: Boolean = false,
    isActiveLogTab: Boolean = false,
    persistedDraft: ActiveWorkoutDraftSnapshot? = null,
    onDraftChanged: ((ActiveWorkoutDraftSnapshot) -> Unit)? = null,
    onFlushDraft: ((ActiveWorkoutDraftSnapshot) -> Unit)? = null,
    onDiscardDraft: (() -> Unit)? = null,
    initialFocusBlockId: Long? = null,
    onSubmit: (SessionDraft) -> Unit
) {
    val cycles by viewModel.cycles.collectAsStateWithLifecycle()
    val activeCycle by viewModel.activeCycle.collectAsStateWithLifecycle()
    val cycleScheduleEntries by viewModel.cycleScheduleEntries.collectAsStateWithLifecycle()
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val isometricLogs by viewModel.isometricLogs.collectAsStateWithLifecycle()
    var selectedIsometricCardUiKey by remember { mutableStateOf<String?>(null) }
    val routines by viewModel.routines.collectAsStateWithLifecycle()
    val routinesWithBlocks by viewModel.routinesWithBlocks.collectAsStateWithLifecycle()
    val availableBlocks by viewModel.availableBlocks.collectAsStateWithLifecycle()
    val dailyRoutines by viewModel.dailyRoutines.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val repMaxes by viewModel.repMaxes.collectAsStateWithLifecycle()
    val weightEntries by viewModel.weightEntries.collectAsStateWithLifecycle()
    val weightUnit by viewModel.weightUnit.collectAsStateWithLifecycle()
    val warmupDefaults by viewModel.workoutWarmupDefaults.collectAsStateWithLifecycle()
    val defaultTransitionSeconds by viewModel.defaultTransitionSeconds.collectAsStateWithLifecycle()
    val pendingBlockIdsToLog by viewModel.pendingBlockIdsToLog.collectAsStateWithLifecycle()
    val pendingRoutineIdToLog by viewModel.pendingRoutineIdToLog.collectAsStateWithLifecycle()
    val dailyLogs by viewModel.dailyLogs.collectAsStateWithLifecycle()

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var formKey by remember(seedKey) { mutableIntStateOf(0) }
    val key = seedKey to formKey

    val scrollState = rememberScrollState()
    var viewportHeightPx by remember { mutableIntStateOf(0) }
    val blockCardBounds = remember(key) { mutableStateMapOf<String, CardLayoutBounds>() }
    var pendingScrollTargetKey by remember(key) { mutableStateOf<String?>(null) }

    LaunchedEffect(pendingScrollTargetKey) {
        val targetKey = pendingScrollTargetKey ?: return@LaunchedEffect
        var attempts = 0
        while ((blockCardBounds[targetKey] == null || viewportHeightPx <= 0) && attempts < 3) {
            withFrameNanos { }
            attempts++
        }
        val bounds = blockCardBounds[targetKey]
        if (bounds != null && viewportHeightPx > 0) {
            val targetOffset = resolveGoalCardScrollOffset(
                cardTopPx = bounds.topPx,
                cardHeightPx = bounds.heightPx,
                viewportHeightPx = viewportHeightPx,
                currentScrollPx = scrollState.value,
                maxScrollPx = scrollState.maxValue
            )
            scrollState.animateScrollTo(targetOffset)
        }
        pendingScrollTargetKey = null
    }

    var selectedCycleId by remember(key) {
        mutableStateOf(if (isActiveLogTab && persistedDraft != null) persistedDraft.selectedCycleId else seed.cycleId)
    }
    var date by remember(key) {
        mutableStateOf(if (isActiveLogTab && persistedDraft != null) persistedDraft.sessionDate() else seed.date)
    }
    var title by remember(key) {
        mutableStateOf(if (isActiveLogTab && persistedDraft != null) persistedDraft.title else seed.title)
    }
    var notes by remember(key) {
        mutableStateOf(if (isActiveLogTab && persistedDraft != null) persistedDraft.notes else seed.notes)
    }
    var showSessionMeta by remember(key) {
        mutableStateOf(
            if (isActiveLogTab && persistedDraft != null) {
                persistedDraft.showSessionMeta
            } else {
                isEditMode && (seed.title.isNotBlank() || seed.notes.isNotBlank())
            }
        )
    }
    var showDailyCheckInSheet by remember { mutableStateOf(false) }

    // Session timing: Edit/Copy keep a local copy; the Log tab reads viewModel.activeSessionTiming.
    var editedTiming by remember(key) { mutableStateOf(seed.timing) }
    var editedTimingRawJson by remember(key) { mutableStateOf(seed.timingRawJson) }
    var showTimeEditDialog by remember { mutableStateOf(false) }
    var showForgottenSaveDialog by remember { mutableStateOf(false) }
    var forgottenSaveNowMillis by remember { mutableStateOf(0L) }
    var pendingSaveAfterTimeEdit by remember { mutableStateOf(false) }

    val effectiveCycleId = selectedCycleId ?: activeCycle?.id
    val currentCycle = cycles.firstOrNull { it.id == effectiveCycleId } ?: activeCycle
    val isFatLoss = currentCycle?.type == CycleType.FAT_LOSS_BODYBUILDING

    val hydrationSource = if (isEditMode) editingSessionTarget else hydrationSourceSession
    val editingSessionId = if (isEditMode) hydrationSource?.session?.id else null
    val initialHydration = remember(key, hydrationSource?.session?.id, isEditMode) {
        if (hydrationSource != null) {
            AvailableBlockCodec.hydrateSessionBlocksForEditor(
                session = hydrationSource,
                availableBlocks = availableBlocks,
                exercises = exercises,
                sessionRepMaxes = if (isEditMode) {
                    repMaxes.filter { it.sessionId == hydrationSource.session.id }
                } else {
                    emptyList()
                }
            )
        } else {
            null
        }
    }

    val loadedAvailableBlocks = remember(key) {
        mutableStateListOf<LoadedAvailableBlockState>().apply {
            if (isActiveLogTab && persistedDraft != null) {
                persistedDraft.loadedBlocks.forEach { blockSnap ->
                    add(restoreLoadedAvailableBlockState(blockSnap, exercises, availableBlocks))
                }
            } else if (initialHydration != null && hydrationSource != null) {
                val claimedByRoutine = mutableMapOf<Long, MutableSet<Int>>()
                initialHydration.simplifiedBlocks.forEach { blockSeed ->
                    val claimed = blockSeed.sourceDailyRoutineId?.let { drId ->
                        claimedByRoutine.getOrPut(drId) { mutableSetOf() }
                    }
                    add(
                        buildHydratedBlockState(
                            seed = blockSeed,
                            exercises = exercises,
                            editingSessionId = if (isEditMode) hydrationSource.session.id else null,
                            isEditMode = isEditMode,
                            dailyRoutines = dailyRoutines,
                            claimedRoutineSlotIndices = claimed
                        )
                    )
                }
            }
        }
    }
    val recentlyRemovedItems = remember(key) {
        mutableStateListOf<RemovedWorkoutItemEntry>().apply {
            if (isActiveLogTab && persistedDraft != null) {
                persistedDraft.recentlyRemovedItems
                    .mapNotNull { it.toRemovedEntry() }
                    .take(MAX_RECENTLY_REMOVED_WORKOUT_ITEMS)
                    .forEach(::add)
            }
        }
    }
    // Cold-restart guard: the Log tab restores before Room has emitted `exercises` / `routines`
    // (both start as emptyList()), so legacy exercise/routine references cannot be resolved yet.
    // Track the original snapshot per restored BlockState (identity-keyed) so the auto-save keeps
    // the persisted ids instead of overwriting them with nulls, and re-resolve once data arrives.
    val unresolvedLegacyRefs = remember(key) { mutableMapOf<BlockState, ActiveLegacyBlockSnapshot>() }
    val blocks = remember(key) {
        if (isActiveLogTab && persistedDraft != null && persistedDraft.legacyBlocks.isNotEmpty()) {
            persistedDraft.legacyBlocks.map { snap ->
                restoreLegacyBlockState(snap, exercises, routines).also { state ->
                    if (snap.hasUnresolvedLibraryRefs(state)) unresolvedLegacyRefs[state] = snap
                }
            }.toMutableStateList()
        } else {
            val initialSeeds = if (initialHydration != null && hydrationSource != null) {
                residualLegacyBlockSeeds(hydrationSource, initialHydration.residualLegacyBlocks)
            } else {
                seed.blocks
            }
            initialSeeds.map { buildBlockState(it, exercises, routines, defaultCompleted = !isFatLoss) }.toMutableStateList()
        }
    }

    // Prior session rep-max ids surfaced on simplified cards; only these are reconciled
    // (updated / deleted) on save so PRs attached to residual legacy blocks are preserved.
    var managedRepMaxIds by remember(key) {
        mutableStateOf(if (isEditMode) managedRepMaxIdsOf(initialHydration) else emptySet())
    }
    var simplifiedStructuralDirty by remember(key) { mutableStateOf(false) }
    var initialSimplifiedUiKeys by remember(key) {
        mutableStateOf(loadedAvailableBlocks.map { it.uiKey })
    }
    var initialLegacySignature by remember(key) { mutableStateOf(blocksSignature(blocks)) }
    val currentLegacySignature = blocksSignature(blocks)
    var loadedRoutineId by remember(key) {
        mutableStateOf(if (isActiveLogTab && persistedDraft != null) persistedDraft.loadedRoutineId else seed.dailyRoutineId)
    }
    var loadedRoutineTitle by remember(key) {
        mutableStateOf(
            if (isActiveLogTab && persistedDraft != null) {
                persistedDraft.loadedRoutineTitle
            } else {
                seed.dailyRoutineId?.let { id -> dailyRoutines.firstOrNull { it.id == id }?.title }.orEmpty()
            }
        )
    }
    var initialRoutineSignature by remember(key) {
        mutableStateOf(if (isActiveLogTab && persistedDraft != null) persistedDraft.initialRoutineSignature else "")
    }
    var syncRoutineTemplateChecked by remember(key) {
        mutableStateOf(if (isActiveLogTab && persistedDraft != null) persistedDraft.syncRoutineTemplateChecked else false)
    }
    val isDirty by remember(
        key,
        selectedCycleId,
        date,
        title,
        notes,
        editedTiming,
        editedTimingRawJson,
        simplifiedStructuralDirty,
        initialSimplifiedUiKeys,
        initialLegacySignature,
        currentLegacySignature,
        loadedRoutineId
    ) {
        derivedStateOf {
            date != seed.date ||
                selectedCycleId != seed.cycleId ||
                title != seed.title ||
                notes != seed.notes ||
                editedTiming != seed.timing ||
                editedTimingRawJson != seed.timingRawJson ||
                loadedRoutineId != seed.dailyRoutineId ||
                currentLegacySignature != initialLegacySignature ||
                isSimplifiedWorkoutStructureOrOrderDirty(
                    initialUiKeys = initialSimplifiedUiKeys,
                    currentUiKeys = loadedAvailableBlocks.map { it.uiKey },
                    hasStickyStructuralChange = simplifiedStructuralDirty,
                    anyBlockMutated = loadedAvailableBlocks.any { it.mutationCount > 0 }
                )
        }
    }
    var showDiscardChangesDialog by remember { mutableStateOf(false) }
    var topBarSaveRequested by remember(key) { mutableStateOf(false) }

    BackHandler(enabled = isEditMode && isDirty && onBack != null) {
        showDiscardChangesDialog = true
    }

    // One-shot deep link from History: scroll to the tapped persisted block once cards are laid out.
    var lastFocusedHydrationSig by remember(key) { mutableStateOf<String?>(null) }
    var residualLegacyBlockIds by remember(key) {
        mutableStateOf(initialHydration?.residualLegacyBlocks?.map { it.block.id }.orEmpty())
    }
    var lastHydrationSignature by remember(key) {
        mutableStateOf(
            if (initialHydration != null) {
                "${availableBlocks.size}:${exercises.size}:${
                    if (isEditMode) repMaxes.count { it.sessionId == editingSessionId } else 0
                }"
            } else {
                ""
            }
        )
    }
    var showQuickAddDialog by remember { mutableStateOf(false) }
    var showWorkoutAssistantSheet by remember { mutableStateOf(false) }
    var activeAddBlockSheetMode by remember { mutableStateOf<AddBlockSheetOpenMode?>(null) }
    var showLoadRoutineSheet by remember { mutableStateOf(false) }
    var showLinkRoutineSheet by remember { mutableStateOf(false) }
    var showAddExerciseSheet by remember { mutableStateOf(false) }
    var activePrPickerForBlock by remember { mutableStateOf<LoadedAvailableBlockState?>(null) }
    var activeSwapTargetBlock by remember { mutableStateOf<LoadedAvailableBlockState?>(null) }
    var skipFlushOnDispose by remember(key) { mutableStateOf(false) }
    var scrollRestored by remember(key) { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showDiscardActiveDraftDialog by remember { mutableStateOf(false) }
    var showReorderSheet by remember { mutableStateOf(false) }
    var showRecentlyRemovedSheet by remember { mutableStateOf(false) }
    var staleBannerDismissed by remember(key) { mutableStateOf(false) }
    var pendingRoutineConflict by remember { mutableStateOf<DailyRoutine?>(null) }

    val buildCurrentDraftSnapshot: () -> ActiveWorkoutDraftSnapshot = {
        ActiveWorkoutDraftSnapshot(
            selectedCycleId = selectedCycleId,
            dateEpochDay = date.toEpochDay(),
            title = title,
            notes = notes,
            showSessionMeta = showSessionMeta,
            loadedRoutineId = loadedRoutineId,
            loadedRoutineTitle = loadedRoutineTitle,
            initialRoutineSignature = initialRoutineSignature,
            syncRoutineTemplateChecked = syncRoutineTemplateChecked,
            scrollOffsetPx = if (scrollRestored) scrollState.value else (persistedDraft?.scrollOffsetPx ?: 0),
            loadedBlocks = loadedAvailableBlocks.map { it.toActiveLoadedBlockSnapshot() },
            legacyBlocks = blocks.map { blk ->
                val snap = blk.toActiveLegacyBlockSnapshot()
                unresolvedLegacyRefs[blk]?.let { original -> snap.withPreservedLibraryRefs(original) } ?: snap
            },
            updatedAtEpochMillis = 0L,
            recentlyRemovedItems = recentlyRemovedItems.map { it.toDraftSnapshot() }
        )
    }

    val isCurrentDraftActive by remember(key) {
        derivedStateOf {
            isActiveLogTab && (
                loadedAvailableBlocks.isNotEmpty() ||
                    blocks.any { !it.isBlankLegacyPlaceholder() } ||
                    title.isNotBlank() ||
                    notes.isNotBlank() ||
                    loadedRoutineId != null
                )
        }
    }

    val hasExistingDraftContent: () -> Boolean = {
        loadedAvailableBlocks.isNotEmpty() || blocks.any { !it.isBlankLegacyPlaceholder() }
    }

    LaunchedEffect(key, isActiveLogTab) {
        if (!isActiveLogTab) return@LaunchedEffect
        val targetScroll = persistedDraft?.scrollOffsetPx ?: 0
        if (targetScroll > 0) {
            withFrameNanos { }
            scrollState.scrollTo(targetScroll.coerceAtMost(scrollState.maxValue))
        } else if (scrollState.value > 0) {
            scrollState.scrollTo(0)
        }
        scrollRestored = true
    }

    LaunchedEffect(key, exercises, routines) {
        if (unresolvedLegacyRefs.isEmpty()) return@LaunchedEffect
        val pending = unresolvedLegacyRefs.entries.iterator()
        while (pending.hasNext()) {
            val (state, snap) = pending.next()
            state.resolveLibraryRefs(snap, exercises, routines)
            if (!snap.hasUnresolvedLibraryRefs(state)) pending.remove()
        }
    }

    LaunchedEffect(key, isActiveLogTab) {
        if (!isActiveLogTab) return@LaunchedEffect
        snapshotFlow { buildCurrentDraftSnapshot() }
            .distinctUntilChanged()
            .collect { snap ->
                if (!skipFlushOnDispose) {
                    onDraftChanged?.invoke(snap)
                }
            }
    }

    DisposableEffect(key, isActiveLogTab) {
        onDispose {
            if (isActiveLogTab && !skipFlushOnDispose) {
                onFlushDraft?.invoke(buildCurrentDraftSnapshot())
            }
        }
    }

    LaunchedEffect(isActiveLogTab, isEditMode, isDirty) {
        if (!isActiveLogTab && isEditMode) {
            viewModel.setHistoryEditorDirty(isDirty)
        }
    }

    DisposableEffect(isActiveLogTab, isEditMode) {
        onDispose {
            if (!isActiveLogTab && isEditMode) {
                viewModel.setHistoryEditorDirty(false)
            }
        }
    }

    val applyLoadedDailyRoutine: (DailyRoutine) -> Unit = { routine ->
        val expanded = expandDailyRoutineForSession(
            routine = routine,
            availableBlocks = availableBlocks,
            sessions = sessions,
            exercises = exercises,
            repMaxes = repMaxes,
            weightUnit = weightUnit,
            isEditMode = isEditMode,
            editingSessionId = editingSessionId
        )
        loadedAvailableBlocks.clear()
        blockCardBounds.clear()
        recentlyRemovedItems.clear()
        loadedAvailableBlocks.addAll(expanded)
        val previousTitle = loadedRoutineTitle
        loadedRoutineId = routine.id
        loadedRoutineTitle = routine.title
        initialRoutineSignature = DailyRoutineCodec.routineItemsSignature(routine.items)
        syncRoutineTemplateChecked = false
        if (isEditMode) simplifiedStructuralDirty = true
        if (!isEditMode && (title.isBlank() || title == previousTitle)) {
            title = routine.title
        }
        pendingScrollTargetKey = expanded.firstOrNull()?.uiKey
    }

    val appendLoadedDailyRoutine: (DailyRoutine) -> Unit = { routine ->
        val currentSessionDrId = loadedRoutineId
        val currentSessionDrTitle = loadedRoutineTitle
        val existingHasExplicitRoutine = loadedAvailableBlocks.any { it.sourceDailyRoutineId != null } ||
            blocks.any { !it.isBlankLegacyPlaceholder() && it.dailyRoutineId != null }
        if (currentSessionDrId != null && !existingHasExplicitRoutine) {
            loadedAvailableBlocks.forEach { existing ->
                if (existing.sourceDailyRoutineId == null) {
                    existing.sourceDailyRoutineId = currentSessionDrId
                    if (existing.sourceDailyRoutineTitle.isBlank()) {
                        existing.sourceDailyRoutineTitle = currentSessionDrTitle
                    }
                }
            }
            blocks.forEach { existingLegacy ->
                if (!existingLegacy.isBlankLegacyPlaceholder() && existingLegacy.dailyRoutineId == null) {
                    existingLegacy.dailyRoutineId = currentSessionDrId
                }
            }
        }
        val expanded = expandDailyRoutineForSession(
            routine = routine,
            availableBlocks = availableBlocks,
            sessions = sessions,
            exercises = exercises,
            repMaxes = repMaxes,
            weightUnit = weightUnit,
            isEditMode = isEditMode,
            editingSessionId = editingSessionId
        )
        loadedAvailableBlocks.addAll(expanded)
        val (resolvedId, resolvedTitle) = resolveAppendedSessionRoutineLink(
            appendedRoutine = routine,
            blocks = loadedAvailableBlocks,
            legacyBlocks = blocks
        )
        loadedRoutineId = resolvedId
        loadedRoutineTitle = resolvedTitle
        initialRoutineSignature = ""
        syncRoutineTemplateChecked = false
        if (isEditMode) simplifiedStructuralDirty = true
        if (!isEditMode && title.isBlank()) {
            title = routine.title
        }
        pendingScrollTargetKey = expanded.firstOrNull()?.uiKey
    }

    LaunchedEffect(dailyRoutines, loadedRoutineId, loadedAvailableBlocks.size) {
        val currentId = loadedRoutineId
        if (currentId != null && loadedRoutineTitle.isBlank()) {
            dailyRoutines.firstOrNull { it.id == currentId }?.let { matched ->
                loadedRoutineTitle = matched.title
            }
        }
        val claimedByRoutine = mutableMapOf<Long, MutableSet<Int>>()
        loadedAvailableBlocks.forEach { blk ->
            val drId = blk.originDailyRoutineId ?: blk.sourceDailyRoutineId
            val existingSrc = blk.sourceRoutineItem
            if (drId != null && existingSrc != null) {
                val matchedRoutine = dailyRoutines.firstOrNull { it.id == drId }
                if (matchedRoutine != null) {
                    val primaryKey = DailyRoutineCodec.primaryIdentityKey(existingSrc)
                    val claimed = claimedByRoutine.getOrPut(drId) { mutableSetOf() }
                    val matchingIndices = matchedRoutine.items.indices.filter { idx ->
                        DailyRoutineCodec.primaryIdentityKey(matchedRoutine.items[idx]) == primaryKey
                    }
                    val preferredIdx = matchingIndices.getOrNull(blk.originSlotOccurrenceIndex)
                        ?.takeIf { it !in claimed }
                    val slotIdx = preferredIdx
                        ?: matchingIndices.firstOrNull { it !in claimed }
                        ?: matchingIndices.firstOrNull()
                    if (slotIdx != null) claimed.add(slotIdx)
                }
            }
        }
        loadedAvailableBlocks.forEach { blk ->
            val blkDrId = blk.sourceDailyRoutineId ?: return@forEach
            val matchedRoutine = dailyRoutines.firstOrNull { it.id == blkDrId } ?: return@forEach
            if (blk.sourceDailyRoutineTitle.isBlank()) {
                blk.sourceDailyRoutineTitle = matchedRoutine.title
            }
            if (blk.originDailyRoutineId == null) {
                blk.originDailyRoutineId = matchedRoutine.id
            }
            if (blk.originDailyRoutineTitle.isBlank()) {
                blk.originDailyRoutineTitle = matchedRoutine.title
            }
            if (blk.sourceRoutineItem == null && blk.activeSwapOptionKey == null) {
                val claimed = claimedByRoutine.getOrPut(blkDrId) { mutableSetOf() }
                val slotCandidateBlock = if (
                    blk.itemKind == SessionItemKind.EXERCISE &&
                    blk.exerciseSections.isNotEmpty() &&
                    blk.block.exercises.isEmpty()
                ) {
                    blk.block.copy(
                        exercises = listOf(
                            AvailableBlockExercise(
                                id = blk.exerciseSections.first().exerciseId,
                                name = blk.exerciseSections.first().exerciseName,
                                tracksRepMax = true
                            )
                        )
                    )
                } else {
                    blk.block
                }
                val match = DailyRoutineCodec.resolveMatchingRoutineSlotForHydratedBlock(
                    routine = matchedRoutine,
                    isStandaloneExercise = blk.itemKind == SessionItemKind.EXERCISE,
                    block = slotCandidateBlock,
                    claimedSlotIndices = claimed
                )
                if (match != null) {
                    claimed.add(match.slotIndex)
                    blk.sourceRoutineItem = match.item
                    blk.activeSwapOptionKey = match.activeSwapOptionKey
                    val occs = DailyRoutineCodec.computeItemSlotOccurrences(matchedRoutine.items)
                    val (occIdx, totalOcc) = occs[match.slotIndex]
                    blk.originSlotOccurrenceIndex = occIdx
                    blk.originSlotTotalOccurrences = totalOcc
                    if (match.activeSwapOptionKey != null) {
                        blk.swappedFromTitle = when (val p = match.item) {
                            is DailyRoutineItem.BlockRef -> p.blockTitle
                            is DailyRoutineItem.StandaloneExercise -> p.exerciseName
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(isEditMode, hydrationSource, availableBlocks, exercises, repMaxes, activeAddBlockSheetMode) {
        val source = hydrationSource ?: return@LaunchedEffect
        if (isDirty || activeAddBlockSheetMode != null || (!isEditMode && isActiveLogTab)) return@LaunchedEffect
        val sig = "${availableBlocks.size}:${exercises.size}:${
            if (isEditMode) repMaxes.count { it.sessionId == source.session.id } else 0
        }"
        if (sig == lastHydrationSignature) return@LaunchedEffect
        val hydrated = AvailableBlockCodec.hydrateSessionBlocksForEditor(
            session = source,
            availableBlocks = availableBlocks,
            exercises = exercises,
            sessionRepMaxes = if (isEditMode) {
                repMaxes.filter { it.sessionId == source.session.id }
            } else {
                emptyList()
            }
        )
        loadedAvailableBlocks.clear()
        blockCardBounds.clear()
        recentlyRemovedItems.clear()
        val claimedByRoutine = mutableMapOf<Long, MutableSet<Int>>()
        hydrated.simplifiedBlocks.forEach { blockSeed ->
            val claimed = blockSeed.sourceDailyRoutineId?.let { drId ->
                claimedByRoutine.getOrPut(drId) { mutableSetOf() }
            }
            loadedAvailableBlocks.add(
                buildHydratedBlockState(
                    seed = blockSeed,
                    exercises = exercises,
                    editingSessionId = if (isEditMode) source.session.id else null,
                    isEditMode = isEditMode,
                    dailyRoutines = dailyRoutines,
                    claimedRoutineSlotIndices = claimed
                )
            )
        }
        initialSimplifiedUiKeys = loadedAvailableBlocks.map { it.uiKey }
        val legacySeeds = residualLegacyBlockSeeds(source, hydrated.residualLegacyBlocks)
        blocks.clear()
        legacySeeds.forEach { blocks.add(buildBlockState(it, exercises, routines, defaultCompleted = !isFatLoss)) }
        initialLegacySignature = blocksSignature(blocks)
        managedRepMaxIds = if (isEditMode) managedRepMaxIdsOf(hydrated) else emptySet()
        residualLegacyBlockIds = hydrated.residualLegacyBlocks.map { it.block.id }
        lastHydrationSignature = sig
    }

    LaunchedEffect(key, initialFocusBlockId, lastHydrationSignature) {
        if (initialFocusBlockId == null || !isEditMode) return@LaunchedEffect
        if (lastFocusedHydrationSig == lastHydrationSignature) return@LaunchedEffect
        if (lastFocusedHydrationSig != null && isDirty) return@LaunchedEffect
        lastFocusedHydrationSig = lastHydrationSignature
        pendingScrollTargetKey = resolveInitialFocusScrollKey(
            focusBlockId = initialFocusBlockId,
            simplifiedBlocks = loadedAvailableBlocks.map { st ->
                st.uiKey to st.exerciseSections.mapNotNull { it.sourceBlockId }
            },
            residualLegacyBlockIds = residualLegacyBlockIds
        )
    }


    LaunchedEffect(pendingBlockIdsToLog, availableBlocks) {
        if (pendingBlockIdsToLog.isEmpty() || availableBlocks.isEmpty()) return@LaunchedEffect
        val idsToLoad = viewModel.consumePendingBlocksToLog()
        val hadExistingBlocks = loadedAvailableBlocks.isNotEmpty()
        var lastAddedKey: String? = null
        var addedTitle: String? = null
        var alreadyPresentTitle: String? = null
        idsToLoad.forEach { blockId ->
            val block = availableBlocks.firstOrNull { it.id == blockId } ?: return@forEach
            val existing = loadedAvailableBlocks.firstOrNull { it.block.id == block.id }
            if (existing == null) {
                val addedState = buildLoadedAvailableBlockState(
                    block = block,
                    sessions = sessions,
                    exercises = exercises,
                    weightUnit = weightUnit,
                    isEditMode = isEditMode,
                    editingSessionId = editingSessionId
                )
                loadedAvailableBlocks.add(addedState)
                lastAddedKey = addedState.uiKey
                addedTitle = block.title
                if (isEditMode) simplifiedStructuralDirty = true
                if (!isEditMode && title.isBlank()) title = block.title
            } else {
                lastAddedKey = existing.uiKey
                alreadyPresentTitle = block.title
            }
        }
        if (lastAddedKey != null) {
            pendingScrollTargetKey = lastAddedKey
        }
        if (isActiveLogTab && hadExistingBlocks) {
            val feedback = when {
                addedTitle != null -> "Added \"$addedTitle\" to active workout"
                alreadyPresentTitle != null -> "\"$alreadyPresentTitle\" is already in your active workout"
                else -> null
            }
            if (feedback != null) {
                scope.launch { snackbar.showSnackbar(feedback) }
            }
        }
    }

    LaunchedEffect(pendingRoutineIdToLog, dailyRoutines, availableBlocks, exercises) {
        val targetId = pendingRoutineIdToLog ?: return@LaunchedEffect
        val matchedRoutine = dailyRoutines.firstOrNull { it.id == targetId } ?: return@LaunchedEffect
        viewModel.consumePendingRoutineToLog()
        if (isActiveLogTab && hasExistingDraftContent()) {
            pendingRoutineConflict = matchedRoutine
        } else {
            applyLoadedDailyRoutine(matchedRoutine)
        }
    }

    if (showDiscardChangesDialog && onBack != null) {
        AlertDialog(
            onDismissRequest = { showDiscardChangesDialog = false },
            title = { Text("Discard unsaved changes?") },
            text = { Text("You have unsaved edits to this workout log. Discard them and go back?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardChangesDialog = false
                        onBack()
                    }
                ) {
                    Text("Discard", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardChangesDialog = false }) {
                    Text("Keep editing")
                }
            }
        )
    }

    if (showQuickAddDialog) {
        QuickAddWorkoutDialog(
            exercises = exercises,
            routines = routines,
            onDismiss = { showQuickAddDialog = false },
            onConfirm = { parsed ->
                val newBlock = BlockState(
                    name = parsed.name,
                    kind = parsed.kind,
                    format = parsed.format,
                    scheme = parsed.scheme,
                    exercise = exercises.firstOrNull { it.id == parsed.existingExerciseId },
                    newExerciseName = parsed.newExerciseName ?: "",
                    routine = routines.firstOrNull { it.id == parsed.routineId },
                    sets = parsed.sets.map { s ->
                        SetState(
                            reps = s.reps.toString(),
                            value = s.weight?.trimmed() ?: "",
                            warm = s.isWarmup
                        )
                    }.ifEmpty { listOf(SetState()) },
                    isCompleted = !isFatLoss
                )
                blocks.add(newBlock)
                val legacyScrollKey = "legacy_${blocks.lastIndex}"
                // Legacy keys are index-based; drop any stale bounds left by a previously removed block
                // at this index so the scroll effect waits for the new card's real layout.
                blockCardBounds.remove(legacyScrollKey)
                pendingScrollTargetKey = legacyScrollKey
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
                        if (routine != null) append(" (Routine '${routine.name}')")
                        if (session != null) append(" (Session recorded)")
                    }
                    snackbar.showSnackbar(msg)
                }
            }
        )
    }

    val sheetMode = activeAddBlockSheetMode
    if (sheetMode != null) {
        val alreadyLoadedIds = loadedAvailableBlocks.map { it.block.id }.filter { it > 0L }.toSet()
        AddBlockToSessionSheet(
            availableBlocks = availableBlocks,
            alreadyLoadedIds = alreadyLoadedIds,
            exercises = exercises,
            initialTab = resolveInitialAddBlockTab(
                preferSaved = sheetMode == AddBlockSheetOpenMode.PREFER_SAVED,
                availableBlocks = availableBlocks,
                alreadyLoadedIds = alreadyLoadedIds
            ),
            onDismiss = { activeAddBlockSheetMode = null },
            onConfirmSavedBlocks = { chosenBlocks ->
                var lastAddedKey: String? = null
                chosenBlocks.forEach { chosen ->
                    if (loadedAvailableBlocks.none { it.block.id > 0L && it.block.id == chosen.id }) {
                        val addedState = buildLoadedAvailableBlockState(
                            block = chosen,
                            sessions = sessions,
                            exercises = exercises,
                            weightUnit = weightUnit,
                            isEditMode = isEditMode,
                            editingSessionId = editingSessionId
                        )
                        loadedAvailableBlocks.add(addedState)
                        lastAddedKey = addedState.uiKey
                        if (isEditMode) simplifiedStructuralDirty = true
                        if (!isEditMode && title.isBlank()) title = chosen.title
                    }
                }
                if (lastAddedKey != null) {
                    pendingScrollTargetKey = lastAddedKey
                }
                activeAddBlockSheetMode = null
            },
            onCreateExercise = { name, onCreated ->
                viewModel.getOrCreateExerciseForRoutine(
                    name = name,
                    category = ExerciseCategory.BARBELL,
                    metricType = MetricType.WEIGHT,
                    onCreated = onCreated
                )
            },
            onConfirmCustomBlock = { rawTitle, instructions, selectedExerciseIds, saveToLibrary ->
                viewModel.prepareCustomSessionBlock(
                    rawTitle = rawTitle,
                    instructions = instructions,
                    selectedExerciseIds = selectedExerciseIds,
                    saveToLibrary = saveToLibrary
                ) { prepared ->
                    if (prepared == null) {
                        activeAddBlockSheetMode = null
                        return@prepareCustomSessionBlock
                    }
                    val existingDuplicate = if (prepared.id > 0L) {
                        loadedAvailableBlocks.firstOrNull { it.block.id == prepared.id }
                    } else {
                        null
                    }
                    if (existingDuplicate != null) {
                        activeAddBlockSheetMode = null
                        pendingScrollTargetKey = existingDuplicate.uiKey
                        scope.launch {
                            snackbar.showSnackbar("\"${prepared.title}\" is already in this session.")
                        }
                        return@prepareCustomSessionBlock
                    }
                    val addedState = if (saveToLibrary && prepared.id > 0L) {
                        buildLoadedAvailableBlockState(
                            block = prepared,
                            sessions = sessions,
                            exercises = exercises,
                            weightUnit = weightUnit,
                            isEditMode = isEditMode,
                            editingSessionId = editingSessionId
                        )
                    } else {
                        buildCustomAvailableBlockState(
                            block = prepared,
                            isEditMode = isEditMode,
                            editingSessionId = editingSessionId,
                            exercises = exercises
                        )
                    }
                    loadedAvailableBlocks.add(addedState)
                    pendingScrollTargetKey = addedState.uiKey
                    if (isEditMode) simplifiedStructuralDirty = true
                    if (!isEditMode && title.isBlank()) title = prepared.title
                    activeAddBlockSheetMode = null
                }
            }
        )
    }

    if (showLoadRoutineSheet) {
        LoadDailyRoutineSheet(
            dailyRoutines = dailyRoutines,
            sessions = sessions,
            onDismiss = { showLoadRoutineSheet = false },
            onSelectRoutine = { chosen ->
                showLoadRoutineSheet = false
                if (isActiveLogTab && hasExistingDraftContent()) {
                    pendingRoutineConflict = chosen
                } else {
                    applyLoadedDailyRoutine(chosen)
                }
            }
        )
    }

    if (showLinkRoutineSheet) {
        val distinctBlockRoutineIds = (
            loadedAvailableBlocks.mapNotNull { it.sourceDailyRoutineId } +
                blocks.filter { !it.isBlankLegacyPlaceholder() }.mapNotNull { it.dailyRoutineId }
            ).distinct()
        LinkDailyRoutineSheet(
            dailyRoutines = dailyRoutines,
            currentSessionRoutineId = loadedRoutineId,
            distinctBlockRoutineIds = distinctBlockRoutineIds,
            onDismiss = { showLinkRoutineSheet = false },
            onSelectRoutine = { chosen ->
                val (newId, newTitle) = reassignSessionDailyRoutine(
                    targetRoutine = chosen,
                    blocks = loadedAvailableBlocks,
                    legacyBlocks = blocks
                )
                loadedRoutineId = newId
                loadedRoutineTitle = newTitle
                initialRoutineSignature = ""
                syncRoutineTemplateChecked = false
                if (isEditMode) simplifiedStructuralDirty = true
                showLinkRoutineSheet = false
            },
            onKeepPerItemLinks = { showLinkRoutineSheet = false }
        )
    }

    val routineConflict = pendingRoutineConflict
    if (routineConflict != null) {
        AlertDialog(
            onDismissRequest = { pendingRoutineConflict = null },
            title = { Text("Workout already in progress") },
            text = {
                Text(
                    "You already have an active workout draft. Replace it with \"${routineConflict.title}\" or append its items?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRoutineConflict = null
                        applyLoadedDailyRoutine(routineConflict)
                    }
                ) {
                    Text("Replace current", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { pendingRoutineConflict = null }) {
                        Text("Cancel")
                    }
                    TextButton(
                        onClick = {
                            pendingRoutineConflict = null
                            appendLoadedDailyRoutine(routineConflict)
                        }
                    ) {
                        Text("Append blocks", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        )
    }

    if (showAddExerciseSheet) {
        AddExerciseToSessionSheet(
            exercises = exercises,
            onDismiss = { showAddExerciseSheet = false },
            onCreateExercise = { name, onCreated ->
                viewModel.getOrCreateExerciseForRoutine(
                    name = name,
                    category = ExerciseCategory.BARBELL,
                    metricType = MetricType.WEIGHT,
                    onCreated = onCreated
                )
            },
            onSelectExercise = { chosenEx, itemNote ->
                val addedState = buildLoadedStandaloneExerciseState(
                    exercise = chosenEx,
                    note = itemNote,
                    sessions = sessions,
                    repMaxes = repMaxes,
                    weightUnit = weightUnit,
                    isEditMode = isEditMode,
                    editingSessionId = editingSessionId
                )
                loadedAvailableBlocks.add(addedState)
                pendingScrollTargetKey = addedState.uiKey
                if (isEditMode) simplifiedStructuralDirty = true
                if (!isEditMode && title.isBlank()) title = chosenEx.name
                showAddExerciseSheet = false
            }
        )
    }

    val prPickerBlock = activePrPickerForBlock
    if (prPickerBlock != null) {
        MultiMovementPrPickerSheet(
            blockState = prPickerBlock,
            exercises = exercises,
            repMaxes = repMaxes,
            weightUnit = weightUnit,
            onDismiss = { activePrPickerForBlock = null },
            onApply = { updatedSlots, weightOverrides ->
                prPickerBlock.applyPrPickerChanges(
                    updatedSlots = updatedSlots,
                    enteredWeightsByKey = weightOverrides,
                    exercises = exercises,
                    repMaxes = repMaxes
                )
                if (!isEditMode && prPickerBlock.itemKind == SessionItemKind.BLOCK && prPickerBlock.block.id > 0L) {
                    viewModel.updateAvailableBlockTrackedPrs(prPickerBlock.block.id, prPickerBlock.trackedPrSlots.toList())
                }
                activePrPickerForBlock = null
            }
        )
    }

    val context = LocalContext.current
    val view = LocalView.current
    val timerEngine = remember { TimerEngineProvider.get(context) }
    // Only Log Session timers record into the active workout's session timing log.
    val timerOrigin = if (isActiveLogTab) TimerOrigin.LOG_SESSION else TimerOrigin.SESSION_EDITOR
    val timerSnapshot by timerEngine.snapshot.collectAsStateWithLifecycle()
    val isTimerActive by remember {
        derivedStateOf { timerSnapshot.phase != TimerPhase.IDLE }
    }
    val lastRoutineDurationSeconds = remember(sessions, loadedRoutineId, editingSessionId) {
        WorkoutFinishEtaResolver.resolveLastRoutineDurationSeconds(
            sessions = sessions,
            loadedRoutineId = loadedRoutineId,
            excludeSessionId = editingSessionId
        )
    }
    val activeTimingFlowForTimer = if (isActiveLogTab) viewModel.activeSessionTiming else null

    var showTimerSheet by remember { mutableStateOf(false) }
    var timerSheetAnchorIndex by remember { mutableIntStateOf(0) }
    var timerSheetAnchor by remember { mutableStateOf<TimerQueueAnchor>(TimerQueueAnchor.Block(0)) }
    var pendingRebuildAnchorIndex by remember { mutableStateOf<Int?>(null) }
    var showConflictDialog by remember { mutableStateOf(false) }

    val pendingOpenTimerSheet by viewModel.pendingOpenInSessionTimerSheet.collectAsStateWithLifecycle()
    LaunchedEffect(isActiveLogTab, pendingOpenTimerSheet) {
        if (isActiveLogTab && pendingOpenTimerSheet && viewModel.consumePendingOpenInSessionTimerSheet()) {
            showTimerSheet = true
        }
    }

    if (showDiscardActiveDraftDialog && isActiveLogTab) {
        val willStopTimer = LiveSessionDockResolver.shouldStopTimerOnDraftReset(
            timerSnapshot = timerSnapshot,
            draftBlockKeys = buildCurrentDraftSnapshot().resolveBlockKeys(),
            isSaveCompletion = false
        )
        AlertDialog(
            onDismissRequest = { showDiscardActiveDraftDialog = false },
            title = { Text("Discard workout?") },
            text = {
                Text(
                    if (willStopTimer) {
                        "This will discard your in-progress workout draft and stop the active workout timer."
                    } else {
                        "This will permanently discard your in-progress workout draft. Saved history is unaffected."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardActiveDraftDialog = false
                        if (willStopTimer) {
                            timerEngine.stopAndClearAll()
                            TimerService.stopService(context)
                        }
                        skipFlushOnDispose = true
                        recentlyRemovedItems.clear()
                        onDiscardDraft?.invoke()
                        scope.launch { snackbar.showSnackbar("Active workout discarded") }
                    }
                ) {
                    Text("Discard", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardActiveDraftDialog = false }) {
                    Text("Keep logging")
                }
            }
        )
    }

    val sessionTimerEntries = buildSessionTimerBlockEntries(
        loadedAvailableBlocks = loadedAvailableBlocks,
        legacyBlocks = blocks,
        dailyRoutines = dailyRoutines
    )
    val allowWarmupOption = !isEditMode && sessionTimerEntries.isNotEmpty()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            TimerService.startService(context)
        } else {
            scope.launch {
                snackbar.showSnackbar(
                    "Timer running in-session. Grant notification permission in Settings for lock-screen controls."
                )
            }
        }
    }

    val requestNotificationPermissionAndStartService: () -> Unit = {
        NotificationPermissionHelper.handleTimerStartWithPermission(
            context = context,
            onPermissionRequired = {
                permissionLauncher.launch(NotificationPermissionHelper.POST_NOTIFICATIONS)
            },
            onStartService = {
                TimerService.startService(context)
            }
        )
    }

    // Legacy timer keys (`legacy_N` / `legacy_sub_N_*`) are index-based and therefore collide across
    // editors (e.g. a History `Edit Session` vs. the live `Log Session` draft) while TimerEngine is a
    // process-wide singleton. Only mutate the shared queue when this editor owns it: the live Log tab,
    // or a timer that references one of this editor's UUID-based simplified `uiKey`s (FR-017).
    val ownsLiveTimerQueue: () -> Boolean = {
        isActiveLogTab || WorkoutTimerQueueBuilder.isTimerQueueLinkedToWorkout(
            snapshot = timerEngine.snapshot.value,
            workoutBlockKeys = loadedAvailableBlocks.mapTo(HashSet()) { it.uiKey }
        )
    }

    val syncTimerForCurrentOrder: () -> Unit = syncOrder@{
        if (!ownsLiveTimerQueue()) return@syncOrder
        val currentEntries = buildSessionTimerBlockEntries(
            loadedAvailableBlocks = loadedAvailableBlocks,
            legacyBlocks = blocks,
            dailyRoutines = dailyRoutines
        )
        val updatedQueue = WorkoutTimerQueueBuilder.syncQueuedStagesForWorkoutReorder(
            snapshot = timerEngine.snapshot.value,
            orderedEntries = currentEntries
        )
        if (updatedQueue != null) {
            timerEngine.setQueuedStages(updatedQueue)
        }
    }

    val syncLiveTimerForSwappedBlock: (LoadedAvailableBlockState) -> Unit = syncSwap@{ swappedState ->
        if (!ownsLiveTimerQueue()) return@syncSwap
        val newTitle = resolveSimplifiedItemTitle(swappedState)
        val snap = timerEngine.snapshot.value
        if (snap.activeConfig.sourceBlockKey == swappedState.uiKey) {
            timerEngine.updateActiveWorkoutLabel(
                newLabel = newTitle,
                expectedSourceBlockKey = swappedState.uiKey
            )
        }
        val swappedSchedule = resolveLiveTimerScheduleForBlock(
            availState = swappedState,
            dailyRoutines = dailyRoutines
        )
        val updatedQueue = WorkoutTimerQueueBuilder.syncQueuedStagesForBlockSwap(
            snapshot = timerEngine.snapshot.value,
            blockKey = swappedState.uiKey,
            newTitle = newTitle,
            newTotalRounds = swappedState.complexSetCount,
            newSchedule = swappedSchedule,
            syncSchedule = true
        )
        if (updatedQueue != null) {
            timerEngine.setQueuedStages(updatedQueue)
        }
    }

    val handleApplySwapSelection: (LoadedAvailableBlockState, SwapOptionSelection) -> Unit = { targetBlock, selection ->
        val originDrId = targetBlock.originDailyRoutineId ?: targetBlock.sourceDailyRoutineId
        val originRoutine = originDrId?.let { id -> dailyRoutines.firstOrNull { it.id == id } }
        val undoSnapshot = swapLoadedBlockInPlace(
            blockState = targetBlock,
            selection = selection,
            originRoutine = originRoutine,
            availableBlocks = availableBlocks,
            exercises = exercises,
            sessions = sessions,
            repMaxes = repMaxes,
            weightUnit = weightUnit,
            editingSessionId = editingSessionId
        )
        activeSwapTargetBlock = null
        if (undoSnapshot != null) {
            blockCardBounds.remove(targetBlock.uiKey)
            syncLiveTimerForSwappedBlock(targetBlock)
            val newTitle = resolveSimplifiedItemTitle(targetBlock)
            val feedbackMessage = if (selection is SwapOptionSelection.RevertToPrimary) {
                "Reverted to $newTitle"
            } else {
                "Swapped to $newTitle"
            }
            scope.launch {
                val undone = snackbar.showUndoSnackbar(
                    message = feedbackMessage,
                    actionLabel = context.getString(R.string.workout_action_undo),
                    duration = SnackbarDuration.Long
                )
                if (undone) {
                    targetBlock.restoreFromFullSwapUndoSnapshot(
                        undo = undoSnapshot,
                        exercises = exercises,
                        availableBlocks = availableBlocks
                    )
                    blockCardBounds.remove(targetBlock.uiKey)
                    syncLiveTimerForSwappedBlock(targetBlock)
                }
            }
        }
    }

    val swapBlock = activeSwapTargetBlock
    if (swapBlock != null) {
        val originDrId = swapBlock.originDailyRoutineId ?: swapBlock.sourceDailyRoutineId
        val originRoutine = originDrId?.let { id -> dailyRoutines.firstOrNull { it.id == id } }
        SwapRoutineOptionSheet(
            blockState = swapBlock,
            originRoutine = originRoutine,
            availableBlocks = availableBlocks,
            exercises = exercises,
            sessions = sessions,
            weightUnit = weightUnit,
            editingSessionId = editingSessionId,
            onCreateExercise = { name, onCreated ->
                viewModel.getOrCreateExerciseForRoutine(
                    name = name,
                    category = ExerciseCategory.BARBELL,
                    metricType = MetricType.WEIGHT,
                    onCreated = onCreated
                )
            },
            onToggleActiveSaveAsAlternative = { checked ->
                swapBlock.setAdHocSaveAsAlternative(checked, originRoutine)
            },
            onSelectOption = { selection ->
                handleApplySwapSelection(swapBlock, selection)
            },
            onDismiss = { activeSwapTargetBlock = null }
        )
    }

    val handleMoveSimplifiedItem: (Int, Int) -> Unit = { index, delta ->
        val moved = moveWorkoutItemByDelta(loadedAvailableBlocks, index, delta)
        if (moved != null) {
            val (fromIdx, toIdx) = moved
            val movedItem = loadedAvailableBlocks.getOrNull(toIdx)
            val swappedItem = loadedAvailableBlocks.getOrNull(fromIdx)
            if (movedItem != null) blockCardBounds.remove(movedItem.uiKey)
            if (swappedItem != null) blockCardBounds.remove(swappedItem.uiKey)
            if (movedItem != null) pendingScrollTargetKey = movedItem.uiKey
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            syncTimerForCurrentOrder()
        }
    }

    val handleApplyReorder: (List<String>) -> Unit = { orderedUiKeys ->
        if (applyWorkoutItemOrderByKeys(loadedAvailableBlocks, orderedUiKeys)) {
            loadedAvailableBlocks.forEach { blockCardBounds.remove(it.uiKey) }
            syncTimerForCurrentOrder()
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                snackbar.showSnackbar(
                    message = context.getString(R.string.workout_order_updated),
                    duration = SnackbarDuration.Short
                )
            }
        }
    }

    val handleRestoreRemovedItem: (String, Boolean) -> Unit = { removalId, showRestoredFeedback ->
        val outcome = restoreRemovedWorkoutItemById(
            removalId = removalId,
            loadedBlocks = loadedAvailableBlocks,
            legacyBlocks = blocks,
            recentlyRemoved = recentlyRemovedItems,
            exercises = exercises,
            availableBlocks = availableBlocks,
            routines = routines
        )
        when (outcome) {
            is WorkoutItemRestoreOutcome.RestoredSimplified -> {
                blockCardBounds.remove(outcome.blockState.uiKey)
                pendingScrollTargetKey = outcome.blockState.uiKey
                val restoredEntries = buildSessionTimerBlockEntries(
                    loadedAvailableBlocks = loadedAvailableBlocks,
                    legacyBlocks = blocks,
                    dailyRoutines = dailyRoutines
                )
                val restoredTimerEntry = restoredEntries.firstOrNull {
                    it.blockKey == outcome.blockState.uiKey
                }
                // `restoredEntries` also carries index-based legacy keys, so guard ownership here too.
                if (restoredTimerEntry != null && ownsLiveTimerQueue()) {
                    val updatedQueue = WorkoutTimerQueueBuilder.syncQueuedStagesForWorkoutRestore(
                        snapshot = timerEngine.snapshot.value,
                        restoredEntry = restoredTimerEntry,
                        orderedEntries = restoredEntries,
                        capturedStage = outcome.removedTimerStage,
                        isActiveLogTab = isActiveLogTab,
                        defaultTransitionSeconds = defaultTransitionSeconds
                    )
                    if (updatedQueue != null) {
                        timerEngine.setQueuedStages(updatedQueue)
                    }
                }
                if (showRestoredFeedback) {
                    val titleText = resolveSimplifiedItemTitle(outcome.blockState)
                    scope.launch {
                        snackbar.currentSnackbarData?.dismiss()
                        snackbar.showSnackbar(
                            message = context.getString(R.string.workout_item_restored, titleText),
                            duration = SnackbarDuration.Short
                        )
                    }
                }
            }

            is WorkoutItemRestoreOutcome.RestoredLegacy -> {
                if (!outcome.blockState.isBlankLegacyPlaceholder()) {
                    blocks.removeAll { it.isBlankLegacyPlaceholder() }
                }
                val snap = outcome.snapshotForRefResolution
                if (snap != null && snap.hasUnresolvedLibraryRefs(outcome.blockState)) {
                    unresolvedLegacyRefs[outcome.blockState] = snap
                }
                val restoredKey = groupEditorBlocks(blocks).firstNotNullOfOrNull { groupedItem ->
                    when (groupedItem) {
                        is EditorBlockItem.Standalone ->
                            if (groupedItem.index == outcome.restoredIndex) {
                                legacyEditorItemBlockKey(groupedItem)
                            } else {
                                null
                            }
                        is EditorBlockItem.SubBlockGroup ->
                            if (groupedItem.items.any { it.first == outcome.restoredIndex }) {
                                legacyEditorItemBlockKey(groupedItem)
                            } else {
                                null
                            }
                    }
                } ?: "legacy_${outcome.restoredIndex}"
                blockCardBounds.clear()
                pendingScrollTargetKey = restoredKey
                val restoredEntries = buildSessionTimerBlockEntries(
                    loadedAvailableBlocks = loadedAvailableBlocks,
                    legacyBlocks = blocks,
                    dailyRoutines = dailyRoutines
                )
                val restoredTimerEntry = restoredEntries.firstOrNull { it.blockKey == restoredKey }
                if (restoredTimerEntry != null && ownsLiveTimerQueue()) {
                    val updatedQueue = WorkoutTimerQueueBuilder.syncQueuedStagesForWorkoutRestore(
                        snapshot = timerEngine.snapshot.value,
                        restoredEntry = restoredTimerEntry,
                        orderedEntries = restoredEntries,
                        capturedStage = outcome.removedTimerStage,
                        isActiveLogTab = isActiveLogTab,
                        defaultTransitionSeconds = defaultTransitionSeconds
                    )
                    if (updatedQueue != null) {
                        timerEngine.setQueuedStages(updatedQueue)
                    }
                }
                if (showRestoredFeedback) {
                    val titleText = resolveLegacyItemTitle(outcome.blockState, outcome.restoredIndex)
                    scope.launch {
                        snackbar.currentSnackbarData?.dismiss()
                        snackbar.showSnackbar(
                            message = context.getString(R.string.workout_item_restored, titleText),
                            duration = SnackbarDuration.Short
                        )
                    }
                }
            }

            is WorkoutItemRestoreOutcome.DuplicateSavedComplex -> {
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    snackbar.showSnackbar(
                        message = context.getString(R.string.workout_item_already_present, outcome.displayTitle),
                        duration = SnackbarDuration.Short
                    )
                }
            }

            WorkoutItemRestoreOutcome.NotFound -> Unit
        }
    }

    val handleRemoveSimplifiedItem: (Int) -> Unit = { index ->
        val target = loadedAvailableBlocks.getOrNull(index)
        if (target != null) {
            val timerRemoval = WorkoutTimerQueueBuilder.syncQueuedStagesForWorkoutRemoval(
                snapshot = timerEngine.snapshot.value,
                removedBlockKey = target.uiKey
            )
            if (timerRemoval != null) {
                timerEngine.setQueuedStages(timerRemoval.first)
            }
            val entry = removeSimplifiedWorkoutItem(
                loadedBlocks = loadedAvailableBlocks,
                recentlyRemoved = recentlyRemovedItems,
                index = index,
                removedTimerStage = timerRemoval?.second
            )
            blockCardBounds.remove(target.uiKey)
            if (entry != null) {
                scope.launch {
                    val undone = snackbar.showUndoSnackbar(
                        message = context.getString(R.string.workout_item_removed, entry.displayTitle),
                        actionLabel = context.getString(R.string.workout_action_undo)
                    )
                    if (undone) {
                        handleRestoreRemovedItem(entry.removalId, false)
                    }
                }
            }
        }
    }

    val handleMoveLegacyItem: (Int, Int) -> Unit = { legacyIndex, delta ->
        if (canMoveStandaloneLegacyBlock(blocks, legacyIndex, delta)) {
            val moved = moveWorkoutItemByDelta(blocks, legacyIndex, delta)
            if (moved != null) {
                blockCardBounds.clear()
                pendingScrollTargetKey = "legacy_${moved.second}"
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                syncTimerForCurrentOrder()
            }
        }
    }

    val handleRemoveLegacyItem: (Int, String) -> Unit = { legacyIndex, legacyBlockKey ->
        val target = blocks.getOrNull(legacyIndex)
        if (target != null) {
            val timerRemoval = if (legacyBlockKey.isNotBlank() && ownsLiveTimerQueue()) {
                WorkoutTimerQueueBuilder.syncQueuedStagesForWorkoutRemoval(
                    snapshot = timerEngine.snapshot.value,
                    removedBlockKey = legacyBlockKey
                )
            } else {
                null
            }
            if (timerRemoval != null) {
                timerEngine.setQueuedStages(timerRemoval.first)
            }
            val preservedSnap = unresolvedLegacyRefs.remove(target)
            val entry = removeLegacyWorkoutItem(
                legacyBlocks = blocks,
                recentlyRemoved = recentlyRemovedItems,
                index = legacyIndex,
                preservedLegacySnapshot = preservedSnap,
                removedTimerStage = timerRemoval?.second
            )
            blockCardBounds.remove("legacy_$legacyIndex")
            if (entry != null) {
                scope.launch {
                    val undone = snackbar.showUndoSnackbar(
                        message = context.getString(R.string.workout_item_removed, entry.displayTitle),
                        actionLabel = context.getString(R.string.workout_action_undo)
                    )
                    if (undone) {
                        handleRestoreRemovedItem(entry.removalId, false)
                    }
                }
            }
        }
    }

    if (showReorderSheet && loadedAvailableBlocks.size >= 2) {
        ReorderWorkoutItemsSheet(
            items = loadedAvailableBlocks.toList(),
            onDismiss = { showReorderSheet = false },
            onApplyOrder = { orderedUiKeys ->
                showReorderSheet = false
                handleApplyReorder(orderedUiKeys)
            }
        )
    }

    if (showRecentlyRemovedSheet && recentlyRemovedItems.isNotEmpty()) {
        RecentlyRemovedItemsSheet(
            entries = recentlyRemovedItems.toList(),
            onDismiss = { showRecentlyRemovedSheet = false },
            onRestore = { removalId ->
                handleRestoreRemovedItem(removalId, true)
                if (recentlyRemovedItems.isEmpty()) {
                    showRecentlyRemovedSheet = false
                }
            },
            onClearAll = {
                recentlyRemovedItems.clear()
                showRecentlyRemovedSheet = false
            }
        )
    }

    val openTimerQueueForIndex: (Int) -> Unit = { entryIndex ->
        val entry = sessionTimerEntries.getOrNull(entryIndex)
        if (entry != null) {
            if (isTimerActive && timerSnapshot.phase != TimerPhase.FINISHED) {
                val sameActiveBlock = (timerSnapshot.activeConfig.sourceBlockKey != null &&
                    timerSnapshot.activeConfig.sourceBlockKey == entry.blockKey) ||
                    (timerSnapshot.activeConfig.sourceBlockKey == null &&
                        timerSnapshot.workoutLabel.isNotBlank() &&
                        timerSnapshot.workoutLabel == entry.title)
                if (sameActiveBlock) {
                    showTimerSheet = true
                } else {
                    pendingRebuildAnchorIndex = entryIndex
                    showConflictDialog = true
                }
            } else {
                if (timerSnapshot.phase == TimerPhase.FINISHED) {
                    timerEngine.stopAndClearAll()
                }
                timerSheetAnchorIndex = entryIndex
                timerSheetAnchor = TimerQueueAnchor.Block(entryIndex)
                showTimerSheet = true
            }
        }
    }

    val openTimerFromTopBar: () -> Unit = {
        if (sessionTimerEntries.isNotEmpty()) {
            if (isTimerActive && timerSnapshot.phase != TimerPhase.FINISHED) {
                showTimerSheet = true
            } else {
                if (timerSnapshot.phase == TimerPhase.FINISHED) {
                    timerEngine.stopAndClearAll()
                }
                timerSheetAnchorIndex = 0
                timerSheetAnchor = WorkoutTimerQueueBuilder.resolveDefaultAnchor(
                    showWarmupOption = allowWarmupOption,
                    warmupDefaults = warmupDefaults
                )
                showTimerSheet = true
            }
        } else {
            onOpenTimer?.invoke()
        }
    }

    val markIsometricCardDone: (
        LoadedAvailableBlockState,
        LoadedAvailableBlockExerciseState,
        Exercise
    ) -> Unit = { availState, firstExState, isoExercise ->
        firstExState.isIsometric = true
        val logId = viewModel.logIsometric(
            exerciseId = isoExercise.id,
            sourceType = com.fractanomics.crosstraining.data.model.IsometricLogSource.ROUTINE,
            routineId = availState.sourceDailyRoutineId,
            completedAtMillis = if (isEditMode) {
                date.atTime(java.time.LocalTime.NOON)
                    .atZone(java.time.ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            } else {
                System.currentTimeMillis()
            },
            onError = {
                scope.launch {
                    snackbar.showSnackbar("Couldn't save log. Tap to retry.")
                }
            }
        )
        firstExState.rawIsCompleted = true
        firstExState.weights.clear()
        firstExState.repsInputs.clear()
        firstExState.metricInputs.clear()
        availState.rawIsCompleted = true
        availState.mutationCount += 1
        val nowStr = java.time.LocalTime.now()
            .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
        scope.launch {
            val undone = snackbar.showUndoSnackbar("Logged ${isoExercise.name} · $nowStr")
            if (undone) {
                viewModel.softDeleteIsometricLog(logId)
            }
        }
    }

    val openIsometricTimerForCard: (
        LoadedAvailableBlockState,
        Exercise,
        Int,
        Int
    ) -> Unit = { availState, isoExercise, workSec, restSec ->
        val prefilled = com.fractanomics.crosstraining.ui.timer.WorkoutTimerConfig(
            mode = com.fractanomics.crosstraining.ui.timer.TimerMode.TABATA,
            workSeconds = workSec,
            restSeconds = restSec,
            totalRounds = if (isoExercise.category == ExerciseCategory.FOOT_REHAB) {
                com.fractanomics.crosstraining.data.FootRehabCatalog.DEFAULT_TIMER_ROUNDS
            } else {
                com.fractanomics.crosstraining.data.IsometricCatalog.DEFAULT_TIMER_ROUNDS
            },
            prepCountdownSeconds = 5,
            soundEnabled = false,
            vibrationEnabled = false,
            workoutLabel = isoExercise.name
        )
        if (isTimerActive && timerSnapshot.phase != TimerPhase.FINISHED) {
            // The conflict dialog rebuilds the session queue (not the isometric preset), so the
            // isometric "Log Done" context is intentionally not set here to avoid a stale
            // FINISHED banner if the user keeps the running timer.
            val entryIdx = sessionTimerEntries.indexOfFirst { it.blockKey == availState.uiKey }
            if (entryIdx >= 0) {
                pendingRebuildAnchorIndex = entryIdx
                showConflictDialog = true
            }
        } else {
            viewModel.setActiveIsometricTimerContext(
                com.fractanomics.crosstraining.ui.ActiveIsometricTimerContext(
                    exerciseId = isoExercise.id,
                    exerciseName = isoExercise.name,
                    sourceType = com.fractanomics.crosstraining.data.model.IsometricLogSource.ROUTINE,
                    routineId = availState.sourceDailyRoutineId
                )
            )
            if (timerSnapshot.phase == TimerPhase.FINISHED) {
                timerEngine.stopAndClearAll()
            }
            timerEngine.configureQueue(prefilled, emptyList())
            showTimerSheet = true
        }
    }

    val selectedIsoCardState = remember(selectedIsometricCardUiKey, loadedAvailableBlocks) {
        selectedIsometricCardUiKey?.let { key -> loadedAvailableBlocks.firstOrNull { it.uiKey == key } }
    }
    val selectedIsoExState = selectedIsoCardState?.exerciseSections?.firstOrNull()
    val selectedIsoExercise = remember(selectedIsoExState?.exerciseId, exercises) {
        selectedIsoExState?.exerciseId?.let { id -> exercises.firstOrNull { it.id == id } }
    }
    if (selectedIsoCardState != null && selectedIsoExState != null && selectedIsoExercise != null) {
        val routineNamesById = remember(dailyRoutines) {
            dailyRoutines.associate { it.id to it.title }
        }
        if (selectedIsoExercise.category == ExerciseCategory.FOOT_REHAB) {
        FootRehabDetailSheet(
            exercise = selectedIsoExercise,
            logs = isometricLogs,
            routineNamesById = routineNamesById,
            onDismiss = { selectedIsometricCardUiKey = null },
            onLogDone = {
                markIsometricCardDone(selectedIsoCardState, selectedIsoExState, selectedIsoExercise)
            },
            onDeleteLog = { log ->
                viewModel.softDeleteIsometricLog(log.id)
                scope.launch {
                    val undone = snackbar.showUndoSnackbar("Removed foot strength log")
                    if (undone) viewModel.restoreIsometricLog(log.id)
                }
            },
            onStartTimer = { workSec, restSec ->
                selectedIsometricCardUiKey = null
                openIsometricTimerForCard(selectedIsoCardState, selectedIsoExercise, workSec, restSec)
            }
        )
        } else {
        IsometricDetailSheet(
            exercise = selectedIsoExercise,
            logs = isometricLogs,
            routineNamesById = routineNamesById,
            onDismiss = { selectedIsometricCardUiKey = null },
            onLogDone = {
                markIsometricCardDone(selectedIsoCardState, selectedIsoExState, selectedIsoExercise)
            },
            onDeleteLog = { log ->
                viewModel.softDeleteIsometricLog(log.id)
                scope.launch {
                    val undone = snackbar.showUndoSnackbar("Removed isometric log")
                    if (undone) viewModel.restoreIsometricLog(log.id)
                }
            },
            onStartTimer = { workSec, restSec ->
                selectedIsometricCardUiKey = null
                openIsometricTimerForCard(selectedIsoCardState, selectedIsoExercise, workSec, restSec)
            }
        )
        }
    }

    val conflictTargetEntry = pendingRebuildAnchorIndex?.let { sessionTimerEntries.getOrNull(it) }
    if (showConflictDialog && conflictTargetEntry != null) {
        AlertDialog(
            onDismissRequest = {
                showConflictDialog = false
                pendingRebuildAnchorIndex = null
            },
            title = { Text("Replace active timer?") },
            text = {
                Text(
                    "A timer is currently running (${timerSnapshot.workoutLabel.ifBlank { timerSnapshot.mode.label }}). " +
                        "Rebuild the workout queue starting from '${conflictTargetEntry.title}'?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val targetIndex = pendingRebuildAnchorIndex
                        showConflictDialog = false
                        pendingRebuildAnchorIndex = null
                        if (targetIndex != null) {
                            val built = WorkoutTimerQueueBuilder.buildFromAnchor(
                                entries = sessionTimerEntries,
                                anchorIndex = targetIndex,
                                baseConfig = timerEngine.currentConfig.copy(
                                    soundEnabled = false,
                                    vibrationEnabled = false
                                ),
                                defaultTransitionSeconds = defaultTransitionSeconds
                            )
                            if (built != null) {
                                timerEngine.replaceTimerQueue(
                                    built.startingConfig.copy(origin = timerOrigin),
                                    built.queuedStages.map { it.copy(config = it.config.copy(origin = timerOrigin)) }
                                )
                                requestNotificationPermissionAndStartService()
                                showTimerSheet = true
                            }
                        }
                    }
                ) {
                    Text("Rebuild Queue", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showConflictDialog = false
                        pendingRebuildAnchorIndex = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showTimerSheet) {
        InSessionTimerSheet(
            timerOrigin = timerOrigin,
            timerEngine = timerEngine,
            onDismiss = { showTimerSheet = false },
            sessionBlocks = sessionTimerEntries,
            initialAnchorIndex = timerSheetAnchorIndex,
            showWarmupOption = allowWarmupOption,
            initialAnchor = timerSheetAnchor,
            warmupDefaults = warmupDefaults,
            onSaveWarmupDefaults = { viewModel.setWorkoutWarmupDefaults(it) },
            onResetWarmupDefaults = { viewModel.resetWorkoutWarmupDefaults() },
            defaultTransitionSeconds = defaultTransitionSeconds,
            onSaveDefaultTransitionSeconds = { viewModel.setDefaultTransitionSeconds(it) },
            onResetDefaultTransitionSeconds = { viewModel.resetDefaultTransitionSeconds() },
            onStartService = requestNotificationPermissionAndStartService,
            lastRoutineDurationSeconds = lastRoutineDurationSeconds,
            activeSessionTimingFlow = activeTimingFlowForTimer
        )
    }

    if (showDailyCheckInSheet) {
        val isScheduledFast = currentCycle?.let {
            FatLossAnalytics.isScheduledFastDay(date, it.fastDaysOfWeek)
        } ?: false
        val isScheduledRest = currentCycle?.let {
            FatLossAnalytics.isScheduledRestDay(date, it.restDaysOfWeek)
        } ?: false

        DailyCheckInBottomSheet(
            date = date,
            dailyLog = dailyLogs.firstOrNull { it.date == date },
            isScheduledFastDay = isScheduledFast,
            isScheduledRestDay = isScheduledRest,
            onDismiss = { showDailyCheckInSheet = false },
            onSave = {
                viewModel.saveDailyLog(it)
                showDailyCheckInSheet = false
            },
            onDelete = { deleteDate ->
                val deletedBackup = dailyLogs.firstOrNull { it.date == deleteDate && it.deletedAtMillis == null }
                viewModel.deleteDailyLog(deleteDate)
                showDailyCheckInSheet = false
                if (deletedBackup != null) {
                    scope.launch {
                        val undone = snackbar.showUndoSnackbar("Check-in deleted")
                        if (undone) {
                            viewModel.saveDailyLog(
                                deletedBackup.copy(
                                    updatedAtMillis = System.currentTimeMillis(),
                                    deletedAtMillis = null
                                )
                            )
                        }
                    }
                }
            }
        )
    }

    androidx.compose.runtime.CompositionLocalProvider(
        com.fractanomics.crosstraining.ui.components.LocalBodyWeightKgResolver provides { _ ->
            com.fractanomics.crosstraining.data.analytics.BodyweightLoadAnalytics
                .resolveBodyWeightKgForDate(date, weightEntries)
                .toDouble()
        },
        com.fractanomics.crosstraining.ui.components.LocalSaveTodayWeighIn provides { bwKg ->
            viewModel.saveWeightEntry(weightKg = bwKg, date = LocalDate.now())
        },
        com.fractanomics.crosstraining.ui.components.LocalActiveWeightUnit provides weightUnit
    ) {
    Scaffold(
        modifier = Modifier.padding(bottom = outerPadding.calculateBottomPadding()),
        topBar = {
            TopAppBar(
                title = { Text(screenTitle, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(
                            onClick = {
                                if (isEditMode && isDirty) {
                                    showDiscardChangesDialog = true
                                } else {
                                    onBack()
                                }
                            }
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    } else if (onOpenDrawer != null) {
                        IconButton(onClick = onOpenDrawer) {
                            Icon(Icons.Filled.Menu, contentDescription = "Open Menu")
                        }
                    }
                },
                actions = {
                    if (isEditMode) {
                        TextButton(
                            onClick = { topBarSaveRequested = true },
                            enabled = isDirty,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Save", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        IconButton(
                            onClick = { showWorkoutAssistantSheet = true }
                        ) {
                            Icon(
                                Icons.Filled.ContentPaste,
                                contentDescription = "Paste Workout Notes",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { showQuickAddDialog = true }) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = "AI Quick Add / Parse", tint = MaterialTheme.colorScheme.primary)
                        }
                        if (onOpenTimer != null || sessionTimerEntries.isNotEmpty()) {
                            IconButton(onClick = openTimerFromTopBar) {
                                Icon(Icons.Filled.Timer, contentDescription = "Workout Timer Queue")
                            }
                        }
                    }
                    val showOverflow = (isActiveLogTab && isCurrentDraftActive) ||
                        loadedAvailableBlocks.size >= 2 ||
                        recentlyRemovedItems.isNotEmpty()
                    if (showOverflow) {
                        Box {
                            IconButton(onClick = { showOverflowMenu = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "Workout options")
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                if (loadedAvailableBlocks.size >= 2) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.workout_reorder_menu)) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.SwapVert,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            showReorderSheet = true
                                        }
                                    )
                                }
                                if (recentlyRemovedItems.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = stringResource(
                                                    R.string.workout_recently_removed_menu,
                                                    recentlyRemovedItems.size
                                                )
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.Restore,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            showRecentlyRemovedSheet = true
                                        }
                                    )
                                }
                                if (isActiveLogTab && isCurrentDraftActive) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "Discard workout",
                                                color = MaterialTheme.colorScheme.error,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Filled.DeleteOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            showDiscardActiveDraftDialog = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (isActiveLogTab && isTimerActive) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    InSessionTimerBar(
                        timerEngine = timerEngine,
                        onExpand = { showTimerSheet = true },
                        onStartService = requestNotificationPermissionAndStartService,
                        lastRoutineDurationSeconds = lastRoutineDurationSeconds,
                        activeSessionTimingFlow = activeTimingFlowForTimer
                    )
                }
            }
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .padding(pad)
                .imePadding()
                .onGloballyPositioned { viewportHeightPx = it.size.height }
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isActiveLogTab && isCurrentDraftActive && date.isBefore(LocalDate.now()) && !staleBannerDismissed) {
                val staleTextColor = if (isAppDarkTheme()) OchreOnContainerDark else OchreOnContainerLight
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.outlinedCardColors(
                        containerColor = resolveTransitionContainerColor()
                    ),
                    border = BorderStroke(1.dp, resolveTransitionAccentColor())
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                tint = staleTextColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Resumed draft from ${date.formatShort()}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = staleTextColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val today = LocalDate.now()
                                    date = today
                                    staleBannerDismissed = true
                                    onFlushDraft?.invoke(
                                        buildCurrentDraftSnapshot().copy(dateEpochDay = today.toEpochDay())
                                    )
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Use Today", fontWeight = FontWeight.SemiBold)
                            }
                            TextButton(
                                onClick = { showDiscardActiveDraftDialog = true },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Discard", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
            if (isActiveLogTab) {
                val todayScheduleState = remember(date, activeCycle, cycleScheduleEntries, dailyRoutines, sessions) {
                    com.fractanomics.crosstraining.domain.TrainingScheduleResolver.resolve(
                        date = date,
                        activeCycle = activeCycle,
                        scheduleEntries = cycleScheduleEntries,
                        dailyRoutines = dailyRoutines,
                        sessionsForDate = sessions.filter { it.session.date == date }
                    )
                }
                com.fractanomics.crosstraining.ui.components.TodayScheduleCard(
                    date = date,
                    state = todayScheduleState,
                    onStartRoutine = { routine ->
                        if (hasExistingDraftContent()) {
                            pendingRoutineConflict = routine
                        } else {
                            applyLoadedDailyRoutine(routine)
                        }
                    },
                    onNavigateToCycles = onNavigateToCycles
                )
            }
            // Compact Session Header Strip (Cycle, Date & Routine Loader)
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Date picker in 45% width
                        DateField(
                            label = "Date",
                            date = date,
                            onDateChange = { newDate ->
                                date = newDate
                                if (!isEditMode) {
                                    val resolvedBw = viewModel.resolveBodyWeightKgForDate(newDate)
                                    loadedAvailableBlocks.forEach { blk ->
                                        blk.exerciseSections.forEach { sec ->
                                            if (sec.usesBodyWeight && !sec.isBodyWeightOverridden) {
                                                sec.bodyWeightKgSnapshot = resolvedBw
                                            }
                                        }
                                    }
                                    blocks.forEach { blk ->
                                        if (blk.exercise?.usesBodyWeight == true && !blk.isBodyWeightOverridden) {
                                            blk.bodyWeightKgSnapshot = resolvedBw
                                            blk.sets.forEach { it.bodyWeightKgSnapshot = resolvedBw }
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )

                        // Cycle Selector in 55% width
                        Dropdown(
                            label = "Cycle",
                            options = cycles,
                            selected = cycles.firstOrNull { it.id == effectiveCycleId },
                            labelOf = { it.name + if (it.isActive) " (active)" else "" },
                            onSelect = { selectedCycleId = it.id },
                            placeholder = "No cycle",
                            modifier = Modifier.weight(1.2f)
                        )
                    }

                    // Daily Routine quick loader & Title toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { showLoadRoutineSheet = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ListAlt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (loadedRoutineId != null && loadedRoutineTitle.isNotBlank()) {
                                    "Routine: $loadedRoutineTitle"
                                } else {
                                    "Load Daily Routine"
                                },
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (loadedRoutineId != null) {
                            IconButton(
                                onClick = {
                                    reassignSessionDailyRoutine(null, loadedAvailableBlocks, blocks)
                                    loadedRoutineId = null
                                    loadedRoutineTitle = ""
                                    initialRoutineSignature = ""
                                    syncRoutineTemplateChecked = false
                                    if (isEditMode) simplifiedStructuralDirty = true
                                }
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Clear loaded Daily Routine banner"
                                )
                            }
                        }

                        TextButton(
                            onClick = { showSessionMeta = !showSessionMeta },
                            modifier = Modifier.padding(start = 2.dp)
                        ) {
                            Icon(
                                if (showSessionMeta) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (showSessionMeta) "Hide Details" else "Title & Notes",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    val distinctBlockRoutineIds = (
                        loadedAvailableBlocks.mapNotNull { it.sourceDailyRoutineId } +
                            blocks.filter { !it.isBlankLegacyPlaceholder() }.mapNotNull { it.dailyRoutineId }
                        ).distinct()
                    if (dailyRoutines.isNotEmpty() || loadedRoutineId != null || distinctBlockRoutineIds.isNotEmpty()) {
                        val trackedUnderLabel = when {
                            loadedRoutineId != null -> {
                                loadedRoutineTitle.ifBlank {
                                    dailyRoutines.firstOrNull { it.id == loadedRoutineId }?.title
                                        ?: "Routine #$loadedRoutineId"
                                }
                            }
                            distinctBlockRoutineIds.size == 1 -> {
                                val onlyId = distinctBlockRoutineIds.first()
                                loadedAvailableBlocks.firstOrNull {
                                    it.sourceDailyRoutineId == onlyId && it.sourceDailyRoutineTitle.isNotBlank()
                                }?.sourceDailyRoutineTitle
                                    ?: dailyRoutines.firstOrNull { it.id == onlyId }?.title
                                    ?: "Routine #$onlyId"
                            }
                            distinctBlockRoutineIds.size > 1 -> "${distinctBlockRoutineIds.size} routines (per-item)"
                            else -> "None (Custom workout)"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Tracked under: $trackedUnderLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { showLinkRoutineSheet = true },
                                modifier = Modifier.heightIn(min = 48.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("Change", maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    AnimatedVisibility(visible = showSessionMeta) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text("Session title (optional)") },
                                singleLine = true,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = notes,
                                onValueChange = { notes = it },
                                label = { Text("Session notes / feeling / PR notes") },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // Session Timing Card (above Daily Check-In Card)
            if (isActiveLogTab) {
                LogSessionTimingCard(
                    viewModel = viewModel,
                    timerEngine = timerEngine,
                    onStartTimer = {
                        if (sessionTimerEntries.isNotEmpty()) openTimerFromTopBar()
                        else showTimerSheet = true
                    },
                    onEdit = {
                        pendingSaveAfterTimeEdit = false
                        showTimeEditDialog = true
                    }
                )
            } else {
                SessionTimingSummaryCard(
                    timing = editedTiming,
                    isTimerRunning = false,
                    showStartTimer = false,
                    onStartTimer = {},
                    onEdit = {
                        pendingSaveAfterTimeEdit = false
                        showTimeEditDialog = true
                    },
                    onClear = {
                        editedTiming = SessionTimingData()
                        editedTimingRawJson = null
                    },
                    corruptBreakdown = SessionTimingCodec.isCorrupt(editedTimingRawJson),
                    emptySubtitle = if (isEditMode) {
                        "Untimed session \u00B7 tap Add time"
                    } else {
                        "Copied workout starts untimed"
                    }
                )
            }

            // Daily Check-In Card (Fasting adherence & Nutrition)
            val isScheduledFast = currentCycle?.let {
                FatLossAnalytics.isScheduledFastDay(date, it.fastDaysOfWeek)
            } ?: false
            val isScheduledRest = currentCycle?.let {
                FatLossAnalytics.isScheduledRestDay(date, it.restDaysOfWeek)
            } ?: false

            DailyCheckInCard(
                date = date,
                dailyLog = dailyLogs.firstOrNull { it.date == date },
                isScheduledFastDay = isScheduledFast,
                isScheduledRestDay = isScheduledRest,
                onSaveDailyLog = { viewModel.saveDailyLog(it) },
                onOpenFullCheckIn = { showDailyCheckInSheet = true }
            )

            val activeTimerBlockKey = if (isTimerActive &&
                timerSnapshot.phase != TimerPhase.FINISHED &&
                timerSnapshot.phase != TimerPhase.TRANSITION
            ) {
                timerSnapshot.activeConfig.sourceBlockKey
            } else {
                null
            }
            val upNextTimerBlockKey = if (timerSnapshot.phase == TimerPhase.TRANSITION) {
                timerSnapshot.queuedNextStage?.config?.sourceBlockKey
            } else {
                null
            }
            val workoutBlockKeys = remember(sessionTimerEntries) {
                sessionTimerEntries.mapTo(HashSet()) { it.blockKey }
            }
            val isMainWorkoutTimerActive = WorkoutTimerQueueBuilder.isTimerQueueLinkedToWorkout(
                snapshot = timerSnapshot,
                workoutBlockKeys = workoutBlockKeys
            )
            val timerEntriesByKey = remember(sessionTimerEntries) {
                sessionTimerEntries.associateBy { it.blockKey }
            }

            WorkoutOrderAndRecoveryBar(
                canReorder = loadedAvailableBlocks.size >= 2,
                removedCount = recentlyRemovedItems.size,
                onOpenReorder = { showReorderSheet = true },
                onOpenRecentlyRemoved = { showRecentlyRemovedSheet = true }
            )

            // Loaded Daily Routine / Block / Exercise Cards
            val showReorderControls = loadedAvailableBlocks.size > 1
            loadedAvailableBlocks.forEachIndexed { idx, availState ->
                key(availState.uiKey) {
                    val onRemoveItem: () -> Unit = {
                        val liveIdx = loadedAvailableBlocks.indexOfFirst { it.uiKey == availState.uiKey }
                        if (liveIdx >= 0) {
                            handleRemoveSimplifiedItem(liveIdx)
                        }
                    }
                    val onMoveItemUp: () -> Unit = {
                        val liveIdx = loadedAvailableBlocks.indexOfFirst { it.uiKey == availState.uiKey }
                        if (liveIdx > 0) {
                            handleMoveSimplifiedItem(liveIdx, -1)
                        }
                    }
                    val onMoveItemDown: () -> Unit = {
                        val liveIdx = loadedAvailableBlocks.indexOfFirst { it.uiKey == availState.uiKey }
                        if (liveIdx in 0 until loadedAvailableBlocks.lastIndex) {
                            handleMoveSimplifiedItem(liveIdx, 1)
                        }
                    }
                    val onTimerForItem: () -> Unit = {
                        val liveIdx = sessionTimerEntries.indexOfFirst { it.blockKey == availState.uiKey }
                        if (liveIdx >= 0) {
                            openTimerQueueForIndex(liveIdx)
                        }
                    }
                    val isCardTimerActive = activeTimerBlockKey == availState.uiKey
                    val isCardTimerUpNext = upNextTimerBlockKey == availState.uiKey
                    val onRemovePrSlot: (TrackedPrSlot) -> Unit = { slot ->
                        val removedSnapshot = availState.removeTrackedPrSlot(slot)
                        if (!isEditMode && availState.itemKind == SessionItemKind.BLOCK && availState.block.id > 0L) {
                            viewModel.updateAvailableBlockTrackedPrs(
                                availState.block.id,
                                availState.trackedPrSlots.toList()
                            )
                        }
                        if (removedSnapshot != null) {
                            scope.launch {
                                val undone = snackbar.showUndoSnackbar(
                                    message = "Removed ${slot.rmReps}RM ${slot.movementName}"
                                )
                                if (undone) {
                                    availState.restoreDismissedPr(removedSnapshot)
                                    if (!isEditMode && availState.itemKind == SessionItemKind.BLOCK && availState.block.id > 0L) {
                                        viewModel.updateAvailableBlockTrackedPrs(
                                            availState.block.id,
                                            availState.trackedPrSlots.toList()
                                        )
                                    }
                                }
                            }
                        }
                    }
                    val onCardUndoSnackbar: (String, () -> Unit) -> Unit = { msg, onUndo ->
                        scope.launch {
                            if (snackbar.showUndoSnackbar(msg)) {
                                onUndo()
                            }
                        }
                    }
                    val cardModifier = Modifier.onGloballyPositioned { coords ->
                        blockCardBounds[availState.uiKey] = CardLayoutBounds(
                            topPx = coords.positionInParent().y.roundToInt(),
                            heightPx = coords.size.height
                        )
                    }
                    if (availState.itemKind == SessionItemKind.EXERCISE) {
                        val firstExState = availState.exerciseSections.firstOrNull()
                        val resolvedIsoExercise = remember(firstExState?.exerciseId, exercises) {
                            firstExState?.exerciseId?.let { id ->
                                exercises.firstOrNull { it.id == id && it.category.isCompletionOnly }
                            }
                        }
                        if (resolvedIsoExercise != null && firstExState != null) {
                            firstExState.isIsometric = true
                            val todayIsoLogs = remember(isometricLogs, resolvedIsoExercise.id, date) {
                                val zoneId = java.time.ZoneId.systemDefault()
                                isometricLogs
                                    .filter { log ->
                                        log.deletedAtMillis == null &&
                                            log.exerciseId == resolvedIsoExercise.id &&
                                            java.time.Instant.ofEpochMilli(log.completedAtMillis)
                                                .atZone(zoneId).toLocalDate() == date
                                    }
                                    .sortedByDescending { it.completedAtMillis }
                            }
                            val lastTimeLabel = remember(todayIsoLogs) {
                                todayIsoLogs.firstOrNull()?.let { log ->
                                    java.time.Instant.ofEpochMilli(log.completedAtMillis)
                                        .atZone(java.time.ZoneId.systemDefault())
                                        .toLocalTime()
                                        .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
                                }
                            }
                            if (resolvedIsoExercise.category == ExerciseCategory.FOOT_REHAB) {
                            RoutineFootRehabCard(
                                exercise = resolvedIsoExercise,
                                sessionLogCount = todayIsoLogs.size,
                                lastLoggedTimeLabel = lastTimeLabel,
                                isCompleted = availState.rawIsCompleted && todayIsoLogs.isNotEmpty(),
                                onCardClick = { selectedIsometricCardUiKey = availState.uiKey },
                                onOpenTimer = { workSec, restSec ->
                                    openIsometricTimerForCard(availState, resolvedIsoExercise, workSec, restSec)
                                },
                                onMarkDone = {
                                    markIsometricCardDone(availState, firstExState, resolvedIsoExercise)
                                },
                                modifier = cardModifier
                            )
                            } else {
                            RoutineIsometricCard(
                                exercise = resolvedIsoExercise,
                                sessionLogCount = todayIsoLogs.size,
                                lastLoggedTimeLabel = lastTimeLabel,
                                isCompleted = availState.rawIsCompleted && todayIsoLogs.isNotEmpty(),
                                onCardClick = { selectedIsometricCardUiKey = availState.uiKey },
                                onOpenTimer = { workSec, restSec ->
                                    openIsometricTimerForCard(availState, resolvedIsoExercise, workSec, restSec)
                                },
                                onMarkDone = {
                                    markIsometricCardDone(availState, firstExState, resolvedIsoExercise)
                                },
                                modifier = cardModifier
                            )
                            }
                        } else {
                        val isCardWaveTimerOn = timerEntriesByKey[availState.uiKey]?.perRoundScheduleSource == TimerPerRoundSource.WAVE
                        SimplifiedExerciseLogCard(
                            blockState = availState,
                            exercises = exercises,
                            repMaxes = repMaxes,
                            weightUnit = weightUnit,
                            onRemoveBlock = onRemoveItem,
                            onLaunchTimer = onTimerForItem,
                            onOpenPrPicker = { activePrPickerForBlock = availState },
                            onRemoveTrackedPr = onRemovePrSlot,
                            itemNumber = idx + 1,
                            isTimerActive = isCardTimerActive,
                            isTimerUpNext = isCardTimerUpNext,
                            isWaveTimerOn = isCardWaveTimerOn,
                            isMainTimerActive = isMainWorkoutTimerActive,
                            showReorderControls = showReorderControls,
                            canMoveUp = idx > 0,
                            canMoveDown = idx < loadedAvailableBlocks.lastIndex,
                            onMoveUp = onMoveItemUp,
                            onMoveDown = onMoveItemDown,
                            onShowUndoSnackbar = onCardUndoSnackbar,
                            onOpenSwap = { activeSwapTargetBlock = availState },
                            onRevertToPrimary = { handleApplySwapSelection(availState, SwapOptionSelection.RevertToPrimary) },
                            modifier = cardModifier
                        )
                        }
                    } else {
                        SimplifiedBlockLogCard(
                            blockState = availState,
                            exercises = exercises,
                            repMaxes = repMaxes,
                            weightUnit = weightUnit,
                            onRemoveBlock = onRemoveItem,
                            onLaunchTimer = onTimerForItem,
                            onOpenPrPicker = { activePrPickerForBlock = availState },
                            onRemoveTrackedPr = onRemovePrSlot,
                            itemNumber = idx + 1,
                            isTimerActive = isCardTimerActive,
                            isTimerUpNext = isCardTimerUpNext,
                            showReorderControls = showReorderControls,
                            canMoveUp = idx > 0,
                            canMoveDown = idx < loadedAvailableBlocks.lastIndex,
                            onMoveUp = onMoveItemUp,
                            onMoveDown = onMoveItemDown,
                            onShowUndoSnackbar = onCardUndoSnackbar,
                            onOpenSwap = { activeSwapTargetBlock = availState },
                            onRevertToPrimary = { handleApplySwapSelection(availState, SwapOptionSelection.RevertToPrimary) },
                            modifier = cardModifier
                        )
                    }
                }
            }

            // Legacy / ad-hoc Blocks List (suppress blank placeholder table on clean Log Session)
            val showLegacyBlocks = blocks.any { !it.isBlankLegacyPlaceholder() }
            val editorItems = if (showLegacyBlocks) groupEditorBlocks(blocks) else emptyList()
            var prevSection: String? = null
            editorItems.forEach { item ->
                val currentSection = when (item) {
                    is EditorBlockItem.Standalone -> item.block.section.trim()
                    is EditorBlockItem.SubBlockGroup -> item.items.first().second.section.trim()
                }

                if (currentSection.isNotBlank() && currentSection != prevSection) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = if (prevSection != null) 8.dp else 0.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = currentSection,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
                prevSection = currentSection

                when (item) {
                    is EditorBlockItem.Standalone -> {
                        val legacyKey = "legacy_${item.index}"
                        key(System.identityHashCode(item.block)) {
                            CompactBlockEditor(
                                index = item.index,
                                block = item.block,
                                blocks = blocks,
                                exercises = exercises,
                                routines = routines,
                                isEditMode = isEditMode,
                                canRemove = canRemoveResidualLegacyBlock(loadedAvailableBlocks.size, blocks.size),
                                weightUnit = weightUnit,
                                onRemove = {
                                    val liveIdx = blocks.indexOf(item.block).takeIf { it >= 0 } ?: item.index
                                    handleRemoveLegacyItem(liveIdx, legacyKey)
                                },
                                onLaunchTimer = {
                                    val entryIdx = sessionTimerEntries.indexOfFirst { it.blockKey == legacyKey }
                                    if (entryIdx >= 0) {
                                        openTimerQueueForIndex(entryIdx)
                                    }
                                },
                                showReorderControls = blocks.count { !it.isBlankLegacyPlaceholder() } > 1 &&
                                    (canMoveStandaloneLegacyBlock(blocks, item.index, -1) ||
                                        canMoveStandaloneLegacyBlock(blocks, item.index, 1)),
                                canMoveUp = canMoveStandaloneLegacyBlock(blocks, item.index, -1),
                                canMoveDown = canMoveStandaloneLegacyBlock(blocks, item.index, 1),
                                onMoveUp = {
                                    val liveIdx = blocks.indexOf(item.block).takeIf { it >= 0 } ?: item.index
                                    handleMoveLegacyItem(liveIdx, -1)
                                },
                                onMoveDown = {
                                    val liveIdx = blocks.indexOf(item.block).takeIf { it >= 0 } ?: item.index
                                    handleMoveLegacyItem(liveIdx, 1)
                                },
                                onShowUndoSnackbar = { msg, onUndo ->
                                    scope.launch {
                                        if (snackbar.showUndoSnackbar(msg)) {
                                            onUndo()
                                        }
                                    }
                                },
                                modifier = Modifier.onGloballyPositioned { coords ->
                                    blockCardBounds[legacyKey] = CardLayoutBounds(
                                        topPx = coords.positionInParent().y.roundToInt(),
                                        heightPx = coords.size.height
                                    )
                                }
                            )
                        }
                    }
                    is EditorBlockItem.SubBlockGroup -> {
                        val groupKey = "legacy_${item.items.first().first}"
                        OutlinedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { coords ->
                                    blockCardBounds[groupKey] = CardLayoutBounds(
                                        topPx = coords.positionInParent().y.roundToInt(),
                                        heightPx = coords.size.height
                                    )
                                },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.outlinedCardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                            ),
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Sub-Block Header Row: Title, Format Badge, Round Counter
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f, fill = false)
                                    ) {
                                        Icon(
                                            Icons.Filled.ViewAgenda,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = item.subBlockName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        val launchSubBlockTimer = {
                                            val subBlockKey = legacyEditorItemBlockKey(item)
                                            val entryIdx = sessionTimerEntries.indexOfFirst { it.blockKey == subBlockKey }
                                            if (entryIdx >= 0) {
                                                openTimerQueueForIndex(entryIdx)
                                            }
                                        }

                                        if (item.format.isNotBlank()) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                shape = RoundedCornerShape(6.dp),
                                                modifier = Modifier.clickable(onClick = launchSubBlockTimer)
                                            ) {
                                                Text(
                                                    text = item.format,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }

                                        val rounds = item.totalRounds
                                        Surface(
                                            color = MaterialTheme.colorScheme.tertiaryContainer,
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.clickable(onClick = launchSubBlockTimer)
                                        ) {
                                            Text(
                                                text = "$rounds ${if (rounds == 1) "Round" else "Rounds"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }

                                        // Sub-Block Timer Launcher Button
                                        IconButton(
                                            onClick = launchSubBlockTimer,
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                Icons.Filled.Timer,
                                                contentDescription = "Start timer for ${item.subBlockName}",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                // Conditionally render SubBlockInlineTimer when active for this sub-block
                                if (timerSnapshot.workoutLabel == item.subBlockName && timerSnapshot.phase != TimerPhase.IDLE) {
                                    SubBlockInlineTimer(
                                        timerEngine = timerEngine,
                                        onStartService = requestNotificationPermissionAndStartService
                                    )
                                }

                                // Child blocks rendered inside container
                                item.items.forEach { (childIndex, childBlock) ->
                                    key(System.identityHashCode(childBlock)) {
                                        CompactBlockEditor(
                                            index = childIndex,
                                            block = childBlock,
                                            blocks = blocks,
                                            exercises = exercises,
                                            routines = routines,
                                            isEditMode = isEditMode,
                                            canRemove = canRemoveResidualLegacyBlock(loadedAvailableBlocks.size, blocks.size),
                                            weightUnit = weightUnit,
                                            onRemove = {
                                                val liveIdx = blocks.indexOf(childBlock).takeIf { it >= 0 } ?: childIndex
                                                val timerKey = if (item.items.size <= 1) {
                                                    legacyEditorItemBlockKey(item)
                                                } else {
                                                    ""
                                                }
                                                handleRemoveLegacyItem(liveIdx, timerKey)
                                            },
                                            onLaunchTimer = {
                                                val subBlockKey = legacyEditorItemBlockKey(item)
                                                val entryIdx = sessionTimerEntries.indexOfFirst { it.blockKey == subBlockKey }
                                                if (entryIdx >= 0) {
                                                    openTimerQueueForIndex(entryIdx)
                                                }
                                            },
                                            onShowUndoSnackbar = { msg, onUndo ->
                                                scope.launch {
                                                    if (snackbar.showUndoSnackbar(msg)) {
                                                        onUndo()
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Dual Add Complex + Add Exercise Action Row + Quick Parse
            val actionFontScale = LocalDensity.current.fontScale
            val addComplexAction: @Composable (Modifier) -> Unit = { btnMod ->
                OutlinedButton(
                    onClick = { activeAddBlockSheetMode = AddBlockSheetOpenMode.SMART_DEFAULT },
                    modifier = btnMod.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Complex", maxLines = 1, softWrap = false)
                }
            }
            val addExerciseAction: @Composable (Modifier) -> Unit = { btnMod ->
                OutlinedButton(
                    onClick = { showAddExerciseSheet = true },
                    modifier = btnMod.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Exercise", maxLines = 1, softWrap = false)
                }
            }
            if (shouldStackCompactActions(actionFontScale)) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    addComplexAction(Modifier.fillMaxWidth())
                    addExerciseAction(Modifier.fillMaxWidth())
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    addComplexAction(Modifier.weight(1f))
                    addExerciseAction(Modifier.weight(1f))
                }
            }

            OutlinedButton(
                onClick = { showQuickAddDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Quick Parse Workout")
            }

            val activeLoadedRoutine = dailyRoutines.firstOrNull { it.id == loadedRoutineId }
            val derivedRoutineItems = if (activeLoadedRoutine != null) {
                deriveRoutineItemsFromSessionStates(loadedAvailableBlocks)
            } else {
                null
            }
            val syncTargetItems = derivedRoutineItems?.takeIf { it.isNotEmpty() }
            val syncTargetRoutine = if (
                activeLoadedRoutine != null &&
                syncTargetItems != null &&
                hasStructuralDiffFromRoutine(initialRoutineSignature, loadedAvailableBlocks)
            ) {
                activeLoadedRoutine
            } else {
                null
            }

            if (syncTargetRoutine != null) {
                OutlinedCard(
                    onClick = { syncRoutineTemplateChecked = !syncRoutineTemplateChecked },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = syncRoutineTemplateChecked,
                            onCheckedChange = { syncRoutineTemplateChecked = it }
                        )
                        Text(
                            text = "Also update \"${syncTargetRoutine.title}\" routine template",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Primary Save Action
            val availableNewPrCount = loadedAvailableBlocks.sumOf { b ->
                b.evaluatePrChips(exercises, repMaxes).count { (_, chip) -> chip.isNewPr && chip.movementId > 0L }
            }
            val legacyNewPrCount = blocks.count { blk ->
                blk.recordRm &&
                    (blk.rmWeight.replace(',', '.').toDoubleOrNull() ?: 0.0) > 0.0
            }
            val totalNewPrCount = availableNewPrCount + legacyNewPrCount
            val dynamicSaveLabel = if (totalNewPrCount > 0) {
                "$saveLabel ($totalNewPrCount New PR${if (totalNewPrCount == 1) "" else "s"})"
            } else {
                saveLabel
            }

            fun validateReadyBlockDrafts(): Pair<Long, List<BlockDraft>>? {
                val cycleId = effectiveCycleId
                if (cycleId == null) {
                    scope.launch { snackbar.showSnackbar("Create and select a cycle first (Cycles tab).") }
                    return null
                }
                val availableDrafts = loadedAvailableBlocks.flatMap { it.toBlockDrafts(exercises, repMaxes, weightUnit) }
                val legacyDrafts = if (loadedAvailableBlocks.isNotEmpty() && blocks.all { it.isBlankLegacyPlaceholder() }) {
                    emptyList()
                } else {
                    blocks.mapNotNull { it.toDraftOrNull() }
                }
                val blockDrafts = availableDrafts + legacyDrafts
                if (blockDrafts.isEmpty()) {
                    scope.launch { snackbar.showSnackbar("Add at least one complex or exercise with content.") }
                    return null
                }
                return cycleId to blockDrafts
            }

            fun submitSession(cycleId: Long, blockDrafts: List<BlockDraft>, timing: SessionTimingData?) {
                val inheritedMap = loadedAvailableBlocks
                    .mapNotNull { it.inheritedTrackedPrSlotsForParent(exercises) }
                    .groupBy({ it.first }, { it.second })
                    .mapValues { (_, lists) -> AvailableBlockCodec.normalizeTrackedPrSlots(lists.flatten()) }
                val syncTemplateId = if (syncRoutineTemplateChecked) syncTargetRoutine?.id else null
                val syncTemplateItems = if (syncTemplateId != null) syncTargetItems.orEmpty() else emptyList()
                val stagedAlternatives = collectStagedRoutineAlternativesByRoutine(
                    dailyRoutines = dailyRoutines,
                    states = loadedAvailableBlocks
                ).let { rawMap ->
                    if (syncTemplateId != null) rawMap - syncTemplateId else rawMap
                }
                val preserveLegacyLink = isEditMode &&
                    initialHydration?.simplifiedBlocks.isNullOrEmpty() &&
                    loadedAvailableBlocks.isEmpty() &&
                    loadedRoutineId != null &&
                    loadedRoutineId == seed.dailyRoutineId &&
                    blocks.all { it.dailyRoutineId == null }
                val resolvedAttribution = resolveSessionSaveAttribution(
                    loadedRoutineId = loadedRoutineId,
                    loadedRoutineTitle = loadedRoutineTitle,
                    rawTitle = title,
                    blockDrafts = blockDrafts,
                    syncTemplateId = syncTemplateId,
                    isEditMode = isEditMode,
                    preserveLegacySessionOnlyRoutineLink = preserveLegacyLink
                )
                val rawBreakdown = if (!isActiveLogTab && timing == null) {
                    editedTimingRawJson?.takeIf { SessionTimingCodec.isCorrupt(it) }
                } else {
                    timing?.let { t ->
                        t.toBreakdownJson() ?: editedTimingRawJson?.takeIf { SessionTimingCodec.isCorrupt(it) }
                    }
                }
                onSubmit(
                    SessionDraft(
                        cycleId = cycleId,
                        date = date,
                        title = resolvedAttribution.sessionTitle,
                        notes = notes.trim(),
                        blocks = resolvedAttribution.blocks,
                        reconcileRepMaxes = isEditMode,
                        managedRepMaxIds = if (isEditMode) managedRepMaxIds else null,
                        inheritedBlockTrackedPrs = inheritedMap,
                        syncRoutineTemplateId = syncTemplateId,
                        syncRoutineTemplateItems = syncTemplateItems,
                        startedAtEpochMillis = timing?.startedAtEpochMillis,
                        endedAtEpochMillis = timing?.endedAtEpochMillis,
                        durationSeconds = timing?.durationSeconds,
                        timingBreakdownJson = rawBreakdown,
                        dailyRoutineId = resolvedAttribution.sessionDailyRoutineId,
                        stagedRoutineAlternatives = stagedAlternatives
                    )
                )
                if (clearAfterSave) {
                    recentlyRemovedItems.clear()
                    if (isActiveLogTab) {
                        if (LiveSessionDockResolver.shouldStopTimerOnDraftReset(
                                timerSnapshot = timerSnapshot,
                                draftBlockKeys = buildCurrentDraftSnapshot().resolveBlockKeys(),
                                isSaveCompletion = true
                            )
                        ) {
                            timerEngine.stopAndClearAll()
                            TimerService.stopService(context)
                        }
                        skipFlushOnDispose = true
                        if (onDiscardDraft != null) {
                            onDiscardDraft.invoke()
                        } else {
                            formKey += 1
                        }
                    } else {
                        formKey += 1
                    }
                    scope.launch { snackbar.showSnackbar("Session saved successfully!") }
                } else {
                    onBack?.invoke()
                }
            }

            if (showTimeEditDialog) {
                val activeDraft = if (isActiveLogTab) {
                    viewModel.activeSessionTiming.collectAsStateWithLifecycle().value
                } else {
                    ActiveSessionTimingDraft()
                }
                val baseTiming = if (isActiveLogTab) {
                    SessionTimingData(
                        startedAtEpochMillis = activeDraft.startedAtEpochMillis,
                        endedAtEpochMillis = activeDraft.endedAtEpochMillis ?: activeDraft.lastTimerActivityEpochMillis,
                        durationSeconds = activeDraft.durationSeconds,
                        segments = activeDraft.segments
                    )
                } else {
                    editedTiming
                }
                val initStart = baseTiming.startedAtEpochMillis?.let { SessionTimingFormatter.formatClockTime(it) } ?: ""
                val initEnd = baseTiming.endedAtEpochMillis?.let { SessionTimingFormatter.formatClockTime(it) } ?: ""
                val initDur = if (initStart.isBlank() && initEnd.isBlank()) {
                    baseTiming.durationSeconds?.takeIf { it > 0 }?.let { (it / 60).coerceAtLeast(1).toString() } ?: ""
                } else {
                    ""
                }
                SessionTimeEditDialog(
                    initialStart = initStart,
                    initialEnd = initEnd,
                    initialDurationMinutes = initDur,
                    baseDate = date,
                    onDismiss = {
                        showTimeEditDialog = false
                        pendingSaveAfterTimeEdit = false
                    },
                    onConfirm = { valid ->
                        showTimeEditDialog = false
                        val shouldSave = pendingSaveAfterTimeEdit
                        pendingSaveAfterTimeEdit = false
                        if (isActiveLogTab) {
                            val latestDraft = viewModel.activeSessionTiming.value
                            val updatedDraft = latestDraft.copy(
                                startedAtEpochMillis = valid.startedAtEpochMillis,
                                endedAtEpochMillis = valid.endedAtEpochMillis,
                                durationSeconds = valid.durationSeconds,
                                hasManualTimeOverride = true
                            )
                            viewModel.updateActiveSessionTiming(updatedDraft)
                            if (shouldSave) {
                                val ready = validateReadyBlockDrafts()
                                if (ready != null) {
                                    submitSession(
                                        ready.first,
                                        ready.second,
                                        SessionTimingRules.finalizeForSave(updatedDraft, System.currentTimeMillis())
                                            .takeIf { it.hasAnyTiming }
                                    )
                                }
                            }
                        } else {
                            editedTiming = editedTiming.copy(
                                startedAtEpochMillis = valid.startedAtEpochMillis,
                                endedAtEpochMillis = valid.endedAtEpochMillis,
                                durationSeconds = valid.durationSeconds
                            )
                        }
                    }
                )
            }

            if (showForgottenSaveDialog && isActiveLogTab) {
                val timingDraft by viewModel.activeSessionTiming.collectAsStateWithLifecycle()
                val started = timingDraft.startedAtEpochMillis
                val timerEnd = timingDraft.lastTimerActivityEpochMillis
                if (started != null && timerEnd != null) {
                    ForgottenSaveTimingDialog(
                        startedAtMillis = started,
                        timerEndMillis = timerEnd,
                        nowMillis = forgottenSaveNowMillis,
                        onUseTimerEnd = {
                            showForgottenSaveDialog = false
                            val ready = validateReadyBlockDrafts() ?: return@ForgottenSaveTimingDialog
                            val finalized = SessionTimingRules.finalizeForSave(
                                timingDraft,
                                forgottenSaveNowMillis,
                                chosenEndMillisOverride = timerEnd
                            ).takeIf { it.hasAnyTiming }
                            submitSession(ready.first, ready.second, finalized)
                        },
                        onUseNow = {
                            showForgottenSaveDialog = false
                            val ready = validateReadyBlockDrafts() ?: return@ForgottenSaveTimingDialog
                            val finalized = SessionTimingRules.finalizeForSave(
                                timingDraft,
                                forgottenSaveNowMillis
                            ).takeIf { it.hasAnyTiming }
                            submitSession(ready.first, ready.second, finalized)
                        },
                        onCustom = {
                            showForgottenSaveDialog = false
                            pendingSaveAfterTimeEdit = true
                            showTimeEditDialog = true
                        },
                        onDismiss = { showForgottenSaveDialog = false }
                    )
                } else {
                    showForgottenSaveDialog = false
                }
            }

            fun handlePrimarySave() {
                val ready = validateReadyBlockDrafts() ?: return
                val (cycleId, blockDrafts) = ready
                if (isActiveLogTab) {
                    val now = System.currentTimeMillis()
                    val timingDraft = viewModel.activeSessionTiming.value
                    val logTimerRunning = timerSnapshot.isRunning &&
                        LiveSessionDockResolver.isLogSessionTimer(timerSnapshot)
                    if (SessionTimingRules.shouldPromptForgottenSave(timingDraft, now, logTimerRunning)) {
                        forgottenSaveNowMillis = now
                        showForgottenSaveDialog = true
                        return
                    }
                    val finalized = SessionTimingRules.finalizeForSave(timingDraft, now)
                        .takeIf { it.hasAnyTiming }
                    submitSession(cycleId, blockDrafts, finalized)
                } else {
                    submitSession(cycleId, blockDrafts, editedTiming.takeIf { it.hasAnyTiming })
                }
            }

            // Sticky top-bar "Save" (edit mode) routes through the same save path as the bottom button.
            LaunchedEffect(topBarSaveRequested) {
                if (topBarSaveRequested) {
                    topBarSaveRequested = false
                    handlePrimarySave()
                }
            }

            Button(
                onClick = { handlePrimarySave() },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(dynamicSaveLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(16.dp))
        }
    }
    }
}

// --- Compact Block Editor with Spreadsheet Set Table -------------------------

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CompactBlockEditor(
    index: Int,
    block: BlockState,
    blocks: SnapshotStateList<BlockState>,
    exercises: List<Exercise>,
    routines: List<Routine>,
    isEditMode: Boolean = false,
    canRemove: Boolean,
    onRemove: () -> Unit,
    onLaunchTimer: (() -> Unit)? = null,
    showReorderControls: Boolean = false,
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {},
    onShowUndoSnackbar: (String, () -> Unit) -> Unit = { _, _ -> },
    weightUnit: String = "kg",
    modifier: Modifier = Modifier
) {
    val metric = block.exercise?.metricType ?: MetricType.WEIGHT
    val valueLabel = if (metric == MetricType.WEIGHT) weightUnit else metric.defaultUnit
    val canRecordRm = block.exercise?.tracksRepMax ?: block.newExerciseName.isNotBlank()
    val isMetabolic = block.kind == BlockKind.METCON || block.kind == BlockKind.METABOLIC || block.kind == BlockKind.CARDIO

    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Block Header Row: Title / Selector & Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Checkbox(
                        checked = block.isCompleted,
                        onCheckedChange = { block.isCompleted = it },
                        modifier = Modifier.size(28.dp)
                    )

                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                if (block.isCompleted) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "${index + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (block.isCompleted) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = block.exercise?.name ?: block.name.ifBlank { "Movement / Block ${index + 1}" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Timer Launcher Button
                    if (onLaunchTimer != null) {
                        IconButton(
                            onClick = onLaunchTimer,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                Icons.Filled.Timer,
                                contentDescription = "Start timer for ${block.exercise?.name ?: block.name.ifBlank { "Block ${index + 1}" }}",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Type Badge Chip (suppressed if inside sub-block or rendered concisely)
                    AssistChip(
                        onClick = {
                            val nextIdx = (block.kind.ordinal + 1) % BlockKind.entries.size
                            block.kind = BlockKind.entries[nextIdx]
                        },
                        label = { Text(block.kind.shortLabel, style = MaterialTheme.typography.labelSmall) },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                        )
                    )

                    // Expand / Collapse Details
                    IconButton(
                        onClick = { block.isExpanded = !block.isExpanded },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            if (block.isExpanded) Icons.Filled.ExpandLess else Icons.Filled.Tune,
                            contentDescription = "Tune Block Details",
                            modifier = Modifier.size(18.dp),
                            tint = if (block.isExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (!showReorderControls) {
                        // Delete Block
                        IconButton(
                            onClick = onRemove,
                            enabled = canRemove,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Remove block",
                                modifier = Modifier.size(18.dp),
                                tint = if (canRemove) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                    }
                }
            }

            if (showReorderControls) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onMoveUp,
                            enabled = canMoveUp,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                Icons.Filled.ArrowUpward,
                                contentDescription = "Move block ${index + 1} up",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = onMoveDown,
                            enabled = canMoveDown,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                Icons.Filled.ArrowDownward,
                                contentDescription = "Move block ${index + 1} down",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onRemove,
                        enabled = canRemove,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "Remove block",
                            modifier = Modifier.size(20.dp),
                            tint = if (canRemove) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }
            }

            // Main Exercise Quick Selector (if not selected)
            if (block.exercise == null && block.name.isBlank()) {
                Dropdown(
                    label = "Select Exercise",
                    options = exercises,
                    selected = block.exercise,
                    labelOf = { it.name },
                    onSelect = { block.exercise = it; block.name = it.name },
                    placeholder = "Choose Movement...",
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Collapsible Block Details (Routine, Format, Scheme, Interval notes)
            AnimatedVisibility(
                visible = block.isExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Dropdown(
                            label = "Exercise",
                            options = exercises,
                            selected = block.exercise,
                            labelOf = { it.name },
                            onSelect = { block.exercise = it; block.newExerciseName = "" },
                            placeholder = "Choose Exercise...",
                            modifier = Modifier.weight(1f)
                        )

                        Dropdown(
                            label = "Routine / Complex",
                            options = routines,
                            selected = block.routine,
                            labelOf = { it.name },
                            onSelect = { routine ->
                                block.routine = routine
                                if (block.name.isBlank()) block.name = routine.name
                                if (block.format.isBlank()) block.format = routine.defaultFormat
                                exercises.firstOrNull { it.id == routine.mainExerciseId }?.let {
                                    block.exercise = it
                                }
                            },
                            placeholder = "None",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = block.name,
                        onValueChange = { block.name = it },
                        label = { Text("Custom Block Name / Subtitle") },
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = block.section,
                        onValueChange = { block.section = it },
                        label = { Text("Macro-Block Section (e.g. Strength, Accessories)") },
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = block.subBlock,
                        onValueChange = { block.subBlock = it },
                        label = { Text("Sub-Block / Triset (e.g. E3MOM Trisets, Superset A)") },
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = block.format,
                            onValueChange = { block.format = it },
                            label = { Text("Format (e.g. EMOM)") },
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = block.scheme,
                            onValueChange = { block.scheme = it },
                            label = { Text("Rep Scheme") },
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WORKOUT_FORMATS.take(6).forEach { f ->
                            FilterChip(
                                selected = block.format == f,
                                onClick = { block.format = f },
                                label = { Text(f, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    if (isMetabolic) {
                        OutlinedTextField(
                            value = block.description,
                            onValueChange = { block.description = it },
                            label = { Text("Intervals / Metcon Movements") },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = block.resultText,
                            onValueChange = { block.resultText = it },
                            label = { Text("Result / Score (e.g. 4:15 or 150 cal)") },
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (block.kind == BlockKind.CARDIO) {
                            AppNumericTextField(
                                value = block.resultValue,
                                onValueChange = { block.resultValue = it },
                                label = { Text("Cardio Minutes (e.g. 30.0)") },
                                singleLine = true,
                                allowDecimals = true,
                                minValue = 0.0,
                                maxValue = 1440.0,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // Cardio Duration (minutes) quick field
            if (block.kind == BlockKind.CARDIO) {
                AppNumericTextField(
                    value = block.resultValue,
                    onValueChange = { block.resultValue = it },
                    label = { Text("Cardio Duration (minutes)") },
                    singleLine = true,
                    allowDecimals = true,
                    minValue = 0.0,
                    maxValue = 1440.0,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val isLegacyBw = block.exercise?.usesBodyWeight == true
            val resolveBwKg = com.fractanomics.crosstraining.ui.components.LocalBodyWeightKgResolver.current
            val saveTodayWeighIn = com.fractanomics.crosstraining.ui.components.LocalSaveTodayWeighIn.current
            val activeUnit = com.fractanomics.crosstraining.ui.components.LocalActiveWeightUnit.current
            var showLegacyBwDialog by remember(block) { mutableStateOf(false) }
            var legacyBandSetIdx by remember(block) { mutableStateOf<Int?>(null) }

            LaunchedEffect(block, isLegacyBw, isEditMode) {
                if (!isEditMode && isLegacyBw && block.bodyWeightKgSnapshot == null && block.sets.all { it.bodyWeightKgSnapshot == null }) {
                    val resolved = resolveBwKg(LocalDate.now())
                    block.bodyWeightKgSnapshot = resolved
                    block.sets.forEach { it.bodyWeightKgSnapshot = resolved }
                }
            }

            if (isLegacyBw) {
                com.fractanomics.crosstraining.ui.components.BodyweightBlockBanner(
                    bodyWeightKgSnapshot = block.bodyWeightKgSnapshot ?: block.sets.firstOrNull { it.bodyWeightKgSnapshot != null }?.bodyWeightKgSnapshot,
                    weightUnit = activeUnit,
                    isOverridden = block.isBodyWeightOverridden,
                    onClick = { showLegacyBwDialog = true },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // SPREADSHEET SET TABLE
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Table Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "SET",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(36.dp),
                        textAlign = TextAlign.Center
                    )
                    Text(
                        "REPS",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center
                    )
                    Text(
                        if (isLegacyBw) "+ADDED ($activeUnit)" else "WEIGHT ($valueLabel)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1.3f),
                        textAlign = TextAlign.Center
                    )
                    Text(
                        "FLAGS",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(72.dp),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.width(48.dp))
                }

                // Table Set Rows
                block.sets.forEachIndexed { setIdx, setState ->
                    key(System.identityHashCode(setState)) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            SpreadsheetSetRow(
                                setIndex = setIdx + 1,
                                set = setState,
                                canRemove = block.sets.size > 1,
                                onRemove = {
                                    val liveIdx = block.sets.indexOf(setState)
                                    if (block.sets.size > 1 && liveIdx in block.sets.indices) {
                                        val removedSet = block.sets.removeAt(liveIdx)
                                        onShowUndoSnackbar("Removed Set ${liveIdx + 1}") {
                                            if (removedSet !in block.sets) {
                                                block.sets.add(liveIdx.coerceIn(0, block.sets.size), removedSet)
                                            }
                                        }
                                    }
                                }
                            )
                            if (isLegacyBw) {
                                val eff = com.fractanomics.crosstraining.data.analytics.BodyweightLoadAnalytics
                                    .computeEffectiveLoad(
                                        setState.bodyWeightKgSnapshot ?: block.bodyWeightKgSnapshot,
                                        setState.value.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 },
                                        activeUnit
                                    )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 42.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (eff != null) {
                                        Text(
                                            text = "= ${com.fractanomics.crosstraining.data.analytics.BodyweightLoadAnalytics.formatDecimalTrimmed(eff)} $activeUnit",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                    com.fractanomics.crosstraining.ui.components.BandModifierChip(
                                        bandMode = setState.bandMode,
                                        bandLabel = setState.bandLabel,
                                        onClick = { legacyBandSetIdx = setIdx }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showLegacyBwDialog) {
                com.fractanomics.crosstraining.ui.components.BodyweightOverrideDialog(
                    currentBodyWeightKg = block.bodyWeightKgSnapshot ?: block.sets.firstOrNull { it.bodyWeightKgSnapshot != null }?.bodyWeightKgSnapshot,
                    weightUnit = activeUnit,
                    isOverridden = block.isBodyWeightOverridden,
                    onDismiss = { showLegacyBwDialog = false },
                    onResetToLatest = {
                        val resolved = resolveBwKg(LocalDate.now())
                        block.bodyWeightKgSnapshot = resolved
                        block.isBodyWeightOverridden = false
                        block.sets.forEach { it.bodyWeightKgSnapshot = resolved }
                        showLegacyBwDialog = false
                    },
                    onConfirm = { newBwKg, alsoSave ->
                        block.bodyWeightKgSnapshot = newBwKg
                        block.isBodyWeightOverridden = true
                        block.sets.forEach { it.bodyWeightKgSnapshot = newBwKg }
                        if (alsoSave) saveTodayWeighIn?.invoke(newBwKg)
                        showLegacyBwDialog = false
                    }
                )
            }

            val legBandIdx = legacyBandSetIdx
            if (legBandIdx != null && legBandIdx in block.sets.indices) {
                val targetSet = block.sets[legBandIdx]
                com.fractanomics.crosstraining.ui.components.BandModifierBottomSheet(
                    initialMode = targetSet.bandMode,
                    initialLabel = targetSet.bandLabel,
                    showApplyToRemaining = legBandIdx < block.sets.lastIndex,
                    onDismiss = { legacyBandSetIdx = null },
                    onApplyToSet = { mode, label ->
                        targetSet.bandMode = mode.takeIf { it != com.fractanomics.crosstraining.data.model.BandModifierMode.NONE }
                        targetSet.bandLabel = if (mode == com.fractanomics.crosstraining.data.model.BandModifierMode.NONE) null else label
                        legacyBandSetIdx = null
                    },
                    onApplyToRemaining = { mode, label ->
                        val cleaned = mode.takeIf { it != com.fractanomics.crosstraining.data.model.BandModifierMode.NONE }
                        val cleanedLabel = if (cleaned == null) null else label
                        for (i in legBandIdx until block.sets.size) {
                            block.sets[i].bandMode = cleaned
                            block.sets[i].bandLabel = cleanedLabel
                        }
                        legacyBandSetIdx = null
                    }
                )
            }

            // Inline Set Helpers Footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        val last = block.sets.lastOrNull()
                        block.sets.add(
                            SetState(
                                reps = last?.reps ?: "",
                                value = last?.value ?: "",
                                bodyWeightKgSnapshot = if (isLegacyBw) block.bodyWeightKgSnapshot else null
                            )
                        )
                    }
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Set", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    AssistChip(
                        onClick = {
                            val first = block.sets.firstOrNull()?.value ?: ""
                            if (first.isNotBlank()) block.sets.forEach { it.value = first }
                        },
                        label = { Text("Copy 1st", style = MaterialTheme.typography.labelSmall) }
                    )
                    AssistChip(
                        onClick = {
                            var cur = block.sets.firstOrNull()?.value?.toDoubleOrNull() ?: 0.0
                            block.sets.forEach { s ->
                                if (s.value.isBlank()) s.value = cur.trimmed()
                                cur += 2.5
                            }
                        },
                        label = { Text("+2.5$weightUnit", style = MaterialTheme.typography.labelSmall) }
                    )
                    AssistChip(
                        onClick = {
                            var cur = block.sets.firstOrNull()?.value?.toDoubleOrNull() ?: 0.0
                            block.sets.forEach { s ->
                                if (s.value.isBlank()) s.value = cur.trimmed()
                                cur += 5.0
                            }
                        },
                        label = { Text("+5$weightUnit", style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            // Rep Max Option
            if (canRecordRm) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { block.recordRm = !block.recordRm }
                    ) {
                        Checkbox(
                            checked = block.recordRm,
                            onCheckedChange = { block.recordRm = it }
                        )
                        Text(
                            "Record PR / Rep-Max",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (block.recordRm) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppNumericTextField(
                                value = block.rmReps,
                                onValueChange = { block.rmReps = it },
                                label = { Text("Reps") },
                                singleLine = true,
                                allowDecimals = false,
                                minValue = 1.0,
                                maxValue = 999.0,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.width(70.dp)
                            )
                            AppNumericTextField(
                                value = block.rmWeight,
                                onValueChange = { block.rmWeight = it },
                                label = { Text(weightUnit) },
                                singleLine = true,
                                allowDecimals = true,
                                minValue = 0.0,
                                maxValue = 999.9,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.width(85.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// --- Spreadsheet Set Row (Ultra Compact ~40dp) -------------------------------

@Composable
private fun SpreadsheetSetRow(
    setIndex: Int,
    set: SetState,
    canRemove: Boolean,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Set Badge (displays preserved 1-based round number when sets were skipped)
        val badgeLabel = set.group.toIntOrNull()?.toString() ?: "$setIndex"
        Box(
            modifier = Modifier
                .width(36.dp)
                .height(36.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text(
                badgeLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Reps Input Box
        Box(
            modifier = Modifier
                .weight(1f)
                .height(36.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            AppNumericTextField(
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "reps_${setIndex - 1}" },
                value = set.reps,
                onValueChange = { set.reps = it },
                allowDecimals = false,
                isBasic = true,
                textStyle = TextStyle(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                placeholder = {
                    Text(
                        "0",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            )
        }

        // Weight Input Box
        Box(
            modifier = Modifier
                .weight(1.3f)
                .height(36.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            AppNumericTextField(
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "weight_${setIndex - 1}" },
                value = set.value,
                onValueChange = { set.value = it },
                allowDecimals = true,
                isBasic = true,
                textStyle = TextStyle(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                placeholder = {
                    Text(
                        "0.0",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            )
        }

        // Warmup [W] and Failed [F] Flag Pills
        val isDark = isAppDarkTheme()
        val warmupColor = if (isDark) OchreWarningDark else OchreWarningLight
        val warmupOnColor = if (isDark) OchreOnWarningDark else OchreOnWarningLight
        Row(
            modifier = Modifier.width(72.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // [W] Warm-up
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(34.dp, 36.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        if (set.isWarmup) warmupColor else MaterialTheme.colorScheme.surface
                    )
                    .border(
                        1.dp,
                        if (set.isWarmup) warmupColor else MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(6.dp)
                    )
                    .clickable { set.isWarmup = !set.isWarmup },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "W",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (set.isWarmup) warmupOnColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // [F] Failed
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(34.dp, 36.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        if (set.isFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.surface
                    )
                    .border(
                        1.dp,
                        if (set.isFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(6.dp)
                    )
                    .clickable { set.isFailed = !set.isFailed },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "F",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (set.isFailed) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Delete Row Button
        IconButton(
            onClick = onRemove,
            enabled = canRemove,
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Icon(
                Icons.Filled.Close,
                contentDescription = "Remove set",
                modifier = Modifier.size(16.dp),
                tint = if (canRemove) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}

// --- Edit / Copy entry screen ------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionEditorScreen(
    viewModel: AppViewModel,
    outerPadding: PaddingValues,
    sessionId: Long,
    copy: Boolean,
    onBack: () -> Unit,
    initialFocusBlockId: Long? = null
) {
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    // Collected before the `target == null` early return so weigh-ins start loading while sessions do.
    val weightEntries by viewModel.weightEntries.collectAsStateWithLifecycle()
    val target = sessions.firstOrNull { it.session.id == sessionId }

    if (target == null) {
        Scaffold(
            modifier = Modifier.padding(bottom = outerPadding.calculateBottomPadding()),
            topBar = {
                TopAppBar(
                    title = { Text(if (copy) "Copy Session" else "Edit Session") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { pad ->
            EmptyState("Session not available.", Modifier.padding(pad))
        }
        return
    }

    val isEditMode = !copy
    val seed = remember(sessionId, copy) {
        sessionSeed(
            s = target,
            dateOverride = if (copy) LocalDate.now() else null,
            // `weightEntries` may still hold its cold `emptyList()` seed when this is first composed;
            // `sessionSeed` ignores a non-positive override so the copy inherits each source set's
            // snapshot instead of overwriting every bodyweight set with `0 kg`.
            bodyWeightKgOverrideForCopy = if (copy) {
                com.fractanomics.crosstraining.data.analytics.BodyweightLoadAnalytics
                    .resolveBodyWeightKgForDate(LocalDate.now(), weightEntries)
                    .toDouble()
            } else null
        )
    }
    SessionEditorBody(
        viewModel = viewModel,
        outerPadding = outerPadding,
        screenTitle = if (copy) "Copy Session" else "Edit Session",
        seed = seed,
        seedKey = "${if (copy) "copy" else "edit"}-$sessionId",
        saveLabel = if (copy) "Save copy" else "Update session",
        clearAfterSave = false,
        onBack = onBack,
        editingSessionTarget = if (isEditMode) target else null,
        hydrationSourceSession = target,
        isEditMode = isEditMode,
        initialFocusBlockId = initialFocusBlockId,
        onSubmit = { draft ->
            if (copy) viewModel.saveSession(draft) else viewModel.updateSession(sessionId, draft)
        }
    )
}

@Composable
private fun LogSessionTimingCard(
    viewModel: AppViewModel,
    timerEngine: TimerEngine,
    onStartTimer: () -> Unit,
    onEdit: () -> Unit
) {
    val draft by viewModel.activeSessionTiming.collectAsStateWithLifecycle()
    val snapshot by timerEngine.snapshot.collectAsStateWithLifecycle()
    val isRunning = snapshot.isRunning && LiveSessionDockResolver.isLogSessionTimer(snapshot)
    val displayTiming = if (draft.hasManualTimeOverride) {
        SessionTimingData(
            startedAtEpochMillis = draft.startedAtEpochMillis,
            endedAtEpochMillis = draft.endedAtEpochMillis,
            durationSeconds = draft.durationSeconds,
            segments = draft.segments
        )
    } else if (draft.startedAtEpochMillis != null) {
        val started = draft.startedAtEpochMillis!!
        val endOrLatest = if (isRunning) {
            maxOf(draft.lastTimerActivityEpochMillis ?: started, System.currentTimeMillis())
        } else {
            draft.lastTimerActivityEpochMillis ?: started
        }
        val wallSec = ((endOrLatest - started) / 1000L).toInt().coerceAtLeast(0)
        SessionTimingData(
            startedAtEpochMillis = started,
            endedAtEpochMillis = if (isRunning) null else draft.lastTimerActivityEpochMillis,
            durationSeconds = maxOf(wallSec, draft.trackedSeconds),
            segments = draft.segments
        )
    } else {
        SessionTimingData(durationSeconds = draft.durationSeconds, segments = draft.segments)
    }
    SessionTimingSummaryCard(
        timing = displayTiming,
        isTimerRunning = isRunning,
        showStartTimer = true,
        onStartTimer = onStartTimer,
        onEdit = onEdit,
        onClear = { viewModel.clearActiveSessionTiming() }
    )
}

/**
 * Resolves the scroll key (card `uiKey`, or `legacy_<index>` for residual legacy blocks) for the
 * persisted block the user tapped in History. Returns null when the block cannot be found.
 */
internal fun resolveInitialFocusScrollKey(
    focusBlockId: Long,
    simplifiedBlocks: List<Pair<String, List<Long>>>,
    residualLegacyBlockIds: List<Long>
): String? {
    if (focusBlockId <= 0L) return null
    simplifiedBlocks.firstOrNull { (_, ids) -> focusBlockId in ids }?.let { return it.first }
    val legacyIdx = residualLegacyBlockIds.indexOf(focusBlockId)
    return if (legacyIdx >= 0) "legacy_$legacyIdx" else null
}
