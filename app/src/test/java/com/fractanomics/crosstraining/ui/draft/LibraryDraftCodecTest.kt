package com.fractanomics.crosstraining.ui.draft

import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.util.ExerciseTargetMetric
import com.fractanomics.crosstraining.util.TargetMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryDraftCodecTest {

    @Test
    fun `encode and decode round-trips routine complex and exercise drafts losslessly`() {
        val routineDraft = RoutineDraftSnapshot(
            editingRoutineId = 42L,
            originalTitle = "Monday Push/Pull",
            originalNotes = "Focus on bar speed",
            originalItems = listOf(
                ActiveRoutineItemSnapshot(
                    kind = "BLOCK",
                    blockId = 7L,
                    blockTitle = "Clean Complex"
                )
            ),
            title = "Monday \"Heavy\" Push/Pull\nAmended",
            notes = "Keep elbows high\tRPE 8",
            items = listOf(
                ActiveRoutineItemSnapshot(
                    kind = "BLOCK",
                    blockId = 7L,
                    blockTitle = "Clean Complex",
                    targetSetsCount = 5,
                    exerciseTargets = mapOf(
                        101L to ActiveRoutineTargetSpecSnapshot(
                            metric = ExerciseTargetMetric.REPS.name,
                            mode = TargetMode.FIXED.name,
                            fixedValue = 2,
                            perSetValues = listOf(2, 2, 2, 2, 2)
                        )
                    ),
                    exerciseTargetsByName = mapOf(
                        "front squat" to ActiveRoutineTargetSpecSnapshot(
                            metric = ExerciseTargetMetric.REPS.name,
                            mode = TargetMode.PER_SET.name,
                            fixedValue = 3,
                            perSetValues = listOf(3, 3, 0, 2, 1)
                        )
                    )
                ),
                ActiveRoutineItemSnapshot(
                    kind = "EXERCISE",
                    exerciseId = 205L,
                    exerciseName = "Air Bike",
                    note = "Nasal pace",
                    defaultTrackedPrs = listOf(
                        ActiveTrackedPrSlotSnapshot(205L, "Air Bike", 1)
                    ),
                    targetSetsCount = 4,
                    targetSpec = ActiveRoutineTargetSpecSnapshot(
                        metric = ExerciseTargetMetric.CALORIES.name,
                        mode = TargetMode.PER_SET.name,
                        fixedValue = 15,
                        perSetValues = listOf(15, 15, 12, 0)
                    )
                )
            ),
            scrollOffsetPx = 284,
            updatedAtEpochMillis = 1_764_350_000_000L
        )

        val complexDraft = ComplexDraftSnapshot(
            editingComplexId = null,
            title = "Snatch + OHS \"Primer\"",
            instructions = "Every 2:00 x 5 sets:\n1 High Hang Snatch + 2 OHS",
            selectedExerciseIds = listOf(11L, 12L, 13L),
            trackedPrs = listOf(
                ActiveTrackedPrSlotSnapshot(11L, "Snatch", 1),
                ActiveTrackedPrSlotSnapshot(12L, "Overhead Squat", 3)
            ),
            scrollOffsetPx = 140,
            updatedAtEpochMillis = 1_764_350_001_000L
        )

        val exerciseDraft = ExerciseDraftSnapshot(
            editingExerciseId = 99L,
            originalName = "SkiErg",
            originalCategory = ExerciseCategory.MACHINE.name,
            originalMetricType = MetricType.CALORIES.name,
            name = "SkiErg Sprint",
            category = ExerciseCategory.MACHINE.name,
            metricType = MetricType.DISTANCE.name,
            updatedAtEpochMillis = 1_764_350_002_000L
        )

        val original = LibraryDraftsSnapshot(
            routineDraft = routineDraft,
            complexDraft = complexDraft,
            exerciseDraft = exerciseDraft
        )

        val encoded = LibraryDraftCodec.encode(original)
        val decoded = LibraryDraftCodec.decode(encoded)

        assertNotNull(decoded)
        assertEquals(original, decoded)
    }

    @Test
    fun `decode rejects blank corrupt unknown version and clean snapshots safely`() {
        assertNull(LibraryDraftCodec.decode(null))
        assertNull(LibraryDraftCodec.decode(""))
        assertNull(LibraryDraftCodec.decode("   "))
        assertNull(LibraryDraftCodec.decode("{not-json"))
        assertNull(LibraryDraftCodec.decode("""{"schemaVersion":99,"routineDraft":null}"""))
        assertNull(LibraryDraftCodec.decode("""{"schemaVersion":1}"""))

        val cleanPayload = LibraryDraftCodec.encode(
            LibraryDraftsSnapshot(
                routineDraft = RoutineDraftSnapshot(),
                complexDraft = ComplexDraftSnapshot(),
                exerciseDraft = ExerciseDraftSnapshot()
            )
        )
        assertNull(LibraryDraftCodec.decode(cleanPayload))
    }

    @Test
    fun `decode clamps negative scroll offset and preserves partial sub-drafts`() {
        val partial = LibraryDraftsSnapshot(
            complexDraft = ComplexDraftSnapshot(
                editingComplexId = 10L,
                originalTitle = "Barbell Flow",
                originalInstructions = "4 sets",
                originalExerciseIds = listOf(1L, 2L),
                title = "Barbell Flow v2",
                instructions = "4 sets",
                selectedExerciseIds = listOf(1L, 2L),
                scrollOffsetPx = -40,
                updatedAtEpochMillis = 500L
            )
        )
        val encoded = LibraryDraftCodec.encode(partial)
        val decoded = LibraryDraftCodec.decode(encoded)

        assertNotNull(decoded)
        assertNull(decoded?.routineDraft)
        assertNull(decoded?.exerciseDraft)
        assertEquals(0, decoded?.complexDraft?.scrollOffsetPx)
        assertEquals("Barbell Flow v2", decoded?.complexDraft?.title)
    }

    @Test
    fun `routine alternatives round-trip cleanly and legacy v1 drafts without alternatives decode with empty lists`() {
        val primaryWithAlts = ActiveRoutineItemSnapshot(
            kind = "EXERCISE",
            exerciseId = 10L,
            exerciseName = "Back Squat",
            targetSetsCount = 4,
            targetSpec = ActiveRoutineTargetSpecSnapshot(
                metric = ExerciseTargetMetric.REPS.name,
                mode = TargetMode.FIXED.name,
                fixedValue = 5,
                perSetValues = listOf(5, 5, 5, 5)
            ),
            alternatives = listOf(
                ActiveRoutineAlternativeSnapshot(
                    kind = "EXERCISE",
                    exerciseId = 11L,
                    exerciseName = "Front Squat",
                    note = "Clean grip",
                    defaultTrackedPrs = listOf(ActiveTrackedPrSlotSnapshot(11L, "Front Squat", 3))
                ),
                ActiveRoutineAlternativeSnapshot(
                    kind = "BLOCK",
                    blockId = 99L,
                    blockTitle = "Leg Primer Complex",
                    targetSetsCount = 3,
                    exerciseTargets = mapOf(
                        12L to ActiveRoutineTargetSpecSnapshot(
                            metric = ExerciseTargetMetric.CALORIES.name,
                            mode = TargetMode.PER_SET.name,
                            fixedValue = 15,
                            perSetValues = listOf(15, 0, 12)
                        )
                    )
                )
            )
        )
        val draft = RoutineDraftSnapshot(
            editingRoutineId = 50L,
            originalTitle = "Lower Day",
            originalNotes = "",
            originalItems = listOf(primaryWithAlts),
            title = "Lower Day",
            notes = "",
            items = listOf(primaryWithAlts),
            updatedAtEpochMillis = 1234L
        )
        assertFalse(draft.hasUnsavedChanges())

        val mutatedDraft = draft.copy(
            items = listOf(primaryWithAlts.copy(alternatives = emptyList()))
        )
        assertTrue(mutatedDraft.hasUnsavedChanges())

        val encoded = LibraryDraftCodec.encode(LibraryDraftsSnapshot(routineDraft = mutatedDraft))
        val decoded = LibraryDraftCodec.decode(encoded)!!.routineDraft!!
        assertEquals(2, decoded.originalItems[0].alternatives.size)
        assertEquals("Front Squat", decoded.originalItems[0].alternatives[0].exerciseName)
        assertEquals("Clean grip", decoded.originalItems[0].alternatives[0].note)
        assertEquals(listOf(15, 0, 12), decoded.originalItems[0].alternatives[1].exerciseTargets[12L]!!.perSetValues)
        assertTrue(decoded.items[0].alternatives.isEmpty())

        // Legacy v1 JSON lacking `alternatives` key decodes cleanly with emptyList()
        val legacyJson = """{"schemaVersion":1,"routineDraft":{"editingRoutineId":50,"originalTitle":"Old","originalNotes":"","originalItems":[],"title":"Edited Title","notes":"","items":[{"kind":"EXERCISE","blockId":0,"blockTitle":"","exerciseId":10,"exerciseName":"Back Squat","note":"","defaultTrackedPrs":[],"targetSetsCount":null,"targetSpec":null,"exerciseTargets":{},"exerciseTargetsByName":{}}],"scrollOffsetPx":0,"updatedAtEpochMillis":99}}"""
        val legacyDecoded = LibraryDraftCodec.decode(legacyJson)!!
        assertTrue(legacyDecoded.routineDraft!!.items.single().alternatives.isEmpty())
    }
}
