package com.fractanomics.crosstraining.ui.timer

import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.ui.screens.BlockState
import com.fractanomics.crosstraining.ui.screens.SetState
import com.fractanomics.crosstraining.ui.screens.buildLoadedAvailableBlockState
import com.fractanomics.crosstraining.ui.screens.buildLoadedStandaloneExerciseState
import com.fractanomics.crosstraining.ui.screens.buildSessionTimerBlockEntries
import com.fractanomics.crosstraining.util.AvailableBlock
import com.fractanomics.crosstraining.util.AvailableBlockExercise
import com.fractanomics.crosstraining.util.ExerciseTargetMetric
import com.fractanomics.crosstraining.util.RoutineExerciseTargetSpec
import com.fractanomics.crosstraining.util.TargetMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutTimerQueueBuilderTest {

    private fun sampleEntries(): List<SessionTimerBlockEntry> = listOf(
        SessionTimerBlockEntry("k1", 0, "Back Squat", 4),
        SessionTimerBlockEntry("k2", 1, "Clean Complex", 3),
        SessionTimerBlockEntry("k3", 2, "AMRAP 12 Metcon", 5),
        SessionTimerBlockEntry("k4", 3, "Rest 90s Core", 2)
    )

    @Test
    fun `buildFromAnchor at first block extrapolates all remaining blocks as E3MOM with 120s default transitions`() {
        val base = WorkoutTimerConfig(prepCountdownSeconds = 10, soundEnabled = false, vibrationEnabled = true)
        val built = WorkoutTimerQueueBuilder.buildFromAnchor(sampleEntries(), anchorIndex = 0, baseConfig = base)

        assertNotNull(built)
        assertEquals(0, built!!.anchorIndex)
        assertEquals(TimerMode.EMOM, built.startingConfig.mode)
        assertEquals(180, built.startingConfig.intervalSeconds)
        assertEquals(4, built.startingConfig.totalRounds)
        assertEquals(10, built.startingConfig.prepCountdownSeconds)
        assertEquals(false, built.startingConfig.soundEnabled)
        assertEquals(true, built.startingConfig.vibrationEnabled)
        assertEquals("Back Squat", built.startingConfig.workoutLabel)
        assertEquals("k1", built.startingConfig.sourceBlockKey)

        assertEquals(3, built.queuedStages.size)
        val expectedTitles = listOf("Clean Complex", "AMRAP 12 Metcon", "Rest 90s Core")
        val expectedRounds = listOf(3, 5, 2)
        val expectedKeys = listOf("k2", "k3", "k4")
        built.queuedStages.forEachIndexed { idx, stage ->
            assertEquals(120, stage.transitionSeconds)
            assertEquals(TimerMode.EMOM, stage.config.mode)
            assertEquals(180, stage.config.intervalSeconds)
            assertEquals(expectedRounds[idx], stage.config.totalRounds)
            assertEquals(0, stage.config.prepCountdownSeconds)
            assertEquals(false, stage.config.soundEnabled)
            assertEquals(true, stage.config.vibrationEnabled)
            assertEquals(expectedTitles[idx], stage.config.workoutLabel)
            assertEquals(expectedKeys[idx], stage.config.sourceBlockKey)
        }
        assertEquals(3, built.queuedStages.map { it.id }.distinct().size)

        val expectedTotal = (4 * 180) + (120 + 3 * 180) + (120 + 5 * 180) + (120 + 2 * 180)
        assertEquals(expectedTotal, WorkoutTimerQueueBuilder.calculateQueueTotalSeconds(built.startingConfig, built.queuedStages))
    }

    @Test
    fun `buildFromAnchor at middle block excludes earlier blocks`() {
        val built = WorkoutTimerQueueBuilder.buildFromAnchor(sampleEntries(), anchorIndex = 1)!!
        assertEquals(1, built.anchorIndex)
        assertEquals("Clean Complex", built.startingConfig.workoutLabel)
        assertEquals(3, built.startingConfig.totalRounds)
        assertEquals(listOf("AMRAP 12 Metcon", "Rest 90s Core"), built.queuedStages.map { it.config.workoutLabel })
    }

    @Test
    fun `buildFromAnchor at final block produces empty queue and no trailing transition`() {
        val built = WorkoutTimerQueueBuilder.buildFromAnchor(sampleEntries(), anchorIndex = 3)!!
        assertEquals(3, built.anchorIndex)
        assertEquals("Rest 90s Core", built.startingConfig.workoutLabel)
        assertEquals(2, built.startingConfig.totalRounds)
        assertTrue(built.queuedStages.isEmpty())
        assertEquals(360, WorkoutTimerQueueBuilder.calculateQueueTotalSeconds(built.startingConfig, built.queuedStages))
    }

    @Test
    fun `buildFromAnchor handles empty list, out-of-bounds anchor, and zero set counts safely`() {
        assertNull(WorkoutTimerQueueBuilder.buildFromAnchor(emptyList(), 0))

        val edgeEntries = listOf(
            SessionTimerBlockEntry("a", 0, "  Squat  ", 0),
            SessionTimerBlockEntry("b", 1, "Deadlift", -2)
        )
        val built = WorkoutTimerQueueBuilder.buildFromAnchor(edgeEntries, anchorIndex = 99)!!
        assertEquals(1, built.anchorIndex)
        assertEquals("Deadlift", built.startingConfig.workoutLabel)
        assertEquals(1, built.startingConfig.totalRounds)

        val builtFirst = WorkoutTimerQueueBuilder.buildFromAnchor(edgeEntries, anchorIndex = -5)!!
        assertEquals(0, builtFirst.anchorIndex)
        assertEquals("Squat", builtFirst.startingConfig.workoutLabel)
        assertEquals(1, builtFirst.startingConfig.totalRounds)
        assertEquals(1, builtFirst.queuedStages.single().config.totalRounds)
        assertNotEquals(built.startingConfig.sourceBlockKey, builtFirst.startingConfig.sourceBlockKey)
    }

    @Test
    fun `buildSessionTimerBlockEntries preserves order and set counts across complexes, exercises, and legacy blocks`() {
        val ex1 = Exercise(id = 1L, name = "Snatch", category = ExerciseCategory.BARBELL, metricType = MetricType.WEIGHT)
        val ex2 = Exercise(id = 2L, name = "Back Squat", category = ExerciseCategory.BARBELL, metricType = MetricType.WEIGHT)
        val complex = AvailableBlock(
            id = 10L,
            title = "Oly Complex",
            instructions = "AMRAP 12",
            exercises = listOf(AvailableBlockExercise(1L, "Snatch", true)),
            trackedPrs = emptyList()
        )
        val targetSpec = RoutineExerciseTargetSpec(
            metric = ExerciseTargetMetric.REPS,
            mode = TargetMode.FIXED,
            fixedValue = 3,
            perSetValues = emptyList()
        )
        val complexState = buildLoadedAvailableBlockState(
            block = complex,
            sessions = emptyList(),
            exercises = listOf(ex1),
            weightUnit = "kg",
            routineTargetSetsCount = 5,
            routineExerciseTargets = mapOf(1L to targetSpec)
        )
        val exerciseState = buildLoadedStandaloneExerciseState(
            exercise = ex2,
            note = "Rest 2 min",
            defaultTrackedPrs = emptyList(),
            sessions = emptyList(),
            repMaxes = emptyList(),
            weightUnit = "kg",
            targetSetsCount = 4,
            targetSpec = targetSpec
        )
        val blankLegacy = BlockState()
        val legacyStandalone = BlockState(
            name = "Farmer Carry",
            kind = BlockKind.ACCESSORY,
            sets = listOf(SetState("1"), SetState("1"), SetState("1"))
        )
        val legacySubA = BlockState(
            name = "Pull-up",
            subBlock = "Finisher",
            sets = listOf(SetState("10", group = "1"), SetState("10", group = "2"))
        )

        val entries = buildSessionTimerBlockEntries(
            loadedAvailableBlocks = listOf(complexState, exerciseState),
            legacyBlocks = listOf(blankLegacy, legacyStandalone, legacySubA)
        )

        assertEquals(4, entries.size)
        assertEquals("Oly Complex", entries[0].title)
        assertEquals(5, entries[0].defaultSetCount)
        assertEquals("Back Squat", entries[1].title)
        assertEquals(4, entries[1].defaultSetCount)
        assertEquals("Farmer Carry", entries[2].title)
        assertEquals(3, entries[2].defaultSetCount)
        assertEquals("Finisher", entries[3].title)
        assertEquals(2, entries[3].defaultSetCount)
        assertEquals(listOf(0, 1, 2, 3), entries.map { it.positionIndex })
        assertEquals(4, entries.map { it.blockKey }.distinct().size)
    }

    @Test
    fun `buildSessionTimerBlockEntries never emits blank titles when exercise and block names are blank`() {
        val blankNamedExercise = Exercise(id = 3L, name = "  ", category = ExerciseCategory.BARBELL, metricType = MetricType.WEIGHT)
        val legacyWithBlankExercise = BlockState(
            name = "Row Intervals",
            exercise = blankNamedExercise,
            sets = listOf(SetState("5"))
        )
        val legacyUnnamed = BlockState(
            name = "",
            description = "Notes only",
            sets = listOf(SetState("8"), SetState("8"))
        )

        val entries = buildSessionTimerBlockEntries(
            loadedAvailableBlocks = emptyList(),
            legacyBlocks = listOf(legacyWithBlankExercise, legacyUnnamed)
        )

        assertEquals(2, entries.size)
        assertEquals("Row Intervals", entries[0].title)
        assertEquals("Movement 2", entries[1].title)
        assertTrue(entries.all { it.title.isNotBlank() })
    }

    @Test
    fun `buildFromWarmup creates default 15m Time Cap followed by direct 0s Block 1 and 120s block transitions`() {
        val base = WorkoutTimerConfig(prepCountdownSeconds = 5, soundEnabled = false, vibrationEnabled = true)
        val built = WorkoutTimerQueueBuilder.buildFromWarmup(
            entries = sampleEntries(),
            warmupDefaults = WorkoutWarmupDefaults.FACTORY_DEFAULT,
            baseConfig = base
        )

        assertNotNull(built)
        assertEquals(0, built!!.anchorIndex)
        assertEquals(TimerMode.TIME_CAP, built.startingConfig.mode)
        assertEquals(15, built.startingConfig.targetMinutes)
        assertEquals(1, built.startingConfig.totalRounds)
        assertEquals(5, built.startingConfig.prepCountdownSeconds)
        assertEquals(false, built.startingConfig.soundEnabled)
        assertEquals(true, built.startingConfig.vibrationEnabled)
        assertEquals(WorkoutTimerQueueBuilder.WARMUP_TITLE, built.startingConfig.workoutLabel)
        assertEquals(WorkoutTimerQueueBuilder.WARMUP_BLOCK_KEY, built.startingConfig.sourceBlockKey)
        assertTrue(built.startingConfig.isWarmupStage)

        assertEquals(4, built.queuedStages.size)
        assertEquals(listOf("Back Squat", "Clean Complex", "AMRAP 12 Metcon", "Rest 90s Core"), built.queuedStages.map { it.config.workoutLabel })
        assertEquals(0, built.queuedStages[0].transitionSeconds)
        built.queuedStages.drop(1).forEach { stage ->
            assertEquals(120, stage.transitionSeconds)
        }
        built.queuedStages.forEach { stage ->
            assertEquals(TimerMode.EMOM, stage.config.mode)
            assertEquals(180, stage.config.intervalSeconds)
            assertEquals(0, stage.config.prepCountdownSeconds)
        }

        val expectedTotal = 900 + (0 + 4 * 180) + (120 + 3 * 180) + (120 + 5 * 180) + (120 + 2 * 180)
        assertEquals(expectedTotal, WorkoutTimerQueueBuilder.calculateQueueTotalSeconds(built.startingConfig, built.queuedStages))
    }

    @Test
    fun `buildFromWarmup honors custom mode and defaultTransitionSeconds while keeping Block 1 at 0s`() {
        assertNull(WorkoutTimerQueueBuilder.buildFromWarmup(emptyList()))

        val customDefaults = WorkoutWarmupDefaults(
            enabledByDefault = true,
            mode = TimerMode.EMOM,
            intervalSeconds = 60,
            totalRounds = 10
        )
        val entriesWithWarmupNamedBlock = listOf(
            SessionTimerBlockEntry("user_blk_1", 0, "Warm-up", 3),
            SessionTimerBlockEntry("user_blk_2", 1, "Front Squat", 5)
        )
        val built = WorkoutTimerQueueBuilder.buildFromWarmup(
            entries = entriesWithWarmupNamedBlock,
            warmupDefaults = customDefaults,
            defaultTransitionSeconds = 180
        )!!

        assertEquals(TimerMode.EMOM, built.startingConfig.mode)
        assertEquals(10, built.startingConfig.totalRounds)
        assertTrue(built.startingConfig.isWarmupStage)
        assertEquals(2, built.queuedStages.size)
        assertEquals(0, built.queuedStages[0].transitionSeconds)
        assertEquals("user_blk_1", built.queuedStages[0].config.sourceBlockKey)
        assertEquals(false, built.queuedStages[0].config.isWarmupStage)
        assertEquals(180, built.queuedStages[1].transitionSeconds)
        assertEquals("user_blk_2", built.queuedStages[1].config.sourceBlockKey)
    }

    @Test
    fun `buildFromAnchor, buildFromWarmup, and syncQueuedStagesForWorkoutRestore honor custom defaultTransitionSeconds and clamp bounds`() {
        val customAnchor = WorkoutTimerQueueBuilder.buildFromAnchor(
            entries = sampleEntries(),
            anchorIndex = 0,
            defaultTransitionSeconds = 90
        )!!
        assertEquals(listOf(90, 90, 90), customAnchor.queuedStages.map { it.transitionSeconds })

        val zeroAnchor = WorkoutTimerQueueBuilder.buildFromAnchor(
            entries = sampleEntries(),
            anchorIndex = 0,
            defaultTransitionSeconds = -50
        )!!
        assertEquals(listOf(0, 0, 0), zeroAnchor.queuedStages.map { it.transitionSeconds })

        val maxAnchor = WorkoutTimerQueueBuilder.buildFromAnchor(
            entries = sampleEntries(),
            anchorIndex = 0,
            defaultTransitionSeconds = 9999
        )!!
        assertEquals(listOf(3600, 3600, 3600), maxAnchor.queuedStages.map { it.transitionSeconds })

        val customWarmup = WorkoutTimerQueueBuilder.buildFromWarmup(
            entries = sampleEntries(),
            defaultTransitionSeconds = 300
        )!!
        assertEquals(listOf(0, 300, 300, 300), customWarmup.queuedStages.map { it.transitionSeconds })

        // Restore without captured stage uses custom defaultTransitionSeconds for normal blocks, and 0s for Block 1 after Warm-up
        val entries = listOf(
            SessionTimerBlockEntry("k1", 0, "Squat", 4),
            SessionTimerBlockEntry("k2", 1, "Clean", 3)
        )
        val warmupActiveMissingFirst = TimerSnapshot(
            phase = TimerPhase.WORK,
            activeConfig = WorkoutTimerConfig(
                mode = TimerMode.TIME_CAP,
                targetMinutes = 15,
                sourceBlockKey = WorkoutTimerQueueBuilder.WARMUP_BLOCK_KEY
            ),
            queuedStages = listOf(
                QueuedTimerStage(
                    config = WorkoutTimerConfig(workoutLabel = "Clean", sourceBlockKey = "k2"),
                    transitionSeconds = 180
                )
            )
        )
        val restoredFirstAfterWarmup = WorkoutTimerQueueBuilder.syncQueuedStagesForWorkoutRestore(
            snapshot = warmupActiveMissingFirst,
            restoredEntry = entries[0],
            orderedEntries = entries,
            capturedStage = null,
            isActiveLogTab = true,
            defaultTransitionSeconds = 180
        )!!
        assertEquals(0, restoredFirstAfterWarmup[0].transitionSeconds)
        assertEquals(180, restoredFirstAfterWarmup[1].transitionSeconds)

        val blockActiveMissingSecond = TimerSnapshot(
            phase = TimerPhase.WORK,
            activeConfig = WorkoutTimerConfig(workoutLabel = "Squat", sourceBlockKey = "k1"),
            queuedStages = emptyList()
        )
        val restoredSecond = WorkoutTimerQueueBuilder.syncQueuedStagesForWorkoutRestore(
            snapshot = blockActiveMissingSecond,
            restoredEntry = entries[1],
            orderedEntries = entries,
            capturedStage = null,
            isActiveLogTab = true,
            defaultTransitionSeconds = 180
        )!!
        assertEquals(180, restoredSecond.single().transitionSeconds)
    }

    @Test
    fun `resolveDefaultAnchor gates Warm-up to Log Session with enabledByDefault`() {
        val enabled = WorkoutWarmupDefaults(enabledByDefault = true)
        val disabled = WorkoutWarmupDefaults(enabledByDefault = false)

        assertEquals(TimerQueueAnchor.Warmup, WorkoutTimerQueueBuilder.resolveDefaultAnchor(showWarmupOption = true, enabled))
        assertEquals(TimerQueueAnchor.Block(0), WorkoutTimerQueueBuilder.resolveDefaultAnchor(showWarmupOption = true, disabled))
        assertEquals(TimerQueueAnchor.Block(0), WorkoutTimerQueueBuilder.resolveDefaultAnchor(showWarmupOption = false, enabled))
        assertEquals(TimerQueueAnchor.Block(0), WorkoutTimerQueueBuilder.resolveDefaultAnchor(showWarmupOption = false, disabled))
    }

    @Test
    fun `WorkoutWarmupDefaults JSON round-trip, clamps, legacy migration, and corrupt fallback are deterministic`() {
        val raw = WorkoutWarmupDefaults(
            enabledByDefault = false,
            mode = TimerMode.TABATA,
            targetMinutes = 9999,
            intervalSeconds = 1,
            workSeconds = 40,
            restSeconds = 20,
            totalRounds = 0
        )
        val encoded = raw.encodeJson()
        val decoded = WorkoutWarmupDefaults.decodeJsonOrDefault(encoded)

        assertEquals(false, decoded.enabledByDefault)
        assertEquals(TimerMode.TABATA, decoded.mode)
        assertEquals(1440, decoded.targetMinutes)
        assertEquals(5, decoded.intervalSeconds)
        assertEquals(40, decoded.workSeconds)
        assertEquals(20, decoded.restSeconds)
        assertEquals(1, decoded.totalRounds)

        val legacyJson = """
            {"schemaVersion":1,"enabledByDefault":true,"mode":"TIME_CAP","targetMinutes":15,"intervalSeconds":60,"workSeconds":20,"restSeconds":10,"totalRounds":1,"transitionAfterSeconds":45}
        """.trimIndent()
        assertEquals(WorkoutWarmupDefaults.FACTORY_DEFAULT, WorkoutWarmupDefaults.decodeJsonOrDefault(legacyJson))

        assertEquals(WorkoutWarmupDefaults.FACTORY_DEFAULT, WorkoutWarmupDefaults.decodeJsonOrDefault(null))
        assertEquals(WorkoutWarmupDefaults.FACTORY_DEFAULT, WorkoutWarmupDefaults.decodeJsonOrDefault("{bad json"))
        assertEquals(WorkoutWarmupDefaults.FACTORY_DEFAULT, WorkoutWarmupDefaults.decodeJsonOrDefault("{\"schemaVersion\":99}"))
    }

    @Test
    fun `syncQueuedStagesForWorkoutReorder permutes linked upcoming stages while pinning manual stages and keeping active stage untouched`() {
        val entries = listOf(
            SessionTimerBlockEntry("k1", 0, "Squat", 4),
            SessionTimerBlockEntry("k3", 1, "Metcon", 5),
            SessionTimerBlockEntry("k2", 2, "Clean", 3)
        )
        val customClean = QueuedTimerStage(
            config = WorkoutTimerConfig(mode = TimerMode.TABATA, workSeconds = 40, restSeconds = 20, totalRounds = 6, workoutLabel = "Clean", sourceBlockKey = "k2"),
            transitionSeconds = 90,
            id = "stage-k2"
        )
        val manualBreak = QueuedTimerStage(
            config = WorkoutTimerConfig(mode = TimerMode.REST, restSeconds = 120, totalRounds = 1, workoutLabel = "Custom Mobility", sourceBlockKey = null),
            transitionSeconds = 30,
            id = "stage-manual"
        )
        val stageMetcon = QueuedTimerStage(
            config = WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 180, totalRounds = 5, workoutLabel = "Metcon", sourceBlockKey = "k3"),
            transitionSeconds = 60,
            id = "stage-k3"
        )
        val activeSnapshot = TimerSnapshot(
            phase = TimerPhase.WORK,
            isRunning = true,
            activeConfig = WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 180, totalRounds = 4, workoutLabel = "Squat", sourceBlockKey = "k1"),
            queuedStages = listOf(customClean, manualBreak, stageMetcon)
        )

        val reordered = WorkoutTimerQueueBuilder.syncQueuedStagesForWorkoutReorder(activeSnapshot, entries)
        assertNotNull(reordered)
        // Linked slots (0 and 2) swap to match [k3, k2] while manual slot (1) stays pinned and custom configs/ids stay intact
        assertEquals(listOf("stage-k3", "stage-manual", "stage-k2"), reordered!!.map { it.id })
        assertEquals(TimerMode.TABATA, reordered[2].config.mode)
        assertEquals(90, reordered[2].transitionSeconds)

        // Already matching order -> returns null (no-op)
        assertNull(
            WorkoutTimerQueueBuilder.syncQueuedStagesForWorkoutReorder(
                activeSnapshot.copy(queuedStages = reordered),
                entries
            )
        )

        // IDLE / FINISHED / unrelated standalone timer -> returns null
        assertNull(WorkoutTimerQueueBuilder.syncQueuedStagesForWorkoutReorder(activeSnapshot.copy(phase = TimerPhase.IDLE), entries))
        assertNull(WorkoutTimerQueueBuilder.syncQueuedStagesForWorkoutReorder(activeSnapshot.copy(phase = TimerPhase.FINISHED), entries))
    }

    @Test
    fun `syncQueuedStagesForWorkoutRemoval and Restore handle active Warm-up, mid-queue stages, earlier finished blocks, and standalone timer isolation`() {
        val entries = listOf(
            SessionTimerBlockEntry("k1", 0, "Squat", 4),
            SessionTimerBlockEntry("k2", 1, "Clean", 3),
            SessionTimerBlockEntry("k3", 2, "Metcon", 5)
        )
        val stageK2 = QueuedTimerStage(
            config = WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 120, totalRounds = 3, workoutLabel = "Clean", sourceBlockKey = "k2"),
            transitionSeconds = 45,
            id = "stage-k2"
        )
        val stageK3 = QueuedTimerStage(
            config = WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 180, totalRounds = 5, workoutLabel = "Metcon", sourceBlockKey = "k3"),
            transitionSeconds = 60,
            id = "stage-k3"
        )
        val activeOnK1 = TimerSnapshot(
            phase = TimerPhase.WORK,
            isRunning = true,
            activeConfig = WorkoutTimerConfig(workoutLabel = "Squat", sourceBlockKey = "k1"),
            queuedStages = listOf(stageK2, stageK3)
        )

        // Removing active stage k1 returns null (never interrupts active stage)
        assertNull(WorkoutTimerQueueBuilder.syncQueuedStagesForWorkoutRemoval(activeOnK1, "k1"))

        // Removing queued stage k2 captures exact custom stageK2 and leaves [stageK3]
        val removal = WorkoutTimerQueueBuilder.syncQueuedStagesForWorkoutRemoval(activeOnK1, "k2")
        assertNotNull(removal)
        assertEquals(listOf("stage-k3"), removal!!.first.map { it.id })
        assertEquals(stageK2, removal.second)

        // Undoing k2 re-inserts captured stageK2 in exact workout order before stageK3
        val afterRemoval = activeOnK1.copy(queuedStages = removal.first)
        val restoredQueue = WorkoutTimerQueueBuilder.syncQueuedStagesForWorkoutRestore(
            snapshot = afterRemoval,
            restoredEntry = entries[1],
            orderedEntries = entries,
            capturedStage = removal.second,
            isActiveLogTab = true
        )
        assertNotNull(restoredQueue)
        assertEquals(listOf("stage-k2", "stage-k3"), restoredQueue!!.map { it.id })
        assertEquals(45, restoredQueue[0].transitionSeconds)

        // Warm-up running with sole block removed and undone restores queue cleanly
        val stageK1 = QueuedTimerStage(
            config = WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 180, totalRounds = 4, workoutLabel = "Squat", sourceBlockKey = "k1"),
            transitionSeconds = 60,
            id = "stage-k1"
        )
        val warmupSoleRemoval = TimerSnapshot(
            phase = TimerPhase.WORK,
            isRunning = true,
            activeConfig = WorkoutTimerConfig(
                mode = TimerMode.TIME_CAP,
                targetMinutes = 15,
                workoutLabel = WorkoutTimerQueueBuilder.WARMUP_TITLE,
                sourceBlockKey = WorkoutTimerQueueBuilder.WARMUP_BLOCK_KEY
            ),
            queuedStages = emptyList()
        )
        val warmupRestored = WorkoutTimerQueueBuilder.syncQueuedStagesForWorkoutRestore(
            snapshot = warmupSoleRemoval,
            restoredEntry = entries[0],
            orderedEntries = listOf(entries[0]),
            capturedStage = stageK1,
            isActiveLogTab = true
        )
        assertNotNull(warmupRestored)
        assertEquals(listOf("stage-k1"), warmupRestored!!.map { it.id })

        // Already-passed earlier block (index 0) when k2 (index 1) is running and capturedStage == null is NOT re-queued
        val activeOnK2 = TimerSnapshot(
            phase = TimerPhase.WORK,
            activeConfig = WorkoutTimerConfig(workoutLabel = "Clean", sourceBlockKey = "k2"),
            queuedStages = listOf(stageK3)
        )
        assertNull(
            WorkoutTimerQueueBuilder.syncQueuedStagesForWorkoutRestore(
                snapshot = activeOnK2,
                restoredEntry = entries[0],
                orderedEntries = entries,
                capturedStage = null,
                isActiveLogTab = true
            )
        )

        // Standalone unrelated timer (sourceBlockKey == null) is never mutated
        val standalone = TimerSnapshot(
            phase = TimerPhase.WORK,
            activeConfig = WorkoutTimerConfig(workoutLabel = "Standalone EMOM", sourceBlockKey = null),
            queuedStages = emptyList()
        )
        assertNull(
            WorkoutTimerQueueBuilder.syncQueuedStagesForWorkoutRestore(
                snapshot = standalone,
                restoredEntry = entries[1],
                orderedEntries = entries,
                capturedStage = stageK2,
                isActiveLogTab = true
            )
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `removing sole queued stage mid-TRANSITION transitions TimerEngine cleanly to FINISHED`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val engine = TimerEngine(context = null, coroutineDispatcher = dispatcher)
        val firstBlock = WorkoutTimerConfig(
            mode = TimerMode.EMOM,
            intervalSeconds = 10,
            totalRounds = 1,
            prepCountdownSeconds = 0,
            soundEnabled = false,
            vibrationEnabled = false,
            workoutLabel = "Squat",
            sourceBlockKey = "k1"
        )
        val nextStage = QueuedTimerStage(
            config = WorkoutTimerConfig(
                mode = TimerMode.EMOM,
                intervalSeconds = 60,
                totalRounds = 3,
                soundEnabled = false,
                vibrationEnabled = false,
                workoutLabel = "Clean",
                sourceBlockKey = "k2"
            ),
            transitionSeconds = 30,
            id = "stage-k2"
        )
        engine.configureQueue(firstBlock, listOf(nextStage))
        engine.start()
        advanceTimeBy(10_100L)
        assertEquals(TimerPhase.TRANSITION, engine.snapshot.value.phase)

        val removal = WorkoutTimerQueueBuilder.syncQueuedStagesForWorkoutRemoval(engine.snapshot.value, "k2")
        assertNotNull(removal)
        assertTrue(removal!!.first.isEmpty())
        engine.setQueuedStages(removal.first)

        assertEquals(TimerPhase.FINISHED, engine.snapshot.value.phase)
        assertTrue(engine.snapshot.value.queuedStages.isEmpty())
        engine.stopAndClearAll()
    }

    @Test
    fun `syncQueuedStagesForBlockSwap updates matching queued stage title and rounds while leaving active stage untouched`() {
        val stage1 = QueuedTimerStage(
            config = WorkoutTimerConfig(mode = TimerMode.EMOM, intervalSeconds = 120, totalRounds = 4, workoutLabel = "Back Squat", sourceBlockKey = "slot-1"),
            transitionSeconds = 90,
            id = "stage-1"
        )
        val stage2 = QueuedTimerStage(
            config = WorkoutTimerConfig(mode = TimerMode.TABATA, workSeconds = 20, restSeconds = 10, totalRounds = 8, workoutLabel = "Air Bike", sourceBlockKey = "slot-2"),
            transitionSeconds = 60,
            id = "stage-2"
        )
        val activeSnapshot = TimerSnapshot(
            phase = TimerPhase.WORK,
            isRunning = true,
            workoutLabel = "Warm-up",
            activeConfig = WorkoutTimerConfig(mode = TimerMode.TIME_CAP, targetMinutes = 15, workoutLabel = "Warm-up", sourceBlockKey = WorkoutTimerQueueBuilder.WARMUP_BLOCK_KEY),
            queuedStages = listOf(stage1, stage2)
        )

        val updated = WorkoutTimerQueueBuilder.syncQueuedStagesForBlockSwap(
            snapshot = activeSnapshot,
            blockKey = "slot-1",
            newTitle = "Front Squat",
            newTotalRounds = 3
        )
        assertNotNull(updated)
        assertEquals("Front Squat", updated!![0].config.workoutLabel)
        assertEquals(3, updated[0].config.totalRounds)
        assertEquals(120, updated[0].config.intervalSeconds)
        assertEquals(90, updated[0].transitionSeconds)
        assertEquals(stage2, updated[1])

        // No-op when unchanged, unknown key, or IDLE/FINISHED
        assertNull(WorkoutTimerQueueBuilder.syncQueuedStagesForBlockSwap(activeSnapshot.copy(queuedStages = updated), "slot-1", "Front Squat", 3))
        assertNull(WorkoutTimerQueueBuilder.syncQueuedStagesForBlockSwap(activeSnapshot, "unknown", "Row", 4))
        assertNull(WorkoutTimerQueueBuilder.syncQueuedStagesForBlockSwap(activeSnapshot.copy(phase = TimerPhase.IDLE), "slot-1", "Front Squat", 3))
    }

    @Test
    fun `syncQueuedStagesForBlockSwap preserves rounds on user-reconfigured non-EMOM stages so duration is not inflated`() {
        val amrapStage = QueuedTimerStage(
            config = WorkoutTimerConfig(mode = TimerMode.AMRAP, targetMinutes = 12, totalRounds = 1, workoutLabel = "Back Squat", sourceBlockKey = "slot-1"),
            transitionSeconds = 60,
            id = "stage-amrap"
        )
        val tabataStage = QueuedTimerStage(
            config = WorkoutTimerConfig(mode = TimerMode.TABATA, workSeconds = 20, restSeconds = 10, totalRounds = 8, workoutLabel = "Air Bike", sourceBlockKey = "slot-2"),
            transitionSeconds = 60,
            id = "stage-tabata"
        )
        val activeSnapshot = TimerSnapshot(
            phase = TimerPhase.WORK,
            isRunning = true,
            workoutLabel = "Warm-up",
            activeConfig = WorkoutTimerConfig(mode = TimerMode.TIME_CAP, targetMinutes = 15, workoutLabel = "Warm-up", sourceBlockKey = WorkoutTimerQueueBuilder.WARMUP_BLOCK_KEY),
            queuedStages = listOf(amrapStage, tabataStage)
        )

        val updatedAmrap = WorkoutTimerQueueBuilder.syncQueuedStagesForBlockSwap(
            snapshot = activeSnapshot,
            blockKey = "slot-1",
            newTitle = "Front Squat",
            newTotalRounds = 4
        )
        assertNotNull(updatedAmrap)
        assertEquals("Front Squat", updatedAmrap!![0].config.workoutLabel)
        assertEquals(1, updatedAmrap[0].config.totalRounds)
        assertEquals(amrapStage.config.stageTotalSeconds(), updatedAmrap[0].config.stageTotalSeconds())

        val updatedTabata = WorkoutTimerQueueBuilder.syncQueuedStagesForBlockSwap(
            snapshot = activeSnapshot,
            blockKey = "slot-2",
            newTitle = "Row",
            newTotalRounds = 3
        )
        assertNotNull(updatedTabata)
        assertEquals("Row", updatedTabata!![1].config.workoutLabel)
        assertEquals(8, updatedTabata[1].config.totalRounds)

        // Same title + non-EMOM stage → nothing changes
        assertNull(WorkoutTimerQueueBuilder.syncQueuedStagesForBlockSwap(activeSnapshot, "slot-1", "Back Squat", 4))
    }
}
