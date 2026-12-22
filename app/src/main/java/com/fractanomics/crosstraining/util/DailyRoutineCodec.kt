package com.fractanomics.crosstraining.util

import com.fractanomics.crosstraining.data.analytics.PeakRelativeStrength
import com.fractanomics.crosstraining.data.analytics.RelativeStrengthAnalytics
import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.BlockWithSets
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseSetSetup
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.data.model.RepMax
import com.fractanomics.crosstraining.data.model.Routine
import com.fractanomics.crosstraining.data.model.RoutineBlock
import com.fractanomics.crosstraining.data.model.RoutineWithBlocks
import com.fractanomics.crosstraining.data.model.Session
import com.fractanomics.crosstraining.data.model.SessionBlock
import com.fractanomics.crosstraining.data.model.SessionWithBlocks
import com.fractanomics.crosstraining.data.model.WeightEntry
import com.fractanomics.crosstraining.ui.BlockPerformance
import com.fractanomics.crosstraining.ui.DayPerformance
import com.fractanomics.crosstraining.ui.byDay
import com.fractanomics.crosstraining.ui.draft.ActiveWorkoutDraftCodec
import com.fractanomics.crosstraining.ui.formatShort
import com.fractanomics.crosstraining.ui.trimmed
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.util.Base64
import java.util.NavigableMap

/**
 * Persisted `Routine.defaultFormat` discriminator identifying a composite Daily Routine
 * (`SPEC-025`) composed of ordered [AvailableBlock] references and standalone [Exercise] items.
 */
const val DAILY_ROUTINE_FORMAT = "DAILY_ROUTINE"
const val DAILY_ROUTINE_BLOCK_ITEM_FORMAT = "DR_BLOCK"
const val DAILY_ROUTINE_EXERCISE_ITEM_FORMAT = "DR_EXERCISE"
const val STANDALONE_EXERCISE_SESSION_FORMAT = "STANDALONE_EXERCISE"

enum class DailyRoutineItemType {
    BLOCK,
    EXERCISE
}

enum class ConstituentTrendDirection {
    UP,
    FLAT,
    DOWN,
    NONE
}

/**
 * Per-set incremental EMOM ("Wave Timer") schedule attached to a [DailyRoutineItem] or
 * [DailyRoutineAlternative]. Each value is a round duration in seconds (work included).
 */
data class DailyRoutineTimerSpec(
    val waveIntervalSeconds: List<Int>
) {
    companion object {
        val DEFAULT_WAVE: List<Int> = listOf(150, 180, 180, 180, 210, 210, 210, 240, 240, 240)
        val LEGACY_DEFAULT_WAVE_V1: List<Int> = listOf(150, 180, 180, 180, 210, 210, 210, 210, 240, 240)
        const val MIN_SECONDS: Int = 30
        const val MAX_SECONDS: Int = 600
        const val STEP_SECONDS: Int = 15

        /** Resizes [list] to [count] sets by repeating the last value or truncating extra entries. */
        fun resize(list: List<Int>, count: Int): List<Int> {
            val safeCount = count.coerceAtLeast(1)
            val source = if (list.isNotEmpty()) list else DEFAULT_WAVE
            return List(safeCount) { idx ->
                source[idx.coerceAtMost(source.lastIndex)]
            }
        }

        /**
         * Migrates a wave schedule that exactly matches [LEGACY_DEFAULT_WAVE_V1] (resized to its
         * length) to the corrected 3-per-step [DEFAULT_WAVE]. Only applies when length >= 8, since
         * shorter prefixes are identical between V1 and V2. Returns `null` when unchanged.
         */
        fun migrateLegacyDefaultV1OrNull(intervals: List<Int>): List<Int>? {
            val size = intervals.size
            if (size < 8) return null
            return if (intervals == resize(LEGACY_DEFAULT_WAVE_V1, size)) {
                resize(DEFAULT_WAVE, size)
            } else {
                null
            }
        }

        fun defaultFor(setCount: Int): DailyRoutineTimerSpec =
            DailyRoutineTimerSpec(waveIntervalSeconds = resize(DEFAULT_WAVE, setCount))

        fun formatSecondsMmSs(seconds: Int): String {
            val safe = seconds.coerceAtLeast(0)
            return "${safe / 60}:${(safe % 60).toString().padStart(2, '0')}"
        }
    }

    /** Returns the interval for a 1-based round, repeating the final entry on overflow. */
    fun intervalForRound(round1Based: Int): Int {
        if (waveIntervalSeconds.isEmpty()) return 180
        val idx = (round1Based - 1).coerceIn(0, waveIntervalSeconds.lastIndex)
        return waveIntervalSeconds[idx]
    }

    fun resizedTo(setCount: Int): DailyRoutineTimerSpec =
        DailyRoutineTimerSpec(waveIntervalSeconds = resize(waveIntervalSeconds, setCount))

    fun isValid(): Boolean =
        waveIntervalSeconds.isNotEmpty() &&
            waveIntervalSeconds.all { it in MIN_SECONDS..MAX_SECONDS }

    fun formatCompactSummary(): String {
        if (waveIntervalSeconds.isEmpty()) return ""
        val first = formatSecondsMmSs(waveIntervalSeconds.first())
        val last = formatSecondsMmSs(waveIntervalSeconds.last())
        val total = formatSecondsMmSs(waveIntervalSeconds.sum())
        val range = if (first == last) first else "$first → $last"
        return "${waveIntervalSeconds.size} sets • $range • Total $total"
    }
}

/**
 * One configured alternative option (1-level flat, cross-type supported) attached to a
 * [DailyRoutineItem] slot inside a [DailyRoutine].
 */
sealed class DailyRoutineAlternative {
    abstract val itemType: DailyRoutineItemType
    abstract val timerSpec: DailyRoutineTimerSpec?

    data class BlockRef(
        val blockId: Long,
        val blockTitle: String,
        val resolvedBlock: AvailableBlock? = null,
        val targetSetsCount: Int? = null,
        val exerciseTargets: Map<Long, RoutineExerciseTargetSpec> = emptyMap(),
        val exerciseTargetsByName: Map<String, RoutineExerciseTargetSpec> = emptyMap(),
        override val timerSpec: DailyRoutineTimerSpec? = null
    ) : DailyRoutineAlternative() {
        override val itemType: DailyRoutineItemType = DailyRoutineItemType.BLOCK

        val hasConfiguredTargets: Boolean
            get() = targetSetsCount != null &&
                (exerciseTargets.isNotEmpty() || exerciseTargetsByName.isNotEmpty())
    }

    data class StandaloneExercise(
        val exerciseId: Long,
        val exerciseName: String,
        val note: String = "",
        val defaultTrackedPrs: List<TrackedPrSlot> = emptyList(),
        val resolvedExercise: Exercise? = null,
        val targetSetsCount: Int? = null,
        val targetSpec: RoutineExerciseTargetSpec? = null,
        override val timerSpec: DailyRoutineTimerSpec? = null,
        val setSetup: ExerciseSetSetup? = null
    ) : DailyRoutineAlternative() {
        override val itemType: DailyRoutineItemType = DailyRoutineItemType.EXERCISE

        val hasConfiguredTarget: Boolean
            get() = targetSetsCount != null && targetSpec != null

        val hasAdvancedSetSetup: Boolean
            get() = setSetup?.isAdvanced() == true
    }
}

sealed class DailyRoutineItem {
    abstract val itemType: DailyRoutineItemType
    abstract val alternatives: List<DailyRoutineAlternative>
    abstract val timerSpec: DailyRoutineTimerSpec?

    data class BlockRef(
        val blockId: Long,
        val blockTitle: String,
        val resolvedBlock: AvailableBlock? = null,
        val targetSetsCount: Int? = null,
        val exerciseTargets: Map<Long, RoutineExerciseTargetSpec> = emptyMap(),
        val exerciseTargetsByName: Map<String, RoutineExerciseTargetSpec> = emptyMap(),
        override val alternatives: List<DailyRoutineAlternative> = emptyList(),
        override val timerSpec: DailyRoutineTimerSpec? = null
    ) : DailyRoutineItem() {
        override val itemType: DailyRoutineItemType = DailyRoutineItemType.BLOCK

        val hasConfiguredTargets: Boolean
            get() = targetSetsCount != null &&
                (exerciseTargets.isNotEmpty() || exerciseTargetsByName.isNotEmpty())
    }

    data class StandaloneExercise(
        val exerciseId: Long,
        val exerciseName: String,
        val note: String = "",
        val defaultTrackedPrs: List<TrackedPrSlot> = emptyList(),
        val resolvedExercise: Exercise? = null,
        val targetSetsCount: Int? = null,
        val targetSpec: RoutineExerciseTargetSpec? = null,
        override val alternatives: List<DailyRoutineAlternative> = emptyList(),
        override val timerSpec: DailyRoutineTimerSpec? = null,
        val setSetup: ExerciseSetSetup? = null
    ) : DailyRoutineItem() {
        override val itemType: DailyRoutineItemType = DailyRoutineItemType.EXERCISE

        val hasConfiguredTarget: Boolean
            get() = targetSetsCount != null && targetSpec != null

        val hasAdvancedSetSetup: Boolean
            get() = setSetup?.isAdvanced() == true
    }
}

data class DailyRoutine(
    val id: Long,
    val title: String,
    val notes: String,
    val items: List<DailyRoutineItem>,
    val missingBlockCount: Int = 0,
    val rawRoutine: RoutineWithBlocks? = null
) {
    val blockCount: Int
        get() = items.count { it is DailyRoutineItem.BlockRef }

    val exerciseCount: Int
        get() = items.count { it is DailyRoutineItem.StandaloneExercise }

    val totalTrackedPrCount: Int
        get() {
            val allSlots = items.flatMap { item ->
                val primarySlots = when (item) {
                    is DailyRoutineItem.BlockRef -> item.resolvedBlock?.trackedPrs.orEmpty()
                    is DailyRoutineItem.StandaloneExercise -> item.defaultTrackedPrs
                }
                val altSlots = item.alternatives.flatMap { alt ->
                    when (alt) {
                        is DailyRoutineAlternative.BlockRef -> alt.resolvedBlock?.trackedPrs.orEmpty()
                        is DailyRoutineAlternative.StandaloneExercise -> alt.defaultTrackedPrs
                    }
                }
                primarySlots + altSlots
            }
            return AvailableBlockCodec.normalizeTrackedPrSlots(allSlots).size
        }
}

data class LastExerciseSessionSummary(
    val dateIso: String,
    val dateFormatted: String,
    val weights: List<Double?>,
    val topWeight: Double?,
    val averageWeight: Double?,
    val setWeightsSummary: String,
    val reps: List<Int> = emptyList(),
    val metricValues: List<Double?> = emptyList(),
    val groupIndices: List<Int?> = emptyList(),
    val loggedMetric: ExerciseTargetMetric? = null
)

data class ConstituentProgressSummary(
    val itemType: DailyRoutineItemType,
    val key: String,
    val title: String,
    val subtitle: String,
    val allTimeTop: Double?,
    val lastTop: Double?,
    val lastTopDateFormatted: String?,
    val lastAverage: Double?,
    val lastVolume: Double?,
    val topDelta: Double?,
    val trendDirection: ConstituentTrendDirection,
    val lastSetsSummary: String,
    val bestPrBadges: List<String>,
    val unit: String = "kg",
    val trackedPrSlots: List<TrackedPrSlot> = emptyList(),
    val performances: List<BlockPerformance> = emptyList(),
    val dayPerformances: List<DayPerformance> = emptyList(),
    val isWeightedMetric: Boolean = false,
    val allTimeTopPercentBw: Double? = null,
    val allTimeTopPercentBwEstimated: Boolean = false,
    val peakTopPercentBw: PeakRelativeStrength? = null,
    val lastTopPercentBw: Double? = null,
    val lastTopPercentBwEstimated: Boolean = false,
    val topPercentBwDelta: Double? = null,
    val blockExercises: List<AvailableBlockExercise> = emptyList(),
    val alternativeSummaries: List<ConstituentProgressSummary> = emptyList()
)

data class DecodedDrItemHeader(
    val itemType: DailyRoutineItemType,
    val refId: Long,
    val refName: String
)

data class DecodedRawAlternativeExerciseTarget(
    val exerciseId: Long,
    val exerciseName: String,
    val spec: RoutineExerciseTargetSpec
)

data class DecodedRawDrAlternative(
    val itemType: DailyRoutineItemType,
    val refId: Long,
    val refName: String,
    val note: String = "",
    val defaultTrackedPrs: List<TrackedPrSlot> = emptyList(),
    val targetSetsCount: Int? = null,
    val targetSpec: RoutineExerciseTargetSpec? = null,
    val exerciseTargets: List<DecodedRawAlternativeExerciseTarget> = emptyList(),
    val timerSpec: DailyRoutineTimerSpec? = null,
    val setSetup: ExerciseSetSetup? = null
)

data class EffectiveAlternativeTarget(
    val setsCount: Int?,
    val targetSpec: RoutineExerciseTargetSpec?,
    val isInherited: Boolean
)

data class EffectiveAlternativeSetSetup(
    val setSetup: ExerciseSetSetup?,
    val isInherited: Boolean
)

data class HydratedRoutineSlotMatch(
    val slotIndex: Int,
    val item: DailyRoutineItem,
    val activeSwapOptionKey: String?
)

/**
 * Pure deterministic codec, pre-fill resolver, structural diff checker, and progress aggregator
 * for composite Daily Routines (`SPEC-025`).
 */
object DailyRoutineCodec {

    private val DR_ITEM_REGEX = Regex("""\[dr_item=([^\]]*)]""", RegexOption.IGNORE_CASE)
    private val DR_ALTS_REGEX = Regex("""\[dr_alts=([^\]]*)]""", RegexOption.IGNORE_CASE)
    private val DR_TIMER_REGEX = Regex("""\[dr_timer=([^\]]*)]""", RegexOption.IGNORE_CASE)

    fun isDailyRoutine(routine: Routine): Boolean =
        routine.defaultFormat.equals(DAILY_ROUTINE_FORMAT, ignoreCase = true)

    fun isDailyRoutine(rwb: RoutineWithBlocks): Boolean =
        isDailyRoutine(rwb.routine)

    /**
     * Namespace-isolated natural key preventing Daily Routines (`dr:`) and Available Blocks (`ab:`)
     * with identical names from colliding or overwriting one another in Room or Cloud Sync.
     */
    fun routineNaturalKey(name: String, defaultFormat: String?): String {
        val prefix = if (defaultFormat.equals(DAILY_ROUTINE_FORMAT, ignoreCase = true)) "dr" else "ab"
        return "$prefix:${name.trim().lowercase()}"
    }

    fun routineNaturalKey(routine: Routine): String =
        routineNaturalKey(routine.name, routine.defaultFormat)

    fun routineNaturalKey(rwb: RoutineWithBlocks): String =
        routineNaturalKey(rwb.routine)

    fun slotOptionIdentityKey(
        itemType: DailyRoutineItemType,
        id: Long,
        titleOrName: String
    ): String {
        val prefix = if (itemType == DailyRoutineItemType.BLOCK) "B" else "E"
        val lower = titleOrName.trim().lowercase()
        return when {
            lower.isNotEmpty() -> "$prefix:name:$lower"
            id > 0L -> "$prefix:id:$id"
            else -> "$prefix:empty"
        }
    }

    fun primaryIdentityKey(item: DailyRoutineItem): String = when (item) {
        is DailyRoutineItem.BlockRef -> slotOptionIdentityKey(
            DailyRoutineItemType.BLOCK,
            item.blockId.takeIf { it > 0L } ?: item.resolvedBlock?.id ?: 0L,
            item.blockTitle.ifBlank { item.resolvedBlock?.title.orEmpty() }
        )
        is DailyRoutineItem.StandaloneExercise -> slotOptionIdentityKey(
            DailyRoutineItemType.EXERCISE,
            item.exerciseId.takeIf { it > 0L } ?: item.resolvedExercise?.id ?: 0L,
            item.exerciseName.ifBlank { item.resolvedExercise?.name.orEmpty() }
        )
    }

    fun alternativeIdentityKey(alt: DailyRoutineAlternative): String = when (alt) {
        is DailyRoutineAlternative.BlockRef -> slotOptionIdentityKey(
            DailyRoutineItemType.BLOCK,
            alt.blockId.takeIf { it > 0L } ?: alt.resolvedBlock?.id ?: 0L,
            alt.blockTitle.ifBlank { alt.resolvedBlock?.title.orEmpty() }
        )
        is DailyRoutineAlternative.StandaloneExercise -> slotOptionIdentityKey(
            DailyRoutineItemType.EXERCISE,
            alt.exerciseId.takeIf { it > 0L } ?: alt.resolvedExercise?.id ?: 0L,
            alt.exerciseName.ifBlank { alt.resolvedExercise?.name.orEmpty() }
        )
    }

    private fun sameSlotOption(
        typeA: DailyRoutineItemType,
        idA: Long,
        nameA: String,
        typeB: DailyRoutineItemType,
        idB: Long,
        nameB: String
    ): Boolean {
        if (typeA != typeB) return false
        val cleanA = nameA.trim()
        val cleanB = nameB.trim()
        if (cleanA.isNotEmpty() && cleanB.isNotEmpty()) {
            return cleanA.equals(cleanB, ignoreCase = true)
        }
        return idA > 0L && idB > 0L && idA == idB
    }

    fun deduplicateAlternatives(
        primary: DailyRoutineItem,
        alternatives: List<DailyRoutineAlternative>
    ): List<DailyRoutineAlternative> {
        if (alternatives.isEmpty()) return emptyList()
        val pType = primary.itemType
        val pId = when (primary) {
            is DailyRoutineItem.BlockRef -> primary.blockId.takeIf { it > 0L } ?: primary.resolvedBlock?.id ?: 0L
            is DailyRoutineItem.StandaloneExercise -> primary.exerciseId.takeIf { it > 0L } ?: primary.resolvedExercise?.id ?: 0L
        }
        val pName = when (primary) {
            is DailyRoutineItem.BlockRef -> primary.blockTitle.ifBlank { primary.resolvedBlock?.title.orEmpty() }
            is DailyRoutineItem.StandaloneExercise -> primary.exerciseName.ifBlank { primary.resolvedExercise?.name.orEmpty() }
        }
        val kept = mutableListOf<DailyRoutineAlternative>()
        alternatives.forEach { alt ->
            val aId = when (alt) {
                is DailyRoutineAlternative.BlockRef -> alt.blockId.takeIf { it > 0L } ?: alt.resolvedBlock?.id ?: 0L
                is DailyRoutineAlternative.StandaloneExercise -> alt.exerciseId.takeIf { it > 0L } ?: alt.resolvedExercise?.id ?: 0L
            }
            val aName = when (alt) {
                is DailyRoutineAlternative.BlockRef -> alt.blockTitle.ifBlank { alt.resolvedBlock?.title.orEmpty() }
                is DailyRoutineAlternative.StandaloneExercise -> alt.exerciseName.ifBlank { alt.resolvedExercise?.name.orEmpty() }
            }
            if (sameSlotOption(pType, pId, pName, alt.itemType, aId, aName)) return@forEach
            val alreadyKept = kept.any { prev ->
                val prevId = when (prev) {
                    is DailyRoutineAlternative.BlockRef -> prev.blockId.takeIf { it > 0L } ?: prev.resolvedBlock?.id ?: 0L
                    is DailyRoutineAlternative.StandaloneExercise -> prev.exerciseId.takeIf { it > 0L } ?: prev.resolvedExercise?.id ?: 0L
                }
                val prevName = when (prev) {
                    is DailyRoutineAlternative.BlockRef -> prev.blockTitle.ifBlank { prev.resolvedBlock?.title.orEmpty() }
                    is DailyRoutineAlternative.StandaloneExercise -> prev.exerciseName.ifBlank { prev.resolvedExercise?.name.orEmpty() }
                }
                sameSlotOption(prev.itemType, prevId, prevName, alt.itemType, aId, aName)
            }
            if (!alreadyKept) {
                kept += alt
            }
        }
        return kept
    }

    fun DailyRoutineItem.toAlternative(): DailyRoutineAlternative = when (this) {
        is DailyRoutineItem.BlockRef -> DailyRoutineAlternative.BlockRef(
            blockId = blockId,
            blockTitle = blockTitle,
            resolvedBlock = resolvedBlock,
            targetSetsCount = targetSetsCount,
            exerciseTargets = exerciseTargets,
            exerciseTargetsByName = exerciseTargetsByName,
            timerSpec = timerSpec
        )
        is DailyRoutineItem.StandaloneExercise -> DailyRoutineAlternative.StandaloneExercise(
            exerciseId = exerciseId,
            exerciseName = exerciseName,
            note = note,
            defaultTrackedPrs = defaultTrackedPrs,
            resolvedExercise = resolvedExercise,
            targetSetsCount = targetSetsCount,
            targetSpec = targetSpec,
            timerSpec = timerSpec,
            setSetup = setSetup
        )
    }

    fun DailyRoutineAlternative.toPrimaryItem(
        alternatives: List<DailyRoutineAlternative> = emptyList()
    ): DailyRoutineItem = when (this) {
        is DailyRoutineAlternative.BlockRef -> DailyRoutineItem.BlockRef(
            blockId = blockId,
            blockTitle = blockTitle,
            resolvedBlock = resolvedBlock,
            targetSetsCount = targetSetsCount,
            exerciseTargets = exerciseTargets,
            exerciseTargetsByName = exerciseTargetsByName,
            alternatives = alternatives,
            timerSpec = timerSpec
        )
        is DailyRoutineAlternative.StandaloneExercise -> DailyRoutineItem.StandaloneExercise(
            exerciseId = exerciseId,
            exerciseName = exerciseName,
            note = note,
            defaultTrackedPrs = defaultTrackedPrs,
            resolvedExercise = resolvedExercise,
            targetSetsCount = targetSetsCount,
            targetSpec = targetSpec,
            alternatives = alternatives,
            timerSpec = timerSpec,
            setSetup = setSetup
        )
    }

    /**
     * Resolves the effective targets for a standalone exercise alternative. When the alternative
     * has no explicit targets, it inherits the primary's targets ONLY when both primary and
     * alternative are standalone exercises with compatible target metrics.
     */
    fun resolveEffectiveExerciseAlternativeTarget(
        primary: DailyRoutineItem,
        alt: DailyRoutineAlternative.StandaloneExercise
    ): EffectiveAlternativeTarget {
        if (alt.hasConfiguredTarget && alt.targetSpec != null) {
            return EffectiveAlternativeTarget(
                setsCount = alt.targetSetsCount,
                targetSpec = alt.targetSpec,
                isInherited = false
            )
        }
        if (primary is DailyRoutineItem.StandaloneExercise && primary.hasConfiguredTarget && primary.targetSpec != null) {
            val altMetric = alt.resolvedExercise?.let { ExerciseTargetMetric.fromLibraryMetricType(it.metricType) }
            val compatible = altMetric == null || altMetric == primary.targetSpec.metric
            if (compatible) {
                return EffectiveAlternativeTarget(
                    setsCount = primary.targetSetsCount,
                    targetSpec = primary.targetSpec,
                    isInherited = true
                )
            }
        }
        return EffectiveAlternativeTarget(setsCount = null, targetSpec = null, isInherited = false)
    }

    /**
     * Resolves the effective [ExerciseSetSetup] for a standalone exercise alternative.
     * `alt.setSetup == null` means Inherited from the primary standalone exercise; non-null means Custom override.
     */
    fun resolveEffectiveExerciseAlternativeSetSetup(
        primary: DailyRoutineItem,
        alt: DailyRoutineAlternative.StandaloneExercise
    ): EffectiveAlternativeSetSetup {
        if (alt.setSetup != null) {
            return EffectiveAlternativeSetSetup(setSetup = alt.setSetup, isInherited = false)
        }
        if (primary is DailyRoutineItem.StandaloneExercise && primary.setSetup != null) {
            return EffectiveAlternativeSetSetup(setSetup = primary.setSetup, isInherited = true)
        }
        return EffectiveAlternativeSetSetup(setSetup = null, isInherited = false)
    }

    /**
     * Promotes `primary.alternatives[altIndex]` to become the slot's Primary item while rotating
     * the former primary into `alternatives` at `altIndex`. Any inherited primary targets or
     * set setup on a standalone exercise alternative are materialized so prescriptions are preserved.
     */
    fun promoteAlternativeToPrimary(
        primary: DailyRoutineItem,
        altIndex: Int
    ): DailyRoutineItem {
        if (altIndex !in primary.alternatives.indices) return primary
        val chosen = primary.alternatives[altIndex]
        val materializedChosen = when (chosen) {
            is DailyRoutineAlternative.BlockRef -> chosen
            is DailyRoutineAlternative.StandaloneExercise -> {
                val effective = resolveEffectiveExerciseAlternativeTarget(primary, chosen)
                val effectiveSetup = resolveEffectiveExerciseAlternativeSetSetup(primary, chosen)
                val withTarget = if (!chosen.hasConfiguredTarget && effective.isInherited && effective.setsCount != null && effective.targetSpec != null) {
                    chosen.copy(
                        targetSetsCount = effective.setsCount,
                        targetSpec = effective.targetSpec
                    )
                } else {
                    chosen
                }
                if (withTarget.setSetup == null && effectiveSetup.isInherited && effectiveSetup.setSetup != null) {
                    withTarget.copy(setSetup = effectiveSetup.setSetup)
                } else {
                    withTarget
                }
            }
        }
        val outgoingAsAlt = primary.toAlternative()
        val updatedAlts = primary.alternatives.toMutableList().apply {
            set(altIndex, outgoingAsAlt)
        }
        val rawNewPrimary = materializedChosen.toPrimaryItem(alternatives = updatedAlts)
        val dedupedAlts = deduplicateAlternatives(rawNewPrimary, updatedAlts)
        return when (rawNewPrimary) {
            is DailyRoutineItem.BlockRef -> rawNewPrimary.copy(alternatives = dedupedAlts)
            is DailyRoutineItem.StandaloneExercise -> rawNewPrimary.copy(alternatives = dedupedAlts)
        }
    }

    fun encodeBlockItemHeader(blockId: Long, blockTitle: String): String {
        val encoded = URLEncoder.encode(blockTitle.trim(), StandardCharsets.UTF_8.name())
        return "[dr_item=BLOCK:id=${blockId.coerceAtLeast(0L)}:title=$encoded]"
    }

    fun encodeExerciseItemHeader(exerciseId: Long, exerciseName: String): String {
        val encoded = URLEncoder.encode(exerciseName.trim(), StandardCharsets.UTF_8.name())
        return "[dr_item=EXERCISE:id=${exerciseId.coerceAtLeast(0L)}:name=$encoded]"
    }

    fun decodeItemHeader(notes: String?): DecodedDrItemHeader? {
        if (notes.isNullOrBlank()) return null
        val match = DR_ITEM_REGEX.find(notes) ?: return null
        val payload = match.groupValues.getOrNull(1).orEmpty().trim()
        if (payload.isEmpty()) return null
        val parts = payload.split(":")
        val typeToken = parts.firstOrNull()?.trim()?.uppercase() ?: return null
        val itemType = when (typeToken) {
            "BLOCK" -> DailyRoutineItemType.BLOCK
            "EXERCISE" -> DailyRoutineItemType.EXERCISE
            else -> return null
        }
        var refId = 0L
        var rawName = ""
        parts.drop(1).forEach { part ->
            val eqIdx = part.indexOf('=')
            if (eqIdx <= 0) return@forEach
            val key = part.substring(0, eqIdx).trim().lowercase()
            val value = part.substring(eqIdx + 1).trim()
            when (key) {
                "id" -> refId = value.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                "title", "name" -> {
                    rawName = runCatching {
                        URLDecoder.decode(value, StandardCharsets.UTF_8.name())
                    }.getOrDefault(value).trim()
                }
            }
        }
        return DecodedDrItemHeader(
            itemType = itemType,
            refId = refId,
            refName = rawName
        )
    }

    /**
     * Serializes a [DailyRoutineTimerSpec] into `[dr_timer=wave:150.180.…]`.
     * Returns `""` when [timerSpec] is null or invalid.
     */
    fun encodeTimerHeader(timerSpec: DailyRoutineTimerSpec?): String {
        if (timerSpec == null || !timerSpec.isValid()) return ""
        return "[dr_timer=wave:${timerSpec.waveIntervalSeconds.joinToString(".")}]"
    }

    /**
     * Parses `[dr_timer=wave:150.180.…]` from [notes]. Returns `null` on missing, malformed,
     * or out-of-range values so older/corrupt notes safely fall back to flat E3MOM.
     */
    fun decodeTimerHeader(notes: String?): DailyRoutineTimerSpec? {
        if (notes.isNullOrBlank()) return null
        val match = DR_TIMER_REGEX.find(notes) ?: return null
        val payload = match.groupValues.getOrNull(1).orEmpty().trim()
        if (!payload.startsWith("wave:", ignoreCase = true)) return null
        val rawList = payload.substringAfter(":").trim()
        if (rawList.isEmpty()) return null
        val values = rawList.split('.').map { token ->
            token.trim().toIntOrNull() ?: return null
        }
        val spec = DailyRoutineTimerSpec(values)
        return spec.takeIf { it.isValid() }
    }

    /**
     * Rewrites legacy 4×210s default wave schedules inside `[dr_timer=wave:...]` headers and
     * `tm` arrays of `[dr_alts=...]` payloads to the corrected 3-per-step default. Preserves all
     * other headers, text, and unknown JSON keys verbatim. Returns `null` when nothing changed.
     */
    fun migrateLegacyWaveDefaultInNotes(notes: String?): String? {
        if (notes.isNullOrBlank()) return null
        var changed = false

        val afterTimer = DR_TIMER_REGEX.replace(notes) { match ->
            val payload = match.groupValues.getOrNull(1).orEmpty().trim()
            if (!payload.startsWith("wave:", ignoreCase = true)) return@replace match.value
            val rawList = payload.substringAfter(":").trim()
            if (rawList.isEmpty()) return@replace match.value
            val values = rawList.split('.').map { token ->
                token.trim().toIntOrNull() ?: return@replace match.value
            }
            val migrated = DailyRoutineTimerSpec.migrateLegacyDefaultV1OrNull(values)
                ?: return@replace match.value
            changed = true
            encodeTimerHeader(DailyRoutineTimerSpec(migrated))
        }

        val afterAlts = DR_ALTS_REGEX.replace(afterTimer) { match ->
            val rawToken = match.groupValues.getOrNull(1).orEmpty()
                .filterNot { it.isWhitespace() }
                .replace('+', '-')
                .replace('/', '_')
                .trimEnd('=')
            if (rawToken.isEmpty()) return@replace match.value
            runCatching {
                val json = String(Base64.getUrlDecoder().decode(rawToken), StandardCharsets.UTF_8)
                val parsed = ActiveWorkoutDraftCodec.parseJsonRoot(json) as? List<*>
                    ?: return@runCatching match.value
                var altsChanged = false
                val updatedEntries = parsed.map { entry ->
                    val map = entry as? Map<*, *> ?: return@map entry
                    val rawTm = map["tm"] as? List<*> ?: return@map entry
                    val ints = ArrayList<Int>(rawTm.size)
                    for (el in rawTm) {
                        val intVal = when (el) {
                            is Long -> if (el in Int.MIN_VALUE..Int.MAX_VALUE) el.toInt() else return@map entry
                            is Int -> el
                            is Double -> if (el.isFinite() && el == el.toInt().toDouble()) el.toInt() else return@map entry
                            else -> return@map entry
                        }
                        ints.add(intVal)
                    }
                    val migratedTm = DailyRoutineTimerSpec.migrateLegacyDefaultV1OrNull(ints)
                        ?: return@map entry
                    altsChanged = true
                    LinkedHashMap<Any?, Any?>(map).apply { put("tm", migratedTm) }
                }
                if (!altsChanged) return@runCatching match.value
                changed = true
                val sb = StringBuilder(json.length + 16)
                writeJsonValue(sb, updatedEntries)
                val b64 = Base64.getUrlEncoder().withoutPadding().encodeToString(
                    sb.toString().toByteArray(StandardCharsets.UTF_8)
                )
                "[dr_alts=$b64]"
            }.getOrDefault(match.value)
        }

        return if (changed) afterAlts else null
    }

    private fun writeJsonValue(sb: StringBuilder, value: Any?) {
        when (value) {
            null -> sb.append("null")
            is Boolean -> sb.append(value)
            is Double -> sb.append(if (value.isFinite()) value.toString() else "null")
            is Float -> sb.append(if (value.isFinite()) value.toString() else "null")
            is Number -> sb.append(value.toString())
            is String -> ActiveWorkoutDraftCodec.writeString(sb, value)
            is List<*> -> {
                sb.append('[')
                value.forEachIndexed { idx, el ->
                    if (idx > 0) sb.append(',')
                    writeJsonValue(sb, el)
                }
                sb.append(']')
            }
            is Map<*, *> -> {
                sb.append('{')
                var first = true
                value.forEach { (k, v) ->
                    if (k is String) {
                        if (!first) sb.append(',')
                        first = false
                        ActiveWorkoutDraftCodec.writeString(sb, k)
                        sb.append(':')
                        writeJsonValue(sb, v)
                    }
                }
                sb.append('}')
            }
            else -> ActiveWorkoutDraftCodec.writeString(sb, value.toString())
        }
    }

    /**
     * Serializes [alternatives] into a single `[dr_alts=<base64url-json>]` header line shared
     * byte-for-byte with `mcp-server`. Returns `""` when [alternatives] is empty.
     */
    fun encodeAlternativesHeader(alternatives: List<DailyRoutineAlternative>): String {
        if (alternatives.isEmpty()) return ""
        val sb = StringBuilder(256)
        ActiveWorkoutDraftCodec.writeArray(sb, alternatives) { alt ->
            sb.append('{')
            when (alt) {
                is DailyRoutineAlternative.BlockRef -> {
                    val cleanTitle = alt.blockTitle.trim().ifEmpty { alt.resolvedBlock?.title ?: "Complex" }
                    val resolvedId = (alt.blockId.takeIf { it > 0L } ?: alt.resolvedBlock?.id ?: 0L).coerceAtLeast(0L)
                    ActiveWorkoutDraftCodec.writeKV(sb, "t", "B", first = true)
                    ActiveWorkoutDraftCodec.writeKVLong(sb, "id", resolvedId)
                    ActiveWorkoutDraftCodec.writeKV(sb, "n", cleanTitle)

                    if (alt.hasConfiguredTargets) {
                        val setsCount = (alt.targetSetsCount ?: 4).coerceAtLeast(1)
                        val blockExercises = alt.resolvedBlock?.exercises.orEmpty()
                        val pairs: List<Triple<Long, String, RoutineExerciseTargetSpec>> = if (blockExercises.isNotEmpty()) {
                            blockExercises.mapNotNull { abEx ->
                                val spec = alt.exerciseTargets[abEx.id]
                                    ?: alt.exerciseTargetsByName[abEx.name.trim().lowercase()]
                                spec?.let { Triple(abEx.id.coerceAtLeast(0L), abEx.name.trim(), it) }
                            }
                        } else if (alt.exerciseTargetsByName.isNotEmpty()) {
                            val singleId = alt.exerciseTargets.keys.singleOrNull()?.takeIf {
                                alt.exerciseTargetsByName.size == 1 && it > 0L
                            } ?: 0L
                            alt.exerciseTargetsByName.entries.map { (nameLower, spec) ->
                                Triple(singleId, nameLower.trim(), spec)
                            }
                        } else {
                            alt.exerciseTargets.entries.map { (exId, spec) ->
                                Triple(exId.coerceAtLeast(0L), "", spec)
                            }
                        }
                        if (pairs.isNotEmpty()) {
                            ActiveWorkoutDraftCodec.writeKVInt(sb, "sc", setsCount)
                            ActiveWorkoutDraftCodec.writeKVRaw(sb, "et") {
                                ActiveWorkoutDraftCodec.writeArray(sb, pairs) { (exId, exName, spec) ->
                                    sb.append('{')
                                    ActiveWorkoutDraftCodec.writeKVLong(sb, "id", exId, first = true)
                                    ActiveWorkoutDraftCodec.writeKV(sb, "n", exName)
                                    ActiveWorkoutDraftCodec.writeKV(sb, "s", RoutineTargetCodec.encodeTargetSlotToken(spec, setsCount))
                                    sb.append('}')
                                }
                            }
                        }
                    }
                    alt.timerSpec?.takeIf { it.isValid() }?.let { tm ->
                        ActiveWorkoutDraftCodec.writeKVRaw(sb, "tm") {
                            ActiveWorkoutDraftCodec.writeArray(sb, tm.waveIntervalSeconds) { sb.append(it) }
                        }
                    }
                }

                is DailyRoutineAlternative.StandaloneExercise -> {
                    val cleanName = alt.exerciseName.trim().ifEmpty { alt.resolvedExercise?.name ?: "Exercise" }
                    val resolvedId = (alt.exerciseId.takeIf { it > 0L } ?: alt.resolvedExercise?.id ?: 0L).coerceAtLeast(0L)
                    ActiveWorkoutDraftCodec.writeKV(sb, "t", "E", first = true)
                    ActiveWorkoutDraftCodec.writeKVLong(sb, "id", resolvedId)
                    ActiveWorkoutDraftCodec.writeKV(sb, "n", cleanName)
                    val cleanNote = RoutineTargetCodec.extractCleanNotes(alt.note)
                    if (cleanNote.isNotBlank()) {
                        ActiveWorkoutDraftCodec.writeKV(sb, "nt", cleanNote)
                    }
                    val prs = AvailableBlockCodec.normalizeTrackedPrSlots(alt.defaultTrackedPrs)
                    if (prs.isNotEmpty()) {
                        ActiveWorkoutDraftCodec.writeKVRaw(sb, "prs") {
                            ActiveWorkoutDraftCodec.writeArray(sb, prs) { slot ->
                                sb.append('{')
                                ActiveWorkoutDraftCodec.writeKVLong(sb, "id", slot.movementId.coerceAtLeast(0L), first = true)
                                ActiveWorkoutDraftCodec.writeKV(sb, "n", slot.movementName.trim())
                                ActiveWorkoutDraftCodec.writeKVInt(sb, "r", slot.rmReps.coerceIn(1, 20))
                                sb.append('}')
                            }
                        }
                    }
                    val spec = alt.targetSpec
                    if (alt.hasConfiguredTarget && spec != null) {
                        val setsCount = (alt.targetSetsCount ?: 4).coerceAtLeast(1)
                        ActiveWorkoutDraftCodec.writeKVInt(sb, "sc", setsCount)
                        ActiveWorkoutDraftCodec.writeKV(sb, "ts", RoutineTargetCodec.encodeTargetSlotToken(spec, setsCount))
                    }
                    alt.timerSpec?.takeIf { it.isValid() }?.let { tm ->
                        ActiveWorkoutDraftCodec.writeKVRaw(sb, "tm") {
                            ActiveWorkoutDraftCodec.writeArray(sb, tm.waveIntervalSeconds) { sb.append(it) }
                        }
                    }
                    alt.setSetup?.takeIf { it.sets.isNotEmpty() && it.isAdvanced() }?.let { ss ->
                        ActiveWorkoutDraftCodec.writeKVRaw(sb, "ss") {
                            SetSetupCodec.writeSetupJson(sb, ss)
                        }
                    }
                }
            }
            sb.append('}')
        }
        val b64 = Base64.getUrlEncoder().withoutPadding().encodeToString(
            sb.toString().toByteArray(StandardCharsets.UTF_8)
        )
        return "[dr_alts=$b64]"
    }

    /**
     * Decodes `[dr_alts=...]` metadata from [notes] without requiring resolved Room entities.
     */
    fun decodeRawAlternativesHeader(notes: String?): List<DecodedRawDrAlternative> {
        if (notes.isNullOrBlank()) return emptyList()
        val match = DR_ALTS_REGEX.find(notes) ?: return emptyList()
        val rawToken = match.groupValues.getOrNull(1).orEmpty()
            .filterNot { it.isWhitespace() }
            .replace('+', '-')
            .replace('/', '_')
            .trimEnd('=')
        if (rawToken.isEmpty()) return emptyList()
        return runCatching {
            val json = String(Base64.getUrlDecoder().decode(rawToken), StandardCharsets.UTF_8)
            val parsed = ActiveWorkoutDraftCodec.parseJsonRoot(json) as? List<*> ?: return emptyList()
            parsed.mapNotNull { entry ->
                val m = entry as? Map<*, *> ?: return@mapNotNull null
                val typeStr = (m["t"] as? String)?.trim()?.uppercase() ?: return@mapNotNull null
                val itemType = when (typeStr) {
                    "B", "BLOCK", "COMPLEX" -> DailyRoutineItemType.BLOCK
                    "E", "EXERCISE" -> DailyRoutineItemType.EXERCISE
                    else -> return@mapNotNull null
                }
                val refId = ((m["id"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L)
                val refName = (m["n"] as? String).orEmpty().trim()
                val rawSets = (m["sc"] as? Number)?.toInt()?.coerceAtLeast(1)
                // Strict parity with mcp-server `normalizeWaveTimerSeconds`: any non-numeric entry
                // rejects the whole wave (never silently shortens it), then range-validates 30..600s.
                val rawTm = (m["tm"] as? List<*>)
                    ?.takeIf { list -> list.isNotEmpty() && list.all { it is Number } }
                    ?.map { (it as Number).toInt() }
                    ?.let(::DailyRoutineTimerSpec)
                    ?.takeIf { it.isValid() }
                when (itemType) {
                    DailyRoutineItemType.BLOCK -> {
                        val rawEt = (m["et"] as? List<*>)?.mapNotNull { tRaw ->
                            val tm = tRaw as? Map<*, *> ?: return@mapNotNull null
                            val token = (tm["s"] as? String).orEmpty()
                            val spec = RoutineTargetCodec.decodeTargetSlotToken(token, rawSets ?: 4)
                                ?: return@mapNotNull null
                            DecodedRawAlternativeExerciseTarget(
                                exerciseId = ((tm["id"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
                                exerciseName = (tm["n"] as? String).orEmpty().trim(),
                                spec = spec
                            )
                        }.orEmpty()
                        DecodedRawDrAlternative(
                            itemType = DailyRoutineItemType.BLOCK,
                            refId = refId,
                            refName = refName,
                            targetSetsCount = if (rawSets != null && rawEt.isNotEmpty()) rawSets else null,
                            exerciseTargets = rawEt,
                            timerSpec = rawTm
                        )
                    }
                    DailyRoutineItemType.EXERCISE -> {
                        val note = RoutineTargetCodec.extractCleanNotes(m["nt"] as? String)
                        val prs = AvailableBlockCodec.normalizeTrackedPrSlots(
                            (m["prs"] as? List<*>)?.mapNotNull { prRaw ->
                                val pm = prRaw as? Map<*, *> ?: return@mapNotNull null
                                val mName = (pm["n"] as? String).orEmpty().trim()
                                val mId = ((pm["id"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L)
                                val rm = ((pm["r"] as? Number)?.toInt() ?: 1).coerceIn(1, 20)
                                if (mName.isEmpty() && mId <= 0L) return@mapNotNull null
                                TrackedPrSlot(movementId = mId, movementName = mName, rmReps = rm)
                            }.orEmpty()
                        )
                        val tsToken = (m["ts"] as? String).orEmpty()
                        val targetSpec = if (tsToken.isNotBlank()) {
                            RoutineTargetCodec.decodeTargetSlotToken(tsToken, rawSets ?: 4)
                        } else {
                            null
                        }
                        val setSetup = (m["ss"] as? Map<*, *>)?.let { SetSetupCodec.parseSetupFromMap(it) }
                        DecodedRawDrAlternative(
                            itemType = DailyRoutineItemType.EXERCISE,
                            refId = refId,
                            refName = refName,
                            note = note,
                            defaultTrackedPrs = prs,
                            targetSetsCount = if (targetSpec != null) (rawSets ?: 4) else null,
                            targetSpec = targetSpec,
                            timerSpec = rawTm,
                            setSetup = setSetup
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun resolveAlternativeFromRaw(
        raw: DecodedRawDrAlternative,
        blocksById: Map<Long, AvailableBlock>,
        blocksByLowerTitle: Map<String, AvailableBlock>,
        exercisesById: Map<Long, Exercise>,
        exercisesByLowerName: Map<String, Exercise>,
        onMissingBlock: () -> Unit
    ): DailyRoutineAlternative? {
        return when (raw.itemType) {
            DailyRoutineItemType.BLOCK -> {
                val matchedById = raw.refId.takeIf { it > 0L }?.let { blocksById[it] }
                val resolvedBlock = when {
                    matchedById != null && (raw.refName.isBlank() || matchedById.title.equals(raw.refName, ignoreCase = true)) ->
                        matchedById
                    raw.refName.isNotBlank() -> blocksByLowerTitle[raw.refName.lowercase()] ?: matchedById
                    else -> matchedById
                }
                if (resolvedBlock == null) {
                    onMissingBlock()
                    return null
                }
                val targetById = linkedMapOf<Long, RoutineExerciseTargetSpec>()
                val targetByName = linkedMapOf<String, RoutineExerciseTargetSpec>()
                if (raw.targetSetsCount != null && raw.exerciseTargets.isNotEmpty()) {
                    raw.exerciseTargets.forEachIndexed { idx, et ->
                        val abEx = et.exerciseName.takeIf { it.isNotBlank() }?.let { n ->
                            resolvedBlock.exercises.firstOrNull { it.name.equals(n, ignoreCase = true) }
                        } ?: et.exerciseId.takeIf { it > 0L }?.let { id ->
                            resolvedBlock.exercises.firstOrNull { it.id == id }
                        } ?: resolvedBlock.exercises.getOrNull(idx)
                        val finalId = abEx?.id ?: et.exerciseId
                        val finalName = (abEx?.name ?: et.exerciseName).trim().lowercase()
                        if (finalId > 0L) {
                            targetById[finalId] = et.spec
                        }
                        if (finalName.isNotEmpty()) {
                            targetByName[finalName] = et.spec
                        }
                    }
                }
                val hasTargets = targetById.isNotEmpty() || targetByName.isNotEmpty()
                DailyRoutineAlternative.BlockRef(
                    blockId = resolvedBlock.id,
                    blockTitle = resolvedBlock.title,
                    resolvedBlock = resolvedBlock,
                    targetSetsCount = if (hasTargets) (raw.targetSetsCount ?: 4).coerceAtLeast(1) else null,
                    exerciseTargets = targetById,
                    exerciseTargetsByName = targetByName,
                    timerSpec = raw.timerSpec
                )
            }

            DailyRoutineItemType.EXERCISE -> {
                val matchedById = raw.refId.takeIf { it > 0L }?.let { exercisesById[it] }
                val resolvedExercise = when {
                    matchedById != null && (raw.refName.isBlank() || matchedById.name.equals(raw.refName, ignoreCase = true)) ->
                        matchedById
                    raw.refName.isNotBlank() -> exercisesByLowerName[raw.refName.lowercase()] ?: matchedById
                    else -> matchedById
                }
                val finalExId = resolvedExercise?.id ?: raw.refId
                val finalExName = resolvedExercise?.name ?: raw.refName.ifBlank { "Exercise" }
                val resolvedPrs = AvailableBlockCodec.normalizeTrackedPrSlots(
                    raw.defaultTrackedPrs.map { slot ->
                        val exMatch = slot.movementId.takeIf { it > 0L }?.let { id ->
                            exercisesById[id]?.takeIf {
                                slot.movementName.isBlank() || it.name.equals(slot.movementName, ignoreCase = true)
                            }
                        } ?: slot.movementName.takeIf { it.isNotBlank() }?.let { n ->
                            exercisesByLowerName[n.trim().lowercase()]
                        }
                        if (exMatch != null) {
                            TrackedPrSlot(exMatch.id, exMatch.name, slot.rmReps)
                        } else {
                            slot
                        }
                    }
                )
                DailyRoutineAlternative.StandaloneExercise(
                    exerciseId = finalExId,
                    exerciseName = finalExName,
                    note = raw.note,
                    defaultTrackedPrs = resolvedPrs,
                    resolvedExercise = resolvedExercise,
                    targetSetsCount = if (raw.targetSpec != null) raw.targetSetsCount ?: 4 else null,
                    targetSpec = raw.targetSpec,
                    timerSpec = raw.timerSpec,
                    setSetup = raw.setSetup
                )
            }
        }
    }

    fun toRoutineWithBlocks(routine: DailyRoutine): RoutineWithBlocks {
        val cleanTitle = routine.title.trim().ifEmpty { "Daily Routine" }
        val cleanNotes = RoutineTargetCodec.extractCleanNotes(routine.notes)
        val firstExId = routine.items.firstNotNullOfOrNull { item ->
            when (item) {
                is DailyRoutineItem.StandaloneExercise -> item.exerciseId.takeIf { it > 0L }
                is DailyRoutineItem.BlockRef -> item.resolvedBlock?.exercises?.firstOrNull()?.id?.takeIf { it > 0L }
            }
        }
        val persistedRoutine = Routine(
            id = routine.id,
            name = cleanTitle,
            mainExerciseId = firstExId,
            description = cleanNotes,
            defaultFormat = DAILY_ROUTINE_FORMAT
        )
        val blocks = routine.items.mapIndexed { idx, item ->
            val dedupedAlts = deduplicateAlternatives(item, item.alternatives)
            val altsHeader = encodeAlternativesHeader(dedupedAlts)
            val timerHeader = encodeTimerHeader(item.timerSpec)
            when (item) {
                is DailyRoutineItem.BlockRef -> {
                    val cleanBlockTitle = item.blockTitle.trim().ifEmpty { item.resolvedBlock?.title ?: "Block" }
                    val resolvedId = item.blockId.takeIf { it > 0L } ?: item.resolvedBlock?.id ?: 0L
                    val defaultCsv = item.resolvedBlock?.exercises
                        ?.map { it.id }
                        ?.filter { it > 0L }
                        ?.distinct()
                        ?.joinToString(",")
                        .orEmpty()
                    val drHeader = encodeBlockItemHeader(resolvedId, cleanBlockTitle)

                    val configuredPairs: List<Pair<Long, RoutineExerciseTargetSpec>> =
                        if (item.hasConfiguredTargets) {
                            val blockExercises = item.resolvedBlock?.exercises.orEmpty()
                            if (blockExercises.isNotEmpty()) {
                                blockExercises.mapNotNull { abEx ->
                                    val spec = item.exerciseTargets[abEx.id]
                                        ?: item.exerciseTargetsByName[abEx.name.trim().lowercase()]
                                    spec?.let { abEx.id to it }
                                }
                            } else {
                                item.exerciseTargets.entries.map { it.key to it.value }
                            }
                        } else {
                            emptyList()
                        }

                    if (configuredPairs.isNotEmpty()) {
                        val setsCount = (item.targetSetsCount ?: 4).coerceAtLeast(1)
                        val slots = configuredPairs.map { it.second }
                        val targetCsv = configuredPairs.map { it.first }
                            .filter { it > 0L }
                            .joinToString(",")
                            .ifEmpty { defaultCsv }
                        val rbHeader = RoutineTargetCodec.encodeNotesWithTargets("", slots, setsCount)
                        val summary = RoutineTargetCodec.formatBlockTargetSummary(slots, setsCount)
                        val fullNotes = listOf(rbHeader, drHeader, altsHeader, timerHeader)
                            .filter { it.isNotBlank() }
                            .joinToString("\n")
                        RoutineBlock(
                            routineId = routine.id,
                            position = idx,
                            name = cleanBlockTitle,
                            kind = BlockKind.COMPLEX,
                            format = DAILY_ROUTINE_BLOCK_ITEM_FORMAT,
                            setsCount = setsCount,
                            targetRepsScheme = summary,
                            exerciseIdsCsv = targetCsv,
                            notes = fullNotes,
                            section = "",
                            subBlock = cleanBlockTitle
                        )
                    } else {
                        val fullNotes = listOf(drHeader, altsHeader, timerHeader)
                            .filter { it.isNotBlank() }
                            .joinToString("\n")
                        RoutineBlock(
                            routineId = routine.id,
                            position = idx,
                            name = cleanBlockTitle,
                            kind = BlockKind.COMPLEX,
                            format = DAILY_ROUTINE_BLOCK_ITEM_FORMAT,
                            setsCount = 1,
                            targetRepsScheme = "",
                            exerciseIdsCsv = defaultCsv,
                            notes = fullNotes,
                            section = "",
                            subBlock = cleanBlockTitle
                        )
                    }
                }

                is DailyRoutineItem.StandaloneExercise -> {
                    val cleanExName = item.exerciseName.trim().ifEmpty { item.resolvedExercise?.name ?: "Exercise" }
                    val resolvedExId = item.exerciseId.takeIf { it > 0L } ?: item.resolvedExercise?.id ?: 0L
                    val drHeader = encodeExerciseItemHeader(resolvedExId, cleanExName)
                    val noteAndPrs = AvailableBlockCodec.encodeNotesWithTrackedPrs(
                        cleanInstructions = item.note,
                        trackedPrs = item.defaultTrackedPrs
                    )
                    val setupHeader = SetSetupCodec.encodeRoutineSetupHeader(item.setSetup)
                    val targetSpec = item.targetSpec
                        ?: item.setSetup?.takeIf { it.sets.isNotEmpty() }?.let {
                            SetSetupCodec.toLegacyTargetFallback(it).second
                        }
                    val targetSetsCount = item.targetSetsCount
                        ?: item.setSetup?.sets?.size?.takeIf { it > 0 }
                    if ((item.hasConfiguredTarget || item.hasAdvancedSetSetup) && targetSpec != null) {
                        val setsCount = (targetSetsCount ?: 4).coerceAtLeast(1)
                        val rbHeader = RoutineTargetCodec.encodeNotesWithTargets("", listOf(targetSpec), setsCount)
                        val summary = RoutineTargetCodec.formatBlockTargetSummary(listOf(targetSpec), setsCount)
                        val fullNotes = listOf(rbHeader, drHeader, altsHeader, timerHeader, setupHeader, noteAndPrs)
                            .filter { it.isNotBlank() }
                            .joinToString("\n")
                        RoutineBlock(
                            routineId = routine.id,
                            position = idx,
                            name = cleanExName,
                            kind = BlockKind.STRENGTH,
                            format = DAILY_ROUTINE_EXERCISE_ITEM_FORMAT,
                            setsCount = setsCount,
                            targetRepsScheme = summary,
                            exerciseIdsCsv = if (resolvedExId > 0L) resolvedExId.toString() else "",
                            notes = fullNotes,
                            section = "",
                            subBlock = ""
                        )
                    } else {
                        val fullNotes = listOf(drHeader, altsHeader, timerHeader, setupHeader, noteAndPrs)
                            .filter { it.isNotBlank() }
                            .joinToString("\n")
                        RoutineBlock(
                            routineId = routine.id,
                            position = idx,
                            name = cleanExName,
                            kind = BlockKind.STRENGTH,
                            format = DAILY_ROUTINE_EXERCISE_ITEM_FORMAT,
                            setsCount = 1,
                            targetRepsScheme = "",
                            exerciseIdsCsv = if (resolvedExId > 0L) resolvedExId.toString() else "",
                            notes = fullNotes,
                            section = "",
                            subBlock = ""
                        )
                    }
                }
            }
        }
        return RoutineWithBlocks(routine = persistedRoutine, blocks = blocks)
    }

    fun fromRoutineWithBlocks(
        rwb: RoutineWithBlocks,
        availableBlocks: List<AvailableBlock>,
        exercises: List<Exercise>
    ): DailyRoutine {
        val blocksById = availableBlocks.associateBy { it.id }
        val blocksByLowerTitle = availableBlocks.associateBy { it.title.trim().lowercase() }
        val exercisesById = exercises.associateBy { it.id }
        val exercisesByLowerName = exercises.associateBy { it.name.trim().lowercase() }

        val activeItems = mutableListOf<DailyRoutineItem>()
        var missingBlocks = 0

        rwb.blocks.sortedBy { it.position }.forEach { rb ->
            val decodedHeader = decodeItemHeader(rb.notes)
            val effectiveType = decodedHeader?.itemType ?: when {
                rb.format.equals(DAILY_ROUTINE_BLOCK_ITEM_FORMAT, ignoreCase = true) -> DailyRoutineItemType.BLOCK
                rb.format.equals(DAILY_ROUTINE_EXERCISE_ITEM_FORMAT, ignoreCase = true) -> DailyRoutineItemType.EXERCISE
                else -> DailyRoutineItemType.EXERCISE
            }
            val setsCount = rb.setsCount.coerceAtLeast(1)
            val headerSlots = RoutineTargetCodec.decodeHeaderSlots(rb.notes, setsCount)
            val rawAlts = decodeRawAlternativesHeader(rb.notes)
            val decodedTimerSpec = decodeTimerHeader(rb.notes)

            when (effectiveType) {
                DailyRoutineItemType.BLOCK -> {
                    val refId = decodedHeader?.refId ?: 0L
                    val refTitle = decodedHeader?.refName?.ifBlank { rb.name.trim() } ?: rb.name.trim()
                    val matchedById = refId.takeIf { it > 0L }?.let { blocksById[it] }
                    val resolvedBlock = when {
                        matchedById != null && (refTitle.isBlank() || matchedById.title.equals(refTitle, ignoreCase = true)) ->
                            matchedById
                        refTitle.isNotBlank() -> blocksByLowerTitle[refTitle.lowercase()] ?: matchedById
                        else -> matchedById
                    }
                    if (resolvedBlock != null) {
                        val csvIds = RoutineTargetCodec.parseExerciseIdsPreservingOrder(rb.exerciseIdsCsv)
                        val targetMapById = linkedMapOf<Long, RoutineExerciseTargetSpec>()
                        val targetMapByName = linkedMapOf<String, RoutineExerciseTargetSpec>()
                        if (!headerSlots.isNullOrEmpty()) {
                            val alignedIds = if (csvIds.isNotEmpty()) csvIds else resolvedBlock.exercises.map { it.id }
                            headerSlots.forEachIndexed { slotIdx, spec ->
                                val exId = alignedIds.getOrNull(slotIdx)
                                val abEx = exId?.let { id -> resolvedBlock.exercises.firstOrNull { it.id == id } }
                                    ?: resolvedBlock.exercises.getOrNull(slotIdx)
                                val finalId = exId?.takeIf { it > 0L } ?: abEx?.id ?: 0L
                                val finalName = (abEx?.name ?: exercisesById[finalId]?.name).orEmpty().trim().lowercase()
                                if (finalId > 0L) {
                                    targetMapById[finalId] = spec
                                }
                                if (finalName.isNotEmpty()) {
                                    targetMapByName[finalName] = spec
                                }
                            }
                        }
                        val resolvedAlts = rawAlts.mapNotNull { rawAlt ->
                            resolveAlternativeFromRaw(
                                raw = rawAlt,
                                blocksById = blocksById,
                                blocksByLowerTitle = blocksByLowerTitle,
                                exercisesById = exercisesById,
                                exercisesByLowerName = exercisesByLowerName,
                                onMissingBlock = { missingBlocks += 1 }
                            )
                        }
                        val hasTargets = targetMapById.isNotEmpty() || targetMapByName.isNotEmpty()
                        val primaryItem = DailyRoutineItem.BlockRef(
                            blockId = resolvedBlock.id,
                            blockTitle = resolvedBlock.title,
                            resolvedBlock = resolvedBlock,
                            targetSetsCount = if (hasTargets) setsCount else null,
                            exerciseTargets = targetMapById,
                            exerciseTargetsByName = targetMapByName,
                            timerSpec = decodedTimerSpec
                        )
                        activeItems += primaryItem.copy(
                            alternatives = deduplicateAlternatives(primaryItem, resolvedAlts)
                        )
                    } else {
                        missingBlocks += 1
                    }
                }

                DailyRoutineItemType.EXERCISE -> {
                    val csvFirstId = RoutineTargetCodec.parseExerciseIdsPreservingOrder(rb.exerciseIdsCsv).firstOrNull()
                    val refId = decodedHeader?.refId?.takeIf { it > 0L } ?: csvFirstId ?: 0L
                    val refName = decodedHeader?.refName?.ifBlank { rb.name.trim() } ?: rb.name.trim()
                    val matchedById = refId.takeIf { it > 0L }?.let { exercisesById[it] }
                    val resolvedExercise = when {
                        matchedById != null && (refName.isBlank() || matchedById.name.equals(refName, ignoreCase = true)) ->
                            matchedById
                        refName.isNotBlank() -> exercisesByLowerName[refName.lowercase()] ?: matchedById
                        else -> matchedById
                    }
                    val finalExId = resolvedExercise?.id ?: refId
                    val finalExName = resolvedExercise?.name ?: refName.ifBlank { "Exercise" }
                    val cleanNote = RoutineTargetCodec.extractCleanNotes(rb.notes)
                    val trackedPrs = AvailableBlockCodec.decodeTrackedPrHeader(
                        notes = rb.notes,
                        exercisesById = exercisesById,
                        exercisesByLowerName = exercisesByLowerName
                    )
                    val targetSpec = headerSlots?.firstOrNull()
                    val decodedSetSetup = SetSetupCodec.decodeRoutineSetupHeader(rb.notes)
                    val resolvedAlts = rawAlts.mapNotNull { rawAlt ->
                        resolveAlternativeFromRaw(
                            raw = rawAlt,
                            blocksById = blocksById,
                            blocksByLowerTitle = blocksByLowerTitle,
                            exercisesById = exercisesById,
                            exercisesByLowerName = exercisesByLowerName,
                            onMissingBlock = { missingBlocks += 1 }
                        )
                    }
                    val primaryItem = DailyRoutineItem.StandaloneExercise(
                        exerciseId = finalExId,
                        exerciseName = finalExName,
                        note = cleanNote,
                        defaultTrackedPrs = trackedPrs,
                        resolvedExercise = resolvedExercise,
                        targetSetsCount = if (targetSpec != null) setsCount else null,
                        targetSpec = targetSpec,
                        timerSpec = decodedTimerSpec,
                        setSetup = decodedSetSetup
                    )
                    activeItems += primaryItem.copy(
                        alternatives = deduplicateAlternatives(primaryItem, resolvedAlts)
                    )
                }
            }
        }

        return DailyRoutine(
            id = rwb.routine.id,
            title = rwb.routine.name.trim().ifEmpty { "Untitled Routine" },
            notes = RoutineTargetCodec.extractCleanNotes(rwb.routine.description),
            items = activeItems,
            missingBlockCount = missingBlocks,
            rawRoutine = rwb
        )
    }

    fun filterDailyRoutines(routines: List<DailyRoutine>, query: String): List<DailyRoutine> {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) return routines
        return routines.filter { routine ->
            routine.title.lowercase().contains(needle) ||
                routine.notes.lowercase().contains(needle) ||
                routine.items.any { item ->
                    val primaryMatch = when (item) {
                        is DailyRoutineItem.BlockRef -> {
                            item.blockTitle.lowercase().contains(needle) ||
                                item.resolvedBlock?.exercises?.any { it.name.lowercase().contains(needle) } == true
                        }
                        is DailyRoutineItem.StandaloneExercise -> {
                            item.exerciseName.lowercase().contains(needle) ||
                                item.note.lowercase().contains(needle)
                        }
                    }
                    primaryMatch || item.alternatives.any { alt ->
                        when (alt) {
                            is DailyRoutineAlternative.BlockRef ->
                                alt.blockTitle.lowercase().contains(needle) ||
                                    alt.resolvedBlock?.exercises?.any { it.name.lowercase().contains(needle) } == true
                            is DailyRoutineAlternative.StandaloneExercise ->
                                alt.exerciseName.lowercase().contains(needle) ||
                                    alt.note.lowercase().contains(needle)
                        }
                    }
                }
        }
    }

    fun blockBelongsToDailyRoutine(
        session: Session,
        block: SessionBlock,
        routine: DailyRoutine,
        sessionHasAnyExplicitBlockRoutine: Boolean
    ): Boolean {
        if (block.dailyRoutineId != null) {
            return routine.id > 0L && block.dailyRoutineId == routine.id
        }
        if (sessionHasAnyExplicitBlockRoutine) {
            return false
        }
        if (session.dailyRoutineId != null) {
            return routine.id > 0L && session.dailyRoutineId == routine.id
        }
        val routineTitleLower = routine.title.trim().lowercase()
        val titleMatch = routineTitleLower.isNotEmpty() &&
            session.title.trim().lowercase() == routineTitleLower
        val legacyDirectId = routine.id > 0L && block.routineId == routine.id
        return titleMatch || legacyDirectId
    }

    fun sessionBelongsToDailyRoutine(
        sw: SessionWithBlocks,
        routine: DailyRoutine
    ): Boolean {
        val sessionHasExplicitBlock = sw.blocks.any { it.block.dailyRoutineId != null }
        if (sw.session.dailyRoutineId != null) {
            return routine.id > 0L && (
                sw.session.dailyRoutineId == routine.id ||
                    sw.blocks.any { it.block.dailyRoutineId == routine.id }
                )
        }
        if (sessionHasExplicitBlock) {
            return routine.id > 0L && sw.blocks.any { it.block.dailyRoutineId == routine.id }
        }
        val routineTitleLower = routine.title.trim().lowercase()
        val titleMatch = routineTitleLower.isNotEmpty() &&
            sw.session.title.trim().lowercase() == routineTitleLower
        val legacyDirectId = routine.id > 0L &&
            sw.blocks.any { it.block.routineId == routine.id }
        return titleMatch || legacyDirectId
    }

    fun isStandaloneExerciseBlock(block: SessionBlock): Boolean {
        if (block.format.equals(STANDALONE_EXERCISE_SESSION_FORMAT, ignoreCase = true)) return true
        if (block.routineId != null || block.subBlock.isNotBlank()) return false
        return block.kind != BlockKind.COMPLEX && block.kind != BlockKind.SUPERSET
    }

    fun matchesStandaloneExerciseOnly(
        sessionBlock: SessionBlock,
        exercise: Exercise
    ): Boolean = isStandaloneExerciseBlock(sessionBlock) && matchesStandaloneOrSingleExercise(sessionBlock, exercise)

    fun resolveLastDailyRoutineSessionDate(
        routine: DailyRoutine,
        sessions: List<SessionWithBlocks>
    ): String? {
        val sorted = sessions.sortedWith(
            compareByDescending<SessionWithBlocks> { it.session.date }
                .thenByDescending { it.session.id }
        )
        val match = sorted.firstOrNull { sw -> sessionBelongsToDailyRoutine(sw, routine) }
        return match?.session?.date?.formatShort()
    }

    fun matchesStandaloneOrSingleExercise(
        sessionBlock: SessionBlock,
        exercise: Exercise
    ): Boolean {
        if (exercise.id > 0L && sessionBlock.mainExerciseId == exercise.id) return true
        val parsedCsvIds = RoutineTargetCodec.parseExerciseIdsPreservingOrder(sessionBlock.exerciseIdsCsv)
        if (exercise.id > 0L && sessionBlock.mainExerciseId == null && parsedCsvIds.singleOrNull() == exercise.id) {
            return true
        }
        val cleanBlockName = sessionBlock.name.trim()
        val cleanExerciseName = exercise.name.trim()
        if (cleanBlockName.isNotEmpty() && cleanBlockName.equals(cleanExerciseName, ignoreCase = true)) {
            if (sessionBlock.mainExerciseId == null || (exercise.id > 0L && sessionBlock.mainExerciseId == exercise.id)) {
                return true
            }
        }
        return false
    }

    fun resolveLastExerciseSession(
        exercise: Exercise,
        sessions: List<SessionWithBlocks>,
        weightUnit: String = "kg",
        excludeSessionId: Long? = null,
        routineFilter: DailyRoutine? = null,
        occurrenceIndex: Int = 0,
        totalOccurrences: Int = 1
    ): LastExerciseSessionSummary? {
        val sortedSessions = sessions
            .asSequence()
            .filter { excludeSessionId == null || it.session.id != excludeSessionId }
            .sortedWith(
                compareByDescending<SessionWithBlocks> { it.session.date }
                    .thenByDescending { it.session.id }
            )
            .toList()

        for (sw in sortedSessions) {
            val sessionHasExplicit = sw.blocks.any { it.block.dailyRoutineId != null }
            val rawMatching = sw.blocks
                .filter { bws ->
                    matchesStandaloneExerciseOnly(bws.block, exercise) &&
                        (routineFilter == null || blockBelongsToDailyRoutine(sw.session, bws.block, routineFilter, sessionHasExplicit))
                }
                .sortedBy { it.block.position }
            val matching = if (routineFilter != null && totalOccurrences > 1) {
                listOfNotNull(rawMatching.getOrNull(occurrenceIndex))
            } else {
                rawMatching
            }
            if (matching.isEmpty()) continue

            val candidateBlock = matching.firstOrNull { bws ->
                val working = SetAnalyticsPolicy.primaryWorkingSets(bws.sets).ifEmpty { bws.sets }
                RoutineTargetCodec.hasMeaningfulLoggedValues(bws.block.notes, working)
            } ?: matching.firstOrNull { it.sets.isNotEmpty() } ?: continue

            val orderedSets = candidateBlock.sets.sortedBy { it.position }
            val workingSets = SetAnalyticsPolicy.primaryWorkingSets(orderedSets).ifEmpty { orderedSets }
            val resolvedMetric = RoutineTargetCodec.resolveSessionBlockMetric(
                blockNotes = candidateBlock.block.notes,
                sets = workingSets,
                exercise = exercise
            )
            val weights = workingSets.map { s -> s.weight?.takeIf { it > 0.0 } }
            val reps = workingSets.map { s -> s.reps.coerceAtLeast(0) }
            val metricValues = workingSets.map { s -> s.metricValue?.takeIf { it > 0.0 } }
            val groupIndices = workingSets.map { s -> s.groupIndex?.takeIf { it > 0 } }
            val positiveWeights = weights.filterNotNull()
            val positiveMetrics = metricValues.filterNotNull()
            val topWeight = when {
                positiveWeights.isNotEmpty() -> positiveWeights.maxOrNull()
                positiveMetrics.isNotEmpty() -> positiveMetrics.maxOrNull()
                RoutineTargetCodec.hasMeaningfulLoggedValues(candidateBlock.block.notes, workingSets) ->
                    workingSets.filter { it.reps > 0 }.maxOfOrNull { it.reps.toDouble() }
                else -> null
            }
            val averageWeight = when {
                positiveWeights.isNotEmpty() -> positiveWeights.average()
                positiveMetrics.isNotEmpty() -> positiveMetrics.average()
                RoutineTargetCodec.hasMeaningfulLoggedValues(candidateBlock.block.notes, workingSets) ->
                    workingSets.filter { it.reps > 0 }.map { it.reps.toDouble() }.takeIf { it.isNotEmpty() }?.average()
                else -> null
            }
            val summaryText = RoutineTargetCodec.formatLoggedSetsSummary(
                workingSets = workingSets,
                metric = resolvedMetric,
                weightUnit = weightUnit
            ).ifBlank { "Completed ${sw.session.date.formatShort()}" }

            return LastExerciseSessionSummary(
                dateIso = sw.session.date.toString(),
                dateFormatted = sw.session.date.formatShort(),
                weights = weights,
                topWeight = topWeight,
                averageWeight = averageWeight,
                setWeightsSummary = summaryText,
                reps = reps,
                metricValues = metricValues,
                groupIndices = groupIndices,
                loggedMetric = resolvedMetric
            )
        }
        return null
    }

    fun resolveDefaultTrackedPrSlotsForExercise(
        exercise: Exercise,
        defaultTrackedPrs: List<TrackedPrSlot>,
        repMaxes: List<RepMax>
    ): List<TrackedPrSlot> {
        val fromHistory = if (exercise.id > 0L) {
            repMaxes
                .filter { it.exerciseId == exercise.id && it.reps in 1..20 && it.weight > 0.0 }
                .map { it.reps }
                .distinct()
                .sorted()
                .map { rm -> TrackedPrSlot(exercise.id, exercise.name, rm) }
        } else {
            emptyList()
        }
        val combined = AvailableBlockCodec.normalizeTrackedPrSlots(defaultTrackedPrs + fromHistory)
        if (combined.isNotEmpty()) return combined
        return if (exercise.tracksRepMax) {
            listOf(TrackedPrSlot(exercise.id, exercise.name, 1))
        } else {
            emptyList()
        }
    }

    /**
     * Generates a structural signature representing the ordered Blocks and standalone Exercises
     * currently in a session draft vs a loaded [DailyRoutine], used to trigger the optional
     * `[ ] Also update "{Routine}" routine template` prompt (`SPEC-ROUTINE-SESSION-TRACK-01`).
     */
    fun routineItemsSignature(items: List<DailyRoutineItem>): String =
        items.joinToString("|") { item ->
            when (item) {
                is DailyRoutineItem.BlockRef ->
                    "B:${if (item.blockId > 0L) item.blockId.toString() else item.blockTitle.trim().lowercase()}"
                is DailyRoutineItem.StandaloneExercise ->
                    "E:${if (item.exerciseId > 0L) item.exerciseId.toString() else item.exerciseName.trim().lowercase()}"
            }
        }

    internal fun routineItemSlotKey(item: DailyRoutineItem): String = when (item) {
        is DailyRoutineItem.BlockRef ->
            if (item.blockId > 0L) "B:id:${item.blockId}" else "B:name:${item.blockTitle.trim().lowercase()}"
        is DailyRoutineItem.StandaloneExercise ->
            if (item.exerciseId > 0L) "E:id:${item.exerciseId}" else "E:name:${item.exerciseName.trim().lowercase()}"
    }

    internal fun computeItemSlotOccurrences(items: List<DailyRoutineItem>): List<Pair<Int, Int>> {
        val keys = items.map { routineItemSlotKey(it) }
        val totals = keys.groupingBy { it }.eachCount()
        val seen = mutableMapOf<String, Int>()
        return keys.map { key ->
            val occ = seen.getOrDefault(key, 0)
            seen[key] = occ + 1
            occ to (totals[key] ?: 1)
        }
    }

    fun resolveMatchingRoutineSlotForHydratedBlock(
        routine: DailyRoutine,
        isStandaloneExercise: Boolean,
        block: AvailableBlock,
        claimedSlotIndices: Set<Int> = emptySet()
    ): HydratedRoutineSlotMatch? {
        val exId = block.exercises.firstOrNull()?.id ?: 0L
        val exName = (block.exercises.firstOrNull()?.name ?: block.title).trim()

        fun matchesBlock(idA: Long, titleA: String): Boolean {
            if (isStandaloneExercise) return false
            if (block.id > 0L && idA == block.id && (titleA.isBlank() || block.title.equals(titleA, ignoreCase = true))) {
                return true
            }
            if (titleA.isNotBlank() && block.title.equals(titleA, ignoreCase = true)) {
                return true
            }
            return block.id > 0L && idA == block.id
        }

        fun matchesExercise(idA: Long, nameA: String): Boolean {
            if (!isStandaloneExercise) return false
            if (exId > 0L && idA == exId && (nameA.isBlank() || exName.equals(nameA, ignoreCase = true))) {
                return true
            }
            if (nameA.isNotBlank() && exName.equals(nameA, ignoreCase = true)) {
                return true
            }
            return exId > 0L && idA == exId
        }

        fun matchesPrimary(item: DailyRoutineItem): Boolean = when (item) {
            is DailyRoutineItem.BlockRef -> matchesBlock(
                item.blockId.takeIf { it > 0L } ?: item.resolvedBlock?.id ?: 0L,
                item.blockTitle.ifBlank { item.resolvedBlock?.title.orEmpty() }
            )
            is DailyRoutineItem.StandaloneExercise -> matchesExercise(
                item.exerciseId.takeIf { it > 0L } ?: item.resolvedExercise?.id ?: 0L,
                item.exerciseName.ifBlank { item.resolvedExercise?.name.orEmpty() }
            )
        }

        fun matchesAlternative(alt: DailyRoutineAlternative): Boolean = when (alt) {
            is DailyRoutineAlternative.BlockRef -> matchesBlock(
                alt.blockId.takeIf { it > 0L } ?: alt.resolvedBlock?.id ?: 0L,
                alt.blockTitle.ifBlank { alt.resolvedBlock?.title.orEmpty() }
            )
            is DailyRoutineAlternative.StandaloneExercise -> matchesExercise(
                alt.exerciseId.takeIf { it > 0L } ?: alt.resolvedExercise?.id ?: 0L,
                alt.exerciseName.ifBlank { alt.resolvedExercise?.name.orEmpty() }
            )
        }

        // Pass 1: Unclaimed primary slot
        routine.items.forEachIndexed { idx, item ->
            if (idx !in claimedSlotIndices && matchesPrimary(item)) {
                return HydratedRoutineSlotMatch(slotIndex = idx, item = item, activeSwapOptionKey = null)
            }
        }
        // Pass 2: Unclaimed alternative slot
        routine.items.forEachIndexed { idx, item ->
            if (idx !in claimedSlotIndices) {
                val alt = item.alternatives.firstOrNull { matchesAlternative(it) }
                if (alt != null) {
                    return HydratedRoutineSlotMatch(
                        slotIndex = idx,
                        item = item,
                        activeSwapOptionKey = "alt:${alternativeIdentityKey(alt)}"
                    )
                }
            }
        }
        // Pass 3: Fallback across all slots (primary then alternative)
        routine.items.forEachIndexed { idx, item ->
            if (matchesPrimary(item)) {
                return HydratedRoutineSlotMatch(slotIndex = idx, item = item, activeSwapOptionKey = null)
            }
        }
        routine.items.forEachIndexed { idx, item ->
            val alt = item.alternatives.firstOrNull { matchesAlternative(it) }
            if (alt != null) {
                return HydratedRoutineSlotMatch(
                    slotIndex = idx,
                    item = item,
                    activeSwapOptionKey = "alt:${alternativeIdentityKey(alt)}"
                )
            }
        }
        return null
    }

    fun computeDailyRoutineProgress(
        routine: DailyRoutine,
        sessions: List<SessionWithBlocks>,
        repMaxes: List<RepMax>,
        exercises: List<Exercise>,
        weightUnit: String = "kg",
        weightEntries: List<WeightEntry> = emptyList()
    ): List<ConstituentProgressSummary> {
        val exercisesById = exercises.associateBy { it.id }
        val exercisesByLowerName = exercises.associateBy { it.name.trim().lowercase() }
        val unit = weightUnit.ifBlank { "kg" }
        val weightIndex = RelativeStrengthAnalytics.buildActiveWeightIndex(weightEntries)
        val slotOccurrences = computeItemSlotOccurrences(routine.items)

        fun computeBlockSummary(
            key: String,
            blockId: Long,
            blockTitle: String,
            resolvedBlock: AvailableBlock?,
            exerciseTargets: Map<Long, RoutineExerciseTargetSpec>,
            exerciseTargetsByName: Map<String, RoutineExerciseTargetSpec>,
            occurrenceIndex: Int,
            totalOccurrences: Int,
            altSummaries: List<ConstituentProgressSummary> = emptyList()
        ): ConstituentProgressSummary {
            val block = resolvedBlock ?: AvailableBlock(
                id = blockId,
                title = blockTitle,
                instructions = "",
                exercises = emptyList(),
                trackedPrs = emptyList()
            )
            val routineBlockPredicate: (SessionWithBlocks, BlockWithSets) -> Boolean = { sw, bws ->
                val sessionHasExplicit = sw.blocks.any { it.block.dailyRoutineId != null }
                blockBelongsToDailyRoutine(sw.session, bws.block, routine, sessionHasExplicit)
            }
            val performances = sessions.flatMap { sw ->
                val sessionPredicate: (BlockWithSets) -> Boolean = { bws ->
                    routineBlockPredicate(sw, bws) &&
                        AvailableBlockCodec.matchesAvailableBlock(bws.block, block)
                }
                val matchedBlocks = if (totalOccurrences > 1) {
                    AvailableBlockCodec.clusterMatchingComplexBlocks(sw.blocks, sessionPredicate)
                        .getOrNull(occurrenceIndex)
                        .orEmpty()
                } else {
                    sw.blocks
                        .filter(sessionPredicate)
                        .sortedBy { it.block.position }
                }
                matchedBlocks.map { bws ->
                    BlockPerformance(
                        date = sw.session.date,
                        sessionId = sw.session.id,
                        sessionTitle = sw.session.title,
                        block = bws.block,
                        sets = bws.sets.sortedBy { it.position }
                    )
                }
            }.sortedWith(compareBy({ it.date }, { it.sessionId }, { it.block.position }))

            val dayPerfs = performances.byDay()
            val lastBlockSummary = AvailableBlockCodec.resolveLastBlockSession(
                block = block,
                sessions = sessions,
                exercises = exercises,
                weightUnit = unit,
                blockPredicate = routineBlockPredicate,
                occurrenceIndex = occurrenceIndex,
                totalOccurrences = totalOccurrences
            )
            val targetExIds = (
                block.exercises.map { it.id } +
                    block.trackedPrs.map { it.movementId } +
                    performances.mapNotNull { it.block.mainExerciseId }
                ).filter { it > 0L }.toSet()

            val resolvedBlockExercises = buildList {
                val seenKeys = mutableSetOf<String>()
                block.exercises.forEach { ex ->
                    val k = if (ex.id > 0L) "id:${ex.id}" else "name:${ex.name.trim().lowercase()}"
                    if (seenKeys.add(k)) add(ex)
                }
                performances.forEach { perf ->
                    val parsedCsv = RoutineTargetCodec.parseExerciseIdsPreservingOrder(perf.block.exerciseIdsCsv)
                    val exId = perf.block.mainExerciseId?.takeIf { it > 0L } ?: parsedCsv.singleOrNull() ?: 0L
                    val exObj = exId.takeIf { it > 0L }?.let { exercisesById[it] }
                    val exName = exObj?.name ?: perf.block.name.trim()
                    if (exName.isNotEmpty()) {
                        val k = if (exId > 0L) "id:$exId" else "name:${exName.lowercase()}"
                        if (seenKeys.add(k)) {
                            add(
                                AvailableBlockExercise(
                                    id = exId,
                                    name = exName,
                                    tracksRepMax = exObj?.tracksRepMax == true
                                )
                            )
                        }
                    }
                }
            }

            val resolvedDisplayUnit = resolveProgressDisplayUnit(
                performances = performances,
                fallbackMetric = exerciseTargets.values.firstOrNull()?.metric
                    ?: exerciseTargetsByName.values.firstOrNull()?.metric,
                fallbackExercise = block.exercises.firstOrNull()?.id?.let { exercisesById[it] },
                exercisesById = exercisesById,
                weightUnit = unit
            )

            return buildConstituentSummary(
                itemType = DailyRoutineItemType.BLOCK,
                key = key,
                title = block.title,
                subtitle = block.instructions,
                performances = performances,
                dayPerfs = dayPerfs,
                lastSetsSummary = lastBlockSummary?.setWeightsSummary.orEmpty(),
                targetExerciseIds = targetExIds,
                preferredPrSlots = block.trackedPrs,
                repMaxes = repMaxes,
                exercisesById = exercisesById,
                unit = resolvedDisplayUnit,
                weightUnit = unit,
                weightIndex = weightIndex,
                blockExercises = resolvedBlockExercises,
                alternativeSummaries = altSummaries
            )
        }

        fun computeExerciseSummary(
            key: String,
            exerciseId: Long,
            exerciseName: String,
            note: String,
            defaultTrackedPrs: List<TrackedPrSlot>,
            resolvedExercise: Exercise?,
            targetSpec: RoutineExerciseTargetSpec?,
            occurrenceIndex: Int,
            totalOccurrences: Int,
            altSummaries: List<ConstituentProgressSummary> = emptyList()
        ): ConstituentProgressSummary {
            val ex = resolvedExercise
                ?: exercisesById[exerciseId]
                ?: exercisesByLowerName[exerciseName.trim().lowercase()]
                ?: Exercise(id = exerciseId, name = exerciseName)
            val performances = sessions.flatMap { sw ->
                val sessionHasExplicit = sw.blocks.any { it.block.dailyRoutineId != null }
                val allMatching = sw.blocks
                    .filter { bws ->
                        blockBelongsToDailyRoutine(sw.session, bws.block, routine, sessionHasExplicit) &&
                            matchesStandaloneExerciseOnly(bws.block, ex)
                    }
                    .sortedBy { it.block.position }
                val slotMatched = if (totalOccurrences > 1) {
                    listOfNotNull(allMatching.getOrNull(occurrenceIndex))
                } else {
                    allMatching
                }
                slotMatched.map { bws ->
                    BlockPerformance(
                        date = sw.session.date,
                        sessionId = sw.session.id,
                        sessionTitle = sw.session.title,
                        block = bws.block,
                        sets = bws.sets.sortedBy { it.position }
                    )
                }
            }.sortedWith(compareBy({ it.date }, { it.sessionId }, { it.block.position }))

            val dayPerfs = performances.byDay()
            val lastExSummary = resolveLastExerciseSession(
                exercise = ex,
                sessions = sessions,
                weightUnit = unit,
                routineFilter = routine,
                occurrenceIndex = occurrenceIndex,
                totalOccurrences = totalOccurrences
            )
            val targetExIds = setOfNotNull(ex.id.takeIf { it > 0L })
            val resolvedDisplayUnit = resolveProgressDisplayUnit(
                performances = performances,
                fallbackMetric = targetSpec?.metric,
                fallbackExercise = ex,
                exercisesById = exercisesById,
                weightUnit = unit
            )

            return buildConstituentSummary(
                itemType = DailyRoutineItemType.EXERCISE,
                key = key,
                title = ex.name,
                subtitle = note,
                performances = performances,
                dayPerfs = dayPerfs,
                lastSetsSummary = lastExSummary?.setWeightsSummary.orEmpty(),
                targetExerciseIds = targetExIds,
                preferredPrSlots = defaultTrackedPrs,
                repMaxes = repMaxes,
                exercisesById = exercisesById,
                unit = resolvedDisplayUnit,
                weightUnit = unit,
                weightIndex = weightIndex,
                alternativeSummaries = altSummaries
            )
        }

        return routine.items.mapIndexed { idx, item ->
            val (occurrenceIndex, totalOccurrences) = slotOccurrences[idx]
            val altSummaries = item.alternatives.mapIndexed { altIdx, alt ->
                when (alt) {
                    is DailyRoutineAlternative.BlockRef -> {
                        val altId = alt.blockId.takeIf { it > 0L } ?: alt.resolvedBlock?.id ?: 0L
                        val altTitle = alt.blockTitle.ifBlank { alt.resolvedBlock?.title ?: "Complex" }
                        computeBlockSummary(
                            key = "${idx}_alt_${altIdx}_block_${altId}_${altTitle.lowercase()}",
                            blockId = altId,
                            blockTitle = altTitle,
                            resolvedBlock = alt.resolvedBlock,
                            exerciseTargets = alt.exerciseTargets,
                            exerciseTargetsByName = alt.exerciseTargetsByName,
                            occurrenceIndex = 0,
                            totalOccurrences = 1
                        )
                    }
                    is DailyRoutineAlternative.StandaloneExercise -> {
                        val effectiveTarget = resolveEffectiveExerciseAlternativeTarget(item, alt)
                        val altEx = alt.resolvedExercise
                            ?: exercisesById[alt.exerciseId]
                            ?: exercisesByLowerName[alt.exerciseName.trim().lowercase()]
                        val altId = altEx?.id ?: alt.exerciseId
                        val altName = altEx?.name ?: alt.exerciseName
                        computeExerciseSummary(
                            key = "${idx}_alt_${altIdx}_ex_${altId}_${altName.lowercase()}",
                            exerciseId = altId,
                            exerciseName = altName,
                            note = alt.note,
                            defaultTrackedPrs = alt.defaultTrackedPrs,
                            resolvedExercise = altEx,
                            targetSpec = effectiveTarget.targetSpec,
                            occurrenceIndex = 0,
                            totalOccurrences = 1
                        )
                    }
                }
            }
            when (item) {
                is DailyRoutineItem.BlockRef -> {
                    val blockId = item.blockId.takeIf { it > 0L } ?: item.resolvedBlock?.id ?: 0L
                    computeBlockSummary(
                        key = "${idx}_block_${blockId}",
                        blockId = item.blockId,
                        blockTitle = item.blockTitle,
                        resolvedBlock = item.resolvedBlock,
                        exerciseTargets = item.exerciseTargets,
                        exerciseTargetsByName = item.exerciseTargetsByName,
                        occurrenceIndex = occurrenceIndex,
                        totalOccurrences = totalOccurrences,
                        altSummaries = altSummaries
                    )
                }

                is DailyRoutineItem.StandaloneExercise -> {
                    val ex = item.resolvedExercise
                        ?: exercisesById[item.exerciseId]
                        ?: exercisesByLowerName[item.exerciseName.trim().lowercase()]
                        ?: Exercise(id = item.exerciseId, name = item.exerciseName)
                    computeExerciseSummary(
                        key = "${idx}_ex_${ex.id}_${ex.name.lowercase()}",
                        exerciseId = item.exerciseId,
                        exerciseName = item.exerciseName,
                        note = item.note,
                        defaultTrackedPrs = item.defaultTrackedPrs,
                        resolvedExercise = item.resolvedExercise,
                        targetSpec = item.targetSpec,
                        occurrenceIndex = occurrenceIndex,
                        totalOccurrences = totalOccurrences,
                        altSummaries = altSummaries
                    )
                }
            }
        }
    }

    internal fun resolveProgressDisplayUnit(
        performances: List<BlockPerformance>,
        fallbackMetric: ExerciseTargetMetric?,
        fallbackExercise: Exercise?,
        exercisesById: Map<Long, Exercise>,
        weightUnit: String
    ): String {
        val allWorkingSets = performances.flatMap { it.workingSets }
        if (allWorkingSets.any { (it.weight ?: 0.0) > 0.0 }) return weightUnit

        val lastWithValues = performances.lastOrNull { it.workingSetValues.isNotEmpty() }
        if (lastWithValues != null) {
            val working = lastWithValues.workingSets
            val blockEx = lastWithValues.block.mainExerciseId?.let { exercisesById[it] } ?: fallbackExercise
            if (working.any { (it.metricValue ?: 0.0) > 0.0 }) {
                val decoded = RoutineTargetCodec.resolveSessionBlockMetric(
                    blockNotes = lastWithValues.block.notes,
                    sets = working,
                    exercise = blockEx
                )
                return if (decoded == ExerciseTargetMetric.REPS && fallbackMetric != null && fallbackMetric != ExerciseTargetMetric.REPS) {
                    fallbackMetric.compactUnit
                } else {
                    decoded.compactUnit
                }
            }
            if (working.any { it.reps > 0 }) {
                return "reps"
            }
        }

        return when (fallbackMetric) {
            ExerciseTargetMetric.CALORIES -> ExerciseTargetMetric.CALORIES.compactUnit
            ExerciseTargetMetric.TIME_SECONDS -> ExerciseTargetMetric.TIME_SECONDS.compactUnit
            ExerciseTargetMetric.METERS -> ExerciseTargetMetric.METERS.compactUnit
            ExerciseTargetMetric.REPS ->
                if (fallbackExercise?.metricType == MetricType.REPS) "reps" else weightUnit
            null -> when (fallbackExercise?.metricType) {
                MetricType.CALORIES -> ExerciseTargetMetric.CALORIES.compactUnit
                MetricType.TIME -> ExerciseTargetMetric.TIME_SECONDS.compactUnit
                MetricType.DISTANCE -> ExerciseTargetMetric.METERS.compactUnit
                MetricType.REPS -> "reps"
                else -> weightUnit
            }
        }
    }

    private fun buildConstituentSummary(
        itemType: DailyRoutineItemType,
        key: String,
        title: String,
        subtitle: String,
        performances: List<BlockPerformance>,
        dayPerfs: List<DayPerformance>,
        lastSetsSummary: String,
        targetExerciseIds: Set<Long>,
        preferredPrSlots: List<TrackedPrSlot>,
        repMaxes: List<RepMax>,
        exercisesById: Map<Long, Exercise>,
        unit: String,
        weightUnit: String,
        weightIndex: NavigableMap<LocalDate, WeightEntry>,
        blockExercises: List<AvailableBlockExercise> = emptyList(),
        alternativeSummaries: List<ConstituentProgressSummary> = emptyList()
    ): ConstituentProgressSummary {
        val allTimeTop = performances.mapNotNull { it.top }.maxOrNull()
        val latestDay = dayPerfs.lastOrNull()
        val prevDay = dayPerfs.getOrNull(dayPerfs.size - 2)
        val rawDelta = if (latestDay != null && prevDay != null) latestDay.top - prevDay.top else null
        val roundedDelta = rawDelta?.let {
            BigDecimal.valueOf(it).setScale(2, RoundingMode.HALF_UP).toDouble()
        }
        val trendDirection = when {
            roundedDelta == null -> ConstituentTrendDirection.NONE
            roundedDelta > 0.0 -> ConstituentTrendDirection.UP
            roundedDelta < 0.0 -> ConstituentTrendDirection.DOWN
            else -> ConstituentTrendDirection.FLAT
        }

        val isWeighted = RelativeStrengthAnalytics.hasWeightedSets(performances, unit)
        val allTimeTopBlock = if (isWeighted) {
            performances.filter { it.top != null }
                .maxWithOrNull(compareBy<BlockPerformance> { it.top!! }.thenBy { it.date })
        } else {
            null
        }
        val allTimeBw = allTimeTopBlock?.let {
            RelativeStrengthAnalytics.resolveBodyWeightForDate(it.date, weightIndex)
        }
        val allTimeTopPercentBw = allTimeBw?.let {
            RelativeStrengthAnalytics.calculatePercentBw(allTimeTop, unit, it)
        }
        val peakTopPercentBw = if (isWeighted) {
            RelativeStrengthAnalytics.resolvePeakRelativeStrength(performances, unit, weightIndex)
        } else {
            null
        }
        val latestBw = if (isWeighted && latestDay != null) {
            RelativeStrengthAnalytics.resolveBodyWeightForDate(latestDay.date, weightIndex)
        } else {
            null
        }
        val prevBw = if (isWeighted && prevDay != null) {
            RelativeStrengthAnalytics.resolveBodyWeightForDate(prevDay.date, weightIndex)
        } else {
            null
        }
        val lastTopPercentBw = latestBw?.let {
            RelativeStrengthAnalytics.calculatePercentBw(latestDay?.top, unit, it)
        }
        val prevTopPercentBw = prevBw?.let {
            RelativeStrengthAnalytics.calculatePercentBw(prevDay?.top, unit, it)
        }
        val topPercentBwDelta = RelativeStrengthAnalytics.computePercentBwDelta(
            lastTopPercentBw,
            prevTopPercentBw
        )

        val matchingRms = repMaxes.filter { it.exerciseId in targetExerciseIds && it.weight > 0.0 }
        val bestByKey = matchingRms
            .groupBy { it.exerciseId to it.reps }
            .mapValues { (_, list) -> list.maxBy { it.weight } }
        val preferredOrder = preferredPrSlots.mapNotNull { slot ->
            val rm = bestByKey[slot.movementId to slot.rmReps]
            rm?.let { (slot.movementId to slot.rmReps) to it }
        }
        val remainingOrder = bestByKey.entries
            .filter { (pair, _) -> preferredOrder.none { it.first == pair } }
            .sortedWith(compareBy<Map.Entry<Pair<Long, Int>, RepMax>> { it.value.reps }.thenByDescending { it.value.weight })
            .map { it.key to it.value }

        val prBadges = (preferredOrder + remainingOrder)
            .take(3)
            .map { (_, rm) ->
                val exName = exercisesById[rm.exerciseId]?.name ?: title
                val exUnit = exercisesById[rm.exerciseId]?.unit?.ifBlank { weightUnit } ?: weightUnit
                val rmBw = if (RelativeStrengthAnalytics.isWeightedUnit(exUnit)) {
                    RelativeStrengthAnalytics.resolveBodyWeightForDate(rm.date, weightIndex)
                } else {
                    null
                }
                val rmPct = rmBw?.let {
                    RelativeStrengthAnalytics.calculatePercentBw(rm.weight, exUnit, it)
                }
                val pctSuffix = if (rmPct != null) {
                    " (${RelativeStrengthAnalytics.formatPercentBw(rmPct, rmBw.isEstimated)})"
                } else {
                    ""
                }
                "🔥 ${rm.reps}RM $exName: ${rm.weight.trimmed()} $weightUnit$pctSuffix"
            }

        val resolvedLastSets = if (lastSetsSummary.isNotBlank()) {
            lastSetsSummary
        } else if (latestDay != null) {
            val lastDayPerf = performances.lastOrNull { it.date == latestDay.date && it.workingSetValues.isNotEmpty() }
            if (lastDayPerf != null) {
                val dayValues = lastDayPerf.workingSetValues
                val suffix = if (unit.isNotBlank()) " $unit" else ""
                dayValues.take(4).joinToString(" · ") { it.trimmed() } + suffix
            } else {
                "Logged ${latestDay.date.formatShort()}"
            }
        } else {
            ""
        }

        return ConstituentProgressSummary(
            itemType = itemType,
            key = key,
            title = title,
            subtitle = subtitle,
            allTimeTop = allTimeTop,
            lastTop = latestDay?.top,
            lastTopDateFormatted = latestDay?.date?.formatShort(),
            lastAverage = latestDay?.average,
            lastVolume = latestDay?.volume,
            topDelta = rawDelta,
            trendDirection = trendDirection,
            lastSetsSummary = resolvedLastSets,
            bestPrBadges = prBadges,
            unit = unit,
            trackedPrSlots = preferredPrSlots,
            performances = performances,
            dayPerformances = dayPerfs,
            isWeightedMetric = isWeighted,
            allTimeTopPercentBw = allTimeTopPercentBw,
            allTimeTopPercentBwEstimated = allTimeBw?.isEstimated == true,
            peakTopPercentBw = peakTopPercentBw,
            lastTopPercentBw = lastTopPercentBw,
            lastTopPercentBwEstimated = latestBw?.isEstimated == true,
            topPercentBwDelta = topPercentBwDelta,
            blockExercises = blockExercises,
            alternativeSummaries = alternativeSummaries
        )
    }
}
