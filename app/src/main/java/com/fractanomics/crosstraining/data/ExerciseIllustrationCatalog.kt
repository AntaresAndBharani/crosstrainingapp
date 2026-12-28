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
 * 1. Exact isometric slug match via [IsometricCatalog.findByName].
 * 2. Custom isometric guardrail: any unmatched [ExerciseCategory.ISOMETRIC] exercise
 *    resolves immediately to [R.drawable.ex_fallback_isometric] so custom isometrics
 *    are never misclassified as dynamic movements (e.g. `Plank`) or `LEGS`.
 * 3. Exact canonical match across the 35 standard & CrossFit entries
 *    (23 `SeedData.defaults` non-isometrics + 12 CrossFit/Gymnastics staples).
 * 4. Exact shorthand/synonym alias match (`C&J`, `OHS`, `T2B`, `HSPU`, `Assault Bike`, etc.).
 * 5. Ordered, whole-token/phrase variant matching with false-positive guardrails
 *    (e.g. `Barbell Row` never matches `Rower`; `Clean Pull` never matches `Clean`;
 *    `Leg Press` never matches `Press`; `Bulgarian Split Squat` never matches `Back Squat`).
 * 6. Category fallback via [fallbackForCategory].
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

    // 35 canonical entries: 23 SeedData.defaults non-isometrics + 12 CrossFit/Gymnastics staples.
    private val standardByNormalizedName: Map<String, Int> = mapOf(
        // Barbell (14 — SeedData.defaults)
        "snatch" to R.drawable.ex_std_snatch,
        "clean and jerk" to R.drawable.ex_std_clean_and_jerk,
        "clean" to R.drawable.ex_std_clean,
        "jerk" to R.drawable.ex_std_jerk,
        "power snatch" to R.drawable.ex_std_power_snatch,
        "power clean" to R.drawable.ex_std_power_clean,
        "front squat" to R.drawable.ex_std_front_squat,
        "back squat" to R.drawable.ex_std_back_squat,
        "overhead squat" to R.drawable.ex_std_overhead_squat,
        "deadlift" to R.drawable.ex_std_deadlift,
        "strict press" to R.drawable.ex_std_strict_press,
        "push press" to R.drawable.ex_std_push_press,
        "bench press" to R.drawable.ex_std_bench_press,
        "thruster" to R.drawable.ex_std_thruster,
        // Gymnastics (5 — SeedData.defaults)
        "pull ups" to R.drawable.ex_std_pull_ups,
        "push ups" to R.drawable.ex_std_push_ups,
        "air squat" to R.drawable.ex_std_air_squat,
        "toes to bar" to R.drawable.ex_std_toes_to_bar,
        "box jumps" to R.drawable.ex_std_box_jumps,
        // Machine / Monostructural (4 — SeedData.defaults)
        "air bike" to R.drawable.ex_std_air_bike,
        "rower" to R.drawable.ex_std_rower,
        "skierg" to R.drawable.ex_std_skierg,
        "run" to R.drawable.ex_std_run,
        // CrossFit & Gymnastics Staples (12 — catalog-only)
        "bar muscle up" to R.drawable.ex_std_bar_muscle_up,
        "ring muscle up" to R.drawable.ex_std_ring_muscle_up,
        "dips" to R.drawable.ex_std_dips,
        "handstand push up" to R.drawable.ex_std_handstand_push_up,
        "burpees" to R.drawable.ex_std_burpees,
        "wall balls" to R.drawable.ex_std_wall_balls,
        "double unders" to R.drawable.ex_std_double_unders,
        "rope climb" to R.drawable.ex_std_rope_climb,
        "plank" to R.drawable.ex_std_plank,
        "hollow hold" to R.drawable.ex_std_hollow_hold,
        "sit ups" to R.drawable.ex_std_sit_ups,
        "pistol squat" to R.drawable.ex_std_pistol_squat
    )

    // Direct normalized aliases and common CrossFit abbreviations (exact whole-string match).
    private val directStandardAliases: Map<String, Int> = mapOf(
        // Olympic / Barbell
        "c and j" to R.drawable.ex_std_clean_and_jerk,
        "cj" to R.drawable.ex_std_clean_and_jerk,
        "clean jerk" to R.drawable.ex_std_clean_and_jerk,
        "ohs" to R.drawable.ex_std_overhead_squat,
        "fs" to R.drawable.ex_std_front_squat,
        "bs" to R.drawable.ex_std_back_squat,
        "squat" to R.drawable.ex_std_back_squat,
        "squats" to R.drawable.ex_std_back_squat,
        "barbell squat" to R.drawable.ex_std_back_squat,
        "dl" to R.drawable.ex_std_deadlift,
        "rdl" to R.drawable.ex_std_deadlift,
        "ohp" to R.drawable.ex_std_strict_press,
        "press" to R.drawable.ex_std_strict_press,
        "barbell press" to R.drawable.ex_std_strict_press,
        "overhead press" to R.drawable.ex_std_strict_press,
        "shoulder press" to R.drawable.ex_std_strict_press,
        "military press" to R.drawable.ex_std_strict_press,
        "z press" to R.drawable.ex_std_strict_press,
        "arnold press" to R.drawable.ex_std_strict_press,
        "seated press" to R.drawable.ex_std_strict_press,
        "thrusters" to R.drawable.ex_std_thruster,
        "cluster" to R.drawable.ex_std_thruster,
        "clusters" to R.drawable.ex_std_thruster,
        // Gymnastics & Core
        "t2b" to R.drawable.ex_std_toes_to_bar,
        "ttb" to R.drawable.ex_std_toes_to_bar,
        "toes 2 bar" to R.drawable.ex_std_toes_to_bar,
        "k2e" to R.drawable.ex_std_toes_to_bar,
        "knees to elbows" to R.drawable.ex_std_toes_to_bar,
        "c2b" to R.drawable.ex_std_pull_ups,
        "ctb" to R.drawable.ex_std_pull_ups,
        "chest to bar" to R.drawable.ex_std_pull_ups,
        "pullup" to R.drawable.ex_std_pull_ups,
        "pullups" to R.drawable.ex_std_pull_ups,
        "pull up" to R.drawable.ex_std_pull_ups,
        "chin up" to R.drawable.ex_std_pull_ups,
        "chin ups" to R.drawable.ex_std_pull_ups,
        "chinup" to R.drawable.ex_std_pull_ups,
        "chinups" to R.drawable.ex_std_pull_ups,
        "pushup" to R.drawable.ex_std_push_ups,
        "pushups" to R.drawable.ex_std_push_ups,
        "push up" to R.drawable.ex_std_push_ups,
        "hrpu" to R.drawable.ex_std_push_ups,
        "bmu" to R.drawable.ex_std_bar_muscle_up,
        "mu" to R.drawable.ex_std_bar_muscle_up,
        "muscle up" to R.drawable.ex_std_bar_muscle_up,
        "muscle ups" to R.drawable.ex_std_bar_muscle_up,
        "bar muscle ups" to R.drawable.ex_std_bar_muscle_up,
        "rmu" to R.drawable.ex_std_ring_muscle_up,
        "ring muscle ups" to R.drawable.ex_std_ring_muscle_up,
        "dip" to R.drawable.ex_std_dips,
        "ring dip" to R.drawable.ex_std_dips,
        "ring dips" to R.drawable.ex_std_dips,
        "bar dip" to R.drawable.ex_std_dips,
        "bar dips" to R.drawable.ex_std_dips,
        "bench dips" to R.drawable.ex_std_dips,
        "hspu" to R.drawable.ex_std_handstand_push_up,
        "handstand push ups" to R.drawable.ex_std_handstand_push_up,
        "hand stand push up" to R.drawable.ex_std_handstand_push_up,
        "hand stand push ups" to R.drawable.ex_std_handstand_push_up,
        "handstand pushup" to R.drawable.ex_std_handstand_push_up,
        "handstand pushups" to R.drawable.ex_std_handstand_push_up,
        "pike push up" to R.drawable.ex_std_handstand_push_up,
        "pike push ups" to R.drawable.ex_std_handstand_push_up,
        "burpee" to R.drawable.ex_std_burpees,
        "wb" to R.drawable.ex_std_wall_balls,
        "wall ball" to R.drawable.ex_std_wall_balls,
        "wall ball shot" to R.drawable.ex_std_wall_balls,
        "wall ball shots" to R.drawable.ex_std_wall_balls,
        "du" to R.drawable.ex_std_double_unders,
        "dus" to R.drawable.ex_std_double_unders,
        "dubs" to R.drawable.ex_std_double_unders,
        "double under" to R.drawable.ex_std_double_unders,
        "single under" to R.drawable.ex_std_double_unders,
        "single unders" to R.drawable.ex_std_double_unders,
        "triple under" to R.drawable.ex_std_double_unders,
        "triple unders" to R.drawable.ex_std_double_unders,
        "jump rope" to R.drawable.ex_std_double_unders,
        "bjo" to R.drawable.ex_std_box_jumps,
        "box jump" to R.drawable.ex_std_box_jumps,
        "box jump over" to R.drawable.ex_std_box_jumps,
        "box jump overs" to R.drawable.ex_std_box_jumps,
        "rope climbs" to R.drawable.ex_std_rope_climb,
        "legless rope climb" to R.drawable.ex_std_rope_climb,
        "side plank" to R.drawable.ex_std_plank,
        "forearm plank" to R.drawable.ex_std_plank,
        "plank hold" to R.drawable.ex_std_plank,
        "hollow rock" to R.drawable.ex_std_hollow_hold,
        "hollow rocks" to R.drawable.ex_std_hollow_hold,
        "hollow body" to R.drawable.ex_std_hollow_hold,
        "hollow body hold" to R.drawable.ex_std_hollow_hold,
        "sit up" to R.drawable.ex_std_sit_ups,
        "situp" to R.drawable.ex_std_sit_ups,
        "situps" to R.drawable.ex_std_sit_ups,
        "abmat sit up" to R.drawable.ex_std_sit_ups,
        "abmat sit ups" to R.drawable.ex_std_sit_ups,
        "ghd sit up" to R.drawable.ex_std_sit_ups,
        "ghd sit ups" to R.drawable.ex_std_sit_ups,
        "v up" to R.drawable.ex_std_sit_ups,
        "v ups" to R.drawable.ex_std_sit_ups,
        "vup" to R.drawable.ex_std_sit_ups,
        "vups" to R.drawable.ex_std_sit_ups,
        "pistol" to R.drawable.ex_std_pistol_squat,
        "pistols" to R.drawable.ex_std_pistol_squat,
        "pistol squats" to R.drawable.ex_std_pistol_squat,
        "single leg squat" to R.drawable.ex_std_pistol_squat,
        "air squats" to R.drawable.ex_std_air_squat,
        "bodyweight squat" to R.drawable.ex_std_air_squat,
        "bodyweight squats" to R.drawable.ex_std_air_squat,
        "bw squat" to R.drawable.ex_std_air_squat,
        // Machine / Monostructural
        "assault bike" to R.drawable.ex_std_air_bike,
        "echo bike" to R.drawable.ex_std_air_bike,
        "fan bike" to R.drawable.ex_std_air_bike,
        "airdyne" to R.drawable.ex_std_air_bike,
        "bike" to R.drawable.ex_std_air_bike,
        "row" to R.drawable.ex_std_rower,
        "rowing" to R.drawable.ex_std_rower,
        "concept2 row" to R.drawable.ex_std_rower,
        "concept 2 row" to R.drawable.ex_std_rower,
        "c2 row" to R.drawable.ex_std_rower,
        "erg row" to R.drawable.ex_std_rower,
        "row erg" to R.drawable.ex_std_rower,
        "ski" to R.drawable.ex_std_skierg,
        "ski erg" to R.drawable.ex_std_skierg,
        "running" to R.drawable.ex_std_run,
        "sprint" to R.drawable.ex_std_run,
        "sprints" to R.drawable.ex_std_run,
        "shuttle run" to R.drawable.ex_std_run,
        "treadmill" to R.drawable.ex_std_run
    )

    private val footRehabBySlug: Map<String, Int> = mapOf(
        "foot-short-foot-doming" to R.drawable.ex_foot_short_foot_doming,
        "foot-toe-yoga" to R.drawable.ex_foot_toe_yoga,
        "foot-towel-scrunches" to R.drawable.ex_foot_towel_scrunches,
        "foot-toe-spreading" to R.drawable.ex_foot_toe_spreading,
        "foot-marble-pickup" to R.drawable.ex_foot_marble_pickup,
        "foot-banded-ankle-inversion" to R.drawable.ex_foot_banded_ankle_inversion,
        "foot-heel-raise-ball-squeeze" to R.drawable.ex_foot_heel_raise_ball_squeeze,
        "foot-single-leg-calf-raise" to R.drawable.ex_foot_single_leg_calf_raise,
        "foot-bent-knee-soleus-raise" to R.drawable.ex_foot_bent_knee_soleus_raise,
        "foot-eccentric-heel-drop" to R.drawable.ex_foot_eccentric_heel_drop,
        "foot-tibialis-wall-raise" to R.drawable.ex_foot_tibialis_wall_raise,
        "foot-single-leg-arch-balance" to R.drawable.ex_foot_single_leg_arch_balance,
        "foot-barefoot-split-squat" to R.drawable.ex_foot_barefoot_split_squat,
        "foot-banded-clamshell" to R.drawable.ex_foot_banded_clamshell,
        "foot-banded-lateral-walk" to R.drawable.ex_foot_banded_lateral_walk,
        "foot-single-leg-rdl-reach" to R.drawable.ex_foot_single_leg_rdl_reach,
        "foot-plantar-fascia-roll" to R.drawable.ex_foot_plantar_fascia_roll,
        "foot-wall-gastroc-stretch" to R.drawable.ex_foot_wall_gastroc_stretch,
        "foot-wall-soleus-stretch" to R.drawable.ex_foot_wall_soleus_stretch,
        "foot-knee-to-wall-dorsiflexion" to R.drawable.ex_foot_knee_to_wall_dorsiflexion,
        "foot-banded-ankle-eversion" to R.drawable.ex_foot_banded_ankle_eversion,
        "foot-banded-ankle-dorsiflexion" to R.drawable.ex_foot_banded_ankle_dorsiflexion,
        "foot-rathleff-heel-raise" to R.drawable.ex_foot_rathleff_heel_raise,
        "foot-star-excursion-reach" to R.drawable.ex_foot_star_excursion_reach,
        "foot-big-toe-band-press" to R.drawable.ex_foot_big_toe_band_press,
        "foot-tiptoe-farmer-walk" to R.drawable.ex_foot_tiptoe_farmer_walk,
        "foot-heel-walk" to R.drawable.ex_foot_heel_walk,
        "foot-barefoot-pogo-hops" to R.drawable.ex_foot_barefoot_pogo_hops,
        "foot-ankle-cars" to R.drawable.ex_foot_ankle_cars,
        "foot-kneeling-toe-sit" to R.drawable.ex_foot_kneeling_toe_sit,
        "foot-kneeling-shin-sit" to R.drawable.ex_foot_kneeling_shin_sit,
        "foot-big-toe-wall-stretch" to R.drawable.ex_foot_big_toe_wall_stretch,
        "foot-interlace-fingers-toes" to R.drawable.ex_foot_interlace_fingers_toes,
        "foot-banded-ankle-distraction" to R.drawable.ex_foot_banded_ankle_distraction,
        "foot-calf-ball-release" to R.drawable.ex_foot_calf_ball_release,
        "foot-deep-squat-ankle-pry" to R.drawable.ex_foot_deep_squat_ankle_pry
    )

    internal val registeredIsometricSlugs: Set<String>
        get() = isometricBySlug.keys

    internal val registeredFootRehabSlugs: Set<String>
        get() = footRehabBySlug.keys

    internal val registeredStandardDrawables: Set<Int>
        get() = standardByNormalizedName.values.toSet()

    // Precompiled once: resolve() runs per list row during recomposition.
    private val separatorRegex = Regex("[-_/]")
    private val nonAlphanumericRegex = Regex("[^a-z0-9\\s]")
    private val whitespaceRegex = Regex("\\s+")

    internal fun normalizeStandardName(name: String): String = name
        .lowercase()
        .replace("&", " and ")
        .replace("+", " and ")
        .replace(separatorRegex, " ")
        .replace(nonAlphanumericRegex, "")
        .replace(whitespaceRegex, " ")
        .trim()

    fun resolve(exercise: Exercise): ExerciseIllustration {
        // 1. Exact built-in isometric match
        IsometricCatalog.findByName(exercise.name)?.let { meta ->
            isometricBySlug[meta.slug]?.let { resId ->
                return ExerciseIllustration(resId = resId, isFallback = false)
            }
        }
        // 1b. Exact built-in Foot Rehab match
        FootRehabCatalog.findByName(exercise.name)?.let { meta ->
            footRehabBySlug[meta.slug]?.let { resId ->
                return ExerciseIllustration(resId = resId, isFallback = false)
            }
        }
        // 2. Hard guardrail: custom user-created isometrics stay on the generic isometric fallback
        if (exercise.category == ExerciseCategory.ISOMETRIC) {
            return ExerciseIllustration(
                resId = R.drawable.ex_fallback_isometric,
                isFallback = true
            )
        }
        // 2b. Same guardrail for unmatched Foot Rehab exercises
        if (exercise.category == ExerciseCategory.FOOT_REHAB) {
            return ExerciseIllustration(
                resId = R.drawable.ex_fallback_foot_rehab,
                isFallback = true
            )
        }
        // 3. Exact canonical name & direct alias match
        val normalized = normalizeStandardName(exercise.name)
        standardByNormalizedName[normalized]?.let { resId ->
            return ExerciseIllustration(resId = resId, isFallback = false)
        }
        directStandardAliases[normalized]?.let { resId ->
            return ExerciseIllustration(resId = resId, isFallback = false)
        }
        // 4. Ordered whole-token/phrase variant matching with false-positive guardrails
        if (normalized.isNotEmpty()) {
            val tokens = normalized.split(" ").toSet()
            resolveStandardVariant(normalized, tokens)?.let { resId ->
                return ExerciseIllustration(resId = resId, isFallback = false)
            }
        }
        // 5. Category fallback
        return ExerciseIllustration(
            resId = fallbackForCategory(exercise.category),
            isFallback = true
        )
    }

    private fun containsPhrase(normalized: String, phrase: String): Boolean =
        " $normalized ".contains(" $phrase ")

    @DrawableRes
    private fun resolveStandardVariant(normalized: String, tokens: Set<String>): Int? {
        // 1. Deadlift (evaluated before Snatch so "Snatch Grip Deadlift" resolves to Deadlift)
        if ("deadlift" in tokens || "deadlifts" in tokens || "rdl" in tokens || "rdls" in tokens) {
            return R.drawable.ex_std_deadlift
        }
        // 2. Muscle-ups (evaluated before Pull-ups, Toes to Bar, and Dips)
        if ("rmu" in tokens || ("ring" in tokens && (containsPhrase(normalized, "muscle up") || containsPhrase(normalized, "muscle ups")))) {
            return R.drawable.ex_std_ring_muscle_up
        }
        if ("bmu" in tokens || "mu" in tokens || containsPhrase(normalized, "muscle up") || containsPhrase(normalized, "muscle ups")) {
            return R.drawable.ex_std_bar_muscle_up
        }
        // 3. Clean & Jerk (evaluated before Power Clean, Clean, and Jerk)
        val hasClean = "clean" in tokens || "cleans" in tokens
        val hasJerk = "jerk" in tokens || "jerks" in tokens
        if ((hasClean && hasJerk) || containsPhrase(normalized, "c and j")) {
            return R.drawable.ex_std_clean_and_jerk
        }
        // 4. Olympic lifts (exclude pulling derivatives like "Clean Pull" / "Snatch Pull")
        val hasPull = "pull" in tokens || "pulls" in tokens
        if (!hasPull) {
            val hasSnatch = "snatch" in tokens || "snatches" in tokens
            if (hasSnatch) {
                return if ("power" in tokens) R.drawable.ex_std_power_snatch else R.drawable.ex_std_snatch
            }
            if (hasClean) {
                return if ("power" in tokens) R.drawable.ex_std_power_clean else R.drawable.ex_std_clean
            }
            if (hasJerk) {
                return R.drawable.ex_std_jerk
            }
        }
        // 5. Thruster / Cluster
        if ("thruster" in tokens || "thrusters" in tokens || "cluster" in tokens || "clusters" in tokens) {
            return R.drawable.ex_std_thruster
        }
        // 6. Dips (evaluated before Bench Press so "Bench Dips" resolves to Dips)
        if ("dip" in tokens || "dips" in tokens) {
            return R.drawable.ex_std_dips
        }
        // 7. Bench Press (the bare-"bench" variant clause requires a press token or a trailing
        //    "bench" so "Decline Bench Sit-ups" / "Incline Bench Dumbbell Curl" never match)
        val benchModifier = "incline" in tokens || "decline" in tokens || "close" in tokens ||
            "dumbbell" in tokens || "db" in tokens
        val benchIsPressTarget = "press" in tokens || "presses" in tokens || normalized.endsWith(" bench")
        if (containsPhrase(normalized, "bench press") ||
            containsPhrase(normalized, "bench presses") ||
            containsPhrase(normalized, "floor press") ||
            ("bench" in tokens && benchModifier && benchIsPressTarget)
        ) {
            return R.drawable.ex_std_bench_press
        }
        // 8. Push Press
        if (containsPhrase(normalized, "push press") || containsPhrase(normalized, "push presses")) {
            return R.drawable.ex_std_push_press
        }
        // 9. Strict / Overhead Press (never bare "* press" so Leg Press / Pallof Press stay on fallback)
        if (containsPhrase(normalized, "strict press") ||
            containsPhrase(normalized, "overhead press") ||
            containsPhrase(normalized, "shoulder press") ||
            containsPhrase(normalized, "military press") ||
            containsPhrase(normalized, "z press") ||
            containsPhrase(normalized, "arnold press") ||
            containsPhrase(normalized, "seated press") ||
            "ohp" in tokens
        ) {
            return R.drawable.ex_std_strict_press
        }
        // 10. Handstand Push-up (evaluated before Push-ups)
        if ("hspu" in tokens ||
            containsPhrase(normalized, "handstand push up") ||
            containsPhrase(normalized, "handstand push ups") ||
            containsPhrase(normalized, "hand stand push up") ||
            containsPhrase(normalized, "hand stand push ups") ||
            containsPhrase(normalized, "handstand pushup") ||
            containsPhrase(normalized, "handstand pushups") ||
            containsPhrase(normalized, "pike push up") ||
            containsPhrase(normalized, "pike push ups")
        ) {
            return R.drawable.ex_std_handstand_push_up
        }
        // 11. Burpees (evaluated before Box Jumps / Pull-ups for compound burpee movements)
        if ("burpee" in tokens || "burpees" in tokens) {
            return R.drawable.ex_std_burpees
        }
        // 12. Push-ups
        if (containsPhrase(normalized, "push up") ||
            containsPhrase(normalized, "push ups") ||
            "pushup" in tokens ||
            "pushups" in tokens ||
            "hrpu" in tokens
        ) {
            return R.drawable.ex_std_push_ups
        }
        // 13. Toes to Bar
        if (containsPhrase(normalized, "toes to bar") ||
            containsPhrase(normalized, "toes 2 bar") ||
            containsPhrase(normalized, "knees to elbows") ||
            "t2b" in tokens ||
            "ttb" in tokens ||
            "k2e" in tokens
        ) {
            return R.drawable.ex_std_toes_to_bar
        }
        // 14. Pull-ups
        if (containsPhrase(normalized, "pull up") ||
            containsPhrase(normalized, "pull ups") ||
            "pullup" in tokens ||
            "pullups" in tokens ||
            containsPhrase(normalized, "chin up") ||
            containsPhrase(normalized, "chin ups") ||
            "chinup" in tokens ||
            "chinups" in tokens ||
            containsPhrase(normalized, "chest to bar") ||
            "c2b" in tokens ||
            "ctb" in tokens
        ) {
            return R.drawable.ex_std_pull_ups
        }
        // 15. Box Jumps
        if (containsPhrase(normalized, "box jump") || containsPhrase(normalized, "box jumps") || "bjo" in tokens) {
            return R.drawable.ex_std_box_jumps
        }
        // 16. Wall Balls
        if (containsPhrase(normalized, "wall ball") || containsPhrase(normalized, "wall balls") || "wb" in tokens) {
            return R.drawable.ex_std_wall_balls
        }
        // 17. Double Unders / Jump Rope
        if (containsPhrase(normalized, "double under") ||
            containsPhrase(normalized, "double unders") ||
            containsPhrase(normalized, "single under") ||
            containsPhrase(normalized, "single unders") ||
            containsPhrase(normalized, "triple under") ||
            containsPhrase(normalized, "triple unders") ||
            containsPhrase(normalized, "jump rope") ||
            "du" in tokens ||
            "dus" in tokens ||
            "dubs" in tokens
        ) {
            return R.drawable.ex_std_double_unders
        }
        // 18. Rope Climb (never bare "rope" so Battle Ropes stays on fallback)
        if (containsPhrase(normalized, "rope climb") || containsPhrase(normalized, "rope climbs")) {
            return R.drawable.ex_std_rope_climb
        }
        // 19. Plank
        if ("plank" in tokens || "planks" in tokens) {
            return R.drawable.ex_std_plank
        }
        // 20. Hollow Hold
        if (containsPhrase(normalized, "hollow hold") ||
            containsPhrase(normalized, "hollow rock") ||
            containsPhrase(normalized, "hollow rocks") ||
            containsPhrase(normalized, "hollow body")
        ) {
            return R.drawable.ex_std_hollow_hold
        }
        // 21. Sit-ups (never bare "sit" so L-Sit stays on fallback)
        if (containsPhrase(normalized, "sit up") ||
            containsPhrase(normalized, "sit ups") ||
            "situp" in tokens ||
            "situps" in tokens ||
            containsPhrase(normalized, "v up") ||
            containsPhrase(normalized, "v ups") ||
            "vup" in tokens ||
            "vups" in tokens
        ) {
            return R.drawable.ex_std_sit_ups
        }
        // 22. Squat family (intentionally excludes Split/Bulgarian/Goblet/Hack/Cossack/Belt/Jump Squat)
        if ("pistol" in tokens || "pistols" in tokens || containsPhrase(normalized, "single leg squat")) {
            return R.drawable.ex_std_pistol_squat
        }
        if (containsPhrase(normalized, "overhead squat") || containsPhrase(normalized, "overhead squats") || "ohs" in tokens) {
            return R.drawable.ex_std_overhead_squat
        }
        if (containsPhrase(normalized, "front squat") || containsPhrase(normalized, "front squats") || "fs" in tokens) {
            return R.drawable.ex_std_front_squat
        }
        if (containsPhrase(normalized, "air squat") ||
            containsPhrase(normalized, "air squats") ||
            containsPhrase(normalized, "bodyweight squat") ||
            containsPhrase(normalized, "bodyweight squats") ||
            containsPhrase(normalized, "bw squat") ||
            containsPhrase(normalized, "bw squats")
        ) {
            return R.drawable.ex_std_air_squat
        }
        if (containsPhrase(normalized, "back squat") ||
            containsPhrase(normalized, "back squats") ||
            containsPhrase(normalized, "box squat") ||
            containsPhrase(normalized, "box squats") ||
            containsPhrase(normalized, "pause squat") ||
            containsPhrase(normalized, "pause squats") ||
            containsPhrase(normalized, "tempo squat") ||
            containsPhrase(normalized, "tempo squats") ||
            containsPhrase(normalized, "pin squat") ||
            containsPhrase(normalized, "pin squats") ||
            containsPhrase(normalized, "safety bar squat") ||
            containsPhrase(normalized, "safety bar squats") ||
            "bs" in tokens
        ) {
            return R.drawable.ex_std_back_squat
        }
        // 23. Machines & Cardio (never generic "* row" so Barbell/Dumbbell/Pendlay Row stay on fallback)
        if (containsPhrase(normalized, "air bike") ||
            containsPhrase(normalized, "assault bike") ||
            containsPhrase(normalized, "echo bike") ||
            containsPhrase(normalized, "fan bike") ||
            "airdyne" in tokens
        ) {
            return R.drawable.ex_std_air_bike
        }
        if ("rower" in tokens ||
            "rowing" in tokens ||
            containsPhrase(normalized, "concept2 row") ||
            containsPhrase(normalized, "concept 2 row") ||
            containsPhrase(normalized, "c2 row") ||
            containsPhrase(normalized, "erg row") ||
            containsPhrase(normalized, "row erg") ||
            containsPhrase(normalized, "cal row") ||
            containsPhrase(normalized, "calorie row") ||
            containsPhrase(normalized, "meter row")
        ) {
            return R.drawable.ex_std_rower
        }
        if ("skierg" in tokens || containsPhrase(normalized, "ski erg") || "ski" in tokens) {
            return R.drawable.ex_std_skierg
        }
        if ("run" in tokens || "running" in tokens || "sprint" in tokens || "sprints" in tokens || "treadmill" in tokens) {
            return R.drawable.ex_std_run
        }
        return null
    }

    @DrawableRes
    fun fallbackForCategory(category: ExerciseCategory): Int = when (category) {
        ExerciseCategory.ISOMETRIC -> R.drawable.ex_fallback_isometric
        ExerciseCategory.FOOT_REHAB -> R.drawable.ex_fallback_foot_rehab
        ExerciseCategory.BARBELL -> R.drawable.ex_fallback_barbell
        ExerciseCategory.GYMNASTICS -> R.drawable.ex_fallback_gymnastics
        ExerciseCategory.MACHINE -> R.drawable.ex_fallback_machine
        ExerciseCategory.ACCESSORY -> R.drawable.ex_fallback_accessory
        ExerciseCategory.OTHER -> R.drawable.ex_fallback_other
    }
}
