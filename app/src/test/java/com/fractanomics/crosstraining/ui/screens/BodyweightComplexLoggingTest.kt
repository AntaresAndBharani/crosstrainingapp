package com.fractanomics.crosstraining.ui.screens

import com.fractanomics.crosstraining.data.model.BandModifierMode
import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.util.AvailableBlock
import com.fractanomics.crosstraining.util.AvailableBlockExercise
import com.fractanomics.crosstraining.util.TrackedPrSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyweightComplexLoggingTest {

    @Test
    fun mixedBwAndBarbellComplex_doesNotCrossContaminateSharedWeight_andComputesEffectivePr() {
        val pullupEx = Exercise(id = 1, name = "Pull-ups", category = ExerciseCategory.GYMNASTICS, metricType = MetricType.WEIGHT, usesBodyWeight = true)
        val thrusterEx = Exercise(id = 2, name = "Thruster", category = ExerciseCategory.BARBELL, metricType = MetricType.WEIGHT, usesBodyWeight = false)

        val pullupState = LoadedAvailableBlockExerciseState(
            exerciseId = 1,
            exerciseName = "Pull-ups",
            lastSessionDateLabel = null,
            initialWeights = listOf("", "", ""),
            initialRepsInputs = listOf("8", "6", "10"),
            libraryMetricType = MetricType.WEIGHT,
            initialUsesBodyWeight = true,
            initialBodyWeightKgSnapshot = 78.5,
            initialBandModes = listOf(BandModifierMode.NONE, BandModifierMode.RESIST, BandModifierMode.ASSIST),
            initialBandLabels = listOf(null, "Light", "Medium")
        )
        val thrusterState = LoadedAvailableBlockExerciseState(
            exerciseId = 2,
            exerciseName = "Thruster",
            lastSessionDateLabel = null,
            initialWeights = listOf("43", "43", "43"),
            initialRepsInputs = listOf("21", "15", "9"),
            libraryMetricType = MetricType.WEIGHT,
            initialUsesBodyWeight = false
        )

        assertFalse("BW exercises must not join shared barbell weight box", pullupState.supportsSharedWeight)
        assertTrue("Barbell exercises must join shared weight box", thrusterState.supportsSharedWeight)

        val block = AvailableBlock(
            id = 99,
            title = "Mixed Complex",
            instructions = "",
            exercises = listOf(
                AvailableBlockExercise(1, "Pull-ups", tracksRepMax = true),
                AvailableBlockExercise(2, "Thruster", tracksRepMax = true)
            ),
            trackedPrs = listOf(TrackedPrSlot(1, "Pull-ups", 5))
        )
        val blockState = LoadedAvailableBlockState(
            block = block,
            exerciseStates = listOf(pullupState, thrusterState),
            initialTrackedPrs = block.trackedPrs
        )

        // Setting shared weight updates only Thruster, never Pull-ups.
        blockState.updateSharedSetWeight(0, "50")
        assertEquals("50", thrusterState.weights[0])
        assertEquals("", pullupState.weights[0])

        // Pull-ups set 1 has +10 kg added (RESIST -> eligible), set 2 has +30 kg (ASSIST -> excluded)
        pullupState.weights[1] = "10"
        pullupState.weights[2] = "30"
        assertEquals(88.5, blockState.maxSetWeightFor(1L, "kg"), 0.001)

        // Updating shared weight on a round where BW ALREADY has +10 kg must keep Thruster LINKED and NOT overwrite Pull-ups.
        assertEquals(SharedSetWeightStateKind.LINKED, blockState.resolveSharedSetWeight(1).kind)
        blockState.updateSharedSetWeight(1, "60")
        assertEquals("60", thrusterState.weights[1])
        assertEquals("10", pullupState.weights[1])

        // toBlockDrafts emits pure BW set 0 with snapshot, ASSIST set 2 tagged, and Thruster separate.
        val drafts = blockState.toBlockDrafts(listOf(pullupEx, thrusterEx), emptyList(), "kg")
        assertEquals(2, drafts.size)
        val pullupSets = drafts[0].sets
        assertEquals(3, pullupSets.size)
        assertNull(pullupSets[0].weight)
        assertEquals(78.5, pullupSets[0].bodyWeightKgSnapshot!!, 0.001)
        assertNull(pullupSets[0].bandMode)

        assertEquals(10.0, pullupSets[1].weight!!, 0.001)
        assertEquals(BandModifierMode.RESIST, pullupSets[1].bandMode)
        assertEquals("Light", pullupSets[1].bandLabel)

        assertEquals(30.0, pullupSets[2].weight!!, 0.001)
        assertEquals(BandModifierMode.ASSIST, pullupSets[2].bandMode)
        assertEquals("Medium", pullupSets[2].bandLabel)
    }

    @Test
    fun singleExerciseCustomAndStandaloneBuilders_propagateUsesBodyWeight() {
        val pullupEx = Exercise(id = 1, name = "Pull-ups", category = ExerciseCategory.GYMNASTICS, metricType = MetricType.WEIGHT, usesBodyWeight = true)
        val block = AvailableBlock(
            id = 50,
            title = "Pull-ups Block",
            instructions = "",
            exercises = listOf(AvailableBlockExercise(1, "Pull-ups", tracksRepMax = true)),
            trackedPrs = emptyList()
        )
        val singleState = buildLoadedAvailableBlockState(
            block = block,
            sessions = emptyList(),
            exercises = listOf(pullupEx),
            weightUnit = "kg"
        )
        assertTrue(singleState.exerciseSections.single().usesBodyWeight)

        val customState = buildCustomAvailableBlockState(
            block = block,
            exercises = listOf(pullupEx)
        )
        assertTrue(customState.exerciseSections.single().usesBodyWeight)

        val standaloneState = buildLoadedStandaloneExerciseState(
            exercise = pullupEx,
            sessions = emptyList(),
            repMaxes = emptyList(),
            weightUnit = "kg"
        )
        assertTrue(standaloneState.exerciseSections.single().usesBodyWeight)
    }

    @Test
    fun untouchedLegacyEditSession_preservesNullBodyWeightSnapshot() {
        val pullupEx = Exercise(id = 1, name = "Pull-ups", category = ExerciseCategory.GYMNASTICS, metricType = MetricType.WEIGHT, usesBodyWeight = true)
        val block = AvailableBlock(
            id = 60,
            title = "Legacy Pull-ups",
            instructions = "",
            exercises = listOf(AvailableBlockExercise(1, "Pull-ups", tracksRepMax = true)),
            trackedPrs = emptyList()
        )
        val exState = LoadedAvailableBlockExerciseState(
            exerciseId = 1,
            exerciseName = "Pull-ups",
            lastSessionDateLabel = null,
            initialWeights = listOf("10"),
            initialRepsInputs = listOf("5"),
            libraryMetricType = MetricType.WEIGHT,
            initialUsesBodyWeight = true,
            initialBodyWeightKgSnapshot = null
        )
        val editState = LoadedAvailableBlockState(
            block = block,
            exerciseStates = listOf(exState),
            initialTrackedPrs = emptyList(),
            isEditMode = true
        )
        val drafts = editState.toBlockDrafts(listOf(pullupEx), emptyList(), "kg")
        assertNull(
            "Editing an untouched legacy BW session must preserve null snapshot",
            drafts.single().sets.single().bodyWeightKgSnapshot
        )
    }

    @Test
    fun skippedComplexRound_doesNotShiftBandOntoSkippedRound() {
        val pullupEx = Exercise(id = 1, name = "Pull-ups", category = ExerciseCategory.GYMNASTICS, metricType = MetricType.WEIGHT, usesBodyWeight = true)
        val thrusterEx = Exercise(id = 2, name = "Thruster", category = ExerciseCategory.BARBELL, metricType = MetricType.WEIGHT, usesBodyWeight = false)
        val seed = com.fractanomics.crosstraining.util.HydratedAvailableBlockSeed(
            blockTitle = "Mixed Complex",
            cleanNotes = "",
            sourceBlockIds = listOf(10L, 11L),
            persistedRepMaxes = emptyList(),
            resolvedAvailableBlock = AvailableBlock(
                id = 99,
                title = "Mixed Complex",
                instructions = "",
                exercises = listOf(
                    AvailableBlockExercise(1, "Pull-ups", tracksRepMax = true),
                    AvailableBlockExercise(2, "Thruster", tracksRepMax = true)
                ),
                trackedPrs = emptyList()
            ),
            exercises = listOf(
                com.fractanomics.crosstraining.util.HydratedBlockExerciseSeed(
                    movementId = 1,
                    movementName = "Pull-ups",
                    weights = listOf(5.0, 0.0),
                    perSetReps = listOf(6, 10),
                    defaultReps = 6,
                    groupIndices = listOf(1, 3),
                    bodyWeightKgSnapshots = listOf(78.5, 78.5),
                    bandModes = listOf(BandModifierMode.RESIST, BandModifierMode.ASSIST),
                    bandLabels = listOf("Light", "Medium")
                ),
                com.fractanomics.crosstraining.util.HydratedBlockExerciseSeed(
                    movementId = 2,
                    movementName = "Thruster",
                    weights = listOf(40.0, 40.0, 40.0),
                    perSetReps = listOf(5, 5, 5),
                    defaultReps = 5,
                    groupIndices = listOf(1, 2, 3)
                )
            )
        )
        val hydrated = buildHydratedBlockState(
            seed = seed,
            exercises = listOf(pullupEx, thrusterEx),
            editingSessionId = 12L,
            isEditMode = true
        )
        val pullupState = hydrated.exerciseSections.first { it.exerciseId == 1L }
        assertEquals(BandModifierMode.RESIST, pullupState.bandModes[0])
        assertEquals("Light", pullupState.bandLabels[0])
        assertTrue(pullupState.skippedFlags[1])
        assertEquals(BandModifierMode.NONE, pullupState.bandModes[1])
        assertNull(pullupState.bandLabels[1])
        assertEquals(BandModifierMode.ASSIST, pullupState.bandModes[2])
        assertEquals("Medium", pullupState.bandLabels[2])
    }

    @Test
    fun extensionSubBouts_inheritBodyWeightSnapshotAndBandMetadata() {
        val pullupEx = Exercise(id = 1, name = "Pull-ups", category = ExerciseCategory.GYMNASTICS, metricType = MetricType.WEIGHT, usesBodyWeight = true)
        val block = AvailableBlock(
            id = 70,
            title = "Assisted Pull-ups",
            instructions = "",
            exercises = listOf(AvailableBlockExercise(1, "Pull-ups", tracksRepMax = true)),
            trackedPrs = emptyList()
        )
        val exState = LoadedAvailableBlockExerciseState(
            exerciseId = 1,
            exerciseName = "Pull-ups",
            lastSessionDateLabel = null,
            initialWeights = listOf("0"),
            initialRepsInputs = listOf("8"),
            libraryMetricType = MetricType.WEIGHT,
            initialUsesBodyWeight = true,
            initialBodyWeightKgSnapshot = 80.0,
            initialBandModes = listOf(BandModifierMode.ASSIST),
            initialBandLabels = listOf("Heavy")
        )
        exState.subBoutsBySetIndex[0] = listOf(
            LoggedSubBoutState(subKind = "RP", subIndex = 1, targetLabel = "", initialWeight = "", initialReps = "4")
        )
        val blockState = LoadedAvailableBlockState(
            block = block,
            exerciseStates = listOf(exState),
            initialTrackedPrs = emptyList()
        )
        val sets = blockState.toBlockDrafts(listOf(pullupEx), emptyList(), "kg").single().sets
        assertEquals(2, sets.size)
        assertEquals(80.0, sets[1].bodyWeightKgSnapshot!!, 0.001)
        assertEquals(BandModifierMode.ASSIST, sets[1].bandMode)
        assertEquals("Heavy", sets[1].bandLabel)
    }
}
