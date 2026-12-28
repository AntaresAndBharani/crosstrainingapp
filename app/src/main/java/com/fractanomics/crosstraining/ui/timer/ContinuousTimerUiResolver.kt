package com.fractanomics.crosstraining.ui.timer

import androidx.compose.runtime.Immutable
import kotlin.math.abs

/** Pure UI state projection for live round & carry-forward remaining-sets adjustments. */
@Immutable
data class LiveAdjustmentUiState(
    val showRoundControls: Boolean = false,
    val canDecrementRounds: Boolean = false,
    val canIncrementRounds: Boolean = false,
    val canEditRemainingRounds: Boolean = false,
    val isLastRound: Boolean = false,
    val nextRoundIndex: Int = 2,
    val totalRounds: Int = 1,
    val remainingRoundsCount: Int = 0,
    val stepSeconds: Int = 15,
    val baseWorkSeconds: Int = 60,
    val effectiveRemainingWorkSeconds: Int = 60,
    val isRemainingWorkCustomized: Boolean = false,
    val workDeltaFromBaseSeconds: Int = 0,
    val showTabataRemainingRestRow: Boolean = false,
    val baseRestSeconds: Int = 0,
    val effectiveRemainingRestSeconds: Int = 0,
    val isRemainingRestCustomized: Boolean = false,
    val restDeltaFromBaseSeconds: Int = 0,
    val lastRoundHint: String? = null
) {
    /** Compact range label (`"R4–R9"` for multiple remaining sets, `"R9"` for a single remaining set). */
    val remainingRangeLabel: String
        get() = if (nextRoundIndex < totalRounds) "R$nextRoundIndex–R$totalRounds" else "R$nextRoundIndex"

    /** Screen-reader-friendly range text without typographic dash ambiguity. */
    val remainingRangeSpokenLabel: String
        get() = if (nextRoundIndex < totalRounds) "R$nextRoundIndex to R$totalRounds" else "R$nextRoundIndex"
}

/** Pure UI state projection for live current-interval remaining-time adjustments (`WORK` / `REST`). */
@Immutable
data class CurrentIntervalAdjustmentUiState(
    val showControls: Boolean = false,
    val label: String = "Current Interval",
    val spokenLabel: String = "current interval",
    val dialogTitle: String = "Edit Current Interval",
    val stepSeconds: Int = ContinuousTimerUiResolver.CURRENT_INTERVAL_STEP_SECONDS,
    val currentRemainingSeconds: Int = 0,
    val minSeconds: Int = TimerEngine.MIN_CURRENT_INTERVAL_SECONDS,
    val maxSeconds: Int = TimerEngine.MAX_CURRENT_INTERVAL_SECONDS,
    val canDecrement: Boolean = false,
    val canIncrement: Boolean = false
)

/** Pure UI state projection for live mid-timer Audio Beeps and Vibration toggle pills. */
@Immutable
data class LiveAlertControlsUiState(
    val showControls: Boolean = false,
    val soundEnabled: Boolean = false,
    val vibrationEnabled: Boolean = false,
    val soundContentDescription: String = "Audio beeps, off",
    val vibrationContentDescription: String = "Vibration, off"
)

/** Pure UI state projection for bulk block-transition editing (pre-start and live). */
@Immutable
data class BulkTransitionAdjustmentUiState(
    val showControls: Boolean = false,
    val label: String = "Upcoming Transitions",
    val spokenLabel: String = "upcoming transitions",
    val dialogTitle: String = "Set Upcoming Transitions",
    val eligibleCount: Int = 0,
    val stepSeconds: Int = ContinuousTimerUiResolver.CURRENT_INTERVAL_STEP_SECONDS,
    val uniformSeconds: Int? = null,
    val isMixed: Boolean = false,
    val displayValueLabel: String = "02:00",
    val minSeconds: Int = WorkoutTimerQueueBuilder.MIN_TRANSITION_SECONDS,
    val maxSeconds: Int = WorkoutTimerQueueBuilder.MAX_TRANSITION_SECONDS,
    val canDecrement: Boolean = false,
    val canIncrement: Boolean = false
)

/** Curated quick-start stage preset for [NextModeConfigSheet]. */
data class TimerPresetSpec(
    val title: String,
    val subtitle: String,
    val config: WorkoutTimerConfig
)

/**
 * Deterministic pure presentation helpers for continuous multi-stage timer cards, compact bars,
 * notifications, and TalkBack boundary announcements.
 */
object ContinuousTimerUiResolver {

    const val CURRENT_INTERVAL_STEP_SECONDS: Int = 15

    val QUICK_TRANSITION_SECONDS: List<Int> = listOf(0, 30, 60, 90, 120, 180, 300)

    /** Resolves pre-start bulk transition state over eligible stages (skips Warm-up → Block 1). */
    fun resolvePreStartBulkTransitionUiState(
        startingConfig: WorkoutTimerConfig,
        queuedStages: List<QueuedTimerStage>
    ): BulkTransitionAdjustmentUiState {
        val eligible = if (startingConfig.isWarmupStage) queuedStages.drop(1) else queuedStages
        return buildBulkTransitionState(
            eligibleStages = eligible,
            label = "Block Transitions",
            spokenLabel = "block transitions",
            dialogTitle = "Set Block Transitions"
        )
    }

    /** Resolves live bulk transition state over eligible upcoming stages (skips Warm-up → Block 1 and active TRANSITION head). */
    fun resolveBulkTransitionUiState(snapshot: TimerSnapshot): BulkTransitionAdjustmentUiState {
        val isTransitionPhase = snapshot.phase == TimerPhase.TRANSITION
        val activePhase = snapshot.phase in setOf(
            TimerPhase.PREP,
            TimerPhase.WORK,
            TimerPhase.REST,
            TimerPhase.TRANSITION
        )
        if (!activePhase) {
            return BulkTransitionAdjustmentUiState(showControls = false)
        }
        val eligible = if (isTransitionPhase || snapshot.activeConfig.isWarmupStage) {
            snapshot.queuedStages.drop(1)
        } else {
            snapshot.queuedStages
        }
        return if (isTransitionPhase) {
            buildBulkTransitionState(
                eligibleStages = eligible,
                label = "Remaining Transitions",
                spokenLabel = "remaining transitions",
                dialogTitle = "Set Remaining Transitions"
            )
        } else {
            buildBulkTransitionState(
                eligibleStages = eligible,
                label = "Upcoming Transitions",
                spokenLabel = "upcoming transitions",
                dialogTitle = "Set Upcoming Transitions"
            )
        }
    }

    private fun buildBulkTransitionState(
        eligibleStages: List<QueuedTimerStage>,
        label: String,
        spokenLabel: String,
        dialogTitle: String
    ): BulkTransitionAdjustmentUiState {
        if (eligibleStages.isEmpty()) {
            return BulkTransitionAdjustmentUiState(showControls = false)
        }
        val sanitizedValues = eligibleStages.map {
            WorkoutTimerQueueBuilder.sanitizeTransitionSeconds(it.transitionSeconds)
        }
        val first = sanitizedValues.first()
        val allSame = sanitizedValues.all { it == first }
        val uniform = if (allSame) first else null
        return BulkTransitionAdjustmentUiState(
            showControls = true,
            label = label,
            spokenLabel = spokenLabel,
            dialogTitle = dialogTitle,
            eligibleCount = eligibleStages.size,
            stepSeconds = CURRENT_INTERVAL_STEP_SECONDS,
            uniformSeconds = uniform,
            isMixed = uniform == null,
            displayValueLabel = uniform?.let(::formatDurationChip) ?: "Mixed",
            minSeconds = WorkoutTimerQueueBuilder.MIN_TRANSITION_SECONDS,
            maxSeconds = WorkoutTimerQueueBuilder.MAX_TRANSITION_SECONDS,
            canDecrement = sanitizedValues.any { it > WorkoutTimerQueueBuilder.MIN_TRANSITION_SECONDS },
            canIncrement = sanitizedValues.any { it < WorkoutTimerQueueBuilder.MAX_TRANSITION_SECONDS }
        )
    }

    /** Resolves visibility and accessibility labels for live Audio Beeps & Vibration toggle pills. */
    fun resolveLiveAlertControlsUiState(snapshot: TimerSnapshot): LiveAlertControlsUiState {
        val visible = snapshot.phase in setOf(
            TimerPhase.PREP,
            TimerPhase.WORK,
            TimerPhase.REST,
            TimerPhase.TRANSITION
        )
        val sound = snapshot.activeConfig.soundEnabled
        val vibrate = snapshot.activeConfig.vibrationEnabled
        return LiveAlertControlsUiState(
            showControls = visible,
            soundEnabled = sound,
            vibrationEnabled = vibrate,
            soundContentDescription = if (sound) "Audio beeps, on" else "Audio beeps, off",
            vibrationContentDescription = if (vibrate) "Vibration, on" else "Vibration, off"
        )
    }

    /** Resolves visibility, context-aware labeling, and bounds for the live current-interval stepper. */
    fun resolveCurrentIntervalAdjustmentUiState(snapshot: TimerSnapshot): CurrentIntervalAdjustmentUiState {
        val isActiveInterval = snapshot.phase == TimerPhase.WORK || snapshot.phase == TimerPhase.REST
        if (!isActiveInterval) {
            return CurrentIntervalAdjustmentUiState(showControls = false)
        }

        val (baseLabel, baseSpoken) = when {
            snapshot.phase == TimerPhase.REST -> "Current Rest" to "current rest"
            snapshot.activeConfig.isWarmupStage -> "Current Warm-up" to "current warm-up"
            snapshot.mode == TimerMode.TABATA -> "Current Work" to "current work"
            snapshot.mode == TimerMode.REST -> "Current Rest" to "current rest"
            else -> "Current Interval" to "current interval"
        }

        val showRoundSuffix = snapshot.totalRounds > 1
        val label = if (showRoundSuffix) "$baseLabel (R${snapshot.currentRound})" else baseLabel
        val spokenLabel = if (showRoundSuffix) "$baseSpoken round ${snapshot.currentRound}" else baseSpoken
        val remaining = snapshot.roundSecondsRemaining.coerceAtLeast(0)

        return CurrentIntervalAdjustmentUiState(
            showControls = true,
            label = label,
            spokenLabel = spokenLabel,
            dialogTitle = "Edit $baseLabel",
            stepSeconds = CURRENT_INTERVAL_STEP_SECONDS,
            currentRemainingSeconds = remaining,
            minSeconds = TimerEngine.MIN_CURRENT_INTERVAL_SECONDS,
            maxSeconds = TimerEngine.MAX_CURRENT_INTERVAL_SECONDS,
            canDecrement = remaining > TimerEngine.MIN_CURRENT_INTERVAL_SECONDS,
            canIncrement = remaining < TimerEngine.MAX_CURRENT_INTERVAL_SECONDS
        )
    }

    val WARMUP_TIME_CAP_PRESET_MINUTES: List<Int> = listOf(5, 10, 15, 20)

    /** Resolves user-visible phase badge label, distinguishing pre-workout Warm-up from block WORK. */
    fun resolvePhaseBadgeLabel(phase: TimerPhase, isWarmupStage: Boolean = false): String =
        if (phase == TimerPhase.WORK && isWarmupStage) WorkoutTimerQueueBuilder.WARMUP_TITLE else phase.label

    /** Formats concise single-line summary for the persisted [WorkoutWarmupDefaults] footer card. */
    fun formatWarmupDefaultsSummary(defaults: WorkoutWarmupDefaults): String {
        val clean = defaults.sanitized()
        val cfg = clean.toStartingConfig().copy(workoutLabel = "")
        return "Default: ${formatCompactModeSummary(cfg)} • Direct to Block 1"
    }

    val NEXT_STAGE_PRESETS: List<TimerPresetSpec> = listOf(
        TimerPresetSpec(
            title = "10m EMOM",
            subtitle = "10 × 60s",
            config = WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 60, totalRounds = 10, prepCountdownSeconds = 0)
        ),
        TimerPresetSpec(
            title = "10m AMRAP",
            subtitle = "10:00 Cap",
            config = WorkoutTimerConfig(mode = TimerMode.AMRAP, targetMinutes = 10, totalRounds = 1, prepCountdownSeconds = 0)
        ),
        TimerPresetSpec(
            title = "Tabata 4m",
            subtitle = "8 × 20s/10s",
            config = WorkoutTimerConfig(mode = TimerMode.TABATA, workSeconds = 20, restSeconds = 10, totalRounds = 8, prepCountdownSeconds = 0)
        ),
        TimerPresetSpec(
            title = "2m Rest",
            subtitle = "120s Recovery",
            config = WorkoutTimerConfig(mode = TimerMode.REST, restSeconds = 120, totalRounds = 1, prepCountdownSeconds = 0)
        ),
        TimerPresetSpec(
            title = "12m Time Cap",
            subtitle = "For Time",
            config = WorkoutTimerConfig(mode = TimerMode.TIME_CAP, targetMinutes = 12, totalRounds = 1, prepCountdownSeconds = 0)
        ),
        TimerPresetSpec(
            title = "Death By 15m",
            subtitle = "15 × 60s",
            config = WorkoutTimerConfig(mode = TimerMode.DEATH_BY, intervalSeconds = 60, totalRounds = 15, prepCountdownSeconds = 0)
        )
    )

    /** Formats seconds as `MM:SS` (or `H:MM:SS` when >= 1 hour). */
    fun formatClock(seconds: Int): String {
        val clamped = seconds.coerceAtLeast(0)
        val hours = clamped / 3600
        val minutes = (clamped % 3600) / 60
        val secs = clamped % 60
        return if (hours > 0) {
            "%d:%02d:%02d".format(hours, minutes, secs)
        } else {
            "%02d:%02d".format(minutes, secs)
        }
    }

    /** Formats compact editable duration labels (`0s`, `60s`, `90s`, `02:00`, `03:15`, `03:30`). */
    fun formatDurationChip(seconds: Int): String {
        val clamped = seconds.coerceAtLeast(0)
        return when {
            clamped == 0 -> "0s"
            clamped >= 120 -> formatClock(clamped)
            else -> "${clamped}s"
        }
    }

    /** Formats a signed baseline delta string (`+30s from 03:00`, `-15s from 03:00`), or `null` when unchanged. */
    fun formatRemainingOverrideDelta(
        deltaSeconds: Int,
        baseSeconds: Int,
        isWaveShift: Boolean = false
    ): String? {
        if (deltaSeconds == 0) return null
        val sign = if (deltaSeconds > 0) "+" else "-"
        val absDelta = abs(deltaSeconds)
        val formattedDelta = if (absDelta >= 120) formatClock(absDelta) else "${absDelta}s"
        return if (isWaveShift) "$sign$formattedDelta shift" else "$sign$formattedDelta from ${formatDurationChip(baseSeconds)}"
    }

    /** Formats quick transition pills (`0s (Direct)`, `30s`, `1m`, `90s`, `2m`, `3m`, `5m`). */
    fun formatTransitionQuickOption(seconds: Int): String = when {
        seconds <= 0 -> "0s (Direct)"
        seconds % 60 == 0 && seconds >= 60 -> "${seconds / 60}m"
        else -> "${seconds}s"
    }

    /**
     * Formats the primary hero clock: counts up elapsed time during active `TIME_CAP` WORK,
     * and counts down remaining time in all other phases/modes.
     */
    fun formatPrimaryClock(snapshot: TimerSnapshot): String = when {
        snapshot.phase == TimerPhase.FINISHED -> "00:00"
        snapshot.phase == TimerPhase.WORK && snapshot.mode == TimerMode.TIME_CAP ->
            formatClock(snapshot.roundSecondsElapsed)
        else -> formatClock(snapshot.roundSecondsRemaining)
    }

    /** Optional contextual sub-line shown directly under the primary hero clock. */
    fun formatSecondaryClockHint(snapshot: TimerSnapshot): String? = when {
        snapshot.phase == TimerPhase.WORK && snapshot.activeConfig.isSetSetupSchedule -> {
            val currentDur = formatClock(snapshot.roundTotalSeconds)
            val currentRole = snapshot.activeConfig.labelForRound(snapshot.currentRound)
            val currentPart = if (currentRole != null) "$currentRole $currentDur" else "Set ${snapshot.currentRound} $currentDur"
            if (snapshot.currentRound < snapshot.totalRounds) {
                val nextRound = snapshot.currentRound + 1
                val nextDur = formatClock(
                    snapshot.activeConfig.effectiveWorkDurationSecondsForRound(
                        round1Based = nextRound,
                        remainingOverrideOrDelta = snapshot.remainingRoundsDurationOverrideSeconds
                    )
                )
                val nextRole = snapshot.activeConfig.labelForRound(nextRound)
                val nextPart = if (nextRole != null) "$nextRole $nextDur" else nextDur
                "$currentPart • Next: $nextPart"
            } else {
                "$currentPart • Final set"
            }
        }
        snapshot.phase == TimerPhase.WORK && snapshot.activeConfig.isWaveEmom -> {
            val currentDur = formatClock(snapshot.roundTotalSeconds)
            if (snapshot.currentRound < snapshot.totalRounds) {
                val nextDur = formatClock(
                    snapshot.activeConfig.effectiveWorkDurationSecondsForRound(
                        round1Based = snapshot.currentRound + 1,
                        remainingOverrideOrDelta = snapshot.remainingRoundsDurationOverrideSeconds
                    )
                )
                "Round $currentDur • Next: $nextDur"
            } else {
                "Round $currentDur • Final round"
            }
        }
        snapshot.phase == TimerPhase.WORK && snapshot.mode == TimerMode.TIME_CAP ->
            "Cap ${formatClock(snapshot.roundTotalSeconds)} • Rem ${formatClock(snapshot.roundSecondsRemaining)}"
        snapshot.phase == TimerPhase.TRANSITION -> {
            val nextTarget = snapshot.queuedNextStage?.config?.let { cfg ->
                cfg.workoutLabel.ifBlank { cfg.mode.label }
            } ?: "Next Stage"
            "Up Next: $nextTarget"
        }
        snapshot.phase == TimerPhase.WORK && snapshot.mode == TimerMode.DEATH_BY ->
            "Target: ${snapshot.targetRepsCurrentRound} reps"
        else -> null
    }

    /** Formats the stage/block position header shown at the top of [ActiveContinuousTimerCard]. */
    fun formatStagePositionHeader(snapshot: TimerSnapshot): String = when {
        snapshot.phase == TimerPhase.FINISHED ->
            "${snapshot.completedStagesCount + 1} stage${if (snapshot.completedStagesCount > 0) "s" else ""}"
        snapshot.totalPlannedStages > 1 -> {
            if (snapshot.activeConfig.isWarmupStage) {
                "${WorkoutTimerQueueBuilder.WARMUP_TITLE} • Stage ${snapshot.currentStageIndex} of ${snapshot.totalPlannedStages}"
            } else if (snapshot.workoutLabel.isNotBlank()) {
                "Block ${snapshot.currentStageIndex} of ${snapshot.totalPlannedStages} • ${snapshot.workoutLabel}"
            } else {
                "Stage ${snapshot.currentStageIndex} of ${snapshot.totalPlannedStages} • ${snapshot.mode.label}"
            }
        }
        snapshot.workoutLabel.isNotBlank() ->
            "${snapshot.workoutLabel} • ${snapshot.mode.label}"
        else -> snapshot.mode.label
    }

    /** Formats concise single-line subtitle for the compact docked [InSessionTimerBar]. */
    fun formatInSessionBarSubtitle(snapshot: TimerSnapshot): String {
        val hasQueue = snapshot.totalPlannedStages > 1
        return when {
            snapshot.phase == TimerPhase.TRANSITION -> {
                val nextCfg = snapshot.queuedNextStage?.config
                val nextTarget = nextCfg?.let { it.workoutLabel.ifBlank { it.mode.label } } ?: "Next Stage"
                val suffix = if (hasQueue) " • ${snapshot.currentStageIndex + 1}/${snapshot.totalPlannedStages}" else ""
                "Next: $nextTarget$suffix"
            }
            snapshot.phase == TimerPhase.WORK &&
                snapshot.activeConfig.isWarmupStage &&
                snapshot.mode == TimerMode.TIME_CAP -> {
                val suffix = if (hasQueue) " • ${snapshot.currentStageIndex}/${snapshot.totalPlannedStages}" else ""
                "Cap ${formatClock(snapshot.roundTotalSeconds)}$suffix"
            }
            snapshot.totalRounds > 1 -> {
                val rolePrefix = if (snapshot.activeConfig.isSetSetupSchedule) {
                    snapshot.activeConfig.labelForRound(snapshot.currentRound)?.let { "$it " }.orEmpty()
                } else {
                    ""
                }
                val suffix = if (hasQueue) " • ${snapshot.currentStageIndex}/${snapshot.totalPlannedStages}" else ""
                "${rolePrefix}R${snapshot.currentRound}/${snapshot.totalRounds}$suffix"
            }
            else -> {
                val suffix = if (hasQueue) " • ${snapshot.currentStageIndex}/${snapshot.totalPlannedStages}" else ""
                "${snapshot.mode.label}$suffix"
            }
        }
    }

    /** Formats merged TalkBack description for an upcoming stage row in a workout timer queue. */
    fun formatQueueRowAccessibilityLabel(positionInQueue: Int, stage: QueuedTimerStage): String {
        val title = stage.config.workoutLabel.ifBlank { stage.config.mode.label }
        val transitionDesc = if (stage.transitionSeconds <= 0) {
            "immediate transition"
        } else {
            "after ${stage.transitionSeconds} seconds transition"
        }
        return "Queued item $positionInQueue: $title, $transitionDesc, ${formatCompactModeSummary(stage.config)}"
    }

    /** Formats a per-round schedule as explicit arrows (<= 4 rounds) or a min–max range (> 4 rounds). */
    fun formatPerRoundScheduleSummary(config: WorkoutTimerConfig): String {
        val rounds = config.totalRounds.coerceAtLeast(1)
        val durations = (1..rounds).map { config.baseWorkDurationSecondsForRound(it) }
        return if (durations.size <= 4) {
            durations.joinToString(" → ") {
                com.fractanomics.crosstraining.util.DailyRoutineTimerSpec.formatSecondsMmSs(it)
            }
        } else {
            val minSec = durations.min()
            val maxSec = durations.max()
            val fmt = com.fractanomics.crosstraining.util.DailyRoutineTimerSpec::formatSecondsMmSs
            if (minSec == maxSec) "${fmt(minSec)} × $rounds" else "${fmt(minSec)}–${fmt(maxSec)} × $rounds"
        }
    }

    /** Summarizes a stage configuration concisely for previews and Up Next cards. */
    fun formatCompactModeSummary(config: WorkoutTimerConfig): String {
        val work = config.baseWorkDurationSeconds()
        val rounds = config.totalRounds.coerceAtLeast(1)
        val labelPrefix = if (config.workoutLabel.isNotBlank()) "${config.workoutLabel} • " else ""
        val core = when {
            config.isSetSetupSchedule -> {
                val pattern = config.schedulePatternLabel?.takeIf { it.isNotBlank() } ?: "Set Setup"
                "$pattern (${formatPerRoundScheduleSummary(config)})"
            }
            config.isWaveEmom -> {
                val first = formatDurationChip(config.baseWorkDurationSecondsForRound(1))
                val last = formatDurationChip(config.baseWorkDurationSecondsForRound(rounds))
                val range = if (first == last) first else "$first→$last"
                "Wave EMOM $range × $rounds"
            }
            config.mode == TimerMode.EMOM -> "EMOM ${formatDurationChip(work)} × $rounds"
            config.mode == TimerMode.AMRAP -> if (rounds > 1) "AMRAP ${formatClock(work)} × $rounds" else "AMRAP ${formatClock(work)}"
            config.mode == TimerMode.DEATH_BY -> "Death By (${formatDurationChip(work)}) × $rounds"
            config.mode == TimerMode.TIME_CAP -> if (rounds > 1) "For Time ${formatClock(work)} × $rounds" else "Cap ${formatClock(work)}"
            config.mode == TimerMode.TABATA -> "Tabata ${work}s/${config.baseRestDurationSeconds()}s × $rounds"
            else -> if (rounds > 1) "Rest ${formatDurationChip(work)} × $rounds" else "Rest ${formatDurationChip(work)}"
        }
        return "$labelPrefix$core"
    }

    /** Describes the starting state shown inside the `TRANSITION` Up Next preview card. */
    fun formatTransitionStartingLine(nextStage: QueuedTimerStage): String {
        val workFormatted = formatClock(nextStage.config.baseWorkDurationSecondsForRound(1))
        val rounds = nextStage.config.totalRounds.coerceAtLeast(1)
        val role = if (nextStage.config.isSetSetupSchedule) nextStage.config.labelForRound(1) else null
        return if (role != null) {
            "Starting Set 1 of $rounds ($role • $workFormatted)"
        } else {
            "Starting Round 1 of $rounds ($workFormatted)"
        }
    }

    /** Resolves concise non-wrapping label for the Skip transport button. */
    fun resolveSkipActionLabel(snapshot: TimerSnapshot): String = when {
        snapshot.phase == TimerPhase.TRANSITION -> "Start Now"
        snapshot.currentRound >= snapshot.totalRounds &&
            snapshot.queuedNextStage != null &&
            !(snapshot.mode == TimerMode.TABATA &&
                snapshot.phase == TimerPhase.WORK &&
                snapshot.activeRoundRestSeconds > 0) -> "Next Stage"
        else -> "Skip"
    }

    /**
     * Returns `true` when tapping Reset must confirm before clearing an active chain or multi-stage session.
     */
    fun shouldConfirmReset(snapshot: TimerSnapshot): Boolean =
        snapshot.queuedNextStage != null ||
            snapshot.completedStagesCount > 0 ||
            snapshot.phase == TimerPhase.TRANSITION

    /** Computes live round and carry-forward Remaining Sets adjustment controls availability. */
    fun resolveLiveAdjustmentUiState(snapshot: TimerSnapshot): LiveAdjustmentUiState {
        val showRounds = snapshot.phase in setOf(TimerPhase.PREP, TimerPhase.WORK, TimerPhase.REST)
        if (!showRounds) {
            return LiveAdjustmentUiState(showRoundControls = false)
        }
        val activeCfg = snapshot.activeConfig
        val isLastRound = snapshot.currentRound >= snapshot.totalRounds
        val canEditRemaining = !isLastRound
        val nextRound = (snapshot.currentRound + 1).coerceAtLeast(1)
        val baseWork = if (activeCfg.isWaveEmom) {
            activeCfg.baseWorkDurationSecondsForRound(nextRound)
        } else {
            activeCfg.baseWorkDurationSeconds()
        }
        val effectiveWork = if (activeCfg.isWaveEmom) {
            activeCfg.effectiveWorkDurationSecondsForRound(nextRound, snapshot.remainingRoundsDurationOverrideSeconds)
        } else {
            snapshot.remainingRoundsDurationOverrideSeconds ?: baseWork
        }
        val workDelta = effectiveWork - baseWork
        val baseRest = activeCfg.baseRestDurationSeconds()
        val effectiveRest = snapshot.remainingRoundsRestOverrideSeconds ?: baseRest
        val restDelta = effectiveRest - baseRest
        val hint = if (isLastRound) {
            "Last round — tap + on Rounds to add R${snapshot.totalRounds + 1}"
        } else {
            null
        }
        return LiveAdjustmentUiState(
            showRoundControls = true,
            canDecrementRounds = snapshot.totalRounds > snapshot.currentRound,
            canIncrementRounds = snapshot.totalRounds < 999,
            canEditRemainingRounds = canEditRemaining,
            isLastRound = isLastRound,
            nextRoundIndex = snapshot.currentRound + 1,
            totalRounds = snapshot.totalRounds,
            remainingRoundsCount = (snapshot.totalRounds - snapshot.currentRound).coerceAtLeast(0),
            stepSeconds = if (activeCfg.isWaveEmom) {
                com.fractanomics.crosstraining.util.DailyRoutineTimerSpec.STEP_SECONDS
            } else {
                activeCfg.mode.liveStepSeconds
            },
            baseWorkSeconds = baseWork,
            effectiveRemainingWorkSeconds = effectiveWork,
            isRemainingWorkCustomized = snapshot.remainingRoundsDurationOverrideSeconds != null,
            workDeltaFromBaseSeconds = workDelta,
            showTabataRemainingRestRow = canEditRemaining && activeCfg.mode == TimerMode.TABATA,
            baseRestSeconds = baseRest,
            effectiveRemainingRestSeconds = effectiveRest,
            isRemainingRestCustomized = snapshot.remainingRoundsRestOverrideSeconds != null,
            restDeltaFromBaseSeconds = restDelta,
            lastRoundHint = hint
        )
    }

    /**
     * Emits polite TalkBack announcements strictly on phase or round boundaries; returns `null` on
     * normal 1Hz countdown ticks to prevent announcement spam.
     */
    fun resolvePoliteBoundaryAnnouncement(
        previous: TimerSnapshot?,
        current: TimerSnapshot
    ): String? {
        if (current.phase == TimerPhase.IDLE) return null
        val changedBoundary = previous == null ||
            previous.phase != current.phase ||
            previous.currentRound != current.currentRound ||
            previous.mode != current.mode ||
            previous.workoutLabel != current.workoutLabel ||
            previous.completedStagesCount != current.completedStagesCount

        if (!changedBoundary) return null

        val blockPrefix = when {
            current.activeConfig.isWarmupStage -> {
                if (current.totalPlannedStages > 1) {
                    "${WorkoutTimerQueueBuilder.WARMUP_TITLE}, stage ${current.currentStageIndex} of ${current.totalPlannedStages}. "
                } else {
                    "${WorkoutTimerQueueBuilder.WARMUP_TITLE}. "
                }
            }
            current.workoutLabel.isNotBlank() -> {
                if (current.totalPlannedStages > 1) {
                    "${current.workoutLabel}, block ${current.currentStageIndex} of ${current.totalPlannedStages}. "
                } else {
                    "${current.workoutLabel}. "
                }
            }
            else -> ""
        }

        return when (current.phase) {
            TimerPhase.PREP -> "${blockPrefix}Get ready, ${current.mode.label}."
            TimerPhase.TRANSITION -> {
                val nextCfg = current.queuedNextStage?.config
                val nextDesc = when {
                    nextCfg == null -> "Next stage"
                    nextCfg.workoutLabel.isNotBlank() -> "${nextCfg.workoutLabel}, ${nextCfg.mode.label}"
                    else -> nextCfg.mode.label
                }
                "Transition started. Up next: $nextDesc."
            }
            TimerPhase.FINISHED -> {
                val totalCompleted = current.completedStagesCount + 1
                val suffix = if (totalCompleted == 1) "stage" else "stages"
                "Workout complete. $totalCompleted $suffix finished."
            }
            TimerPhase.WORK -> "${blockPrefix}Work, Round ${current.currentRound} of ${current.totalRounds}, ${current.mode.label}."
            TimerPhase.REST -> "${blockPrefix}Rest, Round ${current.currentRound} of ${current.totalRounds}."
            TimerPhase.IDLE -> null
        }
    }
}
