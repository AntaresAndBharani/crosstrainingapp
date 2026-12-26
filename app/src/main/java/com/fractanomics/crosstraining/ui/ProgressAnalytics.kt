package com.fractanomics.crosstraining.ui

import com.fractanomics.crosstraining.data.model.BlockSet
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.RepMax
import com.fractanomics.crosstraining.data.model.Routine
import com.fractanomics.crosstraining.data.model.SessionBlock
import com.fractanomics.crosstraining.data.model.SessionWithBlocks
import com.fractanomics.crosstraining.util.ExerciseTargetMetric
import com.fractanomics.crosstraining.util.RoutineTargetCodec
import com.fractanomics.crosstraining.util.STANDALONE_EXERCISE_SESSION_FORMAT
import com.fractanomics.crosstraining.util.SetAnalyticsPolicy
import java.time.LocalDate

/**
 * KPIs for one occurrence of a block that targets a given exercise: the
 * weight of every set plus the derived average, top and moved volume
 * (tonnage). Warm-up, feeder, and failed (missed) sets are excluded from
 * the numbers but kept in [sets] so the UI can still display them.
 * Extension sub-bout rows (drop sets, rest-pause mini-sets) contribute to
 * [volume] (tonnage) without diluting [average] or inflating primary set counts.
 */
data class BlockPerformance(
    val date: LocalDate,
    val sessionId: Long,
    val sessionTitle: String,
    val block: SessionBlock,
    val sets: List<BlockSet>
) {
    /** Primary working sets (excludes warm-up, feeder, missed lifts, and extension sub-bouts). */
    val workingSets: List<BlockSet> = SetAnalyticsPolicy.primaryWorkingSets(sets)
    /** All sets contributing to working tonnage (primary working sets + extension sub-bouts). */
    val tonnageSets: List<BlockSet> = SetAnalyticsPolicy.tonnageSets(sets)
    val workingSetValues: List<Double> = run {
        val primary = workingSets.mapNotNull { s ->
            s.weight?.takeIf { it > 0.0 } ?: s.metricValue?.takeIf { it > 0.0 }
        }
        if (primary.isNotEmpty()) {
            primary
        } else {
            val explicitRepsMetric = RoutineTargetCodec.decodeLogMetricHeader(block.notes) == ExerciseTargetMetric.REPS
            val isSingleBlankPlaceholder = workingSets.size == 1 && workingSets[0].reps <= 1 && !explicitRepsMetric
            if (isSingleBlankPlaceholder) emptyList()
            else workingSets.filter { it.reps > 0 }.map { it.reps.toDouble() }
        }
    }

    /** Heaviest working set (or best metric/rep value). */
    val top: Double? = workingSetValues.maxOrNull()

    /** Mean over primary working sets (unpolluted by drop-set / rest-pause sub-bouts). */
    val average: Double? = workingSetValues.takeIf { it.isNotEmpty() }?.average()

    /** Total load moved (Σ weight × reps) over working sets + extension sub-bouts; null for unloaded blocks. */
    val volume: Double? = tonnageSets
        .mapNotNull { s -> s.weight?.takeIf { it > 0.0 }?.let { it * s.reps } }
        .takeIf { it.isNotEmpty() }
        ?.sum()
}

/** One training day, aggregated over every (filtered) block on that date. */
data class DayPerformance(
    val date: LocalDate,
    val top: Double,
    val average: Double,
    val volume: Double?
)

/** All block occurrences targeting [exerciseId], oldest first. */
fun List<SessionWithBlocks>.blockPerformances(exerciseId: Long): List<BlockPerformance> =
    performances { it.mainExerciseId == exerciseId }

/** All block occurrences performing routine [routineId] or matching routine [routine], oldest first. */
fun List<SessionWithBlocks>.routineBlockPerformances(routineId: Long, routine: Routine? = null): List<BlockPerformance> =
    performances { b ->
        if (b.format.equals(STANDALONE_EXERCISE_SESSION_FORMAT, ignoreCase = true)) {
            return@performances false
        }
        if (b.routineId != null) {
            return@performances b.routineId == routineId
        }
        routine != null && routine.name.isNotBlank() && (
            b.subBlock.equals(routine.name, ignoreCase = true) ||
                b.name.equals(routine.name, ignoreCase = true)
            )
    }

/** Attribution metadata connecting a [RepMax] record to the block and session where it was achieved. */
data class RepMaxAttribution(
    val blockTitle: String?,
    val formattedLabel: String
)

/**
 * Resolves a human-readable attribution label for [repMax], e.g.
 * `"Achieved in Clean Complex · 14 Nov"` when linked to a logged block/session or `"14 Nov"` otherwise.
 */
fun resolveRepMaxAttribution(
    repMax: RepMax,
    sessions: List<SessionWithBlocks>,
    routines: List<Routine>,
    exerciseName: String = ""
): RepMaxAttribution {
    val dateLabel = repMax.date.formatShort()
    val linkedSession = repMax.sessionId?.let { sid ->
        sessions.firstOrNull { it.session.id == sid }
    }
    val linkedBlock = repMax.blockId?.let { bid ->
        linkedSession?.blocks?.firstOrNull { it.block.id == bid }?.block
            ?: sessions.asSequence().flatMap { it.blocks.asSequence() }.firstOrNull { it.block.id == bid }?.block
    } ?: linkedSession?.blocks?.firstOrNull { bws ->
        bws.block.mainExerciseId == repMax.exerciseId ||
            RoutineTargetCodec.parseExerciseIdsPreservingOrder(bws.block.exerciseIdsCsv).contains(repMax.exerciseId)
    }?.block

    val blockTitle = linkedBlock?.let { sb ->
        sb.subBlock.trim().takeIf { it.isNotEmpty() }
            ?: sb.routineId?.let { rid -> routines.firstOrNull { it.id == rid }?.name?.trim() }?.takeIf { it.isNotEmpty() }
            ?: sb.name.trim().takeIf { it.isNotEmpty() && !it.equals(exerciseName.trim(), ignoreCase = true) }
    } ?: linkedSession?.session?.title?.trim()?.takeIf { it.isNotEmpty() }

    val formattedLabel = if (!blockTitle.isNullOrBlank()) {
        "Achieved in $blockTitle · $dateLabel"
    } else {
        dateLabel
    }
    return RepMaxAttribution(blockTitle = blockTitle, formattedLabel = formattedLabel)
}

private fun List<SessionWithBlocks>.performances(
    match: (SessionBlock) -> Boolean
): List<BlockPerformance> =
    flatMap { sw ->
        sw.blocks
            .filter { match(it.block) }
            .map { bws ->
                BlockPerformance(
                    date = sw.session.date,
                    sessionId = sw.session.id,
                    sessionTitle = sw.session.title,
                    block = bws.block,
                    sets = bws.sets.sortedBy { it.position }
                )
            }
    }.sortedWith(compareBy({ it.date }, { it.sessionId }, { it.block.position }))

/** Collapse block performances into one point per training day, oldest first. */
fun List<BlockPerformance>.byDay(): List<DayPerformance> =
    groupBy { it.date }
        .mapNotNull { (date, blocks) ->
            val values = blocks.flatMap { it.workingSetValues }
            if (values.isEmpty()) return@mapNotNull null
            DayPerformance(
                date = date,
                top = values.max(),
                average = values.average(),
                volume = blocks.mapNotNull { it.volume }.takeIf { it.isNotEmpty() }?.sum()
            )
        }
        .sortedBy { it.date }

/** Formats a [BlockSet] badge token for History and Progress drill-down tables. */
internal fun formatBlockSetToken(
    set: BlockSet,
    blockNotes: String? = null,
    exercise: Exercise? = null
): String {
    val w = set.weight?.takeIf { it > 0.0 }
    val m = set.metricValue?.takeIf { it > 0.0 }
    val core = when {
        w != null -> "${w.trimmed()}×${set.reps}"
        m != null -> {
            val resolved = RoutineTargetCodec.resolveSessionBlockMetric(blockNotes, listOf(set), exercise)
            val unitSuffix = when (resolved) {
                ExerciseTargetMetric.CALORIES -> " cal"
                ExerciseTargetMetric.TIME_SECONDS -> "s"
                ExerciseTargetMetric.METERS -> "m"
                ExerciseTargetMetric.REPS -> ""
            }
            "${m.trimmed()}$unitSuffix"
        }
        else -> "${set.reps} reps"
    }
    val prefix = if (set.isWarmup) "wu " else ""
    val suffix = if (set.isFailed) " ✗" else ""
    return "$prefix$core$suffix"
}

/** Per-block projection for bodyweight-enabled exercises on ProgressScreen. */
data class BodyweightBlockProjection(
    val blockPerformance: BlockPerformance,
    val workingValues: List<Double>,
    val assistedBaselineValues: List<Double>,
    val assistedBandLabels: List<String>,
    val top: Double?,
    val average: Double?,
    val volume: Double?,
    val bodyWeightKgSnapshot: Double?,
    val isLegacyNoBw: Boolean,
    val hasOnlyAssistedSets: Boolean
)

/**
 * Evaluates a single [BlockPerformance] under [mode] (`TOTAL_LOAD` or `ADDED_LOAD`).
 * - `ASSIST` sets are excluded from [workingValues] / [top] / [average] / [volume].
 * - When [includeAssistedBands] is true, `ASSIST` sets emit into [assistedBaselineValues]
 *   at the BW baseline (in `TOTAL_LOAD`) or `0.0` (in `ADDED_LOAD`).
 * - Pure BW sets (`added == 0`) emit `0.0` in `ADDED_LOAD` mode (never mixing reps and kg).
 * - Untouched legacy sets (`bodyWeightKgSnapshot == null`) emit `0.0` with [isLegacyNoBw] = true.
 */
fun BlockPerformance.evaluateBodyweightPerformance(
    mode: com.fractanomics.crosstraining.data.analytics.BodyweightProgressMetricMode,
    includeAssistedBands: Boolean,
    weightUnit: String?
): BodyweightBlockProjection {
    val unassistedSets = workingSets.filter {
        it.bandMode != com.fractanomics.crosstraining.data.model.BandModifierMode.ASSIST
    }
    val assistedSets = workingSets.filter {
        it.bandMode == com.fractanomics.crosstraining.data.model.BandModifierMode.ASSIST
    }

    fun loadForSet(s: BlockSet): Double {
        val bwSnapshot = s.bodyWeightKgSnapshot
        val added = com.fractanomics.crosstraining.data.analytics.BodyweightLoadAnalytics.normalizedAddedLoad(s.weight)
        return when (mode) {
            com.fractanomics.crosstraining.data.analytics.BodyweightProgressMetricMode.TOTAL_LOAD ->
                if (bwSnapshot != null) {
                    com.fractanomics.crosstraining.data.analytics.BodyweightLoadAnalytics
                        .computeEffectiveLoad(bwSnapshot, added, weightUnit)?.toDouble() ?: 0.0
                } else {
                    added
                }
            com.fractanomics.crosstraining.data.analytics.BodyweightProgressMetricMode.ADDED_LOAD -> added
        }
    }

    val primaryValues = unassistedSets.map(::loadForSet)
    val assistedValues = if (includeAssistedBands) {
        assistedSets.map { s ->
            when (mode) {
                com.fractanomics.crosstraining.data.analytics.BodyweightProgressMetricMode.TOTAL_LOAD ->
                    s.bodyWeightKgSnapshot?.let {
                        com.fractanomics.crosstraining.data.analytics.BodyweightLoadAnalytics
                            .kgToDisplayUnit(java.math.BigDecimal.valueOf(it), weightUnit).toDouble()
                    } ?: 0.0
                com.fractanomics.crosstraining.data.analytics.BodyweightProgressMetricMode.ADDED_LOAD -> 0.0
            }
        }
    } else {
        emptyList()
    }
    val assistedLabels = if (includeAssistedBands) {
        assistedSets.mapNotNull {
            com.fractanomics.crosstraining.data.analytics.BodyweightLoadAnalytics.formatBandTag(it.bandMode, it.bandLabel)
        }
    } else {
        emptyList()
    }

    val tonnageTotal = tonnageSets
        .filter { it.bandMode != com.fractanomics.crosstraining.data.model.BandModifierMode.ASSIST && it.reps > 0 }
        .fold(java.math.BigDecimal.ZERO) { acc, s ->
            acc.add(java.math.BigDecimal.valueOf(loadForSet(s)).multiply(java.math.BigDecimal.valueOf(s.reps.toLong())))
        }
    val volumeVal = if (unassistedSets.isEmpty()) {
        null
    } else {
        tonnageTotal.setScale(1, java.math.RoundingMode.HALF_UP).toDouble()
    }

    val primarySnapshot = unassistedSets.firstOrNull { it.bodyWeightKgSnapshot != null }?.bodyWeightKgSnapshot
        ?: workingSets.firstOrNull { it.bodyWeightKgSnapshot != null }?.bodyWeightKgSnapshot
    val isLegacy = workingSets.isNotEmpty() && workingSets.all { it.bodyWeightKgSnapshot == null }
    val onlyAssisted = workingSets.isNotEmpty() && unassistedSets.isEmpty() && assistedSets.isNotEmpty()

    return BodyweightBlockProjection(
        blockPerformance = this,
        workingValues = primaryValues,
        assistedBaselineValues = assistedValues,
        assistedBandLabels = assistedLabels,
        top = primaryValues.maxOrNull(),
        average = primaryValues.takeIf { it.isNotEmpty() }?.average(),
        volume = volumeVal,
        bodyWeightKgSnapshot = primarySnapshot,
        isLegacyNoBw = isLegacy,
        hasOnlyAssistedSets = onlyAssisted
    )
}

