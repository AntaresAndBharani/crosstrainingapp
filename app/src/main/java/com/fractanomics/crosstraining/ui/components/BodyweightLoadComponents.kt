package com.fractanomics.crosstraining.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.dp
import com.fractanomics.crosstraining.data.analytics.BodyweightLoadAnalytics
import com.fractanomics.crosstraining.data.model.BandModifierMode
import java.math.BigDecimal
import java.time.LocalDate

/** Provides the resolved body weight in kg for a given session date (returns 0.0 silently if none). */
val LocalBodyWeightKgResolver = compositionLocalOf<(LocalDate) -> Double> { { 0.0 } }

/** Optional callback persisting an overridden body weight as today's weigh-in. */
val LocalSaveTodayWeighIn = compositionLocalOf<((Double) -> Unit)?> { null }

/** Active display weight unit (`"kg"` or `"lbs"`) for BW/band calculations inside logging cards. */
val LocalActiveWeightUnit = compositionLocalOf { "kg" }

/**
 * Compact header banner displaying the resolved body-weight snapshot for a bodyweight-enabled block.
 * Renders neutral container styling when silent `0 kg` fallback is active (no warning/error icon).
 * Tapping opens [BodyweightOverrideDialog].
 */
@Composable
fun BodyweightBlockBanner(
    bodyWeightKgSnapshot: Double?,
    weightUnit: String,
    isOverridden: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val cs = MaterialTheme.colorScheme
    val bwKg = (bodyWeightKgSnapshot ?: 0.0).coerceAtLeast(0.0)
    val bwDisplay = BodyweightLoadAnalytics.kgToDisplayUnit(BigDecimal.valueOf(bwKg), weightUnit)
    val unitSuffix = BodyweightLoadAnalytics.displayUnitSuffix(weightUnit)
    val formattedBw = BodyweightLoadAnalytics.formatDecimalTrimmed(bwDisplay)
    val a11yDesc = buildString {
        append("Body weight snapshot $formattedBw ")
        append(if (BodyweightLoadAnalytics.isImperialUnit(weightUnit)) "pounds" else "kilograms")
        if (isOverridden) append(", overridden for this block")
        append(". Double tap to change.")
    }

    Surface(
        onClick = onClick,
        color = if (isOverridden) cs.secondaryContainer else cs.surfaceContainerHigh,
        contentColor = if (isOverridden) cs.onSecondaryContainer else cs.onSurfaceVariant,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isOverridden) cs.secondary.copy(alpha = 0.45f) else cs.outlineVariant
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .semantics {
                contentDescription = a11yDesc
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 10.dp else 12.dp, vertical = if (compact) 6.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.MonitorWeight,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = if (isOverridden) cs.onSecondaryContainer else cs.onSurfaceVariant
            )
            Text(
                text = "BW: $formattedBw $unitSuffix",
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = if (isOverridden) cs.onSecondaryContainer else cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (isOverridden) {
                Surface(
                    color = cs.surface,
                    contentColor = cs.secondary,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "Override",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Icon(
                imageVector = Icons.Outlined.Edit,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (isOverridden) cs.onSecondaryContainer else cs.onSurfaceVariant
            )
        }
    }
}

/**
 * Dialog allowing per-block override of `bodyWeightKgSnapshot` without altering past sessions.
 * Offers an optional unchecked `"Also save as today's weigh-in"` checkbox and `"Reset to latest"`.
 */
@Composable
fun BodyweightOverrideDialog(
    currentBodyWeightKg: Double?,
    weightUnit: String,
    isOverridden: Boolean,
    onDismiss: () -> Unit,
    onResetToLatest: () -> Unit,
    onConfirm: (newBodyWeightKg: Double, alsoSaveAsTodayWeighIn: Boolean) -> Unit
) {
    val unitSuffix = BodyweightLoadAnalytics.displayUnitSuffix(weightUnit)
    val initialDisplay = remember(currentBodyWeightKg, weightUnit) {
        val bwKg = (currentBodyWeightKg ?: 0.0).coerceAtLeast(0.0)
        if (bwKg <= 0.0) "" else BodyweightLoadAnalytics.formatDecimalTrimmed(
            BodyweightLoadAnalytics.kgToDisplayUnit(BigDecimal.valueOf(bwKg), weightUnit)
        )
    }
    var rawText by remember(initialDisplay) { mutableStateOf(initialDisplay) }
    var alsoSaveWeighIn by remember { mutableStateOf(false) }
    val parsedDisplay = rawText.trim().replace(',', '.').toDoubleOrNull()
    val isValid = parsedDisplay != null && parsedDisplay.isFinite() && parsedDisplay >= 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Block Body Weight") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Applies to this block's sets only. Past sessions keep their saved snapshot.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AppNumericTextField(
                    value = rawText,
                    onValueChange = { incoming ->
                        rawText = sanitizeNonNegativeDecimalInput(incoming)
                    },
                    label = { Text("Body weight ($unitSuffix)") },
                    placeholder = { Text("0") },
                    singleLine = true,
                    allowDecimals = true,
                    allowNegative = false,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(
                            role = Role.Checkbox,
                            enabled = (parsedDisplay ?: 0.0) > 0.0
                        ) { alsoSaveWeighIn = !alsoSaveWeighIn }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = alsoSaveWeighIn && (parsedDisplay ?: 0.0) > 0.0,
                        enabled = (parsedDisplay ?: 0.0) > 0.0,
                        onCheckedChange = null
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Also save as today's weigh-in",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (isOverridden) {
                    TextButton(
                        onClick = onResetToLatest,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Reset")
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        },
        confirmButton = {
            Button(
                enabled = isValid || rawText.isBlank(),
                onClick = {
                    val displayVal = if (rawText.isBlank()) 0.0 else (parsedDisplay ?: 0.0).coerceAtLeast(0.0)
                    val bwKg = BodyweightLoadAnalytics
                        .displayUnitToKg(BigDecimal.valueOf(displayVal), weightUnit)
                        .toDouble()
                    onConfirm(bwKg, alsoSaveWeighIn && bwKg > 0.0)
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Apply")
            }
        }
    )
}

/**
 * Qualitative resistance-band chip meeting `>= 48.dp` target and non-color redundancy (`↓` / `↑`).
 */
@Composable
fun BandModifierChip(
    bandMode: BandModifierMode?,
    bandLabel: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val resolvedMode = bandMode ?: BandModifierMode.NONE
    val displayTag = BodyweightLoadAnalytics.formatBandTag(resolvedMode, bandLabel) ?: "Band"
    val containerColor = when (resolvedMode) {
        BandModifierMode.ASSIST -> cs.tertiaryContainer
        BandModifierMode.RESIST -> cs.primaryContainer
        BandModifierMode.NONE -> cs.surface
    }
    val contentColor = when (resolvedMode) {
        BandModifierMode.ASSIST -> cs.onTertiaryContainer
        BandModifierMode.RESIST -> cs.onPrimaryContainer
        BandModifierMode.NONE -> cs.onSurfaceVariant
    }
    val borderColor = when (resolvedMode) {
        BandModifierMode.ASSIST -> cs.tertiary.copy(alpha = 0.45f)
        BandModifierMode.RESIST -> cs.primary.copy(alpha = 0.45f)
        BandModifierMode.NONE -> cs.outline
    }
    val stateDesc = when (resolvedMode) {
        BandModifierMode.ASSIST -> "Assisted band ${bandLabel.orEmpty()}"
        BandModifierMode.RESIST -> "Resistance band ${bandLabel.orEmpty()}"
        BandModifierMode.NONE -> "No band"
    }.trim()

    Surface(
        onClick = onClick,
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .heightIn(min = 48.dp)
            .semantics {
                contentDescription = "Resistance band modifier"
                stateDescription = stateDesc
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = displayTag,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (resolvedMode == BandModifierMode.NONE) FontWeight.Medium else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Material 3 modal bottom sheet for configuring a qualitative resistance band (`NONE`, `ASSIST`, `RESIST`).
 * Uses `imePadding()` so `LiveSessionDock` and `InSessionTimerBar` remain intact without NavHost transitions.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BandModifierBottomSheet(
    initialMode: BandModifierMode?,
    initialLabel: String?,
    showApplyToRemaining: Boolean,
    onDismiss: () -> Unit,
    onApplyToSet: (BandModifierMode, String?) -> Unit,
    onApplyToRemaining: ((BandModifierMode, String?) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // Default to ASSIST when opened from unset state for faster band entry.
    var selectedMode by remember(initialMode) {
        mutableStateOf(
            if (initialMode == null || initialMode == BandModifierMode.NONE) {
                BandModifierMode.ASSIST
            } else {
                initialMode
            }
        )
    }
    var labelText by remember(initialLabel) {
        mutableStateOf(BodyweightLoadAnalytics.sanitizeBandLabel(initialLabel).orEmpty())
    }
    val modeOptions = remember {
        listOf(
            BandModifierMode.NONE to "None",
            BandModifierMode.ASSIST to "↓ Assist",
            BandModifierMode.RESIST to "↑ Resist"
        )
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Resistance Band",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Bands are qualitative tags only (no estimated kg offset). Assisted sets are excluded from PRs and Cycle Goals.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                modeOptions.forEachIndexed { idx, (mode, label) ->
                    SegmentedButton(
                        selected = selectedMode == mode,
                        onClick = { selectedMode = mode },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = modeOptions.size),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            if (selectedMode != BandModifierMode.NONE) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Band Tension Preset",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BodyweightLoadAnalytics.STANDARD_BAND_PRESETS.forEach { preset ->
                            val isSelected = labelText.equals(preset, ignoreCase = true)
                            FilterChip(
                                selected = isSelected,
                                onClick = { labelText = preset },
                                label = { Text(preset) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = labelText,
                    onValueChange = { incoming ->
                        labelText = incoming.take(BodyweightLoadAnalytics.MAX_BAND_LABEL_LENGTH)
                    },
                    label = { Text("Custom band label (optional)") },
                    placeholder = { Text("e.g. Purple Monster") },
                    supportingText = {
                        Text("${labelText.length}/${BodyweightLoadAnalytics.MAX_BAND_LABEL_LENGTH}")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val cleanLabel = if (selectedMode == BandModifierMode.NONE) {
                null
            } else {
                BodyweightLoadAnalytics.sanitizeBandLabel(labelText)
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onApplyToSet(selectedMode, cleanLabel) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("Apply to set", fontWeight = FontWeight.Bold)
                }
                if (showApplyToRemaining && onApplyToRemaining != null) {
                    OutlinedButton(
                        onClick = { onApplyToRemaining(selectedMode, cleanLabel) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Apply to remaining sets")
                    }
                }
            }
        }
    }
}

/** Filters text strictly to non-negative decimal input (rejects `-` and `+`). */
fun sanitizeNonNegativeDecimalInput(raw: String): String {
    val sb = StringBuilder()
    var seenDot = false
    for (ch in raw) {
        when {
            ch.isDigit() -> sb.append(ch)
            (ch == '.' || ch == ',') && !seenDot -> {
                sb.append('.')
                seenDot = true
            }
        }
    }
    return sb.toString()
}
