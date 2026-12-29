package com.fractanomics.crosstraining.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fractanomics.crosstraining.data.analytics.BodyWeightMatchKind
import com.fractanomics.crosstraining.data.analytics.RelativeStrengthAnalytics
import com.fractanomics.crosstraining.data.analytics.ResolvedBodyWeight
import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.BlockWithSets
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.IsometricLog
import com.fractanomics.crosstraining.data.model.IsometricLogSource
import com.fractanomics.crosstraining.data.model.SessionWithBlocks
import com.fractanomics.crosstraining.ui.AppViewModel
import com.fractanomics.crosstraining.ui.components.EmptyState
import com.fractanomics.crosstraining.ui.components.HistorySessionTimingBreakdownCard
import com.fractanomics.crosstraining.ui.components.ScreenList
import com.fractanomics.crosstraining.ui.components.SessionTimingChip
import com.fractanomics.crosstraining.ui.components.showUndoSnackbar
import com.fractanomics.crosstraining.ui.formatBlockSetToken
import com.fractanomics.crosstraining.ui.formatLong
import com.fractanomics.crosstraining.ui.theme.OchreContainerDark
import com.fractanomics.crosstraining.ui.theme.OchreContainerLight
import com.fractanomics.crosstraining.ui.theme.OchreOnContainerDark
import com.fractanomics.crosstraining.ui.theme.OchreOnContainerLight
import com.fractanomics.crosstraining.ui.theme.isAppDarkTheme
import com.fractanomics.crosstraining.ui.trimmed
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Compact daily summary of deduplicated isometric logs rendered in [HistoryScreen]. */
internal data class DailyIsometricSummary(
    val date: LocalDate,
    val logs: List<IsometricLog>,
    val category: ExerciseCategory = ExerciseCategory.ISOMETRIC
)

/**
 * Pure, unit-testable helper that groups active [isometricLogs] by local calendar date
 * and deduplicates [IsometricLogSource.ROUTINE] logs whose `exerciseId` is already
 * represented by a [com.fractanomics.crosstraining.data.model.SessionBlock] on that same date.
 */
internal fun buildDailyIsometricSummaries(
    isometricLogs: List<IsometricLog>,
    sessions: List<SessionWithBlocks>,
    zoneId: ZoneId = ZoneId.systemDefault(),
    exerciseCategories: Map<Long, ExerciseCategory> = emptyMap()
): List<DailyIsometricSummary> {
    val sessionExerciseIdsByDate: Map<LocalDate, Set<Long>> = sessions
        .groupBy { it.session.date }
        .mapValues { (_, daySessions) ->
            buildSet {
                daySessions.forEach { swb ->
                    swb.blocks.forEach { bws ->
                        bws.block.mainExerciseId?.let { add(it) }
                        bws.block.exerciseIdsCsv
                            .split(",")
                            .mapNotNull { it.trim().toLongOrNull() }
                            .forEach { add(it) }
                    }
                }
            }
        }

    return isometricLogs
        .filter { it.deletedAtMillis == null }
        .groupBy { Instant.ofEpochMilli(it.completedAtMillis).atZone(zoneId).toLocalDate() }
        .map { (date, dayLogs) ->
            val coveredExerciseIds = sessionExerciseIdsByDate[date].orEmpty()
            val visibleLogs = dayLogs
                .filter { log ->
                    !(log.sourceType == IsometricLogSource.ROUTINE && log.exerciseId in coveredExerciseIds)
                }
                .sortedByDescending { it.completedAtMillis }
            visibleLogs
                .groupBy { exerciseCategories[it.exerciseId] ?: ExerciseCategory.ISOMETRIC }
                .map { (category, logs) -> DailyIsometricSummary(date = date, logs = logs, category = category) }
                .sortedBy { it.category.ordinal }
        }
        .flatten()
        .sortedByDescending { it.date }
}

internal fun resolveSessionRoutineTitles(
    item: SessionWithBlocks,
    dailyRoutineTitlesById: Map<Long, String>
): List<String> {
    val linkedIds = buildList {
        item.session.dailyRoutineId?.let { add(it) }
        item.blocks.forEach { b -> b.block.dailyRoutineId?.let { add(it) } }
    }.distinct()
    return linkedIds.mapNotNull { id -> dailyRoutineTitlesById[id]?.takeIf { it.isNotBlank() } }.distinct()
}

internal fun resolveSessionRoutineBadgeLabel(
    item: SessionWithBlocks,
    dailyRoutineTitlesById: Map<Long, String>
): String? {
    val titles = resolveSessionRoutineTitles(item, dailyRoutineTitlesById)
    if (titles.isEmpty()) return null
    if (titles.size == 1) {
        val only = titles.first()
        if (only.equals(item.session.title.trim(), ignoreCase = true)) return null
        return only
    }
    return "${titles.size} routines"
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    viewModel: AppViewModel,
    outerPadding: PaddingValues,
    onOpenEditor: (sessionId: Long, copy: Boolean, focusBlockId: Long?) -> Unit,
    onOpenDrawer: () -> Unit = {},
    onOpenTimer: () -> Unit = {}
) {
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val cycles by viewModel.cycles.collectAsStateWithLifecycle()
    val weightEntries by viewModel.weightEntries.collectAsStateWithLifecycle()
    val weightUnit by viewModel.weightUnit.collectAsStateWithLifecycle()
    val dailyRoutines by viewModel.dailyRoutines.collectAsStateWithLifecycle()
    val isometricLogs by viewModel.isometricLogs.collectAsStateWithLifecycle()
    val dailyRoutineTitlesById = remember(dailyRoutines) {
        dailyRoutines.associate { it.id to it.title }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var pendingCloudDeletes by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        onDispose {
            if (pendingCloudDeletes > 0) {
                pendingCloudDeletes = 0
                viewModel.commitDeferredCloudUpload()
            }
        }
    }

    val exerciseNames = exercises.associate { it.id to it.name }
    val exercisesById = exercises.associateBy { it.id }
    val cycleNames = cycles.associate { it.id to it.name }
    val activeWeightIndex = remember(weightEntries) {
        RelativeStrengthAnalytics.buildActiveWeightIndex(weightEntries)
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCycleFilter by remember { mutableStateOf<Long?>(null) }

    val filteredSessions = remember(sessions, searchQuery, selectedCycleFilter, dailyRoutineTitlesById) {
        sessions.filter { s ->
            val matchesCycle = selectedCycleFilter == null || s.session.cycleId == selectedCycleFilter
            val query = searchQuery.trim().lowercase()
            val matchesSearch = query.isBlank() ||
                s.session.title.lowercase().contains(query) ||
                s.session.notes.lowercase().contains(query) ||
                resolveSessionRoutineTitles(s, dailyRoutineTitlesById).any { it.lowercase().contains(query) } ||
                s.blocks.any { b ->
                    b.block.name.lowercase().contains(query) ||
                    (b.block.mainExerciseId?.let { exerciseNames[it]?.lowercase() }?.contains(query) == true)
                }
            matchesCycle && matchesSearch
        }
    }

    Scaffold(
        modifier = Modifier.padding(bottom = outerPadding.calculateBottomPadding()),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Session History", fontWeight = FontWeight.Bold) },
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
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .padding(pad)
                .fillMaxWidth()
        ) {
            // Sticky Search & Filter Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search workouts, lifts, or notes...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                )

                if (cycles.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = selectedCycleFilter == null,
                            onClick = { selectedCycleFilter = null },
                            label = { Text("All Cycles", style = MaterialTheme.typography.labelSmall) }
                        )
                        cycles.forEach { cycle ->
                            FilterChip(
                                selected = selectedCycleFilter == cycle.id,
                                onClick = {
                                    selectedCycleFilter = if (selectedCycleFilter == cycle.id) null else cycle.id
                                },
                                label = { Text(cycle.name, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }

            val dailyIsometricSummaries = remember(isometricLogs, sessions, searchQuery, selectedCycleFilter, exerciseNames, exercisesById) {
                if (selectedCycleFilter != null) {
                    emptyList()
                } else {
                    val query = searchQuery.trim().lowercase()
                    val filteredLogs = if (query.isBlank()) isometricLogs else {
                        isometricLogs.filter { log ->
                            exerciseNames[log.exerciseId]?.lowercase()?.contains(query) == true
                        }
                    }
                    buildDailyIsometricSummaries(
                        filteredLogs,
                        sessions,
                        exerciseCategories = exercisesById.mapValues { it.value.category }
                    )
                }
            }
            var selectedIsometricExerciseId by remember { mutableStateOf<Long?>(null) }

            val combinedDates = remember(filteredSessions, dailyIsometricSummaries) {
                (filteredSessions.map { it.session.date } + dailyIsometricSummaries.map { it.date })
                    .distinct()
                    .sortedDescending()
            }
            val sessionsByDate = remember(filteredSessions) {
                filteredSessions.groupBy { it.session.date }
            }
            val isoByDate = remember(dailyIsometricSummaries) {
                dailyIsometricSummaries.groupBy { it.date }
            }

            if (combinedDates.isEmpty()) {
                EmptyState(
                    if (searchQuery.isNotBlank() || selectedCycleFilter != null) "No workouts match your filter."
                    else "No sessions logged yet.\nUse the Log tab to add your first one.",
                    Modifier.fillMaxWidth()
                )
            } else {
                ScreenList {
                    combinedDates.forEach { date ->
                        isoByDate[date].orEmpty().forEach { isoSummary ->
                            item(key = "iso_${isoSummary.category.name}_${date.toEpochDay()}") {
                                DailyIsometricHistoryCard(
                                    summary = isoSummary,
                                    exerciseNames = exerciseNames,
                                    onExerciseClick = { exId -> selectedIsometricExerciseId = exId }
                                )
                            }
                        }
                        val daySessions = sessionsByDate[date].orEmpty()
                        items(daySessions, key = { it.session.id }) { item ->
                            val resolvedBw = remember(item.session.date, activeWeightIndex) {
                                RelativeStrengthAnalytics.resolveBodyWeightForDate(
                                    targetDate = item.session.date,
                                    weightIndex = activeWeightIndex
                                )
                            }
                            CompactSessionCard(
                                item = item,
                                exerciseNames = exerciseNames,
                                exercisesById = exercisesById,
                                cycleName = cycleNames[item.session.cycleId],
                                routineBadgeLabel = resolveSessionRoutineBadgeLabel(item, dailyRoutineTitlesById),
                                resolvedBw = resolvedBw,
                                weightUnit = weightUnit,
                                onEdit = { onOpenEditor(item.session.id, false, null) },
                                onEditBlock = { blockId -> onOpenEditor(item.session.id, false, blockId) },
                                onCopy = { onOpenEditor(item.session.id, true, null) },
                                onDelete = {
                                    val deletedLabel = item.session.title.ifBlank { item.session.date.formatLong() }
                                    pendingCloudDeletes += 1
                                    coroutineScope.launch {
                                        var completedNormally = false
                                        try {
                                            val backup = viewModel.deleteSessionWithUndo(item.session.id)
                                            if (backup == null) {
                                                completedNormally = true
                                                return@launch
                                            }
                                            val undone = snackbarHostState.showUndoSnackbar("Deleted \"$deletedLabel\"")
                                            completedNormally = true
                                            if (undone) {
                                                viewModel.restoreDeletedSession(backup)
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

            val selectedIsoExercise = remember(selectedIsometricExerciseId, exercisesById) {
                selectedIsometricExerciseId?.let { exercisesById[it] }
            }
            if (selectedIsoExercise != null) {
                val isFootRehabSelection = selectedIsoExercise.category == ExerciseCategory.FOOT_REHAB
                val onLogDoneSel: () -> Unit = {
                    val logId = viewModel.logIsometric(
                        exerciseId = selectedIsoExercise.id,
                        sourceType = IsometricLogSource.STANDALONE
                    )
                    coroutineScope.launch {
                        val undone = snackbarHostState.showUndoSnackbar("Logged ${selectedIsoExercise.name}")
                        if (undone) viewModel.softDeleteIsometricLog(logId)
                    }
                }
                val onDeleteLogSel: (IsometricLog) -> Unit = { log ->
                    viewModel.softDeleteIsometricLog(log.id)
                    coroutineScope.launch {
                        val undone = snackbarHostState.showUndoSnackbar(
                            if (isFootRehabSelection) "Removed foot strength log" else "Removed isometric log"
                        )
                        if (undone) viewModel.restoreIsometricLog(log.id)
                    }
                }
                val onStartTimerSel: (Int, Int) -> Unit = { workSec, restSec ->
                    viewModel.requestIsometricTimerLaunch(
                        com.fractanomics.crosstraining.ui.IsometricTimerLaunchRequest(
                            exerciseId = selectedIsoExercise.id,
                            exerciseName = selectedIsoExercise.name,
                            workSeconds = workSec,
                            restSeconds = restSec,
                            totalRounds = if (isFootRehabSelection) {
                                com.fractanomics.crosstraining.data.FootRehabCatalog.DEFAULT_TIMER_ROUNDS
                            } else {
                                com.fractanomics.crosstraining.data.IsometricCatalog.DEFAULT_TIMER_ROUNDS
                            },
                            sourceType = IsometricLogSource.STANDALONE
                        )
                    )
                    selectedIsometricExerciseId = null
                    onOpenTimer()
                }
                if (isFootRehabSelection) {
                    FootRehabDetailSheet(
                        exercise = selectedIsoExercise,
                        logs = isometricLogs,
                        routineNamesById = dailyRoutineTitlesById,
                        onDismiss = { selectedIsometricExerciseId = null },
                        onLogDone = onLogDoneSel,
                        onDeleteLog = onDeleteLogSel,
                        onStartTimer = onStartTimerSel
                    )
                } else {
                    IsometricDetailSheet(
                        exercise = selectedIsoExercise,
                        logs = isometricLogs,
                        routineNamesById = dailyRoutineTitlesById,
                        onDismiss = { selectedIsometricExerciseId = null },
                        onLogDone = onLogDoneSel,
                        onDeleteLog = onDeleteLogSel,
                        onStartTimer = onStartTimerSel
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyIsometricHistoryCard(
    summary: DailyIsometricSummary,
    exerciseNames: Map<Long, String>,
    onExerciseClick: (Long) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val zoneId = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zoneId) }
    val timeFmt = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val dateLabel = when (summary.date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> summary.date.formatLong()
    }
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = cs.surfaceContainer),
        border = BorderStroke(1.dp, cs.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$dateLabel · ${if (summary.category == ExerciseCategory.FOOT_REHAB) "Foot Strength" else "Isometrics"}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.primary
                )
                Text(
                    text = "${summary.logs.size} ${if (summary.logs.size == 1) "log" else "logs"}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant
                )
            }
            summary.logs.forEachIndexed { idx, log ->
                val exName = exerciseNames[log.exerciseId] ?: if (summary.category == ExerciseCategory.FOOT_REHAB) "Foot Strength Exercise" else "Isometric Exercise"
                val timeStr = Instant.ofEpochMilli(log.completedAtMillis).atZone(zoneId).toLocalTime().format(timeFmt)
                if (idx > 0) HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onExerciseClick(log.exerciseId) }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = exName,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = timeStr,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant
                    )
                }
            }
        }
    }
}

internal sealed class HistoryBlockItem {
    data class Standalone(val index: Int, val blockWithSets: BlockWithSets) : HistoryBlockItem()
    data class SubBlockGroup(
        val subBlockName: String,
        val format: String,
        val items: List<Pair<Int, BlockWithSets>>
    ) : HistoryBlockItem() {
        val totalRounds: Int
            get() = items.maxOfOrNull { it.second.sets.size } ?: 0
    }
}

internal fun groupHistoryBlocks(blocks: List<BlockWithSets>): List<HistoryBlockItem> {
    val result = mutableListOf<HistoryBlockItem>()
    var i = 0
    while (i < blocks.size) {
        val currentBlock = blocks[i]
        val trimmedSub = currentBlock.block.subBlock.trim()
        val trimmedSection = currentBlock.block.section.trim()

        if (trimmedSub.isBlank()) {
            result.add(HistoryBlockItem.Standalone(i, currentBlock))
            i++
        } else {
            val groupItems = mutableListOf<Pair<Int, BlockWithSets>>()
            groupItems.add(i to currentBlock)
            var j = i + 1
            while (j < blocks.size) {
                val nextBlock = blocks[j]
                if (nextBlock.block.subBlock.trim().equals(trimmedSub, ignoreCase = true) &&
                    nextBlock.block.section.trim().equals(trimmedSection, ignoreCase = true)
                ) {
                    groupItems.add(j to nextBlock)
                    j++
                } else {
                    break
                }
            }
            val groupFormat = groupItems.firstOrNull { it.second.block.format.isNotBlank() }?.second?.block?.format ?: ""
            result.add(
                HistoryBlockItem.SubBlockGroup(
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompactSessionCard(
    item: SessionWithBlocks,
    exerciseNames: Map<Long, String>,
    exercisesById: Map<Long, Exercise>,
    cycleName: String?,
    routineBadgeLabel: String? = null,
    resolvedBw: ResolvedBodyWeight = ResolvedBodyWeight(BodyWeightMatchKind.UNAVAILABLE, null, null, null),
    weightUnit: String = "kg",
    onEdit: () -> Unit,
    onEditBlock: (blockId: Long) -> Unit = {},
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    val s = item.session
    var isExpanded by remember { mutableStateOf(false) }

    val dayFormatter = remember { DateTimeFormatter.ofPattern("dd") }
    val monthFormatter = remember { DateTimeFormatter.ofPattern("MMM") }
    val dayStr = remember(s.date) { s.date.format(dayFormatter) }
    val monthStr = remember(s.date) { s.date.format(monthFormatter).uppercase() }

    val totalSets = remember(item.blocks) { item.blocks.sumOf { it.sets.size } }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Collapsed Hero Summary Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Compact Date Box
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            monthStr,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            dayStr,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                // Title & Movement Summary
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            s.title.ifBlank { "Workout Session" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (cycleName != null) {
                            Text(
                                "· $cycleName",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                    }

                    if (!routineBadgeLabel.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                        ) {
                            Text(
                                text = "Routine: $routineBadgeLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // Session timing badge (omitted for untimed sessions)
                    SessionTimingChip(session = s)

                    // Summary chips / text of movements
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        item.blocks.sortedBy { it.block.position }.forEach { bws ->
                            val blockEx = bws.block.mainExerciseId?.let { exercisesById[it] }
                            val title = bws.block.name.ifBlank { blockEx?.name ?: bws.block.mainExerciseId?.let { exerciseNames[it] } ?: "Block" }
                            val blockUnit = blockEx?.unit?.ifBlank { weightUnit } ?: weightUnit
                            val hasBwSnap = bws.sets.any { it.bodyWeightKgSnapshot != null }
                            val effectiveUnit = if (hasBwSnap) weightUnit else blockUnit
                            val workingWeights = bws.sets
                                .filter { !it.isWarmup && !it.isFailed && it.bandMode != com.fractanomics.crosstraining.data.model.BandModifierMode.ASSIST }
                                .mapNotNull { st ->
                                    val eff = com.fractanomics.crosstraining.data.analytics.BodyweightLoadAnalytics
                                        .computeEffectiveLoad(st, effectiveUnit)?.toDouble()
                                    (eff ?: st.weight)?.takeIf { w -> w > 0.0 }
                                }
                            val isWeightedBlock = (RelativeStrengthAnalytics.isWeightedUnit(effectiveUnit) || hasBwSnap) && workingWeights.isNotEmpty()
                            val weightStr = if (isWeightedBlock) {
                                val topW = workingWeights.max()
                                val bwSnap = bws.sets.firstOrNull { it.bodyWeightKgSnapshot != null }?.bodyWeightKgSnapshot
                                val topPct = if (bwSnap != null) {
                                    RelativeStrengthAnalytics.calculateBodyweightExercisePercentBw(topW, bwSnap, effectiveUnit)
                                } else {
                                    RelativeStrengthAnalytics.calculatePercentBw(topW, effectiveUnit, resolvedBw)
                                }
                                val pctText = RelativeStrengthAnalytics.formatPercentBw(topPct, bwSnap == null && resolvedBw.isEstimated)
                                " (${topW.trimmed()} $effectiveUnit · $pctText)"
                            } else {
                                val maxWeight = bws.sets.mapNotNull { it.weight ?: it.metricValue }.maxOrNull()
                                if (maxWeight != null && maxWeight > 0.0) " (${maxWeight.trimmed()}kg)" else ""
                            }
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.padding(vertical = 2.dp)
                            ) {
                                Text(
                                    "$title$weightStr",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = "Edit ${s.title.ifBlank { "Workout Session" }}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                // Expand indicator
                IconButton(
                    onClick = { isExpanded = !isExpanded },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = "Toggle Details",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Expanded Details
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    HistorySessionTimingBreakdownCard(session = s)

                    val hasWeightedBlock = remember(item.blocks, exercisesById, weightUnit) {
                        item.blocks.any { bws ->
                            val ex = bws.block.mainExerciseId?.let { exercisesById[it] }
                            val u = ex?.unit?.ifBlank { weightUnit } ?: weightUnit
                            RelativeStrengthAnalytics.isWeightedUnit(u) &&
                                bws.sets.any { !it.isWarmup && !it.isFailed && (it.weight ?: 0.0) > 0.0 }
                        }
                    }
                    if (hasWeightedBlock) {
                        Text(
                            text = RelativeStrengthAnalytics.formatBodyWeightAnchor(resolvedBw, weightUnit),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    val historyItems = remember(item.blocks) {
                        groupHistoryBlocks(item.blocks.sortedBy { it.block.position })
                    }
                    var prevSection: String? = null
                    historyItems.forEach { hItem ->
                        val currentSection = when (hItem) {
                            is HistoryBlockItem.Standalone -> hItem.blockWithSets.block.section.trim()
                            is HistoryBlockItem.SubBlockGroup -> hItem.items.first().second.block.section.trim()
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

                        when (hItem) {
                            is HistoryBlockItem.Standalone -> {
                                HistoryBlockCard(
                                    idx = hItem.index,
                                    bws = hItem.blockWithSets,
                                    exerciseNames = exerciseNames,
                                    exercisesById = exercisesById,
                                    resolvedBw = resolvedBw,
                                    weightUnit = weightUnit,
                                    onClick = { onEditBlock(hItem.blockWithSets.block.id) }
                                )
                            }
                            is HistoryBlockItem.SubBlockGroup -> {
                                OutlinedCard(
                                    modifier = Modifier.fillMaxWidth(),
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
                                                    text = hItem.subBlockName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                if (hItem.format.isNotBlank()) {
                                                    Surface(
                                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                                        shape = RoundedCornerShape(6.dp)
                                                    ) {
                                                        Text(
                                                            text = hItem.format,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }

                                                val rounds = hItem.totalRounds
                                                Surface(
                                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = "$rounds ${if (rounds == 1) "Round" else "Rounds"}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }

                                        // Child blocks inside sub-block container
                                        hItem.items.forEach { (childIdx, childBws) ->
                                            HistoryBlockCard(
                                                idx = childIdx,
                                                bws = childBws,
                                                exerciseNames = exerciseNames,
                                                exercisesById = exercisesById,
                                                resolvedBw = resolvedBw,
                                                weightUnit = weightUnit,
                                                onClick = { onEditBlock(childBws.block.id) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (s.notes.isNotBlank()) {
                        Text(
                            "Notes: ${s.notes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Action Buttons Footer
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onEdit, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit")
                        }
                        TextButton(onClick = onCopy, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy Today")
                        }
                        TextButton(onClick = onDelete, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(4.dp))
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryBlockCard(
    idx: Int,
    bws: BlockWithSets,
    exerciseNames: Map<Long, String>,
    exercisesById: Map<Long, Exercise>,
    resolvedBw: ResolvedBodyWeight = ResolvedBodyWeight(BodyWeightMatchKind.UNAVAILABLE, null, null, null),
    weightUnit: String = "kg",
    onClick: () -> Unit = {}
) {
    val b = bws.block
    val blockEx = b.mainExerciseId?.let { exercisesById[it] }
    val title = b.name.ifBlank { blockEx?.name ?: b.mainExerciseId?.let { exerciseNames[it] } ?: "Block ${idx + 1}" }
    val blockUnit = blockEx?.unit?.ifBlank { weightUnit } ?: weightUnit
    val hasBwSnap = bws.sets.any { it.bodyWeightKgSnapshot != null }
    val effectiveUnit = if (hasBwSnap) weightUnit else blockUnit
    val workingWeightedSets = remember(bws.sets, effectiveUnit, hasBwSnap) {
        if (RelativeStrengthAnalytics.isWeightedUnit(effectiveUnit) || hasBwSnap) {
            bws.sets.filter { st ->
                if (st.isWarmup || st.isFailed || st.bandMode == com.fractanomics.crosstraining.data.model.BandModifierMode.ASSIST) {
                    false
                } else {
                    val eff = com.fractanomics.crosstraining.data.analytics.BodyweightLoadAnalytics
                        .computeEffectiveLoad(st, effectiveUnit)?.toDouble()
                    (eff ?: st.weight ?: 0.0) > 0.0
                }
            }
        } else {
            emptyList()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
            .clickable(onClickLabel = "Edit $title", onClick = onClick)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (b.kind != BlockKind.STRENGTH) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        b.kind.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Icon(
                Icons.Filled.Edit,
                contentDescription = null,
                modifier = Modifier.padding(start = 8.dp).size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (b.description.isNotBlank()) {
            Text(b.description, style = MaterialTheme.typography.bodySmall)
        }

        // Sets Grid (BW + band readouts with non-color ↓/↑ markers; untouched legacy unchanged)
        if (bws.sets.isNotEmpty()) {
            val isDark = isAppDarkTheme()
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                bws.sets.sortedBy { it.position }.forEachIndexed { setIdx, st ->
                    val setLabelNum = st.groupIndex?.takeIf { it > 0 } ?: (setIdx + 1)
                    val meta = com.fractanomics.crosstraining.util.SetSetupCodec.decodeSetMeta(st.notes)
                    val subSuffix = meta?.subKind?.let { sk ->
                        val si = meta.subIndex?.let { "$it" }.orEmpty()
                        ".$sk$si"
                    }.orEmpty()
                    val roleTag = when {
                        meta != null && meta.subKind == null && meta.role != com.fractanomics.crosstraining.data.model.SetRole.WORKING ->
                            " [${meta.unknownRoleToken ?: meta.role.shortTag}]"
                        else -> ""
                    }
                    val effortTag = when {
                        meta?.beyondFailure == true -> " @Fail+"
                        meta?.isMuscularFailure == true -> " @Fail"
                        meta?.rir != null -> " RIR ${com.fractanomics.crosstraining.util.SetSetupSummaryFormatter.formatNum(meta.rir)}"
                        else -> ""
                    }
                    val isWarmupOrFeeder = st.isWarmup || meta?.role?.isWarmupOrFeeder == true
                    val isAssisted = st.bandMode == com.fractanomics.crosstraining.data.model.BandModifierMode.ASSIST
                    val isResisted = st.bandMode == com.fractanomics.crosstraining.data.model.BandModifierMode.RESIST
                    val readout = com.fractanomics.crosstraining.data.analytics.BodyweightLoadAnalytics
                        .formatHistorySetReadout(st, weightUnit, b.notes, blockEx)
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = when {
                            st.isFailed -> MaterialTheme.colorScheme.errorContainer
                            isWarmupOrFeeder -> if (isDark) OchreContainerDark else OchreContainerLight
                            isAssisted -> MaterialTheme.colorScheme.tertiaryContainer
                            isResisted -> MaterialTheme.colorScheme.primaryContainer
                            meta?.isSubBout == true -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.surface
                        },
                        modifier = Modifier.padding(vertical = 2.dp)
                    ) {
                        Text(
                            "#${setLabelNum}${subSuffix}${roleTag}: $readout$effortTag",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            color = when {
                                st.isFailed -> MaterialTheme.colorScheme.onErrorContainer
                                isWarmupOrFeeder -> if (isDark) OchreOnContainerDark else OchreOnContainerLight
                                isAssisted -> MaterialTheme.colorScheme.onTertiaryContainer
                                isResisted -> MaterialTheme.colorScheme.onPrimaryContainer
                                meta?.isSubBout == true -> MaterialTheme.colorScheme.onSecondaryContainer
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }

        if (workingWeightedSets.isNotEmpty()) {
            val weights = workingWeightedSets.map { st ->
                com.fractanomics.crosstraining.data.analytics.BodyweightLoadAnalytics
                    .computeEffectiveLoad(st, effectiveUnit)?.toDouble() ?: (st.weight ?: 0.0)
            }
            val topWeight = weights.max()
            val avgWeight = weights.average()
            val totalVol = workingWeightedSets.zip(weights).sumOf { (st, w) -> w * st.reps.coerceAtLeast(1) }
            val bwSnap = workingWeightedSets.firstOrNull { it.bodyWeightKgSnapshot != null }?.bodyWeightKgSnapshot
            val topPct = if (bwSnap != null) {
                RelativeStrengthAnalytics.calculateBodyweightExercisePercentBw(topWeight, bwSnap, effectiveUnit)
            } else {
                RelativeStrengthAnalytics.calculatePercentBw(topWeight, effectiveUnit, resolvedBw)
            }
            val avgPct = if (bwSnap != null) {
                RelativeStrengthAnalytics.calculateBodyweightExercisePercentBw(avgWeight, bwSnap, effectiveUnit)
            } else {
                RelativeStrengthAnalytics.calculatePercentBw(avgWeight, effectiveUnit, resolvedBw)
            }
            val volPct = if (bwSnap != null) {
                RelativeStrengthAnalytics.calculateBodyweightExercisePercentBw(totalVol, bwSnap, effectiveUnit)
            } else {
                RelativeStrengthAnalytics.calculatePercentBw(totalVol, effectiveUnit, resolvedBw)
            }
            val estFlag = bwSnap == null && resolvedBw.isEstimated
            val summaryText = listOf(
                "Top ${topWeight.trimmed()} $effectiveUnit (${RelativeStrengthAnalytics.formatPercentBw(topPct, estFlag)})",
                "Avg ${avgWeight.trimmed()} $effectiveUnit (${RelativeStrengthAnalytics.formatPercentBw(avgPct, estFlag)})",
                "Vol ${totalVol.trimmed()} $effectiveUnit (${RelativeStrengthAnalytics.formatPercentBw(volPct, estFlag)})"
            ).joinToString(" · ")
            fun talkBackPct(pct: Double?): String = when {
                pct == null || !pct.isFinite() -> "no body weight recorded"
                bwSnap != null -> "${String.format(Locale.US, "%.1f", pct).removeSuffix(".0")} percent body weight"
                else -> RelativeStrengthAnalytics.formatTalkBackPercentBw(pct, resolvedBw)
            }
            val summaryTalkBack = listOf(
                "Top ${topWeight.trimmed()} $effectiveUnit, ${talkBackPct(topPct)}",
                "average ${avgWeight.trimmed()} $effectiveUnit, ${talkBackPct(avgPct)}",
                "volume ${totalVol.trimmed()} $effectiveUnit, ${talkBackPct(volPct)}"
            ).joinToString("; ")
            Text(
                text = summaryText,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription = summaryTalkBack
                }
            )
        }

        // Metcon Result
        val result = listOfNotNull(
            b.resultText.ifBlank { null },
            b.resultValue?.let { "= ${it.trimmed()}" }
        ).joinToString(" ")
        if (result.isNotBlank()) {
            Text(
                "Score: $result",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
