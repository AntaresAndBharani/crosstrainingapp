package com.fractanomics.crosstraining.ui.screens

import com.fractanomics.crosstraining.data.model.RepMax
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ExerciseDetailSheetTest {

    @Test
    fun computeBestRepMaxSummaryFiltersByExerciseSelectsBestAndSortsAscending() {
        val d1 = LocalDate.of(2026, 10, 1)
        val d2 = LocalDate.of(2026, 11, 1)
        val d3 = LocalDate.of(2026, 12, 1)

        val records = listOf(
            // Other exercise — must be excluded
            RepMax(id = 1, exerciseId = 2L, reps = 1, weight = 200.0, date = d3),
            // 5RM
            RepMax(id = 2, exerciseId = 1L, reps = 5, weight = 100.0, date = d1),
            // 1RM: tie-break equal weight by latest date
            RepMax(id = 3, exerciseId = 1L, reps = 1, weight = 140.0, date = d1),
            RepMax(id = 4, exerciseId = 1L, reps = 1, weight = 140.0, date = d3),
            RepMax(id = 5, exerciseId = 1L, reps = 1, weight = 135.0, date = d2),
            // 3RM: higher weight wins even if older date
            RepMax(id = 6, exerciseId = 1L, reps = 3, weight = 125.0, date = d1),
            RepMax(id = 7, exerciseId = 1L, reps = 3, weight = 120.0, date = d3),
            // 2RM
            RepMax(id = 8, exerciseId = 1L, reps = 2, weight = 130.0, date = d2)
        )

        val summary = computeBestRepMaxSummary(exerciseId = 1L, repMaxes = records)

        assertEquals(listOf(1, 2, 3, 5), summary.map { it.reps })
        assertEquals(listOf(4L, 8L, 6L, 2L), summary.map { it.id })
        assertEquals(140.0, summary[0].weight, 0.0)
        assertEquals(d3, summary[0].date)
        assertEquals(125.0, summary[2].weight, 0.0)
    }

    @Test
    fun computeBestRepMaxSummaryReturnsEmptyWhenNoMatchingRecords() {
        val records = listOf(
            RepMax(id = 1, exerciseId = 99L, reps = 1, weight = 100.0, date = LocalDate.of(2026, 12, 1))
        )
        assertTrue(computeBestRepMaxSummary(exerciseId = 1L, repMaxes = records).isEmpty())
        assertTrue(computeBestRepMaxSummary(exerciseId = 1L, repMaxes = emptyList()).isEmpty())
    }
}
