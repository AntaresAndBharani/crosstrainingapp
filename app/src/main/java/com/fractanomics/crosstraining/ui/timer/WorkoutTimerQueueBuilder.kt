package com.fractanomics.crosstraining.ui.timer

import androidx.compose.runtime.Immutable

/**
 * Immutable descriptor for an ordered workout block or exercise inside `Log Session`,
 * decoupling pure timer queue extrapolation from Compose form state holders.
 */
@Immutable
data class SessionTimerBlockEntry(
    val blockKey: String,
    val positionIndex: Int,
    val title: String,
    val defaultSetCount: Int
)

/**
 * Deterministic result of anchoring a workout timer queue at [anchorIndex].
 */
@Immutable
data class BuiltWorkoutTimerQueue(
    val anchorIndex: Int,
    val startingConfig: WorkoutTimerConfig,
    val queuedStages: List<QueuedTimerStage>
)

/**
 * Pure deterministic builder that extrapolates a continuous multi-block timer queue
 * from an ordered list of [SessionTimerBlockEntry] items starting at any anchor block `#k`.
 *
 * Contract:
 * - Starting block `#k` defaults to `E3MOM (180s) × defaultSetCount` (and may be freely
 *   customized by the athlete to any supported [TimerMode] prior to starting).
 * - Every remaining block `#k+1 .. #N` is ALWAYS assigned `E3MOM (180s) × defaultSetCount`
 *   preceded by a `60s` (`1:00`) transition, ignoring block notes or instructions.
 * - Prep countdown runs strictly on Stage 1; remaining stages use `prepCountdownSeconds = 0`.
 */
object WorkoutTimerQueueBuilder {

    const val DEFAULT_EXMOM_INTERVAL_SECONDS = 180
    const val DEFAULT_TRANSITION_SECONDS = 60
    const val WARMUP_BLOCK_KEY = "__workout_warmup__"
    const val WARMUP_TITLE = "Warm-up"

    /**
     * Resolves the initial anchor when opening the workout timer from the `Log Session` Top-Bar:
     * selects [TimerQueueAnchor.Warmup] only when Warm-up is enabled for this surface and pre-selected
     * by default; otherwise starts at Block 1 (`Block(0)`).
     */
    fun resolveDefaultAnchor(
        showWarmupOption: Boolean,
        warmupDefaults: WorkoutWarmupDefaults = WorkoutWarmupDefaults.FACTORY_DEFAULT
    ): TimerQueueAnchor =
        if (showWarmupOption && warmupDefaults.enabledByDefault) {
            TimerQueueAnchor.Warmup
        } else {
            TimerQueueAnchor.Block(0)
        }

    /**
     * Builds a multi-stage timer queue starting with the configurable pre-workout [WARMUP_TITLE] stage
     * followed by every workout block in [entries] as `E3MOM (180s) × defaultSetCount`.
     */
    fun buildFromWarmup(
        entries: List<SessionTimerBlockEntry>,
        warmupDefaults: WorkoutWarmupDefaults = WorkoutWarmupDefaults.FACTORY_DEFAULT,
        baseConfig: WorkoutTimerConfig = WorkoutTimerConfig()
    ): BuiltWorkoutTimerQueue? {
        if (entries.isEmpty()) return null

        val cleanDefaults = warmupDefaults.sanitized()
        val startingConfig = cleanDefaults.toStartingConfig(baseConfig)
        val queuedStages = entries.mapIndexed { idx, entry ->
            val transitionSecs = if (idx == 0) {
                cleanDefaults.transitionAfterSeconds
            } else {
                DEFAULT_TRANSITION_SECONDS
            }
            buildExtrapolatedStage(entry = entry, transitionSeconds = transitionSecs, baseConfig = baseConfig)
        }

        return BuiltWorkoutTimerQueue(
            anchorIndex = 0,
            startingConfig = startingConfig,
            queuedStages = queuedStages
        )
    }

    fun buildFromAnchor(
        entries: List<SessionTimerBlockEntry>,
        anchorIndex: Int,
        baseConfig: WorkoutTimerConfig = WorkoutTimerConfig()
    ): BuiltWorkoutTimerQueue? {
        if (entries.isEmpty()) return null

        val safeAnchor = anchorIndex.coerceIn(0, entries.lastIndex)
        val anchorEntry = entries[safeAnchor]
        val startingConfig = WorkoutTimerConfig(
            mode = TimerMode.EMOM,
            intervalSeconds = DEFAULT_EXMOM_INTERVAL_SECONDS,
            totalRounds = anchorEntry.defaultSetCount.coerceAtLeast(1),
            prepCountdownSeconds = baseConfig.prepCountdownSeconds.coerceAtLeast(0),
            soundEnabled = baseConfig.soundEnabled,
            vibrationEnabled = baseConfig.vibrationEnabled,
            workoutLabel = anchorEntry.title.trim(),
            sourceBlockKey = anchorEntry.blockKey
        )

        val queuedStages = entries.drop(safeAnchor + 1).map { entry ->
            buildExtrapolatedStage(
                entry = entry,
                transitionSeconds = DEFAULT_TRANSITION_SECONDS,
                baseConfig = baseConfig
            )
        }

        return BuiltWorkoutTimerQueue(
            anchorIndex = safeAnchor,
            startingConfig = startingConfig,
            queuedStages = queuedStages
        )
    }

    private fun buildExtrapolatedStage(
        entry: SessionTimerBlockEntry,
        transitionSeconds: Int,
        baseConfig: WorkoutTimerConfig
    ): QueuedTimerStage = QueuedTimerStage(
        config = WorkoutTimerConfig(
            mode = TimerMode.EMOM,
            intervalSeconds = DEFAULT_EXMOM_INTERVAL_SECONDS,
            totalRounds = entry.defaultSetCount.coerceAtLeast(1),
            prepCountdownSeconds = 0,
            soundEnabled = baseConfig.soundEnabled,
            vibrationEnabled = baseConfig.vibrationEnabled,
            workoutLabel = entry.title.trim(),
            sourceBlockKey = entry.blockKey
        ),
        transitionSeconds = transitionSeconds.coerceAtLeast(0)
    )

    /** Computes total planned duration (seconds) across starting stage + all transitions + queued stages. */
    fun calculateQueueTotalSeconds(
        startingConfig: WorkoutTimerConfig,
        queuedStages: List<QueuedTimerStage>
    ): Int {
        val tailSeconds = queuedStages.sumOf { stage ->
            stage.transitionSeconds.coerceAtLeast(0) + stage.config.stageTotalSeconds()
        }
        return startingConfig.stageTotalSeconds() + tailSeconds
    }
}
