package com.fractanomics.crosstraining.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SheetState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fractanomics.crosstraining.ui.theme.OchreOnContainerDark
import com.fractanomics.crosstraining.ui.theme.OchreOnContainerLight
import com.fractanomics.crosstraining.ui.theme.isAppDarkTheme
import com.fractanomics.crosstraining.ui.timer.BulkTransitionAdjustmentUiState
import com.fractanomics.crosstraining.ui.timer.ContinuousTimerUiResolver
import com.fractanomics.crosstraining.ui.timer.QueuedTimerStage
import com.fractanomics.crosstraining.ui.timer.SessionTimerBlockEntry
import com.fractanomics.crosstraining.ui.timer.TimerEngine
import com.fractanomics.crosstraining.ui.timer.TimerMode
import com.fractanomics.crosstraining.ui.timer.TimerOrigin
import com.fractanomics.crosstraining.ui.timer.WorkoutTimerConfig
import com.fractanomics.crosstraining.ui.timer.TimerPhase
import com.fractanomics.crosstraining.ui.timer.TimerQueueAnchor
import com.fractanomics.crosstraining.data.model.ActiveSessionTimingDraft
import com.fractanomics.crosstraining.ui.timer.WorkoutFinishEtaResolver
import com.fractanomics.crosstraining.ui.timer.WorkoutTimerQueueBuilder
import com.fractanomics.crosstraining.ui.timer.WorkoutWarmupDefaults
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

private sealed class QueueSheetEditTarget {
    data class EditPreStart(val stage: QueuedTimerStage) : QueueSheetEditTarget()
    data object AddPreStart : QueueSheetEditTarget()
    data class EditLive(val stage: QueuedTimerStage) : QueueSheetEditTarget()
    data object AddLive : QueueSheetEditTarget()
    data object ContinueFromFinished : QueueSheetEditTarget()
}

private sealed class PreStartTransitionDialogTarget {
    data class SingleStage(val stage: QueuedTimerStage) : PreStartTransitionDialogTarget()
    data object Bulk : PreStartTransitionDialogTarget()
}

/**
 * In-session modal bottom sheet presenting:
 * - Routine-aware pre-start queue setup with Block Anchor Strip, 6-mode starting configurator
 *   (defaulting to E3MOM × sets), and editable auto-extrapolated remaining queue (configurable default transitions, factory `2:00`, with Warm-up → Block 1 starting directly at `0s`);
 * - Or active multi-stage continuous workout timer execution & live queue editing.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InSessionTimerSheet(
    timerEngine: TimerEngine,
    onDismiss: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    prefillTitle: String = "",
    prefillRounds: Int = 1,
    sessionBlocks: List<SessionTimerBlockEntry> = emptyList(),
    initialAnchorIndex: Int = 0,
    showWarmupOption: Boolean = false,
    initialAnchor: TimerQueueAnchor = TimerQueueAnchor.Block(initialAnchorIndex),
    warmupDefaults: WorkoutWarmupDefaults = WorkoutWarmupDefaults.FACTORY_DEFAULT,
    onSaveWarmupDefaults: (WorkoutWarmupDefaults) -> Unit = {},
    onResetWarmupDefaults: () -> Unit = {},
    defaultTransitionSeconds: Int = WorkoutTimerQueueBuilder.DEFAULT_TRANSITION_SECONDS,
    onSaveDefaultTransitionSeconds: (Int) -> Unit = {},
    onResetDefaultTransitionSeconds: () -> Unit = {},
    onStartService: () -> Unit = {},
    timerOrigin: TimerOrigin = TimerOrigin.LOG_SESSION,
    lastRoutineDurationSeconds: Int? = null,
    activeSessionTimingFlow: StateFlow<ActiveSessionTimingDraft>? = null
) {
    fun WorkoutTimerConfig.stamped(): WorkoutTimerConfig = copy(origin = timerOrigin)
    fun QueuedTimerStage.stamped(): QueuedTimerStage = copy(config = config.stamped())
    val snapshot by timerEngine.snapshot.collectAsStateWithLifecycle()
    val isEngineActive = snapshot.phase != TimerPhase.IDLE
    val sessionStartedAtEpochMillis = activeSessionTimingFlow
        ?.collectAsStateWithLifecycle()
        ?.value
        ?.startedAtEpochMillis
    val needsMinuteWallClock = !isEngineActive || (!snapshot.isRunning && snapshot.phase != TimerPhase.FINISHED)
    val minuteWallClockMillis = rememberMinuteWallClockMillis(active = needsMinuteWallClock)
    val currentWallClockMillis = if (isEngineActive && snapshot.isRunning) {
        System.currentTimeMillis()
    } else {
        minuteWallClockMillis
    }
    var editTarget by remember { mutableStateOf<QueueSheetEditTarget?>(null) }
    var preStartTransitionDialog by remember { mutableStateOf<PreStartTransitionDialogTarget?>(null) }
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showReorderQueueSheet by remember { mutableStateOf(false) }

    val cleanDefaultTransition = WorkoutTimerQueueBuilder.sanitizeTransitionSeconds(defaultTransitionSeconds)

    val baseConfig = timerEngine.currentConfig.copy(
        soundEnabled = false,
        vibrationEnabled = false
    )
    val hasSessionBlocks = sessionBlocks.isNotEmpty()
    val safeInitialAnchor: TimerQueueAnchor = if (hasSessionBlocks) {
        when (initialAnchor) {
            TimerQueueAnchor.Warmup -> if (showWarmupOption) TimerQueueAnchor.Warmup else TimerQueueAnchor.Block(0)
            is TimerQueueAnchor.Block -> TimerQueueAnchor.Block(initialAnchor.index.coerceIn(0, sessionBlocks.lastIndex))
        }
    } else {
        TimerQueueAnchor.Block(0)
    }

    var selectedAnchor by remember(sessionBlocks, safeInitialAnchor, showWarmupOption) {
        mutableStateOf(safeInitialAnchor)
    }

    val initialBuiltQueue = remember(sessionBlocks, safeInitialAnchor, showWarmupOption) {
        if (!hasSessionBlocks) {
            null
        } else {
            when (safeInitialAnchor) {
                TimerQueueAnchor.Warmup -> WorkoutTimerQueueBuilder.buildFromWarmup(
                    entries = sessionBlocks,
                    warmupDefaults = warmupDefaults,
                    baseConfig = baseConfig,
                    defaultTransitionSeconds = cleanDefaultTransition
                )
                is TimerQueueAnchor.Block -> WorkoutTimerQueueBuilder.buildFromAnchor(
                    entries = sessionBlocks,
                    anchorIndex = safeInitialAnchor.index,
                    baseConfig = baseConfig,
                    defaultTransitionSeconds = cleanDefaultTransition
                )
            }
        }
    }

    var draftConfig by remember(sessionBlocks, safeInitialAnchor, showWarmupOption, prefillTitle, prefillRounds) {
        mutableStateOf(
            initialBuiltQueue?.startingConfig ?: defaultConfigForMode(
                mode = baseConfig.mode,
                soundEnabled = baseConfig.soundEnabled,
                vibrationEnabled = baseConfig.vibrationEnabled
            ).copy(
                totalRounds = if (prefillRounds > 1) prefillRounds else baseConfig.mode.defaultRounds,
                prepCountdownSeconds = baseConfig.prepCountdownSeconds,
                workoutLabel = prefillTitle
            )
        )
    }

    var draftQueuedStages by remember(sessionBlocks, safeInitialAnchor, showWarmupOption) {
        mutableStateOf(initialBuiltQueue?.queuedStages ?: snapshot.queuedStages)
    }
    var hasCustomizedQueue by remember(sessionBlocks, safeInitialAnchor, showWarmupOption) {
        mutableStateOf(false)
    }
    var wasEngineActive by remember { mutableStateOf(isEngineActive) }
    LaunchedEffect(isEngineActive) {
        if (wasEngineActive && !isEngineActive) {
            draftConfig = draftConfig.copy(soundEnabled = false, vibrationEnabled = false)
            draftQueuedStages = if (hasSessionBlocks) {
                draftQueuedStages.map { stage ->
                    stage.copy(
                        config = stage.config.copy(
                            soundEnabled = false,
                            vibrationEnabled = false
                        )
                    )
                }
            } else {
                emptyList()
            }
        }
        wasEngineActive = isEngineActive
    }
    var showDefaultsSavedNotice by remember { mutableStateOf(false) }
    LaunchedEffect(showDefaultsSavedNotice) {
        if (showDefaultsSavedNotice) {
            delay(2_200L)
            showDefaultsSavedNotice = false
        }
    }
    var showTransitionDefaultSavedNotice by remember { mutableStateOf(false) }
    LaunchedEffect(showTransitionDefaultSavedNotice) {
        if (showTransitionDefaultSavedNotice) {
            delay(2_200L)
            showTransitionDefaultSavedNotice = false
        }
    }

    val transitionAccent = resolveTransitionAccentColor()
    val transitionContainer = resolveTransitionContainerColor()
    val transitionContent = if (isAppDarkTheme()) OchreOnContainerDark else OchreOnContainerLight

    fun removeLiveStageWithUndo(stageId: String) {
        val removed = timerEngine.removeQueuedStageWithSnapshot(stageId) ?: return
        val title = removed.stage.config.workoutLabel.ifBlank { removed.stage.config.mode.label }
        coroutineScope.launch {
            if (snackbarHostState.showUndoSnackbar("Removed $title", duration = SnackbarDuration.Long)) {
                val wasFinished = timerEngine.snapshot.value.phase == TimerPhase.FINISHED
                if (timerEngine.restoreQueuedStage(removed) && wasFinished && removed.transitionWasRunning) {
                    onStartService()
                }
            }
        }
    }

    fun removePreStartStageWithUndo(stageId: String) {
        val idx = draftQueuedStages.indexOfFirst { it.id == stageId }
        if (idx < 0) return
        val removedStage = draftQueuedStages[idx]
        draftQueuedStages = draftQueuedStages.filterNot { it.id == stageId }
        if (!hasSessionBlocks) {
            timerEngine.setQueuedStages(draftQueuedStages)
        }
        hasCustomizedQueue = true
        val title = removedStage.config.workoutLabel.ifBlank { removedStage.config.mode.label }
        coroutineScope.launch {
            if (snackbarHostState.showUndoSnackbar("Removed $title", duration = SnackbarDuration.Long)) {
                val restoredDraft = draftQueuedStages.toMutableList().apply {
                    if (none { it.id == removedStage.id }) {
                        add(idx.coerceIn(0, size), removedStage)
                    }
                }.toList()
                draftQueuedStages = restoredDraft
                if (timerEngine.snapshot.value.phase != TimerPhase.IDLE) {
                    val liveQueue = timerEngine.snapshot.value.queuedStages
                    if (liveQueue.none { it.id == removedStage.id }) {
                        val updatedLive = liveQueue.toMutableList().apply {
                            add(idx.coerceIn(0, size), removedStage)
                        }.toList()
                        timerEngine.setQueuedStages(updatedLive)
                    }
                } else if (!hasSessionBlocks) {
                    timerEngine.setQueuedStages(restoredDraft)
                }
            }
        }
    }

    fun movePreStartStage(stageId: String, delta: Int) {
        val mutable = draftQueuedStages.toMutableList()
        val idx = mutable.indexOfFirst { it.id == stageId }
        if (idx < 0) return
        if (moveListItemByDelta(mutable, idx, delta) != null) {
            draftQueuedStages = mutable.toList()
            if (!hasSessionBlocks) {
                timerEngine.setQueuedStages(draftQueuedStages)
            }
            hasCustomizedQueue = true
        }
    }

    fun updateAllEligibleTransitions(secs: Int, baselineDefault: Int = cleanDefaultTransition) {
        val sanitized = WorkoutTimerQueueBuilder.sanitizeTransitionSeconds(secs)
        val startIdx = if (draftConfig.isWarmupStage) 1 else 0
        draftQueuedStages = draftQueuedStages.mapIndexed { idx, stage ->
            if (idx >= startIdx) stage.copy(transitionSeconds = sanitized) else stage
        }
        if (!hasSessionBlocks) {
            timerEngine.setQueuedStages(draftQueuedStages)
        }
        hasCustomizedQueue = hasCustomizedQueue || sanitized != baselineDefault
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
            // Sheet Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val sheetTitle = when {
                    isEngineActive && snapshot.workoutLabel.isNotBlank() -> snapshot.workoutLabel
                    !isEngineActive && hasSessionBlocks -> when (val anchor = selectedAnchor) {
                        TimerQueueAnchor.Warmup -> WorkoutTimerQueueBuilder.WARMUP_TITLE
                        is TimerQueueAnchor.Block ->
                            sessionBlocks.getOrNull(anchor.index)?.title?.ifBlank { "Workout Timer Queue" }
                                ?: "Workout Timer Queue"
                    }
                    snapshot.workoutLabel.isNotBlank() -> snapshot.workoutLabel
                    else -> prefillTitle.ifBlank { "Workout Timer" }
                }
                val showPreWorkoutHeaderBadge = when {
                    isEngineActive -> snapshot.activeConfig.isWarmupStage && snapshot.phase != TimerPhase.FINISHED
                    hasSessionBlocks -> selectedAnchor is TimerQueueAnchor.Warmup
                    else -> false
                }

                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = sheetTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (showPreWorkoutHeaderBadge) {
                        Surface(
                            color = transitionContainer,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, transitionAccent.copy(alpha = 0.65f))
                        ) {
                            Text(
                                text = "PRE-WORKOUT",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = transitionContent,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close Sheet")
                }
            }

            if (isEngineActive) {
                val liveFinishEta = WorkoutFinishEtaResolver.resolveLiveEta(
                    snapshot = snapshot,
                    lastRoutineDurationSeconds = lastRoutineDurationSeconds,
                    sessionStartedAtEpochMillis = sessionStartedAtEpochMillis,
                    nowMillis = currentWallClockMillis
                )
                ActiveContinuousTimerCard(
                    snapshot = snapshot,
                    timerEngine = timerEngine,
                    onStartService = onStartService,
                    onOpenQueueSheet = { fromFinished ->
                        editTarget = if (fromFinished) {
                            QueueSheetEditTarget.ContinueFromFinished
                        } else {
                            snapshot.queuedNextStage?.let { QueueSheetEditTarget.EditLive(it) }
                                ?: QueueSheetEditTarget.AddLive
                        }
                    },
                    onEditQueuedStage = { stage ->
                        editTarget = QueueSheetEditTarget.EditLive(stage)
                    },
                    onRemoveQueuedStage = ::removeLiveStageWithUndo,
                    onAddQueuedStage = { fromFinished ->
                        editTarget = if (fromFinished) {
                            QueueSheetEditTarget.ContinueFromFinished
                        } else {
                            QueueSheetEditTarget.AddLive
                        }
                    },
                    onMoveQueuedStage = { stageId, delta ->
                        timerEngine.moveQueuedStage(stageId, delta)
                    },
                    onOpenReorderQueue = { showReorderQueueSheet = true },
                    defaultTransitionSeconds = cleanDefaultTransition,
                    finishEtaState = liveFinishEta
                )
            } else if (hasSessionBlocks) {
                // Routine-aware Block Anchor Strip + Starting Configurator + Extrapolated Queue Timeline
                val isWarmupSelected = selectedAnchor is TimerQueueAnchor.Warmup
                val reAnchorTo: (TimerQueueAnchor, WorkoutWarmupDefaults, Int) -> Unit =
                    { target, defaultsToUse, transitionDefaultToUse ->
                        val rebuilt = when (target) {
                            TimerQueueAnchor.Warmup -> WorkoutTimerQueueBuilder.buildFromWarmup(
                                entries = sessionBlocks,
                                warmupDefaults = defaultsToUse,
                                baseConfig = draftConfig,
                                defaultTransitionSeconds = transitionDefaultToUse
                            )
                            is TimerQueueAnchor.Block -> WorkoutTimerQueueBuilder.buildFromAnchor(
                                entries = sessionBlocks,
                                anchorIndex = target.index,
                                baseConfig = draftConfig,
                                defaultTransitionSeconds = transitionDefaultToUse
                            )
                        }
                        if (rebuilt != null) {
                            selectedAnchor = when (target) {
                                TimerQueueAnchor.Warmup -> TimerQueueAnchor.Warmup
                                is TimerQueueAnchor.Block -> TimerQueueAnchor.Block(rebuilt.anchorIndex)
                            }
                            draftConfig = rebuilt.startingConfig
                            draftQueuedStages = rebuilt.queuedStages
                            hasCustomizedQueue = false
                        }
                    }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (showWarmupOption) "Start Queue From:" else "Start Queue From Block:",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )

                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (showWarmupOption) {
                            item(key = WorkoutTimerQueueBuilder.WARMUP_BLOCK_KEY) {
                                FilterChip(
                                    selected = isWarmupSelected,
                                    onClick = { reAnchorTo(TimerQueueAnchor.Warmup, warmupDefaults, cleanDefaultTransition) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.LocalFireDepartment,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = transitionContainer,
                                        selectedLabelColor = transitionContent,
                                        selectedLeadingIconColor = transitionContent
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = isWarmupSelected,
                                        selectedBorderColor = transitionAccent,
                                        selectedBorderWidth = 1.5.dp
                                    ),
                                    label = {
                                        Text(
                                            text = WorkoutTimerQueueBuilder.WARMUP_TITLE,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }

                        itemsIndexed(
                            items = sessionBlocks,
                            key = { _, entry -> entry.blockKey }
                        ) { idx, entry ->
                            val isBlockSelected = (selectedAnchor as? TimerQueueAnchor.Block)?.index == idx
                            FilterChip(
                                selected = isBlockSelected,
                                onClick = { reAnchorTo(TimerQueueAnchor.Block(idx), warmupDefaults, cleanDefaultTransition) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                label = {
                                    Text(
                                        text = "${entry.positionIndex + 1}. ${entry.title}",
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }

                    HorizontalDivider()

                    Text(
                        text = if (isWarmupSelected) "Warm-up Timer Mode" else "Starting Block Mode",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val anchoredEntry = (selectedAnchor as? TimerQueueAnchor.Block)?.let {
                            sessionBlocks.getOrNull(it.index)
                        }
                        val anchoredScheduleConfig = anchoredEntry?.takeIf { !it.waveIntervalSeconds.isNullOrEmpty() }?.let { entry ->
                            WorkoutTimerConfig(
                                mode = TimerMode.EMOM,
                                intervalSeconds = entry.waveIntervalSeconds!!.first(),
                                totalRounds = entry.defaultSetCount.coerceAtLeast(1),
                                prepCountdownSeconds = draftConfig.prepCountdownSeconds,
                                soundEnabled = draftConfig.soundEnabled,
                                vibrationEnabled = draftConfig.vibrationEnabled,
                                workoutLabel = entry.title.trim(),
                                sourceBlockKey = entry.blockKey,
                                origin = draftConfig.origin,
                                perRoundIntervalSeconds = entry.waveIntervalSeconds,
                                perRoundLabels = entry.perRoundLabels,
                                schedulePatternLabel = entry.schedulePatternLabel,
                                perRoundScheduleSource = entry.perRoundScheduleSource
                            )
                        }
                        TimerMode.entries.forEach { mode ->
                            FilterChip(
                                selected = draftConfig.mode == mode,
                                onClick = {
                                    val modeDefaults = defaultConfigForMode(
                                        mode = mode,
                                        soundEnabled = draftConfig.soundEnabled,
                                        vibrationEnabled = draftConfig.vibrationEnabled
                                    )
                                    draftConfig = if (isWarmupSelected) {
                                        modeDefaults.copy(
                                            targetMinutes = if (mode == TimerMode.TIME_CAP) {
                                                WorkoutWarmupDefaults.DEFAULT_TARGET_MINUTES
                                            } else {
                                                modeDefaults.targetMinutes
                                            },
                                            totalRounds = if (mode == TimerMode.TIME_CAP) 1 else modeDefaults.totalRounds,
                                            prepCountdownSeconds = draftConfig.prepCountdownSeconds,
                                            workoutLabel = WorkoutTimerQueueBuilder.WARMUP_TITLE,
                                            sourceBlockKey = WorkoutTimerQueueBuilder.WARMUP_BLOCK_KEY
                                        )
                                    } else if (mode == TimerMode.EMOM && anchoredScheduleConfig != null) {
                                        anchoredScheduleConfig
                                    } else {
                                        val anchorRounds = (anchoredEntry?.defaultSetCount ?: draftConfig.totalRounds).coerceAtLeast(1)
                                        modeDefaults.copy(
                                            intervalSeconds = if (mode == TimerMode.EMOM) {
                                                WorkoutTimerQueueBuilder.DEFAULT_EXMOM_INTERVAL_SECONDS
                                            } else {
                                                modeDefaults.intervalSeconds
                                            },
                                            totalRounds = if (mode == TimerMode.EMOM) anchorRounds else modeDefaults.totalRounds,
                                            prepCountdownSeconds = draftConfig.prepCountdownSeconds,
                                            workoutLabel = anchoredEntry?.title?.trim() ?: draftConfig.workoutLabel,
                                            sourceBlockKey = anchoredEntry?.blockKey ?: draftConfig.sourceBlockKey
                                        )
                                    }
                                },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    val anchoredResetConfig = if (!isWarmupSelected) {
                        (selectedAnchor as? TimerQueueAnchor.Block)?.let { sessionBlocks.getOrNull(it.index) }
                            ?.takeIf { !it.waveIntervalSeconds.isNullOrEmpty() }
                            ?.let { entry ->
                                WorkoutTimerConfig(
                                    mode = TimerMode.EMOM,
                                    intervalSeconds = entry.waveIntervalSeconds!!.first(),
                                    totalRounds = entry.defaultSetCount.coerceAtLeast(1),
                                    perRoundIntervalSeconds = entry.waveIntervalSeconds,
                                    perRoundLabels = entry.perRoundLabels,
                                    schedulePatternLabel = entry.schedulePatternLabel,
                                    perRoundScheduleSource = entry.perRoundScheduleSource
                                )
                            }
                    } else {
                        null
                    }
                    TimerModeSetupForm(
                        config = draftConfig,
                        onConfigChange = { draftConfig = it },
                        showPrepAndAlertOptions = false,
                        isWarmupMode = isWarmupSelected,
                        resetToRoutineConfig = anchoredResetConfig
                    )

                    Text("3-2-1 Prep Countdown:", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0, 3, 5, 10).forEach { prep ->
                            FilterChip(
                                selected = draftConfig.prepCountdownSeconds == prep,
                                onClick = { draftConfig = draftConfig.copy(prepCountdownSeconds = prep) },
                                label = { Text(if (prep == 0) "No prep" else "${prep}s prep") }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Audio Beeps", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = draftConfig.soundEnabled,
                            onCheckedChange = { enabled ->
                                draftConfig = draftConfig.copy(soundEnabled = enabled)
                                draftQueuedStages = draftQueuedStages.map { stage ->
                                    stage.copy(config = stage.config.copy(soundEnabled = enabled))
                                }
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Vibration", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = draftConfig.vibrationEnabled,
                            onCheckedChange = { enabled ->
                                draftConfig = draftConfig.copy(vibrationEnabled = enabled)
                                draftQueuedStages = draftQueuedStages.map { stage ->
                                    stage.copy(config = stage.config.copy(vibrationEnabled = enabled))
                                }
                            }
                        )
                    }

                    if (isWarmupSelected) {
                        val cleanSavedDefaults = warmupDefaults.sanitized()
                        val draftDefaultsCandidate = WorkoutWarmupDefaults(
                            enabledByDefault = cleanSavedDefaults.enabledByDefault,
                            mode = draftConfig.mode,
                            targetMinutes = draftConfig.targetMinutes,
                            intervalSeconds = draftConfig.intervalSeconds,
                            workSeconds = draftConfig.workSeconds,
                            restSeconds = draftConfig.restSeconds,
                            totalRounds = draftConfig.totalRounds
                        ).sanitized()

                        WarmupDefaultsCard(
                            savedDefaults = cleanSavedDefaults,
                            showSaveAsDefault = draftDefaultsCandidate != cleanSavedDefaults,
                            showResetFactory = cleanSavedDefaults != WorkoutWarmupDefaults.FACTORY_DEFAULT,
                            showSavedFeedback = showDefaultsSavedNotice,
                            onToggleEnabledByDefault = { enabled ->
                                onSaveWarmupDefaults(cleanSavedDefaults.copy(enabledByDefault = enabled))
                            },
                            onSaveAsDefault = {
                                onSaveWarmupDefaults(draftDefaultsCandidate)
                                showDefaultsSavedNotice = true
                            },
                            onResetFactoryDefaults = {
                                onResetWarmupDefaults()
                                showDefaultsSavedNotice = false
                                reAnchorTo(TimerQueueAnchor.Warmup, WorkoutWarmupDefaults.FACTORY_DEFAULT, cleanDefaultTransition)
                            }
                        )
                    }

                    val preStartBulkState = ContinuousTimerUiResolver.resolvePreStartBulkTransitionUiState(
                        startingConfig = draftConfig,
                        queuedStages = draftQueuedStages
                    )
                    if (preStartBulkState.showControls) {
                        BlockTransitionsCard(
                            bulkState = preStartBulkState,
                            isWarmupStarting = isWarmupSelected,
                            showSaveAsDefault = preStartBulkState.uniformSeconds != null &&
                                preStartBulkState.uniformSeconds != cleanDefaultTransition,
                            showResetFactory = cleanDefaultTransition != WorkoutTimerQueueBuilder.DEFAULT_TRANSITION_SECONDS,
                            showSavedFeedback = showTransitionDefaultSavedNotice,
                            onSelectPreset = { secs ->
                                updateAllEligibleTransitions(secs)
                                showTransitionDefaultSavedNotice = false
                            },
                            onOpenCustomPicker = {
                                preStartTransitionDialog = PreStartTransitionDialogTarget.Bulk
                            },
                            onSaveAsDefault = {
                                preStartBulkState.uniformSeconds?.let { uniform ->
                                    onSaveDefaultTransitionSeconds(uniform)
                                    showTransitionDefaultSavedNotice = true
                                }
                            },
                            onResetFactoryDefault = {
                                onResetDefaultTransitionSeconds()
                                showTransitionDefaultSavedNotice = false
                                updateAllEligibleTransitions(
                                    secs = WorkoutTimerQueueBuilder.DEFAULT_TRANSITION_SECONDS,
                                    baselineDefault = WorkoutTimerQueueBuilder.DEFAULT_TRANSITION_SECONDS
                                )
                            }
                        )
                    }

                    HorizontalDivider()

                    WorkoutQueueTimelinePreview(
                        startingConfig = draftConfig,
                        queuedStages = draftQueuedStages,
                        onEditStage = { stage -> editTarget = QueueSheetEditTarget.EditPreStart(stage) },
                        onRemoveStage = ::removePreStartStageWithUndo,
                        onAddStage = { editTarget = QueueSheetEditTarget.AddPreStart },
                        showResetDefaults = hasCustomizedQueue,
                        onResetDefaults = { reAnchorTo(selectedAnchor, warmupDefaults, cleanDefaultTransition) },
                        onMoveStage = ::movePreStartStage,
                        onOpenReorderQueue = { showReorderQueueSheet = true },
                        onEditStageTransition = { stage ->
                            preStartTransitionDialog = PreStartTransitionDialogTarget.SingleStage(stage)
                        }
                    )

                    val preStartEta = WorkoutFinishEtaResolver.resolvePreStartEta(
                        startingConfig = draftConfig,
                        queuedStages = draftQueuedStages,
                        lastRoutineDurationSeconds = lastRoutineDurationSeconds,
                        sessionStartedAtEpochMillis = sessionStartedAtEpochMillis,
                        nowMillis = currentWallClockMillis
                    )
                    if (preStartEta != null) {
                        WorkoutFinishEtaStrip(etaState = preStartEta)
                    }

                    val totalBlocksCount = 1 + draftQueuedStages.size
                    val totalQueueSecs = WorkoutTimerQueueBuilder.calculateQueueTotalSeconds(
                        startingConfig = draftConfig,
                        queuedStages = draftQueuedStages
                    )
                    val startLabel = if (totalBlocksCount > 1) {
                        val unitLabel = if (isWarmupSelected) "Stages" else "Blocks"
                        "START QUEUE ($totalBlocksCount $unitLabel • ${ContinuousTimerUiResolver.formatClock(totalQueueSecs)})"
                    } else {
                        "START TIMER"
                    }

                    Button(
                        onClick = {
                            val syncedQueue = draftQueuedStages.map { stage ->
                                stage.copy(
                                    config = stage.config.copy(
                                        soundEnabled = draftConfig.soundEnabled,
                                        vibrationEnabled = draftConfig.vibrationEnabled
                                    )
                                ).stamped()
                            }
                            timerEngine.configureQueue(
                                draftConfig.stamped(),
                                syncedQueue
                            )
                            timerEngine.start()
                            onStartService()
                        },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = startLabel,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                // Fallback when opened without session block context
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Timer Setup",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TimerMode.entries.forEach { mode ->
                            FilterChip(
                                selected = draftConfig.mode == mode,
                                onClick = {
                                    draftConfig = defaultConfigForMode(
                                        mode = mode,
                                        soundEnabled = draftConfig.soundEnabled,
                                        vibrationEnabled = draftConfig.vibrationEnabled
                                    ).copy(
                                        prepCountdownSeconds = draftConfig.prepCountdownSeconds,
                                        workoutLabel = prefillTitle
                                    )
                                },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    TimerModeSetupForm(
                        config = draftConfig,
                        onConfigChange = { updated ->
                            draftConfig = updated
                            draftQueuedStages = draftQueuedStages.map { stage ->
                                stage.copy(
                                    config = stage.config.copy(
                                        soundEnabled = updated.soundEnabled,
                                        vibrationEnabled = updated.vibrationEnabled
                                    )
                                )
                            }
                        },
                        showPrepAndAlertOptions = true
                    )

                    val preStartBulkState = ContinuousTimerUiResolver.resolvePreStartBulkTransitionUiState(
                        startingConfig = draftConfig,
                        queuedStages = draftQueuedStages
                    )
                    if (preStartBulkState.showControls) {
                        BlockTransitionsCard(
                            bulkState = preStartBulkState,
                            isWarmupStarting = false,
                            showSaveAsDefault = preStartBulkState.uniformSeconds != null &&
                                preStartBulkState.uniformSeconds != cleanDefaultTransition,
                            showResetFactory = cleanDefaultTransition != WorkoutTimerQueueBuilder.DEFAULT_TRANSITION_SECONDS,
                            showSavedFeedback = showTransitionDefaultSavedNotice,
                            onSelectPreset = { secs ->
                                updateAllEligibleTransitions(secs)
                                showTransitionDefaultSavedNotice = false
                            },
                            onOpenCustomPicker = {
                                preStartTransitionDialog = PreStartTransitionDialogTarget.Bulk
                            },
                            onSaveAsDefault = {
                                preStartBulkState.uniformSeconds?.let { uniform ->
                                    onSaveDefaultTransitionSeconds(uniform)
                                    showTransitionDefaultSavedNotice = true
                                }
                            },
                            onResetFactoryDefault = {
                                onResetDefaultTransitionSeconds()
                                showTransitionDefaultSavedNotice = false
                                updateAllEligibleTransitions(
                                    secs = WorkoutTimerQueueBuilder.DEFAULT_TRANSITION_SECONDS,
                                    baselineDefault = WorkoutTimerQueueBuilder.DEFAULT_TRANSITION_SECONDS
                                )
                            }
                        )
                    }

                    HorizontalDivider()

                    WorkoutQueueTimelinePreview(
                        startingConfig = draftConfig,
                        queuedStages = draftQueuedStages,
                        onEditStage = { stage -> editTarget = QueueSheetEditTarget.EditPreStart(stage) },
                        onRemoveStage = ::removePreStartStageWithUndo,
                        onAddStage = { editTarget = QueueSheetEditTarget.AddPreStart },
                        onMoveStage = ::movePreStartStage,
                        onOpenReorderQueue = { showReorderQueueSheet = true },
                        onEditStageTransition = { stage ->
                            preStartTransitionDialog = PreStartTransitionDialogTarget.SingleStage(stage)
                        }
                    )

                    if (timerOrigin == TimerOrigin.LOG_SESSION) {
                        val fallbackPreStartEta = WorkoutFinishEtaResolver.resolvePreStartEta(
                            startingConfig = draftConfig,
                            queuedStages = draftQueuedStages,
                            lastRoutineDurationSeconds = lastRoutineDurationSeconds,
                            sessionStartedAtEpochMillis = sessionStartedAtEpochMillis,
                            nowMillis = currentWallClockMillis
                        )
                        if (fallbackPreStartEta != null) {
                            WorkoutFinishEtaStrip(etaState = fallbackPreStartEta)
                        }
                    }

                    Button(
                        onClick = {
                            val syncedQueue = draftQueuedStages.map { stage ->
                                stage.copy(
                                    config = stage.config.copy(
                                        soundEnabled = draftConfig.soundEnabled,
                                        vibrationEnabled = draftConfig.vibrationEnabled
                                    )
                                ).stamped()
                            }
                            timerEngine.configureQueue(
                                draftConfig.copy(workoutLabel = prefillTitle).stamped(),
                                syncedQueue
                            )
                            timerEngine.start()
                            onStartService()
                        },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("START TIMER", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }

    val activeEditTarget = editTarget
    if (activeEditTarget != null) {
        val existingStage = when (activeEditTarget) {
            is QueueSheetEditTarget.EditPreStart -> activeEditTarget.stage
            is QueueSheetEditTarget.EditLive -> activeEditTarget.stage
            QueueSheetEditTarget.AddPreStart,
            QueueSheetEditTarget.AddLive,
            QueueSheetEditTarget.ContinueFromFinished -> null
        }
        val isContinue = activeEditTarget is QueueSheetEditTarget.ContinueFromFinished
        val soundEnabled = if (isEngineActive) snapshot.activeConfig.soundEnabled else draftConfig.soundEnabled
        val vibrationEnabled = if (isEngineActive) snapshot.activeConfig.vibrationEnabled else draftConfig.vibrationEnabled

        NextModeConfigSheet(
            existingStage = existingStage,
            baseSoundEnabled = soundEnabled,
            baseVibrationEnabled = vibrationEnabled,
            isContinueFromFinished = isContinue,
            defaultTransitionSeconds = cleanDefaultTransition,
            onDismiss = { editTarget = null },
            onSaveStage = { saved ->
                when (activeEditTarget) {
                    is QueueSheetEditTarget.EditPreStart -> {
                        draftQueuedStages = draftQueuedStages.map {
                            if (it.id == activeEditTarget.stage.id) saved.copy(id = it.id) else it
                        }
                        if (!hasSessionBlocks) {
                            timerEngine.setQueuedStages(draftQueuedStages)
                        }
                        hasCustomizedQueue = true
                    }
                    QueueSheetEditTarget.AddPreStart -> {
                        draftQueuedStages = draftQueuedStages + saved
                        if (!hasSessionBlocks) {
                            timerEngine.setQueuedStages(draftQueuedStages)
                        }
                        hasCustomizedQueue = true
                    }
                    is QueueSheetEditTarget.EditLive -> {
                        timerEngine.updateQueuedStage(activeEditTarget.stage.id, saved.stamped())
                    }
                    QueueSheetEditTarget.AddLive -> {
                        timerEngine.appendQueuedStage(saved.stamped())
                    }
                    QueueSheetEditTarget.ContinueFromFinished -> {
                        if (snapshot.phase == TimerPhase.FINISHED) {
                            timerEngine.continueFromFinished(saved.config.stamped(), saved.transitionSeconds)
                            onStartService()
                        } else {
                            timerEngine.appendQueuedStage(saved.stamped())
                        }
                    }
                }
            },
            onClearStage = {
                when (activeEditTarget) {
                    is QueueSheetEditTarget.EditPreStart -> {
                        removePreStartStageWithUndo(activeEditTarget.stage.id)
                    }
                    is QueueSheetEditTarget.EditLive -> {
                        removeLiveStageWithUndo(activeEditTarget.stage.id)
                    }
                    else -> {}
                }
            }
        )
    }

    preStartTransitionDialog?.let { target ->
        when (target) {
            is PreStartTransitionDialogTarget.SingleStage -> {
                val stageTitle = target.stage.config.workoutLabel.ifBlank { target.stage.config.mode.label }
                DurationTapToTypeDialog(
                    title = "Transition before $stageTitle",
                    initialSeconds = target.stage.transitionSeconds,
                    minSeconds = WorkoutTimerQueueBuilder.MIN_TRANSITION_SECONDS,
                    maxSeconds = WorkoutTimerQueueBuilder.MAX_TRANSITION_SECONDS,
                    helperText = "Pick a preset or enter 0–3600 seconds (0s starts immediately).",
                    quickPresetSeconds = ContinuousTimerUiResolver.QUICK_TRANSITION_SECONDS,
                    onDismiss = { preStartTransitionDialog = null },
                    onConfirm = { secs ->
                        val sanitized = WorkoutTimerQueueBuilder.sanitizeTransitionSeconds(secs)
                        draftQueuedStages = draftQueuedStages.map {
                            if (it.id == target.stage.id) it.copy(transitionSeconds = sanitized) else it
                        }
                        if (!hasSessionBlocks) {
                            timerEngine.setQueuedStages(draftQueuedStages)
                        }
                        hasCustomizedQueue = true
                        showTransitionDefaultSavedNotice = false
                    }
                )
            }
            PreStartTransitionDialogTarget.Bulk -> {
                val bulkState = ContinuousTimerUiResolver.resolvePreStartBulkTransitionUiState(
                    startingConfig = draftConfig,
                    queuedStages = draftQueuedStages
                )
                DurationTapToTypeDialog(
                    title = bulkState.dialogTitle,
                    initialSeconds = bulkState.uniformSeconds ?: cleanDefaultTransition,
                    minSeconds = WorkoutTimerQueueBuilder.MIN_TRANSITION_SECONDS,
                    maxSeconds = WorkoutTimerQueueBuilder.MAX_TRANSITION_SECONDS,
                    helperText = if (draftConfig.isWarmupStage) {
                        "Updates all block-to-block transitions (Warm-up → Block 1 stays 0s)."
                    } else {
                        "Sets all block-to-block transitions uniformly (0–3600s)."
                    },
                    quickPresetSeconds = ContinuousTimerUiResolver.QUICK_TRANSITION_SECONDS,
                    onDismiss = { preStartTransitionDialog = null },
                    onConfirm = { secs ->
                        updateAllEligibleTransitions(secs)
                        showTransitionDefaultSavedNotice = false
                    }
                )
            }
        }
    }

    if (showReorderQueueSheet) {
        val currentQueue = if (isEngineActive) snapshot.queuedStages else draftQueuedStages
        val reorderRows = currentQueue.map { stage ->
            val title = stage.config.workoutLabel.ifBlank { stage.config.mode.label }
            val transitionSummary = if (stage.transitionSeconds <= 0) {
                "0s transition"
            } else {
                "${ContinuousTimerUiResolver.formatClock(stage.transitionSeconds)} transition"
            }
            ReorderableRowItem(
                key = stage.id,
                title = title,
                badgeLabel = stage.config.mode.label.uppercase(),
                badgeTone = RecoveryBadgeTone.PRIMARY,
                subtitle = "$transitionSummary · ${ContinuousTimerUiResolver.formatCompactModeSummary(stage.config.copy(workoutLabel = ""))}"
            )
        }
        ReorderItemsSheet(
            title = "Reorder Timer Queue",
            subtitle = "Drag handles or tap arrows to set upcoming block order.",
            items = reorderRows,
            onDismiss = { showReorderQueueSheet = false },
            onApplyOrder = { orderedIds ->
                if (isEngineActive) {
                    timerEngine.reorderQueuedStages(orderedIds)
                } else {
                    val byId = draftQueuedStages.associateBy { it.id }
                    val seen = HashSet<String>(orderedIds.size)
                    val reordered = buildList {
                        orderedIds.forEach { id ->
                            if (seen.add(id)) {
                                byId[id]?.let { add(it) }
                            }
                        }
                        draftQueuedStages.forEach { existing ->
                            if (seen.add(existing.id)) add(existing)
                        }
                    }
                    draftQueuedStages = reordered
                    if (!hasSessionBlocks) {
                        timerEngine.setQueuedStages(reordered)
                    }
                    hasCustomizedQueue = true
                }
                showReorderQueueSheet = false
                coroutineScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar("Timer queue updated", duration = SnackbarDuration.Short)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockTransitionsCard(
    bulkState: BulkTransitionAdjustmentUiState,
    isWarmupStarting: Boolean,
    showSaveAsDefault: Boolean,
    showResetFactory: Boolean,
    showSavedFeedback: Boolean,
    onSelectPreset: (Int) -> Unit,
    onOpenCustomPicker: () -> Unit,
    onSaveAsDefault: () -> Unit,
    onResetFactoryDefault: () -> Unit
) {
    val transitionAccent = resolveTransitionAccentColor()
    val transitionContainer = resolveTransitionContainerColor()
    val transitionContent = if (isAppDarkTheme()) OchreOnContainerDark else OchreOnContainerLight
    val valueContainer = if (bulkState.isMixed) transitionContainer else MaterialTheme.colorScheme.surfaceVariant
    val valueContent = if (bulkState.isMixed) transitionContent else MaterialTheme.colorScheme.onSurface
    val valueBorder = if (bulkState.isMixed) BorderStroke(1.dp, transitionAccent.copy(alpha = 0.7f)) else null
    val scopeNoun = if (bulkState.eligibleCount == 1) "transition" else "transitions"
    val subtitle = buildString {
        append("Applies to ${bulkState.eligibleCount} block $scopeNoun")
        if (isWarmupStarting) {
            append(" • Warm-up → Block 1 stays 0s")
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = bulkState.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    onClick = onOpenCustomPicker,
                    shape = RoundedCornerShape(10.dp),
                    color = valueContainer,
                    contentColor = valueContent,
                    border = valueBorder,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 72.dp, minHeight = 48.dp)
                        .semantics(mergeDescendants = true) {
                            contentDescription = "Edit block transitions, currently ${bulkState.displayValueLabel}"
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = bulkState.displayValueLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ContinuousTimerUiResolver.QUICK_TRANSITION_SECONDS.forEach { secs ->
                    FilterChip(
                        selected = bulkState.uniformSeconds == secs,
                        onClick = { onSelectPreset(secs) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        label = { Text(ContinuousTimerUiResolver.formatTransitionQuickOption(secs)) }
                    )
                }
            }

            AnimatedVisibility(visible = showSaveAsDefault || showResetFactory || showSavedFeedback) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (showSaveAsDefault) {
                        FilledTonalButton(
                            onClick = onSaveAsDefault,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .align(Alignment.CenterVertically),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "Save as Default",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    if (showResetFactory) {
                        TextButton(
                            onClick = onResetFactoryDefault,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .align(Alignment.CenterVertically)
                        ) {
                            Text(
                                text = "Reset (2m)",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    if (showSavedFeedback) {
                        Text(
                            text = "Default saved",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WarmupDefaultsCard(
    savedDefaults: WorkoutWarmupDefaults,
    showSaveAsDefault: Boolean,
    showResetFactory: Boolean,
    showSavedFeedback: Boolean,
    onToggleEnabledByDefault: (Boolean) -> Unit,
    onSaveAsDefault: () -> Unit,
    onResetFactoryDefaults: () -> Unit
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(
                        value = savedDefaults.enabledByDefault,
                        role = Role.Switch,
                        onValueChange = onToggleEnabledByDefault
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Pre-select Warm-up by default",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = ContinuousTimerUiResolver.formatWarmupDefaultsSummary(savedDefaults),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Switch(
                    checked = savedDefaults.enabledByDefault,
                    // Row-level `toggleable` owns the click + merged TalkBack semantics.
                    onCheckedChange = null,
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }

            AnimatedVisibility(visible = showSaveAsDefault || showResetFactory || showSavedFeedback) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (showSaveAsDefault) {
                        FilledTonalButton(
                            onClick = onSaveAsDefault,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .align(Alignment.CenterVertically),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "Save as Default",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    if (showResetFactory) {
                        TextButton(
                            onClick = onResetFactoryDefaults,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .align(Alignment.CenterVertically)
                        ) {
                            Text(
                                text = "Reset (15m Cap)",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    if (showSavedFeedback) {
                        Text(
                            text = "Defaults saved",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }
                }
            }
        }
    }
}
