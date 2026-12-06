package com.fractanomics.crosstraining.ui.timer

import com.fractanomics.crosstraining.ui.components.defaultConfigForMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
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
class TimerEngineAlertsTest {

    private class RecordingTimerAlertController : TimerAlertController {
        var lowBeepCount = 0
        var highBeepCount = 0
        var stopToneCount = 0
        var shortVibrateCount = 0
        var longVibrateCount = 0
        var cancelVibrationCount = 0
        var releaseCount = 0
        val events = mutableListOf<String>()

        override fun playBeep(high: Boolean) {
            if (high) {
                highBeepCount++
                events += "beep:high"
            } else {
                lowBeepCount++
                events += "beep:low"
            }
        }

        override fun stopTone() {
            stopToneCount++
            events += "stopTone"
        }

        override fun vibrateShort() {
            shortVibrateCount++
            events += "vibrate:short"
        }

        override fun vibrateLong() {
            longVibrateCount++
            events += "vibrate:long"
        }

        override fun cancelVibration() {
            cancelVibrationCount++
            events += "cancelVibration"
        }

        override fun release() {
            releaseCount++
            events += "release"
        }

        val totalAlertTriggers: Int
            get() = lowBeepCount + highBeepCount + shortVibrateCount + longVibrateCount
    }

    @Test
    fun `all timer config factories and engine initialize with sound and vibration disabled`() {
        val defaultCfg = WorkoutTimerConfig()
        assertFalse(defaultCfg.soundEnabled)
        assertFalse(defaultCfg.vibrationEnabled)

        TimerMode.entries.forEach { mode ->
            val modeCfg = defaultConfigForMode(mode)
            assertFalse("Expected soundEnabled=false for $mode", modeCfg.soundEnabled)
            assertFalse("Expected vibrationEnabled=false for $mode", modeCfg.vibrationEnabled)
        }

        val engine = TimerEngine(context = null, alertController = RecordingTimerAlertController())
        assertFalse(engine.currentConfig.soundEnabled)
        assertFalse(engine.currentConfig.vibrationEnabled)
        assertFalse(engine.snapshot.value.activeConfig.soundEnabled)
        assertFalse(engine.snapshot.value.activeConfig.vibrationEnabled)

        val warmupCfg = WorkoutWarmupDefaults.FACTORY_DEFAULT.toStartingConfig()
        assertFalse(warmupCfg.soundEnabled)
        assertFalse(warmupCfg.vibrationEnabled)

        val entries = listOf(
            SessionTimerBlockEntry("b1", 0, "Squat", 3),
            SessionTimerBlockEntry("b2", 1, "Press", 3)
        )
        val fromAnchor = WorkoutTimerQueueBuilder.buildFromAnchor(entries, 0)!!
        assertFalse(fromAnchor.startingConfig.soundEnabled)
        assertFalse(fromAnchor.startingConfig.vibrationEnabled)
        assertTrue(fromAnchor.queuedStages.all { !it.config.soundEnabled && !it.config.vibrationEnabled })

        val fromWarmup = WorkoutTimerQueueBuilder.buildFromWarmup(entries)!!
        assertFalse(fromWarmup.startingConfig.soundEnabled)
        assertFalse(fromWarmup.startingConfig.vibrationEnabled)
        assertTrue(fromWarmup.queuedStages.all { !it.config.soundEnabled && !it.config.vibrationEnabled })

        val parsed = WorkoutTimerConfigParser.parse("E3MOM", roundCount = 4, workoutLabel = "Squat")!!
        assertFalse(parsed.soundEnabled)
        assertFalse(parsed.vibrationEnabled)
    }

    @Test
    fun `default config executes full PREP WORK REST TRANSITION Stage2 FINISHED silently`() = runTest {
        val alerts = RecordingTimerAlertController()
        val engine = TimerEngine(
            context = null,
            coroutineDispatcher = StandardTestDispatcher(testScheduler),
            alertController = alerts
        )

        val stage1 = WorkoutTimerConfig(
            mode = TimerMode.TABATA,
            workSeconds = 4,
            restSeconds = 4,
            totalRounds = 1,
            prepCountdownSeconds = 3
        )
        val stage2 = QueuedTimerStage(
            config = WorkoutTimerConfig(
                mode = TimerMode.REST,
                restSeconds = 4,
                totalRounds = 1,
                prepCountdownSeconds = 0
            ),
            transitionSeconds = 4
        )
        engine.configureQueue(stage1, listOf(stage2))
        engine.start()
        runCurrent()

        advanceTimeBy(30_000)
        runCurrent()

        assertEquals(TimerPhase.FINISHED, engine.snapshot.value.phase)
        assertEquals(0, alerts.totalAlertTriggers)
    }

    @Test
    fun `live toggle ON is silent immediately and triggers on next countdown ticks in PREP including pause resume`() = runTest {
        val alerts = RecordingTimerAlertController()
        val engine = TimerEngine(
            context = null,
            coroutineDispatcher = StandardTestDispatcher(testScheduler),
            alertController = alerts
        )

        engine.configure(
            WorkoutTimerConfig(
                mode = TimerMode.REST,
                restSeconds = 5,
                totalRounds = 1,
                prepCountdownSeconds = 5
            )
        )
        engine.start()
        runCurrent()
        assertEquals(TimerPhase.PREP, engine.snapshot.value.phase)

        // Turn ON during PREP: must be silent immediately
        engine.setSoundEnabled(true)
        engine.setVibrationEnabled(true)
        assertEquals(0, alerts.totalAlertTriggers)
        assertTrue(engine.snapshot.value.activeConfig.soundEnabled)
        assertTrue(engine.snapshot.value.activeConfig.vibrationEnabled)

        // Advance 2s into PREP (prepLeft 5 -> 4 -> 3; 3 fires low beep + short vibrate)
        advanceTimeBy(2_000)
        runCurrent()
        assertTrue(alerts.lowBeepCount >= 1)
        assertTrue(alerts.shortVibrateCount >= 1)

        // Pause during PREP, disable sound, resume via runTimerLoop
        engine.pause()
        val beepsBeforeMute = alerts.lowBeepCount + alerts.highBeepCount
        engine.setSoundEnabled(false)
        assertEquals(1, alerts.stopToneCount)
        assertFalse(engine.snapshot.value.activeConfig.soundEnabled)
        assertTrue(engine.snapshot.value.activeConfig.vibrationEnabled)

        engine.start()
        advanceTimeBy(4_000)
        runCurrent()

        assertEquals(beepsBeforeMute, alerts.lowBeepCount + alerts.highBeepCount)
        assertTrue(alerts.shortVibrateCount >= 2)
    }

    @Test
    fun `live toggle OFF immediately cancels in-flight alerts and suppresses subsequent ticks in WORK and REST`() = runTest {
        val alerts = RecordingTimerAlertController()
        val engine = TimerEngine(
            context = null,
            coroutineDispatcher = StandardTestDispatcher(testScheduler),
            alertController = alerts
        )

        engine.configure(
            WorkoutTimerConfig(
                mode = TimerMode.TABATA,
                workSeconds = 5,
                restSeconds = 5,
                totalRounds = 1,
                prepCountdownSeconds = 0,
                soundEnabled = true,
                vibrationEnabled = true
            )
        )
        engine.start()
        runCurrent()

        // 2s elapsed -> 3s remaining -> low beep + short vibrate
        advanceTimeBy(2_000)
        runCurrent()
        assertEquals(1, alerts.lowBeepCount)
        assertEquals(1, alerts.shortVibrateCount)

        // Disable both mid-WORK
        engine.setSoundEnabled(false)
        engine.setVibrationEnabled(false)
        assertEquals(1, alerts.stopToneCount)
        assertEquals(1, alerts.cancelVibrationCount)

        // Finish WORK and enter REST -> no more alerts
        advanceTimeBy(3_000)
        runCurrent()
        assertEquals(TimerPhase.REST, engine.snapshot.value.phase)
        assertEquals(1, alerts.lowBeepCount)
        assertEquals(0, alerts.highBeepCount)
        assertEquals(1, alerts.shortVibrateCount)
        assertEquals(0, alerts.longVibrateCount)

        // Enable vibration only during REST -> silent ON, then fires on 3-2-1-0
        engine.setVibrationEnabled(true)
        assertEquals(1, alerts.shortVibrateCount)
        assertEquals(0, alerts.longVibrateCount)

        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(TimerPhase.FINISHED, engine.snapshot.value.phase)
        assertEquals(1, alerts.lowBeepCount)
        assertEquals(0, alerts.highBeepCount)
        assertTrue(alerts.shortVibrateCount >= 4)
        assertTrue(alerts.longVibrateCount >= 1)
    }

    @Test
    fun `live toggle propagates across queued stages, promotions, edits, undo restores, restart, and continue`() = runTest {
        val alerts = RecordingTimerAlertController()
        val engine = TimerEngine(
            context = null,
            coroutineDispatcher = UnconfinedTestDispatcher(testScheduler),
            alertController = alerts
        )

        val stage1 = WorkoutTimerConfig(mode = TimerMode.REST, restSeconds = 5, totalRounds = 1, prepCountdownSeconds = 0)
        val stage2 = QueuedTimerStage(
            config = WorkoutTimerConfig(mode = TimerMode.REST, restSeconds = 5, totalRounds = 1, prepCountdownSeconds = 0, workoutLabel = "Block 2"),
            transitionSeconds = 5,
            id = "s2"
        )
        val stage3 = QueuedTimerStage(
            config = WorkoutTimerConfig(mode = TimerMode.REST, restSeconds = 5, totalRounds = 1, prepCountdownSeconds = 0, workoutLabel = "Block 3"),
            transitionSeconds = 5,
            id = "s3"
        )
        engine.configureQueue(stage1, listOf(stage2, stage3))
        engine.start()

        // Toggle ON during Stage 1 -> propagates to all queued stages
        engine.setSoundEnabled(true)
        engine.setVibrationEnabled(true)
        assertTrue(engine.snapshot.value.queuedStages.all { it.config.soundEnabled && it.config.vibrationEnabled })

        // appendQueuedStage with false flags still inherits active run flags
        engine.appendQueuedStage(
            QueuedTimerStage(
                config = WorkoutTimerConfig(mode = TimerMode.REST, restSeconds = 5, soundEnabled = false, vibrationEnabled = false),
                transitionSeconds = 5,
                id = "s4"
            )
        )
        assertTrue(engine.snapshot.value.queuedStages.first { it.id == "s4" }.config.soundEnabled)
        assertTrue(engine.snapshot.value.queuedStages.first { it.id == "s4" }.config.vibrationEnabled)

        // Remove s3, toggle vibration OFF, then restore s3 -> restored stage gets updated vibration=false
        val removedS3 = engine.removeQueuedStageWithSnapshot("s3")
        assertNotNull(removedS3)
        engine.setVibrationEnabled(false)
        assertTrue(engine.restoreQueuedStage(removedS3!!))
        val restoredS3 = engine.snapshot.value.queuedStages.first { it.id == "s3" }
        assertTrue(restoredS3.config.soundEnabled)
        assertFalse(restoredS3.config.vibrationEnabled)

        // Enter TRANSITION to s2, update head stage with stale flags -> stays synced to active run
        engine.skipRound()
        assertEquals(TimerPhase.TRANSITION, engine.snapshot.value.phase)
        engine.updateQueuedStage(
            "s2",
            stage2.copy(
                transitionSeconds = 10,
                config = stage2.config.copy(soundEnabled = false, vibrationEnabled = true)
            )
        )
        val headAfterUpdate = engine.snapshot.value.queuedStages.first()
        assertTrue(headAfterUpdate.config.soundEnabled)
        assertFalse(headAfterUpdate.config.vibrationEnabled)

        // Remove sole head mid-TRANSITION -> FINISHED, restore -> stays synced
        engine.setQueuedStages(listOf(headAfterUpdate))
        val removedHead = engine.removeQueuedStageWithSnapshot("s2")
        assertNotNull(removedHead)
        assertEquals(TimerPhase.FINISHED, engine.snapshot.value.phase)
        assertTrue(engine.restoreQueuedStage(removedHead!!))
        assertEquals(TimerPhase.TRANSITION, engine.snapshot.value.phase)
        assertTrue(engine.snapshot.value.queuedStages.first().config.soundEnabled)
        assertFalse(engine.snapshot.value.queuedStages.first().config.vibrationEnabled)

        // Promote to s2 -> preserves sound=true, vibration=false
        engine.skipRound()
        assertEquals(TimerPhase.WORK, engine.snapshot.value.phase)
        assertEquals("Block 2", engine.snapshot.value.workoutLabel)
        assertTrue(engine.snapshot.value.activeConfig.soundEnabled)
        assertFalse(engine.snapshot.value.activeConfig.vibrationEnabled)

        // Restart current stage preserves active run flags
        engine.restartCurrentStage()
        assertTrue(engine.snapshot.value.activeConfig.soundEnabled)
        assertFalse(engine.snapshot.value.activeConfig.vibrationEnabled)

        // Finish stage -> setSoundEnabled is a no-op in FINISHED
        engine.skipRound()
        assertEquals(TimerPhase.FINISHED, engine.snapshot.value.phase)
        engine.setSoundEnabled(false)
        assertTrue(engine.snapshot.value.activeConfig.soundEnabled)

        // continueFromFinished with transitionSeconds > 0 preserves run flags
        engine.continueFromFinished(
            nextConfig = WorkoutTimerConfig(mode = TimerMode.REST, restSeconds = 5, soundEnabled = false, vibrationEnabled = true),
            transitionSeconds = 5
        )
        assertEquals(TimerPhase.TRANSITION, engine.snapshot.value.phase)
        assertTrue(engine.snapshot.value.queuedStages.first().config.soundEnabled)
        assertFalse(engine.snapshot.value.queuedStages.first().config.vibrationEnabled)

        // Skip transition + stage to FINISHED, then continueFromFinished with 0s transition
        engine.skipRound()
        engine.skipRound()
        assertEquals(TimerPhase.FINISHED, engine.snapshot.value.phase)
        engine.continueFromFinished(
            nextConfig = WorkoutTimerConfig(mode = TimerMode.REST, restSeconds = 5, soundEnabled = false, vibrationEnabled = true),
            transitionSeconds = 0
        )
        assertEquals(TimerPhase.WORK, engine.snapshot.value.phase)
        assertTrue(engine.snapshot.value.activeConfig.soundEnabled)
        assertFalse(engine.snapshot.value.activeConfig.vibrationEnabled)
    }

    @Test
    fun `reset stop stopAndClearAll and replaceTimerQueue cancel alerts and enforce reset-to-off semantics`() = runTest {
        val alerts = RecordingTimerAlertController()
        val engine = TimerEngine(
            context = null,
            coroutineDispatcher = UnconfinedTestDispatcher(testScheduler),
            alertController = alerts
        )

        // configureQueue stamps starting config alert flags onto pre-queued stages
        val startOn = WorkoutTimerConfig(
            mode = TimerMode.REST,
            restSeconds = 10,
            prepCountdownSeconds = 0,
            soundEnabled = true,
            vibrationEnabled = true
        )
        val staleQueued = QueuedTimerStage(
            config = WorkoutTimerConfig(mode = TimerMode.REST, restSeconds = 10, soundEnabled = false, vibrationEnabled = false),
            transitionSeconds = 10
        )
        engine.configureQueue(startOn, listOf(staleQueued))
        assertTrue(engine.snapshot.value.queuedStages.first().config.soundEnabled)
        assertTrue(engine.snapshot.value.queuedStages.first().config.vibrationEnabled)

        engine.start()
        engine.reset()
        assertEquals(TimerPhase.IDLE, engine.snapshot.value.phase)
        assertFalse(engine.currentConfig.soundEnabled)
        assertFalse(engine.currentConfig.vibrationEnabled)
        assertFalse(engine.snapshot.value.activeConfig.soundEnabled)
        assertFalse(engine.snapshot.value.activeConfig.vibrationEnabled)
        assertEquals(1, alerts.stopToneCount)
        assertEquals(1, alerts.cancelVibrationCount)

        // Enable again, then stopAndClearAll resets back to false
        engine.configure(startOn)
        engine.start()
        engine.stopAndClearAll()
        assertFalse(engine.currentConfig.soundEnabled)
        assertFalse(engine.currentConfig.vibrationEnabled)
        assertEquals(2, alerts.stopToneCount)
        assertEquals(2, alerts.cancelVibrationCount)

        // replaceTimerQueue cancels active alerts and stamps newConfig's flags onto replaced queue
        engine.configure(startOn)
        engine.start()
        val freshOff = WorkoutTimerConfig(
            mode = TimerMode.REST,
            restSeconds = 10,
            prepCountdownSeconds = 0,
            soundEnabled = false,
            vibrationEnabled = false
        )
        val staleOnQueued = QueuedTimerStage(
            config = WorkoutTimerConfig(mode = TimerMode.REST, restSeconds = 10, soundEnabled = true, vibrationEnabled = true),
            transitionSeconds = 10
        )
        engine.replaceTimerQueue(freshOff, listOf(staleOnQueued))
        assertFalse(engine.snapshot.value.activeConfig.soundEnabled)
        assertFalse(engine.snapshot.value.activeConfig.vibrationEnabled)
        assertFalse(engine.snapshot.value.queuedStages.first().config.soundEnabled)
        assertFalse(engine.snapshot.value.queuedStages.first().config.vibrationEnabled)
        assertEquals(3, alerts.stopToneCount)
        assertEquals(3, alerts.cancelVibrationCount)
    }

    @Test
    fun `resolveLiveAlertControlsUiState shows pills only in ongoing phases and formats descriptions`() {
        val ongoingPhases = listOf(TimerPhase.PREP, TimerPhase.WORK, TimerPhase.REST, TimerPhase.TRANSITION)
        ongoingPhases.forEach { phase ->
            val offState = ContinuousTimerUiResolver.resolveLiveAlertControlsUiState(
                TimerSnapshot(phase = phase, activeConfig = WorkoutTimerConfig(soundEnabled = false, vibrationEnabled = false))
            )
            assertTrue("Expected visible in $phase", offState.showControls)
            assertFalse(offState.soundEnabled)
            assertFalse(offState.vibrationEnabled)
            assertEquals("Audio beeps, off", offState.soundContentDescription)
            assertEquals("Vibration, off", offState.vibrationContentDescription)

            val onState = ContinuousTimerUiResolver.resolveLiveAlertControlsUiState(
                TimerSnapshot(phase = phase, activeConfig = WorkoutTimerConfig(soundEnabled = true, vibrationEnabled = true))
            )
            assertTrue(onState.showControls)
            assertTrue(onState.soundEnabled)
            assertTrue(onState.vibrationEnabled)
            assertEquals("Audio beeps, on", onState.soundContentDescription)
            assertEquals("Vibration, on", onState.vibrationContentDescription)
        }

        listOf(TimerPhase.IDLE, TimerPhase.FINISHED).forEach { phase ->
            val hidden = ContinuousTimerUiResolver.resolveLiveAlertControlsUiState(TimerSnapshot(phase = phase))
            assertFalse("Expected hidden in $phase", hidden.showControls)
        }
    }

    @Test
    fun `syncQueuedStagesForWorkoutRestore updates captured stage alert flags to match activeConfig`() {
        val entries = listOf(
            SessionTimerBlockEntry("b1", 0, "Squat", 3),
            SessionTimerBlockEntry("b2", 1, "Bench", 3)
        )
        val snapshot = TimerSnapshot(
            phase = TimerPhase.WORK,
            activeConfig = WorkoutTimerConfig(
                sourceBlockKey = "b1",
                soundEnabled = true,
                vibrationEnabled = false
            ),
            queuedStages = emptyList()
        )
        val capturedStale = QueuedTimerStage(
            config = WorkoutTimerConfig(
                sourceBlockKey = "b2",
                workoutLabel = "Bench",
                soundEnabled = false,
                vibrationEnabled = true
            ),
            transitionSeconds = 60
        )

        val restored = WorkoutTimerQueueBuilder.syncQueuedStagesForWorkoutRestore(
            snapshot = snapshot,
            restoredEntry = entries[1],
            orderedEntries = entries,
            capturedStage = capturedStale
        )

        assertNotNull(restored)
        assertEquals(1, restored!!.size)
        assertTrue(restored.first().config.soundEnabled)
        assertFalse(restored.first().config.vibrationEnabled)
    }
}
