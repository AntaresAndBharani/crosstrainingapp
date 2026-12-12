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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DailyRoutineCodecTest {

    private val snatch = Exercise(1L, "Snatch", ExerciseCategory.BARBELL, MetricType.WEIGHT, "kg", true)
    private val backSquat = Exercise(2L, "Back Squat", ExerciseCategory.BARBELL, MetricType.WEIGHT, "kg", true)
    private val pullUps = Exercise(3L, "Pull-ups", ExerciseCategory.GYMNASTICS, MetricType.REPS, "reps", false)

    private val snatchComplexBlock = AvailableBlock(
        id = 10L,
        title = "Snatch Balance Complex",
        instructions = "E4MOM: Snatch Balance + Snatch + Hang Snatch",
        exercises = listOf(AvailableBlockExercise(snatch.id, snatch.name, true)),
        trackedPrs = listOf(TrackedPrSlot(snatch.id, snatch.name, 2))
    )

    @Test
    fun `toRoutineWithBlocks and fromRoutineWithBlocks round-trip mixed Blocks and Exercises with notes and PRs`() {
        val routine = DailyRoutine(
            id = 55L,
            title = "Monday Full Session",
            notes = "Heavy snatch complex + squat strength & pull",
            items = listOf(
                DailyRoutineItem.BlockRef(
                    blockId = snatchComplexBlock.id,
                    blockTitle = snatchComplexBlock.title,
                    resolvedBlock = snatchComplexBlock
                ),
                DailyRoutineItem.StandaloneExercise(
                    exerciseId = backSquat.id,
                    exerciseName = backSquat.name,
                    note = "4x8 @ RPE 8",
                    defaultTrackedPrs = listOf(TrackedPrSlot(backSquat.id, backSquat.name, 5)),
                    resolvedExercise = backSquat
                ),
                DailyRoutineItem.StandaloneExercise(
                    exerciseId = pullUps.id,
                    exerciseName = pullUps.name,
                    note = "4xMax weighted",
                    defaultTrackedPrs = emptyList(),
                    resolvedExercise = pullUps
                )
            )
        )

        val rwb = DailyRoutineCodec.toRoutineWithBlocks(routine)
        assertEquals(DAILY_ROUTINE_FORMAT, rwb.routine.defaultFormat)
        assertTrue(DailyRoutineCodec.isDailyRoutine(rwb))
        assertEquals(3, rwb.blocks.size)
        assertEquals(DAILY_ROUTINE_BLOCK_ITEM_FORMAT, rwb.blocks[0].format)
        assertEquals(DAILY_ROUTINE_EXERCISE_ITEM_FORMAT, rwb.blocks[1].format)
        assertNull(RoutineTargetCodec.decodeHeaderSlots(rwb.blocks[1].notes, 1))
        assertEquals("4x8 @ RPE 8", RoutineTargetCodec.extractCleanNotes(rwb.blocks[1].notes))

        val decoded = DailyRoutineCodec.fromRoutineWithBlocks(
            rwb = rwb,
            availableBlocks = listOf(snatchComplexBlock),
            exercises = listOf(snatch, backSquat, pullUps)
        )
        assertEquals(55L, decoded.id)
        assertEquals("Monday Full Session", decoded.title)
        assertEquals("Heavy snatch complex + squat strength & pull", decoded.notes)
        assertEquals(0, decoded.missingBlockCount)
        assertEquals(1, decoded.blockCount)
        assertEquals(2, decoded.exerciseCount)
        assertEquals(2, decoded.totalTrackedPrCount)

        val item0 = decoded.items[0] as DailyRoutineItem.BlockRef
        assertEquals(10L, item0.blockId)
        assertEquals("Snatch Balance Complex", item0.blockTitle)

        val item1 = decoded.items[1] as DailyRoutineItem.StandaloneExercise
        assertEquals(backSquat.id, item1.exerciseId)
        assertEquals("Back Squat", item1.exerciseName)
        assertEquals("4x8 @ RPE 8", item1.note)
        assertEquals(listOf(5), item1.defaultTrackedPrs.map { it.rmReps })
    }

    @Test
    fun `deleted AvailableBlock is omitted from active DailyRoutine items and increments missingBlockCount`() {
        val rwb = DailyRoutineCodec.toRoutineWithBlocks(
            DailyRoutine(
                id = 70L,
                title = "Missing Block Check",
                notes = "",
                items = listOf(
                    DailyRoutineItem.BlockRef(999L, "Deleted Block", null),
                    DailyRoutineItem.StandaloneExercise(backSquat.id, backSquat.name, "3x5", emptyList(), backSquat)
                )
            )
        )

        val decoded = DailyRoutineCodec.fromRoutineWithBlocks(
            rwb = rwb,
            availableBlocks = listOf(snatchComplexBlock),
            exercises = listOf(backSquat)
        )
        assertEquals(1, decoded.missingBlockCount)
        assertEquals(1, decoded.items.size)
        assertTrue(decoded.items[0] is DailyRoutineItem.StandaloneExercise)
    }

    @Test
    fun `routineNaturalKey namespaces DailyRoutine separately from AvailableBlock even with identical title`() {
        val drKey = DailyRoutineCodec.routineNaturalKey("Monday Clean", DAILY_ROUTINE_FORMAT)
        val abKey = DailyRoutineCodec.routineNaturalKey("Monday Clean", AVAILABLE_BLOCK_FORMAT)
        assertNotEquals(drKey, abKey)
        assertEquals("dr:monday clean", drKey)
        assertEquals("ab:monday clean", abKey)
    }

    @Test
    fun `resolveLastExerciseSession unifies history across routine and standalone logs and excludes edited session`() {
        val earlier = SessionWithBlocks(
            session = Session(id = 1L, cycleId = 1L, date = LocalDate.of(2026, 11, 10), title = "Ad-hoc Squat"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(
                        id = 10L, sessionId = 1L, position = 0, name = "Back Squat",
                        kind = BlockKind.STRENGTH, format = STANDALONE_EXERCISE_SESSION_FORMAT,
                        mainExerciseId = backSquat.id
                    ),
                    sets = listOf(
                        BlockSet(blockId = 10L, position = 0, reps = 1, weight = 90.0),
                        BlockSet(blockId = 10L, position = 1, reps = 1, weight = 95.0)
                    )
                )
            )
        )
        val newerEdited = SessionWithBlocks(
            session = Session(id = 2L, cycleId = 1L, date = LocalDate.of(2026, 11, 14), title = "Monday Full Session"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(
                        id = 20L, sessionId = 2L, position = 0, name = "Back Squat",
                        kind = BlockKind.STRENGTH, format = STANDALONE_EXERCISE_SESSION_FORMAT,
                        mainExerciseId = backSquat.id
                    ),
                    sets = listOf(
                        BlockSet(blockId = 20L, position = 0, reps = 1, weight = 100.0)
                    )
                )
            )
        )

        val latest = DailyRoutineCodec.resolveLastExerciseSession(
            exercise = backSquat,
            sessions = listOf(earlier, newerEdited),
            weightUnit = "kg"
        )!!
        assertEquals("2026-11-14", latest.dateIso)
        assertEquals(listOf(100.0), latest.weights)

        val excluded = DailyRoutineCodec.resolveLastExerciseSession(
            exercise = backSquat,
            sessions = listOf(earlier, newerEdited),
            weightUnit = "kg",
            excludeSessionId = 2L
        )!!
        assertEquals("2026-11-10", excluded.dateIso)
        assertEquals(listOf(90.0, 95.0), excluded.weights)
    }

    @Test
    fun `resolveDefaultTrackedPrSlotsForExercise combines defaults history and tracksRepMax fallback`() {
        val historical = listOf(
            RepMax(id = 1L, exerciseId = backSquat.id, reps = 5, weight = 100.0, date = LocalDate.of(2026, 11, 1))
        )
        val withHistory = DailyRoutineCodec.resolveDefaultTrackedPrSlotsForExercise(
            exercise = backSquat,
            defaultTrackedPrs = emptyList(),
            repMaxes = historical
        )
        assertEquals(listOf(5), withHistory.map { it.rmReps })

        val freshTrackable = DailyRoutineCodec.resolveDefaultTrackedPrSlotsForExercise(
            exercise = snatch,
            defaultTrackedPrs = emptyList(),
            repMaxes = emptyList()
        )
        assertEquals(listOf(1), freshTrackable.map { it.rmReps })

        val nonPrExercise = DailyRoutineCodec.resolveDefaultTrackedPrSlotsForExercise(
            exercise = pullUps,
            defaultTrackedPrs = emptyList(),
            repMaxes = emptyList()
        )
        assertTrue(nonPrExercise.isEmpty())
    }

    @Test
    fun `computeDailyRoutineProgress aggregates unified Block and Exercise metrics with trends and PR badges`() {
        val routine = DailyRoutine(
            id = 55L,
            title = "Monday Full Session",
            notes = "",
            items = listOf(
                DailyRoutineItem.BlockRef(snatchComplexBlock.id, snatchComplexBlock.title, snatchComplexBlock),
                DailyRoutineItem.StandaloneExercise(backSquat.id, backSquat.name, "4x8", emptyList(), backSquat),
                DailyRoutineItem.StandaloneExercise(pullUps.id, pullUps.name, "4xMax", emptyList(), pullUps)
            )
        )
        val s1 = SessionWithBlocks(
            session = Session(id = 1L, cycleId = 1L, date = LocalDate.of(2026, 11, 10), title = "Monday Full Session"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(
                        id = 11L, sessionId = 1L, position = 0, name = "Snatch",
                        mainExerciseId = snatch.id, routineId = snatchComplexBlock.id, subBlock = snatchComplexBlock.title
                    ),
                    sets = listOf(BlockSet(blockId = 11L, position = 0, reps = 1, weight = 30.0))
                ),
                BlockWithSets(
                    block = SessionBlock(
                        id = 12L, sessionId = 1L, position = 1, name = "Back Squat",
                        format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = backSquat.id
                    ),
                    sets = listOf(BlockSet(blockId = 12L, position = 0, reps = 1, weight = 95.0))
                )
            )
        )
        val s2 = SessionWithBlocks(
            session = Session(id = 2L, cycleId = 1L, date = LocalDate.of(2026, 11, 14), title = "Monday Full Session"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(
                        id = 21L, sessionId = 2L, position = 0, name = "Snatch",
                        mainExerciseId = snatch.id, routineId = snatchComplexBlock.id, subBlock = snatchComplexBlock.title
                    ),
                    sets = listOf(
                        BlockSet(blockId = 21L, position = 0, reps = 1, weight = 30.0),
                        BlockSet(blockId = 21L, position = 1, reps = 1, weight = 32.5)
                    )
                ),
                BlockWithSets(
                    block = SessionBlock(
                        id = 22L, sessionId = 2L, position = 1, name = "Back Squat",
                        format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = backSquat.id
                    ),
                    sets = listOf(
                        BlockSet(blockId = 22L, position = 0, reps = 1, weight = 90.0),
                        BlockSet(blockId = 22L, position = 1, reps = 1, weight = 100.0)
                    )
                )
            )
        )
        val rms = listOf(
            RepMax(id = 1L, exerciseId = snatch.id, reps = 2, weight = 35.0, date = LocalDate.of(2026, 11, 14)),
            RepMax(id = 2L, exerciseId = backSquat.id, reps = 5, weight = 100.0, date = LocalDate.of(2026, 11, 14))
        )

        val progress = DailyRoutineCodec.computeDailyRoutineProgress(
            routine = routine,
            sessions = listOf(s1, s2),
            repMaxes = rms,
            exercises = listOf(snatch, backSquat, pullUps),
            weightUnit = "kg"
        )
        assertEquals(3, progress.size)

        val snatchItem = progress[0]
        assertEquals(DailyRoutineItemType.BLOCK, snatchItem.itemType)
        assertEquals(32.5, snatchItem.lastTop!!, 0.001)
        assertEquals(2.5, snatchItem.topDelta!!, 0.001)
        assertEquals(ConstituentTrendDirection.UP, snatchItem.trendDirection)
        assertTrue(snatchItem.bestPrBadges.any { it.contains("2RM Snatch: 35 kg") })

        val squatItem = progress[1]
        assertEquals(DailyRoutineItemType.EXERCISE, squatItem.itemType)
        assertEquals(100.0, squatItem.allTimeTop!!, 0.001)
        assertEquals(5.0, squatItem.topDelta!!, 0.001)
        assertEquals(ConstituentTrendDirection.UP, squatItem.trendDirection)
        assertTrue(squatItem.bestPrBadges.any { it.contains("5RM Back Squat: 100 kg") })

        val unloggedPullups = progress[2]
        assertNull(unloggedPullups.allTimeTop)
        assertEquals(ConstituentTrendDirection.NONE, unloggedPullups.trendDirection)
        assertTrue(unloggedPullups.performances.isEmpty())
    }

    @Test
    fun `toRoutineWithBlocks and fromRoutineWithBlocks round-trip optional multi-metric targets on Exercise and Block items while keeping unset clean`() {
        val airBike = Exercise(4L, "Air Bike", ExerciseCategory.MACHINE, MetricType.CALORIES, "cal", false)
        val routine = DailyRoutine(
            id = 88L,
            title = "Engine + Snatch",
            notes = "Target routine",
            items = listOf(
                DailyRoutineItem.BlockRef(
                    blockId = snatchComplexBlock.id,
                    blockTitle = snatchComplexBlock.title,
                    resolvedBlock = snatchComplexBlock,
                    targetSetsCount = 5,
                    exerciseTargets = mapOf(
                        snatch.id to RoutineExerciseTargetSpec(
                            metric = ExerciseTargetMetric.REPS,
                            mode = TargetMode.FIXED,
                            fixedValue = 3,
                            perSetValues = listOf(3, 3, 3, 3, 3)
                        )
                    ),
                    exerciseTargetsByName = mapOf(
                        "snatch" to RoutineExerciseTargetSpec(
                            metric = ExerciseTargetMetric.REPS,
                            mode = TargetMode.FIXED,
                            fixedValue = 3,
                            perSetValues = listOf(3, 3, 3, 3, 3)
                        )
                    )
                ),
                DailyRoutineItem.StandaloneExercise(
                    exerciseId = airBike.id,
                    exerciseName = airBike.name,
                    note = "Hold steady wattage",
                    defaultTrackedPrs = emptyList(),
                    resolvedExercise = airBike,
                    targetSetsCount = 4,
                    targetSpec = RoutineExerciseTargetSpec(
                        metric = ExerciseTargetMetric.CALORIES,
                        mode = TargetMode.PER_SET,
                        fixedValue = 15,
                        perSetValues = listOf(15, 15, 12, 0)
                    )
                ),
                DailyRoutineItem.StandaloneExercise(
                    exerciseId = pullUps.id,
                    exerciseName = pullUps.name,
                    note = "Unset targets",
                    defaultTrackedPrs = emptyList(),
                    resolvedExercise = pullUps
                )
            )
        )

        val rwb = DailyRoutineCodec.toRoutineWithBlocks(routine)
        assertEquals(5, rwb.blocks[0].setsCount)
        assertEquals("3", rwb.blocks[0].targetRepsScheme)
        assertTrue(RoutineTargetCodec.hasStructuredHeader(rwb.blocks[0].notes))

        assertEquals(4, rwb.blocks[1].setsCount)
        assertEquals("15-15-12-0 cal", rwb.blocks[1].targetRepsScheme)
        assertTrue(RoutineTargetCodec.hasStructuredHeader(rwb.blocks[1].notes))
        assertEquals("Hold steady wattage", RoutineTargetCodec.extractCleanNotes(rwb.blocks[1].notes))

        // Unset item omits [rb_v2=...] completely
        assertEquals(1, rwb.blocks[2].setsCount)
        assertEquals("", rwb.blocks[2].targetRepsScheme)
        assertFalse(RoutineTargetCodec.hasStructuredHeader(rwb.blocks[2].notes))

        val decoded = DailyRoutineCodec.fromRoutineWithBlocks(
            rwb = rwb,
            availableBlocks = listOf(snatchComplexBlock),
            exercises = listOf(snatch, backSquat, pullUps, airBike)
        )
        val decBlock = decoded.items[0] as DailyRoutineItem.BlockRef
        assertTrue(decBlock.hasConfiguredTargets)
        assertEquals(5, decBlock.targetSetsCount)
        assertEquals(3, decBlock.exerciseTargets[snatch.id]!!.fixedValue)

        val decBike = decoded.items[1] as DailyRoutineItem.StandaloneExercise
        assertTrue(decBike.hasConfiguredTarget)
        assertEquals(4, decBike.targetSetsCount)
        assertEquals(ExerciseTargetMetric.CALORIES, decBike.targetSpec!!.metric)
        assertEquals(listOf(15, 15, 12, 0), decBike.targetSpec!!.perSetValues)
        assertEquals("Hold steady wattage", decBike.note)

        val decPullUps = decoded.items[2] as DailyRoutineItem.StandaloneExercise
        assertFalse(decPullUps.hasConfiguredTarget)
        assertNull(decPullUps.targetSetsCount)
        assertNull(decPullUps.targetSpec)
    }

    @Test
    fun `resolveLastExerciseSession and computeDailyRoutineProgress handle bodyweight reps and conditioning metrics`() {
        val airBike = Exercise(4L, "Air Bike", ExerciseCategory.MACHINE, MetricType.CALORIES, "cal", false)
        val routine = DailyRoutine(
            id = 99L,
            title = "Mixed Engine",
            notes = "",
            items = listOf(
                DailyRoutineItem.StandaloneExercise(pullUps.id, pullUps.name, resolvedExercise = pullUps),
                DailyRoutineItem.StandaloneExercise(airBike.id, airBike.name, resolvedExercise = airBike)
            )
        )

        val d1 = LocalDate.of(2026, 11, 10)
        val d2 = LocalDate.of(2026, 11, 14)
        val s1 = SessionWithBlocks(
            session = Session(id = 1L, cycleId = 1L, date = d1, title = "Mixed Engine"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(
                        id = 10L, sessionId = 1L, position = 0, name = "Pull-ups",
                        format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = pullUps.id,
                        notes = "[log_metric=REPS]"
                    ),
                    sets = listOf(
                        BlockSet(blockId = 10L, position = 0, reps = 10, weight = null),
                        BlockSet(blockId = 10L, position = 1, reps = 12, weight = null)
                    )
                ),
                BlockWithSets(
                    block = SessionBlock(
                        id = 11L, sessionId = 1L, position = 1, name = "Air Bike",
                        format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = airBike.id,
                        notes = "[log_metric=CALORIES]"
                    ),
                    sets = listOf(
                        BlockSet(blockId = 11L, position = 0, reps = 1, metricValue = 15.0)
                    )
                )
            )
        )
        val s2 = SessionWithBlocks(
            session = Session(id = 2L, cycleId = 1L, date = d2, title = "Mixed Engine"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(
                        id = 20L, sessionId = 2L, position = 0, name = "Pull-ups",
                        format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = pullUps.id,
                        notes = "[log_metric=REPS]"
                    ),
                    sets = listOf(
                        BlockSet(blockId = 20L, position = 0, reps = 14, weight = null),
                        BlockSet(blockId = 20L, position = 1, reps = 15, weight = null)
                    )
                ),
                BlockWithSets(
                    block = SessionBlock(
                        id = 21L, sessionId = 2L, position = 1, name = "Air Bike",
                        format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = airBike.id,
                        notes = "[log_metric=CALORIES]"
                    ),
                    sets = listOf(
                        BlockSet(blockId = 21L, position = 0, reps = 1, metricValue = 20.0),
                        BlockSet(blockId = 21L, position = 1, reps = 1, metricValue = 18.0)
                    )
                )
            )
        )

        val lastPullUps = DailyRoutineCodec.resolveLastExerciseSession(pullUps, listOf(s1, s2), "kg")!!
        assertEquals(ExerciseTargetMetric.REPS, lastPullUps.loggedMetric)
        assertEquals(listOf(14, 15), lastPullUps.reps)
        assertEquals(15.0, lastPullUps.topWeight!!, 0.001)
        assertEquals("14 · 15 reps", lastPullUps.setWeightsSummary)

        val lastBike = DailyRoutineCodec.resolveLastExerciseSession(airBike, listOf(s1, s2), "kg")!!
        assertEquals(ExerciseTargetMetric.CALORIES, lastBike.loggedMetric)
        assertEquals(listOf(20.0, 18.0), lastBike.metricValues)
        assertEquals(20.0, lastBike.topWeight!!, 0.001)
        assertEquals("20 · 18 cal", lastBike.setWeightsSummary)

        val summaries = DailyRoutineCodec.computeDailyRoutineProgress(
            routine = routine,
            sessions = listOf(s1, s2),
            repMaxes = emptyList(),
            exercises = listOf(pullUps, airBike),
            weightUnit = "kg"
        )
        assertEquals("reps", summaries[0].unit)
        assertEquals(15.0, summaries[0].lastTop!!, 0.001)
        assertEquals(3.0, summaries[0].topDelta!!, 0.001)
        assertEquals(ConstituentTrendDirection.UP, summaries[0].trendDirection)

        assertEquals("cal", summaries[1].unit)
        assertEquals(20.0, summaries[1].lastTop!!, 0.001)
        assertEquals(5.0, summaries[1].topDelta!!, 0.001)
        assertEquals(ConstituentTrendDirection.UP, summaries[1].trendDirection)
    }

    @Test
    fun `computeDailyRoutineProgress isolates same exercise across routines and ad-hoc workouts while keeping all-time PR badges`() {
        val routineA = DailyRoutine(
            id = 101L,
            title = "Routine A",
            notes = "",
            items = listOf(
                DailyRoutineItem.BlockRef(snatchComplexBlock.id, snatchComplexBlock.title, snatchComplexBlock),
                DailyRoutineItem.StandaloneExercise(backSquat.id, backSquat.name, "5x5", emptyList(), backSquat)
            )
        )
        val routineB = DailyRoutine(
            id = 102L,
            title = "Routine B",
            notes = "",
            items = listOf(
                DailyRoutineItem.BlockRef(snatchComplexBlock.id, snatchComplexBlock.title, snatchComplexBlock),
                DailyRoutineItem.StandaloneExercise(backSquat.id, backSquat.name, "5x5", emptyList(), backSquat)
            )
        )

        val d1 = LocalDate.of(2026, 11, 1)
        val d2 = LocalDate.of(2026, 11, 5)
        val d3 = LocalDate.of(2026, 11, 8)
        val d4 = LocalDate.of(2026, 11, 10)

        val sessions = listOf(
            SessionWithBlocks(
                session = Session(id = 1L, cycleId = 1L, date = d1, title = "Routine A", dailyRoutineId = 101L),
                blocks = listOf(
                    BlockWithSets(
                        SessionBlock(id = 11L, sessionId = 1L, position = 0, name = "Snatch", mainExerciseId = snatch.id, routineId = snatchComplexBlock.id, subBlock = snatchComplexBlock.title, dailyRoutineId = 101L),
                        listOf(BlockSet(blockId = 11L, position = 0, reps = 2, weight = 40.0))
                    ),
                    BlockWithSets(
                        SessionBlock(id = 12L, sessionId = 1L, position = 1, name = "Back Squat", format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = backSquat.id, dailyRoutineId = 101L),
                        listOf(BlockSet(blockId = 12L, position = 0, reps = 5, weight = 100.0))
                    )
                )
            ),
            SessionWithBlocks(
                session = Session(id = 2L, cycleId = 1L, date = d2, title = "Routine B", dailyRoutineId = 102L),
                blocks = listOf(
                    BlockWithSets(
                        SessionBlock(id = 21L, sessionId = 2L, position = 0, name = "Snatch", mainExerciseId = snatch.id, routineId = snatchComplexBlock.id, subBlock = snatchComplexBlock.title, dailyRoutineId = 102L),
                        listOf(BlockSet(blockId = 21L, position = 0, reps = 2, weight = 75.0))
                    ),
                    BlockWithSets(
                        SessionBlock(id = 22L, sessionId = 2L, position = 1, name = "Back Squat", format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = backSquat.id, dailyRoutineId = 102L),
                        listOf(BlockSet(blockId = 22L, position = 0, reps = 5, weight = 150.0))
                    )
                )
            ),
            SessionWithBlocks(
                session = Session(id = 3L, cycleId = 1L, date = d3, title = "Custom Workout", dailyRoutineId = null),
                blocks = listOf(
                    BlockWithSets(
                        SessionBlock(id = 31L, sessionId = 3L, position = 0, name = "Snatch", mainExerciseId = snatch.id, routineId = snatchComplexBlock.id, subBlock = snatchComplexBlock.title),
                        listOf(BlockSet(blockId = 31L, position = 0, reps = 1, weight = 85.0))
                    ),
                    BlockWithSets(
                        SessionBlock(id = 32L, sessionId = 3L, position = 1, name = "Back Squat", format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = backSquat.id),
                        listOf(BlockSet(blockId = 32L, position = 0, reps = 1, weight = 180.0))
                    )
                )
            ),
            SessionWithBlocks(
                session = Session(id = 4L, cycleId = 1L, date = d4, title = "Routine A", dailyRoutineId = 101L),
                blocks = listOf(
                    BlockWithSets(
                        SessionBlock(id = 41L, sessionId = 4L, position = 0, name = "Snatch", mainExerciseId = snatch.id, routineId = snatchComplexBlock.id, subBlock = snatchComplexBlock.title, dailyRoutineId = 101L),
                        listOf(BlockSet(blockId = 41L, position = 0, reps = 2, weight = 45.0))
                    ),
                    BlockWithSets(
                        SessionBlock(id = 42L, sessionId = 4L, position = 1, name = "Back Squat", format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = backSquat.id, dailyRoutineId = 101L),
                        listOf(BlockSet(blockId = 42L, position = 0, reps = 5, weight = 105.0))
                    )
                )
            )
        )
        val repMaxes = listOf(
            RepMax(id = 1L, exerciseId = snatch.id, reps = 1, weight = 85.0, date = d3, sessionId = 3L),
            RepMax(id = 2L, exerciseId = backSquat.id, reps = 1, weight = 180.0, date = d3, sessionId = 3L)
        )

        val progressA = DailyRoutineCodec.computeDailyRoutineProgress(
            routine = routineA,
            sessions = sessions,
            repMaxes = repMaxes,
            exercises = listOf(snatch, backSquat),
            weightUnit = "kg"
        )
        assertEquals(2, progressA.size)
        // Routine A saw 40 -> 45 on snatch complex (75 and 85 ignored for trends/top, global 1RM PR preserved)
        assertEquals(2, progressA[0].dayPerformances.size)
        assertEquals(45.0, progressA[0].lastTop!!, 0.001)
        assertEquals(45.0, progressA[0].allTimeTop!!, 0.001)
        assertEquals(5.0, progressA[0].topDelta!!, 0.001)
        assertTrue(progressA[0].bestPrBadges.any { it.contains("1RM Snatch: 85 kg") })

        // Routine A saw 100 -> 105 on squat standalone (150 and 180 ignored, global 1RM PR preserved)
        assertEquals(2, progressA[1].dayPerformances.size)
        assertEquals(105.0, progressA[1].lastTop!!, 0.001)
        assertEquals(105.0, progressA[1].allTimeTop!!, 0.001)
        assertEquals(5.0, progressA[1].topDelta!!, 0.001)
        assertTrue(progressA[1].bestPrBadges.any { it.contains("1RM Back Squat: 180 kg") })

        val progressB = DailyRoutineCodec.computeDailyRoutineProgress(
            routine = routineB,
            sessions = sessions,
            repMaxes = repMaxes,
            exercises = listOf(snatch, backSquat),
            weightUnit = "kg"
        )
        assertEquals(1, progressB[0].dayPerformances.size)
        assertEquals(75.0, progressB[0].lastTop!!, 0.001)
        assertEquals(1, progressB[1].dayPerformances.size)
        assertEquals(150.0, progressB[1].lastTop!!, 0.001)
    }

    @Test
    fun `computeDailyRoutineProgress isolates complex role from standalone exercise role within same Daily Routine`() {
        val squatComplex = AvailableBlock(
            id = 88L,
            title = "Front Squat Wave",
            instructions = "",
            exercises = listOf(AvailableBlockExercise(backSquat.id, backSquat.name, true)),
            trackedPrs = emptyList()
        )
        val routineWithBoth = DailyRoutine(
            id = 201L,
            title = "Quad Focus",
            notes = "",
            items = listOf(
                DailyRoutineItem.BlockRef(squatComplex.id, squatComplex.title, squatComplex),
                DailyRoutineItem.StandaloneExercise(backSquat.id, backSquat.name, "Backoff", emptyList(), backSquat)
            )
        )
        // Session logs ONLY the complex block (does NOT log standalone Back Squat)
        val complexOnlySession = SessionWithBlocks(
            session = Session(id = 10L, cycleId = 1L, date = LocalDate.of(2026, 12, 1), title = "Quad Focus", dailyRoutineId = 201L),
            blocks = listOf(
                BlockWithSets(
                    SessionBlock(
                        id = 101L, sessionId = 10L, position = 0, name = "Back Squat",
                        kind = BlockKind.COMPLEX, format = "", mainExerciseId = backSquat.id,
                        routineId = squatComplex.id, subBlock = squatComplex.title, dailyRoutineId = 201L
                    ),
                    listOf(BlockSet(blockId = 101L, position = 0, reps = 3, weight = 135.0))
                )
            )
        )
        val progressComplexLogged = DailyRoutineCodec.computeDailyRoutineProgress(
            routine = routineWithBoth,
            sessions = listOf(complexOnlySession),
            repMaxes = emptyList(),
            exercises = listOf(backSquat),
            weightUnit = "kg"
        )
        assertEquals(1, progressComplexLogged[0].dayPerformances.size)
        assertEquals(135.0, progressComplexLogged[0].lastTop!!, 0.001)
        assertEquals(0, progressComplexLogged[1].dayPerformances.size)
        assertNull(progressComplexLogged[1].lastTop)

        // Session logs ONLY standalone Back Squat (does NOT log complex block)
        val standaloneOnlySession = SessionWithBlocks(
            session = Session(id = 11L, cycleId = 1L, date = LocalDate.of(2026, 12, 2), title = "Quad Focus", dailyRoutineId = 201L),
            blocks = listOf(
                BlockWithSets(
                    SessionBlock(
                        id = 111L, sessionId = 11L, position = 0, name = "Back Squat",
                        kind = BlockKind.STRENGTH, format = STANDALONE_EXERCISE_SESSION_FORMAT,
                        mainExerciseId = backSquat.id, dailyRoutineId = 201L
                    ),
                    listOf(BlockSet(blockId = 111L, position = 0, reps = 8, weight = 90.0))
                )
            )
        )
        val progressStandaloneLogged = DailyRoutineCodec.computeDailyRoutineProgress(
            routine = routineWithBoth,
            sessions = listOf(standaloneOnlySession),
            repMaxes = emptyList(),
            exercises = listOf(backSquat),
            weightUnit = "kg"
        )
        assertEquals(0, progressStandaloneLogged[0].dayPerformances.size)
        assertNull(progressStandaloneLogged[0].lastTop)
        assertEquals(1, progressStandaloneLogged[1].dayPerformances.size)
        assertEquals(90.0, progressStandaloneLogged[1].lastTop!!, 0.001)
    }

    @Test
    fun `computeDailyRoutineProgress pairs duplicate item slots independently via occurrenceIndex and preserves explicit dailyRoutineId across renames`() {
        val routine = DailyRoutine(
            id = 301L,
            title = "Double Wave Renamed",
            notes = "",
            items = listOf(
                DailyRoutineItem.BlockRef(snatchComplexBlock.id, snatchComplexBlock.title, snatchComplexBlock),
                DailyRoutineItem.StandaloneExercise(backSquat.id, backSquat.name, "Heavy", emptyList(), backSquat),
                DailyRoutineItem.BlockRef(snatchComplexBlock.id, snatchComplexBlock.title, snatchComplexBlock),
                DailyRoutineItem.StandaloneExercise(backSquat.id, backSquat.name, "Backoff", emptyList(), backSquat)
            )
        )
        val renamedSession = SessionWithBlocks(
            session = Session(id = 50L, cycleId = 1L, date = LocalDate.of(2026, 12, 4), title = "Hotel Workout", dailyRoutineId = 301L),
            blocks = listOf(
                BlockWithSets(
                    SessionBlock(id = 501L, sessionId = 50L, position = 0, name = "Snatch", mainExerciseId = snatch.id, routineId = snatchComplexBlock.id, subBlock = snatchComplexBlock.title, dailyRoutineId = 301L),
                    listOf(BlockSet(blockId = 501L, position = 0, reps = 2, weight = 60.0))
                ),
                BlockWithSets(
                    SessionBlock(id = 502L, sessionId = 50L, position = 1, name = "Back Squat", format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = backSquat.id, dailyRoutineId = 301L),
                    listOf(BlockSet(blockId = 502L, position = 0, reps = 3, weight = 140.0))
                ),
                BlockWithSets(
                    SessionBlock(id = 503L, sessionId = 50L, position = 2, name = "Snatch", mainExerciseId = snatch.id, routineId = snatchComplexBlock.id, subBlock = snatchComplexBlock.title, dailyRoutineId = 301L),
                    listOf(BlockSet(blockId = 503L, position = 0, reps = 2, weight = 45.0))
                ),
                BlockWithSets(
                    SessionBlock(id = 504L, sessionId = 50L, position = 3, name = "Back Squat", format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = backSquat.id, dailyRoutineId = 301L),
                    listOf(BlockSet(blockId = 504L, position = 0, reps = 8, weight = 100.0))
                )
            )
        )
        val unlinkedOtherSession = SessionWithBlocks(
            session = Session(id = 51L, cycleId = 1L, date = LocalDate.of(2026, 12, 5), title = "Different Routine", dailyRoutineId = null),
            blocks = listOf(
                BlockWithSets(
                    SessionBlock(id = 511L, sessionId = 51L, position = 0, name = "Back Squat", format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = backSquat.id),
                    listOf(BlockSet(blockId = 511L, position = 0, reps = 1, weight = 200.0))
                )
            )
        )

        val summaries = DailyRoutineCodec.computeDailyRoutineProgress(
            routine = routine,
            sessions = listOf(renamedSession, unlinkedOtherSession),
            repMaxes = emptyList(),
            exercises = listOf(snatch, backSquat),
            weightUnit = "kg"
        )
        assertEquals(4, summaries.size)
        assertEquals(60.0, summaries[0].lastTop!!, 0.001)
        assertEquals(140.0, summaries[1].lastTop!!, 0.001)
        assertEquals(45.0, summaries[2].lastTop!!, 0.001)
        assertEquals(100.0, summaries[3].lastTop!!, 0.001)
        assertEquals("4 Dec", DailyRoutineCodec.resolveLastDailyRoutineSessionDate(routine, listOf(renamedSession, unlinkedOtherSession)))
    }

    @Test
    fun `blockBelongsToDailyRoutine excludes ad-hoc blocks in mixed sessions while preserving legacy fallback`() {
        val rdl = Exercise(4L, "Romanian Deadlift", ExerciseCategory.BARBELL, MetricType.WEIGHT, "kg", true)
        val routine = DailyRoutine(
            id = 401L,
            title = "Lower Day",
            notes = "",
            items = listOf(
                DailyRoutineItem.StandaloneExercise(backSquat.id, backSquat.name, "5x5", emptyList(), backSquat),
                DailyRoutineItem.StandaloneExercise(rdl.id, rdl.name, "3x8", emptyList(), rdl)
            )
        )
        val d1 = LocalDate.of(2026, 12, 1)
        val d2 = LocalDate.of(2026, 12, 6)

        val baselineRoutineSession = SessionWithBlocks(
            session = Session(id = 40L, cycleId = 1L, date = d1, title = "Lower Day", dailyRoutineId = 401L),
            blocks = listOf(
                BlockWithSets(
                    SessionBlock(id = 4011L, sessionId = 40L, position = 0, name = "Back Squat", format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = backSquat.id, dailyRoutineId = 401L),
                    listOf(BlockSet(blockId = 4011L, position = 0, reps = 5, weight = 120.0))
                ),
                BlockWithSets(
                    SessionBlock(id = 4012L, sessionId = 40L, position = 1, name = "Romanian Deadlift", format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = rdl.id, dailyRoutineId = 401L),
                    listOf(BlockSet(blockId = 4012L, position = 0, reps = 8, weight = 90.0))
                )
            )
        )
        // Newer session where Back Squat was part of routine 401L, and RDL (200kg) was added ad-hoc (dailyRoutineId = null)
        val mixedSessionWithAdHoc = SessionWithBlocks(
            session = Session(id = 41L, cycleId = 1L, date = d2, title = "Lower Day", dailyRoutineId = 401L),
            blocks = listOf(
                BlockWithSets(
                    SessionBlock(id = 4111L, sessionId = 41L, position = 0, name = "Back Squat", format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = backSquat.id, dailyRoutineId = 401L),
                    listOf(BlockSet(blockId = 4111L, position = 0, reps = 5, weight = 125.0))
                ),
                BlockWithSets(
                    SessionBlock(id = 4112L, sessionId = 41L, position = 1, name = "Romanian Deadlift", format = STANDALONE_EXERCISE_SESSION_FORMAT, mainExerciseId = rdl.id, dailyRoutineId = null),
                    listOf(BlockSet(blockId = 4112L, position = 0, reps = 5, weight = 200.0))
                )
            )
        )

        assertFalse(
            DailyRoutineCodec.blockBelongsToDailyRoutine(
                session = mixedSessionWithAdHoc.session,
                block = mixedSessionWithAdHoc.blocks[1].block,
                routine = routine,
                sessionHasAnyExplicitBlockRoutine = true
            )
        )
        // Legacy session where no block has explicit dailyRoutineId still falls back to session.dailyRoutineId
        assertTrue(
            DailyRoutineCodec.blockBelongsToDailyRoutine(
                session = mixedSessionWithAdHoc.session,
                block = mixedSessionWithAdHoc.blocks[1].block,
                routine = routine,
                sessionHasAnyExplicitBlockRoutine = false
            )
        )

        val progress = DailyRoutineCodec.computeDailyRoutineProgress(
            routine = routine,
            sessions = listOf(baselineRoutineSession, mixedSessionWithAdHoc),
            repMaxes = emptyList(),
            exercises = listOf(backSquat, rdl),
            weightUnit = "kg"
        )
        // Back Squat updates to 125 kg from d2, while RDL stays at d1's 90 kg (never polluted by d2's ad-hoc 200 kg)
        assertEquals(125.0, progress[0].lastTop!!, 0.001)
        assertEquals(90.0, progress[1].lastTop!!, 0.001)
        assertEquals(1, progress[1].dayPerformances.size)

        val lastRdl = DailyRoutineCodec.resolveLastExerciseSession(
            exercise = rdl,
            sessions = listOf(baselineRoutineSession, mixedSessionWithAdHoc),
            routineFilter = routine
        )
        assertEquals(listOf(90.0), lastRdl!!.weights)
    }

    @Test
    fun `encodeAlternativesHeader and decodeRawAlternativesHeader match shared wire vector round-trip special chars and deduplicate`() {
        val frontSquat = Exercise(12L, "Front Squat, Pause", ExerciseCategory.BARBELL, MetricType.WEIGHT, "kg", true)
        val snatchPullBlock = AvailableBlock(
            id = 7L,
            title = "Snatch [Pull + Hang]",
            instructions = "Pull then hang",
            exercises = listOf(AvailableBlockExercise(20L, "Snatch Pull", true)),
            trackedPrs = listOf(TrackedPrSlot(20L, "Snatch Pull", 2))
        )
        val altEx = DailyRoutineAlternative.StandaloneExercise(
            exerciseId = frontSquat.id,
            exerciseName = frontSquat.name,
            note = "Tempo [3010]\nPause 2s",
            defaultTrackedPrs = listOf(TrackedPrSlot(frontSquat.id, frontSquat.name, 3)),
            resolvedExercise = frontSquat,
            targetSetsCount = 4,
            targetSpec = RoutineExerciseTargetSpec(ExerciseTargetMetric.REPS, TargetMode.PER_SET, 5, listOf(5, 5, 0, 3))
        )
        val altBlock = DailyRoutineAlternative.BlockRef(
            blockId = snatchPullBlock.id,
            blockTitle = snatchPullBlock.title,
            resolvedBlock = snatchPullBlock,
            targetSetsCount = 3,
            exerciseTargets = mapOf(
                20L to RoutineExerciseTargetSpec(ExerciseTargetMetric.REPS, TargetMode.FIXED, 2, listOf(2, 2, 2))
            )
        )
        val header = DailyRoutineCodec.encodeAlternativesHeader(listOf(altEx, altBlock))
        assertEquals(
            "[dr_alts=W3sidCI6IkUiLCJpZCI6MTIsIm4iOiJGcm9udCBTcXVhdCwgUGF1c2UiLCJudCI6IlRlbXBvIFszMDEwXVxuUGF1c2UgMnMiLCJwcnMiOlt7ImlkIjoxMiwibiI6IkZyb250IFNxdWF0LCBQYXVzZSIsInIiOjN9XSwic2MiOjQsInRzIjoiUkVQUzpQRVJfU0VUOjU6NS41LjAuMyJ9LHsidCI6IkIiLCJpZCI6NywibiI6IlNuYXRjaCBbUHVsbCArIEhhbmddIiwic2MiOjMsImV0IjpbeyJpZCI6MjAsIm4iOiJTbmF0Y2ggUHVsbCIsInMiOiJSRVBTOkZJWEVEOjI6Mi4yLjIifV19XQ]",
            header
        )

        val primary = DailyRoutineItem.StandaloneExercise(
            exerciseId = backSquat.id,
            exerciseName = backSquat.name,
            resolvedExercise = backSquat,
            alternatives = listOf(altEx, altBlock, altEx.copy())
        )
        val rwb = DailyRoutineCodec.toRoutineWithBlocks(DailyRoutine(500L, "Wire Parity", "", listOf(primary)))
        // Verify dedup removed duplicate altEx before persisting
        assertEquals(2, DailyRoutineCodec.decodeRawAlternativesHeader(rwb.blocks.single().notes).size)

        // Cross-device ID-mismatch resolves cleanly by case-insensitive name/title
        val remoteFrontSquat = frontSquat.copy(id = 912L)
        val remoteBlock = snatchPullBlock.copy(
            id = 907L,
            exercises = listOf(AvailableBlockExercise(920L, "Snatch Pull", true)),
            trackedPrs = listOf(TrackedPrSlot(920L, "Snatch Pull", 2))
        )
        val hydrated = DailyRoutineCodec.fromRoutineWithBlocks(
            rwb = rwb,
            availableBlocks = listOf(remoteBlock),
            exercises = listOf(backSquat, remoteFrontSquat, Exercise(920L, "Snatch Pull", ExerciseCategory.BARBELL))
        )
        val decPrimary = hydrated.items.single() as DailyRoutineItem.StandaloneExercise
        assertEquals(2, decPrimary.alternatives.size)
        val decExAlt = decPrimary.alternatives[0] as DailyRoutineAlternative.StandaloneExercise
        assertEquals(912L, decExAlt.exerciseId)
        assertEquals("Tempo [3010]\nPause 2s", decExAlt.note)
        assertEquals(listOf(5, 5, 0, 3), decExAlt.targetSpec!!.perSetValues)
        val decBlkAlt = decPrimary.alternatives[1] as DailyRoutineAlternative.BlockRef
        assertEquals(907L, decBlkAlt.blockId)
        assertEquals(2, decBlkAlt.exerciseTargets[920L]!!.fixedValue)

        // Missing alternative Complex increments missingBlockCount while keeping surviving items
        val deletedAltBlock = DailyRoutineCodec.fromRoutineWithBlocks(
            rwb = rwb,
            availableBlocks = emptyList(),
            exercises = listOf(backSquat, remoteFrontSquat)
        )
        assertEquals(1, deletedAltBlock.missingBlockCount)
        assertEquals(1, deletedAltBlock.items.single().alternatives.size)
    }

    @Test
    fun `compatible target inheritance promoteAlternativeToPrimary search filter and edit hydration work end-to-end`() {
        val frontSquat = Exercise(12L, "Front Squat", ExerciseCategory.BARBELL, MetricType.WEIGHT, "kg", true)
        val airBike = Exercise(13L, "Air Bike", ExerciseCategory.MACHINE, MetricType.CALORIES, "cal", false)
        val primarySquat = DailyRoutineItem.StandaloneExercise(
            exerciseId = backSquat.id,
            exerciseName = backSquat.name,
            resolvedExercise = backSquat,
            targetSetsCount = 4,
            targetSpec = RoutineExerciseTargetSpec(ExerciseTargetMetric.REPS, TargetMode.FIXED, 5, listOf(5, 5, 5, 5))
        )
        val compatibleAlt = DailyRoutineAlternative.StandaloneExercise(
            exerciseId = frontSquat.id,
            exerciseName = frontSquat.name,
            resolvedExercise = frontSquat
        )
        val incompatibleAlt = DailyRoutineAlternative.StandaloneExercise(
            exerciseId = airBike.id,
            exerciseName = airBike.name,
            resolvedExercise = airBike
        )

        val inheritedEff = DailyRoutineCodec.resolveEffectiveExerciseAlternativeTarget(primarySquat, compatibleAlt)
        assertTrue(inheritedEff.isInherited)
        assertEquals(4, inheritedEff.setsCount)
        assertEquals(5, inheritedEff.targetSpec!!.fixedValue)

        val incompatibleEff = DailyRoutineCodec.resolveEffectiveExerciseAlternativeTarget(primarySquat, incompatibleAlt)
        assertFalse(incompatibleEff.isInherited)
        assertNull(incompatibleEff.targetSpec)

        // Promoting compatible alt materializes inherited target onto new primary and rotates former primary into alt slot
        val slot = primarySquat.copy(alternatives = listOf(compatibleAlt, incompatibleAlt))
        val promoted = DailyRoutineCodec.promoteAlternativeToPrimary(slot, altIndex = 0) as DailyRoutineItem.StandaloneExercise
        assertEquals(frontSquat.id, promoted.exerciseId)
        assertEquals(4, promoted.targetSetsCount)
        assertEquals(5, promoted.targetSpec!!.fixedValue)
        assertEquals("Back Squat", (promoted.alternatives[0] as DailyRoutineAlternative.StandaloneExercise).exerciseName)

        // filterDailyRoutines matches alternative name and notes
        val routine = DailyRoutine(600L, "Lower A", "", listOf(slot))
        assertEquals(1, DailyRoutineCodec.filterDailyRoutines(listOf(routine), "Front Squat").size)
        assertEquals(0, DailyRoutineCodec.filterDailyRoutines(listOf(routine), "Bench").size)

        // Edit Session hydration pairs logged Front Squat back to slot 0 with activeSwapOptionKey
        val loggedAltBlock = AvailableBlock(
            id = 0L,
            title = "Front Squat",
            instructions = "",
            exercises = listOf(AvailableBlockExercise(frontSquat.id, frontSquat.name, true)),
            trackedPrs = emptyList()
        )
        val slotMatch = DailyRoutineCodec.resolveMatchingRoutineSlotForHydratedBlock(
            routine = routine,
            isStandaloneExercise = true,
            block = loggedAltBlock,
            claimedSlotIndices = emptySet()
        )
        assertNotNull(slotMatch)
        assertEquals(0, slotMatch!!.slotIndex)
        assertTrue(slotMatch.activeSwapOptionKey!!.startsWith("alt:"))
    }
}
