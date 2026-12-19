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
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fractanomics.crosstraining.data.IsometricCatalog
import com.fractanomics.crosstraining.data.IsometricEquipment
import com.fractanomics.crosstraining.data.IsometricMetadata
import com.fractanomics.crosstraining.data.IsometricPattern
import com.fractanomics.crosstraining.data.IsometricPurpose
import com.fractanomics.crosstraining.data.IsometricSubTarget
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.IsometricLog
import com.fractanomics.crosstraining.ui.components.ExerciseIllustrationThumbnail
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Badge visual styling resolved from [MaterialTheme.colorScheme] so all 4 themes stay WCAG-compliant. */
internal data class PurposeBadgeColors(
    val container: Color,
    val content: Color,
    val icon: ImageVector,
    val label: String
)

@Composable
internal fun purposeBadgeColors(purpose: IsometricPurpose): PurposeBadgeColors {
    val cs = MaterialTheme.colorScheme
    return when (purpose) {
        IsometricPurpose.TENDON_STRENGTH -> PurposeBadgeColors(
            container = cs.primaryContainer,
            content = cs.onPrimaryContainer,
            icon = Icons.Outlined.Bolt,
            label = purpose.label
        )
        IsometricPurpose.REHAB -> PurposeBadgeColors(
            container = cs.tertiaryContainer,
            content = cs.onTertiaryContainer,
            icon = Icons.Outlined.Healing,
            label = purpose.label
        )
        IsometricPurpose.BOTH -> PurposeBadgeColors(
            container = cs.secondaryContainer,
            content = cs.onSecondaryContainer,
            icon = Icons.Outlined.Shield,
            label = "Strength & Rehab"
        )
    }
}

@Composable
internal fun IsometricPurposeBadge(purpose: IsometricPurpose, modifier: Modifier = Modifier) {
    val style = purposeBadgeColors(purpose)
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

/** Pure filter helper for the Isometrics Library tab (unit-testable). */
internal fun filterIsometricExercises(
    exercises: List<Exercise>,
    searchQuery: String,
    patternFilter: IsometricPattern?,
    purposeFilter: IsometricPurpose?,
    subTargetFilter: IsometricSubTarget?,
    equipmentFilter: IsometricEquipment?
): List<Pair<Exercise, IsometricMetadata>> {
    val needle = searchQuery.trim().lowercase()
    return exercises
        .map { ex -> ex to IsometricCatalog.resolveMetadata(ex) }
        .filter { (_, meta) -> patternFilter == null || meta.pattern == patternFilter }
        .filter { (_, meta) -> purposeFilter == null || meta.purpose == purposeFilter }
        .filter { (_, meta) -> subTargetFilter == null || subTargetFilter in meta.subTargets }
        .filter { (_, meta) -> equipmentFilter == null || meta.equipment == equipmentFilter }
        .filter { (ex, meta) ->
            if (needle.isEmpty()) true
            else {
                ex.name.lowercase().contains(needle) ||
                    meta.pattern.label.lowercase().contains(needle) ||
                    meta.subTargetsLabel.lowercase().contains(needle) ||
                    meta.equipment.label.lowercase().contains(needle) ||
                    meta.purpose.label.lowercase().contains(needle)
            }
        }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun IsometricsLibraryTab(
    exercises: List<Exercise>,
    isometricLogs: List<IsometricLog>,
    onExerciseClick: (Exercise) -> Unit,
    onQuickLog: (Exercise) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val fontScale = LocalDensity.current.fontScale
    val stackActions = shouldStackCompactActions(fontScale)

    var searchQuery by remember { mutableStateOf("") }
    var selectedPattern by remember { mutableStateOf<IsometricPattern?>(null) }
    var selectedPurpose by remember { mutableStateOf<IsometricPurpose?>(null) }
    var selectedSubTarget by remember { mutableStateOf<IsometricSubTarget?>(null) }
    var selectedEquipment by remember { mutableStateOf<IsometricEquipment?>(null) }
    var showFilterSheet by remember { mutableStateOf(false) }

    val activeSecondaryFilterCount = listOfNotNull(
        selectedPurpose,
        selectedSubTarget,
        selectedEquipment
    ).size

    val zoneId = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zoneId) }
    val todayCountsByExerciseId = remember(isometricLogs, today) {
        isometricLogs
            .filter { log ->
                log.deletedAtMillis == null &&
                    Instant.ofEpochMilli(log.completedAtMillis).atZone(zoneId).toLocalDate() == today
            }
            .groupingBy { it.exerciseId }
            .eachCount()
    }

    val filtered = remember(
        exercises, searchQuery, selectedPattern, selectedPurpose, selectedSubTarget, selectedEquipment
    ) {
        filterIsometricExercises(
            exercises = exercises,
            searchQuery = searchQuery,
            patternFilter = selectedPattern,
            purposeFilter = selectedPurpose,
            subTargetFilter = selectedSubTarget,
            equipmentFilter = selectedEquipment
        )
    }

    fun resetFilters() {
        searchQuery = ""
        selectedPattern = null
        selectedPurpose = null
        selectedSubTarget = null
        selectedEquipment = null
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Search bar + Pattern strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search exercises, joints, or bands...") },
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
                                if (activeSecondaryFilterCount > 0) "Filters ($activeSecondaryFilterCount)"
                                else "Filters"
                            )
                        }
                    )
                }
                item(key = "pattern_all") {
                    FilterChip(
                        selected = selectedPattern == null,
                        onClick = { selectedPattern = null },
                        label = { Text("All") }
                    )
                }
                items(IsometricPattern.entries, key = { it.name }) { pattern ->
                    FilterChip(
                        selected = selectedPattern == pattern,
                        onClick = { selectedPattern = if (selectedPattern == pattern) null else pattern },
                        label = { Text(pattern.label) }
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
                        text = "No isometric exercises match these filters.",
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
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 96.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { (ex, _) -> ex.id }) { (exercise, meta) ->
                    val todayCount = todayCountsByExerciseId[exercise.id] ?: 0
                    IsometricExerciseListItem(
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
                    text = "Filter Isometrics",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )

                FilterGroupSection(title = "Purpose") {
                    IsometricPurpose.entries.forEach { purpose ->
                        FilterChip(
                            selected = selectedPurpose == purpose,
                            onClick = { selectedPurpose = if (selectedPurpose == purpose) null else purpose },
                            label = { Text(purpose.label) }
                        )
                    }
                }

                FilterGroupSection(title = "Sub-Target") {
                    IsometricSubTarget.entries.forEach { sub ->
                        FilterChip(
                            selected = selectedSubTarget == sub,
                            onClick = { selectedSubTarget = if (selectedSubTarget == sub) null else sub },
                            label = { Text(sub.label) }
                        )
                    }
                }

                FilterGroupSection(title = "Equipment") {
                    IsometricEquipment.entries.forEach { eq ->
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterGroupSection(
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IsometricExerciseListItem(
    exercise: Exercise,
    meta: IsometricMetadata,
    todayCount: Int,
    stackActions: Boolean,
    onClick: () -> Unit,
    onQuickLog: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val rowA11y = buildString {
        append(exercise.name)
        append(", ").append(meta.purpose.label)
        append(", ").append(meta.pattern.label)
        append(", ").append(meta.equipment.label)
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
                IsometricRowInfoBlock(exercise, meta, todayCount)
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
                    IsometricRowInfoBlock(exercise, meta, todayCount)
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
private fun IsometricRowInfoBlock(
    exercise: Exercise,
    meta: IsometricMetadata,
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
                IsometricPurposeBadge(purpose = meta.purpose)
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
            val subtitleParts = buildList {
                add(meta.pattern.label)
                if (meta.subTargets.isNotEmpty()) add(meta.subTargetsLabel)
                add(meta.equipment.label)
            }
            Text(
                text = subtitleParts.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
