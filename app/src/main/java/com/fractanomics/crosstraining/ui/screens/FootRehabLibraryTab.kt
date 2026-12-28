package com.fractanomics.crosstraining.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FilterListOff
import androidx.compose.material.icons.outlined.Healing
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fractanomics.crosstraining.data.FootRehabCatalog
import com.fractanomics.crosstraining.data.FootRehabEquipment
import com.fractanomics.crosstraining.data.FootRehabFocus
import com.fractanomics.crosstraining.data.FootRehabIntent
import com.fractanomics.crosstraining.data.FootRehabMetadata
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.IsometricLog
import com.fractanomics.crosstraining.ui.components.ExerciseIllustrationThumbnail
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Badge visual styling resolved from [MaterialTheme.colorScheme] so all 4 themes stay WCAG-compliant. */
internal data class FootRehabIntentBadgeColors(
    val container: Color,
    val content: Color,
    val icon: ImageVector,
    val label: String
)

@Composable
internal fun footRehabIntentBadgeColors(intent: FootRehabIntent): FootRehabIntentBadgeColors {
    val cs = MaterialTheme.colorScheme
    return when (intent) {
        FootRehabIntent.REHAB -> FootRehabIntentBadgeColors(
            container = cs.tertiaryContainer,
            content = cs.onTertiaryContainer,
            icon = Icons.Outlined.Healing,
            label = intent.label
        )
        FootRehabIntent.STRENGTH -> FootRehabIntentBadgeColors(
            container = cs.primaryContainer,
            content = cs.onPrimaryContainer,
            icon = Icons.Outlined.Bolt,
            label = intent.label
        )
        FootRehabIntent.MOBILITY -> FootRehabIntentBadgeColors(
            container = cs.secondaryContainer,
            content = cs.onSecondaryContainer,
            icon = Icons.Outlined.SelfImprovement,
            label = intent.label
        )
    }
}

@Composable
internal fun FootRehabIntentBadge(intent: FootRehabIntent, modifier: Modifier = Modifier) {
    val style = footRehabIntentBadgeColors(intent)
    Surface(
        modifier = modifier,
        color = style.container,
        contentColor = style.content,
        shape = RoundedCornerShape(6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = style.icon,
                contentDescription = null,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = style.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Pure filter helper for the Foot Strength Library tab (unit-testable). */
internal fun filterFootRehabExercises(
    exercises: List<Exercise>,
    searchQuery: String,
    focusFilter: FootRehabFocus?,
    intentFilter: FootRehabIntent?,
    equipmentFilter: FootRehabEquipment?
): List<Pair<Exercise, FootRehabMetadata>> {
    val needle = searchQuery.trim().lowercase()
    return exercises
        .map { ex -> ex to FootRehabCatalog.resolveMetadata(ex) }
        .filter { (_, meta) -> focusFilter == null || meta.focus == focusFilter }
        .filter { (_, meta) -> intentFilter == null || meta.intent == intentFilter }
        .filter { (_, meta) -> equipmentFilter == null || meta.equipment == equipmentFilter }
        .filter { (ex, meta) ->
            if (needle.isEmpty()) true
            else {
                ex.name.lowercase().contains(needle) ||
                    meta.focus.label.lowercase().contains(needle) ||
                    meta.intent.label.lowercase().contains(needle) ||
                    meta.equipment.label.lowercase().contains(needle) ||
                    meta.cueText.lowercase().contains(needle)
            }
        }
}

/**
 * Pure grouping helper for the Foot Strength Library tab (unit-testable).
 * Orders groups canonically (Rehab, Strength, Mobility) and omits empty groups.
 */
internal fun groupFootRehabByIntent(
    items: List<Pair<Exercise, FootRehabMetadata>>
): List<Pair<FootRehabIntent, List<Pair<Exercise, FootRehabMetadata>>>> =
    FootRehabIntent.entries.mapNotNull { intent ->
        val group = items.filter { (_, meta) -> meta.intent == intent }
        if (group.isEmpty()) null else intent to group
    }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FootRehabLibraryTab(
    exercises: List<Exercise>,
    footRehabLogs: List<IsometricLog>,
    onExerciseClick: (Exercise) -> Unit,
    onQuickLog: (Exercise) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val fontScale = LocalDensity.current.fontScale
    val stackActions = shouldStackCompactActions(fontScale)

    var searchQuery by remember { mutableStateOf("") }
    var selectedFocus by remember { mutableStateOf<FootRehabFocus?>(null) }
    var selectedIntent by remember { mutableStateOf<FootRehabIntent?>(null) }
    var selectedEquipment by remember { mutableStateOf<FootRehabEquipment?>(null) }
    var showFilterSheet by remember { mutableStateOf(false) }

    val activeSecondaryFilterCount = listOfNotNull(selectedFocus, selectedEquipment).size

    val zoneId = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zoneId) }
    val todayCountsByExerciseId = remember(footRehabLogs, today) {
        footRehabLogs
            .filter { log ->
                log.deletedAtMillis == null &&
                    Instant.ofEpochMilli(log.completedAtMillis).atZone(zoneId).toLocalDate() == today
            }
            .groupingBy { it.exerciseId }
            .eachCount()
    }

    val baseFiltered = remember(exercises, searchQuery, selectedFocus, selectedEquipment) {
        filterFootRehabExercises(
            exercises = exercises,
            searchQuery = searchQuery,
            focusFilter = selectedFocus,
            intentFilter = null,
            equipmentFilter = selectedEquipment
        )
    }

    val intentCounts = remember(baseFiltered) {
        baseFiltered.groupingBy { (_, meta) -> meta.intent }.eachCount()
    }

    val filtered = remember(baseFiltered, selectedIntent) {
        if (selectedIntent == null) baseFiltered
        else baseFiltered.filter { (_, meta) -> meta.intent == selectedIntent }
    }

    val grouped = remember(filtered) { groupFootRehabByIntent(filtered) }

    fun resetFilters() {
        searchQuery = ""
        selectedFocus = null
        selectedIntent = null
        selectedEquipment = null
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search foot, arch, ankle, or mobility drills...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item(key = "filters_btn") {
                    FilterChip(
                        selected = activeSecondaryFilterCount > 0,
                        onClick = { showFilterSheet = true },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.FilterList,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (activeSecondaryFilterCount > 0) "Filters ($activeSecondaryFilterCount)"
                                else "Filters",
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
                            )
                        }
                    )
                }
                item(key = "intent_all") {
                    FilterChip(
                        selected = selectedIntent == null,
                        onClick = { selectedIntent = null },
                        label = {
                            Text(
                                text = "All (${baseFiltered.size})",
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
                            )
                        }
                    )
                }
                items(FootRehabIntent.entries, key = { it.name }) { intent ->
                    val style = footRehabIntentBadgeColors(intent)
                    val count = intentCounts[intent] ?: 0
                    FilterChip(
                        selected = selectedIntent == intent,
                        onClick = { selectedIntent = if (selectedIntent == intent) null else intent },
                        leadingIcon = {
                            Icon(
                                imageVector = style.icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = "${intent.label} ($count)",
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
                            )
                        }
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FilterListOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "No foot strength exercises match these filters.",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Button(onClick = { resetFilters() }) {
                        Text("Reset Filters")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (selectedIntent == null) {
                    grouped.forEachIndexed { groupIdx, (intent, groupItems) ->
                        item(key = "section_${intent.name}") {
                            FootStrengthIntentSectionHeader(
                                intent = intent,
                                count = groupItems.size,
                                modifier = Modifier.padding(top = if (groupIdx == 0) 2.dp else 10.dp, bottom = 2.dp)
                            )
                        }
                        items(groupItems, key = { (ex, _) -> ex.id }) { (exercise, meta) ->
                            val todayCount = todayCountsByExerciseId[exercise.id] ?: 0
                            FootRehabExerciseListItem(
                                exercise = exercise,
                                meta = meta,
                                todayCount = todayCount,
                                stackActions = stackActions,
                                onClick = { onExerciseClick(exercise) },
                                onQuickLog = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onQuickLog(exercise)
                                }
                            )
                        }
                    }
                } else {
                    items(filtered, key = { (ex, _) -> ex.id }) { (exercise, meta) ->
                        val todayCount = todayCountsByExerciseId[exercise.id] ?: 0
                        FootRehabExerciseListItem(
                            exercise = exercise,
                            meta = meta,
                            todayCount = todayCount,
                            stackActions = stackActions,
                            onClick = { onExerciseClick(exercise) },
                            onQuickLog = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onQuickLog(exercise)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Filter Foot Strength",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )

                FootRehabFilterGroupSection(title = "Focus Area") {
                    FootRehabFocus.entries.forEach { focus ->
                        FilterChip(
                            selected = selectedFocus == focus,
                            onClick = { selectedFocus = if (selectedFocus == focus) null else focus },
                            label = { Text(focus.label) }
                        )
                    }
                }

                FootRehabFilterGroupSection(title = "Equipment") {
                    FootRehabEquipment.entries.forEach { eq ->
                        FilterChip(
                            selected = selectedEquipment == eq,
                            onClick = { selectedEquipment = if (selectedEquipment == eq) null else eq },
                            label = { Text(eq.label) }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { resetFilters() }) {
                        Text("Clear All")
                    }
                    Button(onClick = { showFilterSheet = false }) {
                        Text("Show ${filtered.size} Exercises")
                    }
                }
            }
        }
    }
}

@Composable
private fun FootStrengthIntentSectionHeader(
    intent: FootRehabIntent,
    count: Int,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val style = footRehabIntentBadgeColors(intent)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                heading()
                contentDescription = "${intent.label}, $count ${if (count == 1) "exercise" else "exercises"}"
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = style.container,
                contentColor = style.content,
                shape = RoundedCornerShape(6.dp)
            ) {
                Icon(
                    imageVector = style.icon,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(5.dp)
                        .size(15.dp)
                )
            }
            Text(
                text = intent.label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface
            )
        }
        Surface(
            color = cs.surfaceContainerHigh,
            contentColor = cs.onSurfaceVariant,
            shape = RoundedCornerShape(6.dp)
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FootRehabFilterGroupSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun FootRehabExerciseListItem(
    exercise: Exercise,
    meta: FootRehabMetadata,
    todayCount: Int,
    stackActions: Boolean,
    onClick: () -> Unit,
    onQuickLog: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val rowA11y = buildString {
        append(exercise.name)
        append(", ").append(meta.intent.label)
        append(", ").append(meta.focus.label)
        append(", ").append(meta.equipment.label)
        append(", ").append(meta.prescriptionLabel)
        if (todayCount > 0) append(", logged $todayCount times today")
        append(". Double-tap for cues and history.")
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = cs.surfaceContainer,
        border = BorderStroke(1.dp, cs.outlineVariant)
    ) {
        if (stackActions) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClick)
                    .semantics(mergeDescendants = true) { contentDescription = rowA11y }
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FootRehabRowInfoBlock(exercise, meta, todayCount)
                Button(
                    onClick = onQuickLog,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Quick log ${exercise.name}" }
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Log")
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onClick)
                        .semantics(mergeDescendants = true) { contentDescription = rowA11y }
                ) {
                    FootRehabRowInfoBlock(exercise, meta, todayCount)
                }
                Button(
                    onClick = onQuickLog,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Quick log ${exercise.name}" }
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Log", maxLines = 1)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FootRehabRowInfoBlock(
    exercise: Exercise,
    meta: FootRehabMetadata,
    todayCount: Int
) {
    val cs = MaterialTheme.colorScheme
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        ExerciseIllustrationThumbnail(
            exercise = exercise,
            size = 58.dp,
            cornerRadius = 10.dp
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = exercise.name,
                style = MaterialTheme.typography.titleMedium,
                color = cs.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FootRehabIntentBadge(intent = meta.intent)
                if (todayCount > 0) {
                    Surface(
                        color = cs.surfaceContainerHigh,
                        contentColor = cs.primary,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Today ($todayCount×)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
            Text(
                text = "${meta.focus.label} · ${meta.equipment.label}",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = meta.formattedInlineCue,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = cs.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
