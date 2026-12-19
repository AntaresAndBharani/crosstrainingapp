package com.fractanomics.crosstraining.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fractanomics.crosstraining.data.IsometricCatalog
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.IsometricLog
import com.fractanomics.crosstraining.data.model.IsometricLogSource
import com.fractanomics.crosstraining.ui.components.ExerciseIllustrationHeroCard
import com.fractanomics.crosstraining.ui.components.ExerciseIllustrationZoomDialog
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val INITIAL_HISTORY_LIMIT = 10
private const val HISTORY_PAGE_INCREMENT = 20

/**
 * Detail bottom sheet for an isometric exercise: static reference cues, conditional
 * rehab pain-ceiling banner, append-only completion timestamp history with delete/undo,
 * and sticky Start Timer + Log Done actions.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun IsometricDetailSheet(
    exercise: Exercise,
    logs: List<IsometricLog>,
    routineNamesById: Map<Long, String>,
    onDismiss: () -> Unit,
    onLogDone: () -> Unit,
    onDeleteLog: (IsometricLog) -> Unit,
    onStartTimer: (workSeconds: Int, restSeconds: Int) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val fontScale = LocalDensity.current.fontScale
    val stackFooter = shouldStackCompactActions(fontScale)

    val meta = remember(exercise) { IsometricCatalog.resolveMetadata(exercise) }
    val activeLogs = remember(logs, exercise.id) {
        logs
            .filter { it.exerciseId == exercise.id && it.deletedAtMillis == null }
            .sortedByDescending { it.completedAtMillis }
    }
    val zoneId = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zoneId) }
    val todayCount = remember(activeLogs, today) {
        activeLogs.count {
            Instant.ofEpochMilli(it.completedAtMillis).atZone(zoneId).toLocalDate() == today
        }
    }

    var visibleCount by remember(exercise.id) { mutableIntStateOf(INITIAL_HISTORY_LIMIT) }
    var showZoomDialog by remember(exercise.id) { mutableStateOf(false) }
    val is24Hour = remember(context) { android.text.format.DateFormat.is24HourFormat(context) }
    val timeFmt = remember(is24Hour) {
        DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", Locale.getDefault())
    }
    val dateFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = exercise.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = cs.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IsometricPurposeBadge(purpose = meta.purpose)
                        Surface(
                            color = cs.surfaceContainerHigh,
                            contentColor = cs.onSurfaceVariant,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (meta.subTargets.isNotEmpty()) {
                                    "${meta.pattern.label} · ${meta.subTargetsLabel}"
                                } else meta.pattern.label,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            color = cs.surfaceContainerHigh,
                            contentColor = cs.onSurfaceVariant,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = meta.equipment.label,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // Hero Illustration (Tap to Zoom)
                ExerciseIllustrationHeroCard(
                    exercise = exercise,
                    onClick = { showZoomDialog = true }
                )

                // Static Reference Cue Card (Read-only, untracked)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = cs.surfaceContainerHigh,
                    border = BorderStroke(1.dp, cs.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "EXECUTION CUE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurfaceVariant
                            )
                            Text(
                                text = "Reference only — not tracked",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ReferenceMetricPill(
                                label = "Tension",
                                value = "${meta.referenceTensionSec}s",
                                modifier = Modifier.weight(1f)
                            )
                            ReferenceMetricPill(
                                label = "Rest",
                                value = meta.formattedRest,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text(
                            text = meta.cueText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurface
                        )
                    }
                }

                // Conditional Rehab Pain-Ceiling Banner
                if (meta.showRehabPainNotice) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = cs.tertiaryContainer,
                        contentColor = cs.onTertiaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(18.dp)
                                    .padding(top = 1.dp)
                            )
                            Text(
                                text = "Keep discomfort within 0–3/10 and ensure it settles to baseline within 24h. Space repeat tendon sessions 6–8 hours apart.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                // Completion History
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "COMPLETION HISTORY",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                color = cs.surfaceContainerHigh,
                                contentColor = cs.onSurface,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "All-time: ${activeLogs.size}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Surface(
                                color = cs.primaryContainer,
                                contentColor = cs.onPrimaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "Today: $todayCount×",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    if (activeLogs.isEmpty()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = cs.surfaceContainer,
                            border = BorderStroke(1.dp, cs.outlineVariant)
                        ) {
                            Text(
                                text = "Not logged yet. Tap Log Done after your hold to record when you completed it.",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        activeLogs.take(visibleCount).forEach { log ->
                            val zoned = Instant.ofEpochMilli(log.completedAtMillis).atZone(zoneId)
                            val logDate = zoned.toLocalDate()
                            val dateLabel = when (logDate) {
                                today -> "Today"
                                today.minusDays(1) -> "Yesterday"
                                else -> logDate.format(dateFmt)
                            }
                            val timeLabel = zoned.toLocalTime().format(timeFmt)
                            val sourceLabel = if (log.sourceType == IsometricLogSource.ROUTINE) {
                                val rName = log.routineId?.let { routineNamesById[it] }
                                if (!rName.isNullOrBlank()) "Routine: $rName" else "Routine"
                            } else {
                                "Standalone"
                            }

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = cs.surfaceContainer,
                                border = BorderStroke(1.dp, cs.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "$dateLabel, $timeLabel",
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontFeatureSettings = "tnum"
                                            ),
                                            fontWeight = FontWeight.Medium,
                                            color = cs.onSurface
                                        )
                                        Text(
                                            text = sourceLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onDeleteLog(log)
                                        },
                                        modifier = Modifier.semantics {
                                            contentDescription = "Delete log from $dateLabel at $timeLabel"
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Delete,
                                            contentDescription = null,
                                            tint = cs.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (activeLogs.size > visibleCount) {
                            TextButton(
                                onClick = { visibleCount += HISTORY_PAGE_INCREMENT },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Show older logs (${activeLogs.size - visibleCount} more)")
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
            }

            HorizontalDivider(color = cs.outlineVariant)

            // Sticky Dual CTA Footer
            if (stackFooter) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLogDone()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Log Done")
                    }
                    OutlinedButton(
                        onClick = { onStartTimer(meta.referenceTensionSec, meta.referenceRestSec) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Start Timer")
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onStartTimer(meta.referenceTensionSec, meta.referenceRestSec) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .semantics {
                                contentDescription = "Start untracked interval timer for ${exercise.name}, ${meta.referenceTensionSec}s hold and ${meta.formattedRest} rest"
                            }
                    ) {
                        Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Timer", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLogDone()
                        },
                        modifier = Modifier
                            .weight(1.25f)
                            .heightIn(min = 48.dp)
                            .semantics {
                                contentDescription = "Log completion of ${exercise.name} right now"
                            }
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("+ Log Done", maxLines = 1)
                    }
                }
            }
        }
    }

    if (showZoomDialog) {
        ExerciseIllustrationZoomDialog(
            exercise = exercise,
            subtitle = meta.formattedInlineCue,
            onDismiss = { showZoomDialog = false }
        )
    }
}

@Composable
private fun ReferenceMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = cs.surface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$label:",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface
            )
        }
    }
}
