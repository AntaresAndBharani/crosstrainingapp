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

    private fun stdExercise(name: String, category: ExerciseCategory = ExerciseCategory.BARBELL, id: Long = 1L) =
        Exercise(
            id = id,
            name = name,
            category = category,
            metricType = MetricType.WEIGHT,
            unit = MetricType.WEIGHT.defaultUnit
        )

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
    fun customIsometricUsesGenericIsometricFallbackInsteadOfLegsOrDynamicMatches() {
        listOf(
            "Copenhagen Adductor Plank Hold",
            "Plank Isometric Hold",
            "Custom Barbell Row Iso"
        ).forEachIndexed { idx, name ->
            val custom = Exercise(
                id = 500L + idx,
                name = name,
                category = ExerciseCategory.ISOMETRIC,
                metricType = MetricType.TIME,
                unit = MetricType.TIME.defaultUnit
            )
            val resolved = ExerciseIllustrationCatalog.resolve(custom)
            assertTrue("Custom isometric '$name' must resolve as fallback", resolved.isFallback)
            assertEquals(R.drawable.ex_fallback_isometric, resolved.resId)
        }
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
    fun all23StandardDefaultExercisesResolveToUniqueNonFallbackDrawables() {
        val sharedCalisthenicsAliases = mapOf(
            "Dips" to R.drawable.ex_std_dips,
            "Chin-ups" to R.drawable.ex_std_pull_ups,
            "Muscle-ups" to R.drawable.ex_std_bar_muscle_up
        )
        val standardDefaults = SeedData.defaults.filter { !it.category.isCompletionOnly }
        assertEquals(26, standardDefaults.size)

        standardDefaults.forEachIndexed { idx, ex ->
            val resolved = ExerciseIllustrationCatalog.resolve(ex.copy(id = idx + 1L))
            assertFalse("Expected non-fallback illustration for ${ex.name}", resolved.isFallback)
            assertNotEquals("Expected non-zero drawable ID for ${ex.name}", 0, resolved.resId)
            sharedCalisthenicsAliases[ex.name]?.let { expectedResId ->
                assertEquals("Expected canonical drawable for ${ex.name}", expectedResId, resolved.resId)
            }
        }

        val originalDefaults = standardDefaults.filterNot { it.name in sharedCalisthenicsAliases }
        assertEquals(23, originalDefaults.size)
        val resolvedIds = originalDefaults.mapIndexed { idx, ex ->
            ExerciseIllustrationCatalog.resolve(ex.copy(id = idx + 1L)).resId
        }
        assertEquals(
            "Every built-in standard exercise must map to a unique drawable",
            23,
            resolvedIds.toSet().size
        )
    }

    @Test
    fun all69BuiltInAndCrossFitStaplesHaveUniqueNonFallbackDrawables() {
        val sharedCalisthenicsAliases = setOf("Dips", "Chin-ups", "Muscle-ups")
        val crossFitStaples = listOf(
            "Bar Muscle-up", "Ring Muscle-up", "Dips", "Handstand Push-up",
            "Burpees", "Wall Balls", "Double Unders", "Rope Climb",
            "Plank", "Hollow Hold", "Sit-ups", "Pistol Squat"
        )
        assertEquals(12, crossFitStaples.size)
        assertEquals(35, ExerciseIllustrationCatalog.registeredStandardDrawables.size)

        val isoIds = IsometricCatalog.entries.mapIndexed { idx, meta ->
            ExerciseIllustrationCatalog.resolve(
                Exercise(id = idx + 1L, name = meta.name, category = ExerciseCategory.ISOMETRIC, metricType = MetricType.TIME, unit = "sec")
            ).also { assertFalse(it.isFallback) }.resId
        }
        val stdDefaults = SeedData.defaults.filter { !it.category.isCompletionOnly }
        stdDefaults.forEachIndexed { idx, ex ->
            assertFalse(
                "Expected non-fallback illustration for ${ex.name}",
                ExerciseIllustrationCatalog.resolve(ex.copy(id = 100L + idx)).isFallback
            )
        }
        val stdIds = stdDefaults
            .filterNot { it.name in sharedCalisthenicsAliases }
            .mapIndexed { idx, ex ->
                ExerciseIllustrationCatalog.resolve(ex.copy(id = 100L + idx))
                    .also { assertFalse(it.isFallback) }.resId
            }
        val cfIds = crossFitStaples.mapIndexed { idx, name ->
            ExerciseIllustrationCatalog.resolve(stdExercise(name, ExerciseCategory.GYMNASTICS, 200L + idx))
                .also { assertFalse("Expected bespoke drawable for $name", it.isFallback) }.resId
        }

        val combined = isoIds + stdIds + cfIds
        assertEquals(69, combined.size)
        assertEquals("All 69 built-in + CrossFit exercises must map to unique drawables", 69, combined.toSet().size)
    }

    @Test
    fun aliasesAndVariantsResolveAccurately() {
        val expectations = listOf(
            // Shorthand acronyms & direct synonyms
            "C&J" to R.drawable.ex_std_clean_and_jerk,
            "Clean + Jerk" to R.drawable.ex_std_clean_and_jerk,
            "OHS" to R.drawable.ex_std_overhead_squat,
            "T2B" to R.drawable.ex_std_toes_to_bar,
            "HSPU" to R.drawable.ex_std_handstand_push_up,
            "DU" to R.drawable.ex_std_double_unders,
            "BMU" to R.drawable.ex_std_bar_muscle_up,
            "RMU" to R.drawable.ex_std_ring_muscle_up,
            "C2B" to R.drawable.ex_std_pull_ups,
            "WB" to R.drawable.ex_std_wall_balls,
            "DL" to R.drawable.ex_std_deadlift,
            "RDL" to R.drawable.ex_std_deadlift,
            "Assault Bike" to R.drawable.ex_std_air_bike,
            "Echo Bike" to R.drawable.ex_std_air_bike,
            "Row" to R.drawable.ex_std_rower,
            "Concept2 Row" to R.drawable.ex_std_rower,
            "Ski" to R.drawable.ex_std_skierg,
            "Running" to R.drawable.ex_std_run,
            // Specific-first variants
            "Hang Power Clean" to R.drawable.ex_std_power_clean,
            "Hang Clean" to R.drawable.ex_std_clean,
            "Squat Clean" to R.drawable.ex_std_clean,
            "Hang Power Snatch" to R.drawable.ex_std_power_snatch,
            "Squat Snatch" to R.drawable.ex_std_snatch,
            "Power Clean & Push Jerk" to R.drawable.ex_std_clean_and_jerk,
            "Split Jerk" to R.drawable.ex_std_jerk,
            "Incline Bench Press" to R.drawable.ex_std_bench_press,
            "Snatch Grip Deadlift" to R.drawable.ex_std_deadlift,
            "Ring Dips" to R.drawable.ex_std_dips,
            "Bench Dips" to R.drawable.ex_std_dips,
            "Burpee Box Jump Overs" to R.drawable.ex_std_burpees,
            "Burpee Pull-ups" to R.drawable.ex_std_burpees,
            "AbMat Sit-ups" to R.drawable.ex_std_sit_ups,
            "Single Unders" to R.drawable.ex_std_double_unders,
            "Side Plank" to R.drawable.ex_std_plank,
            "Hollow Rock" to R.drawable.ex_std_hollow_hold,
            "Strict Pull-ups" to R.drawable.ex_std_pull_ups,
            "Chin-ups" to R.drawable.ex_std_pull_ups,
            "Deficit HSPU" to R.drawable.ex_std_handstand_push_up,
            // Plural & bare-bench variants
            "Deadlifts" to R.drawable.ex_std_deadlift,
            "Sumo Deadlifts" to R.drawable.ex_std_deadlift,
            "Front Squats" to R.drawable.ex_std_front_squat,
            "Back Squats" to R.drawable.ex_std_back_squat,
            "Overhead Squats" to R.drawable.ex_std_overhead_squat,
            "Squats" to R.drawable.ex_std_back_squat,
            "Close Grip Bench" to R.drawable.ex_std_bench_press,
            "Incline Bench" to R.drawable.ex_std_bench_press,
            "DB Bench Press" to R.drawable.ex_std_bench_press,
            "Decline Bench Sit-ups" to R.drawable.ex_std_sit_ups
        )

        expectations.forEach { (name, expectedResId) ->
            val resolved = ExerciseIllustrationCatalog.resolve(stdExercise(name, ExerciseCategory.OTHER))
            assertFalse("Expected non-fallback for alias/variant '$name'", resolved.isFallback)
            assertEquals("Unexpected drawable for '$name'", expectedResId, resolved.resId)
        }
    }

    @Test
    fun falsePositiveGuardrailsKeepUnmatchedExercisesOnCategoryFallback() {
        val unmatched = listOf(
            "Barbell Row" to ExerciseCategory.BARBELL,
            "Pendlay Row" to ExerciseCategory.BARBELL,
            "Dumbbell Row" to ExerciseCategory.ACCESSORY,
            "Inverted Row" to ExerciseCategory.GYMNASTICS,
            "Bulgarian Split Squat" to ExerciseCategory.ACCESSORY,
            "Goblet Squat" to ExerciseCategory.ACCESSORY,
            "Hack Squat" to ExerciseCategory.MACHINE,
            "Leg Press" to ExerciseCategory.MACHINE,
            "Pallof Press" to ExerciseCategory.ACCESSORY,
            "Clean Pull" to ExerciseCategory.BARBELL,
            "Snatch Pull" to ExerciseCategory.BARBELL,
            "Battle Ropes" to ExerciseCategory.ACCESSORY,
            "Broad Jump" to ExerciseCategory.GYMNASTICS,
            "Wall Walk" to ExerciseCategory.GYMNASTICS,
            "L-Sit Hold" to ExerciseCategory.GYMNASTICS,
            "Face Pull" to ExerciseCategory.ACCESSORY,
            "Lat Pulldown" to ExerciseCategory.MACHINE,
            "Hip Abduction" to ExerciseCategory.MACHINE,
            "Incline Bench Dumbbell Curl" to ExerciseCategory.ACCESSORY,
            "Dumbbell Bench Row" to ExerciseCategory.ACCESSORY
        )

        unmatched.forEach { (name, category) ->
            val resolved = ExerciseIllustrationCatalog.resolve(stdExercise(name, category))
            assertTrue("Expected fallback for '$name' (no false positive)", resolved.isFallback)
            assertEquals(ExerciseIllustrationCatalog.fallbackForCategory(category), resolved.resId)
        }
    }

    @Test
    fun allFootRehabCatalogEntriesResolveToUniqueNonFallbackDrawables() {
        assertEquals(36, FootRehabCatalog.entries.size)
        val resolved = FootRehabCatalog.entries.mapIndexed { idx, meta ->
            ExerciseIllustrationCatalog.resolve(
                Exercise(id = 500L + idx, name = meta.name, category = ExerciseCategory.FOOT_REHAB, metricType = meta.metricType, unit = meta.metricType.defaultUnit)
            ).also { assertFalse("Expected non-fallback for ${meta.name}", it.isFallback) }.resId
        }
        assertEquals(36, resolved.toSet().size)
    }

    @Test
    fun customFootRehabExerciseUsesFootRehabFallback() {
        val resolved = ExerciseIllustrationCatalog.resolve(
            Exercise(id = 900L, name = "My custom ankle drill", category = ExerciseCategory.FOOT_REHAB, metricType = MetricType.REPS, unit = "reps")
        )
        assertTrue(resolved.isFallback)
        assertEquals(R.drawable.ex_fallback_foot_rehab, resolved.resId)
        assertNotEquals(
            ExerciseIllustrationCatalog.fallbackForCategory(ExerciseCategory.ISOMETRIC),
            ExerciseIllustrationCatalog.fallbackForCategory(ExerciseCategory.FOOT_REHAB)
        )
    }
}
