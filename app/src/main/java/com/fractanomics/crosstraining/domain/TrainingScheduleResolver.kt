package com.fractanomics.crosstraining.domain

import com.fractanomics.crosstraining.data.analytics.FatLossAnalytics
import com.fractanomics.crosstraining.data.model.Cycle
import com.fractanomics.crosstraining.data.model.CycleScheduleEntry
import com.fractanomics.crosstraining.data.model.SessionWithBlocks
import com.fractanomics.crosstraining.util.DailyRoutine
import com.fractanomics.crosstraining.util.DailyRoutineItem
import com.fractanomics.crosstraining.util.RoutineTargetCodec
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class ScheduledExerciseSummary(
    val name: String,
    val targetSummary: String
)

data class ScheduledRoutineItem(
    val entryId: String,
    val position: Int,
    val routine: DailyRoutine,
    val isCompleted: Boolean,
    val completedSessionId: Long?,
    val exercises: List<ScheduledExerciseSummary>
)

data class NextScheduledWorkout(
    val dayOfWeek: DayOfWeek,
    val date: LocalDate,
    val daysAway: Int,
    val routineTitles: List<String>
)

sealed interface TodayScheduleState {
    data object NoActiveCycle : TodayScheduleState

    data class ActiveCycle(
        val cycle: Cycle,
        val displayGoal: String,
        val progressLabel: String,
        val isRestDay: Boolean,
        val isFastDay: Boolean,
        val scheduledRoutines: List<ScheduledRoutineItem>,
        val nextWorkout: NextScheduledWorkout?,
        val hasAnyScheduleInCycle: Boolean
    ) : TodayScheduleState {
        val allCompleted: Boolean
            get() = scheduledRoutines.isNotEmpty() && scheduledRoutines.all { it.isCompleted }

        val completedCount: Int
            get() = scheduledRoutines.count { it.isCompleted }
    }
}

object TrainingScheduleResolver {

    fun resolve(
        date: LocalDate,
        activeCycle: Cycle?,
        scheduleEntries: List<CycleScheduleEntry>,
        dailyRoutines: List<DailyRoutine>,
        sessionsForDate: List<SessionWithBlocks>
    ): TodayScheduleState {
        if (activeCycle == null) return TodayScheduleState.NoActiveCycle

        val routinesById = dailyRoutines.associateBy { it.id }
        val activeCycleEntries = scheduleEntries
            .filter { it.deletedAtMillis == null && it.cycleId == activeCycle.id && it.routineId in routinesById }

        val entriesByDay = activeCycleEntries.groupBy { it.dayOfWeek }
            .mapValues { (_, list) -> list.sortedBy { it.position } }

        val todayEntries = entriesByDay[date.dayOfWeek.value].orEmpty()
        val scheduledRoutines = todayEntries.mapNotNull { entry ->
            val routine = routinesById[entry.routineId] ?: return@mapNotNull null
            val matchingSession = sessionsForDate.firstOrNull { swb ->
                swb.session.dailyRoutineId == routine.id ||
                    swb.blocks.any { it.block.dailyRoutineId == routine.id }
            }
            ScheduledRoutineItem(
                entryId = entry.id,
                position = entry.position,
                routine = routine,
                isCompleted = matchingSession != null,
                completedSessionId = matchingSession?.session?.id,
                exercises = summarizeExercises(routine)
            )
        }

        val nextWorkout = findNextWorkout(
            fromDate = date,
            entriesByDay = entriesByDay,
            routinesById = routinesById
        )

        return TodayScheduleState.ActiveCycle(
            cycle = activeCycle,
            displayGoal = activeCycle.cleanGoal.trim(),
            progressLabel = formatCycleProgressLabel(activeCycle, date),
            isRestDay = FatLossAnalytics.isScheduledRestDay(date, activeCycle.restDaysOfWeek),
            isFastDay = FatLossAnalytics.isScheduledFastDay(date, activeCycle.fastDaysOfWeek),
            scheduledRoutines = scheduledRoutines,
            nextWorkout = nextWorkout,
            hasAnyScheduleInCycle = activeCycleEntries.isNotEmpty()
        )
    }

    fun formatCycleProgressLabel(cycle: Cycle, date: LocalDate): String {
        val daysSinceStart = ChronoUnit.DAYS.between(cycle.startDate, date).toInt()
        if (daysSinceStart < 0) {
            val daysUntil = -daysSinceStart
            return "Starts in $daysUntil ${if (daysUntil == 1) "day" else "days"}"
        }
        val dayNumber = daysSinceStart + 1
        val weekNumber = ((dayNumber - 1) / 7) + 1
        val endDate = cycle.endDate
        return if (endDate != null) {
            val totalDays = maxOf(1, ChronoUnit.DAYS.between(cycle.startDate, endDate).toInt() + 1)
            if (dayNumber > totalDays) {
                "Day $dayNumber of $totalDays · Week $weekNumber (ended)"
            } else {
                "Day $dayNumber of $totalDays · Week $weekNumber"
            }
        } else {
            "Day $dayNumber · Week $weekNumber"
        }
    }

    fun summarizeExercises(routine: DailyRoutine): List<ScheduledExerciseSummary> {
        return routine.items.map { item ->
            when (item) {
                is DailyRoutineItem.StandaloneExercise -> {
                    val target = when {
                        item.targetSpec != null && item.targetSetsCount != null -> {
                            RoutineTargetCodec.formatExerciseTargetBadge(item.targetSpec, item.targetSetsCount)
                                .ifBlank { "${item.targetSetsCount} sets" }
                        }
                        item.targetSetsCount != null -> "${item.targetSetsCount} sets"
                        else -> ""
                    }
                    ScheduledExerciseSummary(
                        name = item.exerciseName.ifBlank { "Exercise" },
                        targetSummary = target
                    )
                }
                is DailyRoutineItem.BlockRef -> {
                    val slots = item.exerciseTargets.values.toList()
                        .ifEmpty { item.exerciseTargetsByName.values.toList() }
                    val target = when {
                        slots.isNotEmpty() && item.targetSetsCount != null -> {
                            RoutineTargetCodec.formatBlockTargetSummary(slots, item.targetSetsCount)
                                .ifBlank { "${item.targetSetsCount} sets" }
                        }
                        item.targetSetsCount != null -> "${item.targetSetsCount} sets"
                        else -> "Block"
                    }
                    ScheduledExerciseSummary(
                        name = item.blockTitle.ifBlank { "Workout Block" },
                        targetSummary = target
                    )
                }
            }
        }
    }

    private fun findNextWorkout(
        fromDate: LocalDate,
        entriesByDay: Map<Int, List<CycleScheduleEntry>>,
        routinesById: Map<Long, DailyRoutine>
    ): NextScheduledWorkout? {
        for (offset in 1..7) {
            val nextDate = fromDate.plusDays(offset.toLong())
            val dayEntries = entriesByDay[nextDate.dayOfWeek.value].orEmpty()
            val titles = dayEntries.mapNotNull { routinesById[it.routineId]?.title }
            if (titles.isNotEmpty()) {
                return NextScheduledWorkout(
                    dayOfWeek = nextDate.dayOfWeek,
                    date = nextDate,
                    daysAway = offset,
                    routineTitles = titles
                )
            }
        }
        return null
    }
}
