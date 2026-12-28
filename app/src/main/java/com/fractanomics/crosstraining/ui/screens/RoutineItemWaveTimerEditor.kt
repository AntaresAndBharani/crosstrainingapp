package com.fractanomics.crosstraining.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fractanomics.crosstraining.util.DailyRoutineTimerSpec

/** Validation error message when any wave timer interval is outside 0:30–10:00. */
const val DAILY_ROUTINE_INVALID_WAVE_TIMER_ERROR =
    "Each wave timer interval must be between 0:30 and 10:00."

/** Pure validation helper for a routine item's optional [DailyRoutineTimerSpec]. */
fun isDailyRoutineTimerSpecValid(timerSpec: DailyRoutineTimerSpec?): Boolean =
    timerSpec == null || timerSpec.isValid()

/**
 * Inline Wave Timer (incremental EMOM) editor rendered inside a Daily Routine Composer item card
 * (supports both complex blocks and standalone exercises).
 */
@Composable
fun RoutineItemWaveTimerEditor(
    timerSpec: DailyRoutineTimerSpec?,
    targetSetsCount: Int,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onUpdateSetDuration: (setIndex: Int, newSeconds: Int) -> Unit,
    onResetDefaultWave: () -> Unit,
    setSetupTimerSummary: String? = null,
    modifier: Modifier = Modifier
) {
    val enabled = timerSpec != null
    val hasSetSetupSchedule = !setSetupTimerSummary.isNullOrBlank()
    val isInvalid = !isDailyRoutineTimerSpecValid(timerSpec)
    val intervals = timerSpec?.waveIntervalSeconds.orEmpty()
    var selectedChipIndex by remember(intervals.size) {
        mutableIntStateOf(0.coerceAtMost((intervals.size - 1).coerceAtLeast(0)))
    }
    if (intervals.isNotEmpty() && selectedChipIndex !in intervals.indices) {
        selectedChipIndex = intervals.lastIndex
    }

    val summaryText = when {
        timerSpec != null && hasSetSetupSchedule ->
            "Wave timer: ${timerSpec.formatCompactSummary()} (overrides Set Setup)"
        timerSpec != null ->
            "Wave timer: ${timerSpec.formatCompactSummary()}"
        hasSetSetupSchedule ->
            "Set setup timer: $setSetupTimerSummary"
        else ->
            "Wave timer: Off (flat E3MOM 3:00)"
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = when {
                isInvalid -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                hasSetSetupSchedule -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)
            },
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled) { onToggleExpanded() }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Timer,
                    contentDescription = null,
                    tint = when {
                        isInvalid -> MaterialTheme.colorScheme.error
                        enabled -> MaterialTheme.colorScheme.primary
                        hasSetSetupSchedule -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = if (enabled || hasSetSetupSchedule) FontWeight.SemiBold else FontWeight.Normal,
                    color = when {
                        isInvalid -> MaterialTheme.colorScheme.error
                        enabled -> MaterialTheme.colorScheme.primary
                        hasSetSetupSchedule -> MaterialTheme.colorScheme.onTertiaryContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (enabled) {
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Collapse wave timer" else "Expand wave timer",
                        modifier = Modifier.size(20.dp)
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.semantics {
                        contentDescription = "Toggle Wave timer"
                    }
                )
            }
        }

        AnimatedVisibility(
            visible = enabled && (expanded || isInvalid),
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isInvalid) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = DAILY_ROUTINE_INVALID_WAVE_TIMER_ERROR,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Tap a set chip ($targetSetsCount sets)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    TextButton(
                        onClick = {
                            selectedChipIndex = 0
                            onResetDefaultWave()
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = "Reset to default wave",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(intervals) { idx, sec ->
                        val isSelected = idx == selectedChipIndex
                        val chipInvalid = sec !in DailyRoutineTimerSpec.MIN_SECONDS..DailyRoutineTimerSpec.MAX_SECONDS
                        val label = "S${idx + 1} ${DailyRoutineTimerSpec.formatSecondsMmSs(sec)}"
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedChipIndex = idx },
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            colors = if (chipInvalid) {
                                FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                                    labelColor = MaterialTheme.colorScheme.error
                                )
                            } else {
                                FilterChipDefaults.filterChipColors()
                            },
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .semantics {
                                    contentDescription = "Set ${idx + 1} duration ${DailyRoutineTimerSpec.formatSecondsMmSs(sec)}"
                                }
                        )
                    }
                }

                if (intervals.isNotEmpty()) {
                    val activeIdx = selectedChipIndex.coerceIn(0, intervals.lastIndex)
                    val currentSec = intervals[activeIdx]
                    val canDec = currentSec - DailyRoutineTimerSpec.STEP_SECONDS >= DailyRoutineTimerSpec.MIN_SECONDS
                    val canInc = currentSec + DailyRoutineTimerSpec.STEP_SECONDS <= DailyRoutineTimerSpec.MAX_SECONDS

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Set ${activeIdx + 1} duration",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "±15s steps • 0:30–10:00",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val next = (currentSec - DailyRoutineTimerSpec.STEP_SECONDS)
                                            .coerceIn(DailyRoutineTimerSpec.MIN_SECONDS, DailyRoutineTimerSpec.MAX_SECONDS)
                                        onUpdateSetDuration(activeIdx, next)
                                    },
                                    enabled = canDec,
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 56.dp, minHeight = 48.dp)
                                        .semantics { contentDescription = "Decrease set ${activeIdx + 1} by 15 seconds" }
                                ) {
                                    Text("−15s", style = MaterialTheme.typography.labelMedium)
                                }
                                Text(
                                    text = DailyRoutineTimerSpec.formatSecondsMmSs(currentSec),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontWeight = FontWeight.Bold
                                )
                                OutlinedButton(
                                    onClick = {
                                        val next = (currentSec + DailyRoutineTimerSpec.STEP_SECONDS)
                                            .coerceIn(DailyRoutineTimerSpec.MIN_SECONDS, DailyRoutineTimerSpec.MAX_SECONDS)
                                        onUpdateSetDuration(activeIdx, next)
                                    },
                                    enabled = canInc,
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 56.dp, minHeight = 48.dp)
                                        .semantics { contentDescription = "Increase set ${activeIdx + 1} by 15 seconds" }
                                ) {
                                    Text("+15s", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
