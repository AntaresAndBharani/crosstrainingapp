package com.fractanomics.crosstraining.ui.timer

import com.fractanomics.crosstraining.data.model.ActiveSessionTimingDraft
import com.fractanomics.crosstraining.data.model.SessionTimingRules
import com.fractanomics.crosstraining.data.model.SessionTimingSegmentKind
import com.fractanomics.crosstraining.data.model.SessionTimingTick
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TimerEngineAccuracyAndSingleLoopTest {

    private class RecordingTimerAlertController : TimerAlertController {
        var lowBeepCount = 0
        var highBeepCount = 0
        var stopToneCount = 0
        var shortVibrateCount = 0
        var longVibrateCount = 0
        var cancelVibrationCount = 0

        override fun playBeep(high: Boolean) {
            if (high) highBeepCount++ else lowBeepCount++
        }

        override fun stopTone() {
            stopToneCount++
        }

        override fun vibrateShort() {
            shortVibrateCount++
        }

        override fun vibrateLong() {
            longVibrateCount++
        }

        override fun cancelVibration() {
            cancelVibrationCount++
        }

        override fun release() = Unit

        val totalAlertTriggers: Int
            get() = lowBeepCount + highBeepCount + shortVibrateCount + longVibrateCount
    }

    @Test
    fun `skipRound into 0s transition queued stage while running maintains strict 1x tick speed and 1x activeTicks`() = runTest {
        var nowWall = 1_000_000L
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val engine = TimerEngine(
            context = null,
            coroutineDispatcher = dispatcher,
            clockMillis = { nowWall }
        )
        val ticks = mutableListOf<TimerActiveTick>()
        val collectJob = launch(dispatcher) {
            engine.activeTicks.collect { ticks += it }
        }

        val stage1 = WorkoutTimerConfig(
            mode = TimerMode.EMOM,
            intervalSeconds = 10,
            totalRounds = 2,
            prepCountdownSeconds = 0,
            workoutLabel = "Block 1",
            sourceBlockKey = "blk-1",
            origin = TimerOrigin.LOG_SESSION
        )
        val stage2 = QueuedTimerStage(
            transitionSeconds = 0,
            config = WorkoutTimerConfig(
                mode = TimerMode.EMOM,
                intervalSeconds = 30,
                totalRounds = 1,
                prepCountdownSeconds = 0,
                workoutLabel = "Block 2",
                sourceBlockKey = "blk-2",
                origin = TimerOrigin.LOG_SESSION
            )
        )

        engine.configureQueue(stage1, listOf(stage2))
        engine.start()

        // Skip Round 1 -> Round 2, then skip final round into 0s-transition Stage 2
        engine.skipRound()
        assertEquals(2, engine.snapshot.value.currentRound)
        engine.skipRound()

        val promoted = engine.snapshot.value
        assertEquals(TimerPhase.WORK, promoted.phase)
        assertTrue(promoted.isRunning)
        assertEquals("Block 2", promoted.workoutLabel)
        assertEquals(30, promoted.roundSecondsRemaining)
        assertEquals(0, promoted.totalSecondsElapsed)
        assertEquals(0, ticks.size)

        // Advance 10 real seconds -> must count strictly 10s (never 20s from a duplicate loop)
        repeat(10) {
            nowWall += 1_000L
            advanceTimeBy(1_000L)
            runCurrent()
        }

        val afterTen = engine.snapshot.value
        assertEquals(20, afterTen.roundSecondsRemaining)
        assertEquals(10, afterTen.roundSecondsElapsed)
        assertEquals(10, afterTen.totalSecondsElapsed)
        assertEquals(20, afterTen.totalSecondsRemaining)
        assertEquals(10, ticks.sumOf { it.deltaSeconds })
        assertTrue(ticks.all { it.sourceBlockKey == "blk-2" })

        engine.release()
        collectJob.cancel()
    }

    @Test
    fun `skipRound into 0s transition queued stage while paused promotes and ticks at strict 1x speed`() = runTest {
        var nowWall = 2_000_000L
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val engine = TimerEngine(
            context = null,
            coroutineDispatcher = dispatcher,
            clockMillis = { nowWall }
        )
        val ticks = mutableListOf<TimerActiveTick>()
        val collectJob = launch(dispatcher) {
            engine.activeTicks.collect { ticks += it }
        }

        val stage1 = WorkoutTimerConfig(
            mode = TimerMode.EMOM,
            intervalSeconds = 10,
            totalRounds = 1,
            prepCountdownSeconds = 0,
            workoutLabel = "Block 1",
            sourceBlockKey = "blk-1",
            origin = TimerOrigin.LOG_SESSION
        )
        val stage2 = QueuedTimerStage(
            transitionSeconds = 0,
            config = WorkoutTimerConfig(
                mode = TimerMode.EMOM,
                intervalSeconds = 20,
                totalRounds = 1,
                prepCountdownSeconds = 0,
                workoutLabel = "Block 2",
                sourceBlockKey = "blk-2",
                origin = TimerOrigin.LOG_SESSION
            )
        )

        engine.configureQueue(stage1, listOf(stage2))
        engine.start()
        engine.pause()
        assertFalse(engine.snapshot.value.isRunning)

        engine.skipRound()
        assertEquals(TimerPhase.WORK, engine.snapshot.value.phase)
        assertEquals("Block 2", engine.snapshot.value.workoutLabel)
        assertTrue(engine.snapshot.value.isRunning)

        repeat(5) {
            nowWall += 1_000L
            advanceTimeBy(1_000L)
            runCurrent()
        }

        assertEquals(15, engine.snapshot.value.roundSecondsRemaining)
        assertEquals(5, engine.snapshot.value.totalSecondsElapsed)
        assertEquals(5, ticks.sumOf { it.deltaSeconds })

        engine.release()
        collectJob.cancel()
    }

    @Test
    fun `chained multi-stage skips pause resume rewind and undo never spawn duplicate loops`() = runTest {
        var nowWall = 3_000_000L
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val engine = TimerEngine(
            context = null,
            coroutineDispatcher = dispatcher,
            clockMillis = { nowWall }
        )
        val ticks = mutableListOf<TimerActiveTick>()
        val collectJob = launch(dispatcher) {
            engine.activeTicks.collect { ticks += it }
        }

        val stage1 = WorkoutTimerConfig(
            mode = TimerMode.EMOM,
            intervalSeconds = 15,
            totalRounds = 2,
            prepCountdownSeconds = 0,
            workoutLabel = "S1",
            sourceBlockKey = "s1",
            origin = TimerOrigin.LOG_SESSION
        )
        val stage2 = QueuedTimerStage(
            id = "q2",
            transitionSeconds = 0,
            config = WorkoutTimerConfig(
                mode = TimerMode.EMOM,
                intervalSeconds = 20,
                totalRounds = 2,
                prepCountdownSeconds = 0,
                workoutLabel = "S2",
                sourceBlockKey = "s2",
                origin = TimerOrigin.LOG_SESSION
            )
        )
        val stage3 = QueuedTimerStage(
            id = "q3",
            transitionSeconds = 10,
            config = WorkoutTimerConfig(
                mode = TimerMode.EMOM,
                intervalSeconds = 30,
                totalRounds = 1,
                prepCountdownSeconds = 0,
                workoutLabel = "S3",
                sourceBlockKey = "s3",
                origin = TimerOrigin.LOG_SESSION
            )
        )

        engine.configureQueue(stage1, listOf(stage2, stage3))
        engine.start()
        engine.skipRound() // S1 R2
        engine.skipRound() // S2 R1 (0s transition)
        engine.skipRound() // S2 R2
        engine.previousRound() // S2 R1
        engine.pause()
        val removed = engine.removeQueuedStageWithSnapshot("q3")!!
        assertTrue(engine.restoreQueuedStage(removed))
        engine.start()
        engine.skipRound() // S2 R2
        engine.skipRound() // TRANSITION 10s -> S3
        assertEquals(TimerPhase.TRANSITION, engine.snapshot.value.phase)
        engine.skipRound() // Promote S3 immediately

        assertEquals(TimerPhase.WORK, engine.snapshot.value.phase)
        assertEquals("S3", engine.snapshot.value.workoutLabel)
        ticks.clear()

        repeat(5) {
            nowWall += 1_000L
            advanceTimeBy(1_000L)
            runCurrent()
        }

        assertEquals(25, engine.snapshot.value.roundSecondsRemaining)
        assertEquals(5, engine.snapshot.value.roundSecondsElapsed)
        assertEquals(5, ticks.sumOf { it.deltaSeconds })

        engine.release()
        collectJob.cancel()
    }

    @Test
    fun `PREP pause and resume preserves totalSecondsElapsed zero, avoids duplicate alert, and transitions cleanly to WORK`() = runTest {
        val alerts = RecordingTimerAlertController()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val engine = TimerEngine(
            context = null,
            coroutineDispatcher = dispatcher,
            alertController = alerts
        )
        val ticks = mutableListOf<TimerActiveTick>()
        val collectJob = launch(dispatcher) {
            engine.activeTicks.collect { ticks += it }
        }

        engine.configure(
            WorkoutTimerConfig(
                mode = TimerMode.EMOM,
                intervalSeconds = 10,
                totalRounds = 2,
                prepCountdownSeconds = 5,
                soundEnabled = true,
                vibrationEnabled = true,
                origin = TimerOrigin.LOG_SESSION
            )
        )
        engine.start()
        runCurrent()
        assertEquals(TimerPhase.PREP, engine.snapshot.value.phase)
        assertEquals(5, engine.snapshot.value.roundSecondsRemaining)
        assertEquals(0, alerts.totalAlertTriggers)

        // Advance 2s -> prepLeft = 3 (fires low beep #1 + short vibrate #1)
        advanceTimeBy(2_000L)
        runCurrent()
        assertEquals(3, engine.snapshot.value.roundSecondsRemaining)
        assertEquals(0, engine.snapshot.value.totalSecondsElapsed)
        assertEquals(20, engine.snapshot.value.totalSecondsRemaining)
        assertEquals(1, alerts.lowBeepCount)
        assertEquals(1, alerts.shortVibrateCount)

        // Pause at prepLeft = 3 for 5s -> zero ticks, zero alerts
        engine.pause()
        advanceTimeBy(5_000L)
        runCurrent()
        assertEquals(3, engine.snapshot.value.roundSecondsRemaining)
        assertEquals(1, alerts.lowBeepCount)
        assertEquals(1, alerts.shortVibrateCount)

        // Resume -> must NOT double-fire alert for "3"
        engine.start()
        runCurrent()
        assertEquals(TimerPhase.PREP, engine.snapshot.value.phase)
        assertTrue(engine.snapshot.value.isRunning)
        assertEquals(1, alerts.lowBeepCount)
        assertEquals(1, alerts.shortVibrateCount)

        // +2s -> prepLeft = 1, still in PREP with totalSecondsElapsed = 0 and totalSecondsRemaining = 20
        advanceTimeBy(2_000L)
        runCurrent()
        assertEquals(TimerPhase.PREP, engine.snapshot.value.phase)
        assertEquals(1, engine.snapshot.value.roundSecondsRemaining)
        assertEquals(0, engine.snapshot.value.totalSecondsElapsed)
        assertEquals(20, engine.snapshot.value.totalSecondsRemaining)
        assertEquals(3, alerts.lowBeepCount)
        assertEquals(3, alerts.shortVibrateCount)
        assertEquals(0, ticks.size)

        // +1s -> prepLeft = 0 -> GO! (high beep #1 + long vibrate #1), enters WORK R1 cleanly
        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(TimerPhase.WORK, engine.snapshot.value.phase)
        assertEquals(1, engine.snapshot.value.currentRound)
        assertEquals(10, engine.snapshot.value.roundSecondsRemaining)
        assertEquals(0, engine.snapshot.value.totalSecondsElapsed)
        assertEquals(20, engine.snapshot.value.totalSecondsRemaining)
        assertEquals(1, alerts.highBeepCount)
        assertEquals(1, alerts.longVibrateCount)
        assertEquals(0, ticks.size)

        // +3s into WORK -> 7s remaining, 3s elapsed, 17s total remaining, 3 activeTicks
        advanceTimeBy(3_000L)
        runCurrent()
        assertEquals(7, engine.snapshot.value.roundSecondsRemaining)
        assertEquals(3, engine.snapshot.value.totalSecondsElapsed)
        assertEquals(17, engine.snapshot.value.totalSecondsRemaining)
        assertEquals(3, ticks.sumOf { it.deltaSeconds })

        engine.release()
        collectJob.cancel()
    }

    @Test
    fun `monotonic clock anchor compensates per-tick scheduling jitter with zero cumulative drift`() = runTest {
        var monoMs = 10_000L
        var wallMs = 1_000_000L
        val dispatcher = StandardTestDispatcher(testScheduler)
        val engine = TimerEngine(
            context = null,
            coroutineDispatcher = dispatcher,
            clockMillis = { wallMs },
            monotonicClockMillis = { monoMs }
        )

        engine.configure(
            WorkoutTimerConfig(
                mode = TimerMode.EMOM,
                intervalSeconds = 120,
                totalRounds = 1,
                prepCountdownSeconds = 0,
                origin = TimerOrigin.LOG_SESSION
            )
        )
        engine.start()
        runCurrent()

        // 30 cycles of 2s where odd wakeups overshoot by +35ms and even ticks compensate by sleeping 965ms
        repeat(30) {
            // Odd tick: scheduled 1000ms, actually wakes 35ms late at +1035ms
            monoMs += 1_035L
            wallMs += 1_035L
            advanceTimeBy(1_000L)
            runCurrent()

            // Even tick: anchored deadline only sleeps 965ms (not 1000ms), bringing total back to exact 2000ms
            monoMs += 965L
            wallMs += 965L
            advanceTimeBy(965L)
            runCurrent()
        }

        // Total elapsed monotonic & virtual time = 60,000ms -> exactly 60s elapsed (zero drift)
        assertEquals(70_000L, monoMs)
        assertEquals(60, engine.snapshot.value.totalSecondsElapsed)
        assertEquals(60, engine.snapshot.value.roundSecondsRemaining)

        engine.release()
    }

    @Test
    fun `multi-second Doze catch-up over 64s advances stages accurately, coalesces activeTicks, and suppresses alert storm`() = runTest {
        var monoMs = 50_000L
        var wallMs = 1_000_000L
        val alerts = RecordingTimerAlertController()
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val engine = TimerEngine(
            context = null,
            coroutineDispatcher = dispatcher,
            clockMillis = { wallMs },
            alertController = alerts,
            monotonicClockMillis = { monoMs }
        )
        val ticks = mutableListOf<TimerActiveTick>()
        val collectJob = launch(dispatcher) {
            engine.activeTicks.collect { ticks += it }
        }

        val warmup = WorkoutTimerConfig(
            mode = TimerMode.TIME_CAP,
            targetMinutes = 1,
            targetDurationSeconds = 30,
            totalRounds = 1,
            prepCountdownSeconds = 0,
            soundEnabled = true,
            vibrationEnabled = true,
            workoutLabel = "Warm-up",
            sourceBlockKey = WorkoutTimerQueueBuilder.WARMUP_BLOCK_KEY,
            origin = TimerOrigin.LOG_SESSION
        )
        val squat = QueuedTimerStage(
            transitionSeconds = 15,
            config = WorkoutTimerConfig(
                mode = TimerMode.EMOM,
                intervalSeconds = 120,
                totalRounds = 1,
                prepCountdownSeconds = 0,
                soundEnabled = false,
                vibrationEnabled = false,
                workoutLabel = "Back Squat",
                sourceBlockKey = "blk-squat",
                origin = TimerOrigin.LOG_SESSION
            )
        )

        engine.configureQueue(warmup, listOf(squat))
        engine.start()

        // Simulate 100s OS Doze sleep in a single wakeup (> SharedFlow extraBufferCapacity = 64)
        monoMs += 100_000L
        wallMs += 100_000L
        advanceTimeBy(1_000L)
        runCurrent()

        val snap = engine.snapshot.value
        assertEquals(TimerPhase.WORK, snap.phase)
        assertEquals("Back Squat", snap.workoutLabel)
        // 30s warmup + 15s transition + 55s squat = 100s -> 65s remaining in 120s squat
        assertEquals(65, snap.roundSecondsRemaining)
        assertEquals(55, snap.roundSecondsElapsed)
        assertEquals(100, snap.totalSecondsElapsed)

        // Coalesced into 3 segment ticks (30s WARMUP, 15s TRANSITION, 55s STAGE) with zero drops
        assertEquals(3, ticks.size)
        assertEquals(TimerTickKind.WARMUP, ticks[0].kind)
        assertEquals(30, ticks[0].deltaSeconds)
        assertEquals(1_030_000L, ticks[0].wallClockMillis)

        assertEquals(TimerTickKind.TRANSITION, ticks[1].kind)
        assertEquals(15, ticks[1].deltaSeconds)
        assertEquals(1_045_000L, ticks[1].wallClockMillis)

        assertEquals(TimerTickKind.STAGE, ticks[2].kind)
        assertEquals(55, ticks[2].deltaSeconds)
        assertEquals(1_100_000L, ticks[2].wallClockMillis)

        // Verify SessionTimingRules reconstructs exact start/end/duration
        var draft = ActiveSessionTimingDraft()
        ticks.forEach { t ->
            draft = SessionTimingRules.recordActiveTick(
                draft,
                SessionTimingTick(
                    kind = when (t.kind) {
                        TimerTickKind.WARMUP -> SessionTimingSegmentKind.WARMUP
                        TimerTickKind.STAGE -> SessionTimingSegmentKind.STAGE
                        TimerTickKind.TRANSITION -> SessionTimingSegmentKind.TRANSITION
                    },
                    label = t.label,
                    sourceBlockKey = t.sourceBlockKey,
                    fromLabel = t.fromLabel,
                    toLabel = t.toLabel,
                    deltaSeconds = t.deltaSeconds,
                    wallClockMillis = t.wallClockMillis
                )
            )
        }
        assertEquals(1_000_000L, draft.startedAtEpochMillis)
        assertEquals(1_100_000L, draft.lastTimerActivityEpochMillis)
        assertEquals(100, draft.trackedSeconds)
        val finalized = SessionTimingRules.finalizeForSave(draft, wallMs)
        assertEquals(100, finalized.durationSeconds)

        // Stale intermediate countdown & boundary alerts suppressed (65s remaining is not 3-2-1-0)
        assertEquals(0, alerts.totalAlertTriggers)

        engine.release()
        collectJob.cancel()
    }

    @Test
    fun `multi-second Doze catch-up crossing FINISHED fires single completion alert and records exact session seconds`() = runTest {
        var monoMs = 1_000L
        var wallMs = 2_000_000L
        val alerts = RecordingTimerAlertController()
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val engine = TimerEngine(
            context = null,
            coroutineDispatcher = dispatcher,
            clockMillis = { wallMs },
            alertController = alerts,
            monotonicClockMillis = { monoMs }
        )
        val ticks = mutableListOf<TimerActiveTick>()
        val collectJob = launch(dispatcher) {
            engine.activeTicks.collect { ticks += it }
        }

        engine.configure(
            WorkoutTimerConfig(
                mode = TimerMode.EMOM,
                intervalSeconds = 20,
                totalRounds = 1,
                prepCountdownSeconds = 0,
                soundEnabled = true,
                vibrationEnabled = true,
                workoutLabel = "Sprint",
                sourceBlockKey = "blk-sprint",
                origin = TimerOrigin.LOG_SESSION
            )
        )
        engine.start()

        // Wake 45s later (25s after the 20s stage finished)
        monoMs += 45_000L
        wallMs += 45_000L
        advanceTimeBy(1_000L)
        runCurrent()

        val finished = engine.snapshot.value
        assertEquals(TimerPhase.FINISHED, finished.phase)
        assertFalse(finished.isRunning)
        assertEquals(0, finished.roundSecondsRemaining)
        assertEquals(20, finished.totalSecondsElapsed)
        assertEquals(0, finished.totalSecondsRemaining)

        // Coalesced active tick sums strictly to 20s and anchors end at actual completion (2_020_000L)
        assertEquals(1, ticks.size)
        assertEquals(20, ticks.single().deltaSeconds)
        assertEquals(2_020_000L, ticks.single().wallClockMillis)

        // Single finish alert, zero stale 3-2-1 countdown beeps/vibrations
        assertEquals(0, alerts.lowBeepCount)
        assertEquals(1, alerts.highBeepCount)
        assertEquals(0, alerts.shortVibrateCount)
        assertEquals(1, alerts.longVibrateCount)

        engine.release()
        collectJob.cancel()
    }
}
