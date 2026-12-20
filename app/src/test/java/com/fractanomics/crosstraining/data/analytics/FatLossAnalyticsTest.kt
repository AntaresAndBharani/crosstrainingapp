package com.fractanomics.crosstraining.data.analytics

import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.BlockSet
import com.fractanomics.crosstraining.data.model.BlockWithSets
import com.fractanomics.crosstraining.data.model.Cycle
import com.fractanomics.crosstraining.data.model.CycleType
import com.fractanomics.crosstraining.data.model.DailyLog
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.data.model.Session
import com.fractanomics.crosstraining.data.model.SessionBlock
import com.fractanomics.crosstraining.data.model.SessionWithBlocks
import com.fractanomics.crosstraining.data.model.WeightEntry
import com.fractanomics.crosstraining.data.model.WeightMeasureSource
import com.fractanomics.crosstraining.data.model.WeightSubcycleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

/**
 * Unit test suite for [FatLossAnalytics].
 *
 * Verifies all BDD Acceptance Criteria from Issue #563 / #565:
 * - Scenario 1: Multiple Sessions on the Same Date Aggregate Daily Cardio & Blocks
 * - Scenario 2: Explicitly Skipped Blocks Are Not Overridden by Sets or Notes
 * - Scenario 3: Untouched Routine-Imported Block Defaults to Not Completed
 * - Scenario 4: User Literal Example Day Evaluation
 * - Scenario 5: Cardio Duration Extraction & Fallback Contract
 * - Scenario 6: Cardio Day-of-Week Average Calculation Across In-Progress Cycle
 * - Scenario 7: Fasting Day Adherence Bounded by Elapsed Days and Pending Today
 * - Scenario 8: Scheduled Rest Days & Zero-Block Days Display "n/a"
 * - Boundary conditions: Day 1 of cycle, missing weeks, zero denominators, bitmask encoding.
 */
class FatLossAnalyticsTest {

    private val baseDate = LocalDate.of(2026, 10, 1) // Thursday

    // =========================================================================
    // Scenario 1: Multiple Sessions on the Same Date Aggregate Daily Cardio & Blocks
    // =========================================================================

    @Test
    fun `scenario 1 - multiple sessions on same date aggregate daily cardio and block adherence`() {
        // Given an active Fat Loss cycle
        // And an athlete logs Session 1 on Oct 1 with 3 strength blocks (isCompleted = true)
        // and 1 cardio block of 20 minutes in resultValue (isCompleted = true)
        val session1 = Session(id = 1L, cycleId = 10L, date = baseDate, title = "Morning Push")
        val s1Blocks = listOf(
            BlockWithSets(
                block = SessionBlock(id = 101L, sessionId = 1L, position = 1, kind = BlockKind.STRENGTH, isCompleted = true),
                sets = emptyList()
            ),
            BlockWithSets(
                block = SessionBlock(id = 102L, sessionId = 1L, position = 2, kind = BlockKind.STRENGTH, isCompleted = true),
                sets = emptyList()
            ),
            BlockWithSets(
                block = SessionBlock(id = 103L, sessionId = 1L, position = 3, kind = BlockKind.STRENGTH, isCompleted = true),
                sets = emptyList()
            ),
            BlockWithSets(
                block = SessionBlock(
                    id = 104L, sessionId = 1L, position = 4, kind = BlockKind.CARDIO,
                    resultValue = 20.0, isCompleted = true
                ),
                sets = emptyList()
            )
        )
        val sessionWithBlocks1 = SessionWithBlocks(session = session1, blocks = s1Blocks)

        // And the athlete logs Session 2 on Oct 1 with 1 cardio block of 25 minutes in resultValue (isCompleted = true)
        val session2 = Session(id = 2L, cycleId = 10L, date = baseDate, title = "Evening Cardio")
        val s2Blocks = listOf(
            BlockWithSets(
                block = SessionBlock(
                    id = 201L, sessionId = 2L, position = 1, kind = BlockKind.CARDIO,
                    resultValue = 25.0, isCompleted = true
                ),
                sets = emptyList()
            )
        )
        val sessionWithBlocks2 = SessionWithBlocks(session = session2, blocks = s2Blocks)

        // When evaluating daily adherence and cardio duration
        val adherence = FatLossAnalytics.computeDailyBlockAdherenceFromSessions(
            listOf(sessionWithBlocks1, sessionWithBlocks2)
        )
        val dailyCardio = FatLossAnalytics.computeDailyCardioMinutes(
            listOf(sessionWithBlocks1, sessionWithBlocks2)
        )

        // Then daily block completion rate is 100% (5 out of 5 blocks completed)
        assertEquals(5, adherence.totalBlocks)
        assertEquals(5, adherence.completedBlocks)
        assertNotNull(adherence.percentage)
        assertEquals(100.0, adherence.percentage!!, 0.001)
        assertEquals("100%", adherence.displayText)

        // And total cardio duration for Oct 1 is 45 minutes (20m + 25m)
        assertEquals(45.0, dailyCardio[baseDate] ?: 0.0, 0.001)
    }

    // =========================================================================
    // Scenario 2: Explicitly Skipped Blocks Are Not Overridden by Sets or Notes
    // =========================================================================

    @Test
    fun `scenario 2 - explicitly skipped block with sets and notes evaluates to not completed`() {
        // Given an athlete imports a planned routine with 4 blocks into a new session
        // And Block 4 has pre-populated sets and notes from the routine template
        // When the athlete explicitly sets isCompleted = false on Block 4
        // And marks Blocks 1, 2, and 3 as isCompleted = true
        val blocks = listOf(
            SessionBlock(id = 1L, sessionId = 1L, position = 1, kind = BlockKind.STRENGTH, isCompleted = true),
            SessionBlock(id = 2L, sessionId = 1L, position = 2, kind = BlockKind.STRENGTH, isCompleted = true),
            SessionBlock(id = 3L, sessionId = 1L, position = 3, kind = BlockKind.ACCESSORY, isCompleted = true),
            SessionBlock(
                id = 4L, sessionId = 1L, position = 4, kind = BlockKind.CARDIO,
                isCompleted = false, notes = "Ran out of time", resultText = "Planned 15 min"
            )
        )

        val adherence = FatLossAnalytics.computeDailyBlockAdherence(blocks)

        // Then Block 4 has isCompleted = false
        assertFalse(blocks[3].isCompleted)
        // And daily block completion rate evaluates to 75% (3/4 blocks completed)
        assertEquals(4, adherence.totalBlocks)
        assertEquals(3, adherence.completedBlocks)
        assertNotNull(adherence.percentage)
        assertEquals(75.0, adherence.percentage!!, 0.001)
        assertEquals("75%", adherence.displayText)
    }

    // =========================================================================
    // Scenario 3: Untouched Routine-Imported Block Defaults to Not Completed
    // =========================================================================

    @Test
    fun `scenario 3 - untouched routine imported block defaults to not completed in fat loss cycle`() {
        // Given an active Fat Loss cycle
        // When an athlete imports a routine with 3 blocks and saves without checking off Block 3
        val blocks = listOf(
            SessionBlock(id = 1L, sessionId = 1L, position = 1, isCompleted = true),
            SessionBlock(id = 2L, sessionId = 1L, position = 2, isCompleted = true),
            SessionBlock(id = 3L, sessionId = 1L, position = 3, isCompleted = false)
        )

        val adherence = FatLossAnalytics.computeDailyBlockAdherence(blocks)

        // Then daily block completion rate evaluates to 66.7% (2/3 blocks completed)
        assertEquals(3, adherence.totalBlocks)
        assertEquals(2, adherence.completedBlocks)
        assertNotNull(adherence.percentage)
        assertEquals(66.6666, adherence.percentage!!, 0.01)
        assertEquals("66.7%", adherence.displayText)
    }

    // =========================================================================
    // Scenario 4: User Literal Example Day Evaluation
    // =========================================================================

    @Test
    fun `scenario 4 - user literal example day evaluation with two sessions and ate something fast day`() {
        val testDate = LocalDate.of(2026, 10, 1) // Thursday

        // Given an active Fat Loss cycle with scheduled fast days and two workouts planned for Oct 1
        // Session 1: Push Day + 20m Cardio, all blocks completed
        val s1 = SessionWithBlocks(
            session = Session(id = 1L, cycleId = 1L, date = testDate, title = "Push + Cardio"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(id = 1L, sessionId = 1L, position = 1, kind = BlockKind.STRENGTH, isCompleted = true),
                    sets = emptyList()
                ),
                BlockWithSets(
                    block = SessionBlock(id = 2L, sessionId = 1L, position = 2, kind = BlockKind.CARDIO, resultValue = 20.0, isCompleted = true),
                    sets = emptyList()
                )
            )
        )

        // Session 2: 20m Cardio, block completed
        val s2 = SessionWithBlocks(
            session = Session(id = 2L, cycleId = 1L, date = testDate, title = "Evening Cardio"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(id = 3L, sessionId = 2L, position = 1, kind = BlockKind.CARDIO, resultValue = 20.0, isCompleted = true),
                    sets = emptyList()
                )
            )
        )

        // And the athlete reports Fast Day as ate something (fastCompleted = false)
        val dailyLog = DailyLog(
            date = testDate,
            fastCompleted = false,
            updatedAtMillis = System.currentTimeMillis()
        )
        val dailyLogs = mapOf(testDate to dailyLog)

        // When viewing dashboard for Oct 1
        val adherence = FatLossAnalytics.computeDailyBlockAdherenceFromSessions(listOf(s1, s2))
        val dailyCardio = FatLossAnalytics.computeDailyCardioMinutes(listOf(s1, s2))
        val fastDaysMask = FatLossAnalytics.createDayOfWeekMask(listOf(DayOfWeek.THURSDAY))
        val fastingAdherence = FatLossAnalytics.computeFastingAdherence(
            cycleStartDate = testDate,
            fastDaysOfWeek = fastDaysMask,
            dailyLogs = dailyLogs,
            referenceDate = testDate
        )
        val fastingStatus = FatLossAnalytics.getDailyFastingStatus(
            date = testDate,
            fastDaysOfWeekMask = fastDaysMask,
            dailyLog = dailyLog,
            referenceDate = testDate
        )

        // Then Daily Block Completion displays 100% (3 out of 3 blocks completed)
        assertEquals(3, adherence.totalBlocks)
        assertEquals(3, adherence.completedBlocks)
        assertEquals(100.0, adherence.percentage!!, 0.001)

        // And Total Cardio displays 40 minutes (20m + 20m)
        assertEquals(40.0, dailyCardio[testDate] ?: 0.0, 0.001)

        // And Fasting Consistency marks Oct 1 as Not Done (broken)
        assertEquals(FastingDayStatus.BROKEN, fastingStatus)
        assertEquals("Not Done", fastingStatus.label)
        assertEquals(1, fastingAdherence.totalEligibleFastDays)
        assertEquals(0, fastingAdherence.completedFastDays)
        assertEquals(0.0, fastingAdherence.percentage!!, 0.001)
    }

    // =========================================================================
    // Scenario 5: Cardio Duration Extraction & Fallback Contract
    // =========================================================================

    @Test
    fun `scenario 5 - cardio duration extraction and fallback contract`() {
        // Given an athlete completes a workout with:
        // | Kind   | Name        | resultValue | Sets MetricType | Sets metricValue |
        // | CARDIO | Treadmill   | 20.0        | TIME            | 1200.0           |
        // | CARDIO | Rower       | null        | TIME            | 900.0            |
        // | CARDIO | Air Bike    | null        | CALORIES        | 150.0            |
        // | METCON | AMRAP 20    | 20.0        | REPS            | 100.0            |
        val treadmillExercise = Exercise(id = 1L, name = "Treadmill", metricType = MetricType.TIME, category = ExerciseCategory.MACHINE)
        val rowerExercise = Exercise(id = 2L, name = "Rower", metricType = MetricType.TIME, category = ExerciseCategory.MACHINE)
        val airBikeExercise = Exercise(id = 3L, name = "Air Bike", metricType = MetricType.CALORIES, category = ExerciseCategory.MACHINE)
        val metconExercise = Exercise(id = 4L, name = "AMRAP 20", metricType = MetricType.REPS, category = ExerciseCategory.OTHER)

        val exerciseMap = mapOf(
            1L to treadmillExercise,
            2L to rowerExercise,
            3L to airBikeExercise,
            4L to metconExercise
        )

        val treadmillBlock = BlockWithSets(
            block = SessionBlock(id = 1L, sessionId = 1L, position = 1, kind = BlockKind.CARDIO, mainExerciseId = 1L, resultValue = 20.0),
            sets = listOf(BlockSet(id = 1L, blockId = 1L, position = 1, reps = 1, metricValue = 1200.0))
        )
        val rowerBlock = BlockWithSets(
            block = SessionBlock(id = 2L, sessionId = 1L, position = 2, kind = BlockKind.CARDIO, mainExerciseId = 2L, resultValue = null),
            sets = listOf(BlockSet(id = 2L, blockId = 2L, position = 1, reps = 1, metricValue = 900.0))
        )
        val airBikeBlock = BlockWithSets(
            block = SessionBlock(id = 3L, sessionId = 1L, position = 3, kind = BlockKind.CARDIO, mainExerciseId = 3L, resultValue = null),
            sets = listOf(BlockSet(id = 3L, blockId = 3L, position = 1, reps = 1, metricValue = 150.0))
        )
        val metconBlock = BlockWithSets(
            block = SessionBlock(id = 4L, sessionId = 1L, position = 4, kind = BlockKind.METCON, mainExerciseId = 4L, resultValue = 20.0),
            sets = listOf(BlockSet(id = 4L, blockId = 4L, position = 1, reps = 100, metricValue = 100.0))
        )

        // When FatLossAnalytics aggregates cardio duration
        val treadmillMinutes = FatLossAnalytics.computeBlockWithSetsCardioMinutes(treadmillBlock, exerciseMap)
        val rowerMinutes = FatLossAnalytics.computeBlockWithSetsCardioMinutes(rowerBlock, exerciseMap)
        val airBikeMinutes = FatLossAnalytics.computeBlockWithSetsCardioMinutes(airBikeBlock, exerciseMap)
        val metconMinutes = FatLossAnalytics.computeBlockWithSetsCardioMinutes(metconBlock, exerciseMap)

        val totalMinutes = FatLossAnalytics.computeTotalCardioMinutes(
            listOf(treadmillBlock, rowerBlock, airBikeBlock, metconBlock),
            exerciseMap
        )

        // Then Treadmill contributes 20.0 minutes (from resultValue)
        assertEquals(20.0, treadmillMinutes, 0.001)

        // And Rower contributes 15.0 minutes (900 seconds / 60)
        assertEquals(15.0, rowerMinutes, 0.001)

        // And Air Bike contributes 0.0 minutes (non-TIME metric ignored)
        assertEquals(0.0, airBikeMinutes, 0.001)

        // And METCON AMRAP 20 contributes 0.0 minutes (non-CARDIO kind ignored)
        assertEquals(0.0, metconMinutes, 0.001)

        // And total cardio duration evaluates to 35.0 minutes
        assertEquals(35.0, totalMinutes, 0.001)
    }

    // =========================================================================
    // Scenario 6: Cardio Day-of-Week Average Calculation Across In-Progress Cycle
    // =========================================================================

    @Test
    fun `scenario 6 - cardio day-of-week average calculation across 4-week cycle and mid-week 1`() {
        // Given an athlete in a 4-week Fat Loss cycle where Monday cardio is logged:
        // Week 1 Mon (Oct 5): 30 min
        // Week 2 Mon (Oct 12): 30 min
        // Week 3 Mon (Oct 19): 0 min
        // Week 4 Mon (Oct 26): 40 min
        val w1Mon = LocalDate.of(2026, 10, 5)
        val w2Mon = LocalDate.of(2026, 10, 12)
        val w3Mon = LocalDate.of(2026, 10, 19)
        val w4Mon = LocalDate.of(2026, 10, 26)
        val cycleStart = w1Mon

        val dailyCardio = mapOf(
            w1Mon to 30.0,
            w2Mon to 30.0,
            w3Mon to 0.0,
            w4Mon to 40.0
        )

        // When viewing after Week 4 on Sunday Nov 1
        val endOfW4 = LocalDate.of(2026, 11, 1)
        val fullCycleAverages = FatLossAnalytics.computeDayOfWeekCardioAverages(
            cycleStartDate = cycleStart,
            referenceDate = endOfW4,
            dailyCardioMinutes = dailyCardio
        )

        // Then Monday average cardio displays 25.0 minutes (100 min / 4 elapsed Mondays)
        val mondayStats = fullCycleAverages.getValue(DayOfWeek.MONDAY)
        assertEquals(4, mondayStats.elapsedOccurrences)
        assertEquals(100.0, mondayStats.totalMinutes, 0.001)
        assertEquals(25.0, mondayStats.averageMinutes, 0.001)

        // And when viewing midway through Week 1 on Wednesday Oct 7 (Monday elapsed = 1, Tuesday elapsed = 1)
        val midW1Wednesday = LocalDate.of(2026, 10, 7)
        val midW1Averages = FatLossAnalytics.computeDayOfWeekCardioAverages(
            cycleStartDate = cycleStart,
            referenceDate = midW1Wednesday,
            dailyCardioMinutes = dailyCardio
        )

        // Then Monday average cardio displays 30.0 minutes (30 min / 1)
        val midMonStats = midW1Averages.getValue(DayOfWeek.MONDAY)
        assertEquals(1, midMonStats.elapsedOccurrences)
        assertEquals(30.0, midMonStats.averageMinutes, 0.001)

        // And Tuesday average cardio displays 0.0 minutes (0 min / 1)
        val midTueStats = midW1Averages.getValue(DayOfWeek.TUESDAY)
        assertEquals(1, midTueStats.elapsedOccurrences)
        assertEquals(0.0, midTueStats.averageMinutes, 0.001)

        // And Thursday (not yet reached) has elapsed = 0, denominator = max(1, 0) = 1, average = 0.0
        val midThuStats = midW1Averages.getValue(DayOfWeek.THURSDAY)
        assertEquals(0, midThuStats.elapsedOccurrences)
        assertEquals(0.0, midThuStats.averageMinutes, 0.001)
    }

    // =========================================================================
    // Scenario 7: Fasting Day Adherence Bounded by Elapsed Days and Pending Today
    // =========================================================================

    @Test
    fun `scenario 7 - fasting day adherence bounded by elapsed days and excludes future days`() {
        // Given an active Fat Loss cycle spanning 4 weeks with Tuesday and Friday scheduled as fast days (8 total in cycle)
        // Cycle starts on Monday Sep 28, 2026
        // Scheduled fast days:
        // W1 Tue (Sep 29), W1 Fri (Oct 2)
        // W2 Tue (Oct 6), W2 Fri (Oct 9)
        // W3 Tue (Oct 13), W3 Fri (Oct 16)
        // W4 Tue (Oct 20), W4 Fri (Oct 23)
        val cycleStart = LocalDate.of(2026, 9, 28)
        val w1Tue = LocalDate.of(2026, 9, 29)
        val w1Fri = LocalDate.of(2026, 10, 2)
        val w2Tue = LocalDate.of(2026, 10, 6)
        val todayWed = LocalDate.of(2026, 10, 7) // Wednesday of Week 2

        val fastDaysMask = FatLossAnalytics.createDayOfWeekMask(listOf(DayOfWeek.TUESDAY, DayOfWeek.FRIDAY))

        // When the athlete logged 2 fast days as completed (fastCompleted = true) and 1 as broken (fastCompleted = false)
        val dailyLogs = mapOf(
            w1Tue to DailyLog(date = w1Tue, fastCompleted = true, updatedAtMillis = 1L),
            w1Fri to DailyLog(date = w1Fri, fastCompleted = false, updatedAtMillis = 2L),
            w2Tue to DailyLog(date = w2Tue, fastCompleted = true, updatedAtMillis = 3L)
        )

        // And today (Wednesday) is not a scheduled fast day
        assertFalse(FatLossAnalytics.isScheduledFastDay(todayWed, fastDaysMask))

        // When computing fasting adherence on Wednesday of Week 2
        val result = FatLossAnalytics.computeFastingAdherence(
            cycleStartDate = cycleStart,
            fastDaysOfWeek = fastDaysMask,
            dailyLogs = dailyLogs,
            referenceDate = todayWed
        )

        // Then fasting adherence evaluates to 66.7% (2 / 3 elapsed fast days)
        assertEquals(3, result.totalEligibleFastDays)
        assertEquals(2, result.completedFastDays)
        assertNotNull(result.percentage)
        assertEquals(66.6666, result.percentage!!, 0.01)
        assertEquals("66.7%", result.displayText)
    }

    @Test
    fun `scenario 7 boundary - today is scheduled fast day but pending reports are excluded from denominator`() {
        val cycleStart = LocalDate.of(2026, 10, 1) // Thursday
        val fastDaysMask = FatLossAnalytics.createDayOfWeekMask(listOf(DayOfWeek.THURSDAY))

        // Today is Thursday Oct 1 (Day 1 of cycle), but athlete has not reported yet (pending)
        val resultPending = FatLossAnalytics.computeFastingAdherence(
            cycleStartDate = cycleStart,
            fastDaysOfWeek = fastDaysMask,
            dailyLogs = emptyMap(),
            referenceDate = cycleStart
        )

        // 0 denominator evaluates to "n/a" (null percentage)
        assertEquals(0, resultPending.totalEligibleFastDays)
        assertEquals(0, resultPending.completedFastDays)
        assertNull(resultPending.percentage)
        assertEquals("n/a", resultPending.displayText)

        // When athlete reports fast completed = true for today
        val reportedLogs = mapOf(cycleStart to DailyLog(date = cycleStart, fastCompleted = true, updatedAtMillis = 1L))
        val resultReported = FatLossAnalytics.computeFastingAdherence(
            cycleStartDate = cycleStart,
            fastDaysOfWeek = fastDaysMask,
            dailyLogs = reportedLogs,
            referenceDate = cycleStart
        )

        assertEquals(1, resultReported.totalEligibleFastDays)
        assertEquals(1, resultReported.completedFastDays)
        assertEquals(100.0, resultReported.percentage!!, 0.001)
        assertEquals("100%", resultReported.displayText)
    }

    // =========================================================================
    // Scenario 8: Scheduled Rest Days & Zero-Block Days Display "n/a"
    // =========================================================================

    @Test
    fun `scenario 8 - scheduled rest days and zero block days return na and are excluded from cycle average`() {
        // Given an athlete has Thursday scheduled as a Rest Day in the active cycle
        // When the athlete views the dashboard for Thursday with 0 logged workout blocks
        val adherenceResult = FatLossAnalytics.computeDailyBlockAdherence(
            blocks = emptyList(),
            isRestDay = true
        )

        // Then workout block adherence displays "n/a"
        assertEquals(0, adherenceResult.totalBlocks)
        assertEquals(0, adherenceResult.completedBlocks)
        assertNull(adherenceResult.percentage)
        assertEquals("n/a", adherenceResult.displayText)

        // And Thursday is excluded from the cycle block adherence average:
        // Day 1 (Mon): 4/4 completed = 100%
        // Day 2 (Tue): 2/4 completed = 50%
        // Day 3 (Thu - Rest Day): null ("n/a")
        val dailyPercentages = listOf(100.0, 50.0, null)
        val cycleAverage = FatLossAnalytics.computeCycleBlockAdherence(dailyPercentages)

        assertNotNull(cycleAverage)
        assertEquals(75.0, cycleAverage!!, 0.001) // (100 + 50) / 2
    }

    // =========================================================================
    // Boundary Cases: Day 1, Missing Weeks, Past Unlogged Fast Days
    // =========================================================================

    @Test
    fun `boundary - past unlogged fast days count as not done`() {
        // Cycle starts on Monday Oct 5. Fast days are Monday and Thursday.
        // Today is Friday Oct 9.
        // Monday Oct 5 was NOT logged.
        // Thursday Oct 8 was logged as completed.
        val cycleStart = LocalDate.of(2026, 10, 5)
        val fastDaysMask = FatLossAnalytics.createDayOfWeekMask(listOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY))
        val dailyLogs = mapOf(
            LocalDate.of(2026, 10, 8) to DailyLog(date = LocalDate.of(2026, 10, 8), fastCompleted = true, updatedAtMillis = 1L)
        )

        val result = FatLossAnalytics.computeFastingAdherence(
            cycleStartDate = cycleStart,
            fastDaysOfWeek = fastDaysMask,
            dailyLogs = dailyLogs,
            referenceDate = LocalDate.of(2026, 10, 9)
        )

        // 2 fast days elapsed (Monday unlogged -> not done, Thursday logged -> done)
        assertEquals(2, result.totalEligibleFastDays)
        assertEquals(1, result.completedFastDays)
        assertEquals(50.0, result.percentage!!, 0.001)
    }

    @Test
    fun `boundary - missing week in 4-week cycle maintains correct day-of-week cardio averages`() {
        val cycleStart = LocalDate.of(2026, 10, 5) // Monday
        // Week 1 Mon: 40 min
        // Week 2 Mon: 20 min
        // Week 3 Mon: completely unlogged / gap (0 min)
        // Week 4 Mon: 60 min
        val dailyCardio = mapOf(
            LocalDate.of(2026, 10, 5) to 40.0,
            LocalDate.of(2026, 10, 12) to 20.0,
            LocalDate.of(2026, 10, 26) to 60.0
        )

        val averages = FatLossAnalytics.computeDayOfWeekCardioAverages(
            cycleStartDate = cycleStart,
            referenceDate = LocalDate.of(2026, 11, 1), // Sunday at end of W4
            dailyCardioMinutes = dailyCardio
        )

        val monday = averages.getValue(DayOfWeek.MONDAY)
        assertEquals(4, monday.elapsedOccurrences)
        assertEquals(120.0, monday.totalMinutes, 0.001)
        assertEquals(30.0, monday.averageMinutes, 0.001) // 120 / 4 = 30.0
    }

    @Test
    fun `boundary - Day 1 of cycle has max denominator of 1 preventing divide-by-zero`() {
        val cycleStart = LocalDate.of(2026, 10, 5) // Monday
        val averages = FatLossAnalytics.computeDayOfWeekCardioAverages(
            cycleStartDate = cycleStart,
            referenceDate = cycleStart,
            dailyCardioMinutes = emptyMap()
        )

        val monday = averages.getValue(DayOfWeek.MONDAY)
        assertEquals(1, monday.elapsedOccurrences)
        assertEquals(0.0, monday.averageMinutes, 0.001)

        val tuesday = averages.getValue(DayOfWeek.TUESDAY)
        assertEquals(0, tuesday.elapsedOccurrences)
        assertEquals(0.0, tuesday.averageMinutes, 0.001) // 0 / max(1, 0) = 0.0
    }

    @Test
    fun `boundary - bitmask round trip encodes and decodes all days of week`() {
        val allDays = DayOfWeek.values().toSet()
        val mask = FatLossAnalytics.createDayOfWeekMask(allDays)
        val decoded = FatLossAnalytics.maskToDayOfWeekSet(mask)
        assertEquals(allDays, decoded)

        // Tue + Thu: bit 1 (2) + bit 3 (8) = 10
        val tueThuMask = FatLossAnalytics.createDayOfWeekMask(listOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY))
        assertEquals(10, tueThuMask)
        assertTrue(FatLossAnalytics.isDayInMask(DayOfWeek.TUESDAY, tueThuMask))
        assertTrue(FatLossAnalytics.isDayInMask(DayOfWeek.THURSDAY, tueThuMask))
        assertFalse(FatLossAnalytics.isDayInMask(DayOfWeek.WEDNESDAY, tueThuMask))
    }

    @Test
    fun `boundary - cardio duration with multiple TIME sets sums accurately`() {
        val block = SessionBlock(
            id = 1L, sessionId = 1L, position = 1, kind = BlockKind.CARDIO,
            resultValue = null
        )
        // 3 sets of 300, 450, 450 seconds = 1200 seconds = 20.0 minutes
        val sets = listOf(
            BlockSet(id = 1L, blockId = 1L, position = 1, reps = 1, metricValue = 300.0),
            BlockSet(id = 2L, blockId = 1L, position = 2, reps = 1, metricValue = 450.0),
            BlockSet(id = 3L, blockId = 1L, position = 3, reps = 1, metricValue = 450.0)
        )
        val minutes = FatLossAnalytics.computeBlockCardioMinutes(
            block = block,
            sets = sets,
            metricType = MetricType.TIME
        )
        assertEquals(20.0, minutes, 0.001)
    }

    @Test
    fun `boundary - weekly cardio minutes grouping correctly aggregates across weeks`() {
        val cycleStart = LocalDate.of(2026, 10, 5) // Monday Week 1
        val dailyCardio = mapOf(
            LocalDate.of(2026, 10, 5) to 20.0, // W1 Mon
            LocalDate.of(2026, 10, 7) to 30.0, // W1 Wed
            LocalDate.of(2026, 10, 12) to 40.0 // W2 Mon
        )

        val weekly = FatLossAnalytics.computeWeeklyCardioMinutes(cycleStart, dailyCardio)
        assertEquals(50.0, weekly[1] ?: 0.0, 0.001)
        assertEquals(40.0, weekly[2] ?: 0.0, 0.001)
    }

    // =========================================================================
    // Issue #574 / #576 - Scenario 3: Modifier Chips and 0% Reset with 0.5 Rounding
    // =========================================================================

    @Test
    fun `issue 576 - scenario 3 - modifier chips and 0 percent reset with 0_5 half-up rounding`() {
        // Given a base RM of 73.0 kg populated in startWeight
        val baseRm = 73.0

        // When the +2.5% chip is selected
        // Then targetWeight becomes 75.0 kg (73.0 * 1.025 = 74.825 -> 75.0 via half-up rounding)
        val target2_5 = FatLossAnalytics.scaleRepMax(baseRm, 2.5)
        assertEquals(75.0, target2_5, 0.001)

        // When the +5% chip is selected
        // Then targetWeight becomes 76.5 kg (73.0 * 1.05 = 76.65 -> 76.5 non-compounding)
        val target5_0 = FatLossAnalytics.scaleRepMax(baseRm, 5.0)
        assertEquals(76.5, target5_0, 0.001)

        // When the +10% chip is selected
        // Then targetWeight becomes 80.5 kg (73.0 * 1.10 = 80.3 -> 80.5)
        val target10_0 = FatLossAnalytics.scaleRepMax(baseRm, 10.0)
        assertEquals(80.5, target10_0, 0.001)

        // When 0% is tapped
        // Then targetWeight resets to 73.0 kg
        val target0 = FatLossAnalytics.scaleRepMax(baseRm, 0.0)
        assertEquals(73.0, target0, 0.001)

        // Verify aliases work identically
        assertEquals(75.0, FatLossAnalytics.scaleRepMaxWeight(baseRm, 2.5), 0.001)
        assertEquals(76.5, FatLossAnalytics.scaleRm(baseRm, 5.0), 0.001)
        assertEquals(73.0, FatLossAnalytics.scaleRmWeight(baseRm, 0.0), 0.001)
    }

    @Test
    fun `issue 576 - scenario 3 boundary - half-up rounding to nearest 0_5 increment precision`() {
        // Half-step boundary cases:
        // .25 -> .50 (half-up)
        assertEquals(70.5, FatLossAnalytics.roundToNearestHalf(70.25), 0.001)
        // .75 -> next whole (half-up)
        assertEquals(71.0, FatLossAnalytics.roundToNearestHalf(70.75), 0.001)
        // .24 -> .00
        assertEquals(70.0, FatLossAnalytics.roundToNearestHalf(70.24), 0.001)
        // .26 -> .50
        assertEquals(70.5, FatLossAnalytics.roundToNearestHalf(70.26), 0.001)
        // .74 -> .50
        assertEquals(70.5, FatLossAnalytics.roundToNearestHalf(70.74), 0.001)
        // .76 -> 71.0
        assertEquals(71.0, FatLossAnalytics.roundToNearestHalf(70.76), 0.001)

        // Alias verification
        assertEquals(75.0, FatLossAnalytics.roundToHalfStep(74.825), 0.001)
        assertEquals(76.5, FatLossAnalytics.roundToHalfStep(76.65), 0.001)
    }

    @Test
    fun `issue 576 - scenario 3 boundary - non-positive and nullable startWeight handling`() {
        // 0.0 startWeight returns 0.0
        assertEquals(0.0, FatLossAnalytics.scaleRepMax(0.0, 5.0), 0.001)
        // Negative startWeight returns 0.0
        assertEquals(0.0, FatLossAnalytics.scaleRepMax(-50.0, 5.0), 0.001)

        // Nullable overload
        val nullWeight: Double? = null
        assertNull(FatLossAnalytics.scaleRepMax(nullWeight, 5.0))
        assertNull(FatLossAnalytics.scaleRepMax(-10.0 as Double?, 5.0))
        assertEquals(105.0, FatLossAnalytics.scaleRepMax(100.0 as Double?, 5.0) ?: 0.0, 0.001)
    }

    // =========================================================================
    // Issue #574 / #576 - Scenario 8: Non-Positive & Invalid Target Weight Handling
    // =========================================================================

    @Test
    fun `issue 576 - scenario 8 - invalid target weight greater than or equal to start weight returns na`() {
        // Given a starting weight of 80.0 kg in Fat Loss mode
        val startWeight = 80.0
        // When the user enters a target weight of 82.0 kg (>= 80.0 kg)
        val targetWeightGreater = 82.0
        val currentWeight = 79.0

        // When FatLossAnalytics evaluates progress with W_start = 80.0 and W_target = 82.0
        val resultGreater = FatLossAnalytics.evaluateProgress(
            startingWeightKg = startWeight,
            targetWeightKg = targetWeightGreater,
            currentWeightKg = currentWeight
        )

        // Then percent-to-target returns "n/a" (null numeric percentage, "n/a" displayText)
        assertNull(resultGreater.percentToTarget)
        assertEquals("n/a", resultGreater.displayText)
        assertEquals("n/a", resultGreater.percentToTargetDisplayText)
        // And delta is still validly computed (80.0 - 79.0 = 1.0 kg)
        assertEquals(1.0, resultGreater.deltaKg ?: 0.0, 0.001)

        // When target weight is equal to start weight (80.0 == 80.0)
        val resultEqual = FatLossAnalytics.evaluateProgress(
            startingWeightKg = startWeight,
            targetWeightKg = 80.0,
            currentWeightKg = currentWeight
        )
        assertNull(resultEqual.percentToTarget)
        assertEquals("n/a", resultEqual.displayText)

        // Direct computePercentToTarget calculation also returns null
        assertNull(FatLossAnalytics.computePercentToTarget(startWeight, targetWeightGreater, currentWeight))
        assertNull(FatLossAnalytics.computePercentToTargetRatio(startWeight, targetWeightGreater, currentWeight))
        assertEquals("n/a", FatLossAnalytics.computePercentToTargetDisplayText(startWeight, targetWeightGreater, currentWeight))
    }

    @Test
    fun `issue 576 - scenario 8 - non-positive weights return na and null progress`() {
        // Zero or negative start weight
        val zeroStart = FatLossAnalytics.evaluateProgress(startingWeightKg = 0.0, targetWeightKg = 75.0, currentWeightKg = 78.0)
        assertNull(zeroStart.percentToTarget)
        assertNull(zeroStart.deltaKg)
        assertEquals("n/a", zeroStart.displayText)

        val negStart = FatLossAnalytics.evaluateProgress(startingWeightKg = -80.0, targetWeightKg = 75.0, currentWeightKg = 78.0)
        assertNull(negStart.percentToTarget)
        assertNull(negStart.deltaKg)
        assertEquals("n/a", negStart.displayText)

        // Zero or negative target weight
        val zeroTarget = FatLossAnalytics.evaluateProgress(startingWeightKg = 80.0, targetWeightKg = 0.0, currentWeightKg = 78.0)
        assertNull(zeroTarget.percentToTarget)
        assertEquals("n/a", zeroTarget.displayText)

        // Zero or negative current weight
        val zeroCurrent = FatLossAnalytics.evaluateProgress(startingWeightKg = 80.0, targetWeightKg = 75.0, currentWeightKg = 0.0)
        assertNull(zeroCurrent.percentToTarget)
        assertNull(zeroCurrent.deltaKg)
        assertEquals("n/a", zeroCurrent.displayText)
    }

    @Test
    fun `issue 576 - scenario 8 - null weights evaluate to na`() {
        // Null startWeight
        val nullStart = FatLossAnalytics.evaluateProgress(startingWeightKg = null, targetWeightKg = 75.0, currentWeightKg = 78.0)
        assertNull(nullStart.percentToTarget)
        assertNull(nullStart.deltaKg)
        assertEquals("n/a", nullStart.displayText)

        // Null targetWeight
        val nullTarget = FatLossAnalytics.evaluateProgress(startingWeightKg = 80.0, targetWeightKg = null, currentWeightKg = 78.0)
        assertNull(nullTarget.percentToTarget)
        assertEquals(2.0, nullTarget.deltaKg ?: 0.0, 0.001) // delta still works if both start and current exist
        assertEquals("n/a", nullTarget.displayText)

        // Null currentWeight (e.g. evaluating cycle baseline and target before first weigh-in)
        val nullCurrent = FatLossAnalytics.evaluateProgress(startingWeightKg = 80.0, targetWeightKg = 75.0, currentWeightKg = null)
        assertNull(nullCurrent.percentToTarget)
        assertNull(nullCurrent.deltaKg)
        assertEquals("n/a", nullCurrent.displayText)

        // Direct helper null safety
        assertNull(FatLossAnalytics.computeWeightDelta(null, 75.0))
        assertNull(FatLossAnalytics.computeWeightDelta(80.0, null))
        assertNull(FatLossAnalytics.computePercentToTarget(null, 75.0, 78.0))
        assertNull(FatLossAnalytics.computePercentToTarget(80.0, null, 78.0))
        assertNull(FatLossAnalytics.computePercentToTarget(80.0, 75.0, null))
    }

    @Test
    fun `issue 576 - valid fat loss progression computes weight delta and percent-to-target accurately`() {
        val start = 80.0
        val target = 75.0
        // Total required loss = 5.0 kg

        // 1. Day 0 (current = start = 80.0 kg): 0 kg lost, 0% complete
        val day0 = FatLossAnalytics.evaluateProgress(start, target, 80.0)
        assertEquals(0.0, day0.deltaKg ?: 0.0, 0.001)
        assertEquals(0.0, day0.percentToTarget ?: 0.0, 0.001)
        assertEquals("0%", day0.displayText)

        // 2. Halfway (current = 77.5 kg): 2.5 kg lost, 50% complete
        val halfway = FatLossAnalytics.evaluateProgress(start, target, 77.5)
        assertEquals(2.5, halfway.deltaKg ?: 0.0, 0.001)
        assertEquals(50.0, halfway.percentToTarget ?: 0.0, 0.001)
        assertEquals("50%", halfway.displayText)

        // 3. Goal reached (current = target = 75.0 kg): 5.0 kg lost, 100% complete
        val reached = FatLossAnalytics.evaluateProgress(start, target, 75.0)
        assertEquals(5.0, reached.deltaKg ?: 0.0, 0.001)
        assertEquals(100.0, reached.percentToTarget ?: 0.0, 0.001)
        assertEquals("100%", reached.displayText)

        // 4. Goal exceeded (current = 74.0 kg): 6.0 kg lost, 120% complete
        val exceeded = FatLossAnalytics.evaluateProgress(start, target, 74.0)
        assertEquals(6.0, exceeded.deltaKg ?: 0.0, 0.001)
        assertEquals(120.0, exceeded.percentToTarget ?: 0.0, 0.001)
        assertEquals("120%", exceeded.displayText)

        // 5. Weight gained (current = 81.0 kg): -1.0 kg lost, -20%
        val gained = FatLossAnalytics.evaluateProgress(start, target, 81.0)
        assertEquals(-1.0, gained.deltaKg ?: 0.0, 0.001)
        assertEquals(-20.0, gained.percentToTarget ?: 0.0, 0.001)
        assertEquals("-20%", gained.displayText)

        // 6. Decimal percentage (current = 78.2 kg): 1.8 kg lost, 1.8 / 5.0 = 36%
        val decimalPct = FatLossAnalytics.evaluateProgress(start, target, 78.2)
        assertEquals(1.8, decimalPct.deltaKg ?: 0.0, 0.001)
        assertEquals(36.0, decimalPct.percentToTarget ?: 0.0, 0.001)
        assertEquals("36%", decimalPct.displayText)

        // 7. Non-integer decimal percentage (current = 78.175 kg): 1.825 kg lost, 1.825 / 5.0 = 36.5%
        val nonIntPct = FatLossAnalytics.evaluateProgress(start, target, 78.175)
        assertEquals(1.825, nonIntPct.deltaKg ?: 0.0, 0.001)
        assertEquals(36.5, nonIntPct.percentToTarget ?: 0.0, 0.001)
        assertEquals("36.5%", nonIntPct.displayText)
    }

    @Test
    fun `issue 576 - cycle entity integration evaluates weight progress`() {
        val cycle = Cycle(
            id = 1L,
            name = "Summer Shred",
            startDate = LocalDate.of(2026, 10, 1),
            goal = "Cut to 78kg",
            startingWeightKg = 85.0,
            targetWeightKg = 78.0,
            isBaselineAutoDerived = true
        )

        val progress = FatLossAnalytics.evaluateProgress(cycle, currentWeightKg = 81.5)
        assertEquals(3.5, progress.deltaKg ?: 0.0, 0.001)
        assertEquals(50.0, progress.percentToTarget ?: 0.0, 0.001) // 3.5 / 7.0 = 50%
        assertEquals("50%", progress.displayText)
        assertEquals("3.5 kg", progress.deltaDisplayText)

        val pct = FatLossAnalytics.computePercentToTarget(cycle, currentWeightKg = 81.5)
        assertEquals(50.0, pct ?: 0.0, 0.001)
    }

    // =========================================================================
    // Issue #583 / #584 - Rolling Velocity & Pacing Engine (Scenarios a–m)
    // =========================================================================

    @Test
    fun `scenario a - normal pace and forecast with 14-day anchor`() {
        // Given an active Fat Loss cycle with start weight 85.0 kg, target 80.0 kg, current weight 82.0 kg,
        // and a 14-day anchor of 83.0 kg over 14 days (R_14d = -0.5 kg/wk, V_14d = 0.5 kg/wk)
        val today = LocalDate.of(2026, 10, 15)
        val cycle = Cycle(
            id = 1L,
            name = "Cut Cycle",
            startDate = LocalDate.of(2026, 10, 1),
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 85.0,
            targetWeightKg = 80.0,
            isActive = true
        )
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 1), weightKg = 83.0, updatedAtMillis = 1L),
            WeightEntry(date = today, weightKg = 82.0, updatedAtMillis = 2L)
        )

        // When evaluating 14-day pace and forecast
        val paceResult = FatLossAnalytics.compute14DayPace(entries, cycle, today)
        assertNotNull(paceResult)
        assertEquals(-0.5, paceResult!!.rateKgPerWeek, 0.001)
        assertEquals(0.5, paceResult.deficitVelocityKgPerWeek, 0.001)
        assertEquals(PaceTrend.LOSS, paceResult.trend)
        assertEquals("-0.5 kg/wk", paceResult.formatDisplay())

        val forecast = FatLossAnalytics.computePaceForecast(entries, cycle, today)
        assertNotNull(forecast)
        assertTrue(forecast is PaceForecast.Projected)
        val projected = forecast as PaceForecast.Projected
        // Remaining = 82.0 - 80.0 = 2.0 kg. Weeks = 2.0 / 0.5 = 4.0 weeks.
        assertEquals(4.0, projected.weeks, 0.001)
        assertEquals(today.plusDays(28), projected.targetDate)
        assertFalse(projected.isCapped)
        assertEquals("Estimated: 4.0 weeks", projected.displayText)
    }

    @Test
    fun `scenario b - window average and sparse fallback selection`() {
        // Given weigh-ins on day t, t-8, and t-16 where t-16 >= cycle.startDate
        val cycleStart = LocalDate.of(2026, 9, 1)
        val t = LocalDate.of(2026, 10, 16)
        val entries = listOf(
            WeightEntry(date = t.minusDays(16), weightKg = 85.0, updatedAtMillis = 1L),
            WeightEntry(date = t.minusDays(8), weightKg = 84.0, updatedAtMillis = 2L),
            WeightEntry(date = t, weightKg = 83.0, updatedAtMillis = 3L)
        )

        // When computing 7-day and 14-day pace
        val pace7d = FatLossAnalytics.compute7DayPace(entries, cycleStart, t)
        val pace14d = FatLossAnalytics.compute14DayPace(entries, cycleStart, t)

        // Then the 7-day window [t-13, t-7] averages the t-8 entry (84.0 kg) vs [t-6, t] (83.0 kg)
        assertNotNull(pace7d)
        assertEquals(t.minusDays(8), pace7d!!.anchorDate)
        assertEquals(7L, pace7d.elapsedDays)
        assertEquals(-1.0, pace7d.rateKgPerWeek, 0.001)

        // And the 14-day window [t-20, t-14] averages the t-16 entry (85.0 kg) vs [t-6, t] (83.0 kg) over 2 weeks
        assertNotNull(pace14d)
        assertEquals(t.minusDays(16), pace14d!!.anchorDate)
        assertEquals(14L, pace14d.elapsedDays)
        assertEquals(-1.0, pace14d.rateKgPerWeek, 0.001)

        // Sparse fallback when [t-13, t-7] has no entries: falls back to t-16 normalized over 16 days
        val sparseEntries = listOf(
            WeightEntry(date = t.minusDays(16), weightKg = 85.0, updatedAtMillis = 1L),
            WeightEntry(date = t, weightKg = 83.0, updatedAtMillis = 3L)
        )
        val sparsePace7d = FatLossAnalytics.compute7DayPace(sparseEntries, cycleStart, t)
        assertNotNull(sparsePace7d)
        assertEquals(t.minusDays(16), sparsePace7d!!.anchorDate)
        assertEquals(16L, sparsePace7d.elapsedDays)
        assertEquals(-0.875, sparsePace7d.rateKgPerWeek, 0.001)
    }

    @Test
    fun `scenario c - cold start under 7 days or single entry returns not enough data`() {
        val today = LocalDate.of(2026, 10, 5)
        val cycle = Cycle(
            id = 1L,
            name = "Cut",
            startDate = LocalDate.of(2026, 10, 1),
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 85.0,
            targetWeightKg = 80.0
        )

        // Case 1: Single weight entry
        val singleEntry = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 1), weightKg = 85.0, updatedAtMillis = 1L)
        )
        assertNull(FatLossAnalytics.compute7DayPace(singleEntry, cycle, today))
        assertNull(FatLossAnalytics.compute14DayPace(singleEntry, cycle, today))
        assertEquals("Not enough data yet", FatLossAnalytics.formatPaceRate(null))
        val forecastSingle = FatLossAnalytics.computePaceForecast(singleEntry, cycle, today)
        assertEquals(PaceForecast.NotEnoughData, forecastSingle)
        assertEquals("Logging check-ins for 7 days enables pace projections", forecastSingle?.displayText)

        // Case 2: 2 entries spanning < 7 calendar days (e.g. 6 days: Oct 1 to Oct 7)
        val shortSpanEntries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 1), weightKg = 85.0, updatedAtMillis = 1L),
            WeightEntry(date = LocalDate.of(2026, 10, 7), weightKg = 84.5, updatedAtMillis = 2L)
        )
        assertNull(FatLossAnalytics.compute7DayPace(shortSpanEntries, cycle, today = LocalDate.of(2026, 10, 7)))
        assertNull(FatLossAnalytics.compute14DayPace(shortSpanEntries, cycle, today = LocalDate.of(2026, 10, 7)))
        val forecastShort = FatLossAnalytics.computePaceForecast(shortSpanEntries, cycle, today = LocalDate.of(2026, 10, 7))
        assertEquals(PaceForecast.NotEnoughData, forecastShort)
    }

    @Test
    fun `scenario d - plateau or weight gain returns stalled forecast and positive rate`() {
        // Given start weight 83.0 kg, current weight 83.4 kg, and anchor weight 83.0 kg over 7 days (W_current > W_anchor)
        val today = LocalDate.of(2026, 10, 8)
        val cycle = Cycle(
            id = 1L,
            name = "Cut",
            startDate = LocalDate.of(2026, 10, 1),
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 83.0,
            targetWeightKg = 78.0
        )
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 1), weightKg = 83.0, updatedAtMillis = 1L),
            WeightEntry(date = today, weightKg = 83.4, updatedAtMillis = 2L)
        )

        // When evaluating pace and forecast
        val pace7d = FatLossAnalytics.compute7DayPace(entries, cycle, today)
        assertNotNull(pace7d)
        // Rate: (83.4 - 83.0) / 7 * 7 = +0.4 kg/wk
        assertEquals(0.4, pace7d!!.rateKgPerWeek, 0.001)
        assertEquals(PaceTrend.GAIN, pace7d.trend)
        assertEquals("+0.4 kg/wk", pace7d.formatDisplay())

        val forecast = FatLossAnalytics.computePaceForecast(entries, cycle, today)
        assertEquals(PaceForecast.Stalled, forecast)
        assertEquals("Pace stalled — insufficient deficit to project", forecast?.displayText)
    }

    @Test
    fun `scenario e - goal reached returns GoalReached state`() {
        // Given current weight 79.5 kg with target weight 80.0 kg (W_current <= W_target)
        val today = LocalDate.of(2026, 10, 15)
        val cycle = Cycle(
            id = 1L,
            name = "Cut",
            startDate = LocalDate.of(2026, 10, 1),
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 85.0,
            targetWeightKg = 80.0
        )
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 1), weightKg = 85.0, updatedAtMillis = 1L),
            WeightEntry(date = today, weightKg = 79.5, updatedAtMillis = 2L)
        )

        val forecast = FatLossAnalytics.computePaceForecast(entries, cycle, today)
        assertEquals(PaceForecast.GoalReached, forecast)
        assertEquals("Goal reached! 🎉", forecast?.displayText)
    }

    @Test
    fun `scenario f - no in-cycle weight entries returns NotEnoughData`() {
        val today = LocalDate.of(2026, 10, 15)
        val cycle = Cycle(
            id = 1L,
            name = "Cut",
            startDate = LocalDate.of(2026, 10, 1),
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 85.0,
            targetWeightKg = 80.0
        )

        val forecast = FatLossAnalytics.computePaceForecast(emptyList(), cycle, today)
        assertEquals(PaceForecast.NotEnoughData, forecast)
    }

    @Test
    fun `scenario g - non-fat-loss cycle eligibility check`() {
        val nonFatLossCycle = Cycle(
            id = 1L,
            name = "Strength Block",
            startDate = LocalDate.of(2026, 10, 1),
            type = CycleType.STRENGTH_WEIGHTLIFTING
        )
        val fatLossCycle = Cycle(
            id = 2L,
            name = "Bodybuilding Cut",
            startDate = LocalDate.of(2026, 10, 1),
            type = CycleType.FAT_LOSS_BODYBUILDING
        )

        assertFalse(FatLossAnalytics.isFatLossCycle(nonFatLossCycle))
        assertTrue(FatLossAnalytics.isFatLossCycle(fatLossCycle))
    }

    @Test
    fun `scenario h - imperial unit localization converts pace chips and formats in lbs`() {
        // Rate -0.5 kg/wk -> lbs
        val rateResult = PaceRateResult(
            rateKgPerWeek = -0.5,
            anchorWeightKg = 83.0,
            anchorDate = LocalDate.of(2026, 10, 1),
            currentWeightKg = 82.0,
            currentDate = LocalDate.of(2026, 10, 15),
            elapsedDays = 14,
            trend = PaceTrend.LOSS
        )

        // kg display: -0.5 kg/wk
        assertEquals("-0.5 kg/wk", rateResult.formatDisplay("kg"))
        // lbs display: -0.5 * 2.20462262185 = -1.1023 -> -1.1 lbs/wk
        assertEquals("-1.1 lbs/wk", rateResult.formatDisplay("lbs"))
        assertEquals("-1.1 lbs/wk", FatLossAnalytics.formatPaceRate(-0.5, "lbs"))

        // Positive rate in lbs
        assertEquals("+0.9 lbs/wk", FatLossAnalytics.formatPaceRate(0.4, "lbs"))
        // Neutral rate in lbs
        assertEquals("0.0 lbs/wk", FatLossAnalytics.formatPaceRate(0.0, "lbs"))
    }

    @Test
    fun `scenario i - zero movement goals present evaluates weight pacing independently`() {
        // Pacing engine operates purely on weight entries and cycle metadata without requiring movement goals
        val today = LocalDate.of(2026, 10, 15)
        val cycleWithoutGoals = Cycle(
            id = 1L,
            name = "Pure Fat Loss",
            startDate = LocalDate.of(2026, 10, 1),
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 85.0,
            targetWeightKg = 80.0
        )
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 1), weightKg = 83.0, updatedAtMillis = 1L),
            WeightEntry(date = today, weightKg = 82.0, updatedAtMillis = 2L)
        )

        val pace = FatLossAnalytics.compute14DayPace(entries, cycleWithoutGoals, today)
        val forecast = FatLossAnalytics.computePaceForecast(entries, cycleWithoutGoals, today)

        assertNotNull(pace)
        assertEquals(-0.5, pace!!.rateKgPerWeek, 0.001)
        assertTrue(forecast is PaceForecast.Projected)
    }

    @Test
    fun `scenario j - past cycle ended returns CycleEnded`() {
        // Given a completed cycle where today > cycle.endDate and W_current > W_target (or target is null)
        val today = LocalDate.of(2026, 11, 1)
        val endedCycle = Cycle(
            id = 1L,
            name = "Cut",
            startDate = LocalDate.of(2026, 10, 1),
            endDate = LocalDate.of(2026, 10, 25),
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 85.0,
            targetWeightKg = 80.0
        )
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 1), weightKg = 85.0, updatedAtMillis = 1L),
            WeightEntry(date = LocalDate.of(2026, 10, 20), weightKg = 82.0, updatedAtMillis = 2L)
        )

        val forecast = FatLossAnalytics.computePaceForecast(entries, endedCycle, today)
        assertEquals(PaceForecast.CycleEnded, forecast)
        assertEquals("Cycle ended", forecast?.displayText)

        // Target null on ended cycle also returns CycleEnded
        val endedCycleNoTarget = endedCycle.copy(targetWeightKg = null)
        val forecastNoTarget = FatLossAnalytics.computePaceForecast(entries, endedCycleNoTarget, today)
        assertEquals(PaceForecast.CycleEnded, forecastNoTarget)
    }

    @Test
    fun `scenario k - cold start fallback to cycle pace when 14-day anchor absent`() {
        // Given 2 weight entries spanning 10 days (W_start = 85.0 kg, W_current = 84.0 kg), target 80.0 kg, but no 14-day anchor
        val today = LocalDate.of(2026, 10, 11)
        val cycle = Cycle(
            id = 1L,
            name = "Cut",
            startDate = LocalDate.of(2026, 10, 1),
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 85.0,
            targetWeightKg = 80.0
        )
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 1), weightKg = 85.0, updatedAtMillis = 1L),
            WeightEntry(date = today, weightKg = 84.0, updatedAtMillis = 2L)
        )

        // When evaluating pace
        val pace14d = FatLossAnalytics.compute14DayPace(entries, cycle, today)
        assertNull(pace14d) // No 14d anchor -> null

        // When evaluating forecast
        val forecast = FatLossAnalytics.computePaceForecast(entries, cycle, today)
        assertNotNull(forecast)
        assertTrue(forecast is PaceForecast.Projected)
        val projected = forecast as PaceForecast.Projected

        // Last Week 7D window [Oct 5, Oct 11] vs [Sep 28, Oct 4] (85.0 kg) gives 7-day smoothed velocity = 1.0 kg/wk (Tier 2)
        // Remaining: 84.0 - 80.0 = 4.0 kg. Weeks: 4.0 / 1.0 = 4.0 weeks.
        assertEquals(4.0, projected.weeks, 0.001)
        assertEquals("Estimated: 4.0 weeks", projected.displayText)
    }

    @Test
    fun `scenario l - 14-day chip weekly rate matches forecast basis`() {
        // Given a 14-day anchor indicating 1.0 kg lost over 14 days
        val today = LocalDate.of(2026, 10, 15)
        val cycle = Cycle(
            id = 1L,
            name = "Cut",
            startDate = LocalDate.of(2026, 10, 1),
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 85.0,
            targetWeightKg = 80.0
        )
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 1), weightKg = 83.0, updatedAtMillis = 1L),
            WeightEntry(date = today, weightKg = 82.0, updatedAtMillis = 2L)
        )

        val pace14d = FatLossAnalytics.compute14DayPace(entries, cycle, today)
        assertNotNull(pace14d)
        assertEquals(-0.5, pace14d!!.rateKgPerWeek, 0.001)
        assertEquals("-0.5 kg/wk", pace14d.formatDisplay())

        val forecast = FatLossAnalytics.computePaceForecast(entries, cycle, today)
        assertNotNull(forecast)
        assertTrue(forecast is PaceForecast.Projected)
        val projected = forecast as PaceForecast.Projected

        // Forecast divides remaining 2.0 kg by 0.5 kg/wk = 4.0 weeks
        assertEquals(2.0 / pace14d.deficitVelocityKgPerWeek, projected.weeks, 0.001)
    }

    @Test
    fun `scenario m - open-ended cycle without end date never returns CycleEnded`() {
        // Given an active Fat Loss cycle with cycle.endDate == null
        val today = LocalDate.of(2028, 1, 1) // Way in the future
        val cycle = Cycle(
            id = 1L,
            name = "Long Term Cut",
            startDate = LocalDate.of(2026, 10, 1),
            endDate = null,
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 90.0,
            targetWeightKg = 80.0
        )
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 1), weightKg = 90.0, updatedAtMillis = 1L),
            WeightEntry(date = LocalDate.of(2026, 10, 15), weightKg = 88.0, updatedAtMillis = 2L)
        )

        val forecast = FatLossAnalytics.computePaceForecast(entries, cycle, today)
        // Never returns CycleEnded
        assertTrue(forecast != PaceForecast.CycleEnded)
    }

    // =========================================================================
    // Boundary Cases: 52-Week Cap, Unset Targets, Soft Deletes, Future Dates
    // =========================================================================

    @Test
    fun `boundary - 52-week cap suppresses targetDate and displays greater than 1 year`() {
        // Target requires 10.0 kg loss at slow 0.1 kg/wk deficit -> 100 weeks > 52 weeks
        val today = LocalDate.of(2026, 10, 15)
        val cycle = Cycle(
            id = 1L,
            name = "Slow Cut",
            startDate = LocalDate.of(2026, 10, 1),
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 90.0,
            targetWeightKg = 80.0
        )
        val entries = listOf(
            // 90.2 -> 90.0 over 14 days = 0.1 kg/wk
            WeightEntry(date = LocalDate.of(2026, 10, 1), weightKg = 90.2, updatedAtMillis = 1L),
            WeightEntry(date = today, weightKg = 90.0, updatedAtMillis = 2L)
        )

        val forecast = FatLossAnalytics.computePaceForecast(entries, cycle, today)
        assertNotNull(forecast)
        assertTrue(forecast is PaceForecast.Projected)
        val projected = forecast as PaceForecast.Projected

        assertEquals(52.0, projected.weeks, 0.001)
        assertNull(projected.targetDate)
        assertTrue(projected.isCapped)
        assertEquals("Estimated: > 1 year", projected.displayText)
    }

    @Test
    fun `boundary - unset target weight skips forecast calculation and returns null`() {
        val today = LocalDate.of(2026, 10, 15)
        val cycleNoTarget = Cycle(
            id = 1L,
            name = "No Target Cut",
            startDate = LocalDate.of(2026, 10, 1),
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 85.0,
            targetWeightKg = null
        )
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 1), weightKg = 85.0, updatedAtMillis = 1L),
            WeightEntry(date = today, weightKg = 83.0, updatedAtMillis = 2L)
        )

        assertNull(FatLossAnalytics.computePaceForecast(entries, cycleNoTarget, today))
    }

    @Test
    fun `boundary - soft deleted weight entries are excluded from pace and forecast`() {
        val today = LocalDate.of(2026, 10, 15)
        val cycle = Cycle(
            id = 1L,
            name = "Cut",
            startDate = LocalDate.of(2026, 10, 1),
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 85.0,
            targetWeightKg = 80.0
        )
        val entries = listOf(
            // soft deleted, inside the 7-day prior window [Oct 2, Oct 8]; would anchor at 90.0 if not excluded
            WeightEntry(date = LocalDate.of(2026, 10, 8), weightKg = 90.0, updatedAtMillis = 1L, deletedAtMillis = 999L),
            WeightEntry(date = today, weightKg = 83.0, updatedAtMillis = 2L)
        )

        // Deleted entry is ignored: the prior window is empty, so the anchor falls back to startingWeightKg at cycle start
        val pace7 = FatLossAnalytics.compute7DayPace(entries, cycle, today)
        assertNotNull(pace7)
        assertEquals(85.0, pace7!!.anchorWeightKg, 1e-9)
        assertEquals(cycle.startDate, pace7.anchorDate)
        assertEquals(-1.0, pace7.rateKgPerWeek, 1e-9)

        // Without a starting weight, the single non-deleted entry yields no pace and NotEnoughData
        val cycleNoStart = cycle.copy(startingWeightKg = null)
        assertNull(FatLossAnalytics.compute7DayPace(entries, cycleNoStart, today))
        assertEquals(PaceForecast.NotEnoughData, FatLossAnalytics.computePaceForecast(entries, cycleNoStart, today))
    }

    @Test
    fun `boundary - future weight entries beyond today are excluded`() {
        val today = LocalDate.of(2026, 10, 10)
        val cycle = Cycle(
            id = 1L,
            name = "Cut",
            startDate = LocalDate.of(2026, 10, 1),
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 85.0,
            targetWeightKg = 80.0
        )
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 1), weightKg = 85.0, updatedAtMillis = 1L),
            WeightEntry(date = LocalDate.of(2026, 10, 10), weightKg = 84.0, updatedAtMillis = 2L),
            WeightEntry(date = LocalDate.of(2026, 10, 20), weightKg = 79.0, updatedAtMillis = 3L) // future!
        )

        // Evaluating at Oct 10 must ignore Oct 20 entry
        val forecast = FatLossAnalytics.computePaceForecast(entries, cycle, today)
        assertTrue(forecast is PaceForecast.Projected)
        // If Oct 20 had been evaluated, it would have returned GoalReached (79.0 <= 80.0)
        assertFalse(forecast is PaceForecast.GoalReached)
    }

    // =========================================================================
    // Issue #588: 3-Tier Velocity Resolution Hierarchy Scenarios 1–4
    // =========================================================================

    @Test
    fun `scenario 1 - early cycle water drop selects anchor7 matching 7-day pace chip`() {
        // Given a fat loss cycle starting on 2026-09-28 with target weight 67.0 kg
        val cycle = Cycle(
            id = 101L,
            name = "Early Cut",
            startDate = LocalDate.of(2026, 9, 28),
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 77.8,
            targetWeightKg = 67.0
        )
        // And weight entries:
        // - 2026-09-28: 77.8 kg (starting weigh-in)
        // - 2026-09-29: 75.8 kg (initial 2.0 kg water loss)
        // - 2026-10-06: 75.0 kg (current weigh-in)
        val today = LocalDate.of(2026, 10, 6)
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 9, 28), weightKg = 77.8, updatedAtMillis = 1L),
            WeightEntry(date = LocalDate.of(2026, 9, 29), weightKg = 75.8, updatedAtMillis = 2L),
            WeightEntry(date = today, weightKg = 75.0, updatedAtMillis = 3L)
        )

        // When computePaceForecast is evaluated on 2026-10-06
        val pace14 = FatLossAnalytics.compute14DayPace(entries, cycle, today)
        val pace7 = FatLossAnalytics.compute7DayPace(entries, cycle, today)
        val forecast = FatLossAnalytics.computePaceForecast(entries, cycle, today)

        // Then:
        // - compute14DayPace returns null ("Not enough data yet")
        assertNull(pace14)
        // - compute7DayPace compares Today 7D avg [Sep 30, Oct 6] (75.0 kg) vs Last Week 7D avg [Sep 23, Sep 29] ((77.8 + 75.8)/2 = 76.8 kg) -> -1.8 kg/wk
        assertNotNull(pace7)
        assertEquals(-1.8, pace7!!.rateKgPerWeek, 1e-6)
        assertEquals(1.8, pace7.deficitVelocityKgPerWeek, 1e-6)
        // - The forecast uses Tier 2 (7D smoothed pace V_active = 1.8 kg/wk)
        // - Remaining = 75.0 - 67.0 = 8.0 kg -> weeks = 8.0 / 1.8 = 4.444444 weeks (31 days -> 2026-11-06)
        assertTrue(forecast is PaceForecast.Projected)
        val projected = forecast as PaceForecast.Projected
        assertEquals(8.0 / 1.8, projected.weeks, 1e-6)
        assertEquals(LocalDate.of(2026, 11, 6), projected.targetDate)
        // - displayText is "Estimated: 4.4 weeks"
        assertEquals("Estimated: 4.4 weeks", projected.displayText)
    }

    @Test
    fun `scenario 2 - mature cycle with 14-day priority selects anchor14 over anchor7`() {
        // Given a fat loss cycle with target weight 74.0 kg and weight entries:
        // - 2026-09-15: 80.0 kg
        // - 2026-09-22: 79.0 kg (14-day anchor, Δdays = 14)
        // - 2026-09-29: 78.2 kg (7-day anchor, Δdays = 7)
        // - 2026-10-06: 78.0 kg (current weigh-in)
        val today = LocalDate.of(2026, 10, 6)
        val cycle = Cycle(
            id = 102L,
            name = "Mature Cut",
            startDate = LocalDate.of(2026, 9, 15),
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 80.0,
            targetWeightKg = 74.0
        )
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 9, 15), weightKg = 80.0, updatedAtMillis = 1L),
            WeightEntry(date = LocalDate.of(2026, 9, 22), weightKg = 79.0, updatedAtMillis = 2L),
            WeightEntry(date = LocalDate.of(2026, 9, 29), weightKg = 78.2, updatedAtMillis = 3L),
            WeightEntry(date = today, weightKg = 78.0, updatedAtMillis = 4L)
        )

        // When computePaceForecast is evaluated on 2026-10-06
        val pace14 = FatLossAnalytics.compute14DayPace(entries, cycle, today)
        val pace7 = FatLossAnalytics.compute7DayPace(entries, cycle, today)
        val forecast = FatLossAnalytics.computePaceForecast(entries, cycle, today)

        // Then:
        // - The forecast selects anchor14 (V_14d = 0.5 kg/wk) rather than anchor7 (V_7d = 0.2 kg/wk)
        assertNotNull(pace14)
        assertEquals(-0.5, pace14!!.rateKgPerWeek, 1e-6)
        assertEquals(0.5, pace14.deficitVelocityKgPerWeek, 1e-6)

        assertNotNull(pace7)
        assertEquals(-0.2, pace7!!.rateKgPerWeek, 1e-6)
        assertEquals(0.2, pace7.deficitVelocityKgPerWeek, 1e-6)

        assertTrue(forecast is PaceForecast.Projected)
        val projected = forecast as PaceForecast.Projected
        assertEquals(8.0, projected.weeks, 1e-6)
        assertEquals(LocalDate.of(2026, 12, 1), projected.targetDate)
        assertEquals("Estimated: 8.0 weeks", projected.displayText)
    }

    @Test
    fun `scenario 3 - tier 2 boundary rate stagnation returns Stalled`() {
        // Given a fat loss cycle on day 8 with anchor14 == null and 7-day rate R_7d >= 0.0 (V_7d <= 0.0, rounded to 0.1)
        val startDate = LocalDate.of(2026, 10, 1)
        val today = LocalDate.of(2026, 10, 9)
        val cycle = Cycle(
            id = 103L,
            name = "Stalled Cut",
            startDate = startDate,
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 85.0,
            targetWeightKg = 80.0
        )
        val entries = listOf(
            WeightEntry(date = startDate, weightKg = 85.0, updatedAtMillis = 1L),
            WeightEntry(date = today.minusDays(7), weightKg = 84.8, updatedAtMillis = 2L),
            WeightEntry(date = today, weightKg = 85.0, updatedAtMillis = 3L)
        )

        assertNull(FatLossAnalytics.compute14DayPace(entries, cycle, today))

        // When computePaceForecast is evaluated
        val forecast = FatLossAnalytics.computePaceForecast(entries, cycle, today)

        // Then the engine returns PaceForecast.Stalled
        assertEquals(PaceForecast.Stalled, forecast)
    }

    @Test
    fun `scenario 4 - tier 2 boundary 52-week cap with shallow deficit`() {
        // Given a fat loss cycle on day 8 with anchor14 == null and an extremely shallow deficit (V_7d = 0.05 kg/wk)
        // with 10.0 kg remaining (rawWeeks = 100.0 with 1-decimal rounded velocity 0.1 kg/wk)
        val startDate = LocalDate.of(2026, 10, 1)
        val today = LocalDate.of(2026, 10, 9)
        val cycle = Cycle(
            id = 104L,
            name = "Slow Cut Tier 2",
            startDate = startDate,
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 90.0,
            targetWeightKg = 80.0
        )
        val entries = listOf(
            WeightEntry(date = startDate, weightKg = 90.05, updatedAtMillis = 1L),
            WeightEntry(date = today.minusDays(7), weightKg = 90.05, updatedAtMillis = 2L),
            WeightEntry(date = today, weightKg = 90.00, updatedAtMillis = 3L)
        )

        assertNull(FatLossAnalytics.compute14DayPace(entries, cycle, today))

        // When computePaceForecast is evaluated
        val forecast = FatLossAnalytics.computePaceForecast(entries, cycle, today)

        // Then the engine returns PaceForecast.Projected(weeks = 52.0, targetDate = null, rawWeeks = 100.0)
        assertNotNull(forecast)
        assertTrue(forecast is PaceForecast.Projected)
        val projected = forecast as PaceForecast.Projected
        assertEquals(52.0, projected.weeks, 1e-6)
        assertNull(projected.targetDate)
        assertEquals(100.0, projected.rawWeeks, 1e-6)
        // And isCapped is true and displayText is "Estimated: > 1 year"
        assertTrue(projected.isCapped)
        assertEquals("Estimated: > 1 year", projected.displayText)
    }

    // =========================================================================
    // Issue #590: 7-Day Average Weight for Cycle Progress and Forecast Estimation
    // =========================================================================

    @Test
    fun `issue 590 - scenario 1 - daily water spike smoothing synthetic reproduction fixture`() {
        // Given a fat loss cycle starting on 2026-09-28 with target weight 67.0 kg
        val startDate = LocalDate.of(2026, 9, 28)
        val today = LocalDate.of(2026, 10, 7)
        val cycle = Cycle(
            id = 5901L,
            name = "Cut Cycle",
            startDate = startDate,
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 77.8,
            targetWeightKg = 67.0
        )
        // And weight entries:
        // - 2026-09-28: 77.8 kg (starting weigh-in, anchor)
        // - 2026-10-01 to 2026-10-06 (6 days): daily weigh-ins at 75.0 kg
        // - 2026-10-07: daily weigh-in spike at 76.5 kg (+1.5 kg water jump)
        val entries = mutableListOf(
            WeightEntry(date = startDate, weightKg = 77.8, updatedAtMillis = 1L)
        )
        for (day in 1..6) {
            entries.add(
                WeightEntry(date = LocalDate.of(2026, 10, day), weightKg = 75.0, updatedAtMillis = (day + 1).toLong())
            )
        }
        entries.add(
            WeightEntry(date = today, weightKg = 76.5, updatedAtMillis = 8L)
        )

        // When computeCurrent7DayAverageWeight and computePaceForecast are evaluated on 2026-10-07
        val avg7d = FatLossAnalytics.computeCurrent7DayAverageWeight(entries, cycle, today)
        val forecast = FatLossAnalytics.computePaceForecast(entries, cycle, today)

        // Then:
        // - Span days = 9 (>= 7, passing the sampling guard)
        val oldest = entries.first()
        val newest = entries.last()
        val spanDays = java.time.temporal.ChronoUnit.DAYS.between(oldest.date, newest.date)
        assertEquals(9L, spanDays)

        // - The 7-day average weight is (6 * 75.0 + 76.5) / 7 = 526.5 / 7 ≈ 75.214 kg (± 1e-4)
        assertNotNull(avg7d)
        assertEquals(526.5 / 7.0, avg7d!!, 1e-4)

        // - V_active uses 7-day smoothed deficit velocity: 77.8 - (526.5 / 7.0) = 2.5857 kg/wk, remainingKg = 8.214 kg, and rawWeeks ≈ 3.18 weeks
        // - rawWeeks is strictly less than the unmitigated raw baseline ((76.5 - 67.0) / 1.011 ≈ 9.40 weeks)
        assertTrue(forecast is PaceForecast.Projected)
        val projected = forecast as PaceForecast.Projected
        val expectedVActive = 77.8 - (526.5 / 7.0)         // ≈ 2.585714...
        val expectedRemaining = (526.5 / 7.0) - 67.0       // ≈ 8.2142857...
        val expectedRawWeeks = expectedRemaining / expectedVActive // ≈ 3.1768...
        assertEquals(expectedRawWeeks, projected.rawWeeks, 0.05)
        assertEquals(3.18, projected.weeks, 0.05)

        val unmitigatedRawWeeks = (76.5 - 67.0) / (((77.8 - 76.5) / 9.0) * 7.0)
        assertTrue("rawWeeks must be strictly less than unmitigated raw baseline", projected.rawWeeks < unmitigatedRawWeeks)
    }

    @Test
    fun `issue 590 - scenario 2 - cold start on day 1 and day 2`() {
        // Given a new cycle starting on 2026-10-01 with initial entry 80.0 kg on 2026-10-01
        val startDate = LocalDate.of(2026, 10, 1)
        val entryDay1 = WeightEntry(date = startDate, weightKg = 80.0, updatedAtMillis = 1L)
        val entries = mutableListOf(entryDay1)

        // When computeCurrent7DayAverageWeight is evaluated on 2026-10-01
        val avgDay1 = FatLossAnalytics.computeCurrent7DayAverageWeight(entries, startDate, startDate)

        // Then returns 80.0 kg (N = 1)
        assertNotNull(avgDay1)
        assertEquals(80.0, avgDay1!!, 1e-6)

        // When an entry 79.0 kg is added on 2026-10-02
        val day2 = LocalDate.of(2026, 10, 2)
        entries.add(WeightEntry(date = day2, weightKg = 79.0, updatedAtMillis = 2L))
        val avgDay2 = FatLossAnalytics.computeCurrent7DayAverageWeight(entries, startDate, day2)

        // Then returns 79.5 kg ((80.0 + 79.0) / 2, N = 2)
        assertNotNull(avgDay2)
        assertEquals(79.5, avgDay2!!, 1e-6)
    }

    @Test
    fun `issue 590 - scenario 3 - logging inactivity 7-day window gap fallback`() {
        // Given a cycle starting on 2026-09-01 with weigh-ins on 2026-09-01 (80.0 kg) and 2026-09-02 (79.8 kg)
        // And no weigh-ins between 2026-09-03 and 2026-09-15
        val startDate = LocalDate.of(2026, 9, 1)
        val entries = listOf(
            WeightEntry(date = startDate, weightKg = 80.0, updatedAtMillis = 1L),
            WeightEntry(date = LocalDate.of(2026, 9, 2), weightKg = 79.8, updatedAtMillis = 2L)
        )
        val referenceDate = LocalDate.of(2026, 9, 15)

        // When computeCurrent7DayAverageWeight is evaluated on 2026-09-15 (window [2026-09-09, 2026-09-15] is empty)
        val avg = FatLossAnalytics.computeCurrent7DayAverageWeight(entries, startDate, referenceDate)

        // Then returns 79.8 kg (falls back to latest entry within cycle)
        assertNotNull(avg)
        assertEquals(79.8, avg!!, 1e-6)
    }

    @Test
    fun `issue 590 - scenario 5 - soft deletions and pre-cycle entries ignored`() {
        // Given an entry on 2026-10-03 marked soft-deleted (deletedAtMillis != null) and an entry prior to cycleStartDate
        val startDate = LocalDate.of(2026, 10, 1)
        val referenceDate = LocalDate.of(2026, 10, 5)
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 9, 25), weightKg = 90.0, updatedAtMillis = 1L), // Pre-cycle
            WeightEntry(date = LocalDate.of(2026, 10, 1), weightKg = 80.0, updatedAtMillis = 2L),
            WeightEntry(date = LocalDate.of(2026, 10, 3), weightKg = 70.0, updatedAtMillis = 3L, deletedAtMillis = 123456L), // Soft-deleted
            WeightEntry(date = LocalDate.of(2026, 10, 5), weightKg = 78.0, updatedAtMillis = 4L),
            WeightEntry(date = LocalDate.of(2026, 10, 10), weightKg = 76.0, updatedAtMillis = 5L) // Future entry
        )

        // When computeCurrent7DayAverageWeight is evaluated
        val avg = FatLossAnalytics.computeCurrent7DayAverageWeight(entries, startDate, referenceDate)

        // Then both pre-cycle, soft-deleted, and future entries are completely excluded from the 7-day average calculation
        // Window [2026-09-29, 2026-10-05] only includes 2026-10-01 (80.0) and 2026-10-05 (78.0)
        assertNotNull(avg)
        assertEquals(79.0, avg!!, 1e-6)
    }

    @Test
    fun `issue 590 - scenario 6 - goal reached gating on 7-day average`() {
        // Given a target weight of 67.0 kg, an anchor entry on 2026-09-30 at 67.5 kg,
        // six daily entries at 67.5 kg, and a newest entry on day 7 at 66.8 kg
        // (7-day window [10-01, 10-07] average = (6 * 67.5 + 66.8) / 7 = 67.4 kg > 67.0 kg)
        val startDate = LocalDate.of(2026, 9, 30)
        val day7 = LocalDate.of(2026, 10, 7)
        val cycle = Cycle(
            id = 5906L,
            name = "Cut Gating",
            startDate = startDate,
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 70.0,
            targetWeightKg = 67.0
        )
        val entries = mutableListOf<WeightEntry>(
            WeightEntry(date = startDate, weightKg = 67.5, updatedAtMillis = 0L)
        )
        for (day in 1..6) {
            entries.add(
                WeightEntry(date = LocalDate.of(2026, 10, day), weightKg = 67.5, updatedAtMillis = day.toLong())
            )
        }
        entries.add(
            WeightEntry(date = day7, weightKg = 66.8, updatedAtMillis = 7L)
        )

        val avg7d = FatLossAnalytics.computeCurrent7DayAverageWeight(entries, cycle, day7)
        assertNotNull(avg7d)
        assertEquals(67.4, avg7d!!, 1e-4)

        // When computePaceForecast is evaluated on day 7
        val forecastDay7 = FatLossAnalytics.computePaceForecast(entries, cycle, day7)

        // Then the forecast does NOT return GoalReached (since 7-day average 67.4 kg > 67.0 kg)
        assertFalse("Forecast must not be GoalReached while 7-day average > target", forecastDay7 is PaceForecast.GoalReached)
        assertTrue("Forecast should be Projected when velocity > 0 and 7d avg > target", forecastDay7 is PaceForecast.Projected)

        // When subsequent weigh-ins bring the 7-day average to <= 67.0 kg
        val matureEntries = (8..14).map { day ->
            WeightEntry(date = LocalDate.of(2026, 10, day), weightKg = 66.8, updatedAtMillis = day.toLong())
        }
        val allEntries = entries + matureEntries

        val avg7dDay14 = FatLossAnalytics.computeCurrent7DayAverageWeight(allEntries, cycle, LocalDate.of(2026, 10, 14))
        assertNotNull(avg7dDay14)
        assertTrue("7-day average must be <= 67.0 kg", avg7dDay14!! <= 67.0)

        // Then computePaceForecast returns PaceForecast.GoalReached
        val forecastDay14 = FatLossAnalytics.computePaceForecast(allEntries, cycle, LocalDate.of(2026, 10, 14))
        assertEquals(PaceForecast.GoalReached, forecastDay14)
    }

    // =========================================================================
    // Issue #592: Weight Progression Hero Redesign & Pace Analytics (Scenarios 2–15)
    // =========================================================================

    @Test
    fun `issue 592 - scenario 2 - consecutive daily weight drop and drop streak`() {
        Locale.setDefault(Locale.US)
        val cycleStartDate = LocalDate.of(2026, 10, 1)
        val referenceDate = LocalDate.of(2026, 10, 7)
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 4), weightKg = 76.8, updatedAtMillis = 1L),
            WeightEntry(date = LocalDate.of(2026, 10, 5), weightKg = 76.5, updatedAtMillis = 2L),
            WeightEntry(date = LocalDate.of(2026, 10, 6), weightKg = 76.2, updatedAtMillis = 3L),
            WeightEntry(date = LocalDate.of(2026, 10, 7), weightKg = 76.0, updatedAtMillis = 4L)
        )

        val delta = FatLossAnalytics.computeDayOverDayDelta(entries, cycleStartDate, referenceDate)
        assertNotNull(delta)
        assertEquals(-0.2, delta!!.deltaKg, 1e-4)
        assertTrue(delta.isConsecutive)

        val streak = FatLossAnalytics.computeWeightDecreasingStreak(entries, cycleStartDate, referenceDate)
        assertEquals(3, streak)

        val subtitle = FatLossAnalytics.formatCurrentWeightSubtitle(delta, "kg", referenceDate)
        assertEquals("▼ -0.2 kg vs yesterday", subtitle)
    }

    @Test
    fun `issue 592 - scenario 3 - weight gain resets decreasing streak`() {
        Locale.setDefault(Locale.US)
        val cycleStartDate = LocalDate.of(2026, 10, 1)
        val referenceDate = LocalDate.of(2026, 10, 7)
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 6), weightKg = 75.0, updatedAtMillis = 1L),
            WeightEntry(date = LocalDate.of(2026, 10, 7), weightKg = 76.5, updatedAtMillis = 2L)
        )

        val delta = FatLossAnalytics.computeDayOverDayDelta(entries, cycleStartDate, referenceDate)
        assertNotNull(delta)
        assertEquals(1.5, delta!!.deltaKg, 1e-4)
        assertTrue(delta.isConsecutive)

        val streak = FatLossAnalytics.computeWeightDecreasingStreak(entries, cycleStartDate, referenceDate)
        assertEquals(0, streak)

        val subtitle = FatLossAnalytics.formatCurrentWeightSubtitle(delta, "kg", referenceDate)
        assertEquals("▲ +1.5 kg vs yesterday", subtitle)
    }

    @Test
    fun `issue 592 - scenario 4 - non-consecutive weigh-in logging gap`() {
        Locale.setDefault(Locale.US)
        val cycleStartDate = LocalDate.of(2026, 10, 1)
        val referenceDate = LocalDate.of(2026, 10, 7)
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 3), weightKg = 76.6, updatedAtMillis = 1L),
            WeightEntry(date = LocalDate.of(2026, 10, 7), weightKg = 76.0, updatedAtMillis = 2L)
        )

        val delta = FatLossAnalytics.computeDayOverDayDelta(entries, cycleStartDate, referenceDate)
        assertNotNull(delta)
        assertEquals(-0.6, delta!!.deltaKg, 1e-4)
        assertFalse(delta.isConsecutive)

        val streak = FatLossAnalytics.computeWeightDecreasingStreak(entries, cycleStartDate, referenceDate)
        assertEquals(0, streak)

        val subtitle = FatLossAnalytics.formatCurrentWeightSubtitle(delta, "kg", referenceDate)
        assertEquals("▼ -0.6 kg vs 3 Oct", subtitle)
    }

    @Test
    fun `issue 592 - scenario 5 - stale weigh-in date preservation`() {
        Locale.setDefault(Locale.US)
        val cycleStartDate = LocalDate.of(2026, 10, 1)
        val referenceDate = LocalDate.of(2026, 10, 7)
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 4), weightKg = 76.5, updatedAtMillis = 1L),
            WeightEntry(date = LocalDate.of(2026, 10, 5), weightKg = 76.2, updatedAtMillis = 2L)
        )

        val delta = FatLossAnalytics.computeDayOverDayDelta(entries, cycleStartDate, referenceDate)
        assertNotNull(delta)
        assertEquals(-0.3, delta!!.deltaKg, 1e-4)

        val subtitle = FatLossAnalytics.formatCurrentWeightSubtitle(delta, "kg", referenceDate)
        assertEquals("5 Oct · ▼ -0.3 kg vs 4 Oct", subtitle)
    }

    @Test
    fun `issue 592 - scenario 6 - neutral delta within noise deadband`() {
        Locale.setDefault(Locale.US)
        val cycleStartDate = LocalDate.of(2026, 10, 1)
        val referenceDate = LocalDate.of(2026, 10, 7)
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 6), weightKg = 76.02, updatedAtMillis = 1L),
            WeightEntry(date = LocalDate.of(2026, 10, 7), weightKg = 76.00, updatedAtMillis = 2L)
        )

        val streak = FatLossAnalytics.computeWeightDecreasingStreak(entries, cycleStartDate, referenceDate)
        assertEquals(0, streak)

        val delta = FatLossAnalytics.computeDayOverDayDelta(entries, cycleStartDate, referenceDate)
        val subtitle = FatLossAnalytics.formatCurrentWeightSubtitle(delta, "kg", referenceDate)
        assertEquals("0.0 kg vs yesterday", subtitle)
    }

    @Test
    fun `issue 592 - scenario 13 - stale drop streak reset`() {
        Locale.setDefault(Locale.US)
        val cycleStartDate = LocalDate.of(2026, 10, 1)
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 3), weightKg = 76.8, updatedAtMillis = 1L),
            WeightEntry(date = LocalDate.of(2026, 10, 4), weightKg = 76.5, updatedAtMillis = 2L),
            WeightEntry(date = LocalDate.of(2026, 10, 5), weightKg = 76.2, updatedAtMillis = 3L)
        )

        // Evaluated on 2026-10-07: stale because latest entry (10-05) is older than yesterday (10-06)
        val streakOct7 = FatLossAnalytics.computeWeightDecreasingStreak(entries, cycleStartDate, LocalDate.of(2026, 10, 7))
        assertEquals(0, streakOct7)

        // Evaluated on 2026-10-06: active because latest entry (10-05) is yesterday relative to 10-06
        val streakOct6 = FatLossAnalytics.computeWeightDecreasingStreak(entries, cycleStartDate, LocalDate.of(2026, 10, 6))
        assertEquals(2, streakOct6)
    }

    @Test
    fun `issue 592 - scenario 15 - 14-day pace anchor window boundary`() {
        val cycleStartDate = LocalDate.of(2026, 10, 1)
        // Daily weigh-ins logged from Oct 1 to Oct 14 (14 entries spanning 13 days)
        val entries14 = (1..14).map { day ->
            WeightEntry(
                date = LocalDate.of(2026, 10, day),
                weightKg = 80.0 - (day * 0.1),
                updatedAtMillis = day.toLong()
            )
        }

        // On Oct 14: cutoff is Oct 14 - 14 = Sep 30, which is pre-cycle -> null anchor
        val paceOct14 = FatLossAnalytics.compute14DayPace(entries14, cycleStartDate, LocalDate.of(2026, 10, 14))
        assertNull("compute14DayPace must return null when anchor 14 days ago is before cycleStartDate", paceOct14)

        // On Oct 15: 15th entry spanning 14 days from Oct 1
        val entries15 = entries14 + WeightEntry(
            date = LocalDate.of(2026, 10, 15),
            weightKg = 78.5,
            updatedAtMillis = 15L
        )
        val paceOct15 = FatLossAnalytics.compute14DayPace(entries15, cycleStartDate, LocalDate.of(2026, 10, 15))
        assertNotNull("compute14DayPace returns PaceRateResult when span >= 14 days", paceOct15)
        assertTrue(paceOct15!!.formatDisplay("kg").endsWith("kg/wk"))
    }

    @Test
    fun `issue 592 - boundary test - drop streak 1 increments streak while pill hidden in UI`() {
        val cycleStartDate = LocalDate.of(2026, 10, 1)
        val referenceDate = LocalDate.of(2026, 10, 7)
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 6), weightKg = 76.5, updatedAtMillis = 1L),
            WeightEntry(date = LocalDate.of(2026, 10, 7), weightKg = 76.2, updatedAtMillis = 2L)
        )

        val streak = FatLossAnalytics.computeWeightDecreasingStreak(entries, cycleStartDate, referenceDate)
        assertEquals(1, streak)
        // In UI, streak pill condition requires dropStreakDays >= 2, so streak == 1 is correctly hidden
        assertFalse(streak >= 2)
    }

    // =========================================================================
    // Issue #596: 7-Day Pace Targets for Daily Expected Weight & Tomorrow Target
    // =========================================================================

    // =========================================================================
    // Issue #598: Display Last Week Baseline Weights in 7-Day Pace Targets
    // =========================================================================

    // =========================================================================
    // Issue #602: Responsive Weight Progression Hero & Monotonic Cycle Pace Targets
    // =========================================================================

    @Test
    fun `issue 602 - rolling weight hero computes 4 windows and weekly deltas`() {
        val cycleStartDate = LocalDate.of(2026, 9, 28)
        val t = LocalDate.of(2026, 10, 14) // Day 16
        // Today 7D: [Oct 8, Oct 14]
        // Last Week 7D: [Oct 1, Oct 7]
        // Today 14D: [Oct 1, Oct 14]
        // Last Week 14D: [Sep 24, Oct 7] -> in-cycle entries are from [Sep 28, Oct 7]
        val entries = (0..16).map { offset ->
            val date = cycleStartDate.plusDays(offset.toLong())
            WeightEntry(date = date, weightKg = 80.0 - offset * 0.1, updatedAtMillis = offset.toLong())
        }

        val hero = FatLossAnalytics.computeRollingWeightHero(entries, cycleStartDate, t)
        assertNotNull(hero.today7dAvgKg)
        assertNotNull(hero.lastWeek7dAvgKg)
        assertNotNull(hero.today14dAvgKg)
        assertNotNull(hero.delta7dKg)
        assertNotNull(hero.delta14dKg)
        assertEquals(14, hero.loggedDaysCount14d)

        // Monotonic decline: weekly deltas must be negative (weight loss)
        assertTrue(hero.delta7dKg!! < 0.0)
        assertTrue(hero.delta14dKg!! < 0.0)
    }

    // =========================================================================
    // Issue #600: 3-Pillar Current Weight Row & Same-Weekday Pace Comparisons
    // =========================================================================

    @Test
    fun `issue 600 - scenario 1 - cycle day 1 start progressive average`() {
        Locale.setDefault(Locale.US)
        val today = LocalDate.of(2026, 10, 13) // Tuesday
        val cycleStartDate = today
        val entries = listOf(
            WeightEntry(date = today, weightKg = 77.8, updatedAtMillis = 1L)
        )

        // computeProgressiveAverage on day 1
        val progAvg = FatLossAnalytics.computeProgressiveAverage(entries, cycleStartDate, today)
        assertNotNull(progAvg)
        assertEquals(77.8, progAvg!!.averageKg, 1e-4)
        assertEquals(1, progAvg.windowSpanDays)
        assertEquals(1, progAvg.loggedDaysCount)
    }

    @Test
    fun `issue 600 - scenario 2 - young cycle day 5 sparse check-ins`() {
        val cycleStartDate = LocalDate.of(2026, 10, 1)
        val today = LocalDate.of(2026, 10, 5) // Day 5
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 1), weightKg = 78.0, updatedAtMillis = 1L),
            WeightEntry(date = LocalDate.of(2026, 10, 3), weightKg = 77.5, updatedAtMillis = 2L),
            WeightEntry(date = today, weightKg = 77.0, updatedAtMillis = 3L)
        )

        val progAvg = FatLossAnalytics.computeProgressiveAverage(entries, cycleStartDate, today)
        assertNotNull(progAvg)
        assertEquals(77.5, progAvg!!.averageKg, 1e-4)
        assertEquals(5, progAvg.windowSpanDays)
        assertEquals(3, progAvg.loggedDaysCount)
    }

    @Test
    fun `issue 600 - scenario 3 - mature cycle day 21 plus with gaps`() {
        val cycleStartDate = LocalDate.of(2026, 9, 20)
        val t = LocalDate.of(2026, 10, 15) // Day 26
        // Within [t - 13d, t] = [2026-10-02, 2026-10-15], provide 9 entries
        val windowEntries = listOf(2, 3, 5, 6, 8, 9, 11, 13, 15).map { day ->
            WeightEntry(date = LocalDate.of(2026, 10, day), weightKg = 75.0, updatedAtMillis = day.toLong())
        }
        // Also provide an earlier entry in cycle
        val allEntries = listOf(
            WeightEntry(date = LocalDate.of(2026, 9, 21), weightKg = 77.0, updatedAtMillis = 100L)
        ) + windowEntries

        val progAvg = FatLossAnalytics.computeProgressiveAverage(allEntries, cycleStartDate, t)
        assertNotNull(progAvg)
        assertEquals(14, progAvg!!.windowSpanDays)
        assertEquals(9, progAvg.loggedDaysCount)
        assertEquals(75.0, progAvg.averageKg, 1e-4)
    }

    @Test
    fun `issue 600 - scenario 4 - pre-cycle entries exclusion`() {
        val cycleStartDate = LocalDate.of(2026, 10, 1)
        val today = LocalDate.of(2026, 10, 5)
        val preCycleEntries = listOf(
            WeightEntry(date = LocalDate.of(2026, 9, 25), weightKg = 82.0, updatedAtMillis = 1L),
            WeightEntry(date = LocalDate.of(2026, 9, 30), weightKg = 81.0, updatedAtMillis = 2L)
        )
        val inCycleEntries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 1), weightKg = 80.0, updatedAtMillis = 3L),
            WeightEntry(date = today, weightKg = 79.0, updatedAtMillis = 4L)
        )
        val allEntries = preCycleEntries + inCycleEntries

        val progAvg = FatLossAnalytics.computeProgressiveAverage(allEntries, cycleStartDate, today)
        assertNotNull(progAvg)
        assertEquals(5, progAvg!!.windowSpanDays)
        assertEquals(2, progAvg.loggedDaysCount)
        assertEquals(79.5, progAvg.averageKg, 1e-4)
    }

    // =========================================================================
    // Issue #604: Same-Day Raw Weight Trio in Weight Progression Card
    // =========================================================================

    @Test
    fun `issue 604 - scenario 1 - full same-day trio present`() {
        val cycleStartDate = LocalDate.of(2026, 9, 1)
        val referenceDate = LocalDate.of(2026, 10, 15) // Thursday
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 1), weightKg = 76.5, updatedAtMillis = 1L), // t-14d
            WeightEntry(date = LocalDate.of(2026, 10, 8), weightKg = 75.8, updatedAtMillis = 2L), // t-7d
            WeightEntry(date = LocalDate.of(2026, 10, 15), weightKg = 75.0, updatedAtMillis = 3L) // t
        )

        val trio = FatLossAnalytics.computeSameDayWeightTrio(entries, cycleStartDate, referenceDate)
        assertEquals(75.0, trio.currentDailyWeightKg)
        assertEquals(75.8, trio.lastWeekSameDayWeightKg)
        assertEquals(-0.8, trio.deltaCurrentVsLastWeekSameDayKg)
        assertEquals(76.5, trio.twoWeeksAgoSameDayWeightKg)
        assertEquals(-1.5, trio.deltaCurrentVsTwoWeeksAgoSameDayKg)
    }

    @Test
    fun `issue 604 - scenario 2 - unlogged anchor t evaluates to null deltas`() {
        val cycleStartDate = LocalDate.of(2026, 9, 1)
        val referenceDate = LocalDate.of(2026, 10, 15)
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 1), weightKg = 76.5, updatedAtMillis = 1L),
            WeightEntry(date = LocalDate.of(2026, 10, 8), weightKg = 75.8, updatedAtMillis = 2L)
        )

        val trio = FatLossAnalytics.computeSameDayWeightTrio(entries, cycleStartDate, referenceDate)
        assertNull(trio.currentDailyWeightKg)
        assertEquals(75.8, trio.lastWeekSameDayWeightKg)
        assertNull(trio.deltaCurrentVsLastWeekSameDayKg)
        assertEquals(76.5, trio.twoWeeksAgoSameDayWeightKg)
        assertNull(trio.deltaCurrentVsTwoWeeksAgoSameDayKg)
    }

    @Test
    fun `issue 604 - scenario 3 - missing t minus 7d resolves to null delta`() {
        val cycleStartDate = LocalDate.of(2026, 9, 1)
        val referenceDate = LocalDate.of(2026, 10, 15)
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 1), weightKg = 76.5, updatedAtMillis = 1L),
            WeightEntry(date = LocalDate.of(2026, 10, 15), weightKg = 75.0, updatedAtMillis = 3L)
        )

        val trio = FatLossAnalytics.computeSameDayWeightTrio(entries, cycleStartDate, referenceDate)
        assertEquals(75.0, trio.currentDailyWeightKg)
        assertNull(trio.lastWeekSameDayWeightKg)
        assertNull(trio.deltaCurrentVsLastWeekSameDayKg)
        assertEquals(76.5, trio.twoWeeksAgoSameDayWeightKg)
        assertEquals(-1.5, trio.deltaCurrentVsTwoWeeksAgoSameDayKg)
    }

    @Test
    fun `issue 604 - scenario 4 - missing t minus 14d resolves to null delta`() {
        val cycleStartDate = LocalDate.of(2026, 9, 1)
        val referenceDate = LocalDate.of(2026, 10, 15)
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 8), weightKg = 75.8, updatedAtMillis = 2L),
            WeightEntry(date = LocalDate.of(2026, 10, 15), weightKg = 75.0, updatedAtMillis = 3L)
        )

        val trio = FatLossAnalytics.computeSameDayWeightTrio(entries, cycleStartDate, referenceDate)
        assertEquals(75.0, trio.currentDailyWeightKg)
        assertEquals(75.8, trio.lastWeekSameDayWeightKg)
        assertEquals(-0.8, trio.deltaCurrentVsLastWeekSameDayKg)
        assertNull(trio.twoWeeksAgoSameDayWeightKg)
        assertNull(trio.deltaCurrentVsTwoWeeksAgoSameDayKg)
    }

    @Test
    fun `issue 604 - scenario 5 - pre-cycle entries excluded`() {
        val cycleStartDate = LocalDate.of(2026, 10, 5)
        val referenceDate = LocalDate.of(2026, 10, 15)
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 1), weightKg = 77.0, updatedAtMillis = 1L), // Before cycleStartDate
            WeightEntry(date = LocalDate.of(2026, 10, 8), weightKg = 75.8, updatedAtMillis = 2L),
            WeightEntry(date = LocalDate.of(2026, 10, 15), weightKg = 75.0, updatedAtMillis = 3L)
        )

        val trio = FatLossAnalytics.computeSameDayWeightTrio(entries, cycleStartDate, referenceDate)
        assertEquals(75.0, trio.currentDailyWeightKg)
        assertEquals(75.8, trio.lastWeekSameDayWeightKg)
        assertEquals(-0.8, trio.deltaCurrentVsLastWeekSameDayKg)
        assertNull(trio.twoWeeksAgoSameDayWeightKg)
        assertNull(trio.deltaCurrentVsTwoWeeksAgoSameDayKg)
    }

    @Test
    fun `issue 604 - scenario 6 - soft-deleted and future entries excluded`() {
        val cycleStartDate = LocalDate.of(2026, 9, 1)
        val referenceDate = LocalDate.of(2026, 10, 15)
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 1), weightKg = 76.5, updatedAtMillis = 1L),
            WeightEntry(date = LocalDate.of(2026, 10, 8), weightKg = 75.8, deletedAtMillis = 9999L, updatedAtMillis = 2L), // Soft-deleted
            WeightEntry(date = LocalDate.of(2026, 10, 15), weightKg = 75.0, updatedAtMillis = 3L),
            WeightEntry(date = LocalDate.of(2026, 10, 16), weightKg = 74.0, updatedAtMillis = 4L) // Future
        )

        val trio = FatLossAnalytics.computeSameDayWeightTrio(entries, cycleStartDate, referenceDate)
        assertEquals(75.0, trio.currentDailyWeightKg)
        assertNull(trio.lastWeekSameDayWeightKg)
        assertNull(trio.deltaCurrentVsLastWeekSameDayKg)
        assertEquals(76.5, trio.twoWeeksAgoSameDayWeightKg)
        assertEquals(-1.5, trio.deltaCurrentVsTwoWeeksAgoSameDayKg)
    }

    @Test
    fun `issue 604 - scenario 7 - cycle overload delegates to cycle startDate`() {
        val cycle = Cycle(
            id = 1L,
            name = "Cut",
            startDate = LocalDate.of(2026, 9, 1),
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 80.0,
            targetWeightKg = 72.0
        )
        val referenceDate = LocalDate.of(2026, 10, 15)
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 15), weightKg = 75.0, updatedAtMillis = 1L)
        )

        val trio = FatLossAnalytics.computeSameDayWeightTrio(entries, cycle, referenceDate)
        assertEquals(75.0, trio.currentDailyWeightKg)
    }

    @Test
    fun `issue 604 - scenario 8 - diff1 precision prevents IEEE-754 inaccuracy`() {
        val cycleStartDate = LocalDate.of(2026, 9, 1)
        val referenceDate = LocalDate.of(2026, 10, 15)
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 8), weightKg = 75.2, updatedAtMillis = 1L),
            WeightEntry(date = LocalDate.of(2026, 10, 15), weightKg = 75.3, updatedAtMillis = 2L)
        )

        val trio = FatLossAnalytics.computeSameDayWeightTrio(entries, cycleStartDate, referenceDate)
        assertEquals(0.1, trio.deltaCurrentVsLastWeekSameDayKg)
    }

    @Test
    fun `issue 604 - scenario 9 - display-unit arithmetic consistency invariant`() {
        Locale.setDefault(Locale.US)
        val currentKg = 72.44
        val priorKg = 72.36

        // In lbs: 72.44 kg -> 159.7 lbs; 72.36 kg -> 159.5 lbs => +0.2 lbs
        val deltaLbs = FatLossAnalytics.computeSameDayDisplayDelta(currentKg, priorKg, "lbs")
        assertEquals(0.2, deltaLbs)
        val formattedLbs = FatLossAnalytics.formatSameDayWeightDelta(currentKg, priorKg, "lbs")
        assertEquals("+0.2 lbs", formattedLbs)

        // In kg: 72.44 kg -> 72.4 kg; 72.36 kg -> 72.4 kg => 0.0 kg
        val deltaKg = FatLossAnalytics.computeSameDayDisplayDelta(currentKg, priorKg, "kg")
        assertEquals(0.0, deltaKg)
        val formattedKg = FatLossAnalytics.formatSameDayWeightDelta(currentKg, priorKg, "kg")
        assertEquals("0.0 kg", formattedKg)
    }

    @Test
    fun `issue 604 - scenario 10 - deadband and null delta formatting`() {
        Locale.setDefault(Locale.US)
        assertEquals("0.0 kg", FatLossAnalytics.formatSameDayDisplayDelta(0.0, "kg"))
        assertEquals("0.0 lbs", FatLossAnalytics.formatSameDayDisplayDelta(0.0, "lbs"))
        assertEquals("+0.4 kg", FatLossAnalytics.formatSameDayDisplayDelta(0.4, "kg"))
        assertEquals("-0.5 kg", FatLossAnalytics.formatSameDayDisplayDelta(-0.5, "kg"))
        assertEquals("-1.1 lbs", FatLossAnalytics.formatSameDayDisplayDelta(-1.1, "lbs"))
        assertEquals("—", FatLossAnalytics.formatSameDayDisplayDelta(null, "kg"))
        assertEquals("—", FatLossAnalytics.formatSameDayWeightDelta(null, 75.0, "kg"))
        assertEquals("—", FatLossAnalytics.formatSameDayWeightDelta(75.0, null, "kg"))
    }

    // =========================================================================
    // Feature 001-rolling-weight-pace: Smoothed 7D/14D Pace, Pre-Cycle Continuity & Tiered Forecast
    // =========================================================================

    @Test
    fun `rolling weight pace US1 - computeRollingWeightHero includes pre-cycle entries when in-cycle log exists`() {
        val cycleStartDate = LocalDate.of(2026, 10, 7)
        val referenceDate = LocalDate.of(2026, 10, 22) // Thursday (15 days after Oct 7)

        // Pre-cycle entries in [Oct 2, Oct 6] (falling into [t-20, t-7] = [Oct 2, Oct 15])
        val preCycleEntries = (2..6).map { day ->
            WeightEntry(date = LocalDate.of(2026, 10, day), weightKg = 76.6, updatedAtMillis = day.toLong())
        }
        // In-cycle entries in [Oct 7, Oct 15] at 76.0 kg and [Oct 16, Oct 22] at 75.7 kg
        val week2Entries = (7..15).map { day ->
            WeightEntry(date = LocalDate.of(2026, 10, day), weightKg = 76.0, updatedAtMillis = day.toLong())
        }
        val week3Entries = (16..22).map { day ->
            WeightEntry(date = LocalDate.of(2026, 10, day), weightKg = 75.7, updatedAtMillis = day.toLong())
        }
        val allEntries = preCycleEntries + week2Entries + week3Entries

        // When no in-cycle entries exist, all hero averages must be null
        val emptyInCycleHero = FatLossAnalytics.computeRollingWeightHero(preCycleEntries, cycleStartDate, referenceDate)
        assertNull(emptyInCycleHero.today7dAvgKg)
        assertNull(emptyInCycleHero.lastWeek7dAvgKg)
        assertNull(emptyInCycleHero.today14dAvgKg)
        assertEquals(0, emptyInCycleHero.loggedDaysCount14d)

        // When in-cycle entries exist, pre-cycle entries are included in lookback windows
        val hero = FatLossAnalytics.computeRollingWeightHero(allEntries, cycleStartDate, referenceDate)
        assertEquals(75.7, hero.today7dAvgKg!!, 1e-4)
        assertEquals(76.0, hero.lastWeek7dAvgKg!!, 1e-4)
        assertEquals(-0.3, hero.delta7dKg!!, 1e-4)
        assertEquals(75.85, hero.today14dAvgKg!!, 1e-4)
        assertNotNull(hero.delta14dKg)
        assertEquals(14, hero.loggedDaysCount14d)
    }

    @Test
    fun `rolling weight pace US1 - smoothed 7d and 14d pace resist single-day outlier 14 days ago`() {
        val cycleStartDate = LocalDate.of(2026, 10, 7)
        val t = LocalDate.of(2026, 10, 22) // Thursday

        // Window [t-20, t-14] = [Oct 2, Oct 8]:
        // Suppose Oct 8 had a single-day low dehydration outlier (74.9 kg), while Oct 2..Oct 7 were 76.8 kg
        // Mean of [Oct 2, Oct 8] = (6 * 76.8 + 74.9) / 7 = 535.7 / 7 = 76.52857 kg
        val wTwoWeeksAgo = (2..7).map { day ->
            WeightEntry(date = LocalDate.of(2026, 10, day), weightKg = 76.8, updatedAtMillis = day.toLong())
        } + WeightEntry(date = LocalDate.of(2026, 10, 8), weightKg = 74.9, updatedAtMillis = 8L)

        // Window [t-13, t-7] = [Oct 9, Oct 15]: mean = 76.0 kg
        val wLastWeek = (9..15).map { day ->
            WeightEntry(date = LocalDate.of(2026, 10, day), weightKg = 76.0, updatedAtMillis = day.toLong())
        }

        // Window [t-6, t] = [Oct 16, Oct 22]: mean = 75.7 kg (with Thursday Oct 22 = 74.7 kg)
        val wThisWeek = (16..21).map { day ->
            WeightEntry(date = LocalDate.of(2026, 10, day), weightKg = 75.8666667, updatedAtMillis = day.toLong())
        } + WeightEntry(date = t, weightKg = 74.7, updatedAtMillis = 22L)

        val entries = wTwoWeeksAgo + wLastWeek + wThisWeek

        val hero = FatLossAnalytics.computeRollingWeightHero(entries, cycleStartDate, t)
        val pace7 = FatLossAnalytics.compute7DayPace(entries, cycleStartDate, t, startingWeightKg = 77.8)
        val pace14 = FatLossAnalytics.compute14DayPace(entries, cycleStartDate, t, startingWeightKg = 77.8)

        assertNotNull(pace7)
        assertNotNull(pace14)

        // 7-Day Pace strictly equals Today 7D Avg - Last Week 7D Avg (delta7dKg = -0.3 kg/wk)
        assertEquals(hero.delta7dKg!!, pace7!!.rateKgPerWeek, 1e-4)
        assertEquals(-0.3, pace7.rateKgPerWeek, 1e-3)
        assertEquals("-0.3 kg/wk", pace7.formatDisplay("kg"))

        // 14-Day Pace equals (Today 7D Avg - TwoWeeksAgo 7D Avg) / 2.0 ≈ (75.7 - 76.52857) / 2 = -0.414 kg/wk
        assertEquals((75.7 - (535.7 / 7.0)) / 2.0, pace14!!.rateKgPerWeek, 1e-3)
        assertEquals("-0.4 kg/wk", pace14.formatDisplay("kg"))
    }

    @Test
    fun `rolling weight pace US1 - startingWeightKg fallback when no pre-cycle logs exist in lookback window`() {
        val cycleStartDate = LocalDate.of(2026, 10, 7)
        val t = LocalDate.of(2026, 10, 21) // Exactly 14 days after Oct 7
        // Athlete only started logging on Oct 10 (no entries in [Oct 1, Oct 7]), but cycle has startingWeightKg = 77.8 on Oct 7
        val entries = (10..21).map { day ->
            WeightEntry(date = LocalDate.of(2026, 10, day), weightKg = 76.0, updatedAtMillis = day.toLong())
        }

        val pace14 = FatLossAnalytics.compute14DayPace(
            entries = entries,
            cycleStartDate = cycleStartDate,
            today = t,
            startingWeightKg = 77.8
        )
        assertNotNull("compute14DayPace should fall back to startingWeightKg when cycleStartDate <= cutoffDate", pace14)
        // Current 7D avg = 76.0, anchor = startingWeightKg (77.8) at Oct 7 (14 days elapsed) -> (76.0 - 77.8) / 14 * 7 = -0.9 kg/wk
        assertEquals(-0.9, pace14!!.rateKgPerWeek, 1e-4)
    }

    @Test
    fun `rolling weight pace US2 - computePaceForecast resolves 3-tier smoothed deficit velocity hierarchy`() {
        val cycleStartDate = LocalDate.of(2026, 10, 7)
        val t = LocalDate.of(2026, 10, 22)
        val cycle = Cycle(
            id = 900L,
            name = "Recomp",
            startDate = cycleStartDate,
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 77.8,
            targetWeightKg = 72.0
        )

        // Case 1: Tier 1 active (14D smoothed pace = -0.4 kg/wk, current 7D avg = 75.7 kg, remaining = 3.7 kg)
        val tier1Entries = (2..8).map { d -> WeightEntry(date = LocalDate.of(2026, 10, d), weightKg = 76.5, updatedAtMillis = d.toLong()) } +
            (9..15).map { d -> WeightEntry(date = LocalDate.of(2026, 10, d), weightKg = 75.9, updatedAtMillis = d.toLong()) } +
            (16..22).map { d -> WeightEntry(date = LocalDate.of(2026, 10, d), weightKg = 75.7, updatedAtMillis = d.toLong()) }

        val forecastTier1 = FatLossAnalytics.computePaceForecast(tier1Entries, cycle, t)
        assertTrue(forecastTier1 is PaceForecast.Projected)
        val projTier1 = forecastTier1 as PaceForecast.Projected
        // 3.7 kg / 0.4 kg/wk = 9.25 weeks -> "Estimated: 9.3 weeks"
        assertEquals(9.25, projTier1.weeks, 1e-3)
        assertEquals("Estimated: 9.3 weeks", projTier1.displayText)

        // Case 2: Tier 1 available but flat (14D smoothed pace = 0.0 kg/wk because 2 wks ago was 75.7 kg) while the 7D pace shows -0.3 kg/wk.
        // Tiers are selected by availability, not sign: the forecast must agree with the 14D card and report Stalled.
        val tier1FlatEntries = (2..8).map { d -> WeightEntry(date = LocalDate.of(2026, 10, d), weightKg = 75.7, updatedAtMillis = d.toLong()) } +
            (9..15).map { d -> WeightEntry(date = LocalDate.of(2026, 10, d), weightKg = 76.0, updatedAtMillis = d.toLong()) } +
            (16..22).map { d -> WeightEntry(date = LocalDate.of(2026, 10, d), weightKg = 75.7, updatedAtMillis = d.toLong()) }

        assertTrue(FatLossAnalytics.compute7DayPace(tier1FlatEntries, cycle, t)!!.rateKgPerWeek < 0.0)
        assertEquals(PaceForecast.Stalled, FatLossAnalytics.computePaceForecast(tier1FlatEntries, cycle, t))

        // Case 3: Tier 1 null (cycle started Oct 12, no history on or before t-14 = Oct 8), Tier 2 active (Oct 12–15 = 76.0 kg -> 7D pace = -0.3 kg/wk)
        val lateCycle = cycle.copy(startDate = LocalDate.of(2026, 10, 12))
        val tier2Entries = (12..15).map { d -> WeightEntry(date = LocalDate.of(2026, 10, d), weightKg = 76.0, updatedAtMillis = d.toLong()) } +
            (16..22).map { d -> WeightEntry(date = LocalDate.of(2026, 10, d), weightKg = 75.7, updatedAtMillis = d.toLong()) }

        assertNull(FatLossAnalytics.compute14DayPace(tier2Entries, lateCycle, t))
        val forecastTier2 = FatLossAnalytics.computePaceForecast(tier2Entries, lateCycle, t)
        assertTrue("Forecast must fall back to Tier 2 (7D smoothed pace) when Tier 1 is unavailable", forecastTier2 is PaceForecast.Projected)
        val projTier2 = forecastTier2 as PaceForecast.Projected
        // 3.7 kg / 0.3 kg/wk = 12.333 weeks -> "Estimated: 12.3 weeks"
        assertEquals(3.7 / 0.3, projTier2.weeks, 1e-3)
        assertEquals("Estimated: 12.3 weeks", projTier2.displayText)
    }

    @Test
    fun `rolling weight pace review - gaining 14d pace yields Stalled despite overall cycle loss`() {
        val cycleStartDate = LocalDate.of(2026, 10, 1)
        val t = LocalDate.of(2026, 10, 22)
        val cycle = Cycle(
            id = 901L,
            name = "Cut",
            startDate = cycleStartDate,
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 80.0,
            targetWeightKg = 72.0
        )
        // Big early drop to 75.0, then regaining: [t-20, t-14] = 75.0, [t-13, t-7] = 75.3, [t-6, t] = 75.6
        val entries = (2..8).map { d -> WeightEntry(date = LocalDate.of(2026, 10, d), weightKg = 75.0, updatedAtMillis = d.toLong()) } +
            (9..15).map { d -> WeightEntry(date = LocalDate.of(2026, 10, d), weightKg = 75.3, updatedAtMillis = d.toLong()) } +
            (16..22).map { d -> WeightEntry(date = LocalDate.of(2026, 10, d), weightKg = 75.6, updatedAtMillis = d.toLong()) }

        assertTrue(FatLossAnalytics.compute14DayPace(entries, cycle, t)!!.rateKgPerWeek > 0.0)
        assertTrue(FatLossAnalytics.compute7DayPace(entries, cycle, t)!!.rateKgPerWeek > 0.0)
        assertEquals(PaceForecast.Stalled, FatLossAnalytics.computePaceForecast(entries, cycle, t))
    }

    @Test
    fun `rolling weight pace review - empty prior window anchors to startingWeightKg not stale pre-cycle entry`() {
        val cycleStartDate = LocalDate.of(2026, 10, 1)
        val t = LocalDate.of(2026, 10, 17)
        val staleEntry = WeightEntry(date = LocalDate.of(2026, 3, 15), weightKg = 85.0, updatedAtMillis = 1L)
        val inCycle = (11..17).map { d -> WeightEntry(date = LocalDate.of(2026, 10, d), weightKg = 88.6, updatedAtMillis = d.toLong()) }

        // 7D prior window [Oct 4, Oct 10] is empty; cycle start (Oct 1) <= cutoff (Oct 10) -> anchor = startingWeightKg
        val pace7 = FatLossAnalytics.compute7DayPace(listOf(staleEntry) + inCycle, cycleStartDate, t, startingWeightKg = 90.0)

        assertNotNull(pace7)
        assertEquals(90.0, pace7!!.anchorWeightKg, 1e-9)
        assertEquals(cycleStartDate, pace7.anchorDate)
        assertEquals(16L, pace7.elapsedDays)
        assertEquals((88.6 - 90.0) / 16.0 * 7.0, pace7.rateKgPerWeek, 1e-9)
    }

    @Test
    fun `rolling weight pace review - year-old pre-cycle entry does not satisfy span on cycle day 1`() {
        val t = LocalDate.of(2026, 10, 22)
        val cycle = Cycle(
            id = 902L,
            name = "New Cut",
            startDate = t,
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 80.0,
            targetWeightKg = 75.0
        )
        val entries = listOf(
            WeightEntry(date = t.minusYears(1), weightKg = 85.0, updatedAtMillis = 1L),
            WeightEntry(date = t, weightKg = 79.5, updatedAtMillis = 2L)
        )

        assertNull(FatLossAnalytics.compute7DayPace(entries, cycle, t))
        assertNull(FatLossAnalytics.compute14DayPace(entries, cycle, t))
        assertEquals(PaceForecast.NotEnoughData, FatLossAnalytics.computePaceForecast(entries, cycle, t))
    }

    @Test
    fun `rolling weight pace review - single in-cycle entry plus startingWeightKg resolves pace and forecast`() {
        val cycleStartDate = LocalDate.of(2026, 10, 1)
        val t = LocalDate.of(2026, 10, 15)
        val cycle = Cycle(
            id = 903L,
            name = "Cut",
            startDate = cycleStartDate,
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 85.0,
            targetWeightKg = 80.0
        )
        val entries = listOf(WeightEntry(date = t, weightKg = 83.0, updatedAtMillis = 1L))

        // 14D: cutoff = Oct 1 = cycle start -> anchor startingWeightKg, (83 - 85) / 14 * 7 = -1.0 kg/wk
        val pace14 = FatLossAnalytics.compute14DayPace(entries, cycle, t)
        assertNotNull(pace14)
        assertEquals(-1.0, pace14!!.rateKgPerWeek, 1e-9)

        // Forecast: 3.0 kg remaining / 1.0 kg/wk = 3.0 weeks
        val forecast = FatLossAnalytics.computePaceForecast(entries, cycle, t)
        assertTrue(forecast is PaceForecast.Projected)
        assertEquals(3.0, (forecast as PaceForecast.Projected).weeks, 1e-9)
    }

    // =========================================================================
    // Feature 002-weight-card-clarity-and-forecast-pace Tests (US1 & US2)
    // =========================================================================

    @Test
    fun `weightCardClarity US1 - computeRollingWeightHero reconciles 1-decimal deltas without unrounded drift`() {
        val cycleStartDate = LocalDate.of(2026, 10, 1)
        val t = LocalDate.of(2026, 10, 22)
        // t-13..t-7: 7 days of 75.94 kg -> lastWeek7dAvg = 75.94 kg (rounds to 75.9 kg)
        // t-6..t: 7 days of 75.66 kg -> today7dAvg = 75.66 kg (rounds to 75.7 kg)
        // Unrounded difference: 75.66 - 75.94 = -0.28 kg (which formatted as %.1f would be -0.3 kg)
        // 1-decimal display difference: 75.7 - 75.9 = -0.2 kg
        val entries = (9..15).map { d ->
            WeightEntry(date = LocalDate.of(2026, 10, d), weightKg = 75.94, updatedAtMillis = d.toLong())
        } + (16..22).map { d ->
            WeightEntry(date = LocalDate.of(2026, 10, d), weightKg = 75.66, updatedAtMillis = d.toLong())
        }

        val hero = FatLossAnalytics.computeRollingWeightHero(entries, cycleStartDate, t)
        assertEquals(75.7, FatLossAnalytics.round1(hero.today7dAvgKg!!), 1e-6)
        assertEquals(75.9, FatLossAnalytics.round1(hero.lastWeek7dAvgKg!!), 1e-6)
        assertEquals(-0.2, hero.delta7dKg!!, 1e-6)
    }

    @Test
    fun `weightCardClarity US2 - computePaceForecast divides 1-decimal remaining weight by 1-decimal pace rate`() {
        val cycleStartDate = LocalDate.of(2026, 10, 1)
        val t = LocalDate.of(2026, 10, 22)
        val cycle = Cycle(
            id = 904L,
            name = "Reconcile Forecast",
            startDate = cycleStartDate,
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 77.8,
            targetWeightKg = 72.0
        )

        // Construct 14-day history where 14D smoothed deficit velocity is 0.188 kg/wk
        // Rate is -0.188 kg/wk -> rounds to -0.2 kg/wk
        // Current 7D average is 75.7 kg, target is 72.0 kg -> remaining is 3.7 kg
        // Unrounded: 3.7 / 0.188 = 19.68 weeks -> "Estimated: 19.7 weeks"
        // Rounded: 3.7 / 0.2 = 18.5 weeks -> "Estimated: 18.5 weeks"
        // Anchor 14 days ago (t-14 = Oct 8): average 76.076 kg
        // Current window (t-6..t): average 75.700 kg
        // Delta = 75.700 - 76.076 = -0.376 over 14 days -> rate = (-0.376 / 14) * 7 = -0.188 kg/wk
        val entries = (2..8).map { d ->
            WeightEntry(date = LocalDate.of(2026, 10, d), weightKg = 76.076, updatedAtMillis = d.toLong())
        } + (9..15).map { d ->
            WeightEntry(date = LocalDate.of(2026, 10, d), weightKg = 75.9, updatedAtMillis = d.toLong())
        } + (16..22).map { d ->
            WeightEntry(date = LocalDate.of(2026, 10, d), weightKg = 75.7, updatedAtMillis = d.toLong())
        }

        val pace14 = FatLossAnalytics.compute14DayPace(entries, cycle, t)
        assertNotNull(pace14)
        assertEquals(-0.188, pace14!!.rateKgPerWeek, 1e-3)
        assertEquals("-0.2 kg/wk", pace14.formatDisplay())

        val forecast = FatLossAnalytics.computePaceForecast(entries, cycle, t)
        assertNotNull(forecast)
        assertTrue(forecast is PaceForecast.Projected)
        val projected = forecast as PaceForecast.Projected

        assertEquals(18.5, projected.weeks, 1e-3)
        assertEquals("Estimated: 18.5 weeks", projected.displayText)
        assertEquals(14, projected.paceWindowDays)
        assertEquals(-0.188, projected.paceRateKgPerWeek!!, 1e-3)
    }

    @Test
    fun `weightCardClarity US2 - computePaceForecast tier 2 populates 7-day window metadata`() {
        val cycleStartDate = LocalDate.of(2026, 10, 12) // Cycle started recently (< 14 days)
        val t = LocalDate.of(2026, 10, 22)
        val cycle = Cycle(
            id = 905L,
            name = "Tier 2 Cut",
            startDate = cycleStartDate,
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 77.8,
            targetWeightKg = 72.0
        )

        // 7D rate = -0.3 kg/wk, remaining = 3.7 kg -> 3.7 / 0.3 = 12.333 weeks -> "Estimated: 12.3 weeks"
        val entries = (12..15).map { d ->
            WeightEntry(date = LocalDate.of(2026, 10, d), weightKg = 76.0, updatedAtMillis = d.toLong())
        } + (16..22).map { d ->
            WeightEntry(date = LocalDate.of(2026, 10, d), weightKg = 75.7, updatedAtMillis = d.toLong())
        }

        assertNull(FatLossAnalytics.compute14DayPace(entries, cycle, t))
        val forecast = FatLossAnalytics.computePaceForecast(entries, cycle, t)
        assertTrue(forecast is PaceForecast.Projected)
        val projected = forecast as PaceForecast.Projected
        assertEquals(3.7 / 0.3, projected.weeks, 1e-3)
        assertEquals("Estimated: 12.3 weeks", projected.displayText)
        assertEquals(7, projected.paceWindowDays)
        assertEquals(-0.3, projected.paceRateKgPerWeek!!, 0.05)
    }

    @Test
    fun `weightCardClarity review - GoalReached uses displayed precision before Stalled and CycleEnded`() {
        val cycleStartDate = LocalDate.of(2026, 10, 1)
        val t = LocalDate.of(2026, 10, 22)
        // Flat 72.04 kg -> 7D average displays as 72.0 kg, equal to the 72.0 kg goal; pace is stalled (0.0 kg/wk)
        val entries = (2..22).map { d ->
            WeightEntry(date = LocalDate.of(2026, 10, d), weightKg = 72.04, updatedAtMillis = d.toLong())
        }

        val active = FatLossAnalytics.computePaceForecast(
            entries = entries,
            cycleStartDate = cycleStartDate,
            targetWeightKg = 72.0,
            startingWeightKg = 77.8,
            today = t
        )
        assertEquals(PaceForecast.GoalReached, active)

        val ended = FatLossAnalytics.computePaceForecast(
            entries = entries,
            cycleStartDate = cycleStartDate,
            cycleEndDate = LocalDate.of(2026, 10, 20),
            targetWeightKg = 72.0,
            startingWeightKg = 77.8,
            today = t
        )
        assertEquals(PaceForecast.GoalReached, ended)
    }

    @Test
    fun `weightCardClarity review - forecast remaining weight uses today's displayed 7D average when the last weigh-in is stale`() {
        val cycleStartDate = LocalDate.of(2026, 10, 1)
        val t = LocalDate.of(2026, 10, 22)
        val cycle = Cycle(
            id = 906L,
            name = "Stale Weigh-In Cut",
            startDate = cycleStartDate,
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 77.8,
            targetWeightKg = 72.0
        )
        // Last weigh-in is Oct 19 (3 days before today): the 7D window ending today [16..22] averages 76.0 kg,
        // while the window ending Oct 19 [13..19] averages 76.214 kg (displayed 76.2 kg)
        val entries = (2..8).map { d ->
            WeightEntry(date = LocalDate.of(2026, 10, d), weightKg = 77.0, updatedAtMillis = d.toLong())
        } + (9..15).map { d ->
            WeightEntry(date = LocalDate.of(2026, 10, d), weightKg = 76.5, updatedAtMillis = d.toLong())
        } + (16..19).map { d ->
            WeightEntry(date = LocalDate.of(2026, 10, d), weightKg = 76.0, updatedAtMillis = d.toLong())
        }

        val hero = FatLossAnalytics.computeRollingWeightHero(entries, cycle, t)
        assertEquals(76.0, hero.today7dAvgKg!!, 1e-9)
        val displayedPace14 = FatLossAnalytics.compute14DayPace(entries, cycle, t)
        assertNotNull(displayedPace14)
        assertEquals("-0.4 kg/wk", displayedPace14!!.formatDisplay())

        val forecast = FatLossAnalytics.computePaceForecast(entries, cycle, t)
        assertTrue(forecast is PaceForecast.Projected)
        val projected = forecast as PaceForecast.Projected
        assertEquals(14, projected.paceWindowDays)
        assertEquals(displayedPace14.rateKgPerWeek, projected.paceRateKgPerWeek!!, 1e-9)
        // Displayed 7D AVG (76.0 kg) - goal (72.0 kg) = 4.0 kg at displayed pace 0.4 kg/wk -> 10.0 weeks
        // (the stale Oct 19 window would give 76.2 - 72.0 = 4.2 kg -> 10.5 weeks)
        assertEquals(10.0, projected.weeks, 1e-6)
    }

    @Test
    fun `weightCardClarity review - direct velocity forecast without window metadata leaves window unknown`() {
        val forecast = FatLossAnalytics.computePaceForecast(
            currentWeightKg = 80.0,
            targetWeightKg = 75.0,
            velocityKgPerWeek = 0.5,
            today = LocalDate.of(2026, 10, 22)
        )
        assertTrue(forecast is PaceForecast.Projected)
        val projected = forecast as PaceForecast.Projected
        assertNull(projected.paceWindowDays)
        assertEquals(-0.5, projected.paceRateKgPerWeek!!, 1e-9)
        assertEquals(10.0, projected.weeks, 1e-6)
    }

    // =========================================================================
    // Feature 003-cycle-end-required-pace Tests (US1 & US2)
    // =========================================================================

    @Test
    fun `requiredPace US1 - standard kg calculation reconciles with 1-decimal remaining weight and exact calendar weeks`() {
        val today = LocalDate.of(2026, 10, 22)
        val endDate = LocalDate.of(2026, 11, 30) // 39 days remaining -> 39 / 7.0 = 5.5714286 weeks
        // 75.66 kg rounds to 75.7 kg; goal 72.0 kg -> remaining = 3.7 kg
        // 3.7 / (39.0 / 7.0) = 0.6641025... -> rounds to 0.7 -> -0.7 kg/wk
        val result = FatLossAnalytics.computeRequiredPaceToEndDate(
            today7dAvgKg = 75.66,
            targetWeightKg = 72.0,
            cycleEndDate = endDate,
            today = today,
            weightUnit = "kg",
            startWeightKg = 77.8
        )
        assertNotNull(result)
        assertEquals(-0.7, result!!.requiredRateInUnit, 1e-6)
        assertEquals(3.7, result.remainingWeightInUnit, 1e-6)
        assertEquals(39L, result.daysRemaining)
        assertEquals(39.0 / 7.0, result.weeksRemaining, 1e-6)
        assertFalse(result.exceedsSustainableRate) // 0.7 <= 1% of 75.7
        assertEquals("Required pace: -0.7 kg/wk (by 30 Nov 2026)", result.formatSubtitle())
    }

    @Test
    fun `requiredPace US1 - imperial lbs calculation reconciles with 1-decimal lbs remaining weight`() {
        val today = LocalDate.of(2026, 10, 22)
        val endDate = LocalDate.of(2026, 11, 19) // 28 days remaining = 4.0 weeks
        // 75.66 kg -> 166.8 lbs; 72.0 kg -> 158.7 lbs; remaining = 8.1 lbs
        // 8.1 / 4.0 = 2.025 -> rounds to 2.0 -> -2.0 lbs/wk
        val result = FatLossAnalytics.computeRequiredPaceToEndDate(
            today7dAvgKg = 75.66,
            targetWeightKg = 72.0,
            cycleEndDate = endDate,
            today = today,
            weightUnit = "lbs",
            startWeightKg = 77.8
        )
        assertNotNull(result)
        assertEquals(8.1, result!!.remainingWeightInUnit, 1e-6)
        assertEquals(-2.0, result.requiredRateInUnit, 1e-6)
        assertTrue(result.exceedsSustainableRate) // 2.0 > 1% of 166.8
        assertEquals("Required pace: -2.0 lbs/wk (by 19 Nov 2026) — above 1% bodyweight/wk", result.formatSubtitle())
    }

    @Test
    fun `requiredPace US1 - clamps small positive required rate to -0_1 so positive remaining distance never rounds to zero`() {
        val today = LocalDate.of(2026, 10, 22)
        val endDate = today.plusDays(140) // 20 weeks remaining
        // 72.2 kg - 72.0 kg = 0.2 kg over 20 weeks = 0.01 kg/wk -> clamps to -0.1 kg/wk
        val result = FatLossAnalytics.computeRequiredPaceToEndDate(
            today7dAvgKg = 72.2,
            targetWeightKg = 72.0,
            cycleEndDate = endDate,
            today = today,
            weightUnit = "kg"
        )
        assertNotNull(result)
        assertEquals(-0.1, result!!.requiredRateInUnit, 1e-6)
        assertEquals("-0.1 kg/wk", result.formatRate())
    }

    @Test
    fun `requiredPace US1 - short horizon 1 day remaining scales to steep weekly pace`() {
        val today = LocalDate.of(2026, 10, 22)
        val endDate = today.plusDays(1) // 1 day = 1/7 week
        // 73.0 kg - 72.0 kg = 1.0 kg over 1/7 week = 7.0 kg/wk -> -7.0 kg/wk
        val result = FatLossAnalytics.computeRequiredPaceToEndDate(
            today7dAvgKg = 73.0,
            targetWeightKg = 72.0,
            cycleEndDate = endDate,
            today = today,
            weightUnit = "kg"
        )
        assertNotNull(result)
        assertEquals(1L, result!!.daysRemaining)
        assertEquals(-7.0, result.requiredRateInUnit, 1e-6)
        assertTrue(result.exceedsSustainableRate)
        assertEquals("Required pace: -7.0 kg/wk (by 23 Oct 2026) — above 1% bodyweight/wk", result.formatSubtitle())
    }

    @Test
    fun `requiredPace US1 - flags paces above 1 percent of current weight per week without capping them`() {
        val today = LocalDate.of(2026, 10, 22)
        // 80.0 kg -> sustainable limit 0.8 kg/wk. 3.2 kg over 4 weeks = 0.8 kg/wk -> at the limit, not flagged
        val atLimit = FatLossAnalytics.computeRequiredPaceToEndDate(
            today7dAvgKg = 80.0,
            targetWeightKg = 76.8,
            cycleEndDate = today.plusDays(28),
            today = today
        )
        assertNotNull(atLimit)
        assertEquals(-0.8, atLimit!!.requiredRateInUnit, 1e-6)
        assertFalse(atLimit.exceedsSustainableRate)
        assertEquals("Required pace: -0.8 kg/wk (by 19 Nov 2026)", atLimit.formatSubtitle())

        // 3.6 kg over 4 weeks = 0.9 kg/wk -> above the limit, flagged but the rate is not capped
        val aboveLimit = FatLossAnalytics.computeRequiredPaceToEndDate(
            today7dAvgKg = 80.0,
            targetWeightKg = 76.4,
            cycleEndDate = today.plusDays(28),
            today = today
        )
        assertNotNull(aboveLimit)
        assertEquals(-0.9, aboveLimit!!.requiredRateInUnit, 1e-6)
        assertTrue(aboveLimit.exceedsSustainableRate)
        assertEquals("Required pace: -0.9 kg/wk (by 19 Nov 2026) — above 1% bodyweight/wk", aboveLimit.formatSubtitle())
    }

    @Test
    fun `requiredPace US2 - returns null for open-ended cycle, missing goal, non-deficit goal, goal reached, or expired end date`() {
        val today = LocalDate.of(2026, 10, 22)
        val futureEnd = LocalDate.of(2026, 11, 30)

        // Open-ended cycle (null endDate)
        assertNull(
            FatLossAnalytics.computeRequiredPaceToEndDate(
                today7dAvgKg = 75.7,
                targetWeightKg = 72.0,
                cycleEndDate = null,
                today = today
            )
        )

        // Missing or non-positive goal
        assertNull(
            FatLossAnalytics.computeRequiredPaceToEndDate(
                today7dAvgKg = 75.7,
                targetWeightKg = null,
                cycleEndDate = futureEnd,
                today = today
            )
        )
        assertNull(
            FatLossAnalytics.computeRequiredPaceToEndDate(
                today7dAvgKg = 75.7,
                targetWeightKg = 0.0,
                cycleEndDate = futureEnd,
                today = today
            )
        )

        // Non-deficit goal (targetWeightKg >= startWeightKg)
        assertNull(
            FatLossAnalytics.computeRequiredPaceToEndDate(
                today7dAvgKg = 75.7,
                targetWeightKg = 78.0,
                cycleEndDate = futureEnd,
                today = today,
                startWeightKg = 77.8
            )
        )

        // Goal reached at 1-decimal display precision (72.04 rounds to 72.0 <= 72.0)
        assertNull(
            FatLossAnalytics.computeRequiredPaceToEndDate(
                today7dAvgKg = 72.04,
                targetWeightKg = 72.0,
                cycleEndDate = futureEnd,
                today = today
            )
        )

        // Same-day end date (daysRemaining == 0) and past end date (daysRemaining < 0)
        assertNull(
            FatLossAnalytics.computeRequiredPaceToEndDate(
                today7dAvgKg = 75.7,
                targetWeightKg = 72.0,
                cycleEndDate = today,
                today = today
            )
        )
        assertNull(
            FatLossAnalytics.computeRequiredPaceToEndDate(
                today7dAvgKg = 75.7,
                targetWeightKg = 72.0,
                cycleEndDate = today.minusDays(1),
                today = today
            )
        )
    }

    @Test
    fun `requiredPace US1 & US2 - cycle overload resolves 7D average and stale weigh-in fallback and rejects non-recomp cycles`() {
        val cycleStart = LocalDate.of(2026, 10, 1)
        val today = LocalDate.of(2026, 10, 22)
        val endDate = LocalDate.of(2026, 11, 19) // 28 days = 4.0 weeks

        val recompCycle = Cycle(
            id = 910L,
            name = "Recomp Cut",
            startDate = cycleStart,
            endDate = endDate,
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 78.0,
            targetWeightKg = 72.0
        )

        // Single stale weigh-in 10 days ago (outside [today-6, today] window) -> falls back to latest active entry (76.0 kg)
        // Remaining = 76.0 - 72.0 = 4.0 kg over 4.0 weeks -> -1.0 kg/wk
        val staleEntries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 5), weightKg = 76.0, updatedAtMillis = 1L)
        )
        val staleResult = FatLossAnalytics.computeRequiredPaceToEndDate(staleEntries, recompCycle, today, "kg")
        assertNotNull(staleResult)
        assertEquals(-1.0, staleResult!!.requiredRateInUnit, 1e-6)
        assertEquals(
            "Required pace: -1.0 kg/wk (by 19 Nov 2026) — above 1% bodyweight/wk",
            staleResult.formatSubtitle()
        )

        // Empty active entries -> null
        assertNull(FatLossAnalytics.computeRequiredPaceToEndDate(emptyList(), recompCycle, today, "kg"))

        // Non-recomposition cycle -> null
        val strengthCycle = recompCycle.copy(type = CycleType.STRENGTH_WEIGHTLIFTING)
        assertNull(FatLossAnalytics.computeRequiredPaceToEndDate(staleEntries, strengthCycle, today, "kg"))
    }

    @Test
    fun `paceForecast - GoalReached and estimated weeks are evaluated in the display unit`() {
        val today = LocalDate.of(2026, 10, 22)
        // 72.04 kg vs 72.0 kg: equal at 1 decimal in kg, but 158.8 lbs vs 158.7 lbs leaves 0.1 lbs
        assertEquals(
            PaceForecast.GoalReached,
            FatLossAnalytics.computePaceForecast(
                currentWeightKg = 72.04,
                targetWeightKg = 72.0,
                velocityKgPerWeek = 0.2,
                today = today,
                weightUnit = "kg"
            )
        )
        val imperial = FatLossAnalytics.computePaceForecast(
            currentWeightKg = 72.04,
            targetWeightKg = 72.0,
            velocityKgPerWeek = 0.2,
            today = today,
            weightUnit = "lbs"
        )
        // 0.1 lbs remaining / 0.4 lbs/wk (0.2 kg/wk = 0.441 lbs/wk) = 0.25 weeks
        assertTrue(imperial is PaceForecast.Projected)
        assertEquals(0.25, (imperial as PaceForecast.Projected).weeks, 1e-6)

        // The hero's "lbs left" and the required pace agree with the lbs forecast: not reached yet
        assertNotNull(
            FatLossAnalytics.computeRequiredPaceToEndDate(
                today7dAvgKg = 72.04,
                targetWeightKg = 72.0,
                cycleEndDate = today.plusDays(28),
                today = today,
                weightUnit = "lbs"
            )
        )
    }

    // =========================================================================
    // Feature 004 & 007: Multi-Window Rolling Average Scale Weight Targets (7D, 14D, 21D, 28D)
    // =========================================================================

    // =========================================================================
    // Feature 005-multi-horizon-pace-estimations: 21D & 28D Paces, 2-Decimal Precision & Multi-Horizon Estimations
    // =========================================================================

    @Test
    fun `feature 005 US2 - computeMultiHorizonForecast reconciles all 4 horizons with 2-decimal precision and required pace`() {
        val cycleStart = LocalDate.of(2026, 9, 28)
        val today = LocalDate.of(2026, 10, 22) // 24 days elapsed (7D, 14D, 21D available; 28D Needs 28+ days)
        val cycleEnd = LocalDate.of(2026, 12, 28) // 67 days = 9.5714 weeks remaining -> 9.6w left
        val cycle = Cycle(
            id = 5003L,
            name = "Recomp",
            startDate = cycleStart,
            endDate = cycleEnd,
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 77.8,
            targetWeightKg = 72.0
        )

        // Remaining weight: today 7D avg = 75.66 kg -> rounds to 75.7 kg -> 75.7 - 72.0 = 3.7 kg left
        // Required pace: -3.7 / (67/7) = -0.38656 -> -0.39 kg/wk
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 1), weightKg = 76.68, updatedAtMillis = 1L), // t-21 window
            WeightEntry(date = LocalDate.of(2026, 10, 8), weightKg = 76.10, updatedAtMillis = 2L), // t-14 window
            WeightEntry(date = LocalDate.of(2026, 10, 15), weightKg = 75.94, updatedAtMillis = 3L), // t-7 window
            WeightEntry(date = today, weightKg = 75.66, updatedAtMillis = 4L) // today window
        )

        val state = FatLossAnalytics.computeMultiHorizonForecast(entries, cycle, today, weightUnit = "kg")
        assertTrue(state is MultiHorizonForecastState.Active)
        val active = state as MultiHorizonForecastState.Active

        assertEquals(
            "Target: 28 Dec 2026 (9.6w left) · Required: -0.39 kg/wk",
            active.benchmarkHeader
        )
        assertEquals(4, active.rows.size)
        assertEquals(listOf(7, 14, 21, 28), active.rows.map { it.windowDays })

        // Row 0: 7D (-0.28 kg/wk · 75.7 kg) -> 3.7 / 0.28 = 13.214 -> 13.2 wks (late by 13.2 - 9.6 = +3.6w late)
        val row7 = active.rows[0]
        assertEquals("7D (-0.28 kg/wk · 75.7 kg)", row7.formatLeftLabel())
        assertTrue(row7.state is HorizonRowState.Projected)
        val proj7 = row7.state as HorizonRowState.Projected
        assertEquals("75.7 kg", proj7.averageWeightDisplay)
        assertEquals(13.2, proj7.weeks, 1e-6)
        assertEquals(today.plusDays(kotlin.math.round(13.2 * 7.0).toLong()), proj7.arrivalDate)
        assertEquals("+3.6w late", proj7.badgeText)
        assertFalse(proj7.isOnTrack)
        assertEquals((0.28 / 0.39).toFloat(), proj7.sufficiencyFraction, 1e-3f)

        // Row 1: 14D (-0.22 kg/wk · 75.8 kg) -> 3.7 / 0.22 = 16.818 -> 16.8 wks (+7.2w late)
        val row14 = active.rows[1]
        assertEquals("14D (-0.22 kg/wk · 75.8 kg)", row14.formatLeftLabel())
        val proj14 = row14.state as HorizonRowState.Projected
        assertEquals("75.8 kg", proj14.averageWeightDisplay)
        assertEquals(16.8, proj14.weeks, 1e-6)
        assertEquals("+7.2w late", proj14.badgeText)

        // Row 2: 21D (-0.34 kg/wk · 75.9 kg) -> 3.7 / 0.34 = 10.882 -> 10.9 wks (+1.3w late)
        val row21 = active.rows[2]
        assertEquals("21D (-0.34 kg/wk · 75.9 kg)", row21.formatLeftLabel())
        val proj21 = row21.state as HorizonRowState.Projected
        assertEquals("75.9 kg", proj21.averageWeightDisplay)
        assertEquals(10.9, proj21.weeks, 1e-6)
        assertEquals("+1.3w late", proj21.badgeText)

        // Row 3: 28D (—) -> Needs 28+ days
        val row28 = active.rows[3]
        assertEquals("28D (—)", row28.formatLeftLabel())
        assertEquals("Needs 28+ days", row28.formatRightValue())
        assertTrue(row28.state is HorizonRowState.NotEnoughData)
    }

    @Test
    fun `feature 005 US2 - computeMultiHorizonForecast handles open-ended cycle, ahead pace, stalled, over 1 year, and boundary states`() {
        val cycleStart = LocalDate.of(2026, 9, 20)
        val today = LocalDate.of(2026, 10, 22)

        // 1. Open-ended cycle (endDate == null) with mixed row states:
        // 7D: fast loss (-0.50 kg/wk) -> 3.7 / 0.50 = 7.4 wks
        // 14D: stalled (+0.10 kg/wk) -> Pace stalled
        // 21D: very slow loss (-0.06 kg/wk) -> 3.7 / 0.06 = 61.7 wks -> "> 1 year"
        // 28D: moderate loss (-0.25 kg/wk) -> 3.7 / 0.25 = 14.8 wks
        val openCycle = Cycle(
            id = 5004L,
            name = "Open Cut",
            startDate = cycleStart,
            endDate = null,
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 78.0,
            targetWeightKg = 72.0
        )
        val mixedEntries = listOf(
            WeightEntry(date = today.minusDays(28), weightKg = 76.66, updatedAtMillis = 1L), // 28D: (75.66 - 76.66)/4 = -0.25
            WeightEntry(date = today.minusDays(21), weightKg = 75.84, updatedAtMillis = 2L), // 21D: (75.66 - 75.84)/3 = -0.06
            WeightEntry(date = today.minusDays(14), weightKg = 75.46, updatedAtMillis = 3L), // 14D: (75.66 - 75.46)/2 = +0.10
            WeightEntry(date = today.minusDays(7), weightKg = 76.16, updatedAtMillis = 4L),  // 7D:  (75.66 - 76.16)/1 = -0.50
            WeightEntry(date = today, weightKg = 75.66, updatedAtMillis = 5L)
        )

        val openState = FatLossAnalytics.computeMultiHorizonForecast(mixedEntries, openCycle, today, weightUnit = "kg")
        assertTrue(openState is MultiHorizonForecastState.Active)
        val openActive = openState as MultiHorizonForecastState.Active
        assertEquals("Goal: 72.0 kg (-3.7 kg left)", openActive.benchmarkHeader)

        // 7D is fastest deficit (-0.50 kg/wk), so sufficiencyFraction = 1.0f, badgeText = null
        val r7 = openActive.rows[0]
        val p7 = r7.state as HorizonRowState.Projected
        assertEquals(7.4, p7.weeks, 1e-6)
        assertEquals(1.0f, p7.sufficiencyFraction, 1e-4f)
        assertNull(p7.badgeText)

        // 14D is Stalled (+0.10 kg/wk · 75.9 kg)
        val r14 = openActive.rows[1]
        assertEquals("14D (+0.10 kg/wk · 75.9 kg)", r14.formatLeftLabel())
        assertEquals("Pace stalled", r14.formatRightValue())
        assertEquals(
            HorizonRowState.Stalled(
                windowDays = 14,
                paceDisplay2 = "+0.10 kg/wk",
                averageWeightDisplay = "75.9 kg"
            ),
            r14.state
        )

        // 21D is > 1 year (61.7 wks)
        val r21 = openActive.rows[2]
        assertEquals("21D (-0.06 kg/wk · 75.8 kg)", r21.formatLeftLabel())
        assertEquals("> 1 year", r21.formatRightValue())
        val p21 = r21.state as HorizonRowState.Projected
        assertTrue(p21.isOverOneYear)

        // 28D is 0.25 / 0.50 = 0.5f sufficiencyFraction
        val r28 = openActive.rows[3]
        val p28 = r28.state as HorizonRowState.Projected
        assertEquals(14.8, p28.weeks, 1e-6)
        assertEquals(0.5f, p28.sufficiencyFraction, 1e-4f)

        // 2. Ahead of target date ("On time (-2.2w)")
        val datedCycle = openCycle.copy(endDate = today.plusDays(67)) // 9.6w left
        val datedState = FatLossAnalytics.computeMultiHorizonForecast(mixedEntries, datedCycle, today, weightUnit = "kg") as MultiHorizonForecastState.Active
        val dated7 = datedState.rows[0].state as HorizonRowState.Projected
        assertTrue(dated7.isOnTrack)
        assertEquals(1.0f, dated7.sufficiencyFraction, 1e-4f)
        assertEquals("On time (-2.2w)", dated7.badgeText)

        // 21D (> 1 year) with target date shows "> 1 yr late"
        val dated21 = datedState.rows[2].state as HorizonRowState.Projected
        assertFalse(dated21.isOnTrack)
        assertEquals("> 1 yr late", dated21.badgeText)

        // 3. Boundary states: GoalReached, CycleEnded, NotEnoughData
        val goalEntries = listOf(WeightEntry(date = today, weightKg = 71.9, updatedAtMillis = 1L))
        assertEquals(
            MultiHorizonForecastState.GoalReached,
            FatLossAnalytics.computeMultiHorizonForecast(goalEntries, datedCycle, today, weightUnit = "kg")
        )

        val endedCycle = openCycle.copy(endDate = today.minusDays(1))
        assertEquals(
            MultiHorizonForecastState.CycleEnded,
            FatLossAnalytics.computeMultiHorizonForecast(mixedEntries, endedCycle, today, weightUnit = "kg")
        )

        val coldStartEntries = listOf(WeightEntry(date = today, weightKg = 75.7, updatedAtMillis = 1L))
        val coldCycle = openCycle.copy(startDate = today.minusDays(2))
        assertEquals(
            MultiHorizonForecastState.NotEnoughData,
            FatLossAnalytics.computeMultiHorizonForecast(coldStartEntries, coldCycle, today, weightUnit = "kg")
        )
    }

    @Test
    fun `feature 009 US1 - computeMultiHorizonForecast computes 4_3_2_1 weightedAverageRow across full, partial, signed, stalled, capped, and lbs scenarios`() {
        val today = LocalDate.of(2026, 11, 1)
        val cycleStart = today.minusDays(35)
        val cycleEnd = LocalDate.of(2026, 12, 28) // 57 days = 8.142857 weeks remaining -> 8.1w left
        val cycle = Cycle(
            id = 9001L,
            name = "Holiday Cut",
            startDate = cycleStart,
            endDate = cycleEnd,
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 79.0,
            targetWeightKg = 72.0
        )

        // 1. All 4 horizons available matching shared spec numbers:
        // Current weight = 75.1 kg -> remaining = 3.1 kg, Required = -3.1 / (57/7) = -0.3807 -> -0.38 kg/wk
        // 7D  = -0.49 kg/wk (t-7  = 75.59), rolling avg = 75.1 kg
        // 14D = -0.35 kg/wk (t-14 = 75.80), rolling avg = 75.3 kg
        // 21D = -0.31 kg/wk (t-21 = 76.03), rolling avg = 75.5 kg
        // 28D = -0.31 kg/wk (t-28 = 76.34), rolling avg = 75.6 kg
        // Weighted (4:3:2:1): pace = -0.39 kg/wk, weight = (4*75.1 + 3*75.3 + 2*75.5 + 1*75.6)/10 = 75.29 -> 75.3 kg
        val fullEntries = listOf(
            WeightEntry(date = today.minusDays(28), weightKg = 76.34, updatedAtMillis = 1L),
            WeightEntry(date = today.minusDays(21), weightKg = 76.03, updatedAtMillis = 2L),
            WeightEntry(date = today.minusDays(14), weightKg = 75.80, updatedAtMillis = 3L),
            WeightEntry(date = today.minusDays(7), weightKg = 75.59, updatedAtMillis = 4L),
            WeightEntry(date = today, weightKg = 75.10, updatedAtMillis = 5L)
        )

        val fullState = FatLossAnalytics.computeMultiHorizonForecast(fullEntries, cycle, today, weightUnit = "kg") as MultiHorizonForecastState.Active
        assertEquals("7D (-0.49 kg/wk · 75.1 kg)", fullState.rows[0].formatLeftLabel())
        assertEquals("14D (-0.35 kg/wk · 75.3 kg)", fullState.rows[1].formatLeftLabel())
        assertEquals("21D (-0.31 kg/wk · 75.5 kg)", fullState.rows[2].formatLeftLabel())
        assertEquals("28D (-0.31 kg/wk · 75.6 kg)", fullState.rows[3].formatLeftLabel())
        val weightedFull = fullState.weightedAverageRow
        assertTrue(weightedFull.isWeightedAverage)
        assertEquals("Weighted Average", weightedFull.formatLeftLabel())
        assertTrue(weightedFull.state is HorizonRowState.Projected)
        val projWeightedFull = weightedFull.state as HorizonRowState.Projected
        assertEquals("-0.39 kg/wk", projWeightedFull.paceDisplay2)
        assertEquals("75.3 kg", projWeightedFull.averageWeightDisplay)
        assertEquals(0.39, projWeightedFull.velocity2InUnit, 1e-6)
        // 3.1 / 0.39 = 7.9487 -> 7.9 wks (8.1w left -> -0.2w ahead -> On time (-0.2w))
        assertEquals(7.9, projWeightedFull.weeks, 1e-6)
        assertTrue(projWeightedFull.isOnTrack)
        assertEquals("On time (-0.2w)", projWeightedFull.badgeText)
        assertEquals(
            "(Weighted pace of -0.39 kg/wk · 75.3 kg · 7.9 wks · 26 Dec 2026)",
            weightedFull.formatWeightedSummary()
        )

        // 2. Partial horizon availability (only 7D, 14D, 21D available; 28D null -> weights 4+3+2 = 9):
        // (-0.49*4 + -0.35*3 + -0.31*2) / 9 = (-1.96 - 1.05 - 0.62) / 9 = -3.63 / 9 = -0.4033 -> -0.40 kg/wk
        val partialCycle = cycle.copy(startDate = today.minusDays(24))
        val partialEntries = fullEntries.drop(1)
        val partialState = FatLossAnalytics.computeMultiHorizonForecast(partialEntries, partialCycle, today, weightUnit = "kg") as MultiHorizonForecastState.Active
        val projPartial = partialState.weightedAverageRow.state as HorizonRowState.Projected
        assertEquals("-0.40 kg/wk", projPartial.paceDisplay2)
        assertEquals("75.3 kg", projPartial.averageWeightDisplay)
        assertEquals(0.40, projPartial.velocity2InUnit, 1e-6)
        // 3.1 / 0.40 = 7.75 -> 7.8 wks (-0.3w ahead)
        assertEquals(7.8, projPartial.weeks, 1e-6)
        assertEquals("On time (-0.3w)", projPartial.badgeText)

        // 3. Signed-rate blending when 7D is gaining (+0.10 kg/wk) while 14D (-0.30), 21D (-0.35), 28D (-0.40) are in deficit:
        // (4*+0.10 + 3*-0.30 + 2*-0.35 + 1*-0.40) / 10 = (0.40 - 0.90 - 0.70 - 0.40) / 10 = -1.60 / 10 = -0.16 kg/wk
        val signedEntries = listOf(
            WeightEntry(date = today.minusDays(28), weightKg = 76.70, updatedAtMillis = 1L), // 28D: (75.10 - 76.70)/4 = -0.40
            WeightEntry(date = today.minusDays(21), weightKg = 76.15, updatedAtMillis = 2L), // 21D: (75.10 - 76.15)/3 = -0.35
            WeightEntry(date = today.minusDays(14), weightKg = 75.70, updatedAtMillis = 3L), // 14D: (75.10 - 75.70)/2 = -0.30
            WeightEntry(date = today.minusDays(7), weightKg = 75.00, updatedAtMillis = 4L),  // 7D:  (75.10 - 75.00)/1 = +0.10
            WeightEntry(date = today, weightKg = 75.10, updatedAtMillis = 5L)
        )
        val signedState = FatLossAnalytics.computeMultiHorizonForecast(signedEntries, cycle, today, weightUnit = "kg") as MultiHorizonForecastState.Active
        assertTrue(signedState.rows[0].state is HorizonRowState.Stalled) // 7D is Stalled
        assertTrue(signedState.weightedAverageRow.state is HorizonRowState.Projected) // Weighted Average still projects!
        val projSigned = signedState.weightedAverageRow.state as HorizonRowState.Projected
        assertEquals("-0.16 kg/wk", projSigned.paceDisplay2)

        // 4. Stalled Weighted Average when blended rate is gaining (+0.20 kg/wk):
        val stalledCycle = cycle.copy(startDate = today.minusDays(7), startingWeightKg = 74.90)
        val stalledEntries = listOf(
            WeightEntry(date = today.minusDays(7), weightKg = 74.90, updatedAtMillis = 1L),
            WeightEntry(date = today, weightKg = 75.10, updatedAtMillis = 2L)
        )
        val stalledState = FatLossAnalytics.computeMultiHorizonForecast(stalledEntries, stalledCycle, today, weightUnit = "kg") as MultiHorizonForecastState.Active
        assertEquals(
            HorizonRowState.Stalled(windowDays = 0, paceDisplay2 = "+0.20 kg/wk", averageWeightDisplay = "75.1 kg"),
            stalledState.weightedAverageRow.state
        )
        assertEquals(
            "(Weighted pace of +0.20 kg/wk · 75.1 kg · Pace stalled)",
            stalledState.weightedAverageRow.formatWeightedSummary()
        )

        // 5. Imperial (lbs) reconciliation:
        val lbsState = FatLossAnalytics.computeMultiHorizonForecast(fullEntries, cycle, today, weightUnit = "lbs") as MultiHorizonForecastState.Active
        val projLbs = lbsState.weightedAverageRow.state as HorizonRowState.Projected
        assertTrue(projLbs.paceDisplay2.endsWith("lbs/wk"))
        assertEquals("166.0 lbs", projLbs.averageWeightDisplay)
        assertEquals(
            FatLossAnalytics.round1(lbsState.remainingWeightInUnit / projLbs.velocity2InUnit),
            projLbs.weeks,
            1e-6
        )

        // 6. Imperial noise deadband: -0.04 kg/wk (-0.09 lbs/wk) is within the kg-equivalent noise threshold
        // (Stalled), but the signed display must still match the 7D row's formatDisplay2 output.
        val deadbandCycle = cycle.copy(startDate = today.minusDays(7), startingWeightKg = 75.14)
        val deadbandEntries = listOf(
            WeightEntry(date = today.minusDays(7), weightKg = 75.14, updatedAtMillis = 1L),
            WeightEntry(date = today, weightKg = 75.10, updatedAtMillis = 2L)
        )
        val deadbandState = FatLossAnalytics.computeMultiHorizonForecast(deadbandEntries, deadbandCycle, today, weightUnit = "lbs") as MultiHorizonForecastState.Active
        assertEquals(
            HorizonRowState.Stalled(windowDays = 7, paceDisplay2 = "-0.09 lbs/wk", averageWeightDisplay = "165.6 lbs"),
            deadbandState.rows[0].state
        )
        assertEquals(
            HorizonRowState.Stalled(windowDays = 0, paceDisplay2 = "-0.09 lbs/wk", averageWeightDisplay = "165.6 lbs"),
            deadbandState.weightedAverageRow.state
        )
    }

    // =========================================================================
    // Feature 016: Universal Cycle Weight Tracking & Multi-Horizon Momentum Engine
    // =========================================================================

    @Test
    fun `feature 016 - interpolateDailyWeightTimeline - Friday 80kg to Friday 76_5kg linear interpolation and edit-delete reactivity`() {
        val fri1 = LocalDate.of(2026, 10, 2) // Friday Day 1
        val fri2 = LocalDate.of(2026, 10, 9) // Friday Day 8 (+7d)
        val initialEntries = listOf(
            WeightEntry(date = fri1, weightKg = 80.0, updatedAtMillis = 1L),
            WeightEntry(date = fri2, weightKg = 76.5, updatedAtMillis = 2L)
        )

        val timeline = FatLossAnalytics.interpolateDailyWeightTimeline(initialEntries, referenceDate = fri2)
        assertEquals(8, timeline.size)

        // Day 1 (Fri): 80.0 REAL
        assertEquals(fri1, timeline[0].date)
        assertEquals(80.0, timeline[0].weightKg, 1e-6)
        assertEquals(WeightMeasureSource.REAL, timeline[0].source)

        // Days 2..7 (Sat..Thu): 79.5, 79.0, 78.5, 78.0, 77.5, 77.0 THEORETICAL (-0.5 kg/day)
        val expectedTheoretical = listOf(79.5, 79.0, 78.5, 78.0, 77.5, 77.0)
        for (i in expectedTheoretical.indices) {
            val point = timeline[i + 1]
            assertEquals(fri1.plusDays((i + 1).toLong()), point.date)
            assertEquals(expectedTheoretical[i], point.weightKg, 1e-6)
            assertEquals(WeightMeasureSource.THEORETICAL, point.source)
        }

        // Day 8 (Fri): 76.5 REAL
        assertEquals(fri2, timeline[7].date)
        assertEquals(76.5, timeline[7].weightKg, 1e-6)
        assertEquals(WeightMeasureSource.REAL, timeline[7].source)

        // Now athlete logs/edits Tuesday (Day 5, +4d) as REAL 77.8 kg
        val tue = fri1.plusDays(4)
        val withTuesdayReal = initialEntries + WeightEntry(date = tue, weightKg = 77.8, updatedAtMillis = 3L)
        val timelineWithTue = FatLossAnalytics.interpolateDailyWeightTimeline(withTuesdayReal, referenceDate = fri2)
        assertEquals(8, timelineWithTue.size)
        assertEquals(WeightMeasureSource.REAL, timelineWithTue[4].source)
        assertEquals(77.8, timelineWithTue[4].weightKg, 1e-6)
        // Segment 1 (Fri 80.0 -> Tue 77.8 over 4 days = -0.55/day): Sat=79.45, Sun=78.90, Mon=78.35
        assertEquals(79.45, timelineWithTue[1].weightKg, 1e-6)
        assertEquals(78.90, timelineWithTue[2].weightKg, 1e-6)
        assertEquals(78.35, timelineWithTue[3].weightKg, 1e-6)
        // Segment 2 (Tue 77.8 -> Fri 76.5 over 3 days = -0.4333.../day): Wed=77.3666..., Thu=76.9333...
        assertEquals(77.8 + (76.5 - 77.8) / 3.0, timelineWithTue[5].weightKg, 1e-6)
        assertEquals(77.8 + 2.0 * (76.5 - 77.8) / 3.0, timelineWithTue[6].weightKg, 1e-6)

        // Now athlete soft-deletes Tuesday -> reverts immediately to -0.5 kg/day across all 6 intermediate days
        val withTuesdayDeleted = initialEntries + WeightEntry(
            date = tue,
            weightKg = 77.8,
            updatedAtMillis = 4L,
            deletedAtMillis = 100L
        )
        val timelineReverted = FatLossAnalytics.interpolateDailyWeightTimeline(withTuesdayDeleted, referenceDate = fri2)
        for (i in expectedTheoretical.indices) {
            assertEquals(expectedTheoretical[i], timelineReverted[i + 1].weightKg, 1e-6)
            assertEquals(WeightMeasureSource.THEORETICAL, timelineReverted[i + 1].source)
        }
    }

    @Test
    fun `feature 016 - computeDailyHorizonSnapshots - cold start cumulative expansion days 1 to 28 and 3_4_2_1 composite`() {
        val start = LocalDate.of(2026, 10, 1)
        val entries = (0 until 28).map { d ->
            WeightEntry(date = start.plusDays(d.toLong()), weightKg = 80.0 - d * 0.1, updatedAtMillis = (d + 1).toLong())
        }
        val timeline = FatLossAnalytics.interpolateDailyWeightTimeline(entries)
        val snapshots = FatLossAnalytics.computeDailyHorizonSnapshots(timeline)
        assertEquals(28, snapshots.size)

        // Day 1 (idx 0): 7D = 14D = 21D = 28D = WeeklyBW = 80.0
        val s1 = snapshots[0]
        assertEquals(80.0, s1.avg7dKg, 1e-6)
        assertEquals(80.0, s1.avg14dKg, 1e-6)
        assertEquals(80.0, s1.avg21dKg, 1e-6)
        assertEquals(80.0, s1.avg28dKg, 1e-6)
        assertEquals(80.0, s1.weeklyBodyWeightKg, 1e-6)

        // Day 7 (idx 6): all 4 horizons average Days 1..7 (80.0..79.4 -> mean 79.7)
        val s7 = snapshots[6]
        assertEquals(79.7, s7.avg7dKg, 1e-6)
        assertEquals(79.7, s7.avg14dKg, 1e-6)
        assertEquals(79.7, s7.avg21dKg, 1e-6)
        assertEquals(79.7, s7.avg28dKg, 1e-6)
        assertEquals(79.7, s7.weeklyBodyWeightKg, 1e-6)

        // Day 8 (idx 7): 7D averages Days 2..8 (79.9..79.3 -> mean 79.6), while 14D/21D/28D average Days 1..8 (mean 79.65)
        val s8 = snapshots[7]
        assertEquals(79.6, s8.avg7dKg, 1e-6)
        assertEquals(79.65, s8.avg14dKg, 1e-6)
        assertEquals(79.65, s8.avg21dKg, 1e-6)
        assertEquals(79.65, s8.avg28dKg, 1e-6)
        val expectedBwDay8 = (3.0 * 79.6 + 4.0 * 79.65 + 2.0 * 79.65 + 1.0 * 79.65) / 10.0
        assertEquals(expectedBwDay8, s8.weeklyBodyWeightKg, 1e-6)

        // Day 15 (idx 14): 7D averages Days 9..15, 14D averages Days 2..15, 21D & 28D average Days 1..15
        val s15 = snapshots[14]
        assertEquals(78.9, s15.avg7dKg, 1e-6)
        assertEquals(79.25, s15.avg14dKg, 1e-6)
        assertEquals(79.3, s15.avg21dKg, 1e-6)
        assertEquals(79.3, s15.avg28dKg, 1e-6)
    }

    @Test
    fun `feature 016 - computeCycleMomentumState - calibration gate, diagnostic zones, compounded finish projection, and strength cycle support`() {
        val start = LocalDate.of(2026, 10, 1)
        val finish = start.plusWeeks(8)
        val strengthCycle = Cycle(
            id = 1601L,
            name = "Strength Recomp",
            startDate = start,
            endDate = finish,
            type = CycleType.STRENGTH_WEIGHTLIFTING,
            subcycleType = WeightSubcycleType.RECOMPOSITION
        )

        // 1. Calibration gate on Day 5 (< 8 days)
        val day5 = start.plusDays(4)
        val entries5 = listOf(
            WeightEntry(date = start, weightKg = 80.0, updatedAtMillis = 1L),
            WeightEntry(date = day5, weightKg = 79.6, updatedAtMillis = 2L)
        )
        val calibratingState = FatLossAnalytics.computeCycleMomentumState(entries5, strengthCycle, day5) as CycleMomentumState.Active
        assertTrue(calibratingState.isCalibrating)
        assertEquals(5, calibratingState.calibrationDay)
        assertNull(calibratingState.weeklyBodyWeightRow.weeklyMomentumPct)
        assertEquals(CorridorComplianceStatus.CALIBRATING, calibratingState.weeklyBodyWeightRow.complianceStatus)
        assertEquals("Calibrating (Day 5/8)", calibratingState.weeklyBodyWeightRow.statusLabel)

        // 2. Calibrated on Day 8 with Friday 80.0 -> Friday 76.5 (-3.5 kg over 7 days -> Possible muscle loss < -1.00%)
        val day8 = start.plusDays(7)
        val steepEntries = listOf(
            WeightEntry(date = start, weightKg = 80.0, updatedAtMillis = 1L),
            WeightEntry(date = day8, weightKg = 76.5, updatedAtMillis = 2L)
        )
        val steepState = FatLossAnalytics.computeCycleMomentumState(steepEntries, strengthCycle, day8) as CycleMomentumState.Active
        assertFalse(steepState.isCalibrating)
        assertNotNull(steepState.weeklyBodyWeightRow.weeklyMomentumPct)
        assertTrue(steepState.weeklyBodyWeightRow.weeklyMomentumPct!! < -1.00)
        assertEquals(MomentumZone.POSSIBLE_MUSCLE_LOSS, steepState.weeklyBodyWeightRow.zone)
        assertEquals(CorridorComplianceStatus.POSSIBLE_MUSCLE_LOSS, steepState.weeklyBodyWeightRow.complianceStatus)
        assertEquals(MomentumSeverity.CRITICAL_RED, steepState.weeklyBodyWeightRow.severity)
        assertEquals("Possible muscle loss", steepState.weeklyBodyWeightRow.statusLabel)
        assertEquals("Losing faster than -1.00%/wk. High risk of lean muscle loss.", steepState.weeklyBodyWeightRow.diagnosticMessage)

        // 3. Compounded finish weight projections for all 3 subcycle types (Fat Loss, Recomposition, Muscle Gain)
        assertEquals(3, steepState.allSubcyclePreviews.size)
        val bwWeekly = steepState.weeklyBodyWeightRow.currentWeightKg
        val weeksLeft = steepState.weeksRemaining
        val recompPreview = steepState.activeProjection
        assertEquals(WeightSubcycleType.RECOMPOSITION, recompPreview.subcycleType)
        assertEquals(bwWeekly * Math.pow(1.0 - 0.0025, weeksLeft), recompPreview.projectedMinWeightKg, 1e-4)
        assertEquals(bwWeekly * Math.pow(1.0 + 0.0025, weeksLeft), recompPreview.projectedMaxWeightKg, 1e-4)
        assertTrue(steepState.subtypeTargetHeaderText.startsWith("Optimal Range: -0.25% to +0.25%/wk"))
    }

    @Test
    fun `feature 016 - interpolateDailyWeightTimeline - same-day dedupe, future exclusion and trailing hold to referenceDate`() {
        val d1 = LocalDate.of(2026, 10, 1)
        val d3 = d1.plusDays(2)
        val reference = d1.plusDays(4)
        val entries = listOf(
            WeightEntry(date = d1, weightKg = 81.0, updatedAtMillis = 1L),
            WeightEntry(date = d1, weightKg = 80.0, updatedAtMillis = 5L), // latest same-day edit wins
            WeightEntry(date = d3, weightKg = 79.0, updatedAtMillis = 6L),
            WeightEntry(date = reference.plusDays(1), weightKg = 70.0, updatedAtMillis = 7L), // after referenceDate
            WeightEntry(date = d1.plusDays(1), weightKg = 60.0, updatedAtMillis = 8L, deletedAtMillis = 9L) // tombstoned
        )

        val timeline = FatLossAnalytics.interpolateDailyWeightTimeline(entries, referenceDate = reference)

        assertEquals(5, timeline.size)
        assertEquals(80.0, timeline[0].weightKg, 1e-9)
        assertEquals(WeightMeasureSource.REAL, timeline[0].source)
        assertEquals(79.5, timeline[1].weightKg, 1e-9)
        assertEquals(WeightMeasureSource.THEORETICAL, timeline[1].source)
        assertEquals(79.0, timeline[2].weightKg, 1e-9)
        assertEquals(WeightMeasureSource.REAL, timeline[2].source)
        // Trailing unlogged days hold the latest REAL weight as THEORETICAL up to referenceDate
        assertEquals(listOf(79.0, 79.0), timeline.drop(3).map { it.weightKg })
        assertTrue(timeline.drop(3).all { it.source == WeightMeasureSource.THEORETICAL })
        assertEquals(reference, timeline.last().date)

        assertTrue(FatLossAnalytics.interpolateDailyWeightTimeline(emptyList(), referenceDate = reference).isEmpty())
    }

    @Test
    fun `feature 016 - corridor gauge position and compliance labels across subcycle types`() {
        val recomp = WeightSubcycleType.RECOMPOSITION
        assertEquals(0.5f, FatLossAnalytics.computeCorridorGaugePosition(null, recomp), 1e-6f)
        assertEquals(0.15f, FatLossAnalytics.computeCorridorGaugePosition(-1.00, recomp), 1e-6f)
        assertEquals(0.375f, FatLossAnalytics.computeCorridorGaugePosition(recomp.minWeeklyPct, recomp), 1e-6f)
        assertEquals(0.50f, FatLossAnalytics.computeCorridorGaugePosition(0.0, recomp), 1e-6f)
        assertEquals(0.625f, FatLossAnalytics.computeCorridorGaugePosition(recomp.maxWeeklyPct, recomp), 1e-6f)
        assertEquals(0.85f, FatLossAnalytics.computeCorridorGaugePosition(0.75, recomp), 1e-6f)
        assertEquals(0.0f, FatLossAnalytics.computeCorridorGaugePosition(-5.0, recomp), 1e-6f)
        assertEquals(1.0f, FatLossAnalytics.computeCorridorGaugePosition(5.0, recomp), 1e-6f)
        assertTrue(FatLossAnalytics.computeCorridorGaugePosition(-0.50, recomp) < 0.375f)
        assertTrue(FatLossAnalytics.computeCorridorGaugePosition(0.50, recomp) > 0.625f)

        assertEquals(
            CorridorComplianceStatus.CALIBRATING to "Calibrating (Day 3/8)",
            FatLossAnalytics.classifyCorridorCompliance(null, recomp, calibrationDay = 3)
        )
        assertEquals(
            CorridorComplianceStatus.WARNING_FAT_LOSS_PHASE to "Warning: Fat loss phase",
            FatLossAnalytics.classifyCorridorCompliance(-0.50, recomp)
        )
        assertEquals(
            CorridorComplianceStatus.WARNING_MUSCLE_GAIN_PHASE to "Warning: Muscle gain phase",
            FatLossAnalytics.classifyCorridorCompliance(0.50, recomp)
        )
        assertEquals(
            CorridorComplianceStatus.OUT_OF_MUSCLE_GAIN_RANGE to "Out of muscle gain range",
            FatLossAnalytics.classifyCorridorCompliance(0.0, WeightSubcycleType.MUSCLE_GAIN)
        )
        assertEquals(
            CorridorComplianceStatus.OUT_OF_FAT_LOSS_RANGE to "Out of fat loss range",
            FatLossAnalytics.classifyCorridorCompliance(0.0, WeightSubcycleType.FAT_LOSS)
        )
        assertEquals(
            CorridorComplianceStatus.ON_TARGET to "Optimal",
            FatLossAnalytics.classifyCorridorCompliance(-1.0, WeightSubcycleType.FAT_LOSS)
        )
        assertEquals(
            CorridorComplianceStatus.POSSIBLE_MUSCLE_LOSS to "Possible muscle loss",
            FatLossAnalytics.classifyCorridorCompliance(-1.01, WeightSubcycleType.FAT_LOSS)
        )
        assertEquals(
            CorridorComplianceStatus.SUBOPTIMAL_MUSCLE_GAIN to "Suboptimal muscle gain",
            FatLossAnalytics.classifyCorridorCompliance(0.76, WeightSubcycleType.MUSCLE_GAIN)
        )
        assertEquals(MomentumZone.CALIBRATING, FatLossAnalytics.classifyMomentumZone(null))
        assertEquals(MomentumZone.POSSIBLE_MUSCLE_LOSS, FatLossAnalytics.classifyMomentumZone(-1.01))
        assertEquals(MomentumZone.FAT_LOSS, FatLossAnalytics.classifyMomentumZone(-1.00))
        assertEquals(MomentumZone.RECOMPOSITION, FatLossAnalytics.classifyMomentumZone(-0.25))
        assertEquals(MomentumZone.RECOMPOSITION, FatLossAnalytics.classifyMomentumZone(0.25))
        assertEquals(MomentumZone.MUSCLE_GAIN, FatLossAnalytics.classifyMomentumZone(0.26))
        assertEquals(MomentumZone.MUSCLE_GAIN, FatLossAnalytics.classifyMomentumZone(0.75))
        assertEquals(MomentumZone.SUBOPTIMAL_MUSCLE_GAIN, FatLossAnalytics.classifyMomentumZone(0.76))
    }

    @Test
    fun `feature 017 - strict mathematical inequality matrix and 5-zone velocity spectrum across Fat Loss, Recomposition, and Muscle Gain`() {
        // 1. FAT_LOSS strict boundaries
        val fatLossTooFast = FatLossAnalytics.evaluateCorridorDiagnostic(-1.01, WeightSubcycleType.FAT_LOSS)
        assertEquals(CorridorComplianceStatus.POSSIBLE_MUSCLE_LOSS, fatLossTooFast.status)
        assertEquals(MomentumSeverity.CRITICAL_RED, fatLossTooFast.severity)
        assertEquals("Possible muscle loss", fatLossTooFast.badgeLabel)
        assertEquals("Losing faster than -1.00%/wk. High risk of lean muscle loss.", fatLossTooFast.diagnosticMessage)

        val fatLossLowerInclusive = FatLossAnalytics.evaluateCorridorDiagnostic(-1.00, WeightSubcycleType.FAT_LOSS)
        assertEquals(CorridorComplianceStatus.ON_TARGET, fatLossLowerInclusive.status)
        assertEquals(MomentumSeverity.OPTIMAL_GREEN, fatLossLowerInclusive.severity)
        assertEquals("Optimal", fatLossLowerInclusive.badgeLabel)
        assertNull(fatLossLowerInclusive.diagnosticMessage)

        val fatLossUpperInclusive = FatLossAnalytics.evaluateCorridorDiagnostic(-0.25, WeightSubcycleType.FAT_LOSS)
        assertEquals(CorridorComplianceStatus.ON_TARGET, fatLossUpperInclusive.status)
        assertEquals(MomentumSeverity.OPTIMAL_GREEN, fatLossUpperInclusive.severity)
        assertEquals("Optimal", fatLossUpperInclusive.badgeLabel)
        assertNull(fatLossUpperInclusive.diagnosticMessage)

        val fatLossSlowPace = FatLossAnalytics.evaluateCorridorDiagnostic(-0.15, WeightSubcycleType.FAT_LOSS)
        assertEquals(CorridorComplianceStatus.SLOW_FAT_LOSS_PACE, fatLossSlowPace.status)
        assertEquals(MomentumSeverity.WARNING_AMBER, fatLossSlowPace.severity)
        assertEquals("Slow fat loss pace", fatLossSlowPace.badgeLabel)
        assertEquals("Deficit is below -0.25%/wk. Increase deficit slightly to hit target range.", fatLossSlowPace.diagnosticMessage)

        val fatLossZero = FatLossAnalytics.evaluateCorridorDiagnostic(0.00, WeightSubcycleType.FAT_LOSS)
        assertEquals(CorridorComplianceStatus.OUT_OF_FAT_LOSS_RANGE, fatLossZero.status)
        assertEquals(MomentumSeverity.CRITICAL_RED, fatLossZero.severity)
        assertEquals("Out of fat loss range", fatLossZero.badgeLabel)
        assertEquals("Weight is stable or increasing. You are outside a caloric deficit.", fatLossZero.diagnosticMessage)

        val fatLossUpperGlobal = FatLossAnalytics.evaluateCorridorDiagnostic(0.75, WeightSubcycleType.FAT_LOSS)
        assertEquals(CorridorComplianceStatus.OUT_OF_FAT_LOSS_RANGE, fatLossUpperGlobal.status)
        assertEquals(MomentumSeverity.CRITICAL_RED, fatLossUpperGlobal.severity)

        val fatLossExcessiveGain = FatLossAnalytics.evaluateCorridorDiagnostic(0.76, WeightSubcycleType.FAT_LOSS)
        assertEquals(CorridorComplianceStatus.SUBOPTIMAL_MUSCLE_GAIN, fatLossExcessiveGain.status)
        assertEquals(MomentumSeverity.CRITICAL_RED, fatLossExcessiveGain.severity)
        assertEquals("Suboptimal muscle gain", fatLossExcessiveGain.badgeLabel)
        assertEquals("Gaining faster than +0.75%/wk. Surplus exceeds optimal muscle synthesis rate.", fatLossExcessiveGain.diagnosticMessage)

        // 2. RECOMPOSITION strict boundaries
        val recompTooFastLoss = FatLossAnalytics.evaluateCorridorDiagnostic(-1.01, WeightSubcycleType.RECOMPOSITION)
        assertEquals(CorridorComplianceStatus.POSSIBLE_MUSCLE_LOSS, recompTooFastLoss.status)

        val recompFatLossSlipLower = FatLossAnalytics.evaluateCorridorDiagnostic(-1.00, WeightSubcycleType.RECOMPOSITION)
        assertEquals(CorridorComplianceStatus.WARNING_FAT_LOSS_PHASE, recompFatLossSlipLower.status)
        assertEquals(MomentumSeverity.WARNING_AMBER, recompFatLossSlipLower.severity)
        assertEquals("Warning: Fat loss phase", recompFatLossSlipLower.badgeLabel)
        assertEquals("Pace is below -0.25%/wk. Warning: You are currently in a fat loss phase.", recompFatLossSlipLower.diagnosticMessage)

        val recompLowerInclusive = FatLossAnalytics.evaluateCorridorDiagnostic(-0.25, WeightSubcycleType.RECOMPOSITION)
        assertEquals(CorridorComplianceStatus.ON_TARGET, recompLowerInclusive.status)
        assertEquals(MomentumSeverity.OPTIMAL_GREEN, recompLowerInclusive.severity)
        assertEquals("Optimal", recompLowerInclusive.badgeLabel)
        assertNull(recompLowerInclusive.diagnosticMessage)

        val recompUpperInclusive = FatLossAnalytics.evaluateCorridorDiagnostic(0.25, WeightSubcycleType.RECOMPOSITION)
        assertEquals(CorridorComplianceStatus.ON_TARGET, recompUpperInclusive.status)
        assertNull(recompUpperInclusive.diagnosticMessage)

        val recompMuscleGainSlip = FatLossAnalytics.evaluateCorridorDiagnostic(0.50, WeightSubcycleType.RECOMPOSITION)
        assertEquals(CorridorComplianceStatus.WARNING_MUSCLE_GAIN_PHASE, recompMuscleGainSlip.status)
        assertEquals(MomentumSeverity.WARNING_AMBER, recompMuscleGainSlip.severity)
        assertEquals("Warning: Muscle gain phase", recompMuscleGainSlip.badgeLabel)
        assertEquals("Pace exceeds +0.25%/wk. Warning: You are currently in a muscle gain phase.", recompMuscleGainSlip.diagnosticMessage)

        val recompMuscleGainSlipUpper = FatLossAnalytics.evaluateCorridorDiagnostic(0.75, WeightSubcycleType.RECOMPOSITION)
        assertEquals(CorridorComplianceStatus.WARNING_MUSCLE_GAIN_PHASE, recompMuscleGainSlipUpper.status)

        val recompSuboptimalGain = FatLossAnalytics.evaluateCorridorDiagnostic(0.76, WeightSubcycleType.RECOMPOSITION)
        assertEquals(CorridorComplianceStatus.SUBOPTIMAL_MUSCLE_GAIN, recompSuboptimalGain.status)

        // 3. MUSCLE_GAIN strict boundaries
        val muscleGainTooFastLoss = FatLossAnalytics.evaluateCorridorDiagnostic(-1.01, WeightSubcycleType.MUSCLE_GAIN)
        assertEquals(CorridorComplianceStatus.POSSIBLE_MUSCLE_LOSS, muscleGainTooFastLoss.status)

        val muscleGainOutLower = FatLossAnalytics.evaluateCorridorDiagnostic(-1.00, WeightSubcycleType.MUSCLE_GAIN)
        assertEquals(CorridorComplianceStatus.OUT_OF_MUSCLE_GAIN_RANGE, muscleGainOutLower.status)
        assertEquals(MomentumSeverity.CRITICAL_RED, muscleGainOutLower.severity)
        assertEquals("Out of muscle gain range", muscleGainOutLower.badgeLabel)
        assertEquals("Weight is stable or dropping. Caloric surplus required for muscle gain.", muscleGainOutLower.diagnosticMessage)

        val muscleGainOutZero = FatLossAnalytics.evaluateCorridorDiagnostic(0.00, WeightSubcycleType.MUSCLE_GAIN)
        assertEquals(CorridorComplianceStatus.OUT_OF_MUSCLE_GAIN_RANGE, muscleGainOutZero.status)
        assertEquals(MomentumSeverity.CRITICAL_RED, muscleGainOutZero.severity)

        val muscleGainSlowPace = FatLossAnalytics.evaluateCorridorDiagnostic(0.15, WeightSubcycleType.MUSCLE_GAIN)
        assertEquals(CorridorComplianceStatus.SLOW_MUSCLE_GAIN_PACE, muscleGainSlowPace.status)
        assertEquals(MomentumSeverity.WARNING_AMBER, muscleGainSlowPace.severity)
        assertEquals("Slow muscle gain pace", muscleGainSlowPace.badgeLabel)
        assertEquals("Surplus is below +0.25%/wk. Increase intake slightly to optimize growth.", muscleGainSlowPace.diagnosticMessage)

        val muscleGainLowerInclusive = FatLossAnalytics.evaluateCorridorDiagnostic(0.25, WeightSubcycleType.MUSCLE_GAIN)
        assertEquals(CorridorComplianceStatus.ON_TARGET, muscleGainLowerInclusive.status)
        assertEquals(MomentumSeverity.OPTIMAL_GREEN, muscleGainLowerInclusive.severity)
        assertEquals("Optimal", muscleGainLowerInclusive.badgeLabel)
        assertNull(muscleGainLowerInclusive.diagnosticMessage)

        val muscleGainUpperInclusive = FatLossAnalytics.evaluateCorridorDiagnostic(0.75, WeightSubcycleType.MUSCLE_GAIN)
        assertEquals(CorridorComplianceStatus.ON_TARGET, muscleGainUpperInclusive.status)
        assertNull(muscleGainUpperInclusive.diagnosticMessage)

        val muscleGainSuboptimal = FatLossAnalytics.evaluateCorridorDiagnostic(0.76, WeightSubcycleType.MUSCLE_GAIN)
        assertEquals(CorridorComplianceStatus.SUBOPTIMAL_MUSCLE_GAIN, muscleGainSuboptimal.status)
        assertEquals(MomentumSeverity.CRITICAL_RED, muscleGainSuboptimal.severity)
        assertEquals("Suboptimal muscle gain", muscleGainSuboptimal.badgeLabel)

        // 4. Classification uses the displayed 2-decimal momentum (rendered as %.2f%%/wk), so a reading
        //    shown as "-0.25%/wk" or "-1.00%/wk" never contradicts its badge (MCP server parity).
        assertEquals("-0.25%", FatLossAnalytics.formatSignedPercentage(-0.2549))
        assertEquals(
            CorridorComplianceStatus.ON_TARGET,
            FatLossAnalytics.evaluateCorridorDiagnostic(-0.2549, WeightSubcycleType.RECOMPOSITION).status
        )
        assertEquals(MomentumZone.RECOMPOSITION, FatLossAnalytics.classifyMomentumZone(-0.2549))
        assertEquals(
            CorridorComplianceStatus.ON_TARGET,
            FatLossAnalytics.evaluateCorridorDiagnostic(-1.004, WeightSubcycleType.FAT_LOSS).status
        )
        assertEquals(MomentumZone.FAT_LOSS, FatLossAnalytics.classifyMomentumZone(-1.004))
        assertEquals(
            CorridorComplianceStatus.POSSIBLE_MUSCLE_LOSS,
            FatLossAnalytics.evaluateCorridorDiagnostic(-1.006, WeightSubcycleType.FAT_LOSS).status
        )
        assertEquals(
            CorridorComplianceStatus.ON_TARGET,
            FatLossAnalytics.evaluateCorridorDiagnostic(0.7549, WeightSubcycleType.MUSCLE_GAIN).status
        )
        assertEquals(MomentumZone.MUSCLE_GAIN, FatLossAnalytics.classifyMomentumZone(0.7549))
        assertEquals(
            CorridorComplianceStatus.OUT_OF_MUSCLE_GAIN_RANGE,
            FatLossAnalytics.evaluateCorridorDiagnostic(0.0049, WeightSubcycleType.MUSCLE_GAIN).status
        )
    }

    @Test
    fun `feature 020 - computeEstimatedFinishWeights and computeCycleMomentumState - dual Momentum and Pace projections, calibration gate, bounds, and edge cases`() {
        // 1. Direct reference scenario (74.7 kg, -0.36 kg/wk, -0.47%/wk, 45 days / ~6.4w left)
        val ref = FatLossAnalytics.computeEstimatedFinishWeights(
            weeklyBodyWeightKg = 74.7,
            weeklyPaceKg = -0.36,
            weeklyMomentumPct = -0.47,
            weeksRemaining = 45.0 / 7.0,
            weightUnit = "kg"
        )!!
        assertEquals(72.5, FatLossAnalytics.round1(ref.momentumWeightInUnit), 1e-6)
        assertEquals(72.4, FatLossAnalytics.round1(ref.paceWeightInUnit), 1e-6)
        assertEquals(
            "Estimated Finish Weight: 72.5 kg (Momentum) · 72.4 kg (Pace)",
            FatLossAnalytics.formatEstimatedFinishWeightText(ref, "kg")
        )

        // 2. Calibration gate (< 8 days): null finish weights in computeEstimatedFinishWeights and CycleMomentumState
        assertNull(FatLossAnalytics.computeEstimatedFinishWeights(80.0, null, null, 6.0, "kg"))
        val start = LocalDate.of(2026, 10, 1)
        val finish = start.plusWeeks(12)
        val fatLossCycle = Cycle(
            id = 2001L,
            name = "Autumn Cut",
            startDate = start,
            endDate = finish,
            type = CycleType.FAT_LOSS_BODYBUILDING,
            subcycleType = WeightSubcycleType.FAT_LOSS
        )
        val day5Entries = listOf(
            WeightEntry(date = start, weightKg = 80.0, updatedAtMillis = 1L),
            WeightEntry(date = start.plusDays(4), weightKg = 79.6, updatedAtMillis = 2L)
        )
        val calState = FatLossAnalytics.computeCycleMomentumState(day5Entries, fatLossCycle, start.plusDays(4)) as CycleMomentumState.Active
        assertTrue(calState.isCalibrating)
        assertNull(calState.weeklyBodyWeightRow.estimatedFinishMomentumKg)
        assertNull(calState.weeklyBodyWeightRow.estimatedFinishPaceKg)
        assertNull(calState.estimatedFinishWeightText)
        assertTrue(calState.horizonRows.all {
            it.estimatedFinishMomentumKg == null &&
                it.estimatedFinishMomentumInUnit == null &&
                it.estimatedFinishPaceKg == null &&
                it.estimatedFinishPaceInUnit == null
        })

        // 3. Calibrated cycle: composite row populated, 7D-28D horizon rows remain null, imperial lbs verified
        val day14 = start.plusDays(13)
        val steadyEntries = (0L..13L).map { offset ->
            WeightEntry(
                date = start.plusDays(offset),
                weightKg = 80.0 - offset * 0.06,
                updatedAtMillis = offset + 1L
            )
        }
        val activeKg = FatLossAnalytics.computeCycleMomentumState(steadyEntries, fatLossCycle, day14, "kg") as CycleMomentumState.Active
        assertFalse(activeKg.isCalibrating)
        val compositeKg = activeKg.weeklyBodyWeightRow
        assertNotNull(compositeKg.estimatedFinishMomentumInUnit)
        assertNotNull(compositeKg.estimatedFinishPaceInUnit)
        assertNotNull(activeKg.estimatedFinishWeightText)
        assertEquals(CorridorComplianceStatus.ON_TARGET, compositeKg.complianceStatus)
        // Optimal momentum must land inside Projected Finish Weight range
        val projMinKg = FatLossAnalytics.round1(activeKg.activeProjection.projectedMinWeightInUnit)
        val projMaxKg = FatLossAnalytics.round1(activeKg.activeProjection.projectedMaxWeightInUnit)
        val estMomKg = FatLossAnalytics.round1(compositeKg.estimatedFinishMomentumInUnit!!)
        assertTrue("Expected $estMomKg in [$projMinKg, $projMaxKg]", estMomKg in projMinKg..projMaxKg)
        assertTrue(activeKg.horizonRows.all {
            it.estimatedFinishMomentumKg == null && it.estimatedFinishPaceKg == null
        })

        val activeLbs = FatLossAnalytics.computeCycleMomentumState(steadyEntries, fatLossCycle, day14, "lbs") as CycleMomentumState.Active
        val projMinLbs = FatLossAnalytics.round1(activeLbs.activeProjection.projectedMinWeightInUnit)
        val projMaxLbs = FatLossAnalytics.round1(activeLbs.activeProjection.projectedMaxWeightInUnit)
        val estMomLbs = FatLossAnalytics.round1(activeLbs.weeklyBodyWeightRow.estimatedFinishMomentumInUnit!!)
        assertTrue("Expected $estMomLbs in [$projMinLbs, $projMaxLbs]", estMomLbs in projMinLbs..projMaxLbs)
        assertTrue(activeLbs.estimatedFinishWeightText!!.contains(" lbs (Momentum) · "))
        assertTrue(activeLbs.estimatedFinishWeightText!!.endsWith(" lbs (Pace)"))

        // 4. Exact corridor boundary reconciliation with Projected Finish Weight (-1.00%, -0.25%, +0.75%)
        val previewFatLoss = FatLossAnalytics.computeSubcyclePreviewProjection(80.0, WeightSubcycleType.FAT_LOSS, 6.0, "lbs")
        val lowerBound = FatLossAnalytics.computeEstimatedFinishWeights(80.0, -0.80, -1.004, 6.0, "lbs")!!
        val upperBound = FatLossAnalytics.computeEstimatedFinishWeights(80.0, -0.20, -0.254, 6.0, "lbs")!!
        assertEquals(
            FatLossAnalytics.round1(previewFatLoss.projectedMinWeightInUnit),
            FatLossAnalytics.round1(lowerBound.momentumWeightInUnit),
            1e-6
        )
        assertEquals(
            FatLossAnalytics.round1(previewFatLoss.projectedMaxWeightInUnit),
            FatLossAnalytics.round1(upperBound.momentumWeightInUnit),
            1e-6
        )

        // 5. Zero-velocity display rounding parity (no hidden drift when Pace rounds to 0.00 and Momentum to 0.00%)
        val tinyDrift = FatLossAnalytics.computeEstimatedFinishWeights(
            weeklyBodyWeightKg = 75.0,
            weeklyPaceKg = 0.002,
            weeklyMomentumPct = 0.004,
            weeksRemaining = 20.0,
            weightUnit = "lbs"
        )!!
        val bwLbs = WeightAnalytics.kgToLbs(75.0)
        assertEquals(FatLossAnalytics.round1(bwLbs), FatLossAnalytics.round1(tinyDrift.momentumWeightInUnit), 1e-6)
        assertEquals(FatLossAnalytics.round1(bwLbs), FatLossAnalytics.round1(tinyDrift.paceWeightInUnit), 1e-6)

        // 6. Completed cycle (daysRemaining <= 0) & open-ended cycle (endDate == null -> 8w from start) & 0.0 floor
        val completedState = FatLossAnalytics.computeCycleMomentumState(steadyEntries, fatLossCycle, finish.plusDays(3), "kg") as CycleMomentumState.Active
        assertTrue(completedState.isCycleComplete)
        assertEquals(
            FatLossAnalytics.round1(completedState.weeklyBodyWeightRow.currentWeightInUnit),
            FatLossAnalytics.round1(completedState.weeklyBodyWeightRow.estimatedFinishMomentumInUnit!!),
            1e-6
        )
        assertEquals(
            FatLossAnalytics.round1(completedState.weeklyBodyWeightRow.currentWeightInUnit),
            FatLossAnalytics.round1(completedState.weeklyBodyWeightRow.estimatedFinishPaceInUnit!!),
            1e-6
        )

        val openCycle = fatLossCycle.copy(endDate = null)
        val openState = FatLossAnalytics.computeCycleMomentumState(steadyEntries, openCycle, start.plusDays(13), "kg") as CycleMomentumState.Active
        assertTrue(openState.isOpenEndedCycle)
        assertEquals(start.plusWeeks(8), openState.finishDate)
        assertNotNull(openState.estimatedFinishWeightText)

        val extremeNeg = FatLossAnalytics.computeEstimatedFinishWeights(
            weeklyBodyWeightKg = 50.0,
            weeklyPaceKg = -20.0,
            weeklyMomentumPct = -120.0,
            weeksRemaining = 5.0,
            weightUnit = "kg"
        )!!
        assertEquals(0.0, extremeNeg.momentumWeightKg, 1e-9)
        assertEquals(0.0, extremeNeg.paceWeightKg, 1e-9)
    }

    @Test
    fun customHorizonWeights_recalculatesCompositeAndRespectsCycleOverridePrecedence() {
        val start = LocalDate.of(2026, 10, 1)
        val today = start.plusDays(29) // 30 daily points (day 1..30)
        // Steadily dropping 0.1 kg/day so all 4 horizons (7D, 14D, 21D, 28D) have distinct averages.
        val entries = (0..29).map { d ->
            WeightEntry(
                date = start.plusDays(d.toLong()),
                weightKg = 80.0 - d * 0.1,
                updatedAtMillis = 1_000L + d
            )
        }
        val timeline = FatLossAnalytics.interpolateDailyWeightTimeline(entries, referenceDate = today)

        // 7D Only (1:0:0:0) equals avg7dKg exactly
        val d7Weights = com.fractanomics.crosstraining.data.model.WeeklyBodyWeightPreset.SEVEN_DAY_ONLY.weights
        val d7Latest = FatLossAnalytics.computeDailyHorizonSnapshots(timeline, d7Weights).last()
        assertEquals(d7Latest.avg7dKg, d7Latest.weeklyBodyWeightKg, 1e-9)

        // 14D Only (0:1:0:0) equals avg14dKg exactly
        val d14Weights = com.fractanomics.crosstraining.data.model.WeeklyBodyWeightPreset.FOURTEEN_DAY_ONLY.weights
        val d14Latest = FatLossAnalytics.computeDailyHorizonSnapshots(timeline, d14Weights).last()
        assertEquals(d14Latest.avg14dKg, d14Latest.weeklyBodyWeightKg, 1e-9)

        // Smooth (1:2:3:4) > Smooth-Balanced (2:4:3:1) > Balanced (3:4:2:1) > Recent-Focused (4:3:2:1) on a falling trend
        val smooth = FatLossAnalytics.computeDailyHorizonSnapshots(
            timeline,
            com.fractanomics.crosstraining.data.model.WeeklyBodyWeightPreset.SMOOTH.weights
        ).last()
        val smoothBal = FatLossAnalytics.computeDailyHorizonSnapshots(
            timeline,
            com.fractanomics.crosstraining.data.model.WeeklyBodyWeightPreset.SMOOTH_BALANCED.weights
        ).last()
        val balanced = FatLossAnalytics.computeDailyHorizonSnapshots(timeline).last()
        val recent = FatLossAnalytics.computeDailyHorizonSnapshots(
            timeline,
            com.fractanomics.crosstraining.data.model.WeeklyBodyWeightPreset.RECENT_FOCUSED.weights
        ).last()
        assertTrue(smooth.weeklyBodyWeightKg > smoothBal.weeklyBodyWeightKg)
        assertTrue(smoothBal.weeklyBodyWeightKg > balanced.weeklyBodyWeightKg)
        assertTrue(balanced.weeklyBodyWeightKg > recent.weeklyBodyWeightKg)

        // Per-cycle override takes precedence over global default on a Strength cycle
        val globalDefault = com.fractanomics.crosstraining.data.model.WeeklyBodyWeightPreset.EQUAL.weights
        val strengthInherit = Cycle(
            name = "Strength",
            startDate = start,
            endDate = start.plusWeeks(8),
            type = CycleType.STRENGTH_WEIGHTLIFTING
        )
        val inheritedState = FatLossAnalytics.computeCycleMomentumState(
            entries = entries,
            cycle = strengthInherit,
            today = today,
            weightUnit = "kg",
            globalDefaultWeights = globalDefault
        ) as CycleMomentumState.Active
        assertEquals(globalDefault, inheritedState.horizonWeights)
        assertFalse(inheritedState.isUsingCycleWeightOverride)

        val cycleOverride = com.fractanomics.crosstraining.data.model.WeeklyBodyWeightPreset.SEVEN_DAY_ONLY.weights
        val strengthOverride = strengthInherit.withHorizonWeights(cycleOverride)
        val overrideState = FatLossAnalytics.computeCycleMomentumState(
            entries = entries,
            cycle = strengthOverride,
            today = today,
            weightUnit = "kg",
            globalDefaultWeights = globalDefault
        ) as CycleMomentumState.Active
        assertEquals(cycleOverride, overrideState.horizonWeights)
        assertTrue(overrideState.isUsingCycleWeightOverride)
        assertEquals(7, overrideState.weeklyBodyWeightRow.effectiveWindowDays)
        assertEquals(d7Latest.avg7dKg, overrideState.weeklyBodyWeightRow.currentWeightKg, 1e-9)
    }
}
