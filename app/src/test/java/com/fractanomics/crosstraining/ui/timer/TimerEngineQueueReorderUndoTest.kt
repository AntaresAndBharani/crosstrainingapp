package com.fractanomics.crosstraining.ui.timer

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TimerEngineQueueReorderUndoTest {

    private fun TestScope.createEngine(): TimerEngine =
        TimerEngine(context = null, coroutineDispatcher = UnconfinedTestDispatcher(testScheduler))

    private fun TestScope.tickSeconds(seconds: Int) {
        repeat(seconds) {
            advanceTimeBy(1_000L)
            runCurrent()
        }
    }

    private fun blockStage(id: String, label: String, transitionSeconds: Int = 60, workSeconds: Int = 10) =
        QueuedTimerStage(
            id = id,
            config = WorkoutTimerConfig(
                mode = TimerMode.EMOM,
                intervalSeconds = workSeconds,
                totalRounds = 1,
                prepCountdownSeconds = 0,
                workoutLabel = label
            ),
            transitionSeconds = transitionSeconds
        )

    @Test
    fun `moveQueuedStage and reorderQueuedStages preserve IDs and clamp boundaries`() = runTest {
        val engine = createEngine()
        val s1 = blockStage("s1", "First", transitionSeconds = 60)
        val s2 = blockStage("s2", "Second", transitionSeconds = 45)
        val s3 = blockStage("s3", "Third", transitionSeconds = 30)
        engine.configureQueue(
            WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 10, totalRounds = 1, prepCountdownSeconds = 0),
            listOf(s1, s2, s3)
        )

        assertFalse(engine.moveQueuedStage("s1", -1))
        assertFalse(engine.moveQueuedStage("s3", +1))
        assertTrue(engine.moveQueuedStage("s3", -1))
        assertEquals(listOf("s1", "s3", "s2"), engine.snapshot.value.queuedStages.map { it.id })

        engine.reorderQueuedStages(listOf("s2", "s3", "s1"))
        assertEquals(listOf("s2", "s3", "s1"), engine.snapshot.value.queuedStages.map { it.id })
        engine.release()
    }

    @Test
    fun `swapping head stage mid-TRANSITION syncs countdown or promotes immediately on zero transition`() = runTest {
        val engine = createEngine()
        val activeStart = WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 5, totalRounds = 1, prepCountdownSeconds = 0)
        val head60 = blockStage("h60", "Head 60", transitionSeconds = 60, workSeconds = 15)
        val tail20 = blockStage("t20", "Tail 20", transitionSeconds = 20, workSeconds = 25)
        val tailZero = blockStage("t0", "Direct 0", transitionSeconds = 0, workSeconds = 30)

        engine.configureQueue(activeStart, listOf(head60, tail20, tailZero))
        engine.start()
        tickSeconds(5)
        assertEquals(TimerPhase.TRANSITION, engine.snapshot.value.phase)
        assertEquals(60, engine.snapshot.value.roundSecondsRemaining)

        // Move tail20 into head slot -> countdown syncs to 20s and totalSecondsRemaining stays exact
        engine.reorderQueuedStages(listOf("t20", "h60", "t0"))
        val afterSwap = engine.snapshot.value
        assertEquals(TimerPhase.TRANSITION, afterSwap.phase)
        assertEquals(listOf("t20", "h60", "t0"), afterSwap.queuedStages.map { it.id })
        assertEquals(20, afterSwap.roundSecondsRemaining)
        assertEquals(20 + 25 + (60 + 15) + (0 + 30), afterSwap.totalSecondsRemaining)

        // Swapping direct 0s stage into head mid-TRANSITION promotes it immediately
        engine.reorderQueuedStages(listOf("t0", "t20", "h60"))
        val promoted = engine.snapshot.value
        assertEquals(TimerPhase.WORK, promoted.phase)
        assertEquals("Direct 0", promoted.workoutLabel)
        assertEquals(listOf("t20", "h60"), promoted.queuedStages.map { it.id })
        engine.release()
    }

    @Test
    fun `removeQueuedStageWithSnapshot and restoreQueuedStage recover sole stage after TRANSITION finishes`() = runTest {
        val engine = createEngine()
        val activeStart = WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 5, totalRounds = 1, prepCountdownSeconds = 0)
        val onlyStage = blockStage("sole", "Sole Finisher", transitionSeconds = 40, workSeconds = 20)

        engine.configureQueue(activeStart, listOf(onlyStage))
        engine.start()
        tickSeconds(5)
        assertEquals(TimerPhase.TRANSITION, engine.snapshot.value.phase)
        tickSeconds(10)
        assertEquals(30, engine.snapshot.value.roundSecondsRemaining)

        // Removing the sole stage mid-TRANSITION transitions engine to FINISHED
        val removed = engine.removeQueuedStageWithSnapshot("sole")
        assertNotNull(removed)
        assertTrue(removed!!.wasDuringTransitionHead)
        assertEquals(TimerPhase.FINISHED, engine.snapshot.value.phase)
        assertFalse(engine.snapshot.value.isRunning)
        assertTrue(engine.snapshot.value.queuedStages.isEmpty())

        // Restoring recovers exact TRANSITION phase, 30s countdown, running state, and stage queue
        assertTrue(engine.restoreQueuedStage(removed))
        val recovered = engine.snapshot.value
        assertEquals(TimerPhase.TRANSITION, recovered.phase)
        assertTrue(recovered.isRunning)
        assertEquals(30, recovered.roundSecondsRemaining)
        assertEquals(listOf("sole"), recovered.queuedStages.map { it.id })
        engine.release()
    }

    @Test
    fun `removeQueuedStageWithSnapshot and restoreQueuedStage preserve original index during WORK`() = runTest {
        val engine = createEngine()
        val s1 = blockStage("a", "Stage A", transitionSeconds = 10)
        val s2 = blockStage("b", "Stage B", transitionSeconds = 20)
        val s3 = blockStage("c", "Stage C", transitionSeconds = 30)
        engine.configureQueue(
            WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 10, totalRounds = 2, prepCountdownSeconds = 0),
            listOf(s1, s2, s3)
        )
        engine.start()

        val removedMiddle = engine.removeQueuedStageWithSnapshot("b")
        assertNotNull(removedMiddle)
        assertEquals(listOf("a", "c"), engine.snapshot.value.queuedStages.map { it.id })

        assertTrue(engine.restoreQueuedStage(removedMiddle!!))
        assertEquals(listOf("a", "b", "c"), engine.snapshot.value.queuedStages.map { it.id })
        engine.release()
    }

    @Test
    fun `restoreQueuedStage during multi-stage TRANSITION preserves elapsed transitionSecondsRemaining`() = runTest {
        val engine = createEngine()
        val activeStart = WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 5, totalRounds = 1, prepCountdownSeconds = 0)
        val stage1 = blockStage("s1", "Stage 1", transitionSeconds = 60, workSeconds = 15)
        val stage2 = blockStage("s2", "Stage 2", transitionSeconds = 20, workSeconds = 25)

        engine.configureQueue(activeStart, listOf(stage1, stage2))
        engine.start()
        tickSeconds(5)
        assertEquals(TimerPhase.TRANSITION, engine.snapshot.value.phase)
        assertEquals(60, engine.snapshot.value.roundSecondsRemaining)

        // Advance 48s into stage1's 60s transition -> 12s remaining
        tickSeconds(48)
        assertEquals(12, engine.snapshot.value.roundSecondsRemaining)

        // Remove head stage1 -> stage2 becomes head with 20s countdown
        val removedHead = engine.removeQueuedStageWithSnapshot("s1")
        assertNotNull(removedHead)
        assertTrue(removedHead!!.wasDuringTransitionHead)
        assertEquals(12, removedHead.transitionSecondsRemaining)
        assertEquals(TimerPhase.TRANSITION, engine.snapshot.value.phase)
        assertEquals(20, engine.snapshot.value.roundSecondsRemaining)

        // Undo restores stage1 at index 0 with 12s remaining (not reset back to 60s)
        assertTrue(engine.restoreQueuedStage(removedHead))
        val restored = engine.snapshot.value
        assertEquals(listOf("s1", "s2"), restored.queuedStages.map { it.id })
        assertEquals(TimerPhase.TRANSITION, restored.phase)
        assertEquals(12, restored.roundSecondsRemaining)
        assertEquals(12 + 15 + 20 + 25, restored.totalSecondsRemaining)
        engine.release()
    }
}
