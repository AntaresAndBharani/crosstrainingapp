package com.fractanomics.crosstraining.ui.draft

import androidx.compose.runtime.Immutable
import com.fractanomics.crosstraining.ui.navigation.BottomDestination
import com.fractanomics.crosstraining.ui.navigation.DrawerItem
import com.fractanomics.crosstraining.ui.timer.TimerOrigin
import com.fractanomics.crosstraining.ui.timer.TimerPhase
import com.fractanomics.crosstraining.ui.timer.TimerSnapshot

enum class LiveDockMode {
    NONE,
    WORKOUT_ONLY,
    TIMER_ONLY,
    WORKOUT_AND_TIMER
}

@Immutable
data class LiveDockUiState(
    val mode: LiveDockMode = LiveDockMode.NONE,
    val workoutTitle: String = "",
    val workoutSubtitle: String = "",
    val isTimerLinkedToWorkout: Boolean = false,
    val showLogNavBadge: Boolean = false,
    val showDrawerActiveBadge: Boolean = false,
    val showInnerEditorTimerBar: Boolean = false,
    val workoutAccessibilityLabel: String = ""
)

/**
 * Pure deterministic arbitration resolver enforcing at most ONE docked bar
 * above the bottom navigation bar across every route, workout draft state,
 * and timer phase.
 */
object LiveSessionDockResolver {

    fun resolve(
        currentRoute: String?,
        summary: ActiveWorkoutSummary,
        timerSnapshot: TimerSnapshot
    ): LiveDockUiState = resolve(
        currentRoute = currentRoute,
        summary = summary,
        isTimerActive = timerSnapshot.phase != TimerPhase.IDLE,
        timerSourceBlockKey = timerSnapshot.activeConfig.sourceBlockKey,
        timerQueuedBlockKeys = timerSnapshot.queuedStages
            .mapNotNull { it.config.sourceBlockKey?.takeIf(String::isNotBlank) }
            .toSet(),
        isTimerLogSessionOrigin = isLogSessionTimer(timerSnapshot)
    )

    /** True when the active or any queued stage was launched from the Log Session editor. */
    fun isLogSessionTimer(timerSnapshot: TimerSnapshot): Boolean =
        timerSnapshot.phase != TimerPhase.IDLE &&
            (timerSnapshot.activeConfig.origin == TimerOrigin.LOG_SESSION ||
                timerSnapshot.queuedStages.any { it.config.origin == TimerOrigin.LOG_SESSION })

    fun resolve(
        currentRoute: String?,
        summary: ActiveWorkoutSummary,
        isTimerActive: Boolean,
        timerSourceBlockKey: String?,
        timerQueuedBlockKeys: Set<String> = emptySet(),
        isTimerLogSessionOrigin: Boolean = false
    ): LiveDockUiState {
        val isOnLog = currentRoute == BottomDestination.LOG.route
        val isOnTimer = currentRoute == DrawerItem.TIMER.route
        val isWorkoutActive = summary.isActive

        val isTimerLinkedToWorkout = isTimerActive &&
            isWorkoutActive &&
            (isTimerLogSessionOrigin ||
                (!timerSourceBlockKey.isNullOrBlank() && timerSourceBlockKey in summary.blockKeys) ||
                timerQueuedBlockKeys.any { it in summary.blockKeys })

        val mode = when {
            isOnLog -> LiveDockMode.NONE
            isOnTimer -> if (isWorkoutActive) LiveDockMode.WORKOUT_ONLY else LiveDockMode.NONE
            isWorkoutActive && isTimerActive -> LiveDockMode.WORKOUT_AND_TIMER
            isWorkoutActive -> LiveDockMode.WORKOUT_ONLY
            isTimerActive -> LiveDockMode.TIMER_ONLY
            else -> LiveDockMode.NONE
        }

        val subtitle = formatWorkoutSubtitle(summary)
        val a11yLabel = if (isWorkoutActive) {
            "Workout in progress: ${summary.displayTitle}, $subtitle. Double tap to resume."
        } else {
            ""
        }

        return LiveDockUiState(
            mode = mode,
            workoutTitle = summary.displayTitle,
            workoutSubtitle = subtitle,
            isTimerLinkedToWorkout = isTimerLinkedToWorkout,
            showLogNavBadge = isWorkoutActive && !isOnLog,
            showDrawerActiveBadge = isWorkoutActive,
            showInnerEditorTimerBar = isOnLog && isTimerActive,
            workoutAccessibilityLabel = a11yLabel
        )
    }

    fun formatWorkoutSubtitle(summary: ActiveWorkoutSummary): String {
        if (!summary.isActive) return ""
        val blocks = summary.blockCount
        if (blocks <= 0) return "Draft in progress"
        val blockWord = if (blocks == 1) "block" else "blocks"
        return if (summary.loggedSetCount > 0) {
            val setWord = if (summary.loggedSetCount == 1) "set" else "sets"
            "${summary.loggedBlockCount}/$blocks $blockWord · ${summary.loggedSetCount} $setWord"
        } else {
            "$blocks $blockWord ready"
        }
    }

    /**
     * Determines whether discarding or saving the active Log workout draft should
     * also stop the active timer engine.
     *
     * - On Discard (`isSaveCompletion = false`): stops ONLY timers linked to a block in
     *   this draft; standalone timers (`sourceBlockKey == null`) stay running.
     * - On Save (`isSaveCompletion = true`): clears finished timers or timers linked to
     *   a block in this draft.
     */
    fun shouldStopTimerOnDraftReset(
        timerSnapshot: TimerSnapshot,
        draftBlockKeys: Set<String>,
        isSaveCompletion: Boolean
    ): Boolean {
        if (timerSnapshot.phase == TimerPhase.IDLE) return false
        if (isSaveCompletion && timerSnapshot.phase == TimerPhase.FINISHED) return true
        // Timers launched from the Log Session editor belong to this draft by definition, even a
        // solo Warm-up or ad-hoc stage that carries no draft block key.
        if (isLogSessionTimer(timerSnapshot)) return true
        // A draft with no blocks owns no timers: never treat an unrelated block-linked
        // timer (e.g. one started from a History editor) as belonging to this draft.
        if (draftBlockKeys.isEmpty()) return false
        val sourceKey = timerSnapshot.activeConfig.sourceBlockKey
        if (!sourceKey.isNullOrBlank() && sourceKey in draftBlockKeys) return true
        return timerSnapshot.queuedStages.any { stage ->
            val queuedKey = stage.config.sourceBlockKey
            !queuedKey.isNullOrBlank() && queuedKey in draftBlockKeys
        }
    }
}
