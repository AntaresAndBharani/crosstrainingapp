package com.fractanomics.crosstraining.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fractanomics.crosstraining.data.analytics.FatLossAnalytics
import com.fractanomics.crosstraining.util.DailyRoutine
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/**
 * Interactive 7-day weekly training schedule editor embedded inside `CycleEditorDialog`.
 * Allows assigning zero or more ordered [DailyRoutine]s to each weekday (`Mon..Sun`).
 */
@Composable
fun CycleScheduleEditorSection(
    scheduleByDay: Map<Int, List<Long>>,
    dailyRoutines: List<DailyRoutine>,
    fastDaysOfWeek: Int,
    restDaysOfWeek: Int,
    onScheduleChanged: (Map<Int, List<Long>>) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedDayValue by remember { mutableIntStateOf(DayOfWeek.MONDAY.value) }
    var showAddRoutineMenu by remember { mutableStateOf(false) }

    val routinesById = remember(dailyRoutines) { dailyRoutines.associateBy { it.id } }
    val selectedDayRoutines = scheduleByDay[selectedDayValue].orEmpty()
    val selectedDayEnum = DayOfWeek.of(selectedDayValue)
    val selectedDayLabel = selectedDayEnum.getDisplayName(TextStyle.FULL, Locale.getDefault())
    val isSelectedFast = FatLossAnalytics.isDayInMask(selectedDayEnum, fastDaysOfWeek)
    val isSelectedRest = FatLossAnalytics.isDayInMask(selectedDayEnum, restDaysOfWeek)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Weekly Training Schedule",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = "Cloud Sync",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        // 7-day selector grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (day in DayOfWeek.entries) {
                val count = scheduleByDay[day.value].orEmpty().size
                val isSelected = day.value == selectedDayValue
                val isRest = FatLossAnalytics.isDayInMask(day, restDaysOfWeek)
                val isFast = FatLossAnalytics.isDayInMask(day, fastDaysOfWeek)
                val badgeText = when {
                    count > 0 -> "$count"
                    isRest -> "R"
                    isFast -> "F"
                    else -> "–"
                }
                val shortName = day.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    border = if (isSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clickable { selectedDayValue = day.value }
                        .semantics {
                            contentDescription = "$shortName, $count scheduled routines"
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = shortName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Selected day ordered list + picker
        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = selectedDayLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (isSelectedRest) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "Rest",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                        if (isSelectedFast) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = "Fast",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${selectedDayRoutines.size} assigned",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (dailyRoutines.isEmpty()) {
                    Text(
                        text = "No Daily Routines exist yet. Create Daily Routines in the Library tab to schedule them here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    if (selectedDayRoutines.isEmpty()) {
                        Text(
                            text = "No routines scheduled for $selectedDayLabel.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            selectedDayRoutines.forEachIndexed { idx, routineId ->
                                val title = routinesById[routineId]?.title ?: "Routine #$routineId"
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "${idx + 1}. $title",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                if (idx > 0) {
                                                    val mutable = selectedDayRoutines.toMutableList()
                                                    val item = mutable.removeAt(idx)
                                                    mutable.add(idx - 1, item)
                                                    onScheduleChanged(scheduleByDay + (selectedDayValue to mutable))
                                                }
                                            },
                                            enabled = idx > 0,
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.KeyboardArrowUp,
                                                contentDescription = "Move up",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                if (idx < selectedDayRoutines.lastIndex) {
                                                    val mutable = selectedDayRoutines.toMutableList()
                                                    val item = mutable.removeAt(idx)
                                                    mutable.add(idx + 1, item)
                                                    onScheduleChanged(scheduleByDay + (selectedDayValue to mutable))
                                                }
                                            },
                                            enabled = idx < selectedDayRoutines.lastIndex,
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.KeyboardArrowDown,
                                                contentDescription = "Move down",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                val mutable = selectedDayRoutines.toMutableList()
                                                mutable.removeAt(idx)
                                                onScheduleChanged(scheduleByDay + (selectedDayValue to mutable))
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "Remove $title",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showAddRoutineMenu = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text("Add Routine to $selectedDayLabel", modifier = Modifier.padding(start = 6.dp))
                        }
                        DropdownMenu(
                            expanded = showAddRoutineMenu,
                            onDismissRequest = { showAddRoutineMenu = false }
                        ) {
                            dailyRoutines.forEach { routine ->
                                DropdownMenuItem(
                                    text = { Text(routine.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    onClick = {
                                        val updated = selectedDayRoutines + routine.id
                                        onScheduleChanged(scheduleByDay + (selectedDayValue to updated))
                                        showAddRoutineMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Compact week summary
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            DayOfWeek.entries.forEach { day ->
                val names = scheduleByDay[day.value].orEmpty()
                    .mapNotNull { routinesById[it]?.title }
                val summary = when {
                    names.isNotEmpty() -> names.joinToString(" · ")
                    FatLossAnalytics.isDayInMask(day, restDaysOfWeek) -> "Rest Day"
                    FatLossAnalytics.isDayInMask(day, fastDaysOfWeek) -> "Fast Day"
                    else -> "—"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = day.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 12.dp)
                    )
                }
                if (day != DayOfWeek.SUNDAY) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}
