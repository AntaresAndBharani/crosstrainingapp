package com.fractanomics.crosstraining.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import com.fractanomics.crosstraining.data.analytics.DayOverDayDelta
import com.fractanomics.crosstraining.data.analytics.HorizonEstimationRow
import com.fractanomics.crosstraining.data.analytics.HorizonRowState
import com.fractanomics.crosstraining.data.analytics.MultiHorizonForecastState
import com.fractanomics.crosstraining.data.analytics.PaceComparisonResult
import com.fractanomics.crosstraining.data.analytics.ProgressiveAverageResult
import com.fractanomics.crosstraining.data.analytics.RollingWeightHeroState
import com.fractanomics.crosstraining.data.analytics.PaceTargetsState
import com.fractanomics.crosstraining.data.analytics.TargetRowState
import com.fractanomics.crosstraining.data.analytics.SameDayWeightTrioState
import com.fractanomics.crosstraining.data.analytics.ColumnState
import com.fractanomics.crosstraining.data.analytics.PaceTargetStatus
import com.fractanomics.crosstraining.data.analytics.CorridorComplianceStatus
import com.fractanomics.crosstraining.data.analytics.CycleMomentumState
import com.fractanomics.crosstraining.data.analytics.DailyWeightPoint
import com.fractanomics.crosstraining.data.analytics.HorizonMomentumRow
import com.fractanomics.crosstraining.data.analytics.MomentumSeverity
import com.fractanomics.crosstraining.data.analytics.MomentumZone
import com.fractanomics.crosstraining.data.analytics.SubcyclePreviewProjection
import com.fractanomics.crosstraining.data.model.WeightMeasureSource
import com.fractanomics.crosstraining.data.model.WeeklyBodyWeightWeights
import com.fractanomics.crosstraining.data.model.WeightSubcycleType
import com.fractanomics.crosstraining.ui.components.WeeklyBodyWeightWeightsBottomSheet
import com.fractanomics.crosstraining.ui.theme.CrimsonErrorContainerDark
import com.fractanomics.crosstraining.ui.theme.CrimsonErrorContainerLight
import com.fractanomics.crosstraining.ui.theme.CrimsonErrorDark
import com.fractanomics.crosstraining.ui.theme.CrimsonErrorLight
import com.fractanomics.crosstraining.ui.theme.DarkSurfaceContainerHigh
import com.fractanomics.crosstraining.ui.theme.LightSurfaceVariant
import com.fractanomics.crosstraining.ui.theme.OchreContainerDark
import com.fractanomics.crosstraining.ui.theme.OchreContainerLight
import com.fractanomics.crosstraining.ui.theme.OchreWarningDark
import com.fractanomics.crosstraining.ui.theme.OchreWarningLight
import com.fractanomics.crosstraining.ui.theme.SageContainerDark
import com.fractanomics.crosstraining.ui.theme.SageContainerLight
import com.fractanomics.crosstraining.ui.theme.SageTertiaryDark
import com.fractanomics.crosstraining.ui.theme.SageTertiaryLight
import com.fractanomics.crosstraining.ui.theme.SubcycleFatLossContainerDark
import com.fractanomics.crosstraining.ui.theme.SubcycleFatLossContainerLight
import com.fractanomics.crosstraining.ui.theme.SubcycleFatLossOnDark
import com.fractanomics.crosstraining.ui.theme.SubcycleFatLossOnLight
import com.fractanomics.crosstraining.ui.theme.SubcycleGainContainerDark
import com.fractanomics.crosstraining.ui.theme.SubcycleGainContainerLight
import com.fractanomics.crosstraining.ui.theme.SubcycleGainOnDark
import com.fractanomics.crosstraining.ui.theme.SubcycleGainOnLight
import com.fractanomics.crosstraining.ui.theme.TextDarkModeSlate
import com.fractanomics.crosstraining.ui.theme.TextLightModeSlate
import com.fractanomics.crosstraining.ui.theme.isAppDarkTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import java.time.format.DateTimeFormatter
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.fractanomics.crosstraining.data.analytics.BodyWeightMatchKind
import com.fractanomics.crosstraining.data.analytics.RelativeStrengthAnalytics
import com.fractanomics.crosstraining.data.analytics.ResolvedBodyWeight
import java.util.NavigableMap
import java.util.TreeMap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.BlockSet
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.RepMax
import com.fractanomics.crosstraining.data.model.Routine
import com.fractanomics.crosstraining.data.model.RoutineBlock
import com.fractanomics.crosstraining.data.model.RoutineWithBlocks
import com.fractanomics.crosstraining.data.model.SessionWithBlocks
import com.fractanomics.crosstraining.ui.AppViewModel
import com.fractanomics.crosstraining.ui.BlockPerformance
import com.fractanomics.crosstraining.ui.DayPerformance
import com.fractanomics.crosstraining.ui.blockPerformances
import com.fractanomics.crosstraining.ui.byDay
import com.fractanomics.crosstraining.ui.resolveRepMaxAttribution
import com.fractanomics.crosstraining.util.AVAILABLE_BLOCK_FORMAT
import com.fractanomics.crosstraining.util.AvailableBlockCodec
import com.fractanomics.crosstraining.ui.components.ChartPoint
import com.fractanomics.crosstraining.ui.components.ChartSeries
import com.fractanomics.crosstraining.ui.components.Dropdown
import com.fractanomics.crosstraining.ui.components.EmptyState
import com.fractanomics.crosstraining.ui.components.LineChart
import com.fractanomics.crosstraining.ui.components.MultiLineChart
import com.fractanomics.crosstraining.ui.components.SectionCard
import com.fractanomics.crosstraining.ui.components.showUndoSnackbar
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import com.fractanomics.crosstraining.data.model.Cycle
import com.fractanomics.crosstraining.data.model.CycleGoal
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.ui.formatLong
import com.fractanomics.crosstraining.ui.formatShort
import com.fractanomics.crosstraining.ui.routineBlockPerformances
import com.fractanomics.crosstraining.ui.trimmed
import java.time.LocalDate
import java.time.temporal.ChronoUnit

import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import com.fractanomics.crosstraining.data.analytics.DayOfWeekCardio
import com.fractanomics.crosstraining.data.analytics.FatLossAnalytics
import com.fractanomics.crosstraining.data.analytics.PaceForecast
import com.fractanomics.crosstraining.data.analytics.PaceRateResult
import com.fractanomics.crosstraining.data.analytics.RequiredPaceResult
import com.fractanomics.crosstraining.data.analytics.PaceTrend
import com.fractanomics.crosstraining.data.analytics.Timeframe
import com.fractanomics.crosstraining.data.analytics.WeightAnalytics
import com.fractanomics.crosstraining.data.model.CycleType
import com.fractanomics.crosstraining.data.model.DailyLog
import com.fractanomics.crosstraining.data.model.WeightEntry
import com.fractanomics.crosstraining.ui.components.DailyCheckInBottomSheet
import com.fractanomics.crosstraining.ui.components.DailyCheckInCard
import com.fractanomics.crosstraining.ui.screens.weight.WeightEntryBottomSheet
import com.fractanomics.crosstraining.ui.screens.weight.WeightSummaryCard
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Surface
import androidx.compose.ui.unit.sp
import com.fractanomics.crosstraining.util.AvailableBlockExercise
import com.fractanomics.crosstraining.util.ConstituentProgressSummary
import com.fractanomics.crosstraining.util.ConstituentTrendDirection
import com.fractanomics.crosstraining.util.DailyRoutine
import com.fractanomics.crosstraining.util.DailyRoutineCodec
import com.fractanomics.crosstraining.util.DailyRoutineItemType
import com.fractanomics.crosstraining.util.RoutineTargetCodec
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.util.Locale
import kotlin.math.abs

enum class ProgressMode { BY_DAILY_ROUTINE, BY_EXERCISE, BY_ROUTINE, CYCLE_GOALS, BODY_WEIGHT, FAT_LOSS }

internal fun deriveAvailableProgressModes(
    hasBlocks: Boolean,
    hasCycles: Boolean
): List<ProgressMode> = listOfNotNull(
    ProgressMode.BY_DAILY_ROUTINE,
    if (hasBlocks) ProgressMode.BY_ROUTINE else null,
    ProgressMode.BY_EXERCISE,
    if (hasCycles) ProgressMode.CYCLE_GOALS else null,
    if (hasCycles) ProgressMode.FAT_LOSS else null,
    ProgressMode.BODY_WEIGHT
)

internal fun resolveDefaultSelectedDailyRoutine(
    dailyRoutines: List<DailyRoutine>,
    sessions: List<SessionWithBlocks>
): DailyRoutine? {
    if (dailyRoutines.isEmpty()) return null
    val sortedSessions = sessions.sortedWith(
        compareByDescending<SessionWithBlocks> { it.session.date }
            .thenByDescending { it.session.id }
    )
    for (sw in sortedSessions) {
        val matched = dailyRoutines.firstOrNull { dr ->
            DailyRoutineCodec.sessionBelongsToDailyRoutine(sw, dr)
        }
        if (matched != null) return matched
    }
    return dailyRoutines.firstOrNull()
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProgressScreen(
    viewModel: AppViewModel,
    outerPadding: PaddingValues,
    onOpenDrawer: () -> Unit = {},
    onOpenTimer: () -> Unit = {},
    onNavigateToRoutinesLibrary: (() -> Unit)? = null
) {
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val routines by viewModel.routines.collectAsStateWithLifecycle()
    val routinesWithBlocks by viewModel.routinesWithBlocks.collectAsStateWithLifecycle()
    val dailyRoutines by viewModel.dailyRoutines.collectAsStateWithLifecycle()
    val cycles by viewModel.cycles.collectAsStateWithLifecycle()
    val activeCycle by viewModel.activeCycle.collectAsStateWithLifecycle()
    val cycleGoals by viewModel.cycleGoals.collectAsStateWithLifecycle()
    val repMaxes by viewModel.repMaxes.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val weightEntries by viewModel.weightEntries.collectAsStateWithLifecycle()
    val weightUnit by viewModel.weightUnit.collectAsStateWithLifecycle()
    val defaultHorizonWeights by viewModel.weeklyBodyWeightWeights.collectAsStateWithLifecycle()
    val dailyLogs by viewModel.dailyLogs.collectAsStateWithLifecycle()

    val nonDailyRoutines = remember(routines) { routines.filterNot { DailyRoutineCodec.isDailyRoutine(it) } }
    val nonDailyRoutinesWithBlocks = remember(routinesWithBlocks) {
        routinesWithBlocks.filterNot { DailyRoutineCodec.isDailyRoutine(it) }
    }

    var selectedExercise by remember { mutableStateOf<Exercise?>(null) }
    var selectedRoutine by remember { mutableStateOf<Routine?>(null) }
    var selectedDailyRoutineId by remember { mutableStateOf<Long?>(null) }
    var selectedCycleGoalCycle by remember { mutableStateOf<Cycle?>(null) }
    var selectedFatLossCycle by remember { mutableStateOf<Cycle?>(null) }
    var showDailyCheckInSheet by remember { mutableStateOf(false) }
    val progressMode by viewModel.progressMode.collectAsStateWithLifecycle()

    // Bottom sheet & Snackbar state for Weight Logging
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showWeightSheet by remember { mutableStateOf(false) }
    var editingWeightEntry by remember { mutableStateOf<WeightEntry?>(null) }
    val activeWeightIndex = remember(weightEntries) {
        RelativeStrengthAnalytics.buildActiveWeightIndex(weightEntries)
    }
    val openWeightLogger: () -> Unit = {
        editingWeightEntry = null
        showWeightSheet = true
    }

    Scaffold(
        modifier = Modifier.padding(bottom = outerPadding.calculateBottomPadding()),
        topBar = {
            TopAppBar(
                title = { Text("Progress & Goals") },
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Filled.Menu, contentDescription = "Open Menu")
                    }
                },
                actions = {
                    IconButton(onClick = onOpenTimer) {
                        Icon(Icons.Filled.Timer, contentDescription = "Quick Timer")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            if (progressMode == ProgressMode.BODY_WEIGHT || progressMode == ProgressMode.FAT_LOSS) {
                FloatingActionButton(
                    onClick = {
                        editingWeightEntry = null
                        showWeightSheet = true
                    }
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Log weight")
                }
            }
        }
    ) { pad ->
        val availableModes = remember(nonDailyRoutines.isNotEmpty(), cycles.isNotEmpty()) {
            deriveAvailableProgressModes(
                hasBlocks = nonDailyRoutines.isNotEmpty(),
                hasCycles = cycles.isNotEmpty()
            )
        }
        val lazyListState = rememberLazyListState()

        LaunchedEffect(progressMode, availableModes) {
            val idx = availableModes.indexOf(progressMode)
            if (idx >= 0) {
                lazyListState.animateScrollToItem(idx)
            }
        }

        Column(
            modifier = Modifier
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Mode Filter Chip Row hoisted unconditionally above mode empty states
            LazyRow(
                state = lazyListState,
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(availableModes) { mode ->
                    FilterChip(
                        selected = progressMode == mode,
                        onClick = { viewModel.setProgressMode(mode) },
                        label = {
                            Text(
                                when (mode) {
                                    ProgressMode.BY_DAILY_ROUTINE -> "By routine"
                                    ProgressMode.BY_EXERCISE -> "By exercise"
                                    ProgressMode.BY_ROUTINE -> "By complex"
                                    ProgressMode.CYCLE_GOALS -> "Cycle goals"
                                    ProgressMode.FAT_LOSS -> "Fat loss"
                                    ProgressMode.BODY_WEIGHT -> "Body weight"
                                }
                            )
                        }
                    )
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (progressMode) {
                    ProgressMode.BY_DAILY_ROUTINE -> {
                        val activeDailyRoutine = dailyRoutines.firstOrNull { it.id == selectedDailyRoutineId }
                            ?: resolveDefaultSelectedDailyRoutine(dailyRoutines, sessions)
                        DailyRoutineProgressSection(
                            dailyRoutines = dailyRoutines,
                            currentRoutine = activeDailyRoutine,
                            sessions = sessions,
                            repMaxes = repMaxes,
                            exercises = exercises,
                            weightEntries = weightEntries,
                            weightIndex = activeWeightIndex,
                            weightUnit = weightUnit,
                            onSelectRoutine = { selectedDailyRoutineId = it.id },
                            onNavigateToRoutinesLibrary = onNavigateToRoutinesLibrary,
                            onLogWeight = openWeightLogger
                        )
                    }
                    ProgressMode.BY_ROUTINE -> {
                        RoutineProgress(
                            routines = nonDailyRoutines,
                            routinesWithBlocks = nonDailyRoutinesWithBlocks,
                            exercises = exercises,
                            sessions = sessions,
                            repMaxes = repMaxes,
                            weightIndex = activeWeightIndex,
                            weightUnit = weightUnit,
                            current = selectedRoutine?.takeIf { sel -> nonDailyRoutines.any { it.id == sel.id } }
                                ?: nonDailyRoutines.firstOrNull(),
                            onSelect = { selectedRoutine = it },
                            onLogWeight = openWeightLogger
                        )
                    }
                    ProgressMode.CYCLE_GOALS -> {
                        val liveCycleGoalCycle = selectedCycleGoalCycle?.let { sel ->
                            cycles.firstOrNull { it.id == sel.id }
                        } ?: activeCycle ?: cycles.firstOrNull()
                        CycleGoalsProgress(
                            cycles = cycles,
                            currentCycle = liveCycleGoalCycle,
                            cycleGoals = cycleGoals,
                            exercises = exercises,
                            sessions = sessions,
                            repMaxes = repMaxes,
                            weightEntries = weightEntries,
                            weightUnit = weightUnit,
                            defaultHorizonWeights = defaultHorizonWeights,
                            onSelectCycle = { selectedCycleGoalCycle = it },
                            onUpdateSubcycleType = { cycle, subcycleType ->
                                viewModel.updateCycleSubcycleType(cycle, subcycleType)
                                if (selectedCycleGoalCycle?.id == cycle.id) {
                                    selectedCycleGoalCycle = cycle.withSubcycleType(subcycleType)
                                }
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(
                                        message = "Subcycle updated to ${subcycleType.label}. Target corridor refreshed.",
                                        duration = SnackbarDuration.Short
                                    )
                                }
                            },
                            onUpdateCycleHorizonWeights = { cycle, weightsOverride ->
                                viewModel.updateCycleHorizonWeights(cycle, weightsOverride)
                                if (selectedCycleGoalCycle?.id == cycle.id) {
                                    selectedCycleGoalCycle = cycle.withHorizonWeights(weightsOverride)
                                }
                                coroutineScope.launch {
                                    val msg = if (weightsOverride != null) {
                                        "Cycle weights updated to ${weightsOverride.ratioString}."
                                    } else {
                                        "Cycle reset to global default weights (${defaultHorizonWeights.ratioString})."
                                    }
                                    snackbarHostState.showSnackbar(
                                        message = msg,
                                        duration = SnackbarDuration.Short
                                    )
                                }
                            },
                            onSetGlobalDefaultHorizonWeights = { cycle, weights ->
                                viewModel.setWeeklyBodyWeightWeights(weights)
                                if (cycle.hasCustomHorizonWeights) {
                                    viewModel.updateCycleHorizonWeights(cycle, null)
                                    if (selectedCycleGoalCycle?.id == cycle.id) {
                                        selectedCycleGoalCycle = cycle.withHorizonWeights(null)
                                    }
                                }
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(
                                        message = "Global default weights saved (${weights.ratioString}).",
                                        duration = SnackbarDuration.Short
                                    )
                                }
                            },
                            onLogWeight = {
                                editingWeightEntry = null
                                showWeightSheet = true
                            }
                        )
                    }
                    ProgressMode.FAT_LOSS -> {
                        val currentFatLossCycle = selectedFatLossCycle?.let { sel ->
                            cycles.firstOrNull { it.id == sel.id }
                        }
                            ?: activeCycle?.takeIf { it.type == CycleType.FAT_LOSS_BODYBUILDING }
                            ?: cycles.firstOrNull { it.type == CycleType.FAT_LOSS_BODYBUILDING }
                            ?: activeCycle
                            ?: cycles.firstOrNull()

                        FatLossProgress(
                            cycles = cycles,
                            currentCycle = currentFatLossCycle,
                            sessions = sessions,
                            exercises = exercises,
                            dailyLogs = dailyLogs,
                            weightEntries = weightEntries,
                            weightUnit = weightUnit,
                            onToggleWeightUnit = { viewModel.setWeightUnit(it) },
                            onSelectCycle = { selectedFatLossCycle = it },
                            onUpdateSubcycleType = { cycle, subcycleType ->
                                viewModel.updateCycleSubcycleType(cycle, subcycleType)
                                if (selectedFatLossCycle?.id == cycle.id) {
                                    selectedFatLossCycle = cycle.withSubcycleType(subcycleType)
                                }
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(
                                        message = "Subcycle updated to ${subcycleType.label}. Target corridor refreshed.",
                                        duration = SnackbarDuration.Short
                                    )
                                }
                            },
                            onLogWeight = {
                                editingWeightEntry = null
                                showWeightSheet = true
                            },
                            onSaveDailyLog = { log ->
                                viewModel.saveDailyLog(log)
                            },
                            onOpenCheckInSheet = {
                                showDailyCheckInSheet = true
                            }
                        )
                    }
                    ProgressMode.BODY_WEIGHT -> {
                        WeightOverviewContent(
                            entries = weightEntries,
                            unit = weightUnit,
                            onToggleUnit = { viewModel.setWeightUnit(it) },
                            onEditEntry = { entry ->
                                editingWeightEntry = entry
                                showWeightSheet = true
                            },
                            onDeleteEntry = { entry ->
                                viewModel.deleteWeightEntry(entry.date)
                                coroutineScope.launch {
                                    val undone = snackbarHostState.showUndoSnackbar("Weight entry deleted")
                                    if (undone) {
                                        viewModel.undoDeleteWeightEntry(
                                            date = entry.date,
                                            weightKg = entry.weightKg,
                                            notes = entry.notes
                                        )
                                    }
                                }
                            }
                        )
                    }
                    ProgressMode.BY_EXERCISE -> {
                        if (exercises.isEmpty()) {
                            EmptyState("Add exercises and log sessions to see progress here.")
                        } else {
                            ExerciseProgress(
                                exercises = exercises,
                                repMaxes = repMaxes,
                                sessions = sessions,
                                routines = nonDailyRoutines,
                                weightIndex = activeWeightIndex,
                                weightUnit = weightUnit,
                                current = selectedExercise ?: exercises.firstOrNull(),
                                onSelect = { selectedExercise = it },
                                onLogWeight = openWeightLogger
                            )
                        }
                    }
                }
            }
        }
    }

    if (showWeightSheet) {
        val activeSorted = weightEntries.filter { it.deletedAtMillis == null }.sortedBy { it.date }
        val latest = activeSorted.lastOrNull()
        // A tapped THEORETICAL day has no persisted entry: hide Delete so Undo cannot promote the
        // interpolated value to a REAL weigh-in.
        val editingEntryDate = editingWeightEntry?.date
        val canDeleteEditingEntry = editingEntryDate == null || activeSorted.any { it.date == editingEntryDate }
        val onDeleteWeightEntry: (LocalDate) -> Unit = { date ->
            val targetEntry = editingWeightEntry ?: activeSorted.find { it.date == date }
            viewModel.deleteWeightEntry(date)
            coroutineScope.launch { sheetState.hide() }.invokeOnCompletion {
                showWeightSheet = false
            }
            if (targetEntry != null) {
                coroutineScope.launch {
                    val undone = snackbarHostState.showUndoSnackbar("Weight entry deleted")
                    if (undone) {
                        viewModel.undoDeleteWeightEntry(
                            date = targetEntry.date,
                            weightKg = targetEntry.weightKg,
                            notes = targetEntry.notes
                        )
                    }
                }
            }
        }

        WeightEntryBottomSheet(
            sheetState = sheetState,
            initialEntry = editingWeightEntry,
            latestEntry = latest,
            unit = weightUnit,
            onDismiss = { showWeightSheet = false },
            onSave = { weightKg, date, notes ->
                viewModel.saveWeightEntry(weightKg = weightKg, date = date, notes = notes)
                coroutineScope.launch { sheetState.hide() }.invokeOnCompletion {
                    showWeightSheet = false
                }
            },
            onDelete = if (canDeleteEditingEntry) onDeleteWeightEntry else null
        )
    }

    if (showDailyCheckInSheet) {
        val today = LocalDate.now()
        val currentFatLossCycle = selectedFatLossCycle
            ?: activeCycle?.takeIf { it.type == CycleType.FAT_LOSS_BODYBUILDING }
            ?: cycles.firstOrNull { it.type == CycleType.FAT_LOSS_BODYBUILDING }
            ?: activeCycle
            ?: cycles.firstOrNull()
        val isFast = currentFatLossCycle?.let {
            FatLossAnalytics.isScheduledFastDay(today, it.fastDaysOfWeek)
        } ?: false
        val isRest = currentFatLossCycle?.let {
            FatLossAnalytics.isScheduledRestDay(today, it.restDaysOfWeek)
        } ?: false

        DailyCheckInBottomSheet(
            date = today,
            dailyLog = dailyLogs.firstOrNull { it.date == today && it.deletedAtMillis == null },
            isScheduledFastDay = isFast,
            isScheduledRestDay = isRest,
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
                    coroutineScope.launch {
                        val undone = snackbarHostState.showUndoSnackbar("Check-in deleted")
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
}

// --- Fat Loss & Bodybuilding Progress View ----------------------------------

@Composable
private fun FatLossProgress(
    cycles: List<Cycle>,
    currentCycle: Cycle?,
    sessions: List<SessionWithBlocks>,
    exercises: List<Exercise>,
    dailyLogs: List<DailyLog>,
    weightEntries: List<WeightEntry>,
    weightUnit: String,
    onToggleWeightUnit: (String) -> Unit,
    onSelectCycle: (Cycle) -> Unit,
    onLogWeight: () -> Unit,
    onSaveDailyLog: (DailyLog) -> Unit,
    onOpenCheckInSheet: () -> Unit,
    onUpdateSubcycleType: (Cycle, WeightSubcycleType) -> Unit = { _, _ -> }
) {
    Dropdown(
        label = "Training cycle",
        options = cycles,
        selected = currentCycle,
        labelOf = {
            val typeSuffix = if (it.type == CycleType.FAT_LOSS_BODYBUILDING) " (Fat Loss)" else ""
            if (it.isActive) "${it.name} (Active)$typeSuffix" else "${it.name}$typeSuffix"
        },
        onSelect = onSelectCycle
    )

    if (currentCycle == null) {
        SectionCard(title = "Fat Loss & Bodybuilding") {
            EmptyState("No training cycles found.\nCreate a cycle in the Cycles tab to track fat loss progress.")
        }
        return
    }

    val isFatLossCycle = currentCycle.type == CycleType.FAT_LOSS_BODYBUILDING

    // Cycle Overview & Scheduling Chips
    SectionCard(title = "Cycle Overview (${currentCycle.name})") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val startDate = currentCycle.startDate
            val endDate = currentCycle.endDate
            val dateRangeStr = if (endDate != null) {
                "${startDate.formatShort()} – ${endDate.formatShort()}"
            } else {
                "Started ${startDate.formatShort()} (Ongoing)"
            }

            Text(
                text = dateRangeStr,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )

            val typeBadge = if (isFatLossCycle) "Fat Loss & Bodybuilding" else "Strength & Weightlifting"
            Text(
                text = "Cycle Type: $typeBadge · Subcycle: ${currentCycle.subcycleType.label}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isFatLossCycle) {
                val fastDays = remember(currentCycle.fastDaysOfWeek) {
                    FatLossAnalytics.maskToDayOfWeekSet(currentCycle.fastDaysOfWeek)
                }
                val restDays = remember(currentCycle.restDaysOfWeek) {
                    FatLossAnalytics.maskToDayOfWeekSet(currentCycle.restDaysOfWeek)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val fastDaysText = if (fastDays.isNotEmpty()) {
                        fastDays.joinToString { it.name.take(3).lowercase().replaceFirstChar { c -> c.uppercase() } }
                    } else {
                        "None"
                    }
                    Text(
                        text = "Fast Days: $fastDaysText",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("·", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline)
                    val restDaysText = if (restDays.isNotEmpty()) {
                        restDays.joinToString { it.name.take(3).lowercase().replaceFirstChar { c -> c.uppercase() } }
                    } else {
                        "None"
                    }
                    Text(
                        text = "Rest Days: $restDaysText",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }

    // 1. Daily Check-In Card for Today (if Fat Loss cycle)
    if (isFatLossCycle) {
        val today = LocalDate.now()
        val todayLog = remember(dailyLogs, today) {
            dailyLogs.firstOrNull { it.date == today && it.deletedAtMillis == null }
        }
        val isFast = FatLossAnalytics.isScheduledFastDay(today, currentCycle.fastDaysOfWeek)
        val isRest = FatLossAnalytics.isScheduledRestDay(today, currentCycle.restDaysOfWeek)

        DailyCheckInCard(
            date = today,
            dailyLog = todayLog,
            isScheduledFastDay = isFast,
            isScheduledRestDay = isRest,
            onSaveDailyLog = onSaveDailyLog,
            onOpenFullCheckIn = onOpenCheckInSheet
        )
    }

    // 2. Adherence KPI Cards (Block Completion & Fasting Adherence)
    val cycleSessions = remember(sessions, currentCycle) {
        sessions.filter { s ->
            val date = s.session.date
            val afterStart = !date.isBefore(currentCycle.startDate)
            val beforeEnd = currentCycle.endDate == null || !date.isAfter(currentCycle.endDate)
            val matchesCycle = s.session.cycleId == currentCycle.id
            afterStart && beforeEnd && matchesCycle
        }
    }
    val allCycleBlocks = remember(cycleSessions) {
        cycleSessions.flatMap { it.blocks.map { bws -> bws.block } }
    }
    val blockAdherence = remember(allCycleBlocks) {
        FatLossAnalytics.computeDailyBlockAdherence(allCycleBlocks)
    }

    val dailyLogsMap = remember(dailyLogs) {
        dailyLogs.filter { it.deletedAtMillis == null }.associateBy { it.date }
    }
    val fastingAdherence = remember(currentCycle, dailyLogsMap) {
        FatLossAnalytics.computeFastingAdherence(
            cycleStartDate = currentCycle.startDate,
            fastDaysOfWeek = currentCycle.fastDaysOfWeek,
            dailyLogs = dailyLogsMap,
            referenceDate = LocalDate.now(),
            cycleEndDate = currentCycle.endDate
        )
    }

    SectionCard(title = "Adherence & Completion") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            KpiCard(
                label = "Block Completion",
                value = blockAdherence.displayText,
                sub = {
                    if (blockAdherence.percentage != null) {
                        SubText("${blockAdherence.completedBlocks} of ${blockAdherence.totalBlocks} completed")
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { (blockAdherence.percentage / 100.0).toFloat().coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        SubText("0 blocks logged")
                    }
                }
            )

            KpiCard(
                label = "Fasting Adherence",
                value = fastingAdherence.displayText,
                sub = {
                    if (currentCycle.fastDaysOfWeek == 0) {
                        SubText("No scheduled fast days")
                    } else if (fastingAdherence.percentage != null) {
                        SubText("${fastingAdherence.completedFastDays} of ${fastingAdherence.totalEligibleFastDays} fast days completed")
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { (fastingAdherence.percentage / 100.0).toFloat().coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        SubText("0 fast days elapsed")
                    }
                }
            )
        }
    }

    // 3. Cardio Day/Week & Mon–Sun Averages Bar Chart
    val exerciseMap = remember(exercises) { exercises.associateBy { it.id } }
    val dailyCardioMinutes = remember(cycleSessions, exerciseMap) {
        FatLossAnalytics.computeDailyCardioMinutes(cycleSessions, exerciseMap)
    }
    val dayOfWeekCardioList = remember(currentCycle, dailyCardioMinutes) {
        FatLossAnalytics.computeDayOfWeekCardioList(
            cycleStartDate = currentCycle.startDate,
            referenceDate = LocalDate.now(),
            cycleEndDate = currentCycle.endDate,
            dailyCardioMinutes = dailyCardioMinutes
        )
    }
    val totalCardioMinutes = remember(dailyCardioMinutes) {
        dailyCardioMinutes.values.sum()
    }
    val today = LocalDate.now()
    val elapsedDays = remember(currentCycle.startDate, currentCycle.endDate, today) {
        val windowEnd = if (currentCycle.endDate != null && currentCycle.endDate.isBefore(today)) {
            currentCycle.endDate
        } else {
            today
        }
        java.time.temporal.ChronoUnit.DAYS.between(currentCycle.startDate, windowEnd).coerceAtLeast(0) + 1
    }
    val dailyAvgCardio = if (elapsedDays > 0) totalCardioMinutes / elapsedDays else 0.0
    val weeklyAvgCardio = dailyAvgCardio * 7.0

    SectionCard(title = "Cardio Analytics") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KpiCard(
                    label = "Total Cardio",
                    value = "${totalCardioMinutes.toInt()} min",
                    sub = { SubText("${String.format(Locale.US, "%.1f", totalCardioMinutes / 60.0)} hrs") }
                )
                KpiCard(
                    label = "Daily Average",
                    value = "${dailyAvgCardio.toInt()} min",
                    sub = { SubText("${weeklyAvgCardio.toInt()} min / wk") }
                )
            }

            Spacer(Modifier.height(4.dp))
            Text(
                "Mon–Sun Cardio Averages",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "Average cardio minutes accumulated per weekday across cycle weeks",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            CardioDayOfWeekBarChart(dayOfWeekCardioList)
        }
    }

    // 4. Integrated Weight Trend
    val activeWeightEntries = remember(weightEntries) {
        weightEntries.filter { it.deletedAtMillis == null }.sortedBy { it.date }
    }
    val cycleWeightEntries = remember(activeWeightEntries, currentCycle) {
        activeWeightEntries.filter { entry ->
            val afterStart = !entry.date.isBefore(currentCycle.startDate)
            val beforeEnd = currentCycle.endDate == null || !entry.date.isAfter(currentCycle.endDate)
            afterStart && beforeEnd
        }
    }
    var selectedTimeframe by rememberSaveable { mutableStateOf(Timeframe.THIRTY_DAYS) }

    SectionCard(title = "Integrated Weight Trend") {
        if (activeWeightEntries.isEmpty()) {
            EmptyState("No weight entries logged yet.\nTap 'Log Weigh-In' below to start tracking your weight.")
        } else {
            val isImperial = weightUnit.equals("lbs", ignoreCase = true)
            val startEntry = cycleWeightEntries.firstOrNull() ?: activeWeightEntries.firstOrNull()
            val latestEntry = activeWeightEntries.lastOrNull()

            val startDisplay = startEntry?.let { if (isImperial) WeightAnalytics.kgToLbs(it.weightKg) else it.weightKg }
            val latestDisplay = latestEntry?.let { if (isImperial) WeightAnalytics.kgToLbs(it.weightKg) else it.weightKg }
            val deltaDisplay = if (startDisplay != null && latestDisplay != null) latestDisplay - startDisplay else null

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KpiCard(
                    label = "Cycle Start",
                    value = startDisplay?.let { "${String.format(Locale.US, "%.1f", it)} ${weightUnit.lowercase()}" } ?: "—",
                    sub = { SubText(startEntry?.date?.formatShort() ?: "No start log") }
                )
                KpiCard(
                    label = "Latest",
                    value = latestDisplay?.let { "${String.format(Locale.US, "%.1f", it)} ${weightUnit.lowercase()}" } ?: "—",
                    sub = { SubText(latestEntry?.date?.formatShort() ?: "No weigh-in") }
                )
                KpiCard(
                    label = "Cycle Delta",
                    value = deltaDisplay?.let {
                        val sign = if (it > 0) "+" else ""
                        "$sign${String.format(Locale.US, "%.1f", it)} ${weightUnit.lowercase()}"
                    } ?: "—",
                    sub = {
                        when {
                            deltaDisplay == null -> SubText("baseline")
                            deltaDisplay < 0.0 -> Text(
                                "▼ ${String.format(Locale.US, "%.1f", abs(deltaDisplay))} lost",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            deltaDisplay > 0.0 -> Text(
                                "▲ +${String.format(Locale.US, "%.1f", deltaDisplay)} gained",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            else -> SubText("= no change")
                        }
                    }
                )
            }

            Spacer(Modifier.height(8.dp))

            // Timeframe Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Timeframe.entries.forEach { tf ->
                    FilterChip(
                        selected = selectedTimeframe == tf,
                        onClick = { selectedTimeframe = tf },
                        label = { Text(tf.label) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Weight Chart Series
            val chartPoints = remember(activeWeightEntries, selectedTimeframe, isImperial) {
                val seriesPoints = WeightAnalytics.prepareChartSeries(activeWeightEntries, selectedTimeframe)
                val rawChart = seriesPoints.map { p ->
                    val displayVal = if (isImperial) WeightAnalytics.kgToLbs(p.rawValue) else p.rawValue
                    ChartPoint(p.label, displayVal.toFloat())
                }
                val smaChart = seriesPoints.map { p ->
                    val displayVal = p.smaValue?.let {
                        if (isImperial) WeightAnalytics.kgToLbs(it) else it
                    }
                    ChartPoint(p.label, displayVal?.toFloat())
                }
                Pair(rawChart, smaChart)
            }

            val chartSeries = listOf(
                ChartSeries(
                    name = "Daily (${weightUnit.lowercase()})",
                    points = chartPoints.first,
                    color = MaterialTheme.colorScheme.secondary
                ),
                ChartSeries(
                    name = "7D Average",
                    points = chartPoints.second,
                    color = MaterialTheme.colorScheme.primary
                )
            )

            MultiLineChart(series = chartSeries)
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = {
                val nextUnit = if (weightUnit.equals("kg", ignoreCase = true)) "lbs" else "kg"
                onToggleWeightUnit(nextUnit)
            }) {
                Text("Unit: ${weightUnit.uppercase()}")
            }
            androidx.compose.material3.OutlinedButton(onClick = onLogWeight) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Log Weigh-In")
            }
        }
    }
}

/**
 * Bar chart rendering Day-of-Week cardio averages (Monday through Sunday) across cycle weeks.
 */
@Composable
private fun CardioDayOfWeekBarChart(
    items: List<DayOfWeekCardio>,
    modifier: Modifier = Modifier
) {
    val maxAvg = (items.maxOfOrNull { it.averageMinutes } ?: 0.0).coerceAtLeast(1.0)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            items.forEach { dayCardio ->
                val dayLabel = when (dayCardio.dayOfWeek) {
                    DayOfWeek.MONDAY -> "Mon"
                    DayOfWeek.TUESDAY -> "Tue"
                    DayOfWeek.WEDNESDAY -> "Wed"
                    DayOfWeek.THURSDAY -> "Thu"
                    DayOfWeek.FRIDAY -> "Fri"
                    DayOfWeek.SATURDAY -> "Sat"
                    DayOfWeek.SUNDAY -> "Sun"
                }
                val avg = dayCardio.averageMinutes
                val heightFraction = if (maxAvg > 0) (avg / maxAvg).toFloat().coerceIn(0f, 1f) else 0f
                val valueText = if (avg > 0.0) {
                    if (avg >= 10.0) "${avg.toInt()}m" else String.format(Locale.US, "%.1fm", avg)
                } else {
                    "—"
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text(
                        text = valueText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (avg > 0.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (avg > 0.0) FontWeight.Bold else FontWeight.Normal
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height((80 * heightFraction).coerceAtLeast(if (avg > 0.0) 6f else 2f).dp)
                            .background(
                                color = if (avg > 0.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
                            )
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        HorizontalDivider(modifier = Modifier.padding(top = 2.dp))
    }
}

// --- Body Weight Overview View ----------------------------------------------

@Composable
private fun WeightOverviewContent(
    entries: List<WeightEntry>,
    unit: String,
    onToggleUnit: (String) -> Unit,
    onEditEntry: (WeightEntry) -> Unit,
    onDeleteEntry: (WeightEntry) -> Unit
) {
    val activeEntries = entries.filter { it.deletedAtMillis == null }.sortedBy { it.date }
    var selectedTimeframe by rememberSaveable { mutableStateOf(Timeframe.THIRTY_DAYS) }

    WeightSummaryCard(
        entries = activeEntries,
        unit = unit,
        onToggleUnit = onToggleUnit
    )

    if (activeEntries.isEmpty()) {
        EmptyState("No weight entries logged yet.\nTap the '+' button below to log your first weigh-in.")
        return
    }

    // Timeframe Filter Chips
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Timeframe.entries.forEach { tf ->
            FilterChip(
                selected = selectedTimeframe == tf,
                onClick = { selectedTimeframe = tf },
                label = { Text(tf.label) }
            )
        }
    }

    // Weight Chart Section
    val isImperial = unit.equals("lbs", ignoreCase = true)
    val chartPoints = remember(activeEntries, selectedTimeframe, isImperial) {
        val seriesPoints = WeightAnalytics.prepareChartSeries(activeEntries, selectedTimeframe)
        val rawChart = seriesPoints.map { p ->
            val displayVal = if (isImperial) WeightAnalytics.kgToLbs(p.rawValue) else p.rawValue
            ChartPoint(p.label, displayVal.toFloat())
        }
        val smaChart = seriesPoints.map { p ->
            val displayVal = p.smaValue?.let {
                if (isImperial) WeightAnalytics.kgToLbs(it) else it
            }
            ChartPoint(p.label, displayVal?.toFloat())
        }
        Pair(rawChart, smaChart)
    }

    val chartSeries = listOf(
        ChartSeries(
            name = "Daily (${unit.lowercase()})",
            points = chartPoints.first,
            color = MaterialTheme.colorScheme.secondary
        ),
        ChartSeries(
            name = "7D Average",
            points = chartPoints.second,
            color = MaterialTheme.colorScheme.primary
        )
    )

    SectionCard(title = "Weight Trend (${selectedTimeframe.label})") {
        MultiLineChart(series = chartSeries)
    }

    // Weight History List (Chronological descending)
    SectionCard(title = "Weight History") {
        var includeTheoretical by rememberSaveable { mutableStateOf(true) }
        val dailyTimeline = remember(activeEntries) {
            WeightAnalytics.buildDailyInterpolatedTimeline(activeEntries)
        }
        val theoreticalDates = remember(dailyTimeline) {
            dailyTimeline.filter { it.source == WeightMeasureSource.THEORETICAL }.map { it.date }.toSet()
        }
        val mergedEntries = remember(activeEntries, dailyTimeline, includeTheoretical) {
            if (includeTheoretical) {
                // Preserve the persisted REAL rows (id, notes, timestamps) and only synthesize THEORETICAL rows.
                val realByDate = activeEntries
                    .groupBy { it.date }
                    .mapValues { (_, sameDay) -> sameDay.maxBy { it.updatedAtMillis } }
                dailyTimeline.map { pt ->
                    realByDate[pt.date]?.takeIf { pt.source == WeightMeasureSource.REAL }
                        ?: WeightEntry(
                            date = pt.date,
                            weightKg = pt.weightKg,
                            notes = "Theoretical (Interpolated) · Tap to log real weight",
                            updatedAtMillis = 0L
                        )
                }
            } else {
                activeEntries
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (includeTheoretical) "Daily timeline (Real + Theoretical)" else "Real weigh-ins only",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp)
            )
            FilterChip(
                selected = includeTheoretical,
                onClick = { includeTheoretical = !includeTheoretical },
                label = { Text("Show Theoretical", maxLines = 1) }
            )
        }
        val descending = remember(mergedEntries) { mergedEntries.sortedByDescending { it.date } }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            descending.forEach { entry ->
                val isTheoretical = entry.date in theoreticalDates
                val displayWeight = if (isImperial) WeightAnalytics.kgToLbs(entry.weightKg) else entry.weightKg
                val weightStr = String.format(java.util.Locale.getDefault(), "%.1f", displayWeight)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onEditEntry(if (isTheoretical) entry.copy(notes = "") else entry)
                        }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${entry.date.formatLong()} · ${if (isTheoretical) WeightMeasureSource.THEORETICAL.label else WeightMeasureSource.REAL.label}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (entry.notes.isNotBlank()) {
                            Text(
                                text = entry.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "$weightStr ${unit.lowercase()}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        // THEORETICAL rows are derived (not persisted), so they cannot be deleted.
                        if (!isTheoretical) {
                            IconButton(
                                onClick = { onDeleteEntry(entry) },
                                modifier = Modifier.padding(start = 4.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Delete entry",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
            }
        }
    }
}

// --- Weight Progression View ---------------------------------------------------

@Composable
fun WeightProgressionCard(
    cycle: Cycle,
    weightEntries: List<WeightEntry>,
    weightUnit: String,
    onLogWeight: () -> Unit,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
    onUpdateSubcycleType: (WeightSubcycleType) -> Unit = {},
    defaultHorizonWeights: WeeklyBodyWeightWeights = WeeklyBodyWeightWeights.DEFAULT,
    onUpdateCycleHorizonWeights: (WeeklyBodyWeightWeights?) -> Unit = {},
    onSetGlobalDefaultHorizonWeights: (WeeklyBodyWeightWeights) -> Unit = {}
) {
    // Universal cycle support: WeightProgressionCard renders across all training cycle types

    val activeEntries = remember(weightEntries, cycle.startDate, cycle.endDate, today) {
        FatLossAnalytics.getActiveWeightEntries(weightEntries, cycle.startDate, today)
            .ifEmpty { FatLossAnalytics.getAllHistoricalWeightEntries(weightEntries, today) }
    }

    if (activeEntries.isEmpty()) {
        SectionCard(
            title = "Weight Progression (${cycle.name})",
            modifier = modifier
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "No in-cycle weight entries logged yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Check in to track your pace and goal forecast.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(onClick = onLogWeight) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = "Log weight",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Log weight")
                }
            }
        }
        return
    }

    val startWeightKg: Double? = cycle.startingWeightKg ?: activeEntries.firstOrNull()?.weightKg
    val goalWeightKg: Double? = cycle.targetWeightKg ?: cycle.targetBodyWeightKg
    val latestEntry = activeEntries.last()
    val currentWeightKg: Double = latestEntry.weightKg
    val currentDate: LocalDate = latestEntry.date
    val startDateFormatted: String = if (cycle.startingWeightKg != null) {
        cycle.startDate.formatShort()
    } else {
        activeEntries.firstOrNull()?.date?.formatShort() ?: "No log"
    }

    val lastWeekEntry = remember(activeEntries, currentDate) {
        activeEntries.firstOrNull { it.date == currentDate.minusDays(7) }
    }
    val progressiveAverage = remember(activeEntries, cycle.startDate, today) {
        FatLossAnalytics.computeProgressiveAverage(activeEntries, cycle.startDate, today)
    }
    val dayOverDayDelta = remember(activeEntries, cycle.startDate, today) {
        FatLossAnalytics.computeDayOverDayDelta(activeEntries, cycle.startDate, today)
    }
    val dropStreakDays = remember(activeEntries, cycle.startDate, today) {
        FatLossAnalytics.computeWeightDecreasingStreak(activeEntries, cycle.startDate, today)
    }
    val pace7 = remember(weightEntries, cycle, today) {
        FatLossAnalytics.compute7DayPace(weightEntries, cycle, today)
    }
    val pace14 = remember(weightEntries, cycle, today) {
        FatLossAnalytics.compute14DayPace(weightEntries, cycle, today)
    }
    val pace21 = remember(weightEntries, cycle, today) {
        FatLossAnalytics.compute21DayPace(weightEntries, cycle, today)
    }
    val pace28 = remember(weightEntries, cycle, today) {
        FatLossAnalytics.compute28DayPace(weightEntries, cycle, today)
    }
    val paceComparison7d = remember(weightEntries, cycle, today) {
        FatLossAnalytics.computePaceComparisonVsLastWeek(weightEntries, cycle, 7, today)
    }
    val paceComparison14d = remember(weightEntries, cycle, today) {
        FatLossAnalytics.computePaceComparisonVsLastWeek(weightEntries, cycle, 14, today)
    }
    val paceComparison21d = remember(weightEntries, cycle, today) {
        FatLossAnalytics.computePaceComparisonVsLastWeek(weightEntries, cycle, 21, today)
    }
    val paceComparison28d = remember(weightEntries, cycle, today) {
        FatLossAnalytics.computePaceComparisonVsLastWeek(weightEntries, cycle, 28, today)
    }
    val forecast = remember(weightEntries, cycle, today, weightUnit) {
        FatLossAnalytics.computePaceForecast(weightEntries, cycle, today, weightUnit = weightUnit)
    }
    val multiHorizonForecast = remember(weightEntries, cycle, today, weightUnit) {
        FatLossAnalytics.computeMultiHorizonForecast(weightEntries, cycle, today, weightUnit = weightUnit)
    }
    val cycleMomentumState = remember(weightEntries, cycle, today, weightUnit, defaultHorizonWeights) {
        FatLossAnalytics.computeCycleMomentumState(
            entries = weightEntries,
            cycle = cycle,
            today = today,
            weightUnit = weightUnit,
            globalDefaultWeights = defaultHorizonWeights
        )
    }
    val requiredPace = remember(weightEntries, cycle, today, weightUnit) {
        FatLossAnalytics.computeRequiredPaceToEndDate(weightEntries, cycle, today, weightUnit)
    }
    val paceTargets = remember(weightEntries, cycle, today, weightUnit) {
        FatLossAnalytics.compute7DayPaceTargets(weightEntries, cycle, today, weightUnit)
    }
    val rollingWeightHero = remember(weightEntries, cycle.startDate, today) {
        FatLossAnalytics.computeRollingWeightHero(weightEntries, cycle.startDate, today)
    }
    // Universal cycle support: enable Same-Day Weigh-In trio for all training cycle types.
    val sameDayTrio = remember(weightEntries, cycle.startDate, today) {
        FatLossAnalytics.computeSameDayWeightTrio(weightEntries, cycle.startDate, today)
    }

    WeightProgressionHeroCard(
        title = "Weight Progression (${cycle.name})",
        startWeightKg = startWeightKg,
        startDateFormatted = startDateFormatted,
        currentWeightKg = currentWeightKg,
        currentDate = currentDate,
        goalWeightKg = goalWeightKg,
        weightUnit = weightUnit,
        dayOverDayDelta = dayOverDayDelta,
        dropStreakDays = dropStreakDays,
        pace7 = pace7,
        pace14 = pace14,
        paceComparison7d = paceComparison7d,
        forecast = forecast,
        onLogWeight = onLogWeight,
        modifier = modifier,
        referenceDate = today,
        paceTargets = paceTargets,
        lastWeekEntry = lastWeekEntry,
        progressiveAverage = progressiveAverage,
        paceComparison14d = paceComparison14d,
        rollingWeightHero = rollingWeightHero,
        sameDayTrio = sameDayTrio,
        requiredPace = requiredPace,
        pace21 = pace21,
        pace28 = pace28,
        paceComparison21d = paceComparison21d,
        paceComparison28d = paceComparison28d,
        multiHorizonForecast = multiHorizonForecast,
        cycleMomentumState = cycleMomentumState,
        onUpdateSubcycleType = onUpdateSubcycleType,
        globalDefaultWeights = defaultHorizonWeights,
        onUpdateCycleHorizonWeights = onUpdateCycleHorizonWeights,
        onSetGlobalDefaultHorizonWeights = onSetGlobalDefaultHorizonWeights,
        previewMomentumForWeights = { candidate ->
            FatLossAnalytics.computeCycleMomentumState(
                entries = weightEntries,
                cycle = cycle.withHorizonWeights(candidate),
                today = today,
                weightUnit = weightUnit,
                globalDefaultWeights = defaultHorizonWeights
            ) as? CycleMomentumState.Active
        }
    )
}

internal const val NO_DATA_PLACEHOLDER = "—"
internal const val NO_DATA_CONTENT_DESCRIPTION = "No data"
internal const val PACE_14_NULL_SUBTITLE = "Needs weigh-in 14+ days ago"
internal const val PACE_21_NULL_SUBTITLE = "Needs weigh-in 21+ days ago"
internal const val PACE_28_NULL_SUBTITLE = "Needs weigh-in 28+ days ago"
internal const val PACE_14_MATURE_SUBTITLE = "Smoothed trend"
internal const val GOAL_ARRIVAL_ESTIMATIONS_HEADER = "GOAL ARRIVAL ESTIMATIONS"
internal const val CURRENT_GOAL_AND_TARGET_HEADER = "Current Goal & Target"
internal const val WEIGHTED_AVERAGE_ROW_TITLE = "Weighted Average"

private val pillarDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM", Locale.US)

internal const val ROLLING_AVERAGES_SECTION_HEADER = "ROLLING AVERAGES"

internal fun resolveDailyWeighInSectionHeader(referenceDate: LocalDate = LocalDate.now()): String {
    val dayName = referenceDate.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.US).uppercase()
    return "DAILY WEIGH-IN ($dayName)"
}

/**
 * Left pillar header. Shows "LAST WK 7D" for the prior 7-day window average, or "LAST WEEK (<DAY>)"
 * when the value falls back to a single raw weigh-in from 7 days before [currentDate].
 */
internal fun resolveLeftPillarHeader(currentDate: LocalDate = LocalDate.now(), isRollingAverage: Boolean = true): String {
    if (isRollingAverage) return "LAST WK 7D"
    val dayName = currentDate.minusDays(7).dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.US).uppercase()
    return "LAST WEEK ($dayName)"
}

internal fun resolvePillarWeightDisplay(weightKg: Double?, weightUnit: String): String {
    return if (weightKg != null) {
        val isImperial = weightUnit.equals("lbs", ignoreCase = true)
        val display = if (isImperial) WeightAnalytics.kgToLbs(weightKg) else weightKg
        "${String.format(Locale.US, "%.1f", display)} $weightUnit"
    } else {
        NO_DATA_PLACEHOLDER
    }
}

internal fun resolveLeftPillarValue(lastWeekEntry: WeightEntry?, weightUnit: String): String =
    resolvePillarWeightDisplay(lastWeekEntry?.weightKg, weightUnit)

internal fun resolveLeftPillarSubtitle(lastWeekEntry: WeightEntry?): String {
    return if (lastWeekEntry != null) {
        "(${lastWeekEntry.date.format(pillarDateFormatter)})"
    } else {
        "No log"
    }
}

internal fun resolveLeftPillarSubtitle(delta7dKg: Double?, weightUnit: String): String =
    formatWeeklyDelta(delta7dKg, weightUnit)

/**
 * Center pillar header. Shows "7D AVG" for the current 7-day window average, or "TODAY" / "LATEST"
 * when the value falls back to the raw latest weigh-in on [currentDate].
 */
internal fun resolveCenterPillarHeader(
    currentDate: LocalDate = LocalDate.now(),
    referenceDate: LocalDate = LocalDate.now(),
    isRollingAverage: Boolean = true
): String = when {
    isRollingAverage -> "7D AVG"
    currentDate == referenceDate -> "TODAY"
    else -> "LATEST"
}

internal fun resolveCenterPillarValue(weightKg: Double?, weightUnit: String): String =
    resolvePillarWeightDisplay(weightKg, weightUnit)

internal fun resolveRightPillarHeader(progressiveAverage: ProgressiveAverageResult? = null): String {
    val window = progressiveAverage?.windowSpanDays ?: 14
    return "${window}D AVG"
}

internal fun resolveRightPillarValue(progressiveAverage: ProgressiveAverageResult?, weightUnit: String): String =
    resolvePillarWeightDisplay(progressiveAverage?.averageKg, weightUnit)

internal fun resolveRightPillarSubtitle(loggedDaysCount: Int): String {
    return if (loggedDaysCount > 0) {
        val countLabel = if (loggedDaysCount == 1) "1 log" else "$loggedDaysCount logs"
        "($countLabel)"
    } else {
        "No log"
    }
}

internal fun resolveRightPillarSubtitle(progressiveAverage: ProgressiveAverageResult?): String =
    resolveRightPillarSubtitle(progressiveAverage?.loggedDaysCount ?: 0)

private fun toDisplayWeight(weightKg: Double, weightUnit: String): Double =
    if (weightUnit.equals("lbs", ignoreCase = true)) WeightAnalytics.kgToLbs(weightKg) else weightKg

/**
 * Remaining distance to goal in the display unit, from the displayed 1-decimal 7D average and goal values.
 * Zero or negative means the goal is reached at displayed precision.
 */
internal fun resolveGoalRemainingDisplay(today7dAvgKg: Double, goalWeightKg: Double, weightUnit: String): Double =
    FatLossAnalytics.diff1(toDisplayWeight(today7dAvgKg, weightUnit), toDisplayWeight(goalWeightKg, weightUnit))

/**
 * Top track progress fraction from the displayed 1-decimal start, 7D average, and goal values,
 * so `(START - 7D AVG) / (START - GOAL)` reconciles in the selected unit.
 */
internal fun resolveGoalProgressFraction(
    startWeightKg: Double,
    today7dAvgKg: Double,
    goalWeightKg: Double,
    weightUnit: String
): Float {
    val startDisplay = toDisplayWeight(startWeightKg, weightUnit)
    val totalDistance = FatLossAnalytics.diff1(startDisplay, toDisplayWeight(goalWeightKg, weightUnit))
    if (totalDistance <= 0.0) return 1f
    val covered = FatLossAnalytics.diff1(startDisplay, toDisplayWeight(today7dAvgKg, weightUnit))
    return (covered / totalDistance).toFloat().coerceIn(0f, 1f)
}

internal fun formatWeeklyDelta(deltaKg: Double?, weightUnit: String): String {
    if (deltaKg == null) return NO_DATA_PLACEHOLDER
    val isImperial = weightUnit.equals("lbs", ignoreCase = true)
    val deltaInUnit = if (isImperial) WeightAnalytics.kgToLbs(deltaKg) else deltaKg
    return when {
        deltaInUnit < -0.05 -> String.format(Locale.US, "%.1f %s", deltaInUnit, weightUnit)
        deltaInUnit > 0.05 -> String.format(Locale.US, "+%.1f %s", deltaInUnit, weightUnit)
        else -> String.format(Locale.US, "0.0 %s", weightUnit)
    }
}

internal fun paceTrendIcon(trend: PaceTrend?): String? = when (trend) {
    PaceTrend.LOSS -> "▼ "
    PaceTrend.GAIN -> "▲ "
    PaceTrend.NEUTRAL -> "— "
    null -> null
}

internal fun resolvePaceChipValue(
    pace: PaceRateResult?,
    weightUnit: String,
    useTwoDecimals: Boolean = false
): String {
    return if (pace != null) {
        val icon = paceTrendIcon(pace.trend) ?: ""
        val formatted = if (useTwoDecimals) pace.formatDisplay2(weightUnit) else pace.formatDisplay(weightUnit)
        "$icon$formatted"
    } else {
        NO_DATA_PLACEHOLDER
    }
}

internal fun resolvePaceChipContentDescription(pace: PaceRateResult?): String? {
    return if (pace == null) NO_DATA_CONTENT_DESCRIPTION else null
}

internal fun resolvePace14Subtitle(
    pace14: PaceRateResult?,
    comparison: PaceComparisonResult? = null,
    weightUnit: String = "kg",
    referenceDate: LocalDate = LocalDate.now(),
    useTwoDecimals: Boolean = false
): String {
    return FatLossAnalytics.format14DayPaceSubtitle(comparison, pace14, weightUnit, referenceDate, useTwoDecimals)
}

internal fun resolvePace21Subtitle(
    pace21: PaceRateResult?,
    comparison: PaceComparisonResult? = null,
    weightUnit: String = "kg",
    referenceDate: LocalDate = LocalDate.now(),
    useTwoDecimals: Boolean = false
): String {
    return FatLossAnalytics.format21DayPaceSubtitle(comparison, pace21, weightUnit, referenceDate, useTwoDecimals)
}

internal fun resolvePace28Subtitle(
    pace28: PaceRateResult?,
    comparison: PaceComparisonResult? = null,
    weightUnit: String = "kg",
    referenceDate: LocalDate = LocalDate.now(),
    useTwoDecimals: Boolean = false
): String {
    return FatLossAnalytics.format28DayPaceSubtitle(comparison, pace28, weightUnit, referenceDate, useTwoDecimals)
}

internal fun resolveHorizonRowLeftLabel(row: HorizonEstimationRow): String =
    row.formatLeftLabel()

internal fun resolveHorizonRowRightValue(row: HorizonEstimationRow): String =
    row.formatRightValue()

internal fun resolveWeightedRowSummaryText(row: HorizonEstimationRow): String =
    row.formatWeightedSummary()

internal fun resolveHorizonRowBadgeText(row: HorizonEstimationRow): String? = when (val st = row.state) {
    is HorizonRowState.Projected -> st.badgeText
    is HorizonRowState.Stalled -> "Stalled"
    is HorizonRowState.NotEnoughData -> null
}

internal fun resolveHorizonRowContentDescription(row: HorizonEstimationRow): String {
    val badge = resolveHorizonRowBadgeText(row)
    if (row.isWeightedAverage) {
        val summary = row.formatWeightedSummary()
        return if (badge != null) {
            "$WEIGHTED_AVERAGE_ROW_TITLE $summary, $badge"
        } else {
            "$WEIGHTED_AVERAGE_ROW_TITLE $summary"
        }
    }
    val left = row.formatLeftLabel()
    val right = row.formatRightValue()
    return if (badge != null) {
        "${row.windowDays}-day horizon ($left): $right, $badge"
    } else {
        "${row.windowDays}-day horizon ($left): $right"
    }
}

internal const val PACE_AND_LINEAR_TARGETS_HEADER = "PACE & LINEAR TARGETS"
internal const val TARGET_ROW_7D_AVG_HEADER = "7D ROLLING AVERAGE"
internal const val TARGET_ROW_14D_AVG_HEADER = "14D ROLLING AVERAGE"
internal const val TARGET_ROW_21D_AVG_HEADER = "21D ROLLING AVERAGE"
internal const val TARGET_ROW_28D_AVG_HEADER = "28D ROLLING AVERAGE"

private fun formatTargetWeight(value: Double, useTwoDecimals: Boolean): String =
    if (useTwoDecimals) String.format(Locale.US, "%.2f", value) else value.trimmed()

internal fun resolvePaceTargetsContainerStateText(state: PaceTargetsState): String? = when (state) {
    is PaceTargetsState.Unavailable -> "Pace & Linear Targets Unavailable: Set cycle goal weight and end date"
    is PaceTargetsState.Stalled -> "Pace Stalled: Surplus/maintenance pace detected"
    is PaceTargetsState.GoalReached -> "Goal reached! 🎉"
    is PaceTargetsState.CycleEnded -> "Cycle ended"
    is PaceTargetsState.Available -> null
}

internal fun resolveLinearTodayValue(column: ColumnState): String = when (column) {
    is ColumnState.Value -> "${formatTargetWeight(column.targetWeightDisplay, true)} ${column.unitLabel}"
    is ColumnState.AlreadyBelowTarget -> "${formatTargetWeight(column.targetWeightDisplay, true)} ${column.unitLabel}"
    is ColumnState.NeedsLog,
    is ColumnState.NeedsTodayLog,
    is ColumnState.InsufficientHistory -> NO_DATA_PLACEHOLDER
}

internal fun resolveLinearTodaySubtitle(column: ColumnState): String? =
    (column as? ColumnState.Value)?.let { resolveExpectedTodaySubtitle(it.copy(useTwoDecimals = true)) }

internal fun resolveExpectedTodayValue(column: ColumnState): String = when (column) {
    is ColumnState.Value -> "${formatTargetWeight(column.targetWeightDisplay, column.useTwoDecimals)} ${column.unitLabel}"
    is ColumnState.AlreadyBelowTarget -> "${column.targetWeightDisplay.trimmed()} ${column.unitLabel}"
    is ColumnState.NeedsLog,
    is ColumnState.NeedsTodayLog,
    is ColumnState.InsufficientHistory -> NO_DATA_PLACEHOLDER
}

internal fun resolveExpectedTodaySubtitle(column: ColumnState, windowDays: Int = 7): String? = when (column) {
    is ColumnState.InsufficientHistory -> "Needs $windowDays days history"
    is ColumnState.NeedsLog -> "Needs log from ${column.requiredDate.formatShort()}"
    is ColumnState.NeedsTodayLog -> "Needs today's log"
    is ColumnState.AlreadyBelowTarget -> null
    is ColumnState.Value -> {
        if (column.deltaDisplay == null || column.status == null) null
        else {
            val formattedDelta = formatTargetWeight(kotlin.math.abs(column.deltaDisplay), column.useTwoDecimals)
            when (column.status) {
                PaceTargetStatus.ON_PACE -> "On pace"
                PaceTargetStatus.AHEAD -> "-$formattedDelta ${column.unitLabel} ahead"
                PaceTargetStatus.OFF_PACE -> "+$formattedDelta ${column.unitLabel} off pace"
            }
        }
    }
}

private fun resolveSpokenUnit(unitLabel: String): String =
    if (unitLabel.equals("kg", ignoreCase = true)) "kilograms" else "lbs"

internal fun resolveExpectedTodayContentDescription(column: ColumnState, windowDays: Int = 7): String = when (column) {
    is ColumnState.InsufficientHistory -> "Expected Today: Needs $windowDays days history"
    is ColumnState.NeedsLog -> "Expected Today: Needs log from ${column.requiredDate.formatShort()}"
    is ColumnState.NeedsTodayLog -> "Expected Today: Needs today's log"
    is ColumnState.AlreadyBelowTarget -> {
        val base = "Expected Today: ${column.targetWeightDisplay.trimmed()} ${column.unitLabel}"
        if (column.baselineWeightDisplay != null) {
            val spokenUnit = resolveSpokenUnit(column.unitLabel)
            "$base, Last week, same day: ${column.baselineWeightDisplay.trimmed()} $spokenUnit"
        } else {
            base
        }
    }
    is ColumnState.Value -> {
        val sub = resolveExpectedTodaySubtitle(column, windowDays)
        val valStr = formatTargetWeight(column.targetWeightDisplay, column.useTwoDecimals)
        val base = if (sub != null) "Expected Today: $valStr ${column.unitLabel}, $sub"
        else "Expected Today: $valStr ${column.unitLabel}"
        if (column.baselineWeightDisplay != null) {
            val spokenUnit = resolveSpokenUnit(column.unitLabel)
            val baseStr = formatTargetWeight(column.baselineWeightDisplay, column.useTwoDecimals)
            "$base, Last week, same day: $baseStr $spokenUnit"
        } else {
            base
        }
    }
}

internal fun resolveTargetTomorrowValue(column: ColumnState): String = when (column) {
    is ColumnState.Value -> "${formatTargetWeight(column.targetWeightDisplay, column.useTwoDecimals)} ${column.unitLabel}"
    is ColumnState.AlreadyBelowTarget -> "${column.targetWeightDisplay.trimmed()} ${column.unitLabel}"
    is ColumnState.NeedsLog,
    is ColumnState.NeedsTodayLog,
    is ColumnState.InsufficientHistory -> NO_DATA_PLACEHOLDER
}

internal fun resolveTargetTomorrowSubtitle(column: ColumnState, windowDays: Int = 7): String? = when (column) {
    is ColumnState.InsufficientHistory -> "Needs $windowDays days history"
    is ColumnState.NeedsLog -> "Needs log from ${column.requiredDate.formatShort()}"
    is ColumnState.NeedsTodayLog -> "Needs today's log"
    is ColumnState.AlreadyBelowTarget ->
        "Already below target (-${kotlin.math.abs(column.marginDisplay).trimmed()} ${column.unitLabel})"
    is ColumnState.Value -> {
        if (column.deltaDisplay == null) null
        else if (column.isDailyStep) "-${formatTargetWeight(kotlin.math.abs(column.deltaDisplay), true)} ${column.unitLabel}/day"
        else "-${formatTargetWeight(kotlin.math.abs(column.deltaDisplay), column.useTwoDecimals)} ${column.unitLabel} overnight"
    }
}

internal fun resolveTargetTomorrowContentDescription(column: ColumnState, windowDays: Int = 7): String = when (column) {
    is ColumnState.InsufficientHistory -> "Target Tomorrow: Needs $windowDays days history"
    is ColumnState.NeedsLog -> "Target Tomorrow: Needs log from ${column.requiredDate.formatShort()}"
    is ColumnState.NeedsTodayLog -> "Target Tomorrow: Needs today's log"
    is ColumnState.AlreadyBelowTarget -> {
        val sub = resolveTargetTomorrowSubtitle(column, windowDays)
        val base = "Target Tomorrow: ${column.targetWeightDisplay.trimmed()} ${column.unitLabel}, $sub"
        if (column.baselineWeightDisplay != null) {
            val spokenUnit = resolveSpokenUnit(column.unitLabel)
            "$base, Last week, same day as tomorrow: ${column.baselineWeightDisplay.trimmed()} $spokenUnit"
        } else {
            base
        }
    }
    is ColumnState.Value -> {
        val sub = resolveTargetTomorrowSubtitle(column, windowDays)
        val valStr = formatTargetWeight(column.targetWeightDisplay, column.useTwoDecimals)
        val base = if (sub != null) "Target Tomorrow: $valStr ${column.unitLabel}, $sub"
        else "Target Tomorrow: $valStr ${column.unitLabel}"
        if (column.baselineWeightDisplay != null) {
            val spokenUnit = resolveSpokenUnit(column.unitLabel)
            val baseStr = formatTargetWeight(column.baselineWeightDisplay, column.useTwoDecimals)
            "$base, Last week, same day as tomorrow: $baseStr $spokenUnit"
        } else {
            base
        }
    }
}

internal fun resolveTargetCellContentDescription(
    rowLabel: String,
    columnLabel: String,
    valueText: String,
    subtitleText: String?
): String = if (subtitleText != null) {
    "$rowLabel $columnLabel: $valueText, $subtitleText"
} else {
    "$rowLabel $columnLabel: $valueText"
}

internal fun resolveColumnBaselineText(column: ColumnState): String? = when (column) {
    is ColumnState.Value -> column.baselineWeightDisplay?.let {
        "Last week: ${formatTargetWeight(it, column.useTwoDecimals)} ${column.unitLabel}"
    }
    is ColumnState.AlreadyBelowTarget -> column.baselineWeightDisplay?.let { "Last week: ${it.trimmed()} ${column.unitLabel}" }
    is ColumnState.NeedsLog,
    is ColumnState.NeedsTodayLog,
    is ColumnState.InsufficientHistory -> null
}

@Composable
fun TheoreticalPaceTargetsBox(
    paceTargets: PaceTargetsState,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest
    ) {
        when (paceTargets) {
            is PaceTargetsState.Unavailable,
            is PaceTargetsState.Stalled,
            is PaceTargetsState.GoalReached,
            is PaceTargetsState.CycleEnded -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = resolvePaceTargetsContainerStateText(paceTargets) ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
            is PaceTargetsState.Available -> {
                val fontScale = LocalDensity.current.fontScale
                val targetTextStyle = if (fontScale >= 1.25f) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleSmall
                val subtitleTextStyle = if (fontScale >= 1.25f) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = PACE_AND_LINEAR_TARGETS_HEADER,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    paceTargets.rows.forEachIndexed { index, rowState ->
                        if (index > 0) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                        }
                        TargetRowSection(
                            rowTitle = rowState.rowHeader,
                            rowState = rowState,
                            targetTextStyle = targetTextStyle,
                            subtitleTextStyle = subtitleTextStyle
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TargetRowSection(
    rowTitle: String,
    rowState: TargetRowState,
    targetTextStyle: TextStyle,
    subtitleTextStyle: TextStyle
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = rowTitle,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            // 1. Column: Linear Today
            val linearValue = resolveLinearTodayValue(rowState.linearToday)
            val linearSub = resolveLinearTodaySubtitle(rowState.linearToday)
            val linearDesc = resolveTargetCellContentDescription(rowTitle, "Linear Today", linearValue, linearSub)
            TargetCellColumn(
                label = "Linear Today",
                valueText = linearValue,
                subtitleText = linearSub,
                subtitleColor = paceStatusSubtitleColor(rowState.linearToday),
                contentDesc = linearDesc,
                targetTextStyle = targetTextStyle,
                subtitleTextStyle = subtitleTextStyle
            )

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )

            // 2. Column: Expected Today
            val expectedValue = resolveExpectedTodayValue(rowState.expectedToday)
            val expectedSub = resolveExpectedTodaySubtitle(rowState.expectedToday, rowState.windowDays)
            val expectedDesc = resolveTargetCellContentDescription(rowTitle, "Expected Today", expectedValue, expectedSub)
            TargetCellColumn(
                label = "Expected Today",
                valueText = expectedValue,
                subtitleText = expectedSub,
                subtitleColor = paceStatusSubtitleColor(rowState.expectedToday),
                contentDesc = expectedDesc,
                targetTextStyle = targetTextStyle,
                subtitleTextStyle = subtitleTextStyle
            )

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )

            // 3. Column: Target Tomorrow
            val tomorrowValue = resolveTargetTomorrowValue(rowState.targetTomorrow)
            val tomorrowSub = resolveTargetTomorrowSubtitle(rowState.targetTomorrow, rowState.windowDays)
            val tomorrowDesc = resolveTargetCellContentDescription(rowTitle, "Target Tomorrow", tomorrowValue, tomorrowSub)
            val tomorrowSubColor = if (rowState.targetTomorrow is ColumnState.AlreadyBelowTarget) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            TargetCellColumn(
                label = "Target Tomorrow",
                valueText = tomorrowValue,
                subtitleText = tomorrowSub,
                subtitleColor = tomorrowSubColor,
                contentDesc = tomorrowDesc,
                targetTextStyle = targetTextStyle,
                subtitleTextStyle = subtitleTextStyle
            )
        }
    }
}

@Composable
private fun paceStatusSubtitleColor(column: ColumnState): Color = when ((column as? ColumnState.Value)?.status) {
    PaceTargetStatus.AHEAD -> MaterialTheme.colorScheme.primary
    PaceTargetStatus.OFF_PACE -> MaterialTheme.colorScheme.tertiary
    PaceTargetStatus.ON_PACE, null -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
private fun RowScope.TargetCellColumn(
    label: String,
    valueText: String,
    subtitleText: String?,
    subtitleColor: Color,
    contentDesc: String,
    targetTextStyle: TextStyle,
    subtitleTextStyle: TextStyle
) {
    Column(
        modifier = Modifier
            .weight(1f)
            .semantics(mergeDescendants = true) {
                contentDescription = contentDesc
            },
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = valueText,
            style = targetTextStyle,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitleText != null) {
            Text(
                text = subtitleText,
                style = subtitleTextStyle,
                color = subtitleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

internal data class PaceTrendStyle(val icon: String?, val color: Color)

@Composable
internal fun paceTrendStyle(trend: PaceTrend?): PaceTrendStyle = when (trend) {
    PaceTrend.LOSS -> PaceTrendStyle(paceTrendIcon(trend), MaterialTheme.colorScheme.tertiary)
    PaceTrend.GAIN -> PaceTrendStyle(paceTrendIcon(trend), MaterialTheme.colorScheme.error)
    PaceTrend.NEUTRAL -> PaceTrendStyle(paceTrendIcon(trend), MaterialTheme.colorScheme.onSurfaceVariant)
    null -> PaceTrendStyle(null, MaterialTheme.colorScheme.onSurfaceVariant)
}

internal fun resolveSameDayWeightDisplay(weightKg: Double?, weightUnit: String): String {
    if (weightKg == null) return NO_DATA_PLACEHOLDER
    val isImperial = weightUnit.equals("lbs", ignoreCase = true)
    val displayWeight = if (isImperial) WeightAnalytics.kgToLbs(weightKg) else weightKg
    return String.format(Locale.US, "%.1f %s", displayWeight, weightUnit)
}

internal fun resolveSameDayDeltaDisplay(
    currentWeightKg: Double?,
    priorWeightKg: Double?,
    weightUnit: String
): String = FatLossAnalytics.formatSameDayWeightDelta(currentWeightKg, priorWeightKg, weightUnit)

@Composable
fun SameDayWeightTrioRow(
    sameDayTrio: SameDayWeightTrioState,
    weightUnit: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Column: LAST WEEK
        Column(
            modifier = Modifier.weight(1.0f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "LAST WEEK",
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 1.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            val lastWeekDisplay = resolveSameDayWeightDisplay(sameDayTrio.lastWeekSameDayWeightKg, weightUnit)
            Text(
                text = lastWeekDisplay,
                modifier = if (lastWeekDisplay == NO_DATA_PLACEHOLDER) {
                    Modifier.semantics(mergeDescendants = true) { contentDescription = NO_DATA_CONTENT_DESCRIPTION }
                } else Modifier,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            val lastWeekDeltaDisplay = resolveSameDayDeltaDisplay(
                sameDayTrio.currentDailyWeightKg,
                sameDayTrio.lastWeekSameDayWeightKg,
                weightUnit
            )
            Text(
                text = lastWeekDeltaDisplay,
                modifier = if (lastWeekDeltaDisplay == NO_DATA_PLACEHOLDER) {
                    Modifier.semantics(mergeDescendants = true) { contentDescription = NO_DATA_CONTENT_DESCRIPTION }
                } else Modifier,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Center Column: TODAY
        Column(
            modifier = Modifier.weight(1.25f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "TODAY",
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 1.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            val currentDisplay = resolveSameDayWeightDisplay(sameDayTrio.currentDailyWeightKg, weightUnit)
            Text(
                text = currentDisplay,
                modifier = if (currentDisplay == NO_DATA_PLACEHOLDER) {
                    Modifier.semantics(mergeDescendants = true) { contentDescription = NO_DATA_CONTENT_DESCRIPTION }
                } else Modifier,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Right Column: 2 WKS AGO
        Column(
            modifier = Modifier.weight(1.0f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "2 WKS AGO",
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 1.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            val twoWeeksAgoDisplay = resolveSameDayWeightDisplay(sameDayTrio.twoWeeksAgoSameDayWeightKg, weightUnit)
            Text(
                text = twoWeeksAgoDisplay,
                modifier = if (twoWeeksAgoDisplay == NO_DATA_PLACEHOLDER) {
                    Modifier.semantics(mergeDescendants = true) { contentDescription = NO_DATA_CONTENT_DESCRIPTION }
                } else Modifier,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            val twoWeeksAgoDeltaDisplay = resolveSameDayDeltaDisplay(
                sameDayTrio.currentDailyWeightKg,
                sameDayTrio.twoWeeksAgoSameDayWeightKg,
                weightUnit
            )
            Text(
                text = twoWeeksAgoDeltaDisplay,
                modifier = if (twoWeeksAgoDeltaDisplay == NO_DATA_PLACEHOLDER) {
                    Modifier.semantics(mergeDescendants = true) { contentDescription = NO_DATA_CONTENT_DESCRIPTION }
                } else Modifier,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeightProgressionHeroCard(
    title: String,
    startWeightKg: Double?,
    startDateFormatted: String,
    currentWeightKg: Double,
    currentDate: LocalDate,
    goalWeightKg: Double?,
    weightUnit: String,
    dayOverDayDelta: DayOverDayDelta?,
    dropStreakDays: Int,
    pace7: PaceRateResult?,
    pace14: PaceRateResult?,
    paceComparison7d: PaceComparisonResult?,
    forecast: PaceForecast?,
    onLogWeight: () -> Unit,
    modifier: Modifier = Modifier,
    referenceDate: LocalDate = LocalDate.now(),
    paceTargets: PaceTargetsState? = null,
    lastWeekEntry: WeightEntry? = null,
    progressiveAverage: ProgressiveAverageResult? = null,
    paceComparison14d: PaceComparisonResult? = null,
    rollingWeightHero: RollingWeightHeroState? = null,
    today7dAvgKg: Double? = null,
    lastWeek7dAvgKg: Double? = null,
    delta7dKg: Double? = null,
    today14dAvgKg: Double? = null,
    delta14dKg: Double? = null,
    loggedDaysCount14d: Int = 0,
    sameDayTrio: SameDayWeightTrioState? = null,
    requiredPace: RequiredPaceResult? = null,
    cycleMomentumState: CycleMomentumState? = null,
    onUpdateSubcycleType: (WeightSubcycleType) -> Unit = {},
    pace21: PaceRateResult? = null,
    pace28: PaceRateResult? = null,
    paceComparison21d: PaceComparisonResult? = null,
    paceComparison28d: PaceComparisonResult? = null,
    multiHorizonForecast: MultiHorizonForecastState? = null,
    globalDefaultWeights: WeeklyBodyWeightWeights = WeeklyBodyWeightWeights.DEFAULT,
    onUpdateCycleHorizonWeights: (WeeklyBodyWeightWeights?) -> Unit = {},
    onSetGlobalDefaultHorizonWeights: (WeeklyBodyWeightWeights) -> Unit = {},
    previewMomentumForWeights: (WeeklyBodyWeightWeights) -> CycleMomentumState.Active? = { null }
) {
    val isImperial = weightUnit.equals("lbs", ignoreCase = true)
    val today7dWindowAvgKg = today7dAvgKg ?: rollingWeightHero?.today7dAvgKg
    val lastWeek7dWindowAvgKg = lastWeek7dAvgKg ?: rollingWeightHero?.lastWeek7dAvgKg
    val resolvedToday7dAvgKg = today7dWindowAvgKg ?: currentWeightKg
    val resolvedLastWeek7dAvgKg = lastWeek7dWindowAvgKg ?: lastWeekEntry?.weightKg
    val resolvedToday14dAvgKg = today14dAvgKg ?: rollingWeightHero?.today14dAvgKg ?: progressiveAverage?.averageKg
    val resolvedDelta7dKg = delta7dKg ?: rollingWeightHero?.delta7dKg ?: resolvedLastWeek7dAvgKg?.let {
        FatLossAnalytics.diff1(FatLossAnalytics.round1(resolvedToday7dAvgKg), FatLossAnalytics.round1(it))
    }
    val resolvedDelta14dKg = delta14dKg ?: rollingWeightHero?.delta14dKg
    val resolvedLoggedDaysCount14d = if (loggedDaysCount14d > 0) loggedDaysCount14d else (rollingWeightHero?.loggedDaysCount14d ?: progressiveAverage?.loggedDaysCount ?: 0)

    SectionCard(
        title = title,
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // 1. Top Reference Track (Start & Goal Anchors)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Start Anchor (Left)
                Column(
                    modifier = Modifier.weight(1f, fill = false),
                    horizontalAlignment = Alignment.Start
                ) {
                    val startLine1 = if (startWeightKg != null) {
                        val startDisplay = if (isImperial) WeightAnalytics.kgToLbs(startWeightKg) else startWeightKg
                        "START ${String.format(Locale.US, "%.1f", startDisplay)} $weightUnit"
                    } else {
                        "START -- $weightUnit"
                    }
                    Text(
                        text = startLine1,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "($startDateFormatted)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Progress bar between anchors (hidden when goal or start is null)
                if (startWeightKg != null && goalWeightKg != null) {
                    val progressFraction = resolveGoalProgressFraction(
                        startWeightKg = startWeightKg,
                        today7dAvgKg = resolvedToday7dAvgKg,
                        goalWeightKg = goalWeightKg,
                        weightUnit = weightUnit
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.1f%% to goal", progressFraction * 100f),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        LinearProgressIndicator(
                            progress = { progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                    }
                }

                // Goal Anchor (Right)
                Column(
                    modifier = Modifier.weight(1f, fill = false),
                    horizontalAlignment = Alignment.End
                ) {
                    val goalLine1 = if (goalWeightKg != null) {
                        val goalDisplay = if (isImperial) WeightAnalytics.kgToLbs(goalWeightKg) else goalWeightKg
                        "GOAL ${String.format(Locale.US, "%.1f", goalDisplay)} $weightUnit"
                    } else {
                        "GOAL: No target"
                    }
                    Text(
                        text = goalLine1,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (goalWeightKg != null) {
                        val remainingDisplay = resolveGoalRemainingDisplay(resolvedToday7dAvgKg, goalWeightKg, weightUnit)
                        val isGoalReached = remainingDisplay <= 0.0
                        val goalLine2 = if (isGoalReached) {
                            "Goal reached"
                        } else {
                            "(-${String.format(Locale.US, "%.1f", remainingDisplay)} $weightUnit left)"
                        }
                        Text(
                            text = goalLine2,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isGoalReached) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 2. Hero Centerpiece (3-Pillar Row & Intelligence Pills)
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = ROLLING_AVERAGES_SECTION_HEADER,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 1.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left Pillar: LAST WK 7D (or LAST WEEK (DAY) raw-entry fallback)
                    Column(
                        modifier = Modifier.weight(1.0f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = resolveLeftPillarHeader(currentDate, isRollingAverage = lastWeek7dWindowAvgKg != null),
                            style = MaterialTheme.typography.labelSmall,
                            letterSpacing = 1.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = resolvePillarWeightDisplay(resolvedLastWeek7dAvgKg, weightUnit),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            // Derived from the two displayed values in the selected unit so it reconciles in kg and lbs
                            text = if (resolvedLastWeek7dAvgKg != null) {
                                FatLossAnalytics.formatSameDayWeightDelta(resolvedToday7dAvgKg, resolvedLastWeek7dAvgKg, weightUnit)
                            } else {
                                formatWeeklyDelta(resolvedDelta7dKg, weightUnit)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Center Hero Pillar: 7D AVG (or TODAY / LATEST raw-entry fallback)
                    Column(
                        modifier = Modifier.weight(1.25f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = resolveCenterPillarHeader(currentDate, referenceDate, isRollingAverage = today7dWindowAvgKg != null),
                            style = MaterialTheme.typography.labelSmall,
                            letterSpacing = 1.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = resolveCenterPillarValue(resolvedToday7dAvgKg, weightUnit),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Right Pillar: 14D AVG
                    Column(
                        modifier = Modifier.weight(1.0f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "14D AVG",
                            style = MaterialTheme.typography.labelSmall,
                            letterSpacing = 1.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = resolvePillarWeightDisplay(resolvedToday14dAvgKg, weightUnit),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = formatWeeklyDelta(resolvedDelta14dKg, weightUnit),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = resolveRightPillarSubtitle(resolvedLoggedDaysCount14d),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (sameDayTrio != null) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                    Text(
                        text = resolveDailyWeighInSectionHeader(referenceDate),
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 1.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SameDayWeightTrioRow(
                        sameDayTrio = sameDayTrio,
                        weightUnit = weightUnit
                    )
                }

                // Centered row for Intelligence Pills (dropStreakDays preserved, vs yesterday removed)
                if (dropStreakDays >= 2 && !currentDate.isBefore(referenceDate.minusDays(1))) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "📉 ${dropStreakDays}-day streak",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 3. Goal Arrival Estimations / Forecast Banner (placed after Daily Weigh-In and before Pace & Linear Targets)
            if (cycleMomentumState is CycleMomentumState.Active || multiHorizonForecast != null || forecast != null) {
                ForecastBanner(
                    forecast = forecast,
                    pace14 = pace14,
                    pace7 = pace7,
                    weightUnit = weightUnit,
                    requiredPace = requiredPace,
                    multiHorizonForecast = multiHorizonForecast,
                    cycleMomentumState = cycleMomentumState,
                    onUpdateSubcycleType = onUpdateSubcycleType,
                    globalDefaultWeights = globalDefaultWeights,
                    onUpdateCycleHorizonWeights = onUpdateCycleHorizonWeights,
                    onSetGlobalDefaultHorizonWeights = onSetGlobalDefaultHorizonWeights,
                    previewMomentumForWeights = previewMomentumForWeights
                )
            }

            // 7-Day Pace Targets Container
            if (paceTargets != null) {
                TheoreticalPaceTargetsBox(paceTargets = paceTargets)
            }

            // 4. Bottom Pace Metrics Split (2x2 Grid: 7D, 14D, 21D, 28D)
            val fontScale = LocalDensity.current.fontScale
            val paceTextStyle = if (fontScale >= 1.25f) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PaceMetricCard(
                        title = "7-Day Pace",
                        pace = pace7,
                        subtitle = FatLossAnalytics.format7DayPaceSubtitle(
                            comparison = paceComparison7d,
                            weightUnit = weightUnit,
                            referenceDate = referenceDate,
                            useTwoDecimals = true
                        ),
                        weightUnit = weightUnit,
                        paceTextStyle = paceTextStyle,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    PaceMetricCard(
                        title = "14-Day Pace",
                        pace = pace14,
                        subtitle = resolvePace14Subtitle(
                            pace14 = pace14,
                            comparison = paceComparison14d,
                            weightUnit = weightUnit,
                            referenceDate = referenceDate,
                            useTwoDecimals = true
                        ),
                        weightUnit = weightUnit,
                        paceTextStyle = paceTextStyle,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PaceMetricCard(
                        title = "21-Day Pace",
                        pace = pace21,
                        subtitle = resolvePace21Subtitle(
                            pace21 = pace21,
                            comparison = paceComparison21d,
                            weightUnit = weightUnit,
                            referenceDate = referenceDate,
                            useTwoDecimals = true
                        ),
                        weightUnit = weightUnit,
                        paceTextStyle = paceTextStyle,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    PaceMetricCard(
                        title = "28-Day Pace",
                        pace = pace28,
                        subtitle = resolvePace28Subtitle(
                            pace28 = pace28,
                            comparison = paceComparison28d,
                            weightUnit = weightUnit,
                            referenceDate = referenceDate,
                            useTwoDecimals = true
                        ),
                        weightUnit = weightUnit,
                        paceTextStyle = paceTextStyle,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onLogWeight) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Log weigh-in")
                }
            }
        }
    }
}

@Composable
private fun PaceMetricCard(
    title: String,
    pace: PaceRateResult?,
    subtitle: String,
    weightUnit: String,
    paceTextStyle: TextStyle,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            val style = paceTrendStyle(pace?.trend)
            val paceText = resolvePaceChipValue(pace, weightUnit, useTwoDecimals = true)
            val paceColor = if (pace != null) style.color else MaterialTheme.colorScheme.onSurfaceVariant
            val paceModifier = if (pace == null) {
                Modifier.semantics { contentDescription = NO_DATA_CONTENT_DESCRIPTION }
            } else {
                Modifier
            }
            Text(
                text = paceText,
                modifier = paceModifier,
                style = paceTextStyle,
                fontWeight = FontWeight.Bold,
                color = paceColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

internal fun resolveForecastPaceSubtitle(
    forecast: PaceForecast,
    pace14: PaceRateResult? = null,
    pace7: PaceRateResult? = null,
    weightUnit: String = "kg"
): String? {
    if (forecast !is PaceForecast.Projected && forecast !is PaceForecast.Stalled) {
        return null
    }

    // A projection names the tier it was computed from; Stalled carries no metadata, so it falls back to
    // the displayed pace chips (same tier order and evaluation date as computePaceForecast).
    val (windowDays, rateKgPerWeek) = when {
        forecast is PaceForecast.Projected && forecast.paceWindowDays != null && forecast.paceRateKgPerWeek != null ->
            Pair(forecast.paceWindowDays, forecast.paceRateKgPerWeek)
        pace14 != null -> Pair(14, pace14.rateKgPerWeek)
        pace7 != null -> Pair(7, pace7.rateKgPerWeek)
        else -> return null
    }

    val formattedRate = FatLossAnalytics.formatPaceRate(rateKgPerWeek, weightUnit)
    return "Based on $windowDays-day pace ($formattedRate)"
}

internal fun resolveRequiredPaceSubtitle(
    forecast: PaceForecast?,
    requiredPace: RequiredPaceResult?
): String? {
    if (
        forecast !is PaceForecast.Projected &&
        forecast !is PaceForecast.Stalled &&
        forecast !is PaceForecast.NotEnoughData
    ) {
        return null
    }
    return requiredPace?.formatSubtitle()
}

@Composable
internal fun ForecastBanner(
    forecast: PaceForecast? = null,
    pace14: PaceRateResult? = null,
    pace7: PaceRateResult? = null,
    weightUnit: String = "kg",
    requiredPace: RequiredPaceResult? = null,
    cycleMomentumState: CycleMomentumState? = null,
    onUpdateSubcycleType: (WeightSubcycleType) -> Unit = {},
    modifier: Modifier = Modifier,
    multiHorizonForecast: MultiHorizonForecastState? = null,
    globalDefaultWeights: WeeklyBodyWeightWeights = WeeklyBodyWeightWeights.DEFAULT,
    onUpdateCycleHorizonWeights: (WeeklyBodyWeightWeights?) -> Unit = {},
    onSetGlobalDefaultHorizonWeights: (WeeklyBodyWeightWeights) -> Unit = {},
    previewMomentumForWeights: (WeeklyBodyWeightWeights) -> CycleMomentumState.Active? = { null }
) {
    if (cycleMomentumState is CycleMomentumState.Active) {
        CycleMomentumEstimationsCard(
            state = cycleMomentumState,
            onUpdateSubcycleType = onUpdateSubcycleType,
            globalDefaultWeights = globalDefaultWeights,
            onUpdateCycleHorizonWeights = onUpdateCycleHorizonWeights,
            onSetGlobalDefaultHorizonWeights = onSetGlobalDefaultHorizonWeights,
            previewMomentumForWeights = previewMomentumForWeights,
            modifier = modifier
        )
        return
    }
    if (multiHorizonForecast != null) {
        MultiHorizonGoalEstimationsBanner(
            state = multiHorizonForecast,
            requiredPace = requiredPace,
            modifier = modifier
        )
        return
    }

    val legacyForecast = forecast ?: return
    val (containerColor, contentColor, icon) = when (legacyForecast) {
        is PaceForecast.GoalReached -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            "🎉"
        )
        is PaceForecast.CycleEnded -> Triple(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "🏁"
        )
        is PaceForecast.NotEnoughData -> Triple(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "ℹ️"
        )
        is PaceForecast.Stalled -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            "⚠️"
        )
        is PaceForecast.Projected -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            "🎯"
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(text = icon, fontSize = 20.sp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = legacyForecast.displayText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor
                )
                if (legacyForecast is PaceForecast.Projected && legacyForecast.targetDate != null) {
                    Text(
                        text = "Projected arrival: ${legacyForecast.targetDate.formatLong()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor.copy(alpha = 0.8f)
                    )
                }
                val subtitle = resolveForecastPaceSubtitle(legacyForecast, pace14, pace7, weightUnit)
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor.copy(alpha = 0.8f)
                    )
                }
                val requiredPaceSubtitle = resolveRequiredPaceSubtitle(legacyForecast, requiredPace)
                if (requiredPaceSubtitle != null) {
                    Text(
                        text = requiredPaceSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}

@Composable
internal fun MultiHorizonGoalEstimationsBanner(
    state: MultiHorizonForecastState,
    requiredPace: RequiredPaceResult? = null,
    modifier: Modifier = Modifier
) {
    when (state) {
        is MultiHorizonForecastState.GoalReached,
        is MultiHorizonForecastState.CycleEnded,
        is MultiHorizonForecastState.NotEnoughData -> {
            val (containerColor, contentColor, icon) = when (state) {
                is MultiHorizonForecastState.GoalReached -> Triple(
                    MaterialTheme.colorScheme.primaryContainer,
                    MaterialTheme.colorScheme.onPrimaryContainer,
                    "🎉"
                )
                is MultiHorizonForecastState.CycleEnded -> Triple(
                    MaterialTheme.colorScheme.surfaceVariant,
                    MaterialTheme.colorScheme.onSurfaceVariant,
                    "🏁"
                )
                is MultiHorizonForecastState.NotEnoughData -> Triple(
                    MaterialTheme.colorScheme.surfaceVariant,
                    MaterialTheme.colorScheme.onSurfaceVariant,
                    "ℹ️"
                )
                is MultiHorizonForecastState.Active -> return
            }
            Surface(
                modifier = modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = containerColor
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(text = icon, fontSize = 20.sp)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = state.displayText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = contentColor
                        )
                        if (state is MultiHorizonForecastState.NotEnoughData && requiredPace != null) {
                            Text(
                                text = requiredPace.formatSubtitle(),
                                style = MaterialTheme.typography.bodySmall,
                                color = contentColor.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }
        }
        is MultiHorizonForecastState.Active -> {
            Surface(
                modifier = modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = GOAL_ARRIVAL_ESTIMATIONS_HEADER,
                            style = MaterialTheme.typography.labelSmall,
                            letterSpacing = 1.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = CURRENT_GOAL_AND_TARGET_HEADER,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = state.benchmarkHeader,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                    WeightedAverageEstimationRowItem(
                        row = state.weightedAverageRow
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        state.rows.forEach { row ->
                            HorizonEstimationRowItem(row = row)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeightedAverageEstimationRowItem(
    row: HorizonEstimationRow
) {
    val contentDesc = resolveHorizonRowContentDescription(row)
    val summaryText = resolveWeightedRowSummaryText(row)
    val badgeText = resolveHorizonRowBadgeText(row)

    val summaryColor = when (row.state) {
        is HorizonRowState.Projected -> MaterialTheme.colorScheme.onSurface
        is HorizonRowState.Stalled -> MaterialTheme.colorScheme.error
        is HorizonRowState.NotEnoughData -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val barFraction = when (val st = row.state) {
        is HorizonRowState.Projected -> st.sufficiencyFraction.coerceIn(0f, 1f)
        is HorizonRowState.Stalled, is HorizonRowState.NotEnoughData -> 0f
    }
    val isOnTrack = (row.state as? HorizonRowState.Projected)?.isOnTrack == true
    val badgeColor = when (row.state) {
        is HorizonRowState.Projected -> if (isOnTrack) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.tertiary
        }
        is HorizonRowState.Stalled -> MaterialTheme.colorScheme.error
        is HorizonRowState.NotEnoughData -> MaterialTheme.colorScheme.outlineVariant
    }
    val barBrush = if (isOnTrack) {
        Brush.horizontalGradient(
            colors = listOf(
                MaterialTheme.colorScheme.primary,
                MaterialTheme.colorScheme.tertiary
            )
        )
    } else {
        Brush.horizontalGradient(
            colors = listOf(badgeColor, badgeColor)
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = contentDesc },
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "✦",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = badgeColor
            )
            Text(
                text = WEIGHTED_AVERAGE_ROW_TITLE,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = summaryText,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = summaryColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (barFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(barFraction)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(4.dp))
                            .background(barBrush)
                    )
                }
            }
            if (badgeText != null) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HorizonEstimationRowItem(
    row: HorizonEstimationRow
) {
    val contentDesc = resolveHorizonRowContentDescription(row)
    val leftLabel = resolveHorizonRowLeftLabel(row)
    val rightValue = resolveHorizonRowRightValue(row)
    val badgeText = resolveHorizonRowBadgeText(row)

    val rightColor = when (row.state) {
        is HorizonRowState.Projected -> MaterialTheme.colorScheme.onSurface
        is HorizonRowState.Stalled -> MaterialTheme.colorScheme.error
        is HorizonRowState.NotEnoughData -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val rightWeight = if (row.state is HorizonRowState.Projected) FontWeight.SemiBold else FontWeight.Normal

    val barFraction = when (val st = row.state) {
        is HorizonRowState.Projected -> st.sufficiencyFraction.coerceIn(0f, 1f)
        is HorizonRowState.Stalled, is HorizonRowState.NotEnoughData -> 0f
    }
    val barColor = when (val st = row.state) {
        is HorizonRowState.Projected -> if (st.isOnTrack) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.tertiary
        }
        is HorizonRowState.Stalled -> MaterialTheme.colorScheme.error
        is HorizonRowState.NotEnoughData -> MaterialTheme.colorScheme.outlineVariant
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = contentDesc },
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Line 1: Left horizon + 2-dec pace + avg weight label | Right estimated weeks + arrival date (or status)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = leftLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = rightValue,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = rightWeight,
                color = rightColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Line 2: Proportional sufficiency bar | Right ahead/late badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (barFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(barFraction)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(3.dp))
                            .background(barColor)
                    )
                }
            }
            if (badgeText != null) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = barColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// --- Cycle Goals View --------------------------------------------------------

internal const val WEEKLY_BODY_WEIGHT_ROW_TITLE = "Weekly Body Weight"
internal const val ESTIMATED_FINISH_WEIGHT_LABEL = "Estimated Finish Weight"
internal const val SELECT_SUBCYCLE_TYPE_SHEET_TITLE = "Select Subcycle Type"
internal const val SELECT_SUBCYCLE_TYPE_SHEET_SUBTITLE = "Changes target velocity corridors and projected finish goal."
internal const val APPLY_SUBCYCLE_TYPE_BUTTON_LABEL = "Apply Subcycle Type"

internal fun resolveSubcycleSelectorPillText(subcycleType: WeightSubcycleType): String =
    "${subcycleType.label} ▾"

internal fun resolveSubcycleSelectorContentDescription(subcycleType: WeightSubcycleType): String =
    "Current subcycle type: ${subcycleType.label}. Double tap to change subcycle type."

internal fun resolveSubcyclePillColors(
    subcycleType: WeightSubcycleType,
    isDarkTheme: Boolean
): Pair<Color, Color> = when (subcycleType) {
    WeightSubcycleType.FAT_LOSS -> if (isDarkTheme) {
        SubcycleFatLossContainerDark to SubcycleFatLossOnDark
    } else {
        SubcycleFatLossContainerLight to SubcycleFatLossOnLight
    }
    WeightSubcycleType.RECOMPOSITION -> if (isDarkTheme) {
        SageContainerDark to SageTertiaryDark
    } else {
        SageContainerLight to SageTertiaryLight
    }
    WeightSubcycleType.MUSCLE_GAIN -> if (isDarkTheme) {
        SubcycleGainContainerDark to SubcycleGainOnDark
    } else {
        SubcycleGainContainerLight to SubcycleGainOnLight
    }
}

internal fun resolveMomentumBadgeColors(
    severity: MomentumSeverity,
    isDarkTheme: Boolean
): Pair<Color, Color> = when (severity) {
    MomentumSeverity.OPTIMAL_GREEN -> if (isDarkTheme) {
        SageContainerDark to SageTertiaryDark
    } else {
        SageContainerLight to SageTertiaryLight
    }
    MomentumSeverity.WARNING_AMBER -> if (isDarkTheme) {
        OchreContainerDark to OchreWarningDark
    } else {
        OchreContainerLight to OchreWarningLight
    }
    MomentumSeverity.CRITICAL_RED -> if (isDarkTheme) {
        CrimsonErrorContainerDark to CrimsonErrorDark
    } else {
        CrimsonErrorContainerLight to CrimsonErrorLight
    }
    MomentumSeverity.NEUTRAL -> if (isDarkTheme) {
        DarkSurfaceContainerHigh to TextDarkModeSlate
    } else {
        LightSurfaceVariant to TextLightModeSlate
    }
}

internal fun resolveMomentumComplianceColor(
    status: CorridorComplianceStatus,
    isDarkTheme: Boolean
): Color = resolveMomentumBadgeColors(status.severity, isDarkTheme).second

internal fun resolveCompositeDiagnosticSubtitle(
    row: HorizonMomentumRow
): String? = row.diagnosticMessage?.let { "↳ $it" }

internal fun resolveWeeklyBodyWeightTitle(
    row: HorizonMomentumRow,
    weightUnit: String
): String = String.format(
    Locale.US,
    "✦ %s: %.1f %s",
    WEEKLY_BODY_WEIGHT_ROW_TITLE,
    FatLossAnalytics.round1(row.currentWeightInUnit),
    weightUnit
)

internal fun resolveWeeklyBodyWeightVelocitySummary(
    row: HorizonMomentumRow,
    weightUnit: String,
    calibrationDay: Int = 1
): String {
    val pace = row.weeklyPaceInUnit
    val mom = row.weeklyMomentumPct
    if (pace == null || mom == null) {
        return "Calibrating (Day ${calibrationDay.coerceIn(1, 8)}/8)"
    }
    val paceStr = FatLossAnalytics.formatSignedTwoDecimals(pace)
    val momStr = FatLossAnalytics.formatSignedPercentage(mom)
    return "Pace: $paceStr $weightUnit/wk · Momentum: $momStr/wk"
}

internal fun resolveWeeklyBodyWeightEstimatedFinishText(
    row: HorizonMomentumRow,
    weightUnit: String
): String? {
    if (!row.isPrimaryComposite) return null
    return FatLossAnalytics.formatEstimatedFinishWeightText(
        momentumWeightInUnit = row.estimatedFinishMomentumInUnit,
        paceWeightInUnit = row.estimatedFinishPaceInUnit,
        weightUnit = weightUnit
    )
}

internal fun resolveHorizonWeightsPillText(
    weights: WeeklyBodyWeightWeights,
    isCycleOverride: Boolean
): String = if (isCycleOverride) "Custom · ${weights.ratioString} ▾" else "${weights.ratioString} ▾"

internal fun resolveHorizonWeightsPillContentDescription(
    weights: WeeklyBodyWeightWeights,
    isCycleOverride: Boolean
): String {
    val scope = if (isCycleOverride) "cycle override" else "global default"
    return "Weekly body weight weights: ${weights.displayLabel()}, $scope. Double tap to change."
}

internal fun resolveHorizonMomentumLeftLabel(
    row: HorizonMomentumRow,
    weightUnit: String,
    calibrationDay: Int = 1,
    weightSharePct: Int? = null
): String {
    val weightStr = String.format(Locale.US, "%.1f %s", FatLossAnalytics.round1(row.currentWeightInUnit), weightUnit)
    val sharePart = weightSharePct?.let { " ($it%)" } ?: ""
    val pace = row.weeklyPaceInUnit
    val mom = row.weeklyMomentumPct
    if (pace == null || mom == null) {
        return "${row.windowDays}D Avg$sharePart: $weightStr (Calibrating Day ${calibrationDay.coerceIn(1, 8)}/8)"
    }
    val paceStr = FatLossAnalytics.formatSignedTwoDecimals(pace)
    val momStr = FatLossAnalytics.formatSignedPercentage(mom)
    return "${row.windowDays}D Avg$sharePart: $weightStr ($paceStr $weightUnit/wk · $momStr/wk)"
}

internal fun resolveHorizonMomentumContentDescription(
    row: HorizonMomentumRow,
    weightUnit: String,
    calibrationDay: Int = 1,
    weightSharePct: Int? = null
): String = if (row.isPrimaryComposite) {
    val estimatedFinishText = resolveWeeklyBodyWeightEstimatedFinishText(row, weightUnit)
    val base = buildString {
        append(resolveWeeklyBodyWeightTitle(row, weightUnit))
        append(", ")
        append(resolveWeeklyBodyWeightVelocitySummary(row, weightUnit, calibrationDay))
        if (estimatedFinishText != null) {
            append(", ")
            append(estimatedFinishText)
        }
        append(", ")
        append(row.statusLabel)
    }
    val helper = row.diagnosticMessage
    if (helper.isNullOrBlank()) base else "$base, $helper"
} else {
    resolveHorizonMomentumLeftLabel(row, weightUnit, calibrationDay, weightSharePct)
}

@Composable
internal fun CorridorRangeGauge(
    gaugePosition: Float,
    statusColor: Color,
    isCalibrating: Boolean,
    subcycleType: WeightSubcycleType = WeightSubcycleType.RECOMPOSITION,
    modifier: Modifier = Modifier
) {
    val clampedPos = gaugePosition.coerceIn(0.02f, 0.98f)
    val activeZoneHighlight = statusColor.copy(alpha = 0.22f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        // 5-Segment Corridor Track: [15% < -1.00% | 22.5% Fat Loss | 25% Recomposition | 22.5% Muscle Gain | 15% > +0.75%]
        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            Box(
                modifier = Modifier
                    .weight(0.15f)
                    .fillMaxHeight()
            )
            Box(
                modifier = Modifier
                    .weight(0.225f)
                    .fillMaxHeight()
                    .background(if (subcycleType == WeightSubcycleType.FAT_LOSS) activeZoneHighlight else Color.Transparent)
            )
            Box(
                modifier = Modifier
                    .weight(0.25f)
                    .fillMaxHeight()
                    .background(if (subcycleType == WeightSubcycleType.RECOMPOSITION) activeZoneHighlight else Color.Transparent)
            )
            Box(
                modifier = Modifier
                    .weight(0.225f)
                    .fillMaxHeight()
                    .background(if (subcycleType == WeightSubcycleType.MUSCLE_GAIN) activeZoneHighlight else Color.Transparent)
            )
            Box(
                modifier = Modifier
                    .weight(0.15f)
                    .fillMaxHeight()
            )
        }
        if (!isCalibrating) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clampedPos)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(statusColor)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun CycleMomentumEstimationsCard(
    state: CycleMomentumState.Active,
    onUpdateSubcycleType: (WeightSubcycleType) -> Unit,
    modifier: Modifier = Modifier,
    globalDefaultWeights: WeeklyBodyWeightWeights = WeeklyBodyWeightWeights.DEFAULT,
    onUpdateCycleHorizonWeights: (WeeklyBodyWeightWeights?) -> Unit = {},
    onSetGlobalDefaultHorizonWeights: (WeeklyBodyWeightWeights) -> Unit = {},
    previewMomentumForWeights: (WeeklyBodyWeightWeights) -> CycleMomentumState.Active? = { null }
) {
    var showSubcycleSheet by rememberSaveable { mutableStateOf(false) }
    var showWeightsSheet by rememberSaveable { mutableStateOf(false) }
    val isDark = isAppDarkTheme()
    val haptic = LocalHapticFeedback.current
    val (pillFill, pillText) = resolveSubcyclePillColors(state.subcycleType, isDark)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Superheader Row: GOAL ARRIVAL ESTIMATIONS + Interactive [Weights ▾] & [Subtype ▾] Pills
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = GOAL_ARRIVAL_ESTIMATIONS_HEADER,
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 1.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (state.isUsingCycleWeightOverride) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (state.isUsingCycleWeightOverride) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showWeightsSheet = true
                            }
                            .semantics {
                                contentDescription = resolveHorizonWeightsPillContentDescription(
                                    weights = state.horizonWeights,
                                    isCycleOverride = state.isUsingCycleWeightOverride
                                )
                            }
                    ) {
                        Text(
                            text = resolveHorizonWeightsPillText(
                                weights = state.horizonWeights,
                                isCycleOverride = state.isUsingCycleWeightOverride
                            ),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = if (state.isUsingCycleWeightOverride) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = pillFill,
                        border = BorderStroke(1.dp, pillText.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showSubcycleSheet = true
                            }
                            .semantics {
                                contentDescription = resolveSubcycleSelectorContentDescription(state.subcycleType)
                            }
                    ) {
                        Text(
                            text = resolveSubcycleSelectorPillText(state.subcycleType),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = pillText,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // 3-Line Context Header
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = state.cycleTimelineHeaderText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = state.subtypeTargetHeaderText,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = state.projectedFinishHeaderText,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = pillText
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Primary Composite Row: ✦ Weekly Body Weight
            val primaryRow = state.weeklyBodyWeightRow
            val (badgeFill, badgeText) = resolveMomentumBadgeColors(primaryRow.severity, isDark)
            val primaryDesc = resolveHorizonMomentumContentDescription(primaryRow, state.weightUnit, state.calibrationDay)
            val diagnosticSubtitle = resolveCompositeDiagnosticSubtitle(primaryRow)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) { contentDescription = primaryDesc },
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = resolveWeeklyBodyWeightTitle(primaryRow, state.weightUnit),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = badgeFill
                    ) {
                        Text(
                            text = primaryRow.statusLabel,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeText,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Text(
                    text = resolveWeeklyBodyWeightVelocitySummary(primaryRow, state.weightUnit, state.calibrationDay),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val estimatedFinishText = resolveWeeklyBodyWeightEstimatedFinishText(primaryRow, state.weightUnit)
                if (estimatedFinishText != null) {
                    Text(
                        text = estimatedFinishText,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = badgeText
                    )
                }
                CorridorRangeGauge(
                    gaugePosition = primaryRow.gaugePosition,
                    statusColor = badgeText,
                    isCalibrating = state.isCalibrating,
                    subcycleType = state.subcycleType,
                    modifier = Modifier.height(8.dp)
                )
                if (diagnosticSubtitle != null) {
                    Text(
                        text = diagnosticSubtitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, fontStyle = FontStyle.Italic),
                        color = badgeText
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

            // 4 Multi-Horizon Rows (7D, 14D, 21D, 28D) with active % share; 0% rows remain visible but muted.
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.horizonRows.forEach { row ->
                    val sharePct = state.horizonWeights.sharePercentForWindow(row.windowDays)
                    val isMutedZero = sharePct == 0
                    val rowDesc = resolveHorizonMomentumContentDescription(
                        row = row,
                        weightUnit = state.weightUnit,
                        calibrationDay = state.calibrationDay,
                        weightSharePct = sharePct
                    )
                    Text(
                        text = resolveHorizonMomentumLeftLabel(
                            row = row,
                            weightUnit = state.weightUnit,
                            calibrationDay = state.calibrationDay,
                            weightSharePct = sharePct
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = rowDesc },
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = if (isMutedZero) FontWeight.Normal else FontWeight.SemiBold,
                        color = if (isMutedZero) {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }
        }
    }

    if (showSubcycleSheet) {
        SubcycleTypePickerBottomSheet(
            currentSubcycleType = state.subcycleType,
            finishDate = state.finishDate,
            previews = state.allSubcyclePreviews,
            onDismiss = { showSubcycleSheet = false },
            onApply = { selectedType ->
                showSubcycleSheet = false
                onUpdateSubcycleType(selectedType)
            }
        )
    }

    if (showWeightsSheet) {
        WeeklyBodyWeightWeightsBottomSheet(
            cycleName = state.cycleName,
            currentWeights = state.horizonWeights,
            globalDefaultWeights = globalDefaultWeights,
            isUsingCycleWeightOverride = state.isUsingCycleWeightOverride,
            previewStateForWeights = previewMomentumForWeights,
            onDismiss = { showWeightsSheet = false },
            onApplyToCycle = { overrideWeights ->
                showWeightsSheet = false
                onUpdateCycleHorizonWeights(overrideWeights)
            },
            onSetAsGlobalDefault = { newGlobalWeights ->
                showWeightsSheet = false
                onSetGlobalDefaultHorizonWeights(newGlobalWeights)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubcycleTypePickerBottomSheet(
    currentSubcycleType: WeightSubcycleType,
    finishDate: LocalDate,
    previews: List<SubcyclePreviewProjection>,
    onDismiss: () -> Unit,
    onApply: (WeightSubcycleType) -> Unit
) {
    var selectedType by rememberSaveable(currentSubcycleType) { mutableStateOf(currentSubcycleType) }
    val isDark = isAppDarkTheme()
    val finishDateStr = finishDate.formatShort()
    val isHighFontScale = LocalDensity.current.fontScale >= 1.5f

    ModalBottomSheet(
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = SELECT_SUBCYCLE_TYPE_SHEET_TITLE,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = SELECT_SUBCYCLE_TYPE_SHEET_SUBTITLE,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            WeightSubcycleType.entries.forEach { candidateType ->
                val isSelected = selectedType == candidateType
                val preview = previews.firstOrNull { it.subcycleType == candidateType }
                val (badgeFill, badgeText) = resolveSubcyclePillColors(candidateType, isDark)
                val corridorLabel = "${FatLossAnalytics.formatSignedPercentage(candidateType.minWeeklyPct)} to ${FatLossAnalytics.formatSignedPercentage(candidateType.maxWeeklyPct)}/wk"

                OutlinedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedType = candidateType },
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) badgeText else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { selectedType = candidateType }
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (isHighFontScale) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = candidateType.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = badgeFill
                                    ) {
                                        Text(
                                            text = corridorLabel,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 12.sp,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            fontWeight = FontWeight.Bold,
                                            color = badgeText,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            } else {
                                // FlowRow (not a weighted Row + ellipsis): on 360dp at 1.0x-1.3x the
                                // "Recomposition" title + pill exceed the ~234dp column, so the pill wraps
                                // beneath the full title instead of truncating it.
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = candidateType.label,
                                        modifier = Modifier.align(Alignment.CenterVertically),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Surface(
                                        modifier = Modifier.align(Alignment.CenterVertically),
                                        shape = RoundedCornerShape(999.dp),
                                        color = badgeFill
                                    ) {
                                        Text(
                                            text = corridorLabel,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 12.sp,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            fontWeight = FontWeight.Bold,
                                            color = badgeText,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                            Text(
                                text = candidateType.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (preview != null) {
                                Text(
                                    text = "Projected Finish ($finishDateStr): ${preview.projectedFinishRangeText}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = badgeText
                                )
                            } else {
                                Text(
                                    text = "Projected Finish: Log first weigh-in to calculate range",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = { onApply(selectedType) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(APPLY_SUBCYCLE_TYPE_BUTTON_LABEL, fontWeight = FontWeight.Bold)
            }
        }
    }
}

internal data class EvaluatedCycleGoalProgress(
    val baselineStartWeight: Double,
    val currentBest: Double,
    val totalSpan: Double,
    val achievedGain: Double,
    val remainingGap: Double,
    val progressFraction: Float,
    val progressPercent: Int,
    val baselineStartDate: LocalDate? = null,
    val currentBestDate: LocalDate? = null
)

internal fun evaluateCycleGoalProgress(
    goal: CycleGoal,
    currentCycle: Cycle,
    repMaxes: List<RepMax>,
    sessions: List<SessionWithBlocks>
): EvaluatedCycleGoalProgress {
    val cycleSessions = sessions.filter {
        it.session.date >= currentCycle.startDate &&
            (currentCycle.endDate == null || it.session.date <= currentCycle.endDate)
    }.sortedBy { it.session.date }

    var baselineStartDate: LocalDate? = null
    var currentBestDate: LocalDate? = null

    val (baselineStartWeight, currentBest) = when (goal.goalMetric) {
        MetricType.WEIGHT -> {
            val priorRm = repMaxes.filter {
                it.exerciseId == goal.exerciseId &&
                    it.reps == goal.targetReps &&
                    it.date <= currentCycle.startDate
            }.maxWithOrNull(compareBy<RepMax> { it.date }.thenBy { it.weight })

            val firstLoggedEntryInCycle = cycleSessions.flatMap { swb ->
                swb.blocks.filter { it.block.mainExerciseId == goal.exerciseId }.flatMap { b ->
                    b.sets.filter { !it.isWarmup && !it.isFailed && it.reps == goal.targetReps }
                        .mapNotNull { (it.weight ?: it.metricValue)?.let { v -> swb.session.date to v } }
                }
            }.firstOrNull()

            val baseline = if (goal.startWeight > 0.0) {
                goal.startWeight
            } else {
                priorRm?.weight ?: firstLoggedEntryInCycle?.second ?: 0.0
            }
            baselineStartDate = if (goal.startWeight > 0.0) {
                priorRm?.takeIf { it.weight == goal.startWeight }?.date ?: currentCycle.startDate
            } else {
                priorRm?.date ?: firstLoggedEntryInCycle?.first ?: currentCycle.startDate
            }

            val cycleRms = repMaxes.filter {
                it.exerciseId == goal.exerciseId &&
                    it.reps == goal.targetReps &&
                    it.date >= currentCycle.startDate &&
                    (currentCycle.endDate == null || it.date <= currentCycle.endDate)
            }
            val bestRm = cycleRms.maxWithOrNull(compareBy<RepMax> { it.weight }.thenBy { it.date })
            val bestBlockEntry = cycleSessions.flatMap { swb ->
                swb.blocks.filter { it.block.mainExerciseId == goal.exerciseId }.flatMap { b ->
                    b.sets.filter { !it.isWarmup && !it.isFailed && it.reps == goal.targetReps }
                        .mapNotNull { (it.weight ?: it.metricValue)?.let { v -> swb.session.date to v } }
                }
            }.maxWithOrNull(compareBy<Pair<LocalDate, Double>> { it.second }.thenBy { it.first })

            val loggedRmBest = bestRm?.weight
            val blockWorkingBest = bestBlockEntry?.second
            val best = maxOf(baseline, loggedRmBest ?: 0.0, blockWorkingBest ?: 0.0)
            currentBestDate = when {
                best <= 0.0 -> null
                best <= baseline && (loggedRmBest ?: 0.0) < baseline && (blockWorkingBest ?: 0.0) < baseline ->
                    baselineStartDate
                (loggedRmBest ?: 0.0) >= (blockWorkingBest ?: 0.0) && bestRm != null && bestRm.weight >= baseline ->
                    bestRm.date
                bestBlockEntry != null && bestBlockEntry.second >= baseline ->
                    bestBlockEntry.first
                else -> baselineStartDate
            }
            baseline to best
        }
        else -> {
            val priorSets = sessions.filter { it.session.date <= currentCycle.startDate }
                .flatMap { swb ->
                    swb.blocks.filter { it.block.mainExerciseId == goal.exerciseId }
                        .flatMap { b -> b.sets.filter { !it.isWarmup && !it.isFailed } }
                }
            val priorBest = CycleGoal.extractBestWorkingSetMetricValue(priorSets, goal.goalMetric)

            val cycleWorkingSets = cycleSessions.flatMap { swb ->
                swb.blocks.filter { it.block.mainExerciseId == goal.exerciseId }
                    .flatMap { b -> b.sets.filter { !it.isWarmup && !it.isFailed } }
            }
            val firstInCycle = cycleWorkingSets.firstOrNull()?.let {
                CycleGoal.extractBestWorkingSetMetricValue(listOf(it), goal.goalMetric)
            }
            val baseline = if (goal.startWeight > 0.0) {
                goal.startWeight
            } else {
                priorBest ?: firstInCycle ?: 0.0
            }
            val inCycleBest = CycleGoal.extractBestWorkingSetMetricValue(cycleWorkingSets, goal.goalMetric)
            val best = maxOf(baseline, inCycleBest ?: 0.0)
            baseline to best
        }
    }

    val totalSpan = (goal.targetWeight - baselineStartWeight).coerceAtLeast(0.1)
    val achievedGain = (currentBest - baselineStartWeight).coerceAtLeast(0.0)
    val remainingGap = (goal.targetWeight - currentBest).coerceAtLeast(0.0)
    val progressFraction = (achievedGain / totalSpan).coerceIn(0.0, 1.0).toFloat()
    val progressPercent = (progressFraction * 100).toInt()

    return EvaluatedCycleGoalProgress(
        baselineStartWeight = baselineStartWeight,
        currentBest = currentBest,
        totalSpan = totalSpan,
        achievedGain = achievedGain,
        remainingGap = remainingGap,
        progressFraction = progressFraction,
        progressPercent = progressPercent,
        baselineStartDate = baselineStartDate,
        currentBestDate = currentBestDate
    )
}

@Composable
private fun CycleGoalsProgress(
    cycles: List<Cycle>,
    currentCycle: Cycle?,
    cycleGoals: List<CycleGoal>,
    exercises: List<Exercise>,
    sessions: List<SessionWithBlocks>,
    repMaxes: List<RepMax>,
    weightEntries: List<WeightEntry> = emptyList(),
    weightUnit: String = "kg",
    defaultHorizonWeights: WeeklyBodyWeightWeights = WeeklyBodyWeightWeights.DEFAULT,
    onSelectCycle: (Cycle) -> Unit,
    onLogWeight: () -> Unit = {},
    onUpdateSubcycleType: (Cycle, WeightSubcycleType) -> Unit = { _, _ -> },
    onUpdateCycleHorizonWeights: (Cycle, WeeklyBodyWeightWeights?) -> Unit = { _, _ -> },
    onSetGlobalDefaultHorizonWeights: (Cycle, WeeklyBodyWeightWeights) -> Unit = { _, _ -> }
) {
    Dropdown(
        label = "Training cycle",
        options = cycles,
        selected = currentCycle,
        labelOf = { if (it.isActive) "${it.name} (Active)" else it.name },
        onSelect = onSelectCycle
    )

    if (currentCycle == null) return

    // Universal cycle support: WeightProgressionCard renders for both Strength & Fat Loss cycles
    run {
        WeightProgressionCard(
            cycle = currentCycle,
            weightEntries = weightEntries,
            weightUnit = weightUnit,
            onLogWeight = onLogWeight,
            onUpdateSubcycleType = { onUpdateSubcycleType(currentCycle, it) },
            defaultHorizonWeights = defaultHorizonWeights,
            onUpdateCycleHorizonWeights = { onUpdateCycleHorizonWeights(currentCycle, it) },
            onSetGlobalDefaultHorizonWeights = { onSetGlobalDefaultHorizonWeights(currentCycle, it) }
        )
    }

    val goals = remember(cycleGoals, currentCycle.id) {
        cycleGoals.filter { it.cycleId == currentCycle.id }
    }
    val activeWeightIndex = remember(weightEntries) {
        RelativeStrengthAnalytics.buildActiveWeightIndex(weightEntries)
    }
    val goalTargetBw = remember(currentCycle, activeWeightIndex) {
        RelativeStrengthAnalytics.resolveCycleGoalTargetBodyWeight(currentCycle, activeWeightIndex)
    }
    val fontScale = LocalConfiguration.current.fontScale

    if (goals.isEmpty()) {
        SectionCard(title = "Cycle Goals Target Tracking") {
            EmptyState("No basic movement goals defined for ${currentCycle.name} yet.\nAdd goals in the Cycles tab to track progress against your targets.")
        }
        return
    }

    SectionCard(title = "Cycle Goals Target Tracking (${currentCycle.name})") {
        val startDate = currentCycle.startDate
        val endDate = currentCycle.endDate
        val today = LocalDate.now()

        val weeksTotal = if (endDate != null) ChronoUnit.WEEKS.between(startDate, endDate).coerceAtLeast(1) else 8L
        val weeksElapsed = ChronoUnit.WEEKS.between(startDate, today).coerceIn(0L, weeksTotal)
        val weeksRemaining = (weeksTotal - weeksElapsed).coerceAtLeast(0L)

        Text(
            "Cycle timeframe: ${startDate.formatShort()} → ${endDate?.formatShort() ?: "open"} (${weeksRemaining} weeks remaining)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        goals.forEach { goal ->
            val exercise = exercises.firstOrNull { it.id == goal.exerciseId }
            val exName = exercise?.name ?: "Basic Movement"
            val unit = if (goal.goalMetric == MetricType.WEIGHT) (exercise?.unit ?: "kg") else goal.unitLabel
            val eval = evaluateCycleGoalProgress(goal, currentCycle, repMaxes, sessions)
            val baselineStartWeight = eval.baselineStartWeight
            val currentBest = eval.currentBest
            val remainingGap = eval.remainingGap
            val progressFraction = eval.progressFraction
            val progressPercent = eval.progressPercent

            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            goal.formatProgressHeader(exName),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Box(
                            modifier = Modifier
                                .background(
                                    if (progressPercent >= 100) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                                    RoundedCornerShape(4.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                if (progressPercent >= 100) "Goal Reached! 🎉" else "$progressPercent% Reached",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (progressPercent >= 100) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }

                    // Progress bar
                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )

                    // Target line stats
                    val isWeightGoal = goal.goalMetric == MetricType.WEIGHT &&
                        RelativeStrengthAnalytics.isWeightedUnit(unit)
                    if (isWeightGoal) {
                        val startBw = eval.baselineStartDate?.let {
                            RelativeStrengthAnalytics.resolveBodyWeightForDate(it, activeWeightIndex)
                        } ?: ResolvedBodyWeight(BodyWeightMatchKind.UNAVAILABLE, null, null, null)
                        val bestBw = eval.currentBestDate?.let {
                            RelativeStrengthAnalytics.resolveBodyWeightForDate(it, activeWeightIndex)
                        } ?: ResolvedBodyWeight(BodyWeightMatchKind.UNAVAILABLE, null, null, null)
                        val startPct = if (baselineStartWeight > 0.0) {
                            RelativeStrengthAnalytics.calculatePercentBw(baselineStartWeight, unit, startBw)
                        } else null
                        val bestPct = if (currentBest > 0.0) {
                            RelativeStrengthAnalytics.calculatePercentBw(currentBest, unit, bestBw)
                        } else null
                        val goalPct = RelativeStrengthAnalytics.calculatePercentBw(goal.targetWeight, unit, goalTargetBw)

                        val startPctText = RelativeStrengthAnalytics.formatPercentBw(startPct, startBw.isEstimated)
                        val bestPctText = RelativeStrengthAnalytics.formatPercentBw(bestPct, bestBw.isEstimated)
                        val goalPctText = RelativeStrengthAnalytics.formatPercentBw(goalPct, goalTargetBw.isEstimated)

                        if (fontScale >= 1.3f) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics(mergeDescendants = true) {},
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (baselineStartWeight > 0.0) {
                                        "Start: ${baselineStartWeight.trimmed()} $unit ($startPctText)"
                                    } else {
                                        "Start: --"
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
                                )
                                Text(
                                    text = if (currentBest > 0.0) {
                                        "Current Best: ${currentBest.trimmed()} $unit ($bestPctText)"
                                    } else {
                                        "Current Best: --"
                                    },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Goal: ${goal.targetWeight.trimmed()} $unit ($goalPctText)",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics(mergeDescendants = true) {},
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (baselineStartWeight > 0.0) {
                                            "Start: ${baselineStartWeight.trimmed()} $unit"
                                        } else {
                                            "Start: --"
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
                                    )
                                    if (baselineStartWeight > 0.0) {
                                        Text(
                                            text = startPctText,
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.semantics {
                                                contentDescription = RelativeStrengthAnalytics.formatTalkBackPercentBw(startPct, startBw)
                                            }
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "Best: ${if (currentBest > 0.0) "${currentBest.trimmed()} $unit" else "--"}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (currentBest > 0.0) {
                                        Text(
                                            text = bestPctText,
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.semantics {
                                                contentDescription = RelativeStrengthAnalytics.formatTalkBackPercentBw(bestPct, bestBw)
                                            }
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Text(
                                        text = "Goal: ${goal.targetWeight.trimmed()} $unit",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = goalPctText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.semantics {
                                            contentDescription = RelativeStrengthAnalytics.formatTalkBackPercentBw(goalPct, goalTargetBw)
                                        }
                                    )
                                }
                            }
                        }
                        Text(
                            text = RelativeStrengthAnalytics.formatBodyWeightAnchor(goalTargetBw, weightUnit),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                if (baselineStartWeight > 0.0) "Start: ${baselineStartWeight.trimmed()} $unit" else "Start: --",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "Current Best: ${if (currentBest > 0.0) "${currentBest.trimmed()} $unit" else "--"}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text("Goal: ${goal.targetWeight.trimmed()} $unit", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        }
                    }

                    HorizontalDivider()

                    // Gap Analysis & Action Recommendations
                    val weeklyReqRate = if (weeksRemaining > 0 && remainingGap > 0) remainingGap / weeksRemaining else 0.0
                    val recText = when {
                        remainingGap <= 0.0 -> "Congratulations! Goal achieved in this cycle."
                        weeklyReqRate > 0.0 -> "Remaining gap: ${remainingGap.trimmed()} $unit. Target weekly progression: +${weeklyReqRate.trimmed()} $unit/week."
                        else -> "Remaining gap: ${remainingGap.trimmed()} $unit to reach goal."
                    }

                    Text(
                        recText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// --- Exercise view ------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseProgress(
    exercises: List<Exercise>,
    repMaxes: List<RepMax>,
    sessions: List<SessionWithBlocks>,
    routines: List<Routine> = emptyList(),
    weightIndex: NavigableMap<LocalDate, WeightEntry> = TreeMap(),
    weightUnit: String = "kg",
    current: Exercise?,
    onSelect: (Exercise) -> Unit,
    onLogWeight: () -> Unit = {}
) {
    Dropdown(
        label = "Exercise",
        options = exercises,
        selected = current,
        labelOf = { it.name },
        onSelect = onSelect
    )

    if (current == null) return

    val allBlocks = remember(sessions, current.id) {
        sessions.blockPerformances(current.id)
    }

    // --- Block filter (compare repeated blocks like-for-like) ------------------
    var blockFilter by remember(current.id) { mutableStateOf<String?>(null) }
    val namedBlocks = allBlocks.mapNotNull { it.block.name.ifBlank { null } }.distinct()
    val showFilter = namedBlocks.size >= 2 ||
        (namedBlocks.size == 1 && allBlocks.any { it.block.name.isBlank() })
    if (showFilter) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = blockFilter == null,
                onClick = { blockFilter = null },
                label = { Text("All complexes") }
            )
            namedBlocks.forEach { name ->
                FilterChip(
                    selected = blockFilter == name,
                    onClick = { blockFilter = if (blockFilter == name) null else name },
                    label = { Text(name) }
                )
            }
        }
    }
    val blocks =
        if (blockFilter == null) allBlocks
        else allBlocks.filter { it.block.name == blockFilter }
    val days = blocks.byDay()

    KpiRows(blocks, days, current.unit, weightIndex = weightIndex, weightUnit = weightUnit)
    EvolutionCards(
        days = days,
        unit = current.unit,
        blocks = blocks,
        weightIndex = weightIndex,
        onLogWeight = onLogWeight
    )

    // --- Rep-max progression ----------------------------------------------------
    if (current.tracksRepMax) {
        val rmSeries = repMaxes.filter { it.exerciseId == current.id }
        val repOptions = rmSeries.map { it.reps }.distinct().sorted()
        val isWeightedExercise = RelativeStrengthAnalytics.isWeightedUnit(current.unit)
        if (repOptions.isNotEmpty()) {
            var selectedReps by remember(current.id) { mutableStateOf<Int?>(null) }
            val reps = selectedReps ?: if (repOptions.contains(1)) 1 else repOptions.first()
            var rmChartMode by rememberSaveable(current.id) { mutableStateOf(ChartMetricMode.WEIGHT) }
            val sortedRms = remember(rmSeries, reps) {
                rmSeries.filter { it.reps == reps }.sortedBy { it.date }
            }

            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChartHeaderWithSwitcher(
                        title = "Rep-max progression",
                        unit = current.unit,
                        isWeighted = isWeightedExercise,
                        mode = rmChartMode,
                        onSelectMode = { rmChartMode = it }
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repOptions.forEach { r ->
                            FilterChip(
                                selected = r == reps,
                                onClick = { selectedReps = r },
                                label = { Text("${r}RM") }
                            )
                        }
                    }
                    if (isWeightedExercise && rmChartMode == ChartMetricMode.PERCENT_BW) {
                        val rmWithBw = remember(sortedRms, weightIndex, current.unit) {
                            sortedRms.map { rm ->
                                val bw = RelativeStrengthAnalytics.resolveBodyWeightForDate(rm.date, weightIndex)
                                val pct = RelativeStrengthAnalytics.calculatePercentBw(rm.weight, current.unit, bw)
                                Triple(rm, bw, pct)
                            }
                        }
                        val validCount = rmWithBw.count { it.third != null }
                        val hasEstimated = rmWithBw.any { it.third != null && it.second.isEstimated }
                        if (validCount == 0) {
                            PercentBwChartEmptyState(
                                totalCount = sortedRms.size,
                                onLogWeight = onLogWeight
                            )
                        } else {
                            LineChart(
                                points = rmWithBw.map { (rm, _, pct) ->
                                    ChartPoint(rm.date.formatShort(), pct?.toFloat())
                                },
                                valueSuffix = "%"
                            )
                            Text(
                                text = buildCoverageCaption(validCount, sortedRms.size, hasEstimated),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val series = sortedRms.map { ChartPoint(it.date.formatShort(), it.weight.toFloat()) }
                        LineChart(points = series)
                    }
                }
            }

            SectionCard(title = "Personal records") {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text("RM", Modifier.weight(0.55f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        if (isWeightedExercise) "Weight / % BW" else "Weight",
                        Modifier.weight(1.05f),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("Source & Date", Modifier.weight(1.6f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
                }
                HorizontalDivider()
                val bestByReps = rmSeries.groupBy { it.reps }
                    .mapValues { (_, list) -> list.maxBy { it.weight } }
                    .toSortedMap()
                bestByReps.forEach { (r, rm) ->
                    val attribution = remember(rm, sessions, routines, current.name) {
                        resolveRepMaxAttribution(rm, sessions, routines, current.name)
                    }
                    val rmBw = remember(rm.date, weightIndex, isWeightedExercise) {
                        if (isWeightedExercise) RelativeStrengthAnalytics.resolveBodyWeightForDate(rm.date, weightIndex)
                        else ResolvedBodyWeight(BodyWeightMatchKind.UNAVAILABLE, null, null, null)
                    }
                    val rmPct = remember(rm.weight, current.unit, rmBw, isWeightedExercise) {
                        if (isWeightedExercise) RelativeStrengthAnalytics.calculatePercentBw(rm.weight, current.unit, rmBw)
                        else null
                    }
                    val rmPctText = RelativeStrengthAnalytics.formatPercentBw(rmPct, rmBw.isEstimated)
                    val talkBackPct = if (isWeightedExercise) {
                        ", ${RelativeStrengthAnalytics.formatTalkBackPercentBw(rmPct, rmBw)}"
                    } else ""

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {
                                contentDescription = "${r}RM ${rm.weight.trimmed()} ${current.unit}$talkBackPct, ${attribution.formattedLabel}"
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${r}RM",
                            Modifier.weight(0.55f),
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold
                        )
                        Column(Modifier.weight(1.05f)) {
                            Text(
                                "${rm.weight.trimmed()} ${current.unit}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold
                            )
                            if (isWeightedExercise) {
                                Text(
                                    rmPctText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (rmPct != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        Text(
                            attribution.formattedLabel,
                            Modifier.weight(1.6f),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (attribution.blockTitle != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            textAlign = TextAlign.End,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    BlockHistoryCard(
        blocks = blocks,
        unit = current.unit,
        selectionKey = "exercise-${current.id}",
        emptyMessage = "No sessions logged for this exercise yet.",
        repMaxes = repMaxes,
        exercises = exercises,
        weightIndex = weightIndex,
        weightUnit = weightUnit
    )
}

// --- Daily Routine view ---------------------------------------------------------

@Composable
private fun DailyRoutineProgressSection(
    dailyRoutines: List<DailyRoutine>,
    currentRoutine: DailyRoutine?,
    sessions: List<SessionWithBlocks>,
    repMaxes: List<RepMax>,
    exercises: List<Exercise>,
    weightEntries: List<WeightEntry> = emptyList(),
    weightIndex: NavigableMap<LocalDate, WeightEntry> = TreeMap(),
    weightUnit: String,
    onSelectRoutine: (DailyRoutine) -> Unit,
    onNavigateToRoutinesLibrary: (() -> Unit)?,
    onLogWeight: () -> Unit = {}
) {
    if (dailyRoutines.isEmpty()) {
        SectionCard(title = "Daily Routines Progress") {
            Text(
                text = "Daily Routines combine saved Complexes and standalone Exercises into complete workouts. Create one in Library → Routines to track every movement and complex together here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (onNavigateToRoutinesLibrary != null) {
                Button(
                    onClick = onNavigateToRoutinesLibrary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Go to Routines Library", fontWeight = FontWeight.SemiBold)
                }
            }
        }
        return
    }

    Dropdown(
        label = "Daily Routine",
        options = dailyRoutines,
        selected = currentRoutine,
        labelOf = { it.title },
        onSelect = onSelectRoutine
    )

    if (currentRoutine == null) return

    val constituents = remember(currentRoutine, sessions, repMaxes, exercises, weightUnit, weightEntries) {
        DailyRoutineCodec.computeDailyRoutineProgress(
            routine = currentRoutine,
            sessions = sessions,
            repMaxes = repMaxes,
            exercises = exercises,
            weightUnit = weightUnit,
            weightEntries = weightEntries
        )
    }

    var selectedItemKey by remember(currentRoutine.id) { mutableStateOf<String?>(null) }
    val selectedItem = constituents.firstOrNull { it.key == selectedItemKey }

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        item {
            FilterChip(
                selected = selectedItem == null,
                onClick = { selectedItemKey = null },
                label = { Text("All Items (${constituents.size})", maxLines = 1, softWrap = false) }
            )
        }
        items(constituents, key = { it.key }) { item ->
            val prefix = if (item.itemType == DailyRoutineItemType.BLOCK) "COMPLEX: " else "EX: "
            FilterChip(
                selected = selectedItem?.key == item.key,
                onClick = { selectedItemKey = item.key },
                label = { Text("$prefix${item.title}", maxLines = 1, softWrap = false) }
            )
        }
    }

    if (selectedItem == null) {
        if (constituents.isEmpty()) {
            EmptyState("This Daily Routine has no active items yet. Edit it in Library → Routines.")
        } else {
            constituents.forEach { item ->
                DailyRoutineConstituentOverviewCard(
                    item = item,
                    onClick = { selectedItemKey = item.key }
                )
            }
        }
    } else {
        DailyRoutineConstituentDrillDown(
            item = selectedItem,
            routineTitle = currentRoutine.title,
            weightUnit = weightUnit,
            weightIndex = weightIndex,
            repMaxes = repMaxes,
            exercises = exercises,
            onBackToOverview = { selectedItemKey = null },
            onLogWeight = onLogWeight
        )
    }
}

@Composable
private fun ConstituentTypeBadge(itemType: DailyRoutineItemType) {
    val isBlock = itemType == DailyRoutineItemType.BLOCK
    val bg = if (isBlock) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val fg = if (isBlock) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = if (isBlock) "COMPLEX" else "EXERCISE",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DailyRoutineConstituentOverviewCard(
    item: ConstituentProgressSummary,
    onClick: () -> Unit
) {
    val trendLabel = when (item.trendDirection) {
        ConstituentTrendDirection.UP ->
            item.topDelta?.let { "↗ +${it.trimmed()} ${item.unit}" } ?: "↗ Up"
        ConstituentTrendDirection.FLAT ->
            "→ 0 ${item.unit}"
        ConstituentTrendDirection.DOWN ->
            item.topDelta?.let { "↘ ${it.trimmed()} ${item.unit}" } ?: "↘ Down"
        ConstituentTrendDirection.NONE ->
            if (item.lastTop != null) "1 session" else "No logs yet"
    }
    val trendBg = when (item.trendDirection) {
        ConstituentTrendDirection.UP -> MaterialTheme.colorScheme.tertiaryContainer
        ConstituentTrendDirection.DOWN -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val trendFg = when (item.trendDirection) {
        ConstituentTrendDirection.UP -> MaterialTheme.colorScheme.onTertiaryContainer
        ConstituentTrendDirection.DOWN -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    ElevatedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ConstituentTypeBadge(item.itemType)
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    color = trendBg,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = trendLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = trendFg,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (item.alternativeSummaries.isNotEmpty()) {
                val altCount = item.alternativeSummaries.size
                val loggedAltCount = item.alternativeSummaries.count { it.dayPerformances.isNotEmpty() }
                val altBadgeText = buildString {
                    append("+$altCount ${if (altCount == 1) "alt" else "alts"}")
                    if (loggedAltCount > 0) append(" · $loggedAltCount logged")
                }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = altBadgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            if (item.subtitle.isNotBlank()) {
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val fontScale = LocalConfiguration.current.fontScale
            val allTimeRawText = "All-Time Top: ${item.allTimeTop?.let { "${it.trimmed()} ${item.unit}" } ?: "—"}"
            val lastTopRawText = if (item.lastTop != null && item.lastTopDateFormatted != null) {
                "Last: ${item.lastTop.trimmed()} ${item.unit} (${item.lastTopDateFormatted})"
            } else {
                "Last: —"
            }

            if (item.isWeightedMetric && item.allTimeTop != null) {
                val allTimePctText = RelativeStrengthAnalytics.formatPercentBw(
                    item.allTimeTopPercentBw,
                    item.allTimeTopPercentBwEstimated
                )
                val lastPctText = if (item.lastTop != null) {
                    RelativeStrengthAnalytics.formatPercentBw(
                        item.lastTopPercentBw,
                        item.lastTopPercentBwEstimated
                    )
                } else {
                    null
                }
                val peak = item.peakTopPercentBw
                val showPeak = peak != null && (
                    item.allTimeTopPercentBw == null ||
                        peak.percentBw > item.allTimeTopPercentBw
                    )

                if (fontScale >= 1.3f) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "$allTimeRawText · $allTimePctText",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = if (lastPctText != null) "$lastTopRawText · $lastPctText" else lastTopRawText,
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = allTimeRawText,
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = allTimePctText,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = if (item.allTimeTopPercentBw != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = lastTopRawText,
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End
                            )
                            if (lastPctText != null) {
                                val deltaSuffix = item.topPercentBwDelta?.takeIf { it != 0.0 }?.let { d ->
                                    val arrow = if (d > 0.0) "▲ " else "▼ "
                                    " · $arrow${RelativeStrengthAnalytics.formatSignedDeltaPercentBw(d)}"
                                }.orEmpty()
                                Text(
                                    text = "$lastPctText$deltaSuffix",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (item.lastTopPercentBw != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                if (showPeak) {
                    Text(
                        text = "Peak % BW: ${RelativeStrengthAnalytics.formatPercentBw(peak.percentBw, peak.resolvedBodyWeight.isEstimated)} (${peak.rawWeight.trimmed()} ${item.unit} · ${peak.date.formatShort()})",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = allTimeRawText,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = lastTopRawText,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (item.lastSetsSummary.isNotBlank()) {
                Text(
                    text = "Last Sets: ${item.lastSetsSummary}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (item.bestPrBadges.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "All-time PRs (across all workouts)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        item.bestPrBadges.forEach { badge ->
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = "View Chart ▸",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

internal fun complexExerciseFilterKey(ex: AvailableBlockExercise): String =
    if (ex.id > 0L) "id:${ex.id}" else "name:${ex.name.trim().lowercase()}"

internal fun performanceMatchesComplexExercise(
    bp: BlockPerformance,
    ex: AvailableBlockExercise
): Boolean {
    if (ex.id > 0L && bp.block.mainExerciseId == ex.id) return true
    val csvIds = RoutineTargetCodec.parseExerciseIdsPreservingOrder(bp.block.exerciseIdsCsv)
    if (ex.id > 0L && bp.block.mainExerciseId == null && csvIds.singleOrNull() == ex.id) return true
    return bp.block.name.trim().equals(ex.name.trim(), ignoreCase = true)
}

internal fun filterComplexDrillDownPerformances(
    item: ConstituentProgressSummary,
    selectedExercise: AvailableBlockExercise?,
    exercisesById: Map<Long, Exercise>,
    weightUnit: String
): Pair<List<BlockPerformance>, String> {
    val fallbackUnit = weightUnit.ifBlank { "kg" }
    if (selectedExercise == null) {
        return item.performances to item.unit.ifBlank { fallbackUnit }
    }
    val filtered = item.performances.filter { performanceMatchesComplexExercise(it, selectedExercise) }
    val exObj = selectedExercise.id.takeIf { it > 0L }?.let { exercisesById[it] }
        ?: exercisesById.values.firstOrNull {
            it.name.trim().equals(selectedExercise.name.trim(), ignoreCase = true)
        }
    val resolvedUnit = DailyRoutineCodec.resolveProgressDisplayUnit(
        performances = filtered,
        fallbackMetric = null,
        fallbackExercise = exObj,
        exercisesById = exercisesById,
        weightUnit = fallbackUnit
    )
    return filtered to resolvedUnit
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DailyRoutineConstituentDrillDown(
    item: ConstituentProgressSummary,
    routineTitle: String,
    weightUnit: String,
    weightIndex: NavigableMap<LocalDate, WeightEntry> = TreeMap(),
    repMaxes: List<RepMax>,
    exercises: List<Exercise>,
    onBackToOverview: () -> Unit,
    onLogWeight: () -> Unit = {}
) {
    var selectedOptionKey by remember(item.key) { mutableStateOf<String?>(null) }
    val activeSummary = selectedOptionKey?.let { key ->
        item.alternativeSummaries.firstOrNull { it.key == key }
    } ?: item

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = false,
            onClick = onBackToOverview,
            label = { Text("⬅ All Items", maxLines = 1, softWrap = false) }
        )
        ConstituentTypeBadge(activeSummary.itemType)
        Text(
            text = activeSummary.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }

    if (activeSummary.subtitle.isNotBlank()) {
        Text(
            text = activeSummary.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (item.alternativeSummaries.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Routine slot options (isolated per movement):",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    FilterChip(
                        selected = selectedOptionKey == null,
                        onClick = { selectedOptionKey = null },
                        modifier = Modifier.heightIn(min = 48.dp),
                        label = {
                            Text(
                                "Primary: ${item.title} (${item.dayPerformances.size})",
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }
                items(item.alternativeSummaries, key = { it.key }) { altSummary ->
                    FilterChip(
                        selected = selectedOptionKey == altSummary.key,
                        onClick = {
                            selectedOptionKey = if (selectedOptionKey == altSummary.key) null else altSummary.key
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        label = {
                            Text(
                                "Alt: ${altSummary.title} (${altSummary.dayPerformances.size})",
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }
            }
        }
    }

    val exercisesById = remember(exercises) { exercises.associateBy { it.id } }
    var selectedExerciseKey by remember(activeSummary.key) { mutableStateOf<String?>(null) }
    val selectedExercise = if (activeSummary.itemType == DailyRoutineItemType.BLOCK) {
        activeSummary.blockExercises.firstOrNull { complexExerciseFilterKey(it) == selectedExerciseKey }
    } else {
        null
    }

    if (activeSummary.itemType == DailyRoutineItemType.BLOCK && activeSummary.blockExercises.size >= 2) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Filter by exercise (within $routineTitle):",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    FilterChip(
                        selected = selectedExercise == null,
                        onClick = { selectedExerciseKey = null },
                        modifier = Modifier.heightIn(min = 48.dp),
                        label = { Text("All exercises", maxLines = 1, softWrap = false) }
                    )
                }
                items(activeSummary.blockExercises, key = { complexExerciseFilterKey(it) }) { ex ->
                    val exKey = complexExerciseFilterKey(ex)
                    val sessionCount = activeSummary.performances
                        .filter { performanceMatchesComplexExercise(it, ex) }
                        .map { it.sessionId }
                        .distinct()
                        .size
                    FilterChip(
                        selected = selectedExerciseKey == exKey,
                        onClick = {
                            selectedExerciseKey = if (selectedExerciseKey == exKey) null else exKey
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        label = {
                            Text(
                                "${ex.name} ($sessionCount)",
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }
            }
        }
    }

    val (activePerformances, activeUnit) = remember(activeSummary, selectedExercise, exercisesById, weightUnit) {
        filterComplexDrillDownPerformances(
            item = activeSummary,
            selectedExercise = selectedExercise,
            exercisesById = exercisesById,
            weightUnit = weightUnit
        )
    }
    val activeDays = remember(activePerformances, activeSummary.dayPerformances, selectedExercise) {
        if (selectedExercise == null) activeSummary.dayPerformances else activePerformances.byDay()
    }
    val activeTitlePrefix = selectedExercise?.name ?: activeSummary.title

    if (activeDays.isNotEmpty()) {
        KpiRows(
            blocks = activePerformances,
            days = activeDays,
            unit = activeUnit,
            weightIndex = weightIndex,
            weightUnit = weightUnit
        )
        EvolutionCards(
            days = activeDays,
            unit = activeUnit,
            titlePrefix = activeTitlePrefix,
            blocks = activePerformances,
            weightIndex = weightIndex,
            onLogWeight = onLogWeight
        )
    }

    if (activeSummary.bestPrBadges.isNotEmpty()) {
        SectionCard(title = "All-time PRs") {
            Text(
                text = "Across all workouts",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                activeSummary.bestPrBadges.forEach { badge ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }

    BlockHistoryCard(
        blocks = activePerformances,
        unit = activeUnit,
        selectionKey = "daily-routine-${activeSummary.key}-${selectedExerciseKey ?: "all"}",
        emptyMessage = "No sessions logged for ${selectedExercise?.name ?: activeSummary.title} in $routineTitle yet.",
        repMaxes = repMaxes,
        exercises = exercises,
        weightIndex = weightIndex,
        weightUnit = weightUnit
    )
}

// --- Routine view ---------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutineProgress(
    routines: List<Routine>,
    routinesWithBlocks: List<RoutineWithBlocks>,
    exercises: List<Exercise>,
    sessions: List<SessionWithBlocks>,
    repMaxes: List<RepMax> = emptyList(),
    weightIndex: NavigableMap<LocalDate, WeightEntry> = TreeMap(),
    weightUnit: String = "kg",
    current: Routine?,
    onSelect: (Routine) -> Unit,
    onLogWeight: () -> Unit = {}
) {
    Dropdown(
        label = "Complex",
        options = routines,
        selected = current,
        labelOf = { it.name },
        onSelect = onSelect
    )

    if (current == null) return

    val exercisesById = remember(exercises) { exercises.associateBy { it.id } }
    val target = exercises.firstOrNull { it.id == current.mainExerciseId }
    val allRoutineBlocks = remember(sessions, current.id) {
        sessions.routineBlockPerformances(current.id, current)
    }

    val currentRwb = routinesWithBlocks.firstOrNull { it.routine.id == current.id }
    val availableBlock = remember(currentRwb, exercises) {
        currentRwb?.let { AvailableBlockCodec.fromRoutineWithBlocks(it, exercises) }
    }
    if (availableBlock != null) {
        if (availableBlock.instructions.isNotBlank()) {
            Text(
                text = availableBlock.instructions,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (availableBlock.exercises.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                availableBlock.exercises.forEach { ex ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = ex.name,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    } else {
        val meta = listOfNotNull(
            target?.let { "Improves: ${it.name}" },
            current.defaultFormat.takeIf { it != AVAILABLE_BLOCK_FORMAT && it.isNotBlank() }
        ).joinToString(" · ")
        if (meta.isNotBlank()) {
            Text(
                meta,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    val definedBlocks = currentRwb?.blocks?.sortedBy { it.position } ?: emptyList()

    fun matchesRoutineBlock(pb: BlockPerformance, rBlk: RoutineBlock, totalDefined: Int): Boolean {
        val rBlkExIds = RoutineTargetCodec.parseExerciseIdsPreservingOrder(rBlk.exerciseIdsCsv)
        if (pb.block.mainExerciseId != null && pb.block.mainExerciseId > 0L && rBlkExIds.isNotEmpty()) {
            return pb.block.mainExerciseId in rBlkExIds
        }
        val bName = rBlk.name.ifBlank { rBlk.kind.label }
        val pbName = pb.block.name.ifBlank { pb.block.kind.label }
        val isSupersetKindMatch = pb.block.kind == BlockKind.SUPERSET && rBlk.kind == BlockKind.SUPERSET
        return pbName.equals(bName, ignoreCase = true) ||
            (rBlk.name.isNotBlank() && pb.block.name.equals(rBlk.name, ignoreCase = true)) ||
            (rBlk.targetRepsScheme.isNotBlank() && pb.block.scheme.equals(rBlk.targetRepsScheme, ignoreCase = true)) ||
            (isSupersetKindMatch && (pb.block.name.isBlank() || rBlk.name.isBlank())) ||
            (pb.block.kind == rBlk.kind && totalDefined == 1)
    }

    // --- Block Filter Chips ---------------------------------------------------
    var selectedBlockFilter by remember(current.id) { mutableStateOf<String?>(null) }

    if (definedBlocks.isNotEmpty()) {
        Text(
            "Filter by exercise:",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = selectedBlockFilter == null,
                onClick = { selectedBlockFilter = null },
                modifier = Modifier.heightIn(min = 48.dp),
                label = { Text("All exercises") }
            )
            definedBlocks.forEach { rBlk ->
                val bName = rBlk.name.ifBlank { rBlk.kind.label }
                val matchCount = allRoutineBlocks.count { matchesRoutineBlock(it, rBlk, definedBlocks.size) }
                FilterChip(
                    selected = selectedBlockFilter == bName,
                    onClick = { selectedBlockFilter = if (selectedBlockFilter == bName) null else bName },
                    modifier = Modifier.heightIn(min = 48.dp),
                    label = { Text("$bName ($matchCount done)") }
                )
            }
        }
    }

    val targetRBlk = if (selectedBlockFilter != null) {
        definedBlocks.firstOrNull { (it.name.ifBlank { it.kind.label }) == selectedBlockFilter }
    } else null

    val activeBlocks = if (selectedBlockFilter == null) {
        allRoutineBlocks
    } else if (targetRBlk != null) {
        allRoutineBlocks.filter { pb -> matchesRoutineBlock(pb, targetRBlk, definedBlocks.size) }
    } else {
        allRoutineBlocks.filter { pb ->
            val pbName = pb.block.name.ifBlank { pb.block.kind.label }
            pbName.equals(selectedBlockFilter, ignoreCase = true)
        }
    }

    val days = activeBlocks.byDay()
    val selectedExercise = targetRBlk?.let { rb ->
        val exId = RoutineTargetCodec.parseExerciseIdsPreservingOrder(rb.exerciseIdsCsv).firstOrNull()
        exId?.let { exercisesById[it] } ?: exercises.firstOrNull { it.name.equals(rb.name, ignoreCase = true) }
    } ?: target
    val unit = DailyRoutineCodec.resolveProgressDisplayUnit(
        performances = activeBlocks,
        fallbackMetric = null,
        fallbackExercise = selectedExercise,
        exercisesById = exercisesById,
        weightUnit = weightUnit.ifBlank { "kg" }
    )

    KpiRows(
        blocks = activeBlocks,
        days = days,
        unit = unit,
        weightIndex = weightIndex,
        weightUnit = weightUnit
    )
    EvolutionCards(
        days = days,
        unit = unit,
        titlePrefix = selectedBlockFilter ?: current.name,
        blocks = activeBlocks,
        weightIndex = weightIndex,
        onLogWeight = onLogWeight
    )

    // --- Per-Exercise Complex Breakdown Card ------------------------------------
    if (definedBlocks.isNotEmpty()) {
        SectionCard(title = "Per-exercise breakdown") {
            val totalRoutineSessions = allRoutineBlocks.map { it.sessionId }.distinct().size
            if (totalRoutineSessions > 0) {
                Text(
                    "Breakdown of exercises in this complex across $totalRoutineSessions sessions:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            definedBlocks.forEach { rBlk ->
                val bName = rBlk.name.ifBlank { rBlk.kind.label }
                val blockPerfList = allRoutineBlocks.filter { matchesRoutineBlock(it, rBlk, definedBlocks.size) }
                val performedTimes = blockPerfList.map { it.sessionId }.distinct().size
                val skippedTimes = (totalRoutineSessions - performedTimes).coerceAtLeast(0)
                val rowExercise = RoutineTargetCodec.parseExerciseIdsPreservingOrder(rBlk.exerciseIdsCsv)
                    .firstOrNull()?.let { exercisesById[it] }
                    ?: exercises.firstOrNull { it.name.equals(bName, ignoreCase = true) }
                    ?: target
                val rowUnit = DailyRoutineCodec.resolveProgressDisplayUnit(
                    performances = blockPerfList,
                    fallbackMetric = null,
                    fallbackExercise = rowExercise,
                    exercisesById = exercisesById,
                    weightUnit = weightUnit.ifBlank { "kg" }
                )

                val bestTop = blockPerfList.mapNotNull { it.top }.maxOrNull()
                val avgTop = blockPerfList.mapNotNull { it.average }.takeIf { it.isNotEmpty() }?.average()
                val totalVol = blockPerfList.mapNotNull { it.volume }.takeIf { it.isNotEmpty() }?.sum()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = bName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val badgeText = when {
                            totalRoutineSessions == 0 -> "Not logged yet"
                            skippedTimes > 0 -> "$performedTimes/$totalRoutineSessions done · $skippedTimes skipped"
                            else -> "$performedTimes/$totalRoutineSessions done"
                        }
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (performedTimes > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }

                    if (performedTimes > 0) {
                        val statParts = listOfNotNull(
                            bestTop?.let { "Best Top: ${it.trimmed()} $rowUnit" },
                            avgTop?.let { "Avg: ${it.trimmed()} $rowUnit" },
                            totalVol?.let { "Vol: ${it.trimmed()} ${weightUnit.ifBlank { "kg" }}" }
                        ).joinToString("  ·  ")
                        Text(
                            text = statParts.ifBlank { "Executed with recorded reps" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "Skipped or omitted in complex sessions",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }

    BlockHistoryCard(
        blocks = activeBlocks,
        unit = unit,
        selectionKey = "routine-${current.id}-${selectedBlockFilter ?: "all"}",
        emptyMessage = "No logged sessions match this complex yet.",
        repMaxes = repMaxes,
        exercises = exercises,
        weightIndex = weightIndex,
        weightUnit = weightUnit
    )
}

// --- Shared sections ------------------------------------------------------------

private enum class ChartMetricMode { WEIGHT, PERCENT_BW }

private fun buildCoverageCaption(
    validCount: Int,
    totalCount: Int,
    hasEstimated: Boolean,
    suffix: String = ""
): String {
    val base = "$validCount of $totalCount sessions with BW$suffix"
    return if (hasEstimated) "$base · ~ = 7-day prior BW" else base
}

@Composable
private fun ChartHeaderWithSwitcher(
    title: String,
    unit: String,
    isWeighted: Boolean,
    mode: ChartMetricMode,
    onSelectMode: (ChartMetricMode) -> Unit
) {
    if (!isWeighted) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        return
    }
    val fontScale = LocalConfiguration.current.fontScale
    if (fontScale >= 1.3f) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            ChartMetricSwitcher(unit = unit, mode = mode, onSelectMode = onSelectMode)
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )
            ChartMetricSwitcher(unit = unit, mode = mode, onSelectMode = onSelectMode)
        }
    }
}

@Composable
private fun ChartMetricSwitcher(
    unit: String,
    mode: ChartMetricMode,
    onSelectMode: (ChartMetricMode) -> Unit
) {
    val displayUnit = unit.ifBlank { "kg" }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChartMetricMode.entries.forEach { option ->
                val isSelected = mode == option
                val labelText = if (option == ChartMetricMode.WEIGHT) "Weight ($displayUnit)" else "% BW"
                val semanticLabel = if (option == ChartMetricMode.WEIGHT) {
                    "Chart unit Weight in $displayUnit"
                } else {
                    "Chart unit Percent body weight"
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    tonalElevation = if (isSelected) 1.dp else 0.dp,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .semantics {
                            role = Role.Tab
                            selected = isSelected
                            contentDescription = semanticLabel
                        }
                        .clickable { onSelectMode(option) }
                ) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = labelText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PercentBwChartEmptyState(
    totalCount: Int,
    onLogWeight: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "0 of $totalCount sessions have body weight logged within 7 days.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onLogWeight,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Log body weight", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** The four KPI stat cards with deltas vs the previous training day. */
@Composable
private fun KpiRows(
    blocks: List<BlockPerformance>,
    days: List<DayPerformance>,
    unit: String,
    weightIndex: NavigableMap<LocalDate, WeightEntry> = TreeMap(),
    weightUnit: String = "kg"
) {
    val latest = days.lastOrNull() ?: return
    val previous = days.getOrNull(days.size - 2)
    val bestBlock = blocks.filter { it.top != null }
        .maxWithOrNull(compareBy<BlockPerformance> { it.top!! }.thenBy { it.date })
    val isWeighted = remember(blocks, unit) {
        RelativeStrengthAnalytics.hasWeightedSets(blocks, unit)
    }
    val dayRelatives = remember(days, unit, weightIndex, isWeighted) {
        if (isWeighted) RelativeStrengthAnalytics.resolveDayRelativeMetrics(days, unit, weightIndex)
        else emptyList()
    }
    val latestRel = dayRelatives.lastOrNull()
    val prevRel = dayRelatives.getOrNull(dayRelatives.size - 2)

    val bestBlockBw = remember(bestBlock, weightIndex, isWeighted) {
        bestBlock?.takeIf { isWeighted }?.let {
            RelativeStrengthAnalytics.resolveBodyWeightForDate(it.date, weightIndex)
        } ?: ResolvedBodyWeight(BodyWeightMatchKind.UNAVAILABLE, null, null, null)
    }
    val bestBlockPct = remember(bestBlock, unit, bestBlockBw, isWeighted) {
        if (isWeighted) RelativeStrengthAnalytics.calculatePercentBw(bestBlock?.top, unit, bestBlockBw)
        else null
    }
    val peakRel = remember(blocks, unit, weightIndex, isWeighted) {
        if (isWeighted) RelativeStrengthAnalytics.resolvePeakRelativeStrength(blocks, unit, weightIndex)
        else null
    }
    // Only highlight when the relative peak strictly beats the heaviest raw lift's % BW; a tie on a
    // different date must not claim "higher relative strength".
    val showPeakCallout = peakRel != null && bestBlock != null && (
        bestBlockPct == null ||
            peakRel.percentBw > bestBlockPct
        )
    val volumeUnit = if (isWeighted) unit else "kg"

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val allTimeValue = bestBlock?.top?.let { "${it.trimmed()} $unit" } ?: "—"
        val allTimeSubDate = bestBlock?.date?.formatShort() ?: ""
        val allTimeDesc = if (isWeighted) {
            "All-time top: $allTimeValue, ${RelativeStrengthAnalytics.formatTalkBackPercentBw(bestBlockPct, bestBlockBw)}, $allTimeSubDate"
        } else {
            "All-time top: $allTimeValue, $allTimeSubDate"
        }
        KpiCard(
            label = "All-time top",
            value = allTimeValue,
            semanticsDescription = allTimeDesc,
            sub = {
                if (isWeighted && bestBlock?.top != null) {
                    PercentBwSubBadge(
                        percentBw = bestBlockPct,
                        isEstimated = bestBlockBw.isEstimated,
                        color = if (bestBlockPct != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SubText(allTimeSubDate)
            }
        )

        val lastTopValue = "${latest.top.trimmed()} $unit"
        val lastTopPct = latestRel?.topPercentBw
        val lastTopBw = latestRel?.bodyWeight ?: ResolvedBodyWeight(BodyWeightMatchKind.UNAVAILABLE, null, null, null)
        val lastTopPctDelta = RelativeStrengthAnalytics.computePercentBwDelta(lastTopPct, prevRel?.topPercentBw)
        val lastTopDesc = if (isWeighted) {
            "Last top: $lastTopValue, ${RelativeStrengthAnalytics.formatTalkBackPercentBw(lastTopPct, lastTopBw)}"
        } else {
            "Last top: $lastTopValue"
        }
        KpiCard(
            label = "Last top",
            value = lastTopValue,
            semanticsDescription = lastTopDesc,
            sub = {
                if (isWeighted) {
                    PercentBwSubBadge(
                        percentBw = lastTopPct,
                        isEstimated = lastTopBw.isEstimated,
                        color = if (lastTopPct != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DeltaText(previous?.let { latest.top - it.top }, unit)
                if (isWeighted && lastTopPctDelta != null) {
                    PercentBwDeltaText(lastTopPctDelta)
                }
            }
        )
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val lastAvgValue = "${latest.average.trimmed()} $unit"
        val lastAvgPct = latestRel?.averagePercentBw
        val lastAvgBw = latestRel?.bodyWeight ?: ResolvedBodyWeight(BodyWeightMatchKind.UNAVAILABLE, null, null, null)
        val lastAvgPctDelta = RelativeStrengthAnalytics.computePercentBwDelta(lastAvgPct, prevRel?.averagePercentBw)
        val lastAvgDesc = if (isWeighted) {
            "Last average: $lastAvgValue, ${RelativeStrengthAnalytics.formatTalkBackPercentBw(lastAvgPct, lastAvgBw)}"
        } else {
            "Last average: $lastAvgValue"
        }
        KpiCard(
            label = "Last average",
            value = lastAvgValue,
            semanticsDescription = lastAvgDesc,
            sub = {
                if (isWeighted) {
                    PercentBwSubBadge(
                        percentBw = lastAvgPct,
                        isEstimated = lastAvgBw.isEstimated,
                        color = if (lastAvgPct != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DeltaText(previous?.let { latest.average - it.average }, unit)
                if (isWeighted && lastAvgPctDelta != null) {
                    PercentBwDeltaText(lastAvgPctDelta)
                }
            }
        )

        val lastVolValue = latest.volume?.let { "${it.trimmed()} $volumeUnit" } ?: "—"
        val lastVolPct = latestRel?.volumePercentBw
        val lastVolBw = latestRel?.bodyWeight ?: ResolvedBodyWeight(BodyWeightMatchKind.UNAVAILABLE, null, null, null)
        val lastVolPctDelta = RelativeStrengthAnalytics.computePercentBwDelta(lastVolPct, prevRel?.volumePercentBw)
        val lastVolDesc = if (isWeighted && latest.volume != null) {
            "Last volume: $lastVolValue, ${RelativeStrengthAnalytics.formatTalkBackPercentBw(lastVolPct, lastVolBw)}"
        } else {
            "Last volume: $lastVolValue"
        }
        KpiCard(
            label = "Last volume",
            value = lastVolValue,
            semanticsDescription = lastVolDesc,
            sub = {
                if (isWeighted && latest.volume != null) {
                    PercentBwSubBadge(
                        percentBw = lastVolPct,
                        isEstimated = lastVolBw.isEstimated,
                        color = if (lastVolPct != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DeltaText(
                    latest.volume?.let { v -> previous?.volume?.let { v - it } },
                    volumeUnit
                )
                if (isWeighted && lastVolPctDelta != null) {
                    PercentBwDeltaText(lastVolPctDelta)
                }
            }
        )
    }

    if (showPeakCallout) {
        val peakPctStr = RelativeStrengthAnalytics.formatPercentBw(
            peakRel.percentBw,
            peakRel.resolvedBodyWeight.isEstimated
        )
        val peakTalkBack = "Peak relative strength: ${RelativeStrengthAnalytics.formatTalkBackPercentBw(peakRel.percentBw, peakRel.resolvedBodyWeight)}, ${peakRel.rawWeight.trimmed()} $unit on ${peakRel.date.formatShort()}, higher relative strength than ${bestBlock.date.formatShort()}."
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {
                    contentDescription = peakTalkBack
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Peak % BW: $peakPctStr",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${peakRel.rawWeight.trimmed()} $unit on ${peakRel.date.formatShort()} (higher relative strength than ${bestBlock.date.formatShort()} · ${RelativeStrengthAnalytics.formatBodyWeightAnchor(peakRel.resolvedBodyWeight, weightUnit)})",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
                )
            }
        }
    }
}

/** Top & average evolution chart plus the volume-per-session chart. */
@Composable
private fun EvolutionCards(
    days: List<DayPerformance>,
    unit: String,
    titlePrefix: String = "",
    blocks: List<BlockPerformance> = emptyList(),
    weightIndex: NavigableMap<LocalDate, WeightEntry> = TreeMap(),
    onLogWeight: () -> Unit = {}
) {
    val isWeighted = remember(blocks, unit) {
        RelativeStrengthAnalytics.hasWeightedSets(blocks, unit)
    }
    val dayRelatives = remember(days, unit, weightIndex, isWeighted) {
        if (isWeighted) RelativeStrengthAnalytics.resolveDayRelativeMetrics(days, unit, weightIndex)
        else emptyList()
    }

    var evoMode by rememberSaveable(titlePrefix, unit) { mutableStateOf(ChartMetricMode.WEIGHT) }
    var volMode by rememberSaveable(titlePrefix, unit) { mutableStateOf(ChartMetricMode.WEIGHT) }

    val baseEvoTitle = if (titlePrefix.isNotBlank()) "Evolution: $titlePrefix" else "Evolution per session"
    val evoUnitLabel = if (isWeighted && evoMode == ChartMetricMode.PERCENT_BW) "% BW" else unit
    if (days.isNotEmpty()) {
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChartHeaderWithSwitcher(
                    title = "$baseEvoTitle ($evoUnitLabel)",
                    unit = unit,
                    isWeighted = isWeighted,
                    mode = evoMode,
                    onSelectMode = { evoMode = it }
                )

                if (isWeighted && evoMode == ChartMetricMode.PERCENT_BW) {
                    val validCount = dayRelatives.count { it.topPercentBw != null }
                    val hasEstimated = dayRelatives.any { it.topPercentBw != null && it.bodyWeight.isEstimated }
                    if (validCount == 0) {
                        PercentBwChartEmptyState(totalCount = days.size, onLogWeight = onLogWeight)
                    } else {
                        MultiLineChart(
                            series = listOf(
                                ChartSeries(
                                    name = "Top (% BW)",
                                    points = dayRelatives.map {
                                        ChartPoint(it.date.formatShort(), it.topPercentBw?.toFloat())
                                    },
                                    color = MaterialTheme.colorScheme.primary
                                ),
                                ChartSeries(
                                    name = "Average (% BW)",
                                    points = dayRelatives.map {
                                        ChartPoint(it.date.formatShort(), it.averagePercentBw?.toFloat())
                                    },
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            ),
                            valueSuffix = "%"
                        )
                        Text(
                            text = buildCoverageCaption(validCount, days.size, hasEstimated),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    MultiLineChart(
                        series = listOf(
                            ChartSeries(
                                name = "Top",
                                points = days.map { ChartPoint(it.date.formatShort(), it.top.toFloat()) },
                                color = MaterialTheme.colorScheme.primary
                            ),
                            ChartSeries(
                                name = "Average",
                                points = days.map { ChartPoint(it.date.formatShort(), it.average.toFloat()) },
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        )
                    )
                }
            }
        }
    }

    val volumePoints = days.mapNotNull { d ->
        d.volume?.let { ChartPoint(d.date.formatShort(), it.toFloat()) }
    }
    if (volumePoints.size >= 2) {
        val volUnit = if (isWeighted) unit else "kg"
        val volDisplayUnit = if (isWeighted && volMode == ChartMetricMode.PERCENT_BW) "% BW" else volUnit
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChartHeaderWithSwitcher(
                    title = "Volume per session ($volDisplayUnit)",
                    unit = volUnit,
                    isWeighted = isWeighted,
                    mode = volMode,
                    onSelectMode = { volMode = it }
                )

                if (isWeighted && volMode == ChartMetricMode.PERCENT_BW) {
                    val volRelatives = dayRelatives.filterIndexed { i, _ -> days[i].volume != null }
                    val validVolCount = volRelatives.count { it.volumePercentBw != null }
                    val hasEstVol = volRelatives.any { it.volumePercentBw != null && it.bodyWeight.isEstimated }
                    if (validVolCount == 0) {
                        PercentBwChartEmptyState(totalCount = volRelatives.size, onLogWeight = onLogWeight)
                    } else {
                        LineChart(
                            points = volRelatives.map {
                                ChartPoint(it.date.formatShort(), it.volumePercentBw?.toFloat())
                            },
                            lineColor = MaterialTheme.colorScheme.secondary,
                            valueSuffix = "%"
                        )
                        Text(
                            text = buildCoverageCaption(
                                validCount = validVolCount,
                                totalCount = volRelatives.size,
                                hasEstimated = hasEstVol,
                                suffix = " · Tonnage ÷ BW"
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LineChart(points = volumePoints, lineColor = MaterialTheme.colorScheme.secondary)
                }
            }
        }
    }
}

/** Expandable table of every block occurrence, newest first. */
@Composable
private fun BlockHistoryCard(
    blocks: List<BlockPerformance>,
    unit: String,
    selectionKey: String,
    emptyMessage: String,
    repMaxes: List<RepMax> = emptyList(),
    exercises: List<Exercise> = emptyList(),
    weightIndex: NavigableMap<LocalDate, WeightEntry> = TreeMap(),
    weightUnit: String = "kg"
) {
    SectionCard(title = "Complex history") {
        if (blocks.isEmpty()) {
            Text(emptyMessage, style = MaterialTheme.typography.bodyMedium)
        } else {
            Text(
                "Tap a row to see every set.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TableHeader("Date", "Complex", "Avg", "Top")
            HorizontalDivider()
            var expandedKey by remember(selectionKey) { mutableStateOf<Long?>(null) }
            blocks.asReversed().forEach { bp ->
                BlockHistoryRow(
                    bp = bp,
                    unit = unit,
                    expanded = expandedKey == bp.block.id,
                    repMaxes = repMaxes,
                    exercises = exercises,
                    weightIndex = weightIndex,
                    weightUnit = weightUnit,
                    onToggle = {
                        expandedKey = if (expandedKey == bp.block.id) null else bp.block.id
                    }
                )
                HorizontalDivider()
            }
        }
    }
}

// --- Small building blocks --------------------------------------------------

@Composable
private fun RowScope.KpiCard(
    label: String,
    value: String,
    valueStyle: TextStyle = MaterialTheme.typography.titleLarge,
    contentPadding: PaddingValues = PaddingValues(12.dp),
    semanticsDescription: String? = null,
    sub: @Composable () -> Unit
) {
    val semMod = if (semanticsDescription != null) {
        Modifier.semantics(mergeDescendants = true) {
            contentDescription = semanticsDescription
        }
    } else {
        Modifier.semantics(mergeDescendants = true) {}
    }
    OutlinedCard(modifier = Modifier.weight(1f).then(semMod)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                value,
                style = valueStyle.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            sub()
        }
    }
}

@Composable
private fun PercentBwSubBadge(
    percentBw: Double?,
    isEstimated: Boolean,
    color: Color
) {
    Text(
        text = RelativeStrengthAnalytics.formatPercentBw(percentBw, isEstimated),
        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.SemiBold,
        color = color,
        maxLines = 1,
        softWrap = false
    )
}

@Composable
private fun PercentBwDeltaText(deltaPct: Double) {
    when {
        deltaPct > 0.0 -> Text(
            text = "▲ ${RelativeStrengthAnalytics.formatSignedDeltaPercentBw(deltaPct)}",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.tertiary
        )
        deltaPct < 0.0 -> Text(
            text = "▼ ${RelativeStrengthAnalytics.formatSignedDeltaPercentBw(deltaPct)}",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.error
        )
        else -> SubText("= 0% BW")
    }
}

@Composable
private fun SubText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Signed change vs the previous session, colored by direction. */
@Composable
private fun DeltaText(delta: Double?, unit: String) {
    when {
        delta == null -> SubText("first session")
        delta > 0.0 -> Text(
            "▲ +${delta.trimmed()} $unit",
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.tertiary
        )
        delta < 0.0 -> Text(
            "▼ ${delta.trimmed()} $unit",
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.error
        )
        else -> SubText("= no change")
    }
}

@Composable
private fun TableHeader(c1: String, c2: String, c3: String, c4: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        val style = MaterialTheme.typography.labelMedium
        val color = MaterialTheme.colorScheme.onSurfaceVariant
        Text(c1, Modifier.weight(1f), style = style, color = color)
        Text(c2, Modifier.weight(1.2f), style = style, color = color)
        Text(c3, Modifier.weight(0.7f), style = style, color = color, textAlign = TextAlign.End)
        Text(c4, Modifier.weight(0.7f), style = style, color = color, textAlign = TextAlign.End)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockHistoryRow(
    bp: BlockPerformance,
    unit: String,
    expanded: Boolean,
    repMaxes: List<RepMax> = emptyList(),
    exercises: List<Exercise> = emptyList(),
    weightIndex: NavigableMap<LocalDate, WeightEntry> = TreeMap(),
    weightUnit: String = "kg",
    onToggle: () -> Unit
) {
    val b = bp.block
    val label = b.name.ifBlank { b.scheme.ifBlank { b.format.ifBlank { "Complex" } } }
    val achievedPrs = remember(repMaxes, b.id, bp.sessionId, b.mainExerciseId) {
        repMaxes.filter { rm ->
            (rm.blockId != null && rm.blockId == b.id) ||
                (rm.blockId == null && rm.sessionId == bp.sessionId &&
                    (b.mainExerciseId == null || rm.exerciseId == b.mainExerciseId))
        }
    }
    val rowIsWeighted = remember(bp, unit) {
        RelativeStrengthAnalytics.isWeightedUnit(unit) &&
            bp.workingSets.any { (it.weight ?: 0.0) > 0.0 }
    }
    val resolvedBw = remember(bp.date, weightIndex, rowIsWeighted) {
        if (rowIsWeighted) RelativeStrengthAnalytics.resolveBodyWeightForDate(bp.date, weightIndex)
        else ResolvedBodyWeight(BodyWeightMatchKind.UNAVAILABLE, null, null, null)
    }
    val avgPct = remember(bp.average, unit, resolvedBw, rowIsWeighted) {
        if (rowIsWeighted) RelativeStrengthAnalytics.calculatePercentBw(bp.average, unit, resolvedBw)
        else null
    }
    val topPct = remember(bp.top, unit, resolvedBw, rowIsWeighted) {
        if (rowIsWeighted) RelativeStrengthAnalytics.calculatePercentBw(bp.top, unit, resolvedBw)
        else null
    }
    val volPct = remember(bp.volume, unit, resolvedBw, rowIsWeighted) {
        if (rowIsWeighted) RelativeStrengthAnalytics.calculatePercentBw(bp.volume, unit, resolvedBw)
        else null
    }
    val rowTalkBack = if (rowIsWeighted && bp.top != null) {
        "${bp.date.formatShort()}, $label, top ${bp.top.trimmed()} $unit, ${RelativeStrengthAnalytics.formatTalkBackPercentBw(topPct, resolvedBw)}"
    } else null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .semantics(mergeDescendants = true) {
                if (rowTalkBack != null) contentDescription = rowTalkBack
            }
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                bp.date.formatShort(),
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold
            )
            Text(
                label,
                Modifier.weight(1.2f),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Column(
                modifier = Modifier.weight(0.7f),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    bp.average?.trimmed() ?: "—",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    textAlign = TextAlign.End
                )
                if (rowIsWeighted && bp.average != null) {
                    Text(
                        text = RelativeStrengthAnalytics.formatCompactPercent(avgPct, resolvedBw.isEstimated),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            Column(
                modifier = Modifier.weight(0.7f),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    bp.top?.trimmed() ?: "—",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.End
                )
                if (rowIsWeighted && bp.top != null) {
                    Text(
                        text = RelativeStrengthAnalytics.formatCompactPercent(topPct, resolvedBw.isEstimated),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = if (topPct != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
        if (achievedPrs.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                achievedPrs.forEach { rm ->
                    val exName = exercises.firstOrNull { it.id == rm.exerciseId }?.name ?: "Movement"
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    ) {
                        Text(
                            text = "🔥 ${rm.reps}RM $exName · ${rm.weight.trimmed()} $unit",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
        if (expanded) {
            val meta = listOfNotNull(
                bp.sessionTitle.ifBlank { null },
                b.kind.takeIf { it != BlockKind.STRENGTH }?.label,
                b.format.ifBlank { null },
                b.scheme.ifBlank { null }
            ).joinToString(" · ")
            if (meta.isNotBlank()) SubText(meta)
            if (bp.sets.isNotEmpty()) {
                val blockEx = b.mainExerciseId?.let { id -> exercises.firstOrNull { ex -> ex.id == id } }
                Text(
                    "Sets: " + bp.sets.joinToString("   ") {
                        com.fractanomics.crosstraining.ui.formatBlockSetToken(it, b.notes, blockEx)
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
                )
            }
            val detail = listOfNotNull(
                bp.average?.let { avg ->
                    val pct = if (rowIsWeighted) " (${RelativeStrengthAnalytics.formatPercentBw(avgPct, resolvedBw.isEstimated)})" else ""
                    "avg ${avg.trimmed()} $unit$pct"
                },
                bp.top?.let { top ->
                    val pct = if (rowIsWeighted) " (${RelativeStrengthAnalytics.formatPercentBw(topPct, resolvedBw.isEstimated)})" else ""
                    "top ${top.trimmed()} $unit$pct"
                },
                bp.volume?.let { vol ->
                    val volUnit = if (rowIsWeighted) unit else "kg"
                    val pct = if (rowIsWeighted) " (${RelativeStrengthAnalytics.formatPercentBw(volPct, resolvedBw.isEstimated)})" else ""
                    "volume ${vol.trimmed()} $volUnit$pct"
                }
            ).joinToString(" · ")
            if (detail.isNotBlank()) SubText(detail)
            if (rowIsWeighted) {
                Text(
                    text = RelativeStrengthAnalytics.formatBodyWeightAnchor(resolvedBw, weightUnit),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}
