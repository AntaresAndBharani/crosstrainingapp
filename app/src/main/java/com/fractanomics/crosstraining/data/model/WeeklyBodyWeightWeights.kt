package com.fractanomics.crosstraining.data.model

import kotlin.math.roundToInt

/**
 * Curated presets for weighting the 7D / 14D / 21D / 28D moving averages inside the
 * Weekly Body Weight composite.
 */
enum class WeeklyBodyWeightPreset(
    val id: String,
    val label: String,
    val description: String,
    val weights: WeeklyBodyWeightWeights
) {
    BALANCED(
        id = "balanced",
        label = "Balanced",
        description = "Factory default balancing short-term responsiveness and stability.",
        weights = WeeklyBodyWeightWeights(weight7d = 3, weight14d = 4, weight21d = 2, weight28d = 1)
    ),
    RECENT_FOCUSED(
        id = "recent_focused",
        label = "Recent-Focused",
        description = "Prioritizes the latest 7D window for faster trend feedback.",
        weights = WeeklyBodyWeightWeights(weight7d = 4, weight14d = 3, weight21d = 2, weight28d = 1)
    ),
    SMOOTH_BALANCED(
        id = "smooth_balanced",
        label = "Smooth-Balanced",
        description = "Anchors on 14D and 21D averages to dampen weekly noise.",
        weights = WeeklyBodyWeightWeights(weight7d = 2, weight14d = 4, weight21d = 3, weight28d = 1)
    ),
    SMOOTH(
        id = "smooth",
        label = "Smooth",
        description = "Heavily favors 21D and 28D trends for minimal day-to-day fluctuation.",
        weights = WeeklyBodyWeightWeights(weight7d = 1, weight14d = 2, weight21d = 3, weight28d = 4)
    ),
    EQUAL(
        id = "equal",
        label = "Equal",
        description = "Uniformly weights all four rolling horizons (25% each).",
        weights = WeeklyBodyWeightWeights(weight7d = 1, weight14d = 1, weight21d = 1, weight28d = 1)
    ),
    SEVEN_DAY_ONLY(
        id = "seven_day_only",
        label = "7D Only",
        description = "Tracks the 7-day rolling average exclusively (100% 7D).",
        weights = WeeklyBodyWeightWeights(weight7d = 1, weight14d = 0, weight21d = 0, weight28d = 0)
    ),
    FOURTEEN_DAY_ONLY(
        id = "fourteen_day_only",
        label = "14D Only",
        description = "Tracks the 14-day rolling average exclusively (100% 14D).",
        weights = WeeklyBodyWeightWeights(weight7d = 0, weight14d = 1, weight21d = 0, weight28d = 0)
    )
}

/**
 * Configurable integer weights (`0..10`) for the 7D, 14D, 21D, and 28D moving averages
 * used to compute the Weekly Body Weight composite.
 *
 * A weight of `0` disables that horizon; at least one weight must be `> 0` for [isValid].
 */
data class WeeklyBodyWeightWeights(
    val weight7d: Int = DEFAULT_WEIGHT_7D,
    val weight14d: Int = DEFAULT_WEIGHT_14D,
    val weight21d: Int = DEFAULT_WEIGHT_21D,
    val weight28d: Int = DEFAULT_WEIGHT_28D
) {
    /** Sum of all four horizon weights. */
    val sum: Int
        get() = weight7d + weight14d + weight21d + weight28d

    /** True when every horizon weight is within `0..10` and their sum is strictly positive. */
    val isValid: Boolean
        get() = weight7d in MIN_WEIGHT..MAX_WEIGHT &&
            weight14d in MIN_WEIGHT..MAX_WEIGHT &&
            weight21d in MIN_WEIGHT..MAX_WEIGHT &&
            weight28d in MIN_WEIGHT..MAX_WEIGHT &&
            sum > 0

    /** Canonical colon-delimited ratio representation, e.g. `"3:4:2:1"`. */
    val ratioString: String
        get() = "$weight7d:$weight14d:$weight21d:$weight28d"

    /** Matching curated [WeeklyBodyWeightPreset], or `null` when using a custom configuration. */
    val matchingPreset: WeeklyBodyWeightPreset?
        get() = WeeklyBodyWeightPreset.entries.firstOrNull { it.weights == this }

    /** Clamps each horizon weight to `0..10`, falling back to [DEFAULT] if all four are `0`. */
    fun sanitized(): WeeklyBodyWeightWeights {
        val clamped = WeeklyBodyWeightWeights(
            weight7d = weight7d.coerceIn(MIN_WEIGHT, MAX_WEIGHT),
            weight14d = weight14d.coerceIn(MIN_WEIGHT, MAX_WEIGHT),
            weight21d = weight21d.coerceIn(MIN_WEIGHT, MAX_WEIGHT),
            weight28d = weight28d.coerceIn(MIN_WEIGHT, MAX_WEIGHT)
        )
        return if (clamped.sum > 0) clamped else DEFAULT
    }

    /** Returns the integer weight configured for [windowDays] (`7`, `14`, `21`, or `28`). */
    fun weightForWindow(windowDays: Int): Int = when (windowDays) {
        7 -> weight7d
        14 -> weight14d
        21 -> weight21d
        28 -> weight28d
        else -> 0
    }

    /** Returns the normalized fractional share (`0.0..1.0`) for [windowDays]. */
    fun fractionForWindow(windowDays: Int): Double {
        val total = sum
        if (total <= 0) return 0.0
        return weightForWindow(windowDays).toDouble() / total.toDouble()
    }

    /** Returns the rounded integer percentage share (`0..100`) for [windowDays]. */
    fun sharePercentForWindow(windowDays: Int): Int {
        val w = weightForWindow(windowDays)
        val total = sum
        if (w <= 0 || total <= 0) return 0
        return ((w * 100.0) / total.toDouble()).roundToInt()
    }

    /** Human-readable label, e.g. `"Balanced (3:4:2:1)"` or `"Custom (5:3:2:0)"`. */
    fun displayLabel(): String {
        val presetName = matchingPreset?.label ?: "Custom"
        return "$presetName ($ratioString)"
    }

    /** Returns a copy with the weight for [windowDays] updated to [value] (clamped to `0..10`). */
    fun withWeightForWindow(windowDays: Int, value: Int): WeeklyBodyWeightWeights {
        val clamped = value.coerceIn(MIN_WEIGHT, MAX_WEIGHT)
        return when (windowDays) {
            7 -> copy(weight7d = clamped)
            14 -> copy(weight14d = clamped)
            21 -> copy(weight21d = clamped)
            28 -> copy(weight28d = clamped)
            else -> this
        }
    }

    /** Largest active horizon window (`7`, `14`, `21`, or `28`) whose weight is strictly positive. */
    fun maxActiveWindowDays(): Int = when {
        weight28d > 0 -> 28
        weight21d > 0 -> 21
        weight14d > 0 -> 14
        else -> 7
    }

    companion object {
        const val MIN_WEIGHT = 0
        const val MAX_WEIGHT = 10
        const val DEFAULT_WEIGHT_7D = 3
        const val DEFAULT_WEIGHT_14D = 4
        const val DEFAULT_WEIGHT_21D = 2
        const val DEFAULT_WEIGHT_28D = 1

        val DEFAULT = WeeklyBodyWeightWeights(
            weight7d = DEFAULT_WEIGHT_7D,
            weight14d = DEFAULT_WEIGHT_14D,
            weight21d = DEFAULT_WEIGHT_21D,
            weight28d = DEFAULT_WEIGHT_28D
        )

        private val RATIO_REGEX = Regex("""^\s*(\d+)\s*:\s*(\d+)\s*:\s*(\d+)\s*:\s*(\d+)\s*$""")

        /**
         * Parses a colon-separated ratio string (e.g. `"3:4:2:1"`).
         * Returns `null` if malformed, out of `0..10`, or all zeroes.
         */
        fun parseOrNull(raw: String?): WeeklyBodyWeightWeights? {
            if (raw.isNullOrBlank()) return null
            val match = RATIO_REGEX.matchEntire(raw) ?: return null
            val w7 = match.groupValues[1].toIntOrNull() ?: return null
            val w14 = match.groupValues[2].toIntOrNull() ?: return null
            val w21 = match.groupValues[3].toIntOrNull() ?: return null
            val w28 = match.groupValues[4].toIntOrNull() ?: return null
            val candidate = WeeklyBodyWeightWeights(w7, w14, w21, w28)
            return candidate.takeIf { it.isValid }
        }

        /** Parses [raw] or returns [DEFAULT] when null, malformed, or invalid. */
        fun parseOrDefault(raw: String?): WeeklyBodyWeightWeights = parseOrNull(raw) ?: DEFAULT
    }
}
