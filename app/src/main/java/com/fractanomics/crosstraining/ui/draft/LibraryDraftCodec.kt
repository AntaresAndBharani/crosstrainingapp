package com.fractanomics.crosstraining.ui.draft

import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType

/**
 * Pure-Kotlin JSON serializer/deserializer for [LibraryDraftsSnapshot].
 *
 * Reuses [ActiveWorkoutDraftCodec]'s RFC-8259 parser and writers so pure-JVM
 * unit tests execute deterministically without `org.json` Android stubs.
 */
object LibraryDraftCodec {

    fun encode(snapshot: LibraryDraftsSnapshot): String {
        val normalized = snapshot.normalized()
        val sb = StringBuilder(1024)
        sb.append('{')
        ActiveWorkoutDraftCodec.writeKVInt(sb, "schemaVersion", normalized.schemaVersion, first = true)
        ActiveWorkoutDraftCodec.writeKVRaw(sb, "routineDraft") {
            val draft = normalized.routineDraft
            if (draft == null) sb.append("null") else writeRoutineDraft(sb, draft)
        }
        ActiveWorkoutDraftCodec.writeKVRaw(sb, "complexDraft") {
            val draft = normalized.complexDraft
            if (draft == null) sb.append("null") else writeComplexDraft(sb, draft)
        }
        ActiveWorkoutDraftCodec.writeKVRaw(sb, "exerciseDraft") {
            val draft = normalized.exerciseDraft
            if (draft == null) sb.append("null") else writeExerciseDraft(sb, draft)
        }
        sb.append('}')
        return sb.toString()
    }

    fun decode(raw: String?): LibraryDraftsSnapshot? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val parsed = ActiveWorkoutDraftCodec.parseJsonRoot(raw) as? Map<*, *> ?: return null
            val schemaVersion = (parsed["schemaVersion"] as? Number)?.toInt() ?: return null
            if (schemaVersion != LibraryDraftsSnapshot.CURRENT_SCHEMA_VERSION) return null
            val snapshot = LibraryDraftsSnapshot(
                schemaVersion = schemaVersion,
                routineDraft = (parsed["routineDraft"] as? Map<*, *>)?.let(::readRoutineDraft),
                complexDraft = (parsed["complexDraft"] as? Map<*, *>)?.let(::readComplexDraft),
                exerciseDraft = (parsed["exerciseDraft"] as? Map<*, *>)?.let(::readExerciseDraft)
            ).normalized()
            snapshot.takeIf { !it.isEmpty() }
        }.getOrNull()
    }

    private fun writeRoutineDraft(sb: StringBuilder, draft: RoutineDraftSnapshot) {
        sb.append('{')
        ActiveWorkoutDraftCodec.writeKVRaw(sb, "editingRoutineId", first = true) {
            ActiveWorkoutDraftCodec.writeNullableLong(sb, draft.editingRoutineId)
        }
        ActiveWorkoutDraftCodec.writeKV(sb, "originalTitle", draft.originalTitle)
        ActiveWorkoutDraftCodec.writeKV(sb, "originalNotes", draft.originalNotes)
        ActiveWorkoutDraftCodec.writeKVRaw(sb, "originalItems") {
            ActiveWorkoutDraftCodec.writeArray(sb, draft.originalItems) {
                ActiveWorkoutDraftCodec.writeRoutineItem(sb, it)
            }
        }
        ActiveWorkoutDraftCodec.writeKV(sb, "title", draft.title)
        ActiveWorkoutDraftCodec.writeKV(sb, "notes", draft.notes)
        ActiveWorkoutDraftCodec.writeKVRaw(sb, "items") {
            ActiveWorkoutDraftCodec.writeArray(sb, draft.items) {
                ActiveWorkoutDraftCodec.writeRoutineItem(sb, it)
            }
        }
        ActiveWorkoutDraftCodec.writeKVInt(sb, "scrollOffsetPx", draft.scrollOffsetPx.coerceAtLeast(0))
        ActiveWorkoutDraftCodec.writeKVLong(sb, "updatedAtEpochMillis", draft.updatedAtEpochMillis)
        sb.append('}')
    }

    private fun writeComplexDraft(sb: StringBuilder, draft: ComplexDraftSnapshot) {
        sb.append('{')
        ActiveWorkoutDraftCodec.writeKVRaw(sb, "editingComplexId", first = true) {
            ActiveWorkoutDraftCodec.writeNullableLong(sb, draft.editingComplexId)
        }
        ActiveWorkoutDraftCodec.writeKV(sb, "originalTitle", draft.originalTitle)
        ActiveWorkoutDraftCodec.writeKV(sb, "originalInstructions", draft.originalInstructions)
        ActiveWorkoutDraftCodec.writeKVRaw(sb, "originalExerciseIds") {
            ActiveWorkoutDraftCodec.writeArray(sb, draft.originalExerciseIds) { sb.append(it) }
        }
        ActiveWorkoutDraftCodec.writeKV(sb, "title", draft.title)
        ActiveWorkoutDraftCodec.writeKV(sb, "instructions", draft.instructions)
        ActiveWorkoutDraftCodec.writeKVRaw(sb, "selectedExerciseIds") {
            ActiveWorkoutDraftCodec.writeArray(sb, draft.selectedExerciseIds) { sb.append(it) }
        }
        ActiveWorkoutDraftCodec.writeKVRaw(sb, "trackedPrs") {
            ActiveWorkoutDraftCodec.writeArray(sb, draft.trackedPrs) {
                ActiveWorkoutDraftCodec.writePrSlot(sb, it)
            }
        }
        ActiveWorkoutDraftCodec.writeKVInt(sb, "scrollOffsetPx", draft.scrollOffsetPx.coerceAtLeast(0))
        ActiveWorkoutDraftCodec.writeKVLong(sb, "updatedAtEpochMillis", draft.updatedAtEpochMillis)
        sb.append('}')
    }

    private fun writeExerciseDraft(sb: StringBuilder, draft: ExerciseDraftSnapshot) {
        sb.append('{')
        ActiveWorkoutDraftCodec.writeKVRaw(sb, "editingExerciseId", first = true) {
            ActiveWorkoutDraftCodec.writeNullableLong(sb, draft.editingExerciseId)
        }
        ActiveWorkoutDraftCodec.writeKV(sb, "originalName", draft.originalName)
        ActiveWorkoutDraftCodec.writeKV(sb, "originalCategory", draft.originalCategory)
        ActiveWorkoutDraftCodec.writeKV(sb, "originalMetricType", draft.originalMetricType)
        if (draft.originalUsesBodyWeight) {
            ActiveWorkoutDraftCodec.writeKVRaw(sb, "originalUsesBodyWeight") { sb.append(true) }
        }
        ActiveWorkoutDraftCodec.writeKV(sb, "name", draft.name)
        ActiveWorkoutDraftCodec.writeKV(sb, "category", draft.category)
        ActiveWorkoutDraftCodec.writeKV(sb, "metricType", draft.metricType)
        if (draft.usesBodyWeight) {
            ActiveWorkoutDraftCodec.writeKVRaw(sb, "usesBodyWeight") { sb.append(true) }
        }
        ActiveWorkoutDraftCodec.writeKVLong(sb, "updatedAtEpochMillis", draft.updatedAtEpochMillis)
        sb.append('}')
    }

    private fun readRoutineDraft(m: Map<*, *>): RoutineDraftSnapshot {
        val originalItems = (m["originalItems"] as? List<*>)?.mapNotNull {
            (it as? Map<*, *>)?.let(ActiveWorkoutDraftCodec::readRoutineItem)
        }.orEmpty()
        val items = (m["items"] as? List<*>)?.mapNotNull {
            (it as? Map<*, *>)?.let(ActiveWorkoutDraftCodec::readRoutineItem)
        }.orEmpty()
        return RoutineDraftSnapshot(
            editingRoutineId = (m["editingRoutineId"] as? Number)?.toLong(),
            originalTitle = m["originalTitle"] as? String ?: "",
            originalNotes = m["originalNotes"] as? String ?: "",
            originalItems = originalItems,
            title = m["title"] as? String ?: "",
            notes = m["notes"] as? String ?: "",
            items = items,
            scrollOffsetPx = ((m["scrollOffsetPx"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            updatedAtEpochMillis = (m["updatedAtEpochMillis"] as? Number)?.toLong() ?: 0L
        )
    }

    private fun readComplexDraft(m: Map<*, *>): ComplexDraftSnapshot {
        val originalExerciseIds = (m["originalExerciseIds"] as? List<*>)?.mapNotNull {
            (it as? Number)?.toLong()
        }.orEmpty()
        val selectedExerciseIds = (m["selectedExerciseIds"] as? List<*>)?.mapNotNull {
            (it as? Number)?.toLong()
        }.orEmpty()
        val trackedPrs = (m["trackedPrs"] as? List<*>)?.mapNotNull {
            (it as? Map<*, *>)?.let(ActiveWorkoutDraftCodec::readPrSlot)
        }.orEmpty()
        return ComplexDraftSnapshot(
            editingComplexId = (m["editingComplexId"] as? Number)?.toLong(),
            originalTitle = m["originalTitle"] as? String ?: "",
            originalInstructions = m["originalInstructions"] as? String ?: "",
            originalExerciseIds = originalExerciseIds,
            title = m["title"] as? String ?: "",
            instructions = m["instructions"] as? String ?: "",
            selectedExerciseIds = selectedExerciseIds,
            trackedPrs = trackedPrs,
            scrollOffsetPx = ((m["scrollOffsetPx"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            updatedAtEpochMillis = (m["updatedAtEpochMillis"] as? Number)?.toLong() ?: 0L
        )
    }

    private fun readExerciseDraft(m: Map<*, *>): ExerciseDraftSnapshot =
        ExerciseDraftSnapshot(
            editingExerciseId = (m["editingExerciseId"] as? Number)?.toLong(),
            originalName = m["originalName"] as? String ?: "",
            originalCategory = m["originalCategory"] as? String ?: ExerciseCategory.BARBELL.name,
            originalMetricType = m["originalMetricType"] as? String ?: MetricType.WEIGHT.name,
            originalUsesBodyWeight = m["originalUsesBodyWeight"] as? Boolean ?: false,
            name = m["name"] as? String ?: "",
            category = m["category"] as? String ?: ExerciseCategory.BARBELL.name,
            metricType = m["metricType"] as? String ?: MetricType.WEIGHT.name,
            usesBodyWeight = m["usesBodyWeight"] as? Boolean ?: false,
            updatedAtEpochMillis = (m["updatedAtEpochMillis"] as? Number)?.toLong() ?: 0L
        )
}
