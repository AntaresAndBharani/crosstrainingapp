package com.fractanomics.crosstraining.ui.timer

import androidx.compose.runtime.Immutable

import com.fractanomics.crosstraining.data.model.ExerciseSetSetup
import com.fractanomics.crosstraining.util.DailyRoutineTimerSpec

/**
 * Resolved per-round EMOM timer schedule (Wave Timer override or derived from [ExerciseSetSetup]).
 */
@Immutable
data class ResolvedPerRoundSchedule(
    val intervalSeconds: List<Int>,
    val labels: List<String>? = null,
    val patternLabel: String? = null,
    val source: TimerPerRoundSource
) {
    /** Formats a compact summary of the intervals (e.g. `1:00 → 4:00`, or `1:00–3:00 × 5`). */
    fun formatSummary(): String = formatPerRoundIntervalsSummary(intervalSeconds)
}

/**
 * Formats per-round intervals as explicit arrows (<= 4 rounds, e.g. `1:00 → 4:00`) or a
 * min–max range (> 4 rounds, e.g. `1:00–3:00 × 5`). Returns an empty string for no intervals.
 */
internal fun formatPerRoundIntervalsSummary(intervals: List<Int>): String {
    if (intervals.isEmpty()) return ""
    return if (intervals.size <= 4) {
        intervals.joinToString(" → ") { DailyRoutineTimerSpec.formatSecondsMmSs(it) }
    } else {
        val minSec = intervals.min()
        val maxSec = intervals.max()
        if (minSec == maxSec) {
            "${DailyRoutineTimerSpec.formatSecondsMmSs(minSec)} × ${intervals.size}"
        } else {
            "${DailyRoutineTimerSpec.formatSecondsMmSs(minSec)}–${DailyRoutineTimerSpec.formatSecondsMmSs(maxSec)} × ${intervals.size}"
        }
    }
}

/**
 * Immutable descriptor for an ordered workout block or exercise inside `Log Session`,
 * decoupling pure timer queue extrapolation from Compose form state holders.
 */
@Immutable
data class SessionTimerBlockEntry(
    val blockKey: String,
    val positionIndex: Int,
    val title: String,
    val defaultSetCount: Int,
    val waveIntervalSeconds: List<Int>? = null,
    val perRoundLabels: List<String>? = null,
    val schedulePatternLabel: String? = null,
    val perRoundScheduleSource: TimerPerRoundSource? = null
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
 * - When starting from Warm-up, Block 1 (`entries[0]`) initializes with a direct `0s`
 *   transition (Warm-up itself acts as the transition), while every subsequent block `#2 .. #N`
 *   receives [defaultTransitionSeconds] (factory default `120s` / `2:00`).
 * - When starting from block `#k`, every remaining block `#k+1 .. #N` is ALWAYS assigned
 *   `E3MOM (180s) × defaultSetCount` preceded by [defaultTransitionSeconds], ignoring block notes or instructions.
 * - Prep countdown runs strictly on Stage 1; remaining stages use `prepCountdownSeconds = 0`.
 */
object WorkoutTimerQueueBuilder {

    const val DEFAULT_EXMOM_INTERVAL_SECONDS = 180
    const val DEFAULT_TRANSITION_SECONDS = 120
    const val MIN_TRANSITION_SECONDS = 0
    const val MAX_TRANSITION_SECONDS = 3600
    const val WARMUP_BLOCK_KEY = "__workout_warmup__"
    const val WARMUP_TITLE = "Warm-up"

    /** Clamps any transition duration in seconds into valid bounds (`0..3600`). */
    fun sanitizeTransitionSeconds(seconds: Int): Int =
        seconds.coerceIn(MIN_TRANSITION_SECONDS, MAX_TRANSITION_SECONDS)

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
     *
     * Warm-up → Block 1 always initializes to `0s` (direct), while subsequent block transitions
     * use [defaultTransitionSeconds].
     */
    fun buildFromWarmup(
        entries: List<SessionTimerBlockEntry>,
        warmupDefaults: WorkoutWarmupDefaults = WorkoutWarmupDefaults.FACTORY_DEFAULT,
        baseConfig: WorkoutTimerConfig = WorkoutTimerConfig(),
        defaultTransitionSeconds: Int = DEFAULT_TRANSITION_SECONDS
    ): BuiltWorkoutTimerQueue? {
        if (entries.isEmpty()) return null

        val cleanDefaults = warmupDefaults.sanitized()
        val clampedDefaultTransition = sanitizeTransitionSeconds(defaultTransitionSeconds)
        val startingConfig = cleanDefaults.toStartingConfig(baseConfig)
        val queuedStages = entries.mapIndexed { idx, entry ->
            val transitionSecs = if (idx == 0) 0 else clampedDefaultTransition
            buildExtrapolatedStage(entry = entry, transitionSeconds = transitionSecs, baseConfig = baseConfig)
        }

        return BuiltWorkoutTimerQueue(
            anchorIndex = 0,
            startingConfig = startingConfig,
            queuedStages = queuedStages
        )
    }

    /**
     * Resolves a per-round EMOM schedule from an advanced [ExerciseSetSetup] when at least one set
     * specifies an explicit [PrescribedSet.restSec]. Auto-rest sets fall back to
     * [DEFAULT_EXMOM_INTERVAL_SECONDS] (180s). Intervals are clamped to `5..1800s`.
     */
    fun resolveSetSetupSchedule(setup: ExerciseSetSetup?): ResolvedPerRoundSchedule? {
        if (setup == null || !setup.isAdvanced() || setup.sets.isEmpty()) return null
        if (setup.sets.none { it.restSec != null }) return null
        val intervals = setup.sets.map { s ->
            (s.restSec ?: DEFAULT_EXMOM_INTERVAL_SECONDS).coerceIn(
                WorkoutTimerConfig.SET_SETUP_MIN_INTERVAL_SECONDS,
                WorkoutTimerConfig.SET_SETUP_MAX_INTERVAL_SECONDS
            )
        }
        val labels = setup.sets.map { s ->
            s.unknownRoleToken?.takeIf { it.isNotBlank() } ?: s.role.shortTag
        }
        val patternLabel = setup.unknownPatternToken?.takeIf { it.isNotBlank() } ?: setup.pattern.shortLabel
        return ResolvedPerRoundSchedule(
            intervalSeconds = intervals,
            labels = labels,
            patternLabel = patternLabel,
            source = TimerPerRoundSource.SET_SETUP
        )
    }

    /**
     * Precedence: valid Wave [timerSpec] > advanced [setSetup] with any explicit `restSec` > null (flat E3MOM).
     */
    fun resolveEffectiveSchedule(
        timerSpec: DailyRoutineTimerSpec?,
        setSetup: ExerciseSetSetup?
    ): ResolvedPerRoundSchedule? {
        val validWave = timerSpec?.takeIf { it.isValid() }?.waveIntervalSeconds?.toList()
        if (!validWave.isNullOrEmpty()) {
            return ResolvedPerRoundSchedule(
                intervalSeconds = validWave,
                labels = null,
                patternLabel = null,
                source = TimerPerRoundSource.WAVE
            )
        }
        return resolveSetSetupSchedule(setSetup)
    }

    fun buildFromAnchor(
        entries: List<SessionTimerBlockEntry>,
        anchorIndex: Int,
        baseConfig: WorkoutTimerConfig = WorkoutTimerConfig(),
        defaultTransitionSeconds: Int = DEFAULT_TRANSITION_SECONDS
    ): BuiltWorkoutTimerQueue? {
        if (entries.isEmpty()) return null

        val safeAnchor = anchorIndex.coerceIn(0, entries.lastIndex)
        val anchorEntry = entries[safeAnchor]
        val clampedDefaultTransition = sanitizeTransitionSeconds(defaultTransitionSeconds)
        val validWave = anchorEntry.waveIntervalSeconds?.takeIf { it.isNotEmpty() }
        val startingConfig = WorkoutTimerConfig(
            mode = TimerMode.EMOM,
            intervalSeconds = validWave?.firstOrNull() ?: DEFAULT_EXMOM_INTERVAL_SECONDS,
            totalRounds = anchorEntry.defaultSetCount.coerceAtLeast(1),
            prepCountdownSeconds = baseConfig.prepCountdownSeconds.coerceAtLeast(0),
            soundEnabled = baseConfig.soundEnabled,
            vibrationEnabled = baseConfig.vibrationEnabled,
            workoutLabel = anchorEntry.title.trim(),
            sourceBlockKey = anchorEntry.blockKey,
            origin = baseConfig.origin,
            perRoundIntervalSeconds = validWave,
            perRoundLabels = if (validWave != null) anchorEntry.perRoundLabels else null,
            schedulePatternLabel = if (validWave != null) anchorEntry.schedulePatternLabel else null,
            perRoundScheduleSource = if (validWave != null) anchorEntry.perRoundScheduleSource else null
        )

        val queuedStages = entries.drop(safeAnchor + 1).map { entry ->
            buildExtrapolatedStage(
                entry = entry,
                transitionSeconds = clampedDefaultTransition,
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
    ): QueuedTimerStage {
        val validWave = entry.waveIntervalSeconds?.takeIf { it.isNotEmpty() }
        return QueuedTimerStage(
            config = WorkoutTimerConfig(
                mode = TimerMode.EMOM,
                intervalSeconds = validWave?.firstOrNull() ?: DEFAULT_EXMOM_INTERVAL_SECONDS,
                totalRounds = entry.defaultSetCount.coerceAtLeast(1),
                prepCountdownSeconds = 0,
                soundEnabled = baseConfig.soundEnabled,
                vibrationEnabled = baseConfig.vibrationEnabled,
                workoutLabel = entry.title.trim(),
                sourceBlockKey = entry.blockKey,
                origin = baseConfig.origin,
                perRoundIntervalSeconds = validWave,
                perRoundLabels = if (validWave != null) entry.perRoundLabels else null,
                schedulePatternLabel = if (validWave != null) entry.schedulePatternLabel else null,
                perRoundScheduleSource = if (validWave != null) entry.perRoundScheduleSource else null
            ),
            transitionSeconds = sanitizeTransitionSeconds(transitionSeconds)
        )
    }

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

    /**
     * Returns true when an active (non-IDLE, non-FINISHED) timer queue references at least one
     * block key belonging to the current workout.
     */
    fun isTimerQueueLinkedToWorkout(
        snapshot: TimerSnapshot,
        workoutBlockKeys: Set<String>
    ): Boolean {
        if (snapshot.phase == TimerPhase.IDLE || snapshot.phase == TimerPhase.FINISHED) return false
        if (workoutBlockKeys.isEmpty()) return false
        val activeKey = snapshot.activeConfig.sourceBlockKey
        if (!activeKey.isNullOrBlank() && activeKey in workoutBlockKeys) return true
        return snapshot.queuedStages.any { stage ->
            val key = stage.config.sourceBlockKey
            !key.isNullOrBlank() && key in workoutBlockKeys
        }
    }

    /**
     * Reorders upcoming workout-linked stages in [TimerSnapshot.queuedStages] to match
     * [orderedEntries] without modifying [TimerSnapshot.activeConfig] or unlinked/manual stages
     * (which remain pinned at their original queue indices). Returns `null` when no change applies.
     */
    fun syncQueuedStagesForWorkoutReorder(
        snapshot: TimerSnapshot,
        orderedEntries: List<SessionTimerBlockEntry>
    ): List<QueuedTimerStage>? {
        if (snapshot.phase == TimerPhase.IDLE || snapshot.phase == TimerPhase.FINISHED) return null
        if (snapshot.queuedStages.size <= 1 || orderedEntries.isEmpty()) return null

        val orderByKey = orderedEntries.mapIndexed { index, entry -> entry.blockKey to index }.toMap()
        val linkedIndices = mutableListOf<Int>()
        val linkedStages = mutableListOf<QueuedTimerStage>()
        snapshot.queuedStages.forEachIndexed { idx, stage ->
            val key = stage.config.sourceBlockKey
            if (!key.isNullOrBlank() && key in orderByKey) {
                linkedIndices += idx
                linkedStages += stage
            }
        }
        if (linkedStages.size <= 1) return null

        val sortedLinked = linkedStages.sortedBy { stage ->
            orderByKey[stage.config.sourceBlockKey] ?: Int.MAX_VALUE
        }
        if (sortedLinked == linkedStages) return null

        val result = snapshot.queuedStages.toMutableList()
        linkedIndices.forEachIndexed { pos, targetSlot ->
            result[targetSlot] = sortedLinked[pos]
        }
        return result.toList()
    }

    /**
     * Removes any upcoming queued stage matching [removedBlockKey] without interrupting
     * [TimerSnapshot.activeConfig], returning `(updatedStages, capturedStage)` or `null` if absent.
     */
    fun syncQueuedStagesForWorkoutRemoval(
        snapshot: TimerSnapshot,
        removedBlockKey: String
    ): Pair<List<QueuedTimerStage>, QueuedTimerStage>? {
        if (snapshot.phase == TimerPhase.IDLE || snapshot.phase == TimerPhase.FINISHED) return null
        if (removedBlockKey.isBlank()) return null
        val matched = snapshot.queuedStages.firstOrNull { it.config.sourceBlockKey == removedBlockKey }
            ?: return null
        val remaining = snapshot.queuedStages.filterNot { it.config.sourceBlockKey == removedBlockKey }
        return remaining to matched
    }

    /**
     * Re-inserts a restored block's captured (or extrapolated) stage at the queue slot matching its
     * position in [orderedEntries], without interrupting the active stage or duplicating existing keys.
     */
    fun syncQueuedStagesForWorkoutRestore(
        snapshot: TimerSnapshot,
        restoredEntry: SessionTimerBlockEntry,
        orderedEntries: List<SessionTimerBlockEntry>,
        capturedStage: QueuedTimerStage? = null,
        isActiveLogTab: Boolean = false,
        defaultTransitionSeconds: Int = DEFAULT_TRANSITION_SECONDS
    ): List<QueuedTimerStage>? {
        if (snapshot.phase == TimerPhase.IDLE || snapshot.phase == TimerPhase.FINISHED) return null
        if (restoredEntry.blockKey.isBlank()) return null
        if (snapshot.activeConfig.sourceBlockKey == restoredEntry.blockKey) return null
        if (snapshot.queuedStages.any { it.config.sourceBlockKey == restoredEntry.blockKey }) return null

        val allKeys = orderedEntries.map { it.blockKey }.toSet()
        val hasWarmupCapturedLink = isActiveLogTab && snapshot.activeConfig.isWarmupStage && capturedStage != null
        if (!isTimerQueueLinkedToWorkout(snapshot, allKeys) && !hasWarmupCapturedLink) {
            return null
        }

        val orderByKey = orderedEntries.mapIndexed { index, entry -> entry.blockKey to index }.toMap()
        val restoredIndex = orderByKey[restoredEntry.blockKey] ?: return null
        val activeIndex = snapshot.activeConfig.sourceBlockKey?.let { orderByKey[it] } ?: -1

        if (capturedStage == null && !snapshot.activeConfig.isWarmupStage && activeIndex >= 0 && restoredIndex <= activeIndex) {
            return null
        }

        val fallbackTransition = if (snapshot.activeConfig.isWarmupStage && restoredIndex == 0) {
            0
        } else {
            sanitizeTransitionSeconds(defaultTransitionSeconds)
        }
        val stageToInsert = capturedStage?.let { captured ->
            captured.copy(
                config = captured.config.copy(
                    soundEnabled = snapshot.activeConfig.soundEnabled,
                    vibrationEnabled = snapshot.activeConfig.vibrationEnabled
                )
            )
        } ?: buildExtrapolatedStage(
            entry = restoredEntry,
            transitionSeconds = fallbackTransition,
            baseConfig = snapshot.activeConfig
        )

        val insertAt = snapshot.queuedStages.indexOfFirst { stage ->
            val keyOrder = stage.config.sourceBlockKey?.let { orderByKey[it] }
            keyOrder != null && keyOrder > restoredIndex
        }

        val mutable = snapshot.queuedStages.toMutableList()
        if (insertAt >= 0) {
            mutable.add(insertAt, stageToInsert)
        } else {
            mutable.add(stageToInsert)
        }
        return mutable.toList()
    }

    /**
     * Updates upcoming queued stage(s) matching [blockKey] when the underlying workout card swaps
     * in place, syncing `workoutLabel` and canonical `totalRounds` while preserving all timer durations
     * and active countdown state. Returns `null` when no queued stage matches or nothing changes.
     *
     * `totalRounds` is only re-derived for [TimerMode.EMOM] stages, where rounds map 1:1 to the
     * card's set count (matching [buildExtrapolatedStage]). User-reconfigured AMRAP / Time Cap /
     * Tabata / Death By / Rest stages keep their rounds, since `stageTotalSeconds()` multiplies by
     * rounds and overwriting them would silently inflate the stage duration.
     */
    fun syncQueuedStagesForBlockSwap(
        snapshot: TimerSnapshot,
        blockKey: String,
        newTitle: String,
        newTotalRounds: Int,
        newSchedule: ResolvedPerRoundSchedule? = null,
        syncSchedule: Boolean = false
    ): List<QueuedTimerStage>? {
        if (snapshot.phase == TimerPhase.IDLE || snapshot.phase == TimerPhase.FINISHED) return null
        if (blockKey.isBlank()) return null
        val cleanTitle = newTitle.trim()
        val cleanRounds = newTotalRounds.coerceAtLeast(1)
        var changed = false
        val updated = snapshot.queuedStages.map { stage ->
            if (stage.config.sourceBlockKey == blockKey) {
                val isEmom = stage.config.mode == TimerMode.EMOM
                val nextConfig = if (isEmom && syncSchedule) {
                    val validSchedule = newSchedule?.takeIf { it.intervalSeconds.isNotEmpty() }
                    stage.config.copy(
                        workoutLabel = cleanTitle.ifBlank { stage.config.workoutLabel },
                        totalRounds = cleanRounds,
                        intervalSeconds = validSchedule?.intervalSeconds?.firstOrNull()
                            ?: DEFAULT_EXMOM_INTERVAL_SECONDS,
                        perRoundIntervalSeconds = validSchedule?.intervalSeconds,
                        perRoundLabels = validSchedule?.labels,
                        schedulePatternLabel = validSchedule?.patternLabel,
                        perRoundScheduleSource = validSchedule?.source
                    )
                } else {
                    stage.config.copy(
                        workoutLabel = cleanTitle.ifBlank { stage.config.workoutLabel },
                        totalRounds = if (isEmom) cleanRounds else stage.config.totalRounds
                    )
                }
                if (nextConfig != stage.config) {
                    changed = true
                    stage.copy(config = nextConfig)
                } else {
                    stage
                }
            } else {
                stage
            }
        }
        return if (changed) updated else null
    }
}
