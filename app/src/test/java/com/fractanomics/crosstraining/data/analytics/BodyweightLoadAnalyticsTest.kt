package com.fractanomics.crosstraining.data.analytics

import com.fractanomics.crosstraining.data.model.BandModifierMode
import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.BlockSet
import com.fractanomics.crosstraining.data.model.BlockWithSets
import com.fractanomics.crosstraining.data.model.CycleGoal
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.data.model.Session
import com.fractanomics.crosstraining.data.model.SessionBlock
import com.fractanomics.crosstraining.data.model.SessionWithBlocks
import com.fractanomics.crosstraining.data.model.WeightEntry
import com.fractanomics.crosstraining.ui.BlockPerformance
import com.fractanomics.crosstraining.ui.evaluateBodyweightPerformance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class BodyweightLoadAnalyticsTest {

    @Test
    fun resolveBodyWeightKgForDate_unboundedLookbackAndSoftDeleteAndFutureRules() {
        val d = LocalDate.of(2026, 12, 20)
        assertEquals(0, BodyweightLoadAnalytics.resolveBodyWeightKgForDate(d, emptyList()).compareTo(BigDecimal.ZERO))

        val entries = listOf(
            WeightEntry(date = d.minusDays(45), weightKg = 80.2, updatedAtMillis = 1L),
            WeightEntry(date = d.minusDays(3), weightKg = 78.5, updatedAtMillis = 2L, deletedAtMillis = 99L),
            WeightEntry(date = d.plusDays(1), weightKg = 77.0, updatedAtMillis = 3L)
        )
        // Soft-deleted & future entries ignored; unbounded prior match (45d ago) returned.
        assertEquals(80.2, BodyweightLoadAnalytics.resolveBodyWeightKgForDate(d, entries).toDouble(), 0.0001)

        val exact = entries + WeightEntry(date = d, weightKg = 79.1, updatedAtMillis = 4L)
        assertEquals(79.1, BodyweightLoadAnalytics.resolveBodyWeightKgForDate(d, exact).toDouble(), 0.0001)
    }

    @Test
    fun unitConversionAndEffectiveLoad_bigDecimalHalfUp() {
        val kg = BigDecimal("78.5")
        val lbs = BodyweightLoadAnalytics.kgToDisplayUnit(kg, "lbs")
        assertEquals(173.1, lbs.toDouble(), 0.0001)

        val backKg = BodyweightLoadAnalytics.displayUnitToKg(lbs, "lbs")
        assertEquals(78.5, backKg.toDouble(), 0.02)

        assertEquals(91.0, BodyweightLoadAnalytics.computeEffectiveLoad(78.5, 12.5, "kg")!!.toDouble(), 0.0001)
        assertEquals(78.5, BodyweightLoadAnalytics.computeEffectiveLoad(78.5, 0.0, "kg")!!.toDouble(), 0.0001)
        assertEquals(78.5, BodyweightLoadAnalytics.computeEffectiveLoad(78.5, -5.0, "kg")!!.toDouble(), 0.0001)
        assertNull(BodyweightLoadAnalytics.computeEffectiveLoad(null, 10.0, "kg"))
    }

    @Test
    fun prEligibilityAndCycleGoal_excludeAssistKeepResist() {
        val pureBw = BlockSet(blockId = 1, position = 0, reps = 8, weight = null, bodyWeightKgSnapshot = 78.5)
        val assist = pureBw.copy(bandMode = BandModifierMode.ASSIST, bandLabel = "Medium")
        val resist = pureBw.copy(weight = 10.0, bandMode = BandModifierMode.RESIST, bandLabel = "Light")

        assertTrue(BodyweightLoadAnalytics.isPrEligible(pureBw))
        assertFalse(BodyweightLoadAnalytics.isPrEligible(assist))
        assertTrue(BodyweightLoadAnalytics.isPrEligible(resist))

        val bestGoal = CycleGoal.extractBestWorkingSetMetricValue(listOf(assist, pureBw, resist), MetricType.WEIGHT, "kg")
        assertEquals(88.5, bestGoal!!, 0.001)

        val assistOnlyGoal = CycleGoal.extractBestWorkingSetMetricValue(listOf(assist), MetricType.WEIGHT, "kg")
        assertNull(assistOnlyGoal)
    }

    @Test
    fun cycleGoal_timeAndDistanceGoalsIgnoreBodyweightSnapshot() {
        // A BW-snapshot set logged against a TIME / DISTANCE goal must keep its raw metric value
        // instead of being replaced by the effective bodyweight load.
        val timedHold = BlockSet(blockId = 1, position = 0, reps = 1, weight = null, metricValue = 45.0, bodyWeightKgSnapshot = 78.5)
        assertEquals(45.0, CycleGoal.extractBestWorkingSetMetricValue(listOf(timedHold), MetricType.TIME, "kg")!!, 0.001)

        val distance = timedHold.copy(metricValue = 400.0)
        assertEquals(400.0, CycleGoal.extractBestWorkingSetMetricValue(listOf(distance), MetricType.DISTANCE, "kg")!!, 0.001)
    }

    @Test
    fun dynamicAddedLoadRepMax_divergesCorrectlyWhenBodyweightDrops() {
        val exId = 42L
        val s1 = SessionWithBlocks(
            session = Session(id = 1, cycleId = 1, date = LocalDate.of(2026, 11, 1), title = "Heavy"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(id = 10, sessionId = 1, position = 0, name = "Pull-ups", kind = BlockKind.GYMNASTICS, format = "", scheme = "", mainExerciseId = exId),
                    sets = listOf(
                        BlockSet(id = 1, blockId = 10, position = 0, reps = 5, weight = 15.0, bodyWeightKgSnapshot = 82.0), // Total 97, Added 15
                        BlockSet(id = 2, blockId = 10, position = 1, reps = 5, weight = 25.0, bodyWeightKgSnapshot = 82.0, bandMode = BandModifierMode.ASSIST, bandLabel = "Heavy") // Excluded
                    )
                )
            )
        )
        val s2 = SessionWithBlocks(
            session = Session(id = 2, cycleId = 1, date = LocalDate.of(2026, 12, 1), title = "Leaner"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(id = 20, sessionId = 2, position = 0, name = "Pull-ups", kind = BlockKind.GYMNASTICS, format = "", scheme = "", mainExerciseId = exId),
                    sets = listOf(
                        BlockSet(id = 3, blockId = 20, position = 0, reps = 5, weight = 20.0, bodyWeightKgSnapshot = 75.0) // Total 95, Added 20 (Added PR!)
                    )
                )
            )
        )
        val derived = BodyweightLoadAnalytics.computeDynamicAddedLoadRepMaxes(exId, listOf(s1, s2), "kg")
        assertEquals(1, derived.size)
        assertEquals(5, derived[0].reps)
        assertEquals(20.0, derived[0].addedWeightDisplay, 0.001)
        assertEquals(95.0, derived[0].totalWeightDisplay, 0.001)
        assertEquals(LocalDate.of(2026, 12, 1), derived[0].date)
    }

    @Test
    fun percentBwAndAddedLoadProjection_zeroSafeAndPureBwEquals100Percent() {
        assertEquals(100.0, RelativeStrengthAnalytics.calculateBodyweightExercisePercentBw(78.5, 78.5, "kg")!!, 0.001)
        assertEquals(119.1, RelativeStrengthAnalytics.calculateBodyweightExercisePercentBw(93.5, 78.5, "kg")!!, 0.001)
        assertNull(RelativeStrengthAnalytics.calculateBodyweightExercisePercentBw(0.0, 0.0, "kg"))
        assertNull(RelativeStrengthAnalytics.calculateBodyweightExercisePercentBw(80.0, null, "kg"))

        val bp = BlockPerformance(
            date = LocalDate.of(2026, 12, 10),
            sessionId = 1L,
            sessionTitle = "BW",
            block = SessionBlock(id = 1, sessionId = 1, position = 0, name = "Pull-ups", kind = BlockKind.GYMNASTICS, format = "", scheme = ""),
            sets = listOf(
                BlockSet(blockId = 1, position = 0, reps = 8, weight = null, bodyWeightKgSnapshot = 78.5),
                BlockSet(blockId = 1, position = 1, reps = 10, weight = null, bodyWeightKgSnapshot = 78.5, bandMode = BandModifierMode.ASSIST, bandLabel = "Medium")
            )
        )
        val totalProj = bp.evaluateBodyweightPerformance(BodyweightProgressMetricMode.TOTAL_LOAD, includeAssistedBands = true, weightUnit = "kg")
        assertEquals(listOf(78.5), totalProj.workingValues)
        assertEquals(listOf(78.5), totalProj.assistedBaselineValues)
        assertEquals(listOf("↓ Medium"), totalProj.assistedBandLabels)

        val addedProj = bp.evaluateBodyweightPerformance(BodyweightProgressMetricMode.ADDED_LOAD, includeAssistedBands = false, weightUnit = "kg")
        assertEquals(listOf(0.0), addedProj.workingValues)
        assertTrue(addedProj.assistedBaselineValues.isEmpty())
    }

    @Test
    fun formatHistorySetReadout_coversAllSixCases() {
        val ex = Exercise(id = 1, name = "Pull-ups", category = ExerciseCategory.GYMNASTICS, metricType = MetricType.WEIGHT, usesBodyWeight = true)
        assertEquals("8 reps · BW (78.5 kg)", BodyweightLoadAnalytics.formatHistorySetReadout(
            BlockSet(blockId = 1, position = 0, reps = 8, weight = null, bodyWeightKgSnapshot = 78.5), "kg", null, ex
        ))
        assertEquals("6 reps · BW +12.5 kg (91 kg)", BodyweightLoadAnalytics.formatHistorySetReadout(
            BlockSet(blockId = 1, position = 0, reps = 6, weight = 12.5, bodyWeightKgSnapshot = 78.5), "kg", null, ex
        ))
        assertEquals("8 reps · BW (78.5 kg) · ↓ Medium", BodyweightLoadAnalytics.formatHistorySetReadout(
            BlockSet(blockId = 1, position = 0, reps = 8, weight = null, bodyWeightKgSnapshot = 78.5, bandMode = BandModifierMode.ASSIST, bandLabel = "Medium"), "kg", null, ex
        ))
        assertEquals("6 reps · BW +5 kg (83.5 kg) · ↑ Light", BodyweightLoadAnalytics.formatHistorySetReadout(
            BlockSet(blockId = 1, position = 0, reps = 6, weight = 5.0, bodyWeightKgSnapshot = 78.5, bandMode = BandModifierMode.RESIST, bandLabel = "Light"), "kg", null, ex
        ))
        assertEquals("8 reps · BW (0 kg)", BodyweightLoadAnalytics.formatHistorySetReadout(
            BlockSet(blockId = 1, position = 0, reps = 8, weight = null, bodyWeightKgSnapshot = 0.0), "kg", null, ex
        ))
        assertEquals("8 reps", BodyweightLoadAnalytics.formatHistorySetReadout(
            BlockSet(blockId = 1, position = 0, reps = 8, weight = null, bodyWeightKgSnapshot = null), "kg", null, ex
        ))
    }

    @Test
    fun sanitizeBandLabel_trimsAndCapsAt24Chars() {
        assertNull(BodyweightLoadAnalytics.sanitizeBandLabel("   "))
        assertEquals("Medium", BodyweightLoadAnalytics.sanitizeBandLabel("  Medium  "))
        assertEquals(24, BodyweightLoadAnalytics.sanitizeBandLabel("X".repeat(40))!!.length)
    }
}
