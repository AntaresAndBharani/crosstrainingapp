package com.fractanomics.crosstraining.ui

import com.fractanomics.crosstraining.data.model.BlockKind
import java.time.LocalDate

/** UI-side draft of one set being logged. */
data class SetDraft(
    val reps: Int,
    val weight: Double? = null,
    val metricValue: Double? = null,
    val groupIndex: Int? = null,
    val isWarmup: Boolean = false,
    val isFailed: Boolean = false,
    val notes: String = "",
    val bodyWeightKgSnapshot: Double? = null,
    val bandMode: com.fractanomics.crosstraining.data.model.BandModifierMode? = null,
    val bandLabel: String? = null
)

/** UI-side draft of a tracked movement PR recorded inside a logged block. */
data class RepMaxDraft(
    val exerciseId: Long,
    val reps: Int,
    val weight: Double
)

/**
 * UI-side draft of one block. The main exercise is given either as
 * [existingExerciseId] or a [newExerciseName] to be created on save.
 */
data class BlockDraft(
    val name: String,
    val kind: BlockKind,
    val format: String,
    val scheme: String,
    val existingExerciseId: Long?,
    val newExerciseName: String?,
    val routineId: Long?,
    val description: String,
    val resultText: String,
    val resultValue: Double?,
    val sets: List<SetDraft>,
    val newRepMaxReps: Int?,
    val newRepMaxWeight: Double?,
    val section: String = "",
    val exerciseIdsCsv: String = "",
    val subBlock: String = "",
    val isCompleted: Boolean = false,
    val newRepMaxes: List<RepMaxDraft> = emptyList(),
    val notes: String = "",
    val dailyRoutineId: Long? = null,
    val isolateFromRoutineTemplateSync: Boolean = false
)

data class SessionDraft(
    val cycleId: Long,
    val date: LocalDate,
    val title: String,
    val notes: String,
    val blocks: List<BlockDraft>,
    val reconcileRepMaxes: Boolean = false,
    /** Prior session rep-max ids owned by the simplified block editor (`null` = all). */
    val managedRepMaxIds: Set<Long>? = null,
    val inheritedBlockTrackedPrs: Map<Long, List<com.fractanomics.crosstraining.util.TrackedPrSlot>> = emptyMap(),
    val syncRoutineTemplateId: Long? = null,
    val syncRoutineTemplateItems: List<com.fractanomics.crosstraining.util.DailyRoutineItem>? = null,
    val stagedRoutineAlternatives: Map<Long, List<com.fractanomics.crosstraining.data.StagedRoutineAlternativeAddition>> = emptyMap(),
    val startedAtEpochMillis: Long? = null,
    val endedAtEpochMillis: Long? = null,
    val durationSeconds: Int? = null,
    val timingBreakdownJson: String? = null,
    val dailyRoutineId: Long? = null
)

/**
 * UI-side state holder representing in-flight Workout Journey Assistant setup across 4 steps.
 */
data class WorkoutJourneyDraft(
    val document: com.fractanomics.crosstraining.util.ParsedWorkoutDocument,
    val resolutionResult: com.fractanomics.crosstraining.data.ai.WorkoutEntityResolutionResult,
    val currentStep: Int = 1,
    val routineTitle: String = "",
    val saveAsRoutine: Boolean = true,
    val sessionTitle: String = "",
    val logAsSession: Boolean = true,
    val cycleId: Long? = null,
    val sessionDate: LocalDate = LocalDate.now(),
    val missingExercises: List<com.fractanomics.crosstraining.data.model.Exercise> = emptyList()
)
