package com.fractanomics.crosstraining.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.data.model.SessionWithBlocks
import com.fractanomics.crosstraining.ui.theme.OchreContainerDark
import com.fractanomics.crosstraining.ui.theme.OchreContainerLight
import com.fractanomics.crosstraining.ui.theme.OchreOnContainerDark
import com.fractanomics.crosstraining.ui.theme.OchreOnContainerLight
import com.fractanomics.crosstraining.ui.theme.isAppDarkTheme
import com.fractanomics.crosstraining.ui.trimmed
import com.fractanomics.crosstraining.util.AvailableBlock
import com.fractanomics.crosstraining.util.AvailableBlockCodec
import com.fractanomics.crosstraining.util.DailyRoutine
import com.fractanomics.crosstraining.util.DailyRoutineAlternative
import com.fractanomics.crosstraining.util.DailyRoutineCodec
import com.fractanomics.crosstraining.util.DailyRoutineItem
import com.fractanomics.crosstraining.util.DailyRoutineItemType
import com.fractanomics.crosstraining.util.ExerciseTargetMetric

internal sealed interface SwapOptionSelection {
    data object RevertToPrimary : SwapOptionSelection
    data class ConfiguredAlternative(
        val altIndex: Int,
        val alternative: DailyRoutineAlternative
    ) : SwapOptionSelection

    data class AdHocExercise(
        val exercise: Exercise,
        val note: String,
        val saveAsAlternative: Boolean
    ) : SwapOptionSelection

    data class AdHocBlock(
        val block: AvailableBlock,
        val saveAsAlternative: Boolean
    ) : SwapOptionSelection
}

internal fun computeRoutineScopedOptionLastSummary(
    isBlock: Boolean,
    block: AvailableBlock?,
    blockTitle: String,
    exercise: Exercise?,
    exerciseId: Long,
    exerciseName: String,
    originRoutine: DailyRoutine?,
    sessions: List<SessionWithBlocks>,
    allExercises: List<Exercise>,
    weightUnit: String,
    excludeSessionId: Long? = null,
    occurrenceIndex: Int = 0,
    totalOccurrences: Int = 1
): String {
    val noLogsMessage = if (originRoutine != null) {
        "No logs in this routine yet"
    } else {
        "No logs yet"
    }
    if (isBlock) {
        val lookupBlock = block ?: AvailableBlock(
            id = 0L,
            title = blockTitle,
            instructions = "",
            exercises = emptyList(),
            trackedPrs = emptyList()
        )
        val blockPredicate: ((SessionWithBlocks, com.fractanomics.crosstraining.data.model.BlockWithSets) -> Boolean)? =
            originRoutine?.let { filter ->
                { sw, bws ->
                    val hasExplicit = sw.blocks.any { it.block.dailyRoutineId != null }
                    DailyRoutineCodec.blockBelongsToDailyRoutine(sw.session, bws.block, filter, hasExplicit)
                }
            }
        val summary = AvailableBlockCodec.resolveLastBlockSession(
            block = lookupBlock,
            sessions = sessions,
            exercises = allExercises,
            weightUnit = weightUnit,
            excludeSessionId = excludeSessionId,
            blockPredicate = blockPredicate,
            occurrenceIndex = occurrenceIndex,
            totalOccurrences = totalOccurrences
        ) ?: return noLogsMessage
        return if (summary.setWeightsSummary.isNotBlank()) {
            "Last: ${summary.setWeightsSummary} (${summary.dateFormatted})"
        } else {
            "Last logged: ${summary.dateFormatted}"
        }
    }

    val lookupExercise = exercise ?: Exercise(id = exerciseId, name = exerciseName)
    val summary = DailyRoutineCodec.resolveLastExerciseSession(
        exercise = lookupExercise,
        sessions = sessions,
        weightUnit = weightUnit,
        excludeSessionId = excludeSessionId,
        routineFilter = originRoutine,
        occurrenceIndex = occurrenceIndex,
        totalOccurrences = totalOccurrences
    ) ?: return noLogsMessage

    if (summary.setWeightsSummary.isNotBlank()) {
        return "Last: ${summary.setWeightsSummary} (${summary.dateFormatted})"
    }
    val positiveMetrics = summary.metricValues.filterNotNull().filter { it > 0.0 }
    if (positiveMetrics.isNotEmpty()) {
        val unitLabel = when (summary.loggedMetric) {
            ExerciseTargetMetric.CALORIES -> " Cal"
            ExerciseTargetMetric.TIME_SECONDS -> " s"
            ExerciseTargetMetric.METERS -> " m"
            else -> ""
        }
        val metricLine = positiveMetrics.joinToString(" · ") { "${it.trimmed()}$unitLabel" }
        return "Last: $metricLine (${summary.dateFormatted})"
    }
    if (summary.reps.any { it > 1 }) {
        val repsLine = summary.reps.joinToString(" · ")
        return "Last: $repsLine reps (${summary.dateFormatted})"
    }
    return "Last logged: ${summary.dateFormatted}"
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun SwapRoutineOptionSheet(
    blockState: LoadedAvailableBlockState,
    originRoutine: DailyRoutine?,
    availableBlocks: List<AvailableBlock>,
    exercises: List<Exercise>,
    sessions: List<SessionWithBlocks>,
    weightUnit: String,
    editingSessionId: Long?,
    onCreateExercise: (name: String, onCreated: (Exercise) -> Unit) -> Unit,
    onToggleActiveSaveAsAlternative: (Boolean) -> Unit,
    onSelectOption: (SwapOptionSelection) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDark = isAppDarkTheme()
    val ochreBg = if (isDark) OchreContainerDark else OchreContainerLight
    val ochreFg = if (isDark) OchreOnContainerDark else OchreOnContainerLight

    val sourceItem = blockState.sourceRoutineItem
    val currentTitle = if (blockState.itemKind == SessionItemKind.EXERCISE) {
        blockState.exerciseSections.firstOrNull()?.exerciseName
            ?.ifBlank { blockState.block.title }
            ?: blockState.block.title.ifBlank { "Exercise" }
    } else {
        blockState.block.title.ifBlank { "Complex" }
    }
    val primaryTitle = when (sourceItem) {
        is DailyRoutineItem.BlockRef -> sourceItem.blockTitle
        is DailyRoutineItem.StandaloneExercise -> sourceItem.exerciseName
        null -> blockState.swappedFromTitle ?: currentTitle
    }
    val activeKey = blockState.activeSwapOptionKey
    val isSwapped = activeKey != null
    val isActiveAdHoc = activeKey?.startsWith("adhoc:") == true
    val canStageAlternative = (blockState.originDailyRoutineId ?: originRoutine?.id) != null
    val routineNameLabel = blockState.originDailyRoutineTitle.ifBlank {
        originRoutine?.title.orEmpty()
    }.ifBlank { "Routine" }

    var libraryTabIsComplex by remember(blockState.uiKey) {
        mutableStateOf(blockState.itemKind == SessionItemKind.BLOCK)
    }
    var query by remember(blockState.uiKey) { mutableStateOf("") }
    var selectedCategory by remember(blockState.uiKey) { mutableStateOf<ExerciseCategory?>(null) }
    var adHocNote by remember(blockState.uiKey) { mutableStateOf("") }
    var saveAsAlternative by remember(blockState.uiKey, activeKey) { mutableStateOf(false) }
    var isCreating by remember { mutableStateOf(false) }

    val configuredIdentityKeys = remember(sourceItem) {
        buildSet {
            if (sourceItem != null) {
                add(DailyRoutineCodec.primaryIdentityKey(sourceItem))
                sourceItem.alternatives.forEach { add(DailyRoutineCodec.alternativeIdentityKey(it)) }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Swap Exercise / Complex",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Current: $currentTitle",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close swap picker")
                }
            }

            if (isSwapped) {
                Surface(
                    onClick = { onSelectOption(SwapOptionSelection.RevertToPrimary) },
                    shape = RoundedCornerShape(10.dp),
                    color = ochreBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            tint = ochreFg,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Revert to Primary ($primaryTitle)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = ochreFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (isActiveAdHoc && canStageAlternative) {
                OutlinedCard(
                    onClick = { onToggleActiveSaveAsAlternative(!blockState.saveAsAlternativeChecked) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = blockState.saveAsAlternativeChecked,
                            onCheckedChange = onToggleActiveSaveAsAlternative
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Save \"$currentTitle\" as alternative for \"$routineNameLabel\"",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (blockState.saveAsAlternativeChecked) {
                                    "Will add to routine & credit to \"$routineNameLabel\" on save"
                                } else {
                                    "Currently one-off ad-hoc (isolated from \"$routineNameLabel\" analytics)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (sourceItem != null) {
                    Text(
                        text = if (sourceItem.alternatives.isNotEmpty()) {
                            "Routine Options"
                        } else {
                            "Routine Primary"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    val primaryIsActive = activeKey == null
                    val primaryBadgeIsBlock = sourceItem is DailyRoutineItem.BlockRef
                    val primaryTargetLabel = when (sourceItem) {
                        is DailyRoutineItem.BlockRef -> {
                            val blkEx = sourceItem.resolvedBlock?.exercises.orEmpty()
                            if (sourceItem.hasConfiguredTargets && blkEx.isNotEmpty()) {
                                formatBlockRoutineTargetsSummary(
                                    setsCount = sourceItem.targetSetsCount ?: 4,
                                    exercises = blkEx,
                                    targetsById = sourceItem.exerciseTargets,
                                    targetsByName = sourceItem.exerciseTargetsByName
                                )
                            } else {
                                null
                            }
                        }

                        is DailyRoutineItem.StandaloneExercise -> {
                            if (sourceItem.hasConfiguredTarget && sourceItem.targetSpec != null) {
                                formatDailyRoutineTargetSummary(
                                    setsCount = sourceItem.targetSetsCount ?: 4,
                                    spec = sourceItem.targetSpec
                                )
                            } else {
                                null
                            }
                        }
                    }
                    val primaryLastSummary = remember(sourceItem, originRoutine, sessions, exercises, weightUnit, editingSessionId) {
                        when (sourceItem) {
                            is DailyRoutineItem.BlockRef -> computeRoutineScopedOptionLastSummary(
                                isBlock = true,
                                block = sourceItem.resolvedBlock
                                    ?: availableBlocks.firstOrNull { it.id == sourceItem.blockId || it.title.equals(sourceItem.blockTitle, ignoreCase = true) },
                                blockTitle = sourceItem.blockTitle,
                                exercise = null,
                                exerciseId = 0L,
                                exerciseName = "",
                                originRoutine = originRoutine,
                                sessions = sessions,
                                allExercises = exercises,
                                weightUnit = weightUnit,
                                excludeSessionId = editingSessionId,
                                occurrenceIndex = blockState.originSlotOccurrenceIndex,
                                totalOccurrences = blockState.originSlotTotalOccurrences
                            )

                            is DailyRoutineItem.StandaloneExercise -> computeRoutineScopedOptionLastSummary(
                                isBlock = false,
                                block = null,
                                blockTitle = "",
                                exercise = sourceItem.resolvedExercise
                                    ?: exercises.firstOrNull { it.id == sourceItem.exerciseId || it.name.equals(sourceItem.exerciseName, ignoreCase = true) },
                                exerciseId = sourceItem.exerciseId,
                                exerciseName = sourceItem.exerciseName,
                                originRoutine = originRoutine,
                                sessions = sessions,
                                allExercises = exercises,
                                weightUnit = weightUnit,
                                excludeSessionId = editingSessionId,
                                occurrenceIndex = blockState.originSlotOccurrenceIndex,
                                totalOccurrences = blockState.originSlotTotalOccurrences
                            )
                        }
                    }

                    SwapOptionOptionCard(
                        badgeLabel = if (primaryBadgeIsBlock) "COMPLEX" else "EXERCISE",
                        roleLabel = "PRIMARY",
                        title = primaryTitle,
                        targetSummary = primaryTargetLabel,
                        lastSummary = primaryLastSummary,
                        isActive = primaryIsActive,
                        onClick = {
                            if (primaryIsActive) onDismiss() else onSelectOption(SwapOptionSelection.RevertToPrimary)
                        }
                    )

                    sourceItem.alternatives.forEachIndexed { altIdx, alt ->
                        val altIdentity = DailyRoutineCodec.alternativeIdentityKey(alt)
                        val altOptionKey = "alt:$altIdentity"
                        val isAltActive = activeKey == altOptionKey
                        val isAltBlock = alt is DailyRoutineAlternative.BlockRef
                        val altTitle = when (alt) {
                            is DailyRoutineAlternative.BlockRef -> alt.blockTitle
                            is DailyRoutineAlternative.StandaloneExercise -> alt.exerciseName
                        }
                        val altTargetLabel = when (alt) {
                            is DailyRoutineAlternative.BlockRef -> {
                                val blkEx = (alt.resolvedBlock
                                    ?: availableBlocks.firstOrNull { it.id == alt.blockId || it.title.equals(alt.blockTitle, ignoreCase = true) })
                                    ?.exercises.orEmpty()
                                if (alt.hasConfiguredTargets && blkEx.isNotEmpty()) {
                                    formatBlockRoutineTargetsSummary(
                                        setsCount = alt.targetSetsCount ?: 4,
                                        exercises = blkEx,
                                        targetsById = alt.exerciseTargets,
                                        targetsByName = alt.exerciseTargetsByName
                                    )
                                } else {
                                    null
                                }
                            }

                            is DailyRoutineAlternative.StandaloneExercise -> {
                                val eff = DailyRoutineCodec.resolveEffectiveExerciseAlternativeTarget(sourceItem, alt)
                                val spec = eff.targetSpec
                                val sets = eff.setsCount
                                if (spec != null && sets != null) {
                                    val base = formatDailyRoutineTargetSummary(sets, spec)
                                    if (eff.isInherited) "Inherits primary: $base" else base
                                } else {
                                    null
                                }
                            }
                        }
                        val altLastSummary = remember(alt, originRoutine, sessions, exercises, availableBlocks, weightUnit, editingSessionId) {
                            when (alt) {
                                is DailyRoutineAlternative.BlockRef -> computeRoutineScopedOptionLastSummary(
                                    isBlock = true,
                                    block = alt.resolvedBlock
                                        ?: availableBlocks.firstOrNull { it.id == alt.blockId || it.title.equals(alt.blockTitle, ignoreCase = true) },
                                    blockTitle = alt.blockTitle,
                                    exercise = null,
                                    exerciseId = 0L,
                                    exerciseName = "",
                                    originRoutine = originRoutine,
                                    sessions = sessions,
                                    allExercises = exercises,
                                    weightUnit = weightUnit,
                                    excludeSessionId = editingSessionId,
                                    occurrenceIndex = blockState.originSlotOccurrenceIndex,
                                    totalOccurrences = blockState.originSlotTotalOccurrences
                                )

                                is DailyRoutineAlternative.StandaloneExercise -> computeRoutineScopedOptionLastSummary(
                                    isBlock = false,
                                    block = null,
                                    blockTitle = "",
                                    exercise = alt.resolvedExercise
                                        ?: exercises.firstOrNull { it.id == alt.exerciseId || it.name.equals(alt.exerciseName, ignoreCase = true) },
                                    exerciseId = alt.exerciseId,
                                    exerciseName = alt.exerciseName,
                                    originRoutine = originRoutine,
                                    sessions = sessions,
                                    allExercises = exercises,
                                    weightUnit = weightUnit,
                                    excludeSessionId = editingSessionId,
                                    occurrenceIndex = blockState.originSlotOccurrenceIndex,
                                    totalOccurrences = blockState.originSlotTotalOccurrences
                                )
                            }
                        }

                        SwapOptionOptionCard(
                            badgeLabel = if (isAltBlock) "COMPLEX" else "EXERCISE",
                            roleLabel = "ALT #${altIdx + 1}",
                            title = altTitle,
                            targetSummary = altTargetLabel,
                            lastSummary = altLastSummary,
                            isActive = isAltActive,
                            onClick = {
                                if (isAltActive) {
                                    onDismiss()
                                } else {
                                    onSelectOption(SwapOptionSelection.ConfiguredAlternative(altIdx, alt))
                                }
                            }
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }

                Text(
                    text = if (sourceItem != null) {
                        "Pick Another from Library (Ad-Hoc Swap)"
                    } else {
                        "Swap with Library Exercise / Complex"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                if (canStageAlternative) {
                    OutlinedCard(
                        onClick = { saveAsAlternative = !saveAsAlternative },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = saveAsAlternative,
                                onCheckedChange = { saveAsAlternative = it }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Save as alternative for \"$routineNameLabel\"",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Off = one-off swap today. Saved to routine when you save this workout.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !libraryTabIsComplex,
                        onClick = { libraryTabIsComplex = false },
                        label = { Text("Exercises") },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = libraryTabIsComplex,
                        onClick = { libraryTabIsComplex = true },
                        label = { Text("Complexes") },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    )
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = {
                        Text(
                            if (libraryTabIsComplex) "Search complexes..."
                            else "Search or type new exercise name..."
                        )
                    },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (!libraryTabIsComplex) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("All", maxLines = 1, softWrap = false) }
                        )
                        ExerciseCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                                label = { Text(cat.label, maxLines = 1, softWrap = false) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = adHocNote,
                        onValueChange = { adHocNote = it },
                        label = { Text("Note / cue (optional)") },
                        placeholder = { Text("e.g. Sub on cable stack") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    val filteredExercises = remember(exercises, query, selectedCategory) {
                        val q = query.trim().lowercase()
                        exercises
                            .asSequence()
                            .filter { selectedCategory == null || it.category == selectedCategory }
                            .filter { q.isEmpty() || it.name.lowercase().contains(q) }
                            .sortedWith(
                                compareByDescending<Exercise> { it.metricType == MetricType.WEIGHT }
                                    .thenBy { it.name.lowercase() }
                            )
                            .toList()
                    }
                    val exactMatch = remember(exercises, query) {
                        val clean = query.trim().lowercase()
                        clean.isNotEmpty() && exercises.any { it.name.trim().lowercase() == clean }
                    }

                    if (query.trim().isNotEmpty() && !exactMatch) {
                        OutlinedButton(
                            onClick = {
                                val trimmedName = query.trim()
                                if (trimmedName.isNotEmpty() && !isCreating) {
                                    isCreating = true
                                    onCreateExercise(trimmedName) { created ->
                                        isCreating = false
                                        onSelectOption(
                                            SwapOptionSelection.AdHocExercise(
                                                exercise = created,
                                                note = adHocNote.trim(),
                                                saveAsAlternative = saveAsAlternative
                                            )
                                        )
                                    }
                                }
                            },
                            enabled = !isCreating,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Create \"${query.trim()}\" & Swap")
                        }
                    }

                    if (filteredExercises.isEmpty()) {
                        Text(
                            text = if (exercises.isEmpty()) {
                                "No exercises yet — type a name above to create one."
                            } else {
                                "No exercises matching \"$query\"."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        filteredExercises.forEach { ex ->
                            val idKey = DailyRoutineCodec.slotOptionIdentityKey(
                                DailyRoutineItemType.EXERCISE,
                                ex.id,
                                ex.name
                            )
                            val alreadyInSlotOptions = idKey in configuredIdentityKeys
                            val currentExId = blockState.exerciseSections.firstOrNull()?.exerciseId
                                ?: blockState.block.exercises.firstOrNull()?.id
                                ?: 0L
                            val currentExName = (blockState.exerciseSections.firstOrNull()?.exerciseName
                                ?: blockState.block.title).trim()
                            val isCurrentNonRoutineExercise = sourceItem == null &&
                                blockState.itemKind == SessionItemKind.EXERCISE &&
                                ((currentExId > 0L && currentExId == ex.id) ||
                                    currentExName.equals(ex.name.trim(), ignoreCase = true))
                            val disabled = alreadyInSlotOptions || isCurrentNonRoutineExercise
                            OutlinedCard(
                                onClick = {
                                    if (!disabled) {
                                        onSelectOption(
                                            SwapOptionSelection.AdHocExercise(
                                                exercise = ex,
                                                note = adHocNote.trim(),
                                                saveAsAlternative = saveAsAlternative
                                            )
                                        )
                                    }
                                },
                                enabled = !disabled,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ex.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = when {
                                                alreadyInSlotOptions -> "${ex.category.label} · Listed in Routine Options above"
                                                isCurrentNonRoutineExercise -> "${ex.category.label} · Currently active"
                                                else -> "${ex.category.label} · ${ex.metricType.label}"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (!disabled) {
                                        Icon(
                                            Icons.Filled.SwapHoriz,
                                            contentDescription = "Swap to ${ex.name}",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val filteredBlocks = remember(availableBlocks, query) {
                        AvailableBlockCodec.filterAvailableBlocks(availableBlocks, query)
                    }
                    if (filteredBlocks.isEmpty()) {
                        Text(
                            text = if (availableBlocks.isEmpty()) {
                                "No saved complexes yet."
                            } else {
                                "No complexes matching \"$query\"."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        filteredBlocks.forEach { blk ->
                            val idKey = DailyRoutineCodec.slotOptionIdentityKey(
                                DailyRoutineItemType.BLOCK,
                                blk.id,
                                blk.title
                            )
                            val alreadyInSlotOptions = idKey in configuredIdentityKeys
                            val isCurrentNonRoutineBlock = sourceItem == null &&
                                blockState.itemKind == SessionItemKind.BLOCK &&
                                blockState.block.id == blk.id
                            val disabled = alreadyInSlotOptions || isCurrentNonRoutineBlock
                            OutlinedCard(
                                onClick = {
                                    if (!disabled) {
                                        onSelectOption(
                                            SwapOptionSelection.AdHocBlock(
                                                block = blk,
                                                saveAsAlternative = saveAsAlternative
                                            )
                                        )
                                    }
                                },
                                enabled = !disabled,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = blk.title,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium
                                        )
                                        val desc = when {
                                            alreadyInSlotOptions -> "Listed in Routine Options above"
                                            isCurrentNonRoutineBlock -> "Currently active"
                                            else -> blk.exercises.joinToString(", ") { it.name }
                                                .ifBlank { blk.instructions.lines().firstOrNull().orEmpty() }
                                        }
                                        if (desc.isNotBlank()) {
                                            Text(
                                                text = desc,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (!disabled) {
                                        Icon(
                                            Icons.Filled.SwapHoriz,
                                            contentDescription = "Swap to ${blk.title}",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SwapOptionOptionCard(
    badgeLabel: String,
    roleLabel: String,
    title: String,
    targetSummary: String?,
    lastSummary: String,
    isActive: Boolean,
    onClick: () -> Unit
) {
    val borderStroke = if (isActive) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }
    val containerColor = if (isActive) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    OutlinedCard(
        onClick = onClick,
        border = borderStroke,
        colors = CardDefaults.outlinedCardColors(containerColor = containerColor),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (badgeLabel == "COMPLEX") {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (badgeLabel == "COMPLEX") {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = roleLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (isActive) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Active",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (!targetSummary.isNullOrBlank()) {
                Text(
                    text = "Target: $targetSummary",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = lastSummary,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
