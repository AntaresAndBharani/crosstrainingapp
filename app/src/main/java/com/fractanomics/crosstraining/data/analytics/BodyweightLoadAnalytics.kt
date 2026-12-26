package com.fractanomics.crosstraining.data.analytics

import androidx.compose.runtime.Immutable
import com.fractanomics.crosstraining.data.model.BandModifierMode
import com.fractanomics.crosstraining.data.model.BlockSet
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.SessionWithBlocks
import com.fractanomics.crosstraining.data.model.WeightEntry
import com.fractanomics.crosstraining.ui.formatBlockSetToken
import com.fractanomics.crosstraining.ui.trimmed
import com.fractanomics.crosstraining.util.SetAnalyticsPolicy
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/** Display & analytics load basis toggle for bodyweight-enabled exercises on ProgressScreen. */
enum class BodyweightProgressMetricMode(val label: String) {
    TOTAL_LOAD("Total Load"),
    ADDED_LOAD("Added Load")
}

/** Dynamically derived Added Load personal record for a given rep count. */
@Immutable
data class DerivedAddedRepMax(
    val reps: Int,
    val addedWeightDisplay: Double,
    val totalWeightDisplay: Double,
    val bodyWeightKgSnapshot: Double,
    val date: LocalDate,
    val sessionId: Long,
    val blockId: Long
)

/**
 * Pure, deterministic analytics helpers for bodyweight & qualitative resistance-band load tracking.
 *
 * Unit contract:
 * - [BlockSet.bodyWeightKgSnapshot] is stored canonically in kilograms (`kg`).
 * - [BlockSet.weight] stores external added load in the athlete's active display unit (`kg` or `lbs`), >= 0.
 * - All conversions and sums use [BigDecimal] with [RoundingMode.HALF_UP] (1 decimal for display, 4 for kg persistence).
 */
object BodyweightLoadAnalytics {

    val STANDARD_BAND_PRESETS: List<String> = listOf(
        "Extra Light",
        "Light",
        "Medium",
        "Heavy",
        "Extra Heavy"
    )

    const val MAX_BAND_LABEL_LENGTH: Int = 24

    private val LBS_PER_KG_BD: BigDecimal = BigDecimal.valueOf(WeightAnalytics.LBS_PER_KG)
    private val HUNDRED_BD: BigDecimal = BigDecimal.valueOf(100L)

    /** Trims and caps custom band labels to [MAX_BAND_LABEL_LENGTH]; returns `null` when blank. */
    fun sanitizeBandLabel(raw: String?): String? =
        raw?.trim()?.take(MAX_BAND_LABEL_LENGTH)?.takeIf { it.isNotEmpty() }

    /** Normalizes active display unit (`"lbs"` / `"lb"` -> imperial, otherwise metric `"kg"`). */
    fun isImperialUnit(weightUnit: String?): Boolean {
        val norm = weightUnit?.trim()?.lowercase().orEmpty()
        return norm == "lb" || norm == "lbs"
    }

    /** Normalized unit suffix for labels (`"lbs"` or `"kg"`). */
    fun displayUnitSuffix(weightUnit: String?): String =
        if (isImperialUnit(weightUnit)) "lbs" else "kg"

    /**
     * Resolves the latest non-deleted [WeightEntry] with `date <= sessionDate` (unbounded lookback).
     * Returns [BigDecimal.ZERO] silently when no valid prior weigh-in exists.
     */
    fun resolveBodyWeightKgForDate(
        sessionDate: LocalDate,
        weightEntries: List<WeightEntry>
    ): BigDecimal {
        val best = weightEntries
            .asSequence()
            .filter {
                it.deletedAtMillis == null &&
                    it.weightKg.isFinite() &&
                    it.weightKg > 0.0 &&
                    !it.date.isAfter(sessionDate)
            }
            .maxByOrNull { it.date }
            ?: return BigDecimal.ZERO
        return BigDecimal.valueOf(best.weightKg).setScale(4, RoundingMode.HALF_UP)
    }

    /** Converts canonical kilograms to the active display unit rounded `HALF_UP` to 1 decimal place. */
    fun kgToDisplayUnit(kg: BigDecimal, weightUnit: String?): BigDecimal {
        val converted = if (isImperialUnit(weightUnit)) kg.multiply(LBS_PER_KG_BD) else kg
        return converted.setScale(1, RoundingMode.HALF_UP)
    }

    /** Converts a display-unit weight back to canonical kilograms rounded `HALF_UP` to 4 decimal places. */
    fun displayUnitToKg(displayValue: BigDecimal, weightUnit: String?): BigDecimal {
        val converted = if (isImperialUnit(weightUnit)) {
            displayValue.divide(LBS_PER_KG_BD, 6, RoundingMode.HALF_UP)
        } else {
            displayValue
        }
        return converted.setScale(4, RoundingMode.HALF_UP)
    }

    /**
     * Computes Total Effective Load (`bwInDisplayUnit + max(0, addedWeightDisplay)`) rounded `HALF_UP` to 1 decimal.
     * Returns `null` for untouched legacy sets (`bodyWeightKgSnapshot == null`).
     */
    fun computeEffectiveLoad(
        bodyWeightKgSnapshot: Double?,
        addedWeightDisplay: Double?,
        weightUnit: String?
    ): BigDecimal? {
        val bwKg = bodyWeightKgSnapshot?.takeIf { it.isFinite() && it >= 0.0 } ?: return null
        val bwDisplay = kgToDisplayUnit(BigDecimal.valueOf(bwKg), weightUnit)
        val addedSafe = addedWeightDisplay?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
        val addedBd = BigDecimal.valueOf(addedSafe)
        return bwDisplay.add(addedBd).setScale(1, RoundingMode.HALF_UP)
    }

    /** Convenience overload computing effective load directly for a [BlockSet]. */
    fun computeEffectiveLoad(set: BlockSet, weightUnit: String?): BigDecimal? =
        computeEffectiveLoad(set.bodyWeightKgSnapshot, set.weight, weightUnit)

    /** Returns non-negative added weight in display units for a set (blank/null/negative -> `0.0`). */
    fun normalizedAddedLoad(addedWeightDisplay: Double?): Double =
        addedWeightDisplay?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0

    /** True when [set] has a BW snapshot or non-trivial qualitative band metadata. */
    fun hasBodyweightOrBandData(set: BlockSet): Boolean =
        set.bodyWeightKgSnapshot != null || (set.bandMode != null && set.bandMode != BandModifierMode.NONE)

    /** True when [set] is marked with qualitative band assistance (`ASSIST`). */
    fun isAssisted(set: BlockSet): Boolean = set.bandMode == BandModifierMode.ASSIST

    /**
     * PR / RepMax eligibility for bodyweight & band sets:
     * delegates to [SetAnalyticsPolicy.isStraightPrEligible] AND excludes `ASSIST` sets.
     * `RESIST` sets remain eligible using their numeric load (`BW + added`).
     */
    fun isPrEligible(set: BlockSet): Boolean =
        SetAnalyticsPolicy.isStraightPrEligible(set) && set.bandMode != BandModifierMode.ASSIST

    /**
     * Computes `(totalLoadDisplay / bwInDisplayUnit) * 100` rounded `HALF_UP` to 1 decimal place.
     * Returns `null` when [bodyWeightKgSnapshot] is null, non-finite, or `<= 0.0` (zero `NaN` / `Infinity`).
     */
    fun calculateBodyweightExercisePercentBw(
        totalLoadDisplay: Double?,
        bodyWeightKgSnapshot: Double?,
        weightUnit: String?
    ): Double? {
        val bwKg = bodyWeightKgSnapshot?.takeIf { it.isFinite() && it > 0.0 } ?: return null
        val total = totalLoadDisplay?.takeIf { it.isFinite() && it >= 0.0 } ?: return null
        val bwDisplay = kgToDisplayUnit(BigDecimal.valueOf(bwKg), weightUnit)
        if (bwDisplay.compareTo(BigDecimal.ZERO) <= 0) return null
        return BigDecimal.valueOf(total)
            .multiply(HUNDRED_BD)
            .divide(bwDisplay, 1, RoundingMode.HALF_UP)
            .toDouble()
    }

    /** Formats a `BigDecimal` compactly (no trailing `.0`, deterministic `.` separator). */
    fun formatDecimalTrimmed(value: BigDecimal): String {
        val scaled = value.setScale(1, RoundingMode.HALF_UP)
        val normalized = if (scaled.compareTo(BigDecimal.ZERO) == 0) BigDecimal.ZERO else scaled.stripTrailingZeros()
        return normalized.toPlainString()
    }

    /** Formats band badge label (e.g. `"↓ Medium"`, `"↑ Light"`, or `"↓ Assist"` when label blank). */
    fun formatBandTag(bandMode: BandModifierMode?, bandLabel: String?): String? {
        val cleanLabel = sanitizeBandLabel(bandLabel)
        return when (bandMode) {
            BandModifierMode.ASSIST -> "↓ ${cleanLabel ?: "Assist"}"
            BandModifierMode.RESIST -> "↑ ${cleanLabel ?: "Resist"}"
            BandModifierMode.NONE, null -> null
        }
    }

    /**
     * Dynamically derives Added Load personal records per rep count across all unassisted working sets
     * with a recorded `bodyWeightKgSnapshot` (since `rep_maxes` persists Total Effective Load).
     */
    fun computeDynamicAddedLoadRepMaxes(
        exerciseId: Long,
        sessions: List<SessionWithBlocks>,
        weightUnit: String?
    ): List<DerivedAddedRepMax> {
        val bestByReps = mutableMapOf<Int, DerivedAddedRepMax>()
        for (sw in sessions) {
            for (bws in sw.blocks) {
                if (bws.block.mainExerciseId != exerciseId) continue
                for (set in bws.sets) {
                    if (set.reps <= 0) continue
                    if (!isPrEligible(set)) continue
                    val bwSnapshot = set.bodyWeightKgSnapshot?.takeIf { it.isFinite() && it >= 0.0 } ?: continue
                    val added = normalizedAddedLoad(set.weight)
                    val total = computeEffectiveLoad(bwSnapshot, added, weightUnit)?.toDouble() ?: continue
                    val existing = bestByReps[set.reps]
                    val isBetter = existing == null ||
                        added > existing.addedWeightDisplay ||
                        (added == existing.addedWeightDisplay && total > existing.totalWeightDisplay) ||
                        (added == existing.addedWeightDisplay && total == existing.totalWeightDisplay && sw.session.date >= existing.date)
                    if (isBetter) {
                        bestByReps[set.reps] = DerivedAddedRepMax(
                            reps = set.reps,
                            addedWeightDisplay = added,
                            totalWeightDisplay = total,
                            bodyWeightKgSnapshot = bwSnapshot,
                            date = sw.session.date,
                            sessionId = sw.session.id,
                            blockId = bws.block.id
                        )
                    }
                }
            }
        }
        return bestByReps.values.sortedBy { it.reps }
    }

    /**
     * Formats a History/Progress set readout for bodyweight & band sets:
     * - Pure BW (`bw > 0`, `added == 0`): `"8 reps · BW (78.5 kg)"`
     * - Weighted BW (`bw > 0`, `added > 0`): `"6 reps · BW +12.5 kg (91 kg)"`
     * - Silent zero BW (`bw == 0.0`, `added == 0`): `"8 reps · BW (0 kg)"`
     * - Band suffix: `" · ↓ Medium"` (`ASSIST`) or `" · ↑ Light"` (`RESIST`)
     * - Legacy untouched (`bodyWeightKgSnapshot == null` and no band): delegates unchanged to [formatBlockSetToken].
     */
    fun formatHistorySetReadout(
        set: BlockSet,
        weightUnit: String?,
        blockNotes: String? = null,
        exercise: Exercise? = null
    ): String {
        val bwKg = set.bodyWeightKgSnapshot?.takeIf { it.isFinite() && it >= 0.0 }
        val bandTag = formatBandTag(set.bandMode, set.bandLabel)
        if (bwKg == null && bandTag == null) {
            return formatBlockSetToken(set, blockNotes, exercise)
        }
        val unit = displayUnitSuffix(weightUnit)
        val repsText = if (set.reps == 1) "1 rep" else "${set.reps} reps"
        val added = normalizedAddedLoad(set.weight)
        val loadPart = if (bwKg != null) {
            val bwDisplay = kgToDisplayUnit(BigDecimal.valueOf(bwKg), weightUnit)
            val totalDisplay = computeEffectiveLoad(bwKg, added, weightUnit) ?: bwDisplay
            val bwStr = formatDecimalTrimmed(bwDisplay)
            val totalStr = formatDecimalTrimmed(totalDisplay)
            if (added > 0.0) {
                "BW +${added.trimmed()} $unit ($totalStr $unit)"
            } else {
                "BW ($bwStr $unit)"
            }
        } else {
            if (added > 0.0) "${added.trimmed()} $unit" else ""
        }
        val prefix = if (set.isWarmup) "wu " else ""
        val suffix = if (set.isFailed) " ✗" else ""
        val core = buildString {
            append(repsText)
            if (loadPart.isNotEmpty()) {
                append(" · ")
                append(loadPart)
            }
            if (bandTag != null) {
                append(" · ")
                append(bandTag)
            }
        }
        return "$prefix$core$suffix"
    }

    /** TalkBack-friendly description free of arrow/symbol glyphs. */
    fun formatSetTalkBackDescription(
        set: BlockSet,
        weightUnit: String?
    ): String {
        val unitWord = if (isImperialUnit(weightUnit)) "pounds" else "kilograms"
        val repsText = if (set.reps == 1) "1 rep" else "${set.reps} reps"
        val parts = mutableListOf(repsText)
        if (set.isWarmup) parts.add(0, "Warm-up set")
        val bwKg = set.bodyWeightKgSnapshot?.takeIf { it.isFinite() && it >= 0.0 }
        val added = normalizedAddedLoad(set.weight)
        if (bwKg != null) {
            val bwStr = formatDecimalTrimmed(kgToDisplayUnit(BigDecimal.valueOf(bwKg), weightUnit))
            val totalStr = formatDecimalTrimmed(computeEffectiveLoad(bwKg, added, weightUnit) ?: BigDecimal.ZERO)
            if (added > 0.0) {
                parts.add("body weight $bwStr plus ${added.trimmed()} $unitWord, total $totalStr $unitWord")
            } else {
                parts.add("body weight $bwStr $unitWord")
            }
        } else if (added > 0.0) {
            parts.add("${added.trimmed()} $unitWord")
        }
        val cleanBand = sanitizeBandLabel(set.bandLabel)
        when (set.bandMode) {
            BandModifierMode.ASSIST -> parts.add(
                if (cleanBand != null) "with $cleanBand assistance band" else "with assistance band"
            )
            BandModifierMode.RESIST -> parts.add(
                if (cleanBand != null) "with $cleanBand resistance band" else "with resistance band"
            )
            BandModifierMode.NONE, null -> Unit
        }
        if (set.isFailed) parts.add("failed attempt")
        return parts.joinToString(", ")
    }
}
