package com.fractanomics.crosstraining.data

import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.MetricType

/** Body-region focus area used to group the Foot Rehab library. */
enum class FootRehabFocus(val label: String) {
    ARCH_INTRINSIC("Arch & Foot"),
    ANKLE_CALF("Ankle & Calf"),
    BALANCE_HIP("Balance & Hip"),
    MOBILITY_RELEASE("Mobility & Release")
}

/** Training intent of a Foot Rehab drill. */
enum class FootRehabIntent(val label: String) {
    REHAB("Rehab"),
    STRENGTH("Strength"),
    MOBILITY("Mobility")
}

/** Primary equipment needed for a Foot Rehab drill. */
enum class FootRehabEquipment(val label: String) {
    BAREFOOT("Barefoot / None"),
    RESISTANCE_BAND("Resistance Band"),
    TOWEL_BALL("Towel / Ball"),
    STEP_WALL("Step / Wall")
}

/**
 * Platform-neutral static metadata for a Foot Rehab exercise. Bundled as a catalog (no extra
 * Room columns) exactly like [IsometricMetadata].
 */
data class FootRehabMetadata(
    val slug: String,
    val name: String,
    val focus: FootRehabFocus,
    val intent: FootRehabIntent,
    val equipment: FootRehabEquipment,
    val prescriptionLabel: String,
    val referenceWorkSec: Int,
    val referenceRestSec: Int,
    val cueText: String,
    val metricType: MetricType,
    val showRehabPainNotice: Boolean = true
) {
    val formattedRest: String
        get() = if (referenceRestSec >= 60 && referenceRestSec % 60 == 0) {
            "${referenceRestSec / 60} min"
        } else {
            "${referenceRestSec}s"
        }

    val formattedInlineCue: String
        get() = "Ref: $prescriptionLabel · $formattedRest rest"
}

/** A bundled starter Daily Routine composed of catalog exercises. */
data class StarterFootRehabRoutineSpec(
    val name: String,
    val description: String,
    val exerciseSlugs: List<String>
)

/** Bundled 20-exercise Foot Rehab Library (flat-feet rehab and strength). */
object FootRehabCatalog {

    const val DEFAULT_WORK_SEC = 30
    const val DEFAULT_REST_SEC = 45
    const val DEFAULT_TIMER_ROUNDS = 3

    val entries: List<FootRehabMetadata> = listOf(
        // --- Arch & Foot ---
        FootRehabMetadata(
            slug = "foot-short-foot-doming", name = "Short Foot (Arch Doming)",
            focus = FootRehabFocus.ARCH_INTRINSIC, intent = FootRehabIntent.REHAB,
            equipment = FootRehabEquipment.BAREFOOT, prescriptionLabel = "3×10 holds (10s)",
            referenceWorkSec = 10, referenceRestSec = 45, metricType = MetricType.TIME,
            cueText = "Draw the ball of the foot toward the heel without curling the toes. Lift the arch into a dome while keeping the big toe and heel planted."
        ),
        FootRehabMetadata(
            slug = "foot-toe-yoga", name = "Toe Yoga (Big Toe & Lesser Toes)",
            focus = FootRehabFocus.ARCH_INTRINSIC, intent = FootRehabIntent.REHAB,
            equipment = FootRehabEquipment.BAREFOOT, prescriptionLabel = "3×12 reps / side",
            referenceWorkSec = 30, referenceRestSec = 45, metricType = MetricType.REPS,
            cueText = "Lift only the big toe while the other four stay down, then press the big toe down and lift the four others. Move slowly and independently."
        ),
        FootRehabMetadata(
            slug = "foot-towel-scrunches", name = "Towel Scrunches",
            focus = FootRehabFocus.ARCH_INTRINSIC, intent = FootRehabIntent.STRENGTH,
            equipment = FootRehabEquipment.TOWEL_BALL, prescriptionLabel = "3×15 pulls / side",
            referenceWorkSec = 30, referenceRestSec = 45, metricType = MetricType.REPS,
            cueText = "Seated with the heel planted, curl the toes to drag a towel toward you. Add a light weight on the towel as it gets easy."
        ),
        FootRehabMetadata(
            slug = "foot-toe-spreading", name = "Toe Spreading (Toe Splay)",
            focus = FootRehabFocus.ARCH_INTRINSIC, intent = FootRehabIntent.REHAB,
            equipment = FootRehabEquipment.BAREFOOT, prescriptionLabel = "3×10 holds (5s)",
            referenceWorkSec = 5, referenceRestSec = 30, metricType = MetricType.TIME,
            cueText = "Fan all five toes wide apart without gripping the floor. Hold the spread for 5 seconds, then relax fully."
        ),
        FootRehabMetadata(
            slug = "foot-marble-pickup", name = "Marble / Object Pickup",
            focus = FootRehabFocus.ARCH_INTRINSIC, intent = FootRehabIntent.REHAB,
            equipment = FootRehabEquipment.TOWEL_BALL, prescriptionLabel = "2×15 pickups / side",
            referenceWorkSec = 30, referenceRestSec = 45, metricType = MetricType.REPS,
            cueText = "Pick up a marble or small object with your toes and drop it into a cup. Keep the heel down and the arch gently lifted."
        ),
        // --- Ankle & Calf ---
        FootRehabMetadata(
            slug = "foot-banded-ankle-inversion", name = "Banded Ankle Inversion",
            focus = FootRehabFocus.ANKLE_CALF, intent = FootRehabIntent.REHAB,
            equipment = FootRehabEquipment.RESISTANCE_BAND, prescriptionLabel = "3×15 reps / side",
            referenceWorkSec = 30, referenceRestSec = 60, metricType = MetricType.REPS,
            cueText = "Anchor a band on the outside, then turn the sole inward against tension to load the posterior tibialis. Move only the ankle, slow and controlled."
        ),
        FootRehabMetadata(
            slug = "foot-heel-raise-ball-squeeze", name = "Heel Raise with Ball Squeeze",
            focus = FootRehabFocus.ANKLE_CALF, intent = FootRehabIntent.STRENGTH,
            equipment = FootRehabEquipment.TOWEL_BALL, prescriptionLabel = "3×15 reps",
            referenceWorkSec = 45, referenceRestSec = 60, metricType = MetricType.REPS,
            cueText = "Squeeze a ball between the heels and rise onto the toes in a straight vertical line, keeping the heels tracking inward instead of rolling out."
        ),
        FootRehabMetadata(
            slug = "foot-single-leg-calf-raise", name = "Single-Leg Calf Raise (Arch Tripod)",
            focus = FootRehabFocus.ANKLE_CALF, intent = FootRehabIntent.STRENGTH,
            equipment = FootRehabEquipment.STEP_WALL, prescriptionLabel = "3×12 reps / side",
            referenceWorkSec = 35, referenceRestSec = 60, metricType = MetricType.REPS,
            cueText = "Keep weight over the big toe, little toe and heel (tripod). Rise tall without rolling to the outside edge; lower for 3 seconds."
        ),
        FootRehabMetadata(
            slug = "foot-bent-knee-soleus-raise", name = "Bent-Knee Soleus Heel Raise",
            focus = FootRehabFocus.ANKLE_CALF, intent = FootRehabIntent.STRENGTH,
            equipment = FootRehabEquipment.STEP_WALL, prescriptionLabel = "3×15 reps",
            referenceWorkSec = 40, referenceRestSec = 60, metricType = MetricType.REPS,
            cueText = "Hold a quarter squat with knees bent about 45° and lift the heels. The bent knee shifts load to the soleus, a key arch and ankle stabiliser."
        ),
        FootRehabMetadata(
            slug = "foot-eccentric-heel-drop", name = "Eccentric Step Heel Drop",
            focus = FootRehabFocus.ANKLE_CALF, intent = FootRehabIntent.REHAB,
            equipment = FootRehabEquipment.STEP_WALL, prescriptionLabel = "3×12 reps / side",
            referenceWorkSec = 45, referenceRestSec = 60, metricType = MetricType.REPS,
            cueText = "Rise on both feet, shift to one and lower the heel slowly (3–4 seconds) below the step edge. Keep the arch lifted throughout."
        ),
        FootRehabMetadata(
            slug = "foot-tibialis-wall-raise", name = "Wall Tibialis Raise",
            focus = FootRehabFocus.ANKLE_CALF, intent = FootRehabIntent.STRENGTH,
            equipment = FootRehabEquipment.STEP_WALL, prescriptionLabel = "3×15 reps",
            referenceWorkSec = 40, referenceRestSec = 60, metricType = MetricType.REPS,
            cueText = "Lean back against a wall with feet forward and lift the toes toward the shins, then lower slowly. Builds the front-of-shin arch supporter."
        ),
        // --- Balance & Hip ---
        FootRehabMetadata(
            slug = "foot-single-leg-arch-balance", name = "Single-Leg Tripod Arch Balance",
            focus = FootRehabFocus.BALANCE_HIP, intent = FootRehabIntent.REHAB,
            equipment = FootRehabEquipment.BAREFOOT, prescriptionLabel = "3×30s hold / side",
            referenceWorkSec = 30, referenceRestSec = 45, metricType = MetricType.TIME,
            cueText = "Stand barefoot on one leg with a soft short-foot arch and a level pelvis. Keep the knee tracking over the second toe."
        ),
        FootRehabMetadata(
            slug = "foot-barefoot-split-squat", name = "Barefoot Split Squat (Arch Control)",
            focus = FootRehabFocus.BALANCE_HIP, intent = FootRehabIntent.STRENGTH,
            equipment = FootRehabEquipment.BAREFOOT, prescriptionLabel = "3×10 reps / side",
            referenceWorkSec = 40, referenceRestSec = 60, metricType = MetricType.REPS,
            cueText = "Lower under control while keeping the front arch dome active and the knee stacked over the foot. Do not let the arch collapse inward."
        ),
        FootRehabMetadata(
            slug = "foot-banded-clamshell", name = "Banded Clamshell (Glute Medius)",
            focus = FootRehabFocus.BALANCE_HIP, intent = FootRehabIntent.REHAB,
            equipment = FootRehabEquipment.RESISTANCE_BAND, prescriptionLabel = "3×15 reps / side",
            referenceWorkSec = 35, referenceRestSec = 45, metricType = MetricType.REPS,
            cueText = "Side-lying with a band above the knees and heels together. Rotate the top knee open without rolling the pelvis back."
        ),
        FootRehabMetadata(
            slug = "foot-banded-lateral-walk", name = "Banded Lateral Monster Walk",
            focus = FootRehabFocus.BALANCE_HIP, intent = FootRehabIntent.STRENGTH,
            equipment = FootRehabEquipment.RESISTANCE_BAND, prescriptionLabel = "3×12 steps / side",
            referenceWorkSec = 40, referenceRestSec = 60, metricType = MetricType.REPS,
            cueText = "Stay in a quarter squat with a band around the thighs or ankles. Step wide, keep tension, and keep the knees from caving inward."
        ),
        FootRehabMetadata(
            slug = "foot-single-leg-rdl-reach", name = "Barefoot Single-Leg RDL Reach",
            focus = FootRehabFocus.BALANCE_HIP, intent = FootRehabIntent.STRENGTH,
            equipment = FootRehabEquipment.BAREFOOT, prescriptionLabel = "3×8 reps / side",
            referenceWorkSec = 40, referenceRestSec = 60, metricType = MetricType.REPS,
            cueText = "Hinge at the hip on one barefoot leg, reaching toward the floor. Keep the arch dome and a neutral spine; the foot does the stabilising."
        ),
        // --- Mobility & Release ---
        FootRehabMetadata(
            slug = "foot-plantar-fascia-roll", name = "Plantar Fascia Ball Roll",
            focus = FootRehabFocus.MOBILITY_RELEASE, intent = FootRehabIntent.MOBILITY,
            equipment = FootRehabEquipment.TOWEL_BALL, prescriptionLabel = "60s / side",
            referenceWorkSec = 60, referenceRestSec = 30, metricType = MetricType.TIME,
            cueText = "Roll the sole slowly over a lacrosse or massage ball from heel to forefoot with moderate pressure. Pause on tender spots and breathe."
        ),
        FootRehabMetadata(
            slug = "foot-wall-gastroc-stretch", name = "Wall Gastroc Calf Stretch",
            focus = FootRehabFocus.MOBILITY_RELEASE, intent = FootRehabIntent.MOBILITY,
            equipment = FootRehabEquipment.STEP_WALL, prescriptionLabel = "2×45s / side",
            referenceWorkSec = 45, referenceRestSec = 30, metricType = MetricType.TIME,
            cueText = "Back knee straight, heel down, toes pointing forward. Lean into the wall until you feel a calf stretch without letting the arch collapse."
        ),
        FootRehabMetadata(
            slug = "foot-wall-soleus-stretch", name = "Bent-Knee Wall Soleus Stretch",
            focus = FootRehabFocus.MOBILITY_RELEASE, intent = FootRehabIntent.MOBILITY,
            equipment = FootRehabEquipment.STEP_WALL, prescriptionLabel = "2×45s / side",
            referenceWorkSec = 45, referenceRestSec = 30, metricType = MetricType.TIME,
            cueText = "Same wall setup but with the back knee bent and the heel kept down. Feel the stretch lower in the calf near the Achilles."
        ),
        FootRehabMetadata(
            slug = "foot-knee-to-wall-dorsiflexion", name = "Knee-to-Wall Ankle Dorsiflexion",
            focus = FootRehabFocus.MOBILITY_RELEASE, intent = FootRehabIntent.MOBILITY,
            equipment = FootRehabEquipment.STEP_WALL, prescriptionLabel = "3×10 pulses / side",
            referenceWorkSec = 30, referenceRestSec = 30, metricType = MetricType.REPS,
            cueText = "Foot flat a few inches from the wall; drive the knee over the second toe to touch the wall without the heel lifting."
        )
    )

    val starterRoutines: List<StarterFootRehabRoutineSpec> = listOf(
        StarterFootRehabRoutineSpec(
            name = "Flat Feet Daily Activation",
            description = "~10 min daily intrinsic arch activation, posterior tibialis control, and plantar release.",
            exerciseSlugs = listOf(
                "foot-plantar-fascia-roll",
                "foot-short-foot-doming",
                "foot-toe-yoga",
                "foot-banded-ankle-inversion",
                "foot-single-leg-arch-balance"
            )
        ),
        StarterFootRehabRoutineSpec(
            name = "Flat Feet Strength & Stability",
            description = "~18 min progressive ankle, soleus, calf, and hip-to-arch alignment circuit.",
            exerciseSlugs = listOf(
                "foot-knee-to-wall-dorsiflexion",
                "foot-heel-raise-ball-squeeze",
                "foot-bent-knee-soleus-raise",
                "foot-banded-clamshell",
                "foot-barefoot-split-squat",
                "foot-wall-gastroc-stretch"
            )
        )
    )

    private val byNormalizedName: Map<String, FootRehabMetadata> =
        entries.associateBy { normalizeName(it.name) }

    private val bySlug: Map<String, FootRehabMetadata> = entries.associateBy { it.slug }

    fun normalizeName(name: String): String = name.trim().lowercase().replace(Regex("\\s+"), " ")

    fun findByName(name: String): FootRehabMetadata? = byNormalizedName[normalizeName(name)]

    fun findBySlug(slug: String): FootRehabMetadata? = bySlug[slug]

    /** Resolves metadata for any [Exercise], with sane defaults for non-catalog entries. */
    fun resolveMetadata(exercise: Exercise): FootRehabMetadata {
        findByName(exercise.name)?.let { return it }
        return FootRehabMetadata(
            slug = "custom-${exercise.id}",
            name = exercise.name,
            focus = FootRehabFocus.ARCH_INTRINSIC,
            intent = FootRehabIntent.REHAB,
            equipment = FootRehabEquipment.BAREFOOT,
            prescriptionLabel = "${DEFAULT_TIMER_ROUNDS}×${DEFAULT_WORK_SEC}s",
            referenceWorkSec = DEFAULT_WORK_SEC,
            referenceRestSec = DEFAULT_REST_SEC,
            cueText = exercise.notes.ifBlank {
                "Move slowly with control and stop if you feel sharp pain."
            },
            metricType = MetricType.TIME,
            showRehabPainNotice = false
        )
    }
}
