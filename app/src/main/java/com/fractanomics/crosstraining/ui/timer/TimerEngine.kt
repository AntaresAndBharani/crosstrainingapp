package com.fractanomics.crosstraining.ui.timer

import android.content.Context
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class RemovedTimerStageSnapshot(
    val stage: QueuedTimerStage,
    val originalIndex: Int,
    val wasDuringTransitionHead: Boolean = false,
    val transitionSecondsRemaining: Int = 0,
    val transitionRoundTotalSeconds: Int = 0,
    val transitionWasRunning: Boolean = false
)

class TimerEngine(
    private val context: Context? = null,
    private val coroutineDispatcher: CoroutineDispatcher = Dispatchers.Main,
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
    private val alertController: TimerAlertController = AndroidTimerAlertController(context)
) {

    private val scope = CoroutineScope(coroutineDispatcher + Job())
    private var timerJob: Job? = null

    private var config = WorkoutTimerConfig()
    val currentConfig: WorkoutTimerConfig get() = config
    private val _snapshot = MutableStateFlow(
        TimerSnapshot(
            totalRounds = config.totalRounds,
            activeConfig = config,
            activeRoundRestSeconds = config.baseRestDurationSeconds()
        )
    )
    val snapshot: StateFlow<TimerSnapshot> = _snapshot.asStateFlow()

    private val _activeTicks = MutableSharedFlow<TimerActiveTick>(extraBufferCapacity = 64)

    /**
     * One event per second of ACTIVE timer time (WORK / REST / TRANSITION). Never emitted during the
     * PREP countdown or while paused, so collectors can sum ticks into session timing directly.
     */
    val activeTicks: SharedFlow<TimerActiveTick> = _activeTicks.asSharedFlow()

    private fun emitActiveTick(current: TimerSnapshot) {
        val cfg = current.activeConfig
        val stageLabel = cfg.workoutLabel.ifBlank { cfg.mode.label }
        val tick = when (current.phase) {
            TimerPhase.WORK, TimerPhase.REST -> TimerActiveTick(
                origin = cfg.origin,
                kind = if (cfg.isWarmupStage) TimerTickKind.WARMUP else TimerTickKind.STAGE,
                label = if (cfg.isWarmupStage) WorkoutTimerQueueBuilder.WARMUP_TITLE else stageLabel,
                sourceBlockKey = cfg.sourceBlockKey,
                fromLabel = null,
                toLabel = null,
                deltaSeconds = 1,
                wallClockMillis = clockMillis()
            )
            TimerPhase.TRANSITION -> {
                val next = current.queuedNextStage?.config
                val from = if (cfg.isWarmupStage) WorkoutTimerQueueBuilder.WARMUP_TITLE else stageLabel
                val to = next?.let { cfgNext -> cfgNext.workoutLabel.ifBlank { cfgNext.mode.label } } ?: "Next Stage"
                TimerActiveTick(
                    origin = next?.origin ?: cfg.origin,
                    kind = TimerTickKind.TRANSITION,
                    label = "$from \u2192 $to",
                    sourceBlockKey = null,
                    fromLabel = from,
                    toLabel = to,
                    deltaSeconds = 1,
                    wallClockMillis = clockMillis()
                )
            }
            else -> return
        }
        _activeTicks.tryEmit(tick)
    }

    /** Configures an idle/non-running timer stage with an optional single-slot queued next stage. */
    fun configure(newConfig: WorkoutTimerConfig, queuedNext: QueuedTimerStage? = null) {
        configureQueue(newConfig, listOfNotNull(queuedNext))
    }

    /** Configures an idle/non-running timer stage with an ordered multi-stage queue. */
    fun configureQueue(
        newConfig: WorkoutTimerConfig,
        queuedStages: List<QueuedTimerStage> = emptyList()
    ) {
        val currentPhase = _snapshot.value.phase
        if (!_snapshot.value.isRunning &&
            currentPhase != TimerPhase.PREP &&
            currentPhase != TimerPhase.TRANSITION
        ) {
            config = newConfig
            val sanitizedQueue = queuedStages.map {
                syncStageAlerts(
                    stage = it.copy(transitionSeconds = it.transitionSeconds.coerceAtLeast(0)),
                    soundEnabled = newConfig.soundEnabled,
                    vibrationEnabled = newConfig.vibrationEnabled
                )
            }
            resetInternal(queuedStages = sanitizedQueue, resetCompletedStages = true, resetAlerts = false)
        }
    }

    /**
     * Atomically transitions to a new timer configuration without emitting a transient IDLE phase.
     * Cancels any existing timer job and immediately launches the PREP or WORK phase.
     */
    fun replaceTimer(newConfig: WorkoutTimerConfig) {
        replaceTimerQueue(newConfig, emptyList())
    }

    /**
     * Atomically transitions to a new starting configuration and multi-stage queue without
     * emitting a transient IDLE phase.
     */
    fun replaceTimerQueue(
        newConfig: WorkoutTimerConfig,
        queuedStages: List<QueuedTimerStage> = emptyList()
    ) {
        timerJob?.cancel()
        alertController.stopTone()
        alertController.cancelVibration()
        config = newConfig
        val sanitizedQueue = queuedStages.map {
            syncStageAlerts(
                stage = it.copy(transitionSeconds = it.transitionSeconds.coerceAtLeast(0)),
                soundEnabled = newConfig.soundEnabled,
                vibrationEnabled = newConfig.vibrationEnabled
            )
        }
        _snapshot.value = _snapshot.value.copy(
            queuedStages = sanitizedQueue,
            completedStagesCount = 0,
            remainingRoundsDurationOverrideSeconds = null,
            remainingRoundsRestOverrideSeconds = null
        )
        launchConfiguredStage()
    }

    fun start() {
        if (_snapshot.value.isRunning) return

        timerJob?.cancel()
        timerJob = scope.launch {
            if (_snapshot.value.phase == TimerPhase.IDLE || _snapshot.value.phase == TimerPhase.FINISHED) {
                if (config.prepCountdownSeconds > 0) {
                    runPrepPhase()
                } else {
                    startMainTimer()
                }
            } else {
                // Resume paused timer (PREP, WORK, REST, or TRANSITION)
                _snapshot.value = _snapshot.value.copy(isRunning = true)
                runTimerLoop()
            }
        }
    }

    fun pause() {
        timerJob?.cancel()
        _snapshot.value = _snapshot.value.copy(isRunning = false)
    }

    fun reset() {
        resetInternal(queuedStages = emptyList(), resetCompletedStages = true, resetAlerts = true)
    }

    /**
     * Clears queued stages, overrides, completed stage counter, and resets to [TimerPhase.IDLE].
     */
    fun stopAndClearAll() {
        resetInternal(queuedStages = emptyList(), resetCompletedStages = true, resetAlerts = true)
    }

    /**
     * Enables or disables audio beeps across the ongoing timer run (active stage + all queued stages).
     * Turning ON is silent until the next countdown/boundary alert; turning OFF cancels any in-flight tone immediately.
     */
    fun setSoundEnabled(enabled: Boolean) {
        val current = _snapshot.value
        if (current.phase == TimerPhase.FINISHED) return
        if (!enabled) {
            alertController.stopTone()
        }
        if (config.soundEnabled == enabled &&
            current.activeConfig.soundEnabled == enabled &&
            current.queuedStages.all { it.config.soundEnabled == enabled }
        ) return
        config = config.copy(soundEnabled = enabled)
        _snapshot.value = current.copy(
            activeConfig = config,
            queuedStages = current.queuedStages.map { syncStageAlerts(it) }
        )
    }

    /**
     * Enables or disables vibration across the ongoing timer run (active stage + all queued stages).
     * Turning ON is silent until the next countdown/boundary alert; turning OFF cancels any in-flight vibration immediately.
     */
    fun setVibrationEnabled(enabled: Boolean) {
        val current = _snapshot.value
        if (current.phase == TimerPhase.FINISHED) return
        if (!enabled) {
            alertController.cancelVibration()
        }
        if (config.vibrationEnabled == enabled &&
            current.activeConfig.vibrationEnabled == enabled &&
            current.queuedStages.all { it.config.vibrationEnabled == enabled }
        ) return
        config = config.copy(vibrationEnabled = enabled)
        _snapshot.value = current.copy(
            activeConfig = config,
            queuedStages = current.queuedStages.map { syncStageAlerts(it) }
        )
    }

    /**
     * Restarts the active stage from Round 1 while preserving [TimerSnapshot.queuedStages]
     * and [TimerSnapshot.completedStagesCount].
     */
    fun restartCurrentStage() {
        val preservedQueue = _snapshot.value.queuedStages.map { syncStageAlerts(it) }
        val preservedCompleted = _snapshot.value.completedStagesCount
        timerJob?.cancel()
        alertController.stopTone()
        alertController.cancelVibration()
        _snapshot.value = _snapshot.value.copy(
            activeConfig = config,
            queuedStages = preservedQueue,
            completedStagesCount = preservedCompleted,
            remainingRoundsDurationOverrideSeconds = null,
            remainingRoundsRestOverrideSeconds = null,
            totalSecondsElapsed = 0
        )
        launchConfiguredStage()
    }

    /**
     * Launches a new stage directly from [TimerPhase.FINISHED], optionally entering [TimerPhase.TRANSITION] first.
     */
    fun continueFromFinished(nextConfig: WorkoutTimerConfig, transitionSeconds: Int = 0) {
        val current = _snapshot.value
        if (current.phase != TimerPhase.FINISHED) return

        timerJob?.cancel()
        val syncedNext = nextConfig.copy(
            soundEnabled = config.soundEnabled,
            vibrationEnabled = config.vibrationEnabled
        )
        val sanitizedTransition = transitionSeconds.coerceAtLeast(0)
        if (sanitizedTransition > 0) {
            val queued = listOf(QueuedTimerStage(config = syncedNext, transitionSeconds = sanitizedTransition))
            val totalRem = calculateTotalSecondsRemaining(
                config = config,
                phase = TimerPhase.TRANSITION,
                currentRound = current.currentRound,
                totalRounds = current.totalRounds,
                roundSecondsRemaining = sanitizedTransition,
                activeRoundRestSeconds = 0,
                remainingRoundsDurationOverrideSeconds = null,
                remainingRoundsRestOverrideSeconds = null,
                queuedStages = queued
            )
            _snapshot.value = current.copy(
                phase = TimerPhase.TRANSITION,
                isRunning = true,
                roundSecondsRemaining = sanitizedTransition,
                roundSecondsElapsed = 0,
                roundTotalSeconds = sanitizedTransition,
                activeRoundRestSeconds = 0,
                remainingRoundsDurationOverrideSeconds = null,
                remainingRoundsRestOverrideSeconds = null,
                queuedStages = queued,
                totalSecondsRemaining = totalRem
            )
            timerJob = scope.launch { runTimerLoop() }
        } else {
            promoteToConfig(
                nextConfig = syncedNext,
                newQueuedStages = emptyList(),
                incrementCompletedStages = true,
                forceRun = true
            )
        }
    }

    /** Adjusts total rounds by [delta], clamped to >= currentRound, purging stale next-round overrides if shrunk. */
    fun adjustTotalRounds(delta: Int) {
        val current = _snapshot.value
        if (current.phase == TimerPhase.TRANSITION || current.phase == TimerPhase.FINISHED) return
        val baseTotal = if (current.phase == TimerPhase.IDLE) config.totalRounds else current.totalRounds
        setTotalRounds(baseTotal + delta)
    }

    /** Sets total rounds to [newTotal], clamped to >= currentRound, purging next-round overrides if shrunk to currentRound. */
    fun setTotalRounds(newTotal: Int) {
        val current = _snapshot.value
        if (current.phase == TimerPhase.TRANSITION || current.phase == TimerPhase.FINISHED) return

        val minAllowed = if (current.phase == TimerPhase.IDLE) 1 else current.currentRound.coerceAtLeast(1)
        val clampedTotal = newTotal.coerceIn(minAllowed, 999)
        config = config.copy(totalRounds = clampedTotal)

        val keepOverrides = current.phase != TimerPhase.IDLE
        val remainingWorkOverride = if (keepOverrides) current.remainingRoundsDurationOverrideSeconds else null
        val remainingRestOverride = if (keepOverrides) current.remainingRoundsRestOverrideSeconds else null

        val recalculatedTotal = if (current.phase == TimerPhase.IDLE) {
            calculateTotalSecondsRemaining(
                config = config,
                phase = TimerPhase.IDLE,
                currentRound = 1,
                totalRounds = clampedTotal,
                roundSecondsRemaining = config.baseWorkDurationSeconds(),
                activeRoundRestSeconds = config.baseRestDurationSeconds(),
                remainingRoundsDurationOverrideSeconds = null,
                remainingRoundsRestOverrideSeconds = null,
                queuedStages = current.queuedStages
            )
        } else {
            calculateTotalSecondsRemaining(
                config = config,
                phase = current.phase,
                currentRound = current.currentRound,
                totalRounds = clampedTotal,
                roundSecondsRemaining = current.roundSecondsRemaining,
                activeRoundRestSeconds = current.activeRoundRestSeconds,
                remainingRoundsDurationOverrideSeconds = remainingWorkOverride,
                remainingRoundsRestOverrideSeconds = remainingRestOverride,
                queuedStages = current.queuedStages
            )
        }

        _snapshot.value = current.copy(
            totalRounds = clampedTotal,
            activeConfig = config,
            remainingRoundsDurationOverrideSeconds = remainingWorkOverride,
            remainingRoundsRestOverrideSeconds = remainingRestOverride,
            totalSecondsRemaining = recalculatedTotal
        )
    }

    /** Adjusts the carry-forward work/interval duration override for all remaining rounds `currentRound + 1..totalRounds`. */
    fun adjustRemainingRoundsDuration(deltaSeconds: Int) {
        val current = _snapshot.value
        if (!canEditRemainingRounds(current)) return
        val baseline = current.remainingRoundsDurationOverrideSeconds ?: config.baseWorkDurationSeconds().coerceAtLeast(5)
        setRemainingRoundsDuration(baseline + deltaSeconds)
    }

    /** Sets the carry-forward work/interval duration override for all remaining rounds `currentRound + 1..totalRounds`, clamped `>= 5s`. */
    fun setRemainingRoundsDuration(newSeconds: Int) {
        val current = _snapshot.value
        if (!canEditRemainingRounds(current)) return
        val clamped = newSeconds.coerceIn(5, 86400)
        val effectiveOverride = if (clamped == config.baseWorkDurationSeconds()) null else clamped
        updateOverrides(effectiveOverride, current.remainingRoundsRestOverrideSeconds)
    }

    /** Adjusts the carry-forward Tabata rest duration override for all remaining rounds `currentRound + 1..totalRounds`. */
    fun adjustRemainingRoundsRestDuration(deltaSeconds: Int) {
        val current = _snapshot.value
        if (!canEditRemainingRounds(current) || config.mode != TimerMode.TABATA) return
        val baseline = current.remainingRoundsRestOverrideSeconds ?: config.baseRestDurationSeconds()
        setRemainingRoundsRestDuration(baseline + deltaSeconds)
    }

    /** Sets the carry-forward Tabata rest duration override for all remaining rounds `currentRound + 1..totalRounds`, clamped `>= 0s`. */
    fun setRemainingRoundsRestDuration(newSeconds: Int) {
        val current = _snapshot.value
        if (!canEditRemainingRounds(current) || config.mode != TimerMode.TABATA) return
        val clamped = newSeconds.coerceIn(0, 3600)
        val effectiveOverride = if (clamped == config.baseRestDurationSeconds()) null else clamped
        updateOverrides(current.remainingRoundsDurationOverrideSeconds, effectiveOverride)
    }

    /** Resets only the remaining-rounds work/interval override back to [config]'s baseline while preserving any rest override. */
    fun resetRemainingRoundsDuration() {
        val current = _snapshot.value
        if (current.phase !in setOf(TimerPhase.PREP, TimerPhase.WORK, TimerPhase.REST)) return
        if (current.remainingRoundsDurationOverrideSeconds == null) return
        updateOverrides(nextWork = null, nextRest = current.remainingRoundsRestOverrideSeconds)
    }

    /** Resets only the remaining-rounds Tabata rest override back to [config]'s baseline while preserving any work override. */
    fun resetRemainingRoundsRestDuration() {
        val current = _snapshot.value
        if (current.phase !in setOf(TimerPhase.PREP, TimerPhase.WORK, TimerPhase.REST)) return
        if (current.remainingRoundsRestOverrideSeconds == null) return
        updateOverrides(nextWork = current.remainingRoundsDurationOverrideSeconds, nextRest = null)
    }

    /** Clears both pending carry-forward overrides for remaining rounds `currentRound + 1..totalRounds`. */
    fun clearRemainingRoundsOverrides() {
        val current = _snapshot.value
        if (current.phase !in setOf(TimerPhase.PREP, TimerPhase.WORK, TimerPhase.REST)) return
        if (current.remainingRoundsDurationOverrideSeconds == null && current.remainingRoundsRestOverrideSeconds == null) return
        updateOverrides(nextWork = null, nextRest = null)
    }

    /** Replaces the full upcoming stage queue in any phase, finishing cleanly if removed mid-transition. */
    fun setQueuedStages(stages: List<QueuedTimerStage>) {
        val current = _snapshot.value
        val sanitized = stages.map {
            syncStageAlerts(it.copy(transitionSeconds = it.transitionSeconds.coerceAtLeast(0)))
        }
        if (current.phase == TimerPhase.TRANSITION && sanitized.isEmpty()) {
            _snapshot.value = current.copy(queuedStages = emptyList())
            finishTimer(totalElapsedOverride = current.totalSecondsElapsed)
            return
        }
        val recalculatedTotal = calculateTotalSecondsRemaining(
            config = config,
            phase = current.phase,
            currentRound = current.currentRound,
            totalRounds = current.totalRounds,
            roundSecondsRemaining = current.roundSecondsRemaining,
            activeRoundRestSeconds = current.activeRoundRestSeconds,
            remainingRoundsDurationOverrideSeconds = current.remainingRoundsDurationOverrideSeconds,
            remainingRoundsRestOverrideSeconds = current.remainingRoundsRestOverrideSeconds,
            queuedStages = sanitized
        )
        _snapshot.value = current.copy(
            queuedStages = sanitized,
            totalSecondsRemaining = recalculatedTotal
        )
    }

    /** Updates a specific queued stage by [stageId] in place, syncing active transition countdown if head. */
    fun updateQueuedStage(stageId: String, updated: QueuedTimerStage) {
        val current = _snapshot.value
        val idx = current.queuedStages.indexOfFirst { it.id == stageId }
        if (idx < 0) return

        val sanitizedStage = syncStageAlerts(
            updated.copy(
                id = stageId,
                transitionSeconds = updated.transitionSeconds.coerceAtLeast(0)
            )
        )
        val updatedList = current.queuedStages.toMutableList().apply {
            set(idx, sanitizedStage)
        }.toList()

        if (current.phase == TimerPhase.TRANSITION && idx == 0) {
            if (sanitizedStage.transitionSeconds <= 0) {
                _snapshot.value = current.copy(queuedStages = updatedList)
                promoteQueuedNextStage(forceRun = current.isRunning)
                return
            }
            val previousTransition = current.queuedStages.first().transitionSeconds
            if (sanitizedStage.transitionSeconds != previousTransition) {
                val newRem = sanitizedStage.transitionSeconds.coerceIn(1, 3600)
                val totalRem = calculateTotalSecondsRemaining(
                    config = config,
                    phase = TimerPhase.TRANSITION,
                    currentRound = current.currentRound,
                    totalRounds = current.totalRounds,
                    roundSecondsRemaining = newRem,
                    activeRoundRestSeconds = 0,
                    remainingRoundsDurationOverrideSeconds = null,
                    remainingRoundsRestOverrideSeconds = null,
                    queuedStages = updatedList
                )
                _snapshot.value = current.copy(
                    roundSecondsRemaining = newRem,
                    roundTotalSeconds = maxOf(current.roundTotalSeconds, newRem),
                    queuedStages = updatedList,
                    totalSecondsRemaining = totalRem
                )
                return
            }
        }
        setQueuedStages(updatedList)
    }

    /** Removes a queued stage by [stageId], finishing cleanly if the sole head stage is removed mid-transition. */
    fun removeQueuedStage(stageId: String) {
        removeQueuedStageWithSnapshot(stageId)
    }

    /** Moves a queued stage up or down by [delta], syncing live TRANSITION state if the head stage swaps. */
    fun moveQueuedStage(stageId: String, delta: Int): Boolean {
        val currentQueue = _snapshot.value.queuedStages
        val idx = currentQueue.indexOfFirst { it.id == stageId }
        if (idx < 0) return false
        val target = idx + delta
        if (target !in currentQueue.indices || target == idx) return false
        val nextIds = currentQueue.map { it.id }.toMutableList().apply {
            val moved = removeAt(idx)
            add(target, moved)
        }
        reorderQueuedStages(nextIds)
        return true
    }

    /** Reorders upcoming queued stages according to [orderedIds], handling live TRANSITION head swaps safely. */
    fun reorderQueuedStages(orderedIds: List<String>) {
        val current = _snapshot.value
        if (current.queuedStages.size <= 1) return
        val oldHeadId = current.queuedStages.firstOrNull()?.id
        val byId = current.queuedStages.associateBy { it.id }
        val seen = HashSet<String>(orderedIds.size)
        val reordered = buildList {
            orderedIds.forEach { id ->
                if (seen.add(id)) {
                    byId[id]?.let { add(it) }
                }
            }
            current.queuedStages.forEach { existing ->
                if (seen.add(existing.id)) add(existing)
            }
        }
        val newHead = reordered.firstOrNull()
        if (current.phase == TimerPhase.TRANSITION && oldHeadId != null && newHead != null && newHead.id != oldHeadId) {
            if (newHead.transitionSeconds <= 0) {
                _snapshot.value = current.copy(queuedStages = reordered)
                promoteQueuedNextStage(forceRun = current.isRunning)
                return
            }
            val nextRem = newHead.transitionSeconds.coerceIn(1, 3600)
            val totalRem = calculateTotalSecondsRemaining(
                config = config,
                phase = TimerPhase.TRANSITION,
                currentRound = current.currentRound,
                totalRounds = current.totalRounds,
                roundSecondsRemaining = nextRem,
                activeRoundRestSeconds = 0,
                remainingRoundsDurationOverrideSeconds = null,
                remainingRoundsRestOverrideSeconds = null,
                queuedStages = reordered
            )
            _snapshot.value = current.copy(
                roundSecondsRemaining = nextRem,
                roundSecondsElapsed = 0,
                roundTotalSeconds = nextRem,
                queuedStages = reordered,
                totalSecondsRemaining = totalRem
            )
            return
        }
        setQueuedStages(reordered)
    }

    /** Removes a queued stage while returning a lossless recovery snapshot for Undo (including mid-TRANSITION recovery). */
    fun removeQueuedStageWithSnapshot(stageId: String): RemovedTimerStageSnapshot? {
        val current = _snapshot.value
        val idx = current.queuedStages.indexOfFirst { it.id == stageId }
        if (idx < 0) return null
        val removedStage = current.queuedStages[idx]
        val snapshot = RemovedTimerStageSnapshot(
            stage = removedStage,
            originalIndex = idx,
            wasDuringTransitionHead = current.phase == TimerPhase.TRANSITION && idx == 0,
            transitionSecondsRemaining = current.roundSecondsRemaining,
            transitionRoundTotalSeconds = current.roundTotalSeconds,
            transitionWasRunning = current.isRunning
        )
        val nextQueue = current.queuedStages.filterNot { it.id == stageId }
        if (current.phase == TimerPhase.TRANSITION && idx == 0) {
            if (nextQueue.isEmpty()) {
                setQueuedStages(emptyList())
                return snapshot
            }
            val newHead = nextQueue.first()
            if (newHead.transitionSeconds <= 0) {
                _snapshot.value = current.copy(queuedStages = nextQueue)
                promoteQueuedNextStage(forceRun = current.isRunning)
                return snapshot
            }
            val nextRem = newHead.transitionSeconds.coerceIn(1, 3600)
            val totalRem = calculateTotalSecondsRemaining(
                config = config,
                phase = TimerPhase.TRANSITION,
                currentRound = current.currentRound,
                totalRounds = current.totalRounds,
                roundSecondsRemaining = nextRem,
                activeRoundRestSeconds = 0,
                remainingRoundsDurationOverrideSeconds = null,
                remainingRoundsRestOverrideSeconds = null,
                queuedStages = nextQueue
            )
            _snapshot.value = current.copy(
                roundSecondsRemaining = nextRem,
                roundSecondsElapsed = 0,
                roundTotalSeconds = nextRem,
                queuedStages = nextQueue,
                totalSecondsRemaining = totalRem
            )
            return snapshot
        }
        setQueuedStages(nextQueue)
        return snapshot
    }

    /** Restores a previously removed queued stage (including recovering from TRANSITION -> FINISHED when sole stage was removed). */
    fun restoreQueuedStage(snapshot: RemovedTimerStageSnapshot): Boolean {
        val current = _snapshot.value
        val syncedStage = syncStageAlerts(snapshot.stage)
        if (current.queuedStages.any { it.id == syncedStage.id }) return false
        if (snapshot.wasDuringTransitionHead && current.phase == TimerPhase.FINISHED && current.queuedStages.isEmpty()) {
            val restoredQueue = listOf(syncedStage)
            val remSecs = snapshot.transitionSecondsRemaining.coerceAtLeast(1)
            val roundTotal = maxOf(snapshot.transitionRoundTotalSeconds, remSecs)
            val totalRem = calculateTotalSecondsRemaining(
                config = config,
                phase = TimerPhase.TRANSITION,
                currentRound = current.currentRound,
                totalRounds = current.totalRounds,
                roundSecondsRemaining = remSecs,
                activeRoundRestSeconds = 0,
                remainingRoundsDurationOverrideSeconds = null,
                remainingRoundsRestOverrideSeconds = null,
                queuedStages = restoredQueue
            )
            timerJob?.cancel()
            _snapshot.value = current.copy(
                phase = TimerPhase.TRANSITION,
                isRunning = snapshot.transitionWasRunning,
                roundSecondsRemaining = remSecs,
                roundSecondsElapsed = (roundTotal - remSecs).coerceAtLeast(0),
                roundTotalSeconds = roundTotal,
                activeRoundRestSeconds = 0,
                remainingRoundsDurationOverrideSeconds = null,
                remainingRoundsRestOverrideSeconds = null,
                queuedStages = restoredQueue,
                totalSecondsRemaining = totalRem
            )
            if (snapshot.transitionWasRunning) {
                timerJob = scope.launch { runTimerLoop() }
            }
            return true
        }
        val nextQueue = current.queuedStages.toMutableList()
        val targetIdx = snapshot.originalIndex.coerceIn(0, nextQueue.size)
        nextQueue.add(targetIdx, syncedStage)
        if (current.phase == TimerPhase.TRANSITION && snapshot.wasDuringTransitionHead && targetIdx == 0) {
            val remSecs = snapshot.transitionSecondsRemaining.coerceAtLeast(1)
            val roundTotal = maxOf(snapshot.transitionRoundTotalSeconds, remSecs)
            val totalRem = calculateTotalSecondsRemaining(
                config = config,
                phase = TimerPhase.TRANSITION,
                currentRound = current.currentRound,
                totalRounds = current.totalRounds,
                roundSecondsRemaining = remSecs,
                activeRoundRestSeconds = 0,
                remainingRoundsDurationOverrideSeconds = null,
                remainingRoundsRestOverrideSeconds = null,
                queuedStages = nextQueue
            )
            _snapshot.value = current.copy(
                roundSecondsRemaining = remSecs,
                roundSecondsElapsed = (roundTotal - remSecs).coerceAtLeast(0),
                roundTotalSeconds = roundTotal,
                queuedStages = nextQueue,
                totalSecondsRemaining = totalRem
            )
            return true
        }
        setQueuedStages(nextQueue)
        return true
    }

    /** Appends a new stage to the tail of [TimerSnapshot.queuedStages]. */
    fun appendQueuedStage(stage: QueuedTimerStage) {
        val sanitized = stage.copy(transitionSeconds = stage.transitionSeconds.coerceAtLeast(0))
        setQueuedStages(_snapshot.value.queuedStages + sanitized)
    }

    /** Sets or clears the head stage (`queuedNextStage`) while preserving any trailing queued stages. */
    fun setQueuedNextStage(nextStage: QueuedTimerStage?) {
        val currentQueue = _snapshot.value.queuedStages
        val updatedQueue = if (nextStage == null) {
            currentQueue.drop(1)
        } else {
            val preservedId = currentQueue.firstOrNull()?.id ?: nextStage.id
            listOf(nextStage.copy(id = preservedId)) + currentQueue.drop(1)
        }
        setQueuedStages(updatedQueue)
    }

    /** Updates the config of [TimerSnapshot.queuedNextStage] (or initializes with 60s transition if absent). */
    fun updateQueuedNextConfig(nextConfig: WorkoutTimerConfig) {
        val existingHead = _snapshot.value.queuedStages.firstOrNull()
        val updatedHead = if (existingHead != null) {
            existingHead.copy(config = nextConfig)
        } else {
            QueuedTimerStage(config = nextConfig, transitionSeconds = 60)
        }
        setQueuedNextStage(updatedHead)
    }

    /** Adjusts remaining countdown seconds while in [TimerPhase.TRANSITION]. */
    fun adjustTransitionRemaining(deltaSeconds: Int) {
        val current = _snapshot.value
        if (current.phase != TimerPhase.TRANSITION) return
        setTransitionRemaining(current.roundSecondsRemaining + deltaSeconds)
    }

    /** Sets exact remaining countdown seconds during [TimerPhase.TRANSITION], promoting immediately at `0s`. */
    fun setTransitionRemaining(newSeconds: Int) {
        val current = _snapshot.value
        if (current.phase != TimerPhase.TRANSITION) return
        val clamped = newSeconds.coerceIn(0, 3600)
        if (clamped == 0) {
            if (current.queuedNextStage != null) {
                promoteQueuedNextStage(forceRun = current.isRunning)
            } else {
                finishTimer()
            }
            return
        }
        val updatedQueue = if (current.queuedStages.isNotEmpty()) {
            listOf(current.queuedStages.first().copy(transitionSeconds = clamped)) + current.queuedStages.drop(1)
        } else {
            emptyList()
        }
        val totalRem = calculateTotalSecondsRemaining(
            config = config,
            phase = TimerPhase.TRANSITION,
            currentRound = current.currentRound,
            totalRounds = current.totalRounds,
            roundSecondsRemaining = clamped,
            activeRoundRestSeconds = 0,
            remainingRoundsDurationOverrideSeconds = null,
            remainingRoundsRestOverrideSeconds = null,
            queuedStages = updatedQueue
        )
        _snapshot.value = current.copy(
            roundSecondsRemaining = clamped,
            roundTotalSeconds = maxOf(current.roundTotalSeconds, clamped),
            queuedStages = updatedQueue,
            totalSecondsRemaining = totalRem
        )
    }

    /** Adjusts remaining countdown seconds of the active [TimerPhase.WORK] or [TimerPhase.REST] interval. */
    fun adjustCurrentIntervalRemaining(deltaSeconds: Int) {
        val current = _snapshot.value
        if (current.phase != TimerPhase.WORK && current.phase != TimerPhase.REST) return
        val target = (current.roundSecondsRemaining.toLong() + deltaSeconds.toLong())
            .coerceIn(MIN_CURRENT_INTERVAL_SECONDS.toLong(), MAX_CURRENT_INTERVAL_SECONDS.toLong())
            .toInt()
        setCurrentIntervalRemaining(target)
    }

    /**
     * Sets exact remaining countdown seconds for the active [TimerPhase.WORK] or [TimerPhase.REST] interval,
     * clamped to [MIN_CURRENT_INTERVAL_SECONDS]..[MAX_CURRENT_INTERVAL_SECONDS].
     *
     * Strictly scoped to the current interval: preserves elapsed seconds, updates `roundTotalSeconds` to
     * `roundSecondsElapsed + clamped`, recalculates `totalSecondsRemaining`, and leaves future-round
     * overrides, active config, Tabata rest and queued stages untouched.
     */
    fun setCurrentIntervalRemaining(newSeconds: Int) {
        val current = _snapshot.value
        if (current.phase != TimerPhase.WORK && current.phase != TimerPhase.REST) return
        val clamped = newSeconds.coerceIn(MIN_CURRENT_INTERVAL_SECONDS, MAX_CURRENT_INTERVAL_SECONDS)
        if (clamped == current.roundSecondsRemaining) return

        val updatedRoundTotal = (current.roundSecondsElapsed.toLong() + clamped.toLong())
            .coerceIn(1L, Int.MAX_VALUE.toLong())
            .toInt()
        val totalRem = calculateTotalSecondsRemaining(
            config = config,
            phase = current.phase,
            currentRound = current.currentRound,
            totalRounds = current.totalRounds,
            roundSecondsRemaining = clamped,
            activeRoundRestSeconds = current.activeRoundRestSeconds,
            remainingRoundsDurationOverrideSeconds = current.remainingRoundsDurationOverrideSeconds,
            remainingRoundsRestOverrideSeconds = current.remainingRoundsRestOverrideSeconds,
            queuedStages = current.queuedStages
        )
        _snapshot.value = current.copy(
            roundSecondsRemaining = clamped,
            roundTotalSeconds = updatedRoundTotal,
            totalSecondsRemaining = totalRem
        )
    }

    fun skipRound() {
        val current = _snapshot.value
        if (!current.isRunning &&
            current.phase != TimerPhase.WORK &&
            current.phase != TimerPhase.REST &&
            current.phase != TimerPhase.PREP &&
            current.phase != TimerPhase.TRANSITION
        ) return

        val wasRunning = current.isRunning
        if (current.phase == TimerPhase.TRANSITION) {
            promoteQueuedNextStage(forceRun = true)
            return
        }

        timerJob?.cancel()
        advanceToNextPhaseOrRound(fromLoop = false)
        if (_snapshot.value.isRunning && _snapshot.value.phase != TimerPhase.FINISHED && !wasRunning) {
            timerJob = scope.launch { runTimerLoop() }
        } else if (wasRunning && _snapshot.value.isRunning && _snapshot.value.phase != TimerPhase.FINISHED) {
            timerJob = scope.launch { runTimerLoop() }
        }
    }

    /**
     * Rewinds the active timer to the previous round or phase.
     *
     * - If in [TimerPhase.FINISHED], rewinds to the final work round in a clean paused state (`isRunning = false`)
     *   for multi-round sessions (and EMOM/TABATA/DEATH_BY), keeping single-round AMRAP/TIME_CAP/REST a strict no-op.
     *   Carry-forward remaining-rounds overrides are cleared so the final round restores the block's original baseline.
     * - If in [TimerPhase.IDLE], [TimerPhase.PREP], or [TimerPhase.TRANSITION], this is a strict no-op.
     * - For [TimerMode.TABATA] in [TimerPhase.REST], reverts to [TimerPhase.WORK] of the same round using the carried
     *   [TimerSnapshot.remainingRoundsDurationOverrideSeconds] (or the base work duration when none is set).
     * - Otherwise decrements `currentRound` if `> 1` and re-enters that round at the carried remaining-rounds
     *   work/rest overrides (or the base durations when none are set), preserving the active block's adjusted pace.
     */
    fun previousRound() {
        val current = _snapshot.value
        if (current.phase == TimerPhase.IDLE ||
            current.phase == TimerPhase.PREP ||
            current.phase == TimerPhase.TRANSITION
        ) return

        if (current.phase == TimerPhase.FINISHED) {
            if (current.totalRounds <= 1 &&
                config.mode in setOf(TimerMode.AMRAP, TimerMode.TIME_CAP, TimerMode.REST)
            ) {
                return
            }
            timerJob?.cancel()
            val finalRound = current.totalRounds.coerceAtLeast(1)
            val roundSecs = config.baseWorkDurationSeconds()
            val restSecs = config.baseRestDurationSeconds()
            val remainingTotal = calculateTotalSecondsRemaining(
                config = config,
                phase = TimerPhase.WORK,
                currentRound = finalRound,
                totalRounds = finalRound,
                roundSecondsRemaining = roundSecs,
                activeRoundRestSeconds = restSecs,
                remainingRoundsDurationOverrideSeconds = null,
                remainingRoundsRestOverrideSeconds = null,
                queuedStages = current.queuedStages
            )
            _snapshot.value = current.copy(
                phase = TimerPhase.WORK,
                isRunning = false,
                currentRound = finalRound,
                roundSecondsRemaining = roundSecs,
                roundSecondsElapsed = 0,
                roundTotalSeconds = roundSecs,
                activeRoundRestSeconds = restSecs,
                remainingRoundsDurationOverrideSeconds = null,
                remainingRoundsRestOverrideSeconds = null,
                targetRepsCurrentRound = if (config.mode == TimerMode.DEATH_BY) finalRound else 1,
                totalSecondsRemaining = remainingTotal
            )
            return
        }

        if (config.mode == TimerMode.TABATA && current.phase == TimerPhase.REST) {
            val workSecs = (current.remainingRoundsDurationOverrideSeconds ?: config.baseWorkDurationSeconds()).coerceAtLeast(1)
            val restSecs = current.activeRoundRestSeconds.coerceAtLeast(0)
            val remainingTotal = calculateTotalSecondsRemaining(
                config = config,
                phase = TimerPhase.WORK,
                currentRound = current.currentRound,
                totalRounds = current.totalRounds,
                roundSecondsRemaining = workSecs,
                activeRoundRestSeconds = restSecs,
                remainingRoundsDurationOverrideSeconds = current.remainingRoundsDurationOverrideSeconds,
                remainingRoundsRestOverrideSeconds = current.remainingRoundsRestOverrideSeconds,
                queuedStages = current.queuedStages
            )
            _snapshot.value = current.copy(
                phase = TimerPhase.WORK,
                roundSecondsRemaining = workSecs,
                roundSecondsElapsed = 0,
                roundTotalSeconds = workSecs,
                totalSecondsRemaining = remainingTotal
            )
            return
        }

        if (current.totalRounds <= 1 &&
            config.mode in setOf(TimerMode.AMRAP, TimerMode.TIME_CAP, TimerMode.REST)
        ) {
            return
        }

        if (current.currentRound <= 1) return

        val prevRound = current.currentRound - 1
        val carriedWorkOverride = current.remainingRoundsDurationOverrideSeconds
        val carriedRestOverride = current.remainingRoundsRestOverrideSeconds
        val roundSecs = (carriedWorkOverride ?: config.baseWorkDurationSeconds()).coerceAtLeast(1)
        val restSecs = (carriedRestOverride ?: config.baseRestDurationSeconds()).coerceAtLeast(0)
        val remainingTotal = calculateTotalSecondsRemaining(
            config = config,
            phase = TimerPhase.WORK,
            currentRound = prevRound,
            totalRounds = current.totalRounds,
            roundSecondsRemaining = roundSecs,
            activeRoundRestSeconds = restSecs,
            remainingRoundsDurationOverrideSeconds = carriedWorkOverride,
            remainingRoundsRestOverrideSeconds = carriedRestOverride,
            queuedStages = current.queuedStages
        )
        _snapshot.value = current.copy(
            phase = TimerPhase.WORK,
            currentRound = prevRound,
            roundSecondsRemaining = roundSecs,
            roundSecondsElapsed = 0,
            roundTotalSeconds = roundSecs,
            activeRoundRestSeconds = restSecs,
            remainingRoundsDurationOverrideSeconds = carriedWorkOverride,
            remainingRoundsRestOverrideSeconds = carriedRestOverride,
            targetRepsCurrentRound = if (config.mode == TimerMode.DEATH_BY) prevRound else 1,
            totalSecondsRemaining = remainingTotal
        )
    }

    private fun resetInternal(
        queuedStages: List<QueuedTimerStage>,
        resetCompletedStages: Boolean,
        resetAlerts: Boolean = false
    ) {
        timerJob?.cancel()
        if (resetAlerts) {
            alertController.stopTone()
            alertController.cancelVibration()
            config = config.copy(soundEnabled = false, vibrationEnabled = false)
        }
        val totalSecs = calculateInitialTotalSeconds(config, queuedStages)
        val roundSecs = calculateInitialRoundSeconds(config)
        val completedCount = if (resetCompletedStages) 0 else _snapshot.value.completedStagesCount

        _snapshot.value = TimerSnapshot(
            phase = TimerPhase.IDLE,
            isRunning = false,
            currentRound = 1,
            totalRounds = config.totalRounds,
            roundSecondsRemaining = roundSecs,
            roundSecondsElapsed = 0,
            roundTotalSeconds = roundSecs,
            totalSecondsElapsed = 0,
            totalSecondsRemaining = totalSecs,
            targetRepsCurrentRound = 1,
            workoutLabel = config.workoutLabel,
            mode = config.mode,
            activeConfig = config,
            activeRoundRestSeconds = config.baseRestDurationSeconds(),
            remainingRoundsDurationOverrideSeconds = null,
            remainingRoundsRestOverrideSeconds = null,
            queuedStages = queuedStages,
            completedStagesCount = completedCount
        )
    }

    private fun launchConfiguredStage() {
        timerJob?.cancel()
        if (config.prepCountdownSeconds > 0) {
            timerJob = scope.launch { runPrepPhase() }
        } else {
            timerJob = scope.launch { startMainTimer() }
        }
    }

    private fun canEditRemainingRounds(current: TimerSnapshot): Boolean =
        current.phase in setOf(TimerPhase.PREP, TimerPhase.WORK, TimerPhase.REST) &&
            current.currentRound < current.totalRounds

    private fun updateOverrides(nextWork: Int?, nextRest: Int?) {
        val current = _snapshot.value
        val recalculatedTotal = calculateTotalSecondsRemaining(
            config = config,
            phase = current.phase,
            currentRound = current.currentRound,
            totalRounds = current.totalRounds,
            roundSecondsRemaining = current.roundSecondsRemaining,
            activeRoundRestSeconds = current.activeRoundRestSeconds,
            remainingRoundsDurationOverrideSeconds = nextWork,
            remainingRoundsRestOverrideSeconds = nextRest,
            queuedStages = current.queuedStages
        )
        _snapshot.value = current.copy(
            remainingRoundsDurationOverrideSeconds = nextWork,
            remainingRoundsRestOverrideSeconds = nextRest,
            totalSecondsRemaining = recalculatedTotal
        )
    }

    private suspend fun runPrepPhase() {
        var prepLeft = config.prepCountdownSeconds
        val current = _snapshot.value
        val totalSecs = calculateTotalSecondsRemaining(
            config = config,
            phase = TimerPhase.PREP,
            currentRound = 1,
            totalRounds = config.totalRounds,
            roundSecondsRemaining = config.baseWorkDurationSeconds(),
            activeRoundRestSeconds = config.baseRestDurationSeconds(),
            remainingRoundsDurationOverrideSeconds = null,
            remainingRoundsRestOverrideSeconds = null,
            queuedStages = current.queuedStages
        )
        _snapshot.value = current.copy(
            phase = TimerPhase.PREP,
            isRunning = true,
            currentRound = 1,
            totalRounds = config.totalRounds,
            roundSecondsRemaining = prepLeft,
            roundSecondsElapsed = 0,
            roundTotalSeconds = config.prepCountdownSeconds,
            totalSecondsElapsed = 0,
            totalSecondsRemaining = totalSecs,
            targetRepsCurrentRound = 1,
            workoutLabel = config.workoutLabel,
            mode = config.mode,
            activeConfig = config,
            activeRoundRestSeconds = config.baseRestDurationSeconds(),
            remainingRoundsDurationOverrideSeconds = null,
            remainingRoundsRestOverrideSeconds = null
        )

        while (prepLeft > 0) {
            if (prepLeft in 1..3 && config.soundEnabled) playBeep(high = false)
            if (prepLeft in 1..3 && config.vibrationEnabled) vibrateShort()

            delay(1000)
            prepLeft--
            _snapshot.value = _snapshot.value.copy(
                roundSecondsRemaining = prepLeft,
                roundSecondsElapsed = config.prepCountdownSeconds - prepLeft
            )
        }

        if (config.soundEnabled) playBeep(high = true)
        if (config.vibrationEnabled) vibrateLong()
        startMainTimer()
    }

    private suspend fun startMainTimer() {
        enterWorkRound1(totalElapsedBase = 0, isRunning = true)
        runTimerLoop()
    }

    private fun enterWorkRound1(totalElapsedBase: Int, isRunning: Boolean) {
        val current = _snapshot.value
        val roundSecs = calculateInitialRoundSeconds(config)
        val restSecs = config.baseRestDurationSeconds()
        val totalSecs = calculateTotalSecondsRemaining(
            config = config,
            phase = TimerPhase.WORK,
            currentRound = 1,
            totalRounds = config.totalRounds,
            roundSecondsRemaining = roundSecs,
            activeRoundRestSeconds = restSecs,
            remainingRoundsDurationOverrideSeconds = current.remainingRoundsDurationOverrideSeconds,
            remainingRoundsRestOverrideSeconds = current.remainingRoundsRestOverrideSeconds,
            queuedStages = current.queuedStages
        )

        _snapshot.value = current.copy(
            phase = TimerPhase.WORK,
            isRunning = isRunning,
            currentRound = 1,
            totalRounds = config.totalRounds,
            roundSecondsRemaining = roundSecs,
            roundSecondsElapsed = 0,
            roundTotalSeconds = roundSecs,
            totalSecondsElapsed = totalElapsedBase,
            totalSecondsRemaining = totalSecs,
            targetRepsCurrentRound = 1,
            workoutLabel = config.workoutLabel,
            mode = config.mode,
            activeConfig = config,
            activeRoundRestSeconds = restSecs
        )
    }

    private suspend fun runTimerLoop() {
        while (_snapshot.value.isRunning && _snapshot.value.phase != TimerPhase.FINISHED) {
            delay(1000)
            val current = _snapshot.value
            emitActiveTick(current)

            val newRoundRemaining = current.roundSecondsRemaining - 1
            val newRoundElapsed = current.roundSecondsElapsed + 1
            val newTotalElapsed = current.totalSecondsElapsed + 1
            val newTotalRemaining = (current.totalSecondsRemaining - 1).coerceAtLeast(0)
            val sound = current.activeConfig.soundEnabled
            val vibrate = current.activeConfig.vibrationEnabled

            if (newRoundRemaining in 1..3 && sound) {
                playBeep(high = false)
            }
            if (newRoundRemaining in 1..3 && vibrate) {
                vibrateShort()
            }

            if (newRoundRemaining <= 0) {
                if (sound) playBeep(high = true)
                if (vibrate) vibrateLong()
                advanceToNextPhaseOrRound(
                    fromLoop = true,
                    totalElapsedOverride = newTotalElapsed
                )
            } else {
                _snapshot.value = current.copy(
                    roundSecondsRemaining = newRoundRemaining,
                    roundSecondsElapsed = newRoundElapsed,
                    totalSecondsElapsed = newTotalElapsed,
                    totalSecondsRemaining = newTotalRemaining
                )
            }
        }
    }

    private fun advanceToNextPhaseOrRound(
        fromLoop: Boolean = false,
        totalElapsedOverride: Int? = null
    ) {
        val current = _snapshot.value
        val elapsedToCarry = totalElapsedOverride ?: current.totalSecondsElapsed

        if (current.phase == TimerPhase.PREP) {
            if (!fromLoop) timerJob?.cancel()
            enterWorkRound1(totalElapsedBase = 0, isRunning = current.isRunning)
            return
        }

        if (current.phase == TimerPhase.TRANSITION) {
            if (current.queuedNextStage != null) {
                promoteQueuedNextStage(forceRun = true, totalElapsedBase = elapsedToCarry)
            } else {
                finishTimer(totalElapsedOverride = elapsedToCarry)
            }
            return
        }

        if (config.mode == TimerMode.TABATA && current.phase == TimerPhase.WORK) {
            val restSecs = current.activeRoundRestSeconds.coerceAtLeast(0)
            if (restSecs > 0) {
                val remainingTotal = calculateTotalSecondsRemaining(
                    config = config,
                    phase = TimerPhase.REST,
                    currentRound = current.currentRound,
                    totalRounds = current.totalRounds,
                    roundSecondsRemaining = restSecs,
                    activeRoundRestSeconds = 0,
                    remainingRoundsDurationOverrideSeconds = current.remainingRoundsDurationOverrideSeconds,
                    remainingRoundsRestOverrideSeconds = current.remainingRoundsRestOverrideSeconds,
                    queuedStages = current.queuedStages
                )
                _snapshot.value = current.copy(
                    phase = TimerPhase.REST,
                    roundSecondsRemaining = restSecs,
                    roundSecondsElapsed = 0,
                    roundTotalSeconds = restSecs,
                    totalSecondsElapsed = elapsedToCarry,
                    totalSecondsRemaining = remainingTotal
                )
                return
            }
        }

        if (current.currentRound < current.totalRounds) {
            advanceToNextWorkRound(current, elapsedToCarry)
        } else {
            handleStageEnd(current, elapsedToCarry)
        }
    }

    private fun advanceToNextWorkRound(current: TimerSnapshot, elapsedToCarry: Int) {
        val nextRound = current.currentRound + 1
        val carriedWorkOverride = current.remainingRoundsDurationOverrideSeconds
        val carriedRestOverride = current.remainingRoundsRestOverrideSeconds
        val nextWorkSecs = (carriedWorkOverride ?: config.baseWorkDurationSeconds()).coerceAtLeast(1)
        val nextRestSecs = (carriedRestOverride ?: config.baseRestDurationSeconds()).coerceAtLeast(0)
        val nextTargetReps = if (config.mode == TimerMode.DEATH_BY) nextRound else 1
        val totalRem = calculateTotalSecondsRemaining(
            config = config,
            phase = TimerPhase.WORK,
            currentRound = nextRound,
            totalRounds = current.totalRounds,
            roundSecondsRemaining = nextWorkSecs,
            activeRoundRestSeconds = nextRestSecs,
            remainingRoundsDurationOverrideSeconds = carriedWorkOverride,
            remainingRoundsRestOverrideSeconds = carriedRestOverride,
            queuedStages = current.queuedStages
        )
        _snapshot.value = current.copy(
            phase = TimerPhase.WORK,
            currentRound = nextRound,
            roundSecondsRemaining = nextWorkSecs,
            roundSecondsElapsed = 0,
            roundTotalSeconds = nextWorkSecs,
            activeRoundRestSeconds = nextRestSecs,
            remainingRoundsDurationOverrideSeconds = carriedWorkOverride,
            remainingRoundsRestOverrideSeconds = carriedRestOverride,
            targetRepsCurrentRound = nextTargetReps,
            totalSecondsElapsed = elapsedToCarry,
            totalSecondsRemaining = totalRem
        )
    }

    private fun handleStageEnd(current: TimerSnapshot, elapsedToCarry: Int) {
        val queued = current.queuedNextStage
        if (queued == null) {
            finishTimer(totalElapsedOverride = elapsedToCarry)
            return
        }

        if (queued.transitionSeconds > 0) {
            val tSecs = queued.transitionSeconds.coerceAtLeast(1)
            val totalRem = calculateTotalSecondsRemaining(
                config = config,
                phase = TimerPhase.TRANSITION,
                currentRound = current.currentRound,
                totalRounds = current.totalRounds,
                roundSecondsRemaining = tSecs,
                activeRoundRestSeconds = 0,
                remainingRoundsDurationOverrideSeconds = null,
                remainingRoundsRestOverrideSeconds = null,
                queuedStages = current.queuedStages
            )
            _snapshot.value = current.copy(
                phase = TimerPhase.TRANSITION,
                roundSecondsRemaining = tSecs,
                roundSecondsElapsed = 0,
                roundTotalSeconds = tSecs,
                activeRoundRestSeconds = 0,
                remainingRoundsDurationOverrideSeconds = null,
                remainingRoundsRestOverrideSeconds = null,
                totalSecondsElapsed = elapsedToCarry,
                totalSecondsRemaining = totalRem
            )
        } else {
            promoteQueuedNextStage(forceRun = true, totalElapsedBase = elapsedToCarry)
        }
    }

    private fun promoteQueuedNextStage(
        forceRun: Boolean,
        totalElapsedBase: Int = _snapshot.value.totalSecondsElapsed
    ) {
        val currentQueue = _snapshot.value.queuedStages
        val head = currentQueue.firstOrNull() ?: return
        promoteToConfig(
            nextConfig = head.config,
            newQueuedStages = currentQueue.drop(1),
            incrementCompletedStages = true,
            forceRun = forceRun,
            totalElapsedBase = totalElapsedBase
        )
    }

    private fun promoteToConfig(
        nextConfig: WorkoutTimerConfig,
        newQueuedStages: List<QueuedTimerStage>,
        incrementCompletedStages: Boolean,
        forceRun: Boolean,
        totalElapsedBase: Int = _snapshot.value.totalSecondsElapsed
    ) {
        val current = _snapshot.value
        val preservedSound = config.soundEnabled
        val preservedVibration = config.vibrationEnabled
        timerJob?.cancel()
        config = nextConfig.copy(
            soundEnabled = preservedSound,
            vibrationEnabled = preservedVibration
        )
        val syncedQueuedStages = newQueuedStages.map { syncStageAlerts(it) }
        val nextCompletedCount = if (incrementCompletedStages) current.completedStagesCount + 1 else current.completedStagesCount
        val roundSecs = calculateInitialRoundSeconds(config)
        val restSecs = config.baseRestDurationSeconds()
        val totalRem = calculateTotalSecondsRemaining(
            config = config,
            phase = TimerPhase.WORK,
            currentRound = 1,
            totalRounds = config.totalRounds,
            roundSecondsRemaining = roundSecs,
            activeRoundRestSeconds = restSecs,
            remainingRoundsDurationOverrideSeconds = null,
            remainingRoundsRestOverrideSeconds = null,
            queuedStages = syncedQueuedStages
        )

        _snapshot.value = TimerSnapshot(
            phase = TimerPhase.WORK,
            isRunning = forceRun,
            currentRound = 1,
            totalRounds = config.totalRounds,
            roundSecondsRemaining = roundSecs,
            roundSecondsElapsed = 0,
            roundTotalSeconds = roundSecs,
            totalSecondsElapsed = totalElapsedBase,
            totalSecondsRemaining = totalRem,
            targetRepsCurrentRound = 1,
            workoutLabel = config.workoutLabel,
            mode = config.mode,
            activeConfig = config,
            activeRoundRestSeconds = restSecs,
            remainingRoundsDurationOverrideSeconds = null,
            remainingRoundsRestOverrideSeconds = null,
            queuedStages = syncedQueuedStages,
            completedStagesCount = nextCompletedCount
        )

        if (config.soundEnabled) playBeep(high = true)
        if (config.vibrationEnabled) vibrateLong()
        if (forceRun) {
            timerJob = scope.launch { runTimerLoop() }
        }
    }

    private fun finishTimer(totalElapsedOverride: Int? = null) {
        timerJob?.cancel()
        val current = _snapshot.value
        _snapshot.value = current.copy(
            phase = TimerPhase.FINISHED,
            isRunning = false,
            roundSecondsRemaining = 0,
            totalSecondsElapsed = totalElapsedOverride ?: current.totalSecondsElapsed,
            totalSecondsRemaining = 0,
            remainingRoundsDurationOverrideSeconds = null,
            remainingRoundsRestOverrideSeconds = null
        )
        if (config.soundEnabled) {
            playBeep(high = true)
        }
        if (config.vibrationEnabled) {
            vibrateLong()
        }
    }

    private fun calculateInitialTotalSeconds(
        cfg: WorkoutTimerConfig,
        queuedStages: List<QueuedTimerStage> = emptyList()
    ): Int {
        val queuedSeconds = queuedStages.sumOf {
            it.transitionSeconds.coerceAtLeast(0) + it.config.stageTotalSeconds()
        }
        return cfg.stageTotalSeconds() + queuedSeconds
    }

    private fun calculateInitialRoundSeconds(cfg: WorkoutTimerConfig): Int = cfg.baseWorkDurationSeconds()

    private fun syncStageAlerts(
        stage: QueuedTimerStage,
        soundEnabled: Boolean = config.soundEnabled,
        vibrationEnabled: Boolean = config.vibrationEnabled
    ): QueuedTimerStage = stage.copy(
        config = stage.config.copy(
            soundEnabled = soundEnabled,
            vibrationEnabled = vibrationEnabled
        )
    )

    private fun playBeep(high: Boolean) {
        alertController.playBeep(high)
    }

    private fun vibrateShort() {
        alertController.vibrateShort()
    }

    private fun vibrateLong() {
        alertController.vibrateLong()
    }

    fun stop() {
        reset()
    }

    fun release() {
        timerJob?.cancel()
        alertController.release()
    }

    companion object {
        const val MIN_CURRENT_INTERVAL_SECONDS: Int = 1
        const val MAX_CURRENT_INTERVAL_SECONDS: Int = 86_400

        fun getInstance(context: Context): TimerEngine = TimerEngineProvider.get(context)

        /**
         * Backward-compatible overload computing remaining seconds with an optional single [queuedNextStage].
         */
        fun calculateTotalSecondsRemaining(
            config: WorkoutTimerConfig,
            phase: TimerPhase,
            currentRound: Int,
            totalRounds: Int,
            roundSecondsRemaining: Int,
            activeRoundRestSeconds: Int,
            remainingRoundsDurationOverrideSeconds: Int?,
            remainingRoundsRestOverrideSeconds: Int?,
            queuedNextStage: QueuedTimerStage?
        ): Int = calculateTotalSecondsRemaining(
            config = config,
            phase = phase,
            currentRound = currentRound,
            totalRounds = totalRounds,
            roundSecondsRemaining = roundSecondsRemaining,
            activeRoundRestSeconds = activeRoundRestSeconds,
            remainingRoundsDurationOverrideSeconds = remainingRoundsDurationOverrideSeconds,
            remainingRoundsRestOverrideSeconds = remainingRoundsRestOverrideSeconds,
            queuedStages = listOfNotNull(queuedNextStage)
        )

        /**
         * Deterministically computes total seconds remaining across the active round, carry-forward
         * remaining-rounds overrides (`R{c+1}..totalRounds`), and all [queuedStages] + transition countdowns.
         * Excludes [WorkoutTimerConfig.prepCountdownSeconds] during [TimerPhase.PREP] / [TimerPhase.IDLE] for
         * backward compatibility with workout-clock assertions.
         */
        fun calculateTotalSecondsRemaining(
            config: WorkoutTimerConfig,
            phase: TimerPhase,
            currentRound: Int,
            totalRounds: Int,
            roundSecondsRemaining: Int,
            activeRoundRestSeconds: Int,
            remainingRoundsDurationOverrideSeconds: Int?,
            remainingRoundsRestOverrideSeconds: Int?,
            queuedStages: List<QueuedTimerStage>
        ): Int {
            if (phase == TimerPhase.FINISHED) return 0

            if (phase == TimerPhase.TRANSITION) {
                val headWorkOnly = queuedStages.firstOrNull()?.config?.stageTotalSeconds() ?: 0
                val tailTotal = queuedStages.drop(1).sumOf {
                    it.transitionSeconds.coerceAtLeast(0) + it.config.stageTotalSeconds()
                }
                return roundSecondsRemaining.coerceAtLeast(0) + headWorkOnly + tailTotal
            }

            val queuedSeconds = queuedStages.sumOf {
                it.transitionSeconds.coerceAtLeast(0) + it.config.stageTotalSeconds()
            }

            val safeRounds = totalRounds.coerceAtLeast(1)
            val safeCurrent = currentRound.coerceIn(1, safeRounds)

            fun futureAfter(roundIndex: Int): Int {
                if (roundIndex >= safeRounds) return 0
                val remainingCount = (safeRounds - roundIndex).coerceAtLeast(0)
                val perRoundWork = (remainingRoundsDurationOverrideSeconds ?: config.baseWorkDurationSeconds()).coerceAtLeast(0)
                val perRoundRest = if (config.mode == TimerMode.TABATA) {
                    (remainingRoundsRestOverrideSeconds ?: config.baseRestDurationSeconds()).coerceAtLeast(0)
                } else {
                    0
                }
                return remainingCount * (perRoundWork + perRoundRest)
            }

            val activeStageRemaining = when (phase) {
                TimerPhase.IDLE, TimerPhase.PREP -> {
                    config.singleRoundTotalSeconds() + futureAfter(1)
                }
                TimerPhase.WORK -> {
                    val currentRest = if (config.mode == TimerMode.TABATA) {
                        activeRoundRestSeconds.coerceAtLeast(0)
                    } else {
                        0
                    }
                    roundSecondsRemaining.coerceAtLeast(0) + currentRest + futureAfter(safeCurrent)
                }
                TimerPhase.REST -> {
                    roundSecondsRemaining.coerceAtLeast(0) + futureAfter(safeCurrent)
                }
                TimerPhase.TRANSITION, TimerPhase.FINISHED -> 0
            }

            return (activeStageRemaining + queuedSeconds).coerceAtLeast(0)
        }
    }
}
