package com.fractanomics.crosstraining.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fractanomics.crosstraining.ui.components.ActiveContinuousTimerCard
import com.fractanomics.crosstraining.ui.components.DurationTapToTypeDialog
import com.fractanomics.crosstraining.ui.components.NextModeConfigSheet
import com.fractanomics.crosstraining.ui.components.RecoveryBadgeTone
import com.fractanomics.crosstraining.ui.components.ReorderItemsSheet
import com.fractanomics.crosstraining.ui.components.ReorderableRowItem
import com.fractanomics.crosstraining.ui.components.TimerModeSetupForm
import com.fractanomics.crosstraining.ui.components.WorkoutQueueTimelinePreview
import com.fractanomics.crosstraining.ui.components.defaultConfigForMode
import com.fractanomics.crosstraining.ui.components.showUndoSnackbar
import com.fractanomics.crosstraining.ui.timer.ContinuousTimerUiResolver
import com.fractanomics.crosstraining.ui.timer.NotificationPermissionHelper
import com.fractanomics.crosstraining.ui.timer.QueuedTimerStage
import com.fractanomics.crosstraining.ui.timer.TimerEngineProvider
import com.fractanomics.crosstraining.ui.timer.asStandaloneQuickTimer
import com.fractanomics.crosstraining.ui.timer.TimerMode
import com.fractanomics.crosstraining.ui.timer.TimerPhase
import com.fractanomics.crosstraining.ui.timer.TimerService
import com.fractanomics.crosstraining.ui.timer.WorkoutTimerConfig
import com.fractanomics.crosstraining.ui.timer.WorkoutTimerQueueBuilder
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import com.fractanomics.crosstraining.ui.ActiveIsometricTimerContext
import com.fractanomics.crosstraining.ui.IsometricTimerLaunchRequest
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimerScreen(
    outerPadding: PaddingValues,
    onOpenDrawer: () -> Unit = {},
    defaultTransitionSeconds: Int = WorkoutTimerQueueBuilder.DEFAULT_TRANSITION_SECONDS,
    pendingIsometricLaunch: IsometricTimerLaunchRequest? = null,
    activeIsometricContext: ActiveIsometricTimerContext? = null,
    onConsumeIsometricLaunch: () -> IsometricTimerLaunchRequest? = { null },
    onSetActiveIsometricContext: (ActiveIsometricTimerContext?) -> Unit = {},
    onLogIsometricDone: (ActiveIsometricTimerContext) -> Unit = {}
) {
    val context = LocalContext.current
    val timerEngine = remember { TimerEngineProvider.get(context) }
    val snapshot by timerEngine.snapshot.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var draftConfig by remember {
        mutableStateOf(
            timerEngine.currentConfig.asStandaloneQuickTimer().copy(
                soundEnabled = false,
                vibrationEnabled = false
            )
        )
    }
    var conflictIsometricRequest by remember { mutableStateOf<IsometricTimerLaunchRequest?>(null) }
    var editingStage by remember { mutableStateOf<QueuedTimerStage?>(null) }
    var editingTransitionStage by remember { mutableStateOf<QueuedTimerStage?>(null) }
    var showNextModeSheet by remember { mutableStateOf(false) }
    var continueFromFinishedMode by remember { mutableStateOf(false) }
    var showReorderQueueSheet by remember { mutableStateOf(false) }

    fun applyIsometricPreset(req: IsometricTimerLaunchRequest, forceReplace: Boolean) {
        val prefilled = WorkoutTimerConfig(
            mode = TimerMode.TABATA,
            workSeconds = req.workSeconds,
            restSeconds = req.restSeconds,
            totalRounds = req.totalRounds,
            prepCountdownSeconds = 5,
            soundEnabled = false,
            vibrationEnabled = false,
            workoutLabel = req.exerciseName
        )
        draftConfig = prefilled
        onSetActiveIsometricContext(
            ActiveIsometricTimerContext(
                exerciseId = req.exerciseId,
                exerciseName = req.exerciseName,
                sourceType = req.sourceType,
                routineId = req.routineId
            )
        )
        if (forceReplace) {
            timerEngine.replaceTimerQueue(prefilled, emptyList())
        } else {
            if (timerEngine.snapshot.value.phase == TimerPhase.FINISHED) {
                timerEngine.stopAndClearAll()
            }
            timerEngine.configureQueue(prefilled, emptyList())
        }
    }

    LaunchedEffect(pendingIsometricLaunch) {
        if (pendingIsometricLaunch != null) {
            val req = onConsumeIsometricLaunch() ?: return@LaunchedEffect
            val phase = timerEngine.snapshot.value.phase
            if (phase != TimerPhase.IDLE && phase != TimerPhase.FINISHED) {
                conflictIsometricRequest = req
            } else {
                applyIsometricPreset(req, forceReplace = false)
            }
        }
    }

    LaunchedEffect(snapshot.phase) {
        if (snapshot.phase == TimerPhase.IDLE) {
            val base = timerEngine.currentConfig.asStandaloneQuickTimer().copy(
                soundEnabled = false,
                vibrationEnabled = false
            )
            // Preserve workoutLabel when an isometric preset is active
            draftConfig = if (activeIsometricContext != null && timerEngine.currentConfig.workoutLabel.isNotBlank()) {
                base.copy(workoutLabel = timerEngine.currentConfig.workoutLabel)
            } else {
                base
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            TimerService.startService(context)
        }
    }

    val requestNotificationAndStartService: () -> Unit = {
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

    fun handleRemoveStageWithUndo(stageId: String) {
        val removed = timerEngine.removeQueuedStageWithSnapshot(stageId) ?: return
        val stageTitle = removed.stage.config.workoutLabel.ifBlank { removed.stage.config.mode.label }
        coroutineScope.launch {
            if (snackbarHostState.showUndoSnackbar("Removed $stageTitle", duration = SnackbarDuration.Long)) {
                val wasFinished = timerEngine.snapshot.value.phase == TimerPhase.FINISHED
                if (timerEngine.restoreQueuedStage(removed) && wasFinished && removed.transitionWasRunning) {
                    requestNotificationAndStartService()
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier.padding(bottom = outerPadding.calculateBottomPadding()),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Workout Timers") },
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Filled.Menu, contentDescription = "Open Menu")
                    }
                }
            )
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .padding(pad)
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (snapshot.phase == TimerPhase.IDLE) {
                // Setup view shown strictly when IDLE; collapses completely once running/transitioning/finished
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimerMode.entries.forEach { mode ->
                        FilterChip(
                            selected = draftConfig.mode == mode,
                            onClick = {
                                val nextCfg = defaultConfigForMode(
                                    mode = mode,
                                    soundEnabled = draftConfig.soundEnabled,
                                    vibrationEnabled = draftConfig.vibrationEnabled
                                ).copy(prepCountdownSeconds = draftConfig.prepCountdownSeconds)
                                draftConfig = nextCfg
                                timerEngine.configureQueue(nextCfg, snapshot.queuedStages)
                            },
                            label = { Text(mode.label) }
                        )
                    }
                }

                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        TimerModeSetupForm(
                            config = draftConfig,
                            onConfigChange = { updated ->
                                draftConfig = updated
                                timerEngine.configureQueue(updated, snapshot.queuedStages)
                            },
                            showPrepAndAlertOptions = true
                        )

                        HorizontalDivider()

                        WorkoutQueueTimelinePreview(
                            startingConfig = draftConfig,
                            queuedStages = snapshot.queuedStages,
                            onEditStage = { stage ->
                                editingStage = stage
                                continueFromFinishedMode = false
                                showNextModeSheet = true
                            },
                            onRemoveStage = ::handleRemoveStageWithUndo,
                            onAddStage = {
                                editingStage = null
                                continueFromFinishedMode = false
                                showNextModeSheet = true
                            },
                            onMoveStage = { stageId, delta ->
                                timerEngine.moveQueuedStage(stageId, delta)
                            },
                            onOpenReorderQueue = { showReorderQueueSheet = true },
                            onEditStageTransition = { stage -> editingTransitionStage = stage }
                        )

                        Button(
                            onClick = {
                                val startCfg = draftConfig.asStandaloneQuickTimer().let { base ->
                                    if (activeIsometricContext != null && draftConfig.workoutLabel.isNotBlank()) {
                                        base.copy(workoutLabel = draftConfig.workoutLabel)
                                    } else base
                                }
                                timerEngine.configureQueue(
                                    startCfg,
                                    // A drawer Quick Timer never records into the Log Session, queued stages included.
                                    timerEngine.snapshot.value.queuedStages.map {
                                        it.copy(config = it.config.asStandaloneQuickTimer())
                                    }
                                )
                                timerEngine.start()
                                requestNotificationAndStartService()
                            },
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("START TIMER", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                }
            } else {
                // Active / Transition / Finished unified card
                ActiveContinuousTimerCard(
                    snapshot = snapshot,
                    timerEngine = timerEngine,
                    onStartService = requestNotificationAndStartService,
                    onOpenQueueSheet = { fromFinished ->
                        editingStage = if (fromFinished) null else snapshot.queuedNextStage
                        continueFromFinishedMode = fromFinished
                        showNextModeSheet = true
                    },
                    onEditQueuedStage = { stage ->
                        editingStage = stage
                        continueFromFinishedMode = false
                        showNextModeSheet = true
                    },
                    onRemoveQueuedStage = ::handleRemoveStageWithUndo,
                    onAddQueuedStage = { fromFinished ->
                        editingStage = null
                        continueFromFinishedMode = fromFinished
                        showNextModeSheet = true
                    },
                    onMoveQueuedStage = { stageId, delta ->
                        timerEngine.moveQueuedStage(stageId, delta)
                    },
                    onOpenReorderQueue = { showReorderQueueSheet = true },
                    defaultTransitionSeconds = defaultTransitionSeconds
                )
                if (snapshot.phase == TimerPhase.FINISHED && activeIsometricContext != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Interval complete — log ${activeIsometricContext.exerciseName}?",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        onLogIsometricDone(activeIsometricContext)
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar("Logged ${activeIsometricContext.exerciseName}")
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.Check, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Log Done Now")
                                }
                                TextButton(onClick = { onSetActiveIsometricContext(null) }) {
                                    Text("Dismiss")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val pendingConflict = conflictIsometricRequest
    if (pendingConflict != null) {
        AlertDialog(
            onDismissRequest = { conflictIsometricRequest = null },
            title = { Text("Replace active timer?") },
            text = {
                Text(
                    "Another timer is currently running. Replace it with ${pendingConflict.exerciseName} (${pendingConflict.workSeconds}s hold / ${pendingConflict.restSeconds}s rest)?"
                )
            },
            confirmButton = {
                Button(onClick = {
                    conflictIsometricRequest = null
                    applyIsometricPreset(pendingConflict, forceReplace = true)
                    requestNotificationAndStartService()
                }) {
                    Text("Replace Timer")
                }
            },
            dismissButton = {
                TextButton(onClick = { conflictIsometricRequest = null }) {
                    Text("Keep Running")
                }
            }
        )
    }

    if (showNextModeSheet) {
        val currentEditing = editingStage
        NextModeConfigSheet(
            existingStage = if (continueFromFinishedMode) null else currentEditing,
            baseSoundEnabled = snapshot.activeConfig.soundEnabled,
            baseVibrationEnabled = snapshot.activeConfig.vibrationEnabled,
            isContinueFromFinished = continueFromFinishedMode,
            defaultTransitionSeconds = defaultTransitionSeconds,
            onDismiss = {
                showNextModeSheet = false
                editingStage = null
            },
            onSaveStage = { stage ->
                when {
                    continueFromFinishedMode && snapshot.phase == TimerPhase.FINISHED -> {
                        timerEngine.continueFromFinished(stage.config, stage.transitionSeconds)
                        requestNotificationAndStartService()
                    }
                    currentEditing != null -> {
                        timerEngine.updateQueuedStage(currentEditing.id, stage)
                    }
                    else -> {
                        timerEngine.appendQueuedStage(stage)
                    }
                }
            },
            onClearStage = {
                if (currentEditing != null) {
                    handleRemoveStageWithUndo(currentEditing.id)
                }
            }
        )
    }

    editingTransitionStage?.let { targetStage ->
        val stageTitle = targetStage.config.workoutLabel.ifBlank { targetStage.config.mode.label }
        DurationTapToTypeDialog(
            title = "Transition before $stageTitle",
            initialSeconds = targetStage.transitionSeconds,
            minSeconds = WorkoutTimerQueueBuilder.MIN_TRANSITION_SECONDS,
            maxSeconds = WorkoutTimerQueueBuilder.MAX_TRANSITION_SECONDS,
            helperText = "Pick a preset or enter 0–3600 seconds (0s starts immediately).",
            quickPresetSeconds = ContinuousTimerUiResolver.QUICK_TRANSITION_SECONDS,
            onDismiss = { editingTransitionStage = null },
            onConfirm = { secs ->
                timerEngine.updateQueuedStageTransition(targetStage.id, secs)
            }
        )
    }

    if (showReorderQueueSheet) {
        val reorderRows = snapshot.queuedStages.map { stage ->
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
                timerEngine.reorderQueuedStages(orderedIds)
                showReorderQueueSheet = false
                coroutineScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar("Timer queue updated", duration = SnackbarDuration.Short)
                }
            }
        )
    }
}
