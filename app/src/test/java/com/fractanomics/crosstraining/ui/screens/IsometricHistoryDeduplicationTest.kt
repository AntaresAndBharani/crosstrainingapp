package com.fractanomics.crosstraining.ui.screens

import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.BlockWithSets
import com.fractanomics.crosstraining.data.model.IsometricLog
import com.fractanomics.crosstraining.data.model.IsometricLogSource
import com.fractanomics.crosstraining.data.model.Session
import com.fractanomics.crosstraining.data.model.SessionBlock
import com.fractanomics.crosstraining.data.model.SessionWithBlocks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class IsometricHistoryDeduplicationTest {

    @Test
    fun `deduplicates ROUTINE isometric logs covered by a SessionBlock on the same date while keeping STANDALONE logs`() {
        val zone = ZoneOffset.UTC
        val day = LocalDate.of(2026, 12, 19)
        val amMillis = day.atTime(7, 15).toInstant(zone).toEpochMilli()
        val pmMillis = day.atTime(18, 40).toInstant(zone).toEpochMilli()
        val otherDayMillis = day.minusDays(1).atTime(12, 0).toInstant(zone).toEpochMilli()

        val logs = listOf(
            // Standalone AM session — MUST remain visible
            IsometricLog(
                id = "l1",
                exerciseId = 100L,
                completedAtMillis = amMillis,
                sourceType = IsometricLogSource.STANDALONE
            ),
            // Routine PM session — covered by SessionBlock(mainExerciseId = 100L) on same day -> DEDUPLICATED
            IsometricLog(
                id = "l2",
                exerciseId = 100L,
                completedAtMillis = pmMillis,
                sourceType = IsometricLogSource.ROUTINE,
                routineId = 5L
            ),
            // Routine log on previous day with NO session -> MUST remain visible
            IsometricLog(
                id = "l3",
                exerciseId = 100L,
                completedAtMillis = otherDayMillis,
                sourceType = IsometricLogSource.ROUTINE,
                routineId = 5L
            ),
            // Tombstoned log -> EXCLUDED
            IsometricLog(
                id = "l4",
                exerciseId = 100L,
                completedAtMillis = amMillis + 60_000L,
                sourceType = IsometricLogSource.STANDALONE,
                deletedAtMillis = amMillis + 120_000L
            )
        )

        val session = SessionWithBlocks(
            session = Session(id = 1L, cycleId = 1L, date = day, title = "Lower Strength"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(
                        id = 10L,
                        sessionId = 1L,
                        position = 0,
                        name = "Spanish Squat",
                        kind = BlockKind.STRENGTH,
                        mainExerciseId = 100L,
                        isCompleted = true
                    ),
                    sets = emptyList()
                )
            )
        )

        val summaries = buildDailyIsometricSummaries(logs, listOf(session), zone)
        assertEquals(2, summaries.size)
        assertEquals(day, summaries[0].date)
        assertEquals(listOf("l1"), summaries[0].logs.map { it.id })
        assertEquals(day.minusDays(1), summaries[1].date)
        assertEquals(listOf("l3"), summaries[1].logs.map { it.id })
    }

    @Test
    fun `returns empty list when all logs are deduplicated or deleted`() {
        val zone = ZoneOffset.UTC
        val day = LocalDate.of(2026, 12, 19)
        val ts = day.atTime(9, 0).toInstant(zone).toEpochMilli()

        val logs = listOf(
            IsometricLog(
                id = "only-routine",
                exerciseId = 77L,
                completedAtMillis = ts,
                sourceType = IsometricLogSource.ROUTINE
            )
        )
        val session = SessionWithBlocks(
            session = Session(id = 2L, cycleId = 1L, date = day, title = "Upper"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(
                        id = 11L,
                        sessionId = 2L,
                        position = 0,
                        name = "Doorway ER",
                        kind = BlockKind.WARMUP,
                        exerciseIdsCsv = "77"
                    ),
                    sets = emptyList()
                )
            )
        )

        assertTrue(buildDailyIsometricSummaries(logs, listOf(session), zone).isEmpty())
    }

    @Test
    fun `isometric standalone exercise block emits zero sets and preserves isCompleted true`() {
        val isoEx = com.fractanomics.crosstraining.data.model.Exercise(
            id = 55L,
            name = "Spanish Squat Isometric Hold",
            category = com.fractanomics.crosstraining.data.model.ExerciseCategory.ISOMETRIC,
            metricType = com.fractanomics.crosstraining.data.model.MetricType.TIME,
            unit = "sec",
            tracksRepMax = false
        )
        val exState = LoadedAvailableBlockExerciseState(
            exerciseId = isoEx.id,
            exerciseName = isoEx.name,
            lastSessionDateLabel = null,
            initialWeights = emptyList(),
            rawIsCompleted = true,
            isIsometric = true
        )
        exState.weights.clear()
        val blockState = LoadedAvailableBlockState(
            block = com.fractanomics.crosstraining.util.AvailableBlock(
                id = 0L,
                title = isoEx.name,
                instructions = "",
                exercises = emptyList(),
                trackedPrs = emptyList()
            ),
            exerciseStates = listOf(exState),
            initialTrackedPrs = emptyList(),
            rawIsCompleted = true,
            itemKind = SessionItemKind.EXERCISE
        )

        val drafts = blockState.toBlockDrafts(exercises = listOf(isoEx), repMaxes = emptyList())
        assertEquals(1, drafts.size)
        assertTrue("Isometric block must persist isCompleted = true", drafts.first().isCompleted)
        assertTrue("Isometric block must emit 0 sets (no synthetic placeholder)", drafts.first().sets.isEmpty())
    }
}
