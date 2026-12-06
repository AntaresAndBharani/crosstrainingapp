package com.fractanomics.crosstraining.ui.timer

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TimerEngineTimingTicksTest {

    @Test
    fun `activeTicks skips PREP and pause, emits WORK and TRANSITION with origin and labels`() = runTest {
        var now = 1_000_000L
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val engine = TimerEngine(
            context = null,
            coroutineDispatcher = dispatcher,
            clockMillis = { now }
        )

        val ticks = mutableListOf<TimerActiveTick>()
        val collectJob = launch(dispatcher) {
            engine.activeTicks.collect { ticks.add(it) }
        }

        val warmup = WorkoutTimerConfig(
            mode = TimerMode.EMOM,
            intervalSeconds = 2,
            totalRounds = 1,
            prepCountdownSeconds = 2,
            soundEnabled = false,
            vibrationEnabled = false,
            workoutLabel = "Warm-up",
            sourceBlockKey = WorkoutTimerQueueBuilder.WARMUP_BLOCK_KEY,
            origin = TimerOrigin.LOG_SESSION
        )
        val stage2 = QueuedTimerStage(
            transitionSeconds = 2,
            config = WorkoutTimerConfig(
                mode = TimerMode.EMOM,
                intervalSeconds = 2,
                totalRounds = 1,
                prepCountdownSeconds = 0,
                soundEnabled = false,
                vibrationEnabled = false,
                workoutLabel = "Snatch Complex",
                sourceBlockKey = "blk-snatch",
                origin = TimerOrigin.LOG_SESSION
            )
        )

        fun stepSec(n: Int) {
            repeat(n) {
                now += 1_000L
                advanceTimeBy(1_000L)
                runCurrent()
            }
        }

        engine.configureQueue(warmup, listOf(stage2))
        engine.start()
        runCurrent()

        // 2s PREP should produce zero ticks
        stepSec(2)
        assertEquals(0, ticks.size)

        // 2s Warm-up WORK -> 2 WARMUP ticks
        stepSec(2)
        assertEquals(2, ticks.size)
        assertTrue(ticks.all { it.kind == TimerTickKind.WARMUP && it.origin == TimerOrigin.LOG_SESSION })

        // Pause for 3s -> zero additional ticks
        engine.pause()
        stepSec(3)
        assertEquals(2, ticks.size)

        // Resume -> 2s TRANSITION -> 2 TRANSITION ticks with from/to labels
        engine.start()
        runCurrent()
        stepSec(2)
        assertEquals(4, ticks.size)
        val tTicks = ticks.drop(2)
        assertTrue(tTicks.all {
            it.kind == TimerTickKind.TRANSITION &&
                it.fromLabel == "Warm-up" &&
                it.toLabel == "Snatch Complex" &&
                it.label == "Warm-up \u2192 Snatch Complex"
        })

        // 1s of Stage 2 WORK -> 1 STAGE tick
        stepSec(1)
        assertEquals(5, ticks.size)
        assertEquals(TimerTickKind.STAGE, ticks.last().kind)
        assertEquals("Snatch Complex", ticks.last().label)
        assertEquals("blk-snatch", ticks.last().sourceBlockKey)

        engine.stopAndClearAll()
        collectJob.cancel()
    }

    @Test
    fun `current interval adjustments emit zero synthetic ticks and real ticks continue`() = runTest {
        var now = 3_000_000L
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val engine = TimerEngine(
            context = null,
            coroutineDispatcher = dispatcher,
            clockMillis = { now }
        )
        val ticks = mutableListOf<TimerActiveTick>()
        val collectJob = launch(dispatcher) {
            engine.activeTicks.collect { ticks.add(it) }
        }

        fun stepSec(n: Int) {
            repeat(n) {
                now += 1_000L
                advanceTimeBy(1_000L)
                runCurrent()
            }
        }

        engine.configure(
            WorkoutTimerConfig(
                mode = TimerMode.EMOM,
                intervalSeconds = 20,
                totalRounds = 1,
                prepCountdownSeconds = 0,
                soundEnabled = false,
                vibrationEnabled = false,
                workoutLabel = "Block 1",
                origin = TimerOrigin.LOG_SESSION
            )
        )
        engine.start()
        runCurrent()
        stepSec(2)
        assertEquals(2, ticks.size)

        engine.adjustCurrentIntervalRemaining(15)
        engine.adjustCurrentIntervalRemaining(-15)
        engine.setCurrentIntervalRemaining(30)
        assertEquals(2, ticks.size)

        stepSec(3)
        assertEquals(5, ticks.size)
        assertTrue(ticks.all { it.kind == TimerTickKind.STAGE })
        assertEquals(27, engine.snapshot.value.roundSecondsRemaining)

        engine.stopAndClearAll()
        collectJob.cancel()
    }

    @Test
    fun `continueFromFinished emits transition ticks under nextConfig origin`() = runTest {
        var now = 2_000_000L
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val engine = TimerEngine(
            context = null,
            coroutineDispatcher = dispatcher,
            clockMillis = { now }
        )

        val ticks = mutableListOf<TimerActiveTick>()
        val collectJob = launch(dispatcher) {
            engine.activeTicks.collect { ticks.add(it) }
        }

        fun stepSec(n: Int) {
            repeat(n) {
                now += 1_000L
                advanceTimeBy(1_000L)
                runCurrent()
            }
        }

        // Start a 1s LOG_SESSION stage and let it finish
        engine.configure(
            WorkoutTimerConfig(
                mode = TimerMode.EMOM,
                intervalSeconds = 1,
                totalRounds = 1,
                prepCountdownSeconds = 0,
                soundEnabled = false,
                vibrationEnabled = false,
                workoutLabel = "Block 1",
                origin = TimerOrigin.LOG_SESSION
            )
        )
        engine.start()
        runCurrent()
        stepSec(1)
        assertEquals(TimerPhase.FINISHED, engine.snapshot.value.phase)
        assertEquals(1, ticks.size)
        assertEquals(TimerOrigin.LOG_SESSION, ticks.single().origin)

        // Continue into a STANDALONE stage with 2s transition: transition ticks must be STANDALONE
        engine.continueFromFinished(
            nextConfig = WorkoutTimerConfig(
                mode = TimerMode.EMOM,
                intervalSeconds = 1,
                totalRounds = 1,
                prepCountdownSeconds = 0,
                soundEnabled = false,
                vibrationEnabled = false,
                workoutLabel = "Quick Stretch",
                origin = TimerOrigin.STANDALONE
            ),
            transitionSeconds = 2
        )
        runCurrent()
        stepSec(2)
        val standaloneTransition = ticks.drop(1)
        assertEquals(2, standaloneTransition.size)
        assertTrue(
            standaloneTransition.all {
                it.kind == TimerTickKind.TRANSITION && it.origin == TimerOrigin.STANDALONE
            }
        )

        // Finish STANDALONE stage and continue back into LOG_SESSION with transition: must be LOG_SESSION
        stepSec(1)
        assertEquals(TimerPhase.FINISHED, engine.snapshot.value.phase)
        ticks.clear()
        engine.continueFromFinished(
            nextConfig = WorkoutTimerConfig(
                mode = TimerMode.EMOM,
                intervalSeconds = 1,
                totalRounds = 1,
                prepCountdownSeconds = 0,
                soundEnabled = false,
                vibrationEnabled = false,
                workoutLabel = "Block 2",
                origin = TimerOrigin.LOG_SESSION
            ),
            transitionSeconds = 2
        )
        runCurrent()
        stepSec(2)
        assertEquals(2, ticks.size)
        assertTrue(ticks.all { it.kind == TimerTickKind.TRANSITION && it.origin == TimerOrigin.LOG_SESSION })

        engine.stopAndClearAll()
        collectJob.cancel()
    }
}
