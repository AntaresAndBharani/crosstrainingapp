package com.fractanomics.crosstraining.ui.timer

import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.ExerciseSetSetup
import com.fractanomics.crosstraining.data.model.LoadPrescription
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.data.model.PrescribedSet
import com.fractanomics.crosstraining.data.model.RepTarget
import com.fractanomics.crosstraining.data.model.SetPattern
import com.fractanomics.crosstraining.data.model.SetRole
import com.fractanomics.crosstraining.ui.screens.LoadedAvailableBlockExerciseState
import com.fractanomics.crosstraining.ui.screens.LoadedAvailableBlockState
import com.fractanomics.crosstraining.ui.screens.SessionItemKind
import com.fractanomics.crosstraining.ui.screens.buildSessionTimerBlockEntries
import com.fractanomics.crosstraining.ui.screens.deriveRoutineItemsFromSessionStates
import com.fractanomics.crosstraining.ui.screens.shouldAutoStartInlineSetRest
import com.fractanomics.crosstraining.util.AvailableBlock
import com.fractanomics.crosstraining.util.AvailableBlockExercise
import com.fractanomics.crosstraining.util.DailyRoutine
import com.fractanomics.crosstraining.util.DailyRoutineAlternative
import com.fractanomics.crosstraining.util.DailyRoutineCodec
import com.fractanomics.crosstraining.util.DailyRoutineItem
import com.fractanomics.crosstraining.util.DailyRoutineTimerSpec
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SetSetupTimerAlignmentTest {

    private val exLat = Exercise(1L, "Lateral Raises", ExerciseCategory.ACCESSORY, MetricType.WEIGHT)
    private val exCable = Exercise(2L, "Cable Lateral Raises", ExerciseCategory.OTHER, MetricType.WEIGHT)
    private val complexBlock = AvailableBlock(
        id = 10L,
        title = "Shoulder Complex",
        instructions = "",
        exercises = listOf(AvailableBlockExercise(1L, "Lateral Raises", true)),
        trackedPrs = emptyList()
    )

    private fun heavyDutySetup(): ExerciseSetSetup = ExerciseSetSetup(
        pattern = SetPattern.HEAVY_DUTY_HIT,
        sets = listOf(
            PrescribedSet(
                id = "s1",
                role = SetRole.WARM_UP,
                reps = RepTarget.Fixed(5),
                load = LoadPrescription.RelativeToTop(0.5),
                restSec = 60
            ),
            PrescribedSet(
                id = "s2",
                role = SetRole.TOP,
                reps = RepTarget.Range(6, 12),
                restSec = 240
            )
        )
    )

    private fun topBackoffWithAutoRest(): ExerciseSetSetup = ExerciseSetSetup(
        pattern = SetPattern.TOP_AND_BACKOFF,
        sets = listOf(
            PrescribedSet(id = "s1", role = SetRole.WARM_UP, reps = RepTarget.Fixed(8), restSec = 60),
            PrescribedSet(id = "s2", role = SetRole.TOP, reps = RepTarget.Range(5, 8), restSec = null),
            PrescribedSet(id = "s3", role = SetRole.BACK_OFF, reps = RepTarget.Range(10, 12), restSec = 120)
        )
    )

    private fun doublePyramidFiveSets(): ExerciseSetSetup = ExerciseSetSetup(
        pattern = SetPattern.DOUBLE_PYRAMID,
        sets = listOf(
            PrescribedSet(id = "s1", role = SetRole.WARM_UP, reps = RepTarget.Fixed(10), restSec = 60),
            PrescribedSet(id = "s2", role = SetRole.WORKING, reps = RepTarget.Fixed(8), restSec = 120),
            PrescribedSet(id = "s3", role = SetRole.TOP, reps = RepTarget.Fixed(5), restSec = 180),
            PrescribedSet(id = "s4", role = SetRole.BACK_OFF, reps = RepTarget.Fixed(8), restSec = 120),
            PrescribedSet(id = "s5", role = SetRole.BACK_OFF, reps = RepTarget.Fixed(12), restSec = 60)
        )
    )

    private fun exerciseStateFor(
        exercise: Exercise,
        setup: ExerciseSetSetup?,
        sourceItem: DailyRoutineItem.StandaloneExercise?,
        routineId: Long? = 100L,
        swapKey: String? = null
    ): LoadedAvailableBlockState {
        val setCount = setup?.sets?.size ?: 3
        val exState = LoadedAvailableBlockExerciseState(
            exerciseId = exercise.id,
            exerciseName = exercise.name,
            lastSessionDateLabel = null,
            initialWeights = List(setCount) { "" },
            initialRepsInputs = List(setCount) { "" },
            initialWarmupFlags = List(setCount) { false },
            initialFailedFlags = List(setCount) { false },
            initialSetNotes = List(setCount) { "" },
            initialSetSetup = setup
        )
        return LoadedAvailableBlockState(
            block = AvailableBlock(
                id = 0L,
                title = exercise.name,
                instructions = "",
                exercises = listOf(AvailableBlockExercise(exercise.id, exercise.name, true)),
                trackedPrs = emptyList()
            ),
            exerciseStates = listOf(exState),
            initialTrackedPrs = emptyList(),
            itemKind = SessionItemKind.EXERCISE,
            sourceRoutineItem = sourceItem,
            initialSourceDailyRoutineId = routineId,
            initialOriginDailyRoutineId = routineId,
            initialActiveSwapOptionKey = swapKey
        )
    }

    @Test
    fun `Heavy Duty setup aligns timer schedule, UI copy, transitions, and ETA`() {
        val setup = heavyDutySetup()
        val primary = DailyRoutineItem.StandaloneExercise(
            exerciseId = exLat.id,
            exerciseName = exLat.name,
            resolvedExercise = exLat,
            setSetup = setup
        )
        val routine = DailyRoutine(id = 100L, title = "Shoulders", notes = "", items = listOf(primary))
        val state = exerciseStateFor(exLat, setup, primary)

        val entries = buildSessionTimerBlockEntries(listOf(state), emptyList(), listOf(routine))
        val entry = entries.single()
        assertEquals(listOf(60, 240), entry.waveIntervalSeconds)
        assertEquals(listOf("WU", "TOP"), entry.perRoundLabels)
        assertEquals("Heavy Duty", entry.schedulePatternLabel)
        assertEquals(TimerPerRoundSource.SET_SETUP, entry.perRoundScheduleSource)
        assertEquals(2, entry.defaultSetCount)

        val queue = WorkoutTimerQueueBuilder.buildFromAnchor(entries, anchorIndex = 0)!!
        val cfg = queue.startingConfig
        assertTrue(cfg.isWaveEmom)
        assertTrue(cfg.isSetSetupSchedule)
        assertEquals(300, cfg.stageTotalSeconds())
        assertEquals("Lateral Raises • Heavy Duty (1:00 → 4:00)", ContinuousTimerUiResolver.formatCompactModeSummary(cfg))
        assertEquals(
            "Starting Set 1 of 2 (WU • 01:00)",
            ContinuousTimerUiResolver.formatTransitionStartingLine(QueuedTimerStage(config = cfg))
        )

        val r1Snap = TimerSnapshot(
            phase = TimerPhase.WORK,
            isRunning = true,
            currentRound = 1,
            totalRounds = 2,
            roundTotalSeconds = 60,
            roundSecondsRemaining = 45,
            activeConfig = cfg
        )
        assertEquals("WU 01:00 • Next: TOP 04:00", ContinuousTimerUiResolver.formatSecondaryClockHint(r1Snap))
        assertEquals("WU R1/2", ContinuousTimerUiResolver.formatInSessionBarSubtitle(r1Snap))

        val r2Snap = r1Snap.copy(currentRound = 2, roundTotalSeconds = 240, roundSecondsRemaining = 240)
        assertEquals("TOP 04:00 • Final set", ContinuousTimerUiResolver.formatSecondaryClockHint(r2Snap))
        assertEquals("TOP R2/2", ContinuousTimerUiResolver.formatInSessionBarSubtitle(r2Snap))

        val nowMs = 1_000_000L
        val eta = WorkoutFinishEtaResolver.resolvePreStartEta(
            startingConfig = cfg.copy(prepCountdownSeconds = 0),
            queuedStages = emptyList(),
            lastRoutineDurationSeconds = null,
            sessionStartedAtEpochMillis = null,
            nowMillis = nowMs
        )
        assertEquals(nowMs + 300_000L, eta?.timerFinishEpochMillis)
    }

    @Test
    fun `Auto rest falls back to 180s and all-null setup stays flat E3MOM`() {
        val autoSetup = topBackoffWithAutoRest()
        val resolved = WorkoutTimerQueueBuilder.resolveSetSetupSchedule(autoSetup)!!
        assertEquals(listOf(60, 180, 120), resolved.intervalSeconds)
        assertEquals(listOf("WU", "TOP", "BO"), resolved.labels)
        assertEquals("Top + Back-off", resolved.patternLabel)
        assertEquals("1:00 → 3:00 → 2:00", resolved.formatSummary())

        val allAuto = ExerciseSetSetup(
            pattern = SetPattern.TOP_AND_BACKOFF,
            sets = listOf(
                PrescribedSet(id = "s1", role = SetRole.TOP, reps = RepTarget.Fixed(6), restSec = null),
                PrescribedSet(id = "s2", role = SetRole.BACK_OFF, reps = RepTarget.Fixed(10), restSec = null)
            )
        )
        assertNull(WorkoutTimerQueueBuilder.resolveSetSetupSchedule(allAuto))
    }

    @Test
    fun `Double Pyramid over 4 sets formats non-monotonic min-max range`() {
        val setup = doublePyramidFiveSets()
        val resolved = WorkoutTimerQueueBuilder.resolveSetSetupSchedule(setup)!!
        assertEquals(listOf(60, 120, 180, 120, 60), resolved.intervalSeconds)
        assertEquals("1:00–3:00 × 5", resolved.formatSummary())

        val cfg = WorkoutTimerConfig(
            mode = TimerMode.EMOM,
            intervalSeconds = 60,
            totalRounds = 5,
            workoutLabel = "Bench Press",
            perRoundIntervalSeconds = resolved.intervalSeconds,
            perRoundLabels = resolved.labels,
            schedulePatternLabel = resolved.patternLabel,
            perRoundScheduleSource = resolved.source
        )
        assertEquals("Bench Press • Double Pyr. (1:00–3:00 × 5)", ContinuousTimerUiResolver.formatCompactModeSummary(cfg))
    }

    @Test
    fun `Wave timer takes precedence over Set Setup and preserves Wave formatting`() {
        val setup = heavyDutySetup()
        val wave = DailyRoutineTimerSpec(listOf(150, 210))
        val resolved = WorkoutTimerQueueBuilder.resolveEffectiveSchedule(wave, setup)!!
        assertEquals(TimerPerRoundSource.WAVE, resolved.source)
        assertEquals(listOf(150, 210), resolved.intervalSeconds)
        assertNull(resolved.labels)
        assertNull(resolved.patternLabel)

        val cfg = WorkoutTimerConfig(
            mode = TimerMode.EMOM,
            intervalSeconds = 150,
            totalRounds = 2,
            workoutLabel = "Lateral Raises",
            perRoundIntervalSeconds = resolved.intervalSeconds,
            perRoundScheduleSource = resolved.source
        )
        assertFalse(cfg.isSetSetupSchedule)
        assertEquals("Lateral Raises • Wave EMOM 02:30→03:30 × 2", ContinuousTimerUiResolver.formatCompactModeSummary(cfg))
    }

    @Test
    fun `resolveSetSetupSchedule clamps extreme rest values to 5 to 1800s`() {
        val extreme = ExerciseSetSetup(
            pattern = SetPattern.HEAVY_DUTY_HIT,
            sets = listOf(
                PrescribedSet(id = "s1", role = SetRole.WARM_UP, reps = RepTarget.Fixed(10), restSec = 0),
                PrescribedSet(id = "s2", role = SetRole.TOP, reps = RepTarget.Fixed(6), restSec = 2400)
            )
        )
        val resolved = WorkoutTimerQueueBuilder.resolveSetSetupSchedule(extreme)!!
        assertEquals(listOf(5, 1800), resolved.intervalSeconds)
    }

    @Test
    fun `Swap resolution uses alternative Set Setup and does not leak primary setup onto complex`() {
        val primarySetup = heavyDutySetup()
        val altSetup = topBackoffWithAutoRest()
        val altExercise = DailyRoutineAlternative.StandaloneExercise(
            exerciseId = exCable.id,
            exerciseName = exCable.name,
            resolvedExercise = exCable,
            setSetup = altSetup
        )
        val altComplex = DailyRoutineAlternative.BlockRef(
            blockId = complexBlock.id,
            blockTitle = complexBlock.title,
            resolvedBlock = complexBlock
        )
        val primary = DailyRoutineItem.StandaloneExercise(
            exerciseId = exLat.id,
            exerciseName = exLat.name,
            resolvedExercise = exLat,
            setSetup = primarySetup,
            alternatives = listOf(altExercise, altComplex)
        )
        val routine = DailyRoutine(id = 100L, title = "Shoulders", notes = "", items = listOf(primary))

        val swappedToEx = exerciseStateFor(
            exercise = exCable,
            setup = altSetup,
            sourceItem = primary,
            swapKey = "alt:${DailyRoutineCodec.alternativeIdentityKey(altExercise)}"
        )
        val altEntry = buildSessionTimerBlockEntries(listOf(swappedToEx), emptyList(), listOf(routine)).single()
        assertEquals(listOf(60, 180, 120), altEntry.waveIntervalSeconds)
        assertEquals("Top + Back-off", altEntry.schedulePatternLabel)

        val swappedToComplex = LoadedAvailableBlockState(
            block = complexBlock,
            exerciseStates = emptyList(),
            initialTrackedPrs = emptyList(),
            itemKind = SessionItemKind.BLOCK,
            sourceRoutineItem = primary,
            initialSourceDailyRoutineId = 100L,
            initialOriginDailyRoutineId = 100L,
            initialActiveSwapOptionKey = "alt:${DailyRoutineCodec.alternativeIdentityKey(altComplex)}"
        )
        val complexEntry = buildSessionTimerBlockEntries(listOf(swappedToComplex), emptyList(), listOf(routine)).single()
        assertNull(complexEntry.waveIntervalSeconds)
        assertNull(complexEntry.perRoundScheduleSource)

        // syncQueuedStagesForBlockSwap with syncSchedule = true updates EMOM schedule in place
        val initialSnap = TimerSnapshot(
            phase = TimerPhase.WORK,
            isRunning = true,
            activeConfig = WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 60, totalRounds = 1, sourceBlockKey = "other"),
            queuedStages = listOf(
                QueuedTimerStage(
                    config = WorkoutTimerConfig(
                        mode = TimerMode.EMOM,
                        intervalSeconds = 60,
                        totalRounds = 2,
                        workoutLabel = "Lateral Raises",
                        sourceBlockKey = swappedToEx.uiKey,
                        perRoundIntervalSeconds = listOf(60, 240),
                        perRoundLabels = listOf("WU", "TOP"),
                        schedulePatternLabel = "Heavy Duty",
                        perRoundScheduleSource = TimerPerRoundSource.SET_SETUP
                    )
                )
            )
        )
        val synced = WorkoutTimerQueueBuilder.syncQueuedStagesForBlockSwap(
            snapshot = initialSnap,
            blockKey = swappedToEx.uiKey,
            newTitle = "Cable Lateral Raises",
            newTotalRounds = 3,
            newSchedule = WorkoutTimerQueueBuilder.resolveSetSetupSchedule(altSetup),
            syncSchedule = true
        )!!
        val updatedCfg = synced.single().config
        assertEquals("Cable Lateral Raises", updatedCfg.workoutLabel)
        assertEquals(3, updatedCfg.totalRounds)
        assertEquals(listOf(60, 180, 120), updatedCfg.perRoundIntervalSeconds)
        assertEquals(listOf("WU", "TOP", "BO"), updatedCfg.perRoundLabels)
        assertEquals("Top + Back-off", updatedCfg.schedulePatternLabel)

        // Swapping to straight sets (null schedule) clears per-round schedule back to flat E3MOM 180s
        val cleared = WorkoutTimerQueueBuilder.syncQueuedStagesForBlockSwap(
            snapshot = initialSnap.copy(queuedStages = synced),
            blockKey = swappedToEx.uiKey,
            newTitle = "Flat Exercise",
            newTotalRounds = 3,
            newSchedule = null,
            syncSchedule = true
        )!!
        val flatCfg = cleared.single().config
        assertEquals(180, flatCfg.intervalSeconds)
        assertNull(flatCfg.perRoundIntervalSeconds)
        assertNull(flatCfg.perRoundLabels)
        assertNull(flatCfg.schedulePatternLabel)
        assertNull(flatCfg.perRoundScheduleSource)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `TimerEngine allows 5 to 1800s shift bounds for Set Setup while keeping Wave at 30 to 600s`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val engine = TimerEngine(context = null, coroutineDispatcher = dispatcher)
        try {
            val setSetupCfg = WorkoutTimerConfig(
                mode = TimerMode.EMOM,
                intervalSeconds = 20,
                totalRounds = 2,
                prepCountdownSeconds = 0,
                perRoundIntervalSeconds = listOf(20, 720),
                perRoundLabels = listOf("WU", "TOP"),
                schedulePatternLabel = "Heavy Duty",
                perRoundScheduleSource = TimerPerRoundSource.SET_SETUP
            )
            engine.configure(setSetupCfg)
            engine.start()
            // Shift future R2 (720s) by +15s -> 735s (allowed above Wave's 600s max!)
            engine.adjustRemainingRoundsDuration(15)
            assertEquals(735, engine.snapshot.value.totalSecondsRemaining - engine.snapshot.value.roundSecondsRemaining)
            // Push past 1800s ceiling -> clamped to 1800s (delta = +1080)
            engine.adjustRemainingRoundsDuration(2000)
            assertEquals(1080, engine.snapshot.value.remainingRoundsDurationOverrideSeconds)
            // Push past 5s floor -> clamped to 5s (delta = -715)
            engine.adjustRemainingRoundsDuration(-3000)
            assertEquals(-715, engine.snapshot.value.remainingRoundsDurationOverrideSeconds)

            // Wave source still clamps to 30..600s
            val waveCfg = setSetupCfg.copy(
                perRoundIntervalSeconds = listOf(60, 585),
                perRoundScheduleSource = TimerPerRoundSource.WAVE
            )
            engine.replaceTimer(waveCfg)
            engine.adjustRemainingRoundsDuration(60)
            assertEquals(15, engine.snapshot.value.remainingRoundsDurationOverrideSeconds) // 585 + 15 = 600
        } finally {
            engine.release()
        }
    }

    @Test
    fun `deriveRoutineItemsFromSessionStates preserves setSetup`() {
        val setup = heavyDutySetup()
        val primary = DailyRoutineItem.StandaloneExercise(
            exerciseId = exLat.id,
            exerciseName = exLat.name,
            resolvedExercise = exLat,
            setSetup = setup
        )
        val state = exerciseStateFor(exLat, setup, primary)
        val derived = deriveRoutineItemsFromSessionStates(listOf(state))
        assertNotNull(derived)
        val derivedEx = derived!!.single() as DailyRoutineItem.StandaloneExercise
        assertEquals(setup, derivedEx.setSetup)
    }

    @Test
    fun `alt swap missing from live routine keeps hydrated Set Setup schedule`() {
        val primarySetup = heavyDutySetup()
        val altSetup = topBackoffWithAutoRest()
        val altExercise = DailyRoutineAlternative.StandaloneExercise(
            exerciseId = exCable.id,
            exerciseName = exCable.name,
            resolvedExercise = exCable,
            setSetup = altSetup
        )
        val altComplex = DailyRoutineAlternative.BlockRef(
            blockId = complexBlock.id,
            blockTitle = complexBlock.title,
            resolvedBlock = complexBlock
        )
        val primary = DailyRoutineItem.StandaloneExercise(
            exerciseId = exLat.id,
            exerciseName = exLat.name,
            resolvedExercise = exLat,
            setSetup = primarySetup,
            alternatives = listOf(altExercise, altComplex)
        )
        // Exercise alternative deleted from the live routine mid-session.
        val liveRoutine = DailyRoutine(
            id = 100L,
            title = "Shoulders",
            notes = "",
            items = listOf(primary.copy(alternatives = listOf(altComplex)))
        )
        val swapped = exerciseStateFor(
            exercise = exCable,
            setup = altSetup,
            sourceItem = primary,
            swapKey = "alt:${DailyRoutineCodec.alternativeIdentityKey(altExercise)}"
        )
        val entry = buildSessionTimerBlockEntries(listOf(swapped), emptyList(), listOf(liveRoutine)).single()
        assertEquals(listOf(60, 180, 120), entry.waveIntervalSeconds)
        assertEquals(TimerPerRoundSource.SET_SETUP, entry.perRoundScheduleSource)
        assertEquals("Top + Back-off", entry.schedulePatternLabel)
    }

    @Test
    fun `per-round rounds edits pad but never truncate the schedule and clamp per source`() {
        val cfg = WorkoutTimerConfig(
            mode = TimerMode.EMOM,
            intervalSeconds = 60,
            totalRounds = 2,
            perRoundIntervalSeconds = listOf(60, 240),
            perRoundLabels = listOf("WU", "TOP"),
            schedulePatternLabel = "Heavy Duty",
            perRoundScheduleSource = TimerPerRoundSource.SET_SETUP
        )
        // Intermediate keystroke (field cleared -> 1) must not discard the TOP round.
        val shrunk = cfg.withPerRoundTotalRounds(1)
        assertEquals(1, shrunk.totalRounds)
        assertEquals(listOf(60, 240), shrunk.perRoundIntervalSeconds)
        assertEquals(listOf(60), shrunk.displayPerRoundIntervals())
        assertEquals(60, shrunk.stageTotalSeconds())

        val grown = shrunk.withPerRoundTotalRounds(3)
        assertEquals(listOf(60, 240, 240), grown.perRoundIntervalSeconds)
        assertEquals(listOf("WU", "TOP", ""), grown.perRoundLabels)
        assertEquals(540, grown.stageTotalSeconds())

        // Editing a round while totalRounds < stored size keeps the stored tail.
        val edited = shrunk.withPerRoundInterval(0, 75)
        assertEquals(listOf(75, 240), edited.perRoundIntervalSeconds)
        assertEquals(75, edited.intervalSeconds)

        // Set Setup clamps to 5..1800s; Wave clamps to 30..600s.
        assertEquals(5, cfg.withPerRoundInterval(0, 1).perRoundIntervalSeconds!!.first())
        assertEquals(1800, cfg.withPerRoundInterval(1, 5000).perRoundIntervalSeconds!![1])
        val wave = cfg.copy(perRoundLabels = null, schedulePatternLabel = null, perRoundScheduleSource = TimerPerRoundSource.WAVE)
        assertEquals(30, wave.withPerRoundInterval(0, 1).perRoundIntervalSeconds!!.first())
        assertEquals(600, wave.withPerRoundInterval(1, 5000).perRoundIntervalSeconds!![1])

        // Display aligns to totalRounds when stored list is shorter (repeat final entry).
        assertEquals(listOf(60, 240, 240), cfg.copy(totalRounds = 3).displayPerRoundIntervals())
        assertEquals(listOf(60, 240, 90), cfg.copy(totalRounds = 3).withPerRoundInterval(2, 90).perRoundIntervalSeconds)
    }

    @Test
    fun `shouldAutoStartInlineSetRest suppresses when main timer is active or wave is on`() {
        assertTrue(shouldAutoStartInlineSetRest(nextDone = true, allSubBoutsDone = true, restSec = 60, waveTimerOn = false, mainTimerActive = false))
        assertFalse(shouldAutoStartInlineSetRest(nextDone = true, allSubBoutsDone = true, restSec = 60, waveTimerOn = false, mainTimerActive = true))
        assertFalse(shouldAutoStartInlineSetRest(nextDone = true, allSubBoutsDone = true, restSec = 60, waveTimerOn = true, mainTimerActive = false))
        assertFalse(shouldAutoStartInlineSetRest(nextDone = true, allSubBoutsDone = false, restSec = 60, waveTimerOn = false, mainTimerActive = false))
        assertFalse(shouldAutoStartInlineSetRest(nextDone = false, allSubBoutsDone = true, restSec = 60, waveTimerOn = false, mainTimerActive = false))
        assertFalse(shouldAutoStartInlineSetRest(nextDone = true, allSubBoutsDone = true, restSec = null, waveTimerOn = false, mainTimerActive = false))
        assertFalse(shouldAutoStartInlineSetRest(nextDone = true, allSubBoutsDone = true, restSec = 0, waveTimerOn = false, mainTimerActive = false))
    }
}
