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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fractanomics.crosstraining.ui.theme.OchreOnContainerDark
import com.fractanomics.crosstraining.ui.theme.OchreOnContainerLight
import com.fractanomics.crosstraining.ui.theme.isAppDarkTheme
import com.fractanomics.crosstraining.ui.timer.ContinuousTimerUiResolver
import com.fractanomics.crosstraining.ui.timer.QueuedTimerStage
import com.fractanomics.crosstraining.ui.timer.SessionTimerBlockEntry
import com.fractanomics.crosstraining.ui.timer.TimerEngine
import com.fractanomics.crosstraining.ui.timer.TimerMode
import com.fractanomics.crosstraining.ui.timer.TimerOrigin
import com.fractanomics.crosstraining.ui.timer.WorkoutTimerConfig
import com.fractanomics.crosstraining.ui.timer.TimerPhase
import com.fractanomics.crosstraining.ui.timer.TimerQueueAnchor
import com.fractanomics.crosstraining.ui.timer.WorkoutTimerQueueBuilder
import com.fractanomics.crosstraining.ui.timer.WorkoutWarmupDefaults
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private sealed class QueueSheetEditTarget {
    data class EditPreStart(val stage: QueuedTimerStage) : QueueSheetEditTarget()
    data object AddPreStart : QueueSheetEditTarget()
    data class EditLive(val stage: QueuedTimerStage) : QueueSheetEditTarget()
    data object AddLive : QueueSheetEditTarget()
    data object ContinueFromFinished : QueueSheetEditTarget()
}

/**
 * In-session modal bottom sheet presenting:
 * - Routine-aware pre-start queue setup with Block Anchor Strip, 6-mode starting configurator
 *   (defaulting to E3MOM × sets), and editable auto-extrapolated remaining queue (`1:00` transitions);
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
    onStartService: () -> Unit = {},
    timerOrigin: TimerOrigin = TimerOrigin.LOG_SESSION
) {
    fun WorkoutTimerConfig.stamped(): WorkoutTimerConfig = copy(origin = timerOrigin)
    fun QueuedTimerStage.stamped(): QueuedTimerStage = copy(config = config.stamped())
    val snapshot by timerEngine.snapshot.collectAsStateWithLifecycle()
    val isEngineActive = snapshot.phase != TimerPhase.IDLE
    var editTarget by remember { mutableStateOf<QueueSheetEditTarget?>(null) }
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showReorderQueueSheet by remember { mutableStateOf(false) }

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
                    baseConfig = baseConfig
                )
                is TimerQueueAnchor.Block -> WorkoutTimerQueueBuilder.buildFromAnchor(
                    entries = sessionBlocks,
                    anchorIndex = safeInitialAnchor.index,
                    baseConfig = baseConfig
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
                    onOpenReorderQueue = { showReorderQueueSheet = true }
                )
            } else if (hasSessionBlocks) {
                // Routine-aware Block Anchor Strip + Starting Configurator + Extrapolated Queue Timeline
                val isWarmupSelected = selectedAnchor is TimerQueueAnchor.Warmup
                val reAnchorTo: (TimerQueueAnchor, WorkoutWarmupDefaults) -> Unit = { target, defaultsToUse ->
                    val rebuilt = when (target) {
                        TimerQueueAnchor.Warmup -> WorkoutTimerQueueBuilder.buildFromWarmup(
                            entries = sessionBlocks,
                            warmupDefaults = defaultsToUse,
                            baseConfig = draftConfig
                        )
                        is TimerQueueAnchor.Block -> WorkoutTimerQueueBuilder.buildFromAnchor(
                            entries = sessionBlocks,
                            anchorIndex = target.index,
                            baseConfig = draftConfig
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
                                    onClick = { reAnchorTo(TimerQueueAnchor.Warmup, warmupDefaults) },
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
                                onClick = { reAnchorTo(TimerQueueAnchor.Block(idx), warmupDefaults) },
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

                    TimerModeSetupForm(
                        config = draftConfig,
                        onConfigChange = { draftConfig = it },
                        showPrepAndAlertOptions = false,
                        isWarmupMode = isWarmupSelected
                    )

                    if (isWarmupSelected && draftQueuedStages.isNotEmpty()) {
                        val block1Transition = draftQueuedStages.first().transitionSeconds
                        Text("Transition to Block 1:", style = MaterialTheme.typography.labelMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ContinuousTimerUiResolver.QUICK_TRANSITION_SECONDS.forEach { secs ->
                                FilterChip(
                                    selected = block1Transition == secs,
                                    onClick = {
                                        draftQueuedStages = draftQueuedStages.mapIndexed { idx, stage ->
                                            if (idx == 0) stage.copy(transitionSeconds = secs) else stage
                                        }
                                        // Never clear a prior customization (removed/edited/added stages)
                                        // just because the Block 1 transition matches the saved default.
                                        hasCustomizedQueue = hasCustomizedQueue ||
                                            secs != warmupDefaults.transitionAfterSeconds
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    label = { Text(ContinuousTimerUiResolver.formatTransitionQuickOption(secs)) }
                                )
                            }
                        }
                    }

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
                        val firstTransitionSecs = draftQueuedStages.firstOrNull()?.transitionSeconds
                            ?: cleanSavedDefaults.transitionAfterSeconds
                        val draftDefaultsCandidate = WorkoutWarmupDefaults(
                            enabledByDefault = cleanSavedDefaults.enabledByDefault,
                            mode = draftConfig.mode,
                            targetMinutes = draftConfig.targetMinutes,
                            intervalSeconds = draftConfig.intervalSeconds,
                            workSeconds = draftConfig.workSeconds,
                            restSeconds = draftConfig.restSeconds,
                            totalRounds = draftConfig.totalRounds,
                            transitionAfterSeconds = firstTransitionSecs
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
                                reAnchorTo(TimerQueueAnchor.Warmup, WorkoutWarmupDefaults.FACTORY_DEFAULT)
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
                        onResetDefaults = { reAnchorTo(selectedAnchor, warmupDefaults) },
                        onMoveStage = ::movePreStartStage,
                        onOpenReorderQueue = { showReorderQueueSheet = true }
                    )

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

                    HorizontalDivider()

                    WorkoutQueueTimelinePreview(
                        startingConfig = draftConfig,
                        queuedStages = draftQueuedStages,
                        onEditStage = { stage -> editTarget = QueueSheetEditTarget.EditPreStart(stage) },
                        onRemoveStage = ::removePreStartStageWithUndo,
                        onAddStage = { editTarget = QueueSheetEditTarget.AddPreStart },
                        onMoveStage = ::movePreStartStage,
                        onOpenReorderQueue = { showReorderQueueSheet = true }
                    )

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
