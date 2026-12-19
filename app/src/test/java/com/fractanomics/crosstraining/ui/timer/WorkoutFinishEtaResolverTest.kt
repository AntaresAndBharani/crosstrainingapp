package com.fractanomics.crosstraining.ui.timer

import com.fractanomics.crosstraining.data.model.Session
import com.fractanomics.crosstraining.data.model.SessionWithBlocks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Locale

class WorkoutFinishEtaResolverTest {

    private val utc = ZoneOffset.UTC

    private fun utcMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int = 0): Long =
        LocalDateTime.of(year, month, day, hour, minute, second).toInstant(utc).toEpochMilli()

    private fun sessionWith(
        id: Long,
        date: LocalDate,
        dailyRoutineId: Long? = 10L,
        durationSeconds: Int? = 3600,
        startedAtEpochMillis: Long? = null,
        endedAtEpochMillis: Long? = null
    ): SessionWithBlocks = SessionWithBlocks(
        session = Session(
            id = id,
            cycleId = 1L,
            date = date,
            dailyRoutineId = dailyRoutineId,
            durationSeconds = durationSeconds,
            startedAtEpochMillis = startedAtEpochMillis,
            endedAtEpochMillis = endedAtEpochMillis
        ),
        blocks = emptyList()
    )

    // --- resolveLastRoutineDurationSeconds ---

    @Test
    fun `resolveLastRoutineDurationSeconds returns null for null or non-positive routine id`() {
        val list = listOf(sessionWith(id = 1, date = LocalDate.of(2026, 12, 10), dailyRoutineId = 10L, durationSeconds = 4200))
        assertNull(WorkoutFinishEtaResolver.resolveLastRoutineDurationSeconds(list, null))
        assertNull(WorkoutFinishEtaResolver.resolveLastRoutineDurationSeconds(list, 0L))
        assertNull(WorkoutFinishEtaResolver.resolveLastRoutineDurationSeconds(list, -5L))
    }

    @Test
    fun `resolveLastRoutineDurationSeconds picks most recent by date and filters invalid entries`() {
        val list = listOf(
            sessionWith(id = 1, date = LocalDate.of(2026, 12, 1), dailyRoutineId = 10L, durationSeconds = 3000),
            sessionWith(id = 2, date = LocalDate.of(2026, 12, 12), dailyRoutineId = 10L, durationSeconds = 5100), // winner
            sessionWith(id = 3, date = LocalDate.of(2026, 12, 15), dailyRoutineId = 99L, durationSeconds = 2000), // other routine
            sessionWith(id = 4, date = LocalDate.of(2026, 12, 16), dailyRoutineId = 10L, durationSeconds = null), // untimed
            sessionWith(id = 5, date = LocalDate.of(2026, 12, 17), dailyRoutineId = 10L, durationSeconds = 45)    // < 60s
        )
        assertEquals(5100, WorkoutFinishEtaResolver.resolveLastRoutineDurationSeconds(list, 10L))
    }

    @Test
    fun `resolveLastRoutineDurationSeconds excludes current editingSessionId`() {
        val list = listOf(
            sessionWith(id = 1, date = LocalDate.of(2026, 12, 10), dailyRoutineId = 10L, durationSeconds = 4800),
            sessionWith(id = 2, date = LocalDate.of(2026, 12, 15), dailyRoutineId = 10L, durationSeconds = 3900)
        )
        assertEquals(4800, WorkoutFinishEtaResolver.resolveLastRoutineDurationSeconds(list, 10L, excludeSessionId = 2L))
    }

    @Test
    fun `resolveLastRoutineDurationSeconds breaks same-day ties by endedAt then startedAt then id`() {
        val sameDay = LocalDate.of(2026, 12, 10)
        val byEnded = listOf(
            sessionWith(id = 10, date = sameDay, durationSeconds = 3000, endedAtEpochMillis = utcMillis(2026, 12, 10, 9, 0)),
            sessionWith(id = 2, date = sameDay, durationSeconds = 3600, endedAtEpochMillis = utcMillis(2026, 12, 10, 18, 0))
        )
        assertEquals(3600, WorkoutFinishEtaResolver.resolveLastRoutineDurationSeconds(byEnded, 10L))

        val byStarted = listOf(
            sessionWith(id = 10, date = sameDay, durationSeconds = 3000, startedAtEpochMillis = utcMillis(2026, 12, 10, 8, 0)),
            sessionWith(id = 2, date = sameDay, durationSeconds = 4200, startedAtEpochMillis = utcMillis(2026, 12, 10, 17, 0))
        )
        assertEquals(4200, WorkoutFinishEtaResolver.resolveLastRoutineDurationSeconds(byStarted, 10L))

        val byId = listOf(
            sessionWith(id = 1, date = sameDay, durationSeconds = 3000),
            sessionWith(id = 7, date = sameDay, durationSeconds = 4500)
        )
        assertEquals(4500, WorkoutFinishEtaResolver.resolveLastRoutineDurationSeconds(byId, 10L))
    }

    // --- resolvePreStartEta ---

    @Test
    fun `resolvePreStartEta includes queue transitions and prep countdown`() {
        val startConfig = WorkoutTimerConfig(
            mode = TimerMode.EMOM,
            intervalSeconds = 180,
            totalRounds = 5, // 15m
            prepCountdownSeconds = 60 // 1m (makes total cleanly 16m)
        )
        val queued = listOf(
            QueuedTimerStage(
                config = WorkoutTimerConfig(mode = TimerMode.AMRAP, targetMinutes = 12, totalRounds = 1, prepCountdownSeconds = 0),
                transitionSeconds = 120 // 2m
            )
        )
        // Total = 15 + 1 + 2 + 12 = 30m
        val now = utcMillis(2026, 12, 19, 10, 0)
        val state = WorkoutFinishEtaResolver.resolvePreStartEta(
            startingConfig = startConfig,
            queuedStages = queued,
            lastRoutineDurationSeconds = 45 * 60,
            sessionStartedAtEpochMillis = null,
            nowMillis = now,
            zone = utc
        )
        assertNotNull(state)
        assertEquals("10:30", state!!.timerFinishFormatted)
        assertEquals("10:45", state.lastRoutineEta?.formattedClockTime)
        assertFalse(state.lastRoutineEta!!.isOvertime)
        assertFalse(state.isPaused)
    }

    @Test
    fun `resolvePreStartEta returns null when total planned duration is zero`() {
        val zeroConfig = WorkoutTimerConfig(
            mode = TimerMode.REST,
            restSeconds = 0,
            totalRounds = 1,
            prepCountdownSeconds = 0
        )
        assertNull(
            WorkoutFinishEtaResolver.resolvePreStartEta(
                startingConfig = zeroConfig,
                queuedStages = emptyList(),
                lastRoutineDurationSeconds = 3600,
                sessionStartedAtEpochMillis = null,
                nowMillis = utcMillis(2026, 12, 19, 10, 0),
                zone = utc
            )
        )
    }

    // --- resolveLiveEta ---

    @Test
    fun `resolveLiveEta returns null for IDLE and FINISHED`() {
        val now = utcMillis(2026, 12, 19, 10, 0)
        assertNull(WorkoutFinishEtaResolver.resolveLiveEta(TimerSnapshot(phase = TimerPhase.IDLE, totalSecondsRemaining = 600), 3600, now, now, utc))
        assertNull(WorkoutFinishEtaResolver.resolveLiveEta(TimerSnapshot(phase = TimerPhase.FINISHED, totalSecondsRemaining = 0), 3600, now, now, utc))
    }

    @Test
    fun `resolveLiveEta includes prep countdown during PREP phase`() {
        val now = utcMillis(2026, 12, 19, 10, 0)
        val prepSnapshot = TimerSnapshot(
            phase = TimerPhase.PREP,
            isRunning = true,
            roundSecondsRemaining = 60,     // 1m prep
            totalSecondsRemaining = 30 * 60 // 30m workout
        )
        val state = WorkoutFinishEtaResolver.resolveLiveEta(
            snapshot = prepSnapshot,
            lastRoutineDurationSeconds = null,
            sessionStartedAtEpochMillis = null,
            nowMillis = now,
            zone = utc
        )
        assertNotNull(state)
        assertEquals("10:31", state!!.timerFinishFormatted)
        assertNull(state.lastRoutineEta)
    }

    @Test
    fun `resolveLiveEta handles WORK, REST, TRANSITION and paused drift`() {
        val startedAt = utcMillis(2026, 12, 19, 10, 0)
        val nowRunning = utcMillis(2026, 12, 19, 10, 42)
        val workSnapshot = TimerSnapshot(
            phase = TimerPhase.WORK,
            isRunning = true,
            totalSecondsRemaining = 48 * 60
        )
        val runningState = WorkoutFinishEtaResolver.resolveLiveEta(workSnapshot, 85 * 60, startedAt, nowRunning, utc)
        assertEquals("11:30", runningState!!.timerFinishFormatted)
        assertEquals("11:25", runningState.lastRoutineEta!!.formattedClockTime)
        assertFalse(runningState.isPaused)

        // Paused 8 minutes later: Timer ETA advances, Last-time ETA stays anchored to startedAt
        val nowPaused = utcMillis(2026, 12, 19, 10, 50)
        val pausedState = WorkoutFinishEtaResolver.resolveLiveEta(
            workSnapshot.copy(phase = TimerPhase.TRANSITION, isRunning = false),
            85 * 60,
            startedAt,
            nowPaused,
            utc
        )
        assertEquals("11:38", pausedState!!.timerFinishFormatted)
        assertEquals("11:25", pausedState.lastRoutineEta!!.formattedClockTime)
        assertTrue(pausedState.isPaused)

        // REST phase uses totalSecondsRemaining directly
        val restState = WorkoutFinishEtaResolver.resolveLiveEta(
            workSnapshot.copy(phase = TimerPhase.REST, isRunning = true, totalSecondsRemaining = 10 * 60),
            null,
            startedAt,
            nowPaused,
            utc
        )
        assertEquals("11:00", restState!!.timerFinishFormatted)
    }

    @Test
    fun `resolveLiveEta anchors Last-time benchmark to timer elapsed when session start is unknown`() {
        // Edit/Copy timer sheets receive no session start; the benchmark must not drift with `now`.
        val workSnapshot = TimerSnapshot(
            phase = TimerPhase.WORK,
            isRunning = true,
            totalSecondsElapsed = 42 * 60,
            totalSecondsRemaining = 48 * 60
        )
        val atTenFortyTwo = WorkoutFinishEtaResolver.resolveLiveEta(
            workSnapshot, 85 * 60, null, utcMillis(2026, 12, 19, 10, 42), utc
        )!!
        assertEquals("11:30", atTenFortyTwo.timerFinishFormatted)
        assertEquals("11:25", atTenFortyTwo.lastRoutineEta!!.formattedClockTime)

        // One running minute later the benchmark stays at 11:25
        val oneMinuteLater = WorkoutFinishEtaResolver.resolveLiveEta(
            workSnapshot.copy(totalSecondsElapsed = 43 * 60, totalSecondsRemaining = 47 * 60),
            85 * 60,
            null,
            utcMillis(2026, 12, 19, 10, 43),
            utc
        )!!
        assertEquals("11:25", oneMinuteLater.lastRoutineEta!!.formattedClockTime)

        // Overtime becomes reachable without a session start anchor
        val overtime = WorkoutFinishEtaResolver.resolveLiveEta(
            workSnapshot.copy(totalSecondsElapsed = 93 * 60, totalSecondsRemaining = 5 * 60),
            85 * 60,
            null,
            utcMillis(2026, 12, 19, 11, 33),
            utc
        )!!
        assertTrue(overtime.lastRoutineEta!!.isOvertime)
        assertEquals("+8m", overtime.lastRoutineEta!!.overtimeDeltaLabel)
    }

    // --- Overtime & Midnight Rollover ---

    @Test
    fun `overtime avoids +0m flicker below 60 seconds and formats minutes and hours`() {
        val startedAt = utcMillis(2026, 12, 19, 10, 0)
        val lastDur = 80 * 60 // benchmark 11:20

        val thirtySecOver = WorkoutFinishEtaResolver.buildLastRoutineEta(
            lastRoutineDurationSeconds = lastDur,
            sessionStartedAtEpochMillis = startedAt,
            nowMillis = utcMillis(2026, 12, 19, 11, 20, 30),
            zone = utc
        )!!
        assertFalse(thirtySecOver.isOvertime)
        assertNull(thirtySecOver.overtimeDeltaLabel)

        val eightMinOver = WorkoutFinishEtaResolver.buildLastRoutineEta(
            lastRoutineDurationSeconds = lastDur,
            sessionStartedAtEpochMillis = startedAt,
            nowMillis = utcMillis(2026, 12, 19, 11, 28),
            zone = utc
        )!!
        assertTrue(eightMinOver.isOvertime)
        assertEquals(8, eightMinOver.overtimeMinutes)
        assertEquals("+8m", eightMinOver.overtimeDeltaLabel)

        val sixtyFiveMinOver = WorkoutFinishEtaResolver.buildLastRoutineEta(
            lastRoutineDurationSeconds = lastDur,
            sessionStartedAtEpochMillis = startedAt,
            nowMillis = utcMillis(2026, 12, 19, 12, 25),
            zone = utc
        )!!
        assertTrue(sixtyFiveMinOver.isOvertime)
        assertEquals("+1h 05m", sixtyFiveMinOver.overtimeDeltaLabel)
    }

    @Test
    fun `overtime delta label stays ASCII under non-Latin default locale`() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("ar-EG-u-nu-arab"))
            assertEquals("+1h 05m", WorkoutFinishEtaResolver.formatOvertimeDelta(65))
            assertEquals("+8m", WorkoutFinishEtaResolver.formatOvertimeDelta(8))
            assertNull(WorkoutFinishEtaResolver.formatOvertimeDelta(0))
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test
    fun `handles midnight rollover cleanly`() {
        val now = utcMillis(2026, 12, 19, 23, 15)
        val state = WorkoutFinishEtaResolver.resolveLiveEta(
            snapshot = TimerSnapshot(phase = TimerPhase.WORK, isRunning = true, totalSecondsRemaining = 90 * 60),
            lastRoutineDurationSeconds = 75 * 60,
            sessionStartedAtEpochMillis = now,
            nowMillis = now,
            zone = utc
        )!!
        assertEquals("00:45", state.timerFinishFormatted)
        assertEquals("00:30", state.lastRoutineEta!!.formattedClockTime)
    }

    // --- Compact bar & TalkBack formatting ---

    @Test
    fun `compact bar and accessibility formatting match contract`() {
        val startedAt = utcMillis(2026, 12, 19, 10, 0)
        val state = WorkoutFinishEtaResolver.resolveLiveEta(
            snapshot = TimerSnapshot(phase = TimerPhase.WORK, isRunning = true, totalSecondsRemaining = 12 * 60),
            lastRoutineDurationSeconds = 80 * 60,
            sessionStartedAtEpochMillis = startedAt,
            nowMillis = utcMillis(2026, 12, 19, 11, 28),
            zone = utc
        )!!
        assertEquals("End ~11:40", WorkoutFinishEtaResolver.formatCompactBarTimerPart(state))
        assertEquals("Last 11:20 (+8m)", WorkoutFinishEtaResolver.formatCompactBarLastPart(state.lastRoutineEta!!))
        assertEquals(
            "Estimated finish at 11:40. Last time benchmark 11:20, 8 minutes over.",
            WorkoutFinishEtaResolver.formatAccessibilityDescription(state)
        )
    }
}
