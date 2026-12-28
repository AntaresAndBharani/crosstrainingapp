package com.fractanomics.crosstraining.ui.timer

import androidx.compose.runtime.Immutable
import com.fractanomics.crosstraining.ui.draft.ActiveWorkoutDraftCodec
import java.util.UUID

/** Supported timer modes in CrossTraining. */
enum class TimerMode(
    val label: String,
    val description: String,
    val defaultRounds: Int,
    val liveStepSeconds: Int
) {
    EMOM("EMOM / ExMOM", "Every X minutes/seconds for N rounds", defaultRounds = 10, liveStepSeconds = 15),
    AMRAP("AMRAP", "As Many Rounds As Possible in set time", defaultRounds = 1, liveStepSeconds = 30),
    DEATH_BY("Death By", "Increasing reps every minute until failure", defaultRounds = 15, liveStepSeconds = 15),
    TIME_CAP("Time Cap / For Time", "Count up to time limit or count down", defaultRounds = 1, liveStepSeconds = 30),
    TABATA("Tabata / Intervals", "Alternating Work & Rest intervals", defaultRounds = 8, liveStepSeconds = 5),
    REST("Rest Timer", "Rest timer between workout sets", defaultRounds = 1, liveStepSeconds = 15)
}

/**
 * Where a timer was launched from. Only [LOG_SESSION] timers record into the active workout's
 * session timing log; drawer Quick Timers ([STANDALONE]) and History edit/copy timers
 * ([SESSION_EDITOR]) never do.
 */
enum class TimerOrigin { STANDALONE, LOG_SESSION, SESSION_EDITOR }

/** Kind of active-time tick emitted by [TimerEngine.activeTicks]. */
enum class TimerTickKind { WARMUP, STAGE, TRANSITION }

/** One second of active timer time (excludes PREP countdown and paused time). */
@Immutable
data class TimerActiveTick(
    val origin: TimerOrigin,
    val kind: TimerTickKind,
    val label: String,
    val sourceBlockKey: String?,
    val fromLabel: String?,
    val toLabel: String?,
    val deltaSeconds: Int,
    val wallClockMillis: Long
)

/** Phases during an active timer execution. */
enum class TimerPhase(val label: String) {
    IDLE("Idle"),
    PREP("Get Ready!"),
    WORK("Work"),
    REST("Rest"),
    TRANSITION("Transition"),
    FINISHED("Done!")
}

/** Origin of an EMOM per-round interval schedule. */
enum class TimerPerRoundSource { WAVE, SET_SETUP }

/** User configuration for a workout timer session. */
@Immutable
data class WorkoutTimerConfig(
    val mode: TimerMode = TimerMode.EMOM,
    val intervalSeconds: Int = 60,      // E.g. 60 for EMOM, 120 for E2MOM, 180 for E3MOM
    val workSeconds: Int = 20,          // For Tabata / Work-Rest intervals
    val restSeconds: Int = 10,          // For Tabata / Work-Rest / Rest timer
    val totalRounds: Int = mode.defaultRounds, // Total rounds (mode-specific default)
    val targetMinutes: Int = 12,        // Target duration in minutes for AMRAP / Time Cap
    val prepCountdownSeconds: Int = 10, // 3-2-1 GO prep countdown
    val soundEnabled: Boolean = false,
    val vibrationEnabled: Boolean = false,
    val workoutLabel: String = "",
    val targetDurationSeconds: Int? = null, // Optional exact seconds override for setup/presets
    val sourceBlockKey: String? = null, // Originating Log Session block/exercise key for sync
    val origin: TimerOrigin = TimerOrigin.STANDALONE,
    val perRoundIntervalSeconds: List<Int>? = null, // Optional per-round intervals for Wave EMOM or Set Setup
    val perRoundLabels: List<String>? = null, // Optional per-round role tags (e.g., WU, TOP, BO)
    val schedulePatternLabel: String? = null, // Optional pattern label (e.g., Heavy Duty, Top + Back-off)
    val perRoundScheduleSource: TimerPerRoundSource? = null // Null defaults to WAVE when perRoundIntervalSeconds is set
) {
    companion object {
        const val SET_SETUP_MIN_INTERVAL_SECONDS = 5
        const val SET_SETUP_MAX_INTERVAL_SECONDS = 1800
    }

    /** True when running an EMOM with explicit per-round durations (Wave Timer or Set Setup schedule). */
    val isWaveEmom: Boolean
        get() = mode == TimerMode.EMOM && !perRoundIntervalSeconds.isNullOrEmpty()

    /** Effective schedule origin when [isWaveEmom] is true; null otherwise. */
    val effectivePerRoundSource: TimerPerRoundSource?
        get() = if (isWaveEmom) (perRoundScheduleSource ?: TimerPerRoundSource.WAVE) else null

    /** True when the per-round schedule was derived from an exercise's [ExerciseSetSetup]. */
    val isSetSetupSchedule: Boolean
        get() = effectivePerRoundSource == TimerPerRoundSource.SET_SETUP

    /** Minimum allowed per-round interval (seconds) for the active schedule source. */
    fun minPerRoundSeconds(): Int = if (isSetSetupSchedule) {
        SET_SETUP_MIN_INTERVAL_SECONDS
    } else {
        com.fractanomics.crosstraining.util.DailyRoutineTimerSpec.MIN_SECONDS
    }

    /** Maximum allowed per-round interval (seconds) for the active schedule source. */
    fun maxPerRoundSeconds(): Int = if (isSetSetupSchedule) {
        SET_SETUP_MAX_INTERVAL_SECONDS
    } else {
        com.fractanomics.crosstraining.util.DailyRoutineTimerSpec.MAX_SECONDS
    }

    /** Returns the optional role/label for a 1-based round, or null if absent. */
    fun labelForRound(round1Based: Int): String? =
        perRoundLabels?.getOrNull(round1Based - 1)?.trim()?.takeIf { it.isNotEmpty() }

    /**
     * Per-round intervals aligned to [totalRounds] for display/editing (repeating the final entry
     * on overflow, matching [baseWorkDurationSecondsForRound]). Empty when no per-round schedule.
     */
    fun displayPerRoundIntervals(): List<Int> {
        val stored = perRoundIntervalSeconds.orEmpty()
        if (stored.isEmpty()) return emptyList()
        val rounds = totalRounds.coerceAtLeast(1)
        return List(rounds) { idx -> stored[idx.coerceAtMost(stored.lastIndex)] }
    }

    /**
     * Returns a copy with the 0-based round [index0] set to [seconds] (clamped to the active source
     * bounds), preserving any stored entries beyond [totalRounds].
     */
    fun withPerRoundInterval(index0: Int, seconds: Int): WorkoutTimerConfig {
        val display = displayPerRoundIntervals()
        if (index0 !in display.indices) return this
        val stored = perRoundIntervalSeconds.orEmpty()
        val base = (if (stored.size >= display.size) stored else display).toMutableList()
        base[index0] = seconds.coerceIn(minPerRoundSeconds(), maxPerRoundSeconds())
        return copy(
            intervalSeconds = base.first(),
            perRoundIntervalSeconds = base,
            targetDurationSeconds = null
        )
    }

    /**
     * Returns a copy with [rounds] total rounds. Per-round intervals and labels are padded (repeating
     * the final interval / blank labels) but never truncated, so intermediate keystrokes in a rounds
     * field (e.g. clearing "2" before typing "10") cannot discard the routine-derived schedule tail.
     */
    fun withPerRoundTotalRounds(rounds: Int): WorkoutTimerConfig {
        val clean = rounds.coerceIn(1, 999)
        val stored = perRoundIntervalSeconds.orEmpty()
        val paddedIntervals = when {
            stored.isEmpty() -> perRoundIntervalSeconds
            clean <= stored.size -> stored
            else -> stored + List(clean - stored.size) { stored.last() }
        }
        val paddedLabels = perRoundLabels?.let { lbls ->
            if (clean <= lbls.size) lbls else lbls + List(clean - lbls.size) { "" }
        }
        return copy(
            totalRounds = clean,
            intervalSeconds = paddedIntervals?.firstOrNull() ?: intervalSeconds,
            perRoundIntervalSeconds = paddedIntervals,
            perRoundLabels = paddedLabels
        )
    }

    /** Base duration of the active work/countdown segment for a single round (in seconds). */
    fun baseWorkDurationSeconds(): Int = when (mode) {
        TimerMode.EMOM -> perRoundIntervalSeconds?.firstOrNull()?.coerceAtLeast(0)
            ?: (targetDurationSeconds ?: intervalSeconds).coerceAtLeast(0)
        TimerMode.DEATH_BY -> (targetDurationSeconds ?: intervalSeconds).coerceAtLeast(0)
        TimerMode.AMRAP, TimerMode.TIME_CAP -> (targetDurationSeconds ?: (targetMinutes * 60)).coerceAtLeast(0)
        TimerMode.TABATA -> (targetDurationSeconds ?: workSeconds).coerceAtLeast(0)
        TimerMode.REST -> (targetDurationSeconds ?: restSeconds).coerceAtLeast(0)
    }

    /** Base duration of the active work/countdown segment for a specific 1-based round (in seconds). */
    fun baseWorkDurationSecondsForRound(round1Based: Int): Int {
        if (isWaveEmom) {
            val list = perRoundIntervalSeconds!!
            val idx = (round1Based - 1).coerceIn(0, list.lastIndex)
            return list[idx].coerceAtLeast(0)
        }
        return baseWorkDurationSeconds()
    }

    /**
     * Effective work duration for a 1-based round given [remainingOverrideOrDelta].
     * - For per-round EMOM schedules, [remainingOverrideOrDelta] is a signed shift delta clamped
     *   to `30..600s` (Wave) or `5..1800s` (Set Setup).
     * - For all other modes, it is an absolute duration override (legacy behavior unchanged).
     */
    fun effectiveWorkDurationSecondsForRound(
        round1Based: Int,
        remainingOverrideOrDelta: Int?
    ): Int {
        if (isWaveEmom) {
            val base = baseWorkDurationSecondsForRound(round1Based)
            val delta = remainingOverrideOrDelta ?: 0
            return (base + delta).coerceIn(minPerRoundSeconds(), maxPerRoundSeconds())
        }
        return (remainingOverrideOrDelta ?: baseWorkDurationSeconds()).coerceAtLeast(0)
    }

    /** Base duration of the rest segment per round (in seconds, >0 for Tabata when configured). */
    fun baseRestDurationSeconds(): Int = when (mode) {
        TimerMode.TABATA -> restSeconds.coerceAtLeast(0)
        else -> 0
    }

    /** Total duration of one unmodified round (work + rest). */
    fun singleRoundTotalSeconds(): Int = baseWorkDurationSeconds() + baseRestDurationSeconds()

    /** Total duration of this full stage without live overrides or prep countdown. */
    fun stageTotalSeconds(): Int {
        val rounds = totalRounds.coerceAtLeast(1)
        if (isWaveEmom) {
            val rest = baseRestDurationSeconds()
            var sum = 0
            for (r in 1..rounds) {
                sum += baseWorkDurationSecondsForRound(r) + rest
            }
            return sum
        }
        return singleRoundTotalSeconds() * rounds
    }

    /** Whether this stage represents the pre-workout session Warm-up stage. */
    val isWarmupStage: Boolean
        get() = sourceBlockKey == WorkoutTimerQueueBuilder.WARMUP_BLOCK_KEY
}

/**
 * Persistent app-level defaults for the pre-workout Warm-up stage inside `Log Session`.
 *
 * Persisted parameters include pre-selection toggle, Warm-up mode, mode durations, and
 * rounds (`3-2-1 Prep Countdown`, `Audio Beeps`, and `Vibration` stay shared with general
 * timer settings; Warm-up → Block 1 always initializes to a direct `0s` transition).
 */
@Immutable
data class WorkoutWarmupDefaults(
    val enabledByDefault: Boolean = true,
    val mode: TimerMode = TimerMode.TIME_CAP,
    val targetMinutes: Int = DEFAULT_TARGET_MINUTES,
    val intervalSeconds: Int = 60,
    val workSeconds: Int = 20,
    val restSeconds: Int = 10,
    val totalRounds: Int = 1
) {
    /** Clamps all numeric fields to valid timer bounds. */
    fun sanitized(): WorkoutWarmupDefaults = copy(
        targetMinutes = targetMinutes.coerceIn(1, 1440),
        intervalSeconds = intervalSeconds.coerceIn(5, 3600),
        workSeconds = workSeconds.coerceIn(5, 3600),
        restSeconds = restSeconds.coerceIn(0, 3600),
        totalRounds = totalRounds.coerceIn(1, 999)
    )

    /** Converts saved Warm-up defaults into a starting [WorkoutTimerConfig], inheriting shared prep & alert flags. */
    fun toStartingConfig(baseConfig: WorkoutTimerConfig = WorkoutTimerConfig()): WorkoutTimerConfig {
        val clean = sanitized()
        return WorkoutTimerConfig(
            mode = clean.mode,
            intervalSeconds = clean.intervalSeconds,
            workSeconds = clean.workSeconds,
            restSeconds = clean.restSeconds,
            totalRounds = clean.totalRounds,
            targetMinutes = clean.targetMinutes,
            prepCountdownSeconds = baseConfig.prepCountdownSeconds.coerceAtLeast(0),
            soundEnabled = baseConfig.soundEnabled,
            vibrationEnabled = baseConfig.vibrationEnabled,
            workoutLabel = WorkoutTimerQueueBuilder.WARMUP_TITLE,
            sourceBlockKey = WorkoutTimerQueueBuilder.WARMUP_BLOCK_KEY,
            origin = baseConfig.origin
        )
    }

    /** Pure-Kotlin JSON serializer safe on both Android runtime and pure-JVM unit tests. */
    fun encodeJson(): String {
        val clean = sanitized()
        return buildString(192) {
            append('{')
            append("\"schemaVersion\":").append(SCHEMA_VERSION).append(',')
            append("\"enabledByDefault\":").append(clean.enabledByDefault).append(',')
            append("\"mode\":\"").append(clean.mode.name).append("\",")
            append("\"targetMinutes\":").append(clean.targetMinutes).append(',')
            append("\"intervalSeconds\":").append(clean.intervalSeconds).append(',')
            append("\"workSeconds\":").append(clean.workSeconds).append(',')
            append("\"restSeconds\":").append(clean.restSeconds).append(',')
            append("\"totalRounds\":").append(clean.totalRounds)
            append('}')
        }
    }

    companion object {
        const val SCHEMA_VERSION = 1
        const val DEFAULT_TARGET_MINUTES = 15
        val FACTORY_DEFAULT = WorkoutWarmupDefaults()

        /**
         * Parses stored JSON into sanitized [WorkoutWarmupDefaults], falling back to [FACTORY_DEFAULT] on corrupt data.
         * Legacy `"transitionAfterSeconds"` keys are silently ignored so saved Warm-up profiles migrate cleanly.
         */
        fun decodeJsonOrDefault(raw: String?): WorkoutWarmupDefaults {
            if (raw.isNullOrBlank()) return FACTORY_DEFAULT
            return runCatching {
                val root = ActiveWorkoutDraftCodec.parseJsonRoot(raw) as? Map<*, *> ?: return FACTORY_DEFAULT
                val version = (root["schemaVersion"] as? Number)?.toInt() ?: SCHEMA_VERSION
                if (version != SCHEMA_VERSION) return FACTORY_DEFAULT

                val enabled = (root["enabledByDefault"] as? Boolean) ?: true
                val modeName = root["mode"] as? String
                val mode = TimerMode.entries.firstOrNull { it.name == modeName } ?: TimerMode.TIME_CAP
                val targetMinutes = (root["targetMinutes"] as? Number)?.toInt() ?: DEFAULT_TARGET_MINUTES
                val intervalSeconds = (root["intervalSeconds"] as? Number)?.toInt() ?: 60
                val workSeconds = (root["workSeconds"] as? Number)?.toInt() ?: 20
                val restSeconds = (root["restSeconds"] as? Number)?.toInt() ?: 10
                val totalRounds = (root["totalRounds"] as? Number)?.toInt() ?: 1

                WorkoutWarmupDefaults(
                    enabledByDefault = enabled,
                    mode = mode,
                    targetMinutes = targetMinutes,
                    intervalSeconds = intervalSeconds,
                    workSeconds = workSeconds,
                    restSeconds = restSeconds,
                    totalRounds = totalRounds
                ).sanitized()
            }.getOrDefault(FACTORY_DEFAULT)
        }
    }
}

/** Selected starting anchor inside [InSessionTimerSheet]. */
@Immutable
sealed interface TimerQueueAnchor {
    data object Warmup : TimerQueueAnchor
    data class Block(val index: Int) : TimerQueueAnchor
}

/** Upcoming stage configuration for continuous multi-stage workout chaining. */
@Immutable
data class QueuedTimerStage(
    val config: WorkoutTimerConfig,
    val transitionSeconds: Int = WorkoutTimerQueueBuilder.DEFAULT_TRANSITION_SECONDS,
    val id: String = UUID.randomUUID().toString()
)

/** Dynamic snapshot state for the active timer engine. */
@Immutable
data class TimerSnapshot(
    val phase: TimerPhase = TimerPhase.IDLE,
    val isRunning: Boolean = false,
    val currentRound: Int = 1,
    val totalRounds: Int = 10,
    val roundSecondsRemaining: Int = 0,
    val roundSecondsElapsed: Int = 0,
    val roundTotalSeconds: Int = 60,
    val totalSecondsElapsed: Int = 0,
    val totalSecondsRemaining: Int = 0,
    val targetRepsCurrentRound: Int = 1, // For Death By mode
    val workoutLabel: String = "",
    val mode: TimerMode = TimerMode.EMOM,
    val activeConfig: WorkoutTimerConfig = WorkoutTimerConfig(),
    val activeRoundRestSeconds: Int = 0,
    val remainingRoundsDurationOverrideSeconds: Int? = null,
    val remainingRoundsRestOverrideSeconds: Int? = null,
    val queuedStages: List<QueuedTimerStage> = emptyList(),
    val completedStagesCount: Int = 0
) {
    /** Backward-compatible accessor for the immediate next stage in [queuedStages]. */
    val queuedNextStage: QueuedTimerStage?
        get() = queuedStages.firstOrNull()

    /** 1-based position of the currently executing stage within the planned session queue. */
    val currentStageIndex: Int
        get() = completedStagesCount + 1

    /** Total planned stages across completed, active, and remaining queued stages. */
    val totalPlannedStages: Int
        get() = completedStagesCount + 1 + queuedStages.size
}

/** Strips any Log Session linkage so a drawer Quick Timer never inherits a workout block key/label. */
fun WorkoutTimerConfig.asStandaloneQuickTimer(): WorkoutTimerConfig =
    if (origin == TimerOrigin.STANDALONE && sourceBlockKey == null) this
    else copy(origin = TimerOrigin.STANDALONE, sourceBlockKey = null, workoutLabel = "")
