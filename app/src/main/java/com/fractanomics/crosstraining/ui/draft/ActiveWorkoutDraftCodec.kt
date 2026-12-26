package com.fractanomics.crosstraining.ui.draft

import java.time.LocalDate

/**
 * Pure-Kotlin JSON serializer/deserializer for [ActiveWorkoutDraftSnapshot].
 *
 * Intentionally avoids `org.json.JSONObject` / `JSONArray` so pure-JVM unit tests
 * (where Android `org.json` stubs return empty defaults) execute deterministically.
 */
object ActiveWorkoutDraftCodec {

    fun encode(snapshot: ActiveWorkoutDraftSnapshot): String {
        val sb = StringBuilder(2048)
        writeSnapshot(sb, snapshot)
        return sb.toString()
    }

    fun decode(raw: String?): ActiveWorkoutDraftSnapshot? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val parsed = JsonParser(raw).parseRoot() as? Map<*, *> ?: return null
            val schemaVersion = (parsed["schemaVersion"] as? Number)?.toInt() ?: return null
            if (schemaVersion != ActiveWorkoutDraftSnapshot.CURRENT_SCHEMA_VERSION) return null
            readSnapshot(parsed)
        }.getOrNull()
    }

    internal fun parseJsonRoot(raw: String): Any? = JsonParser(raw).parseRoot()

    // --- Writer ---------------------------------------------------------------

    private fun writeSnapshot(sb: StringBuilder, s: ActiveWorkoutDraftSnapshot) {
        sb.append('{')
        var first = true
        fun field(name: String, writer: () -> Unit) {
            if (!first) sb.append(',')
            first = false
            writeString(sb, name)
            sb.append(':')
            writer()
        }
        field("schemaVersion") { sb.append(s.schemaVersion) }
        field("selectedCycleId") { writeNullableLong(sb, s.selectedCycleId) }
        field("dateEpochDay") { sb.append(s.dateEpochDay) }
        field("title") { writeString(sb, s.title) }
        field("notes") { writeString(sb, s.notes) }
        field("showSessionMeta") { sb.append(s.showSessionMeta) }
        field("loadedRoutineId") { writeNullableLong(sb, s.loadedRoutineId) }
        field("loadedRoutineTitle") { writeString(sb, s.loadedRoutineTitle) }
        field("initialRoutineSignature") { writeString(sb, s.initialRoutineSignature) }
        field("syncRoutineTemplateChecked") { sb.append(s.syncRoutineTemplateChecked) }
        field("scrollOffsetPx") { sb.append(s.scrollOffsetPx) }
        field("updatedAtEpochMillis") { sb.append(s.updatedAtEpochMillis) }
        field("loadedBlocks") { writeArray(sb, s.loadedBlocks) { writeLoadedBlock(sb, it) } }
        field("legacyBlocks") { writeArray(sb, s.legacyBlocks) { writeLegacyBlock(sb, it) } }
        field("recentlyRemovedItems") {
            writeArray(sb, s.recentlyRemovedItems) { writeRemovedWorkoutItem(sb, it) }
        }
        s.timingDraft?.let { timing ->
            field("timingDraft") { com.fractanomics.crosstraining.data.model.SessionTimingCodec.writeDraft(sb, timing) }
        }
        sb.append('}')
    }

    private fun writeRemovedWorkoutItem(sb: StringBuilder, item: ActiveRemovedWorkoutItemSnapshot) {
        sb.append('{')
        writeKV(sb, "removalId", item.removalId, first = true)
        writeKVInt(sb, "originalIndex", item.originalIndex)
        writeKV(sb, "kind", item.kind)
        writeKV(sb, "displayTitle", item.displayTitle)
        writeKVInt(sb, "loggedSetsCount", item.loggedSetsCount)
        writeKVLong(sb, "removedAtEpochMillis", item.removedAtEpochMillis)
        writeKVRaw(sb, "loadedBlock") {
            if (item.loadedBlock == null) sb.append("null") else writeLoadedBlock(sb, item.loadedBlock)
        }
        writeKVRaw(sb, "legacyBlock") {
            if (item.legacyBlock == null) sb.append("null") else writeLegacyBlock(sb, item.legacyBlock)
        }
        sb.append('}')
    }

    private fun writeSwappedOptionCache(sb: StringBuilder, c: ActiveSwappedOptionCacheSnapshot) {
        sb.append('{')
        writeKV(sb, "itemKind", c.itemKind, first = true)
        writeKVLong(sb, "blockId", c.blockId)
        writeKV(sb, "blockTitle", c.blockTitle)
        writeKV(sb, "blockInstructions", c.blockInstructions)
        writeKVRaw(sb, "blockExercises") {
            writeArray(sb, c.blockExercises) { ex ->
                sb.append('{')
                writeKVLong(sb, "id", ex.id, first = true)
                writeKV(sb, "name", ex.name)
                writeKVBool(sb, "tracksRepMax", ex.tracksRepMax)
                sb.append('}')
            }
        }
        writeKV(sb, "rawFormat", c.rawFormat)
        writeKV(sb, "rawScheme", c.rawScheme)
        writeKV(sb, "rawSection", c.rawSection)
        writeKV(sb, "rawKind", c.rawKind)
        writeKVBool(sb, "rawIsCompleted", c.rawIsCompleted)
        writeKVNullableString(sb, "lastSessionDateFormatted", c.lastSessionDateFormatted)
        writeKVBool(sb, "hasPreFilledHistory", c.hasPreFilledHistory)
        writeKVRaw(sb, "trackedPrSlots") {
            writeArray(sb, c.trackedPrSlots) { writePrSlot(sb, it) }
        }
        writeKVRaw(sb, "prWeightOverrides") { writeStringMap(sb, c.prWeightOverrides) }
        writeKVRaw(sb, "customWeightOverrideFlags") { writeBooleanMap(sb, c.customWeightOverrideFlags) }
        writeKVRaw(sb, "explicitlyAppliedPrKeys") { writeBooleanMap(sb, c.explicitlyAppliedPrKeys) }
        writeKVRaw(sb, "persistedSessionPrKeys") { writeBooleanMap(sb, c.persistedSessionPrKeys) }
        writeKVRaw(sb, "exerciseSections") {
            writeArray(sb, c.exerciseSections) { writeExerciseSection(sb, it) }
        }
        sb.append('}')
    }

    private fun writeLoadedBlock(sb: StringBuilder, b: ActiveLoadedBlockSnapshot) {
        sb.append('{')
        writeKV(sb, "uiKey", b.uiKey, first = true)
        writeKV(sb, "itemKind", b.itemKind)
        writeKVLong(sb, "blockId", b.blockId)
        writeKV(sb, "blockTitle", b.blockTitle)
        writeKV(sb, "blockInstructions", b.blockInstructions)
        writeKVRaw(sb, "blockExercises") {
            writeArray(sb, b.blockExercises) { ex ->
                sb.append('{')
                writeKVLong(sb, "id", ex.id, first = true)
                writeKV(sb, "name", ex.name)
                writeKVBool(sb, "tracksRepMax", ex.tracksRepMax)
                sb.append('}')
            }
        }
        writeKV(sb, "rawFormat", b.rawFormat)
        writeKV(sb, "rawScheme", b.rawScheme)
        writeKV(sb, "rawSection", b.rawSection)
        writeKV(sb, "rawKind", b.rawKind)
        writeKVBool(sb, "rawIsCompleted", b.rawIsCompleted)
        writeKVNullableString(sb, "lastSessionDateFormatted", b.lastSessionDateFormatted)
        writeKVBool(sb, "hasPreFilledHistory", b.hasPreFilledHistory)
        writeKVRaw(sb, "trackedPrSlots") {
            writeArray(sb, b.trackedPrSlots) { writePrSlot(sb, it) }
        }
        writeKVRaw(sb, "prWeightOverrides") { writeStringMap(sb, b.prWeightOverrides) }
        writeKVRaw(sb, "customWeightOverrideFlags") { writeBooleanMap(sb, b.customWeightOverrideFlags) }
        writeKVRaw(sb, "explicitlyAppliedPrKeys") { writeBooleanMap(sb, b.explicitlyAppliedPrKeys) }
        writeKVRaw(sb, "sourceRoutineItem") {
            if (b.sourceRoutineItem == null) sb.append("null") else writeRoutineItem(sb, b.sourceRoutineItem)
        }
        writeKVRaw(sb, "exerciseSections") {
            writeArray(sb, b.exerciseSections) { writeExerciseSection(sb, it) }
        }
        writeKVRaw(sb, "sourceDailyRoutineId") { writeNullableLong(sb, b.sourceDailyRoutineId) }
        writeKV(sb, "sourceDailyRoutineTitle", b.sourceDailyRoutineTitle)
        writeKVNullableString(sb, "activeSwapOptionKey", b.activeSwapOptionKey)
        writeKVRaw(sb, "originDailyRoutineId") { writeNullableLong(sb, b.originDailyRoutineId) }
        writeKV(sb, "originDailyRoutineTitle", b.originDailyRoutineTitle)
        writeKVInt(sb, "originSlotOccurrenceIndex", b.originSlotOccurrenceIndex)
        writeKVInt(sb, "originSlotTotalOccurrences", b.originSlotTotalOccurrences)
        writeKVBool(sb, "saveAsAlternativeChecked", b.saveAsAlternativeChecked)
        writeKVNullableString(sb, "swappedFromTitle", b.swappedFromTitle)
        if (b.cachedSwapOptions.isNotEmpty()) {
            writeKVRaw(sb, "cachedSwapOptions") {
                sb.append('{')
                var first = true
                b.cachedSwapOptions.forEach { (k, v) ->
                    if (!first) sb.append(',')
                    first = false
                    writeString(sb, k)
                    sb.append(':')
                    writeSwappedOptionCache(sb, v)
                }
                sb.append('}')
            }
        }
        sb.append('}')
    }

    internal fun writePrSlot(sb: StringBuilder, slot: ActiveTrackedPrSlotSnapshot) {
        sb.append('{')
        writeKVLong(sb, "movementId", slot.movementId, first = true)
        writeKV(sb, "movementName", slot.movementName)
        writeKVInt(sb, "rmReps", slot.rmReps)
        sb.append('}')
    }

    private fun writeRoutineTargetSpec(sb: StringBuilder, spec: ActiveRoutineTargetSpecSnapshot) {
        sb.append('{')
        writeKV(sb, "metric", spec.metric, first = true)
        writeKV(sb, "mode", spec.mode)
        writeKVInt(sb, "fixedValue", spec.fixedValue)
        writeKVRaw(sb, "perSetValues") {
            writeArray(sb, spec.perSetValues) { sb.append(it) }
        }
        sb.append('}')
    }

    internal fun writeRoutineAlternative(sb: StringBuilder, alt: ActiveRoutineAlternativeSnapshot) {
        sb.append('{')
        writeKV(sb, "kind", alt.kind, first = true)
        writeKVLong(sb, "blockId", alt.blockId)
        writeKV(sb, "blockTitle", alt.blockTitle)
        writeKVLong(sb, "exerciseId", alt.exerciseId)
        writeKV(sb, "exerciseName", alt.exerciseName)
        writeKV(sb, "note", alt.note)
        writeKVRaw(sb, "defaultTrackedPrs") {
            writeArray(sb, alt.defaultTrackedPrs) { writePrSlot(sb, it) }
        }
        writeKVRaw(sb, "targetSetsCount") {
            if (alt.targetSetsCount == null) sb.append("null") else sb.append(alt.targetSetsCount)
        }
        writeKVRaw(sb, "targetSpec") {
            if (alt.targetSpec == null) sb.append("null") else writeRoutineTargetSpec(sb, alt.targetSpec)
        }
        writeKVRaw(sb, "exerciseTargets") {
            sb.append('{')
            var first = true
            alt.exerciseTargets.forEach { (k, v) ->
                if (!first) sb.append(',')
                first = false
                writeString(sb, k.toString())
                sb.append(':')
                writeRoutineTargetSpec(sb, v)
            }
            sb.append('}')
        }
        writeKVRaw(sb, "exerciseTargetsByName") {
            sb.append('{')
            var first = true
            alt.exerciseTargetsByName.forEach { (k, v) ->
                if (!first) sb.append(',')
                first = false
                writeString(sb, k)
                sb.append(':')
                writeRoutineTargetSpec(sb, v)
            }
            sb.append('}')
        }
        if (!alt.waveTimerSeconds.isNullOrEmpty()) {
            writeKVRaw(sb, "waveTimerSeconds") {
                writeArray(sb, alt.waveTimerSeconds) { sb.append(it) }
            }
        }
        if (!alt.setSetupJson.isNullOrBlank()) {
            writeKV(sb, "setSetupJson", alt.setSetupJson)
        }
        sb.append('}')
    }

    internal fun writeRoutineItem(sb: StringBuilder, item: ActiveRoutineItemSnapshot) {
        sb.append('{')
        writeKV(sb, "kind", item.kind, first = true)
        writeKVLong(sb, "blockId", item.blockId)
        writeKV(sb, "blockTitle", item.blockTitle)
        writeKVLong(sb, "exerciseId", item.exerciseId)
        writeKV(sb, "exerciseName", item.exerciseName)
        writeKV(sb, "note", item.note)
        writeKVRaw(sb, "defaultTrackedPrs") {
            writeArray(sb, item.defaultTrackedPrs) { writePrSlot(sb, it) }
        }
        writeKVRaw(sb, "targetSetsCount") {
            if (item.targetSetsCount == null) sb.append("null") else sb.append(item.targetSetsCount)
        }
        writeKVRaw(sb, "targetSpec") {
            if (item.targetSpec == null) sb.append("null") else writeRoutineTargetSpec(sb, item.targetSpec)
        }
        writeKVRaw(sb, "exerciseTargets") {
            sb.append('{')
            var first = true
            item.exerciseTargets.forEach { (k, v) ->
                if (!first) sb.append(',')
                first = false
                writeString(sb, k.toString())
                sb.append(':')
                writeRoutineTargetSpec(sb, v)
            }
            sb.append('}')
        }
        writeKVRaw(sb, "exerciseTargetsByName") {
            sb.append('{')
            var first = true
            item.exerciseTargetsByName.forEach { (k, v) ->
                if (!first) sb.append(',')
                first = false
                writeString(sb, k)
                sb.append(':')
                writeRoutineTargetSpec(sb, v)
            }
            sb.append('}')
        }
        if (item.alternatives.isNotEmpty()) {
            writeKVRaw(sb, "alternatives") {
                writeArray(sb, item.alternatives) { writeRoutineAlternative(sb, it) }
            }
        }
        if (!item.waveTimerSeconds.isNullOrEmpty()) {
            writeKVRaw(sb, "waveTimerSeconds") {
                writeArray(sb, item.waveTimerSeconds) { sb.append(it) }
            }
        }
        if (!item.setSetupJson.isNullOrBlank()) {
            writeKV(sb, "setSetupJson", item.setSetupJson)
        }
        sb.append('}')
    }

    private fun writeExerciseSection(sb: StringBuilder, sec: ActiveExerciseSectionSnapshot) {
        sb.append('{')
        writeKVLong(sb, "exerciseId", sec.exerciseId, first = true)
        writeKV(sb, "exerciseName", sec.exerciseName)
        writeKVNullableString(sb, "lastSessionDateLabel", sec.lastSessionDateLabel)
        writeKV(sb, "activeMetric", sec.activeMetric)
        writeKVRaw(sb, "weights") { writeArray(sb, sec.weights) { writeString(sb, it) } }
        writeKVRaw(sb, "perSetReps") { writeArray(sb, sec.perSetReps) { sb.append(it) } }
        writeKVRaw(sb, "repsInputs") { writeArray(sb, sec.repsInputs) { writeString(sb, it) } }
        writeKVRaw(sb, "metricInputs") { writeArray(sb, sec.metricInputs) { writeString(sb, it) } }
        writeKVRaw(sb, "groupIndices") {
            writeArray(sb, sec.groupIndices) { if (it == null) sb.append("null") else sb.append(it) }
        }
        writeKVRaw(sb, "skippedFlags") { writeArray(sb, sec.skippedFlags) { sb.append(it) } }
        writeKVInt(sb, "defaultReps", sec.defaultReps)
        writeKVRaw(sb, "sourceBlockId") { writeNullableLong(sb, sec.sourceBlockId) }
        writeKV(sb, "rawFormat", sec.rawFormat)
        writeKV(sb, "rawScheme", sec.rawScheme)
        writeKV(sb, "rawSection", sec.rawSection)
        writeKV(sb, "rawKind", sec.rawKind)
        writeKVBool(sb, "rawIsCompleted", sec.rawIsCompleted)
        writeKV(sb, "subBlockTitle", sec.subBlockTitle)
        writeKVNullableString(sb, "targetBanner", sec.targetBanner)
        writeKV(sb, "rawNotes", sec.rawNotes)
        writeKV(sb, "libraryMetricType", sec.libraryMetricType)
        if (sec.setNotes.isNotEmpty()) {
            writeKVRaw(sb, "setNotes") { writeArray(sb, sec.setNotes) { writeString(sb, it) } }
        }
        if (sec.warmupFlags.isNotEmpty()) {
            writeKVRaw(sb, "warmupFlags") { writeArray(sb, sec.warmupFlags) { sb.append(it) } }
        }
        if (sec.failedFlags.isNotEmpty()) {
            writeKVRaw(sb, "failedFlags") { writeArray(sb, sec.failedFlags) { sb.append(it) } }
        }
        if (!sec.setSetupJson.isNullOrBlank()) {
            writeKV(sb, "setSetupJson", sec.setSetupJson)
        }
        if (!sec.subBoutsJson.isNullOrBlank()) {
            writeKV(sb, "subBoutsJson", sec.subBoutsJson)
        }
        if (sec.usesBodyWeight) {
            writeKVBool(sb, "usesBodyWeight", true)
        }
        if (sec.bodyWeightKgSnapshot != null && sec.bodyWeightKgSnapshot.isFinite() && sec.bodyWeightKgSnapshot >= 0.0) {
            writeKVRaw(sb, "bodyWeightKgSnapshot") { sb.append(sec.bodyWeightKgSnapshot) }
        }
        if (sec.isBodyWeightOverridden) {
            writeKVBool(sb, "isBodyWeightOverridden", true)
        }
        if (sec.bandModes.isNotEmpty()) {
            writeKVRaw(sb, "bandModes") { writeArray(sb, sec.bandModes) { writeString(sb, it) } }
        }
        if (sec.bandLabels.isNotEmpty()) {
            writeKVRaw(sb, "bandLabels") { writeArray(sb, sec.bandLabels) { writeString(sb, it) } }
        }
        sb.append('}')
    }

    private fun writeLegacyBlock(sb: StringBuilder, blk: ActiveLegacyBlockSnapshot) {
        sb.append('{')
        writeKV(sb, "name", blk.name, first = true)
        writeKV(sb, "kind", blk.kind)
        writeKV(sb, "format", blk.format)
        writeKV(sb, "scheme", blk.scheme)
        writeKVRaw(sb, "exerciseId") { writeNullableLong(sb, blk.exerciseId) }
        writeKV(sb, "newExerciseName", blk.newExerciseName)
        writeKVRaw(sb, "routineId") { writeNullableLong(sb, blk.routineId) }
        writeKVRaw(sb, "sequenceExerciseIds") { writeArray(sb, blk.sequenceExerciseIds) { sb.append(it) } }
        writeKV(sb, "description", blk.description)
        writeKV(sb, "resultText", blk.resultText)
        writeKV(sb, "resultValue", blk.resultValue)
        writeKVBool(sb, "recordRm", blk.recordRm)
        writeKV(sb, "rmReps", blk.rmReps)
        writeKV(sb, "rmWeight", blk.rmWeight)
        writeKVBool(sb, "isExpanded", blk.isExpanded)
        writeKV(sb, "section", blk.section)
        writeKV(sb, "exerciseIdsCsv", blk.exerciseIdsCsv)
        writeKV(sb, "subBlock", blk.subBlock)
        writeKVBool(sb, "isCompleted", blk.isCompleted)
        writeKVRaw(sb, "dailyRoutineId") { writeNullableLong(sb, blk.dailyRoutineId) }
        writeKVRaw(sb, "sets") {
            writeArray(sb, blk.sets) { st ->
                sb.append('{')
                writeKV(sb, "reps", st.reps, first = true)
                writeKV(sb, "value", st.value)
                writeKV(sb, "group", st.group)
                writeKVBool(sb, "isWarmup", st.isWarmup)
                writeKVBool(sb, "isFailed", st.isFailed)
                if (st.notes.isNotEmpty()) {
                    writeKV(sb, "notes", st.notes)
                }
                if (st.bodyWeightKgSnapshot != null && st.bodyWeightKgSnapshot.isFinite() && st.bodyWeightKgSnapshot >= 0.0) {
                    writeKVRaw(sb, "bodyWeightKgSnapshot") { sb.append(st.bodyWeightKgSnapshot) }
                }
                if (!st.bandMode.isNullOrBlank()) {
                    writeKV(sb, "bandMode", st.bandMode)
                }
                if (!st.bandLabel.isNullOrBlank()) {
                    writeKV(sb, "bandLabel", st.bandLabel)
                }
                sb.append('}')
            }
        }
        sb.append('}')
    }

    internal fun writeKV(sb: StringBuilder, key: String, value: String, first: Boolean = false) {
        writeKVRaw(sb, key, first) { writeString(sb, value) }
    }

    private fun writeKVNullableString(sb: StringBuilder, key: String, value: String?, first: Boolean = false) {
        writeKVRaw(sb, key, first) {
            if (value == null) sb.append("null") else writeString(sb, value)
        }
    }

    internal fun writeKVLong(sb: StringBuilder, key: String, value: Long, first: Boolean = false) {
        writeKVRaw(sb, key, first) { sb.append(value) }
    }

    internal fun writeKVInt(sb: StringBuilder, key: String, value: Int, first: Boolean = false) {
        writeKVRaw(sb, key, first) { sb.append(value) }
    }

    private fun writeKVBool(sb: StringBuilder, key: String, value: Boolean, first: Boolean = false) {
        writeKVRaw(sb, key, first) { sb.append(value) }
    }

    internal inline fun writeKVRaw(sb: StringBuilder, key: String, first: Boolean = false, writer: () -> Unit) {
        if (!first) sb.append(',')
        writeString(sb, key)
        sb.append(':')
        writer()
    }

    internal fun writeNullableLong(sb: StringBuilder, value: Long?) {
        if (value == null) sb.append("null") else sb.append(value)
    }

    internal inline fun <T> writeArray(sb: StringBuilder, items: List<T>, writeItem: (T) -> Unit) {
        sb.append('[')
        items.forEachIndexed { idx, item ->
            if (idx > 0) sb.append(',')
            writeItem(item)
        }
        sb.append(']')
    }

    private fun writeStringMap(sb: StringBuilder, map: Map<String, String>) {
        sb.append('{')
        var first = true
        map.forEach { (k, v) ->
            if (!first) sb.append(',')
            first = false
            writeString(sb, k)
            sb.append(':')
            writeString(sb, v)
        }
        sb.append('}')
    }

    private fun writeBooleanMap(sb: StringBuilder, map: Map<String, Boolean>) {
        sb.append('{')
        var first = true
        map.forEach { (k, v) ->
            if (!first) sb.append(',')
            first = false
            writeString(sb, k)
            sb.append(':')
            sb.append(v)
        }
        sb.append('}')
    }

    internal fun writeString(sb: StringBuilder, value: String) {
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append("\\u")
                        sb.append(ch.code.toString(16).padStart(4, '0'))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
    }

    // --- Reader ---------------------------------------------------------------

    private fun readSnapshot(m: Map<*, *>): ActiveWorkoutDraftSnapshot {
        val loadedList = (m["loadedBlocks"] as? List<*>)?.mapNotNull {
            (it as? Map<*, *>)?.let(::readLoadedBlock)
        }.orEmpty()
        val legacyList = (m["legacyBlocks"] as? List<*>)?.mapNotNull {
            (it as? Map<*, *>)?.let(::readLegacyBlock)
        }.orEmpty()
        val removedList = (m["recentlyRemovedItems"] as? List<*>)?.mapNotNull { raw ->
            (raw as? Map<*, *>)?.let { itemMap ->
                runCatching { readRemovedWorkoutItem(itemMap) }.getOrNull()
            }
        }.orEmpty()
        return ActiveWorkoutDraftSnapshot(
            schemaVersion = (m["schemaVersion"] as? Number)?.toInt() ?: ActiveWorkoutDraftSnapshot.CURRENT_SCHEMA_VERSION,
            selectedCycleId = (m["selectedCycleId"] as? Number)?.toLong(),
            dateEpochDay = (m["dateEpochDay"] as? Number)?.toLong() ?: LocalDate.now().toEpochDay(),
            title = m["title"] as? String ?: "",
            notes = m["notes"] as? String ?: "",
            showSessionMeta = m["showSessionMeta"] as? Boolean ?: false,
            loadedRoutineId = (m["loadedRoutineId"] as? Number)?.toLong(),
            loadedRoutineTitle = m["loadedRoutineTitle"] as? String ?: "",
            initialRoutineSignature = m["initialRoutineSignature"] as? String ?: "",
            syncRoutineTemplateChecked = m["syncRoutineTemplateChecked"] as? Boolean ?: false,
            scrollOffsetPx = ((m["scrollOffsetPx"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            loadedBlocks = loadedList,
            legacyBlocks = legacyList,
            updatedAtEpochMillis = (m["updatedAtEpochMillis"] as? Number)?.toLong() ?: 0L,
            recentlyRemovedItems = removedList,
            timingDraft = (m["timingDraft"] as? Map<*, *>)?.let {
                runCatching { com.fractanomics.crosstraining.data.model.SessionTimingCodec.readDraft(it) }.getOrNull()
            }
        )
    }

    private fun readRemovedWorkoutItem(m: Map<*, *>): ActiveRemovedWorkoutItemSnapshot? {
        val removalId = (m["removalId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val loadedBlock = (m["loadedBlock"] as? Map<*, *>)?.let(::readLoadedBlock)
        val legacyBlock = (m["legacyBlock"] as? Map<*, *>)?.let(::readLegacyBlock)
        if (loadedBlock == null && legacyBlock == null) return null
        return ActiveRemovedWorkoutItemSnapshot(
            removalId = removalId,
            originalIndex = ((m["originalIndex"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            kind = m["kind"] as? String ?: "SIMPLIFIED_COMPLEX",
            displayTitle = m["displayTitle"] as? String ?: "",
            loggedSetsCount = ((m["loggedSetsCount"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            removedAtEpochMillis = ((m["removedAtEpochMillis"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
            loadedBlock = loadedBlock,
            legacyBlock = legacyBlock
        )
    }

    private fun readSwappedOptionCache(m: Map<*, *>): ActiveSwappedOptionCacheSnapshot {
        val blockExercises = (m["blockExercises"] as? List<*>)?.mapNotNull { raw ->
            val em = raw as? Map<*, *> ?: return@mapNotNull null
            ActiveBlockExerciseSnapshot(
                id = (em["id"] as? Number)?.toLong() ?: 0L,
                name = em["name"] as? String ?: "",
                tracksRepMax = em["tracksRepMax"] as? Boolean ?: false
            )
        }.orEmpty()
        val trackedSlots = (m["trackedPrSlots"] as? List<*>)?.mapNotNull { raw ->
            (raw as? Map<*, *>)?.let(::readPrSlot)
        }.orEmpty()
        val prOverrides = readStringMap(m["prWeightOverrides"] as? Map<*, *>)
        val customFlags = readBooleanMap(m["customWeightOverrideFlags"] as? Map<*, *>)
        val explicitFlags = readBooleanMap(m["explicitlyAppliedPrKeys"] as? Map<*, *>)
        val persistedFlags = readBooleanMap(m["persistedSessionPrKeys"] as? Map<*, *>)
        val sections = (m["exerciseSections"] as? List<*>)?.mapNotNull { raw ->
            (raw as? Map<*, *>)?.let(::readExerciseSection)
        }.orEmpty()
        return ActiveSwappedOptionCacheSnapshot(
            itemKind = m["itemKind"] as? String ?: "BLOCK",
            blockId = (m["blockId"] as? Number)?.toLong() ?: 0L,
            blockTitle = m["blockTitle"] as? String ?: "",
            blockInstructions = m["blockInstructions"] as? String ?: "",
            blockExercises = blockExercises,
            rawFormat = m["rawFormat"] as? String ?: "",
            rawScheme = m["rawScheme"] as? String ?: "",
            rawSection = m["rawSection"] as? String ?: "",
            rawKind = m["rawKind"] as? String ?: "STRENGTH",
            rawIsCompleted = m["rawIsCompleted"] as? Boolean ?: true,
            lastSessionDateFormatted = m["lastSessionDateFormatted"] as? String,
            hasPreFilledHistory = m["hasPreFilledHistory"] as? Boolean ?: false,
            trackedPrSlots = trackedSlots,
            prWeightOverrides = prOverrides,
            customWeightOverrideFlags = customFlags,
            explicitlyAppliedPrKeys = explicitFlags,
            persistedSessionPrKeys = persistedFlags,
            exerciseSections = sections
        )
    }

    private fun readLoadedBlock(m: Map<*, *>): ActiveLoadedBlockSnapshot {
        val uiKey = (m["uiKey"] as? String).orEmpty()
        require(uiKey.isNotBlank())
        val blockExercises = (m["blockExercises"] as? List<*>)?.mapNotNull { raw ->
            val em = raw as? Map<*, *> ?: return@mapNotNull null
            ActiveBlockExerciseSnapshot(
                id = (em["id"] as? Number)?.toLong() ?: 0L,
                name = em["name"] as? String ?: "",
                tracksRepMax = em["tracksRepMax"] as? Boolean ?: false
            )
        }.orEmpty()
        val trackedSlots = (m["trackedPrSlots"] as? List<*>)?.mapNotNull { raw ->
            (raw as? Map<*, *>)?.let(::readPrSlot)
        }.orEmpty()
        val prOverrides = readStringMap(m["prWeightOverrides"] as? Map<*, *>)
        val customFlags = readBooleanMap(m["customWeightOverrideFlags"] as? Map<*, *>)
        val explicitFlags = readBooleanMap(m["explicitlyAppliedPrKeys"] as? Map<*, *>)
        val routineItem = (m["sourceRoutineItem"] as? Map<*, *>)?.let(::readRoutineItem)
        val sections = (m["exerciseSections"] as? List<*>)?.mapNotNull { raw ->
            (raw as? Map<*, *>)?.let(::readExerciseSection)
        }.orEmpty()
        val cachedSwapOptions = linkedMapOf<String, ActiveSwappedOptionCacheSnapshot>()
        (m["cachedSwapOptions"] as? Map<*, *>)?.forEach { (k, v) ->
            val key = k as? String ?: return@forEach
            val cacheMap = v as? Map<*, *> ?: return@forEach
            cachedSwapOptions[key] = readSwappedOptionCache(cacheMap)
        }

        return ActiveLoadedBlockSnapshot(
            uiKey = uiKey,
            itemKind = m["itemKind"] as? String ?: "BLOCK",
            blockId = (m["blockId"] as? Number)?.toLong() ?: 0L,
            blockTitle = m["blockTitle"] as? String ?: "",
            blockInstructions = m["blockInstructions"] as? String ?: "",
            blockExercises = blockExercises,
            rawFormat = m["rawFormat"] as? String ?: "",
            rawScheme = m["rawScheme"] as? String ?: "",
            rawSection = m["rawSection"] as? String ?: "",
            rawKind = m["rawKind"] as? String ?: "STRENGTH",
            rawIsCompleted = m["rawIsCompleted"] as? Boolean ?: true,
            lastSessionDateFormatted = m["lastSessionDateFormatted"] as? String,
            hasPreFilledHistory = m["hasPreFilledHistory"] as? Boolean ?: false,
            trackedPrSlots = trackedSlots,
            prWeightOverrides = prOverrides,
            customWeightOverrideFlags = customFlags,
            explicitlyAppliedPrKeys = explicitFlags,
            sourceRoutineItem = routineItem,
            exerciseSections = sections,
            sourceDailyRoutineId = (m["sourceDailyRoutineId"] as? Number)?.toLong(),
            sourceDailyRoutineTitle = m["sourceDailyRoutineTitle"] as? String ?: "",
            activeSwapOptionKey = m["activeSwapOptionKey"] as? String,
            originDailyRoutineId = (m["originDailyRoutineId"] as? Number)?.toLong(),
            originDailyRoutineTitle = m["originDailyRoutineTitle"] as? String ?: "",
            originSlotOccurrenceIndex = ((m["originSlotOccurrenceIndex"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            originSlotTotalOccurrences = ((m["originSlotTotalOccurrences"] as? Number)?.toInt() ?: 1).coerceAtLeast(1),
            saveAsAlternativeChecked = m["saveAsAlternativeChecked"] as? Boolean ?: false,
            swappedFromTitle = m["swappedFromTitle"] as? String,
            cachedSwapOptions = cachedSwapOptions
        )
    }

    internal fun readPrSlot(m: Map<*, *>): ActiveTrackedPrSlotSnapshot =
        ActiveTrackedPrSlotSnapshot(
            movementId = (m["movementId"] as? Number)?.toLong() ?: 0L,
            movementName = m["movementName"] as? String ?: "",
            rmReps = (m["rmReps"] as? Number)?.toInt() ?: 1
        )

    private fun readRoutineTargetSpec(m: Map<*, *>): ActiveRoutineTargetSpecSnapshot =
        ActiveRoutineTargetSpecSnapshot(
            metric = m["metric"] as? String ?: "REPS",
            mode = m["mode"] as? String ?: "FIXED",
            fixedValue = (m["fixedValue"] as? Number)?.toInt() ?: 1,
            perSetValues = (m["perSetValues"] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() }.orEmpty()
        )

    internal fun readRoutineAlternative(m: Map<*, *>): ActiveRoutineAlternativeSnapshot {
        val defaultPrs = (m["defaultTrackedPrs"] as? List<*>)?.mapNotNull {
            (it as? Map<*, *>)?.let(::readPrSlot)
        }.orEmpty()
        val targetSpec = (m["targetSpec"] as? Map<*, *>)?.let(::readRoutineTargetSpec)
        val targetsById = linkedMapOf<Long, ActiveRoutineTargetSpecSnapshot>()
        (m["exerciseTargets"] as? Map<*, *>)?.forEach { (k, v) ->
            val id = (k as? String)?.toLongOrNull() ?: return@forEach
            val specMap = v as? Map<*, *> ?: return@forEach
            targetsById[id] = readRoutineTargetSpec(specMap)
        }
        val targetsByName = linkedMapOf<String, ActiveRoutineTargetSpecSnapshot>()
        (m["exerciseTargetsByName"] as? Map<*, *>)?.forEach { (k, v) ->
            val key = k as? String ?: return@forEach
            val specMap = v as? Map<*, *> ?: return@forEach
            targetsByName[key] = readRoutineTargetSpec(specMap)
        }
        val waveTimerSeconds = (m["waveTimerSeconds"] as? List<*>)
            ?.mapNotNull { (it as? Number)?.toInt() }
            ?.takeIf { it.isNotEmpty() }
        return ActiveRoutineAlternativeSnapshot(
            kind = m["kind"] as? String ?: "BLOCK",
            blockId = (m["blockId"] as? Number)?.toLong() ?: 0L,
            blockTitle = m["blockTitle"] as? String ?: "",
            exerciseId = (m["exerciseId"] as? Number)?.toLong() ?: 0L,
            exerciseName = m["exerciseName"] as? String ?: "",
            note = m["note"] as? String ?: "",
            defaultTrackedPrs = defaultPrs,
            targetSetsCount = (m["targetSetsCount"] as? Number)?.toInt(),
            targetSpec = targetSpec,
            exerciseTargets = targetsById,
            exerciseTargetsByName = targetsByName,
            waveTimerSeconds = waveTimerSeconds,
            setSetupJson = (m["setSetupJson"] as? String)?.takeIf { it.isNotBlank() }
        )
    }

    internal fun readRoutineItem(m: Map<*, *>): ActiveRoutineItemSnapshot {
        val defaultPrs = (m["defaultTrackedPrs"] as? List<*>)?.mapNotNull {
            (it as? Map<*, *>)?.let(::readPrSlot)
        }.orEmpty()
        val targetSpec = (m["targetSpec"] as? Map<*, *>)?.let(::readRoutineTargetSpec)
        val targetsById = linkedMapOf<Long, ActiveRoutineTargetSpecSnapshot>()
        (m["exerciseTargets"] as? Map<*, *>)?.forEach { (k, v) ->
            val id = (k as? String)?.toLongOrNull() ?: return@forEach
            val specMap = v as? Map<*, *> ?: return@forEach
            targetsById[id] = readRoutineTargetSpec(specMap)
        }
        val targetsByName = linkedMapOf<String, ActiveRoutineTargetSpecSnapshot>()
        (m["exerciseTargetsByName"] as? Map<*, *>)?.forEach { (k, v) ->
            val key = k as? String ?: return@forEach
            val specMap = v as? Map<*, *> ?: return@forEach
            targetsByName[key] = readRoutineTargetSpec(specMap)
        }
        val alternatives = (m["alternatives"] as? List<*>)?.mapNotNull {
            (it as? Map<*, *>)?.let(::readRoutineAlternative)
        }.orEmpty()
        val waveTimerSeconds = (m["waveTimerSeconds"] as? List<*>)
            ?.mapNotNull { (it as? Number)?.toInt() }
            ?.takeIf { it.isNotEmpty() }
        return ActiveRoutineItemSnapshot(
            kind = m["kind"] as? String ?: "BLOCK",
            blockId = (m["blockId"] as? Number)?.toLong() ?: 0L,
            blockTitle = m["blockTitle"] as? String ?: "",
            exerciseId = (m["exerciseId"] as? Number)?.toLong() ?: 0L,
            exerciseName = m["exerciseName"] as? String ?: "",
            note = m["note"] as? String ?: "",
            defaultTrackedPrs = defaultPrs,
            targetSetsCount = (m["targetSetsCount"] as? Number)?.toInt(),
            targetSpec = targetSpec,
            exerciseTargets = targetsById,
            exerciseTargetsByName = targetsByName,
            alternatives = alternatives,
            waveTimerSeconds = waveTimerSeconds,
            setSetupJson = (m["setSetupJson"] as? String)?.takeIf { it.isNotBlank() }
        )
    }

    private fun readExerciseSection(m: Map<*, *>): ActiveExerciseSectionSnapshot =
        ActiveExerciseSectionSnapshot(
            exerciseId = (m["exerciseId"] as? Number)?.toLong() ?: 0L,
            exerciseName = m["exerciseName"] as? String ?: "",
            lastSessionDateLabel = m["lastSessionDateLabel"] as? String,
            activeMetric = m["activeMetric"] as? String ?: "REPS",
            weights = readStringList(m["weights"] as? List<*>),
            perSetReps = (m["perSetReps"] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() }.orEmpty(),
            repsInputs = readStringList(m["repsInputs"] as? List<*>),
            metricInputs = readStringList(m["metricInputs"] as? List<*>),
            groupIndices = (m["groupIndices"] as? List<*>)?.map { (it as? Number)?.toInt() }.orEmpty(),
            skippedFlags = (m["skippedFlags"] as? List<*>)?.map { it as? Boolean ?: false }.orEmpty(),
            defaultReps = (m["defaultReps"] as? Number)?.toInt() ?: 1,
            sourceBlockId = (m["sourceBlockId"] as? Number)?.toLong(),
            rawFormat = m["rawFormat"] as? String ?: "",
            rawScheme = m["rawScheme"] as? String ?: "",
            rawSection = m["rawSection"] as? String ?: "",
            rawKind = m["rawKind"] as? String ?: "STRENGTH",
            rawIsCompleted = m["rawIsCompleted"] as? Boolean ?: true,
            subBlockTitle = m["subBlockTitle"] as? String ?: "",
            targetBanner = m["targetBanner"] as? String,
            rawNotes = m["rawNotes"] as? String ?: "",
            libraryMetricType = m["libraryMetricType"] as? String ?: "WEIGHT",
            setNotes = readStringList(m["setNotes"] as? List<*>),
            warmupFlags = (m["warmupFlags"] as? List<*>)?.map { it as? Boolean ?: false }.orEmpty(),
            failedFlags = (m["failedFlags"] as? List<*>)?.map { it as? Boolean ?: false }.orEmpty(),
            setSetupJson = (m["setSetupJson"] as? String)?.takeIf { it.isNotBlank() },
            subBoutsJson = (m["subBoutsJson"] as? String)?.takeIf { it.isNotBlank() },
            usesBodyWeight = m["usesBodyWeight"] as? Boolean ?: false,
            bodyWeightKgSnapshot = (m["bodyWeightKgSnapshot"] as? Number)?.toDouble()?.takeIf { it.isFinite() && it >= 0.0 },
            isBodyWeightOverridden = m["isBodyWeightOverridden"] as? Boolean ?: false,
            bandModes = readStringList(m["bandModes"] as? List<*>),
            bandLabels = readStringList(m["bandLabels"] as? List<*>)
        )

    private fun readLegacyBlock(m: Map<*, *>): ActiveLegacyBlockSnapshot {
        val sets = (m["sets"] as? List<*>)?.mapNotNull { raw ->
            val sm = raw as? Map<*, *> ?: return@mapNotNull null
            ActiveLegacySetSnapshot(
                reps = sm["reps"] as? String ?: "",
                value = sm["value"] as? String ?: "",
                group = sm["group"] as? String ?: "",
                isWarmup = sm["isWarmup"] as? Boolean ?: false,
                isFailed = sm["isFailed"] as? Boolean ?: false,
                notes = sm["notes"] as? String ?: "",
                bodyWeightKgSnapshot = (sm["bodyWeightKgSnapshot"] as? Number)?.toDouble()?.takeIf { it.isFinite() && it >= 0.0 },
                bandMode = (sm["bandMode"] as? String)?.takeIf { it.isNotBlank() },
                bandLabel = (sm["bandLabel"] as? String)?.takeIf { it.isNotBlank() }
            )
        }.orEmpty().ifEmpty { listOf(ActiveLegacySetSnapshot()) }

        return ActiveLegacyBlockSnapshot(
            name = m["name"] as? String ?: "",
            kind = m["kind"] as? String ?: "STRENGTH",
            format = m["format"] as? String ?: "",
            scheme = m["scheme"] as? String ?: "",
            exerciseId = (m["exerciseId"] as? Number)?.toLong(),
            newExerciseName = m["newExerciseName"] as? String ?: "",
            routineId = (m["routineId"] as? Number)?.toLong(),
            sequenceExerciseIds = (m["sequenceExerciseIds"] as? List<*>)?.mapNotNull { (it as? Number)?.toLong() }.orEmpty(),
            description = m["description"] as? String ?: "",
            resultText = m["resultText"] as? String ?: "",
            resultValue = m["resultValue"] as? String ?: "",
            recordRm = m["recordRm"] as? Boolean ?: false,
            rmReps = m["rmReps"] as? String ?: "1",
            rmWeight = m["rmWeight"] as? String ?: "",
            isExpanded = m["isExpanded"] as? Boolean ?: false,
            section = m["section"] as? String ?: "",
            exerciseIdsCsv = m["exerciseIdsCsv"] as? String ?: "",
            subBlock = m["subBlock"] as? String ?: "",
            isCompleted = m["isCompleted"] as? Boolean ?: true,
            dailyRoutineId = (m["dailyRoutineId"] as? Number)?.toLong(),
            sets = sets
        )
    }

    private fun readStringList(raw: List<*>?): List<String> =
        raw?.map { it as? String ?: "" }.orEmpty()

    private fun readStringMap(raw: Map<*, *>?): Map<String, String> {
        if (raw == null) return emptyMap()
        val out = linkedMapOf<String, String>()
        raw.forEach { (k, v) ->
            val key = k as? String ?: return@forEach
            val value = v as? String ?: return@forEach
            out[key] = value
        }
        return out
    }

    private fun readBooleanMap(raw: Map<*, *>?): Map<String, Boolean> {
        if (raw == null) return emptyMap()
        val out = linkedMapOf<String, Boolean>()
        raw.forEach { (k, v) ->
            val key = k as? String ?: return@forEach
            val value = v as? Boolean ?: return@forEach
            out[key] = value
        }
        return out
    }

    // --- Minimal RFC-8259 Recursive-Descent Parser --------------------------

    private class JsonParser(private val src: String) {
        private var pos = 0

        fun parseRoot(): Any? {
            skipWhitespace()
            val v = parseValue()
            skipWhitespace()
            if (pos != src.length) error("Trailing characters at $pos")
            return v
        }

        private fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= src.length) error("Unexpected EOF")
            return when (val ch = src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't', 'f' -> parseBoolean()
                'n' -> parseNull()
                '-', in '0'..'9' -> parseNumber()
                else -> error("Unexpected char '$ch' at $pos")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            expect('{')
            skipWhitespace()
            val map = linkedMapOf<String, Any?>()
            if (peek() == '}') {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                expect(':')
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> error("Expected ',' or '}' at $pos")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            skipWhitespace()
            val list = mutableListOf<Any?>()
            if (peek() == ']') {
                pos++
                return list
            }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> error("Expected ',' or ']' at $pos")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) error("Unterminated escape")
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > src.length) error("Invalid unicode escape")
                                val hex = src.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> error("Invalid escape '\\$esc'")
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            error("Unterminated string")
        }

        private fun parseBoolean(): Boolean {
            return if (src.startsWith("true", pos)) {
                pos += 4
                true
            } else if (src.startsWith("false", pos)) {
                pos += 5
                false
            } else {
                error("Invalid boolean at $pos")
            }
        }

        private fun parseNull(): Any? {
            if (!src.startsWith("null", pos)) error("Invalid null at $pos")
            pos += 4
            return null
        }

        private fun parseNumber(): Number {
            val start = pos
            if (src[pos] == '-') pos++
            while (pos < src.length && src[pos].isDigit()) pos++
            var isFloat = false
            if (pos < src.length && src[pos] == '.') {
                isFloat = true
                pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            val token = src.substring(start, pos)
            return if (isFloat) token.toDouble() else token.toLong()
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        private fun peek(): Char = if (pos < src.length) src[pos] else '\u0000'

        private fun expect(expected: Char) {
            if (pos >= src.length || src[pos] != expected) {
                error("Expected '$expected' at $pos")
            }
            pos++
        }
    }
}
