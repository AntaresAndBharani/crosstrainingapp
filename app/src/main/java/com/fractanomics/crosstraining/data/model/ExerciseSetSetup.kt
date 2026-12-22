package com.fractanomics.crosstraining.data.model

import androidx.compose.runtime.Immutable

/**
 * Bodybuilding & Heavy Duty per-exercise set setup model (`[dr_setup=<base64url-json>]`).
 *
 * Stored losslessly inside `RoutineBlock.notes` for primary standalone `EXERCISE` items,
 * and optionally under `"ss"` inside `"t":"E"` entries of `[dr_alts=<base64url-json>]`.
 * Zero Room schema migration required (Room stays at v14).
 */
@Immutable
data class ExerciseSetSetup(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val pattern: SetPattern = SetPattern.STRAIGHT,
    val defaults: SetDefaults = SetDefaults(),
    val sets: List<PrescribedSet> = emptyList(),
    /** Preserved unrecognized pattern token from newer builds/MCP payloads. */
    val unknownPatternToken: String? = null
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
        const val MAX_EXECUTION_TAGS = 2
    }

    /**
     * True when the setup uses any bodybuilding/Heavy Duty feature beyond plain straight sets
     * (`pattern != STRAIGHT`, any non-`WORKING` role, range/AMRAP/hold reps, non-autoregulated load,
     * effort, tempo, per-set rest, structural modifier, or execution tag).
     */
    fun isAdvanced(): Boolean {
        if (pattern != SetPattern.STRAIGHT || unknownPatternToken != null) return true
        if (defaults.loadBasis != LoadBasis.AUTOREGULATED || defaults.tempo != null) return true
        return sets.any { s ->
            s.role != SetRole.WORKING ||
                s.unknownRoleToken != null ||
                s.reps !is RepTarget.Fixed ||
                s.load !is LoadPrescription.Autoregulated ||
                s.effort != null ||
                s.tempo != null ||
                s.restSec != null ||
                s.structuralModifier != null ||
                s.executionTags.isNotEmpty()
        }
    }

    val effectiveWorkingSetCount: Int
        get() = sets.count { it.role.countsAsEffectiveSet }

    val warmupOrFeederCount: Int
        get() = sets.count { it.role.isWarmupOrFeeder }
}

enum class SetPattern(val displayLabel: String, val shortLabel: String) {
    STRAIGHT("Straight Sets", "Straight"),
    TOP_AND_BACKOFF("Top Set + Back-off", "Top + Back-off"),
    ASCENDING_PYRAMID("Ascending Pyramid", "Ascending"),
    DESCENDING_PYRAMID("Descending Pyramid", "Descending"),
    DOUBLE_PYRAMID("Double Pyramid", "Double Pyr."),
    REVERSE_PYRAMID("Reverse Pyramid (RPT)", "RPT"),
    LOAD_WAVE("Load Wave", "Load Wave"),
    HEAVY_DUTY_HIT("Heavy Duty / HIT", "Heavy Duty"),
    CUSTOM("Custom", "Custom");

    companion object {
        fun fromTokenOrNull(token: String?): SetPattern? {
            if (token.isNullOrBlank()) return null
            val norm = token.trim().uppercase()
            return entries.firstOrNull { it.name == norm }
        }
    }
}

enum class SetRole(
    val shortTag: String,
    val displayLabel: String,
    val countsAsEffectiveSet: Boolean,
    val isWarmupOrFeeder: Boolean
) {
    WARM_UP("WU", "Warm-up", countsAsEffectiveSet = false, isWarmupOrFeeder = true),
    FEEDER("FD", "Feeder", countsAsEffectiveSet = false, isWarmupOrFeeder = true),
    TOP("TOP", "Top Set", countsAsEffectiveSet = true, isWarmupOrFeeder = false),
    WORKING("WORK", "Working", countsAsEffectiveSet = true, isWarmupOrFeeder = false),
    BACK_OFF("BO", "Back-off", countsAsEffectiveSet = true, isWarmupOrFeeder = false),
    AMRAP("AMRAP", "AMRAP", countsAsEffectiveSet = true, isWarmupOrFeeder = false);

    companion object {
        fun fromTokenOrNull(token: String?): SetRole? {
            if (token.isNullOrBlank()) return null
            val norm = token.trim().uppercase()
            return entries.firstOrNull { it.name == norm || it.shortTag == norm }
        }
    }
}

enum class LoadBasis(val shortLabel: String, val displayLabel: String) {
    AUTOREGULATED("Auto", "Autoregulated"),
    RELATIVE_TO_TOP("% Top", "% of Top Set"),
    PERCENT_OF_1RM("% 1RM", "% of 1RM"),
    FIXED_WEIGHT("Fixed", "Fixed Weight");

    companion object {
        fun fromTokenOrNull(token: String?): LoadBasis? {
            if (token.isNullOrBlank()) return null
            val norm = token.trim().uppercase()
            return entries.firstOrNull { it.name == norm }
        }
    }
}

enum class EffortScale(val label: String) {
    RIR("RIR"),
    RPE("RPE");

    companion object {
        fun fromTokenOrNull(token: String?): EffortScale? {
            if (token.isNullOrBlank()) return null
            val norm = token.trim().uppercase()
            return entries.firstOrNull { it.name == norm }
        }
    }
}

@Immutable
data class SetDefaults(
    val loadBasis: LoadBasis = LoadBasis.AUTOREGULATED,
    val effortScale: EffortScale = EffortScale.RIR,
    val tempo: TempoTarget? = null
)

@Immutable
data class PrescribedSet(
    val id: String,
    val role: SetRole = SetRole.WORKING,
    val reps: RepTarget = RepTarget.Fixed(8),
    val load: LoadPrescription = LoadPrescription.Autoregulated,
    val effort: EffortTarget? = null,
    val tempo: TempoTarget? = null,
    /** Between-set rest in seconds; active when parent Wave Timer is OFF. */
    val restSec: Int? = null,
    /** At most 1 structural modifier (LoadSteps OR PausedBouts) to cap gym-floor nesting. */
    val structuralModifier: StructuralModifier? = null,
    /** Up to 2 lightweight post-failure / cadence tags. */
    val executionTags: List<ExecutionTag> = emptyList(),
    /** Preserved unrecognized role token from newer builds/MCP payloads. */
    val unknownRoleToken: String? = null
)

@Immutable
sealed interface RepTarget {
    @Immutable
    data class Fixed(val reps: Int) : RepTarget

    @Immutable
    data class Range(val min: Int, val max: Int) : RepTarget

    @Immutable
    data object Amrap : RepTarget

    @Immutable
    data class IsometricHold(val seconds: Int) : RepTarget
}

@Immutable
sealed interface LoadPrescription {
    @Immutable
    data object Autoregulated : LoadPrescription

    /**
     * Unified positive multiplier relative to the exercise's Top Set weight:
     * - `factor = 0.50, displayAsOffset = false` displays as `50% Top`
     * - `factor = 0.85, displayAsOffset = true` displays as `-15% Top`
     */
    @Immutable
    data class RelativeToTop(
        val factor: Double,
        val displayAsOffset: Boolean = false
    ) : LoadPrescription

    /** Percentage of recorded 1RM (e.g. 80.0 = 80% 1RM). */
    @Immutable
    data class PercentOf1Rm(val percent: Double) : LoadPrescription

    /** Explicit target weight in the athlete's configured unit (kg/lb). */
    @Immutable
    data class FixedWeight(val value: Double) : LoadPrescription

    /** Forward-compatible placeholder for unrecognized load basis payloads. */
    @Immutable
    data class Unknown(val rawType: String, val rawValue: Double? = null) : LoadPrescription
}

/**
 * Effort target synced between RIR and RPE (`RPE = 10.0 - RIR`).
 *
 * **CRITICAL:** Muscular failure (`rir == 0.0` / `RPE 10.0`) MUST NEVER set
 * `BlockSet.isFailed = true`, which means a missed lift ("fallo") in this codebase.
 */
@Immutable
data class EffortTarget(
    val rir: Double? = null,
    val beyondFailure: Boolean = false
) {
    val rpe: Double?
        get() = rir?.let { (10.0 - it).coerceIn(5.0, 10.0) }

    val isFailure: Boolean
        get() = rir != null && rir <= 0.0

    companion object {
        fun fromRpe(rpe: Double, beyondFailure: Boolean = false): EffortTarget =
            EffortTarget(rir = (10.0 - rpe).coerceAtLeast(0.0), beyondFailure = beyondFailure)
    }
}

@Immutable
data class TempoTarget(
    val eccentricSec: Int,
    val bottomPauseSec: Int,
    val concentric: String, // Digit "0".."9" or "X" for explosive
    val topPauseSec: Int
) {
    fun format(): String = "$eccentricSec-$bottomPauseSec-${concentric.uppercase()}-$topPauseSec"

    val totalSecondsPerRep: Int
        get() {
            val c = concentric.trim().uppercase()
            val concentricSec = if (c == "X") 1 else (c.toIntOrNull() ?: 1)
            return eccentricSec.coerceAtLeast(0) +
                bottomPauseSec.coerceAtLeast(0) +
                concentricSec.coerceAtLeast(0) +
                topPauseSec.coerceAtLeast(0)
        }

    companion object {
        val CONTROLLED = TempoTarget(3, 1, "1", 0)
        val HEAVY_DUTY = TempoTarget(4, 2, "4", 1)
        val EXPLOSIVE = TempoTarget(2, 0, "X", 0)

        fun parseOrNull(raw: String?): TempoTarget? {
            if (raw.isNullOrBlank()) return null
            val parts = raw.trim().split("-")
            if (parts.size != 4) return null
            val e = parts[0].trim().toIntOrNull()?.takeIf { it in 0..15 } ?: return null
            val b = parts[1].trim().toIntOrNull()?.takeIf { it in 0..15 } ?: return null
            val cRaw = parts[2].trim().uppercase()
            val cOk = cRaw == "X" || (cRaw.toIntOrNull()?.let { it in 0..15 } == true)
            if (!cOk) return null
            val t = parts[3].trim().toIntOrNull()?.takeIf { it in 0..15 } ?: return null
            return TempoTarget(e, b, cRaw, t)
        }
    }
}

enum class DropKind(val displayLabel: String, val shortTag: String) {
    DROP_SET("Drop Set", "Drop"),
    MECHANICAL_DROP("Mechanical Drop", "Mech. Drop");

    companion object {
        fun fromTokenOrNull(token: String?): DropKind? =
            entries.firstOrNull { it.name.equals(token?.trim(), ignoreCase = true) }
    }
}

enum class PausedBoutKind(val displayLabel: String, val shortTag: String) {
    REST_PAUSE("Rest-Pause", "RP"),
    MYO_REPS("Myo-Reps", "Myo"),
    CLUSTER("Cluster", "Cluster");

    companion object {
        fun fromTokenOrNull(token: String?): PausedBoutKind? =
            entries.firstOrNull { it.name.equals(token?.trim(), ignoreCase = true) }
    }
}

enum class RomZone(val displayLabel: String, val shortLabel: String) {
    LENGTHENED("Lengthened", "Len."),
    MID("Mid-Range", "Mid"),
    SHORTENED("Shortened / Top", "Top");

    companion object {
        fun fromTokenOrNull(token: String?): RomZone? =
            entries.firstOrNull { it.name.equals(token?.trim(), ignoreCase = true) }
    }
}

@Immutable
data class DropStep(
    /** Load reduction percentage (e.g., 20.0 = -20%). Null for mechanical drops. */
    val dropPercent: Double? = null,
    val stageCue: String = "",
    val targetReps: Int? = null
)

@Immutable
sealed interface StructuralModifier {
    @Immutable
    data class LoadSteps(
        val kind: DropKind,
        val steps: List<DropStep>,
        val transitionSec: Int = 5
    ) : StructuralModifier

    @Immutable
    data class PausedBouts(
        val kind: PausedBoutKind,
        val boutCount: Int,
        val intraRestSec: Int,
        val targetRepsPerBout: Int? = null,
        val stopDropOffReps: Int? = null
    ) : StructuralModifier

    @Immutable
    data class Unknown(val rawType: String) : StructuralModifier
}

@Immutable
sealed interface ExecutionTag {
    @Immutable
    data class ForcedReps(val count: Int) : ExecutionTag

    @Immutable
    data class Partials(val count: Int? = null, val zone: RomZone = RomZone.LENGTHENED) : ExecutionTag

    @Immutable
    data class SlowNegatives(
        val count: Int,
        val eccentricSec: Int = 6,
        val supramaximal: Boolean = false
    ) : ExecutionTag

    @Immutable
    data class StaticHold(
        val seconds: Int = 15,
        val zone: RomZone = RomZone.SHORTENED
    ) : ExecutionTag

    @Immutable
    data class CheatReps(val maxExtraReps: Int = 2) : ExecutionTag

    @Immutable
    data class Unknown(val rawType: String) : ExecutionTag
}

/**
 * Structured per-set metadata stored in `BlockSet.notes` as `[set_meta=<base64url-json>]`.
 *
 * Keeps Room at v14 while preserving exact role (`WU` vs `FD`, `TOP`, `WORK`, `BO`, `AMRAP`),
 * actual effort (`rir` / `beyondFailure`), sub-bout identity (`subKind` + 1-based `subIndex`),
 * and logged execution tags.
 */
@Immutable
data class LoggedSetMetadata(
    val role: SetRole = SetRole.WORKING,
    val rir: Double? = null,
    val beyondFailure: Boolean = false,
    /** Non-null on extension/sub-bout `BlockSet` rows (`DROP`, `MECH_DROP`, `RP`, `MYO`, `CLUSTER`). */
    val subKind: String? = null,
    /** 1-based index of the sub-bout inside its parent set `groupIndex`. */
    val subIndex: Int? = null,
    val tempo: String? = null,
    val tags: List<String> = emptyList(),
    val unknownRoleToken: String? = null
) {
    val isSubBout: Boolean
        get() = !subKind.isNullOrBlank()

    val isMuscularFailure: Boolean
        get() = rir != null && rir <= 0.0

    val hasPrDisqualifyingTag: Boolean
        get() = tags.any { raw ->
            val t = raw.trim().uppercase()
            t.startsWith("FORCED") ||
                t.startsWith("CHEAT") ||
                t.startsWith("SUPRA_NEG")
        }
}
