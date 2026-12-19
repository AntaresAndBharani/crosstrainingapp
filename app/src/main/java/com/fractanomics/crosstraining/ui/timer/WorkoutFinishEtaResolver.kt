package com.fractanomics.crosstraining.ui.timer

import androidx.compose.runtime.Immutable
import com.fractanomics.crosstraining.data.model.SessionTimingFormatter
import com.fractanomics.crosstraining.data.model.SessionWithBlocks
import java.time.ZoneId
import java.util.Locale

/** Historical finish-time benchmark projected from the most recent timed session of the same Daily Routine. */
@Immutable
data class LastRoutineEta(
    val finishEpochMillis: Long,
    val formattedClockTime: String,
    val overtimeMinutes: Int,
    val overtimeDeltaLabel: String?,
    val isOvertime: Boolean
)

/** Pure read-only UI projection of workout clock-time finish estimates. */
@Immutable
data class WorkoutFinishEtaUiState(
    val timerFinishEpochMillis: Long,
    val timerFinishFormatted: String,
    val lastRoutineEta: LastRoutineEta? = null,
    val isPaused: Boolean = false
)

/**
 * Pure deterministic resolver computing:
 * 1. **Timer ETA** — wall-clock finish time based on the current timer queue / remaining countdown.
 * 2. **Last-time ETA** — whole-workout benchmark based on the most recent saved timed session of
 *    the same Daily Routine (`startedAt + lastDuration`, or `now + lastDuration` before starting).
 *
 * All functions accept explicit `nowMillis` and `zone` parameters for deterministic JVM testing.
 */
object WorkoutFinishEtaResolver {

    const val MIN_VALID_SESSION_DURATION_SECONDS = 60

    /**
     * Finds the whole-workout duration (seconds) of the most recent saved timed session matching
     * [loadedRoutineId] strictly on `Session.dailyRoutineId`, excluding [excludeSessionId] and any
     * session shorter than [MIN_VALID_SESSION_DURATION_SECONDS].
     */
    fun resolveLastRoutineDurationSeconds(
        sessions: List<SessionWithBlocks>,
        loadedRoutineId: Long?,
        excludeSessionId: Long? = null
    ): Int? {
        if (loadedRoutineId == null || loadedRoutineId <= 0L) return null
        return sessions
            .asSequence()
            .filter { sw ->
                val s = sw.session
                s.dailyRoutineId == loadedRoutineId &&
                    (excludeSessionId == null || s.id != excludeSessionId) &&
                    (s.durationSeconds ?: 0) >= MIN_VALID_SESSION_DURATION_SECONDS
            }
            .sortedWith(
                compareByDescending<SessionWithBlocks> { it.session.date }
                    .thenByDescending { it.session.endedAtEpochMillis ?: it.session.startedAtEpochMillis ?: Long.MIN_VALUE }
                    .thenByDescending { it.session.startedAtEpochMillis ?: Long.MIN_VALUE }
                    .thenByDescending { it.session.id }
            )
            .firstOrNull()
            ?.session
            ?.durationSeconds
    }

    /**
     * Computes pre-start (`TimerPhase.IDLE`) finish ETAs from the draft starting configuration and
     * queued stages, including `prepCountdownSeconds` (which [TimerEngine.totalSecondsRemaining]
     * excludes). Returns `null` when total planned duration is non-positive.
     */
    fun resolvePreStartEta(
        startingConfig: WorkoutTimerConfig,
        queuedStages: List<QueuedTimerStage>,
        lastRoutineDurationSeconds: Int?,
        sessionStartedAtEpochMillis: Long?,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): WorkoutFinishEtaUiState? {
        val queueSeconds = WorkoutTimerQueueBuilder.calculateQueueTotalSeconds(startingConfig, queuedStages)
        val prepSeconds = startingConfig.prepCountdownSeconds.coerceAtLeast(0)
        val remainingSeconds = queueSeconds + prepSeconds
        if (remainingSeconds <= 0) return null

        val timerFinishMillis = nowMillis + remainingSeconds * 1_000L
        return WorkoutFinishEtaUiState(
            timerFinishEpochMillis = timerFinishMillis,
            timerFinishFormatted = SessionTimingFormatter.formatClockTime(timerFinishMillis, zone),
            lastRoutineEta = buildLastRoutineEta(
                lastRoutineDurationSeconds = lastRoutineDurationSeconds,
                sessionStartedAtEpochMillis = sessionStartedAtEpochMillis,
                nowMillis = nowMillis,
                zone = zone
            ),
            isPaused = false
        )
    }

    /**
     * Computes live finish ETAs from an active [TimerSnapshot].
     * - Returns `null` during [TimerPhase.IDLE], [TimerPhase.FINISHED], or when remaining seconds <= 0.
     * - Adds `roundSecondsRemaining` during [TimerPhase.PREP] because
     *   [TimerEngine.calculateTotalSecondsRemaining] intentionally excludes the prep countdown.
     * - When no session start anchor is available (Edit/Copy timer sheets, or session timing
     *   disabled), the Last-time benchmark is anchored to the timer's own start
     *   (`nowMillis - totalSecondsElapsed`) instead of drifting with `nowMillis` mid-workout.
     */
    fun resolveLiveEta(
        snapshot: TimerSnapshot,
        lastRoutineDurationSeconds: Int?,
        sessionStartedAtEpochMillis: Long?,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): WorkoutFinishEtaUiState? {
        if (snapshot.phase == TimerPhase.IDLE || snapshot.phase == TimerPhase.FINISHED) return null
        val remainingSeconds = when (snapshot.phase) {
            TimerPhase.PREP -> snapshot.roundSecondsRemaining.coerceAtLeast(0) + snapshot.totalSecondsRemaining.coerceAtLeast(0)
            else -> snapshot.totalSecondsRemaining.coerceAtLeast(0)
        }
        if (remainingSeconds <= 0) return null

        val timerFinishMillis = nowMillis + remainingSeconds * 1_000L
        val benchmarkAnchorMillis = sessionStartedAtEpochMillis
            ?: (nowMillis - snapshot.totalSecondsElapsed.coerceAtLeast(0) * 1_000L)
        return WorkoutFinishEtaUiState(
            timerFinishEpochMillis = timerFinishMillis,
            timerFinishFormatted = SessionTimingFormatter.formatClockTime(timerFinishMillis, zone),
            lastRoutineEta = buildLastRoutineEta(
                lastRoutineDurationSeconds = lastRoutineDurationSeconds,
                sessionStartedAtEpochMillis = benchmarkAnchorMillis,
                nowMillis = nowMillis,
                zone = zone
            ),
            isPaused = !snapshot.isRunning
        )
    }

    internal fun buildLastRoutineEta(
        lastRoutineDurationSeconds: Int?,
        sessionStartedAtEpochMillis: Long?,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): LastRoutineEta? {
        if (lastRoutineDurationSeconds == null || lastRoutineDurationSeconds < MIN_VALID_SESSION_DURATION_SECONDS) {
            return null
        }
        val anchorMillis = sessionStartedAtEpochMillis ?: nowMillis
        val finishMillis = anchorMillis + lastRoutineDurationSeconds.toLong() * 1_000L
        val overtimeMinutes = if (nowMillis > finishMillis) {
            ((nowMillis - finishMillis) / 60_000L).toInt()
        } else {
            0
        }
        val overtimeLabel = formatOvertimeDelta(overtimeMinutes)
        return LastRoutineEta(
            finishEpochMillis = finishMillis,
            formattedClockTime = SessionTimingFormatter.formatClockTime(finishMillis, zone),
            overtimeMinutes = overtimeMinutes,
            overtimeDeltaLabel = overtimeLabel,
            isOvertime = overtimeMinutes >= 1
        )
    }

    /** Formats whole overtime minutes as `"+8m"` or `"+1h 05m"`, returning `null` for `<= 0`. */
    fun formatOvertimeDelta(overtimeMinutes: Int): String? {
        if (overtimeMinutes < 1) return null
        val h = overtimeMinutes / 60
        val m = overtimeMinutes % 60
        return if (h > 0) String.format(Locale.US, "+%dh %02dm", h, m) else "+${m}m"
    }

    /** Compact timer ETA segment for `InSessionTimerBar` (e.g., `"End ~11:30"`). */
    fun formatCompactBarTimerPart(state: WorkoutFinishEtaUiState): String =
        "End ~${state.timerFinishFormatted}"

    /** Compact last-time ETA segment for `InSessionTimerBar` (e.g., `"Last ~11:25"` or `"Last 11:20 (+8m)"`). */
    fun formatCompactBarLastPart(last: LastRoutineEta): String =
        if (last.isOvertime && last.overtimeDeltaLabel != null) {
            "Last ${last.formattedClockTime} (${last.overtimeDeltaLabel})"
        } else {
            "Last ~${last.formattedClockTime}"
        }

    /** Concise TalkBack description covering timer ETA, paused cue, and optional last-time benchmark. */
    fun formatAccessibilityDescription(state: WorkoutFinishEtaUiState): String = buildString {
        append("Estimated finish at ")
        append(state.timerFinishFormatted)
        if (state.isPaused) append(", paused")
        append('.')
        val last = state.lastRoutineEta
        if (last != null) {
            append(" Last time benchmark ")
            append(last.formattedClockTime)
            if (last.isOvertime) {
                append(", ")
                append(formatSpokenOvertime(last.overtimeMinutes))
                append(" over")
            }
            append('.')
        }
    }

    private fun formatSpokenOvertime(overtimeMinutes: Int): String {
        val h = overtimeMinutes / 60
        val m = overtimeMinutes % 60
        return when {
            h > 0 && m > 0 -> "$h ${if (h == 1) "hour" else "hours"} $m ${if (m == 1) "minute" else "minutes"}"
            h > 0 -> "$h ${if (h == 1) "hour" else "hours"}"
            else -> "$m ${if (m == 1) "minute" else "minutes"}"
        }
    }
}
