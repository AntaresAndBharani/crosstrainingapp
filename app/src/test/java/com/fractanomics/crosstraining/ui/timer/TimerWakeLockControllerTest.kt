package com.fractanomics.crosstraining.ui.timer

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TimerWakeLockControllerTest {

    private class FakeTimerWakeLock : TimerWakeLock {
        override var isHeld: Boolean = false
        var acquireCount: Int = 0
        var releaseCount: Int = 0
        val acquiredTimeouts: MutableList<Long> = mutableListOf()

        override fun acquire(timeoutMillis: Long) {
            acquireCount++
            acquiredTimeouts += timeoutMillis
            isHeld = true
        }

        override fun release() {
            releaseCount++
            isHeld = false
        }
    }

    @Test
    fun `acquires bounded lease only while service active and running, avoids 1Hz spam, and renews inside window`() {
        var monoMs = 1_000L
        val fakeLock = FakeTimerWakeLock()
        val controller = TimerWakeLockController(
            wakeLock = fakeLock,
            monotonicClockMillis = { monoMs },
            leaseDurationMillis = 30L * 60L * 1_000L,
            renewWindowMillis = 2L * 60L * 1_000L
        )

        // Inactive service must never acquire even if snapshot says running
        controller.syncForSnapshot(TimerSnapshot(phase = TimerPhase.WORK, isRunning = true), isServiceActive = false)
        assertFalse(controller.isHeld)
        assertEquals(0, fakeLock.acquireCount)

        // Running active phases acquire once with exact bounded timeout
        controller.syncForSnapshot(TimerSnapshot(phase = TimerPhase.PREP, isRunning = true), isServiceActive = true)
        assertTrue(controller.isHeld)
        assertEquals(1, fakeLock.acquireCount)
        assertEquals(30L * 60L * 1_000L, fakeLock.acquiredTimeouts.single())

        // Simulate 1Hz snapshot emissions for 27 minutes -> zero redundant acquire calls
        repeat(27 * 60) {
            monoMs += 1_000L
            controller.syncForSnapshot(
                TimerSnapshot(phase = TimerPhase.WORK, isRunning = true, roundSecondsRemaining = 60),
                isServiceActive = true
            )
        }
        assertEquals(1, fakeLock.acquireCount)
        assertTrue(controller.isHeld)

        // Advance into the 2-minute renew window (28m01s elapsed -> remaining 1m59s <= 2m) -> renews bounded lease once
        monoMs += 61_000L
        controller.syncForSnapshot(TimerSnapshot(phase = TimerPhase.REST, isRunning = true), isServiceActive = true)
        assertEquals(2, fakeLock.acquireCount)
        assertTrue(controller.isHeld)

        // Subsequent 1Hz ticks inside new lease do not re-acquire
        monoMs += 1_000L
        controller.syncForSnapshot(TimerSnapshot(phase = TimerPhase.TRANSITION, isRunning = true), isServiceActive = true)
        assertEquals(2, fakeLock.acquireCount)
    }

    @Test
    fun `releases wake lock immediately on pause, IDLE, FINISHED, or inactive service`() {
        var monoMs = 5_000L
        val fakeLock = FakeTimerWakeLock()
        val controller = TimerWakeLockController(
            wakeLock = fakeLock,
            monotonicClockMillis = { monoMs }
        )

        controller.syncForSnapshot(TimerSnapshot(phase = TimerPhase.WORK, isRunning = true), isServiceActive = true)
        assertTrue(controller.isHeld)
        assertEquals(1, fakeLock.acquireCount)

        // Pause releases immediately; repeated paused updates stay released
        controller.syncForSnapshot(TimerSnapshot(phase = TimerPhase.WORK, isRunning = false), isServiceActive = true)
        assertFalse(controller.isHeld)
        assertEquals(1, fakeLock.releaseCount)

        controller.syncForSnapshot(TimerSnapshot(phase = TimerPhase.WORK, isRunning = false), isServiceActive = true)
        assertEquals(1, fakeLock.releaseCount)

        // Resume re-acquires immediately
        monoMs += 10_000L
        controller.syncForSnapshot(TimerSnapshot(phase = TimerPhase.WORK, isRunning = true), isServiceActive = true)
        assertTrue(controller.isHeld)
        assertEquals(2, fakeLock.acquireCount)

        // FINISHED releases immediately
        controller.syncForSnapshot(TimerSnapshot(phase = TimerPhase.FINISHED, isRunning = false), isServiceActive = true)
        assertFalse(controller.isHeld)
        assertEquals(2, fakeLock.releaseCount)

        // Re-acquire in TRANSITION then IDLE releases immediately
        controller.syncForSnapshot(TimerSnapshot(phase = TimerPhase.TRANSITION, isRunning = true), isServiceActive = true)
        assertTrue(controller.isHeld)
        controller.syncForSnapshot(TimerSnapshot(phase = TimerPhase.IDLE, isRunning = false), isServiceActive = true)
        assertFalse(controller.isHeld)
        assertEquals(3, fakeLock.releaseCount)

        // Re-acquire then service becomes inactive -> releases immediately
        controller.syncForSnapshot(TimerSnapshot(phase = TimerPhase.PREP, isRunning = true), isServiceActive = true)
        assertTrue(controller.isHeld)
        controller.syncForSnapshot(TimerSnapshot(phase = TimerPhase.PREP, isRunning = true), isServiceActive = false)
        assertFalse(controller.isHeld)
        assertEquals(4, fakeLock.releaseCount)
    }

    @Test
    fun `TimerTeardownController releases wake lock on ACTION_STOP and FINISHED teardown`() {
        val fakeLock = FakeTimerWakeLock()
        val wakeController = TimerWakeLockController(wakeLock = fakeLock, monotonicClockMillis = { 0L })
        val teardown = TimerTeardownController(
            onStopForeground = {},
            onDismissNotification = {},
            onReleaseMediaSession = {},
            onStopService = {},
            onReleaseWakeLock = { wakeController.release() }
        )
        val engine = TimerEngine(context = null, coroutineDispatcher = UnconfinedTestDispatcher())
        engine.configure(WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 10, totalRounds = 2, prepCountdownSeconds = 0))

        teardown.onServiceStarted()
        engine.start()
        wakeController.syncForSnapshot(engine.snapshot.value, isServiceActive = teardown.isServiceActive)
        assertTrue(wakeController.isHeld)

        teardown.handleStopAction(engine)
        assertFalse(wakeController.isHeld)
        assertEquals(1, fakeLock.releaseCount)

        // Restart then finish -> teardown releases wake lock
        teardown.onServiceStarted()
        engine.configure(WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 10, totalRounds = 1, prepCountdownSeconds = 0))
        engine.start()
        wakeController.syncForSnapshot(engine.snapshot.value, isServiceActive = teardown.isServiceActive)
        assertTrue(wakeController.isHeld)

        engine.skipRound() // -> FINISHED
        assertTrue(teardown.onSnapshotUpdated(engine.snapshot.value))
        assertFalse(wakeController.isHeld)
        assertEquals(2, fakeLock.releaseCount)

        engine.release()
    }
}
