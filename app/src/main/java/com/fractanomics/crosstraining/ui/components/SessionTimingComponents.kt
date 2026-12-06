package com.fractanomics.crosstraining.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fractanomics.crosstraining.data.model.ManualTimingResult
import com.fractanomics.crosstraining.data.model.Session
import com.fractanomics.crosstraining.data.model.SessionTimingCodec
import com.fractanomics.crosstraining.data.model.SessionTimingData
import com.fractanomics.crosstraining.data.model.SessionTimingFormatter
import com.fractanomics.crosstraining.data.model.SessionTimingRules
import com.fractanomics.crosstraining.data.model.SessionTimingSegment
import com.fractanomics.crosstraining.data.model.SessionTimingSegmentKind
import com.fractanomics.crosstraining.ui.theme.OchreContainerDark
import com.fractanomics.crosstraining.ui.theme.OchreContainerLight
import com.fractanomics.crosstraining.ui.theme.OchreOnContainerDark
import com.fractanomics.crosstraining.ui.theme.OchreOnContainerLight
import com.fractanomics.crosstraining.ui.theme.isAppDarkTheme
import java.time.LocalDate

private val TnumFeature = "tnum"

@Composable
private fun ochreContainer() = if (isAppDarkTheme()) OchreContainerDark else OchreContainerLight

@Composable
private fun ochreOnContainer() = if (isAppDarkTheme()) OchreOnContainerDark else OchreOnContainerLight

/** Compact session-time chip shown on collapsed History cards (omitted for untimed sessions). */
@Composable
fun SessionTimingChip(session: Session, modifier: Modifier = Modifier) {
    val timing = SessionTimingData.fromSession(session)
    val summary = SessionTimingFormatter.formatSummary(timing) ?: return
    Surface(
        modifier = modifier.semantics { contentDescription = "Session time $summary" },
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                Icons.Filled.Timer,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TnumFeature),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Compact Log / Edit / Copy session-time card. Empty, live/populated and corrupt-breakdown states.
 * Pure display: callers own the timing state (the Log tab wraps this in a leaf collector).
 */
@Composable
fun SessionTimingSummaryCard(
    timing: SessionTimingData,
    isTimerRunning: Boolean,
    showStartTimer: Boolean,
    onStartTimer: () -> Unit,
    onEdit: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    corruptBreakdown: Boolean = false,
    emptyTitle: String = "No session time yet",
    emptySubtitle: String = "Start a timer or enter the time manually"
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    if (!timing.hasAnyTiming && !corruptBreakdown) {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(emptyTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            emptySubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!showStartTimer) {
                        TextButton(
                            onClick = onEdit,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) { Text("Add time") }
                    }
                }
                if (showStartTimer) {
                    // Two actions get their own row so the title never collapses to a sliver at 360dp / 1.3x.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onStartTimer,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) { Text("Start timer") }
                        TextButton(
                            onClick = onEdit,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) { Text("Add time") }
                    }
                }
            }
        }
        return
    }

    val summary = SessionTimingFormatter.formatSummary(timing)
    val stageCount = timing.segments.count { it.kind != SessionTimingSegmentKind.TRANSITION }
    val transitionCount = timing.segments.count { it.kind == SessionTimingSegmentKind.TRANSITION }
    val a11y = buildString {
        append("Session time ")
        append(summary ?: "recorded")
        if (isTimerRunning) append(", timer running")
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(
            1.dp,
            if (corruptBreakdown) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable { expanded = !expanded }
                        .semantics(mergeDescendants = true) { contentDescription = a11y },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = summary ?: "Time recorded",
                                // fill = false keeps the LIVE chip measurable; 2 lines avoid cutting the clock range.
                                modifier = Modifier.weight(1f, fill = false),
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = TnumFeature),
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isTimerRunning) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.tertiary)
                                        )
                                        Text(
                                            "LIVE",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                    }
                                }
                            }
                        }
                        val sub = when {
                            corruptBreakdown -> "Timing breakdown unreadable"
                            timing.segments.isEmpty() -> "Manual entry"
                            else -> "$stageCount stage${if (stageCount == 1) "" else "s"} \u00B7 " +
                                "$transitionCount transition${if (transitionCount == 1) "" else "s"}"
                        }
                        Text(
                            sub,
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = TnumFeature),
                            color = if (corruptBreakdown) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = "Edit session time",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = { expanded = !expanded }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Hide timing breakdown" else "Show timing breakdown",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (expanded) {
                SessionTimingBreakdown(
                    timing = timing,
                    corruptBreakdown = corruptBreakdown,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Timer log excludes the 3-2-1 prep",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { confirmClear = true },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("  Clear", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear session timing?") },
            text = {
                Text(
                    "This removes the start/end time, duration and the stage & transition breakdown " +
                        "for this workout. Your logged sets are not affected."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        expanded = false
                        onClear()
                    }
                ) { Text("Clear timing", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Keep") } }
        )
    }
}

/** Read-only metrics strip + ordered stage/transition timeline. */
@Composable
fun SessionTimingBreakdown(
    timing: SessionTimingData,
    modifier: Modifier = Modifier,
    corruptBreakdown: Boolean = false
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (corruptBreakdown) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Filled.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        "The stage breakdown could not be read. Total time is intact.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
        if (timing.segments.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    "Active",
                    SessionTimingFormatter.formatSegmentClock(timing.activeWorkSeconds),
                    MaterialTheme.colorScheme.surfaceVariant,
                    MaterialTheme.colorScheme.onSurfaceVariant,
                    Modifier.weight(1f)
                )
                MetricTile(
                    "Transitions",
                    SessionTimingFormatter.formatSegmentClock(timing.transitionSeconds),
                    ochreContainer(),
                    ochreOnContainer(),
                    Modifier.weight(1f)
                )
                MetricTile(
                    "Paused / idle",
                    SessionTimingFormatter.formatSegmentClock(timing.untrackedGapSeconds),
                    MaterialTheme.colorScheme.surfaceVariant,
                    MaterialTheme.colorScheme.onSurfaceVariant,
                    Modifier.weight(1f)
                )
            }
            timing.segments.forEach { SegmentRow(it) }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(modifier = modifier, shape = RoundedCornerShape(8.dp), color = container) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = content,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                value,
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = TnumFeature),
                fontWeight = FontWeight.Bold,
                color = content
            )
        }
    }
}

@Composable
private fun SegmentRow(seg: SessionTimingSegment) {
    val clock = SessionTimingFormatter.formatSegmentClock(seg.elapsedSeconds)
    when (seg.kind) {
        SessionTimingSegmentKind.WARMUP -> Surface(
            shape = RoundedCornerShape(8.dp),
            color = ochreContainer(),
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) { contentDescription = "Warm-up, $clock" }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Filled.LocalFireDepartment,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = ochreOnContainer()
                )
                Text(
                    seg.label.ifBlank { "Warm-up" },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ochreOnContainer(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    clock,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = TnumFeature),
                    fontWeight = FontWeight.Bold,
                    color = ochreOnContainer()
                )
            }
        }
        SessionTimingSegmentKind.TRANSITION -> {
            val from = seg.fromLabel.orEmpty()
            val to = seg.toLabel.orEmpty()
            val title = if (from.isNotBlank() || to.isNotBlank()) "Transition \u00B7 $from \u2192 $to" else "Transition"
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = androidx.compose.ui.graphics.Color.Transparent,
                border = BorderStroke(1.dp, ochreOnContainer().copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) { contentDescription = "$title, $clock" }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        title,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        clock,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = TnumFeature),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        SessionTimingSegmentKind.STAGE -> Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) { contentDescription = "${seg.label}, $clock" }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
                Text(
                    seg.label.ifBlank { "Stage" },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    clock,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = TnumFeature),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/** Expanded History card section: summary header plus the read-only breakdown. */
@Composable
fun HistorySessionTimingBreakdownCard(session: Session, modifier: Modifier = Modifier) {
    val timing = SessionTimingData.fromSession(session)
    val corrupt = SessionTimingCodec.isCorrupt(session.timingBreakdownJson)
    if (!timing.hasAnyTiming && !corrupt) return
    val summary = SessionTimingFormatter.formatSummary(timing)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) { contentDescription = "Session timing ${summary.orEmpty()}" },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Filled.Timer,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "Session Timing",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    summary ?: "Recorded",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = TnumFeature),
                    fontWeight = FontWeight.Bold
                )
            }
            if (timing.segments.isEmpty() && !corrupt) {
                Text(
                    "Manual entry \u00B7 no timer breakdown",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                SessionTimingBreakdown(timing = timing, corruptBreakdown = corrupt)
            }
        }
    }
}

/** Manual start/end/duration editor with inline validation. */
@Composable
fun SessionTimeEditDialog(
    initialStart: String,
    initialEnd: String,
    initialDurationMinutes: String,
    baseDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (ManualTimingResult.Valid) -> Unit
) {
    var start by remember { mutableStateOf(initialStart) }
    var end by remember { mutableStateOf(initialEnd) }
    var duration by remember { mutableStateOf(initialDurationMinutes) }
    var touched by remember { mutableStateOf(false) }

    val result = SessionTimingRules.resolveManualTiming(start, end, duration, baseDate)
    val error = (result as? ManualTimingResult.Invalid)?.error
    val clockSpanMode = start.isNotBlank() || end.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit session time") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Enter a start and end clock time, or leave both empty and enter the duration only.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = start,
                        onValueChange = { start = it; touched = true },
                        label = { Text("Start (HH:MM)") },
                        singleLine = true,
                        isError = touched && error != null && clockSpanMode,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = end,
                        onValueChange = { end = it; touched = true },
                        label = { Text("End (HH:MM)") },
                        singleLine = true,
                        isError = touched && error != null && clockSpanMode,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = duration,
                    onValueChange = { duration = it; touched = true },
                    label = { Text("Duration (minutes)") },
                    singleLine = true,
                    enabled = !clockSpanMode,
                    isError = touched && error != null && !clockSpanMode,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                if (touched && error != null) {
                    Text(
                        error.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (result is ManualTimingResult.Valid) {
                    Text(
                        "Saves ${SessionTimingFormatter.formatTotalDuration(result.durationSeconds)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = TnumFeature),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { (result as? ManualTimingResult.Valid)?.let(onConfirm) },
                enabled = result is ManualTimingResult.Valid
            ) { Text("Apply", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** Shown on Save only when more than 15 minutes passed since the last timer activity. */
@Composable
fun ForgottenSaveTimingDialog(
    startedAtMillis: Long,
    timerEndMillis: Long,
    nowMillis: Long,
    onUseTimerEnd: () -> Unit,
    onUseNow: () -> Unit,
    onCustom: () -> Unit,
    onDismiss: () -> Unit
) {
    val timerEndLabel = SessionTimingFormatter.formatClockTime(timerEndMillis)
    val nowLabel = SessionTimingFormatter.formatClockTime(nowMillis)
    val timerDuration = SessionTimingFormatter.formatTotalDuration(
        ((timerEndMillis - startedAtMillis) / 1000L).toInt().coerceAtLeast(0)
    )
    val nowDuration = SessionTimingFormatter.formatTotalDuration(
        ((nowMillis - startedAtMillis) / 1000L).toInt().coerceAtLeast(0)
    )
    val agoMinutes = ((nowMillis - timerEndMillis) / 60_000L).coerceAtLeast(0)
    val agoLabel = if (agoMinutes >= 60) "${agoMinutes / 60}h ${agoMinutes % 60}m" else "${agoMinutes}m"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("End session at timer finish?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Your last workout timer ran at $timerEndLabel ($agoLabel ago). Which end time should be saved?",
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(
                    onClick = onUseTimerEnd,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Use timer end ($timerEndLabel)", modifier = Modifier.weight(1f))
                        Text(timerDuration, style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = TnumFeature))
                    }
                }
                OutlinedButton(
                    onClick = onUseNow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                    colors = ButtonDefaults.outlinedButtonColors()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Use now ($nowLabel)", modifier = Modifier.weight(1f))
                        Text(nowDuration, style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = TnumFeature))
                    }
                }
                TextButton(
                    onClick = onCustom,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) { Text("Custom time\u2026") }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
