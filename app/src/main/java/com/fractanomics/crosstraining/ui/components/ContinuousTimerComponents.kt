package com.fractanomics.crosstraining.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fractanomics.crosstraining.ui.theme.OchreContainerDark
import com.fractanomics.crosstraining.ui.theme.OchreContainerLight
import com.fractanomics.crosstraining.ui.theme.OchreOnContainerDark
import com.fractanomics.crosstraining.ui.theme.OchreOnContainerLight
import com.fractanomics.crosstraining.ui.theme.OchreWarningDark
import com.fractanomics.crosstraining.ui.theme.OchreWarningLight
import com.fractanomics.crosstraining.ui.theme.isAppDarkTheme
import com.fractanomics.crosstraining.ui.timer.ContinuousTimerUiResolver
import com.fractanomics.crosstraining.ui.timer.LiveAlertControlsUiState
import com.fractanomics.crosstraining.ui.timer.QueuedTimerStage
import com.fractanomics.crosstraining.ui.timer.TimerEngine
import com.fractanomics.crosstraining.ui.timer.TimerMode
import com.fractanomics.crosstraining.ui.timer.TimerPhase
import com.fractanomics.crosstraining.ui.timer.TimerSnapshot
import com.fractanomics.crosstraining.ui.timer.WorkoutFinishEtaResolver
import com.fractanomics.crosstraining.ui.timer.WorkoutFinishEtaUiState
import com.fractanomics.crosstraining.ui.timer.WorkoutTimerConfig
import com.fractanomics.crosstraining.ui.timer.WorkoutTimerQueueBuilder
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun resolveTransitionAccentColor(): Color =
    if (isAppDarkTheme()) OchreWarningDark else OchreWarningLight

@Composable
fun resolveTransitionContainerColor(): Color =
    if (isAppDarkTheme()) OchreContainerDark else OchreContainerLight

@Composable
fun resolveTimerPhaseColor(phase: TimerPhase, isWarmupStage: Boolean = false): Color = when {
    phase == TimerPhase.WORK && isWarmupStage -> resolveTransitionAccentColor()
    phase == TimerPhase.PREP -> MaterialTheme.colorScheme.tertiary
    phase == TimerPhase.WORK -> MaterialTheme.colorScheme.primary
    phase == TimerPhase.REST -> MaterialTheme.colorScheme.secondary
    phase == TimerPhase.TRANSITION -> resolveTransitionAccentColor()
    phase == TimerPhase.FINISHED -> MaterialTheme.colorScheme.outline
    else -> MaterialTheme.colorScheme.primary
}

@Composable
fun resolveTimerPhaseBadgeContainer(phase: TimerPhase, isWarmupStage: Boolean = false): Color = when {
    phase == TimerPhase.WORK && isWarmupStage -> resolveTransitionContainerColor()
    phase == TimerPhase.PREP -> MaterialTheme.colorScheme.tertiaryContainer
    phase == TimerPhase.WORK -> MaterialTheme.colorScheme.primaryContainer
    phase == TimerPhase.REST -> MaterialTheme.colorScheme.secondaryContainer
    phase == TimerPhase.TRANSITION -> resolveTransitionContainerColor()
    phase == TimerPhase.FINISHED -> MaterialTheme.colorScheme.surfaceVariant
    else -> MaterialTheme.colorScheme.surfaceVariant
}

@Composable
fun resolveTimerPhaseBadgeContent(phase: TimerPhase, isWarmupStage: Boolean = false): Color = when {
    phase == TimerPhase.WORK && isWarmupStage ->
        if (isAppDarkTheme()) OchreOnContainerDark else OchreOnContainerLight
    phase == TimerPhase.PREP -> MaterialTheme.colorScheme.onTertiaryContainer
    phase == TimerPhase.WORK -> MaterialTheme.colorScheme.onPrimaryContainer
    phase == TimerPhase.REST -> MaterialTheme.colorScheme.onSecondaryContainer
    phase == TimerPhase.TRANSITION -> if (isAppDarkTheme()) OchreOnContainerDark else OchreOnContainerLight
    phase == TimerPhase.FINISHED -> MaterialTheme.colorScheme.onSurfaceVariant
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
private fun tabularStyle(base: TextStyle = LocalTextStyle.current): TextStyle =
    base.copy(fontFeatureSettings = "tnum")

/**
 * Tracks wall-clock epoch millis, refreshing on each minute boundary while [active] is true.
 * Used for pre-start and paused timer states where `TimerEngine.snapshot` stops emitting 1Hz ticks.
 */
@Composable
fun rememberMinuteWallClockMillis(active: Boolean): Long {
    // Keyed on [active] so a running -> paused switch never renders a stale cached timestamp for one frame.
    var nowMillis by remember(active) { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        nowMillis = System.currentTimeMillis()
        while (true) {
            val current = System.currentTimeMillis()
            nowMillis = current
            val waitMs = (60_000L - (current % 60_000L)).coerceIn(250L, 60_000L) + 50L
            delay(waitMs)
        }
    }
    return nowMillis
}

/**
 * Reusable read-only strip showing projected finish clock time (`Est. Finish`) and, when routine
 * history exists, the whole-workout benchmark (`Last Time`, with Ochre overtime styling).
 */
@Composable
fun WorkoutFinishEtaStrip(
    etaState: WorkoutFinishEtaUiState,
    modifier: Modifier = Modifier
) {
    val lastEta = etaState.lastRoutineEta
    val a11yDescription = WorkoutFinishEtaResolver.formatAccessibilityDescription(etaState)
    val transitionAccent = resolveTransitionAccentColor()
    val transitionContainer = resolveTransitionContainerColor()
    val transitionContent = if (isAppDarkTheme()) OchreOnContainerDark else OchreOnContainerLight

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = a11yDescription
            },
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (etaState.isPaused) "Est. Finish (Paused)" else "Est. Finish",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "~${etaState.timerFinishFormatted}",
                    style = tabularStyle(MaterialTheme.typography.titleSmall),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }

            if (lastEta != null) {
                if (lastEta.isOvertime && lastEta.overtimeDeltaLabel != null) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        color = transitionContainer,
                        border = BorderStroke(1.dp, transitionAccent.copy(alpha = 0.65f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Last Time",
                                style = MaterialTheme.typography.labelSmall,
                                color = transitionContent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${lastEta.formattedClockTime} (${lastEta.overtimeDeltaLabel})",
                                style = tabularStyle(MaterialTheme.typography.titleSmall),
                                fontWeight = FontWeight.Bold,
                                color = transitionContent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Last Time",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "~${lastEta.formattedClockTime}",
                            style = tabularStyle(MaterialTheme.typography.titleSmall),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Shared 6-mode configuration form supporting unified `Total Rounds`, presets, and numeric fields.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimerModeSetupForm(
    config: WorkoutTimerConfig,
    onConfigChange: (WorkoutTimerConfig) -> Unit,
    modifier: Modifier = Modifier,
    showPrepAndAlertOptions: Boolean = true,
    isWarmupMode: Boolean = false,
    resetToRoutineConfig: WorkoutTimerConfig? = null
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = config.mode.label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = config.mode.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Mode-specific Quick Presets
        Text("Quick Presets:", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            when (config.mode) {
                TimerMode.EMOM -> {
                    FilterChip(
                        selected = !config.isWaveEmom && config.intervalSeconds == 60 && config.totalRounds == 10 && config.targetDurationSeconds == null,
                        onClick = { onConfigChange(config.copy(intervalSeconds = 60, totalRounds = 10, targetDurationSeconds = null, perRoundIntervalSeconds = null, perRoundLabels = null, schedulePatternLabel = null, perRoundScheduleSource = null)) },
                        label = { Text("EMOM 10m") }
                    )
                    FilterChip(
                        selected = !config.isWaveEmom && config.intervalSeconds == 120 && config.totalRounds == 6 && config.targetDurationSeconds == null,
                        onClick = { onConfigChange(config.copy(intervalSeconds = 120, totalRounds = 6, targetDurationSeconds = null, perRoundIntervalSeconds = null, perRoundLabels = null, schedulePatternLabel = null, perRoundScheduleSource = null)) },
                        label = { Text("E2MOM 12m") }
                    )
                    FilterChip(
                        selected = !config.isWaveEmom && config.intervalSeconds == 180 && config.totalRounds == 5 && config.targetDurationSeconds == null,
                        onClick = { onConfigChange(config.copy(intervalSeconds = 180, totalRounds = 5, targetDurationSeconds = null, perRoundIntervalSeconds = null, perRoundLabels = null, schedulePatternLabel = null, perRoundScheduleSource = null)) },
                        label = { Text("E3MOM 15m") }
                    )
                    FilterChip(
                        selected = !config.isWaveEmom && config.intervalSeconds == 60 && config.totalRounds == 20 && config.targetDurationSeconds == null,
                        onClick = { onConfigChange(config.copy(intervalSeconds = 60, totalRounds = 20, targetDurationSeconds = null, perRoundIntervalSeconds = null, perRoundLabels = null, schedulePatternLabel = null, perRoundScheduleSource = null)) },
                        label = { Text("EMOM 20m") }
                    )
                }
                TimerMode.AMRAP -> {
                    listOf(8, 12, 20).forEach { mins ->
                        FilterChip(
                            selected = config.targetMinutes == mins && config.targetDurationSeconds == null,
                            onClick = { onConfigChange(config.copy(targetMinutes = mins, targetDurationSeconds = null)) },
                            label = { Text("AMRAP ${mins}m") }
                        )
                    }
                }
                TimerMode.DEATH_BY -> {
                    listOf(10, 15, 20).forEach { rounds ->
                        FilterChip(
                            selected = config.totalRounds == rounds && config.intervalSeconds == 60,
                            onClick = { onConfigChange(config.copy(totalRounds = rounds, intervalSeconds = 60, targetDurationSeconds = null)) },
                            label = { Text("$rounds Rounds") }
                        )
                    }
                }
                TimerMode.TIME_CAP -> {
                    val presetMinutes = if (isWarmupMode) {
                        ContinuousTimerUiResolver.WARMUP_TIME_CAP_PRESET_MINUTES
                    } else {
                        listOf(10, 15, 25)
                    }
                    presetMinutes.forEach { mins ->
                        FilterChip(
                            selected = config.targetMinutes == mins && config.targetDurationSeconds == null,
                            onClick = { onConfigChange(config.copy(targetMinutes = mins, targetDurationSeconds = null)) },
                            label = { Text("$mins min Cap") }
                        )
                    }
                }
                TimerMode.TABATA -> {
                    FilterChip(
                        selected = config.workSeconds == 20 && config.restSeconds == 10 && config.totalRounds == 8,
                        onClick = { onConfigChange(config.copy(workSeconds = 20, restSeconds = 10, totalRounds = 8, targetDurationSeconds = null)) },
                        label = { Text("Classic 8× (20s/10s)") }
                    )
                    FilterChip(
                        selected = config.workSeconds == 30 && config.restSeconds == 15 && config.totalRounds == 10,
                        onClick = { onConfigChange(config.copy(workSeconds = 30, restSeconds = 15, totalRounds = 10, targetDurationSeconds = null)) },
                        label = { Text("10× (30s/15s)") }
                    )
                    FilterChip(
                        selected = config.workSeconds == 40 && config.restSeconds == 20 && config.totalRounds == 10,
                        onClick = { onConfigChange(config.copy(workSeconds = 40, restSeconds = 20, totalRounds = 10, targetDurationSeconds = null)) },
                        label = { Text("10× (40s/20s)") }
                    )
                }
                TimerMode.REST -> {
                    listOf(30 to "30 sec", 60 to "60 sec", 90 to "90 sec", 120 to "2 min", 180 to "3 min").forEach { (secs, title) ->
                        FilterChip(
                            selected = config.restSeconds == secs && config.targetDurationSeconds == null,
                            onClick = { onConfigChange(config.copy(restSeconds = secs, targetDurationSeconds = null)) },
                            label = { Text(title) }
                        )
                    }
                }
            }
        }

        // Unified Parameters across ALL 6 modes (every mode includes Total Rounds)
        when (config.mode) {
            TimerMode.EMOM -> {
                if (config.isWaveEmom) {
                    val intervals = config.perRoundIntervalSeconds.orEmpty()
                    val minSec = config.minPerRoundSeconds()
                    val maxSec = config.maxPerRoundSeconds()
                    val stepSec = com.fractanomics.crosstraining.util.DailyRoutineTimerSpec.STEP_SECONDS
                    var selectedIdx by remember(intervals.size, config.sourceBlockKey) {
                        mutableIntStateOf(0.coerceAtMost((intervals.size - 1).coerceAtLeast(0)))
                    }
                    if (intervals.isNotEmpty() && selectedIdx !in intervals.indices) {
                        selectedIdx = intervals.lastIndex
                    }
                    val scheduleTitle = if (config.isSetSetupSchedule) {
                        val pat = config.schedulePatternLabel?.takeIf { it.isNotBlank() } ?: "Set Setup"
                        "Per-Set Schedule • $pat"
                    } else {
                        "Wave Timer Schedule"
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = scheduleTitle,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            val resetSource = resetToRoutineConfig
                            if (resetSource != null) {
                                TextButton(
                                    onClick = {
                                        selectedIdx = 0
                                        onConfigChange(
                                            config.copy(
                                                intervalSeconds = resetSource.intervalSeconds,
                                                totalRounds = resetSource.totalRounds,
                                                targetDurationSeconds = null,
                                                perRoundIntervalSeconds = resetSource.perRoundIntervalSeconds,
                                                perRoundLabels = resetSource.perRoundLabels,
                                                schedulePatternLabel = resetSource.schedulePatternLabel,
                                                perRoundScheduleSource = resetSource.perRoundScheduleSource
                                            )
                                        )
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Reset to routine", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            itemsIndexed(intervals) { idx, sec ->
                                val isSelected = idx == selectedIdx
                                val role = config.labelForRound(idx + 1)
                                val chipPrefix = role ?: "R${idx + 1}"
                                val formatted = com.fractanomics.crosstraining.util.DailyRoutineTimerSpec.formatSecondsMmSs(sec)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedIdx = idx },
                                    label = {
                                        Text(
                                            text = "$chipPrefix $formatted",
                                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    },
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                )
                            }
                        }

                        if (intervals.isNotEmpty()) {
                            val activeIdx = selectedIdx.coerceIn(0, intervals.lastIndex)
                            val currentSec = intervals[activeIdx]
                            val roleLabel = config.labelForRound(activeIdx + 1) ?: "Round ${activeIdx + 1}"
                            val boundsLabel = if (config.isSetSetupSchedule) "0:05–30:00" else "0:30–10:00"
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
                                            text = "Set ${activeIdx + 1} ($roleLabel)",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "±${stepSec}s • $boundsLabel",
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
                                                val nextSec = (currentSec - stepSec).coerceIn(minSec, maxSec)
                                                val updated = intervals.toMutableList().apply { set(activeIdx, nextSec) }
                                                onConfigChange(
                                                    config.copy(
                                                        intervalSeconds = updated.first(),
                                                        perRoundIntervalSeconds = updated,
                                                        targetDurationSeconds = null
                                                    )
                                                )
                                            },
                                            enabled = currentSec > minSec,
                                            contentPadding = PaddingValues(horizontal = 10.dp),
                                            modifier = Modifier.defaultMinSize(minWidth = 56.dp, minHeight = 48.dp)
                                        ) {
                                            Text("−${stepSec}s", style = MaterialTheme.typography.labelMedium)
                                        }
                                        Text(
                                            text = com.fractanomics.crosstraining.util.DailyRoutineTimerSpec.formatSecondsMmSs(currentSec),
                                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.Bold
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                val nextSec = (currentSec + stepSec).coerceIn(minSec, maxSec)
                                                val updated = intervals.toMutableList().apply { set(activeIdx, nextSec) }
                                                onConfigChange(
                                                    config.copy(
                                                        intervalSeconds = updated.first(),
                                                        perRoundIntervalSeconds = updated,
                                                        targetDurationSeconds = null
                                                    )
                                                )
                                            },
                                            enabled = currentSec < maxSec,
                                            contentPadding = PaddingValues(horizontal = 10.dp),
                                            modifier = Modifier.defaultMinSize(minWidth = 56.dp, minHeight = 48.dp)
                                        ) {
                                            Text("+${stepSec}s", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AppNumericTextField(
                                value = config.totalRounds,
                                onValueChange = { nextRounds ->
                                    val clean = nextRounds.coerceIn(1, 999)
                                    val resizedIntervals = com.fractanomics.crosstraining.util.DailyRoutineTimerSpec.resize(
                                        intervals,
                                        clean
                                    )
                                    val resizedLabels = config.perRoundLabels?.let { lbls ->
                                        when {
                                            clean <= lbls.size -> lbls.take(clean)
                                            else -> lbls + List(clean - lbls.size) { "" }
                                        }
                                    }
                                    onConfigChange(
                                        config.copy(
                                            totalRounds = clean,
                                            intervalSeconds = resizedIntervals.firstOrNull() ?: config.intervalSeconds,
                                            perRoundIntervalSeconds = resizedIntervals,
                                            perRoundLabels = resizedLabels
                                        )
                                    )
                                },
                                label = { Text("Total Rounds") },
                                minValue = 1,
                                maxValue = 999,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    onConfigChange(
                                        config.copy(
                                            targetDurationSeconds = null,
                                            perRoundIntervalSeconds = null,
                                            perRoundLabels = null,
                                            schedulePatternLabel = null,
                                            perRoundScheduleSource = null
                                        )
                                    )
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Use flat interval", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppNumericTextField(
                            value = config.intervalSeconds,
                            onValueChange = {
                                onConfigChange(
                                    config.copy(
                                        intervalSeconds = it,
                                        targetDurationSeconds = null,
                                        perRoundIntervalSeconds = null,
                                        perRoundLabels = null,
                                        schedulePatternLabel = null,
                                        perRoundScheduleSource = null
                                    )
                                )
                            },
                            label = { Text("Interval (s)") },
                            minValue = 5,
                            maxValue = 3600,
                            modifier = Modifier.weight(1f)
                        )
                        AppNumericTextField(
                            value = config.totalRounds,
                            onValueChange = { onConfigChange(config.copy(totalRounds = it)) },
                            label = { Text("Total Rounds") },
                            minValue = 1,
                            maxValue = 999,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            TimerMode.AMRAP, TimerMode.TIME_CAP -> {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppNumericTextField(
                        value = config.targetMinutes,
                        onValueChange = { onConfigChange(config.copy(targetMinutes = it, targetDurationSeconds = null)) },
                        label = { Text("Duration (min)") },
                        minValue = 1,
                        maxValue = 1440,
                        modifier = Modifier.weight(1f)
                    )
                    AppNumericTextField(
                        value = config.totalRounds,
                        onValueChange = { onConfigChange(config.copy(totalRounds = it)) },
                        label = { Text("Total Rounds") },
                        minValue = 1,
                        maxValue = 999,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            TimerMode.DEATH_BY -> {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppNumericTextField(
                        value = config.intervalSeconds,
                        onValueChange = { onConfigChange(config.copy(intervalSeconds = it, targetDurationSeconds = null)) },
                        label = { Text("Round (s)") },
                        minValue = 5,
                        maxValue = 3600,
                        modifier = Modifier.weight(1f)
                    )
                    AppNumericTextField(
                        value = config.totalRounds,
                        onValueChange = { onConfigChange(config.copy(totalRounds = it)) },
                        label = { Text("Total Rounds") },
                        minValue = 1,
                        maxValue = 999,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            TimerMode.TABATA -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppNumericTextField(
                        value = config.workSeconds,
                        onValueChange = { onConfigChange(config.copy(workSeconds = it, targetDurationSeconds = null)) },
                        label = { Text("Work (s)") },
                        minValue = 5,
                        maxValue = 3600,
                        modifier = Modifier.weight(1f)
                    )
                    AppNumericTextField(
                        value = config.restSeconds,
                        onValueChange = { onConfigChange(config.copy(restSeconds = it)) },
                        label = { Text("Rest (s)") },
                        minValue = 0,
                        maxValue = 3600,
                        modifier = Modifier.weight(1f)
                    )
                    AppNumericTextField(
                        value = config.totalRounds,
                        onValueChange = { onConfigChange(config.copy(totalRounds = it)) },
                        label = { Text("Rounds") },
                        minValue = 1,
                        maxValue = 999,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            TimerMode.REST -> {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppNumericTextField(
                        value = config.restSeconds,
                        onValueChange = { onConfigChange(config.copy(restSeconds = it, targetDurationSeconds = null)) },
                        label = { Text("Rest (s)") },
                        minValue = 5,
                        maxValue = 3600,
                        modifier = Modifier.weight(1f)
                    )
                    AppNumericTextField(
                        value = config.totalRounds,
                        onValueChange = { onConfigChange(config.copy(totalRounds = it)) },
                        label = { Text("Total Rounds") },
                        minValue = 1,
                        maxValue = 999,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (showPrepAndAlertOptions) {
            Text("3-2-1 Prep Countdown:", style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0, 3, 5, 10).forEach { prep ->
                    FilterChip(
                        selected = config.prepCountdownSeconds == prep,
                        onClick = { onConfigChange(config.copy(prepCountdownSeconds = prep)) },
                        label = { Text(if (prep == 0) "No prep" else "${prep}s prep") }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Audio Beeps", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = config.soundEnabled,
                    onCheckedChange = { onConfigChange(config.copy(soundEnabled = it)) }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Vibration", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = config.vibrationEnabled,
                    onCheckedChange = { onConfigChange(config.copy(vibrationEnabled = it)) }
                )
            }
        }
    }
}

/**
 * Pre-start timeline preview showing auto-extrapolated or custom queued stages connected by
 * Burnished Ochre transition indicators, with per-stage Edit/Remove actions and `+ Add Stage`.
 */
@Composable
fun WorkoutQueueTimelinePreview(
    startingConfig: WorkoutTimerConfig,
    queuedStages: List<QueuedTimerStage>,
    onEditStage: (QueuedTimerStage) -> Unit,
    onRemoveStage: (String) -> Unit,
    onAddStage: () -> Unit,
    showResetDefaults: Boolean = false,
    onResetDefaults: (() -> Unit)? = null,
    onMoveStage: ((String, Int) -> Unit)? = null,
    onOpenReorderQueue: (() -> Unit)? = null,
    onEditStageTransition: ((QueuedTimerStage) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val totalQueueSeconds = remember(startingConfig, queuedStages) {
        val tail = queuedStages.sumOf { it.transitionSeconds.coerceAtLeast(0) + it.config.stageTotalSeconds() }
        startingConfig.stageTotalSeconds() + tail
    }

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
                text = if (queuedStages.isEmpty()) {
                    "Up Next Queue"
                } else {
                    "Upcoming Queue (${queuedStages.size} ${if (queuedStages.size == 1) "block" else "blocks"})"
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Total Est. ${ContinuousTimerUiResolver.formatClock(totalQueueSeconds)}",
                style = tabularStyle(MaterialTheme.typography.labelMedium),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (queuedStages.size >= 2 && onOpenReorderQueue != null) {
            OrderAndRecoveryChipBar(
                sectionLabel = "QUEUE ORDER (${queuedStages.size})",
                canReorder = true,
                removedCount = 0,
                onOpenReorder = onOpenReorderQueue,
                onOpenRecentlyRemoved = {}
            )
        }

        if (queuedStages.isEmpty()) {
            Text(
                text = "No remaining blocks after this stage. You can still add a custom finisher or rest stage below.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val showMoveControls = queuedStages.size >= 2 && onMoveStage != null
            queuedStages.forEachIndexed { idx, stage ->
                key(stage.id) {
                    QueueTimelineStageCard(
                        positionInQueue = idx + 1,
                        stage = stage,
                        onEdit = { onEditStage(stage) },
                        onRemove = { onRemoveStage(stage.id) },
                        onEditTransition = onEditStageTransition?.let { cb -> { cb(stage) } },
                        showMoveControls = showMoveControls,
                        canMoveUp = idx > 0,
                        canMoveDown = idx < queuedStages.lastIndex,
                        onMoveUp = { onMoveStage?.invoke(stage.id, -1) },
                        onMoveDown = { onMoveStage?.invoke(stage.id, +1) }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onAddStage,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (queuedStages.isEmpty()) "Add Next Mode & Transition" else "Add Stage",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (showResetDefaults && onResetDefaults != null) {
                TextButton(
                    onClick = onResetDefaults,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Reset Queue", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun QueueTimelineStageCard(
    positionInQueue: Int,
    stage: QueuedTimerStage,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    onEditTransition: (() -> Unit)? = null,
    showMoveControls: Boolean = false,
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val transitionAccent = resolveTransitionAccentColor()
    val transitionContainer = resolveTransitionContainerColor()
    val transitionTextColor = if (isAppDarkTheme()) OchreOnContainerDark else OchreOnContainerLight
    val stageTitle = stage.config.workoutLabel.ifBlank { stage.config.mode.label }
    val a11yLabel = ContinuousTimerUiResolver.formatQueueRowAccessibilityLabel(positionInQueue, stage)
    val transitionLabel = if (stage.transitionSeconds <= 0) {
        "0s Direct Transition"
    } else {
        "${ContinuousTimerUiResolver.formatClock(stage.transitionSeconds)} Transition"
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (onEditTransition != null) {
            Surface(
                onClick = onEditTransition,
                color = transitionContainer,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, transitionAccent.copy(alpha = 0.65f)),
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Edit transition before $stageTitle, currently $transitionLabel"
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = transitionLabel,
                        style = tabularStyle(MaterialTheme.typography.labelSmall),
                        fontWeight = FontWeight.Bold,
                        color = transitionTextColor
                    )
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = transitionTextColor
                    )
                }
            }
        } else {
            Surface(
                color = transitionContainer,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, transitionAccent.copy(alpha = 0.45f))
            ) {
                Text(
                    text = transitionLabel,
                    style = tabularStyle(MaterialTheme.typography.labelSmall),
                    fontWeight = FontWeight.Bold,
                    color = transitionTextColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "#$positionInQueue",
                            style = tabularStyle(MaterialTheme.typography.labelMedium),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (showMoveControls && (onMoveUp != null || onMoveDown != null)) {
                            IconButton(
                                onClick = {
                                    onMoveUp?.invoke()
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                },
                                enabled = canMoveUp,
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Icon(
                                    Icons.Filled.ArrowUpward,
                                    contentDescription = "Move stage $stageTitle up"
                                )
                            }
                            IconButton(
                                onClick = {
                                    onMoveDown?.invoke()
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                },
                                enabled = canMoveDown,
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Icon(
                                    Icons.Filled.ArrowDownward,
                                    contentDescription = "Move stage $stageTitle down"
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = "Edit stage $stageTitle"
                            )
                        }
                        IconButton(
                            onClick = onRemove,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Remove stage $stageTitle",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp)
                        .semantics(mergeDescendants = true) { contentDescription = a11yLabel },
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stageTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = ContinuousTimerUiResolver.formatCompactModeSummary(
                            stage.config.copy(workoutLabel = "")
                        ),
                        style = tabularStyle(MaterialTheme.typography.bodySmall),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Multi-stage active queue summary + expandable remaining blocks drawer usable inside
 * [ActiveContinuousTimerCard] and setup screens.
 */
@Composable
fun ActiveTimerQueueSection(
    queuedStages: List<QueuedTimerStage>,
    onEditStage: (QueuedTimerStage) -> Unit,
    onRemoveStage: (String) -> Unit,
    onAddStage: () -> Unit,
    onMoveStage: ((String, Int) -> Unit)? = null,
    onOpenReorderQueue: (() -> Unit)? = null,
    onEditStageTransition: ((QueuedTimerStage) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var isQueueExpanded by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val headStage = queuedStages.firstOrNull()
        if (headStage == null) {
            OutlinedButton(
                onClick = onAddStage,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Choose Next Mode & Transition Time",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else {
            UpNextQueueCard(
                queuedStage = headStage,
                onOpenPicker = { onEditStage(headStage) },
                onClearQueue = { onRemoveStage(headStage.id) },
                onEditTransition = onEditStageTransition?.let { cb -> { cb(headStage) } }
            )

            val tailStages = queuedStages.drop(1)
            if (queuedStages.size >= 2 && onOpenReorderQueue != null) {
                OrderAndRecoveryChipBar(
                    sectionLabel = "QUEUE ORDER (${queuedStages.size})",
                    canReorder = true,
                    removedCount = 0,
                    onOpenReorder = onOpenReorderQueue,
                    onOpenRecentlyRemoved = {}
                )
            }
            if (tailStages.isNotEmpty()) {
                OutlinedButton(
                    onClick = { isQueueExpanded = !isQueueExpanded },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (isQueueExpanded) {
                            "Hide Remaining Queue (${tailStages.size} more)"
                        } else {
                            "Remaining Queue (+${tailStages.size} more)"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (isQueueExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null
                    )
                }

                AnimatedVisibility(visible = isQueueExpanded) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val showMoveControls = onMoveStage != null && queuedStages.size >= 2
                        tailStages.forEachIndexed { idx, stage ->
                            key(stage.id) {
                                QueueTimelineStageCard(
                                    positionInQueue = idx + 2,
                                    stage = stage,
                                    onEdit = { onEditStage(stage) },
                                    onRemove = { onRemoveStage(stage.id) },
                                    onEditTransition = onEditStageTransition?.let { cb -> { cb(stage) } },
                                    showMoveControls = showMoveControls,
                                    canMoveUp = true,
                                    canMoveDown = idx < tailStages.lastIndex,
                                    onMoveUp = { onMoveStage?.invoke(stage.id, -1) },
                                    onMoveDown = { onMoveStage?.invoke(stage.id, +1) }
                                )
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onAddStage,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Stage to Queue", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * Single-slot Up Next queue banner usable on Setup, active WORK/REST/PREP, and TRANSITION views.
 */
@Composable
fun UpNextQueueCard(
    queuedStage: QueuedTimerStage?,
    onOpenPicker: () -> Unit,
    onClearQueue: () -> Unit,
    onEditTransition: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (queuedStage == null) {
        OutlinedButton(
            onClick = onOpenPicker,
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Choose Next Mode & Transition Time",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.SemiBold
            )
        }
    } else {
        val transitionAccent = resolveTransitionAccentColor()
        val transitionContainer = resolveTransitionContainerColor()
        val transitionTextColor = if (isAppDarkTheme()) OchreOnContainerDark else OchreOnContainerLight
        val stageTitle = queuedStage.config.workoutLabel.ifBlank { queuedStage.config.mode.label }
        val transitionDesc = if (queuedStage.transitionSeconds <= 0) {
            "Up Next (Direct 0s transition)"
        } else {
            "Up Next (after ${ContinuousTimerUiResolver.formatDurationChip(queuedStage.transitionSeconds)} transition)"
        }

        OutlinedCard(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, transitionAccent.copy(alpha = 0.6f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (onEditTransition != null) {
                        Surface(
                            onClick = onEditTransition,
                            color = transitionContainer,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, transitionAccent.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .semantics(mergeDescendants = true) {
                                    contentDescription = "Edit transition before $stageTitle, currently $transitionDesc"
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = transitionDesc,
                                    style = tabularStyle(MaterialTheme.typography.labelSmall),
                                    color = transitionTextColor,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = transitionTextColor
                                )
                            }
                        }
                    } else {
                        Text(
                            text = transitionDesc,
                            style = tabularStyle(MaterialTheme.typography.labelSmall),
                            color = transitionAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = ContinuousTimerUiResolver.formatCompactModeSummary(queuedStage.config),
                        style = tabularStyle(MaterialTheme.typography.bodyMedium),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onOpenPicker,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit upcoming mode")
                    }
                    IconButton(
                        onClick = onClearQueue,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Remove upcoming mode",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

/**
 * Bottom sheet for selecting or editing a queued stage and its transition wait seconds,
 * or appending another mode from [TimerPhase.FINISHED].
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NextModeConfigSheet(
    existingStage: QueuedTimerStage?,
    baseSoundEnabled: Boolean,
    baseVibrationEnabled: Boolean,
    isContinueFromFinished: Boolean,
    onDismiss: () -> Unit,
    onSaveStage: (QueuedTimerStage) -> Unit,
    onClearStage: () -> Unit,
    defaultTransitionSeconds: Int = WorkoutTimerQueueBuilder.DEFAULT_TRANSITION_SECONDS,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
) {
    val preservedLabel = existingStage?.config?.workoutLabel.orEmpty()
    val preservedBlockKey = existingStage?.config?.sourceBlockKey
    val originalRoutineSchedule = remember(existingStage?.id) {
        existingStage?.config?.takeIf { it.isWaveEmom }
    }
    val focusManager = LocalFocusManager.current
    val initialConfig = existingStage?.config ?: WorkoutTimerConfig(
        mode = TimerMode.AMRAP,
        targetMinutes = 10,
        totalRounds = 1,
        prepCountdownSeconds = 0,
        soundEnabled = baseSoundEnabled,
        vibrationEnabled = baseVibrationEnabled
    )
    var draftConfig by remember(existingStage) { mutableStateOf(initialConfig) }
    var transitionSeconds by remember(existingStage, defaultTransitionSeconds, isContinueFromFinished) {
        mutableIntStateOf(
            existingStage?.transitionSeconds
                ?: if (isContinueFromFinished) 0
                else WorkoutTimerQueueBuilder.sanitizeTransitionSeconds(defaultTransitionSeconds)
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val sheetTitle = when {
                    isContinueFromFinished -> "Add Another Mode"
                    preservedLabel.isNotBlank() -> "Edit: $preservedLabel"
                    existingStage != null -> "Edit Queued Stage"
                    else -> "Add Stage & Transition"
                }
                Text(
                    text = sheetTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close next mode sheet")
                }
            }

            Text("Transition Time Before Stage:", style = MaterialTheme.typography.labelMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ContinuousTimerUiResolver.QUICK_TRANSITION_SECONDS.forEach { secs ->
                    FilterChip(
                        selected = transitionSeconds == secs,
                        onClick = {
                            focusManager.clearFocus()
                            transitionSeconds = secs
                        },
                        label = { Text(ContinuousTimerUiResolver.formatTransitionQuickOption(secs)) }
                    )
                }
            }
            AppNumericTextField(
                value = transitionSeconds,
                onValueChange = { transitionSeconds = it },
                label = { Text("Custom Transition (seconds, 0 = instant)") },
                minValue = 0,
                maxValue = 3600,
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider()

            Text("One-Tap Stage Presets:", style = MaterialTheme.typography.labelMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ContinuousTimerUiResolver.NEXT_STAGE_PRESETS.forEach { preset ->
                    FilterChip(
                        selected = draftConfig.mode == preset.config.mode &&
                            draftConfig.baseWorkDurationSeconds() == preset.config.baseWorkDurationSeconds() &&
                            draftConfig.totalRounds == preset.config.totalRounds,
                        onClick = {
                            draftConfig = preset.config.copy(
                                soundEnabled = baseSoundEnabled,
                                vibrationEnabled = baseVibrationEnabled,
                                workoutLabel = preservedLabel,
                                sourceBlockKey = preservedBlockKey
                            )
                        },
                        label = { Text("${preset.title} (${preset.subtitle})") }
                    )
                }
            }

            HorizontalDivider()

            Text("Timer Mode:", style = MaterialTheme.typography.labelMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TimerMode.entries.forEach { mode ->
                    FilterChip(
                        selected = draftConfig.mode == mode,
                        onClick = {
                            draftConfig = if (mode == TimerMode.EMOM && originalRoutineSchedule != null) {
                                originalRoutineSchedule.copy(
                                    soundEnabled = baseSoundEnabled,
                                    vibrationEnabled = baseVibrationEnabled,
                                    workoutLabel = preservedLabel,
                                    sourceBlockKey = preservedBlockKey
                                )
                            } else {
                                defaultConfigForMode(
                                    mode = mode,
                                    soundEnabled = baseSoundEnabled,
                                    vibrationEnabled = baseVibrationEnabled
                                ).copy(
                                    workoutLabel = preservedLabel,
                                    sourceBlockKey = preservedBlockKey
                                )
                            }
                        },
                        label = { Text(mode.label) }
                    )
                }
            }

            TimerModeSetupForm(
                config = draftConfig,
                onConfigChange = { draftConfig = it },
                showPrepAndAlertOptions = false,
                resetToRoutineConfig = originalRoutineSchedule
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (existingStage != null && !isContinueFromFinished) {
                    OutlinedButton(
                        onClick = {
                            onClearStage()
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text("Remove", maxLines = 1, softWrap = false)
                    }
                }

                Button(
                    onClick = {
                        focusManager.clearFocus()
                        val sanitizedConfig = draftConfig.copy(
                            prepCountdownSeconds = 0,
                            soundEnabled = baseSoundEnabled,
                            vibrationEnabled = baseVibrationEnabled,
                            workoutLabel = preservedLabel.ifBlank { draftConfig.workoutLabel },
                            sourceBlockKey = preservedBlockKey ?: draftConfig.sourceBlockKey
                        )
                        val clampedTransition = WorkoutTimerQueueBuilder.sanitizeTransitionSeconds(transitionSeconds)
                        val savedStage = if (existingStage != null) {
                            QueuedTimerStage(
                                config = sanitizedConfig,
                                transitionSeconds = clampedTransition,
                                id = existingStage.id
                            )
                        } else {
                            QueuedTimerStage(
                                config = sanitizedConfig,
                                transitionSeconds = clampedTransition
                            )
                        }
                        onSaveStage(savedStage)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1.3f)
                        .height(52.dp),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = if (isContinueFromFinished) "Start Next Mode" else "Save Stage",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

fun defaultConfigForMode(
    mode: TimerMode,
    soundEnabled: Boolean = false,
    vibrationEnabled: Boolean = false
): WorkoutTimerConfig = when (mode) {
    TimerMode.EMOM -> WorkoutTimerConfig(
        mode = TimerMode.EMOM,
        intervalSeconds = 60,
        totalRounds = 10,
        soundEnabled = soundEnabled,
        vibrationEnabled = vibrationEnabled
    )
    TimerMode.AMRAP -> WorkoutTimerConfig(
        mode = TimerMode.AMRAP,
        targetMinutes = 12,
        totalRounds = 1,
        soundEnabled = soundEnabled,
        vibrationEnabled = vibrationEnabled
    )
    TimerMode.DEATH_BY -> WorkoutTimerConfig(
        mode = TimerMode.DEATH_BY,
        intervalSeconds = 60,
        totalRounds = 15,
        soundEnabled = soundEnabled,
        vibrationEnabled = vibrationEnabled
    )
    TimerMode.TIME_CAP -> WorkoutTimerConfig(
        mode = TimerMode.TIME_CAP,
        targetMinutes = 15,
        totalRounds = 1,
        soundEnabled = soundEnabled,
        vibrationEnabled = vibrationEnabled
    )
    TimerMode.TABATA -> WorkoutTimerConfig(
        mode = TimerMode.TABATA,
        workSeconds = 20,
        restSeconds = 10,
        totalRounds = 8,
        soundEnabled = soundEnabled,
        vibrationEnabled = vibrationEnabled
    )
    TimerMode.REST -> WorkoutTimerConfig(
        mode = TimerMode.REST,
        restSeconds = 90,
        totalRounds = 1,
        soundEnabled = soundEnabled,
        vibrationEnabled = vibrationEnabled
    )
}

/**
 * Tap-to-type numeric dialog enforcing domain minimum & maximum seconds cleanly.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DurationTapToTypeDialog(
    title: String,
    initialSeconds: Int,
    minSeconds: Int,
    maxSeconds: Int = 3600,
    helperText: String? = null,
    quickPresetSeconds: List<Int> = emptyList(),
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val focusManager = LocalFocusManager.current
    var rawText by remember(initialSeconds, minSeconds, maxSeconds) {
        mutableStateOf(initialSeconds.coerceIn(minSeconds, maxSeconds).toString())
    }
    val parsed = rawText.trim().toIntOrNull()
    val validSeconds = parsed?.takeIf { it in minSeconds..maxSeconds }
    val isValid = validSeconds != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = helperText ?: "Enter duration in seconds (${minSeconds}s–${maxSeconds}s).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (quickPresetSeconds.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickPresetSeconds.forEach { secs ->
                            FilterChip(
                                selected = parsed == secs,
                                onClick = {
                                    focusManager.clearFocus()
                                    rawText = secs.toString()
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                                label = { Text(ContinuousTimerUiResolver.formatTransitionQuickOption(secs)) }
                            )
                        }
                    }
                }
                AppNumericTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    label = { Text("Seconds") },
                    minValue = null,
                    maxValue = null,
                    allowDecimals = false,
                    allowNegative = false,
                    isError = !isValid,
                    onImeAction = {
                        if (validSeconds != null) {
                            onConfirm(validSeconds)
                            onDismiss()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                if (validSeconds == null) {
                    Text(
                        text = "Enter a value between ${minSeconds}s and ${maxSeconds}s.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (validSeconds == 0 && minSeconds == 0) {
                    Text(
                        text = "Preview: 0s (Direct transition)",
                        style = tabularStyle(MaterialTheme.typography.labelMedium),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                } else if (validSeconds >= 60) {
                    Text(
                        text = "Preview: ${validSeconds}s (${ContinuousTimerUiResolver.formatClock(validSeconds)})",
                        style = tabularStyle(MaterialTheme.typography.labelMedium),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (validSeconds != null) {
                        onConfirm(validSeconds)
                        onDismiss()
                    }
                },
                enabled = isValid,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Confirmation dialog shown when tapping Reset while a Next Mode is queued,
 * a multi-stage chain is active, or [TimerPhase.TRANSITION] is running.
 */
@Composable
fun ResetTimerConfirmDialog(
    hasQueuedNext: Boolean,
    queuedCount: Int = if (hasQueuedNext) 1 else 0,
    onDismiss: () -> Unit,
    onRestartCurrentOnly: () -> Unit,
    onStopAndClearAll: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reset Timer Session?", fontWeight = FontWeight.Bold) },
        text = {
            Text(
                text = when {
                    queuedCount > 1 ->
                        "You have $queuedCount blocks queued ahead. Restart only the current block or stop and clear the full queue?"
                    hasQueuedNext ->
                        "You have an upcoming stage queued. Restart only the current block or stop and clear the full queue?"
                    else ->
                        "You have completed prior stages in this continuous session. Restart the active block or stop and clear the full session?"
                },
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onRestartCurrentOnly()
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("Restart Current Block (Keep Queue)")
                }
                OutlinedButton(
                    onClick = {
                        onStopAndClearAll()
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("Stop & Clear Full Queue")
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        }
    )
}

private data class IntervalDialogContext(
    val phase: TimerPhase,
    val currentRound: Int,
    val completedStagesCount: Int
)

private data class NumericDialogTarget(
    val title: String,
    val initialSeconds: Int,
    val minSeconds: Int,
    val maxSeconds: Int = 3600,
    val helperText: String? = null,
    val quickPresetSeconds: List<Int> = emptyList(),
    val boundContext: IntervalDialogContext? = null,
    val onConfirm: (Int) -> Unit
)

/**
 * Unified focused workout timer card rendered across [TimerScreen] and [InSessionTimerSheet]
 * whenever `snapshot.phase != TimerPhase.IDLE`.
 */
@Composable
fun ActiveContinuousTimerCard(
    snapshot: TimerSnapshot,
    timerEngine: TimerEngine,
    onStartService: () -> Unit,
    onOpenQueueSheet: (continueFromFinished: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onEditQueuedStage: ((QueuedTimerStage) -> Unit)? = null,
    onRemoveQueuedStage: ((String) -> Unit)? = null,
    onAddQueuedStage: ((continueFromFinished: Boolean) -> Unit)? = null,
    onMoveQueuedStage: ((String, Int) -> Unit)? = null,
    onOpenReorderQueue: (() -> Unit)? = null,
    defaultTransitionSeconds: Int = WorkoutTimerQueueBuilder.DEFAULT_TRANSITION_SECONDS,
    finishEtaState: WorkoutFinishEtaUiState? = null
) {
    var showResetConfirm by remember { mutableStateOf(false) }
    var dialogTarget by remember { mutableStateOf<NumericDialogTarget?>(null) }

    LaunchedEffect(snapshot.phase, snapshot.currentRound, snapshot.completedStagesCount) {
        val bound = dialogTarget?.boundContext ?: return@LaunchedEffect
        val live = IntervalDialogContext(
            phase = snapshot.phase,
            currentRound = snapshot.currentRound,
            completedStagesCount = snapshot.completedStagesCount
        )
        if (bound != live) {
            dialogTarget = null
        }
    }

    val handleEditStage: (QueuedTimerStage) -> Unit = { stage ->
        if (onEditQueuedStage != null) {
            onEditQueuedStage(stage)
        } else {
            onOpenQueueSheet(false)
        }
    }
    val handleRemoveStage: (String) -> Unit = { stageId ->
        if (onRemoveQueuedStage != null) {
            onRemoveQueuedStage(stageId)
        } else {
            timerEngine.removeQueuedStage(stageId)
        }
    }
    val handleAddStage: (Boolean) -> Unit = { fromFinished ->
        if (onAddQueuedStage != null) {
            onAddQueuedStage(fromFinished)
        } else {
            onOpenQueueSheet(fromFinished)
        }
    }

    // Boundary-only TalkBack polite announcement (never triggered by 1Hz ticks)
    var previousSnapshot by remember { mutableStateOf<TimerSnapshot?>(null) }
    var liveAnnouncement by remember { mutableStateOf("") }
    LaunchedEffect(snapshot) {
        val boundaryMsg = ContinuousTimerUiResolver.resolvePoliteBoundaryAnnouncement(previousSnapshot, snapshot)
        if (boundaryMsg != null) {
            liveAnnouncement = boundaryMsg
        }
        previousSnapshot = snapshot
    }

    Box(
        modifier = Modifier
            .size(0.dp)
            .semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = liveAnnouncement
            }
    )

    val openStageTransitionDialog: (QueuedTimerStage) -> Unit = { stage ->
        val stageTitle = stage.config.workoutLabel.ifBlank { stage.config.mode.label }
        val capturedCompleted = snapshot.completedStagesCount
        val capturedWasTransition = snapshot.phase == TimerPhase.TRANSITION
        dialogTarget = NumericDialogTarget(
            title = "Transition before $stageTitle",
            initialSeconds = stage.transitionSeconds,
            minSeconds = WorkoutTimerQueueBuilder.MIN_TRANSITION_SECONDS,
            maxSeconds = WorkoutTimerQueueBuilder.MAX_TRANSITION_SECONDS,
            helperText = "Pick a preset or enter 0–3600 seconds (0s starts immediately).",
            quickPresetSeconds = ContinuousTimerUiResolver.QUICK_TRANSITION_SECONDS,
            onConfirm = { secs ->
                val live = timerEngine.snapshot.value
                val liveIdx = live.queuedStages.indexOfFirst { it.id == stage.id }
                // Never rewrite an already-running transition countdown (or auto-promote at 0s) from a stale
                // per-stage dialog: apply only while the stage boundary is unchanged and the stage is still pending.
                val stillQueued = liveIdx >= 0 &&
                    live.completedStagesCount == capturedCompleted &&
                    (live.phase == TimerPhase.TRANSITION) == capturedWasTransition &&
                    !(live.phase == TimerPhase.TRANSITION && liveIdx == 0)
                if (stillQueued) {
                    timerEngine.updateQueuedStageTransition(stage.id, secs)
                    liveAnnouncement = "$stageTitle transition updated to ${ContinuousTimerUiResolver.formatDurationChip(secs)}"
                }
            }
        )
    }

    val announceBulkTransitionChange: () -> Unit = {
        val afterSnap = timerEngine.snapshot.value
        val afterState = ContinuousTimerUiResolver.resolveBulkTransitionUiState(afterSnap)
        if (afterState.showControls) {
            val spokenTarget = afterState.spokenLabel.replaceFirstChar { it.uppercaseChar() }
            liveAnnouncement = if (afterState.isMixed) {
                "$spokenTarget shifted, ${ContinuousTimerUiResolver.formatDurationChip(afterSnap.totalSecondsRemaining)} total remaining"
            } else {
                "$spokenTarget updated to ${afterState.displayValueLabel}"
            }
        }
    }

    val bulkTransitionState = ContinuousTimerUiResolver.resolveBulkTransitionUiState(snapshot)
    val openBulkTransitionsDialog: () -> Unit = {
        val capturedPhase = snapshot.phase
        val capturedWarmup = snapshot.activeConfig.isWarmupStage
        val capturedCompleted = snapshot.completedStagesCount
        val capturedWasTransition = snapshot.phase == TimerPhase.TRANSITION
        dialogTarget = NumericDialogTarget(
            title = bulkTransitionState.dialogTitle,
            initialSeconds = bulkTransitionState.uniformSeconds
                ?: WorkoutTimerQueueBuilder.sanitizeTransitionSeconds(defaultTransitionSeconds),
            minSeconds = bulkTransitionState.minSeconds,
            maxSeconds = bulkTransitionState.maxSeconds,
            helperText = if (capturedPhase == TimerPhase.TRANSITION) {
                "Updates all following block transitions without changing the active countdown."
            } else if (capturedWarmup) {
                "Updates all upcoming block-to-block transitions (Warm-up → Block 1 stays 0s)."
            } else {
                "Sets all upcoming block transitions uniformly (0–3600s)."
            },
            quickPresetSeconds = ContinuousTimerUiResolver.QUICK_TRANSITION_SECONDS,
            onConfirm = { secs ->
                val live = timerEngine.snapshot.value
                val sameStageBoundary = live.completedStagesCount == capturedCompleted &&
                    (live.phase == TimerPhase.TRANSITION) == capturedWasTransition &&
                    live.phase != TimerPhase.IDLE &&
                    live.phase != TimerPhase.FINISHED
                if (sameStageBoundary) {
                    timerEngine.setUpcomingTransitions(secs)
                    announceBulkTransitionChange()
                }
            }
        )
    }

    val isWarmupStage = snapshot.activeConfig.isWarmupStage
    val phaseColor = resolveTimerPhaseColor(snapshot.phase, isWarmupStage)
    val badgeBg = resolveTimerPhaseBadgeContainer(snapshot.phase, isWarmupStage)
    val badgeFg = resolveTimerPhaseBadgeContent(snapshot.phase, isWarmupStage)
    val onPhaseBtnText = if (phaseColor.luminance() > 0.45f) Color.Black else Color.White

    ElevatedCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Stage & Phase Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = ContinuousTimerUiResolver.resolvePhaseBadgeLabel(
                            phase = snapshot.phase,
                            isWarmupStage = isWarmupStage
                        ).uppercase(Locale.getDefault()),
                        color = badgeFg,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Spacer(Modifier.width(8.dp))

                val stageLabel = ContinuousTimerUiResolver.formatStagePositionHeader(snapshot)
                Text(
                    text = stageLabel,
                    style = tabularStyle(MaterialTheme.typography.labelLarge),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }

            if (snapshot.phase == TimerPhase.FINISHED) {
                FinishedStageContent(
                    snapshot = snapshot,
                    onAddAnotherMode = { handleAddStage(true) },
                    onDoneReset = { timerEngine.stopAndClearAll() }
                )
            } else {
                // Hero Progress Gauge + Primary Tabular Clock
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(216.dp)
                ) {
                    val progress = if (snapshot.roundTotalSeconds > 0) {
                        (snapshot.roundSecondsElapsed.toFloat() / snapshot.roundTotalSeconds.toFloat()).coerceIn(0f, 1f)
                    } else 0f

                    CircularProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxSize(),
                        color = phaseColor,
                        strokeWidth = 12.dp,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 18.dp)
                    ) {
                        Text(
                            text = ContinuousTimerUiResolver.formatPrimaryClock(snapshot),
                            style = tabularStyle(
                                TextStyle(
                                    fontSize = 48.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            ),
                            maxLines = 1
                        )

                        if (snapshot.phase != TimerPhase.TRANSITION) {
                            Text(
                                text = "Round ${snapshot.currentRound} of ${snapshot.totalRounds}",
                                style = tabularStyle(MaterialTheme.typography.titleSmall),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        val hint = ContinuousTimerUiResolver.formatSecondaryClockHint(snapshot)
                        if (hint != null) {
                            Text(
                                text = hint,
                                style = tabularStyle(MaterialTheme.typography.labelMedium),
                                color = if (snapshot.phase == TimerPhase.TRANSITION) {
                                    phaseColor
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                val alertControlsState = ContinuousTimerUiResolver.resolveLiveAlertControlsUiState(snapshot)
                if (alertControlsState.showControls) {
                    LiveTimerAlertPills(
                        alertState = alertControlsState,
                        onToggleSound = {
                            val nextEnabled = !alertControlsState.soundEnabled
                            timerEngine.setSoundEnabled(nextEnabled)
                            liveAnnouncement = if (nextEnabled) "Audio beeps enabled" else "Audio beeps disabled"
                        },
                        onToggleVibration = {
                            val nextEnabled = !alertControlsState.vibrationEnabled
                            timerEngine.setVibrationEnabled(nextEnabled)
                            liveAnnouncement = if (nextEnabled) "Vibration enabled" else "Vibration disabled"
                        }
                    )
                }

                if (snapshot.phase == TimerPhase.TRANSITION) {
                    val queued = snapshot.queuedNextStage
                    if (queued != null) {
                        val nextTitle = queued.config.workoutLabel.ifBlank { queued.config.mode.label }
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, phaseColor.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                    Text(
                                        text = "Up Next: $nextTitle",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = phaseColor,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = ContinuousTimerUiResolver.formatCompactModeSummary(
                                            queued.config.copy(workoutLabel = "")
                                        ),
                                        style = tabularStyle(MaterialTheme.typography.bodyMedium),
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = ContinuousTimerUiResolver.formatTransitionStartingLine(queued),
                                        style = tabularStyle(MaterialTheme.typography.bodySmall),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    IconButton(
                                        onClick = { handleEditStage(queued) },
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit upcoming stage")
                                    }
                                    IconButton(
                                        onClick = { handleRemoveStage(queued.id) },
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "Remove upcoming stage",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }

                        val remainingTail = snapshot.queuedStages.drop(1)
                        if (snapshot.queuedStages.size >= 2 && onOpenReorderQueue != null) {
                            OrderAndRecoveryChipBar(
                                sectionLabel = "QUEUE ORDER (${snapshot.queuedStages.size})",
                                canReorder = true,
                                removedCount = 0,
                                onOpenReorder = onOpenReorderQueue,
                                onOpenRecentlyRemoved = {}
                            )
                        }
                        if (remainingTail.isNotEmpty()) {
                            var expandTail by rememberSaveable { mutableStateOf(false) }
                            OutlinedButton(
                                onClick = { expandTail = !expandTail },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = if (expandTail) {
                                        "Hide Following Blocks (${remainingTail.size})"
                                    } else {
                                        "Remaining Queue (+${remainingTail.size} more)"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = if (expandTail) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = null
                                )
                            }
                            AnimatedVisibility(visible = expandTail) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val showMoveControls = snapshot.queuedStages.size >= 2
                                    remainingTail.forEachIndexed { idx, tailStage ->
                                        key(tailStage.id) {
                                            QueueTimelineStageCard(
                                                positionInQueue = idx + 2,
                                                stage = tailStage,
                                                onEdit = { handleEditStage(tailStage) },
                                                onRemove = { handleRemoveStage(tailStage.id) },
                                                onEditTransition = { openStageTransitionDialog(tailStage) },
                                                showMoveControls = showMoveControls,
                                                canMoveUp = true,
                                                canMoveDown = idx < remainingTail.lastIndex,
                                                onMoveUp = {
                                                    if (onMoveQueuedStage != null) {
                                                        onMoveQueuedStage(tailStage.id, -1)
                                                    } else {
                                                        timerEngine.moveQueuedStage(tailStage.id, -1)
                                                    }
                                                },
                                                onMoveDown = {
                                                    if (onMoveQueuedStage != null) {
                                                        onMoveQueuedStage(tailStage.id, +1)
                                                    } else {
                                                        timerEngine.moveQueuedStage(tailStage.id, +1)
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Live Transition Clock Steppers
                    LiveStepperRow(
                        label = "Transition Clock",
                        stepSeconds = 15,
                        currentSeconds = snapshot.roundSecondsRemaining,
                        isCustomized = false,
                        canDecrement = snapshot.roundSecondsRemaining > 0,
                        canIncrement = snapshot.roundSecondsRemaining < 3600,
                        decrementContentDescription = "Decrease transition clock by 15 seconds",
                        incrementContentDescription = "Increase transition clock by 15 seconds",
                        valueContentDescription = "Edit transition clock duration, currently ${ContinuousTimerUiResolver.formatDurationChip(snapshot.roundSecondsRemaining)}",
                        onDecrement = { timerEngine.adjustTransitionRemaining(-15) },
                        onIncrement = { timerEngine.adjustTransitionRemaining(15) },
                        onValueClick = {
                            val capturedContext = IntervalDialogContext(
                                phase = snapshot.phase,
                                currentRound = snapshot.currentRound,
                                completedStagesCount = snapshot.completedStagesCount
                            )
                            dialogTarget = NumericDialogTarget(
                                title = "Edit Transition Remaining",
                                initialSeconds = snapshot.roundSecondsRemaining,
                                minSeconds = 0,
                                maxSeconds = 3600,
                                quickPresetSeconds = ContinuousTimerUiResolver.QUICK_TRANSITION_SECONDS,
                                boundContext = capturedContext,
                                onConfirm = { secs ->
                                    val live = timerEngine.snapshot.value
                                    val liveContext = IntervalDialogContext(
                                        phase = live.phase,
                                        currentRound = live.currentRound,
                                        completedStagesCount = live.completedStagesCount
                                    )
                                    if (liveContext == capturedContext) {
                                        timerEngine.setTransitionRemaining(secs)
                                        val after = timerEngine.snapshot.value
                                        if (after.phase == TimerPhase.TRANSITION) {
                                            liveAnnouncement = "Transition clock updated to ${ContinuousTimerUiResolver.formatDurationChip(after.roundSecondsRemaining)}"
                                        }
                                    }
                                }
                            )
                        }
                    )

                    if (bulkTransitionState.showControls) {
                        val bulkDesc = if (bulkTransitionState.isMixed) {
                            "Edit ${bulkTransitionState.spokenLabel}, currently mixed"
                        } else {
                            "Edit ${bulkTransitionState.spokenLabel}, currently ${bulkTransitionState.displayValueLabel}"
                        }
                        LiveStepperRow(
                            label = "${bulkTransitionState.label} (${bulkTransitionState.eligibleCount})",
                            stepSeconds = bulkTransitionState.stepSeconds,
                            currentSeconds = bulkTransitionState.uniformSeconds ?: 0,
                            valueLabelOverride = if (bulkTransitionState.isMixed) "Mixed" else null,
                            isCustomized = bulkTransitionState.isMixed,
                            baselineDeltaLabel = if (bulkTransitionState.isMixed) {
                                "Mixed — ±15s shifts each, tap to unify"
                            } else {
                                null
                            },
                            canDecrement = bulkTransitionState.canDecrement,
                            canIncrement = bulkTransitionState.canIncrement,
                            decrementContentDescription = "Decrease ${bulkTransitionState.spokenLabel} by ${bulkTransitionState.stepSeconds} seconds",
                            incrementContentDescription = "Increase ${bulkTransitionState.spokenLabel} by ${bulkTransitionState.stepSeconds} seconds",
                            valueContentDescription = bulkDesc,
                            onDecrement = {
                                timerEngine.adjustUpcomingTransitions(-bulkTransitionState.stepSeconds)
                                announceBulkTransitionChange()
                            },
                            onIncrement = {
                                timerEngine.adjustUpcomingTransitions(bulkTransitionState.stepSeconds)
                                announceBulkTransitionChange()
                            },
                            onValueClick = openBulkTransitionsDialog
                        )
                    }

                    OutlinedButton(
                        onClick = { handleAddStage(false) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Stage to Queue", fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    // Live Rounds + Carry-Forward Remaining-Sets Adjustment Panel
                    val liveState = ContinuousTimerUiResolver.resolveLiveAdjustmentUiState(snapshot)
                    val announceWorkChange: () -> Unit = {
                        val updated = ContinuousTimerUiResolver.resolveLiveAdjustmentUiState(timerEngine.snapshot.value)
                        val spokenTarget = when {
                            updated.showTabataRemainingRestRow -> "Remaining work"
                            updated.remainingRoundsCount <= 1 -> "Remaining set"
                            else -> "Remaining sets"
                        }
                        val formatted = ContinuousTimerUiResolver.formatDurationChip(updated.effectiveRemainingWorkSeconds)
                        liveAnnouncement = "$spokenTarget ${updated.remainingRangeSpokenLabel} updated to $formatted"
                    }
                    val announceRestChange: () -> Unit = {
                        val updated = ContinuousTimerUiResolver.resolveLiveAdjustmentUiState(timerEngine.snapshot.value)
                        val formatted = ContinuousTimerUiResolver.formatDurationChip(updated.effectiveRemainingRestSeconds)
                        liveAnnouncement = "Remaining rest ${updated.remainingRangeSpokenLabel} updated to $formatted"
                    }

                    val currentIntervalState = ContinuousTimerUiResolver.resolveCurrentIntervalAdjustmentUiState(snapshot)
                    val announceCurrentIntervalChange: () -> Unit = {
                        val updated = ContinuousTimerUiResolver.resolveCurrentIntervalAdjustmentUiState(timerEngine.snapshot.value)
                        if (updated.showControls) {
                            val formatted = ContinuousTimerUiResolver.formatDurationChip(updated.currentRemainingSeconds)
                            val spokenTarget = updated.spokenLabel.replaceFirstChar { it.uppercaseChar() }
                            liveAnnouncement = "$spokenTarget updated to $formatted"
                        }
                    }

                    if (currentIntervalState.showControls) {
                        val currentFormatted = ContinuousTimerUiResolver.formatDurationChip(currentIntervalState.currentRemainingSeconds)
                        LiveStepperRow(
                            label = currentIntervalState.label,
                            stepSeconds = currentIntervalState.stepSeconds,
                            currentSeconds = currentIntervalState.currentRemainingSeconds,
                            isCustomized = false,
                            canDecrement = currentIntervalState.canDecrement,
                            canIncrement = currentIntervalState.canIncrement,
                            decrementContentDescription = "Decrease ${currentIntervalState.spokenLabel} remaining time by ${currentIntervalState.stepSeconds} seconds",
                            incrementContentDescription = "Increase ${currentIntervalState.spokenLabel} remaining time by ${currentIntervalState.stepSeconds} seconds",
                            valueContentDescription = "Edit ${currentIntervalState.spokenLabel} remaining time, currently $currentFormatted",
                            onDecrement = {
                                timerEngine.adjustCurrentIntervalRemaining(-currentIntervalState.stepSeconds)
                                announceCurrentIntervalChange()
                            },
                            onIncrement = {
                                timerEngine.adjustCurrentIntervalRemaining(currentIntervalState.stepSeconds)
                                announceCurrentIntervalChange()
                            },
                            onValueClick = {
                                val capturedContext = IntervalDialogContext(
                                    phase = snapshot.phase,
                                    currentRound = snapshot.currentRound,
                                    completedStagesCount = snapshot.completedStagesCount
                                )
                                dialogTarget = NumericDialogTarget(
                                    title = currentIntervalState.dialogTitle,
                                    initialSeconds = currentIntervalState.currentRemainingSeconds,
                                    minSeconds = currentIntervalState.minSeconds,
                                    maxSeconds = currentIntervalState.maxSeconds,
                                    helperText = "Applies only to ${currentIntervalState.spokenLabel} (future rounds unchanged). Enter ${currentIntervalState.minSeconds}s–${currentIntervalState.maxSeconds}s.",
                                    boundContext = capturedContext,
                                    onConfirm = { secs ->
                                        val live = timerEngine.snapshot.value
                                        val liveContext = IntervalDialogContext(
                                            phase = live.phase,
                                            currentRound = live.currentRound,
                                            completedStagesCount = live.completedStagesCount
                                        )
                                        if (liveContext == capturedContext) {
                                            timerEngine.setCurrentIntervalRemaining(secs)
                                            announceCurrentIntervalChange()
                                        }
                                    }
                                )
                            }
                        )
                    }

                    if (liveState.showRoundControls) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Rounds",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = { timerEngine.adjustTotalRounds(-1) },
                                        enabled = liveState.canDecrementRounds,
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp)
                                    ) {
                                        Icon(Icons.Filled.Remove, contentDescription = "Decrease total rounds")
                                    }

                                    Text(
                                        text = "${snapshot.currentRound} / ${snapshot.totalRounds}",
                                        style = tabularStyle(MaterialTheme.typography.titleMedium),
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    )

                                    FilledTonalButton(
                                        onClick = { timerEngine.adjustTotalRounds(1) },
                                        enabled = liveState.canIncrementRounds,
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp)
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = "Increase total rounds")
                                    }
                                }
                            }

                            if (liveState.lastRoundHint != null) {
                                Text(
                                    text = liveState.lastRoundHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else if (liveState.canEditRemainingRounds) {
                                val rangeLabel = liveState.remainingRangeLabel
                                val rangeSpoken = liveState.remainingRangeSpokenLabel
                                val isSingleRemaining = liveState.remainingRoundsCount <= 1
                                val workRowLabel = when {
                                    liveState.showTabataRemainingRestRow -> "Remaining Work ($rangeLabel)"
                                    isSingleRemaining -> "Remaining Set ($rangeLabel)"
                                    else -> "Remaining Sets ($rangeLabel)"
                                }
                                val workScopeNoun = when {
                                    liveState.showTabataRemainingRestRow -> "remaining work"
                                    isSingleRemaining -> "remaining set"
                                    else -> "remaining sets"
                                }
                                val workDeltaLabel = ContinuousTimerUiResolver.formatRemainingOverrideDelta(
                                    deltaSeconds = liveState.workDeltaFromBaseSeconds,
                                    baseSeconds = liveState.baseWorkSeconds,
                                    isWaveShift = snapshot.activeConfig.isWaveEmom
                                )
                                val workFormatted = ContinuousTimerUiResolver.formatDurationChip(liveState.effectiveRemainingWorkSeconds)
                                val workChipDesc = if (workDeltaLabel != null) {
                                    "Edit $workScopeNoun $rangeSpoken duration, currently $workFormatted, $workDeltaLabel"
                                } else {
                                    "Edit $workScopeNoun $rangeSpoken duration, currently $workFormatted"
                                }

                                val isWaveEmom = snapshot.activeConfig.isWaveEmom
                                val workMinSeconds = if (isWaveEmom) {
                                    snapshot.activeConfig.minPerRoundSeconds()
                                } else {
                                    5
                                }
                                val workMaxSeconds = if (isWaveEmom) {
                                    snapshot.activeConfig.maxPerRoundSeconds()
                                } else {
                                    86400
                                }
                                val helperBoundsText = when {
                                    snapshot.activeConfig.isSetSetupSchedule ->
                                        "Range 0:05–30:00 (shifts remaining sets together)."
                                    isWaveEmom ->
                                        "Range 0:30–10:00 (shifts remaining wave rounds together)."
                                    else -> "Minimum 5s."
                                }

                                LiveStepperRow(
                                    label = workRowLabel,
                                    stepSeconds = liveState.stepSeconds,
                                    currentSeconds = liveState.effectiveRemainingWorkSeconds,
                                    isCustomized = liveState.isRemainingWorkCustomized,
                                    baselineDeltaLabel = workDeltaLabel,
                                    onResetToBaseline = {
                                        timerEngine.resetRemainingRoundsDuration()
                                        announceWorkChange()
                                    },
                                    canDecrement = liveState.effectiveRemainingWorkSeconds > workMinSeconds,
                                    canIncrement = liveState.effectiveRemainingWorkSeconds < workMaxSeconds,
                                    decrementContentDescription = "Decrease $workScopeNoun by ${liveState.stepSeconds} seconds",
                                    incrementContentDescription = "Increase $workScopeNoun by ${liveState.stepSeconds} seconds",
                                    valueContentDescription = workChipDesc,
                                    resetContentDescription = "Reset $workScopeNoun to ${ContinuousTimerUiResolver.formatDurationChip(liveState.baseWorkSeconds)}",
                                    onDecrement = {
                                        timerEngine.adjustRemainingRoundsDuration(-liveState.stepSeconds)
                                        announceWorkChange()
                                    },
                                    onIncrement = {
                                        timerEngine.adjustRemainingRoundsDuration(liveState.stepSeconds)
                                        announceWorkChange()
                                    },
                                    onValueClick = {
                                        dialogTarget = NumericDialogTarget(
                                            title = workRowLabel,
                                            initialSeconds = liveState.effectiveRemainingWorkSeconds,
                                            minSeconds = workMinSeconds,
                                            maxSeconds = workMaxSeconds,
                                            helperText = "Applies to $workScopeNoun $rangeLabel (current set R${snapshot.currentRound} continues unchanged). $helperBoundsText",
                                            onConfirm = { secs ->
                                                timerEngine.setRemainingRoundsDuration(secs)
                                                announceWorkChange()
                                            }
                                        )
                                    }
                                )

                                if (liveState.showTabataRemainingRestRow) {
                                    val restRowLabel = "Remaining Rest ($rangeLabel)"
                                    val restDeltaLabel = ContinuousTimerUiResolver.formatRemainingOverrideDelta(
                                        deltaSeconds = liveState.restDeltaFromBaseSeconds,
                                        baseSeconds = liveState.baseRestSeconds
                                    )
                                    val restFormatted = ContinuousTimerUiResolver.formatDurationChip(liveState.effectiveRemainingRestSeconds)
                                    val restChipDesc = if (restDeltaLabel != null) {
                                        "Edit remaining rest $rangeSpoken duration, currently $restFormatted, $restDeltaLabel"
                                    } else {
                                        "Edit remaining rest $rangeSpoken duration, currently $restFormatted"
                                    }

                                    LiveStepperRow(
                                        label = restRowLabel,
                                        stepSeconds = liveState.stepSeconds,
                                        currentSeconds = liveState.effectiveRemainingRestSeconds,
                                        isCustomized = liveState.isRemainingRestCustomized,
                                        baselineDeltaLabel = restDeltaLabel,
                                        onResetToBaseline = {
                                            timerEngine.resetRemainingRoundsRestDuration()
                                            announceRestChange()
                                        },
                                        canDecrement = liveState.effectiveRemainingRestSeconds > 0,
                                        canIncrement = liveState.effectiveRemainingRestSeconds < 3600,
                                        decrementContentDescription = "Decrease remaining rest by ${liveState.stepSeconds} seconds",
                                        incrementContentDescription = "Increase remaining rest by ${liveState.stepSeconds} seconds",
                                        valueContentDescription = restChipDesc,
                                        resetContentDescription = "Reset remaining rest to ${ContinuousTimerUiResolver.formatDurationChip(liveState.baseRestSeconds)}",
                                        onDecrement = {
                                            timerEngine.adjustRemainingRoundsRestDuration(-liveState.stepSeconds)
                                            announceRestChange()
                                        },
                                        onIncrement = {
                                            timerEngine.adjustRemainingRoundsRestDuration(liveState.stepSeconds)
                                            announceRestChange()
                                        },
                                        onValueClick = {
                                            dialogTarget = NumericDialogTarget(
                                                title = restRowLabel,
                                                initialSeconds = liveState.effectiveRemainingRestSeconds,
                                                minSeconds = 0,
                                                maxSeconds = 3600,
                                                helperText = "Applies to remaining rest $rangeLabel (current set R${snapshot.currentRound} continues unchanged). Minimum 0s (0s skips Rest).",
                                                onConfirm = { secs ->
                                                    timerEngine.setRemainingRoundsRestDuration(secs)
                                                    announceRestChange()
                                                }
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (bulkTransitionState.showControls) {
                        val bulkDesc = if (bulkTransitionState.isMixed) {
                            "Edit ${bulkTransitionState.spokenLabel}, currently mixed"
                        } else {
                            "Edit ${bulkTransitionState.spokenLabel}, currently ${bulkTransitionState.displayValueLabel}"
                        }
                        LiveStepperRow(
                            label = "${bulkTransitionState.label} (${bulkTransitionState.eligibleCount})",
                            stepSeconds = bulkTransitionState.stepSeconds,
                            currentSeconds = bulkTransitionState.uniformSeconds ?: 0,
                            valueLabelOverride = if (bulkTransitionState.isMixed) "Mixed" else null,
                            isCustomized = bulkTransitionState.isMixed,
                            baselineDeltaLabel = if (bulkTransitionState.isMixed) {
                                "Mixed — ±15s shifts each, tap to unify"
                            } else {
                                null
                            },
                            canDecrement = bulkTransitionState.canDecrement,
                            canIncrement = bulkTransitionState.canIncrement,
                            decrementContentDescription = "Decrease ${bulkTransitionState.spokenLabel} by ${bulkTransitionState.stepSeconds} seconds",
                            incrementContentDescription = "Increase ${bulkTransitionState.spokenLabel} by ${bulkTransitionState.stepSeconds} seconds",
                            valueContentDescription = bulkDesc,
                            onDecrement = {
                                timerEngine.adjustUpcomingTransitions(-bulkTransitionState.stepSeconds)
                                announceBulkTransitionChange()
                            },
                            onIncrement = {
                                timerEngine.adjustUpcomingTransitions(bulkTransitionState.stepSeconds)
                                announceBulkTransitionChange()
                            },
                            onValueClick = openBulkTransitionsDialog
                        )
                    }

                    // Live Multi-Stage Up Next & Expandable Queue Section
                    ActiveTimerQueueSection(
                        queuedStages = snapshot.queuedStages,
                        onEditStage = handleEditStage,
                        onRemoveStage = handleRemoveStage,
                        onAddStage = { handleAddStage(false) },
                        onMoveStage = { id, delta ->
                            if (onMoveQueuedStage != null) {
                                onMoveQueuedStage(id, delta)
                            } else {
                                timerEngine.moveQueuedStage(id, delta)
                            }
                        },
                        onOpenReorderQueue = onOpenReorderQueue,
                        onEditStageTransition = openStageTransitionDialog
                    )
                }

                // Total Elapsed & Remaining Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Total Elapsed", style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = ContinuousTimerUiResolver.formatClock(snapshot.totalSecondsElapsed),
                            style = tabularStyle(MaterialTheme.typography.titleMedium),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Total Remaining", style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = ContinuousTimerUiResolver.formatClock(snapshot.totalSecondsRemaining),
                            style = tabularStyle(MaterialTheme.typography.titleMedium),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (finishEtaState != null) {
                    WorkoutFinishEtaStrip(etaState = finishEtaState)
                }

                HorizontalDivider()

                // Compact Anti-Wrap 3-Pill Horizontal Transport Row (360dp + fontScale 1.3x safe)
                val fontScale = LocalDensity.current.fontScale
                val showIcons = fontScale < 1.25f

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val onResetClick: () -> Unit = {
                        if (ContinuousTimerUiResolver.shouldConfirmReset(snapshot)) {
                            showResetConfirm = true
                        } else {
                            timerEngine.reset()
                        }
                    }

                    // 1. Left Pill: Reset
                    TransportOutlinedPill(
                        label = "Reset",
                        icon = Icons.Filled.Refresh,
                        showIcon = showIcons,
                        onClick = onResetClick,
                        modifier = Modifier.weight(0.92f)
                    )

                    if (snapshot.phase == TimerPhase.TRANSITION) {
                        // 2. Middle Prominent Pill: Start Now (promotes Stage 2 immediately even if paused)
                        TransportPrimaryPill(
                            label = "Start Now",
                            icon = Icons.Filled.SkipNext,
                            showIcon = showIcons,
                            containerColor = phaseColor,
                            contentColor = onPhaseBtnText,
                            onClick = {
                                timerEngine.skipRound()
                                onStartService()
                            },
                            modifier = Modifier.weight(1.18f)
                        )

                        // 3. Right Pill: Pause / Resume Transition
                        TransportOutlinedPill(
                            label = if (snapshot.isRunning) "Pause" else "Resume",
                            icon = if (snapshot.isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            showIcon = showIcons,
                            onClick = {
                                if (snapshot.isRunning) {
                                    timerEngine.pause()
                                } else {
                                    timerEngine.start()
                                    onStartService()
                                }
                            },
                            modifier = Modifier.weight(0.95f)
                        )
                    } else {
                        // 2. Middle Prominent Pill: Pause / Resume
                        TransportPrimaryPill(
                            label = if (snapshot.isRunning) "Pause" else "Resume",
                            icon = if (snapshot.isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            showIcon = showIcons,
                            containerColor = phaseColor,
                            contentColor = onPhaseBtnText,
                            onClick = {
                                if (snapshot.isRunning) {
                                    timerEngine.pause()
                                } else {
                                    timerEngine.start()
                                    onStartService()
                                }
                            },
                            modifier = Modifier.weight(1.08f)
                        )

                        // 3. Right Pill: Skip / Next Stage (always actionable in WORK/REST/PREP)
                        TransportOutlinedPill(
                            label = ContinuousTimerUiResolver.resolveSkipActionLabel(snapshot),
                            icon = Icons.Filled.SkipNext,
                            showIcon = showIcons,
                            onClick = {
                                timerEngine.skipRound()
                                if (timerEngine.snapshot.value.isRunning) {
                                    onStartService()
                                }
                            },
                            modifier = Modifier.weight(1.0f)
                        )
                    }
                }
            }
        }
    }

    dialogTarget?.let { target ->
        DurationTapToTypeDialog(
            title = target.title,
            initialSeconds = target.initialSeconds,
            minSeconds = target.minSeconds,
            maxSeconds = target.maxSeconds,
            helperText = target.helperText,
            quickPresetSeconds = target.quickPresetSeconds,
            onDismiss = { dialogTarget = null },
            onConfirm = target.onConfirm
        )
    }

    if (showResetConfirm) {
        ResetTimerConfirmDialog(
            hasQueuedNext = snapshot.queuedNextStage != null,
            queuedCount = snapshot.queuedStages.size,
            onDismiss = { showResetConfirm = false },
            onRestartCurrentOnly = {
                timerEngine.restartCurrentStage()
                onStartService()
            },
            onStopAndClearAll = {
                timerEngine.stopAndClearAll()
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveTimerAlertPills(
    alertState: LiveAlertControlsUiState,
    onToggleSound: () -> Unit,
    onToggleVibration: () -> Unit,
    modifier: Modifier = Modifier
) {
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        iconColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = alertState.soundEnabled,
            onClick = onToggleSound,
            shape = RoundedCornerShape(999.dp),
            colors = chipColors,
            border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = alertState.soundEnabled,
                borderColor = MaterialTheme.colorScheme.outlineVariant,
                selectedBorderColor = MaterialTheme.colorScheme.primary,
                selectedBorderWidth = 1.5.dp
            ),
            leadingIcon = {
                Icon(
                    imageVector = if (alertState.soundEnabled) {
                        Icons.AutoMirrored.Filled.VolumeUp
                    } else {
                        Icons.AutoMirrored.Filled.VolumeOff
                    },
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            },
            label = {
                Text(
                    text = "Audio",
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            },
            modifier = Modifier
                .heightIn(min = 48.dp)
                .semantics { contentDescription = alertState.soundContentDescription }
        )

        FilterChip(
            selected = alertState.vibrationEnabled,
            onClick = onToggleVibration,
            shape = RoundedCornerShape(999.dp),
            colors = chipColors,
            border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = alertState.vibrationEnabled,
                borderColor = MaterialTheme.colorScheme.outlineVariant,
                selectedBorderColor = MaterialTheme.colorScheme.primary,
                selectedBorderWidth = 1.5.dp
            ),
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Vibration,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            },
            label = {
                Text(
                    text = "Vibrate",
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            },
            modifier = Modifier
                .heightIn(min = 48.dp)
                .semantics { contentDescription = alertState.vibrationContentDescription }
        )
    }
}

@Composable
private fun FinishedStageContent(
    snapshot: TimerSnapshot,
    onAddAnotherMode: () -> Unit,
    onDoneReset: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = ContinuousTimerUiResolver.formatClock(snapshot.totalSecondsElapsed),
            style = tabularStyle(
                TextStyle(
                    fontSize = 46.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            )
        )
        Text(
            text = "Total Workout Time • ${snapshot.completedStagesCount + 1} stage${if (snapshot.completedStagesCount > 0) "s" else ""} completed",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(4.dp))

        Button(
            onClick = onAddAnotherMode,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(999.dp)
        ) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Add Another Mode",
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }

        OutlinedButton(
            onClick = onDoneReset,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(999.dp)
        ) {
            Icon(Icons.Filled.Refresh, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Done / Reset",
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun LiveStepperRow(
    label: String,
    stepSeconds: Int,
    currentSeconds: Int,
    isCustomized: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onValueClick: () -> Unit,
    valueLabelOverride: String? = null,
    baselineDeltaLabel: String? = null,
    onResetToBaseline: (() -> Unit)? = null,
    canDecrement: Boolean = true,
    canIncrement: Boolean = true,
    decrementContentDescription: String = "Decrease $label by $stepSeconds seconds",
    incrementContentDescription: String = "Increase $label by $stepSeconds seconds",
    valueContentDescription: String = "Edit $label duration, currently ${ContinuousTimerUiResolver.formatDurationChip(currentSeconds)}",
    resetContentDescription: String = "Reset $label to original duration"
) {
    val chipContainer = if (isCustomized) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val chipContent = if (isCustomized) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val chipIconTint = if (isCustomized) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val chipBorder = if (isCustomized) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
    } else {
        null
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = label,
                    style = tabularStyle(MaterialTheme.typography.labelLarge),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                AnimatedVisibility(visible = isCustomized && !baselineDeltaLabel.isNullOrBlank()) {
                    Text(
                        text = baselineDeltaLabel.orEmpty(),
                        style = tabularStyle(MaterialTheme.typography.labelSmall),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            AnimatedVisibility(visible = isCustomized && onResetToBaseline != null) {
                TextButton(
                    onClick = { onResetToBaseline?.invoke() },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = resetContentDescription }
                ) {
                    Text(
                        text = "Reset",
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = onDecrement,
                enabled = canDecrement,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .semantics { contentDescription = decrementContentDescription },
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                Text(
                    text = "-${stepSeconds}s",
                    style = tabularStyle(MaterialTheme.typography.labelLarge),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Surface(
                onClick = onValueClick,
                shape = RoundedCornerShape(10.dp),
                color = chipContainer,
                contentColor = chipContent,
                border = chipBorder,
                modifier = Modifier
                    .weight(1.2f)
                    .defaultMinSize(minWidth = 88.dp, minHeight = 48.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = valueContentDescription
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = valueLabelOverride ?: ContinuousTimerUiResolver.formatDurationChip(currentSeconds),
                        style = tabularStyle(MaterialTheme.typography.titleMedium),
                        fontWeight = FontWeight.Bold,
                        color = chipContent,
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = chipIconTint
                    )
                }
            }

            FilledTonalButton(
                onClick = onIncrement,
                enabled = canIncrement,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .semantics { contentDescription = incrementContentDescription },
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                Text(
                    text = "+${stepSeconds}s",
                    style = tabularStyle(MaterialTheme.typography.labelLarge),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun TransportPrimaryPill(
    label: String,
    icon: ImageVector,
    showIcon: Boolean,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        shape = RoundedCornerShape(999.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
        modifier = modifier.height(52.dp)
    ) {
        if (showIcon) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = label,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TransportOutlinedPill(
    label: String,
    icon: ImageVector,
    showIcon: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
        modifier = modifier.height(52.dp)
    ) {
        if (showIcon) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = label,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
