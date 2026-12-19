package com.fractanomics.crosstraining.data

import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.ui.screens.filterIsometricExercises
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IsometricCatalogTest {

    @Test
    fun `catalog contains exactly 34 unique exercises with valid static cues and non-empty taxonomy`() {
        assertEquals(34, IsometricCatalog.entries.size)
        assertEquals(34, IsometricCatalog.entries.map { it.slug }.toSet().size)
        assertEquals(
            34,
            IsometricCatalog.entries.map { IsometricCatalog.normalizeName(it.name) }.toSet().size
        )

        IsometricCatalog.entries.forEach { meta ->
            assertTrue("Tension must be > 0 for ${meta.name}", meta.referenceTensionSec > 0)
            assertTrue("Rest must be > 0 for ${meta.name}", meta.referenceRestSec > 0)
            assertTrue("Cue must not be blank for ${meta.name}", meta.cueText.isNotBlank())
            assertTrue("Sub-targets must not be empty for ${meta.name}", meta.subTargets.isNotEmpty())
            assertEquals(
                meta.purpose != IsometricPurpose.TENDON_STRENGTH,
                meta.showRehabPainNotice
            )
        }
    }

    @Test
    fun `seed defaults include all 34 isometric exercises without tracking rep maxes`() {
        val seededIso = SeedData.defaults.filter { it.category == ExerciseCategory.ISOMETRIC }
        assertEquals(34, seededIso.size)
        seededIso.forEach { ex ->
            assertEquals(MetricType.TIME, ex.metricType)
            assertEquals("sec", ex.unit)
            assertFalse("${ex.name} must not track rep maxes", ex.tracksRepMax)
            assertNotNull(IsometricCatalog.findByName(ex.name))
        }
    }

    @Test
    fun `resolveMetadata falls back gracefully for custom user-added isometric exercise`() {
        val custom = Exercise(
            id = 999L,
            name = "Custom Dead Hang Hold",
            category = ExerciseCategory.ISOMETRIC,
            metricType = MetricType.TIME,
            unit = "sec",
            tracksRepMax = false,
            notes = "Keep shoulders softly engaged."
        )
        val meta = IsometricCatalog.resolveMetadata(custom)
        assertEquals("custom-999", meta.slug)
        assertEquals(custom.name, meta.name)
        assertEquals("Keep shoulders softly engaged.", meta.cueText)
        assertEquals(IsometricCatalog.DEFAULT_TENSION_SEC, meta.referenceTensionSec)
        assertEquals(IsometricCatalog.DEFAULT_REST_SEC, meta.referenceRestSec)
    }

    @Test
    fun `filterIsometricExercises filters by pattern, purpose, sub-target, equipment, and search`() {
        val seededIso = SeedData.defaults
            .filter { it.category == ExerciseCategory.ISOMETRIC }
            .mapIndexed { idx, ex -> ex.copy(id = idx + 1L) }

        val pushOnly = filterIsometricExercises(seededIso, "", IsometricPattern.PUSH, null, null, null)
        assertEquals(13, pushOnly.size)

        val bandRehab = filterIsometricExercises(
            seededIso, "", null, IsometricPurpose.REHAB, null, IsometricEquipment.RESISTANCE_BAND
        )
        assertTrue(bandRehab.isNotEmpty())
        assertTrue(bandRehab.all { (_, m) -> m.purpose == IsometricPurpose.REHAB && m.equipment == IsometricEquipment.RESISTANCE_BAND })

        val spanishSearch = filterIsometricExercises(seededIso, "spanish", null, null, null, null)
        assertEquals(1, spanishSearch.size)
        assertEquals("Spanish Squat Isometric Hold", spanishSearch.first().first.name)
    }
}
