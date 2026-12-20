package com.fractanomics.crosstraining.domain

import com.fractanomics.crosstraining.data.analytics.FatLossAnalytics
import com.fractanomics.crosstraining.data.model.Cycle
import com.fractanomics.crosstraining.data.model.CycleScheduleEntry
import com.fractanomics.crosstraining.data.model.CycleType
import com.fractanomics.crosstraining.data.model.Session
import com.fractanomics.crosstraining.data.model.SessionBlock
import com.fractanomics.crosstraining.data.model.BlockWithSets
import com.fractanomics.crosstraining.data.model.SessionWithBlocks
import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.util.DailyRoutine
import com.fractanomics.crosstraining.util.DailyRoutineItem
import com.fractanomics.crosstraining.util.ExerciseTargetMetric
import com.fractanomics.crosstraining.util.RoutineExerciseTargetSpec
import com.fractanomics.crosstraining.util.TargetMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class TrainingScheduleResolverTest {

    private fun routine(
        id: Long,
        title: String,
        items: List<DailyRoutineItem> = emptyList()
    ) = DailyRoutine(
        id = id,
        title = title,
        notes = "",
        items = items
    )

    private fun sessionWith(
        sessionId: Long,
        date: LocalDate,
        dailyRoutineId: Long? = null,
        blockDailyRoutineIds: List<Long> = emptyList()
    ) = SessionWithBlocks(
        session = Session(id = sessionId, cycleId = 1L, date = date, dailyRoutineId = dailyRoutineId),
        blocks = blockDailyRoutineIds.mapIndexed { idx, drId ->
            BlockWithSets(
                block = SessionBlock(
                    id = sessionId * 100 + idx,
                    sessionId = sessionId,
                    position = idx,
                    name = "Block $idx",
                    kind = BlockKind.STRENGTH,
                    dailyRoutineId = drId
                ),
                sets = emptyList()
            )
        }
    )

    @Test
    fun resolve_returnsNoActiveCycle_whenActiveCycleIsNull() {
        val state = TrainingScheduleResolver.resolve(
            date = LocalDate.of(2026, 12, 21),
            activeCycle = null,
            scheduleEntries = emptyList(),
            dailyRoutines = emptyList(),
            sessionsForDate = emptyList()
        )
        assertTrue(state is TodayScheduleState.NoActiveCycle)
    }

    @Test
    fun resolve_formatsCycleProgressAndStripsMetadataFromGoal() {
        val start = LocalDate.of(2026, 12, 7) // Monday
        val cycle = Cycle(
            id = 1L,
            name = "Strength Accumulation",
            startDate = start,
            endDate = start.plusDays(41), // 42 days = 6 weeks
            goal = "[subcycle=RECOMPOSITION] [weights=3:4:2:1] Hit 140 kg squat",
            isActive = true,
            type = CycleType.STRENGTH_WEIGHTLIFTING
        )

        val midState = TrainingScheduleResolver.resolve(
            date = start.plusDays(14), // Day 15, Week 3
            activeCycle = cycle,
            scheduleEntries = emptyList(),
            dailyRoutines = emptyList(),
            sessionsForDate = emptyList()
        ) as TodayScheduleState.ActiveCycle
        assertEquals("Day 15 of 42 · Week 3", midState.progressLabel)
        assertEquals("Hit 140 kg squat", midState.displayGoal)

        val beforeStart = TrainingScheduleResolver.formatCycleProgressLabel(cycle, start.minusDays(3))
        assertEquals("Starts in 3 days", beforeStart)

        val afterEnd = TrainingScheduleResolver.formatCycleProgressLabel(cycle, start.plusDays(45))
        assertEquals("Day 46 of 42 · Week 7 (ended)", afterEnd)

        val openEnded = cycle.copy(endDate = null)
        assertEquals("Day 8 · Week 2", TrainingScheduleResolver.formatCycleProgressLabel(openEnded, start.plusDays(7)))
    }

    @Test
    fun resolve_ordersMultipleRoutines_matchesCompletionAndOmitsDeletedRoutines() {
        val monday = LocalDate.of(2026, 12, 21) // DayOfWeek.MONDAY (1)
        val cycle = Cycle(id = 1L, name = "Hybrid", startDate = monday, isActive = true)
        val amRoutine = routine(
            id = 10L,
            title = "AM Strength",
            items = listOf(
                DailyRoutineItem.StandaloneExercise(
                    exerciseId = 1L,
                    exerciseName = "Bench Press",
                    targetSetsCount = 4,
                    targetSpec = RoutineExerciseTargetSpec(
                        metric = ExerciseTargetMetric.REPS,
                        mode = TargetMode.FIXED,
                        fixedValue = 8,
                        perSetValues = emptyList()
                    )
                )
            )
        )
        val pmRoutine = routine(id = 20L, title = "PM Conditioning")
        val entries = listOf(
            CycleScheduleEntry(id = "e2", cycleId = 1L, dayOfWeek = 1, position = 1, routineId = 20L),
            CycleScheduleEntry(id = "e1", cycleId = 1L, dayOfWeek = 1, position = 0, routineId = 10L),
            CycleScheduleEntry(id = "deleted-routine", cycleId = 1L, dayOfWeek = 1, position = 2, routineId = 999L),
            CycleScheduleEntry(id = "tombstone", cycleId = 1L, dayOfWeek = 1, position = 3, routineId = 10L, deletedAtMillis = 1234L)
        )
        val sessions = listOf(
            sessionWith(sessionId = 50L, date = monday, dailyRoutineId = 10L)
        )

        val state = TrainingScheduleResolver.resolve(
            date = monday,
            activeCycle = cycle,
            scheduleEntries = entries,
            dailyRoutines = listOf(amRoutine, pmRoutine),
            sessionsForDate = sessions
        ) as TodayScheduleState.ActiveCycle

        assertEquals(2, state.scheduledRoutines.size)
        assertEquals("AM Strength", state.scheduledRoutines[0].routine.title)
        assertTrue(state.scheduledRoutines[0].isCompleted)
        assertEquals(50L, state.scheduledRoutines[0].completedSessionId)
        assertEquals(1, state.scheduledRoutines[0].exercises.size)
        assertEquals("Bench Press", state.scheduledRoutines[0].exercises[0].name)
        assertEquals("PM Conditioning", state.scheduledRoutines[1].routine.title)
        assertFalse(state.scheduledRoutines[1].isCompleted)
        assertFalse(state.allCompleted)
        assertEquals(1, state.completedCount)
    }

    @Test
    fun resolve_matchesCompletionViaSessionBlockDailyRoutineId() {
        val monday = LocalDate.of(2026, 12, 21)
        val cycle = Cycle(id = 1L, name = "Hybrid", startDate = monday, isActive = true)
        val pmRoutine = routine(id = 20L, title = "PM Conditioning")
        val entries = listOf(
            CycleScheduleEntry(id = "e1", cycleId = 1L, dayOfWeek = 1, position = 0, routineId = 20L)
        )
        val appendedSession = sessionWith(
            sessionId = 77L,
            date = monday,
            dailyRoutineId = 10L,
            blockDailyRoutineIds = listOf(10L, 20L)
        )

        val state = TrainingScheduleResolver.resolve(
            date = monday,
            activeCycle = cycle,
            scheduleEntries = entries,
            dailyRoutines = listOf(pmRoutine),
            sessionsForDate = listOf(appendedSession)
        ) as TodayScheduleState.ActiveCycle

        assertTrue(state.allCompleted)
        assertEquals(77L, state.scheduledRoutines.first().completedSessionId)
    }

    @Test
    fun resolve_handlesRestFastDayAndWrapsNextWorkoutSundayToMonday() {
        val sunday = LocalDate.of(2026, 12, 20) // DayOfWeek.SUNDAY (7)
        val cycle = Cycle(
            id = 1L,
            name = "Cut",
            startDate = sunday.minusDays(10),
            isActive = true,
            type = CycleType.FAT_LOSS_BODYBUILDING,
            fastDaysOfWeek = FatLossAnalytics.dayOfWeekToBit(DayOfWeek.SUNDAY),
            restDaysOfWeek = FatLossAnalytics.dayOfWeekToBit(DayOfWeek.SUNDAY)
        )
        val monRoutine = routine(id = 10L, title = "Upper Push")
        val entries = listOf(
            CycleScheduleEntry(id = "m1", cycleId = 1L, dayOfWeek = DayOfWeek.MONDAY.value, position = 0, routineId = 10L)
        )

        val state = TrainingScheduleResolver.resolve(
            date = sunday,
            activeCycle = cycle,
            scheduleEntries = entries,
            dailyRoutines = listOf(monRoutine),
            sessionsForDate = emptyList()
        ) as TodayScheduleState.ActiveCycle

        assertTrue(state.isRestDay)
        assertTrue(state.isFastDay)
        assertTrue(state.scheduledRoutines.isEmpty())
        assertTrue(state.hasAnyScheduleInCycle)
        assertNotNull(state.nextWorkout)
        assertEquals(DayOfWeek.MONDAY, state.nextWorkout!!.dayOfWeek)
        assertEquals(1, state.nextWorkout!!.daysAway)
        assertEquals(listOf("Upper Push"), state.nextWorkout!!.routineTitles)
    }
}
