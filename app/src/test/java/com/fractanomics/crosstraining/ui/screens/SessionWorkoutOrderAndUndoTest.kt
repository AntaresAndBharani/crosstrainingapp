package com.fractanomics.crosstraining.ui.screens

import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.ui.components.moveListItemByDelta
import com.fractanomics.crosstraining.ui.timer.QueuedTimerStage
import com.fractanomics.crosstraining.ui.timer.TimerMode
import com.fractanomics.crosstraining.ui.timer.WorkoutTimerConfig
import com.fractanomics.crosstraining.util.AvailableBlock
import com.fractanomics.crosstraining.util.AvailableBlockExercise
import com.fractanomics.crosstraining.util.DailyRoutine
import com.fractanomics.crosstraining.util.DailyRoutineCodec
import com.fractanomics.crosstraining.util.DailyRoutineItem
import com.fractanomics.crosstraining.util.ExerciseTargetMetric
import com.fractanomics.crosstraining.util.TrackedPrSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionWorkoutOrderAndUndoTest {

    private val snatch = Exercise(
        id = 1L,
        name = "Snatch",
        category = ExerciseCategory.BARBELL,
        metricType = MetricType.WEIGHT,
        unit = "kg",
        tracksRepMax = true
    )
    private val overheadSquat = Exercise(
        id = 2L,
        name = "Overhead Squat",
        category = ExerciseCategory.BARBELL,
        metricType = MetricType.WEIGHT,
        unit = "kg",
        tracksRepMax = true
    )
    private val skiErg = Exercise(
        id = 3L,
        name = "SkiErg",
        category = ExerciseCategory.MACHINE,
        metricType = MetricType.CALORIES,
        unit = "cal",
        tracksRepMax = false
    )
    private val backSquat = Exercise(
        id = 4L,
        name = "Back Squat",
        category = ExerciseCategory.BARBELL,
        metricType = MetricType.WEIGHT,
        unit = "kg",
        tracksRepMax = true
    )
    private val exercises = listOf(snatch, overheadSquat, skiErg, backSquat)

    private fun snatchComplexBlock(id: Long = 10L, title: String = "Snatch Complex"): AvailableBlock = AvailableBlock(
        id = id,
        title = title,
        instructions = "Every 2:30 x 4",
        exercises = listOf(
            AvailableBlockExercise(1L, "Snatch", true),
            AvailableBlockExercise(2L, "Overhead Squat", true)
        ),
        trackedPrs = listOf(TrackedPrSlot(1L, "Snatch", 1))
    )

    private fun buildComplexState(
        id: Long = 10L,
        title: String = "Snatch Complex",
        uiKey: String = "complex-$id"
    ): LoadedAvailableBlockState {
        val block = snatchComplexBlock(id = id, title = title)
        val built = buildLoadedAvailableBlockState(
            block = block,
            sessions = emptyList(),
            exercises = exercises,
            weightUnit = "kg"
        )
        return LoadedAvailableBlockState(
            block = built.block,
            exerciseStates = built.exerciseSections.toList(),
            initialTrackedPrs = built.trackedPrSlots.toList(),
            uiKey = uiKey,
            itemKind = SessionItemKind.BLOCK
        )
    }

    private fun buildExerciseState(
        exercise: Exercise,
        uiKey: String = "ex-${exercise.id}",
        note: String = ""
    ): LoadedAvailableBlockState {
        val built = buildLoadedStandaloneExerciseState(
            exercise = exercise,
            note = note,
            sessions = emptyList(),
            repMaxes = emptyList(),
            weightUnit = "kg"
        )
        return LoadedAvailableBlockState(
            block = built.block,
            exerciseStates = built.exerciseSections.toList(),
            initialTrackedPrs = built.trackedPrSlots.toList(),
            rawFormat = built.rawFormat,
            uiKey = uiKey,
            itemKind = SessionItemKind.EXERCISE
        )
    }

    @Test
    fun `remove and undo simplified complex restores exact index, logged sets, skipped rounds, and custom PR overrides`() {
        val complex = buildComplexState(id = 10L, uiKey = "k-complex")
        val sec0 = complex.exerciseSections[0]
        val sec1 = complex.exerciseSections[1]
        complex.updateSetWeight(sec0, 0, "75")
        complex.updateSetWeight(sec0, 1, "82.5")
        complex.toggleComplexExerciseSkipped(sec1, 2)
        complex.applyPrPickerChanges(
            updatedSlots = listOf(TrackedPrSlot(1L, "Snatch", 1)),
            enteredWeightsByKey = mapOf(prSlotKey(1L, "Snatch", 1) to "85"),
            exercises = exercises,
            repMaxes = emptyList()
        )

        val exFirst = buildExerciseState(backSquat, uiKey = "k-squat")
        val exLast = buildExerciseState(skiErg, uiKey = "k-ski")
        val loaded = mutableListOf(exFirst, complex, exLast)
        val recentlyRemoved = mutableListOf<RemovedWorkoutItemEntry>()

        val entry = removeSimplifiedWorkoutItem(
            loadedBlocks = loaded,
            recentlyRemoved = recentlyRemoved,
            index = 1,
            removalId = "rem-complex"
        )
        assertNotNull(entry)
        assertEquals(2, loaded.size)
        assertEquals(listOf("k-squat", "k-ski"), loaded.map { it.uiKey })
        assertEquals(1, recentlyRemoved.size)
        assertEquals(RemovedWorkoutItemKind.SIMPLIFIED_COMPLEX, entry!!.kind)
        assertEquals(1, entry.originalIndex)
        assertEquals(2, entry.loggedSetsCount)

        val outcome = restoreRemovedWorkoutItemById(
            removalId = "rem-complex",
            loadedBlocks = loaded,
            legacyBlocks = mutableListOf(),
            recentlyRemoved = recentlyRemoved,
            exercises = exercises,
            availableBlocks = listOf(snatchComplexBlock()),
            routines = emptyList()
        )
        assertTrue(outcome is WorkoutItemRestoreOutcome.RestoredSimplified)
        val restored = (outcome as WorkoutItemRestoreOutcome.RestoredSimplified).blockState
        assertEquals(1, outcome.restoredIndex)
        assertEquals(listOf("k-squat", "k-complex", "k-ski"), loaded.map { it.uiKey })
        assertTrue(recentlyRemoved.isEmpty())
        assertEquals("75", restored.exerciseSections[0].weights[0])
        assertEquals("82.5", restored.exerciseSections[0].weights[1])
        assertTrue(restored.exerciseSections[1].skippedFlags[2])
        assertEquals("85", restored.prWeightOverrides[prSlotKey(1L, "Snatch", 1)])
        assertTrue(restored.isCustomWeightOverride(prSlotKey(1L, "Snatch", 1)))
    }

    @Test
    fun `remove and undo multi-metric standalone exercise restores metric inputs and position`() {
        val ski = buildExerciseState(skiErg, uiKey = "k-ski", note = "2 min rest")
        val sec = ski.exerciseSections[0]
        ski.switchExerciseMetric(sec, ExerciseTargetMetric.CALORIES)
        ski.updateSetMetricValue(sec, 0, "24")
        ski.updateSetMetricValue(sec, 1, "26")

        val loaded = mutableListOf(ski, buildExerciseState(backSquat, uiKey = "k-squat"))
        val recentlyRemoved = mutableListOf<RemovedWorkoutItemEntry>()

        val removed = removeSimplifiedWorkoutItem(loaded, recentlyRemoved, index = 0, removalId = "rem-ski")!!
        assertEquals(RemovedWorkoutItemKind.SIMPLIFIED_EXERCISE, removed.kind)
        assertEquals("SkiErg", removed.displayTitle)
        assertEquals(2, removed.loggedSetsCount)

        // Force snapshot-only path (simulating cold restart reconstruction)
        recentlyRemoved[0] = recentlyRemoved[0].copy(loadedBlockState = null)

        val outcome = restoreRemovedWorkoutItemById(
            removalId = "rem-ski",
            loadedBlocks = loaded,
            legacyBlocks = mutableListOf(),
            recentlyRemoved = recentlyRemoved,
            exercises = exercises,
            availableBlocks = emptyList(),
            routines = emptyList()
        )
        assertTrue(outcome is WorkoutItemRestoreOutcome.RestoredSimplified)
        val restored = (outcome as WorkoutItemRestoreOutcome.RestoredSimplified).blockState
        assertEquals(0, outcome.restoredIndex)
        assertEquals(ExerciseTargetMetric.CALORIES, restored.exerciseSections[0].activeMetric)
        assertEquals(listOf("24", "26", "", ""), restored.exerciseSections[0].metricInputs.toList())
        assertEquals("2 min rest", restored.block.instructions)
    }

    @Test
    fun `remove and undo legacy block restores exact index and sets`() {
        val leg0 = BlockState(
            name = "Warmup Flow",
            kind = BlockKind.WARMUP,
            sets = listOf(SetState(reps = "10", value = "20", warm = true))
        )
        val leg1 = BlockState(
            name = "Metcon Finisher",
            kind = BlockKind.METCON,
            resultText = "8:45",
            sets = listOf(SetState(reps = "21", value = "40"))
        )
        val legacyBlocks = mutableListOf(leg0, leg1)
        val recentlyRemoved = mutableListOf<RemovedWorkoutItemEntry>()

        val removed = removeLegacyWorkoutItem(
            legacyBlocks = legacyBlocks,
            recentlyRemoved = recentlyRemoved,
            index = 1,
            removalId = "rem-legacy"
        )!!
        assertEquals(RemovedWorkoutItemKind.LEGACY_BLOCK, removed.kind)
        assertEquals("Metcon Finisher", removed.displayTitle)
        assertEquals(1, legacyBlocks.size)

        recentlyRemoved[0] = recentlyRemoved[0].copy(legacyBlockState = null)
        val outcome = restoreRemovedWorkoutItemById(
            removalId = "rem-legacy",
            loadedBlocks = mutableListOf(),
            legacyBlocks = legacyBlocks,
            recentlyRemoved = recentlyRemoved,
            exercises = exercises,
            availableBlocks = emptyList(),
            routines = emptyList()
        )
        assertTrue(outcome is WorkoutItemRestoreOutcome.RestoredLegacy)
        assertEquals(2, legacyBlocks.size)
        assertEquals("Metcon Finisher", legacyBlocks[1].name)
        assertEquals("8:45", legacyBlocks[1].resultText)
        assertEquals("21", legacyBlocks[1].sets[0].reps)
        assertEquals("40", legacyBlocks[1].sets[0].value)
    }

    @Test
    fun `recentlyRemovedItems keeps LIFO order, caps at 10, clamps out-of-order restores, and handles duplicates cleanly`() {
        val loaded = (1..12).map { idx ->
            buildExerciseState(backSquat.copy(name = "Move $idx"), uiKey = "k-$idx")
        }.toMutableList()
        val recentlyRemoved = mutableListOf<RemovedWorkoutItemEntry>()

        // Remove 12 items sequentially from the end (k-12 first ... k-1 last) ->
        // LIFO keeps the 10 most recent removals (rem-1 first ... rem-10 last; rem-12 & rem-11 evicted)
        for (idx in 12 downTo 1) {
            removeSimplifiedWorkoutItem(
                loadedBlocks = loaded,
                recentlyRemoved = recentlyRemoved,
                index = loaded.lastIndex,
                removalId = "rem-$idx"
            )
        }
        assertTrue(loaded.isEmpty())
        assertEquals(10, recentlyRemoved.size)
        assertEquals("rem-1", recentlyRemoved.first().removalId)
        assertEquals("rem-10", recentlyRemoved.last().removalId)

        // Restore rem-10 (was originalIndex 9) when list is currently empty -> safely clamped to index 0
        val outOfOrder = restoreRemovedWorkoutItemById(
            removalId = "rem-10",
            loadedBlocks = loaded,
            legacyBlocks = mutableListOf(),
            recentlyRemoved = recentlyRemoved,
            exercises = exercises,
            availableBlocks = emptyList(),
            routines = emptyList()
        )
        assertTrue(outOfOrder is WorkoutItemRestoreOutcome.RestoredSimplified)
        assertEquals(0, (outOfOrder as WorkoutItemRestoreOutcome.RestoredSimplified).restoredIndex)
        assertEquals(listOf("k-10"), loaded.map { it.uiKey })

        // Double restore of same removalId is a safe idempotent NotFound
        val repeatOutcome = restoreRemovedWorkoutItemById(
            removalId = "rem-10",
            loadedBlocks = loaded,
            legacyBlocks = mutableListOf(),
            recentlyRemoved = recentlyRemoved,
            exercises = exercises,
            availableBlocks = emptyList(),
            routines = emptyList()
        )
        assertEquals(WorkoutItemRestoreOutcome.NotFound, repeatOutcome)

        // Saved complex duplicate guard (block.id > 0L already re-added)
        val savedComplexA = buildComplexState(id = 42L, title = "Saved Complex A", uiKey = "c-orig")
        val complexList = mutableListOf(savedComplexA)
        val complexHistory = mutableListOf<RemovedWorkoutItemEntry>()
        removeSimplifiedWorkoutItem(complexList, complexHistory, index = 0, removalId = "rem-saved")
        // User re-adds the same saved complex manually from Saved Blocks
        complexList.add(buildComplexState(id = 42L, title = "Saved Complex A", uiKey = "c-readded"))

        val dupOutcome = restoreRemovedWorkoutItemById(
            removalId = "rem-saved",
            loadedBlocks = complexList,
            legacyBlocks = mutableListOf(),
            recentlyRemoved = complexHistory,
            exercises = exercises,
            availableBlocks = listOf(snatchComplexBlock(id = 42L, title = "Saved Complex A")),
            routines = emptyList()
        )
        assertTrue(dupOutcome is WorkoutItemRestoreOutcome.DuplicateSavedComplex)
        assertEquals(1, complexList.size)
        assertTrue(complexHistory.isEmpty())
    }

    @Test
    fun `standalone exercises with same exerciseId can both be restored without duplicate collision`() {
        val loaded = mutableListOf(
            buildExerciseState(backSquat, uiKey = "sq-1"),
            buildExerciseState(backSquat, uiKey = "sq-2")
        )
        val history = mutableListOf<RemovedWorkoutItemEntry>()
        removeSimplifiedWorkoutItem(loaded, history, index = 1, removalId = "rem-sq-2")

        val outcome = restoreRemovedWorkoutItemById(
            removalId = "rem-sq-2",
            loadedBlocks = loaded,
            legacyBlocks = mutableListOf(),
            recentlyRemoved = history,
            exercises = exercises,
            availableBlocks = emptyList(),
            routines = emptyList()
        )
        assertTrue(outcome is WorkoutItemRestoreOutcome.RestoredSimplified)
        assertEquals(listOf("sq-1", "sq-2"), loaded.map { it.uiKey })
    }

    @Test
    fun `inline moveWorkoutItemByDelta swaps neighbors cleanly and respects bounds`() {
        val list = mutableListOf("a", "b", "c")
        assertNull(moveWorkoutItemByDelta(list, 0, -1))
        assertNull(moveWorkoutItemByDelta(list, 2, 1))
        assertNull(moveWorkoutItemByDelta(list, 1, 0))
        assertNull(moveWorkoutItemByDelta(list, 9, -1))

        assertEquals(2 to 1, moveWorkoutItemByDelta(list, 2, -1))
        assertEquals(listOf("a", "c", "b"), list)

        assertEquals(1 to 0, moveWorkoutItemByDelta(list, 1, -1))
        assertEquals(listOf("c", "a", "b"), list)

        assertEquals(0 to 1, moveWorkoutItemByDelta(list, 0, 1))
        assertEquals(listOf("a", "c", "b"), list)
    }

    @Test
    fun `applyWorkoutItemOrderByKeys updates BlockDraft save order, timer entries, and Daily Routine structural diff`() {
        val complexA = buildComplexState(id = 10L, title = "Snatch Complex", uiKey = "k-a").let {
            LoadedAvailableBlockState(
                block = it.block,
                exerciseStates = it.exerciseSections.toList(),
                initialTrackedPrs = it.trackedPrSlots.toList(),
                uiKey = "k-a",
                itemKind = SessionItemKind.BLOCK,
                sourceRoutineItem = DailyRoutineItem.BlockRef(10L, "Snatch Complex", it.block)
            )
        }
        val exB = buildLoadedStandaloneExerciseState(
            exercise = backSquat,
            sessions = emptyList(),
            repMaxes = emptyList(),
            weightUnit = "kg",
            sourceRoutineItem = DailyRoutineItem.StandaloneExercise(4L, "Back Squat")
        ).let {
            LoadedAvailableBlockState(
                block = it.block,
                exerciseStates = it.exerciseSections.toList(),
                initialTrackedPrs = it.trackedPrSlots.toList(),
                rawFormat = it.rawFormat,
                uiKey = "k-b",
                itemKind = SessionItemKind.EXERCISE,
                sourceRoutineItem = it.sourceRoutineItem
            )
        }
        val newlyAddedExC = buildExerciseState(skiErg, uiKey = "k-c")

        val initialSignature = DailyRoutineCodec.routineItemsSignature(
            listOf(
                DailyRoutineItem.BlockRef(10L, "Snatch Complex", complexA.block),
                DailyRoutineItem.StandaloneExercise(4L, "Back Squat")
            )
        )
        val routineOnlyList = mutableListOf(complexA, exB)
        assertFalse(hasStructuralDiffFromRoutine(initialSignature, routineOnlyList))

        // Reorder routine items (B before A) -> triggers structural diff even with same items!
        assertTrue(applyWorkoutItemOrderByKeys(routineOnlyList, listOf("k-b", "k-a")))
        assertTrue(hasStructuralDiffFromRoutine(initialSignature, routineOnlyList))

        // Reorder back to original -> structural diff clears
        assertTrue(applyWorkoutItemOrderByKeys(routineOnlyList, listOf("k-a", "k-b")))
        assertFalse(hasStructuralDiffFromRoutine(initialSignature, routineOnlyList))

        // Append newly added exercise at end and sort it into index 0 -> updates BlockDrafts and Timer entries
        routineOnlyList.add(newlyAddedExC)
        assertTrue(applyWorkoutItemOrderByKeys(routineOnlyList, listOf("k-c", "k-a", "k-b")))
        assertFalse(applyWorkoutItemOrderByKeys(routineOnlyList, listOf("k-c", "k-a", "k-b")))

        val drafts = routineOnlyList.flatMap { it.toBlockDrafts(exercises, emptyList()) }
        assertEquals(listOf("SkiErg", "Snatch", "Overhead Squat", "Back Squat"), drafts.map { it.name })

        val timerEntries = buildSessionTimerBlockEntries(routineOnlyList, emptyList())
        assertEquals(listOf("k-c", "k-a", "k-b"), timerEntries.map { it.blockKey })
        assertEquals(listOf(0, 1, 2), timerEntries.map { it.positionIndex })
    }

    @Test
    fun `computeDragSwapStep enforces hysteresis, adjusts drag offset cleanly, and clamps edges`() {
        assertNull(computeDragSwapStep(currentIndex = 1, itemCount = 3, dragOffsetPx = 40f, itemStepPx = 100f))
        assertNull(computeDragSwapStep(currentIndex = 1, itemCount = 3, dragOffsetPx = -40f, itemStepPx = 100f))
        assertNull(computeDragSwapStep(currentIndex = 0, itemCount = 3, dragOffsetPx = -80f, itemStepPx = 100f))
        assertNull(computeDragSwapStep(currentIndex = 2, itemCount = 3, dragOffsetPx = 80f, itemStepPx = 100f))
        assertNull(computeDragSwapStep(currentIndex = 0, itemCount = 1, dragOffsetPx = 80f, itemStepPx = 100f))
        assertNull(computeDragSwapStep(currentIndex = 0, itemCount = 3, dragOffsetPx = 80f, itemStepPx = 0f))

        val down = computeDragSwapStep(currentIndex = 0, itemCount = 3, dragOffsetPx = 65f, itemStepPx = 100f)
        assertNotNull(down)
        assertEquals(0, down!!.fromIndex)
        assertEquals(1, down.toIndex)
        assertEquals(-35f, down.adjustedOffsetPx, 0.001f)

        val up = computeDragSwapStep(currentIndex = 2, itemCount = 3, dragOffsetPx = -70f, itemStepPx = 100f)
        assertNotNull(up)
        assertEquals(2, up!!.fromIndex)
        assertEquals(1, up.toIndex)
        assertEquals(30f, up.adjustedOffsetPx, 0.001f)
    }

    @Test
    fun `isSimplifiedWorkoutStructureOrOrderDirty clears dirty state when removal or reorder is reverted`() {
        val initial = listOf("k-1", "k-2", "k-3")
        assertFalse(
            isSimplifiedWorkoutStructureOrOrderDirty(
                initialUiKeys = initial,
                currentUiKeys = listOf("k-1", "k-2", "k-3"),
                hasStickyStructuralChange = false,
                anyBlockMutated = false
            )
        )
        assertTrue(
            isSimplifiedWorkoutStructureOrOrderDirty(
                initialUiKeys = initial,
                currentUiKeys = listOf("k-2", "k-1", "k-3"),
                hasStickyStructuralChange = false,
                anyBlockMutated = false
            )
        )
        assertTrue(
            isSimplifiedWorkoutStructureOrOrderDirty(
                initialUiKeys = initial,
                currentUiKeys = listOf("k-1", "k-3"),
                hasStickyStructuralChange = false,
                anyBlockMutated = false
            )
        )
        assertTrue(
            isSimplifiedWorkoutStructureOrOrderDirty(
                initialUiKeys = initial,
                currentUiKeys = initial,
                hasStickyStructuralChange = false,
                anyBlockMutated = true
            )
        )
    }

    @Test
    fun `removeSet and restoreRemovedSet align weights, reps, metrics, groups, and skippedFlags`() {
        val state = buildExerciseState(backSquat, uiKey = "ex-bs")
        val sec = state.exerciseSections.single()
        while (sec.weights.size > 3) {
            state.removeSet(sec, sec.weights.lastIndex)
        }
        while (sec.weights.size < 3) {
            state.addSet(sec)
        }
        state.updateSetWeight(sec, 0, "100")
        state.updateSetWeight(sec, 1, "110")
        state.updateSetWeight(sec, 2, "120")
        while (sec.skippedFlags.size < 3) {
            sec.skippedFlags.add(false)
        }
        sec.skippedFlags[1] = true

        val removed = state.removeSet(sec, 1)
        assertNotNull(removed)
        assertEquals(2, sec.weights.size)
        assertEquals(listOf("100", "120"), sec.weights.toList())
        assertEquals(listOf(false, false), sec.skippedFlags.toList())
        assertTrue(removed!!.skipped)
        assertEquals("110", removed.weight)

        state.restoreRemovedSet(sec, removed)
        assertEquals(listOf("100", "110", "120"), sec.weights.toList())
        assertEquals(listOf(false, true, false), sec.skippedFlags.toList())

        // Padding check: removing index 2 when skippedFlags has fewer entries restores index cleanly
        sec.skippedFlags.clear()
        val removedTail = state.removeSet(sec, 2)
        assertNotNull(removedTail)
        state.restoreRemovedSet(sec, removedTail!!)
        assertEquals(listOf("100", "110", "120"), sec.weights.toList())
        assertEquals(3, sec.skippedFlags.size)

        // Removing the sole remaining set is guarded
        state.removeSet(sec, 0)
        state.removeSet(sec, 0)
        assertEquals(1, sec.weights.size)
        assertNull(state.removeSet(sec, 0))
    }

    @Test
    fun `canMoveStandaloneLegacyBlock and moveListItemByDelta enforce boundaries cleanly`() {
        val squatBlock = BlockState(name = "Squat", exercise = backSquat)
        val benchBlock = BlockState(name = "Bench", exercise = snatch)
        val childComplex = BlockState(name = "ComplexChild", subBlock = "Clean Complex")
        val blankPlaceholder = BlockState()
        val blocks = listOf(squatBlock, benchBlock, childComplex, blankPlaceholder)

        assertTrue(canMoveStandaloneLegacyBlock(blocks, index = 0, delta = 1))
        assertFalse(canMoveStandaloneLegacyBlock(blocks, index = 0, delta = -1))
        assertTrue(canMoveStandaloneLegacyBlock(blocks, index = 1, delta = -1))
        assertFalse(canMoveStandaloneLegacyBlock(blocks, index = 1, delta = 1))
        assertFalse(canMoveStandaloneLegacyBlock(blocks, index = 2, delta = -1))
        assertFalse(canMoveStandaloneLegacyBlock(blocks, index = 3, delta = -1))

        val ids = mutableListOf(10L, 20L, 30L)
        assertNull(moveListItemByDelta(ids, 0, -1))
        assertNull(moveListItemByDelta(ids, 2, 1))
        assertEquals(2 to 1, moveListItemByDelta(ids, 2, -1))
        assertEquals(listOf(10L, 30L, 20L), ids)
    }
}
