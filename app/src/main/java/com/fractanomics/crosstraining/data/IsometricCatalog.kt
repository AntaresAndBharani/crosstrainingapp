package com.fractanomics.crosstraining.data

import com.fractanomics.crosstraining.data.model.Exercise

/** High-level movement pattern for filtering isometric exercises. */
enum class IsometricPattern(val label: String) {
    PUSH("Push"),
    PULL("Pull"),
    LEGS("Legs"),
    FOREARM_ELBOW("Forearm/Elbow")
}

/** Orthogonal muscle/joint sub-target for multi-facet filtering. */
enum class IsometricSubTarget(val label: String) {
    PECS("Pecs"),
    SHOULDERS("Shoulders"),
    BACK("Back"),
    QUADS("Quads"),
    HAMSTRINGS("Hamstrings"),
    GLUTES_HIPS("Glutes/Hips"),
    CALVES("Calves"),
    ELBOW_GRIP("Elbow/Grip")
}

/** Training intent distinguishing maximal tendon strength from clinical rehab holds. */
enum class IsometricPurpose(val label: String) {
    TENDON_STRENGTH("Tendon Strength"),
    REHAB("Rehab"),
    BOTH("Both")
}

/** Primary equipment needed to execute the isometric hold. */
enum class IsometricEquipment(val label: String) {
    RESISTANCE_BAND("Resistance Band"),
    BARBELL_RACK("Barbell & Rack"),
    BODYWEIGHT_WALL("Bodyweight / Wall"),
    PULL_UP_BAR("Pull-Up Bar"),
    MACHINE("Machine"),
    TOWEL("Towel")
}

/**
 * Platform-neutral static metadata for an isometric exercise.
 *
 * Stored as a bundled catalog rather than extra Room columns on `exercises` so the
 * core exercise schema stays lean and directly reusable by future iOS clients.
 */
data class IsometricMetadata(
    val slug: String,
    val name: String,
    val pattern: IsometricPattern,
    val subTargets: List<IsometricSubTarget>,
    val purpose: IsometricPurpose,
    val equipment: IsometricEquipment,
    val referenceTensionSec: Int,
    val referenceRestSec: Int,
    val cueText: String,
    val showRehabPainNotice: Boolean = purpose != IsometricPurpose.TENDON_STRENGTH
) {
    val subTargetsLabel: String
        get() = subTargets.joinToString(", ") { it.label }

    val formattedRest: String
        get() = if (referenceRestSec >= 60 && referenceRestSec % 60 == 0) {
            "${referenceRestSec / 60} min"
        } else {
            "${referenceRestSec}s"
        }

    val formattedInlineCue: String
        get() = "Ref: ${referenceTensionSec}s hold · $formattedRest rest"
}

/**
 * Bundled 34-exercise Isometric Library (13 Push, 10 Pull, 11 Legs).
 */
object IsometricCatalog {

    const val DEFAULT_TENSION_SEC = 30
    const val DEFAULT_REST_SEC = 120
    const val DEFAULT_TIMER_ROUNDS = 4

    val entries: List<IsometricMetadata> = listOf(
        // --- 1. Push (13 exercises: Pecs, Shoulders & Triceps) ---
        IsometricMetadata(
            slug = "iso-pin-bench-press",
            name = "Isometric Pin Bench Press (Sticking Point)",
            pattern = IsometricPattern.PUSH,
            subTargets = listOf(IsometricSubTarget.PECS),
            purpose = IsometricPurpose.TENDON_STRENGTH,
            equipment = IsometricEquipment.BARBELL_RACK,
            referenceTensionSec = 5,
            referenceRestSec = 120,
            cueText = "Drive maximally into immovable rack pins set 2–3 in. off the chest. Keep scapulae retracted and brace firmly."
        ),
        IsometricMetadata(
            slug = "iso-banded-pec-fly",
            name = "Banded Isometric Pec Fly Hold",
            pattern = IsometricPattern.PUSH,
            subTargets = listOf(IsometricSubTarget.PECS),
            purpose = IsometricPurpose.BOTH,
            equipment = IsometricEquipment.RESISTANCE_BAND,
            referenceTensionSec = 30,
            referenceRestSec = 120,
            cueText = "Anchor band behind torso, keep a soft bend in elbows, and hold steady inward tension across the chest."
        ),
        IsometricMetadata(
            slug = "iso-bottom-push-up",
            name = "Bottom Push-Up Isometric Hold",
            pattern = IsometricPattern.PUSH,
            subTargets = listOf(IsometricSubTarget.PECS, IsometricSubTarget.SHOULDERS),
            purpose = IsometricPurpose.TENDON_STRENGTH,
            equipment = IsometricEquipment.BODYWEIGHT_WALL,
            referenceTensionSec = 30,
            referenceRestSec = 120,
            cueText = "Hover just above the floor (or on parallettes) with a rigid core brace, neutral neck, and active scapular control."
        ),
        IsometricMetadata(
            slug = "iso-banded-chest-press",
            name = "Banded Isometric Chest Press Hold",
            pattern = IsometricPattern.PUSH,
            subTargets = listOf(IsometricSubTarget.PECS, IsometricSubTarget.SHOULDERS),
            purpose = IsometricPurpose.BOTH,
            equipment = IsometricEquipment.RESISTANCE_BAND,
            referenceTensionSec = 30,
            referenceRestSec = 120,
            cueText = "Press band to mid-range horizontal extension and maintain smooth tension without shrugging or losing rib position."
        ),
        IsometricMetadata(
            slug = "iso-doorway-ir",
            name = "Doorway Internal Rotation Hold",
            pattern = IsometricPattern.PUSH,
            subTargets = listOf(IsometricSubTarget.PECS, IsometricSubTarget.SHOULDERS),
            purpose = IsometricPurpose.REHAB,
            equipment = IsometricEquipment.BODYWEIGHT_WALL,
            referenceTensionSec = 35,
            referenceRestSec = 120,
            cueText = "Keep elbow bent at 90° with a towel roll tucked at ribs. Press palm and forearm gently inward into the doorframe."
        ),
        IsometricMetadata(
            slug = "iso-banded-ir",
            name = "Banded Internal Rotation Isometric Hold",
            pattern = IsometricPattern.PUSH,
            subTargets = listOf(IsometricSubTarget.PECS, IsometricSubTarget.SHOULDERS),
            purpose = IsometricPurpose.BOTH,
            equipment = IsometricEquipment.RESISTANCE_BAND,
            referenceTensionSec = 35,
            referenceRestSec = 120,
            cueText = "Elbow bent 90° at your side; hold band tension inward with a tall posture and zero trunk rotation."
        ),
        IsometricMetadata(
            slug = "iso-banded-triceps-pushdown",
            name = "Banded Isometric Triceps Pushdown Hold",
            pattern = IsometricPattern.PUSH,
            subTargets = listOf(IsometricSubTarget.PECS, IsometricSubTarget.SHOULDERS),
            purpose = IsometricPurpose.BOTH,
            equipment = IsometricEquipment.RESISTANCE_BAND,
            referenceTensionSec = 30,
            referenceRestSec = 120,
            cueText = "Pin elbows to ribs and hold the band near lockout or mid-range to load the distal triceps tendon evenly."
        ),
        IsometricMetadata(
            slug = "iso-pin-overhead-press",
            name = "Isometric Pin Overhead Press",
            pattern = IsometricPattern.PUSH,
            subTargets = listOf(IsometricSubTarget.SHOULDERS),
            purpose = IsometricPurpose.TENDON_STRENGTH,
            equipment = IsometricEquipment.BARBELL_RACK,
            referenceTensionSec = 5,
            referenceRestSec = 120,
            cueText = "Drive hard into immovable pins at chin to forehead height while locking glutes, abs, and rib cage stacked."
        ),
        IsometricMetadata(
            slug = "iso-banded-overhead-press",
            name = "Banded Isometric Overhead Press Hold",
            pattern = IsometricPattern.PUSH,
            subTargets = listOf(IsometricSubTarget.SHOULDERS),
            purpose = IsometricPurpose.BOTH,
            equipment = IsometricEquipment.RESISTANCE_BAND,
            referenceTensionSec = 30,
            referenceRestSec = 120,
            cueText = "Stand on the band and hold elbows slightly ahead of the bar path with ribs stacked down over pelvis."
        ),
        IsometricMetadata(
            slug = "iso-wall-shoulder-flexion",
            name = "Wall Shoulder Flexion Hold",
            pattern = IsometricPattern.PUSH,
            subTargets = listOf(IsometricSubTarget.SHOULDERS),
            purpose = IsometricPurpose.REHAB,
            equipment = IsometricEquipment.BODYWEIGHT_WALL,
            referenceTensionSec = 35,
            referenceRestSec = 120,
            cueText = "With elbow bent at 90°, press fist or hand gently forward into the wall without leaning torso forward."
        ),
        IsometricMetadata(
            slug = "iso-wall-shoulder-abduction",
            name = "Wall Shoulder Abduction Hold",
            pattern = IsometricPattern.PUSH,
            subTargets = listOf(IsometricSubTarget.SHOULDERS),
            purpose = IsometricPurpose.REHAB,
            equipment = IsometricEquipment.BODYWEIGHT_WALL,
            referenceTensionSec = 35,
            referenceRestSec = 120,
            cueText = "Elbow bent 90° at your side; press the outside of your elbow sideways into the wall without shrugging."
        ),
        IsometricMetadata(
            slug = "iso-doorway-er",
            name = "Doorway External Rotation Hold",
            pattern = IsometricPattern.PUSH,
            subTargets = listOf(IsometricSubTarget.SHOULDERS),
            purpose = IsometricPurpose.REHAB,
            equipment = IsometricEquipment.BODYWEIGHT_WALL,
            referenceTensionSec = 35,
            referenceRestSec = 120,
            cueText = "Keep elbow at 90° with a towel roll against ribs. Press the back of the wrist outward smoothly into the frame."
        ),
        IsometricMetadata(
            slug = "iso-banded-er",
            name = "Banded External Rotation Isometric Hold",
            pattern = IsometricPattern.PUSH,
            subTargets = listOf(IsometricSubTarget.SHOULDERS),
            purpose = IsometricPurpose.BOTH,
            equipment = IsometricEquipment.RESISTANCE_BAND,
            referenceTensionSec = 35,
            referenceRestSec = 120,
            cueText = "Hold outward band tension with elbow tucked at 90° and shoulder blade softly set down and back."
        ),

        // --- 2. Pull (10 exercises: Back, Rear Delts & Forearm/Elbow) ---
        IsometricMetadata(
            slug = "iso-top-pull-up-hold",
            name = "Top-Position Pull-Up Hold (Neutral Grip)",
            pattern = IsometricPattern.PULL,
            subTargets = listOf(IsometricSubTarget.BACK),
            purpose = IsometricPurpose.TENDON_STRENGTH,
            equipment = IsometricEquipment.PULL_UP_BAR,
            referenceTensionSec = 20,
            referenceRestSec = 120,
            cueText = "Hold chin over the neutral-grip bar with depressed scapulae and braced trunk. Use band assistance if needed."
        ),
        IsometricMetadata(
            slug = "iso-90-flexed-arm-hang",
            name = "90° Flexed-Arm Bar Hang",
            pattern = IsometricPattern.PULL,
            subTargets = listOf(IsometricSubTarget.BACK, IsometricSubTarget.ELBOW_GRIP),
            purpose = IsometricPurpose.TENDON_STRENGTH,
            equipment = IsometricEquipment.PULL_UP_BAR,
            referenceTensionSec = 20,
            referenceRestSec = 120,
            cueText = "Hold at 90° elbow flexion with active lats, shoulders packed down, and steady grip tension."
        ),
        IsometricMetadata(
            slug = "iso-banded-straight-arm-lat",
            name = "Banded Isometric Straight-Arm Lat Hold",
            pattern = IsometricPattern.PULL,
            subTargets = listOf(IsometricSubTarget.BACK),
            purpose = IsometricPurpose.TENDON_STRENGTH,
            equipment = IsometricEquipment.RESISTANCE_BAND,
            referenceTensionSec = 30,
            referenceRestSec = 120,
            cueText = "Pull band down toward hips with long arms and hold lat tension cleanly without arching the lower back."
        ),
        IsometricMetadata(
            slug = "iso-banded-row",
            name = "Banded Isometric Row Hold",
            pattern = IsometricPattern.PULL,
            subTargets = listOf(IsometricSubTarget.BACK),
            purpose = IsometricPurpose.BOTH,
            equipment = IsometricEquipment.RESISTANCE_BAND,
            referenceTensionSec = 30,
            referenceRestSec = 120,
            cueText = "Draw elbows back beside the torso and pause with shoulder blades squeezed softly together."
        ),
        IsometricMetadata(
            slug = "iso-banded-pull-apart",
            name = "Banded Isometric Pull-Apart Hold",
            pattern = IsometricPattern.PULL,
            subTargets = listOf(IsometricSubTarget.BACK, IsometricSubTarget.SHOULDERS),
            purpose = IsometricPurpose.BOTH,
            equipment = IsometricEquipment.RESISTANCE_BAND,
            referenceTensionSec = 30,
            referenceRestSec = 120,
            cueText = "Pull band wide to chest height with straight arms and hold rear-delt and scapular retractor tension."
        ),
        IsometricMetadata(
            slug = "iso-banded-face-pull",
            name = "Banded Isometric Face Pull Hold",
            pattern = IsometricPattern.PULL,
            subTargets = listOf(IsometricSubTarget.BACK, IsometricSubTarget.SHOULDERS),
            purpose = IsometricPurpose.BOTH,
            equipment = IsometricEquipment.RESISTANCE_BAND,
            referenceTensionSec = 30,
            referenceRestSec = 120,
            cueText = "Pull band toward forehead with thumbs angled back and hold external rotation cleanly."
        ),
        IsometricMetadata(
            slug = "iso-wrist-extension",
            name = "Banded / Manual Wrist Extension Hold",
            pattern = IsometricPattern.FOREARM_ELBOW,
            subTargets = listOf(IsometricSubTarget.ELBOW_GRIP),
            purpose = IsometricPurpose.REHAB,
            equipment = IsometricEquipment.RESISTANCE_BAND,
            referenceTensionSec = 30,
            referenceRestSec = 120,
            cueText = "Forearm supported palm-down. Resist steady downward load at 30–60% effort without jerking."
        ),
        IsometricMetadata(
            slug = "iso-wrist-flexion",
            name = "Banded / Manual Wrist Flexion Hold",
            pattern = IsometricPattern.FOREARM_ELBOW,
            subTargets = listOf(IsometricSubTarget.ELBOW_GRIP),
            purpose = IsometricPurpose.REHAB,
            equipment = IsometricEquipment.RESISTANCE_BAND,
            referenceTensionSec = 20,
            referenceRestSec = 120,
            cueText = "Forearm supported palm-up. Press palm steadily into opposite hand or band tension with wrist neutral."
        ),
        IsometricMetadata(
            slug = "iso-forearm-pronation",
            name = "Isometric Forearm Pronation Hold",
            pattern = IsometricPattern.FOREARM_ELBOW,
            subTargets = listOf(IsometricSubTarget.ELBOW_GRIP),
            purpose = IsometricPurpose.REHAB,
            equipment = IsometricEquipment.RESISTANCE_BAND,
            referenceTensionSec = 15,
            referenceRestSec = 120,
            cueText = "Keep elbow bent 90° at your side and rotate the forearm inward smoothly without shoulder compensation."
        ),
        IsometricMetadata(
            slug = "iso-rolled-towel-grip",
            name = "Gentle Rolled-Towel Grip Hold",
            pattern = IsometricPattern.FOREARM_ELBOW,
            subTargets = listOf(IsometricSubTarget.ELBOW_GRIP),
            purpose = IsometricPurpose.REHAB,
            equipment = IsometricEquipment.TOWEL,
            referenceTensionSec = 5,
            referenceRestSec = 60,
            cueText = "Squeeze a rolled towel smoothly at light-to-moderate effort. Stop immediately if sharp pain or tingling occurs."
        ),

        // --- 3. Legs (11 exercises: Quads, Hamstrings, Hips & Calves) ---
        IsometricMetadata(
            slug = "iso-pin-squat-press",
            name = "Isometric Pin Squat Press",
            pattern = IsometricPattern.LEGS,
            subTargets = listOf(IsometricSubTarget.QUADS, IsometricSubTarget.GLUTES_HIPS),
            purpose = IsometricPurpose.TENDON_STRENGTH,
            equipment = IsometricEquipment.BARBELL_RACK,
            referenceTensionSec = 5,
            referenceRestSec = 120,
            cueText = "Set pins just below or at parallel. Drive feet through the floor maximally with braced torso and stacked hips."
        ),
        IsometricMetadata(
            slug = "iso-spanish-squat",
            name = "Spanish Squat Isometric Hold",
            pattern = IsometricPattern.LEGS,
            subTargets = listOf(IsometricSubTarget.QUADS),
            purpose = IsometricPurpose.BOTH,
            equipment = IsometricEquipment.RESISTANCE_BAND,
            referenceTensionSec = 45,
            referenceRestSec = 120,
            cueText = "Anchor a heavy strap behind the knees, keep torso upright, and sit back to load the patellar tendon with low shear."
        ),
        IsometricMetadata(
            slug = "iso-split-squat-hold",
            name = "Isometric Split Squat / Lunge Hold",
            pattern = IsometricPattern.LEGS,
            subTargets = listOf(IsometricSubTarget.QUADS, IsometricSubTarget.GLUTES_HIPS),
            purpose = IsometricPurpose.TENDON_STRENGTH,
            equipment = IsometricEquipment.BODYWEIGHT_WALL,
            referenceTensionSec = 35,
            referenceRestSec = 120,
            cueText = "Hold deep split stance while actively pulling front and back feet slightly inward toward center."
        ),
        IsometricMetadata(
            slug = "iso-banded-tke",
            name = "Banded Terminal Knee Extension (TKE) Hold",
            pattern = IsometricPattern.LEGS,
            subTargets = listOf(IsometricSubTarget.QUADS),
            purpose = IsometricPurpose.REHAB,
            equipment = IsometricEquipment.RESISTANCE_BAND,
            referenceTensionSec = 35,
            referenceRestSec = 120,
            cueText = "Band anchored behind knee; drive the knee gently into full controlled extension to load VMO and patellar tendon."
        ),
        IsometricMetadata(
            slug = "iso-wall-sit",
            name = "Wall Sit (Double or Single Leg)",
            pattern = IsometricPattern.LEGS,
            subTargets = listOf(IsometricSubTarget.QUADS),
            purpose = IsometricPurpose.REHAB,
            equipment = IsometricEquipment.BODYWEIGHT_WALL,
            referenceTensionSec = 45,
            referenceRestSec = 120,
            cueText = "Back flat against wall with knees flexed 60°–90°. Progress from bilateral to single-leg as symptoms tolerate."
        ),
        IsometricMetadata(
            slug = "iso-leg-press-90-90",
            name = "Leg Press 90°/90° Heavy Hold",
            pattern = IsometricPattern.LEGS,
            subTargets = listOf(IsometricSubTarget.QUADS),
            purpose = IsometricPurpose.BOTH,
            equipment = IsometricEquipment.MACHINE,
            referenceTensionSec = 40,
            referenceRestSec = 150,
            cueText = "Hold 90° hip and 90° knee angles at 70–85% effort to drive stress-relaxation into the patellar tendon core."
        ),
        IsometricMetadata(
            slug = "iso-seated-quad-set",
            name = "Seated Quad Set / Wall Bug Squash",
            pattern = IsometricPattern.LEGS,
            subTargets = listOf(IsometricSubTarget.QUADS),
            purpose = IsometricPurpose.REHAB,
            equipment = IsometricEquipment.BODYWEIGHT_WALL,
            referenceTensionSec = 45,
            referenceRestSec = 120,
            cueText = "Press the knee straight down (seated) or push foot flat into a wall at 60°–90° knee bend for entry-level loading."
        ),
        IsometricMetadata(
            slug = "iso-hamstring-lock",
            name = "Hamstring Lock Push & Hold",
            pattern = IsometricPattern.LEGS,
            subTargets = listOf(IsometricSubTarget.HAMSTRINGS),
            purpose = IsometricPurpose.REHAB,
            equipment = IsometricEquipment.BODYWEIGHT_WALL,
            referenceTensionSec = 30,
            referenceRestSec = 120,
            cueText = "Drive heel gradually down and back into an immovable floor grip or surface at ~50% effort without jerking."
        ),
        IsometricMetadata(
            slug = "iso-banded-hamstring-curl",
            name = "Banded Isometric Hamstring Curl Hold",
            pattern = IsometricPattern.LEGS,
            subTargets = listOf(IsometricSubTarget.HAMSTRINGS),
            purpose = IsometricPurpose.BOTH,
            equipment = IsometricEquipment.RESISTANCE_BAND,
            referenceTensionSec = 30,
            referenceRestSec = 120,
            cueText = "Keep hips neutral and hold mid-range knee flexion against steady band tension without cramping."
        ),
        IsometricMetadata(
            slug = "iso-banded-hip-abduction",
            name = "Banded Isometric Hip Abduction Hold",
            pattern = IsometricPattern.LEGS,
            subTargets = listOf(IsometricSubTarget.GLUTES_HIPS),
            purpose = IsometricPurpose.BOTH,
            equipment = IsometricEquipment.RESISTANCE_BAND,
            referenceTensionSec = 35,
            referenceRestSec = 120,
            cueText = "With mini-band above knees, press knees steadily outward to load glute medius and support squat tracking."
        ),
        IsometricMetadata(
            slug = "iso-calf-raise-hold",
            name = "Isometric Calf Raise Hold (Straight / Bent Knee)",
            pattern = IsometricPattern.LEGS,
            subTargets = listOf(IsometricSubTarget.CALVES),
            purpose = IsometricPurpose.REHAB,
            equipment = IsometricEquipment.BODYWEIGHT_WALL,
            referenceTensionSec = 45,
            referenceRestSec = 120,
            cueText = "Hold mid-range heel elevation—straight knee targets gastrocnemius, bent knee targets soleus."
        )
    )

    private val byNormalizedName: Map<String, IsometricMetadata> =
        entries.associateBy { normalizeName(it.name) }

    fun normalizeName(name: String): String = name.trim().lowercase().replace(Regex("\\s+"), " ")

    fun findByName(name: String): IsometricMetadata? = byNormalizedName[normalizeName(name)]

    /**
     * Resolves static metadata for any [Exercise], falling back cleanly to sensible defaults
     * for user-created custom isometric exercises not present in the bundled catalog.
     */
    fun resolveMetadata(exercise: Exercise): IsometricMetadata {
        findByName(exercise.name)?.let { return it }
        return IsometricMetadata(
            slug = "custom-${exercise.id}",
            name = exercise.name,
            pattern = IsometricPattern.LEGS,
            subTargets = emptyList(),
            purpose = IsometricPurpose.BOTH,
            equipment = IsometricEquipment.BODYWEIGHT_WALL,
            referenceTensionSec = DEFAULT_TENSION_SEC,
            referenceRestSec = DEFAULT_REST_SEC,
            cueText = exercise.notes.ifBlank {
                "Hold steady isometric tension with smooth breathing and stop if sharp pain occurs."
            },
            showRehabPainNotice = false
        )
    }
}
