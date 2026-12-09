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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ContinuousTimerTest {

    private fun TestScope.createEngine(): TimerEngine =
        TimerEngine(context = null, coroutineDispatcher = UnconfinedTestDispatcher(testScheduler))

    private fun TestScope.tickSeconds(seconds: Int) {
        repeat(seconds) {
            advanceTimeBy(1_000L)
            runCurrent()
        }
    }

    @Test
    fun `group 1 - pre-plan and live mode chaining flows through TRANSITION, promotes stage, frees queue slot for stage 3`() = runTest {
        val engine = createEngine()

        val stage1 = WorkoutTimerConfig(
            mode = TimerMode.EMOM,
            intervalSeconds = 10,
            totalRounds = 2,
            prepCountdownSeconds = 0
        )
        val stage2 = WorkoutTimerConfig(
            mode = TimerMode.AMRAP,
            targetMinutes = 1,
            totalRounds = 1,
            prepCountdownSeconds = 0
        )
        val stage3 = WorkoutTimerConfig(
            mode = TimerMode.REST,
            restSeconds = 15,
            totalRounds = 1,
            prepCountdownSeconds = 0
        )

        engine.configure(stage1, QueuedTimerStage(config = stage2, transitionSeconds = 60))
        assertEquals(TimerPhase.IDLE, engine.snapshot.value.phase)
        assertNotNull(engine.snapshot.value.queuedNextStage)
        assertEquals(60 + 20 + 60, engine.snapshot.value.totalSecondsRemaining)

        engine.start()
        assertEquals(TimerPhase.WORK, engine.snapshot.value.phase)
        assertEquals(1, engine.snapshot.value.currentRound)
        assertEquals(0, engine.snapshot.value.completedStagesCount)

        // Complete Round 1 (10s) and Round 2 (10s) -> enters TRANSITION
        tickSeconds(20)
        val transitionSnap = engine.snapshot.value
        assertEquals(TimerPhase.TRANSITION, transitionSnap.phase)
        assertTrue(transitionSnap.isRunning)
        assertEquals(60, transitionSnap.roundSecondsRemaining)
        assertEquals(0, transitionSnap.completedStagesCount)
        assertEquals(TimerMode.AMRAP, transitionSnap.queuedNextStage?.config?.mode)

        // Complete 60s transition -> promotes Stage 2 (AMRAP), frees queuedNextStage for Stage 3
        tickSeconds(60)
        val stage2Snap = engine.snapshot.value
        assertEquals(TimerPhase.WORK, stage2Snap.phase)
        assertEquals(TimerMode.AMRAP, stage2Snap.mode)
        assertTrue(stage2Snap.isRunning)
        assertEquals(1, stage2Snap.currentRound)
        assertEquals(60, stage2Snap.roundSecondsRemaining)
        assertNull(stage2Snap.queuedNextStage)
        assertEquals(1, stage2Snap.completedStagesCount)

        // Queue Stage 3 live mid-Stage 2, skip Stage 2 -> finishes via 0s / queues cleanly
        engine.setQueuedNextStage(QueuedTimerStage(config = stage3, transitionSeconds = 0))
        assertEquals(TimerMode.REST, engine.snapshot.value.queuedNextStage?.config?.mode)

        engine.skipRound()
        val stage3Snap = engine.snapshot.value
        assertEquals(TimerPhase.WORK, stage3Snap.phase)
        assertEquals(TimerMode.REST, stage3Snap.mode)
        assertEquals(2, stage3Snap.completedStagesCount)
        assertNull(stage3Snap.queuedNextStage)

        engine.release()
    }

    @Test
    fun `group 2 - zero second transition bypasses TRANSITION and promotes stage 2 immediately`() = runTest {
        val engine = createEngine()

        val stage1 = WorkoutTimerConfig(
            mode = TimerMode.EMOM,
            intervalSeconds = 5,
            totalRounds = 1,
            prepCountdownSeconds = 0
        )
        val stage2 = WorkoutTimerConfig(
            mode = TimerMode.TABATA,
            workSeconds = 20,
            restSeconds = 10,
            totalRounds = 4,
            prepCountdownSeconds = 0
        )

        engine.configure(stage1, QueuedTimerStage(config = stage2, transitionSeconds = 0))
        engine.start()

        tickSeconds(5)
        val promoted = engine.snapshot.value
        assertEquals(TimerPhase.WORK, promoted.phase)
        assertEquals(TimerMode.TABATA, promoted.mode)
        assertEquals(1, promoted.currentRound)
        assertEquals(4, promoted.totalRounds)
        assertEquals(20, promoted.roundSecondsRemaining)
        assertEquals(10, promoted.activeRoundRestSeconds)
        assertEquals(1, promoted.completedStagesCount)
        assertNull(promoted.queuedNextStage)

        engine.release()
    }

    @Test
    fun `group 3 - mid-transition live edits, config update, and Start Now while paused`() = runTest {
        val engine = createEngine()

        val stage1 = WorkoutTimerConfig(
            mode = TimerMode.REST,
            restSeconds = 5,
            totalRounds = 1,
            prepCountdownSeconds = 0
        )
        val stage2 = WorkoutTimerConfig(
            mode = TimerMode.AMRAP,
            targetMinutes = 5,
            totalRounds = 1,
            prepCountdownSeconds = 0
        )
        val replacementStage2 = WorkoutTimerConfig(
            mode = TimerMode.EMOM,
            intervalSeconds = 30,
            totalRounds = 4,
            prepCountdownSeconds = 0
        )

        engine.configure(stage1, QueuedTimerStage(stage2, transitionSeconds = 60))
        engine.start()
        tickSeconds(5)
        assertEquals(TimerPhase.TRANSITION, engine.snapshot.value.phase)
        assertEquals(60, engine.snapshot.value.roundSecondsRemaining)

        // Adjust +15s and -15s, then set exact transition time
        engine.adjustTransitionRemaining(15)
        assertEquals(75, engine.snapshot.value.roundSecondsRemaining)
        engine.setTransitionRemaining(25)
        assertEquals(25, engine.snapshot.value.roundSecondsRemaining)

        // Swap upcoming queued mode live during TRANSITION
        engine.updateQueuedNextConfig(replacementStage2)
        assertEquals(TimerMode.EMOM, engine.snapshot.value.queuedNextStage?.config?.mode)

        // Pause during transition, then Start Now (skipRound) must promote & resume running!
        engine.pause()
        assertFalse(engine.snapshot.value.isRunning)
        engine.skipRound()

        val stage2Running = engine.snapshot.value
        assertEquals(TimerPhase.WORK, stage2Running.phase)
        assertEquals(TimerMode.EMOM, stage2Running.mode)
        assertTrue(stage2Running.isRunning)
        assertEquals(30, stage2Running.roundSecondsRemaining)
        assertEquals(1, stage2Running.completedStagesCount)

        engine.release()
    }

    @Test
    fun `group 4 - carry-forward Remaining Sets overrides persist across all remaining sets, accumulate sequentially, and Tabata 0s rest skips REST`() = runTest {
        val engine = createEngine()

        // 4A: User scenario — E3MOM 180s x 9 sets: +30s during Set 3 (210s for Sets 4..9), -15s during Set 6 (195s for Sets 7..9)
        val e3mom = WorkoutTimerConfig(
            mode = TimerMode.EMOM,
            intervalSeconds = 180,
            totalRounds = 9,
            prepCountdownSeconds = 0
        )
        engine.configure(e3mom)
        engine.start()
        tickSeconds(180 + 180) // Finish R1 and R2 -> enter R3
        assertEquals(3, engine.snapshot.value.currentRound)
        assertEquals(180, engine.snapshot.value.roundSecondsRemaining)

        tickSeconds(80) // 100s left in R3
        assertEquals(100, engine.snapshot.value.roundSecondsRemaining)
        assertEquals(100 + 6 * 180, engine.snapshot.value.totalSecondsRemaining)

        // Add +30s during Set 3 -> R3 stays untouched; R4..R9 become 210s (+180s total remaining)
        engine.adjustRemainingRoundsDuration(30)
        assertEquals(210, engine.snapshot.value.remainingRoundsDurationOverrideSeconds)
        assertEquals(100, engine.snapshot.value.roundSecondsRemaining)
        assertEquals(180, engine.snapshot.value.roundTotalSeconds)
        assertEquals(100 + 6 * 210, engine.snapshot.value.totalSecondsRemaining)

        // Advance through R3 -> R4, R5, R6 all start at 210s while override persists
        tickSeconds(100)
        assertEquals(4, engine.snapshot.value.currentRound)
        assertEquals(210, engine.snapshot.value.roundSecondsRemaining)
        assertEquals(210, engine.snapshot.value.roundTotalSeconds)
        assertEquals(210, engine.snapshot.value.remainingRoundsDurationOverrideSeconds)

        tickSeconds(210)
        assertEquals(5, engine.snapshot.value.currentRound)
        assertEquals(210, engine.snapshot.value.roundSecondsRemaining)
        assertEquals(210, engine.snapshot.value.remainingRoundsDurationOverrideSeconds)

        tickSeconds(210)
        assertEquals(6, engine.snapshot.value.currentRound)
        assertEquals(210, engine.snapshot.value.roundSecondsRemaining)
        assertEquals(210, engine.snapshot.value.remainingRoundsDurationOverrideSeconds)

        // During Set 6 (100s left), remove 15s -> R6 stays 210s, R7..R9 become 195s (-45s total remaining)
        tickSeconds(110)
        assertEquals(100, engine.snapshot.value.roundSecondsRemaining)
        engine.adjustRemainingRoundsDuration(-15)
        assertEquals(195, engine.snapshot.value.remainingRoundsDurationOverrideSeconds)
        assertEquals(100, engine.snapshot.value.roundSecondsRemaining)
        assertEquals(210, engine.snapshot.value.roundTotalSeconds)
        assertEquals(100 + 3 * 195, engine.snapshot.value.totalSecondsRemaining)

        // Advance through R6 -> R7, R8, R9 all start at 195s
        tickSeconds(100)
        assertEquals(7, engine.snapshot.value.currentRound)
        assertEquals(195, engine.snapshot.value.roundSecondsRemaining)
        assertEquals(195, engine.snapshot.value.roundTotalSeconds)

        tickSeconds(195)
        assertEquals(8, engine.snapshot.value.currentRound)
        assertEquals(195, engine.snapshot.value.roundSecondsRemaining)

        tickSeconds(195)
        assertEquals(9, engine.snapshot.value.currentRound)
        assertEquals(195, engine.snapshot.value.roundSecondsRemaining)

        tickSeconds(195)
        assertEquals(TimerPhase.FINISHED, engine.snapshot.value.phase)
        assertNull(engine.snapshot.value.remainingRoundsDurationOverrideSeconds)

        // 4B: Baseline normalization, explicit reset, and 5s clamp check
        engine.replaceTimer(WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 180, totalRounds = 4, prepCountdownSeconds = 0))
        engine.adjustRemainingRoundsDuration(15)
        assertEquals(195, engine.snapshot.value.remainingRoundsDurationOverrideSeconds)
        engine.adjustRemainingRoundsDuration(-15)
        assertNull(engine.snapshot.value.remainingRoundsDurationOverrideSeconds)

        engine.setRemainingRoundsDuration(210)
        assertEquals(210, engine.snapshot.value.remainingRoundsDurationOverrideSeconds)
        engine.resetRemainingRoundsDuration()
        assertNull(engine.snapshot.value.remainingRoundsDurationOverrideSeconds)
        assertEquals(4 * 180, engine.snapshot.value.totalSecondsRemaining)

        engine.setRemainingRoundsDuration(1)
        assertEquals(5, engine.snapshot.value.remainingRoundsDurationOverrideSeconds)

        // 4C: Tabata Work & Rest carry forward across R2..R4, 0s rest skips REST across remaining rounds, and independent rest reset
        val tabata = WorkoutTimerConfig(
            mode = TimerMode.TABATA,
            workSeconds = 10,
            restSeconds = 5,
            totalRounds = 4,
            prepCountdownSeconds = 0
        )
        engine.replaceTimer(tabata)
        assertEquals(1, engine.snapshot.value.currentRound)

        engine.setRemainingRoundsDuration(12)
        engine.setRemainingRoundsRestDuration(0)
        assertEquals(12, engine.snapshot.value.remainingRoundsDurationOverrideSeconds)
        assertEquals(0, engine.snapshot.value.remainingRoundsRestOverrideSeconds)

        // R1 keeps base 10s WORK + 5s REST -> enters R2 WORK (12s, rest = 0s)
        tickSeconds(10)
        assertEquals(TimerPhase.REST, engine.snapshot.value.phase)
        assertEquals(1, engine.snapshot.value.currentRound)
        tickSeconds(5)
        assertEquals(TimerPhase.WORK, engine.snapshot.value.phase)
        assertEquals(2, engine.snapshot.value.currentRound)
        assertEquals(12, engine.snapshot.value.roundSecondsRemaining)
        assertEquals(0, engine.snapshot.value.activeRoundRestSeconds)

        // Complete R2 WORK (12s) -> skips R2 REST directly into R3 WORK (12s, rest = 0s)
        tickSeconds(12)
        assertEquals(TimerPhase.WORK, engine.snapshot.value.phase)
        assertEquals(3, engine.snapshot.value.currentRound)
        assertEquals(12, engine.snapshot.value.roundSecondsRemaining)
        assertEquals(0, engine.snapshot.value.activeRoundRestSeconds)

        // Reset only Rest override during R3 -> Work override (12s) stays, R4 gets base 5s REST while R3 skips REST
        engine.resetRemainingRoundsRestDuration()
        assertEquals(12, engine.snapshot.value.remainingRoundsDurationOverrideSeconds)
        assertNull(engine.snapshot.value.remainingRoundsRestOverrideSeconds)

        tickSeconds(12)
        assertEquals(TimerPhase.WORK, engine.snapshot.value.phase)
        assertEquals(4, engine.snapshot.value.currentRound)
        assertEquals(12, engine.snapshot.value.roundSecondsRemaining)
        assertEquals(5, engine.snapshot.value.activeRoundRestSeconds)

        tickSeconds(12)
        assertEquals(TimerPhase.REST, engine.snapshot.value.phase)
        assertEquals(5, engine.snapshot.value.roundSecondsRemaining)
        tickSeconds(5)
        assertEquals(TimerPhase.FINISHED, engine.snapshot.value.phase)

        engine.release()
    }

    @Test
    fun `group 5 - all 6 modes support multi-round execution and adjustTotalRounds preserves carry-forward overrides`() = runTest {
        val engine = createEngine()

        // Verify AMRAP, TIME_CAP, DEATH_BY, REST, EMOM, TABATA all run multi-round sequentially
        val multiConfigs = listOf(
            WorkoutTimerConfig(mode = TimerMode.AMRAP, targetDurationSeconds = 6, totalRounds = 2, prepCountdownSeconds = 0),
            WorkoutTimerConfig(mode = TimerMode.TIME_CAP, targetDurationSeconds = 6, totalRounds = 2, prepCountdownSeconds = 0),
            WorkoutTimerConfig(mode = TimerMode.DEATH_BY, intervalSeconds = 6, totalRounds = 2, prepCountdownSeconds = 0),
            WorkoutTimerConfig(mode = TimerMode.REST, restSeconds = 6, totalRounds = 2, prepCountdownSeconds = 0),
            WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 6, totalRounds = 2, prepCountdownSeconds = 0),
            WorkoutTimerConfig(mode = TimerMode.TABATA, workSeconds = 6, restSeconds = 0, totalRounds = 2, prepCountdownSeconds = 0)
        )

        multiConfigs.forEach { cfg ->
            engine.replaceTimer(cfg)
            assertEquals(1, engine.snapshot.value.currentRound)
            assertEquals(2, engine.snapshot.value.totalRounds)
            tickSeconds(6)
            assertEquals("${cfg.mode} should advance to round 2", 2, engine.snapshot.value.currentRound)
            assertEquals(TimerPhase.WORK, engine.snapshot.value.phase)
            tickSeconds(6)
            assertEquals("${cfg.mode} should finish after round 2", TimerPhase.FINISHED, engine.snapshot.value.phase)
        }

        // Verify lower bound clamp >= currentRound AND retain carry-forward pace across shrink/re-expand and final-round +1
        engine.replaceTimer(
            WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 20, totalRounds = 3, prepCountdownSeconds = 0)
        )
        engine.skipRound() // Now at Round 2 of 3
        assertEquals(2, engine.snapshot.value.currentRound)

        engine.setRemainingRoundsDuration(35)
        assertEquals(35, engine.snapshot.value.remainingRoundsDurationOverrideSeconds)

        // Shrinking down to currentRound (2) preserves carry-forward pace so adding rounds back keeps 35s
        engine.setTotalRounds(1)
        assertEquals(2, engine.snapshot.value.totalRounds)
        assertEquals(35, engine.snapshot.value.remainingRoundsDurationOverrideSeconds)

        engine.adjustTotalRounds(1) // 2 -> 3
        assertEquals(3, engine.snapshot.value.totalRounds)
        assertEquals(35, engine.snapshot.value.remainingRoundsDurationOverrideSeconds)
        assertEquals(20 + 35, engine.snapshot.value.totalSecondsRemaining)

        // Advance to final round 3 (runs 35s), then tap +1 on Rounds -> R4 inherits 35s
        engine.skipRound()
        assertEquals(3, engine.snapshot.value.currentRound)
        assertEquals(35, engine.snapshot.value.roundSecondsRemaining)
        assertEquals(35, engine.snapshot.value.remainingRoundsDurationOverrideSeconds)

        engine.adjustTotalRounds(1) // 3 -> 4
        assertEquals(4, engine.snapshot.value.totalRounds)
        assertEquals(35 + 35, engine.snapshot.value.totalSecondsRemaining)
        engine.skipRound()
        assertEquals(4, engine.snapshot.value.currentRound)
        assertEquals(35, engine.snapshot.value.roundSecondsRemaining)

        engine.release()
    }

    @Test
    fun `group 6 - continueFromFinished, restartCurrentStage preserves queue, and stopAndClearAll resets all`() = runTest {
        val engine = createEngine()

        val stage1 = WorkoutTimerConfig(
            mode = TimerMode.REST,
            restSeconds = 5,
            totalRounds = 1,
            prepCountdownSeconds = 0
        )
        val stage2 = WorkoutTimerConfig(
            mode = TimerMode.EMOM,
            intervalSeconds = 10,
            totalRounds = 3,
            prepCountdownSeconds = 0
        )

        engine.configure(stage1)
        engine.start()
        tickSeconds(5)
        assertEquals(TimerPhase.FINISHED, engine.snapshot.value.phase)

        // Add another mode directly (0s transition) -> increments completedStagesCount & runs Stage 2
        engine.continueFromFinished(stage2, transitionSeconds = 0)
        assertEquals(TimerPhase.WORK, engine.snapshot.value.phase)
        assertEquals(TimerMode.EMOM, engine.snapshot.value.mode)
        assertEquals(1, engine.snapshot.value.completedStagesCount)

        // Queue Stage 3 and advance to Round 2, then restartCurrentStage()
        val stage3 = WorkoutTimerConfig(mode = TimerMode.REST, restSeconds = 20, totalRounds = 1, prepCountdownSeconds = 0)
        engine.setQueuedNextStage(QueuedTimerStage(stage3, transitionSeconds = 30))
        engine.skipRound()
        assertEquals(2, engine.snapshot.value.currentRound)

        engine.restartCurrentStage()
        val restarted = engine.snapshot.value
        assertEquals(TimerPhase.WORK, restarted.phase)
        assertTrue(restarted.isRunning)
        assertEquals(1, restarted.currentRound)
        assertEquals(1, restarted.completedStagesCount)
        assertEquals(TimerMode.REST, restarted.queuedNextStage?.config?.mode)

        // stopAndClearAll wipes queue, overrides, and completedStagesCount -> IDLE
        engine.stopAndClearAll()
        val cleared = engine.snapshot.value
        assertEquals(TimerPhase.IDLE, cleared.phase)
        assertFalse(cleared.isRunning)
        assertNull(cleared.queuedNextStage)
        assertEquals(0, cleared.completedStagesCount)

        engine.release()
    }

    @Test
    fun `group 7 - ContinuousTimerUiResolver clocks, skip labels, reset confirm, live state, and polite a11y boundary`() {
        val timeCapConfig = WorkoutTimerConfig(mode = TimerMode.TIME_CAP, targetMinutes = 10, totalRounds = 1)
        val timeCapWorkSnap = TimerSnapshot(
            phase = TimerPhase.WORK,
            mode = TimerMode.TIME_CAP,
            isRunning = true,
            currentRound = 1,
            totalRounds = 1,
            roundSecondsElapsed = 75,
            roundSecondsRemaining = 525,
            roundTotalSeconds = 600,
            activeConfig = timeCapConfig
        )

        assertEquals("01:15", ContinuousTimerUiResolver.formatPrimaryClock(timeCapWorkSnap))
        assertEquals("Cap 10:00 • Rem 08:45", ContinuousTimerUiResolver.formatSecondaryClockHint(timeCapWorkSnap))
        assertFalse(ContinuousTimerUiResolver.shouldConfirmReset(timeCapWorkSnap))
        assertEquals("Skip", ContinuousTimerUiResolver.resolveSkipActionLabel(timeCapWorkSnap))

        val lastRoundUi = ContinuousTimerUiResolver.resolveLiveAdjustmentUiState(timeCapWorkSnap)
        assertTrue(lastRoundUi.showRoundControls)
        assertFalse(lastRoundUi.canDecrementRounds)
        assertFalse(lastRoundUi.canEditRemainingRounds)
        assertEquals("Last round — tap + on Rounds to add R2", lastRoundUi.lastRoundHint)

        // Format chip & delta helpers + multi-round Remaining Sets projection
        assertEquals("0s", ContinuousTimerUiResolver.formatDurationChip(0))
        assertEquals("60s", ContinuousTimerUiResolver.formatDurationChip(60))
        assertEquals("90s", ContinuousTimerUiResolver.formatDurationChip(90))
        assertEquals("02:00", ContinuousTimerUiResolver.formatDurationChip(120))
        assertEquals("03:00", ContinuousTimerUiResolver.formatDurationChip(180))
        assertEquals("03:15", ContinuousTimerUiResolver.formatDurationChip(195))
        assertEquals("03:30", ContinuousTimerUiResolver.formatDurationChip(210))
        assertEquals("+30s from 03:00", ContinuousTimerUiResolver.formatRemainingOverrideDelta(30, 180))
        assertEquals("-15s from 03:00", ContinuousTimerUiResolver.formatRemainingOverrideDelta(-15, 180))
        assertNull(ContinuousTimerUiResolver.formatRemainingOverrideDelta(0, 180))

        val e3momSnapR3 = TimerSnapshot(
            phase = TimerPhase.WORK,
            mode = TimerMode.EMOM,
            isRunning = true,
            currentRound = 3,
            totalRounds = 9,
            roundSecondsRemaining = 120,
            roundTotalSeconds = 180,
            activeConfig = WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 180, totalRounds = 9),
            remainingRoundsDurationOverrideSeconds = 210
        )
        val e3momUiR3 = ContinuousTimerUiResolver.resolveLiveAdjustmentUiState(e3momSnapR3)
        assertTrue(e3momUiR3.canEditRemainingRounds)
        assertEquals("R4–R9", e3momUiR3.remainingRangeLabel)
        assertEquals("R4 to R9", e3momUiR3.remainingRangeSpokenLabel)
        assertEquals(6, e3momUiR3.remainingRoundsCount)
        assertEquals(210, e3momUiR3.effectiveRemainingWorkSeconds)
        assertEquals(30, e3momUiR3.workDeltaFromBaseSeconds)
        assertTrue(e3momUiR3.isRemainingWorkCustomized)

        val e3momUiR8 = ContinuousTimerUiResolver.resolveLiveAdjustmentUiState(e3momSnapR3.copy(currentRound = 8))
        assertEquals("R9", e3momUiR8.remainingRangeLabel)
        assertEquals(1, e3momUiR8.remainingRoundsCount)

        // With queued next stage on last round, Skip label becomes "Next Stage" and reset requires confirmation
        val queuedStage = QueuedTimerStage(WorkoutTimerConfig(mode = TimerMode.AMRAP, targetMinutes = 5), transitionSeconds = 60)
        val queuedFinalSnap = timeCapWorkSnap.copy(queuedStages = listOf(queuedStage))
        assertTrue(ContinuousTimerUiResolver.shouldConfirmReset(queuedFinalSnap))
        assertEquals("Next Stage", ContinuousTimerUiResolver.resolveSkipActionLabel(queuedFinalSnap))

        // Transition snapshot -> "Start Now" and confirms reset
        val transitionSnap = queuedFinalSnap.copy(phase = TimerPhase.TRANSITION, roundSecondsRemaining = 45)
        assertTrue(ContinuousTimerUiResolver.shouldConfirmReset(transitionSnap))
        assertEquals("Start Now", ContinuousTimerUiResolver.resolveSkipActionLabel(transitionSnap))

        // Polite accessibility announcements fire ONLY on boundary changes, never on 1Hz ticks
        val boundaryAnnouncement = ContinuousTimerUiResolver.resolvePoliteBoundaryAnnouncement(null, timeCapWorkSnap)
        assertNotNull(boundaryAnnouncement)
        val tick2Snap = timeCapWorkSnap.copy(roundSecondsElapsed = 76, roundSecondsRemaining = 524)
        assertNull(ContinuousTimerUiResolver.resolvePoliteBoundaryAnnouncement(timeCapWorkSnap, tick2Snap))
        val phaseChangeAnnouncement = ContinuousTimerUiResolver.resolvePoliteBoundaryAnnouncement(tick2Snap, transitionSnap)
        assertTrue(phaseChangeAnnouncement?.contains("AMRAP") == true)
    }

    @Test
    fun `group 8 - TimerTeardownController keeps TRANSITION alive and notification formatter & spec customize TRANSITION`() {
        var tornDown = false
        val teardownController = TimerTeardownController(
            onStopForeground = { },
            onDismissNotification = { },
            onReleaseMediaSession = { },
            onStopService = { tornDown = true }
        )
        teardownController.onServiceStarted()

        val queuedAmrap = QueuedTimerStage(
            config = WorkoutTimerConfig(mode = TimerMode.AMRAP, targetMinutes = 8),
            transitionSeconds = 45
        )
        val transitionSnap = TimerSnapshot(
            phase = TimerPhase.TRANSITION,
            isRunning = true,
            currentRound = 10,
            totalRounds = 10,
            roundSecondsRemaining = 45,
            totalSecondsRemaining = 525,
            mode = TimerMode.EMOM,
            queuedStages = listOf(queuedAmrap)
        )

        assertFalse(teardownController.onSnapshotUpdated(transitionSnap))
        assertFalse(tornDown)

        val formatted = TimerNotificationFormatter.createNotificationContent(transitionSnap)
        assertEquals("Transition - Up Next: AMRAP", formatted.title)

        val spec = createTimerNotificationSpec(transitionSnap)
        assertEquals("Transition - Up Next: AMRAP", spec.title)
        assertEquals("Start Now", spec.nextAction.title)

        // Verify WORK phase notification remains unaffected
        val workSnap = transitionSnap.copy(phase = TimerPhase.WORK, currentRound = 3)
        val workSpec = createTimerNotificationSpec(workSnap)
        assertEquals("Work - Round 3/10", workSpec.title)
        assertEquals("Next", workSpec.nextAction.title)
    }

    @Test
    fun `group 9 - 3-block queue progression from Time Cap through 60s transitions and E3MOM stages`() = runTest {
        val engine = createEngine()

        val block1 = WorkoutTimerConfig(
            mode = TimerMode.TIME_CAP,
            targetDurationSeconds = 10,
            totalRounds = 1,
            prepCountdownSeconds = 3,
            workoutLabel = "Block 1 Metcon",
            sourceBlockKey = "b1"
        )
        val block2 = QueuedTimerStage(
            config = WorkoutTimerConfig(
                mode = TimerMode.EMOM,
                intervalSeconds = 5,
                totalRounds = 2,
                prepCountdownSeconds = 0,
                workoutLabel = "Back Squat",
                sourceBlockKey = "b2"
            ),
            transitionSeconds = 60,
            id = "stage-2"
        )
        val block3 = QueuedTimerStage(
            config = WorkoutTimerConfig(
                mode = TimerMode.EMOM,
                intervalSeconds = 4,
                totalRounds = 2,
                prepCountdownSeconds = 0,
                workoutLabel = "Bench Press",
                sourceBlockKey = "b3"
            ),
            transitionSeconds = 60,
            id = "stage-3"
        )

        engine.configureQueue(block1, listOf(block2, block3))
        val idleSnap = engine.snapshot.value
        assertEquals(TimerPhase.IDLE, idleSnap.phase)
        assertEquals(1, idleSnap.currentStageIndex)
        assertEquals(3, idleSnap.totalPlannedStages)
        assertEquals(10 + (60 + 10) + (60 + 8), idleSnap.totalSecondsRemaining)

        // Start -> PREP runs only on Stage 1
        engine.start()
        assertEquals(TimerPhase.PREP, engine.snapshot.value.phase)
        tickSeconds(3)
        assertEquals(TimerPhase.WORK, engine.snapshot.value.phase)
        assertEquals("Block 1 Metcon", engine.snapshot.value.workoutLabel)

        // Finish Time Cap early via skipRound() -> enters 60s TRANSITION into Back Squat
        engine.skipRound()
        val trans1 = engine.snapshot.value
        assertEquals(TimerPhase.TRANSITION, trans1.phase)
        assertEquals(60, trans1.roundSecondsRemaining)
        assertEquals("stage-2", trans1.queuedNextStage?.id)
        assertEquals(2, trans1.queuedStages.size)
        assertEquals(60 + 10 + 60 + 8, trans1.totalSecondsRemaining)

        // Complete 60s transition -> promotes Back Squat directly to WORK (no PREP), retains Bench Press
        tickSeconds(60)
        val stage2Work = engine.snapshot.value
        assertEquals(TimerPhase.WORK, stage2Work.phase)
        assertEquals("Back Squat", stage2Work.workoutLabel)
        assertEquals("b2", stage2Work.activeConfig.sourceBlockKey)
        assertEquals(1, stage2Work.completedStagesCount)
        assertEquals(2, stage2Work.currentStageIndex)
        assertEquals(3, stage2Work.totalPlannedStages)
        assertEquals("stage-3", stage2Work.queuedStages.single().id)

        // Complete Back Squat (2 x 5s) -> enters 60s TRANSITION into Bench Press
        tickSeconds(10)
        val trans2 = engine.snapshot.value
        assertEquals(TimerPhase.TRANSITION, trans2.phase)
        assertEquals(60, trans2.roundSecondsRemaining)
        assertEquals("Bench Press", trans2.queuedNextStage?.config?.workoutLabel)

        // Complete 60s transition -> promotes Bench Press
        tickSeconds(60)
        val stage3Work = engine.snapshot.value
        assertEquals(TimerPhase.WORK, stage3Work.phase)
        assertEquals("Bench Press", stage3Work.workoutLabel)
        assertEquals(2, stage3Work.completedStagesCount)
        assertTrue(stage3Work.queuedStages.isEmpty())

        // Complete Bench Press (2 x 4s) -> FINISHED
        tickSeconds(8)
        assertEquals(TimerPhase.FINISHED, engine.snapshot.value.phase)
        assertEquals(0, engine.snapshot.value.totalSecondsRemaining)

        engine.release()
    }

    @Test
    fun `group 10 - live updateQueuedStage, mid-transition removeQueuedStage, append, replaceTimerQueue, and restart`() = runTest {
        val engine = createEngine()

        val s1 = WorkoutTimerConfig(mode = TimerMode.REST, restSeconds = 5, totalRounds = 1, prepCountdownSeconds = 0, workoutLabel = "Block 1")
        val s2 = QueuedTimerStage(WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 10, totalRounds = 2, prepCountdownSeconds = 0, workoutLabel = "Block 2"), transitionSeconds = 60, id = "s2")
        val s3 = QueuedTimerStage(WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 10, totalRounds = 2, prepCountdownSeconds = 0, workoutLabel = "Block 3"), transitionSeconds = 60, id = "s3")

        engine.configureQueue(s1, listOf(s2, s3))
        engine.start()

        // Edit Stage 3 live while Stage 1 is running
        engine.updateQueuedStage(
            "s3",
            s3.copy(
                config = WorkoutTimerConfig(mode = TimerMode.AMRAP, targetDurationSeconds = 30, totalRounds = 1, prepCountdownSeconds = 0, workoutLabel = "Block 3"),
                transitionSeconds = 45
            )
        )
        assertEquals(TimerMode.AMRAP, engine.snapshot.value.queuedStages[1].config.mode)
        assertEquals(45, engine.snapshot.value.queuedStages[1].transitionSeconds)

        // Advance into TRANSITION waiting for s2
        tickSeconds(5)
        assertEquals(TimerPhase.TRANSITION, engine.snapshot.value.phase)
        assertEquals("s2", engine.snapshot.value.queuedNextStage?.id)

        // Removing head s2 mid-transition updates Up Next to s3
        engine.removeQueuedStage("s2")
        val afterHeadRemove = engine.snapshot.value
        assertEquals(TimerPhase.TRANSITION, afterHeadRemove.phase)
        assertEquals("s3", afterHeadRemove.queuedNextStage?.id)
        assertEquals(1, afterHeadRemove.queuedStages.size)

        // Removing sole remaining stage s3 mid-transition finishes cleanly
        engine.removeQueuedStage("s3")
        assertEquals(TimerPhase.FINISHED, engine.snapshot.value.phase)
        assertTrue(engine.snapshot.value.queuedStages.isEmpty())

        // replaceTimerQueue replaces atomically without transient IDLE, and restartCurrentStage keeps queue
        val r1 = WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 20, totalRounds = 3, prepCountdownSeconds = 0, workoutLabel = "Rebuilt 1")
        val r2 = QueuedTimerStage(WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 180, totalRounds = 4, prepCountdownSeconds = 0, workoutLabel = "Rebuilt 2"), transitionSeconds = 60, id = "r2")
        val r3 = QueuedTimerStage(WorkoutTimerConfig(mode = TimerMode.REST, restSeconds = 30, totalRounds = 1, prepCountdownSeconds = 0, workoutLabel = "Cooldown"), transitionSeconds = 30, id = "r3")

        engine.replaceTimerQueue(r1, listOf(r2))
        assertEquals(TimerPhase.WORK, engine.snapshot.value.phase)
        assertEquals("Rebuilt 1", engine.snapshot.value.workoutLabel)
        assertEquals(1, engine.snapshot.value.queuedStages.size)

        engine.appendQueuedStage(r3)
        assertEquals(2, engine.snapshot.value.queuedStages.size)

        engine.skipRound() // round 2
        engine.restartCurrentStage()
        assertEquals(1, engine.snapshot.value.currentRound)
        assertEquals(listOf("r2", "r3"), engine.snapshot.value.queuedStages.map { it.id })

        engine.release()
    }

    @Test
    fun `group 11 - ContinuousTimerUiResolver formats block headers, bar subtitles, and block-aware TalkBack`() {
        val s2 = QueuedTimerStage(
            config = WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 180, totalRounds = 4, workoutLabel = "Bench Press"),
            transitionSeconds = 60
        )
        val snap = TimerSnapshot(
            phase = TimerPhase.WORK,
            isRunning = true,
            currentRound = 2,
            totalRounds = 4,
            workoutLabel = "Back Squat",
            mode = TimerMode.EMOM,
            activeConfig = WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 180, totalRounds = 4, workoutLabel = "Back Squat"),
            queuedStages = listOf(s2),
            completedStagesCount = 0
        )

        assertEquals("Block 1 of 2 • Back Squat", ContinuousTimerUiResolver.formatStagePositionHeader(snap))
        assertEquals("R2/4 • 1/2", ContinuousTimerUiResolver.formatInSessionBarSubtitle(snap))

        val workMsg = ContinuousTimerUiResolver.resolvePoliteBoundaryAnnouncement(null, snap)
        assertTrue(workMsg?.contains("Back Squat") == true)
        assertTrue(workMsg?.contains("block 1 of 2") == true)

        val transSnap = snap.copy(phase = TimerPhase.TRANSITION, roundSecondsRemaining = 45)
        assertEquals("Up Next: Bench Press", ContinuousTimerUiResolver.formatSecondaryClockHint(transSnap))
        assertEquals("Next: Bench Press • 2/2", ContinuousTimerUiResolver.formatInSessionBarSubtitle(transSnap))
        val transMsg = ContinuousTimerUiResolver.resolvePoliteBoundaryAnnouncement(snap, transSnap)
        assertTrue(transMsg?.contains("Bench Press") == true)

        val a11yRow = ContinuousTimerUiResolver.formatQueueRowAccessibilityLabel(1, s2)
        assertTrue(a11yRow.contains("Bench Press"))
        assertTrue(a11yRow.contains("60 seconds transition"))
    }

    @Test
    fun `group 12 - Warm-up Time Cap advances directly into Block 1 at 0s and supports manual override`() = runTest {
        val engine = createEngine()
        val entries = listOf(
            SessionTimerBlockEntry("b1", 0, "Front Squat", 4),
            SessionTimerBlockEntry("b2", 1, "Romanian Deadlift", 3)
        )
        val built = WorkoutTimerQueueBuilder.buildFromWarmup(
            entries = entries,
            warmupDefaults = WorkoutWarmupDefaults.FACTORY_DEFAULT,
            baseConfig = WorkoutTimerConfig(prepCountdownSeconds = 0, soundEnabled = false, vibrationEnabled = false)
        )!!

        engine.configureQueue(built.startingConfig, built.queuedStages)
        engine.start()

        val warmupSnap = engine.snapshot.value
        assertEquals(TimerPhase.WORK, warmupSnap.phase)
        assertTrue(warmupSnap.activeConfig.isWarmupStage)
        assertEquals("Warm-up", ContinuousTimerUiResolver.resolvePhaseBadgeLabel(warmupSnap.phase, warmupSnap.activeConfig.isWarmupStage))
        assertEquals("Warm-up • Stage 1 of 3", ContinuousTimerUiResolver.formatStagePositionHeader(warmupSnap))
        assertEquals("Cap 15:00 • 1/3", ContinuousTimerUiResolver.formatInSessionBarSubtitle(warmupSnap))
        assertEquals("Next Stage", ContinuousTimerUiResolver.resolveSkipActionLabel(warmupSnap))

        val warmupAnnouncement = ContinuousTimerUiResolver.resolvePoliteBoundaryAnnouncement(null, warmupSnap)
        assertTrue(warmupAnnouncement?.contains("Warm-up, stage 1 of 3") == true)

        assertEquals(
            "Default: Cap 15:00 • Direct to Block 1",
            ContinuousTimerUiResolver.formatWarmupDefaultsSummary(WorkoutWarmupDefaults.FACTORY_DEFAULT)
        )
        assertEquals(
            "Warm-up • Work - Round 1/1",
            TimerNotificationFormatter.createNotificationContent(warmupSnap).title
        )

        // Advance early from Warm-up via Next Stage -> promotes directly (0s transition) into Front Squat
        engine.skipRound()
        val block1Snap = engine.snapshot.value
        assertEquals(TimerPhase.WORK, block1Snap.phase)
        assertFalse(block1Snap.activeConfig.isWarmupStage)
        assertEquals("Front Squat", block1Snap.workoutLabel)
        assertEquals("Work", ContinuousTimerUiResolver.resolvePhaseBadgeLabel(block1Snap.phase, block1Snap.activeConfig.isWarmupStage))
        assertEquals("Block 2 of 3 • Front Squat", ContinuousTimerUiResolver.formatStagePositionHeader(block1Snap))

        // Verify manual per-stage transition edit on Block 1 still enters TRANSITION when customized
        engine.reset()
        engine.configureQueue(built.startingConfig, built.queuedStages)
        engine.start()
        val block1Id = engine.snapshot.value.queuedStages.first().id
        engine.updateQueuedStageTransition(block1Id, 45)
        engine.skipRound()
        val transSnap = engine.snapshot.value
        assertEquals(TimerPhase.TRANSITION, transSnap.phase)
        assertEquals(45, transSnap.roundSecondsRemaining)
        assertEquals("Front Squat", transSnap.queuedNextStage?.config?.workoutLabel)
        assertEquals(
            "Transition - Up Next: Front Squat",
            TimerNotificationFormatter.createNotificationContent(transSnap).title
        )

        tickSeconds(45)
        val afterManualTrans = engine.snapshot.value
        assertEquals(TimerPhase.WORK, afterManualTrans.phase)
        assertEquals("Front Squat", afterManualTrans.workoutLabel)

        engine.release()
    }

    @Test
    fun `group 13 - carry-forward overrides isolate across queued stages, support PREP, and clear on restartCurrentStage`() = runTest {
        val engine = createEngine()

        val block1 = WorkoutTimerConfig(
            mode = TimerMode.EMOM,
            intervalSeconds = 180,
            totalRounds = 3,
            prepCountdownSeconds = 5,
            workoutLabel = "Block 1"
        )
        val block2 = QueuedTimerStage(
            config = WorkoutTimerConfig(
                mode = TimerMode.EMOM,
                intervalSeconds = 180,
                totalRounds = 2,
                prepCountdownSeconds = 0,
                workoutLabel = "Block 2"
            ),
            transitionSeconds = 60,
            id = "stage-2"
        )

        engine.configureQueue(block1, listOf(block2))
        engine.start()
        assertEquals(TimerPhase.PREP, engine.snapshot.value.phase)

        // Adjust during PREP -> R1 keeps baseline 180s while R2..R3 run at 210s; Block 2 remains 2 x 180s
        engine.adjustRemainingRoundsDuration(30)
        assertEquals(210, engine.snapshot.value.remainingRoundsDurationOverrideSeconds)
        assertEquals(180 + 2 * 210 + 60 + 2 * 180, engine.snapshot.value.totalSecondsRemaining)

        tickSeconds(5) // PREP completes -> R1 WORK at 180s
        assertEquals(TimerPhase.WORK, engine.snapshot.value.phase)
        assertEquals(1, engine.snapshot.value.currentRound)
        assertEquals(180, engine.snapshot.value.roundSecondsRemaining)
        assertEquals(210, engine.snapshot.value.remainingRoundsDurationOverrideSeconds)

        tickSeconds(180) // R2 starts at 210s
        assertEquals(2, engine.snapshot.value.currentRound)
        assertEquals(210, engine.snapshot.value.roundSecondsRemaining)

        tickSeconds(210) // R3 starts at 210s
        assertEquals(3, engine.snapshot.value.currentRound)
        assertEquals(210, engine.snapshot.value.roundSecondsRemaining)

        // Block 1 ends -> enters TRANSITION with overrides cleared -> Block 2 runs clean at 180s
        tickSeconds(210)
        assertEquals(TimerPhase.TRANSITION, engine.snapshot.value.phase)
        assertNull(engine.snapshot.value.remainingRoundsDurationOverrideSeconds)

        tickSeconds(60)
        assertEquals(TimerPhase.WORK, engine.snapshot.value.phase)
        assertEquals("Block 2", engine.snapshot.value.workoutLabel)
        assertEquals(1, engine.snapshot.value.currentRound)
        assertEquals(180, engine.snapshot.value.roundSecondsRemaining)
        assertNull(engine.snapshot.value.remainingRoundsDurationOverrideSeconds)

        tickSeconds(180)
        assertEquals(2, engine.snapshot.value.currentRound)
        assertEquals(180, engine.snapshot.value.roundSecondsRemaining)

        // Verify restartCurrentStage restores original baseline (null override) while keeping queued stages
        engine.replaceTimerQueue(block1.copy(prepCountdownSeconds = 0), listOf(block2))
        engine.setRemainingRoundsDuration(210)
        engine.skipRound() // R2 at 210s
        assertEquals(210, engine.snapshot.value.roundSecondsRemaining)
        engine.restartCurrentStage()

        val restarted = engine.snapshot.value
        assertEquals(TimerPhase.WORK, restarted.phase)
        assertEquals(1, restarted.currentRound)
        assertEquals(180, restarted.roundSecondsRemaining)
        assertNull(restarted.remainingRoundsDurationOverrideSeconds)
        assertEquals("stage-2", restarted.queuedStages.single().id)

        engine.release()
    }

    // ---------------------------------------------------------------------------------------
    // Group 14 - live current-interval remaining-time adjustment
    // ---------------------------------------------------------------------------------------

    private fun cfg(
        mode: TimerMode,
        interval: Int = 10,
        rounds: Int = 3,
        minutes: Int = 1,
        work: Int = 20,
        rest: Int = 10,
        warmup: Boolean = false
    ) = WorkoutTimerConfig(
        mode = mode,
        intervalSeconds = interval,
        totalRounds = rounds,
        targetMinutes = minutes,
        workSeconds = work,
        restSeconds = rest,
        prepCountdownSeconds = 0,
        soundEnabled = false,
        vibrationEnabled = false,
        sourceBlockKey = if (warmup) WorkoutTimerQueueBuilder.WARMUP_BLOCK_KEY else null
    )

    @Test
    fun `group 14 - adjust and set work across all modes keeps total invariant and tracks remaining`() = runTest {
        val modes = listOf(
            cfg(TimerMode.EMOM),
            cfg(TimerMode.AMRAP, rounds = 1),
            cfg(TimerMode.DEATH_BY),
            cfg(TimerMode.TIME_CAP, rounds = 1),
            cfg(TimerMode.TIME_CAP, rounds = 1, warmup = true),
            cfg(TimerMode.TABATA, rounds = 2),
            cfg(TimerMode.REST, rounds = 1, rest = 30)
        )
        for (config in modes) {
            val engine = createEngine()
            engine.configure(config)
            engine.start()
            tickSeconds(4)
            val before = engine.snapshot.value
            assertEquals(TimerPhase.WORK, before.phase)
            engine.adjustCurrentIntervalRemaining(15)
            val up = engine.snapshot.value
            assertEquals(before.roundSecondsRemaining + 15, up.roundSecondsRemaining)
            assertEquals(before.roundSecondsElapsed, up.roundSecondsElapsed)
            assertEquals(up.roundSecondsElapsed + up.roundSecondsRemaining, up.roundTotalSeconds)
            assertEquals(before.totalSecondsRemaining + 15, up.totalSecondsRemaining)
            engine.adjustCurrentIntervalRemaining(-15)
            assertEquals(before.roundSecondsRemaining, engine.snapshot.value.roundSecondsRemaining)
            assertEquals(before.totalSecondsRemaining, engine.snapshot.value.totalSecondsRemaining)
            engine.setCurrentIntervalRemaining(40)
            assertEquals(40, engine.snapshot.value.roundSecondsRemaining)
            assertEquals(4 + 40, engine.snapshot.value.roundTotalSeconds)
            engine.release()
        }
    }

    @Test
    fun `group 14 - floor clamps at 1s without skipping then advances on next tick`() = runTest {
        val engine = createEngine()
        engine.configure(cfg(TimerMode.EMOM, interval = 10, rounds = 2))
        engine.start()
        tickSeconds(3)
        engine.adjustCurrentIntervalRemaining(-15)
        assertEquals(1, engine.snapshot.value.roundSecondsRemaining)
        assertEquals(TimerPhase.WORK, engine.snapshot.value.phase)
        assertEquals(1, engine.snapshot.value.currentRound)
        engine.setCurrentIntervalRemaining(0)
        assertEquals(1, engine.snapshot.value.roundSecondsRemaining)
        engine.setCurrentIntervalRemaining(-50)
        assertEquals(1, engine.snapshot.value.roundSecondsRemaining)
        engine.adjustCurrentIntervalRemaining(Int.MIN_VALUE)
        assertEquals(1, engine.snapshot.value.roundSecondsRemaining)
        tickSeconds(1)
        assertEquals(2, engine.snapshot.value.currentRound)
        assertEquals(10, engine.snapshot.value.roundSecondsRemaining)
        engine.release()
    }

    @Test
    fun `group 14 - upper bound clamps at 86400 and long timers are not truncated`() = runTest {
        val engine = createEngine()
        engine.configure(cfg(TimerMode.TIME_CAP, rounds = 1, minutes = 75))
        engine.start()
        engine.adjustCurrentIntervalRemaining(15)
        assertEquals(4515, engine.snapshot.value.roundSecondsRemaining)
        engine.adjustCurrentIntervalRemaining(Int.MAX_VALUE)
        assertEquals(86_400, engine.snapshot.value.roundSecondsRemaining)
        engine.setCurrentIntervalRemaining(Int.MAX_VALUE)
        assertEquals(86_400, engine.snapshot.value.roundSecondsRemaining)
        engine.release()
    }

    @Test
    fun `group 14 - paused adjustment holds then resumes ticking from new value`() = runTest {
        val engine = createEngine()
        engine.configure(cfg(TimerMode.EMOM, interval = 30, rounds = 2))
        engine.start()
        tickSeconds(5)
        engine.pause()
        engine.adjustCurrentIntervalRemaining(15)
        tickSeconds(3)
        assertEquals(40, engine.snapshot.value.roundSecondsRemaining)
        assertFalse(engine.snapshot.value.isRunning)
        engine.start()
        tickSeconds(2)
        assertEquals(38, engine.snapshot.value.roundSecondsRemaining)
        engine.release()
    }

    @Test
    fun `group 14 - TIME_CAP cap and remaining shift together while elapsed stays continuous`() = runTest {
        val engine = createEngine()
        engine.configure(cfg(TimerMode.TIME_CAP, rounds = 1, minutes = 1))
        engine.start()
        tickSeconds(25)
        engine.adjustCurrentIntervalRemaining(15)
        val s = engine.snapshot.value
        assertEquals(25, s.roundSecondsElapsed)
        assertEquals(50, s.roundSecondsRemaining)
        assertEquals(75, s.roundTotalSeconds)
        assertEquals("00:25", ContinuousTimerUiResolver.formatPrimaryClock(s))
        assertEquals("Cap 01:15 • Rem 00:50", ContinuousTimerUiResolver.formatSecondaryClockHint(s))
        engine.release()
    }

    @Test
    fun `group 14 - totalSecondsRemaining includes tabata rest, overrides and queued stages`() = runTest {
        val engine = createEngine()
        engine.configure(cfg(TimerMode.TABATA, rounds = 2))
        engine.start()
        assertEquals(60, engine.snapshot.value.totalSecondsRemaining)
        engine.adjustCurrentIntervalRemaining(15)
        assertEquals(75, engine.snapshot.value.totalSecondsRemaining)
        engine.skipRound()
        assertEquals(TimerPhase.REST, engine.snapshot.value.phase)
        assertEquals(40, engine.snapshot.value.totalSecondsRemaining)
        engine.adjustCurrentIntervalRemaining(15)
        assertEquals(25, engine.snapshot.value.roundSecondsRemaining)
        assertEquals(55, engine.snapshot.value.totalSecondsRemaining)
        engine.release()

        val queued = createEngine()
        queued.configure(
            cfg(TimerMode.EMOM, interval = 10, rounds = 3),
            QueuedTimerStage(config = cfg(TimerMode.AMRAP, rounds = 1, minutes = 1), transitionSeconds = 60)
        )
        queued.start()
        assertEquals(30 + 60 + 60, queued.snapshot.value.totalSecondsRemaining)
        queued.adjustCurrentIntervalRemaining(15)
        assertEquals(45 + 60 + 60, queued.snapshot.value.totalSecondsRemaining)
        queued.release()
    }

    @Test
    fun `group 14 - adjustment is isolated from future rounds, overrides and restart`() = runTest {
        val engine = createEngine()
        engine.configure(cfg(TimerMode.EMOM, interval = 10, rounds = 3))
        engine.start()
        engine.setRemainingRoundsDuration(20)
        engine.adjustCurrentIntervalRemaining(15)
        val s = engine.snapshot.value
        assertEquals(25, s.roundSecondsRemaining)
        assertEquals(20, s.remainingRoundsDurationOverrideSeconds)
        assertNull(s.remainingRoundsRestOverrideSeconds)
        assertEquals(10, s.activeConfig.intervalSeconds)
        engine.skipRound()
        assertEquals(2, engine.snapshot.value.currentRound)
        assertEquals(20, engine.snapshot.value.roundSecondsRemaining)
        engine.restartCurrentStage()
        assertEquals(10, engine.snapshot.value.roundSecondsRemaining)
        engine.release()
    }

    @Test
    fun `group 14 - adjustment is a no-op in IDLE, PREP, TRANSITION and FINISHED`() = runTest {
        val idle = createEngine()
        idle.configure(cfg(TimerMode.EMOM))
        val idleSnap = idle.snapshot.value
        idle.adjustCurrentIntervalRemaining(15)
        idle.setCurrentIntervalRemaining(99)
        assertEquals(idleSnap, idle.snapshot.value)
        idle.release()

        val prep = createEngine()
        prep.configure(cfg(TimerMode.EMOM).copy(prepCountdownSeconds = 5))
        prep.start()
        assertEquals(TimerPhase.PREP, prep.snapshot.value.phase)
        val prepSnap = prep.snapshot.value
        prep.adjustCurrentIntervalRemaining(15)
        prep.setCurrentIntervalRemaining(99)
        assertEquals(prepSnap, prep.snapshot.value)
        prep.release()

        val transition = createEngine()
        transition.configure(
            cfg(TimerMode.EMOM, interval = 2, rounds = 1),
            QueuedTimerStage(config = cfg(TimerMode.EMOM, interval = 5, rounds = 1), transitionSeconds = 30)
        )
        transition.start()
        tickSeconds(2)
        assertEquals(TimerPhase.TRANSITION, transition.snapshot.value.phase)
        val transSnap = transition.snapshot.value
        transition.adjustCurrentIntervalRemaining(15)
        transition.setCurrentIntervalRemaining(99)
        assertEquals(transSnap, transition.snapshot.value)
        transition.release()

        val finished = createEngine()
        finished.configure(cfg(TimerMode.EMOM, interval = 1, rounds = 1))
        finished.start()
        tickSeconds(1)
        assertEquals(TimerPhase.FINISHED, finished.snapshot.value.phase)
        val finSnap = finished.snapshot.value
        finished.adjustCurrentIntervalRemaining(15)
        finished.setCurrentIntervalRemaining(99)
        assertEquals(finSnap, finished.snapshot.value)
        finished.release()
    }

    @Test
    fun `group 14 - resolveCurrentIntervalAdjustmentUiState labels, visibility and bounds`() {
        fun snap(
            phase: TimerPhase = TimerPhase.WORK,
            mode: TimerMode = TimerMode.EMOM,
            rounds: Int = 1,
            round: Int = 1,
            remaining: Int = 30,
            warmup: Boolean = false
        ) = TimerSnapshot(
            phase = phase,
            mode = mode,
            totalRounds = rounds,
            currentRound = round,
            roundSecondsRemaining = remaining,
            activeConfig = WorkoutTimerConfig(
                mode = mode,
                sourceBlockKey = if (warmup) WorkoutTimerQueueBuilder.WARMUP_BLOCK_KEY else null
            )
        )

        val resolve = ContinuousTimerUiResolver::resolveCurrentIntervalAdjustmentUiState

        listOf(TimerPhase.IDLE, TimerPhase.PREP, TimerPhase.TRANSITION, TimerPhase.FINISHED).forEach {
            assertFalse(resolve(snap(phase = it)).showControls)
        }

        val single = resolve(snap())
        assertTrue(single.showControls)
        assertEquals("Current Interval", single.label)
        assertEquals("Edit Current Interval", single.dialogTitle)
        assertEquals(15, single.stepSeconds)

        assertEquals("Current Interval (R3)", resolve(snap(rounds = 5, round = 3)).label)
        assertEquals("Current Warm-up", resolve(snap(mode = TimerMode.TIME_CAP, warmup = true)).label)
        assertEquals("Current Warm-up (R2)", resolve(snap(mode = TimerMode.TIME_CAP, warmup = true, rounds = 2, round = 2)).label)
        assertEquals("Current Work (R2)", resolve(snap(mode = TimerMode.TABATA, rounds = 8, round = 2)).label)
        assertEquals("Current Rest (R2)", resolve(snap(phase = TimerPhase.REST, mode = TimerMode.TABATA, rounds = 8, round = 2)).label)
        assertEquals("Current Rest", resolve(snap(mode = TimerMode.REST)).label)

        assertFalse(resolve(snap(remaining = 1)).canDecrement)
        assertTrue(resolve(snap(remaining = 2)).canDecrement)
        assertTrue(resolve(snap(remaining = 86_399)).canIncrement)
        assertFalse(resolve(snap(remaining = 86_400)).canIncrement)
    }

    // ---------------------------------------------------------------------------------------
    // Group 15 - configurable default (120s) & live/pre-start bulk/per-stage transition controls
    // ---------------------------------------------------------------------------------------

    @Test
    fun `group 15 - quick transition presets include 0s to 5m with 1m formatting`() {
        assertEquals(
            listOf(0, 30, 60, 90, 120, 180, 300),
            ContinuousTimerUiResolver.QUICK_TRANSITION_SECONDS
        )
        assertEquals(
            listOf("0s (Direct)", "30s", "1m", "90s", "2m", "3m", "5m"),
            ContinuousTimerUiResolver.QUICK_TRANSITION_SECONDS.map(ContinuousTimerUiResolver::formatTransitionQuickOption)
        )
    }

    @Test
    fun `group 15 - resolvePreStartBulkTransitionUiState and resolveBulkTransitionUiState handle Warm-up, TRANSITION, uniform, Mixed, and bounds`() {
        val blockCfg = cfg(TimerMode.EMOM, interval = 180, rounds = 3)
        val warmupCfg = cfg(TimerMode.TIME_CAP, minutes = 15, rounds = 1, warmup = true)
        fun stage(id: String, tSecs: Int) = QueuedTimerStage(
            config = cfg(TimerMode.EMOM, interval = 180, rounds = 2),
            transitionSeconds = tSecs,
            id = id
        )

        // Pre-start Warm-up with only Block 1 -> 0 eligible block transitions (hidden)
        val warmupSingleBlock = ContinuousTimerUiResolver.resolvePreStartBulkTransitionUiState(
            warmupCfg,
            listOf(stage("b1", 0))
        )
        assertFalse(warmupSingleBlock.showControls)

        // Pre-start Warm-up with 3 blocks -> skips Block 1 (0s) and reflects Block 2 & 3 uniformly
        val warmupUniform = ContinuousTimerUiResolver.resolvePreStartBulkTransitionUiState(
            warmupCfg,
            listOf(stage("b1", 0), stage("b2", 120), stage("b3", 120))
        )
        assertTrue(warmupUniform.showControls)
        assertEquals("Block Transitions", warmupUniform.label)
        assertEquals(2, warmupUniform.eligibleCount)
        assertEquals(120, warmupUniform.uniformSeconds)
        assertFalse(warmupUniform.isMixed)
        assertEquals("02:00", warmupUniform.displayValueLabel)
        assertTrue(warmupUniform.canDecrement)
        assertTrue(warmupUniform.canIncrement)

        // Pre-start Block 1 with mixed stages (0s and 3600s) -> Mixed + both bounds enabled
        val preStartMixed = ContinuousTimerUiResolver.resolvePreStartBulkTransitionUiState(
            blockCfg,
            listOf(stage("b2", 0), stage("b3", 3600))
        )
        assertTrue(preStartMixed.showControls)
        assertTrue(preStartMixed.isMixed)
        assertNull(preStartMixed.uniformSeconds)
        assertEquals("Mixed", preStartMixed.displayValueLabel)
        assertTrue(preStartMixed.canDecrement)
        assertTrue(preStartMixed.canIncrement)

        // Live IDLE and FINISHED hide bulk controls
        assertFalse(
            ContinuousTimerUiResolver.resolveBulkTransitionUiState(
                TimerSnapshot(phase = TimerPhase.IDLE, queuedStages = listOf(stage("s1", 120)))
            ).showControls
        )
        assertFalse(
            ContinuousTimerUiResolver.resolveBulkTransitionUiState(
                TimerSnapshot(phase = TimerPhase.FINISHED, queuedStages = listOf(stage("s1", 120)))
            ).showControls
        )

        // Live TRANSITION excludes active head and labels Remaining Transitions; hides if only head remains
        assertFalse(
            ContinuousTimerUiResolver.resolveBulkTransitionUiState(
                TimerSnapshot(phase = TimerPhase.TRANSITION, activeConfig = blockCfg, queuedStages = listOf(stage("s1", 60)))
            ).showControls
        )
        val liveTransitionRemaining = ContinuousTimerUiResolver.resolveBulkTransitionUiState(
            TimerSnapshot(
                phase = TimerPhase.TRANSITION,
                activeConfig = blockCfg,
                queuedStages = listOf(stage("s1", 60), stage("s2", 180), stage("s3", 180))
            )
        )
        assertTrue(liveTransitionRemaining.showControls)
        assertEquals("Remaining Transitions", liveTransitionRemaining.label)
        assertEquals(2, liveTransitionRemaining.eligibleCount)
        assertEquals(180, liveTransitionRemaining.uniformSeconds)
        assertEquals("03:00", liveTransitionRemaining.displayValueLabel)

        // Live WORK all 0s -> canDecrement = false, canIncrement = true
        val allZero = ContinuousTimerUiResolver.resolveBulkTransitionUiState(
            TimerSnapshot(phase = TimerPhase.WORK, activeConfig = blockCfg, queuedStages = listOf(stage("s1", 0)))
        )
        assertTrue(allZero.showControls)
        assertFalse(allZero.canDecrement)
        assertTrue(allZero.canIncrement)
    }

    @Test
    fun `group 15 - TimerEngine setUpcomingTransitions and adjustUpcomingTransitions respect Warm-up, TRANSITION, Mixed, and totalSecondsRemaining`() = runTest {
        // 1. Warm-up active: skips Block 1 (0s) and shifts Block 2 & Block 3 relatively when Mixed
        val warmupEngine = createEngine()
        val warmupCfg = cfg(TimerMode.TIME_CAP, minutes = 1, rounds = 1, warmup = true)
        val b1 = QueuedTimerStage(config = cfg(TimerMode.EMOM, interval = 10, rounds = 1), transitionSeconds = 0, id = "b1")
        val b2 = QueuedTimerStage(config = cfg(TimerMode.EMOM, interval = 10, rounds = 1), transitionSeconds = 60, id = "b2")
        val b3 = QueuedTimerStage(config = cfg(TimerMode.EMOM, interval = 10, rounds = 1), transitionSeconds = 180, id = "b3")

        warmupEngine.configureQueue(warmupCfg, listOf(b1, b2, b3))
        warmupEngine.start()
        assertEquals(60 + 30 + 0 + 60 + 180, warmupEngine.snapshot.value.totalSecondsRemaining)

        // Relative +15s shift preserves differences and keeps Block 1 at 0s
        warmupEngine.adjustUpcomingTransitions(15)
        assertEquals(listOf(0, 75, 195), warmupEngine.snapshot.value.queuedStages.map { it.transitionSeconds })
        assertEquals(60 + 30 + 0 + 75 + 195, warmupEngine.snapshot.value.totalSecondsRemaining)

        // Relative -90s clamps b2 at 0s while shifting b3 down to 105s, keeping Block 1 at 0s
        warmupEngine.adjustUpcomingTransitions(-90)
        assertEquals(listOf(0, 0, 105), warmupEngine.snapshot.value.queuedStages.map { it.transitionSeconds })

        // Unifying via setUpcomingTransitions sets b2 & b3 to 120s while keeping Block 1 at 0s
        warmupEngine.setUpcomingTransitions(120)
        assertEquals(listOf(0, 120, 120), warmupEngine.snapshot.value.queuedStages.map { it.transitionSeconds })
        assertEquals(60 + 30 + 0 + 120 + 120, warmupEngine.snapshot.value.totalSecondsRemaining)
        warmupEngine.release()

        // 2. Normal block + TRANSITION: skips active head countdown during TRANSITION and preserves active clock
        val engine = createEngine()
        val s1 = cfg(TimerMode.EMOM, interval = 5, rounds = 1)
        val s2 = QueuedTimerStage(config = cfg(TimerMode.EMOM, interval = 10, rounds = 1), transitionSeconds = 90, id = "s2")
        val s3 = QueuedTimerStage(config = cfg(TimerMode.EMOM, interval = 10, rounds = 1), transitionSeconds = 120, id = "s3")
        val s4 = QueuedTimerStage(config = cfg(TimerMode.EMOM, interval = 10, rounds = 1), transitionSeconds = 150, id = "s4")

        engine.configureQueue(s1, listOf(s2, s3, s4))
        engine.start()
        tickSeconds(5) // Enters TRANSITION for s2 (90s)
        assertEquals(TimerPhase.TRANSITION, engine.snapshot.value.phase)
        assertEquals(90, engine.snapshot.value.roundSecondsRemaining)

        engine.adjustUpcomingTransitions(15)
        assertEquals(90, engine.snapshot.value.roundSecondsRemaining)
        assertEquals(listOf(90, 135, 165), engine.snapshot.value.queuedStages.map { it.transitionSeconds })

        engine.setUpcomingTransitions(300)
        assertEquals(90, engine.snapshot.value.roundSecondsRemaining)
        assertEquals(listOf(90, 300, 300), engine.snapshot.value.queuedStages.map { it.transitionSeconds })

        // 3. Per-stage transition edit during TRANSITION on head promotes immediately at 0s
        engine.updateQueuedStageTransition("s2", 0)
        assertEquals(TimerPhase.WORK, engine.snapshot.value.phase)
        assertEquals("s3", engine.snapshot.value.queuedStages.first().id)
        engine.release()
    }

    @Test
    fun `group 15 - updateQueuedNextConfig defaults transition to 120s and bulk ops are no-op in IDLE`() = runTest {
        val engine = createEngine()
        val first = cfg(TimerMode.EMOM, interval = 10, rounds = 1)
        val second = cfg(TimerMode.AMRAP, minutes = 5, rounds = 1)

        engine.configure(first)
        engine.updateQueuedNextConfig(second)
        assertEquals(120, engine.snapshot.value.queuedStages.single().transitionSeconds)

        // Bulk setters are strict no-op while IDLE
        engine.setUpcomingTransitions(30)
        engine.adjustUpcomingTransitions(-15)
        assertEquals(120, engine.snapshot.value.queuedStages.single().transitionSeconds)
        engine.release()
    }
}
