package com.fractanomics.crosstraining.data

import androidx.annotation.DrawableRes
import com.fractanomics.crosstraining.R
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory

/**
 * Resolved offline illustration resource for an [Exercise].
 *
 * [isFallback] is true when the illustration comes from a category/generic fallback
 * rather than a bespoke diagram for that specific movement.
 */
data class ExerciseIllustration(
    @DrawableRes val resId: Int,
    val isFallback: Boolean
)

/**
 * Static offline resolver mapping bundled exercises to compressed WebP drawables
 * stored in `res/drawable-nodpi/`.
 *
 * Resolution precedence:
 * 1. Exact isometric slug match via [IsometricCatalog.findByName] (never falls back
 *    to [IsometricCatalog.resolveMetadata] so custom user-created isometrics receive
 *    the dedicated generic isometric fallback instead of `LEGS`).
 * 2. Exact normalized standard exercise name match (populated in PR 2).
 * 3. Category fallback via [fallbackForCategory].
 */
object ExerciseIllustrationCatalog {

    private val isometricBySlug: Map<String, Int> = mapOf(
        // Push (13)
        "iso-pin-bench-press" to R.drawable.ex_iso_pin_bench_press,
        "iso-banded-pec-fly" to R.drawable.ex_iso_banded_pec_fly,
        "iso-bottom-push-up" to R.drawable.ex_iso_bottom_push_up,
        "iso-banded-chest-press" to R.drawable.ex_iso_banded_chest_press,
        "iso-doorway-ir" to R.drawable.ex_iso_doorway_ir,
        "iso-banded-ir" to R.drawable.ex_iso_banded_ir,
        "iso-banded-triceps-pushdown" to R.drawable.ex_iso_banded_triceps_pushdown,
        "iso-pin-overhead-press" to R.drawable.ex_iso_pin_overhead_press,
        "iso-banded-overhead-press" to R.drawable.ex_iso_banded_overhead_press,
        "iso-wall-shoulder-flexion" to R.drawable.ex_iso_wall_shoulder_flexion,
        "iso-wall-shoulder-abduction" to R.drawable.ex_iso_wall_shoulder_abduction,
        "iso-doorway-er" to R.drawable.ex_iso_doorway_er,
        "iso-banded-er" to R.drawable.ex_iso_banded_er,
        // Pull (6)
        "iso-top-pull-up-hold" to R.drawable.ex_iso_top_pull_up_hold,
        "iso-90-flexed-arm-hang" to R.drawable.ex_iso_90_flexed_arm_hang,
        "iso-banded-straight-arm-lat" to R.drawable.ex_iso_banded_straight_arm_lat,
        "iso-banded-row" to R.drawable.ex_iso_banded_row,
        "iso-banded-pull-apart" to R.drawable.ex_iso_banded_pull_apart,
        "iso-banded-face-pull" to R.drawable.ex_iso_banded_face_pull,
        // Forearm/Elbow (4)
        "iso-wrist-extension" to R.drawable.ex_iso_wrist_extension,
        "iso-wrist-flexion" to R.drawable.ex_iso_wrist_flexion,
        "iso-forearm-pronation" to R.drawable.ex_iso_forearm_pronation,
        "iso-rolled-towel-grip" to R.drawable.ex_iso_rolled_towel_grip,
        // Legs (11)
        "iso-pin-squat-press" to R.drawable.ex_iso_pin_squat_press,
        "iso-spanish-squat" to R.drawable.ex_iso_spanish_squat,
        "iso-split-squat-hold" to R.drawable.ex_iso_split_squat_hold,
        "iso-banded-tke" to R.drawable.ex_iso_banded_tke,
        "iso-wall-sit" to R.drawable.ex_iso_wall_sit,
        "iso-leg-press-90-90" to R.drawable.ex_iso_leg_press_90_90,
        "iso-seated-quad-set" to R.drawable.ex_iso_seated_quad_set,
        "iso-hamstring-lock" to R.drawable.ex_iso_hamstring_lock,
        "iso-banded-hamstring-curl" to R.drawable.ex_iso_banded_hamstring_curl,
        "iso-banded-hip-abduction" to R.drawable.ex_iso_banded_hip_abduction,
        "iso-calf-raise-hold" to R.drawable.ex_iso_calf_raise_hold
    )

    // Populated in PR 2 with the 23 non-isometric SeedData.defaults exercises.
    private val standardByNormalizedName: Map<String, Int> = emptyMap()

    internal val registeredIsometricSlugs: Set<String>
        get() = isometricBySlug.keys

    fun resolve(exercise: Exercise): ExerciseIllustration {
        IsometricCatalog.findByName(exercise.name)?.let { meta ->
            isometricBySlug[meta.slug]?.let { resId ->
                return ExerciseIllustration(resId = resId, isFallback = false)
            }
        }
        val normalized = IsometricCatalog.normalizeName(exercise.name)
        standardByNormalizedName[normalized]?.let { resId ->
            return ExerciseIllustration(resId = resId, isFallback = false)
        }
        return ExerciseIllustration(
            resId = fallbackForCategory(exercise.category),
            isFallback = true
        )
    }

    @DrawableRes
    fun fallbackForCategory(category: ExerciseCategory): Int = when (category) {
        ExerciseCategory.ISOMETRIC -> R.drawable.ex_fallback_isometric
        ExerciseCategory.BARBELL -> R.drawable.ex_fallback_barbell
        ExerciseCategory.GYMNASTICS -> R.drawable.ex_fallback_gymnastics
        ExerciseCategory.MACHINE -> R.drawable.ex_fallback_machine
        ExerciseCategory.ACCESSORY -> R.drawable.ex_fallback_accessory
        ExerciseCategory.OTHER -> R.drawable.ex_fallback_other
    }
}
