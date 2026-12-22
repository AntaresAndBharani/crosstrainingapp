package com.fractanomics.crosstraining.ui.components

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fractanomics.crosstraining.util.DailyRoutineTimerSpec
import kotlinx.coroutines.delay

enum class MicroTimerMode(val label: String) {
    INTRA_PAUSE("Intra-Set"),
    STATIC_HOLD("Hold"),
    SET_REST("Set Rest")
}

/**
 * Pure-Kotlin state snapshot for the decoupled ephemeral micro-timer.
 * Runs locally inside an active exercise card without mutating global `TimerEngine`.
 */
@Immutable
data class MicroTimerState(
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val mode: MicroTimerMode = MicroTimerMode.INTRA_PAUSE,
    val label: String = "",
    val totalSeconds: Int = 0,
    val remainingMillis: Long = 0L,
    val startedAtElapsedMillis: Long = 0L,
    val targetSetIndex: Int? = null
) {
    val remainingSecondsCeil: Int
        get() = ((remainingMillis + 999L) / 1000L).toInt().coerceAtLeast(0)

    val progress: Float
        get() {
            val totalMs = totalSeconds * 1000L
            if (totalMs <= 0L) return 0f
            return (1f - (remainingMillis.toFloat() / totalMs.toFloat())).coerceIn(0f, 1f)
        }
}

/** Pure-Kotlin reducer for [MicroTimerState] (100% JVM unit-testable). */
object MicroTimerReducer {

    fun start(
        mode: MicroTimerMode,
        label: String,
        durationSeconds: Int,
        nowElapsedMillis: Long,
        targetSetIndex: Int? = null
    ): MicroTimerState {
        val safeSec = durationSeconds.coerceAtLeast(1)
        return MicroTimerState(
            isActive = true,
            isPaused = false,
            mode = mode,
            label = label,
            totalSeconds = safeSec,
            remainingMillis = safeSec * 1000L,
            startedAtElapsedMillis = nowElapsedMillis,
            targetSetIndex = targetSetIndex
        )
    }

    fun tick(state: MicroTimerState, nowElapsedMillis: Long): MicroTimerState {
        if (!state.isActive || state.isPaused) return state
        val elapsed = (nowElapsedMillis - state.startedAtElapsedMillis).coerceAtLeast(0L)
        val totalMs = state.totalSeconds * 1000L
        val remaining = (totalMs - elapsed).coerceAtLeast(0L)
        return if (remaining <= 0L) {
            state.copy(isActive = false, isPaused = false, remainingMillis = 0L)
        } else {
            state.copy(remainingMillis = remaining)
        }
    }

    fun togglePause(state: MicroTimerState, nowElapsedMillis: Long): MicroTimerState {
        if (!state.isActive) return state
        return if (state.isPaused) {
            val elapsedBeforePause = (state.totalSeconds * 1000L - state.remainingMillis).coerceAtLeast(0L)
            state.copy(
                isPaused = false,
                startedAtElapsedMillis = nowElapsedMillis - elapsedBeforePause
            )
        } else {
            val ticked = tick(state, nowElapsedMillis)
            if (!ticked.isActive) ticked else ticked.copy(isPaused = true)
        }
    }

    fun adjustSeconds(state: MicroTimerState, deltaSeconds: Int, nowElapsedMillis: Long): MicroTimerState {
        if (!state.isActive) return state
        val currentRemaining = if (state.isPaused) state.remainingMillis else tick(state, nowElapsedMillis).remainingMillis
        val nextRemaining = (currentRemaining + deltaSeconds * 1000L).coerceAtLeast(1000L)
        val nextTotalSec = maxOf(state.totalSeconds, ((nextRemaining + 999L) / 1000L).toInt())
        val elapsedBefore = (nextTotalSec * 1000L - nextRemaining).coerceAtLeast(0L)
        return state.copy(
            totalSeconds = nextTotalSec,
            remainingMillis = nextRemaining,
            startedAtElapsedMillis = nowElapsedMillis - elapsedBefore
        )
    }

    fun skip(): MicroTimerState = MicroTimerState()
}

/**
 * Isolated leaf composable for intra-set pauses (`Rest-Pause`, `Myo-Reps`, `Cluster`),
 * isometric holds, and auto-started per-set `SET_REST` (when Wave timer is OFF).
 *
 * - Anchored to `SystemClock.elapsedRealtime()` for drift-free countdowns.
 * - Uses `focusProperties { canFocus = false }` so taps never steal IME focus from set inputs.
 * - Enforces `>= 48.dp` touch targets on all interactive controls.
 */
@Composable
fun EphemeralMicroTimer(
    state: MicroTimerState,
    onStateChange: (MicroTimerState) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val currentOnStateChange by androidx.compose.runtime.rememberUpdatedState(onStateChange)
    var clockTick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(state.isActive, state.isPaused, state.startedAtElapsedMillis, state.totalSeconds) {
        if (!state.isActive || state.isPaused) return@LaunchedEffect
        var lastReportedSec = state.remainingSecondsCeil
        while (true) {
            val now = SystemClock.elapsedRealtime()
            val next = MicroTimerReducer.tick(state, now)
            clockTick = now
            if (!next.isActive) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                currentOnStateChange(next)
                break
            } else if (next.remainingSecondsCeil != lastReportedSec) {
                lastReportedSec = next.remainingSecondsCeil
                currentOnStateChange(next)
            }
            delay(200L)
        }
    }

    AnimatedVisibility(
        visible = state.isActive,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier
    ) {
        val displaySeconds = remember(state, clockTick) { state.remainingSecondsCeil }
        val borderColor = if (state.mode == MicroTimerMode.SET_REST) {
            MaterialTheme.colorScheme.outlineVariant
        } else {
            MaterialTheme.colorScheme.primary
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .focusProperties { canFocus = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.label.ifBlank { state.mode.label },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = state.mode.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = DailyRoutineTimerSpec.formatSecondsMmSs(displaySeconds),
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            onStateChange(MicroTimerReducer.togglePause(state, SystemClock.elapsedRealtime()))
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .focusProperties { canFocus = false }
                    ) {
                        Icon(
                            imageVector = if (state.isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                            contentDescription = if (state.isPaused) "Resume timer" else "Pause timer"
                        )
                    }
                    val adjustDelta = if (state.mode == MicroTimerMode.SET_REST) 15 else 5
                    OutlinedButton(
                        onClick = {
                            onStateChange(MicroTimerReducer.adjustSeconds(state, adjustDelta, SystemClock.elapsedRealtime()))
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .focusProperties { canFocus = false }
                    ) {
                        Text("+${adjustDelta}s", style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"))
                    }
                    Button(
                        onClick = { onStateChange(MicroTimerReducer.skip()) },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .focusProperties { canFocus = false }
                    ) {
                        Icon(Icons.Filled.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Skip", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
