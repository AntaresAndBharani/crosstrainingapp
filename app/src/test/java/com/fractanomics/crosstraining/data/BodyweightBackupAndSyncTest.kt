package com.fractanomics.crosstraining.data

import com.fractanomics.crosstraining.data.model.BandModifierMode
import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.BlockSet
import com.fractanomics.crosstraining.data.model.Cycle
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.data.model.Session
import com.fractanomics.crosstraining.data.model.SessionBlock
import com.fractanomics.crosstraining.data.model.SessionWithBlocks
import com.fractanomics.crosstraining.ui.draft.ActiveExerciseSectionSnapshot
import com.fractanomics.crosstraining.ui.draft.ActiveLegacyBlockSnapshot
import com.fractanomics.crosstraining.ui.draft.ActiveLegacySetSnapshot
import com.fractanomics.crosstraining.ui.draft.ActiveLoadedBlockSnapshot
import com.fractanomics.crosstraining.ui.draft.ActiveWorkoutDraftCodec
import com.fractanomics.crosstraining.ui.draft.ActiveWorkoutDraftSnapshot
import com.fractanomics.crosstraining.ui.draft.ExerciseDraftSnapshot
import com.fractanomics.crosstraining.ui.draft.LibraryDraftCodec
import com.fractanomics.crosstraining.ui.draft.LibraryDraftsSnapshot
import com.fractanomics.crosstraining.ui.screens.sessionSeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BodyweightBackupAndSyncTest {

    @Test
    fun backupCsv_roundTripsUsesBodyWeightAndBandFields_andBackwardCompatLegacyRows() {
        val data = BackupData(
            cycles = listOf(Cycle(id = 1, name = "Main", startDate = LocalDate.of(2026, 1, 1), isActive = true)),
            exercises = listOf(
                Exercise(id = 1, name = "Pull-ups", category = ExerciseCategory.GYMNASTICS, metricType = MetricType.WEIGHT, usesBodyWeight = true),
                Exercise(id = 2, name = "Back Squat", category = ExerciseCategory.BARBELL, metricType = MetricType.WEIGHT, usesBodyWeight = false)
            ),
            routines = emptyList(),
            routineBlocks = emptyList(),
            sessions = listOf(Session(id = 10, cycleId = 1, date = LocalDate.of(2026, 12, 10), title = "Gymnastics")),
            blocks = listOf(SessionBlock(id = 20, sessionId = 10, position = 0, name = "Pull-ups", kind = BlockKind.GYMNASTICS, format = "", scheme = "", mainExerciseId = 1)),
            sets = listOf(
                BlockSet(id = 30, blockId = 20, position = 0, reps = 8, weight = null, bodyWeightKgSnapshot = 0.0, bandMode = BandModifierMode.ASSIST, bandLabel = "Medium"),
                BlockSet(id = 31, blockId = 20, position = 1, reps = 6, weight = 12.5, bodyWeightKgSnapshot = 78.5, bandMode = BandModifierMode.RESIST, bandLabel = "Light"),
                BlockSet(id = 32, blockId = 20, position = 2, reps = 5, weight = null, bodyWeightKgSnapshot = null, bandMode = null, bandLabel = null)
            ),
            repMaxes = emptyList(),
            weightEntries = emptyList()
        )
        val csv = BackupCsv.encode(data)
        val decoded = BackupCsv.decode(csv)

        assertTrue(decoded.exercises.first { it.name == "Pull-ups" }.usesBodyWeight)
        assertFalse(decoded.exercises.first { it.name == "Back Squat" }.usesBodyWeight)

        assertEquals(0.0, decoded.sets[0].bodyWeightKgSnapshot!!, 0.0001)
        assertEquals(BandModifierMode.ASSIST, decoded.sets[0].bandMode)
        assertEquals("Medium", decoded.sets[0].bandLabel)

        assertEquals(78.5, decoded.sets[1].bodyWeightKgSnapshot!!, 0.0001)
        assertEquals(BandModifierMode.RESIST, decoded.sets[1].bandMode)
        assertEquals("Light", decoded.sets[1].bandLabel)

        assertNull(decoded.sets[2].bodyWeightKgSnapshot)
        assertNull(decoded.sets[2].bandMode)
        assertNull(decoded.sets[2].bandLabel)

        // Legacy v6 rows missing trailing columns decode safely.
        val legacyCsv = """
            #crosstraining-backup-v6
            #exercises
            id,name,category,metricType,unit,tracksRepMax,notes
            1,Pull-ups,GYMNASTICS,WEIGHT,kg,1,
            #sets
            id,blockId,position,groupIndex,reps,weight,metricValue,isWarmup,isFailed,notes
            1,1,0,,8,0.0,,0,0,
        """.trimIndent()
        val legacyDecoded = BackupCsv.decode(legacyCsv)
        assertFalse(legacyDecoded.exercises.single().usesBodyWeight)
        assertNull(legacyDecoded.sets.single().bodyWeightKgSnapshot)
        assertNull(legacyDecoded.sets.single().bandMode)
        assertNull(legacyDecoded.sets.single().bandLabel)
    }

    @Test
    fun activeWorkoutAndLibraryDraftCodecs_roundTripAtSchemaV1() {
        val section = ActiveExerciseSectionSnapshot(
            exerciseId = 1L,
            exerciseName = "Pull-ups",
            usesBodyWeight = true,
            bodyWeightKgSnapshot = 0.0,
            isBodyWeightOverridden = true,
            bandModes = listOf("ASSIST", "RESIST"),
            bandLabels = listOf("Medium", "Light")
        )
        assertTrue(section.hasLoggedValueAt(0))
        val snap = ActiveWorkoutDraftSnapshot(
            loadedBlocks = listOf(
                ActiveLoadedBlockSnapshot(uiKey = "k1", exerciseSections = listOf(section))
            ),
            legacyBlocks = listOf(
                ActiveLegacyBlockSnapshot(
                    name = "Dips",
                    sets = listOf(
                        ActiveLegacySetSnapshot(
                            reps = "8",
                            value = "10",
                            bodyWeightKgSnapshot = 78.5,
                            bandMode = "RESIST",
                            bandLabel = "Light"
                        )
                    )
                )
            )
        )
        val encoded = ActiveWorkoutDraftCodec.encode(snap)
        val decoded = ActiveWorkoutDraftCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals(1, decoded!!.schemaVersion)
        val decSec = decoded.loadedBlocks.single().exerciseSections.single()
        assertTrue(decSec.usesBodyWeight)
        assertEquals(0.0, decSec.bodyWeightKgSnapshot!!, 0.0001)
        assertTrue(decSec.isBodyWeightOverridden)
        assertEquals(listOf("ASSIST", "RESIST"), decSec.bandModes)
        assertEquals(listOf("Medium", "Light"), decSec.bandLabels)

        val decLeg = decoded.legacyBlocks.single().sets.single()
        assertEquals(78.5, decLeg.bodyWeightKgSnapshot!!, 0.0001)
        assertEquals("RESIST", decLeg.bandMode)
        assertEquals("Light", decLeg.bandLabel)

        val exDraft = ExerciseDraftSnapshot(
            editingExerciseId = 1L,
            originalName = "Pull-ups",
            originalUsesBodyWeight = false,
            name = "Pull-ups",
            usesBodyWeight = true
        )
        assertTrue(exDraft.hasUnsavedChanges())
        val libDecoded = LibraryDraftCodec.decode(LibraryDraftCodec.encode(LibraryDraftsSnapshot(exerciseDraft = exDraft)))
        assertNotNull(libDecoded)
        assertFalse(libDecoded!!.exerciseDraft!!.originalUsesBodyWeight)
        assertTrue(libDecoded.exerciseDraft!!.usesBodyWeight)
    }

    @Test
    fun sessionSeed_editPreservesSnapshot_copyReResolvesSnapshot() {
        val swb = SessionWithBlocks(
            session = Session(id = 1, cycleId = 1, date = LocalDate.of(2026, 10, 1), title = "Pull"),
            blocks = listOf(
                com.fractanomics.crosstraining.data.model.BlockWithSets(
                    block = SessionBlock(id = 10, sessionId = 1, position = 0, name = "Pull-ups", kind = BlockKind.GYMNASTICS, format = "", scheme = "", mainExerciseId = 1),
                    sets = listOf(
                        BlockSet(id = 100, blockId = 10, position = 0, reps = 6, weight = 10.0, bodyWeightKgSnapshot = 81.2, bandMode = BandModifierMode.RESIST, bandLabel = "Light")
                    )
                )
            )
        )
        val editSeed = sessionSeed(swb, dateOverride = null, bodyWeightKgOverrideForCopy = 76.0)
        assertEquals(81.2, editSeed.blocks.single().sets.single().bodyWeightKgSnapshot!!, 0.0001)

        val copySeed = sessionSeed(swb, dateOverride = LocalDate.of(2026, 12, 26), bodyWeightKgOverrideForCopy = 76.0)
        assertEquals(76.0, copySeed.blocks.single().sets.single().bodyWeightKgSnapshot!!, 0.0001)
        assertEquals(BandModifierMode.RESIST, copySeed.blocks.single().sets.single().bandMode)
        assertEquals("Light", copySeed.blocks.single().sets.single().bandLabel)
        assertEquals("10", copySeed.blocks.single().sets.single().value)
    }

    @Test
    fun sessionSeed_copyWithNonPositiveOverrideKeepsSourceSnapshot() {
        val swb = SessionWithBlocks(
            session = Session(id = 2, cycleId = 1, date = LocalDate.of(2026, 10, 1), title = "Pull"),
            blocks = listOf(
                com.fractanomics.crosstraining.data.model.BlockWithSets(
                    block = SessionBlock(id = 20, sessionId = 2, position = 0, name = "Pull-ups", kind = BlockKind.GYMNASTICS, format = "", scheme = "", mainExerciseId = 1),
                    sets = listOf(
                        BlockSet(id = 200, blockId = 20, position = 0, reps = 6, weight = 0.0, bodyWeightKgSnapshot = 80.0)
                    )
                )
            )
        )
        val copyDate = LocalDate.of(2026, 12, 26)
        // Cold-start weigh-in list resolves to 0.0: the copy must inherit the source snapshot, not 0 kg.
        val coldSeed = sessionSeed(swb, dateOverride = copyDate, bodyWeightKgOverrideForCopy = 0.0)
        assertEquals(80.0, coldSeed.blocks.single().sets.single().bodyWeightKgSnapshot!!, 0.0001)

        val warmSeed = sessionSeed(swb, dateOverride = copyDate, bodyWeightKgOverrideForCopy = 82.0)
        assertEquals(82.0, warmSeed.blocks.single().sets.single().bodyWeightKgSnapshot!!, 0.0001)
    }
}
