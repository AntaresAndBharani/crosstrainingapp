package com.fractanomics.crosstraining.data

import com.fractanomics.crosstraining.R
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseIllustrationCatalogTest {

    @Test
    fun all34IsometricsResolveToUniqueNonFallbackDrawables() {
        val entries = IsometricCatalog.entries
        assertEquals(34, entries.size)
        assertEquals(
            entries.map { it.slug }.toSet(),
            ExerciseIllustrationCatalog.registeredIsometricSlugs
        )

        val resolvedIds = entries.mapIndexed { idx, meta ->
            val ex = Exercise(
                id = idx + 1L,
                name = meta.name,
                category = ExerciseCategory.ISOMETRIC,
                metricType = MetricType.TIME,
                unit = MetricType.TIME.defaultUnit,
                tracksRepMax = false
            )
            val resolved = ExerciseIllustrationCatalog.resolve(ex)
            assertFalse("Expected non-fallback illustration for ${meta.name}", resolved.isFallback)
            assertNotEquals("Expected non-zero drawable ID for ${meta.name}", 0, resolved.resId)
            resolved.resId
        }

        assertEquals(
            "Every built-in isometric must map to a unique drawable",
            entries.size,
            resolvedIds.toSet().size
        )
    }

    @Test
    fun resolveNormalizesCaseAndWhitespaceForIsometrics() {
        val ex = Exercise(
            id = 99L,
            name = "   spanish   squat isometric hold  ",
            category = ExerciseCategory.ISOMETRIC,
            metricType = MetricType.TIME,
            unit = MetricType.TIME.defaultUnit
        )
        val resolved = ExerciseIllustrationCatalog.resolve(ex)
        assertFalse(resolved.isFallback)
        assertEquals(R.drawable.ex_iso_spanish_squat, resolved.resId)
    }

    @Test
    fun customIsometricUsesGenericIsometricFallbackInsteadOfLegs() {
        val custom = Exercise(
            id = 500L,
            name = "Copenhagen Adductor Plank Hold",
            category = ExerciseCategory.ISOMETRIC,
            metricType = MetricType.TIME,
            unit = MetricType.TIME.defaultUnit
        )
        val resolved = ExerciseIllustrationCatalog.resolve(custom)
        assertTrue("Custom isometric must resolve as fallback", resolved.isFallback)
        assertEquals(R.drawable.ex_fallback_isometric, resolved.resId)
        assertNotEquals(R.drawable.ex_iso_spanish_squat, resolved.resId)
        assertNotEquals(R.drawable.ex_iso_pin_squat_press, resolved.resId)
    }

    @Test
    fun allCategoriesHaveDistinctNonZeroFallbackDrawables() {
        val ids = ExerciseCategory.entries.map { category ->
            val id = ExerciseIllustrationCatalog.fallbackForCategory(category)
            assertNotEquals("Expected non-zero fallback for $category", 0, id)
            id
        }
        assertEquals(ExerciseCategory.entries.size, ids.toSet().size)
    }

    @Test
    fun pr1StandardDefaultExercisesResolveToCategoryFallbacks() {
        val standardDefaults = SeedData.defaults.filter { it.category != ExerciseCategory.ISOMETRIC }
        assertEquals(23, standardDefaults.size)
        standardDefaults.forEachIndexed { idx, ex ->
            val resolved = ExerciseIllustrationCatalog.resolve(ex.copy(id = idx + 1L))
            assertTrue("Expected PR 1 fallback for ${ex.name}", resolved.isFallback)
            assertEquals(
                ExerciseIllustrationCatalog.fallbackForCategory(ex.category),
                resolved.resId
            )
            assertNotEquals(0, resolved.resId)
        }
    }
}
