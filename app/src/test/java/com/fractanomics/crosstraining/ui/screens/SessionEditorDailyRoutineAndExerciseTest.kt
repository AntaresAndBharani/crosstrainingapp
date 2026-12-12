package com.fractanomics.crosstraining.ui.screens

import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.BlockSet
import com.fractanomics.crosstraining.data.model.BlockWithSets
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.data.model.RepMax
import com.fractanomics.crosstraining.data.model.Session
import com.fractanomics.crosstraining.data.model.SessionBlock
import com.fractanomics.crosstraining.data.model.SessionWithBlocks
import com.fractanomics.crosstraining.ui.BlockDraft
import com.fractanomics.crosstraining.ui.SetDraft
import com.fractanomics.crosstraining.ui.trimmed
import com.fractanomics.crosstraining.util.AvailableBlock
import com.fractanomics.crosstraining.util.AvailableBlockCodec
import com.fractanomics.crosstraining.util.AvailableBlockExercise
import com.fractanomics.crosstraining.util.DailyRoutine
import com.fractanomics.crosstraining.util.DailyRoutineAlternative
import com.fractanomics.crosstraining.util.DailyRoutineCodec
import com.fractanomics.crosstraining.util.DailyRoutineItem
import com.fractanomics.crosstraining.util.ExerciseTargetMetric
import com.fractanomics.crosstraining.util.RoutineExerciseTargetSpec
import com.fractanomics.crosstraining.util.RoutineTargetCodec
import com.fractanomics.crosstraining.util.STANDALONE_EXERCISE_SESSION_FORMAT
import com.fractanomics.crosstraining.util.TargetMode
import com.fractanomics.crosstraining.util.TrackedPrSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SessionEditorDailyRoutineAndExerciseTest {

    private val backSquat = Exercise(
        id = 1L,
        name = "Back Squat",
        category = ExerciseCategory.BARBELL,
        metricType = MetricType.WEIGHT,
        unit = "kg",
        tracksRepMax = true
    )
    private val rdl = Exercise(
        id = 2L,
        name = "Romanian Deadlift",
        category = ExerciseCategory.BARBELL,
        metricType = MetricType.WEIGHT,
        unit = "kg",
        tracksRepMax = true
    )
    private val hipThrust = Exercise(
        id = 3L,
        name = "Barbell Hip Thrust",
        category = ExerciseCategory.ACCESSORY,
        metricType = MetricType.WEIGHT,
        unit = "kg",
        tracksRepMax = true
    )
    private val exercises = listOf(backSquat, rdl, hipThrust)

    private val squatBlock = AvailableBlock(
        id = 10L,
        title = "Squat Wave",
        instructions = "3x5 @ RPE 8",
        exercises = listOf(AvailableBlockExercise(1L, "Back Squat", true)),
        trackedPrs = listOf(TrackedPrSlot(1L, "Back Squat", 5))
    )

    @Test
    fun `expandDailyRoutineForSession expands mixed BlockRef and StandaloneExercise with unified prefill and 4 empty tiles`() {
        val priorDate = LocalDate.of(2026, 11, 10)
        // History has Back Squat inside a block AND RDL logged as a standalone exercise,
        // while Barbell Hip Thrust has never been logged yet.
        val priorSession = SessionWithBlocks(
            session = Session(id = 5L, cycleId = 1L, date = priorDate, title = "Lower Day"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(
                        id = 51L,
                        sessionId = 5L,
                        position = 0,
                        name = "Back Squat",
                        kind = BlockKind.STRENGTH,
                        mainExerciseId = 1L,
                        routineId = 10L,
                        subBlock = "Squat Wave"
                    ),
                    sets = listOf(
                        BlockSet(blockId = 51L, position = 0, reps = 5, weight = 100.0),
                        BlockSet(blockId = 51L, position = 1, reps = 5, weight = 105.0)
                    )
                ),
                BlockWithSets(
                    block = SessionBlock(
                        id = 52L,
                        sessionId = 5L,
                        position = 1,
                        name = "Romanian Deadlift",
                        kind = BlockKind.STRENGTH,
                        format = STANDALONE_EXERCISE_SESSION_FORMAT,
                        mainExerciseId = 2L
                    ),
                    sets = listOf(
                        BlockSet(blockId = 52L, position = 0, reps = 8, weight = 80.0),
                        BlockSet(blockId = 52L, position = 1, reps = 8, weight = 85.0),
                        BlockSet(blockId = 52L, position = 2, reps = 8, weight = 85.0)
                    )
                )
            )
        )

        val routine = DailyRoutine(
            id = 50L,
            title = "Lower Day",
            notes = "",
            items = listOf(
                DailyRoutineItem.BlockRef(10L, "Squat Wave", squatBlock),
                DailyRoutineItem.StandaloneExercise(2L, "Romanian Deadlift", note = "3s eccentric"),
                // Deleted block ref (unresolvable) should be safely skipped
                DailyRoutineItem.BlockRef(999L, "Deleted Block", resolvedBlock = null),
                DailyRoutineItem.StandaloneExercise(3L, "Barbell Hip Thrust", note = "")
            )
        )

        val expanded = expandDailyRoutineForSession(
            routine = routine,
            availableBlocks = listOf(squatBlock),
            sessions = listOf(priorSession),
            exercises = exercises,
            repMaxes = listOf(
                RepMax(id = 1L, exerciseId = 2L, reps = 8, weight = 85.0, date = priorDate, sessionId = 5L)
            ),
            weightUnit = "kg"
        )

        assertEquals(3, expanded.size)

        // Item 0: Block
        assertEquals(SessionItemKind.BLOCK, expanded[0].itemKind)
        assertEquals("Squat Wave", expanded[0].block.title)
        assertEquals(listOf("100", "105"), expanded[0].exerciseSections[0].weights.toList())
        assertTrue(expanded[0].exerciseSections[0].lastSessionDateLabel!!.startsWith("Pre-filled from last in Lower Day ("))

        // Item 1: Standalone RDL (pre-filled + inherited 8RM from prior RM + Routine Note preserved)
        assertEquals(SessionItemKind.EXERCISE, expanded[1].itemKind)
        assertEquals("3s eccentric", expanded[1].block.instructions)
        assertEquals(listOf("80", "85", "85"), expanded[1].exerciseSections[0].weights.toList())
        assertTrue(expanded[1].exerciseSections[0].lastSessionDateLabel!!.startsWith("Pre-filled from last in Lower Day ("))
        assertEquals(listOf(TrackedPrSlot(2L, "Romanian Deadlift", 8)), expanded[1].trackedPrSlots.toList())

        // Item 2: Unlogged Standalone Hip Thrust -> 4 empty tiles + "First time in this routine" subtitle
        assertEquals(SessionItemKind.EXERCISE, expanded[2].itemKind)
        assertEquals(listOf("", "", "", ""), expanded[2].exerciseSections[0].weights.toList())
        assertEquals("First time in this routine — enter set weights", expanded[2].exerciseSections[0].lastSessionDateLabel)
    }

    @Test
    fun `standalone exercise live PR auto-sync emits STANDALONE_EXERCISE draft with null routineId`() {
        val state = buildLoadedStandaloneExerciseState(
            exercise = rdl,
            note = "Paused at shin",
            defaultTrackedPrs = listOf(TrackedPrSlot(2L, "Romanian Deadlift", 5)),
            sessions = emptyList(),
            repMaxes = listOf(
                RepMax(id = 1L, exerciseId = 2L, reps = 5, weight = 90.0, date = LocalDate.of(2026, 11, 1), sessionId = 1L)
            ),
            weightUnit = "kg"
        )

        assertEquals(SessionItemKind.EXERCISE, state.itemKind)
        assertNull(state.inheritedTrackedPrSlotsForParent(exercises))

        val exState = state.exerciseSections.single()
        state.updateSetWeight(exState, setIndex = 0, rawValue = "95")

        val chips = state.evaluatePrChips(
            exercises = exercises,
            repMaxes = listOf(
                RepMax(id = 1L, exerciseId = 2L, reps = 5, weight = 90.0, date = LocalDate.of(2026, 11, 1), sessionId = 1L)
            )
        )
        assertEquals(1, chips.size)
        assertTrue(chips.single().second.isNewPr)
        assertEquals(95.0, chips.single().second.candidateWeight, 0.001)

        val drafts = state.toBlockDrafts(exercises, emptyList())
        assertEquals(1, drafts.size)
        val draft = drafts.single()
        assertEquals(STANDALONE_EXERCISE_SESSION_FORMAT, draft.format)
        assertNull(draft.routineId)
        assertEquals("", draft.subBlock)
        assertEquals("Paused at shin", draft.description)
        assertEquals(2L, draft.existingExerciseId)
        assertEquals(listOf(95.0), draft.sets.mapNotNull { it.weight })
        assertEquals(1, draft.newRepMaxes.size)
        assertEquals(95.0, draft.newRepMaxes.single().weight, 0.001)
    }

    @Test
    fun `edit session hydrates STANDALONE_EXERCISE into SimplifiedExerciseLogCard state`() {
        val date = LocalDate.of(2026, 11, 15)
        val session = SessionWithBlocks(
            session = Session(id = 33L, cycleId = 1L, date = date, title = "Lower Day"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(
                        id = 301L,
                        sessionId = 33L,
                        position = 0,
                        name = "Romanian Deadlift",
                        kind = BlockKind.STRENGTH,
                        format = STANDALONE_EXERCISE_SESSION_FORMAT,
                        mainExerciseId = 2L,
                        routineId = null,
                        description = "Tempo 3010",
                        subBlock = ""
                    ),
                    sets = listOf(
                        BlockSet(blockId = 301L, position = 0, reps = 8, weight = 87.5),
                        BlockSet(blockId = 301L, position = 1, reps = 8, weight = 87.5)
                    )
                )
            )
        )
        val sessionRm = RepMax(id = 88L, exerciseId = 2L, reps = 8, weight = 87.5, date = date, sessionId = 33L, blockId = 301L)

        val hydrated = AvailableBlockCodec.hydrateSessionBlocksForEditor(
            session = session,
            availableBlocks = listOf(squatBlock),
            exercises = exercises,
            sessionRepMaxes = listOf(sessionRm)
        )

        assertTrue(hydrated.residualLegacyBlocks.isEmpty())
        assertEquals(1, hydrated.simplifiedBlocks.size)
        assertTrue(hydrated.simplifiedBlocks.single().isStandaloneExercise)

        val cardState = buildHydratedBlockState(hydrated.simplifiedBlocks.single(), exercises, editingSessionId = 33L)
        assertEquals(SessionItemKind.EXERCISE, cardState.itemKind)
        assertNull(cardState.exerciseSections.single().lastSessionDateLabel)
        assertEquals("Tempo 3010", cardState.block.instructions)
        assertEquals(listOf(87.5.trimmed(), 87.5.trimmed()), cardState.exerciseSections.single().weights.toList())
    }

    @Test
    fun `hasStructuralDiffFromRoutine stays false when unchanged and flips true on add remove reorder or custom block`() {
        val routine = DailyRoutine(
            id = 50L,
            title = "Lower Day",
            notes = "",
            items = listOf(
                DailyRoutineItem.BlockRef(10L, "Squat Wave", squatBlock),
                DailyRoutineItem.StandaloneExercise(2L, "Romanian Deadlift", note = "3s eccentric")
            )
        )
        val initialSig = DailyRoutineCodec.routineItemsSignature(routine.items)
        val states = expandDailyRoutineForSession(
            routine = routine,
            availableBlocks = listOf(squatBlock),
            sessions = emptyList(),
            exercises = exercises,
            repMaxes = emptyList(),
            weightUnit = "kg"
        ).toMutableList()

        // Unchanged structure
        assertFalse(hasStructuralDiffFromRoutine(initialSig, states))
        assertNotNull(deriveRoutineItemsFromSessionStates(states))

        // Weight edits alone do NOT trigger structural diff
        states[1].updateSetWeight(states[1].exerciseSections.single(), 0, "100")
        assertFalse(hasStructuralDiffFromRoutine(initialSig, states))

        // Adding a standalone exercise triggers structural diff
        states.add(
            buildLoadedStandaloneExerciseState(
                exercise = hipThrust,
                note = "Pause at top",
                sessions = emptyList(),
                repMaxes = emptyList()
            )
        )
        assertTrue(hasStructuralDiffFromRoutine(initialSig, states))
        val derived = deriveRoutineItemsFromSessionStates(states)!!
        assertEquals(3, derived.size)
        assertEquals("Barbell Hip Thrust", (derived[2] as DailyRoutineItem.StandaloneExercise).exerciseName)

        // Adding an unsaved custom block (id == 0L) marks structural diff and returns null template derivation
        states.add(
            buildCustomAvailableBlockState(
                AvailableBlock(0L, "Ad-hoc", "", listOf(AvailableBlockExercise(1L, "Back Squat", true)), emptyList())
            )
        )
        assertNull(deriveRoutineItemsFromSessionStates(states))
        assertTrue(hasStructuralDiffFromRoutine(initialSig, states))
    }

    @Test
    fun `expandDailyRoutineForSession pre-fills targets omits 0 Skip preserves weights rounds metric switch cache and Edit hydration`() {
        val airBike = Exercise(
            id = 4L,
            name = "Air Bike",
            category = ExerciseCategory.MACHINE,
            metricType = MetricType.CALORIES,
            unit = "cal",
            tracksRepMax = false
        )
        val pullUps = Exercise(
            id = 5L,
            name = "Pull-ups",
            category = ExerciseCategory.GYMNASTICS,
            metricType = MetricType.REPS,
            unit = "reps",
            tracksRepMax = false
        )
        val allEx = exercises + airBike + pullUps
        val priorDate = LocalDate.of(2026, 11, 12)
        val priorSession = SessionWithBlocks(
            session = Session(id = 9L, cycleId = 1L, date = priorDate, title = "Engine + Strength"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(
                        id = 91L,
                        sessionId = 9L,
                        position = 0,
                        name = "Back Squat",
                        mainExerciseId = 1L,
                        routineId = 10L,
                        subBlock = "Squat Wave"
                    ),
                    sets = listOf(
                        BlockSet(blockId = 91L, position = 0, reps = 8, weight = 90.0),
                        BlockSet(blockId = 91L, position = 1, reps = 8, weight = 95.0)
                    )
                )
            )
        )

        val routine = DailyRoutine(
            id = 70L,
            title = "Engine + Strength",
            notes = "",
            items = listOf(
                DailyRoutineItem.BlockRef(
                    blockId = squatBlock.id,
                    blockTitle = squatBlock.title,
                    resolvedBlock = squatBlock,
                    targetSetsCount = 3,
                    exerciseTargets = mapOf(
                        backSquat.id to RoutineExerciseTargetSpec(
                            metric = ExerciseTargetMetric.REPS,
                            mode = TargetMode.FIXED,
                            fixedValue = 8,
                            perSetValues = listOf(8, 8, 8)
                        )
                    )
                ),
                DailyRoutineItem.StandaloneExercise(
                    exerciseId = airBike.id,
                    exerciseName = airBike.name,
                    note = "Sprint",
                    resolvedExercise = airBike,
                    targetSetsCount = 4,
                    targetSpec = RoutineExerciseTargetSpec(
                        metric = ExerciseTargetMetric.CALORIES,
                        mode = TargetMode.PER_SET,
                        fixedValue = 15,
                        perSetValues = listOf(15, 15, 0, 12)
                    )
                ),
                DailyRoutineItem.StandaloneExercise(
                    exerciseId = pullUps.id,
                    exerciseName = pullUps.name,
                    note = "Bodyweight",
                    resolvedExercise = pullUps,
                    targetSetsCount = 3,
                    targetSpec = RoutineExerciseTargetSpec(
                        metric = ExerciseTargetMetric.REPS,
                        mode = TargetMode.FIXED,
                        fixedValue = 10,
                        perSetValues = listOf(10, 10, 10)
                    )
                )
            )
        )

        val expanded = expandDailyRoutineForSession(
            routine = routine,
            availableBlocks = listOf(squatBlock),
            sessions = listOf(priorSession),
            exercises = allEx,
            repMaxes = emptyList(),
            weightUnit = "kg"
        )
        assertEquals(3, expanded.size)

        // BlockRef: target reps (8, 8, 8) + historical weights (90, 95, "")
        val squatSection = expanded[0].exerciseSections.single()
        assertEquals(ExerciseTargetMetric.REPS, squatSection.activeMetric)
        assertEquals(listOf("8", "8", "8"), squatSection.repsInputs.toList())
        assertEquals(listOf("90", "95", ""), squatSection.weights.toList())

        // Air Bike: 0 (Skip) on round 3 omitted -> 3 active tiles with groupIndices [1, 2, 4]
        val bikeState = expanded[1]
        val bikeSection = bikeState.exerciseSections.single()
        assertEquals(ExerciseTargetMetric.CALORIES, bikeSection.activeMetric)
        assertEquals(listOf("15", "15", "12"), bikeSection.metricInputs.toList())
        assertEquals(listOf(1, 2, 4), bikeSection.groupIndices.toList())

        // Switch Air Bike to Time, type 45, switch back to Calories -> cached [15, 15, 12] restored!
        bikeState.switchExerciseMetric(bikeSection, ExerciseTargetMetric.TIME_SECONDS)
        bikeState.updateSetMetricValue(bikeSection, 0, "45")
        assertEquals(listOf("45", "", ""), bikeSection.metricInputs.toList())
        bikeState.switchExerciseMetric(bikeSection, ExerciseTargetMetric.CALORIES)
        assertEquals(listOf("15", "15", "12"), bikeSection.metricInputs.toList())

        val bikeDraft = bikeState.toBlockDrafts(allEx, emptyList()).single()
        assertEquals("[log_metric=CALORIES]", bikeDraft.notes)
        assertEquals(listOf(15.0, 15.0, 12.0), bikeDraft.sets.map { it.metricValue })
        assertEquals(listOf(1, 2, 4), bikeDraft.sets.map { it.groupIndex })

        // Pull-ups bodyweight rep-only save (no weight -> no PRs, reps = 10, 10, 10)
        val pullUpDraft = expanded[2].toBlockDrafts(allEx, emptyList()).single()
        assertEquals("[log_metric=REPS]", pullUpDraft.notes)
        assertEquals(listOf(10, 10, 10), pullUpDraft.sets.map { it.reps })
        assertTrue(pullUpDraft.sets.all { it.weight == null })
        assertTrue(pullUpDraft.newRepMaxes.isEmpty())

        // deriveRoutineItemsFromSessionStates preserves configured targets on surviving items
        val derived = deriveRoutineItemsFromSessionStates(expanded)!!
        val derivedBike = derived[1] as DailyRoutineItem.StandaloneExercise
        assertTrue(derivedBike.hasConfiguredTarget)
        assertEquals(listOf(15, 15, 0, 12), derivedBike.targetSpec!!.perSetValues)
    }

    @Test
    fun `expandDailyRoutineForSession starts blank or target-only on first routine run without leaking other routines`() {
        val rdl = Exercise(2L, "Romanian Deadlift", ExerciseCategory.BARBELL, MetricType.WEIGHT, "kg", true)
        val squatBlock = AvailableBlock(
            id = 10L,
            title = "Squat Wave",
            instructions = "",
            exercises = listOf(AvailableBlockExercise(backSquat.id, backSquat.name, true)),
            trackedPrs = emptyList()
        )
        val otherRoutineSession = SessionWithBlocks(
            session = Session(id = 1L, cycleId = 1L, date = LocalDate.of(2026, 12, 1), title = "Heavy Friday", dailyRoutineId = 888L),
            blocks = listOf(
                BlockWithSets(
                    SessionBlock(id = 11L, sessionId = 1L, position = 0, name = "Back Squat", mainExerciseId = backSquat.id, routineId = 10L, subBlock = "Squat Wave", dailyRoutineId = 888L),
                    listOf(
                        BlockSet(blockId = 11L, position = 0, reps = 5, weight = 140.0),
                        BlockSet(blockId = 11L, position = 1, reps = 5, weight = 145.0)
                    )
                ),
                BlockWithSets(
                    SessionBlock(id = 12L, sessionId = 1L, position = 1, name = "Romanian Deadlift", format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = rdl.id, dailyRoutineId = 888L),
                    listOf(BlockSet(blockId = 12L, position = 0, reps = 8, weight = 120.0))
                )
            )
        )
        val customSession = SessionWithBlocks(
            session = Session(id = 2L, cycleId = 1L, date = LocalDate.of(2026, 12, 2), title = "Custom Workout"),
            blocks = listOf(
                BlockWithSets(
                    SessionBlock(id = 21L, sessionId = 2L, position = 0, name = "Romanian Deadlift", format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = rdl.id),
                    listOf(BlockSet(blockId = 21L, position = 0, reps = 6, weight = 130.0))
                )
            )
        )

        val firstTimeRoutine = DailyRoutine(
            id = 900L,
            title = "Monday Fresh",
            notes = "",
            items = listOf(
                DailyRoutineItem.BlockRef(
                    blockId = squatBlock.id,
                    blockTitle = squatBlock.title,
                    resolvedBlock = squatBlock,
                    targetSetsCount = 3,
                    exerciseTargets = mapOf(
                        backSquat.id to RoutineExerciseTargetSpec(ExerciseTargetMetric.REPS, TargetMode.FIXED, 5, listOf(5, 5, 5))
                    )
                ),
                DailyRoutineItem.StandaloneExercise(rdl.id, rdl.name, note = "Slow", resolvedExercise = rdl)
            )
        )

        val expanded = expandDailyRoutineForSession(
            routine = firstTimeRoutine,
            availableBlocks = listOf(squatBlock),
            sessions = listOf(otherRoutineSession, customSession),
            exercises = listOf(backSquat, rdl),
            repMaxes = listOf(RepMax(id = 1L, exerciseId = backSquat.id, reps = 5, weight = 145.0, date = LocalDate.of(2026, 12, 1), sessionId = 1L)),
            weightUnit = "kg"
        )
        assertEquals(2, expanded.size)
        // Targets stay [5, 5, 5], weights stay blank, zero cross-routine leakage
        assertFalse(expanded[0].hasPreFilledHistory)
        assertEquals(listOf("5", "5", "5"), expanded[0].exerciseSections[0].repsInputs.toList())
        assertEquals(listOf("", "", ""), expanded[0].exerciseSections[0].weights.toList())
        assertTrue(expanded[0].exerciseSections[0].lastSessionDateLabel!!.startsWith("First time in this routine"))

        assertFalse(expanded[1].hasPreFilledHistory)
        assertEquals(listOf("", "", "", ""), expanded[1].exerciseSections[0].weights.toList())
        assertTrue(expanded[1].exerciseSections[0].lastSessionDateLabel!!.startsWith("First time in this routine"))
        assertEquals(900L, expanded[0].sourceDailyRoutineId)
        assertEquals(900L, expanded[1].sourceDailyRoutineId)
    }

    @Test
    fun `expandDailyRoutineForSession pairs duplicate slots independently from prior same-routine session`() {
        val complex = AvailableBlock(
            id = 20L,
            title = "Front Squat Wave",
            instructions = "",
            exercises = listOf(AvailableBlockExercise(backSquat.id, backSquat.name, true)),
            trackedPrs = emptyList()
        )
        val routine = DailyRoutine(
            id = 910L,
            title = "Double Squat Day",
            notes = "",
            items = listOf(
                DailyRoutineItem.BlockRef(complex.id, complex.title, complex),
                DailyRoutineItem.BlockRef(complex.id, complex.title, complex),
                DailyRoutineItem.StandaloneExercise(backSquat.id, backSquat.name, "Heavy", emptyList(), backSquat),
                DailyRoutineItem.StandaloneExercise(backSquat.id, backSquat.name, "Backoff", emptyList(), backSquat)
            )
        )
        val priorSameRoutine = SessionWithBlocks(
            session = Session(id = 30L, cycleId = 1L, date = LocalDate.of(2026, 12, 3), title = "Double Squat Day", dailyRoutineId = 910L),
            blocks = listOf(
                BlockWithSets(
                    SessionBlock(id = 301L, sessionId = 30L, position = 0, name = "Back Squat", mainExerciseId = backSquat.id, routineId = complex.id, subBlock = complex.title, dailyRoutineId = 910L),
                    listOf(BlockSet(blockId = 301L, position = 0, reps = 3, weight = 120.0))
                ),
                BlockWithSets(
                    SessionBlock(id = 302L, sessionId = 30L, position = 1, name = "Back Squat", mainExerciseId = backSquat.id, routineId = complex.id, subBlock = complex.title, dailyRoutineId = 910L),
                    listOf(BlockSet(blockId = 302L, position = 0, reps = 3, weight = 95.0))
                ),
                BlockWithSets(
                    SessionBlock(id = 303L, sessionId = 30L, position = 2, name = "Back Squat", format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = backSquat.id, dailyRoutineId = 910L),
                    listOf(BlockSet(blockId = 303L, position = 0, reps = 5, weight = 130.0))
                ),
                BlockWithSets(
                    SessionBlock(id = 304L, sessionId = 30L, position = 3, name = "Back Squat", format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = backSquat.id, dailyRoutineId = 910L),
                    listOf(BlockSet(blockId = 304L, position = 0, reps = 10, weight = 80.0))
                )
            )
        )

        val expanded = expandDailyRoutineForSession(
            routine = routine,
            availableBlocks = listOf(complex),
            sessions = listOf(priorSameRoutine),
            exercises = listOf(backSquat),
            repMaxes = emptyList(),
            weightUnit = "kg"
        )
        assertEquals(4, expanded.size)
        assertEquals(listOf("120"), expanded[0].exerciseSections[0].weights.toList())
        assertEquals(listOf("95"), expanded[1].exerciseSections[0].weights.toList())
        assertEquals(listOf("130"), expanded[2].exerciseSections[0].weights.toList())
        assertEquals(listOf("80"), expanded[3].exerciseSections[0].weights.toList())
    }

    @Test
    fun `ad-hoc Add Exercise pre-fills standalone only without leaking complex sets`() {
        val complexOnlyHistory = SessionWithBlocks(
            session = Session(id = 40L, cycleId = 1L, date = LocalDate.of(2026, 12, 4), title = "Heavy Complex Day"),
            blocks = listOf(
                BlockWithSets(
                    SessionBlock(id = 401L, sessionId = 40L, position = 0, name = "Back Squat", kind = BlockKind.COMPLEX, format = "", mainExerciseId = backSquat.id, routineId = 99L, subBlock = "Squat Wave"),
                    listOf(BlockSet(blockId = 401L, position = 0, reps = 3, weight = 160.0))
                )
            )
        )
        val noLeak = buildLoadedStandaloneExerciseState(
            exercise = backSquat,
            sessions = listOf(complexOnlyHistory),
            repMaxes = emptyList(),
            weightUnit = "kg",
            routineFilter = null
        )
        assertFalse(noLeak.hasPreFilledHistory)
        assertEquals(listOf("", "", "", ""), noLeak.exerciseSections[0].weights.toList())

        val standaloneHistory = SessionWithBlocks(
            session = Session(id = 41L, cycleId = 1L, date = LocalDate.of(2026, 12, 3), title = "Open Gym"),
            blocks = listOf(
                BlockWithSets(
                    SessionBlock(id = 411L, sessionId = 41L, position = 0, name = "Back Squat", kind = BlockKind.STRENGTH, format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = backSquat.id),
                    listOf(BlockSet(blockId = 411L, position = 0, reps = 5, weight = 110.0))
                )
            )
        )
        val matchedStandalone = buildLoadedStandaloneExerciseState(
            exercise = backSquat,
            sessions = listOf(complexOnlyHistory, standaloneHistory),
            repMaxes = emptyList(),
            weightUnit = "kg",
            routineFilter = null
        )
        assertTrue(matchedStandalone.hasPreFilledHistory)
        assertEquals(listOf("110"), matchedStandalone.exerciseSections[0].weights.toList())
    }

    @Test
    fun `ad-hoc Add Complex pre-fills complex logs only without leaking standalone exercise sets`() {
        val complex = AvailableBlock(
            id = 55L,
            title = "Clean Pull + Hang Clean",
            instructions = "",
            exercises = listOf(AvailableBlockExercise(backSquat.id, backSquat.name, true)),
            trackedPrs = emptyList()
        )
        val standaloneOnlyHistory = SessionWithBlocks(
            session = Session(id = 50L, cycleId = 1L, date = LocalDate.of(2026, 12, 5), title = "Strength Day"),
            blocks = listOf(
                BlockWithSets(
                    SessionBlock(id = 501L, sessionId = 50L, position = 0, name = "Back Squat", kind = BlockKind.STRENGTH, format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = backSquat.id),
                    listOf(BlockSet(blockId = 501L, position = 0, reps = 5, weight = 175.0))
                )
            )
        )
        val complexNoLeak = buildLoadedAvailableBlockState(
            block = complex,
            sessions = listOf(standaloneOnlyHistory),
            exercises = listOf(backSquat),
            weightUnit = "kg",
            routineFilter = null
        )
        assertFalse(complexNoLeak.hasPreFilledHistory)
        assertEquals(listOf("", "", ""), complexNoLeak.exerciseSections[0].weights.toList())

        val complexHistory = SessionWithBlocks(
            session = Session(id = 51L, cycleId = 1L, date = LocalDate.of(2026, 12, 4), title = " Oly Day"),
            blocks = listOf(
                BlockWithSets(
                    SessionBlock(id = 511L, sessionId = 51L, position = 0, name = "Back Squat", kind = BlockKind.COMPLEX, format = "", mainExerciseId = backSquat.id, routineId = complex.id, subBlock = complex.title),
                    listOf(BlockSet(blockId = 511L, position = 0, reps = 2, weight = 90.0))
                )
            )
        )
        val complexMatched = buildLoadedAvailableBlockState(
            block = complex,
            sessions = listOf(standaloneOnlyHistory, complexHistory),
            exercises = listOf(backSquat),
            weightUnit = "kg",
            routineFilter = null
        )
        assertTrue(complexMatched.hasPreFilledHistory)
        assertEquals(listOf("90"), complexMatched.exerciseSections[0].weights.toList())
    }

    @Test
    fun `resolveAppendedSessionRoutineLink and reassignSessionDailyRoutine manage attribution non-destructively`() {
        val routineA = DailyRoutine(
            id = 601L,
            title = "Routine Alpha",
            notes = "",
            items = listOf(DailyRoutineItem.StandaloneExercise(backSquat.id, backSquat.name, "Heavy", emptyList(), backSquat))
        )
        val routineB = DailyRoutine(
            id = 602L,
            title = "Routine Beta",
            notes = "",
            items = listOf(DailyRoutineItem.StandaloneExercise(backSquat.id, backSquat.name, "Speed", emptyList(), backSquat))
        )
        val blocksA = expandDailyRoutineForSession(routineA, emptyList(), emptyList(), listOf(backSquat), emptyList(), "kg")
        val blocksB = expandDailyRoutineForSession(routineB, emptyList(), emptyList(), listOf(backSquat), emptyList(), "kg")

        blocksA[0].exerciseSections[0].weights[0] = "125"
        blocksB[0].exerciseSections[0].weights[0] = "85"

        // Single-routine session links to Routine B
        assertEquals(602L to "Routine Beta", resolveAppendedSessionRoutineLink(routineB, blocksB))

        // Appended multi-routine session clears session-level link while keeping per-block attribution
        val combined = blocksA + blocksB
        assertEquals(null to "", resolveAppendedSessionRoutineLink(routineB, combined))
        assertEquals(601L, blocksA[0].sourceDailyRoutineId)
        assertEquals(602L, blocksB[0].sourceDailyRoutineId)

        // Non-destructive re-attribution moves both blocks to Routine B while preserving entered weights
        assertEquals(602L to "Routine Beta", reassignSessionDailyRoutine(routineB, combined))
        assertEquals(602L, blocksA[0].sourceDailyRoutineId)
        assertEquals(602L, blocksB[0].sourceDailyRoutineId)
        assertEquals("125", blocksA[0].exerciseSections[0].weights[0])
        assertEquals("85", blocksB[0].exerciseSections[0].weights[0])

        // Unlinking clears all attributions while keeping entered weights intact
        assertEquals(null to "", reassignSessionDailyRoutine(null, combined))
        assertNull(blocksA[0].sourceDailyRoutineId)
        assertNull(blocksB[0].sourceDailyRoutineId)
        assertEquals("125", blocksA[0].exerciseSections[0].weights[0])
        assertEquals("85", blocksB[0].exerciseSections[0].weights[0])
    }

    @Test
    fun `targeted standalone exercise pre-fills actual reps fewer sets more sets and unlogged baseline`() {
        val target4x5 = RoutineExerciseTargetSpec(
            metric = ExerciseTargetMetric.REPS,
            mode = TargetMode.FIXED,
            fixedValue = 5,
            perSetValues = listOf(5, 5, 5, 5)
        )
        val routine = DailyRoutine(
            id = 710L,
            title = "Strength Monday",
            notes = "",
            items = listOf(
                DailyRoutineItem.StandaloneExercise(
                    exerciseId = backSquat.id,
                    exerciseName = backSquat.name,
                    resolvedExercise = backSquat,
                    targetSetsCount = 4,
                    targetSpec = target4x5
                )
            )
        )

        // 1. Established 4 sets with modified reps (5, 5, 4, 3 @ 100 kg)
        val diffRepsSession = SessionWithBlocks(
            session = Session(id = 71L, cycleId = 1L, date = LocalDate.of(2026, 12, 1), title = "Strength Monday", dailyRoutineId = 710L),
            blocks = listOf(
                BlockWithSets(
                    SessionBlock(id = 711L, sessionId = 71L, position = 0, name = "Back Squat", format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = backSquat.id, dailyRoutineId = 710L),
                    sets = listOf(5, 5, 4, 3).mapIndexed { idx, reps ->
                        BlockSet(blockId = 711L, position = idx, reps = reps, weight = 100.0)
                    }
                )
            )
        )
        val diffExpanded = expandDailyRoutineForSession(
            routine = routine,
            availableBlocks = emptyList(),
            sessions = listOf(diffRepsSession),
            exercises = exercises,
            repMaxes = emptyList(),
            weightUnit = "kg"
        ).single()
        val diffSec = diffExpanded.exerciseSections.single()
        assertEquals("Target: 4 sets · 5 reps / set", diffSec.targetBanner)
        assertTrue(diffSec.lastSessionDateLabel!!.startsWith("Pre-filled from last in Strength Monday ("))
        assertTrue(diffExpanded.hasPreFilledHistory)
        assertEquals(listOf("5", "5", "4", "3"), diffSec.repsInputs.toList())
        assertEquals(listOf("100", "100", "100", "100"), diffSec.weights.toList())

        // 2. Fewer sets (2 of 4 logged with weight; sets 3-4 were saved blank/uncompleted or deleted) -> 4 sets total
        val fewerSession = SessionWithBlocks(
            session = Session(id = 72L, cycleId = 1L, date = LocalDate.of(2026, 12, 2), title = "Strength Monday", dailyRoutineId = 710L),
            blocks = listOf(
                BlockWithSets(
                    SessionBlock(id = 721L, sessionId = 72L, position = 0, name = "Back Squat", format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = backSquat.id, dailyRoutineId = 710L),
                    sets = listOf(
                        BlockSet(blockId = 721L, position = 0, reps = 6, weight = 95.0),
                        BlockSet(blockId = 721L, position = 1, reps = 4, weight = 100.0),
                        BlockSet(blockId = 721L, position = 2, reps = 5, weight = null),
                        BlockSet(blockId = 721L, position = 3, reps = 5, weight = null)
                    )
                )
            )
        )
        val fewerSec = expandDailyRoutineForSession(
            routine = routine,
            availableBlocks = emptyList(),
            sessions = listOf(fewerSession),
            exercises = exercises,
            repMaxes = emptyList(),
            weightUnit = "kg"
        ).single().exerciseSections.single()
        assertEquals(listOf("6", "4", "5", "5"), fewerSec.repsInputs.toList())
        assertEquals(listOf("95", "100", "", ""), fewerSec.weights.toList())

        // 3. More sets (6 of 4) -> renders 4 routine sets, drops extra 2
        val moreSession = SessionWithBlocks(
            session = Session(id = 73L, cycleId = 1L, date = LocalDate.of(2026, 12, 3), title = "Strength Monday", dailyRoutineId = 710L),
            blocks = listOf(
                BlockWithSets(
                    SessionBlock(id = 731L, sessionId = 73L, position = 0, name = "Back Squat", format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = backSquat.id, dailyRoutineId = 710L),
                    sets = (0 until 6).map { idx ->
                        BlockSet(blockId = 731L, position = idx, reps = 3 + idx, weight = 80.0 + idx * 5.0)
                    }
                )
            )
        )
        val moreSec = expandDailyRoutineForSession(
            routine = routine,
            availableBlocks = emptyList(),
            sessions = listOf(moreSession),
            exercises = exercises,
            repMaxes = emptyList(),
            weightUnit = "kg"
        ).single().exerciseSections.single()
        assertEquals(listOf("3", "4", "5", "6"), moreSec.repsInputs.toList())
        assertEquals(listOf("80", "85", "90", "95"), moreSec.weights.toList())

        // 4. Completely unlogged weights (4x[5@null]) -> keeps First time subtitle, hasPreFilledHistory = false
        val emptyWeightedSession = SessionWithBlocks(
            session = Session(id = 74L, cycleId = 1L, date = LocalDate.of(2026, 12, 4), title = "Strength Monday", dailyRoutineId = 710L),
            blocks = listOf(
                BlockWithSets(
                    SessionBlock(id = 741L, sessionId = 74L, position = 0, name = "Back Squat", format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = backSquat.id, dailyRoutineId = 710L),
                    sets = (0 until 4).map { idx ->
                        BlockSet(blockId = 741L, position = idx, reps = 5, weight = null)
                    }
                )
            )
        )
        val unloggedExpanded = expandDailyRoutineForSession(
            routine = routine,
            availableBlocks = emptyList(),
            sessions = listOf(emptyWeightedSession),
            exercises = exercises,
            repMaxes = emptyList(),
            weightUnit = "kg"
        ).single()
        assertFalse(unloggedExpanded.hasPreFilledHistory)
        assertEquals("First time in this routine — enter set weights", unloggedExpanded.exerciseSections.single().lastSessionDateLabel)
    }

    @Test
    fun `targeted calories groupIndex pre-fill metric mismatch guard and explicit 1-rep display`() {
        val airBike = Exercise(4L, "Air Bike", ExerciseCategory.MACHINE, MetricType.CALORIES, "cal", false)
        val muscleUp = Exercise(5L, "Muscle-Up", ExerciseCategory.GYMNASTICS, MetricType.REPS, "reps", false)
        val allEx = exercises + airBike + muscleUp

        val routine = DailyRoutine(
            id = 720L,
            title = "Engine",
            notes = "",
            items = listOf(
                DailyRoutineItem.StandaloneExercise(
                    exerciseId = airBike.id,
                    exerciseName = airBike.name,
                    resolvedExercise = airBike,
                    targetSetsCount = 3,
                    targetSpec = RoutineExerciseTargetSpec(ExerciseTargetMetric.CALORIES, TargetMode.PER_SET, 15, listOf(15, 0, 12))
                ),
                DailyRoutineItem.StandaloneExercise(
                    exerciseId = backSquat.id,
                    exerciseName = backSquat.name,
                    resolvedExercise = backSquat,
                    targetSetsCount = 2,
                    targetSpec = RoutineExerciseTargetSpec(ExerciseTargetMetric.REPS, TargetMode.FIXED, 5, listOf(5, 5))
                )
            )
        )
        val prior = SessionWithBlocks(
            session = Session(id = 75L, cycleId = 1L, date = LocalDate.of(2026, 12, 4), title = "Engine", dailyRoutineId = 720L),
            blocks = listOf(
                BlockWithSets(
                    SessionBlock(id = 751L, sessionId = 75L, position = 0, name = "Air Bike", format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = airBike.id, notes = "[log_metric=CALORIES]", dailyRoutineId = 720L),
                    sets = listOf(
                        BlockSet(blockId = 751L, position = 0, groupIndex = 1, reps = 1, metricValue = 16.0),
                        BlockSet(blockId = 751L, position = 1, groupIndex = 3, reps = 1, metricValue = 14.0)
                    )
                ),
                // Mismatched metric (CALORIES logged when routine targets REPS)
                BlockWithSets(
                    SessionBlock(id = 752L, sessionId = 75L, position = 1, name = "Back Squat", format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = backSquat.id, notes = "[log_metric=CALORIES]", dailyRoutineId = 720L),
                    sets = listOf(
                        BlockSet(blockId = 752L, position = 0, reps = 1, metricValue = 20.0)
                    )
                )
            )
        )
        val expanded = expandDailyRoutineForSession(
            routine = routine,
            availableBlocks = emptyList(),
            sessions = listOf(prior),
            exercises = allEx,
            repMaxes = emptyList(),
            weightUnit = "kg"
        )
        val bikeSec = expanded[0].exerciseSections.single()
        assertTrue(expanded[0].hasPreFilledHistory)
        assertTrue(bikeSec.lastSessionDateLabel!!.startsWith("Pre-filled from last in Engine ("))
        assertEquals(listOf("16", "14"), bikeSec.metricInputs.toList())
        assertEquals(listOf(1, 3), bikeSec.groupIndices.toList())

        val squatSec = expanded[1].exerciseSections.single()
        assertFalse(expanded[1].hasPreFilledHistory)
        assertEquals(listOf("5", "5"), squatSec.repsInputs.toList())
        assertEquals(listOf("", ""), squatSec.weights.toList())

        // Untargeted 1-rep weighted sets + single-set 1-rep bodyweight session both surface explicit "1"
        val untargeted1RmSession = SessionWithBlocks(
            session = Session(id = 76L, cycleId = 1L, date = LocalDate.of(2026, 12, 5), title = "Singles"),
            blocks = listOf(
                BlockWithSets(
                    SessionBlock(id = 761L, sessionId = 76L, position = 0, name = "Back Squat", format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = backSquat.id),
                    sets = listOf(
                        BlockSet(blockId = 761L, position = 0, reps = 1, weight = 140.0),
                        BlockSet(blockId = 761L, position = 1, reps = 1, weight = 150.0)
                    )
                ),
                BlockWithSets(
                    SessionBlock(id = 762L, sessionId = 76L, position = 1, name = "Muscle-Up", format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = muscleUp.id, notes = "[log_metric=REPS]"),
                    sets = listOf(BlockSet(blockId = 762L, position = 0, reps = 1, weight = null))
                )
            )
        )
        val squatSingles = buildLoadedStandaloneExerciseState(backSquat, sessions = listOf(untargeted1RmSession), repMaxes = emptyList())
        assertEquals(listOf("1", "1"), squatSingles.exerciseSections.single().repsInputs.toList())
        assertEquals(listOf("140", "150"), squatSingles.exerciseSections.single().weights.toList())

        val muscleUpSingle = buildLoadedStandaloneExerciseState(muscleUp, sessions = listOf(untargeted1RmSession), repMaxes = emptyList())
        assertTrue(muscleUpSingle.hasPreFilledHistory)
        assertEquals(listOf("1"), muscleUpSingle.exerciseSections.single().repsInputs.toList())
    }

    @Test
    fun `resolveSessionSaveAttribution isolates ad-hoc blocks strips deleted routine link and promotes opt-in template sync`() {
        val routineBlock = BlockDraft(
            name = "Back Squat",
            kind = BlockKind.STRENGTH,
            format = STANDALONE_EXERCISE_SESSION_FORMAT,
            scheme = "Straight sets",
            existingExerciseId = 1L,
            newExerciseName = null,
            routineId = null,
            description = "",
            resultText = "",
            resultValue = null,
            sets = listOf(SetDraft(reps = 5, weight = 100.0)),
            newRepMaxReps = null,
            newRepMaxWeight = null,
            dailyRoutineId = 50L
        )
        val adHocBlock = BlockDraft(
            name = "Pull-ups",
            kind = BlockKind.STRENGTH,
            format = STANDALONE_EXERCISE_SESSION_FORMAT,
            scheme = "Straight sets",
            existingExerciseId = 3L,
            newExerciseName = null,
            routineId = null,
            description = "",
            resultText = "",
            resultValue = null,
            sets = listOf(SetDraft(reps = 8, weight = null)),
            newRepMaxReps = null,
            newRepMaxWeight = null,
            dailyRoutineId = null
        )

        // Case 1: Routine + ad-hoc without template sync -> keeps session routine 50L and leaves adHocBlock null
        val keptMixed = resolveSessionSaveAttribution(
            loadedRoutineId = 50L,
            loadedRoutineTitle = "Lower Day",
            rawTitle = "Lower Day",
            blockDrafts = listOf(routineBlock, adHocBlock),
            syncTemplateId = null
        )
        assertEquals(50L, keptMixed.sessionDailyRoutineId)
        assertEquals(50L, keptMixed.blocks[0].dailyRoutineId)
        assertNull(keptMixed.blocks[1].dailyRoutineId)

        // Case 2: All routine items deleted, only ad-hoc remains -> unlinks session & resets auto-filled routine title
        val adHocOnly = resolveSessionSaveAttribution(
            loadedRoutineId = 50L,
            loadedRoutineTitle = "Lower Day",
            rawTitle = "Lower Day",
            blockDrafts = listOf(adHocBlock),
            syncTemplateId = null
        )
        assertNull(adHocOnly.sessionDailyRoutineId)
        assertEquals("Pull-ups", adHocOnly.sessionTitle)
        assertNull(adHocOnly.blocks.single().dailyRoutineId)

        // Case 3: Opt-in template sync checked -> promotes adHocBlock to syncTemplateId
        val promoted = resolveSessionSaveAttribution(
            loadedRoutineId = 50L,
            loadedRoutineTitle = "Lower Day",
            rawTitle = "Lower Day",
            blockDrafts = listOf(routineBlock, adHocBlock),
            syncTemplateId = 50L
        )
        assertEquals(50L, promoted.sessionDailyRoutineId)
        assertEquals(listOf(50L, 50L), promoted.blocks.map { it.dailyRoutineId })

        // Case 4: Template sync checked but every remaining block is an isolated one-off ad-hoc swap ->
        // session link is dropped and the auto-filled routine title reset so no legacy fallback can leak.
        val isolatedSwap = adHocBlock.copy(isolateFromRoutineTemplateSync = true)
        val isolatedOnlyWithSync = resolveSessionSaveAttribution(
            loadedRoutineId = 50L,
            loadedRoutineTitle = "Lower Day",
            rawTitle = "Lower Day",
            blockDrafts = listOf(isolatedSwap),
            syncTemplateId = 50L
        )
        assertNull(isolatedOnlyWithSync.sessionDailyRoutineId)
        assertEquals("Pull-ups", isolatedOnlyWithSync.sessionTitle)
        assertNull(isolatedOnlyWithSync.blocks.single().dailyRoutineId)

        // Case 5: Template sync with a routine block plus an isolated swap -> session link kept, swap stays isolated
        val mixedWithSync = resolveSessionSaveAttribution(
            loadedRoutineId = 50L,
            loadedRoutineTitle = "Lower Day",
            rawTitle = "Lower Day",
            blockDrafts = listOf(routineBlock, isolatedSwap),
            syncTemplateId = 50L
        )
        assertEquals(50L, mixedWithSync.sessionDailyRoutineId)
        assertEquals(listOf(50L, null), mixedWithSync.blocks.map { it.dailyRoutineId })
    }

    @Test
    fun `residualLegacyBlockSeeds inherits session routine only for legacy sessions without explicit block routines`() {
        val date = LocalDate.of(2026, 12, 5)
        val residualBlock = BlockWithSets(
            SessionBlock(id = 902L, sessionId = 90L, position = 1, name = "Free-form Notes", kind = BlockKind.METCON, format = "AMRAP", dailyRoutineId = null),
            listOf(BlockSet(blockId = 902L, position = 0, reps = 10))
        )
        // Legacy session: session-level routine link and no explicit block ids -> residual inherits 60L
        val legacySession = SessionWithBlocks(
            session = Session(id = 90L, cycleId = 1L, date = date, title = "Lower Day", dailyRoutineId = 60L),
            blocks = listOf(
                BlockWithSets(
                    SessionBlock(id = 901L, sessionId = 90L, position = 0, name = "Back Squat", format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = backSquat.id, dailyRoutineId = null),
                    listOf(BlockSet(blockId = 901L, position = 0, reps = 5, weight = 100.0))
                ),
                residualBlock
            )
        )
        val legacySeeds = residualLegacyBlockSeeds(legacySession, listOf(residualBlock))
        assertEquals(listOf<Long?>(60L), legacySeeds.map { it.dailyRoutineId })

        // Mixed session: sibling block explicitly attributed -> residual ad-hoc block stays null
        val mixedSession = legacySession.copy(
            blocks = listOf(
                BlockWithSets(
                    legacySession.blocks[0].block.copy(dailyRoutineId = 60L),
                    legacySession.blocks[0].sets
                ),
                residualBlock
            )
        )
        val mixedSeeds = residualLegacyBlockSeeds(mixedSession, listOf(residualBlock))
        assertEquals(listOf<Long?>(null), mixedSeeds.map { it.dailyRoutineId })

        assertTrue(residualLegacyBlockSeeds(legacySession, emptyList()).isEmpty())
    }

    @Test
    fun `swapLoadedBlockInPlace inherits compatible targets, caches inputs across A-B-A and Undo, isolates one-off ad-hoc swaps, and stages save-as-alternative`() {
        val backSquat = Exercise(id = 1L, name = "Back Squat", category = ExerciseCategory.BARBELL, metricType = MetricType.WEIGHT)
        val frontSquat = Exercise(id = 2L, name = "Front Squat", category = ExerciseCategory.BARBELL, metricType = MetricType.WEIGHT)
        val ohSquat = Exercise(id = 3L, name = "Overhead Squat", category = ExerciseCategory.BARBELL, metricType = MetricType.WEIGHT)
        val bike = Exercise(id = 4L, name = "Assault Bike", category = ExerciseCategory.MACHINE, metricType = MetricType.CALORIES)
        val snatch = Exercise(id = 5L, name = "Snatch", category = ExerciseCategory.BARBELL, metricType = MetricType.WEIGHT)
        val exercises = listOf(backSquat, frontSquat, ohSquat, bike, snatch)

        val snatchWave = AvailableBlock(
            id = 20L,
            title = "Snatch Wave",
            instructions = "",
            exercises = listOf(
                AvailableBlockExercise(id = snatch.id, name = snatch.name, tracksRepMax = true)
            ),
            trackedPrs = emptyList()
        )
        val availableBlocks = listOf(snatchWave)

        val routine = DailyRoutine(
            id = 50L,
            title = "Strength Day",
            notes = "",
            items = listOf(
                com.fractanomics.crosstraining.util.DailyRoutineItem.StandaloneExercise(
                    exerciseId = backSquat.id,
                    exerciseName = backSquat.name,
                    resolvedExercise = backSquat,
                    targetSetsCount = 3,
                    targetSpec = com.fractanomics.crosstraining.util.RoutineExerciseTargetSpec(
                        metric = com.fractanomics.crosstraining.util.ExerciseTargetMetric.REPS,
                        mode = com.fractanomics.crosstraining.util.TargetMode.FIXED,
                        fixedValue = 5,
                        perSetValues = listOf(5, 5, 5)
                    ),
                    alternatives = listOf(
                        DailyRoutineAlternative.StandaloneExercise(
                            exerciseId = frontSquat.id,
                            exerciseName = frontSquat.name,
                            resolvedExercise = frontSquat
                        ),
                        DailyRoutineAlternative.StandaloneExercise(
                            exerciseId = bike.id,
                            exerciseName = bike.name,
                            resolvedExercise = bike
                        ),
                        DailyRoutineAlternative.BlockRef(
                            blockId = snatchWave.id,
                            blockTitle = snatchWave.title,
                            resolvedBlock = snatchWave
                        )
                    )
                )
            )
        )

        val expanded = expandDailyRoutineForSession(
            routine = routine,
            availableBlocks = availableBlocks,
            sessions = emptyList(),
            exercises = exercises,
            repMaxes = emptyList(),
            weightUnit = "kg"
        )
        assertEquals(1, expanded.size)
        val itemState = expanded.single()
        val initialUiKey = itemState.uiKey
        val initialSignature = com.fractanomics.crosstraining.util.DailyRoutineCodec.routineItemsSignature(routine.items)

        // Primary pre-fills 3 sets x 5 reps
        assertEquals(listOf(5, 5, 5), itemState.exerciseSections.single().perSetReps.toList())
        itemState.exerciseSections.single().weights[0] = "115"

        // 1) Swap to configured compatible StandaloneExercise alternative -> inherits 3 sets x 5 reps, preserves uiKey & routineId, zero structural diff
        val itemObj = itemState.sourceRoutineItem!!
        val undoToPrimary = swapLoadedBlockInPlace(
            blockState = itemState,
            selection = SwapOptionSelection.ConfiguredAlternative(0, itemObj.alternatives[0]),
            originRoutine = routine,
            availableBlocks = availableBlocks,
            exercises = exercises,
            sessions = emptyList(),
            repMaxes = emptyList(),
            weightUnit = "kg",
            editingSessionId = null
        )
        assertNotNull(undoToPrimary)
        assertEquals(initialUiKey, itemState.uiKey)
        assertEquals("Front Squat", itemState.block.title)
        assertEquals(routine.id, itemState.sourceDailyRoutineId)
        assertFalse(itemState.isOneOffAdHocSwap)
        assertEquals(listOf(5, 5, 5), itemState.exerciseSections.single().perSetReps.toList())
        assertFalse(hasStructuralDiffFromRoutine(initialSignature, listOf(itemState)))

        itemState.exerciseSections.single().weights[0] = "90"

        // 2) Swap to incompatible CALORIES alternative -> does NOT inherit primary REPS targets
        swapLoadedBlockInPlace(
            blockState = itemState,
            selection = SwapOptionSelection.ConfiguredAlternative(1, itemObj.alternatives[1]),
            originRoutine = routine,
            availableBlocks = availableBlocks,
            exercises = exercises,
            sessions = emptyList(),
            repMaxes = emptyList(),
            weightUnit = "kg",
            editingSessionId = null
        )
        assertEquals("Assault Bike", itemState.block.title)
        assertEquals(com.fractanomics.crosstraining.util.ExerciseTargetMetric.CALORIES, itemState.exerciseSections.single().activeMetric)
        assertEquals(listOf(1, 1, 1, 1), itemState.exerciseSections.single().perSetReps.toList())

        // 3) RevertToPrimary -> A -> B -> A restores typed Back Squat weight "115"
        swapLoadedBlockInPlace(
            blockState = itemState,
            selection = SwapOptionSelection.RevertToPrimary,
            originRoutine = routine,
            availableBlocks = availableBlocks,
            exercises = exercises,
            sessions = emptyList(),
            repMaxes = emptyList(),
            weightUnit = "kg",
            editingSessionId = null
        )
        assertEquals("Back Squat", itemState.block.title)
        assertEquals("115", itemState.exerciseSections.single().weights[0])
        assertNull(itemState.activeSwapOptionKey)

        // 4) Swap again to Front Squat -> cached weight "90" restored; then Undo snapshot reverts back to Back Squat "115"
        val undoBackToPrimary = swapLoadedBlockInPlace(
            blockState = itemState,
            selection = SwapOptionSelection.ConfiguredAlternative(0, itemObj.alternatives[0]),
            originRoutine = routine,
            availableBlocks = availableBlocks,
            exercises = exercises,
            sessions = emptyList(),
            repMaxes = emptyList(),
            weightUnit = "kg",
            editingSessionId = null
        )!!
        assertEquals("Front Squat", itemState.block.title)
        assertEquals("90", itemState.exerciseSections.single().weights[0])

        itemState.restoreFromFullSwapUndoSnapshot(undoBackToPrimary, exercises, availableBlocks)
        assertEquals("Back Squat", itemState.block.title)
        assertEquals("115", itemState.exerciseSections.single().weights[0])
        assertNull(itemState.activeSwapOptionKey)

        // 5) One-off ad-hoc swap -> isolateFromRoutineTemplateSync=true, dailyRoutineId=null, in-place swap causes zero structural diff
        swapLoadedBlockInPlace(
            blockState = itemState,
            selection = SwapOptionSelection.AdHocExercise(
                exercise = ohSquat,
                note = "Warmup focus",
                saveAsAlternative = false
            ),
            originRoutine = routine,
            availableBlocks = availableBlocks,
            exercises = exercises,
            sessions = emptyList(),
            repMaxes = emptyList(),
            weightUnit = "kg",
            editingSessionId = null
        )
        assertEquals("Overhead Squat", itemState.block.title)
        assertTrue(itemState.isOneOffAdHocSwap)
        assertNull(itemState.sourceDailyRoutineId)
        assertFalse(hasStructuralDiffFromRoutine(initialSignature, listOf(itemState)))
        itemState.exerciseSections.single().weights[0] = "70"

        val draftsIsolated = itemState.toBlockDrafts(exercises, emptyList())
        assertEquals(1, draftsIsolated.size)
        assertNull(draftsIsolated.single().dailyRoutineId)
        assertTrue(draftsIsolated.single().isolateFromRoutineTemplateSync)

        val attributionWithSync = resolveSessionSaveAttribution(
            loadedRoutineId = routine.id,
            loadedRoutineTitle = routine.title,
            rawTitle = routine.title,
            blockDrafts = draftsIsolated,
            syncTemplateId = routine.id
        )
        assertNull(attributionWithSync.blocks.single().dailyRoutineId)

        // 6) Toggle opt-in Save as alternative -> binds back to routine.id and stages addition
        itemState.setAdHocSaveAsAlternative(checked = true, originRoutine = routine)
        assertFalse(itemState.isOneOffAdHocSwap)
        assertEquals(routine.id, itemState.sourceDailyRoutineId)
        val staged = collectStagedRoutineAlternativesByRoutine(listOf(routine), listOf(itemState))
        assertEquals(1, staged[routine.id]?.size)
        val addedAlt = staged[routine.id]!!.single().alternative as DailyRoutineAlternative.StandaloneExercise
        assertEquals(ohSquat.id, addedAlt.exerciseId)
        assertEquals("Warmup focus", addedAlt.note)
    }

    @Test
    fun `Edit Session A-B-A swap via picker preserves surpassed persistedSessionPrKeys RepMax on save`() {
        val backSquat = Exercise(id = 1L, name = "Back Squat", category = ExerciseCategory.BARBELL, metricType = MetricType.WEIGHT)
        val frontSquat = Exercise(id = 2L, name = "Front Squat", category = ExerciseCategory.BARBELL, metricType = MetricType.WEIGHT)
        val exercises = listOf(backSquat, frontSquat)

        val routine = DailyRoutine(
            id = 88L,
            title = "Leg Focus",
            notes = "",
            items = listOf(
                com.fractanomics.crosstraining.util.DailyRoutineItem.StandaloneExercise(
                    exerciseId = backSquat.id,
                    exerciseName = backSquat.name,
                    resolvedExercise = backSquat,
                    alternatives = listOf(
                        DailyRoutineAlternative.StandaloneExercise(
                            exerciseId = frontSquat.id,
                            exerciseName = frontSquat.name,
                            resolvedExercise = frontSquat
                        )
                    )
                )
            )
        )

        val sessionRm = com.fractanomics.crosstraining.data.model.RepMax(
            id = 10L,
            exerciseId = backSquat.id,
            reps = 3,
            weight = 110.0,
            date = LocalDate.of(2026, 12, 1),
            sessionId = 777L
        )
        val laterHigherRm = com.fractanomics.crosstraining.data.model.RepMax(
            id = 11L,
            exerciseId = backSquat.id,
            reps = 3,
            weight = 130.0,
            date = LocalDate.of(2026, 12, 10),
            sessionId = 888L
        )

        val seed = com.fractanomics.crosstraining.util.HydratedAvailableBlockSeed(
            resolvedAvailableBlock = null,
            blockTitle = "Back Squat",
            cleanNotes = "",
            sourceBlockIds = listOf(901L),
            rawFormat = com.fractanomics.crosstraining.util.STANDALONE_EXERCISE_SESSION_FORMAT,
            rawKind = BlockKind.STRENGTH,
            exercises = listOf(
                com.fractanomics.crosstraining.util.HydratedBlockExerciseSeed(
                    sourceBlockId = 901L,
                    movementId = backSquat.id,
                    movementName = backSquat.name,
                    weights = listOf(110.0),
                    perSetReps = listOf(3)
                )
            ),
            persistedRepMaxes = listOf(sessionRm),
            isStandaloneExercise = true,
            sourceDailyRoutineId = routine.id
        )

        val hydrated = buildHydratedBlockState(
            seed = seed,
            exercises = exercises,
            editingSessionId = 777L,
            isEditMode = true,
            dailyRoutines = listOf(routine),
            claimedRoutineSlotIndices = mutableSetOf()
        )
        val rmKey = prSlotKey(backSquat.id, backSquat.name, 3)
        assertTrue(hydrated.persistedSessionPrKeys[rmKey] == true)
        assertFalse(hydrated.explicitlyAppliedPrKeys.containsKey(rmKey))

        // Swap A -> B via configured alternative
        swapLoadedBlockInPlace(
            blockState = hydrated,
            selection = SwapOptionSelection.ConfiguredAlternative(0, hydrated.sourceRoutineItem!!.alternatives.single()),
            originRoutine = routine,
            availableBlocks = emptyList(),
            exercises = exercises,
            sessions = emptyList(),
            repMaxes = listOf(laterHigherRm),
            weightUnit = "kg",
            editingSessionId = 777L
        )
        assertEquals("Front Squat", hydrated.block.title)
        assertFalse(hydrated.persistedSessionPrKeys.containsKey(rmKey))

        // Swap back B -> A via RevertToPrimary (picker path, NOT Long Undo)
        swapLoadedBlockInPlace(
            blockState = hydrated,
            selection = SwapOptionSelection.RevertToPrimary,
            originRoutine = routine,
            availableBlocks = emptyList(),
            exercises = exercises,
            sessions = emptyList(),
            repMaxes = listOf(laterHigherRm),
            weightUnit = "kg",
            editingSessionId = 777L
        )
        assertEquals("Back Squat", hydrated.block.title)
        assertTrue(hydrated.persistedSessionPrKeys[rmKey] == true)

        val drafts = hydrated.toBlockDrafts(exercises, listOf(sessionRm, laterHigherRm))
        val rmDraft = drafts.single().newRepMaxes.singleOrNull { it.exerciseId == backSquat.id && it.reps == 3 }
        assertNotNull(rmDraft)
        assertEquals(110.0, rmDraft!!.weight, 0.001)
    }

    @Test
    fun `buildHydratedBlockState in Edit Session re-attaches configured alternative metadata and claims slot`() {
        val backSquat = Exercise(id = 1L, name = "Back Squat", category = ExerciseCategory.BARBELL, metricType = MetricType.WEIGHT)
        val frontSquat = Exercise(id = 2L, name = "Front Squat", category = ExerciseCategory.BARBELL, metricType = MetricType.WEIGHT)
        val exercises = listOf(backSquat, frontSquat)

        val routine = DailyRoutine(
            id = 88L,
            title = "Leg Focus",
            notes = "",
            items = listOf(
                com.fractanomics.crosstraining.util.DailyRoutineItem.StandaloneExercise(
                    exerciseId = backSquat.id,
                    exerciseName = backSquat.name,
                    resolvedExercise = backSquat,
                    alternatives = listOf(
                        DailyRoutineAlternative.StandaloneExercise(
                            exerciseId = frontSquat.id,
                            exerciseName = frontSquat.name,
                            resolvedExercise = frontSquat
                        )
                    )
                )
            )
        )

        val seed = com.fractanomics.crosstraining.util.HydratedAvailableBlockSeed(
            resolvedAvailableBlock = null,
            blockTitle = "Front Squat",
            cleanNotes = "",
            sourceBlockIds = listOf(901L),
            rawFormat = com.fractanomics.crosstraining.util.STANDALONE_EXERCISE_SESSION_FORMAT,
            rawKind = BlockKind.STRENGTH,
            exercises = listOf(
                com.fractanomics.crosstraining.util.HydratedBlockExerciseSeed(
                    sourceBlockId = 901L,
                    movementId = frontSquat.id,
                    movementName = frontSquat.name,
                    weights = listOf(92.5),
                    perSetReps = listOf(3)
                )
            ),
            persistedRepMaxes = emptyList(),
            isStandaloneExercise = true,
            sourceDailyRoutineId = routine.id
        )

        val claimed = mutableSetOf<Int>()
        val hydrated = buildHydratedBlockState(
            seed = seed,
            exercises = exercises,
            editingSessionId = 777L,
            isEditMode = true,
            dailyRoutines = listOf(routine),
            claimedRoutineSlotIndices = claimed
        )

        assertNotNull(hydrated.sourceRoutineItem)
        assertEquals(
            "alt:${com.fractanomics.crosstraining.util.DailyRoutineCodec.alternativeIdentityKey(routine.items.single().alternatives.single())}",
            hydrated.activeSwapOptionKey
        )
        assertEquals("Back Squat", hydrated.swappedFromTitle)
        assertEquals(routine.id, hydrated.originDailyRoutineId)
        assertEquals(routine.id, hydrated.sourceDailyRoutineId)
        assertTrue(0 in claimed)
    }
}
