package com.fractanomics.crosstraining.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fractanomics.crosstraining.data.model.DropKind
import com.fractanomics.crosstraining.data.model.ExecutionTag
import com.fractanomics.crosstraining.data.model.ExerciseSetSetup
import com.fractanomics.crosstraining.data.model.LoggedSetMetadata
import com.fractanomics.crosstraining.data.model.PausedBoutKind
import com.fractanomics.crosstraining.data.model.PrescribedSet
import com.fractanomics.crosstraining.data.model.SetRole
import com.fractanomics.crosstraining.data.model.StructuralModifier
import com.fractanomics.crosstraining.ui.components.EphemeralMicroTimer
import com.fractanomics.crosstraining.ui.components.MicroTimerMode
import com.fractanomics.crosstraining.ui.components.MicroTimerReducer
import com.fractanomics.crosstraining.ui.components.MicroTimerState
import com.fractanomics.crosstraining.ui.draft.ActiveWorkoutDraftCodec
import com.fractanomics.crosstraining.ui.trimmed
import com.fractanomics.crosstraining.util.AvailableBlockCodec
import com.fractanomics.crosstraining.util.DailyRoutineTimerSpec
import com.fractanomics.crosstraining.util.LoadAnchorResolver
import com.fractanomics.crosstraining.util.SetSetupCodec
import com.fractanomics.crosstraining.util.SetSetupSummaryFormatter

/**
 * Mutable observable state for a single live-logged sub-bout row (drop step, rest-pause,
 * myo-rep, or cluster mini-set) nested under a primary set index.
 */
@Stable
internal class LoggedSubBoutState(
    val subKind: String, // "DROP", "MECH_DROP", "RP", "MYO", "CLUSTER"
    val subIndex: Int,   // 1-based within parent set
    val targetLabel: String,
    val intraRestSec: Int? = null,
    val dropPercent: Double? = null,
    initialWeight: String = "",
    initialReps: String = "",
    initialDone: Boolean = false,
    /** Persisted metadata of a hydrated (history-edit) sub-bout row; preserved verbatim on save. */
    val originalMeta: LoggedSetMetadata? = null,
    /** User-authored note on a hydrated sub-bout row (without the `[set_meta=]` header). */
    val cleanNote: String = ""
) {
    var weight by mutableStateOf(initialWeight)
    var reps by mutableStateOf(initialReps)
    var isDone by mutableStateOf(initialDone)
}

/** Primary-set arrays + synthesized setup rebuilt from persisted `[set_meta=]` rows (history edit). */
internal class ReconstructedStructuredSets(
    val setup: ExerciseSetSetup,
    val weights: List<String>,
    val perSetReps: List<Int>,
    val repsInputs: List<String>,
    val groupIndices: List<Int?>,
    val warmupFlags: List<Boolean>,
    val failedFlags: List<Boolean>,
    val setNotes: List<String>,
    val bandModes: List<com.fractanomics.crosstraining.data.model.BandModifierMode>,
    val bandLabels: List<String?>,
    val subBoutsBySetIndex: Map<Int, List<LoggedSubBoutState>>
)

/**
 * Rebuilds a structured set setup (primary sets + nested sub-bouts) from persisted block rows so a
 * logged Bodybuilding / Heavy Duty exercise can be edited in History. Returns null when the seed
 * carries no `[set_meta=]` rows. Sub-bouts start Done only in History edit mode ([isEditMode]);
 * Copy Today (live logging) starts them un-done.
 */
internal fun reconstructStructuredSetsFromSeed(
    exSeed: com.fractanomics.crosstraining.util.HydratedBlockExerciseSeed,
    isEditMode: Boolean = true
): ReconstructedStructuredSets? {
    if (exSeed.weights.isEmpty()) return null
    if (exSeed.setNotes.none { it.contains("[set_meta=", ignoreCase = true) }) return null

    val prescribed = mutableListOf<PrescribedSet>()
    val weights = mutableListOf<String>()
    val perSetReps = mutableListOf<Int>()
    val repsInputs = mutableListOf<String>()
    val warmupFlags = mutableListOf<Boolean>()
    val failedFlags = mutableListOf<Boolean>()
    val setNotes = mutableListOf<String>()
    val bandModes = mutableListOf<com.fractanomics.crosstraining.data.model.BandModifierMode>()
    val bandLabels = mutableListOf<String?>()
    val subBouts = linkedMapOf<Int, MutableList<LoggedSubBoutState>>()
    val groupToPrimaryIdx = mutableMapOf<Int, Int>()
    var lastPrimaryIdx = -1

    for (i in exSeed.weights.indices) {
        val rawNote = exSeed.setNotes.getOrNull(i).orEmpty()
        val meta = SetSetupCodec.decodeSetMeta(rawNote)
        val clean = SetSetupCodec.stripSetMeta(rawNote)
        val w = exSeed.weights.getOrNull(i) ?: 0.0
        val r = exSeed.perSetReps.getOrNull(i) ?: exSeed.defaultReps
        val groupIdx = exSeed.groupIndices.getOrNull(i)?.takeIf { it > 0 }
        if (meta != null && meta.isSubBout && lastPrimaryIdx >= 0) {
            val parentIdx = groupIdx?.let { groupToPrimaryIdx[it] } ?: lastPrimaryIdx
            val list = subBouts.getOrPut(parentIdx) { mutableListOf() }
            val subKind = meta.subKind.orEmpty().uppercase()
            val subIndex = meta.subIndex ?: (list.size + 1)
            val label = when (subKind) {
                "DROP" -> "Drop $subIndex"
                "MECH_DROP" -> "Mech Drop $subIndex"
                "RP" -> "Rest-Pause $subIndex"
                "MYO" -> "Myo $subIndex"
                "CLUSTER" -> "Cluster $subIndex"
                else -> "$subKind $subIndex"
            }
            list += LoggedSubBoutState(
                subKind = subKind,
                subIndex = subIndex,
                targetLabel = label,
                initialWeight = if (w > 0.0) w.trimmed() else "",
                initialReps = if (r > 0) r.toString() else "",
                initialDone = isEditMode,
                originalMeta = meta,
                cleanNote = clean
            )
            continue
        }
        val pIdx = prescribed.size
        val isWarm = exSeed.warmupFlags.getOrElse(i) { false }
        val role = meta?.role ?: if (isWarm) SetRole.WARM_UP else SetRole.WORKING
        val effort = if (meta != null && (meta.rir != null || meta.beyondFailure)) {
            com.fractanomics.crosstraining.data.model.EffortTarget(
                rir = meta.rir,
                beyondFailure = meta.beyondFailure
            )
        } else {
            null
        }
        prescribed += PrescribedSet(
            id = "edit_${pIdx + 1}",
            role = role,
            reps = com.fractanomics.crosstraining.data.model.RepTarget.Fixed(r.coerceAtLeast(1)),
            effort = effort,
            tempo = meta?.tempo?.let { com.fractanomics.crosstraining.data.model.TempoTarget.parseOrNull(it) },
            executionTags = meta?.tags.orEmpty().map { ExecutionTag.Unknown(it) },
            unknownRoleToken = meta?.unknownRoleToken
        )
        if (groupIdx != null) groupToPrimaryIdx[groupIdx] = pIdx
        lastPrimaryIdx = pIdx
        weights += if (w > 0.0) w.trimmed() else ""
        perSetReps += r.coerceAtLeast(1)
        repsInputs += if (r > 0) r.toString() else ""
        warmupFlags += isWarm || role.isWarmupOrFeeder
        failedFlags += exSeed.failedFlags.getOrElse(i) { false }
        setNotes += rawNote
        bandModes += exSeed.bandModes.getOrNull(i)
            ?: com.fractanomics.crosstraining.data.model.BandModifierMode.NONE
        bandLabels += exSeed.bandLabels.getOrNull(i)
    }
    if (prescribed.isEmpty()) return null
    return ReconstructedStructuredSets(
        setup = ExerciseSetSetup(
            pattern = com.fractanomics.crosstraining.data.model.SetPattern.CUSTOM,
            sets = prescribed
        ),
        weights = weights,
        perSetReps = perSetReps,
        repsInputs = repsInputs,
        // Group indices are regenerated positionally on save so primary rows and their sub-bouts
        // always share a consistent, collision-free `groupIndex`.
        groupIndices = List(prescribed.size) { null },
        warmupFlags = warmupFlags,
        failedFlags = failedFlags,
        setNotes = setNotes,
        bandModes = bandModes,
        bandLabels = bandLabels,
        subBoutsBySetIndex = subBouts
    )
}

/** Logged `[set_meta=]` metadata describing a prescribed primary set (role, effort, tempo, tags). */
internal fun prescribedSetLogMetadata(prescribed: PrescribedSet): LoggedSetMetadata = LoggedSetMetadata(
    role = prescribed.role,
    rir = prescribed.effort?.rir,
    beyondFailure = prescribed.effort?.beyondFailure == true,
    tempo = prescribed.tempo?.format(),
    tags = prescribed.executionTags.map(SetSetupSummaryFormatter::formatExecutionTagMetaToken)
)

/** Drops the prescribed set at [index] (no-op when out of range). */
internal fun removePrescribedSetAt(setup: ExerciseSetSetup, index: Int): ExerciseSetSetup =
    if (index !in setup.sets.indices) setup
    else setup.copy(sets = setup.sets.filterIndexed { i, _ -> i != index })

/** Re-inserts [set] at [index] (clamped), the inverse of [removePrescribedSetAt]. */
internal fun restorePrescribedSetAt(setup: ExerciseSetSetup, index: Int, set: PrescribedSet): ExerciseSetSetup {
    val next = setup.sets.toMutableList()
    next.add(index.coerceIn(0, next.size), set)
    return setup.copy(sets = next)
}

internal object SubBoutSnapshotCodec {

    fun encode(map: Map<Int, List<LoggedSubBoutState>>): String? {
        if (map.isEmpty()) return null
        val sb = StringBuilder(128)
        sb.append('{')
        var firstEntry = true
        map.forEach { (setIdx, list) ->
            if (list.isEmpty()) return@forEach
            if (!firstEntry) sb.append(',')
            firstEntry = false
            ActiveWorkoutDraftCodec.writeString(sb, setIdx.toString())
            sb.append(":[")
            list.forEachIndexed { i, b ->
                if (i > 0) sb.append(',')
                sb.append('{')
                ActiveWorkoutDraftCodec.writeKV(sb, "k", b.subKind, first = true)
                ActiveWorkoutDraftCodec.writeKVInt(sb, "i", b.subIndex)
                ActiveWorkoutDraftCodec.writeKV(sb, "lbl", b.targetLabel)
                b.intraRestSec?.let { ActiveWorkoutDraftCodec.writeKVInt(sb, "ir", it) }
                b.dropPercent?.let {
                    sb.append(",\"dp\":").append(it)
                }
                ActiveWorkoutDraftCodec.writeKV(sb, "w", b.weight)
                ActiveWorkoutDraftCodec.writeKV(sb, "r", b.reps)
                if (b.isDone) sb.append(",\"d\":true")
                sb.append('}')
            }
            sb.append(']')
        }
        sb.append('}')
        return if (firstEntry) null else sb.toString()
    }

    fun decode(raw: String?): Map<Int, List<LoggedSubBoutState>> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = ActiveWorkoutDraftCodec.parseJsonRoot(raw) as? Map<*, *> ?: return emptyMap()
            val out = linkedMapOf<Int, List<LoggedSubBoutState>>()
            root.forEach { (k, v) ->
                val idx = (k as? String)?.toIntOrNull() ?: return@forEach
                val arr = v as? List<*> ?: return@forEach
                val items = arr.mapNotNull { el ->
                    val m = el as? Map<*, *> ?: return@mapNotNull null
                    LoggedSubBoutState(
                        subKind = (m["k"] as? String).orEmpty().ifBlank { "RP" },
                        subIndex = (m["i"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 1,
                        targetLabel = (m["lbl"] as? String).orEmpty(),
                        intraRestSec = (m["ir"] as? Number)?.toInt()?.takeIf { it > 0 },
                        dropPercent = (m["dp"] as? Number)?.toDouble()?.takeIf { it.isFinite() },
                        initialWeight = (m["w"] as? String).orEmpty(),
                        initialReps = (m["r"] as? String).orEmpty(),
                        initialDone = (m["d"] as? Boolean) ?: false
                    )
                }
                if (items.isNotEmpty()) out[idx] = items
            }
            out
        }.getOrDefault(emptyMap())
    }

    fun seedFromSetup(setup: ExerciseSetSetup): Map<Int, List<LoggedSubBoutState>> {
        val out = linkedMapOf<Int, List<LoggedSubBoutState>>()
        setup.sets.forEachIndexed { idx, s ->
            when (val mod = s.structuralModifier) {
                is StructuralModifier.PausedBouts -> {
                    val code = when (mod.kind) {
                        PausedBoutKind.REST_PAUSE -> "RP"
                        PausedBoutKind.MYO_REPS -> "MYO"
                        PausedBoutKind.CLUSTER -> "CLUSTER"
                    }
                    out[idx] = (1..mod.boutCount).map { n ->
                        val repHint = mod.targetRepsPerBout?.let { " · $it reps" }.orEmpty()
                        LoggedSubBoutState(
                            subKind = code,
                            subIndex = n,
                            targetLabel = "${mod.kind.shortTag} $n (${mod.intraRestSec}s)$repHint",
                            intraRestSec = mod.intraRestSec
                        )
                    }
                }
                is StructuralModifier.LoadSteps -> {
                    val code = when (mod.kind) {
                        DropKind.DROP_SET -> "DROP"
                        DropKind.MECHANICAL_DROP -> "MECH_DROP"
                    }
                    out[idx] = mod.steps.mapIndexed { sIdx, step ->
                        val detail = when {
                            step.dropPercent != null -> "-${SetSetupSummaryFormatter.formatNum(step.dropPercent)}%"
                            step.stageCue.isNotBlank() -> step.stageCue
                            else -> "Strip"
                        }
                        LoggedSubBoutState(
                            subKind = code,
                            subIndex = sIdx + 1,
                            targetLabel = "${mod.kind.shortTag} ${sIdx + 1} ($detail)",
                            intraRestSec = mod.transitionSec.takeIf { it > 0 },
                            dropPercent = step.dropPercent
                        )
                    }
                }
                else -> Unit
            }
        }
        return out
    }
}

/**
 * Pure policy for auto-starting the card-local `SET_REST` micro-timer when a set completes.
 * Suppressed when Wave Timer overrides rest or when the main Continuous Timer is linked and active
 * for the workout. Intra-set timers (`INTRA_PAUSE`, `STATIC_HOLD`) are intentionally unaffected.
 */
internal fun shouldAutoStartInlineSetRest(
    nextDone: Boolean,
    allSubBoutsDone: Boolean,
    restSec: Int?,
    waveTimerOn: Boolean,
    mainTimerActive: Boolean
): Boolean = nextDone && !waveTimerOn && !mainTimerActive && allSubBoutsDone && restSec != null && restSec > 0

/**
 * Adaptive full-width structured set logging UI rendered inside `SimplifiedExerciseLogCard`
 * whenever an exercise has an advanced [ExerciseSetSetup] active.
 *
 * Keeps straight/legacy exercises on the existing 2–3 column tile grid untouched.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StructuredSetSetupLogSection(
    exState: LoadedAvailableBlockExerciseState,
    blockState: LoadedAvailableBlockState,
    setup: ExerciseSetSetup,
    weightUnit: String,
    waveTimerOn: Boolean,
    mainTimerActive: Boolean = false,
    onShowUndoSnackbar: (String, () -> Unit) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val isEditMode = blockState.isEditMode
    var microTimer by remember(exState) { mutableStateOf(MicroTimerState()) }
    val resolveBwKg = com.fractanomics.crosstraining.ui.components.LocalBodyWeightKgResolver.current
    val saveTodayWeighIn = com.fractanomics.crosstraining.ui.components.LocalSaveTodayWeighIn.current
    var showBwOverrideDialog by remember { mutableStateOf(false) }
    var activeBandSetIdx by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(exState, exState.usesBodyWeight, blockState.isEditMode) {
        if (exState.usesBodyWeight && !blockState.isEditMode && exState.bodyWeightKgSnapshot == null) {
            exState.bodyWeightKgSnapshot = resolveBwKg(java.time.LocalDate.now())
        }
    }

    val loggedWeights: List<Double?> = setup.sets.indices.map { idx ->
        AvailableBlockCodec.normalizedPositiveWeight(exState.weights.getOrNull(idx).orEmpty())
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (exState.usesBodyWeight) {
            com.fractanomics.crosstraining.ui.components.BodyweightBlockBanner(
                bodyWeightKgSnapshot = exState.bodyWeightKgSnapshot,
                weightUnit = weightUnit,
                isOverridden = exState.isBodyWeightOverridden,
                onClick = { showBwOverrideDialog = true },
                modifier = Modifier.fillMaxWidth()
            )
        }
        // Decoupled Ephemeral Micro-Timer leaf (independent of global TimerEngine)
        if (!isEditMode) {
            EphemeralMicroTimer(
                state = microTimer,
                onStateChange = { microTimer = it }
            )
        }

        val (line1, line2) = remember(setup) { SetSetupSummaryFormatter.formatCollapsedLines(setup) }
        Text(
            text = if (line2 != null) "$line1 · $line2" else line1,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        setup.sets.forEachIndexed { idx, prescribed ->
            val isWarmupOrFeeder = prescribed.role.isWarmupOrFeeder
            val isDone = exState.completedSetFlags.getOrElse(idx) { false }
            val subBouts = exState.subBoutsBySetIndex[idx].orEmpty()
            val suggestion = LoadAnchorResolver.resolveSuggestion(
                setIndex = idx,
                set = prescribed,
                allSets = setup.sets,
                loggedWeights = loggedWeights,
                recorded1Rm = exState.recorded1RmWeight,
                lastSessionTopWeight = exState.lastSessionTopWeight,
                unit = weightUnit
            )
            val cardBg = if (isWarmupOrFeeder) {
                MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.7f)
            } else {
                MaterialTheme.colorScheme.surface
            }
            val isFailedSet = exState.failedFlags.getOrElse(idx) { false }
            val showDoneHighlight = isDone && !isEditMode
            val borderColor = when {
                isFailedSet -> MaterialTheme.colorScheme.error
                showDoneHighlight -> MaterialTheme.colorScheme.tertiary
                prescribed.role == SetRole.TOP -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outlineVariant
            }

            OutlinedCard(
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    if (prescribed.role == SetRole.TOP || showDoneHighlight || isFailedSet) 1.5.dp else 1.dp,
                    borderColor
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(color = cardBg, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Header row: Role pill, target summary, suggestion chip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "#${idx + 1}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val (bg, fg) = liveRoleColors(prescribed.role)
                                Surface(shape = RoundedCornerShape(6.dp), color = bg) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    ) {
                                        Icon(liveRoleIcon(prescribed.role), contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = prescribed.role.shortTag,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = fg
                                        )
                                    }
                                }
                                val effortText = prescribed.effort?.let { ef ->
                                    if (ef.beyondFailure) " @Fail+"
                                    else if (ef.isFailure) " @Fail"
                                    else ef.rir?.let { " RIR ${SetSetupSummaryFormatter.formatNum(it)}" }.orEmpty()
                                }.orEmpty()
                                Text(
                                    text = "${SetSetupSummaryFormatter.formatRepTarget(prescribed.reps)} reps$effortText",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val restBadgeText = when {
                                    prescribed.restSec != null && prescribed.restSec > 0 ->
                                        "Rest ${DailyRoutineTimerSpec.formatSecondsMmSs(prescribed.restSec)}"
                                    prescribed.restSec == null && mainTimerActive && !waveTimerOn ->
                                        "Rest 3:00 (Auto)"
                                    else -> null
                                }
                                if (restBadgeText != null) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (mainTimerActive) {
                                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHighest
                                        }
                                    ) {
                                        Text(
                                            text = restBadgeText,
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.Medium,
                                            color = if (mainTimerActive) {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                prescribed.tempo?.let { t ->
                                    Text(
                                        text = t.format(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // 1-Tap Load Anchor Suggestion chip (never overwrites manual entries)
                        if (suggestion != null) {
                            val currentWeightText = exState.weights.getOrNull(idx).orEmpty().trim()
                            val suggestedVal = suggestion.suggestedWeight
                            if (suggestedVal != null && currentWeightText.isEmpty()) {
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        exState.ensureIndex(idx)
                                        exState.weights[idx] = SetSetupSummaryFormatter.formatNum(suggestedVal)
                                        blockState.mutationCount += 1
                                    },
                                    label = {
                                        Text(
                                            suggestion.hintText,
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
                                        )
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            } else {
                                Text(
                                    text = suggestion.hintText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Primary inputs: Weight, Reps, Check ✓
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = exState.weights.getOrNull(idx).orEmpty(),
                                onValueChange = { v ->
                                    exState.ensureIndex(idx)
                                    exState.weights[idx] = if (exState.usesBodyWeight) {
                                        com.fractanomics.crosstraining.ui.components.sanitizeNonNegativeDecimalInput(v)
                                    } else {
                                        v
                                    }
                                    blockState.mutationCount += 1
                                    if (isEditMode) {
                                        blockState.syncNonOverriddenPrWeightsFor(exState.exerciseId, exState.exerciseName)
                                    }
                                },
                                label = { Text(if (exState.usesBodyWeight) "+$weightUnit" else weightUnit) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = exState.repsInputs.getOrNull(idx).orEmpty(),
                                onValueChange = { v ->
                                    exState.ensureIndex(idx)
                                    exState.repsInputs[idx] = v
                                    v.toIntOrNull()?.takeIf { it > 0 }?.let { exState.perSetReps[idx] = it }
                                    blockState.mutationCount += 1
                                    if (isEditMode) {
                                        blockState.syncNonOverriddenPrWeightsFor(exState.exerciseId, exState.exerciseName)
                                    }
                                },
                                label = { Text("Reps") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                modifier = Modifier.weight(0.9f)
                            )
                            if (isEditMode) {
                                SetFlagPill(
                                    label = "F",
                                    description = "Failed set",
                                    selected = isFailedSet,
                                    isErrorStyle = true,
                                    onClick = { blockState.toggleSetFailed(exState, idx) }
                                )
                                if (setup.sets.size > 1) {
                                    IconButton(
                                        onClick = {
                                            // Remove the logged row first; only drop the prescribed set when the
                                            // row removal succeeded so `setSetup.sets` stays index-aligned with
                                            // `weights`. Undo re-inserts just this prescribed set (not a stale
                                            // whole-setup snapshot) so interleaved add/remove edits survive.
                                            val snap = blockState.removeSet(exState, idx) ?: return@IconButton
                                            exState.setSetup = removePrescribedSetAt(exState.setSetup ?: setup, idx)
                                            onShowUndoSnackbar("Removed Set #${idx + 1}") {
                                                exState.setSetup = exState.setSetup?.let {
                                                    restorePrescribedSetAt(it, snap.setIndex, prescribed)
                                                }
                                                blockState.restoreRemovedSet(exState, snap)
                                            }
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "Remove set #${idx + 1}",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            } else Button(
                                onClick = {
                                    exState.ensureIndex(idx)
                                    val nextDone = !isDone
                                    exState.completedSetFlags[idx] = nextDone
                                    // Preserve semantic invariant: muscular failure NEVER sets isFailed = true
                                    exState.warmupFlags[idx] = prescribed.role.isWarmupOrFeeder
                                    exState.failedFlags[idx] = false
                                    val meta = prescribedSetLogMetadata(prescribed)
                                    exState.setNotes[idx] = SetSetupCodec.encodeSetNotesWithMeta(
                                        cleanNote = exState.setNotes.getOrNull(idx).orEmpty(),
                                        meta = meta
                                    )
                                    blockState.mutationCount += 1

                                    // Auto-start SET_REST only when Wave timer is OFF, main workout timer is inactive, and all sub-bouts are done
                                    val allSubBoutsDone = subBouts.all { it.isDone }
                                    val restSec = prescribed.restSec
                                    if (shouldAutoStartInlineSetRest(
                                            nextDone = nextDone,
                                            allSubBoutsDone = allSubBoutsDone,
                                            restSec = restSec,
                                            waveTimerOn = waveTimerOn,
                                            mainTimerActive = mainTimerActive
                                        )
                                    ) {
                                        microTimer = MicroTimerReducer.start(
                                            mode = MicroTimerMode.SET_REST,
                                            label = "Rest after Set #${idx + 1} (${prescribed.role.shortTag})",
                                            durationSeconds = restSec!!,
                                            nowElapsedMillis = SystemClock.elapsedRealtime(),
                                            targetSetIndex = idx
                                        )
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .focusProperties { canFocus = false }
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                if (isDone) {
                                    Spacer(Modifier.width(4.dp))
                                    Text("Done")
                                }
                            }
                        }

                        // Flat 1-level sub-bout rows (LoadSteps OR PausedBouts)
                        if (subBouts.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                subBouts.forEach { bout ->
                                    val isDrop = bout.subKind == "DROP" || bout.subKind == "MECH_DROP"
                                    val parentWeight = AvailableBlockCodec.normalizedPositiveWeight(
                                        exState.weights.getOrNull(idx).orEmpty()
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = bout.targetLabel,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (isDrop && bout.dropPercent != null && parentWeight != null && bout.weight.isBlank()) {
                                                    val sugDrop = LoadAnchorResolver.roundToIncrement(
                                                        parentWeight * (1.0 - bout.dropPercent / 100.0),
                                                        2.5
                                                    )
                                                    if (sugDrop > 0.0) {
                                                        Text(
                                                            text = "Tap: ${SetSetupSummaryFormatter.formatNum(sugDrop)} $weightUnit",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                            color = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.clickable {
                                                                bout.weight = SetSetupSummaryFormatter.formatNum(sugDrop)
                                                                blockState.mutationCount += 1
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                            if (isDrop) {
                                                OutlinedTextField(
                                                    value = bout.weight,
                                                    onValueChange = {
                                                        bout.weight = it
                                                        blockState.mutationCount += 1
                                                    },
                                                    label = { Text(weightUnit) },
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                    modifier = Modifier.width(72.dp)
                                                )
                                            }
                                            OutlinedTextField(
                                                value = bout.reps,
                                                onValueChange = {
                                                    bout.reps = it
                                                    blockState.mutationCount += 1
                                                },
                                                label = { Text("Reps") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                modifier = Modifier.width(68.dp)
                                            )
                                            bout.intraRestSec?.takeIf { it > 0 && !isEditMode }?.let { sec ->
                                                OutlinedButton(
                                                    onClick = {
                                                        microTimer = MicroTimerReducer.start(
                                                            mode = MicroTimerMode.INTRA_PAUSE,
                                                            label = bout.targetLabel,
                                                            durationSeconds = sec,
                                                            nowElapsedMillis = SystemClock.elapsedRealtime(),
                                                            targetSetIndex = idx
                                                        )
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .focusProperties { canFocus = false }
                                                ) {
                                                    Icon(Icons.Filled.Timer, contentDescription = "Start ${sec}s pause", modifier = Modifier.size(16.dp))
                                                }
                                            }
                                            if (!isEditMode) OutlinedButton(
                                                onClick = {
                                                    bout.isDone = !bout.isDone
                                                    blockState.mutationCount += 1
                                                    // If last sub-bout just finished, Wave timer is OFF, and main workout timer is inactive, auto-start SET_REST
                                                    val allDone = subBouts.all { it.isDone }
                                                    val restSec = prescribed.restSec
                                                    if (shouldAutoStartInlineSetRest(
                                                            nextDone = bout.isDone,
                                                            allSubBoutsDone = allDone,
                                                            restSec = restSec,
                                                            waveTimerOn = waveTimerOn,
                                                            mainTimerActive = mainTimerActive
                                                        )
                                                    ) {
                                                        microTimer = MicroTimerReducer.start(
                                                            mode = MicroTimerMode.SET_REST,
                                                            label = "Rest after Set #${idx + 1}",
                                                            durationSeconds = restSec!!,
                                                            nowElapsedMillis = SystemClock.elapsedRealtime(),
                                                            targetSetIndex = idx
                                                        )
                                                    }
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .focusProperties { canFocus = false }
                                            ) {
                                                Icon(
                                                    Icons.Filled.Check,
                                                    contentDescription = if (bout.isDone) "Sub-bout done" else "Complete sub-bout",
                                                    tint = if (bout.isDone) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Execution tags (inline chips + Static Hold trigger)
                        if (prescribed.executionTags.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                prescribed.executionTags.forEach { tag ->
                                    val isHold = tag is ExecutionTag.StaticHold
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            if (!isEditMode && tag is ExecutionTag.StaticHold) {
                                                microTimer = MicroTimerReducer.start(
                                                    mode = MicroTimerMode.STATIC_HOLD,
                                                    label = "Static Hold (${tag.zone.shortLabel})",
                                                    durationSeconds = tag.seconds,
                                                    nowElapsedMillis = SystemClock.elapsedRealtime(),
                                                    targetSetIndex = idx
                                                )
                                            }
                                        },
                                        leadingIcon = if (isHold) {
                                            { Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else {
                                            null
                                        },
                                        label = {
                                            Text(
                                                text = SetSetupSummaryFormatter.formatExecutionTagShort(tag),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .focusProperties { canFocus = false }
                                    )
                                }
                            }
                        }
                        // Bodyweight effective load caption & qualitative band chip
                        if (exState.usesBodyWeight) {
                            val eff = com.fractanomics.crosstraining.data.analytics.BodyweightLoadAnalytics
                                .computeEffectiveLoad(
                                    exState.bodyWeightKgSnapshot,
                                    AvailableBlockCodec.normalizedPositiveWeight(exState.weights.getOrNull(idx).orEmpty()),
                                    weightUnit
                                )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (eff != null) {
                                    Text(
                                        text = "= ${com.fractanomics.crosstraining.data.analytics.BodyweightLoadAnalytics.formatDecimalTrimmed(eff)} $weightUnit",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                                com.fractanomics.crosstraining.ui.components.BandModifierChip(
                                    bandMode = exState.bandModes.getOrNull(idx),
                                    bandLabel = exState.bandLabels.getOrNull(idx),
                                    onClick = { activeBandSetIdx = idx }
                                )
                            }
                        }
                    }
                }
            }
        }
        if (isEditMode) {
            TextButton(
                onClick = {
                    var n = setup.sets.size + 1
                    while (setup.sets.any { it.id == "edit_$n" }) n++
                    val nextId = "edit_$n"
                    exState.setSetup = setup.copy(
                        sets = setup.sets + PrescribedSet(
                            id = nextId,
                            role = SetRole.WORKING,
                            reps = com.fractanomics.crosstraining.data.model.RepTarget.Fixed(
                                exState.defaultReps.coerceAtLeast(1)
                            )
                        )
                    )
                    blockState.addSet(exState)
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Set")
            }
        }
    }

    if (showBwOverrideDialog) {
        com.fractanomics.crosstraining.ui.components.BodyweightOverrideDialog(
            currentBodyWeightKg = exState.bodyWeightKgSnapshot,
            weightUnit = weightUnit,
            isOverridden = exState.isBodyWeightOverridden,
            onDismiss = { showBwOverrideDialog = false },
            onResetToLatest = {
                blockState.resetBodyWeightToLatest(exState, resolveBwKg(java.time.LocalDate.now()))
                showBwOverrideDialog = false
            },
            onConfirm = { newBwKg, alsoSave ->
                blockState.overrideBodyWeight(exState, newBwKg)
                if (alsoSave) saveTodayWeighIn?.invoke(newBwKg)
                showBwOverrideDialog = false
            }
        )
    }

    val bandIdx = activeBandSetIdx
    if (bandIdx != null) {
        com.fractanomics.crosstraining.ui.components.BandModifierBottomSheet(
            initialMode = exState.bandModes.getOrNull(bandIdx),
            initialLabel = exState.bandLabels.getOrNull(bandIdx),
            showApplyToRemaining = bandIdx < setup.sets.lastIndex,
            onDismiss = { activeBandSetIdx = null },
            onApplyToSet = { mode, label ->
                blockState.updateSetBand(exState, bandIdx, mode, label)
                activeBandSetIdx = null
            },
            onApplyToRemaining = { mode, label ->
                blockState.applyBandToRemainingSets(exState, bandIdx, mode, label)
                activeBandSetIdx = null
            }
        )
    }
}

private fun liveRoleIcon(role: SetRole): ImageVector = when (role) {
    SetRole.WARM_UP -> Icons.Filled.Whatshot
    SetRole.FEEDER -> Icons.AutoMirrored.Filled.TrendingUp
    SetRole.TOP -> Icons.Filled.Star
    SetRole.WORKING -> Icons.Filled.FitnessCenter
    SetRole.BACK_OFF -> Icons.AutoMirrored.Filled.TrendingDown
    SetRole.AMRAP -> Icons.Filled.AllInclusive
}

@Composable
private fun liveRoleColors(role: SetRole): Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color> =
    when (role) {
        SetRole.WARM_UP, SetRole.FEEDER -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        SetRole.TOP -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        SetRole.WORKING, SetRole.BACK_OFF, SetRole.AMRAP -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    }
