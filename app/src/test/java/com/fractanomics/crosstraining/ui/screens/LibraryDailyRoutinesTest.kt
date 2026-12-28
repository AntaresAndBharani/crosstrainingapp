package com.fractanomics.crosstraining.ui.screens

import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.ui.draft.RoutineDraftSnapshot
import com.fractanomics.crosstraining.ui.draft.toActiveSnapshot
import com.fractanomics.crosstraining.ui.draft.toDailyRoutineItem
import com.fractanomics.crosstraining.util.AvailableBlock
import com.fractanomics.crosstraining.util.AvailableBlockExercise
import com.fractanomics.crosstraining.util.DailyRoutine
import com.fractanomics.crosstraining.util.DailyRoutineAlternative
import com.fractanomics.crosstraining.util.DailyRoutineItem
import com.fractanomics.crosstraining.util.ExerciseTargetMetric
import com.fractanomics.crosstraining.util.RoutineExerciseTargetSpec
import com.fractanomics.crosstraining.util.TargetMode
import com.fractanomics.crosstraining.util.TrackedPrSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryDailyRoutinesTest {

    private val backSquat = Exercise(1L, "Back Squat", ExerciseCategory.BARBELL, MetricType.WEIGHT, "kg", true)
    private val pullUps = Exercise(2L, "Pull-ups", ExerciseCategory.GYMNASTICS, MetricType.REPS, "reps", false)
    private val cleanBlock = AvailableBlock(
        id = 10L,
        title = "Monday Clean Session",
        instructions = "Clean complex",
        exercises = listOf(AvailableBlockExercise(3L, "Clean", true)),
        trackedPrs = listOf(TrackedPrSlot(3L, "Clean", 1))
    )
    private val snatchBlock = AvailableBlock(
        id = 11L,
        title = "Snatch Balance Complex",
        instructions = "E4MOM Snatch Balance",
        exercises = listOf(AvailableBlockExercise(4L, "Snatch", true)),
        trackedPrs = listOf(TrackedPrSlot(4L, "Snatch", 2))
    )

    @Test
    fun `formatLibraryTabLabels produces concise 5-tab labels in Routines Complexes Exercises Isometrics Foot Strength order`() {
        val labels = formatLibraryTabLabels(routinesCount = 3, blocksCount = 2, exercisesCount = 23, isometricsCount = 34, footRehabCount = 36)
        assertEquals(listOf("Routines (3)", "Complexes (2)", "Exercises (23)", "Isometrics (34)", "Foot Strength (36)"), labels)
        assertEquals("Routines, 3 items, Tab 1 of 5", formatLibraryTabContentDescription(0, 3))
        assertEquals("Complexes, 2 items, Tab 2 of 5", formatLibraryTabContentDescription(1, 2))
        assertEquals("Exercises, 23 items, Tab 3 of 5", formatLibraryTabContentDescription(2, 23))
        assertEquals("Isometrics, 34 items, Tab 4 of 5", formatLibraryTabContentDescription(3, 34))
        assertEquals("Foot Strength, 36 items, Tab 5 of 5", formatLibraryTabContentDescription(4, 36))
    }

    @Test
    fun `responsive library helpers and complex editor validation enforce scaling and strict inputs`() {
        assertFalse(shouldUseScrollableLibraryTabs(1.0f))
        assertFalse(shouldUseScrollableLibraryTabs(1.19f))
        assertTrue(shouldUseScrollableLibraryTabs(1.2f))
        assertTrue(shouldUseScrollableLibraryTabs(1.5f))

        assertFalse(shouldStackCompactActions(1.3f))
        assertTrue(shouldStackCompactActions(1.4f))
        assertTrue(shouldStackCompactActions(2.0f))

        assertEquals("Search routines...", librarySearchPlaceholder(0))
        assertEquals("Search complexes...", librarySearchPlaceholder(1))
        assertEquals("Search exercises...", librarySearchPlaceholder(2))
        assertEquals("Search isometric exercises...", librarySearchPlaceholder(3))
        assertEquals("Search foot strength exercises...", librarySearchPlaceholder(4))

        assertFalse(canSaveComplexEditor("   ", 0))
        assertFalse(canSaveComplexEditor("Clean Complex", 0))
        assertFalse(canSaveComplexEditor("   ", 2))
        assertTrue(canSaveComplexEditor("Clean Complex", 1))

        assertNull(complexEditorValidationError("", 0, showValidation = false))
        assertEquals(
            "Enter a complex name and select at least 1 exercise.",
            complexEditorValidationError("Clean Complex", 0, showValidation = true)
        )
        assertEquals(
            "Enter a complex name and select at least 1 exercise.",
            complexEditorValidationError("  ", 2, showValidation = true)
        )
        assertNull(complexEditorValidationError("Clean Complex", 1, showValidation = true))

        assertEquals("Clean + Hang Clean", sanitizeComplexNameInput("Clean + Hang Clean"))
        assertEquals("Clean + Hang Clean ", sanitizeComplexNameInput("Clean + Hang Clean\n"))
        assertEquals("Clean + Front Squat", sanitizeComplexNameInput("Clean +\r\nFront Squat"))
        assertEquals("A B", sanitizeComplexNameInput("A\n\nB"))
        assertFalse(canSaveComplexEditor(sanitizeComplexNameInput("\n\n"), 1))
    }

    @Test
    fun `DailyRoutineComposerState enforces title and non-empty items supports reorder notes and removal`() {
        val state = DailyRoutineComposerState()
        assertFalse(state.canSave)
        assertNull(state.validationErrorMessage)

        state.attemptedSubmit = true
        assertEquals(
            "Add a routine title and at least 1 complex or exercise.",
            state.validationErrorMessage
        )

        state.title = "Monday Full Session"
        assertFalse(state.canSave)

        state.addBlock(cleanBlock)
        assertTrue(state.canSave)
        assertNull(state.validationErrorMessage)

        state.addExercise(backSquat)
        state.addExercise(pullUps)
        assertEquals(3, state.items.size)

        val squatUid = state.items[1].uid
        state.updateExerciseNote(squatUid, "4x8 @ RPE 8")

        // Move Pull-ups up before Back Squat
        state.moveUp(2)
        val reordered = state.toDailyRoutineItems()
        assertTrue(reordered[0] is DailyRoutineItem.BlockRef)
        assertEquals("Pull-ups", (reordered[1] as DailyRoutineItem.StandaloneExercise).exerciseName)
        assertEquals("Back Squat", (reordered[2] as DailyRoutineItem.StandaloneExercise).exerciseName)
        assertEquals("4x8 @ RPE 8", (reordered[2] as DailyRoutineItem.StandaloneExercise).note)

        // Move Pull-ups back down and remove
        state.moveDown(1)
        state.removeAt(2)
        assertEquals(2, state.items.size)
    }

    @Test
    fun `formatDailyRoutineItemChipLabel visibleRoutineChips and telemetry match specification`() {
        val items = listOf(
            DailyRoutineItem.BlockRef(cleanBlock.id, cleanBlock.title, cleanBlock),
            DailyRoutineItem.BlockRef(snatchBlock.id, snatchBlock.title, snatchBlock),
            DailyRoutineItem.StandaloneExercise(backSquat.id, backSquat.name, "4x8", emptyList(), backSquat),
            DailyRoutineItem.StandaloneExercise(pullUps.id, pullUps.name, "", emptyList(), pullUps),
            DailyRoutineItem.StandaloneExercise(10L, "Row", "500m"),
            DailyRoutineItem.StandaloneExercise(11L, "Plank", "3x60s"),
            DailyRoutineItem.StandaloneExercise(12L, "GHD Sit-up", "3x15"),
            DailyRoutineItem.StandaloneExercise(13L, "Calf Raise", "3x15")
        )

        assertEquals("COMPLEX: Monday Clean Session", formatDailyRoutineItemChipLabel(items[0]))
        assertEquals("EX: Back Squat (4x8)", formatDailyRoutineItemChipLabel(items[2]))
        assertEquals("EX: Pull-ups", formatDailyRoutineItemChipLabel(items[3]))

        val (collapsed, hiddenCount) = visibleRoutineChips(items, expanded = false)
        assertEquals(6, collapsed.size)
        assertEquals(2, hiddenCount)

        val (expanded, expandedHidden) = visibleRoutineChips(items, expanded = true)
        assertEquals(8, expanded.size)
        assertEquals(0, expandedHidden)

        val routine = DailyRoutine(
            id = 1L,
            title = "Monday Full Session",
            notes = "",
            items = items.take(4)
        )
        assertEquals("2 Complexes · 2 Exercises · Last: 14 Nov", formatDailyRoutineTelemetry(routine, "14 Nov"))
        assertEquals("2 Complexes · 2 Exercises · Not logged yet", formatDailyRoutineTelemetry(routine, null))
        val singleComplexRoutine = DailyRoutine(
            id = 2L,
            title = "Single Complex Day",
            notes = "",
            items = listOf(items[0], items[2])
        )
        assertEquals("1 Complex · 1 Exercise · Not logged yet", formatDailyRoutineTelemetry(singleComplexRoutine, null))
    }

    @Test
    fun `DailyRoutineComposerState supports optional multi-metric targets clear metric cache and all-zero validation`() {
        val airBike = Exercise(5L, "Air Bike", ExerciseCategory.MACHINE, MetricType.CALORIES, "cal", false)
        val state = DailyRoutineComposerState()
        state.title = "Conditioning + Strength"
        state.addBlock(cleanBlock)
        state.addExercise(airBike)

        val blockUid = state.items[0].uid
        val bikeUid = state.items[1].uid

        // Targets start unset and routine is saveable without configuring targets
        val initialItems = state.toDailyRoutineItems()
        assertFalse((initialItems[0] as DailyRoutineItem.BlockRef).hasConfiguredTargets)
        assertFalse((initialItems[1] as DailyRoutineItem.StandaloneExercise).hasConfiguredTarget)
        assertTrue(state.canSave)

        // Enable targets on Air Bike -> auto-defaults to Calories (15 cal, 4 sets)
        state.enableExerciseTargets(bikeUid)
        var bikeItem = state.items[1].item as DailyRoutineItem.StandaloneExercise
        assertTrue(bikeItem.hasConfiguredTarget)
        assertEquals(4, bikeItem.targetSetsCount)
        assertEquals(ExerciseTargetMetric.CALORIES, bikeItem.targetSpec!!.metric)
        assertEquals(15, bikeItem.targetSpec!!.fixedValue)

        // Switch to Per-Set with a 0 (Skip) round, then switch to Time and back to Calories -> preserves cache
        state.updateExerciseTargetMode(bikeUid, TargetMode.PER_SET)
        state.updateExercisePerSetValue(bikeUid, setIndex = 2, newValue = 12)
        state.updateExercisePerSetValue(bikeUid, setIndex = 3, newValue = 0)
        state.updateExerciseMetric(bikeUid, ExerciseTargetMetric.TIME_SECONDS)
        state.updateExerciseFixedValue(bikeUid, 45)
        state.updateExerciseMetric(bikeUid, ExerciseTargetMetric.CALORIES)
        bikeItem = state.items[1].item as DailyRoutineItem.StandaloneExercise
        assertEquals(listOf(15, 15, 12, 0), bikeItem.targetSpec!!.perSetValues)
        assertEquals("EX: Air Bike (15•15•12•0 cal)", formatDailyRoutineItemChipLabel(bikeItem))

        // Setting all sets to 0 invalidates save with inline guidance
        state.updateExercisePerSetValue(bikeUid, 0, 0)
        state.updateExercisePerSetValue(bikeUid, 1, 0)
        state.updateExercisePerSetValue(bikeUid, 2, 0)
        assertTrue(state.hasInvalidTargets)
        assertFalse(state.canSave)
        assertEquals(DAILY_ROUTINE_ALL_ZERO_TARGET_ERROR, state.validationErrorMessage)

        // Clearing targets restores unset saveable state
        state.clearExerciseTargets(bikeUid)
        bikeItem = state.items[1].item as DailyRoutineItem.StandaloneExercise
        assertFalse(bikeItem.hasConfiguredTarget)
        assertTrue(state.canSave)

        // BlockRef per-routine target configuration + shared sets resize
        state.enableBlockTargets(blockUid, mapOf(3L to Exercise(3L, "Clean", ExerciseCategory.BARBELL, MetricType.WEIGHT)))
        state.updateBlockSetsCount(blockUid, 5)
        state.updateBlockExerciseTargetMode(blockUid, 3L, "Clean", TargetMode.PER_SET)
        state.applyBlockExercisePattern(blockUid, 3L, "Clean", ExerciseSetPattern.ALTERNATE_ZEROS)
        val blockItem = state.items[0].item as DailyRoutineItem.BlockRef
        assertTrue(blockItem.hasConfiguredTargets)
        assertEquals(5, blockItem.targetSetsCount)
        assertEquals(listOf(8, 0, 8, 0, 8), blockItem.exerciseTargets[3L]!!.perSetValues)

        state.clearBlockTargets(blockUid)
        assertFalse((state.items[0].item as DailyRoutineItem.BlockRef).hasConfiguredTargets)
    }

    @Test
    fun `formatLibraryTabContentDescription includes unsaved draft indicator and DailyRoutineItem round-trips via draft snapshot`() {
        assertEquals(
            "Routines, 3 items, Tab 1 of 5, unsaved draft",
            formatLibraryTabContentDescription(0, 3, hasDraft = true)
        )
        assertEquals(
            "Complexes, 2 items, Tab 2 of 5, unsaved draft",
            formatLibraryTabContentDescription(1, 2, hasDraft = true)
        )
        assertEquals(
            "Exercises, 36 items, Tab 3 of 5, unsaved draft",
            formatLibraryTabContentDescription(2, 36, hasDraft = true)
        )
        assertEquals(
            "Isometrics, 34 items, Tab 4 of 5",
            formatLibraryTabContentDescription(3, 34, hasDraft = false)
        )

        val blockTarget = RoutineExerciseTargetSpec(
            metric = ExerciseTargetMetric.REPS,
            mode = TargetMode.PER_SET,
            fixedValue = 2,
            perSetValues = listOf(2, 2, 0, 1)
        )
        val originalBlockItem = DailyRoutineItem.BlockRef(
            blockId = cleanBlock.id,
            blockTitle = cleanBlock.title,
            resolvedBlock = cleanBlock,
            targetSetsCount = 4,
            exerciseTargets = mapOf(3L to blockTarget),
            exerciseTargetsByName = mapOf("clean" to blockTarget)
        )
        val restoredBlock = originalBlockItem.toActiveSnapshot().toDailyRoutineItem(
            availableBlocks = listOf(cleanBlock, snatchBlock),
            exercises = listOf(backSquat, pullUps)
        ) as DailyRoutineItem.BlockRef
        assertEquals(cleanBlock.id, restoredBlock.blockId)
        assertEquals(cleanBlock, restoredBlock.resolvedBlock)
        assertEquals(4, restoredBlock.targetSetsCount)
        assertEquals(blockTarget, restoredBlock.exerciseTargets[3L])

        val exTarget = RoutineExerciseTargetSpec(
            metric = ExerciseTargetMetric.REPS,
            mode = TargetMode.FIXED,
            fixedValue = 8,
            perSetValues = listOf(8, 8, 8, 8)
        )
        val originalExItem = DailyRoutineItem.StandaloneExercise(
            exerciseId = backSquat.id,
            exerciseName = backSquat.name,
            note = "RPE 8",
            defaultTrackedPrs = listOf(TrackedPrSlot(backSquat.id, backSquat.name, 5)),
            resolvedExercise = backSquat,
            targetSetsCount = 4,
            targetSpec = exTarget
        )
        val restoredEx = originalExItem.toActiveSnapshot().toDailyRoutineItem(
            availableBlocks = listOf(cleanBlock),
            exercises = listOf(backSquat, pullUps)
        ) as DailyRoutineItem.StandaloneExercise
        assertEquals(backSquat.id, restoredEx.exerciseId)
        assertEquals(backSquat, restoredEx.resolvedExercise)
        assertEquals("RPE 8", restoredEx.note)
        assertEquals(exTarget, restoredEx.targetSpec)
    }

    @Test
    fun `legacy name-only routine references round-trip unchanged so untouched edit is not dirty`() {
        val legacyRoutine = DailyRoutine(
            id = 77L,
            title = "Legacy Routine",
            notes = "",
            items = listOf(
                DailyRoutineItem.BlockRef(blockId = 0L, blockTitle = "  monday clean session "),
                DailyRoutineItem.StandaloneExercise(exerciseId = 0L, exerciseName = "back squat")
            )
        )
        val seed = RoutineDraftSnapshot.fromDailyRoutine(legacyRoutine)

        val composerItems = seed.items.map {
            it.toDailyRoutineItem(availableBlocks = listOf(cleanBlock), exercises = listOf(backSquat))
        }
        val restoredBlock = composerItems[0] as DailyRoutineItem.BlockRef
        val restoredEx = composerItems[1] as DailyRoutineItem.StandaloneExercise
        assertEquals(cleanBlock, restoredBlock.resolvedBlock)
        assertEquals(backSquat, restoredEx.resolvedExercise)

        val reopened = seed.copy(items = composerItems.map { it.toActiveSnapshot() })
        assertEquals(seed.originalItems, reopened.items)
        assertFalse(reopened.hasUnsavedChanges())
    }

    @Test
    fun `DailyRoutineComposerState supports alternatives reorder promote undo validation and chip badge formatting`() {
        val frontSquat = Exercise(5L, "Front Squat", ExerciseCategory.BARBELL, MetricType.WEIGHT, "kg", true)
        val airBike = Exercise(6L, "Air Bike", ExerciseCategory.MACHINE, MetricType.CALORIES, "cal", false)
        val state = DailyRoutineComposerState()
        state.title = "Lower + Alternatives"
        state.addExercise(backSquat)
        val uid = state.items.single().uid
        state.enableExerciseTargets(uid)

        // Add 2 alternatives (1 dedup duplicate skipped)
        val added = state.addAlternativesToItem(
            uid,
            listOf(
                DailyRoutineAlternative.StandaloneExercise(frontSquat.id, frontSquat.name, resolvedExercise = frontSquat),
                DailyRoutineAlternative.StandaloneExercise(backSquat.id, backSquat.name, resolvedExercise = backSquat), // primary dup
                DailyRoutineAlternative.BlockRef(snatchBlock.id, snatchBlock.title, resolvedBlock = snatchBlock)
            )
        )
        assertEquals(2, added)
        assertEquals("EX: Back Squat (4×8 reps) · +2 alts", formatDailyRoutineItemChipLabel(state.items.single().item))

        // Move second alternative up -> BlockRef is now at index 0
        assertTrue(state.moveAlternativeUp(uid, 1))
        assertTrue(state.items.single().item.alternatives[0] is DailyRoutineAlternative.BlockRef)
        assertTrue(state.moveAlternativeDown(uid, 0))
        assertTrue(state.items.single().item.alternatives[0] is DailyRoutineAlternative.StandaloneExercise)

        // Configure custom all-zero target on alternative -> invalidates save with DAILY_ROUTINE_ALL_ZERO_TARGET_ERROR
        state.enableAltExerciseTargets(uid, 0)
        state.updateAltExerciseTargetMode(uid, 0, TargetMode.PER_SET)
        for (i in 0 until 4) {
            state.updateAltExercisePerSetValue(uid, 0, i, 0)
        }
        assertTrue(state.hasInvalidTargets)
        assertFalse(state.canSave)
        assertEquals(DAILY_ROUTINE_ALL_ZERO_TARGET_ERROR, state.validationErrorMessage)

        // Clear alternative targets -> restores valid state and reverts to inheriting primary target
        val clearedSnapshot = state.clearAltTargetsWithSnapshot(uid, 0)
        assertNotNull(clearedSnapshot)
        assertTrue(state.canSave)

        // Promote compatible Front Squat alternative -> materializes inherited target onto new primary and rotates Back Squat into alt 0
        val beforePromote = state.promoteAlternativeToPrimaryWithSnapshot(uid, 0)!!
        val promotedItem = state.items.single().item as DailyRoutineItem.StandaloneExercise
        assertEquals("Front Squat", promotedItem.exerciseName)
        assertEquals(8, promotedItem.targetSpec!!.fixedValue)
        assertEquals("Back Squat", (promotedItem.alternatives[0] as DailyRoutineAlternative.StandaloneExercise).exerciseName)

        // Undo promote via snapshot restore
        state.restoreItemPayload(beforePromote)
        assertEquals("Back Squat", (state.items.single().item as DailyRoutineItem.StandaloneExercise).exerciseName)

        // Remove an alternative and check +1 alt chip label
        val removedSnap = state.removeAlternativeWithSnapshot(uid, 1)!!
        assertEquals(1, state.items.single().item.alternatives.size)
        assertEquals("EX: Back Squat (4×8 reps) · +1 alt", formatDailyRoutineItemChipLabel(state.items.single().item))

        state.restoreItemPayload(removedSnap)
        assertEquals(2, state.items.single().item.alternatives.size)

        // Verify unused airBike ref compiles cleanly
        assertEquals("Air Bike", airBike.name)
    }
}
