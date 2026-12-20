package com.fractanomics.crosstraining.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * A training block. The [endDate] is intentionally mutable so a cycle can be
 * extended or shortened mid-way. Only one cycle is [isActive] at a time.
 *
 * Architecture Note: Cycle configuration and bitmask fields ([fastDaysOfWeek], [restDaysOfWeek])
 * are strictly local-only and intentionally excluded from Cloud Firestore synchronization.
 */
@Entity(tableName = "cycles")
data class Cycle(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startDate: LocalDate,
    val endDate: LocalDate? = null,
    val goal: String = "",
    val isActive: Boolean = false,
    val type: CycleType = CycleType.STRENGTH_WEIGHTLIFTING,
    /** Local-only bitmask for scheduled fast days (Monday=bit 0 .. Sunday=bit 6). Not synced to cloud. */
    val fastDaysOfWeek: Int = 0,
    /** Local-only bitmask for scheduled rest days (Monday=bit 0 .. Sunday=bit 6). Not synced to cloud. */
    val restDaysOfWeek: Int = 0,
    val startingWeightKg: Double? = null,
    val targetWeightKg: Double? = null,
    val isBaselineAutoDerived: Boolean = false
) {
    /**
     * Target body weight in kilograms. Canonical alias for [targetWeightKg].
     */
    @get:androidx.room.Ignore
    val targetBodyWeightKg: Double?
        get() = targetWeightKg

    /**
     * Whether an explicit `[subcycle=...]` metadata header is encoded in [goal].
     */
    @get:androidx.room.Ignore
    val hasExplicitSubcycleType: Boolean
        get() = parseCycleMetadata(goal).first != null

    /**
     * Optional per-cycle `[weights=w7:w14:w21:w28]` override encoded in [goal].
     * Returns `null` when this cycle inherits the global default weights.
     */
    @get:androidx.room.Ignore
    val horizonWeightsOverride: WeeklyBodyWeightWeights?
        get() = parseCycleMetadata(goal).second

    /**
     * Whether an explicit `[weights=...]` override is encoded in [goal].
     */
    @get:androidx.room.Ignore
    val hasCustomHorizonWeights: Boolean
        get() = horizonWeightsOverride != null

    /**
     * Resolves the effective [WeeklyBodyWeightWeights] for this cycle:
     * per-cycle override if explicitly configured, otherwise [globalDefault].
     */
    fun effectiveHorizonWeights(
        globalDefault: WeeklyBodyWeightWeights = WeeklyBodyWeightWeights.DEFAULT
    ): WeeklyBodyWeightWeights = horizonWeightsOverride ?: globalDefault.sanitized()

    /**
     * Active [WeightSubcycleType] for this cycle (`FAT_LOSS`, `RECOMPOSITION`, or `MUSCLE_GAIN`).
     * Uses the explicitly saved metadata header when present; otherwise infers a sensible default
     * from [startingWeightKg], [targetWeightKg], and [type].
     */
    @get:androidx.room.Ignore
    val subcycleType: WeightSubcycleType
        get() = parseCycleMetadata(goal).first ?: inferDefaultSubcycleType(
            type = type,
            startingWeightKg = startingWeightKg,
            targetWeightKg = targetWeightKg
        )

    /**
     * User-visible cycle focus / notes with any leading `[subcycle=...]` and `[weights=...]`
     * metadata headers stripped.
     */
    @get:androidx.room.Ignore
    val cleanGoal: String
        get() = parseCycleMetadata(goal).third

    /**
     * Returns a copy of this [Cycle] with [newSubcycleType] explicitly encoded in [goal]
     * while preserving any `[weights=...]` override and [cleanGoal].
     */
    fun withSubcycleType(newSubcycleType: WeightSubcycleType): Cycle =
        copy(goal = encodeCycleMetadata(cleanGoal, newSubcycleType, horizonWeightsOverride))

    /**
     * Returns a copy of this [Cycle] with [newWeights] encoded in [goal] (or stripped when `null`
     * to inherit the global default), while preserving any explicit `[subcycle=...]` header and [cleanGoal].
     */
    fun withHorizonWeights(newWeights: WeeklyBodyWeightWeights?): Cycle {
        val explicitSubcycle = parseCycleMetadata(goal).first
        val cleanWeights = newWeights?.takeIf { it.isValid }
        return copy(goal = encodeCycleMetadata(cleanGoal, explicitSubcycle, cleanWeights))
    }

    @androidx.room.Ignore
    constructor(
        id: Long = 0,
        name: String,
        startDate: LocalDate,
        endDate: LocalDate? = null,
        goal: String = "",
        isActive: Boolean = false,
        type: CycleType = CycleType.STRENGTH_WEIGHTLIFTING,
        fastDaysOfWeek: Int = 0,
        restDaysOfWeek: Int = 0,
        startingWeightKg: Double? = null,
        targetWeightKg: Double? = null,
        isBaselineAutoDerived: Boolean = false,
        targetBodyWeightKg: Double? = null,
        subcycleType: WeightSubcycleType? = null,
        horizonWeightsOverride: WeeklyBodyWeightWeights? = null
    ) : this(
        id = id,
        name = name,
        startDate = startDate,
        endDate = endDate,
        goal = if (subcycleType != null || horizonWeightsOverride != null) {
            val existing = parseCycleMetadata(goal)
            encodeCycleMetadata(
                rawGoal = existing.third,
                subcycleType = subcycleType ?: existing.first,
                horizonWeights = horizonWeightsOverride ?: existing.second
            )
        } else {
            goal
        },
        isActive = isActive,
        type = type,
        fastDaysOfWeek = fastDaysOfWeek,
        restDaysOfWeek = restDaysOfWeek,
        startingWeightKg = startingWeightKg,
        targetWeightKg = targetWeightKg ?: targetBodyWeightKg,
        isBaselineAutoDerived = isBaselineAutoDerived
    )

    companion object {
        private val SUBCYCLE_METADATA_REGEX =
            Regex("""^\[subcycle=(FAT_LOSS|WEIGHT_LOSS|RECOMPOSITION|MUSCLE_GAIN|WEIGHT_GAIN)\]\s*""", RegexOption.IGNORE_CASE)
        private val WEIGHTS_METADATA_REGEX =
            Regex("""^\[weights=([^\]]+)\]\s*""", RegexOption.IGNORE_CASE)

        fun inferDefaultSubcycleType(
            type: CycleType,
            startingWeightKg: Double?,
            targetWeightKg: Double?
        ): WeightSubcycleType {
            if (startingWeightKg != null && targetWeightKg != null && startingWeightKg > 0.0 && targetWeightKg > 0.0) {
                return when {
                    targetWeightKg < startingWeightKg -> WeightSubcycleType.FAT_LOSS
                    targetWeightKg > startingWeightKg -> WeightSubcycleType.MUSCLE_GAIN
                    else -> WeightSubcycleType.RECOMPOSITION
                }
            }
            return if (type == CycleType.FAT_LOSS_BODYBUILDING) {
                WeightSubcycleType.FAT_LOSS
            } else {
                WeightSubcycleType.RECOMPOSITION
            }
        }

        /**
         * Encodes optional `[subcycle=...]` and `[weights=...]` metadata headers before [rawGoal].
         * When [horizonWeights] is `null`, output matches the legacy `[subcycle=...] <goal>` format exactly.
         */
        fun encodeCycleMetadata(
            rawGoal: String,
            subcycleType: WeightSubcycleType?,
            horizonWeights: WeeklyBodyWeightWeights? = null
        ): String {
            val stripped = parseCycleMetadata(rawGoal).third.trim()
            val parts = mutableListOf<String>()
            if (subcycleType != null) {
                parts += "[subcycle=${subcycleType.name}]"
            }
            val validWeights = horizonWeights?.takeIf { it.isValid }
            if (validWeights != null) {
                parts += "[weights=${validWeights.ratioString}]"
            }
            if (stripped.isNotEmpty()) {
                parts += stripped
            }
            return parts.joinToString(" ")
        }

        /**
         * Parses leading `[subcycle=...]` and `[weights=...]` headers in any order.
         * Returns `(subcycleType, horizonWeights, cleanGoal)`.
         */
        fun parseCycleMetadata(rawGoal: String): Triple<WeightSubcycleType?, WeeklyBodyWeightWeights?, String> {
            var remaining = rawGoal
            var subcycle: WeightSubcycleType? = null
            var weights: WeeklyBodyWeightWeights? = null

            while (true) {
                val subMatch = SUBCYCLE_METADATA_REGEX.find(remaining)
                if (subMatch != null) {
                    if (subcycle == null) {
                        subcycle = WeightSubcycleType.fromToken(subMatch.groupValues[1])
                    }
                    remaining = remaining.substring(subMatch.range.last + 1)
                    continue
                }
                val weightsMatch = WEIGHTS_METADATA_REGEX.find(remaining)
                if (weightsMatch != null) {
                    if (weights == null) {
                        weights = WeeklyBodyWeightWeights.parseOrNull(weightsMatch.groupValues[1])
                    }
                    remaining = remaining.substring(weightsMatch.range.last + 1)
                    continue
                }
                break
            }

            val stripped = if (remaining === rawGoal) rawGoal else remaining.trim()
            return Triple(subcycle, weights, stripped)
        }

        fun encodeSubcycleMetadata(rawGoal: String, subcycleType: WeightSubcycleType?): String {
            val existingWeights = parseCycleMetadata(rawGoal).second
            return encodeCycleMetadata(rawGoal, subcycleType, existingWeights)
        }

        fun parseSubcycleMetadata(rawGoal: String): Pair<WeightSubcycleType?, String> {
            val (subcycle, _, clean) = parseCycleMetadata(rawGoal)
            return Pair(subcycle, clean)
        }
    }
}
