package com.fractanomics.crosstraining.util

import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.BlockSet
import com.fractanomics.crosstraining.data.model.BlockWithSets
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.data.model.RepMax
import com.fractanomics.crosstraining.data.model.Routine
import com.fractanomics.crosstraining.data.model.RoutineBlock
import com.fractanomics.crosstraining.data.model.RoutineWithBlocks
import com.fractanomics.crosstraining.data.model.Session
import com.fractanomics.crosstraining.data.model.SessionBlock
import com.fractanomics.crosstraining.data.model.SessionWithBlocks
import com.fractanomics.crosstraining.ui.resolveRepMaxAttribution
import com.fractanomics.crosstraining.ui.routineBlockPerformances
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AvailableBlockCodecTest {

    private val backSquat = Exercise(
        id = 1L,
        name = "Back Squat",
        category = ExerciseCategory.BARBELL,
        metricType = MetricType.WEIGHT,
        unit = "kg",
        tracksRepMax = true
    )
    private val cleanAndJerk = Exercise(
        id = 2L,
        name = "Clean & Jerk",
        category = ExerciseCategory.BARBELL,
        metricType = MetricType.WEIGHT,
        unit = "kg",
        tracksRepMax = true
    )
    private val burpees = Exercise(
        id = 3L,
        name = "Burpees",
        category = ExerciseCategory.GYMNASTICS,
        metricType = MetricType.REPS,
        unit = "reps",
        tracksRepMax = false
    )

    @Test
    fun `encode and decode tracked PR header round-trips with spaces and special characters`() {
        val slots = listOf(
            TrackedPrSlot(movementId = 1L, movementName = "Back Squat", rmReps = 3),
            TrackedPrSlot(movementId = 2L, movementName = "Clean & Jerk", rmReps = 1),
            // Duplicate should be deduplicated
            TrackedPrSlot(movementId = 1L, movementName = "back squat", rmReps = 3)
        )
        val encoded = AvailableBlockCodec.encodeNotesWithTrackedPrs(
            cleanInstructions = "EMOM 10\nOdd: 3 Back Squat\nEven: 1 Clean & Jerk",
            trackedPrs = slots
        )
        assertTrue(AvailableBlockCodec.hasAbPrsHeader(encoded))

        val decodedSlots = AvailableBlockCodec.decodeTrackedPrHeader(
            notes = encoded,
            exercisesById = mapOf(1L to backSquat, 2L to cleanAndJerk),
            exercisesByLowerName = mapOf("back squat" to backSquat, "clean & jerk" to cleanAndJerk)
        )
        assertEquals(2, decodedSlots.size)
        assertEquals(TrackedPrSlot(1L, "Back Squat", 3), decodedSlots[0])
        assertEquals(TrackedPrSlot(2L, "Clean & Jerk", 1), decodedSlots[1])

        val cleanNotes = RoutineTargetCodec.extractCleanNotes(encoded)
        assertEquals("EMOM 10\nOdd: 3 Back Squat\nEven: 1 Clean & Jerk", cleanNotes)
    }

    @Test
    fun `extractCleanNotes strips ab_prs and rb_v2 headers in any order`() {
        val combined = """
            [ab_prs=Back+Squat:5]
            [rb_v2=REPS:FIXED:5:5.5.5]
            Score: WEIGHT
            Build to heavy 5
        """.trimIndent()

        assertEquals("Build to heavy 5", RoutineTargetCodec.extractCleanNotes(combined))
    }

    @Test
    fun `toRoutineWithBlocks and fromRoutineWithBlocks preserve block metadata and exercises`() {
        val block = AvailableBlock(
            id = 42L,
            title = "Strength Wave A",
            instructions = "5-3-1+ wave loading",
            exercises = listOf(
                AvailableBlockExercise(id = 1L, name = "Back Squat", tracksRepMax = true),
                AvailableBlockExercise(id = 3L, name = "Burpees", tracksRepMax = false)
            ),
            trackedPrs = listOf(
                TrackedPrSlot(movementId = 1L, movementName = "Back Squat", rmReps = 1),
                TrackedPrSlot(movementId = 1L, movementName = "Back Squat", rmReps = 3)
            )
        )

        val rwb = AvailableBlockCodec.toRoutineWithBlocks(block)
        assertEquals(AVAILABLE_BLOCK_FORMAT, rwb.routine.defaultFormat)
        assertEquals("Strength Wave A", rwb.routine.name)

        val decoded = AvailableBlockCodec.fromRoutineWithBlocks(
            rw = rwb,
            exercises = listOf(backSquat, cleanAndJerk, burpees)
        )
        assertEquals(42L, decoded.id)
        assertEquals("Strength Wave A", decoded.title)
        assertEquals("5-3-1+ wave loading", decoded.instructions)
        assertEquals(listOf("Back Squat", "Burpees"), decoded.exercises.map { it.name })
        assertEquals(2, decoded.trackedPrs.size)
        assertEquals(1, decoded.trackedPrs[0].rmReps)
        assertEquals(3, decoded.trackedPrs[1].rmReps)
    }

    @Test
    fun `parseDecimalWeightInput and normalizedPositiveWeight support comma and dot decimals cleanly`() {
        assertEquals(82.5, AvailableBlockCodec.parseDecimalWeightInput("82.5")!!, 0.0001)
        assertEquals(82.5, AvailableBlockCodec.parseDecimalWeightInput(" 82,5 ")!!, 0.0001)
        assertEquals(0.0, AvailableBlockCodec.parseDecimalWeightInput("0")!!, 0.0001)
        assertNull(AvailableBlockCodec.parseDecimalWeightInput(""))
        assertNull(AvailableBlockCodec.parseDecimalWeightInput("abc"))

        assertEquals(100.25, AvailableBlockCodec.normalizedPositiveWeight("100,25")!!, 0.0001)
        assertNull(AvailableBlockCodec.normalizedPositiveWeight("0"))
        assertNull(AvailableBlockCodec.normalizedPositiveWeight("-10"))
        assertNull(AvailableBlockCodec.normalizedPositiveWeight("  "))
    }

    @Test
    fun `evaluateTrackedPrChip distinguishes new PR from existing best and blank weights`() {
        val slot = TrackedPrSlot(movementId = 1L, movementName = "Back Squat", rmReps = 3)

        val firstPr = AvailableBlockCodec.evaluateTrackedPrChip(slot, 120.0, 0.0)
        assertTrue(firstPr.isNewPr)
        assertEquals(0.0, firstPr.storedBestWeight, 0.001)

        val tiePr = AvailableBlockCodec.evaluateTrackedPrChip(slot, 120.0, 120.0)
        assertFalse(tiePr.isNewPr)
        assertEquals(120.0, tiePr.storedBestWeight, 0.001)

        val beatPr = AvailableBlockCodec.evaluateTrackedPrChip(slot, 122.5, 120.0)
        assertTrue(beatPr.isNewPr)

        val blankInput = AvailableBlockCodec.evaluateTrackedPrChip(slot, 0.0, 120.0)
        assertFalse(blankInput.isNewPr)
    }

    @Test
    fun `resolveLastBlockSession finds most recent matching session weights by routineId or subBlock`() {
        val block = AvailableBlock(
            id = 10L,
            title = "Front + Back Wave",
            instructions = "Wave sets",
            exercises = listOf(
                AvailableBlockExercise(1L, "Back Squat", true),
                AvailableBlockExercise(3L, "Burpees", false)
            ),
            trackedPrs = emptyList()
        )
        val oldSession = SessionWithBlocks(
            session = Session(id = 1L, cycleId = 1L, date = LocalDate.of(2026, 10, 1), title = "Old"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(
                        id = 101L,
                        sessionId = 1L,
                        position = 0,
                        name = "Back Squat",
                        mainExerciseId = 1L,
                        routineId = 10L,
                        subBlock = "Front + Back Wave"
                    ),
                    sets = listOf(BlockSet(blockId = 101L, position = 0, reps = 1, weight = 90.0))
                )
            )
        )
        val latestSession = SessionWithBlocks(
            session = Session(id = 2L, cycleId = 1L, date = LocalDate.of(2026, 11, 10), title = "Latest"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(
                        id = 201L,
                        sessionId = 2L,
                        position = 0,
                        name = "Back Squat",
                        mainExerciseId = 1L,
                        routineId = 10L,
                        subBlock = "Front + Back Wave"
                    ),
                    sets = listOf(
                        BlockSet(blockId = 201L, position = 0, reps = 1, weight = 100.0),
                        BlockSet(blockId = 201L, position = 1, reps = 1, weight = 105.0)
                    )
                ),
                BlockWithSets(
                    block = SessionBlock(
                        id = 202L,
                        sessionId = 2L,
                        position = 1,
                        name = "Burpees",
                        mainExerciseId = 3L,
                        routineId = 10L,
                        subBlock = "Front + Back Wave"
                    ),
                    sets = listOf(BlockSet(blockId = 202L, position = 0, reps = 1, weight = null))
                )
            )
        )

        val summary = AvailableBlockCodec.resolveLastBlockSession(
            block = block,
            sessions = listOf(oldSession, latestSession),
            exercises = listOf(backSquat, burpees),
            weightUnit = "kg"
        )!!
        assertEquals("2026-11-10", summary.dateIso)
        assertEquals(listOf(100.0, 105.0), summary.exerciseWeightsById[1L])
        assertEquals(listOf<Double?>(null), summary.exerciseWeightsById[3L])
        assertEquals(105.0, summary.topWeight!!, 0.001)
    }

    @Test
    fun `ProgressAnalytics isolates routineBlockPerformances and resolves RepMax block attribution`() {
        val routineA = Routine(id = 10L, name = "Squat Wave", mainExerciseId = 1L)
        val routineB = Routine(id = 20L, name = "Heavy Complex", mainExerciseId = 1L)

        val session = SessionWithBlocks(
            session = Session(id = 5L, cycleId = 1L, date = LocalDate.of(2026, 11, 12), title = "Friday"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(
                        id = 50L,
                        sessionId = 5L,
                        position = 0,
                        name = "Back Squat",
                        mainExerciseId = 1L,
                        routineId = 20L,
                        subBlock = "Heavy Complex"
                    ),
                    sets = listOf(BlockSet(blockId = 50L, position = 0, reps = 1, weight = 140.0))
                )
            )
        )

        // routineA shares mainExerciseId = 1L, but the logged block explicitly belongs to routineB (id = 20L)!
        val perfA = listOf(session).routineBlockPerformances(routineId = 10L, routine = routineA)
        assertTrue(perfA.isEmpty())

        val perfB = listOf(session).routineBlockPerformances(routineId = 20L, routine = routineB)
        assertEquals(1, perfB.size)

        val attributedRm = RepMax(
            id = 99L,
            exerciseId = 1L,
            reps = 1,
            weight = 140.0,
            date = LocalDate.of(2026, 11, 12),
            cycleId = 1L,
            sessionId = 5L,
            blockId = 50L
        )
        val attribution = resolveRepMaxAttribution(
            repMax = attributedRm,
            sessions = listOf(session),
            routines = listOf(routineA, routineB),
            exerciseName = "Back Squat"
        )
        assertEquals("Heavy Complex", attribution.blockTitle)
        assertTrue(attribution.formattedLabel.startsWith("Achieved in Heavy Complex · "))

        val standaloneRm = RepMax(
            id = 100L,
            exerciseId = 1L,
            reps = 3,
            weight = 120.0,
            date = LocalDate.of(2026, 11, 12)
        )
        val standaloneAttribution = resolveRepMaxAttribution(
            repMax = standaloneRm,
            sessions = listOf(session),
            routines = listOf(routineA, routineB),
            exerciseName = "Back Squat"
        )
        assertNull(standaloneAttribution.blockTitle)
    }
    @Test
    fun `ab_prs header is never decoded as rb_v2 target slots and rb_v2 still decodes when ab_prs follows it`() {
        assertNull(RoutineTargetCodec.decodeHeaderSlots("[ab_prs=Back+Squat:3]\nBuild heavy", 3))
        // An empty `[ab_prs=]` payload must not be treated as an (empty) structured rb_v2 header.
        assertNull(RoutineTargetCodec.decodeHeaderSlots("[ab_prs=]\nBuild heavy", 3))

        val combined = "[rb_v2=REPS:PER_SET:5:5.0.4.0]\n[ab_prs=Back+Squat:3]\nCrisp reps"
        val slots = RoutineTargetCodec.decodeHeaderSlots(combined, 4)
        assertNotNull(slots)
        assertEquals(listOf(5, 0, 4, 0), slots!![0].perSetValues)
        assertEquals("Crisp reps", RoutineTargetCodec.extractCleanNotes(combined))
    }

    @Test
    fun `replaceTrackedPrHeader keeps leading rb_v2 header and swaps only the ab_prs line`() {
        val legacyNotes = "[rb_v2=REPS:PER_SET:5:5.0.4.0]\n[ab_prs=Back+Squat:3]\nCrisp reps"
        val replaced = AvailableBlockCodec.replaceTrackedPrHeader(
            legacyNotes,
            listOf(TrackedPrSlot(backSquat.id, backSquat.name, 1))
        )
        assertEquals("[rb_v2=REPS:PER_SET:5:5.0.4.0]\n[ab_prs=Back+Squat:1]\nCrisp reps", replaced)
        assertTrue(RoutineTargetCodec.hasStructuredHeader(replaced))
        assertEquals(
            "[rb_v2=REPS:PER_SET:5:5.0.4.0]\nCrisp reps",
            AvailableBlockCodec.replaceTrackedPrHeader(legacyNotes, emptyList())
        )
        assertEquals(
            "[ab_prs=Back+Squat:1]\nPlain notes",
            AvailableBlockCodec.replaceTrackedPrHeader("Plain notes", listOf(TrackedPrSlot(backSquat.id, backSquat.name, 1)))
        )
    }

    @Test
    fun `applyTrackedPrsToRoutineBlocks preserves legacy routine block structure`() {
        val legacyBlocks = listOf(
            RoutineBlock(
                id = 11L, routineId = 7L, position = 0, name = "Strength", format = "EMOM",
                setsCount = 4, targetRepsScheme = "5,0,4,0", exerciseIdsCsv = "1",
                notes = "[rb_v2=REPS:PER_SET:5:5.0.4.0]\nCrisp reps"
            ),
            RoutineBlock(
                id = 12L, routineId = 7L, position = 1, name = "Metcon", format = "For Time",
                setsCount = 1, exerciseIdsCsv = "3", notes = "[ab_prs=Back+Squat:5]\nNegative split"
            )
        )
        val updated = AvailableBlockCodec.applyTrackedPrsToRoutineBlocks(
            legacyBlocks,
            listOf(TrackedPrSlot(backSquat.id, backSquat.name, 3))
        )
        assertEquals(2, updated.size)
        assertEquals("EMOM", updated[0].format)
        assertEquals(4, updated[0].setsCount)
        assertEquals("[rb_v2=REPS:PER_SET:5:5.0.4.0]\n[ab_prs=Back+Squat:3]\nCrisp reps", updated[0].notes)
        assertEquals("Negative split", updated[1].notes)

        val decoded = AvailableBlockCodec.fromRoutineWithBlocks(
            RoutineWithBlocks(Routine(id = 7L, name = "Thursday Engine"), updated),
            listOf(backSquat, cleanAndJerk, burpees)
        )
        assertEquals(listOf(TrackedPrSlot(backSquat.id, backSquat.name, 3)), decoded.trackedPrs)
    }

    @Test
    fun `bestStoredRepMaxWeight and resolveLastBlockSession exclude edited sessionId`() {
        val prevDate = LocalDate.of(2026, 11, 1)
        val editDate = LocalDate.of(2026, 11, 14)
        val repMaxes = listOf(
            RepMax(id = 1L, exerciseId = 1L, reps = 3, weight = 100.0, date = prevDate, sessionId = 10L),
            RepMax(id = 2L, exerciseId = 1L, reps = 3, weight = 115.0, date = editDate, sessionId = 20L)
        )

        assertEquals(115.0, AvailableBlockCodec.bestStoredRepMaxWeight(repMaxes, 1L, 3), 0.001)
        assertEquals(
            100.0,
            AvailableBlockCodec.bestStoredRepMaxWeight(repMaxes, 1L, 3, excludeSessionId = 20L),
            0.001
        )

        val block = AvailableBlock(
            id = 77L,
            title = "Squat Wave",
            instructions = "Build to heavy 3",
            exercises = listOf(AvailableBlockExercise(1L, "Back Squat", true)),
            trackedPrs = listOf(TrackedPrSlot(1L, "Back Squat", 3))
        )
        val olderSession = SessionWithBlocks(
            session = Session(id = 10L, cycleId = 1L, date = prevDate, title = "Squat Wave"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(
                        id = 100L, sessionId = 10L, position = 0, name = "Back Squat",
                        mainExerciseId = 1L, routineId = 77L, subBlock = "Squat Wave"
                    ),
                    sets = listOf(BlockSet(blockId = 100L, position = 0, reps = 3, weight = 100.0))
                )
            )
        )
        val editedSession = SessionWithBlocks(
            session = Session(id = 20L, cycleId = 1L, date = editDate, title = "Squat Wave"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(
                        id = 200L, sessionId = 20L, position = 0, name = "Back Squat",
                        mainExerciseId = 1L, routineId = 77L, subBlock = "Squat Wave"
                    ),
                    sets = listOf(BlockSet(blockId = 200L, position = 0, reps = 3, weight = 115.0))
                )
            )
        )

        val prevSummary = AvailableBlockCodec.resolveLastBlockSession(
            block = block,
            sessions = listOf(olderSession, editedSession),
            exercises = listOf(backSquat),
            weightUnit = "kg",
            excludeSessionId = 20L
        )!!
        assertEquals("2026-11-01", prevSummary.dateIso)
        assertEquals(listOf(100.0), prevSummary.exerciseWeightsById[1L])
    }

    @Test
    fun `hydrateSessionBlocksForEditor groups multi-movement block preserves reps and isolates metcon`() {
        val block = AvailableBlock(
            id = 55L,
            title = "Olympic Complex",
            instructions = "Every 2:00 x 4",
            exercises = listOf(
                AvailableBlockExercise(1L, "Back Squat", true),
                AvailableBlockExercise(2L, "Clean & Jerk", true)
            ),
            trackedPrs = listOf(TrackedPrSlot(1L, "Back Squat", 3))
        )
        val session = SessionWithBlocks(
            session = Session(id = 30L, cycleId = 1L, date = LocalDate.of(2026, 11, 14), title = "Morning"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(
                        id = 301L, sessionId = 30L, position = 0, name = "Back Squat",
                        kind = BlockKind.WEIGHTLIFTING, format = "EMOM", scheme = "4x3",
                        mainExerciseId = 1L, routineId = 55L, section = "A", subBlock = "Olympic Complex"
                    ),
                    sets = listOf(
                        BlockSet(blockId = 301L, position = 0, reps = 3, weight = 100.0),
                        BlockSet(blockId = 301L, position = 1, reps = 3, weight = 105.0)
                    )
                ),
                BlockWithSets(
                    block = SessionBlock(
                        id = 302L, sessionId = 30L, position = 1, name = "Clean & Jerk",
                        kind = BlockKind.WEIGHTLIFTING, format = "EMOM", scheme = "4x2",
                        mainExerciseId = 2L, routineId = 55L, section = "A", subBlock = "Olympic Complex"
                    ),
                    sets = listOf(
                        BlockSet(blockId = 302L, position = 0, reps = 2, weight = 80.0)
                    )
                ),
                BlockWithSets(
                    block = SessionBlock(
                        id = 303L, sessionId = 30L, position = 2, name = "Grace",
                        kind = BlockKind.METCON, format = "For Time",
                        resultText = "3:42", resultValue = 222.0, mainExerciseId = 3L
                    ),
                    sets = listOf(BlockSet(blockId = 303L, position = 0, reps = 30, weight = null))
                )
            )
        )
        val sessionRms = listOf(
            RepMax(
                id = 500L, exerciseId = 1L, reps = 3, weight = 105.0,
                date = LocalDate.of(2026, 11, 14), cycleId = 1L, sessionId = 30L, blockId = 301L
            )
        )

        val hydrated = AvailableBlockCodec.hydrateSessionBlocksForEditor(
            session = session,
            availableBlocks = listOf(block),
            exercises = listOf(backSquat, cleanAndJerk, burpees),
            sessionRepMaxes = sessionRms
        )

        assertEquals(1, hydrated.simplifiedBlocks.size)
        val card = hydrated.simplifiedBlocks[0]
        assertEquals("Olympic Complex", card.blockTitle)
        assertEquals(listOf(301L, 302L), card.sourceBlockIds)
        assertEquals(2, card.exercises.size)
        assertEquals(listOf(100.0, 105.0), card.exercises[0].weights)
        assertEquals(listOf(3, 3), card.exercises[0].perSetReps)
        assertEquals("EMOM", card.exercises[0].rawFormat)
        assertEquals("4x3", card.exercises[0].rawScheme)
        assertEquals("A", card.exercises[0].rawSection)
        assertEquals(1, card.persistedRepMaxes.size)
        assertEquals(500L, card.persistedRepMaxes[0].id)

        assertEquals(1, hydrated.residualLegacyBlocks.size)
        assertEquals("Grace", hydrated.residualLegacyBlocks[0].block.name)
    }

    @Test
    fun `mergeTrackedPrSlots deduplicates case-insensitively and appends new slots`() {
        val base = AvailableBlock(
            id = 9L,
            title = "Snatch Balance",
            instructions = "Heavy triples",
            exercises = listOf(AvailableBlockExercise(1L, "Back Squat", true)),
            trackedPrs = listOf(TrackedPrSlot(1L, "Back Squat", 3))
        )
        val merged = AvailableBlockCodec.mergeTrackedPrSlots(
            existing = base,
            additionalSlots = listOf(
                TrackedPrSlot(1L, "back squat", 3), // duplicate
                TrackedPrSlot(1L, "Back Squat", 1), // new 1RM slot
                TrackedPrSlot(2L, "Clean & Jerk", 2)
            )
        )
        assertEquals(3, merged.trackedPrs.size)
        assertEquals(listOf(3, 1, 2), merged.trackedPrs.map { it.rmReps })
    }

    @Test
    fun `hydrateSessionBlocksForEditor hydrates warm-up sets and hydrates unweighted rep-only metricValue and groupIndex sets into simplified cards`() {
        val airBike = Exercise(
            id = 4L,
            name = "Air Bike",
            category = ExerciseCategory.MACHINE,
            metricType = MetricType.CALORIES,
            unit = "cal",
            tracksRepMax = false
        )
        val session = SessionWithBlocks(
            session = Session(id = 40L, cycleId = 1L, date = LocalDate.of(2026, 11, 14), title = "Mixed"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(
                        id = 401L, sessionId = 40L, position = 0, name = "Back Squat",
                        kind = BlockKind.STRENGTH, mainExerciseId = 1L
                    ),
                    sets = listOf(
                        BlockSet(blockId = 401L, position = 0, reps = 5, weight = 100.0),
                        BlockSet(blockId = 401L, position = 1, reps = 5, weight = 105.0)
                    )
                ),
                BlockWithSets(
                    block = SessionBlock(
                        id = 402L, sessionId = 40L, position = 1, name = "Clean & Jerk",
                        kind = BlockKind.WEIGHTLIFTING, mainExerciseId = 2L
                    ),
                    sets = listOf(
                        BlockSet(blockId = 402L, position = 0, reps = 2, weight = 50.0, isWarmup = true),
                        BlockSet(blockId = 402L, position = 1, reps = 2, weight = 80.0)
                    )
                ),
                BlockWithSets(
                    block = SessionBlock(
                        id = 403L, sessionId = 40L, position = 2, name = "Burpees",
                        kind = BlockKind.STRENGTH, mainExerciseId = 3L,
                        notes = "[log_metric=REPS]"
                    ),
                    sets = listOf(
                        BlockSet(blockId = 403L, position = 0, reps = 10, weight = null),
                        BlockSet(blockId = 403L, position = 1, reps = 12, weight = null)
                    )
                ),
                BlockWithSets(
                    block = SessionBlock(
                        id = 404L, sessionId = 40L, position = 3, name = "Air Bike",
                        kind = BlockKind.CARDIO, mainExerciseId = 4L,
                        format = STANDALONE_EXERCISE_SESSION_FORMAT,
                        notes = "[log_metric=CALORIES]"
                    ),
                    sets = listOf(
                        BlockSet(blockId = 404L, position = 0, groupIndex = 1, reps = 1, metricValue = 15.0),
                        BlockSet(blockId = 404L, position = 1, groupIndex = 3, reps = 1, metricValue = 12.0)
                    )
                )
            )
        )

        val hydrated = AvailableBlockCodec.hydrateSessionBlocksForEditor(
            session = session,
            availableBlocks = emptyList(),
            exercises = listOf(backSquat, cleanAndJerk, burpees, airBike),
            sessionRepMaxes = emptyList()
        )

        assertEquals(
            listOf(listOf(401L), listOf(402L), listOf(403L), listOf(404L)),
            hydrated.simplifiedBlocks.map { it.sourceBlockIds }
        )
        assertEquals(emptyList<Long>(), hydrated.residualLegacyBlocks.map { it.block.id })

        val warmupSeed = hydrated.simplifiedBlocks[1].exercises.single()
        assertEquals(listOf(true, false), warmupSeed.warmupFlags)
        assertEquals(listOf(false, false), warmupSeed.failedFlags)

        val burpeesSeed = hydrated.simplifiedBlocks[2].exercises.single()
        assertEquals(listOf(10, 12), burpeesSeed.perSetReps)
        assertEquals(ExerciseTargetMetric.REPS, burpeesSeed.loggedMetric)

        val bikeSeed = hydrated.simplifiedBlocks[3].exercises.single()
        assertEquals(listOf(15.0, 12.0), bikeSeed.metricValues)
        assertEquals(listOf(1, 3), bikeSeed.groupIndices)
        assertEquals(ExerciseTargetMetric.CALORIES, bikeSeed.loggedMetric)
    }

    @Test
    fun `set_meta blocks hydrate when single-exercise but stay legacy for multi-exercise complexes`() {
        val metaNote = "[set_meta=role=TOP]"
        val complex = AvailableBlock(
            id = 77L,
            title = "Complex",
            instructions = "",
            exercises = listOf(
                AvailableBlockExercise(1L, "Back Squat", true),
                AvailableBlockExercise(2L, "Clean & Jerk", true)
            ),
            trackedPrs = emptyList()
        )
        val session = SessionWithBlocks(
            session = Session(id = 50L, cycleId = 1L, date = LocalDate.of(2026, 11, 14), title = "Meta"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(
                        id = 501L, sessionId = 50L, position = 0, name = "Back Squat",
                        kind = BlockKind.STRENGTH, mainExerciseId = 1L
                    ),
                    sets = listOf(
                        BlockSet(blockId = 501L, position = 0, reps = 5, weight = 100.0, notes = "$metaNote felt good")
                    )
                ),
                BlockWithSets(
                    block = SessionBlock(
                        id = 502L, sessionId = 50L, position = 1, name = "Complex",
                        kind = BlockKind.WEIGHTLIFTING, mainExerciseId = 2L, routineId = 77L, subBlock = "Complex"
                    ),
                    sets = listOf(
                        BlockSet(blockId = 502L, position = 0, reps = 2, weight = 80.0, notes = metaNote)
                    )
                )
            )
        )

        val hydrated = AvailableBlockCodec.hydrateSessionBlocksForEditor(
            session = session,
            availableBlocks = listOf(complex),
            exercises = listOf(backSquat, cleanAndJerk),
            sessionRepMaxes = emptyList()
        )

        assertEquals(listOf(listOf(501L)), hydrated.simplifiedBlocks.map { it.sourceBlockIds })
        assertEquals(listOf(502L), hydrated.residualLegacyBlocks.map { it.block.id })
        val seed = hydrated.simplifiedBlocks[0].exercises.single()
        assertEquals(listOf("$metaNote felt good"), seed.setNotes)
    }

    @Test
    fun `routineBlockPerformances excludes STANDALONE_EXERCISE blocks even when exercise and title match complex`() {
        val complex = Routine(
            id = 50L,
            name = "Back Squat",
            mainExerciseId = 1L,
            defaultFormat = AVAILABLE_BLOCK_FORMAT
        )
        val standaloneSession = SessionWithBlocks(
            session = Session(id = 500L, cycleId = 1L, date = LocalDate.of(2026, 12, 1), title = "Quick Strength"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(
                        id = 5001L,
                        sessionId = 500L,
                        position = 0,
                        name = "Back Squat",
                        kind = BlockKind.STRENGTH,
                        format = STANDALONE_EXERCISE_SESSION_FORMAT,
                        mainExerciseId = 1L
                    ),
                    sets = listOf(BlockSet(blockId = 5001L, position = 0, reps = 5, weight = 180.0))
                )
            )
        )
        val complexSession = SessionWithBlocks(
            session = Session(id = 501L, cycleId = 1L, date = LocalDate.of(2026, 12, 2), title = "Complex Session"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(
                        id = 5002L,
                        sessionId = 501L,
                        position = 0,
                        name = "Back Squat",
                        kind = BlockKind.STRENGTH,
                        format = "",
                        mainExerciseId = 1L,
                        routineId = 50L,
                        subBlock = "Back Squat"
                    ),
                    sets = listOf(BlockSet(blockId = 5002L, position = 0, reps = 3, weight = 120.0))
                )
            )
        )

        val perfs = listOf(standaloneSession, complexSession).routineBlockPerformances(50L, complex)
        assertEquals(1, perfs.size)
        assertEquals(5002L, perfs.single().block.id)
        assertEquals(120.0, perfs.single().top ?: 0.0, 0.001)
    }

    @Test
    fun `clusterMatchingComplexBlocks and hydrateSessionBlocksForEditor disambiguate duplicate complex clusters and preserve sourceDailyRoutineId`() {
        val complex = AvailableBlock(
            id = 60L,
            title = "Front Squat Wave",
            instructions = "",
            exercises = listOf(AvailableBlockExercise(1L, "Back Squat", true)),
            trackedPrs = emptyList()
        )
        val session = SessionWithBlocks(
            session = Session(
                id = 600L,
                cycleId = 1L,
                date = LocalDate.of(2026, 12, 3),
                title = "Double Complex Day",
                dailyRoutineId = null
            ),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(
                        id = 6001L, sessionId = 600L, position = 0, name = "Back Squat",
                        kind = BlockKind.STRENGTH, mainExerciseId = 1L, routineId = 60L,
                        subBlock = "Front Squat Wave", dailyRoutineId = 801L
                    ),
                    sets = listOf(BlockSet(blockId = 6001L, position = 0, reps = 3, weight = 100.0))
                ),
                BlockWithSets(
                    block = SessionBlock(
                        id = 6002L, sessionId = 600L, position = 1, name = "Burpees",
                        kind = BlockKind.GYMNASTICS, format = STANDALONE_EXERCISE_SESSION_FORMAT,
                        mainExerciseId = 3L, dailyRoutineId = 801L
                    ),
                    sets = listOf(BlockSet(blockId = 6002L, position = 0, reps = 10))
                ),
                BlockWithSets(
                    block = SessionBlock(
                        id = 6003L, sessionId = 600L, position = 2, name = "Back Squat",
                        kind = BlockKind.STRENGTH, mainExerciseId = 1L, routineId = 60L,
                        subBlock = "Front Squat Wave", dailyRoutineId = 802L
                    ),
                    sets = listOf(BlockSet(blockId = 6003L, position = 0, reps = 3, weight = 115.0))
                )
            )
        )

        val clusters = AvailableBlockCodec.clusterMatchingComplexBlocks(session.blocks) { bws ->
            AvailableBlockCodec.matchesAvailableBlock(bws.block, complex)
        }
        assertEquals(2, clusters.size)
        assertEquals(6001L, clusters[0].single().block.id)
        assertEquals(6003L, clusters[1].single().block.id)

        val hydrated = AvailableBlockCodec.hydrateSessionBlocksForEditor(
            session = session,
            availableBlocks = listOf(complex),
            exercises = listOf(backSquat, burpees),
            sessionRepMaxes = emptyList()
        )
        assertEquals(3, hydrated.simplifiedBlocks.size)
        assertEquals(801L, hydrated.simplifiedBlocks[0].sourceDailyRoutineId)
        assertEquals(801L, hydrated.simplifiedBlocks[1].sourceDailyRoutineId)
        assertEquals(802L, hydrated.simplifiedBlocks[2].sourceDailyRoutineId)
    }

    @Test
    fun `hydrateSessionBlocksForEditor keeps sourceDailyRoutineId null on ad-hoc block in mixed routine session`() {
        val mixedSession = SessionWithBlocks(
            session = Session(
                id = 601L,
                cycleId = 1L,
                date = LocalDate.of(2026, 12, 4),
                title = "Routine Day",
                dailyRoutineId = 801L
            ),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(
                        id = 6011L, sessionId = 601L, position = 0, name = "Back Squat",
                        kind = BlockKind.STRENGTH, format = STANDALONE_EXERCISE_SESSION_FORMAT,
                        mainExerciseId = 1L, dailyRoutineId = 801L
                    ),
                    sets = listOf(BlockSet(blockId = 6011L, position = 0, reps = 5, weight = 120.0))
                ),
                BlockWithSets(
                    block = SessionBlock(
                        id = 6012L, sessionId = 601L, position = 1, name = "Burpees",
                        kind = BlockKind.GYMNASTICS, format = STANDALONE_EXERCISE_SESSION_FORMAT,
                        mainExerciseId = 3L, dailyRoutineId = null
                    ),
                    sets = listOf(BlockSet(blockId = 6012L, position = 0, reps = 15))
                )
            )
        )
        val hydrated = AvailableBlockCodec.hydrateSessionBlocksForEditor(
            session = mixedSession,
            availableBlocks = emptyList(),
            exercises = listOf(backSquat, burpees),
            sessionRepMaxes = emptyList()
        )
        assertEquals(2, hydrated.simplifiedBlocks.size)
        assertEquals(801L, hydrated.simplifiedBlocks[0].sourceDailyRoutineId)
        assertNull(hydrated.simplifiedBlocks[1].sourceDailyRoutineId)
    }
}
