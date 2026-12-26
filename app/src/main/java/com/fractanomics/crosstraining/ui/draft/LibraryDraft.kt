package com.fractanomics.crosstraining.ui.draft

import androidx.compose.runtime.Immutable
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.util.AvailableBlock
import com.fractanomics.crosstraining.util.DailyRoutine
import com.fractanomics.crosstraining.util.DailyRoutineAlternative
import com.fractanomics.crosstraining.util.DailyRoutineItem
import com.fractanomics.crosstraining.util.DailyRoutineTimerSpec
import com.fractanomics.crosstraining.util.ExerciseTargetMetric
import com.fractanomics.crosstraining.util.RoutineExerciseTargetSpec
import com.fractanomics.crosstraining.util.TargetMode
import com.fractanomics.crosstraining.util.TrackedPrSlot

enum class LibraryDraftKind(
    val singularLabel: String,
    val titleLabel: String,
    val tabIndex: Int
) {
    ROUTINE(singularLabel = "routine", titleLabel = "Routine", tabIndex = 0),
    COMPLEX(singularLabel = "complex", titleLabel = "Complex", tabIndex = 1),
    EXERCISE(singularLabel = "exercise", titleLabel = "Exercise", tabIndex = 2)
}

enum class LibraryDraftConflictAction {
    OPEN_FRESH,
    RESUME_EXISTING,
    PROMPT_CONFLICT
}

@Immutable
data class LibraryDraftBannerItem(
    val kind: LibraryDraftKind,
    val isEditMode: Boolean,
    val targetId: Long?,
    val badgeLabel: String,
    val title: String,
    val subtitle: String,
    val accessibilityLabel: String
)

@Immutable
data class RoutineDraftSnapshot(
    val editingRoutineId: Long? = null,
    val originalTitle: String = "",
    val originalNotes: String = "",
    val originalItems: List<ActiveRoutineItemSnapshot> = emptyList(),
    val title: String = "",
    val notes: String = "",
    val items: List<ActiveRoutineItemSnapshot> = emptyList(),
    val scrollOffsetPx: Int = 0,
    val updatedAtEpochMillis: Long = 0L
) {
    fun hasUnsavedChanges(): Boolean = if (editingRoutineId == null) {
        title.isNotBlank() || notes.isNotBlank() || items.isNotEmpty()
    } else {
        title != originalTitle || notes != originalNotes || items != originalItems
    }

    fun toBannerItem(): LibraryDraftBannerItem? {
        if (!hasUnsavedChanges()) return null
        val isEdit = editingRoutineId != null
        val resolvedTitle = title.trim()
            .ifBlank { originalTitle.trim() }
            .ifBlank { "Untitled routine" }
        val blockCount = items.count { it.kind.equals("BLOCK", ignoreCase = true) }
        val exerciseCount = items.count { !it.kind.equals("BLOCK", ignoreCase = true) }
        val subtitle = if (items.isNotEmpty()) {
            buildList {
                if (blockCount > 0) {
                    add("$blockCount ${if (blockCount == 1) "complex" else "complexes"}")
                }
                if (exerciseCount > 0) {
                    add("$exerciseCount ${if (exerciseCount == 1) "exercise" else "exercises"}")
                }
                add("Unsaved")
            }.joinToString(" · ")
        } else if (notes.isNotBlank()) {
            "Notes added · Unsaved"
        } else {
            "Unsaved changes"
        }
        val a11y = if (isEdit) {
            "Unsaved edits to routine $resolvedTitle, $subtitle. Double tap to resume."
        } else {
            "Unsaved routine draft: $resolvedTitle, $subtitle. Double tap to resume."
        }
        return LibraryDraftBannerItem(
            kind = LibraryDraftKind.ROUTINE,
            isEditMode = isEdit,
            targetId = editingRoutineId,
            badgeLabel = if (isEdit) "Unsaved edit" else "Draft",
            title = resolvedTitle,
            subtitle = subtitle,
            accessibilityLabel = a11y
        )
    }

    companion object {
        fun fromDailyRoutine(original: DailyRoutine?): RoutineDraftSnapshot {
            if (original == null) return RoutineDraftSnapshot()
            val itemSnaps = original.items.map { it.toActiveSnapshot() }
            return RoutineDraftSnapshot(
                editingRoutineId = original.id,
                originalTitle = original.title,
                originalNotes = original.notes,
                originalItems = itemSnaps,
                title = original.title,
                notes = original.notes,
                items = itemSnaps
            )
        }
    }
}

@Immutable
data class ComplexDraftSnapshot(
    val editingComplexId: Long? = null,
    val originalTitle: String = "",
    val originalInstructions: String = "",
    val originalExerciseIds: List<Long> = emptyList(),
    val title: String = "",
    val instructions: String = "",
    val selectedExerciseIds: List<Long> = emptyList(),
    val trackedPrs: List<ActiveTrackedPrSlotSnapshot> = emptyList(),
    val scrollOffsetPx: Int = 0,
    val updatedAtEpochMillis: Long = 0L
) {
    fun hasUnsavedChanges(): Boolean = if (editingComplexId == null) {
        title.isNotBlank() || instructions.isNotBlank() || selectedExerciseIds.isNotEmpty()
    } else {
        title != originalTitle ||
            instructions != originalInstructions ||
            selectedExerciseIds != originalExerciseIds
    }

    fun toBannerItem(): LibraryDraftBannerItem? {
        if (!hasUnsavedChanges()) return null
        val isEdit = editingComplexId != null
        val resolvedTitle = title.trim()
            .ifBlank { originalTitle.trim() }
            .ifBlank { "Untitled complex" }
        val subtitle = when {
            selectedExerciseIds.isNotEmpty() -> {
                val count = selectedExerciseIds.size
                "$count ${if (count == 1) "exercise" else "exercises"} · Unsaved"
            }
            instructions.isNotBlank() -> "Instructions added · Unsaved"
            else -> "Unsaved changes"
        }
        val a11y = if (isEdit) {
            "Unsaved edits to complex $resolvedTitle, $subtitle. Double tap to resume."
        } else {
            "Unsaved complex draft: $resolvedTitle, $subtitle. Double tap to resume."
        }
        return LibraryDraftBannerItem(
            kind = LibraryDraftKind.COMPLEX,
            isEditMode = isEdit,
            targetId = editingComplexId,
            badgeLabel = if (isEdit) "Unsaved edit" else "Draft",
            title = resolvedTitle,
            subtitle = subtitle,
            accessibilityLabel = a11y
        )
    }

    companion object {
        fun fromAvailableBlock(original: AvailableBlock?): ComplexDraftSnapshot {
            if (original == null) return ComplexDraftSnapshot()
            val exIds = original.exercises.map { it.id }
            return ComplexDraftSnapshot(
                editingComplexId = original.id,
                originalTitle = original.title,
                originalInstructions = original.instructions,
                originalExerciseIds = exIds,
                title = original.title,
                instructions = original.instructions,
                selectedExerciseIds = exIds,
                trackedPrs = original.trackedPrs.map {
                    ActiveTrackedPrSlotSnapshot(it.movementId, it.movementName, it.rmReps)
                }
            )
        }
    }
}

@Immutable
data class ExerciseDraftSnapshot(
    val editingExerciseId: Long? = null,
    val originalName: String = "",
    val originalCategory: String = ExerciseCategory.BARBELL.name,
    val originalMetricType: String = MetricType.WEIGHT.name,
    val originalUsesBodyWeight: Boolean = false,
    val name: String = "",
    val category: String = ExerciseCategory.BARBELL.name,
    val metricType: String = MetricType.WEIGHT.name,
    val usesBodyWeight: Boolean = false,
    val updatedAtEpochMillis: Long = 0L
) {
    fun hasUnsavedChanges(): Boolean = if (editingExerciseId == null) {
        name.isNotBlank() ||
            category != ExerciseCategory.BARBELL.name ||
            metricType != MetricType.WEIGHT.name ||
            usesBodyWeight
    } else {
        name != originalName ||
            category != originalCategory ||
            metricType != originalMetricType ||
            usesBodyWeight != originalUsesBodyWeight
    }

    fun resolvedCategory(): ExerciseCategory =
        runCatching { ExerciseCategory.valueOf(category) }.getOrDefault(ExerciseCategory.BARBELL)

    fun resolvedMetricType(): MetricType =
        runCatching { MetricType.valueOf(metricType) }.getOrDefault(MetricType.WEIGHT)

    fun toBannerItem(): LibraryDraftBannerItem? {
        if (!hasUnsavedChanges()) return null
        val isEdit = editingExerciseId != null
        val resolvedName = name.trim()
            .ifBlank { originalName.trim() }
            .ifBlank { "Untitled exercise" }
        val subtitle = "${resolvedCategory().label} · ${resolvedMetricType().label} · Unsaved"
        val a11y = if (isEdit) {
            "Unsaved edits to exercise $resolvedName, $subtitle. Double tap to resume."
        } else {
            "Unsaved exercise draft: $resolvedName, $subtitle. Double tap to resume."
        }
        return LibraryDraftBannerItem(
            kind = LibraryDraftKind.EXERCISE,
            isEditMode = isEdit,
            targetId = editingExerciseId,
            badgeLabel = if (isEdit) "Unsaved edit" else "Draft",
            title = resolvedName,
            subtitle = subtitle,
            accessibilityLabel = a11y
        )
    }

    companion object {
        fun fromExercise(original: Exercise?): ExerciseDraftSnapshot {
            if (original == null) return ExerciseDraftSnapshot()
            return ExerciseDraftSnapshot(
                editingExerciseId = original.id,
                originalName = original.name,
                originalCategory = original.category.name,
                originalMetricType = original.metricType.name,
                originalUsesBodyWeight = original.usesBodyWeight,
                name = original.name,
                category = original.category.name,
                metricType = original.metricType.name,
                usesBodyWeight = original.usesBodyWeight
            )
        }
    }
}

@Immutable
data class LibraryDraftsSnapshot(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val routineDraft: RoutineDraftSnapshot? = null,
    val complexDraft: ComplexDraftSnapshot? = null,
    val exerciseDraft: ExerciseDraftSnapshot? = null
) {
    fun normalized(): LibraryDraftsSnapshot = copy(
        routineDraft = routineDraft?.takeIf { it.hasUnsavedChanges() },
        complexDraft = complexDraft?.takeIf { it.hasUnsavedChanges() },
        exerciseDraft = exerciseDraft?.takeIf { it.hasUnsavedChanges() }
    )

    fun isEmpty(): Boolean =
        routineDraft?.hasUnsavedChanges() != true &&
            complexDraft?.hasUnsavedChanges() != true &&
            exerciseDraft?.hasUnsavedChanges() != true

    fun toSummary(): LibraryDraftsSummary = LibraryDraftsSummary(
        routineBanner = routineDraft?.toBannerItem(),
        complexBanner = complexDraft?.toBannerItem(),
        exerciseBanner = exerciseDraft?.toBannerItem()
    )

    /**
     * One-time helper rewriting legacy 4×210s wave schedules inside `routineDraft`
     * (`items`, `originalItems`, and nested alternatives) to the corrected 3-per-step default.
     * Returns `(updatedSnapshot, changed)`.
     */
    fun migrateLegacyWaveDefaultV1(): Pair<LibraryDraftsSnapshot, Boolean> {
        val draft = routineDraft ?: return this to false
        var changed = false
        val newItems = draft.items.map { item ->
            val (migratedItem, itemChanged) = item.migrateLegacyWaveDefaultV1()
            if (itemChanged) changed = true
            migratedItem
        }
        val newOriginalItems = draft.originalItems.map { item ->
            val (migratedItem, itemChanged) = item.migrateLegacyWaveDefaultV1()
            if (itemChanged) changed = true
            migratedItem
        }
        if (!changed) return this to false
        return copy(
            routineDraft = draft.copy(
                items = newItems,
                originalItems = newOriginalItems
            )
        ) to true
    }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

private fun ActiveRoutineItemSnapshot.migrateLegacyWaveDefaultV1(): Pair<ActiveRoutineItemSnapshot, Boolean> {
    var changed = false
    val migratedWave = waveTimerSeconds?.let { DailyRoutineTimerSpec.migrateLegacyDefaultV1OrNull(it) }
    if (migratedWave != null) changed = true
    val migratedAlts = alternatives.map { alt ->
        val altMigrated = alt.waveTimerSeconds?.let { DailyRoutineTimerSpec.migrateLegacyDefaultV1OrNull(it) }
        if (altMigrated != null) {
            changed = true
            alt.copy(waveTimerSeconds = altMigrated)
        } else {
            alt
        }
    }
    if (!changed) return this to false
    return copy(
        waveTimerSeconds = migratedWave ?: waveTimerSeconds,
        alternatives = migratedAlts
    ) to true
}

@Immutable
data class LibraryDraftsSummary(
    val routineBanner: LibraryDraftBannerItem? = null,
    val complexBanner: LibraryDraftBannerItem? = null,
    val exerciseBanner: LibraryDraftBannerItem? = null
) {
    val hasRoutineDraft: Boolean get() = routineBanner != null
    val hasComplexDraft: Boolean get() = complexBanner != null
    val hasExerciseDraft: Boolean get() = exerciseBanner != null
    val hasAnyDraft: Boolean get() = hasRoutineDraft || hasComplexDraft || hasExerciseDraft

    val editingRoutineId: Long? get() = routineBanner?.takeIf { it.isEditMode }?.targetId
    val editingComplexId: Long? get() = complexBanner?.takeIf { it.isEditMode }?.targetId
    val editingExerciseId: Long? get() = exerciseBanner?.takeIf { it.isEditMode }?.targetId

    fun activeDraftCount(): Int =
        (if (hasRoutineDraft) 1 else 0) +
            (if (hasComplexDraft) 1 else 0) +
            (if (hasExerciseDraft) 1 else 0)

    fun bannerForTab(tabIndex: Int): LibraryDraftBannerItem? = when (tabIndex) {
        0 -> routineBanner
        1 -> complexBanner
        2 -> exerciseBanner
        else -> null
    }

    fun hasDraftForTab(tabIndex: Int): Boolean = bannerForTab(tabIndex) != null
}

fun resolveLibraryDraftOpenAction(
    existingDraftTargetId: Long?,
    existingDraftActive: Boolean,
    requestedTargetId: Long?
): LibraryDraftConflictAction {
    if (!existingDraftActive) return LibraryDraftConflictAction.OPEN_FRESH
    return if (existingDraftTargetId == requestedTargetId) {
        LibraryDraftConflictAction.RESUME_EXISTING
    } else {
        LibraryDraftConflictAction.PROMPT_CONFLICT
    }
}

internal fun RoutineExerciseTargetSpec.toActiveSnapshot(): ActiveRoutineTargetSpecSnapshot =
    ActiveRoutineTargetSpecSnapshot(
        metric = metric.name,
        mode = mode.name,
        fixedValue = fixedValue,
        perSetValues = perSetValues.toList()
    )

internal fun ActiveRoutineTargetSpecSnapshot.toDomain(): RoutineExerciseTargetSpec =
    RoutineExerciseTargetSpec(
        metric = runCatching { ExerciseTargetMetric.valueOf(metric) }
            .getOrDefault(ExerciseTargetMetric.REPS),
        mode = runCatching { TargetMode.valueOf(mode) }
            .getOrDefault(TargetMode.FIXED),
        fixedValue = fixedValue,
        perSetValues = perSetValues.toList()
    )

internal fun DailyRoutineAlternative.toActiveSnapshot(): ActiveRoutineAlternativeSnapshot = when (this) {
    is DailyRoutineAlternative.BlockRef -> ActiveRoutineAlternativeSnapshot(
        kind = "BLOCK",
        blockId = blockId,
        blockTitle = blockTitle,
        targetSetsCount = targetSetsCount,
        exerciseTargets = exerciseTargets.mapValues { it.value.toActiveSnapshot() },
        exerciseTargetsByName = exerciseTargetsByName.mapValues { it.value.toActiveSnapshot() },
        waveTimerSeconds = timerSpec?.waveIntervalSeconds?.toList()
    )

    is DailyRoutineAlternative.StandaloneExercise -> ActiveRoutineAlternativeSnapshot(
        kind = "EXERCISE",
        exerciseId = exerciseId,
        exerciseName = exerciseName,
        note = note,
        defaultTrackedPrs = defaultTrackedPrs.map {
            ActiveTrackedPrSlotSnapshot(it.movementId, it.movementName, it.rmReps)
        },
        targetSetsCount = targetSetsCount,
        targetSpec = targetSpec?.toActiveSnapshot(),
        waveTimerSeconds = timerSpec?.waveIntervalSeconds?.toList(),
        setSetupJson = setSetup?.let { com.fractanomics.crosstraining.util.SetSetupCodec.encodeSetupJsonString(it) }
    )
}

internal fun ActiveRoutineAlternativeSnapshot.toDailyRoutineAlternative(
    availableBlocks: List<AvailableBlock>,
    exercises: List<Exercise>
): DailyRoutineAlternative {
    val restoredTimerSpec = waveTimerSeconds
        ?.takeIf { it.isNotEmpty() }
        ?.let { DailyRoutineTimerSpec(it.toList()) }
        ?.takeIf { it.isValid() }
    val restoredSetSetup = setSetupJson
        ?.let { com.fractanomics.crosstraining.util.SetSetupCodec.decodeSetupJsonString(it) }
    return if (kind.equals("EXERCISE", ignoreCase = true)) {
        val cleanLower = exerciseName.trim().lowercase()
        val resolvedEx = exerciseId.takeIf { it > 0L }?.let { id ->
            exercises.firstOrNull { it.id == id && (cleanLower.isEmpty() || it.name.trim().lowercase() == cleanLower) }
        } ?: exercises.firstOrNull { it.name.trim().lowercase() == cleanLower }
            ?: exerciseId.takeIf { it > 0L }?.let { id -> exercises.firstOrNull { it.id == id } }
        DailyRoutineAlternative.StandaloneExercise(
            exerciseId = exerciseId,
            exerciseName = exerciseName,
            note = note,
            defaultTrackedPrs = defaultTrackedPrs.map {
                TrackedPrSlot(it.movementId, it.movementName, it.rmReps)
            },
            resolvedExercise = resolvedEx,
            targetSetsCount = targetSetsCount,
            targetSpec = targetSpec?.toDomain(),
            timerSpec = restoredTimerSpec,
            setSetup = restoredSetSetup
        )
    } else {
        val cleanLower = blockTitle.trim().lowercase()
        val resolvedBlk = blockId.takeIf { it > 0L }?.let { id ->
            availableBlocks.firstOrNull { it.id == id && (cleanLower.isEmpty() || it.title.trim().lowercase() == cleanLower) }
        } ?: availableBlocks.firstOrNull { it.title.trim().lowercase() == cleanLower }
            ?: blockId.takeIf { it > 0L }?.let { id -> availableBlocks.firstOrNull { it.id == id } }
        DailyRoutineAlternative.BlockRef(
            blockId = blockId,
            blockTitle = blockTitle,
            resolvedBlock = resolvedBlk,
            targetSetsCount = targetSetsCount,
            exerciseTargets = exerciseTargets.mapValues { it.value.toDomain() },
            exerciseTargetsByName = exerciseTargetsByName.mapValues { it.value.toDomain() },
            timerSpec = restoredTimerSpec
        )
    }
}

internal fun DailyRoutineItem.toActiveSnapshot(): ActiveRoutineItemSnapshot = when (this) {
    is DailyRoutineItem.BlockRef -> ActiveRoutineItemSnapshot(
        kind = "BLOCK",
        blockId = blockId,
        blockTitle = blockTitle,
        targetSetsCount = targetSetsCount,
        exerciseTargets = exerciseTargets.mapValues { it.value.toActiveSnapshot() },
        exerciseTargetsByName = exerciseTargetsByName.mapValues { it.value.toActiveSnapshot() },
        alternatives = alternatives.map { it.toActiveSnapshot() },
        waveTimerSeconds = timerSpec?.waveIntervalSeconds?.toList()
    )

    is DailyRoutineItem.StandaloneExercise -> ActiveRoutineItemSnapshot(
        kind = "EXERCISE",
        exerciseId = exerciseId,
        exerciseName = exerciseName,
        note = note,
        defaultTrackedPrs = defaultTrackedPrs.map {
            ActiveTrackedPrSlotSnapshot(it.movementId, it.movementName, it.rmReps)
        },
        targetSetsCount = targetSetsCount,
        targetSpec = targetSpec?.toActiveSnapshot(),
        alternatives = alternatives.map { it.toActiveSnapshot() },
        waveTimerSeconds = timerSpec?.waveIntervalSeconds?.toList(),
        setSetupJson = setSetup?.let { com.fractanomics.crosstraining.util.SetSetupCodec.encodeSetupJsonString(it) }
    )
}

internal fun ActiveRoutineItemSnapshot.toDailyRoutineItem(
    availableBlocks: List<AvailableBlock>,
    exercises: List<Exercise>
): DailyRoutineItem {
    val resolvedAlternatives = alternatives.map { it.toDailyRoutineAlternative(availableBlocks, exercises) }
    val restoredTimerSpec = waveTimerSeconds
        ?.takeIf { it.isNotEmpty() }
        ?.let { DailyRoutineTimerSpec(it.toList()) }
        ?.takeIf { it.isValid() }
    val restoredSetSetup = setSetupJson
        ?.let { com.fractanomics.crosstraining.util.SetSetupCodec.decodeSetupJsonString(it) }
    return if (kind.equals("EXERCISE", ignoreCase = true)) {
        val cleanLower = exerciseName.trim().lowercase()
        val resolvedEx = exerciseId.takeIf { it > 0L }?.let { id ->
            exercises.firstOrNull { it.id == id }
        } ?: exercises.firstOrNull { it.name.trim().lowercase() == cleanLower }
        // Preserve the persisted id/name verbatim (only attach the resolved reference) so that
        // DailyRoutineItem -> snapshot -> DailyRoutineItem -> snapshot is an identity mapping and
        // opening an untouched edit of a legacy name-only reference is never flagged dirty.
        DailyRoutineItem.StandaloneExercise(
            exerciseId = exerciseId,
            exerciseName = exerciseName,
            note = note,
            defaultTrackedPrs = defaultTrackedPrs.map {
                TrackedPrSlot(it.movementId, it.movementName, it.rmReps)
            },
            resolvedExercise = resolvedEx,
            targetSetsCount = targetSetsCount,
            targetSpec = targetSpec?.toDomain(),
            alternatives = resolvedAlternatives,
            timerSpec = restoredTimerSpec,
            setSetup = restoredSetSetup
        )
    } else {
        val cleanLower = blockTitle.trim().lowercase()
        val resolvedBlk = blockId.takeIf { it > 0L }?.let { id ->
            availableBlocks.firstOrNull { it.id == id }
        } ?: availableBlocks.firstOrNull { it.title.trim().lowercase() == cleanLower }
        DailyRoutineItem.BlockRef(
            blockId = blockId,
            blockTitle = blockTitle,
            resolvedBlock = resolvedBlk,
            targetSetsCount = targetSetsCount,
            exerciseTargets = exerciseTargets.mapValues { it.value.toDomain() },
            exerciseTargetsByName = exerciseTargetsByName.mapValues { it.value.toDomain() },
            alternatives = resolvedAlternatives,
            timerSpec = restoredTimerSpec
        )
    }
}
