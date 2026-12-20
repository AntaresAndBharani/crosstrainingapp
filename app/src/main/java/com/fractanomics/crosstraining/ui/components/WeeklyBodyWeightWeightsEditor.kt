package com.fractanomics.crosstraining.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fractanomics.crosstraining.data.analytics.CycleMomentumState
import com.fractanomics.crosstraining.data.analytics.FatLossAnalytics
import com.fractanomics.crosstraining.data.model.WeeklyBodyWeightPreset
import com.fractanomics.crosstraining.data.model.WeeklyBodyWeightWeights
import java.util.Locale

internal const val WEEKLY_WEIGHTS_SHEET_TITLE = "Weekly Body Weight Weights"
internal const val WEEKLY_WEIGHTS_VALIDATION_ERROR =
    "Set at least one horizon weight above 0 to calculate Weekly Body Weight."

private val HORIZON_WINDOWS_LIST = listOf(7, 14, 21, 28)

/**
 * Reusable preset chips + `0..10` integer stepper editor with live normalized `%` shares
 * for configuring 7D / 14D / 21D / 28D Weekly Body Weight weights.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeeklyBodyWeightWeightsEditorContent(
    weights: WeeklyBodyWeightWeights,
    onWeightsChange: (WeeklyBodyWeightWeights) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val matchingPreset = weights.matchingPreset

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Presets",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                WeeklyBodyWeightPreset.entries.forEach { preset ->
                    val isSelected = matchingPreset == preset
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onWeightsChange(preset.weights)
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        label = {
                            Text(
                                text = "${preset.label} (${preset.weights.ratioString})",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
                            )
                        }
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Horizon Weights (0–10)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Ratio: ${weights.ratioString} · Sum: ${weights.sum}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HORIZON_WINDOWS_LIST.forEach { windowDays ->
                val value = weights.weightForWindow(windowDays)
                val sharePct = weights.sharePercentForWindow(windowDays)
                val isDisabledHorizon = value == 0

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(
                            alpha = if (isDisabledHorizon) 0.35f else 0.7f
                        )
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                                .semantics(mergeDescendants = true) {
                                    contentDescription =
                                        "${windowDays}D average: horizon weight $value of 10, $sharePct percent of composite"
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${windowDays}D Avg",
                                modifier = Modifier.weight(1f, fill = false),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isDisabledHorizon) FontWeight.Normal else FontWeight.SemiBold,
                                color = if (isDisabledHorizon) {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isDisabledHorizon) {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                }
                            ) {
                                Text(
                                    text = "$sharePct%",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    maxLines = 1,
                                    softWrap = false,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDisabledHorizon) {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    }
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilledTonalIconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onWeightsChange(weights.withWeightForWindow(windowDays, value - 1))
                                },
                                enabled = value > WeeklyBodyWeightWeights.MIN_WEIGHT,
                                modifier = Modifier
                                    .size(48.dp)
                                    .semantics { contentDescription = "Decrease ${windowDays}D weight" }
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = null)
                            }
                            Text(
                                text = value.toString(),
                                modifier = Modifier.widthIn(min = 24.dp),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = if (isDisabledHorizon) {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            FilledTonalIconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onWeightsChange(weights.withWeightForWindow(windowDays, value + 1))
                                },
                                enabled = value < WeeklyBodyWeightWeights.MAX_WEIGHT,
                                modifier = Modifier
                                    .size(48.dp)
                                    .semantics { contentDescription = "Increase ${windowDays}D weight" }
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                            }
                        }
                    }
                }
            }
        }

        if (!weights.isValid) {
            Text(
                text = WEEKLY_WEIGHTS_VALIDATION_ERROR,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/**
 * Modal bottom sheet opened from the Cycle goals momentum card allowing the athlete to
 * apply custom weights to the active cycle, update the global default, or reset to global default.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklyBodyWeightWeightsBottomSheet(
    cycleName: String,
    currentWeights: WeeklyBodyWeightWeights,
    globalDefaultWeights: WeeklyBodyWeightWeights,
    isUsingCycleWeightOverride: Boolean,
    previewStateForWeights: (WeeklyBodyWeightWeights) -> CycleMomentumState.Active?,
    onDismiss: () -> Unit,
    onApplyToCycle: (WeeklyBodyWeightWeights?) -> Unit,
    onSetAsGlobalDefault: (WeeklyBodyWeightWeights) -> Unit
) {
    var draftWeights by remember(currentWeights) { mutableStateOf(currentWeights) }
    val preview = remember(draftWeights) {
        if (draftWeights.isValid) previewStateForWeights(draftWeights) else null
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = WEEKLY_WEIGHTS_SHEET_TITLE,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Choose how 7D, 14D, 21D, and 28D averages blend for $cycleName.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Live Preview Summary
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Live Preview (${draftWeights.ratioString})",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val row = preview?.weeklyBodyWeightRow
                        val unit = preview?.weightUnit ?: "kg"
                        Text(
                            text = if (row != null) {
                                String.format(
                                    Locale.US,
                                    "%.1f %s",
                                    FatLossAnalytics.round1(row.currentWeightInUnit),
                                    unit
                                )
                            } else {
                                "—"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    val row = preview?.weeklyBodyWeightRow
                    val unit = preview?.weightUnit ?: "kg"
                    val summary = when {
                        !draftWeights.isValid -> "Invalid weights"
                        row == null -> "No preview"
                        row.weeklyPaceInUnit == null || row.weeklyMomentumPct == null ->
                            "Calibrating (Day ${preview.calibrationDay.coerceIn(1, 8)}/8)"
                        else -> {
                            val paceStr = FatLossAnalytics.formatSignedTwoDecimals(row.weeklyPaceInUnit)
                            val momStr = FatLossAnalytics.formatSignedPercentage(row.weeklyMomentumPct)
                            "$paceStr $unit/wk · $momStr/wk"
                        }
                    }
                    Text(
                        text = summary,
                        modifier = Modifier.weight(1f, fill = false),
                        textAlign = TextAlign.End,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = if (!draftWeights.isValid) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            WeeklyBodyWeightWeightsEditorContent(
                weights = draftWeights,
                onWeightsChange = { draftWeights = it }
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onApplyToCycle(draftWeights.sanitized()) },
                    enabled = draftWeights.isValid,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) {
                    Text("Apply to this cycle (${draftWeights.ratioString})")
                }
                OutlinedButton(
                    onClick = { onSetAsGlobalDefault(draftWeights.sanitized()) },
                    enabled = draftWeights.isValid,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("Set as global default (${draftWeights.ratioString})")
                }
                if (isUsingCycleWeightOverride) {
                    TextButton(
                        onClick = { onApplyToCycle(null) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Reset to global default (${globalDefaultWeights.ratioString})")
                    }
                }
            }
        }
    }
}
