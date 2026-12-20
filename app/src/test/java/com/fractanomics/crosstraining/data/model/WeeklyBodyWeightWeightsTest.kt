package com.fractanomics.crosstraining.data.model

import com.fractanomics.crosstraining.data.BackupCsv
import com.fractanomics.crosstraining.data.BackupData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WeeklyBodyWeightWeightsTest {

    @Test
    fun curatedPresets_matchExactSpecRatiosAndCount() {
        assertEquals(7, WeeklyBodyWeightPreset.entries.size)
        assertEquals("3:4:2:1", WeeklyBodyWeightPreset.BALANCED.weights.ratioString)
        assertEquals("4:3:2:1", WeeklyBodyWeightPreset.RECENT_FOCUSED.weights.ratioString)
        assertEquals("2:4:3:1", WeeklyBodyWeightPreset.SMOOTH_BALANCED.weights.ratioString)
        assertEquals("1:2:3:4", WeeklyBodyWeightPreset.SMOOTH.weights.ratioString)
        assertEquals("1:1:1:1", WeeklyBodyWeightPreset.EQUAL.weights.ratioString)
        assertEquals("1:0:0:0", WeeklyBodyWeightPreset.SEVEN_DAY_ONLY.weights.ratioString)
        assertEquals("0:1:0:0", WeeklyBodyWeightPreset.FOURTEEN_DAY_ONLY.weights.ratioString)

        assertEquals(WeeklyBodyWeightPreset.BALANCED.weights, WeeklyBodyWeightWeights.DEFAULT)
        assertEquals(WeeklyBodyWeightPreset.BALANCED, WeeklyBodyWeightWeights.DEFAULT.matchingPreset)
        assertNull(WeeklyBodyWeightWeights(5, 3, 2, 0).matchingPreset)
        assertEquals("Custom (5:3:2:0)", WeeklyBodyWeightWeights(5, 3, 2, 0).displayLabel())
    }

    @Test
    fun validation_sanitization_shares_and_parsing() {
        assertTrue(WeeklyBodyWeightWeights(3, 4, 2, 1).isValid)
        assertTrue(WeeklyBodyWeightWeights(0, 1, 0, 0).isValid)
        assertFalse(WeeklyBodyWeightWeights(0, 0, 0, 0).isValid)
        assertFalse(WeeklyBodyWeightWeights(-1, 2, 2, 1).isValid)
        assertFalse(WeeklyBodyWeightWeights(11, 2, 2, 1).isValid)

        assertEquals(WeeklyBodyWeightWeights.DEFAULT, WeeklyBodyWeightWeights(0, 0, 0, 0).sanitized())
        assertEquals(WeeklyBodyWeightWeights(10, 0, 5, 2), WeeklyBodyWeightWeights(15, -3, 5, 2).sanitized())

        val balanced = WeeklyBodyWeightWeights.DEFAULT
        assertEquals(30, balanced.sharePercentForWindow(7))
        assertEquals(40, balanced.sharePercentForWindow(14))
        assertEquals(20, balanced.sharePercentForWindow(21))
        assertEquals(10, balanced.sharePercentForWindow(28))
        assertEquals(28, balanced.maxActiveWindowDays())

        val d14Only = WeeklyBodyWeightPreset.FOURTEEN_DAY_ONLY.weights
        assertEquals(0, d14Only.sharePercentForWindow(7))
        assertEquals(100, d14Only.sharePercentForWindow(14))
        assertEquals(0, d14Only.sharePercentForWindow(21))
        assertEquals(0, d14Only.sharePercentForWindow(28))
        assertEquals(14, d14Only.maxActiveWindowDays())

        assertEquals(WeeklyBodyWeightWeights(2, 4, 3, 1), WeeklyBodyWeightWeights.parseOrNull("2:4:3:1"))
        assertEquals(WeeklyBodyWeightWeights(1, 0, 0, 0), WeeklyBodyWeightWeights.parseOrNull(" 1 : 0 : 0 : 0 "))
        assertNull(WeeklyBodyWeightWeights.parseOrNull("0:0:0:0"))
        assertNull(WeeklyBodyWeightWeights.parseOrNull("11:0:0:0"))
        assertNull(WeeklyBodyWeightWeights.parseOrNull("3:4:2"))
        assertNull(WeeklyBodyWeightWeights.parseOrNull("invalid"))
        assertEquals(WeeklyBodyWeightWeights.DEFAULT, WeeklyBodyWeightWeights.parseOrDefault("0:0:0:0"))
    }

    @Test
    fun cycleMetadata_encodesDecodesPreservesOrderAndLegacyFormat() {
        val start = LocalDate.of(2026, 10, 1)

        // Legacy format untouched when no weight override is set
        val legacyGoal = Cycle.encodeCycleMetadata("Olympic lifting focus", WeightSubcycleType.RECOMPOSITION, null)
        assertEquals("[subcycle=RECOMPOSITION] Olympic lifting focus", legacyGoal)
        val legacyCycle = Cycle(name = "Strength", startDate = start, goal = legacyGoal)
        assertFalse(legacyCycle.hasCustomHorizonWeights)
        assertNull(legacyCycle.horizonWeightsOverride)
        assertEquals(WeightSubcycleType.RECOMPOSITION, legacyCycle.subcycleType)
        assertEquals("Olympic lifting focus", legacyCycle.cleanGoal)

        // Mutual preservation across withSubcycleType and withHorizonWeights
        val custom = WeeklyBodyWeightWeights(2, 4, 3, 1)
        val withWeights = legacyCycle.withHorizonWeights(custom)
        assertTrue(withWeights.hasCustomHorizonWeights)
        assertEquals(custom, withWeights.horizonWeightsOverride)
        assertEquals(WeightSubcycleType.RECOMPOSITION, withWeights.subcycleType)
        assertEquals("Olympic lifting focus", withWeights.cleanGoal)
        assertEquals("[subcycle=RECOMPOSITION] [weights=2:4:3:1] Olympic lifting focus", withWeights.goal)

        val changedSubcycle = withWeights.withSubcycleType(WeightSubcycleType.FAT_LOSS)
        assertEquals(WeightSubcycleType.FAT_LOSS, changedSubcycle.subcycleType)
        assertEquals(custom, changedSubcycle.horizonWeightsOverride)
        assertEquals("Olympic lifting focus", changedSubcycle.cleanGoal)

        // Order-independent parsing ([weights=...] before [subcycle=...])
        val reversed = Cycle(
            name = "Reversed",
            startDate = start,
            goal = "[weights=1:2:3:4] [subcycle=MUSCLE_GAIN] Hypertrophy block"
        )
        assertEquals(WeightSubcycleType.MUSCLE_GAIN, reversed.subcycleType)
        assertEquals(WeeklyBodyWeightWeights(1, 2, 3, 4), reversed.horizonWeightsOverride)
        assertEquals("Hypertrophy block", reversed.cleanGoal)

        // Removing weight override returns to exact legacy format
        val reset = changedSubcycle.withHorizonWeights(null)
        assertFalse(reset.hasCustomHorizonWeights)
        assertEquals("[subcycle=FAT_LOSS] Olympic lifting focus", reset.goal)

        // Effective resolution: override wins over global default
        val global = WeeklyBodyWeightWeights(1, 1, 1, 1)
        assertEquals(custom, withWeights.effectiveHorizonWeights(global))
        assertEquals(global, legacyCycle.effectiveHorizonWeights(global))

        // CSV v6 backup round-trip preserves [weights=...] metadata
        val csv = BackupCsv.encode(BackupData(cycles = listOf(changedSubcycle)))
        val decoded = BackupCsv.decode(csv)
        val restored = decoded.cycles.single()
        assertNotNull(restored.horizonWeightsOverride)
        assertEquals(custom, restored.horizonWeightsOverride)
        assertEquals(WeightSubcycleType.FAT_LOSS, restored.subcycleType)
        assertEquals("Olympic lifting focus", restored.cleanGoal)
    }
}
