package com.fractanomics.crosstraining.util

import androidx.compose.runtime.Immutable
import com.fractanomics.crosstraining.data.model.BlockSet
import com.fractanomics.crosstraining.data.model.DropKind
import com.fractanomics.crosstraining.data.model.DropStep
import com.fractanomics.crosstraining.data.model.EffortScale
import com.fractanomics.crosstraining.data.model.EffortTarget
import com.fractanomics.crosstraining.data.model.ExecutionTag
import com.fractanomics.crosstraining.data.model.ExerciseSetSetup
import com.fractanomics.crosstraining.data.model.LoadBasis
import com.fractanomics.crosstraining.data.model.LoadPrescription
import com.fractanomics.crosstraining.data.model.LoggedSetMetadata
import com.fractanomics.crosstraining.data.model.PausedBoutKind
import com.fractanomics.crosstraining.data.model.PrescribedSet
import com.fractanomics.crosstraining.data.model.RepTarget
import com.fractanomics.crosstraining.data.model.RomZone
import com.fractanomics.crosstraining.data.model.SetDefaults
import com.fractanomics.crosstraining.data.model.SetPattern
import com.fractanomics.crosstraining.data.model.SetRole
import com.fractanomics.crosstraining.data.model.StructuralModifier
import com.fractanomics.crosstraining.data.model.TempoTarget
import com.fractanomics.crosstraining.ui.draft.ActiveWorkoutDraftCodec
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Pure-Kotlin codec, scaffold factory, validator, summary formatter, load-anchor resolver,
 * and analytics policy for bodybuilding / Heavy Duty [ExerciseSetSetup] and [LoggedSetMetadata].
 *
 * Shared byte-for-byte with `mcp-server/src/schemas.ts`:
 * - Routine prescription header: `[dr_setup=<base64url-json>]`
 * - Per-alternative override key inside `[dr_alts=...]`: `"ss": { ... }` (`null` = Inherited)
 * - Logged set metadata prefix in `BlockSet.notes`: `[set_meta=<base64url-json>]`
 */
object SetSetupCodec {

    private val DR_SETUP_REGEX = Regex("""\[dr_setup=([^\]]*)]""", RegexOption.IGNORE_CASE)
    private val SET_META_REGEX = Regex("""\[set_meta=([^\]]*)]""", RegexOption.IGNORE_CASE)

    // ------------------------------------------------------------------
    // [dr_setup=<base64url-json>] Header Encode / Decode
    // ------------------------------------------------------------------

    fun encodeRoutineSetupHeader(setup: ExerciseSetSetup?): String {
        if (setup == null || setup.sets.isEmpty()) return ""
        if (!setup.isAdvanced()) return ""
        val sb = StringBuilder(256)
        writeSetupJson(sb, setup)
        val b64 = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(sb.toString().toByteArray(StandardCharsets.UTF_8))
        return "[dr_setup=$b64]"
    }

    fun decodeRoutineSetupHeader(notes: String?): ExerciseSetSetup? {
        if (notes.isNullOrBlank()) return null
        val match = DR_SETUP_REGEX.find(notes) ?: return null
        val raw = normalizeBase64Token(match.groupValues.getOrNull(1).orEmpty())
        if (raw.isEmpty()) return null
        return runCatching {
            val json = String(Base64.getUrlDecoder().decode(raw), StandardCharsets.UTF_8)
            val map = ActiveWorkoutDraftCodec.parseJsonRoot(json) as? Map<*, *> ?: return null
            parseSetupFromMap(map)
        }.getOrNull()
    }

    fun encodeSetupJsonString(setup: ExerciseSetSetup): String {
        val sb = StringBuilder(256)
        writeSetupJson(sb, setup)
        return sb.toString()
    }

    fun decodeSetupJsonString(raw: String?): ExerciseSetSetup? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val map = ActiveWorkoutDraftCodec.parseJsonRoot(raw) as? Map<*, *> ?: return null
            parseSetupFromMap(map)
        }.getOrNull()
    }

    // ------------------------------------------------------------------
    // [set_meta=<base64url-json>] BlockSet.notes Encode / Decode
    // ------------------------------------------------------------------

    fun encodeSetMetaHeader(meta: LoggedSetMetadata?): String {
        if (meta == null) return ""
        val hasContent = meta.role != SetRole.WORKING ||
            meta.unknownRoleToken != null ||
            meta.rir != null ||
            meta.beyondFailure ||
            meta.isSubBout ||
            !meta.tempo.isNullOrBlank() ||
            meta.tags.isNotEmpty()
        if (!hasContent) return ""
        val sb = StringBuilder(96)
        sb.append('{')
        var first = true
        fun sep() {
            if (!first) sb.append(',')
            first = false
        }
        val roleToken = meta.unknownRoleToken?.takeIf { it.isNotBlank() } ?: meta.role.shortTag
        sep(); writeKvStr(sb, "role", roleToken)
        meta.rir?.takeIf { it.isFinite() }?.let { sep(); writeKvDouble(sb, "rir", it) }
        if (meta.beyondFailure) { sep(); sb.append("\"bf\":true") }
        meta.subKind?.takeIf { it.isNotBlank() }?.let { sep(); writeKvStr(sb, "sub", it.trim().uppercase()) }
        meta.subIndex?.takeIf { it > 0 }?.let { sep(); sb.append("\"idx\":").append(it) }
        meta.tempo?.takeIf { it.isNotBlank() }?.let { sep(); writeKvStr(sb, "tmp", it.trim()) }
        if (meta.tags.isNotEmpty()) {
            sep()
            sb.append("\"tags\":[")
            meta.tags.forEachIndexed { i, t ->
                if (i > 0) sb.append(',')
                ActiveWorkoutDraftCodec.writeString(sb, t.trim())
            }
            sb.append(']')
        }
        sb.append('}')
        val b64 = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(sb.toString().toByteArray(StandardCharsets.UTF_8))
        return "[set_meta=$b64]"
    }

    fun decodeSetMeta(notes: String?): LoggedSetMetadata? {
        if (notes.isNullOrBlank()) return null
        val match = SET_META_REGEX.find(notes) ?: return null
        val raw = normalizeBase64Token(match.groupValues.getOrNull(1).orEmpty())
        if (raw.isEmpty()) return null
        return runCatching {
            val json = String(Base64.getUrlDecoder().decode(raw), StandardCharsets.UTF_8)
            val m = ActiveWorkoutDraftCodec.parseJsonRoot(json) as? Map<*, *> ?: return null
            val roleStr = (m["role"] as? String)?.trim()
            val parsedRole = SetRole.fromTokenOrNull(roleStr)
            val unknownRole = if (parsedRole == null && !roleStr.isNullOrBlank()) roleStr else null
            val rir = (m["rir"] as? Number)?.toDouble()?.takeIf { it.isFinite() }
            val bf = (m["bf"] as? Boolean) ?: false
            val subKind = (m["sub"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            val subIdx = (m["idx"] as? Number)?.toInt()?.takeIf { it > 0 }
            val tempo = (m["tmp"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            val tags = (m["tags"] as? List<*>)
                ?.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotEmpty) }
                .orEmpty()
            LoggedSetMetadata(
                role = parsedRole ?: SetRole.WORKING,
                rir = rir,
                beyondFailure = bf,
                subKind = subKind,
                subIndex = subIdx,
                tempo = tempo,
                tags = tags,
                unknownRoleToken = unknownRole
            )
        }.getOrNull()
    }

    fun stripSetMeta(notes: String?): String {
        if (notes.isNullOrBlank()) return ""
        return SET_META_REGEX.replace(notes, "").trim()
    }

    fun encodeSetNotesWithMeta(cleanNote: String, meta: LoggedSetMetadata?): String {
        val clean = stripSetMeta(cleanNote)
        val header = encodeSetMetaHeader(meta)
        return listOf(header, clean).filter { it.isNotBlank() }.joinToString("\n")
    }

    // ------------------------------------------------------------------
    // JSON Serialization / Parsing Helpers (Shared with DailyRoutineCodec)
    // ------------------------------------------------------------------

    internal fun writeSetupJson(sb: StringBuilder, setup: ExerciseSetSetup) {
        sb.append('{')
        sb.append("\"v\":").append(setup.schemaVersion.coerceAtLeast(1))
        val patternToken = setup.unknownPatternToken?.takeIf { it.isNotBlank() } ?: setup.pattern.name
        sb.append(','); writeKvStr(sb, "p", patternToken)
        sb.append(",\"d\":{")
        writeKvStr(sb, "lb", setup.defaults.loadBasis.name)
        sb.append(','); writeKvStr(sb, "es", setup.defaults.effortScale.name)
        setup.defaults.tempo?.let {
            sb.append(','); writeKvStr(sb, "t", it.format())
        }
        sb.append('}')
        sb.append(",\"s\":[")
        setup.sets.forEachIndexed { idx, s ->
            if (idx > 0) sb.append(',')
            writePrescribedSetJson(sb, s)
        }
        sb.append("]}")
    }

    private fun writePrescribedSetJson(sb: StringBuilder, s: PrescribedSet) {
        sb.append('{')
        writeKvStr(sb, "id", s.id)
        val roleToken = s.unknownRoleToken?.takeIf { it.isNotBlank() } ?: s.role.name
        sb.append(','); writeKvStr(sb, "r", roleToken)

        // Reps target
        sb.append(",\"rp\":{")
        when (val rp = s.reps) {
            is RepTarget.Fixed -> {
                writeKvStr(sb, "k", "F")
                sb.append(",\"n\":").append(rp.reps.coerceAtLeast(0))
            }
            is RepTarget.Range -> {
                writeKvStr(sb, "k", "R")
                sb.append(",\"mn\":").append(rp.min.coerceAtLeast(0))
                sb.append(",\"mx\":").append(rp.max.coerceAtLeast(0))
            }
            is RepTarget.Amrap -> writeKvStr(sb, "k", "A")
            is RepTarget.IsometricHold -> {
                writeKvStr(sb, "k", "H")
                sb.append(",\"sec\":").append(rp.seconds.coerceAtLeast(1))
            }
        }
        sb.append('}')

        // Load prescription (omit if default Autoregulated for compactness)
        when (val ld = s.load) {
            is LoadPrescription.Autoregulated -> Unit
            is LoadPrescription.RelativeToTop -> {
                sb.append(",\"ld\":{")
                writeKvStr(sb, "k", "TOP")
                sb.append(','); writeKvDouble(sb, "f", ld.factor)
                if (ld.displayAsOffset) sb.append(",\"off\":true")
                sb.append('}')
            }
            is LoadPrescription.PercentOf1Rm -> {
                sb.append(",\"ld\":{")
                writeKvStr(sb, "k", "1RM")
                sb.append(','); writeKvDouble(sb, "pct", ld.percent)
                sb.append('}')
            }
            is LoadPrescription.FixedWeight -> {
                sb.append(",\"ld\":{")
                writeKvStr(sb, "k", "FIX")
                sb.append(','); writeKvDouble(sb, "val", ld.value)
                sb.append('}')
            }
            is LoadPrescription.Unknown -> {
                sb.append(",\"ld\":{")
                writeKvStr(sb, "k", ld.rawType)
                ld.rawValue?.let { sb.append(','); writeKvDouble(sb, "val", it) }
                sb.append('}')
            }
        }

        // Effort
        s.effort?.let { ef ->
            sb.append(",\"ef\":{")
            var efFirst = true
            ef.rir?.takeIf { it.isFinite() }?.let {
                efFirst = false
                writeKvDouble(sb, "rir", it)
            }
            if (ef.beyondFailure) {
                if (!efFirst) sb.append(',')
                sb.append("\"bf\":true")
            }
            sb.append('}')
        }

        // Tempo
        s.tempo?.let {
            sb.append(','); writeKvStr(sb, "tmp", it.format())
        }

        // Rest seconds
        s.restSec?.takeIf { it >= 0 }?.let {
            sb.append(",\"rs\":").append(it)
        }

        // Structural modifier (max 1)
        s.structuralModifier?.let { mod ->
            sb.append(",\"sm\":{")
            when (mod) {
                is StructuralModifier.LoadSteps -> {
                    writeKvStr(sb, "k", mod.kind.name)
                    sb.append(",\"tr\":").append(mod.transitionSec.coerceAtLeast(0))
                    sb.append(",\"st\":[")
                    mod.steps.forEachIndexed { idx, step ->
                        if (idx > 0) sb.append(',')
                        sb.append('{')
                        var first = true
                        step.dropPercent?.takeIf { it.isFinite() }?.let {
                            first = false; writeKvDouble(sb, "pct", it)
                        }
                        if (step.stageCue.isNotBlank()) {
                            if (!first) sb.append(',')
                            first = false; writeKvStr(sb, "cue", step.stageCue.trim())
                        }
                        step.targetReps?.takeIf { it > 0 }?.let {
                            if (!first) sb.append(',')
                            sb.append("\"n\":").append(it)
                        }
                        sb.append('}')
                    }
                    sb.append(']')
                }
                is StructuralModifier.PausedBouts -> {
                    writeKvStr(sb, "k", mod.kind.name)
                    sb.append(",\"bc\":").append(mod.boutCount.coerceAtLeast(1))
                    sb.append(",\"ir\":").append(mod.intraRestSec.coerceAtLeast(1))
                    mod.targetRepsPerBout?.takeIf { it > 0 }?.let {
                        sb.append(",\"rb\":").append(it)
                    }
                    mod.stopDropOffReps?.takeIf { it >= 0 }?.let {
                        sb.append(",\"sd\":").append(it)
                    }
                }
                is StructuralModifier.Unknown -> {
                    writeKvStr(sb, "k", mod.rawType)
                }
            }
            sb.append('}')
        }

        // Execution tags (max 2)
        if (s.executionTags.isNotEmpty()) {
            sb.append(",\"et\":[")
            s.executionTags.take(ExerciseSetSetup.MAX_EXECUTION_TAGS).forEachIndexed { idx, tag ->
                if (idx > 0) sb.append(',')
                sb.append('{')
                when (tag) {
                    is ExecutionTag.ForcedReps -> {
                        writeKvStr(sb, "k", "FORCED_REPS")
                        sb.append(",\"n\":").append(tag.count.coerceAtLeast(1))
                    }
                    is ExecutionTag.Partials -> {
                        writeKvStr(sb, "k", "PARTIALS")
                        tag.count?.takeIf { it > 0 }?.let { sb.append(",\"n\":").append(it) }
                        sb.append(','); writeKvStr(sb, "z", tag.zone.name)
                    }
                    is ExecutionTag.SlowNegatives -> {
                        writeKvStr(sb, "k", "SLOW_NEGATIVES")
                        sb.append(",\"n\":").append(tag.count.coerceAtLeast(1))
                        sb.append(",\"sec\":").append(tag.eccentricSec.coerceAtLeast(1))
                        if (tag.supramaximal) sb.append(",\"sup\":true")
                    }
                    is ExecutionTag.StaticHold -> {
                        writeKvStr(sb, "k", "STATIC_HOLD")
                        sb.append(",\"sec\":").append(tag.seconds.coerceAtLeast(1))
                        sb.append(','); writeKvStr(sb, "z", tag.zone.name)
                    }
                    is ExecutionTag.CheatReps -> {
                        writeKvStr(sb, "k", "CHEAT_REPS")
                        sb.append(",\"n\":").append(tag.maxExtraReps.coerceAtLeast(1))
                    }
                    is ExecutionTag.Unknown -> {
                        writeKvStr(sb, "k", tag.rawType)
                    }
                }
                sb.append('}')
            }
            sb.append(']')
        }

        sb.append('}')
    }

    internal fun parseSetupFromMap(m: Map<*, *>): ExerciseSetSetup? {
        val rawSets = m["s"] as? List<*> ?: return null
        val sets = rawSets.mapIndexedNotNull { idx, item ->
            val sm = item as? Map<*, *> ?: return@mapIndexedNotNull null
            parsePrescribedSet(sm, idx)
        }
        if (sets.isEmpty()) return null
        val version = (m["v"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 1
        val patternRaw = (m["p"] as? String)?.trim()
        val parsedPattern = SetPattern.fromTokenOrNull(patternRaw)
        val unknownPattern = if (parsedPattern == null && !patternRaw.isNullOrBlank()) patternRaw else null
        val dMap = m["d"] as? Map<*, *>
        val defaults = SetDefaults(
            loadBasis = LoadBasis.fromTokenOrNull(dMap?.get("lb") as? String) ?: LoadBasis.AUTOREGULATED,
            effortScale = EffortScale.fromTokenOrNull(dMap?.get("es") as? String) ?: EffortScale.RIR,
            tempo = TempoTarget.parseOrNull(dMap?.get("t") as? String)
        )
        return ExerciseSetSetup(
            schemaVersion = version,
            pattern = parsedPattern ?: SetPattern.CUSTOM,
            defaults = defaults,
            sets = sets,
            unknownPatternToken = unknownPattern
        )
    }

    private fun parsePrescribedSet(m: Map<*, *>, idx: Int): PrescribedSet {
        val id = (m["id"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: "set-${idx + 1}"
        val roleRaw = (m["r"] as? String)?.trim()
        val parsedRole = SetRole.fromTokenOrNull(roleRaw)
        val unknownRole = if (parsedRole == null && !roleRaw.isNullOrBlank()) roleRaw else null

        val rpMap = m["rp"] as? Map<*, *>
        val reps: RepTarget = when ((rpMap?.get("k") as? String)?.trim()?.uppercase()) {
            "R" -> {
                val mn = (rpMap["mn"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 6
                val mx = (rpMap["mx"] as? Number)?.toInt()?.coerceAtLeast(0) ?: mn
                RepTarget.Range(mn, mx)
            }
            "A" -> RepTarget.Amrap
            "H" -> RepTarget.IsometricHold((rpMap["sec"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 20)
            else -> RepTarget.Fixed((rpMap?.get("n") as? Number)?.toInt()?.coerceAtLeast(0) ?: 8)
        }

        val ldMap = m["ld"] as? Map<*, *>
        val load: LoadPrescription = if (ldMap == null) {
            LoadPrescription.Autoregulated
        } else {
            when (val lk = (ldMap["k"] as? String)?.trim()?.uppercase().orEmpty()) {
                "AUTO", "AUTOREGULATED", "" -> LoadPrescription.Autoregulated
                "TOP", "RELATIVE_TO_TOP" -> LoadPrescription.RelativeToTop(
                    factor = (ldMap["f"] as? Number)?.toDouble()?.takeIf { it.isFinite() } ?: 1.0,
                    displayAsOffset = (ldMap["off"] as? Boolean) ?: false
                )
                "1RM", "PERCENT_OF_1RM" -> LoadPrescription.PercentOf1Rm(
                    percent = (ldMap["pct"] as? Number)?.toDouble()?.takeIf { it.isFinite() } ?: 75.0
                )
                "FIX", "FIXED_WEIGHT" -> LoadPrescription.FixedWeight(
                    value = (ldMap["val"] as? Number)?.toDouble()?.takeIf { it.isFinite() } ?: 0.0
                )
                else -> LoadPrescription.Unknown(
                    rawType = lk,
                    rawValue = (ldMap["val"] as? Number)?.toDouble()?.takeIf { it.isFinite() }
                )
            }
        }

        val efMap = m["ef"] as? Map<*, *>
        val effort = if (efMap == null) {
            null
        } else {
            val rir = (efMap["rir"] as? Number)?.toDouble()?.takeIf { it.isFinite() }
            val bf = (efMap["bf"] as? Boolean) ?: false
            if (rir == null && !bf) null else EffortTarget(rir = rir, beyondFailure = bf)
        }

        val tempo = TempoTarget.parseOrNull(m["tmp"] as? String)
        val restSec = (m["rs"] as? Number)?.toInt()?.takeIf { it >= 0 }

        val smMap = m["sm"] as? Map<*, *>
        val structuralModifier: StructuralModifier? = if (smMap == null) {
            null
        } else {
            val sk = (smMap["k"] as? String)?.trim()?.uppercase().orEmpty()
            val dropKind = DropKind.fromTokenOrNull(sk)
            val pauseKind = PausedBoutKind.fromTokenOrNull(sk)
            when {
                dropKind != null -> {
                    val tr = (smMap["tr"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 5
                    val steps = (smMap["st"] as? List<*>)?.mapNotNull { stRaw ->
                        val stm = stRaw as? Map<*, *> ?: return@mapNotNull null
                        DropStep(
                            dropPercent = (stm["pct"] as? Number)?.toDouble()?.takeIf { it.isFinite() },
                            stageCue = (stm["cue"] as? String).orEmpty().trim(),
                            targetReps = (stm["n"] as? Number)?.toInt()?.takeIf { it > 0 }
                        )
                    }.orEmpty().ifEmpty { listOf(DropStep(dropPercent = 20.0)) }
                    StructuralModifier.LoadSteps(dropKind, steps, tr)
                }
                pauseKind != null -> {
                    StructuralModifier.PausedBouts(
                        kind = pauseKind,
                        boutCount = (smMap["bc"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 2,
                        intraRestSec = (smMap["ir"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 15,
                        targetRepsPerBout = (smMap["rb"] as? Number)?.toInt()?.takeIf { it > 0 },
                        stopDropOffReps = (smMap["sd"] as? Number)?.toInt()?.takeIf { it >= 0 }
                    )
                }
                sk.isNotEmpty() -> StructuralModifier.Unknown(sk)
                else -> null
            }
        }

        val tags = (m["et"] as? List<*>)?.mapNotNull { tRaw ->
            val tm = tRaw as? Map<*, *> ?: return@mapNotNull null
            when (val tk = (tm["k"] as? String)?.trim()?.uppercase().orEmpty()) {
                "FORCED_REPS" -> ExecutionTag.ForcedReps(
                    count = (tm["n"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 2
                )
                "PARTIALS" -> ExecutionTag.Partials(
                    count = (tm["n"] as? Number)?.toInt()?.takeIf { it > 0 },
                    zone = RomZone.fromTokenOrNull(tm["z"] as? String) ?: RomZone.LENGTHENED
                )
                "SLOW_NEGATIVES" -> ExecutionTag.SlowNegatives(
                    count = (tm["n"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 2,
                    eccentricSec = (tm["sec"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 6,
                    supramaximal = (tm["sup"] as? Boolean) ?: false
                )
                "STATIC_HOLD" -> ExecutionTag.StaticHold(
                    seconds = (tm["sec"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 15,
                    zone = RomZone.fromTokenOrNull(tm["z"] as? String) ?: RomZone.SHORTENED
                )
                "CHEAT_REPS" -> ExecutionTag.CheatReps(
                    maxExtraReps = (tm["n"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 2
                )
                else -> if (tk.isNotEmpty()) ExecutionTag.Unknown(tk) else null
            }
        }.orEmpty().take(ExerciseSetSetup.MAX_EXECUTION_TAGS)

        return PrescribedSet(
            id = id,
            role = parsedRole ?: SetRole.WORKING,
            reps = reps,
            load = load,
            effort = effort,
            tempo = tempo,
            restSec = restSec,
            structuralModifier = structuralModifier,
            executionTags = tags,
            unknownRoleToken = unknownRole
        )
    }

    /**
     * Converts a legacy `RoutineExerciseTargetSpec` + `setsCount` into a straight-set [ExerciseSetSetup]
     * so opening Set Setup Dialog on an existing routine starts with its exact current reps.
     */
    fun fromLegacyTarget(
        setsCount: Int?,
        targetSpec: RoutineExerciseTargetSpec?
    ): ExerciseSetSetup {
        val count = (setsCount ?: 3).coerceIn(1, 20)
        val repsList = if (targetSpec != null && targetSpec.metric == ExerciseTargetMetric.REPS) {
            targetSpec.resolvedPerSetValues(count)
        } else {
            List(count) { 8 }
        }
        val sets = repsList.mapIndexed { idx, r ->
            PrescribedSet(
                id = "set-${idx + 1}",
                role = SetRole.WORKING,
                reps = RepTarget.Fixed(r.coerceAtLeast(1)),
                load = LoadPrescription.Autoregulated
            )
        }
        return ExerciseSetSetup(
            pattern = SetPattern.STRAIGHT,
            defaults = SetDefaults(),
            sets = sets
        )
    }

    /** Derives a best-effort legacy [RoutineExerciseTargetSpec] + set count for backward compatibility. */
    fun toLegacyTargetFallback(setup: ExerciseSetSetup): Pair<Int, RoutineExerciseTargetSpec> {
        val reps = setup.sets.map { s ->
            when (val r = s.reps) {
                is RepTarget.Fixed -> r.reps.coerceAtLeast(1)
                is RepTarget.Range -> r.max.coerceAtLeast(1)
                is RepTarget.Amrap -> 10
                is RepTarget.IsometricHold -> r.seconds.coerceAtLeast(1)
            }
        }
        val count = reps.size.coerceAtLeast(1)
        val distinct = reps.distinct()
        val spec = if (distinct.size == 1) {
            RoutineExerciseTargetSpec(
                metric = ExerciseTargetMetric.REPS,
                mode = TargetMode.FIXED,
                fixedValue = distinct.first(),
                perSetValues = reps
            )
        } else {
            RoutineExerciseTargetSpec(
                metric = ExerciseTargetMetric.REPS,
                mode = TargetMode.PER_SET,
                fixedValue = reps.first(),
                perSetValues = reps
            )
        }
        return count to spec
    }

    private fun normalizeBase64Token(raw: String): String =
        raw.filterNot { it.isWhitespace() }
            .replace('+', '-')
            .replace('/', '_')
            .trimEnd('=')

    private fun writeKvStr(sb: StringBuilder, key: String, value: String) {
        ActiveWorkoutDraftCodec.writeString(sb, key)
        sb.append(':')
        ActiveWorkoutDraftCodec.writeString(sb, value)
    }

    private fun writeKvDouble(sb: StringBuilder, key: String, value: Double) {
        ActiveWorkoutDraftCodec.writeString(sb, key)
        sb.append(':')
        val rounded = if (value == value.roundToLong().toDouble() && abs(value) < 1e9) {
            value.roundToLong().toString()
        } else {
            value.toString()
        }
        sb.append(rounded)
    }
}

// ------------------------------------------------------------------
// Pattern Scaffold Factory (9 Patterns)
// ------------------------------------------------------------------

object SetPatternScaffold {

    fun create(pattern: SetPattern, baseReps: Int = 8, baseSets: Int = 3): ExerciseSetSetup {
        val safeReps = baseReps.coerceIn(1, 50)
        val safeSets = baseSets.coerceIn(1, 12)
        return when (pattern) {
            SetPattern.STRAIGHT -> ExerciseSetSetup(
                pattern = SetPattern.STRAIGHT,
                sets = List(safeSets) { idx ->
                    PrescribedSet(id = "set-${idx + 1}", role = SetRole.WORKING, reps = RepTarget.Fixed(safeReps))
                }
            )
            SetPattern.TOP_AND_BACKOFF -> ExerciseSetSetup(
                pattern = SetPattern.TOP_AND_BACKOFF,
                defaults = SetDefaults(loadBasis = LoadBasis.RELATIVE_TO_TOP, effortScale = EffortScale.RIR),
                sets = listOf(
                    PrescribedSet(
                        id = "set-1",
                        role = SetRole.WARM_UP,
                        reps = RepTarget.Fixed(12),
                        load = LoadPrescription.RelativeToTop(0.50, displayAsOffset = false),
                        restSec = 60
                    ),
                    PrescribedSet(
                        id = "set-2",
                        role = SetRole.TOP,
                        reps = RepTarget.Range(6, 8),
                        load = LoadPrescription.Autoregulated,
                        effort = EffortTarget(rir = 0.0),
                        restSec = 180
                    ),
                    PrescribedSet(
                        id = "set-3",
                        role = SetRole.BACK_OFF,
                        reps = RepTarget.Range(8, 10),
                        load = LoadPrescription.RelativeToTop(0.85, displayAsOffset = true),
                        effort = EffortTarget(rir = 1.0),
                        restSec = 150
                    ),
                    PrescribedSet(
                        id = "set-4",
                        role = SetRole.BACK_OFF,
                        reps = RepTarget.Range(10, 12),
                        load = LoadPrescription.RelativeToTop(0.80, displayAsOffset = true),
                        effort = EffortTarget(rir = 1.0),
                        restSec = 150
                    )
                )
            )
            SetPattern.ASCENDING_PYRAMID -> ExerciseSetSetup(
                pattern = SetPattern.ASCENDING_PYRAMID,
                defaults = SetDefaults(loadBasis = LoadBasis.RELATIVE_TO_TOP),
                sets = listOf(
                    PrescribedSet("set-1", SetRole.WORKING, RepTarget.Fixed(12), LoadPrescription.RelativeToTop(0.70), restSec = 90),
                    PrescribedSet("set-2", SetRole.WORKING, RepTarget.Fixed(10), LoadPrescription.RelativeToTop(0.80), restSec = 120),
                    PrescribedSet("set-3", SetRole.WORKING, RepTarget.Fixed(8), LoadPrescription.RelativeToTop(0.90), restSec = 150),
                    PrescribedSet("set-4", SetRole.TOP, RepTarget.Fixed(6), LoadPrescription.RelativeToTop(1.00), EffortTarget(rir = 1.0), restSec = 180)
                )
            )
            SetPattern.DESCENDING_PYRAMID -> ExerciseSetSetup(
                pattern = SetPattern.DESCENDING_PYRAMID,
                defaults = SetDefaults(loadBasis = LoadBasis.RELATIVE_TO_TOP),
                sets = listOf(
                    PrescribedSet("set-1", SetRole.TOP, RepTarget.Fixed(6), LoadPrescription.RelativeToTop(1.00), EffortTarget(rir = 0.0), restSec = 180),
                    PrescribedSet("set-2", SetRole.WORKING, RepTarget.Fixed(8), LoadPrescription.RelativeToTop(0.90, displayAsOffset = true), EffortTarget(rir = 1.0), restSec = 150),
                    PrescribedSet("set-3", SetRole.WORKING, RepTarget.Fixed(10), LoadPrescription.RelativeToTop(0.80, displayAsOffset = true), EffortTarget(rir = 1.0), restSec = 120),
                    PrescribedSet("set-4", SetRole.WORKING, RepTarget.Fixed(12), LoadPrescription.RelativeToTop(0.70, displayAsOffset = true), EffortTarget(rir = 1.0), restSec = 90)
                )
            )
            SetPattern.DOUBLE_PYRAMID -> ExerciseSetSetup(
                pattern = SetPattern.DOUBLE_PYRAMID,
                defaults = SetDefaults(loadBasis = LoadBasis.RELATIVE_TO_TOP),
                sets = listOf(
                    PrescribedSet("set-1", SetRole.WORKING, RepTarget.Fixed(12), LoadPrescription.RelativeToTop(0.70), restSec = 90),
                    PrescribedSet("set-2", SetRole.WORKING, RepTarget.Fixed(8), LoadPrescription.RelativeToTop(0.85), restSec = 120),
                    PrescribedSet("set-3", SetRole.TOP, RepTarget.Fixed(6), LoadPrescription.RelativeToTop(1.00), EffortTarget(rir = 0.0), restSec = 180),
                    PrescribedSet("set-4", SetRole.BACK_OFF, RepTarget.Fixed(8), LoadPrescription.RelativeToTop(0.85, displayAsOffset = true), restSec = 120),
                    PrescribedSet("set-5", SetRole.BACK_OFF, RepTarget.Fixed(12), LoadPrescription.RelativeToTop(0.70, displayAsOffset = true), restSec = 90)
                )
            )
            SetPattern.REVERSE_PYRAMID -> ExerciseSetSetup(
                pattern = SetPattern.REVERSE_PYRAMID,
                defaults = SetDefaults(loadBasis = LoadBasis.RELATIVE_TO_TOP),
                sets = listOf(
                    PrescribedSet("set-1", SetRole.FEEDER, RepTarget.Fixed(5), LoadPrescription.RelativeToTop(0.65), restSec = 90),
                    PrescribedSet("set-2", SetRole.TOP, RepTarget.Range(4, 6), LoadPrescription.Autoregulated, EffortTarget(rir = 0.0), restSec = 180),
                    PrescribedSet("set-3", SetRole.BACK_OFF, RepTarget.Range(6, 8), LoadPrescription.RelativeToTop(0.90, displayAsOffset = true), EffortTarget(rir = 1.0), restSec = 150),
                    PrescribedSet("set-4", SetRole.BACK_OFF, RepTarget.Range(8, 10), LoadPrescription.RelativeToTop(0.80, displayAsOffset = true), EffortTarget(rir = 1.0), restSec = 150)
                )
            )
            SetPattern.LOAD_WAVE -> ExerciseSetSetup(
                pattern = SetPattern.LOAD_WAVE,
                defaults = SetDefaults(loadBasis = LoadBasis.PERCENT_OF_1RM),
                sets = listOf(
                    PrescribedSet("set-1", SetRole.WORKING, RepTarget.Fixed(6), LoadPrescription.PercentOf1Rm(75.0), restSec = 150),
                    PrescribedSet("set-2", SetRole.WORKING, RepTarget.Fixed(4), LoadPrescription.PercentOf1Rm(82.5), restSec = 180),
                    PrescribedSet("set-3", SetRole.WORKING, RepTarget.Fixed(2), LoadPrescription.PercentOf1Rm(87.5), restSec = 180),
                    PrescribedSet("set-4", SetRole.WORKING, RepTarget.Fixed(6), LoadPrescription.PercentOf1Rm(77.5), restSec = 150),
                    PrescribedSet("set-5", SetRole.WORKING, RepTarget.Fixed(4), LoadPrescription.PercentOf1Rm(85.0), restSec = 180),
                    PrescribedSet("set-6", SetRole.TOP, RepTarget.Fixed(2), LoadPrescription.PercentOf1Rm(90.0), restSec = 180)
                )
            )
            SetPattern.HEAVY_DUTY_HIT -> ExerciseSetSetup(
                pattern = SetPattern.HEAVY_DUTY_HIT,
                defaults = SetDefaults(loadBasis = LoadBasis.AUTOREGULATED, effortScale = EffortScale.RIR, tempo = TempoTarget.HEAVY_DUTY),
                sets = listOf(
                    PrescribedSet("set-1", SetRole.WARM_UP, RepTarget.Fixed(10), LoadPrescription.RelativeToTop(0.50), restSec = 60),
                    PrescribedSet("set-2", SetRole.FEEDER, RepTarget.Fixed(4), LoadPrescription.RelativeToTop(0.75), restSec = 90),
                    PrescribedSet(
                        id = "set-3",
                        role = SetRole.TOP,
                        reps = RepTarget.Range(6, 10),
                        load = LoadPrescription.Autoregulated,
                        effort = EffortTarget(rir = 0.0, beyondFailure = true),
                        tempo = TempoTarget.HEAVY_DUTY,
                        restSec = 240,
                        structuralModifier = StructuralModifier.PausedBouts(
                            kind = PausedBoutKind.REST_PAUSE,
                            boutCount = 2,
                            intraRestSec = 15
                        )
                    )
                )
            )
            SetPattern.CUSTOM -> ExerciseSetSetup(
                pattern = SetPattern.CUSTOM,
                sets = List(safeSets) { idx ->
                    PrescribedSet("set-${idx + 1}", SetRole.WORKING, RepTarget.Fixed(safeReps))
                }
            )
        }
    }
}

// ------------------------------------------------------------------
// Validator (Blocking Errors vs Non-Blocking Warnings)
// ------------------------------------------------------------------

@Immutable
data class SetValidationIssue(
    val setIndex: Int?, // null for exercise-level issue
    val message: String,
    val isBlocking: Boolean
)

@Immutable
data class SetSetupValidationResult(
    val blockingErrors: List<SetValidationIssue> = emptyList(),
    val warnings: List<SetValidationIssue> = emptyList()
) {
    val isValid: Boolean get() = blockingErrors.isEmpty()
    val hasWaveOverrun: Boolean
        get() = warnings.any { it.message.contains("Wave", ignoreCase = true) }
}

object SetSetupValidator {

    fun validate(
        setup: ExerciseSetSetup,
        waveIntervalSeconds: List<Int>? = null,
        hasRecorded1Rm: Boolean = true
    ): SetSetupValidationResult {
        val errors = mutableListOf<SetValidationIssue>()
        val warnings = mutableListOf<SetValidationIssue>()

        if (setup.sets.isEmpty()) {
            errors += SetValidationIssue(null, "Add at least 1 set.", isBlocking = true)
            return SetSetupValidationResult(errors, warnings)
        }

        if (setup.sets.none { it.role.countsAsEffectiveSet }) {
            warnings += SetValidationIssue(
                null,
                "No effective working sets (warm-up / feeder only).",
                isBlocking = false
            )
        }

        var sawTopOrWorking = false
        var sawMissing1RmWarning = false
        var sawSafetyHint = false

        setup.sets.forEachIndexed { idx, s ->
            val setLabel = "Set #${idx + 1}"
            if (s.role == SetRole.TOP || s.role == SetRole.WORKING) {
                sawTopOrWorking = true
            }
            if (s.role == SetRole.BACK_OFF && !sawTopOrWorking) {
                warnings += SetValidationIssue(
                    idx,
                    "$setLabel is a Back-off without a preceding Top/Working set.",
                    isBlocking = false
                )
            }

            // Reps validation
            when (val r = s.reps) {
                is RepTarget.Fixed -> if (r.reps <= 0) {
                    errors += SetValidationIssue(idx, "$setLabel reps must be > 0.", isBlocking = true)
                }
                is RepTarget.Range -> {
                    if (r.min <= 0 || r.max <= 0) {
                        errors += SetValidationIssue(idx, "$setLabel rep range must be > 0.", isBlocking = true)
                    } else if (r.min > r.max) {
                        errors += SetValidationIssue(
                            idx,
                            "$setLabel has min reps (${r.min}) > max reps (${r.max}).",
                            isBlocking = true
                        )
                    }
                }
                is RepTarget.IsometricHold -> if (r.seconds <= 0) {
                    errors += SetValidationIssue(idx, "$setLabel hold duration must be > 0s.", isBlocking = true)
                }
                is RepTarget.Amrap -> Unit
            }

            // Load validation
            when (val ld = s.load) {
                is LoadPrescription.RelativeToTop -> if (!ld.factor.isFinite() || ld.factor <= 0.0 || ld.factor > 2.5) {
                    errors += SetValidationIssue(idx, "$setLabel relative load must be between 1% and 250%.", isBlocking = true)
                }
                is LoadPrescription.PercentOf1Rm -> {
                    if (!ld.percent.isFinite() || ld.percent <= 0.0 || ld.percent > 150.0) {
                        errors += SetValidationIssue(idx, "$setLabel % 1RM must be between 1% and 150%.", isBlocking = true)
                    } else if (!hasRecorded1Rm && !sawMissing1RmWarning) {
                        sawMissing1RmWarning = true
                        warnings += SetValidationIssue(
                            idx,
                            "No 1RM recorded — live logging will fall back to autoregulated weight.",
                            isBlocking = false
                        )
                    }
                }
                is LoadPrescription.FixedWeight -> if (!ld.value.isFinite() || ld.value < 0.0) {
                    errors += SetValidationIssue(idx, "$setLabel fixed weight cannot be negative.", isBlocking = true)
                }
                is LoadPrescription.Autoregulated, is LoadPrescription.Unknown -> Unit
            }

            // Effort validation
            s.effort?.let { ef ->
                ef.rir?.let { rir ->
                    if (!rir.isFinite() || rir < 0.0 || rir > 6.0) {
                        errors += SetValidationIssue(idx, "$setLabel RIR must be between 0 and 6.", isBlocking = true)
                    }
                    if (ef.beyondFailure && rir > 0.0) {
                        errors += SetValidationIssue(
                            idx,
                            "$setLabel cannot combine Beyond Failure with RIR > 0.",
                            isBlocking = true
                        )
                    }
                }
            }

            // Rest seconds validation
            s.restSec?.let { rs ->
                if (rs < 0) {
                    errors += SetValidationIssue(idx, "$setLabel rest cannot be negative.", isBlocking = true)
                }
            }

            // Structural modifier validation
            when (val mod = s.structuralModifier) {
                is StructuralModifier.LoadSteps -> {
                    if (mod.steps.isEmpty()) {
                        errors += SetValidationIssue(idx, "$setLabel ${mod.kind.displayLabel} needs at least 1 step.", isBlocking = true)
                    }
                    mod.steps.forEachIndexed { sIdx, st ->
                        val pct = st.dropPercent
                        if (pct != null && (!pct.isFinite() || pct <= 0.0 || pct >= 100.0)) {
                            errors += SetValidationIssue(
                                idx,
                                "$setLabel drop #${sIdx + 1} must be between 1% and 99%.",
                                isBlocking = true
                            )
                        }
                    }
                }
                is StructuralModifier.PausedBouts -> {
                    if (mod.boutCount < 1) {
                        errors += SetValidationIssue(idx, "$setLabel ${mod.kind.displayLabel} needs >= 1 mini-bout.", isBlocking = true)
                    }
                    if (mod.intraRestSec <= 0) {
                        errors += SetValidationIssue(idx, "$setLabel ${mod.kind.displayLabel} pause must be > 0s.", isBlocking = true)
                    }
                }
                is StructuralModifier.Unknown, null -> Unit
            }

            // Execution tag hints
            s.executionTags.forEach { tag ->
                when (tag) {
                    is ExecutionTag.ForcedReps -> if (!sawSafetyHint) {
                        sawSafetyHint = true
                        warnings += SetValidationIssue(idx, "Spotter or machine recommended for Forced Reps.", isBlocking = false)
                    }
                    is ExecutionTag.SlowNegatives -> if (tag.supramaximal && !sawSafetyHint) {
                        sawSafetyHint = true
                        warnings += SetValidationIssue(idx, "Spotter or machine recommended for supramaximal negatives.", isBlocking = false)
                    }
                    is ExecutionTag.CheatReps -> if (!sawSafetyHint) {
                        sawSafetyHint = true
                        warnings += SetValidationIssue(idx, "Use controlled form on cheat reps to protect joints.", isBlocking = false)
                    }
                    else -> Unit
                }
            }

            if (s.structuralModifier != null && s.executionTags.size >= 2) {
                warnings += SetValidationIssue(
                    idx,
                    "$setLabel has high fatigue stacking (modifier + ${s.executionTags.size} intensity tags).",
                    isBlocking = false
                )
            }

            // Wave timer overrun check
            if (!waveIntervalSeconds.isNullOrEmpty()) {
                val interval = waveIntervalSeconds[idx.coerceAtMost(waveIntervalSeconds.lastIndex)]
                val estWork = estimateSetDurationSeconds(s)
                if (estWork >= interval) {
                    warnings += SetValidationIssue(
                        idx,
                        "Rest/work (~${estWork}s) may overrun Wave interval (${interval}s) on $setLabel.",
                        isBlocking = false
                    )
                }
            }
        }

        // Pyramid direction check
        if (setup.pattern == SetPattern.ASCENDING_PYRAMID) {
            val rels = setup.sets.mapNotNull { (it.load as? LoadPrescription.RelativeToTop)?.factor }
            if (rels.size >= 2 && rels.zipWithNext().any { (a, b) -> b < a }) {
                warnings += SetValidationIssue(
                    null,
                    "Ascending Pyramid load decreases across sets.",
                    isBlocking = false
                )
            }
        } else if (setup.pattern == SetPattern.DESCENDING_PYRAMID) {
            val rels = setup.sets.mapNotNull { (it.load as? LoadPrescription.RelativeToTop)?.factor }
            if (rels.size >= 2 && rels.zipWithNext().any { (a, b) -> b > a }) {
                warnings += SetValidationIssue(
                    null,
                    "Descending Pyramid load increases across sets.",
                    isBlocking = false
                )
            }
        }

        return SetSetupValidationResult(errors, warnings)
    }

    fun estimateSetDurationSeconds(s: PrescribedSet): Int {
        val reps = when (val r = s.reps) {
            is RepTarget.Fixed -> r.reps
            is RepTarget.Range -> r.max
            is RepTarget.Amrap -> 10
            is RepTarget.IsometricHold -> return r.seconds
        }
        val secPerRep = s.tempo?.totalSecondsPerRep ?: 3
        val baseWork = (reps * secPerRep).coerceAtLeast(15)
        val modExtra = when (val mod = s.structuralModifier) {
            is StructuralModifier.PausedBouts -> mod.boutCount * (mod.intraRestSec + 10)
            is StructuralModifier.LoadSteps -> mod.steps.size * (mod.transitionSec + 15)
            else -> 0
        }
        val tagExtra = s.executionTags.sumOf { tag ->
            when (tag) {
                is ExecutionTag.StaticHold -> tag.seconds
                is ExecutionTag.SlowNegatives -> tag.count * tag.eccentricSec
                is ExecutionTag.ForcedReps -> tag.count * 4
                is ExecutionTag.Partials -> (tag.count ?: 4) * 2
                is ExecutionTag.CheatReps -> tag.maxExtraReps * 3
                is ExecutionTag.Unknown -> 0
            }
        }
        return baseWork + modExtra + tagExtra
    }

    /** Estimates total exercise duration range in minutes (min..max). */
    fun estimateTotalMinutesRange(setup: ExerciseSetSetup): IntRange {
        val totalSec = setup.sets.sumOf { s ->
            estimateSetDurationSeconds(s) + (s.restSec ?: 120)
        }
        val minMin = (totalSec / 60).coerceAtLeast(1)
        return minMin..(minMin + 2)
    }
}

// ------------------------------------------------------------------
// Compact Summary Formatter
// ------------------------------------------------------------------

object SetSetupSummaryFormatter {

    /**
     * Returns `(primaryLine, optionalSecondaryLine)` for the collapsed Daily Routine card.
     * For straight non-advanced setups, returns the legacy-style `3 sets · 8 • 8 • 8 reps`.
     */
    fun formatCollapsedLines(setup: ExerciseSetSetup): Pair<String, String?> {
        if (!setup.isAdvanced()) {
            val repsText = setup.sets.joinToString(" • ") { s ->
                (s.reps as? RepTarget.Fixed)?.reps?.toString() ?: "?"
            }
            val n = setup.sets.size
            val word = if (n == 1) "set" else "sets"
            return "$n $word · $repsText reps" to null
        }

        val workCount = setup.effectiveWorkingSetCount
        val wuCount = setup.warmupOrFeederCount
        val workWord = if (workCount == 1) "work set" else "work sets"
        val wuPart = if (wuCount > 0) " (+$wuCount WU)" else ""
        val patternLabel = setup.unknownPatternToken?.takeIf { it.isNotBlank() } ?: setup.pattern.shortLabel
        val line1 = "$workCount $workWord$wuPart · $patternLabel"

        val highlights = setup.sets
            .filter { it.role != SetRole.WARM_UP && it.role != SetRole.FEEDER }
            .take(3)
            .map { formatSetCompactChip(it) }
        val line2 = highlights.takeIf { it.isNotEmpty() }?.joinToString(" · ")
        return line1 to line2
    }

    fun formatSetCompactChip(s: PrescribedSet): String {
        val parts = mutableListOf<String>()
        val roleLabel = s.unknownRoleToken ?: s.role.shortTag
        parts += roleLabel
        parts += formatRepTarget(s.reps)
        when (val ld = s.load) {
            is LoadPrescription.RelativeToTop -> parts += formatRelativeLoad(ld)
            is LoadPrescription.PercentOf1Rm -> parts += "${formatNum(ld.percent)}%1RM"
            is LoadPrescription.FixedWeight -> parts += formatNum(ld.value)
            else -> Unit
        }
        s.effort?.let { ef ->
            parts += if (ef.beyondFailure) "@Fail+"
            else if (ef.isFailure) "@Fail"
            else ef.rir?.let { "RIR ${formatNum(it)}" }.orEmpty()
        }
        when (val mod = s.structuralModifier) {
            is StructuralModifier.PausedBouts -> parts += "${mod.kind.shortTag} ${mod.intraRestSec}s×${mod.boutCount}"
            is StructuralModifier.LoadSteps -> parts += "${mod.kind.shortTag}×${mod.steps.size}"
            else -> Unit
        }
        s.executionTags.firstOrNull()?.let { tag ->
            parts += formatExecutionTagShort(tag)
        }
        return parts.filter { it.isNotBlank() }.joinToString(" ")
    }

    fun formatRepTarget(reps: RepTarget): String = when (reps) {
        is RepTarget.Fixed -> "${reps.reps}"
        is RepTarget.Range -> "${reps.min}–${reps.max}"
        is RepTarget.Amrap -> "AMRAP"
        is RepTarget.IsometricHold -> "${reps.seconds}s"
    }

    fun formatRelativeLoad(ld: LoadPrescription.RelativeToTop): String {
        val pct = (ld.factor * 100.0).roundToInt()
        return if (ld.displayAsOffset && pct < 100) {
            "-${100 - pct}%"
        } else if (ld.displayAsOffset && pct > 100) {
            "+${pct - 100}%"
        } else {
            "$pct% Top"
        }
    }

    fun formatExecutionTagShort(tag: ExecutionTag): String = when (tag) {
        is ExecutionTag.ForcedReps -> "+${tag.count} Forced"
        is ExecutionTag.Partials -> if (tag.count != null) "+${tag.count} Partials" else "Partials"
        is ExecutionTag.SlowNegatives -> "${tag.count}×${tag.eccentricSec}s Neg."
        is ExecutionTag.StaticHold -> "Hold ${tag.seconds}s"
        is ExecutionTag.CheatReps -> "+${tag.maxExtraReps} Cheat"
        is ExecutionTag.Unknown -> tag.rawType
    }

    fun formatExecutionTagMetaToken(tag: ExecutionTag): String = when (tag) {
        is ExecutionTag.ForcedReps -> "FORCED:+${tag.count}"
        is ExecutionTag.Partials -> if (tag.count != null) "PARTIALS:+${tag.count}:${tag.zone.name}" else "PARTIALS:${tag.zone.name}"
        is ExecutionTag.SlowNegatives -> if (tag.supramaximal) "SUPRA_NEG:${tag.count}x${tag.eccentricSec}s" else "NEG:${tag.count}x${tag.eccentricSec}s"
        is ExecutionTag.StaticHold -> "HOLD:${tag.seconds}s:${tag.zone.name}"
        is ExecutionTag.CheatReps -> "CHEAT:+${tag.maxExtraReps}"
        is ExecutionTag.Unknown -> tag.rawType
    }

    fun formatNum(value: Double): String {
        return if (value == value.roundToLong().toDouble()) {
            value.roundToLong().toString()
        } else {
            String.format(Locale.US, "%.1f", value)
        }
    }
}

// ------------------------------------------------------------------
// 3-Tier Load Anchor Resolver (with Equipment Rounding)
// ------------------------------------------------------------------

@Immutable
data class ResolvedLoadSuggestion(
    val suggestedWeight: Double?,
    val sourceLabel: String,
    val hintText: String
)

object LoadAnchorResolver {

    /**
     * Resolves a target weight for [set] using the deterministic 3-tier Top Set fallback:
     * 1. Nearest preceding logged `TOP` (or `WORKING`) weight in the current exercise.
     * 2. Planned `FixedWeight` or resolved `% 1RM` weight on any `TOP` set in [allSets].
     * 3. Most recent historical `TOP` / best working weight (`lastSessionTopWeight`).
     * 4. Graceful text fallback (never returns `0 kg`).
     */
    fun resolveSuggestion(
        setIndex: Int,
        set: PrescribedSet,
        allSets: List<PrescribedSet>,
        loggedWeights: List<Double?>,
        recorded1Rm: Double? = null,
        lastSessionTopWeight: Double? = null,
        unit: String = "kg",
        roundingIncrement: Double = 2.5
    ): ResolvedLoadSuggestion? {
        return when (val ld = set.load) {
            is LoadPrescription.Autoregulated, is LoadPrescription.Unknown -> null
            is LoadPrescription.FixedWeight -> {
                if (ld.value <= 0.0) return null
                val fmt = SetSetupSummaryFormatter.formatNum(ld.value)
                ResolvedLoadSuggestion(ld.value, "Planned", "$fmt $unit")
            }
            is LoadPrescription.PercentOf1Rm -> {
                val max = recorded1Rm?.takeIf { it > 0.0 }
                if (max == null) {
                    return ResolvedLoadSuggestion(
                        suggestedWeight = null,
                        sourceLabel = "No 1RM",
                        hintText = "${SetSetupSummaryFormatter.formatNum(ld.percent)}% 1RM — log autoregulated"
                    )
                }
                val raw = max * (ld.percent / 100.0)
                val rounded = roundToIncrement(raw, roundingIncrement)
                val fmt = SetSetupSummaryFormatter.formatNum(rounded)
                ResolvedLoadSuggestion(
                    suggestedWeight = rounded,
                    sourceLabel = "${SetSetupSummaryFormatter.formatNum(ld.percent)}% 1RM",
                    hintText = "Tap: $fmt $unit"
                )
            }
            is LoadPrescription.RelativeToTop -> {
                val anchor = resolveTopAnchor(
                    setIndex = setIndex,
                    allSets = allSets,
                    loggedWeights = loggedWeights,
                    recorded1Rm = recorded1Rm,
                    lastSessionTopWeight = lastSessionTopWeight
                )
                val label = SetSetupSummaryFormatter.formatRelativeLoad(ld)
                if (anchor == null || anchor.first <= 0.0) {
                    return ResolvedLoadSuggestion(
                        suggestedWeight = null,
                        sourceLabel = label,
                        hintText = "$label of planned Top Set"
                    )
                }
                val rounded = roundToIncrement(anchor.first * ld.factor, roundingIncrement)
                if (rounded <= 0.0) {
                    return ResolvedLoadSuggestion(null, label, "$label of Top Set")
                }
                val fmt = SetSetupSummaryFormatter.formatNum(rounded)
                val prefix = if (anchor.second == "Last session") "Est. from last: ~$fmt $unit" else "Tap: $fmt $unit"
                ResolvedLoadSuggestion(rounded, anchor.second, "$label · $prefix")
            }
        }
    }

    private fun resolveTopAnchor(
        setIndex: Int,
        allSets: List<PrescribedSet>,
        loggedWeights: List<Double?>,
        recorded1Rm: Double?,
        lastSessionTopWeight: Double?
    ): Pair<Double, String>? {
        // Tier 1: Nearest preceding logged TOP set
        for (i in (setIndex - 1) downTo 0) {
            if (allSets.getOrNull(i)?.role == SetRole.TOP) {
                val w = loggedWeights.getOrNull(i)?.takeIf { it > 0.0 }
                if (w != null) return w to "Top Set"
            }
        }
        // Tier 2: Planned FixedWeight or resolved %1RM on any TOP set in the exercise
        for (s in allSets) {
            if (s.role != SetRole.TOP) continue
            when (val tLoad = s.load) {
                is LoadPrescription.FixedWeight -> if (tLoad.value > 0.0) return tLoad.value to "Planned Top"
                is LoadPrescription.PercentOf1Rm -> {
                    val max = recorded1Rm?.takeIf { it > 0.0 }
                    if (max != null) return (max * tLoad.percent / 100.0) to "Planned Top"
                }
                else -> Unit
            }
        }
        // Tier 3: Last session top weight
        val hist = lastSessionTopWeight?.takeIf { it > 0.0 }
        if (hist != null) return hist to "Last session"
        return null
    }

    fun roundToIncrement(value: Double, increment: Double = 2.5): Double {
        if (!value.isFinite() || value <= 0.0) return 0.0
        val step = increment.takeIf { it.isFinite() && it > 0.0 } ?: 2.5
        return (value / step).roundToInt() * step
    }
}

// ------------------------------------------------------------------
// Pure Read-Time Analytics & PR Policy (No Persisted Analytics Flags)
// ------------------------------------------------------------------

object SetAnalyticsPolicy {

    /** True if [set] is a sub-bout/extension row (drop step, rest-pause, myo-rep, cluster). */
    fun isSubBout(set: BlockSet): Boolean =
        SetSetupCodec.decodeSetMeta(set.notes)?.isSubBout == true

    /**
     * True if [set] is a warm-up or feeder set (via `BlockSet.isWarmup` OR `[set_meta]` role).
     */
    fun isWarmupOrFeeder(set: BlockSet): Boolean {
        if (set.isWarmup) return true
        val meta = SetSetupCodec.decodeSetMeta(set.notes) ?: return false
        return meta.role.isWarmupOrFeeder
    }

    /**
     * Base working sets for `average` weight, set counts, and pre-fill:
     * excludes missed lifts (`isFailed`), warm-up/feeder sets (`isWarmup` / `WU` / `FD`),
     * AND extension sub-bout rows (`DROP`, `RP`, `MYO`, `CLUSTER`).
     */
    fun isPrimaryWorkingSet(set: BlockSet): Boolean =
        !set.isFailed && !isWarmupOrFeeder(set) && !isSubBout(set)

    /**
     * Working tonnage rows: includes both primary working sets AND extension sub-bouts
     * (drop sets, rest-pause mini-sets) so total session volume stays accurate, while excluding
     * warm-ups, feeders, and missed lifts.
     */
    fun countsInWorkingTonnage(set: BlockSet): Boolean =
        !set.isFailed && !isWarmupOrFeeder(set)

    /**
     * Base-Bout straight-set PR / e1RM eligibility:
     * eligible iff primary working set AND not disqualified by assisted/cheated tags
     * (`FORCED`, `CHEAT`, `SUPRA_NEG`). Extension sub-bouts are excluded.
     * Note: muscular failure (`rir == 0.0`) REMAINS eligible!
     */
    fun isStraightPrEligible(set: BlockSet): Boolean {
        if (!isPrimaryWorkingSet(set)) return false
        val meta = SetSetupCodec.decodeSetMeta(set.notes) ?: return true
        return !meta.hasPrDisqualifyingTag
    }

    /** Filters primary working sets from [sets] (falling back to all non-failed if none). */
    fun primaryWorkingSets(sets: List<BlockSet>): List<BlockSet> =
        sets.filter(::isPrimaryWorkingSet)

    /** Filters tonnage-eligible sets from [sets] (primary + extension sub-bouts). */
    fun tonnageSets(sets: List<BlockSet>): List<BlockSet> =
        sets.filter(::countsInWorkingTonnage)
}
