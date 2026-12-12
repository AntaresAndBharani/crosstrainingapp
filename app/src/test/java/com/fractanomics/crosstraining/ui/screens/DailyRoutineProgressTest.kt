package com.fractanomics.crosstraining.ui.screens

import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.BlockSet
import com.fractanomics.crosstraining.data.model.BlockWithSets
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.data.model.RepMax
import com.fractanomics.crosstraining.data.model.Routine
import com.fractanomics.crosstraining.data.model.Session
import com.fractanomics.crosstraining.data.model.SessionBlock
import com.fractanomics.crosstraining.data.model.SessionWithBlocks
import com.fractanomics.crosstraining.ui.formatBlockSetToken
import com.fractanomics.crosstraining.util.AVAILABLE_BLOCK_FORMAT
import com.fractanomics.crosstraining.util.AvailableBlock
import com.fractanomics.crosstraining.util.AvailableBlockExercise
import com.fractanomics.crosstraining.util.ConstituentTrendDirection
import com.fractanomics.crosstraining.util.DAILY_ROUTINE_FORMAT
import com.fractanomics.crosstraining.util.DailyRoutine
import com.fractanomics.crosstraining.util.DailyRoutineAlternative
import com.fractanomics.crosstraining.util.DailyRoutineCodec
import com.fractanomics.crosstraining.util.DailyRoutineItem
import com.fractanomics.crosstraining.util.DailyRoutineItemType
import com.fractanomics.crosstraining.util.STANDALONE_EXERCISE_SESSION_FORMAT
import com.fractanomics.crosstraining.util.TrackedPrSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DailyRoutineProgressTest {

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
        name = "Hip Thrust",
        category = ExerciseCategory.ACCESSORY,
        metricType = MetricType.WEIGHT,
        unit = "kg",
        tracksRepMax = false
    )

    @Test
    fun `deriveAvailableProgressModes places BY_DAILY_ROUTINE first and excludes BY_ROUTINE when only daily routines exist`() {
        val dailyOnly = listOf(Routine(id = 1L, name = "Upper Push", defaultFormat = DAILY_ROUTINE_FORMAT))
        val nonDaily = dailyOnly.filterNot { DailyRoutineCodec.isDailyRoutine(it) }
        assertTrue(nonDaily.isEmpty())

        val modes = deriveAvailableProgressModes(hasBlocks = nonDaily.isNotEmpty(), hasCycles = false)
        assertEquals(
            listOf(ProgressMode.BY_DAILY_ROUTINE, ProgressMode.BY_EXERCISE, ProgressMode.BODY_WEIGHT),
            modes
        )

        val mixed = dailyOnly + Routine(id = 2L, name = "Squat Wave", defaultFormat = AVAILABLE_BLOCK_FORMAT)
        val nonDailyMixed = mixed.filterNot { DailyRoutineCodec.isDailyRoutine(it) }
        assertEquals(listOf("Squat Wave"), nonDailyMixed.map { it.name })

        val fullModes = deriveAvailableProgressModes(hasBlocks = true, hasCycles = true)
        assertEquals(ProgressMode.BY_DAILY_ROUTINE, fullModes.first())
        assertEquals(ProgressMode.BY_ROUTINE, fullModes[1])
        assertEquals(ProgressMode.BY_EXERCISE, fullModes[2])
    }

    @Test
    fun `resolveDefaultSelectedDailyRoutine prefers most recently logged routine`() {
        val routineA = DailyRoutine(id = 10L, title = "Day A", notes = "", items = emptyList())
        val routineB = DailyRoutine(id = 20L, title = "Day B", notes = "", items = emptyList())
        val sessions = listOf(
            SessionWithBlocks(
                session = Session(id = 1L, cycleId = 1L, date = LocalDate.of(2026, 11, 10), title = "Day A"),
                blocks = emptyList()
            ),
            SessionWithBlocks(
                session = Session(id = 2L, cycleId = 1L, date = LocalDate.of(2026, 11, 14), title = "Day B"),
                blocks = emptyList()
            )
        )

        val selected = resolveDefaultSelectedDailyRoutine(listOf(routineA, routineB), sessions)
        assertEquals(20L, selected?.id)

        val fallback = resolveDefaultSelectedDailyRoutine(listOf(routineA, routineB), emptyList())
        assertEquals(10L, fallback?.id)
    }

    @Test
    fun `computeDailyRoutineProgress aggregates block and exercise trends PR badges and unlogged placeholders`() {
        val squatBlock = AvailableBlock(
            id = 5L,
            title = "Squat Wave",
            instructions = "3x5 heavy",
            exercises = listOf(AvailableBlockExercise(1L, "Back Squat", true)),
            trackedPrs = listOf(TrackedPrSlot(1L, "Back Squat", 5))
        )
        val routine = DailyRoutine(
            id = 30L,
            title = "Lower Day",
            notes = "",
            items = listOf(
                DailyRoutineItem.BlockRef(5L, "Squat Wave", squatBlock),
                DailyRoutineItem.StandaloneExercise(2L, "Romanian Deadlift", note = "3s eccentric"),
                DailyRoutineItem.StandaloneExercise(3L, "Hip Thrust", note = "")
            )
        )

        val day1 = LocalDate.of(2026, 11, 10)
        val day2 = LocalDate.of(2026, 11, 14)
        val sessions = listOf(
            SessionWithBlocks(
                session = Session(id = 101L, cycleId = 1L, date = day1, title = "Lower Day"),
                blocks = listOf(
                    BlockWithSets(
                        block = SessionBlock(
                            id = 1001L,
                            sessionId = 101L,
                            position = 0,
                            name = "Back Squat",
                            kind = BlockKind.STRENGTH,
                            mainExerciseId = 1L,
                            routineId = 5L,
                            subBlock = "Squat Wave"
                        ),
                        sets = listOf(BlockSet(blockId = 1001L, position = 0, reps = 5, weight = 100.0))
                    ),
                    // Standalone exercise logged inside this Daily Routine contributes to RDL trend
                    BlockWithSets(
                        block = SessionBlock(
                            id = 1002L,
                            sessionId = 101L,
                            position = 1,
                            name = "Romanian Deadlift",
                            kind = BlockKind.STRENGTH,
                            format = STANDALONE_EXERCISE_SESSION_FORMAT,
                            mainExerciseId = 2L
                        ),
                        sets = listOf(BlockSet(blockId = 1002L, position = 0, reps = 8, weight = 80.0))
                    )
                )
            ),
            // Separate workout outside this Daily Routine must NOT leak into Lower Day RDL trend
            SessionWithBlocks(
                session = Session(id = 103L, cycleId = 1L, date = day1.plusDays(1), title = "Upper Pull", dailyRoutineId = 99L),
                blocks = listOf(
                    BlockWithSets(
                        block = SessionBlock(
                            id = 1005L,
                            sessionId = 103L,
                            position = 0,
                            name = "Romanian Deadlift",
                            kind = BlockKind.STRENGTH,
                            format = STANDALONE_EXERCISE_SESSION_FORMAT,
                            mainExerciseId = 2L,
                            dailyRoutineId = 99L
                        ),
                        sets = listOf(BlockSet(blockId = 1005L, position = 0, reps = 5, weight = 140.0))
                    )
                )
            ),
            SessionWithBlocks(
                session = Session(id = 102L, cycleId = 1L, date = day2, title = "Lower Day", dailyRoutineId = 30L),
                blocks = listOf(
                    BlockWithSets(
                        block = SessionBlock(
                            id = 1003L,
                            sessionId = 102L,
                            position = 0,
                            name = "Back Squat",
                            kind = BlockKind.STRENGTH,
                            mainExerciseId = 1L,
                            routineId = 5L,
                            subBlock = "Squat Wave",
                            dailyRoutineId = 30L
                        ),
                        sets = listOf(BlockSet(blockId = 1003L, position = 0, reps = 5, weight = 105.0))
                    ),
                    BlockWithSets(
                        block = SessionBlock(
                            id = 1004L,
                            sessionId = 102L,
                            position = 1,
                            name = "Romanian Deadlift",
                            kind = BlockKind.STRENGTH,
                            format = STANDALONE_EXERCISE_SESSION_FORMAT,
                            mainExerciseId = 2L,
                            dailyRoutineId = 30L
                        ),
                        sets = listOf(BlockSet(blockId = 1004L, position = 0, reps = 8, weight = 80.0))
                    )
                )
            )
        )
        val repMaxes = listOf(
            RepMax(id = 1L, exerciseId = 1L, reps = 5, weight = 105.0, date = day2, sessionId = 102L)
        )

        val summaries = DailyRoutineCodec.computeDailyRoutineProgress(
            routine = routine,
            sessions = sessions,
            repMaxes = repMaxes,
            exercises = listOf(backSquat, rdl, hipThrust),
            weightUnit = "kg"
        )

        assertEquals(3, summaries.size)

        // Squat block improved +5 kg
        assertEquals(DailyRoutineItemType.BLOCK, summaries[0].itemType)
        assertEquals(ConstituentTrendDirection.UP, summaries[0].trendDirection)
        assertEquals(5.0, summaries[0].topDelta ?: 0.0, 0.001)
        assertEquals(105.0, summaries[0].allTimeTop ?: 0.0, 0.001)
        assertTrue(summaries[0].bestPrBadges.any { it.contains("5RM Back Squat") })

        // RDL stayed flat 0 kg (140 kg from routine 99 did not leak)
        assertEquals(DailyRoutineItemType.EXERCISE, summaries[1].itemType)
        assertEquals(ConstituentTrendDirection.FLAT, summaries[1].trendDirection)
        assertEquals(80.0, summaries[1].allTimeTop ?: 0.0, 0.001)
        assertEquals("3s eccentric", summaries[1].subtitle)

        // Hip Thrust never logged
        assertEquals(DailyRoutineItemType.EXERCISE, summaries[2].itemType)
        assertEquals(ConstituentTrendDirection.NONE, summaries[2].trendDirection)
        assertNull(summaries[2].lastTop)
    }

    @Test
    fun `resolveDefaultSelectedDailyRoutine prefers explicit dailyRoutineId even when session title was customized`() {
        val routineA = DailyRoutine(id = 10L, title = "Day A", notes = "", items = emptyList())
        val routineB = DailyRoutine(id = 20L, title = "Day B", notes = "", items = emptyList())
        val sessions = listOf(
            SessionWithBlocks(
                session = Session(id = 1L, cycleId = 1L, date = LocalDate.of(2026, 11, 10), title = "Day A", dailyRoutineId = 10L),
                blocks = emptyList()
            ),
            SessionWithBlocks(
                // Renamed session title that would fool title-only lookup into picking routineA,
                // yet explicit dailyRoutineId points to routineB
                session = Session(id = 2L, cycleId = 1L, date = LocalDate.of(2026, 11, 18), title = "Day A", dailyRoutineId = 20L),
                blocks = emptyList()
            )
        )
        val selected = resolveDefaultSelectedDailyRoutine(listOf(routineA, routineB), sessions)
        assertEquals(20L, selected?.id)
    }

    @Test
    fun `filterComplexDrillDownPerformances filters per exercise and resolves mixed-metric units cleanly`() {
        val airBike = Exercise(10L, "Air Bike", ExerciseCategory.MACHINE, MetricType.CALORIES, "cal", false)
        val complex = AvailableBlock(
            id = 55L,
            title = "Engine Mixed",
            instructions = "",
            exercises = listOf(
                AvailableBlockExercise(1L, "Back Squat", true),
                AvailableBlockExercise(10L, "Air Bike", false)
            ),
            trackedPrs = emptyList()
        )
        val routine = DailyRoutine(
            id = 31L,
            title = "Mixed Day",
            notes = "",
            items = listOf(DailyRoutineItem.BlockRef(55L, "Engine Mixed", complex))
        )
        val d1 = LocalDate.of(2026, 11, 20)
        val session = SessionWithBlocks(
            session = Session(id = 201L, cycleId = 1L, date = d1, title = "Mixed Day", dailyRoutineId = 31L),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(id = 1L, sessionId = 201L, position = 0, name = "Back Squat", kind = BlockKind.STRENGTH, mainExerciseId = 1L, routineId = 55L, subBlock = "Engine Mixed", dailyRoutineId = 31L),
                    sets = listOf(BlockSet(blockId = 1L, position = 0, reps = 5, weight = 110.0))
                ),
                BlockWithSets(
                    block = SessionBlock(id = 2L, sessionId = 201L, position = 1, name = "Air Bike", kind = BlockKind.CARDIO, mainExerciseId = 10L, routineId = 55L, subBlock = "Engine Mixed", notes = "[log_metric=CALORIES]", dailyRoutineId = 31L),
                    sets = listOf(BlockSet(blockId = 2L, position = 0, reps = 1, metricValue = 22.0))
                )
            )
        )
        val summary = DailyRoutineCodec.computeDailyRoutineProgress(
            routine = routine,
            sessions = listOf(session),
            repMaxes = emptyList(),
            exercises = listOf(backSquat, airBike),
            weightUnit = "kg"
        ).single()

        val exMap = mapOf(1L to backSquat, 10L to airBike)
        val (allPerfs, allUnit) = filterComplexDrillDownPerformances(summary, null, exMap, "kg")
        assertEquals(2, allPerfs.size)
        assertEquals("kg", allUnit)

        val (sqPerfs, sqUnit) = filterComplexDrillDownPerformances(summary, complex.exercises[0], exMap, "kg")
        assertEquals(1, sqPerfs.size)
        assertEquals("kg", sqUnit)

        val (bikePerfs, bikeUnit) = filterComplexDrillDownPerformances(summary, complex.exercises[1], exMap, "kg")
        assertEquals(1, bikePerfs.size)
        assertEquals("cal", bikeUnit)
        assertEquals(22.0, bikePerfs.single().top ?: 0.0, 0.001)
    }

    @Test
    fun `formatBlockSetToken formats weighted reps bodyweight reps and metric values cleanly`() {
        val bike = Exercise(10L, "Air Bike", ExerciseCategory.MACHINE, MetricType.CALORIES, "cal", false)
        assertEquals(
            "80×8",
            formatBlockSetToken(BlockSet(blockId = 1L, position = 0, reps = 8, weight = 80.0))
        )
        assertEquals(
            "12 reps",
            formatBlockSetToken(BlockSet(blockId = 1L, position = 0, reps = 12, weight = null), "[log_metric=REPS]")
        )
        assertEquals(
            "15 cal",
            formatBlockSetToken(BlockSet(blockId = 1L, position = 0, reps = 1, metricValue = 15.0), "[log_metric=CALORIES]", bike)
        )
        assertEquals(
            "45s",
            formatBlockSetToken(BlockSet(blockId = 1L, position = 0, reps = 1, metricValue = 45.0), "[log_metric=TIME_SECONDS]")
        )
        assertEquals(
            "250m",
            formatBlockSetToken(BlockSet(blockId = 1L, position = 0, reps = 1, metricValue = 250.0), "[log_metric=METERS]")
        )
    }

    @Test
    fun `computeDailyRoutineProgress builds isolated alternativeSummaries for exercise and complex alternatives`() {
        val backSquat = Exercise(id = 1L, name = "Back Squat", category = ExerciseCategory.BARBELL, metricType = MetricType.WEIGHT)
        val frontSquat = Exercise(id = 2L, name = "Front Squat", category = ExerciseCategory.BARBELL, metricType = MetricType.WEIGHT)
        val ohSquat = Exercise(id = 3L, name = "Overhead Squat", category = ExerciseCategory.BARBELL, metricType = MetricType.WEIGHT)
        val snatch = Exercise(id = 4L, name = "Snatch", category = ExerciseCategory.BARBELL, metricType = MetricType.WEIGHT)
        val clean = Exercise(id = 5L, name = "Clean", category = ExerciseCategory.BARBELL, metricType = MetricType.WEIGHT)
        val pullUps = Exercise(id = 6L, name = "Pull-ups", category = ExerciseCategory.GYMNASTICS, metricType = MetricType.REPS)
        val exercises = listOf(backSquat, frontSquat, ohSquat, snatch, clean, pullUps)

        val snatchWaveBlock = com.fractanomics.crosstraining.util.AvailableBlock(
            id = 10L,
            title = "Snatch Wave",
            instructions = "",
            exercises = listOf(
                com.fractanomics.crosstraining.util.AvailableBlockExercise(
                    id = snatch.id,
                    name = snatch.name,
                    tracksRepMax = true
                )
            ),
            trackedPrs = emptyList()
        )
        val cleanWaveBlock = com.fractanomics.crosstraining.util.AvailableBlock(
            id = 11L,
            title = "Clean Wave",
            instructions = "",
            exercises = listOf(
                com.fractanomics.crosstraining.util.AvailableBlockExercise(
                    id = clean.id,
                    name = clean.name,
                    tracksRepMax = true
                )
            ),
            trackedPrs = emptyList()
        )

        val routine = DailyRoutine(
            id = 100L,
            title = "Lower Power",
            notes = "",
            items = listOf(
                DailyRoutineItem.StandaloneExercise(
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
                ),
                DailyRoutineItem.BlockRef(
                    blockId = snatchWaveBlock.id,
                    blockTitle = snatchWaveBlock.title,
                    resolvedBlock = snatchWaveBlock,
                    alternatives = listOf(
                        DailyRoutineAlternative.BlockRef(
                            blockId = cleanWaveBlock.id,
                            blockTitle = cleanWaveBlock.title,
                            resolvedBlock = cleanWaveBlock
                        ),
                        DailyRoutineAlternative.StandaloneExercise(
                            exerciseId = ohSquat.id,
                            exerciseName = ohSquat.name,
                            resolvedExercise = ohSquat
                        )
                    )
                )
            )
        )

        val sessions = listOf(
            // Session 1: both primaries logged under routine 100
            SessionWithBlocks(
                session = Session(id = 1L, cycleId = 1L, date = LocalDate.of(2026, 12, 1), title = "Lower Power", dailyRoutineId = 100L),
                blocks = listOf(
                    BlockWithSets(
                        block = SessionBlock(
                            id = 11L,
                            sessionId = 1L,
                            position = 0,
                            name = "Back Squat",
                            kind = BlockKind.STRENGTH,
                            format = com.fractanomics.crosstraining.util.STANDALONE_EXERCISE_SESSION_FORMAT,
                            mainExerciseId = backSquat.id,
                            exerciseIdsCsv = backSquat.id.toString(),
                            dailyRoutineId = 100L
                        ),
                        sets = listOf(BlockSet(blockId = 11L, position = 0, reps = 5, weight = 100.0))
                    ),
                    BlockWithSets(
                        block = SessionBlock(
                            id = 12L,
                            sessionId = 1L,
                            position = 1,
                            name = "Snatch",
                            subBlock = "Snatch Wave",
                            routineId = snatchWaveBlock.id,
                            kind = BlockKind.STRENGTH,
                            format = com.fractanomics.crosstraining.util.AVAILABLE_BLOCK_FORMAT,
                            mainExerciseId = snatch.id,
                            exerciseIdsCsv = snatch.id.toString(),
                            dailyRoutineId = 100L
                        ),
                        sets = listOf(BlockSet(blockId = 12L, position = 0, reps = 2, weight = 60.0))
                    )
                )
            ),
            // Session 2: alternatives Front Squat + Clean Wave logged under routine 100
            SessionWithBlocks(
                session = Session(id = 2L, cycleId = 1L, date = LocalDate.of(2026, 12, 3), title = "Lower Power", dailyRoutineId = 100L),
                blocks = listOf(
                    BlockWithSets(
                        block = SessionBlock(
                            id = 21L,
                            sessionId = 2L,
                            position = 0,
                            name = "Front Squat",
                            kind = BlockKind.STRENGTH,
                            format = com.fractanomics.crosstraining.util.STANDALONE_EXERCISE_SESSION_FORMAT,
                            mainExerciseId = frontSquat.id,
                            exerciseIdsCsv = frontSquat.id.toString(),
                            dailyRoutineId = 100L
                        ),
                        sets = listOf(BlockSet(blockId = 21L, position = 0, reps = 3, weight = 85.0))
                    ),
                    BlockWithSets(
                        block = SessionBlock(
                            id = 22L,
                            sessionId = 2L,
                            position = 1,
                            name = "Clean",
                            subBlock = "Clean Wave",
                            routineId = cleanWaveBlock.id,
                            kind = BlockKind.STRENGTH,
                            format = com.fractanomics.crosstraining.util.AVAILABLE_BLOCK_FORMAT,
                            mainExerciseId = clean.id,
                            exerciseIdsCsv = clean.id.toString(),
                            dailyRoutineId = 100L
                        ),
                        sets = listOf(BlockSet(blockId = 22L, position = 0, reps = 2, weight = 75.0))
                    )
                )
            ),
            // Session 3: cross-type exercise alt (Overhead Squat) + ad-hoc isolated block (Pull-ups with dailyRoutineId=null)
            SessionWithBlocks(
                session = Session(id = 3L, cycleId = 1L, date = LocalDate.of(2026, 12, 5), title = "Lower Power", dailyRoutineId = 100L),
                blocks = listOf(
                    BlockWithSets(
                        block = SessionBlock(
                            id = 31L,
                            sessionId = 3L,
                            position = 0,
                            name = "Overhead Squat",
                            kind = BlockKind.STRENGTH,
                            format = com.fractanomics.crosstraining.util.STANDALONE_EXERCISE_SESSION_FORMAT,
                            mainExerciseId = ohSquat.id,
                            exerciseIdsCsv = ohSquat.id.toString(),
                            dailyRoutineId = 100L
                        ),
                        sets = listOf(BlockSet(blockId = 31L, position = 0, reps = 2, weight = 70.0))
                    ),
                    BlockWithSets(
                        block = SessionBlock(
                            id = 32L,
                            sessionId = 3L,
                            position = 1,
                            name = "Pull-ups",
                            kind = BlockKind.GYMNASTICS,
                            format = com.fractanomics.crosstraining.util.STANDALONE_EXERCISE_SESSION_FORMAT,
                            mainExerciseId = pullUps.id,
                            exerciseIdsCsv = pullUps.id.toString(),
                            dailyRoutineId = null
                        ),
                        sets = listOf(BlockSet(blockId = 32L, position = 0, reps = 10, weight = null))
                    )
                )
            ),
            // Session 4: Front Squat logged in a different routine (999L) -> must remain excluded
            SessionWithBlocks(
                session = Session(id = 4L, cycleId = 1L, date = LocalDate.of(2026, 12, 6), title = "Other Routine", dailyRoutineId = 999L),
                blocks = listOf(
                    BlockWithSets(
                        block = SessionBlock(
                            id = 41L,
                            sessionId = 4L,
                            position = 0,
                            name = "Front Squat",
                            kind = BlockKind.STRENGTH,
                            format = com.fractanomics.crosstraining.util.STANDALONE_EXERCISE_SESSION_FORMAT,
                            mainExerciseId = frontSquat.id,
                            exerciseIdsCsv = frontSquat.id.toString(),
                            dailyRoutineId = 999L
                        ),
                        sets = listOf(BlockSet(blockId = 41L, position = 0, reps = 5, weight = 120.0))
                    )
                )
            )
        )

        val summaries = DailyRoutineCodec.computeDailyRoutineProgress(
            routine = routine,
            sessions = sessions,
            repMaxes = emptyList(),
            exercises = exercises,
            weightUnit = "kg"
        )

        assertEquals(2, summaries.size)

        val slot0 = summaries[0]
        assertEquals("Back Squat", slot0.title)
        assertEquals(com.fractanomics.crosstraining.util.DailyRoutineItemType.EXERCISE, slot0.itemType)
        assertEquals(1, slot0.dayPerformances.size)
        assertEquals(1, slot0.alternativeSummaries.size)
        val slot0Alt = slot0.alternativeSummaries[0]
        assertEquals("Front Squat", slot0Alt.title)
        assertEquals(com.fractanomics.crosstraining.util.DailyRoutineItemType.EXERCISE, slot0Alt.itemType)
        assertEquals(1, slot0Alt.dayPerformances.size)
        assertEquals(85.0, slot0Alt.dayPerformances.single().top, 0.001)

        val slot1 = summaries[1]
        assertEquals("Snatch Wave", slot1.title)
        assertEquals(com.fractanomics.crosstraining.util.DailyRoutineItemType.BLOCK, slot1.itemType)
        assertEquals(1, slot1.dayPerformances.size)
        assertEquals(2, slot1.alternativeSummaries.size)
        val slot1AltBlock = slot1.alternativeSummaries[0]
        assertEquals("Clean Wave", slot1AltBlock.title)
        assertEquals(com.fractanomics.crosstraining.util.DailyRoutineItemType.BLOCK, slot1AltBlock.itemType)
        assertEquals(1, slot1AltBlock.dayPerformances.size)
        assertEquals(75.0, slot1AltBlock.dayPerformances.single().top, 0.001)
        val slot1AltExercise = slot1.alternativeSummaries[1]
        assertEquals("Overhead Squat", slot1AltExercise.title)
        assertEquals(com.fractanomics.crosstraining.util.DailyRoutineItemType.EXERCISE, slot1AltExercise.itemType)
        assertEquals(1, slot1AltExercise.dayPerformances.size)
        assertEquals(70.0, slot1AltExercise.dayPerformances.single().top, 0.001)
    }
}
