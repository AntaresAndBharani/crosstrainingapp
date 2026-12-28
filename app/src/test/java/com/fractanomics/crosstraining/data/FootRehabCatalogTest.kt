package com.fractanomics.crosstraining.data

import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.IsometricLog
import com.fractanomics.crosstraining.data.model.IsometricLogSource
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.ui.screens.buildDailyIsometricSummaries
import com.fractanomics.crosstraining.ui.screens.filterFootRehabExercises
import com.fractanomics.crosstraining.ui.screens.groupFootRehabByIntent
import com.fractanomics.crosstraining.util.DailyRoutineCodec
import com.fractanomics.crosstraining.util.DailyRoutineItemType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class FootRehabCatalogTest {

    private fun seededFootRehab(): List<Exercise> = SeedData.defaults
        .filter { it.category == ExerciseCategory.FOOT_REHAB }
        .mapIndexed { idx, ex -> ex.copy(id = idx + 1L) }

    @Test
    fun `catalog has 36 unique slugs and names evenly split across rehab strength and mobility`() {
        assertEquals(36, FootRehabCatalog.entries.size)
        assertEquals(36, FootRehabCatalog.entries.map { it.slug }.toSet().size)
        assertEquals(36, FootRehabCatalog.entries.map { FootRehabCatalog.normalizeName(it.name) }.toSet().size)

        val byIntent = FootRehabCatalog.entries.groupingBy { it.intent }.eachCount()
        assertEquals(12, byIntent[FootRehabIntent.REHAB])
        assertEquals(12, byIntent[FootRehabIntent.STRENGTH])
        assertEquals(12, byIntent[FootRehabIntent.MOBILITY])

        FootRehabCatalog.entries.forEach { meta ->
            assertEquals(
                "showRehabPainNotice mismatch for ${meta.slug}",
                meta.intent == FootRehabIntent.REHAB,
                meta.showRehabPainNotice
            )
        }
    }

    @Test
    fun `seed defaults include every foot strength exercise without collisions or rep max tracking`() {
        val allNames = SeedData.defaults.map { FootRehabCatalog.normalizeName(it.name) }
        assertEquals("SeedData.defaults must have unique exercise names", allNames.size, allNames.toSet().size)

        val seeded = SeedData.defaults.filter { it.category == ExerciseCategory.FOOT_REHAB }
        assertEquals(36, seeded.size)
        seeded.forEach { ex ->
            assertFalse("${ex.name} must not track rep maxes", ex.tracksRepMax)
            assertNotNull(FootRehabCatalog.findByName(ex.name))
        }
        assertEquals("Foot Strength", ExerciseCategory.FOOT_REHAB.label)
        assertTrue(ExerciseCategory.FOOT_REHAB.isCompletionOnly)
        assertTrue(ExerciseCategory.ISOMETRIC.isCompletionOnly)
        assertFalse(ExerciseCategory.BARBELL.isCompletionOnly)
    }

    @Test
    fun `starter routines reference valid catalog slugs`() {
        assertEquals(3, FootRehabCatalog.starterRoutines.size)
        FootRehabCatalog.starterRoutines.forEach { spec ->
            assertTrue(spec.exerciseSlugs.isNotEmpty())
            spec.exerciseSlugs.forEach { slug ->
                assertNotNull("Unknown slug $slug in ${spec.name}", FootRehabCatalog.findBySlug(slug))
            }
        }
    }

    @Test
    fun `starter routine blocks round-trip through DailyRoutineCodec header`() {
        val meta = FootRehabCatalog.entries.first()
        val block = FootRehabStarterRoutines.buildBlock(routineId = 5L, position = 0, exerciseName = meta.name, exerciseId = 77L)
        val decoded = DailyRoutineCodec.decodeItemHeader(block.notes)
        assertNotNull(decoded)
        assertEquals(DailyRoutineItemType.EXERCISE, decoded!!.itemType)
        assertEquals(77L, decoded.refId)
        assertEquals(meta.name, decoded.refName)
    }

    @Test
    fun `resolveMetadata returns catalog entry or safe fallback for custom exercises`() {
        val meta = FootRehabCatalog.entries.first()
        val known = Exercise(id = 1L, name = meta.name, category = ExerciseCategory.FOOT_REHAB, metricType = meta.metricType, unit = "")
        assertEquals(meta.slug, FootRehabCatalog.resolveMetadata(known).slug)

        val custom = Exercise(id = 99L, name = "My ankle drill", category = ExerciseCategory.FOOT_REHAB, metricType = MetricType.TIME, unit = "sec")
        val fallback = FootRehabCatalog.resolveMetadata(custom)
        assertEquals("custom-99", fallback.slug)
        assertEquals(FootRehabCatalog.DEFAULT_WORK_SEC, fallback.referenceWorkSec)
        assertEquals(FootRehabCatalog.DEFAULT_REST_SEC, fallback.referenceRestSec)
        assertFalse(fallback.showRehabPainNotice)
    }

    @Test
    fun `filterFootRehabExercises filters by search focus intent and equipment`() {
        val all = seededFootRehab()
        assertEquals(36, filterFootRehabExercises(all, "", null, null, null).size)

        val focusSizes = FootRehabFocus.entries.sumOf { f -> filterFootRehabExercises(all, "", f, null, null).size }
        assertEquals(36, focusSizes)

        val intentSizes = FootRehabIntent.entries.sumOf { i -> filterFootRehabExercises(all, "", null, i, null).size }
        assertEquals(36, intentSizes)

        val equipSizes = FootRehabEquipment.entries.sumOf { e -> filterFootRehabExercises(all, "", null, null, e).size }
        assertEquals(36, equipSizes)

        val firstName = FootRehabCatalog.entries.first().name
        val searched = filterFootRehabExercises(all, "  ${firstName.uppercase()}  ", null, null, null)
        assertTrue(searched.any { it.first.name == firstName })
        assertTrue(filterFootRehabExercises(all, "zzz-no-match", null, null, null).isEmpty())
    }

    @Test
    fun `v17 migration delta lists exactly the 16 new exercises and the new mobility starter`() {
        val added = FootRehabCatalog.v17AddedSlugs
        assertEquals(16, added.size)
        added.forEach { slug -> assertNotNull("Unknown v17 slug $slug", FootRehabCatalog.findBySlug(slug)) }

        // The 16 additions are the tail of the catalog; the first 20 are the original v16 entries.
        val originalV16Slugs = FootRehabCatalog.entries.take(20).map { it.slug }.toSet()
        assertTrue("v17 additions must not include original v16 slugs", added.intersect(originalV16Slugs).isEmpty())
        assertEquals(FootRehabCatalog.entries.drop(20).map { it.slug }.toSet(), added)

        val addedIntents = FootRehabCatalog.entries.filter { it.slug in added }.groupingBy { it.intent }.eachCount()
        assertEquals(4, addedIntents[FootRehabIntent.REHAB])
        assertEquals(4, addedIntents[FootRehabIntent.STRENGTH])
        assertEquals(8, addedIntents[FootRehabIntent.MOBILITY])

        assertEquals(setOf("Foot & Ankle Mobility Flow"), FootRehabCatalog.v17AddedStarterNames)
        val starterNames = FootRehabCatalog.starterRoutines.map { it.name }.toSet()
        assertTrue(starterNames.containsAll(FootRehabCatalog.v17AddedStarterNames))
        assertFalse("Flat Feet Daily Activation" in FootRehabCatalog.v17AddedStarterNames)
        assertFalse("Flat Feet Strength & Stability" in FootRehabCatalog.v17AddedStarterNames)
    }

    @Test
    fun `groupFootRehabByIntent preserves canonical order and omits empty groups`() {
        val all = filterFootRehabExercises(seededFootRehab(), "", null, null, null)
        val grouped = groupFootRehabByIntent(all)
        assertEquals(
            listOf(FootRehabIntent.REHAB, FootRehabIntent.STRENGTH, FootRehabIntent.MOBILITY),
            grouped.map { it.first }
        )
        assertEquals(listOf(12, 12, 12), grouped.map { it.second.size })

        val onlyMobility = filterFootRehabExercises(seededFootRehab(), "", null, FootRehabIntent.MOBILITY, null)
        val mobilityGroups = groupFootRehabByIntent(onlyMobility)
        assertEquals(listOf(FootRehabIntent.MOBILITY), mobilityGroups.map { it.first })
        assertEquals(12, mobilityGroups.single().second.size)
    }

    @Test
    fun `daily summaries split isometric and foot rehab logs and stay backward compatible`() {
        val zone = ZoneId.of("UTC")
        val millis = 1766130000000L
        fun log(id: String, exId: Long) = IsometricLog(
            id = id, exerciseId = exId, completedAtMillis = millis,
            sourceType = IsometricLogSource.STANDALONE, routineId = null,
            updatedAtMillis = millis, deletedAtMillis = null
        )
        val logs = listOf(log("a", 1L), log("b", 2L))

        val legacy = buildDailyIsometricSummaries(logs, emptyList(), zone)
        assertEquals(1, legacy.size)
        assertEquals(ExerciseCategory.ISOMETRIC, legacy.single().category)
        assertEquals(2, legacy.single().logs.size)

        val split = buildDailyIsometricSummaries(
            logs, emptyList(), zone,
            exerciseCategories = mapOf(1L to ExerciseCategory.ISOMETRIC, 2L to ExerciseCategory.FOOT_REHAB)
        )
        assertEquals(2, split.size)
        assertEquals(listOf(ExerciseCategory.ISOMETRIC, ExerciseCategory.FOOT_REHAB), split.map { it.category })
        assertEquals(1, split[0].logs.size)
        assertEquals(1, split[1].logs.size)
    }

    @Test
    fun `backup csv round-trips foot rehab exercise category and completion logs`() {
        val meta = FootRehabCatalog.entries.first()
        val original = BackupData(
            exercises = listOf(
                Exercise(
                    id = 11L, name = meta.name, category = ExerciseCategory.FOOT_REHAB,
                    metricType = meta.metricType, unit = meta.metricType.defaultUnit, tracksRepMax = false
                )
            ),
            isometricLogs = listOf(
                IsometricLog(
                    id = "fr-1", exerciseId = 11L, completedAtMillis = 1766130000000L,
                    sourceType = IsometricLogSource.STANDALONE, routineId = null,
                    updatedAtMillis = 1766130000000L, deletedAtMillis = null
                )
            )
        )
        val decoded = BackupCsv.decode(BackupCsv.encode(original))
        assertEquals(ExerciseCategory.FOOT_REHAB, decoded.exercises.single().category)
        assertEquals(original.isometricLogs, decoded.isometricLogs)
        assertNull(decoded.isometricLogs.single().deletedAtMillis)
    }
}
