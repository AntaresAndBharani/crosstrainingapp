package com.fractanomics.crosstraining.data

import androidx.room.withTransaction
import com.fractanomics.crosstraining.data.ai.AiCoreManager
import com.fractanomics.crosstraining.data.ai.ExerciseEntityGrounder
import com.fractanomics.crosstraining.data.ai.FitnessSpeechLexicon
import com.fractanomics.crosstraining.data.ai.ParsedBlock
import com.fractanomics.crosstraining.data.ai.ParsedBlockSet
import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.BlockSet
import com.fractanomics.crosstraining.data.model.BlockWithSets
import com.fractanomics.crosstraining.data.model.Cycle
import com.fractanomics.crosstraining.data.model.CycleGoal
import com.fractanomics.crosstraining.data.model.CycleType
import com.fractanomics.crosstraining.data.model.CycleWithGoals
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.data.model.RepMax
import com.fractanomics.crosstraining.data.model.Routine
import com.fractanomics.crosstraining.data.model.RoutineBlock
import com.fractanomics.crosstraining.data.model.RoutineWithBlocks
import com.fractanomics.crosstraining.data.model.Session
import com.fractanomics.crosstraining.data.model.SessionBlock
import com.fractanomics.crosstraining.data.model.SessionWithBlocks
import com.fractanomics.crosstraining.util.AVAILABLE_BLOCK_FORMAT
import com.fractanomics.crosstraining.util.AvailableBlock
import com.fractanomics.crosstraining.util.AvailableBlockCodec
import com.fractanomics.crosstraining.util.AvailableBlockExercise
import com.fractanomics.crosstraining.util.DailyRoutine
import com.fractanomics.crosstraining.util.DailyRoutineAlternative
import com.fractanomics.crosstraining.util.DailyRoutineCodec
import com.fractanomics.crosstraining.util.DailyRoutineItem
import com.fractanomics.crosstraining.util.DailyRoutineItemType
import com.fractanomics.crosstraining.util.RoutineTargetCodec
import com.fractanomics.crosstraining.util.TrackedPrSlot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/**
 * Staged ad-hoc alternative queued during Log/Edit Session to append to a [DailyRoutine] slot
 * on session save (`Save as alternative for <Routine>`).
 */
data class StagedRoutineAlternativeAddition(
    val slotIndex: Int,
    val expectedPrimaryKey: String,
    val alternative: DailyRoutineAlternative
)

/**
 * Input for one block when saving a session: the block (with [SessionBlock.mainExerciseId]
 * already resolved), its sets, and optional new rep-maxes to record for one or multiple movements.
 */
data class BlockInsert(
    val block: SessionBlock,
    val sets: List<BlockSet>,
    val newRepMax: RepMax? = null,
    val newRepMaxes: List<RepMax> = emptyList()
) {
    /** Returns the multi-PR list when provided, falling back to singular [newRepMax]. */
    fun effectiveRepMaxes(): List<RepMax> =
        if (newRepMaxes.isNotEmpty()) newRepMaxes else listOfNotNull(newRepMax)
}

/**
 * Lossless snapshot of a deleted [SessionWithBlocks] plus all [RepMax] rows linked to it prior to
 * deletion so Undo can restore the session, blocks, sets, and PR attribution atomically.
 */
data class DeletedSessionBackup(
    val sessionWithBlocks: SessionWithBlocks,
    val linkedRepMaxes: List<RepMax>
)

/**
 * Lossless snapshot of a deleted [Routine] (`AvailableBlock` or `DailyRoutine`), its [RoutineBlock]
 * items, and any [SessionBlock.id] values referencing `routineId` prior to `ON DELETE SET NULL`.
 */
data class DeletedRoutineBackup(
    val routine: Routine,
    val blocks: List<RoutineBlock>,
    val linkedSessionBlockIds: List<Long> = emptyList(),
    val linkedSessionIds: List<Long> = emptyList(),
    val linkedDailyRoutineBlockIds: List<Long> = emptyList(),
    val linkedScheduleEntries: List<com.fractanomics.crosstraining.data.model.CycleScheduleEntry> = emptyList()
)

data class ExerciseDeleteImpact(
    val repMaxCount: Int,
    val cycleGoalCount: Int,
    val routineUsageCount: Int,
    /**
     * Logged sessions whose blocks reference the exercise via `SessionBlock.mainExerciseId`
     * (`ON DELETE SET NULL`, not re-linked by Undo) or `SessionBlock.exerciseIdsCsv`.
     */
    val sessionUsageCount: Int = 0
) {
    val hasImpact: Boolean
        get() = repMaxCount > 0 || cycleGoalCount > 0 || routineUsageCount > 0 || sessionUsageCount > 0
}

data class CycleDeleteImpact(
    val sessionCount: Int,
    val goalCount: Int
)

/**
 * Computes the blast radius of deleting [exerciseId]. Any non-zero count routes deletion through the
 * destructive confirmation dialog instead of the lossless Undo path, because `ON DELETE CASCADE`
 * (RepMax, CycleGoal) and `ON DELETE SET NULL` (`Routine.mainExerciseId`, `SessionBlock.mainExerciseId`)
 * links are not restored by [Repository.restoreExercisePreservingId].
 */
internal fun computeExerciseDeleteImpact(
    exerciseId: Long,
    repMaxes: List<RepMax>,
    cycleGoals: List<CycleGoal>,
    routinesWithBlocks: List<RoutineWithBlocks>,
    sessions: List<SessionWithBlocks> = emptyList(),
    exerciseName: String? = null
): ExerciseDeleteImpact {
    if (exerciseId <= 0L) {
        return ExerciseDeleteImpact(repMaxCount = 0, cycleGoalCount = 0, routineUsageCount = 0, sessionUsageCount = 0)
    }
    val cleanLowerName = exerciseName?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
    val repMaxCount = repMaxes.count { it.exerciseId == exerciseId }
    val cycleGoalCount = cycleGoals.count { it.exerciseId == exerciseId }
    val sessionUsageCount = sessions.count { swb ->
        swb.blocks.any { bws ->
            bws.block.mainExerciseId == exerciseId ||
                RoutineTargetCodec.parseExerciseIdsPreservingOrder(bws.block.exerciseIdsCsv).contains(exerciseId)
        }
    }
    val routineUsageCount = routinesWithBlocks.count { rwb ->
        rwb.routine.mainExerciseId == exerciseId || rwb.blocks.any { block ->
            val csvMatch = RoutineTargetCodec.parseExerciseIdsPreservingOrder(block.exerciseIdsCsv)
                .contains(exerciseId)
            val drMatch = DailyRoutineCodec.decodeItemHeader(block.notes)
                ?.takeIf { it.itemType == DailyRoutineItemType.EXERCISE }
                ?.let { hdr ->
                    hdr.refId == exerciseId ||
                        (cleanLowerName != null && hdr.refName.trim().lowercase() == cleanLowerName)
                } == true
            val altMatch = DailyRoutineCodec.decodeRawAlternativesHeader(block.notes).any { rawAlt ->
                val exMatch = rawAlt.itemType == DailyRoutineItemType.EXERCISE && (
                    rawAlt.refId == exerciseId ||
                        (cleanLowerName != null && rawAlt.refName.trim().lowercase() == cleanLowerName)
                    )
                val prMatch = rawAlt.defaultTrackedPrs.any { slot ->
                    slot.movementId == exerciseId ||
                        (cleanLowerName != null && slot.movementName.trim().lowercase() == cleanLowerName)
                }
                val targetMatch = rawAlt.exerciseTargets.any { et ->
                    et.exerciseId == exerciseId ||
                        (cleanLowerName != null && et.exerciseName.trim().lowercase() == cleanLowerName)
                }
                exMatch || prMatch || targetMatch
            }
            csvMatch || drMatch || altMatch
        }
    }
    return ExerciseDeleteImpact(
        repMaxCount = repMaxCount,
        cycleGoalCount = cycleGoalCount,
        routineUsageCount = routineUsageCount,
        sessionUsageCount = sessionUsageCount
    )
}

internal fun computeCycleDeleteImpact(
    cycleId: Long,
    sessions: List<SessionWithBlocks>,
    cycleGoals: List<CycleGoal>
): CycleDeleteImpact = CycleDeleteImpact(
    sessionCount = sessions.count { it.session.cycleId == cycleId },
    goalCount = cycleGoals.count { it.cycleId == cycleId }
)

/**
 * Single point of access to the persistence layer. Hides the DAOs from the UI
 * and hosts the small amount of write-time logic (auto-creating exercises,
 * saving a session with its sets and optional rep-max, swapping the active
 * cycle).
 */
class Repository(
    private val db: AppDatabase,
    private val transactionRunner: TransactionRunner? = null,
    val aiCoreManager: AiCoreManager = AiCoreManager.DEFAULT,
    val grounder: ExerciseEntityGrounder = ExerciseEntityGrounder.DEFAULT,
    val lexicon: FitnessSpeechLexicon = FitnessSpeechLexicon.DEFAULT,
    val entityResolver: com.fractanomics.crosstraining.data.ai.WorkoutEntityResolver = com.fractanomics.crosstraining.data.ai.WorkoutEntityResolver.DEFAULT
) {

    internal suspend fun <R> withDatabaseTransaction(block: suspend () -> R): R {
        val runner = transactionRunner
        return if (runner != null) {
            runner.runInTransaction(block)
        } else {
            db.withTransaction(block)
        }
    }

    private val cycleDao = db.cycleDao()
    private val exerciseDao = db.exerciseDao()
    private val routineDao = db.routineDao()
    private val sessionDao = db.sessionDao()
    private val blockDao = db.blockDao()
    private val repMaxDao = db.repMaxDao()
    private val cycleGoalDao = db.cycleGoalDao()
    private val weightDao = db.weightDao()
    private val dailyLogDao = db.dailyLogDao()
    private val isometricLogDao = db.isometricLogDao()
    private val cycleScheduleDao = db.cycleScheduleDao()

    // --- Cycles ---------------------------------------------------------------
    val cycles: Flow<List<Cycle>> = flow {
        provisionDefaultCycleIfNeeded()
        emitAll(cycleDao.observeAll())
    }
    val activeCycle: Flow<Cycle?> = flow {
        provisionDefaultCycleIfNeeded()
        emitAll(cycleDao.observeActive())
    }
    val cycleGoals: Flow<List<CycleGoal>> = cycleGoalDao.all()

    fun cycleGoalsForCycle(cycleId: Long): Flow<List<CycleGoal>> = cycleGoalDao.byCycle(cycleId)

    suspend fun saveCycle(cycle: Cycle): Long =
        if (cycle.id == 0L) cycleDao.insert(cycle) else {
            cycleDao.update(cycle); cycle.id
        }

    suspend fun saveCycleGoal(goal: CycleGoal): Long = withDatabaseTransaction {
        val allGoals = cycleGoalDao.snapshot()
        val matches = allGoals.filter {
            it.cycleId == goal.cycleId &&
                it.exerciseId == goal.exerciseId &&
                it.goalMetric == goal.goalMetric &&
                it.targetReps == goal.targetReps
        }.sortedBy { it.id }

        if (goal.id == 0L) {
            if (matches.isNotEmpty()) {
                val primary = matches.first()
                val updated = goal.copy(id = primary.id)
                cycleGoalDao.update(updated)
                matches.drop(1).forEach { cycleGoalDao.delete(it) }
                primary.id
            } else {
                cycleGoalDao.insert(goal)
            }
        } else {
            if (allGoals.any { it.id == goal.id }) {
                cycleGoalDao.update(goal)
                matches.filter { it.id != goal.id }.forEach { cycleGoalDao.delete(it) }
                goal.id
            } else if (matches.isNotEmpty()) {
                val primary = matches.first()
                val updated = goal.copy(id = primary.id)
                cycleGoalDao.update(updated)
                matches.drop(1).forEach { cycleGoalDao.delete(it) }
                primary.id
            } else {
                cycleGoalDao.insert(goal)
            }
        }
    }

    suspend fun deleteCycleGoal(goal: CycleGoal) = cycleGoalDao.delete(goal)

    suspend fun snapshotCycleGoals(): List<CycleGoal> = cycleGoalDao.snapshot()

    /** Lightweight one-shot read of all cycles (avoids a full [exportSnapshot] table scan). */
    suspend fun getAllCyclesOnce(): List<Cycle> = cycleDao.getAllOnce()

    suspend fun saveCycleWithGoals(cycle: Cycle, goals: List<CycleGoal>): Long =
        withDatabaseTransaction {
            val cycleId = if (cycle.id == 0L) cycleDao.insert(cycle) else {
                cycleDao.update(cycle); cycle.id
            }
            cycleGoalDao.deleteByCycle(cycleId)
            if (goals.isNotEmpty()) {
                val deduplicatedGoals = goals
                    .associateBy { Triple(it.exerciseId, it.goalMetric, it.targetReps) }
                    .values
                    .map { it.copy(id = 0L, cycleId = cycleId) }
                cycleGoalDao.insertAll(deduplicatedGoals)
            }
            cycleId
        }

    suspend fun deleteCycle(cycle: Cycle) {
        withDatabaseTransaction {
            cycleScheduleDao.markDeletedForCycle(cycle.id, System.currentTimeMillis())
            cycleDao.delete(cycle)
        }
    }

    /** Make [id] the only active cycle. */
    suspend fun activateCycle(id: Long) {
        cycleDao.clearActive()
        cycleDao.markActive(id)
    }

    /**
     * Startup verification check: if no training cycles exist in the database,
     * automatically provisions a default active training cycle named "General Training".
     * Covers both fresh installs and existing installs upgraded from v3.0.147.
     */
    suspend fun provisionDefaultCycleIfNeeded(): Cycle? = withDatabaseTransaction {
        val existing = cycleDao.getAllOnce()
        if (existing.isEmpty()) {
            val defaultCycle = Cycle(
                name = "General Training",
                startDate = LocalDate.now(),
                isActive = true
            )
            val id = cycleDao.insert(defaultCycle)
            defaultCycle.copy(id = id)
        } else {
            null
        }
    }

    /**
     * Ensures an active or default training cycle exists, provisioning "General Training"
     * if the database is currently empty.
     */
    suspend fun ensureDefaultCycleProvisioned(): Cycle = withDatabaseTransaction {
        val existing = cycleDao.getAllOnce()
        if (existing.isEmpty()) {
            val defaultCycle = Cycle(
                name = "General Training",
                startDate = LocalDate.now(),
                isActive = true
            )
            val id = cycleDao.insert(defaultCycle)
            defaultCycle.copy(id = id)
        } else {
            existing.find { it.isActive } ?: existing.first()
        }
    }

    // --- Exercises ------------------------------------------------------------
    val exercises: Flow<List<Exercise>> = exerciseDao.observeAll()

    suspend fun saveExercise(exercise: Exercise): Long =
        if (exercise.id == 0L) {
            val trimmed = exercise.name.trim()
            val existing = exerciseDao.byName(trimmed)
            if (existing != null) {
                // Reuse the existing exercise WITHOUT overwriting it: id = 0 callers (e.g. Library
                // quick-add, which passes a bare Exercise(name = ...)) must never reset an existing
                // exercise's category / metricType / unit / tracksRepMax to defaults. This matches the
                // pre-existing unique-name `OnConflictStrategy.IGNORE` semantics and getOrCreateExercise().
                existing.id
            } else {
                exerciseDao.insert(exercise.copy(name = trimmed))
            }
        } else {
            exerciseDao.update(exercise); exercise.id
        }

    suspend fun deleteExercise(exercise: Exercise) = exerciseDao.delete(exercise)

    /**
     * Re-inserts a deleted unreferenced [Exercise], preserving its original primary key when possible
     * and avoiding overwrites if an exercise with the same name already exists.
     */
    suspend fun restoreExercisePreservingId(exercise: Exercise): Long = withDatabaseTransaction {
        exerciseDao.byId(exercise.id)?.let { return@withDatabaseTransaction it.id }
        val trimmed = exercise.name.trim()
        exerciseDao.byName(trimmed)?.let { return@withDatabaseTransaction it.id }
        if (exercise.id > 0L) {
            exerciseDao.insertAllReplace(listOf(exercise.copy(name = trimmed)))
            exerciseDao.byId(exercise.id)?.id ?: exerciseDao.byName(trimmed)?.id ?: exercise.id
        } else {
            exerciseDao.insert(exercise.copy(name = trimmed))
        }
    }

    /**
     * Returns the exercise with [name], creating it if it does not exist yet.
     * New exercises default to a weighted/rep-max profile unless [metricType]
     * says otherwise.
     */
    suspend fun getOrCreateExercise(
        name: String,
        category: ExerciseCategory = ExerciseCategory.BARBELL,
        metricType: MetricType = MetricType.WEIGHT,
        usesBodyWeight: Boolean = false
    ): Exercise {
        val trimmed = name.trim()
        exerciseDao.byName(trimmed)?.let { return it }
        val newId = exerciseDao.insert(
            Exercise(
                name = trimmed,
                category = category,
                metricType = metricType,
                unit = metricType.defaultUnit,
                tracksRepMax = metricType.tracksRepMax,
                usesBodyWeight = usesBodyWeight
            )
        )
        // insert() may IGNORE on a race; fall back to a lookup to be safe.
        return exerciseDao.byId(newId) ?: exerciseDao.byName(trimmed)!!
    }

    /**
     * Imports or updates an exercise from cloud sync. When [usesBodyWeight] is non-null and
     * differs from the existing local flag, updates the stored exercise in place.
     */
    suspend fun upsertExerciseFromCloud(
        name: String,
        category: ExerciseCategory = ExerciseCategory.BARBELL,
        metricType: MetricType = MetricType.WEIGHT,
        usesBodyWeight: Boolean? = null
    ): Exercise {
        val trimmed = name.trim()
        val existing = exerciseDao.byName(trimmed)
        if (existing != null) {
            if (usesBodyWeight != null && existing.usesBodyWeight != usesBodyWeight) {
                val updated = existing.copy(usesBodyWeight = usesBodyWeight)
                exerciseDao.update(updated)
                return updated
            }
            return existing
        }
        return getOrCreateExercise(
            name = trimmed,
            category = category,
            metricType = metricType,
            usesBodyWeight = usesBodyWeight ?: false
        )
    }

    // --- Routines -------------------------------------------------------------
    val routines: Flow<List<Routine>> = routineDao.observeAll()
    val routinesWithBlocks: Flow<List<RoutineWithBlocks>> = routineDao.observeWithBlocks()

    suspend fun saveRoutine(routine: Routine): Long =
        if (routine.id == 0L) {
            val trimmed = routine.name.trim()
            val targetKey = DailyRoutineCodec.routineNaturalKey(trimmed, routine.defaultFormat)
            val existing = routineDao.getAllOnce().firstOrNull {
                DailyRoutineCodec.routineNaturalKey(it) == targetKey
            }
            if (existing != null) {
                val updated = routine.copy(id = existing.id, name = trimmed)
                routineDao.update(updated)
                existing.id
            } else {
                routineDao.insert(routine.copy(name = trimmed))
            }
        } else {
            routineDao.update(routine); routine.id
        }

    suspend fun saveRoutineWithBlocks(routine: Routine, blocks: List<RoutineBlock>): Long =
        withDatabaseTransaction {
            val existing = if (routine.id == 0L) {
                val targetKey = DailyRoutineCodec.routineNaturalKey(routine)
                routineDao.getAllOnce().firstOrNull {
                    DailyRoutineCodec.routineNaturalKey(it) == targetKey
                }
            } else {
                null
            }
            val targetRoutine = if (existing != null) routine.copy(id = existing.id) else routine
            val routineId = if (targetRoutine.id == 0L) routineDao.insert(targetRoutine) else {
                routineDao.update(targetRoutine)
                targetRoutine.id
            }
            routineDao.deleteBlocksForRoutine(routineId)
            if (blocks.isNotEmpty()) {
                routineDao.insertBlocks(blocks.mapIndexed { idx, b ->
                    b.copy(id = 0, routineId = routineId, position = idx)
                })
            }
            routineId
        }

    /**
     * Persists a composite [DailyRoutine] (`SPEC-025`) into `routines` / `routine_blocks`
     * with `defaultFormat = DAILY_ROUTINE` (`DR_BLOCK` & `DR_EXERCISE` item encodings).
     */
    suspend fun saveDailyRoutine(routine: DailyRoutine): Long {
        val rw = DailyRoutineCodec.toRoutineWithBlocks(routine)
        return saveRoutineWithBlocks(rw.routine, rw.blocks)
    }

    /**
     * Updates only the ordered items of an existing [DailyRoutine] identified by [routineId]
     * while preserving its title and notes (`SPEC-ROUTINE-SESSION-TRACK-01` template sync).
     */
    suspend fun updateDailyRoutineItems(
        routineId: Long,
        items: List<DailyRoutineItem>
    ): Long? {
        if (routineId <= 0L) return null
        val existing = getAllRoutinesWithBlocksOnce()
            .firstOrNull { it.routine.id == routineId && DailyRoutineCodec.isDailyRoutine(it) }
            ?: return null
        val updated = DailyRoutine(
            id = existing.routine.id,
            title = existing.routine.name,
            notes = RoutineTargetCodec.extractCleanNotes(existing.routine.description),
            items = items,
            rawRoutine = existing
        )
        return saveDailyRoutine(updated)
    }

    /**
     * Appends staged ad-hoc alternatives from a logged/edited session onto their target
     * [DailyRoutine] slots without disturbing primary items or unrelated slots.
     */
    suspend fun appendAlternativesToDailyRoutine(
        routineId: Long,
        additions: List<StagedRoutineAlternativeAddition>
    ): Long? {
        if (routineId <= 0L || additions.isEmpty()) return null
        return withDatabaseTransaction {
            val allRwbs = routineDao.getAllWithBlocksOnce()
            val existing = allRwbs.firstOrNull {
                it.routine.id == routineId && DailyRoutineCodec.isDailyRoutine(it)
            } ?: return@withDatabaseTransaction null
            val allExercises = exerciseDao.getAllOnce()
            val availableBlocks = allRwbs
                .filterNot { DailyRoutineCodec.isDailyRoutine(it) }
                .map { AvailableBlockCodec.fromRoutineWithBlocks(it, allExercises) }
            val exercisesById = allExercises.associateBy { it.id }
            val exercisesByLowerName = allExercises.associateBy { it.name.trim().lowercase() }
            val blocksById = availableBlocks.associateBy { it.id }
            val blocksByLowerTitle = availableBlocks.associateBy { it.title.trim().lowercase() }

            val decoded = DailyRoutineCodec.fromRoutineWithBlocks(existing, availableBlocks, allExercises)
            val mutableItems = decoded.items.toMutableList()
            var changed = false

            additions.forEach { addition ->
                val targetIdx = if (addition.slotIndex in mutableItems.indices &&
                    DailyRoutineCodec.primaryIdentityKey(mutableItems[addition.slotIndex]) == addition.expectedPrimaryKey
                ) {
                    addition.slotIndex
                } else {
                    mutableItems.indexOfFirst {
                        DailyRoutineCodec.primaryIdentityKey(it) == addition.expectedPrimaryKey
                    }
                }
                if (targetIdx !in mutableItems.indices) return@forEach

                val resolvedAlt = when (val rawAlt = addition.alternative) {
                    is DailyRoutineAlternative.BlockRef -> {
                        val blk = rawAlt.resolvedBlock
                            ?: rawAlt.blockId.takeIf { it > 0L }?.let { blocksById[it] }
                            ?: blocksByLowerTitle[rawAlt.blockTitle.trim().lowercase()]
                        if (blk != null) {
                            rawAlt.copy(blockId = blk.id, blockTitle = blk.title, resolvedBlock = blk)
                        } else {
                            rawAlt
                        }
                    }
                    is DailyRoutineAlternative.StandaloneExercise -> {
                        val ex = rawAlt.resolvedExercise
                            ?: rawAlt.exerciseId.takeIf { it > 0L }?.let { exercisesById[it] }
                            ?: exercisesByLowerName[rawAlt.exerciseName.trim().lowercase()]
                        if (ex != null) {
                            rawAlt.copy(exerciseId = ex.id, exerciseName = ex.name, resolvedExercise = ex)
                        } else {
                            rawAlt
                        }
                    }
                }

                val currentSlot = mutableItems[targetIdx]
                val nextAlts = DailyRoutineCodec.deduplicateAlternatives(
                    currentSlot,
                    currentSlot.alternatives + resolvedAlt
                )
                if (nextAlts != currentSlot.alternatives) {
                    changed = true
                    mutableItems[targetIdx] = when (currentSlot) {
                        is DailyRoutineItem.BlockRef -> currentSlot.copy(alternatives = nextAlts)
                        is DailyRoutineItem.StandaloneExercise -> currentSlot.copy(alternatives = nextAlts)
                    }
                }
            }

            if (!changed) {
                existing.routine.id
            } else {
                saveDailyRoutine(decoded.copy(items = mutableItems))
            }
        }
    }

    /**
     * Ensures every exercise referenced inside routine block metadata (`[ab_prs=...]`,
     * `[dr_item=EXERCISE:...]`, and `[dr_alts=...]`) exists locally and returns a map of any
     * remote exercise IDs embedded in the headers to their resolved local Room IDs.
     */
    suspend fun provisionExercisesFromRoutineNotes(
        rawNotes: String,
        setsCount: Int = 1
    ): Map<Long, Long> {
        if (rawNotes.isBlank()) return emptyMap()
        val remappedIds = linkedMapOf<Long, Long>()
        AvailableBlockCodec.decodeTrackedPrHeader(rawNotes).forEach { slot ->
            if (slot.movementName.isNotBlank()) {
                val local = getOrCreateExercise(slot.movementName.trim())
                if (slot.movementId > 0L) remappedIds[slot.movementId] = local.id
            }
        }
        DailyRoutineCodec.decodeItemHeader(rawNotes)?.let { drHeader ->
            if (drHeader.itemType == DailyRoutineItemType.EXERCISE && drHeader.refName.isNotBlank()) {
                val metricType = RoutineTargetCodec.decodeHeaderSlots(rawNotes, setsCount.coerceAtLeast(1))
                    ?.firstOrNull()
                    ?.metric
                    ?.toLibraryMetricType()
                    ?: MetricType.WEIGHT
                val localEx = getOrCreateExercise(
                    name = drHeader.refName.trim(),
                    category = ExerciseCategory.BARBELL,
                    metricType = metricType
                )
                if (drHeader.refId > 0L) {
                    remappedIds[drHeader.refId] = localEx.id
                }
            }
        }
        DailyRoutineCodec.decodeRawAlternativesHeader(rawNotes).forEach { rawAlt ->
            if (rawAlt.itemType == DailyRoutineItemType.EXERCISE && rawAlt.refName.isNotBlank()) {
                val metricType = rawAlt.targetSpec?.metric?.toLibraryMetricType() ?: MetricType.WEIGHT
                val localAltEx = getOrCreateExercise(
                    name = rawAlt.refName.trim(),
                    category = ExerciseCategory.BARBELL,
                    metricType = metricType
                )
                if (rawAlt.refId > 0L) {
                    remappedIds[rawAlt.refId] = localAltEx.id
                }
            }
            rawAlt.defaultTrackedPrs.forEach { slot ->
                if (slot.movementName.isNotBlank()) {
                    val local = getOrCreateExercise(slot.movementName.trim())
                    if (slot.movementId > 0L) remappedIds[slot.movementId] = local.id
                }
            }
            rawAlt.exerciseTargets.forEach { et ->
                if (et.exerciseName.isNotBlank()) {
                    val localEt = getOrCreateExercise(
                        name = et.exerciseName.trim(),
                        category = ExerciseCategory.BARBELL,
                        metricType = et.spec.metric.toLibraryMetricType()
                    )
                    if (et.exerciseId > 0L) remappedIds[et.exerciseId] = localEt.id
                }
            }
        }
        return remappedIds
    }

    /**
     * Persists an [AvailableBlock] (`SPEC-021`) into `routines` / `routine_blocks`
     * with `AVAILABLE_BLOCK` format and `[ab_prs=...]` tracked movement metadata.
     */
    suspend fun saveAvailableBlock(block: AvailableBlock): Long {
        if (block.id > 0L) {
            val existing = getAllRoutinesWithBlocksOnce().firstOrNull { it.routine.id == block.id }
            val isLegacyRoutine = existing != null &&
                !existing.routine.defaultFormat.equals(AVAILABLE_BLOCK_FORMAT, ignoreCase = true)
            if (existing != null && isLegacyRoutine) {
                val decoded = AvailableBlockCodec.fromRoutineWithBlocks(existing, getAllExercisesOnce())
                val sameExercises = decoded.exercises.map { it.id } ==
                    block.exercises.distinctBy { it.id }.map { it.id }
                if (sameExercises) {
                    // Legacy daily routine edited through the Available Block surface (title, instructions,
                    // or tracked PR links only): keep its multi-block structure, formats, set counts, and
                    // `[rb_v2=...]` targets instead of flattening it into the AVAILABLE_BLOCK layout.
                    val cleanInstructions = AvailableBlockCodec.extractCleanInstructions(block.instructions)
                    val updatedRoutine = existing.routine.copy(
                        name = block.title.trim().ifEmpty { existing.routine.name },
                        description = if (cleanInstructions == decoded.instructions) {
                            existing.routine.description
                        } else {
                            cleanInstructions
                        }
                    )
                    return saveRoutineWithBlocks(
                        updatedRoutine,
                        AvailableBlockCodec.applyTrackedPrsToRoutineBlocks(existing.blocks, block.trackedPrs)
                    )
                }
            }
        }
        val rw = AvailableBlockCodec.toRoutineWithBlocks(block)
        return saveRoutineWithBlocks(rw.routine, rw.blocks)
    }

    /**
     * Updates only the persisted [trackedPrs] list on the [AvailableBlock] identified by [blockId].
     */
    suspend fun updateAvailableBlockTrackedPrs(
        blockId: Long,
        trackedPrs: List<TrackedPrSlot>
    ) {
        if (blockId <= 0L) return
        val existing = getAllRoutinesWithBlocksOnce().firstOrNull { it.routine.id == blockId } ?: return
        val exercises = getAllExercisesOnce()
        val decoded = AvailableBlockCodec.fromRoutineWithBlocks(existing, exercises)
        val updated = decoded.copy(
            trackedPrs = AvailableBlockCodec.normalizeTrackedPrSlots(trackedPrs)
        )
        saveAvailableBlock(updated)
    }

    /**
     * Merges [additionalSlots] onto the [AvailableBlock] identified by [blockId] without
     * removing existing tracked PR slots (`SPEC-022` parent template inheritance).
     */
    suspend fun mergeAvailableBlockTrackedPrs(
        blockId: Long,
        additionalSlots: List<TrackedPrSlot>
    ) {
        if (blockId <= 0L || additionalSlots.isEmpty()) return
        val existing = getAllRoutinesWithBlocksOnce().firstOrNull { it.routine.id == blockId } ?: return
        val exercises = getAllExercisesOnce()
        val byLower = exercises.associateBy { it.name.trim().lowercase() }
        val resolvedAdditional = additionalSlots.map { slot ->
            if (slot.movementId > 0L) slot
            else slot.copy(movementId = byLower[slot.movementName.trim().lowercase()]?.id ?: 0L)
        }
        val decoded = AvailableBlockCodec.fromRoutineWithBlocks(existing, exercises)
        val merged = AvailableBlockCodec.mergeTrackedPrSlots(decoded, resolvedAdditional)
        if (merged.trackedPrs != decoded.trackedPrs) {
            if (existing.blocks.isNotEmpty()) {
                saveRoutineWithBlocks(
                    existing.routine,
                    AvailableBlockCodec.applyTrackedPrsToRoutineBlocks(existing.blocks, merged.trackedPrs)
                )
            } else {
                saveAvailableBlock(merged)
            }
        }
    }

    /**
     * Resolves movements and optionally saves a custom session block into the Available Blocks
     * library (`SPEC-024`). When [saveToLibrary] is `false`, returns a session-only block (`id = 0L`)
     * without writing to the `routines` table; if no movement chips were selected, ensures a weighted
     * exercise matching the resolved title exists so the simplified set tiles and PR tracking work.
     */
    suspend fun prepareCustomAvailableBlock(
        rawTitle: String,
        instructions: String,
        selectedExerciseIds: List<Long>,
        saveToLibrary: Boolean
    ): AvailableBlock? {
        val exercisesById = getAllExercisesOnce().associateBy { it.id }
        val chosenExercises = selectedExerciseIds
            .distinct()
            .mapNotNull { exercisesById[it] }
            .toMutableList()
        val trimmedTitle = rawTitle.trim()
        val resolvedTitle = when {
            trimmedTitle.isNotEmpty() -> trimmedTitle
            chosenExercises.isEmpty() -> ""
            chosenExercises.size <= 2 -> chosenExercises.joinToString(" + ") { it.name }
            else -> "${chosenExercises.take(2).joinToString(" + ") { it.name }} +${chosenExercises.size - 2} more"
        }
        if (resolvedTitle.isEmpty()) return null

        if (chosenExercises.isEmpty()) {
            chosenExercises.add(
                getOrCreateExercise(
                    name = resolvedTitle,
                    category = ExerciseCategory.BARBELL,
                    metricType = MetricType.WEIGHT
                )
            )
        }

        val candidate = AvailableBlock(
            id = 0L,
            title = resolvedTitle,
            instructions = instructions.trim(),
            exercises = chosenExercises.map { ex ->
                AvailableBlockExercise(
                    id = ex.id,
                    name = ex.name,
                    tracksRepMax = ex.tracksRepMax
                )
            },
            trackedPrs = emptyList()
        )
        if (!saveToLibrary) return candidate

        val savedId = saveAvailableBlock(candidate)
        return candidate.copy(id = savedId)
    }

    suspend fun cleanupDuplicateExercises() = withDatabaseTransaction {
        cleanupDuplicateExercisesInternal()
    }

    suspend fun cleanupDuplicateCycles() = withDatabaseTransaction {
        cleanupDuplicateCyclesInternal()
    }

    suspend fun cleanupDuplicateRoutines() = withDatabaseTransaction {
        cleanupDuplicateRoutinesInternal()
    }

    suspend fun cleanupDuplicateCycleGoals() = withDatabaseTransaction {
        cleanupDuplicateCycleGoalsInternal()
    }

    suspend fun cleanupDuplicateSessions() = withDatabaseTransaction {
        cleanupDuplicateSessionsInternal()
    }

    suspend fun cleanupDuplicateRepMaxes() = withDatabaseTransaction {
        cleanupDuplicateRepMaxesInternal()
    }

    /**
     * Atomically deduplicates all entities in the local database in foreign-key dependency order:
     * 1. Exercises (remapping CycleGoal, RepMax, Routine, RoutineBlock, and SessionBlock references)
     * 2. Cycles (remapping CycleGoal, Session, and RepMax references)
     * 3. Routines (remapping SessionBlock references)
     * 4. CycleGoals (retaining lowest id and merging non-zero weights / notes)
     * 5. Sessions (remapping RepMax references)
     * 6. RepMaxes (retaining lowest id and merging session/cycle references)
     */
    suspend fun cleanupDuplicateData() = withDatabaseTransaction {
        cleanupDuplicateExercisesInternal()
        cleanupDuplicateCyclesInternal()
        cleanupDuplicateRoutinesInternal()
        cleanupDuplicateCycleGoalsInternal()
        cleanupDuplicateSessionsInternal()
        cleanupDuplicateRepMaxesInternal()
    }

    private fun remapExerciseIdsCsv(
        csv: String,
        dupIds: Set<Long>,
        primaryId: Long,
        preserveSequenceDuplicates: Boolean = false
    ): String {
        if (csv.isBlank()) return csv
        val remapped = csv.split(",")
            .mapNotNull { token -> token.trim().takeIf { it.isNotEmpty() } }
            .map { token ->
                val id = token.toLongOrNull()
                if (id != null && id in dupIds) primaryId.toString() else token
            }
        return (if (preserveSequenceDuplicates) remapped else remapped.distinct())
            .joinToString(",")
    }

    private suspend fun cleanupDuplicateExercisesInternal() {
        val allExercises = exerciseDao.getAllOnce()
        val grouped = allExercises.groupBy { it.name.trim().lowercase() }
        grouped.forEach { (_, list) ->
            if (list.size > 1) {
                val sorted = list.sortedBy { it.id }
                val primary = sorted.first()
                val duplicates = sorted.drop(1)
                val dupIds = duplicates.map { it.id }.toSet()

                cycleGoalDao.snapshot().forEach { goal ->
                    if (goal.exerciseId in dupIds) {
                        cycleGoalDao.update(goal.copy(exerciseId = primary.id))
                    }
                }
                repMaxDao.getAllOnce().forEach { rm ->
                    if (rm.exerciseId in dupIds) {
                        repMaxDao.update(rm.copy(exerciseId = primary.id))
                    }
                }
                routineDao.getAllOnce().forEach { routine ->
                    if (routine.mainExerciseId != null && routine.mainExerciseId in dupIds) {
                        routineDao.update(routine.copy(mainExerciseId = primary.id))
                    }
                }
                routineDao.getAllWithBlocksOnce().forEach { rwb ->
                    var blocksChanged = false
                    val updatedBlocks = rwb.blocks.map { block ->
                        val preserveSeq = com.fractanomics.crosstraining.util.RoutineTargetCodec.hasStructuredHeader(block.notes)
                        val remappedCsv = remapExerciseIdsCsv(
                            csv = block.exerciseIdsCsv,
                            dupIds = dupIds,
                            primaryId = primary.id,
                            preserveSequenceDuplicates = preserveSeq
                        )
                        if (remappedCsv != block.exerciseIdsCsv) {
                            blocksChanged = true
                            block.copy(exerciseIdsCsv = remappedCsv)
                        } else {
                            block
                        }
                    }
                    if (blocksChanged) {
                        routineDao.deleteBlocksForRoutine(rwb.routine.id)
                        routineDao.insertBlocks(
                            updatedBlocks.mapIndexed { idx, b ->
                                b.copy(id = 0, routineId = rwb.routine.id, position = idx)
                            }
                        )
                    }
                }
                blockDao.getAllBlocksOnce().forEach { sb ->
                    val newMainId = if (sb.mainExerciseId != null && sb.mainExerciseId in dupIds) {
                        primary.id
                    } else {
                        sb.mainExerciseId
                    }
                    val newCsv = remapExerciseIdsCsv(sb.exerciseIdsCsv, dupIds, primary.id)
                    if (newMainId != sb.mainExerciseId || newCsv != sb.exerciseIdsCsv) {
                        blockDao.updateBlock(sb.copy(mainExerciseId = newMainId, exerciseIdsCsv = newCsv))
                    }
                }
                // Isometric completion logs reference exercises by id; re-point them before the
                // duplicate rows are deleted so history/Today counts are not orphaned.
                isometricLogDao.remapExerciseIds(dupIds.toList(), primary.id)

                duplicates.forEach { dup ->
                    exerciseDao.delete(dup)
                }
            }
        }
    }

    private data class CycleNaturalKey(
        val normalizedName: String,
        val startDate: LocalDate,
        val endDate: LocalDate?,
        val type: CycleType
    )

    private suspend fun cleanupDuplicateCyclesInternal() {
        val allCycles = cycleDao.getAllOnce()
        val grouped = allCycles.groupBy {
            CycleNaturalKey(it.name.trim().lowercase(), it.startDate, it.endDate, it.type)
        }
        grouped.forEach { (_, list) ->
            if (list.size > 1) {
                val sorted = list.sortedWith(
                    compareByDescending<Cycle> { it.isActive }
                        .thenByDescending { it.targetWeightKg != null || it.startingWeightKg != null }
                        .thenBy { it.id }
                )
                val primary = sorted.first()
                val duplicates = sorted.drop(1)
                val dupIds = duplicates.map { it.id }.toSet()

                cycleGoalDao.snapshot().forEach { goal ->
                    if (goal.cycleId in dupIds) {
                        cycleGoalDao.update(goal.copy(cycleId = primary.id))
                    }
                }
                sessionDao.getAllSessionsOnce().forEach { session ->
                    if (session.cycleId in dupIds) {
                        sessionDao.updateSession(session.copy(cycleId = primary.id))
                    }
                }
                repMaxDao.getAllOnce().forEach { rm ->
                    if (rm.cycleId != null && rm.cycleId in dupIds) {
                        repMaxDao.update(rm.copy(cycleId = primary.id))
                    }
                }
                val remappedCycleSchedule = cycleScheduleDao.getAllIncludingTombstones()
                    .filter { it.cycleId in dupIds }
                    .map { it.copy(cycleId = primary.id, updatedAtMillis = System.currentTimeMillis()) }
                if (remappedCycleSchedule.isNotEmpty()) {
                    cycleScheduleDao.upsertAll(remappedCycleSchedule)
                }
                duplicates.forEach { dup ->
                    cycleDao.delete(dup)
                }
            }
        }
    }

    private suspend fun cleanupDuplicateRoutinesInternal() {
        val allRoutines = routineDao.getAllWithBlocksOnce()
        val grouped = allRoutines.groupBy { DailyRoutineCodec.routineNaturalKey(it) }
        grouped.forEach { (_, list) ->
            if (list.size > 1) {
                val sorted = list.sortedWith(
                    compareByDescending<RoutineWithBlocks> { it.blocks.isNotEmpty() }
                        .thenBy { it.routine.id }
                )
                val primary = sorted.first().routine
                val duplicates = sorted.drop(1).map { it.routine }
                val dupIds = duplicates.map { it.id }.toSet()

                val allBlocks = blockDao.getAllBlocksOnce()
                allBlocks.forEach { sb ->
                    val newRoutineId = if (sb.routineId != null && sb.routineId in dupIds) primary.id else sb.routineId
                    val newDailyRoutineId = if (sb.dailyRoutineId != null && sb.dailyRoutineId in dupIds) primary.id else sb.dailyRoutineId
                    if (newRoutineId != sb.routineId || newDailyRoutineId != sb.dailyRoutineId) {
                        blockDao.updateBlock(sb.copy(routineId = newRoutineId, dailyRoutineId = newDailyRoutineId))
                    }
                }
                sessionDao.getAllSessionsOnce().forEach { s ->
                    if (s.dailyRoutineId != null && s.dailyRoutineId in dupIds) {
                        sessionDao.updateSession(s.copy(dailyRoutineId = primary.id))
                    }
                }
                cycleScheduleDao.remapRoutineIds(dupIds.toList(), primary.id)
                duplicates.forEach { dup ->
                    routineDao.deleteBlocksForRoutine(dup.id)
                    routineDao.delete(dup)
                }
            }
        }
    }

    private data class CycleGoalNaturalKey(
        val cycleId: Long,
        val exerciseId: Long,
        val goalMetric: MetricType,
        val targetReps: Int
    )

    private suspend fun cleanupDuplicateCycleGoalsInternal() {
        val allGoals = cycleGoalDao.snapshot()
        val grouped = allGoals.groupBy {
            CycleGoalNaturalKey(it.cycleId, it.exerciseId, it.goalMetric, it.targetReps)
        }
        grouped.forEach { (_, list) ->
            if (list.size > 1) {
                val sorted = list.sortedBy { it.id }
                val primary = sorted.first()
                val bestStartWeight = sorted.lastOrNull { it.startWeight > 0.0 }?.startWeight ?: primary.startWeight
                val bestTargetWeight = sorted.lastOrNull { it.targetWeight > 0.0 }?.targetWeight ?: primary.targetWeight
                val bestNotes = sorted.lastOrNull { it.notes.isNotBlank() }?.notes ?: primary.notes
                val mergedPrimary = primary.copy(
                    startWeight = bestStartWeight,
                    targetWeight = bestTargetWeight,
                    notes = bestNotes
                )
                if (mergedPrimary != primary) {
                    cycleGoalDao.update(mergedPrimary)
                }
                sorted.drop(1).forEach { dup ->
                    cycleGoalDao.delete(dup)
                }
            }
        }
    }

    private data class SessionNaturalKey(
        val cycleId: Long,
        val date: LocalDate,
        val normalizedTitle: String,
        val blocksSignature: String
    )

    private fun normalizeWeightValue(value: Double): BigDecimal =
        BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP)

    private fun sessionBlocksSignature(blocks: List<BlockWithSets>): String =
        blocks.sortedBy { it.block.position }.joinToString("|") { bws ->
            val b = bws.block
            val setsSig = bws.sets.sortedBy { it.position }.joinToString(",") { s ->
                val bwSig = s.bodyWeightKgSnapshot?.let { normalizeWeightValue(it).toPlainString() } ?: ""
                val bandModeSig = s.bandMode?.name ?: ""
                val bandLabelSig = s.bandLabel?.trim()?.lowercase() ?: ""
                "${s.groupIndex}:${s.reps}:${normalizeWeightValue(s.weight ?: 0.0)}:${normalizeWeightValue(s.metricValue ?: 0.0)}:${s.isWarmup}:${s.isFailed}:$bwSig:$bandModeSig:$bandLabelSig"
            }
            "${b.name.trim().lowercase()}#${b.kind.name}#${b.format.trim().lowercase()}#${b.scheme.trim().lowercase()}#${b.mainExerciseId ?: 0L}#${b.resultText.trim().lowercase()}#${normalizeWeightValue(b.resultValue ?: 0.0)}#[$setsSig]"
        }

    private suspend fun cleanupDuplicateSessionsInternal() {
        val allSessions = getAllSessionsWithBlocksOnce()
        val grouped = allSessions.groupBy { swb ->
            SessionNaturalKey(
                cycleId = swb.session.cycleId,
                date = swb.session.date,
                normalizedTitle = swb.session.title.trim().lowercase(),
                blocksSignature = sessionBlocksSignature(swb.blocks)
            )
        }
        grouped.forEach { (_, list) ->
            if (list.size > 1) {
                // Distinct timed workouts (different startedAt) with identical content stay separate;
                // untimed copies collapse into the first timed one (or among themselves).
                val timedBuckets = list
                    .filter { it.session.startedAtEpochMillis != null }
                    .sortedBy { it.session.id }
                    .groupBy { it.session.startedAtEpochMillis }
                    .values
                    .map { it.toList() }
                val untimed = list.filter { it.session.startedAtEpochMillis == null }
                val buckets: List<List<SessionWithBlocks>> = if (timedBuckets.isEmpty()) {
                    listOf(untimed)
                } else {
                    listOf(timedBuckets.first() + untimed) + timedBuckets.drop(1)
                }
                buckets.forEach { collapseSessionDuplicates(it) }
            }
        }
    }

    private suspend fun collapseSessionDuplicates(bucket: List<SessionWithBlocks>) {
        if (bucket.size <= 1) return
        val sorted = bucket.sortedBy { it.session.id }
        val primary = sorted.first().session
        val duplicates = sorted.drop(1).map { it.session }
        val dupIds = duplicates.map { it.id }.toSet()

        // Preserve timing and dailyRoutineId recorded on any duplicate (primary wins when it already has a value).
        val all = sorted.map { it.session }
        val mergedPrimary = primary.copy(
            startedAtEpochMillis = all.firstNotNullOfOrNull { it.startedAtEpochMillis },
            endedAtEpochMillis = all.firstNotNullOfOrNull { it.endedAtEpochMillis },
            durationSeconds = all.firstNotNullOfOrNull { it.durationSeconds },
            timingBreakdownJson = all.firstNotNullOfOrNull { it.timingBreakdownJson?.takeIf(String::isNotBlank) },
            dailyRoutineId = primary.dailyRoutineId ?: all.firstNotNullOfOrNull { it.dailyRoutineId }
        )
        if (mergedPrimary != primary) {
            sessionDao.updateSession(mergedPrimary)
        }

        repMaxDao.getAllOnce().forEach { rm ->
            if (rm.sessionId != null && rm.sessionId in dupIds) {
                repMaxDao.update(rm.copy(sessionId = primary.id, blockId = null))
            }
        }
        duplicates.forEach { dup ->
            blockDao.deleteBlocksForSession(dup.id)
            sessionDao.deleteSession(dup)
        }
    }

    private data class RepMaxNaturalKey(
        val exerciseId: Long,
        val reps: Int,
        val normalizedWeight: BigDecimal,
        val date: LocalDate
    )

    private suspend fun cleanupDuplicateRepMaxesInternal() {
        val allRepMaxes = repMaxDao.getAllOnce()
        val grouped = allRepMaxes.groupBy {
            RepMaxNaturalKey(it.exerciseId, it.reps, normalizeWeightValue(it.weight), it.date)
        }
        grouped.forEach { (_, list) ->
            if (list.size > 1) {
                val sorted = list.sortedBy { it.id }
                val primary = sorted.first()
                val merged = primary.copy(
                    sessionId = primary.sessionId ?: sorted.firstNotNullOfOrNull { it.sessionId },
                    blockId = primary.blockId ?: sorted.firstNotNullOfOrNull { it.blockId },
                    cycleId = primary.cycleId ?: sorted.firstNotNullOfOrNull { it.cycleId }
                )
                if (merged != primary) {
                    repMaxDao.update(merged)
                }
                sorted.drop(1).forEach { dup ->
                    repMaxDao.delete(dup)
                }
            }
        }
    }

    private suspend fun upsertRepMaxInternal(repMax: RepMax): Long {
        val targetWeight = normalizeWeightValue(repMax.weight)
        val existing = repMaxDao.getAllOnce()
            .filter {
                it.exerciseId == repMax.exerciseId &&
                    it.reps == repMax.reps &&
                    normalizeWeightValue(it.weight) == targetWeight &&
                    it.date == repMax.date
            }
            .minByOrNull { it.id }

        if (existing != null) {
            val updated = existing.copy(
                sessionId = existing.sessionId ?: repMax.sessionId,
                blockId = existing.blockId ?: repMax.blockId,
                cycleId = existing.cycleId ?: repMax.cycleId
            )
            if (updated != existing) {
                repMaxDao.update(updated)
            }
            return existing.id
        }
        return repMaxDao.insert(repMax)
    }

    suspend fun deleteRoutine(routine: Routine) {
        cycleScheduleDao.markDeletedForRoutine(routine.id, System.currentTimeMillis())
        routineDao.delete(routine)
    }

    /**
     * Captures child [RoutineBlock] rows and referencing [SessionBlock] IDs before deleting [routine]
     * so Undo can restore the original `routine.id` and re-establish session block links.
     */
    suspend fun deleteRoutineCapturingBackup(routine: Routine): DeletedRoutineBackup =
        withDatabaseTransaction {
            val withBlocks = routineDao.getAllWithBlocksOnce().firstOrNull { it.routine.id == routine.id }
            val capturedRoutine = withBlocks?.routine ?: routine
            val capturedBlocks = withBlocks?.blocks.orEmpty().sortedBy { it.position }
            val allBlocks = blockDao.getAllBlocksOnce()
            val linkedSessionBlockIds = allBlocks
                .filter { it.routineId == capturedRoutine.id }
                .map { it.id }
            val linkedDailyRoutineBlockIds = allBlocks
                .filter { it.dailyRoutineId == capturedRoutine.id }
                .map { it.id }
            val linkedSessionIds = sessionDao.getAllSessionsOnce()
                .filter { it.dailyRoutineId == capturedRoutine.id }
                .map { it.id }
            val linkedScheduleEntries = cycleScheduleDao.getAllActiveOnce()
                .filter { it.routineId == capturedRoutine.id }
            cycleScheduleDao.markDeletedForRoutine(capturedRoutine.id, System.currentTimeMillis())
            routineDao.delete(capturedRoutine)
            DeletedRoutineBackup(
                routine = capturedRoutine,
                blocks = capturedBlocks,
                linkedSessionBlockIds = linkedSessionBlockIds,
                linkedSessionIds = linkedSessionIds,
                linkedDailyRoutineBlockIds = linkedDailyRoutineBlockIds,
                linkedScheduleEntries = linkedScheduleEntries
            )
        }

    /**
     * Restores a [DeletedRoutineBackup] atomically, preserving its original `routine.id` when the DAO
     * honors explicit primary keys (`OnConflictStrategy.REPLACE`) and re-linking orphaned session blocks
     * and daily-routine attributions.
     */
    suspend fun restoreRoutineBackup(backup: DeletedRoutineBackup): Long =
        withDatabaseTransaction {
            val originalRoutine = backup.routine
            routineDao.byId(originalRoutine.id)?.let { return@withDatabaseTransaction it.id }
            val safeMainExerciseId = originalRoutine.mainExerciseId?.takeIf { exerciseDao.byId(it) != null }
            val sanitizedRoutine = originalRoutine.copy(mainExerciseId = safeMainExerciseId)
            val insertedId = routineDao.insert(sanitizedRoutine)
            val resolvedId = if (originalRoutine.id > 0L && routineDao.byId(originalRoutine.id) != null) {
                originalRoutine.id
            } else {
                insertedId
            }
            routineDao.deleteBlocksForRoutine(resolvedId)
            if (backup.blocks.isNotEmpty()) {
                routineDao.insertBlocks(
                    backup.blocks.sortedBy { it.position }.mapIndexed { idx, b ->
                        b.copy(id = 0, routineId = resolvedId, position = idx)
                    }
                )
            }
            if (backup.linkedSessionIds.isNotEmpty()) {
                val sessionIdSet = backup.linkedSessionIds.toSet()
                sessionDao.getAllSessionsOnce().forEach { s ->
                    if (s.id in sessionIdSet && s.dailyRoutineId == null) {
                        sessionDao.updateSession(s.copy(dailyRoutineId = resolvedId))
                    }
                }
            }
            if (backup.linkedSessionBlockIds.isNotEmpty() || backup.linkedDailyRoutineBlockIds.isNotEmpty()) {
                val routineIdSet = backup.linkedSessionBlockIds.toSet()
                val dailyRoutineIdSet = backup.linkedDailyRoutineBlockIds.toSet()
                blockDao.getAllBlocksOnce().forEach { sb ->
                    val newRoutineId = if (sb.id in routineIdSet && sb.routineId == null) resolvedId else sb.routineId
                    val newDailyRoutineId = if (sb.id in dailyRoutineIdSet && sb.dailyRoutineId == null) resolvedId else sb.dailyRoutineId
                    if (newRoutineId != sb.routineId || newDailyRoutineId != sb.dailyRoutineId) {
                        blockDao.updateBlock(sb.copy(routineId = newRoutineId, dailyRoutineId = newDailyRoutineId))
                    }
                }
            }
            if (backup.linkedScheduleEntries.isNotEmpty()) {
                val now = System.currentTimeMillis()
                val restoredEntries = backup.linkedScheduleEntries.map { entry ->
                    val existing = cycleScheduleDao.getById(entry.id)
                    val existingTs = existing?.let { maxOf(it.updatedAtMillis, it.deletedAtMillis ?: 0L) } ?: 0L
                    entry.copy(
                        routineId = resolvedId,
                        updatedAtMillis = maxOf(now, entry.updatedAtMillis + 1L, existingTs + 1L),
                        deletedAtMillis = null
                    )
                }
                cycleScheduleDao.upsertAll(restoredEntries)
            }
            resolvedId
        }

    // --- Sessions -------------------------------------------------------------
    fun sessionsForCycle(cycleId: Long): Flow<List<SessionWithBlocks>> =
        sessionDao.observeByCycle(cycleId)

    val allSessions: Flow<List<SessionWithBlocks>> = sessionDao.observeAll()

    suspend fun deleteSession(session: Session) = sessionDao.deleteSession(session)

    /**
     * Deletes a session inside a transaction while capturing a lossless [DeletedSessionBackup] of the
     * session, its blocks/sets, and all [RepMax] rows whose `sessionId`/`blockId` would be nulled.
     */
    suspend fun deleteSessionCapturingBackup(sessionId: Long): DeletedSessionBackup? =
        withDatabaseTransaction {
            val swb = sessionDao.getByIdOnce(sessionId) ?: return@withDatabaseTransaction null
            val linkedRepMaxes = repMaxDao.getAllOnce().filter { it.sessionId == sessionId }
            sessionDao.deleteSession(swb.session)
            DeletedSessionBackup(
                sessionWithBlocks = swb,
                linkedRepMaxes = linkedRepMaxes
            )
        }

    /**
     * Atomically restores a previously deleted session (`DeletedSessionBackup`), preserving original IDs
     * when supported and re-attaching [RepMax.sessionId] and [RepMax.blockId] attribution.
     */
    suspend fun restoreDeletedSession(backup: DeletedSessionBackup): Long =
        withDatabaseTransaction {
            val originalSession = backup.sessionWithBlocks.session
            sessionDao.getByIdOnce(originalSession.id)?.let { return@withDatabaseTransaction it.session.id }

            cycleDao.byId(originalSession.cycleId) ?: return@withDatabaseTransaction 0L
            val safeSessionDailyRoutineId = originalSession.dailyRoutineId?.takeIf { routineDao.byId(it) != null }
            sessionDao.insertSessions(listOf(originalSession.copy(dailyRoutineId = safeSessionDailyRoutineId)))
            val resolvedSessionId = if (originalSession.id > 0L && sessionDao.getByIdOnce(originalSession.id) != null) {
                originalSession.id
            } else {
                sessionDao.getAllSessionsOnce().maxByOrNull { it.id }?.id ?: originalSession.id
            }

            val sortedBlockEntries = backup.sessionWithBlocks.blocks.sortedBy { it.block.position }
            val oldToNewBlockId = linkedMapOf<Long, Long>()
            if (sortedBlockEntries.isNotEmpty()) {
                val blocksToInsert = sortedBlockEntries.map { entry ->
                    val blk = entry.block
                    val safeRoutineId = blk.routineId?.takeIf { routineDao.byId(it) != null }
                    val safeDailyRoutineId = blk.dailyRoutineId?.takeIf { routineDao.byId(it) != null }
                    val safeMainExerciseId = blk.mainExerciseId?.takeIf { exerciseDao.byId(it) != null }
                    if (resolvedSessionId == originalSession.id) {
                        blk.copy(
                            routineId = safeRoutineId,
                            dailyRoutineId = safeDailyRoutineId,
                            mainExerciseId = safeMainExerciseId
                        )
                    } else {
                        blk.copy(
                            id = 0,
                            sessionId = resolvedSessionId,
                            routineId = safeRoutineId,
                            dailyRoutineId = safeDailyRoutineId,
                            mainExerciseId = safeMainExerciseId
                        )
                    }
                }
                if (resolvedSessionId == originalSession.id) {
                    blockDao.insertBlocks(blocksToInsert)
                    blocksToInsert.forEach { oldToNewBlockId[it.id] = it.id }
                } else {
                    blocksToInsert.forEachIndexed { idx, blk ->
                        val newId = blockDao.insertBlock(blk)
                        oldToNewBlockId[sortedBlockEntries[idx].block.id] = newId
                    }
                }
            }

            val setsToInsert = sortedBlockEntries.flatMap { entry ->
                val targetBlockId = oldToNewBlockId[entry.block.id] ?: entry.block.id
                entry.sets.sortedBy { it.position }.map { set ->
                    if (resolvedSessionId == originalSession.id && targetBlockId == entry.block.id) {
                        set
                    } else {
                        set.copy(id = 0, blockId = targetBlockId)
                    }
                }
            }
            if (setsToInsert.isNotEmpty()) {
                blockDao.insertSets(setsToInsert)
            }

            if (backup.linkedRepMaxes.isNotEmpty()) {
                val liveById = repMaxDao.getAllOnce().associateBy { it.id }
                backup.linkedRepMaxes.forEach { oldRm ->
                    val live = liveById[oldRm.id] ?: return@forEach
                    val restoredBlockId = oldRm.blockId?.let { oldToNewBlockId[it] }
                    repMaxDao.update(
                        live.copy(
                            sessionId = resolvedSessionId,
                            blockId = restoredBlockId
                        )
                    )
                }
            }
            resolvedSessionId
        }

    suspend fun sessionById(id: Long): SessionWithBlocks? = sessionDao.getByIdOnce(id)

    /**
     * Persist a session with its ordered [blocks], each block's sets, and any
     * per-block new rep-maxes — all in one transaction. Blocks and sets are
     * renumbered by their list order; foreign keys (sessionId/blockId) are wired
     * up here.
     */
    suspend fun saveSession(session: Session, blocks: List<BlockInsert>): Long =
        withDatabaseTransaction {
            val verifiedRoutines = hashMapOf<Long, Boolean>()
            suspend fun sanitizeRoutineRef(id: Long?): Long? = id?.takeIf { rid ->
                verifiedRoutines.getOrPut(rid) { routineDao.byId(rid) != null }
            }
            val safeSession = session.copy(dailyRoutineId = sanitizeRoutineRef(session.dailyRoutineId))
            val sessionId = sessionDao.insertSession(safeSession)
            blocks.forEachIndexed { blockIndex, item ->
                val blockId = blockDao.insertBlock(
                    item.block.copy(
                        id = 0,
                        sessionId = sessionId,
                        position = blockIndex,
                        routineId = sanitizeRoutineRef(item.block.routineId),
                        dailyRoutineId = sanitizeRoutineRef(item.block.dailyRoutineId)
                    )
                )
                if (item.sets.isNotEmpty()) {
                    blockDao.insertSets(
                        item.sets.mapIndexed { setIndex, set ->
                            set.copy(id = 0, blockId = blockId, position = setIndex)
                        }
                    )
                }
                item.effectiveRepMaxes().forEach { rm ->
                    upsertRepMaxInternal(
                        rm.copy(
                            id = 0,
                            sessionId = sessionId,
                            blockId = blockId,
                            cycleId = safeSession.cycleId
                        )
                    )
                }
            }
            sessionId
        }

    /**
     * Update an existing [session] (its id must be set) and replace its blocks
     * and sets with [blocks]. Existing blocks are deleted (cascading to their
     * sets) and re-inserted in order.
     *
     * When [reconcileRepMaxes] is `false` (default / cloud sync / legacy callers),
     * historical rep-max records are kept and re-linked to their corresponding newly
     * inserted blockId and any new rep-maxes in [blocks] are upserted.
     *
     * When [reconcileRepMaxes] is `true` (`SPEC-022` athlete block log edit), desired
     * rep-maxes are reconciled atomically against prior session rep-maxes: matching
     * `(exerciseId, reps)` rows are updated in place (preserving `RepMax.id`), new
     * PRs are inserted, and removed PRs are deleted cleanly inside the transaction.
     * [managedRepMaxIds] scopes that reconciliation to the prior rep-max ids surfaced by
     * the simplified block editor (`null` = every prior session rep-max is managed); any
     * other prior session rep-max is preserved and re-linked exactly like the legacy path.
     */
    suspend fun updateSession(
        session: Session,
        blocks: List<BlockInsert>,
        reconcileRepMaxes: Boolean = false,
        managedRepMaxIds: Set<Long>? = null
    ) {
        withDatabaseTransaction {
            val verifiedRoutines = hashMapOf<Long, Boolean>()
            suspend fun sanitizeRoutineRef(id: Long?): Long? = id?.takeIf { rid ->
                verifiedRoutines.getOrPut(rid) { routineDao.byId(rid) != null }
            }
            val safeSession = session.copy(dailyRoutineId = sanitizeRoutineRef(session.dailyRoutineId))
            val priorBlocksById = sessionDao.getByIdOnce(safeSession.id)
                ?.blocks
                ?.associate { it.block.id to it.block }
                .orEmpty()
            val priorSessionRepMaxes = repMaxDao.getAllOnce()
                .filter { it.sessionId == safeSession.id }

            sessionDao.updateSession(safeSession)
            blockDao.deleteBlocksForSession(safeSession.id)

            val insertedBlocks = mutableListOf<Pair<Long, SessionBlock>>()
            val desiredEntries = mutableListOf<Pair<Long, RepMax>>()

            blocks.forEachIndexed { blockIndex, item ->
                val toInsert = item.block.copy(
                    id = 0,
                    sessionId = safeSession.id,
                    position = blockIndex,
                    routineId = sanitizeRoutineRef(item.block.routineId),
                    dailyRoutineId = sanitizeRoutineRef(item.block.dailyRoutineId)
                )
                val blockId = blockDao.insertBlock(toInsert)
                insertedBlocks += blockId to toInsert
                if (item.sets.isNotEmpty()) {
                    blockDao.insertSets(
                        item.sets.mapIndexed { setIndex, set ->
                            set.copy(id = 0, blockId = blockId, position = setIndex)
                        }
                    )
                }
                if (reconcileRepMaxes) {
                    item.effectiveRepMaxes().forEach { rm ->
                        if (rm.exerciseId > 0L && rm.weight > 0.0) {
                            desiredEntries += blockId to rm
                        }
                    }
                } else {
                    item.effectiveRepMaxes().forEach { rm ->
                        upsertRepMaxInternal(
                            rm.copy(
                                id = 0,
                                sessionId = session.id,
                                blockId = blockId,
                                cycleId = session.cycleId
                            )
                        )
                    }
                }
            }

            // Deleting prior blocks fires SQLite ON DELETE SET NULL on rep_maxes.blockId.
            // Re-link surviving session rep-maxes onto the matching re-inserted blockId.
            suspend fun relinkPriorRepMaxes(priors: List<RepMax>) {
                priors.forEach { oldRm ->
                    val oldBlock = oldRm.blockId?.let { priorBlocksById[it] }
                    val matchedBlockId = when {
                        insertedBlocks.isEmpty() -> null
                        oldBlock != null -> insertedBlocks.firstOrNull { (_, nb) ->
                            nb.subBlock.equals(oldBlock.subBlock, ignoreCase = true) &&
                                nb.name.equals(oldBlock.name, ignoreCase = true) &&
                                nb.mainExerciseId == oldBlock.mainExerciseId
                        }?.first ?: insertedBlocks.firstOrNull { (_, nb) ->
                            nb.mainExerciseId == oldRm.exerciseId ||
                                RoutineTargetCodec.parseExerciseIdsPreservingOrder(nb.exerciseIdsCsv)
                                    .contains(oldRm.exerciseId)
                        }?.first ?: insertedBlocks.getOrNull(oldBlock.position)?.first
                        else -> insertedBlocks.firstOrNull { (_, nb) ->
                            nb.mainExerciseId == oldRm.exerciseId ||
                                RoutineTargetCodec.parseExerciseIdsPreservingOrder(nb.exerciseIdsCsv)
                                    .contains(oldRm.exerciseId)
                        }?.first
                    }
                    if (matchedBlockId != null) {
                        repMaxDao.getAllOnce().firstOrNull { it.id == oldRm.id }?.let { liveRm ->
                            if (liveRm.blockId != matchedBlockId || liveRm.cycleId != session.cycleId) {
                                repMaxDao.update(liveRm.copy(blockId = matchedBlockId, cycleId = session.cycleId))
                            }
                        }
                    }
                }
            }

            if (reconcileRepMaxes) {
                // Only rep-maxes owned by the simplified block editor are reconciled (updated in
                // place / deleted). Rep-maxes attached to legacy blocks the editor never surfaced
                // (e.g. residual metcon / CompactBlockEditor blocks) are preserved and re-linked.
                val (managedPriors, unmanagedPriors) = if (managedRepMaxIds == null) {
                    priorSessionRepMaxes to emptyList()
                } else {
                    priorSessionRepMaxes.partition { it.id in managedRepMaxIds }
                }
                val deduplicatedDesired = desiredEntries
                    .groupBy { (_, rm) -> rm.exerciseId to rm.reps }
                    .values
                    .map { list -> list.maxBy { (_, rm) -> rm.weight } }
                val matchedPriorIds = mutableSetOf<Long>()

                deduplicatedDesired.forEach { (newBlockId, desiredRm) ->
                    val prior = managedPriors.firstOrNull {
                        it.id !in matchedPriorIds &&
                            it.exerciseId == desiredRm.exerciseId &&
                            it.reps == desiredRm.reps
                    }
                    if (prior != null) {
                        matchedPriorIds += prior.id
                        val updated = prior.copy(
                            weight = desiredRm.weight,
                            date = session.date,
                            cycleId = session.cycleId,
                            sessionId = session.id,
                            blockId = newBlockId
                        )
                        if (updated != prior) {
                            repMaxDao.update(updated)
                        }
                    } else {
                        upsertRepMaxInternal(
                            desiredRm.copy(
                                id = 0,
                                date = session.date,
                                sessionId = session.id,
                                blockId = newBlockId,
                                cycleId = session.cycleId
                            )
                        )
                    }
                }

                managedPriors
                    .filter { it.id !in matchedPriorIds }
                    .forEach { stale -> repMaxDao.delete(stale) }
                relinkPriorRepMaxes(unmanagedPriors)
            } else {
                relinkPriorRepMaxes(priorSessionRepMaxes)
            }
        }
    }

    // --- Rep maxes ------------------------------------------------------------
    val allRepMaxes: Flow<List<RepMax>> = repMaxDao.observeAll()

    fun repMaxesForExercise(exerciseId: Long): Flow<List<RepMax>> =
        repMaxDao.observeForExercise(exerciseId)

    suspend fun addRepMax(repMax: RepMax): Long = withDatabaseTransaction {
        upsertRepMaxInternal(repMax)
    }

    suspend fun deleteRepMax(repMax: RepMax) = repMaxDao.delete(repMax)

    suspend fun recordRepMax(
        exerciseId: Long,
        reps: Int,
        weight: Double,
        date: LocalDate,
        cycleId: Long?,
        sessionId: Long? = null,
        blockId: Long? = null
    ): Long = withDatabaseTransaction {
        upsertRepMaxInternal(
            RepMax(
                exerciseId = exerciseId,
                reps = reps,
                weight = weight,
                date = date,
                cycleId = cycleId,
                sessionId = sessionId,
                blockId = blockId
            )
        )
    }

    suspend fun getBestRepMaxWeight(exerciseId: Long, reps: Int): Double? =
        repMaxDao.bestWeight(exerciseId, reps)

    suspend fun getBestMetricValueForExercise(
        exerciseId: Long,
        goalMetric: MetricType,
        reps: Int = 1
    ): Double? {
        if (goalMetric == MetricType.WEIGHT) {
            return repMaxDao.bestWeight(exerciseId, reps)
        }
        val matchingBlockIds = blockDao.getAllBlocksOnce()
            .filter { it.mainExerciseId == exerciseId }
            .map { it.id }
            .toSet()
        if (matchingBlockIds.isEmpty()) return null
        val workingSets = blockDao.getAllSetsOnce()
            .filter { it.blockId in matchingBlockIds && !it.isWarmup && !it.isFailed }
        return CycleGoal.extractBestWorkingSetMetricValue(workingSets, goalMetric)
    }

    // --- Weight Entries ------------------------------------------------------
    val weightEntries: Flow<List<com.fractanomics.crosstraining.data.model.WeightEntry>> = weightDao.getAllActiveEntries()

    suspend fun getActiveWeightEntriesOnce(): List<com.fractanomics.crosstraining.data.model.WeightEntry> =
        weightDao.getAllActiveEntriesOnce()

    suspend fun getAllWeightEntriesIncludingTombstones(): List<com.fractanomics.crosstraining.data.model.WeightEntry> =
        weightDao.getAllEntriesIncludingTombstones()

    suspend fun getLatestWeightOnOrBefore(date: LocalDate, minDate: LocalDate): com.fractanomics.crosstraining.data.model.WeightEntry? =
        weightDao.getLatestOnOrBefore(date, minDate)

    suspend fun saveWeightEntry(
        weightKg: Double,
        date: LocalDate = LocalDate.now(),
        notes: String = ""
    ): Long {
        val id = weightDao.upsert(
            com.fractanomics.crosstraining.data.model.WeightEntry(
                date = date,
                weightKg = weightKg,
                notes = notes,
                updatedAtMillis = System.currentTimeMillis(),
                deletedAtMillis = null
            )
        )
        refreshActiveCycleBaseline()
        return id
    }

    suspend fun deleteWeightEntry(
        date: LocalDate,
        deletedAt: Long = System.currentTimeMillis()
    ) {
        weightDao.markDeleted(date, deletedAt)
        refreshActiveCycleBaseline()
    }

    suspend fun purgeOldWeightTombstones(cutoffMillis: Long) =
        weightDao.purgeOldTombstones(cutoffMillis)

    suspend fun importWeightEntries(entries: List<com.fractanomics.crosstraining.data.model.WeightEntry>) {
        weightDao.upsertAll(entries)
        refreshActiveCycleBaseline()
    }

    /**
     * Refreshes the active cycle's starting weight baseline if [isBaselineAutoDerived] is true.
     * Searches for the latest active weight entry in the 7-day lookback window [startDate - 7d, startDate].
     * If no active entries exist in the window (e.g. all were soft-deleted), clears [startingWeightKg]
     * to null while preserving [isBaselineAutoDerived] = true.
     * Inactive cycles and cycles with manual baselines ([isBaselineAutoDerived] = false) are never modified.
     */
    suspend fun refreshActiveCycleBaseline(): Cycle? {
        val activeCycle = cycleDao.getAllOnce().find { it.isActive } ?: return null
        if (!activeCycle.isBaselineAutoDerived) return activeCycle

        val minDate = activeCycle.startDate.minusDays(7)
        val latestEntry = weightDao.getLatestOnOrBefore(activeCycle.startDate, minDate)
        val newStartingWeight = latestEntry?.weightKg

        if (activeCycle.startingWeightKg != newStartingWeight) {
            val updated = activeCycle.copy(startingWeightKg = newStartingWeight)
            cycleDao.update(updated)
            return updated
        }
        return activeCycle
    }

    // --- Daily Logs -----------------------------------------------------------
    val dailyLogs: Flow<List<com.fractanomics.crosstraining.data.model.DailyLog>> = dailyLogDao.observeAllActive()

    suspend fun getActiveDailyLogsOnce(): List<com.fractanomics.crosstraining.data.model.DailyLog> =
        dailyLogDao.getAllActiveOnce()

    suspend fun getAllDailyLogsIncludingTombstones(): List<com.fractanomics.crosstraining.data.model.DailyLog> =
        dailyLogDao.getAllIncludingTombstones()

    suspend fun getDailyLogByDate(date: LocalDate): com.fractanomics.crosstraining.data.model.DailyLog? =
        dailyLogDao.getEntryByDate(date)

    suspend fun saveDailyLog(dailyLog: com.fractanomics.crosstraining.data.model.DailyLog): Long =
        dailyLogDao.upsert(dailyLog)

    suspend fun deleteDailyLog(
        date: LocalDate,
        deletedAt: Long = System.currentTimeMillis()
    ) = dailyLogDao.markDeleted(date, deletedAt)

    suspend fun purgeOldDailyLogTombstones(cutoffMillis: Long) =
        dailyLogDao.purgeOldTombstones(cutoffMillis)

    suspend fun importDailyLogs(entries: List<com.fractanomics.crosstraining.data.model.DailyLog>) =
        dailyLogDao.upsertAll(entries)

    // --- Isometric Logs -------------------------------------------------------
    val isometricLogs: Flow<List<com.fractanomics.crosstraining.data.model.IsometricLog>> =
        isometricLogDao.observeAllActive()

    fun observeIsometricLogsForExercise(
        exerciseId: Long
    ): Flow<List<com.fractanomics.crosstraining.data.model.IsometricLog>> =
        isometricLogDao.observeForExercise(exerciseId)

    suspend fun getActiveIsometricLogsOnce(): List<com.fractanomics.crosstraining.data.model.IsometricLog> =
        isometricLogDao.getAllActiveOnce()

    suspend fun getAllIsometricLogsIncludingTombstones(): List<com.fractanomics.crosstraining.data.model.IsometricLog> =
        isometricLogDao.getAllIncludingTombstones()

    suspend fun saveIsometricLog(log: com.fractanomics.crosstraining.data.model.IsometricLog) =
        isometricLogDao.upsert(log)

    suspend fun softDeleteIsometricLog(
        id: String,
        deletedAt: Long = System.currentTimeMillis()
    ) = isometricLogDao.markDeleted(id, deletedAt, deletedAt)

    suspend fun restoreIsometricLog(
        id: String,
        updatedAt: Long = System.currentTimeMillis()
    ) = isometricLogDao.restore(id, updatedAt)

    suspend fun purgeOldIsometricLogTombstones(cutoffMillis: Long) =
        isometricLogDao.purgeOldTombstones(cutoffMillis)

    suspend fun importIsometricLogs(logs: List<com.fractanomics.crosstraining.data.model.IsometricLog>) =
        isometricLogDao.upsertAll(logs)

    // --- Cycle Training Schedules ---------------------------------------------
    fun observeAllActiveCycleScheduleEntries(): Flow<List<com.fractanomics.crosstraining.data.model.CycleScheduleEntry>> =
        cycleScheduleDao.observeAllActive()

    suspend fun getAllActiveCycleScheduleEntriesOnce(): List<com.fractanomics.crosstraining.data.model.CycleScheduleEntry> =
        cycleScheduleDao.getAllActiveOnce()

    suspend fun getAllCycleScheduleEntriesIncludingTombstones(): List<com.fractanomics.crosstraining.data.model.CycleScheduleEntry> =
        cycleScheduleDao.getAllIncludingTombstones()

    suspend fun upsertCycleScheduleEntries(entries: List<com.fractanomics.crosstraining.data.model.CycleScheduleEntry>) =
        cycleScheduleDao.upsertAll(entries)

    suspend fun purgeOldCycleScheduleTombstones(cutoffMillis: Long) =
        cycleScheduleDao.purgeOldTombstones(cutoffMillis)

    /**
     * Replaces the active weekly schedule for [cycleId] with [scheduleByDay]
     * (`dayOfWeek (1..7) -> ordered list of Daily Routine IDs`).
     * Preserves existing entry UUIDs where slots match to minimize sync churn, and soft-deletes
     * removed slots so deletions propagate via Firestore LWW tombstones.
     */
    suspend fun replaceCycleSchedule(
        cycleId: Long,
        scheduleByDay: Map<Int, List<Long>>,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        withDatabaseTransaction {
            val existing = cycleScheduleDao.getActiveForCycleOnce(cycleId)
            val remainingExisting = existing.toMutableList()
            val toUpsert = mutableListOf<com.fractanomics.crosstraining.data.model.CycleScheduleEntry>()

            for (day in 1..7) {
                val desiredRoutineIds = scheduleByDay[day].orEmpty()
                desiredRoutineIds.forEachIndexed { position, routineId ->
                    val exactMatchIdx = remainingExisting.indexOfFirst {
                        it.dayOfWeek == day && it.position == position && it.routineId == routineId
                    }
                    if (exactMatchIdx >= 0) {
                        remainingExisting.removeAt(exactMatchIdx)
                    } else {
                        val sameDayRoutineIdx = remainingExisting.indexOfFirst {
                            it.dayOfWeek == day && it.routineId == routineId
                        }
                        if (sameDayRoutineIdx >= 0) {
                            val reused = remainingExisting.removeAt(sameDayRoutineIdx)
                            toUpsert += reused.copy(position = position, updatedAtMillis = nowMillis, deletedAtMillis = null)
                        } else {
                            toUpsert += com.fractanomics.crosstraining.data.model.CycleScheduleEntry(
                                cycleId = cycleId,
                                dayOfWeek = day,
                                position = position,
                                routineId = routineId,
                                updatedAtMillis = nowMillis,
                                deletedAtMillis = null
                            )
                        }
                    }
                }
            }

            if (toUpsert.isNotEmpty()) {
                cycleScheduleDao.upsertAll(toUpsert)
            }
            remainingExisting.forEach { removed ->
                cycleScheduleDao.markDeleted(removed.id, nowMillis, nowMillis)
            }
        }
    }

    // --- Cloud Sync Getters ---------------------------------------------------
    suspend fun getAllExercisesOnce(): List<Exercise> = exerciseDao.getAllOnce()
    suspend fun getAllRoutinesWithBlocksOnce(): List<RoutineWithBlocks> = routineDao.getAllWithBlocksOnce()
    suspend fun getAllSessionsWithBlocksOnce(): List<SessionWithBlocks> =
        sessionDao.getAllSessionsOnce().mapNotNull { s -> sessionDao.getByIdOnce(s.id) }

    /**
     * One-time migration rewriting daily-routine wave timer schedules that match the legacy
     * 4×210s default (`[dr_timer=wave:...]` and `[dr_alts]` `tm` arrays) to the corrected
     * 3-per-step default. Updates only changed blocks inside a single transaction.
     */
    suspend fun migrateLegacyWaveTimerDefaultV1(): Int = withDatabaseTransaction {
        val changedBlocks = routineDao.getAllWithBlocksOnce()
            .asSequence()
            .filter { DailyRoutineCodec.isDailyRoutine(it) }
            .flatMap { it.blocks.asSequence() }
            .mapNotNull { block ->
                val migratedNotes = DailyRoutineCodec.migrateLegacyWaveDefaultInNotes(block.notes)
                    ?: return@mapNotNull null
                block.copy(notes = migratedNotes)
            }
            .toList()
        if (changedBlocks.isNotEmpty()) {
            routineDao.insertBlocks(changedBlocks)
        }
        changedBlocks.size
    }

    // --- Backup / restore -----------------------------------------------------
    /** Read the whole database into an in-memory snapshot. */
    suspend fun exportSnapshot(): BackupData = BackupData(
        cycles = cycleDao.getAllOnce(),
        exercises = exerciseDao.getAllOnce(),
        routines = routineDao.getAllOnce(),
        routineBlocks = routineDao.getAllWithBlocksOnce().flatMap { it.blocks },
        sessions = sessionDao.getAllSessionsOnce(),
        blocks = blockDao.getAllBlocksOnce(),
        sets = blockDao.getAllSetsOnce(),
        repMaxes = repMaxDao.getAllOnce(),
        weightEntries = weightDao.getAllEntriesIncludingTombstones(),
        isometricLogs = isometricLogDao.getAllIncludingTombstones(),
        cycleScheduleEntries = cycleScheduleDao.getAllIncludingTombstones()
    )

    /**
     * Replace all data with [data]. Tables are cleared first, then rows are
     * inserted in foreign-key order (exercises/cycles → routines → routineBlocks →
     * sessions → blocks → sets → rep-maxes → weight-entries → isometric-logs → cycle-schedule-entries)
     * so relationships restore intact.
     */
    suspend fun importSnapshot(data: BackupData) {
        withDatabaseTransaction {
            // Clear children before parents to respect foreign keys, and clear weight entries / isometric logs / schedules.
            cycleScheduleDao.deleteAll()
            isometricLogDao.deleteAll()
            weightDao.deleteAll()
            repMaxDao.deleteAll()
            blockDao.deleteAllSets()
            blockDao.deleteAllBlocks()
            sessionDao.deleteAllSessions()
            routineDao.deleteAll()
            cycleDao.deleteAll()
            exerciseDao.deleteAll()
            // Insert parents before children.
            exerciseDao.insertAllReplace(data.exercises)
            cycleDao.insertAll(data.cycles)
            routineDao.insertAll(data.routines)
            if (data.routineBlocks.isNotEmpty()) {
                routineDao.insertBlocks(data.routineBlocks)
            }
            val validRoutineIds = data.routines.map { it.id }.toSet()
            val sanitizedSessions = data.sessions.map { s ->
                if (s.dailyRoutineId != null && s.dailyRoutineId !in validRoutineIds) {
                    s.copy(dailyRoutineId = null)
                } else s
            }
            val sanitizedBlocks = data.blocks.map { b ->
                val validDr = if (b.dailyRoutineId != null && b.dailyRoutineId !in validRoutineIds) null else b.dailyRoutineId
                val validR = if (b.routineId != null && b.routineId !in validRoutineIds) null else b.routineId
                if (validDr != b.dailyRoutineId || validR != b.routineId) {
                    b.copy(dailyRoutineId = validDr, routineId = validR)
                } else b
            }
            sessionDao.insertSessions(sanitizedSessions)
            blockDao.insertBlocks(sanitizedBlocks)
            blockDao.insertSets(data.sets)
            repMaxDao.insertAll(data.repMaxes)
            weightDao.upsertAll(data.weightEntries)
            if (data.isometricLogs.isNotEmpty()) {
                isometricLogDao.upsertAll(data.isometricLogs)
            }
            if (data.cycleScheduleEntries.isNotEmpty()) {
                cycleScheduleDao.upsertAll(data.cycleScheduleEntries)
            }
        }
    }

    suspend fun reseedDefaults(force: Boolean = true) {
        SeedData.populate(exerciseDao, routineDao, cycleDao, cycleGoalDao, force)
    }

    // --- Voice Ingestion & Atomic Persistence ---------------------------------

    /**
     * Parses spoken or dictated workout text into structured [VoiceParseResult]
     * using [FitnessSpeechLexicon] for phonetic normalization, [AiCoreManager] for structured extraction,
     * and [ExerciseEntityGrounder] for detecting ambiguous movements against [ExerciseDao].
     */
    suspend fun parseVoiceInput(
        voiceText: String,
        customAiManager: AiCoreManager? = null
    ): VoiceParseResult = withContext(Dispatchers.IO) {
        val trimmed = voiceText.trim()
        if (trimmed.isBlank()) {
            return@withContext VoiceParseResult(transcript = "", blocks = emptyList())
        }

        val sanitizedText = lexicon.correct(trimmed)
        val activeAi = customAiManager ?: aiCoreManager

        val parseResult = activeAi.parseWorkoutText(sanitizedText)
        val validAiBlocks = parseResult.blocks.filter { it.name.isNotBlank() }
        val blocks = if (validAiBlocks.isNotEmpty()) {
            validAiBlocks
        } else {
            fallbackParseVoiceText(sanitizedText)
        }

        val allExercises = exerciseDao.getAllOnce()
        val ambiguousMap = mutableMapOf<Int, List<Exercise>>()

        blocks.forEachIndexed { index, block ->
            if (block.name.isNotBlank()) {
                val matches = grounder.resolveExerciseWithConfidence(block.name, allExercises)
                if (matches.size > 1 && matches.first().confidence < 1.0) {
                    ambiguousMap[index] = matches.map { it.exercise }
                }
            }
        }

        VoiceParseResult(
            transcript = sanitizedText,
            blocks = blocks,
            ambiguousExercises = ambiguousMap
        )
    }

    /**
     * Atomically creates and persists a complete workout session with its [SessionBlock]s
     * and [BlockSet]s from spoken text within [withDatabaseTransaction].
     *
     * @param voiceText Spoken or transcribed workout dictation.
     * @param sessionDate Training session date.
     * @param disambiguatedExercises User-resolved exercise mapping for ambiguous blocks.
     * @param parsedBlocks Optional pre-parsed blocks (e.g. from UI confirmation sheet).
     * @param cycleId Optional active cycle to link to.
     * @param customAiManager Optional AI manager override for testing.
     * @return The persisted [Session] entity.
     */
    suspend fun createSessionFromVoiceInput(
        voiceText: String,
        sessionDate: LocalDate = LocalDate.now(),
        disambiguatedExercises: Map<Int, Exercise> = emptyMap(),
        parsedBlocks: List<ParsedBlock>? = null,
        cycleId: Long? = null,
        customAiManager: AiCoreManager? = null
    ): Session = withContext(Dispatchers.IO) {
        val trimmed = voiceText.trim()
        require(trimmed.isNotBlank()) { "Voice input text cannot be blank" }

        val sanitizedText = lexicon.correct(trimmed)
        val activeAi = customAiManager ?: aiCoreManager

        val blocksToPersist = if (!parsedBlocks.isNullOrEmpty()) {
            parsedBlocks
        } else {
            val parseResult = activeAi.parseWorkoutText(sanitizedText)
            val validAiBlocks = parseResult.blocks.filter { it.name.isNotBlank() }
            if (validAiBlocks.isNotEmpty()) {
                validAiBlocks
            } else {
                fallbackParseVoiceText(sanitizedText)
            }
        }

        require(blocksToPersist.isNotEmpty()) {
            "Could not parse any workout blocks from voice input: \"$voiceText\""
        }

        withDatabaseTransaction {
            val resolvedCycleId = cycleId
                ?: cycleDao.getAllOnce().find { it.isActive }?.id
                ?: cycleDao.getAllOnce().firstOrNull()?.id
                ?: saveCycle(Cycle(name = "General Training", startDate = sessionDate, isActive = true))

            val sessionTitle = deriveSessionTitle(blocksToPersist, sanitizedText)
            val session = Session(
                id = 0,
                cycleId = resolvedCycleId,
                date = sessionDate,
                title = sessionTitle,
                notes = sanitizedText
            )
            val sessionId = sessionDao.insertSession(session)

            blocksToPersist.forEachIndexed { blockIndex, block ->
                val resolvedExercise = disambiguatedExercises[blockIndex]
                    ?: resolveExerciseForBlock(block)

                val blockName = if (disambiguatedExercises.containsKey(blockIndex)) {
                    disambiguatedExercises[blockIndex]!!.name
                } else if (block.name.isNotBlank()) {
                    block.name
                } else {
                    resolvedExercise?.name ?: "Block ${blockIndex + 1}"
                }
                val sessionBlock = SessionBlock(
                    id = 0,
                    sessionId = sessionId,
                    position = blockIndex,
                    name = blockName,
                    kind = block.kind,
                    format = block.format,
                    scheme = block.repScheme,
                    mainExerciseId = resolvedExercise?.id,
                    description = block.description,
                    notes = if (block.rpe != null) "RPE ${block.rpe}" else ""
                )
                val blockId = blockDao.insertBlock(sessionBlock)

                if (block.sets.isNotEmpty()) {
                    val sets = block.sets.mapIndexed { setIndex, set ->
                        BlockSet(
                            id = 0,
                            blockId = blockId,
                            position = setIndex,
                            reps = set.reps,
                            weight = set.weight,
                            metricValue = set.metricValue,
                            isWarmup = set.isWarmup,
                            notes = if (set.rpe != null) "RPE ${set.rpe}" else ""
                        )
                    }
                    blockDao.insertSets(sets)
                } else {
                    val defaultSet = BlockSet(
                        id = 0,
                        blockId = blockId,
                        position = 0,
                        reps = 1,
                        weight = null,
                        isWarmup = false
                    )
                    blockDao.insertSets(listOf(defaultSet))
                }
            }

            session.copy(id = sessionId)
        }
    }

    /**
     * Atomically parses and appends a single completed [BlockSet] to the active session block
     * from voice input during a live workout session.
     *
     * @param sessionId The active workout session ID.
     * @param voiceText Spoken set text (e.g. "Logged 5 back squats at 120 kg, RPE 8").
     * @param customAiManager Optional AI manager override for testing.
     * @return The persisted [BlockSet] with its generated ID.
     */
    suspend fun appendBlockSetFromVoice(
        sessionId: Long,
        voiceText: String,
        customAiManager: AiCoreManager? = null
    ): BlockSet = withContext(Dispatchers.IO) {
        val trimmed = voiceText.trim()
        require(trimmed.isNotBlank()) { "Voice input text cannot be blank" }

        val sanitizedText = lexicon.correct(trimmed)
        val activeAi = customAiManager ?: aiCoreManager

        withDatabaseTransaction {
            val sessionWithBlocks = sessionDao.getByIdOnce(sessionId)
                ?: throw IllegalArgumentException("Session not found with id: $sessionId")

            val parsedLiveSet = parseLiveVoiceSet(sanitizedText, activeAi)

            val existingBlocks = sessionWithBlocks.blocks.map { it.block }
            val targetBlock = resolveTargetBlockForSet(sessionId, existingBlocks, parsedLiveSet)

            val existingSets = blockDao.getSetsForBlockOnce(targetBlock.id)
            val nextPosition = existingSets.size

            val set = BlockSet(
                id = 0,
                blockId = targetBlock.id,
                position = nextPosition,
                reps = parsedLiveSet.reps,
                weight = parsedLiveSet.weight,
                metricValue = parsedLiveSet.metricValue,
                isWarmup = parsedLiveSet.isWarmup,
                isFailed = parsedLiveSet.isFailed,
                notes = parsedLiveSet.notes
            )

            val insertedId = blockDao.insertSet(set)
            set.copy(id = insertedId)
        }
    }

    private suspend fun resolveExerciseForBlock(block: ParsedBlock): Exercise? {
        if (block.name.isBlank()) return null
        val candidates = grounder.resolveExerciseWithConfidence(block.name, exerciseDao)
        return if (candidates.isNotEmpty()) {
            candidates.first().exercise
        } else {
            getOrCreateExercise(block.name)
        }
    }

    private fun deriveSessionTitle(blocks: List<ParsedBlock>, rawText: String): String {
        return when {
            blocks.size == 1 -> {
                val b = blocks.first()
                if (b.format.isNotBlank()) "${b.name} (${b.format})" else b.name
            }
            blocks.size in 2..3 -> {
                blocks.joinToString(" + ") { it.name.ifBlank { "Workout" } }
            }
            else -> "Voice Workout (${blocks.size} blocks)"
        }
    }

    private suspend fun resolveTargetBlockForSet(
        sessionId: Long,
        existingBlocks: List<SessionBlock>,
        liveSet: ParsedLiveSet
    ): SessionBlock {
        if (!liveSet.exerciseName.isNullOrBlank()) {
            val grounded = grounder.resolveBestMatch(liveSet.exerciseName, exerciseDao)
            val match = existingBlocks.find { b ->
                (grounded != null && b.mainExerciseId == grounded.id) ||
                b.name.equals(liveSet.exerciseName, ignoreCase = true) ||
                (grounded != null && b.name.equals(grounded.name, ignoreCase = true))
            }
            if (match != null) return match

            val exercise = grounded ?: getOrCreateExercise(liveSet.exerciseName)
            val newBlock = SessionBlock(
                id = 0,
                sessionId = sessionId,
                position = existingBlocks.size,
                name = exercise.name,
                kind = BlockKind.STRENGTH,
                mainExerciseId = exercise.id
            )
            val newBlockId = blockDao.insertBlock(newBlock)
            return newBlock.copy(id = newBlockId)
        }

        if (existingBlocks.isNotEmpty()) {
            return existingBlocks.last()
        }

        val initialBlock = SessionBlock(
            id = 0,
            sessionId = sessionId,
            position = 0,
            name = "Workout Block",
            kind = BlockKind.STRENGTH
        )
        val newBlockId = blockDao.insertBlock(initialBlock)
        return initialBlock.copy(id = newBlockId)
    }

    private data class ParsedLiveSet(
        val exerciseName: String? = null,
        val reps: Int = 1,
        val weight: Double? = null,
        val metricValue: Double? = null,
        val isWarmup: Boolean = false,
        val isFailed: Boolean = false,
        val notes: String = ""
    )

    private suspend fun parseLiveVoiceSet(text: String, aiManager: AiCoreManager): ParsedLiveSet {
        if (aiManager.client.isAvailable()) {
            val parseResult = aiManager.parseWorkoutText(text)
            if (parseResult.blocks.isNotEmpty()) {
                val block = parseResult.blocks.first()
                val set = block.sets.firstOrNull()
                val rpeStr = if (set?.rpe != null) "RPE ${set.rpe}" else if (block.rpe != null) "RPE ${block.rpe}" else ""
                return ParsedLiveSet(
                    exerciseName = block.name.takeIf { it.isNotBlank() && !it.equals("Workout Block", ignoreCase = true) },
                    reps = set?.reps ?: 1,
                    weight = set?.weight,
                    metricValue = set?.metricValue,
                    isWarmup = set?.isWarmup ?: false,
                    isFailed = false,
                    notes = rpeStr
                )
            }
        }

        val rpeRegex = Regex("""(?i)\b(?:rpe|r\s*pay)\s*(\d+(?:\.\d+)?)\b""")
        val rpeMatch = rpeRegex.find(text)
        val rpeNote = if (rpeMatch != null) "RPE ${rpeMatch.groupValues[1]}" else ""

        val isWarmup = text.contains("warmup", ignoreCase = true) || text.contains("warm up", ignoreCase = true)
        val isFailed = text.contains("fail", ignoreCase = true) || text.contains("missed", ignoreCase = true)

        val weightRegex = Regex("""(?i)(?:at|@)?\s*(\d+(?:\.\d+)?)\s*(?:kg|lbs|kilos|k)\b""")
        val weight = weightRegex.find(text)?.groupValues?.get(1)?.toDoubleOrNull()

        val repsWithUnitRegex = Regex("""(?i)\b(\d+)\s*(?:reps?|rep)\b""")
        val repsWithPrefixRegex = Regex("""(?i)(?:\blogged\s+)?(\d+)\s+(?:reps?\s+)?([a-zA-Z\s]+?)\s+(?:at|@)""")
        val repsBeforeAtRegex = Regex("""(?i)\b(\d+)\s*(?:at|@)""")

        val repsMatch = repsWithUnitRegex.find(text)
            ?: repsWithPrefixRegex.find(text)
            ?: repsBeforeAtRegex.find(text)

        val reps = repsMatch?.groupValues?.get(1)?.toIntOrNull() ?: 1

        var exerciseName: String? = null
        val exMatch = repsWithPrefixRegex.find(text)
        if (exMatch != null) {
            val ex = exMatch.groupValues[2].trim()
            if (ex.isNotBlank() && !ex.equals("reps", ignoreCase = true)) {
                exerciseName = ex
            }
        } else {
            val candidates = grounder.resolveExercise(text, exerciseDao)
            if (candidates.isNotEmpty()) {
                exerciseName = candidates.first().name
            }
        }

        return ParsedLiveSet(
            exerciseName = exerciseName,
            reps = reps,
            weight = weight,
            isWarmup = isWarmup,
            isFailed = isFailed,
            notes = rpeNote
        )
    }

    private fun fallbackParseVoiceText(sanitizedText: String): List<ParsedBlock> {
        val complexRegex = Regex("""(?i)(?:(\d+)\s+)?([a-zA-Z\s]+?)\s+\+\s+(?:(\d+)\s+)?([a-zA-Z\s]+?)(?:\s+at\s+(\d+(?:\.\d+)?)\s*(?:kg|lbs|kilos)?)?(?:,\s*(\d+)\s*sets)?(?:\s+on\s+a\s+(\d+)\s*min(?:ute)?\s*timer)?""")
        val complexMatch = complexRegex.find(sanitizedText)
        if (complexMatch != null) {
            val mov1 = complexMatch.groupValues[2].trim()
            val mov2 = complexMatch.groupValues[4].trim()
            val weight = complexMatch.groupValues[5].toDoubleOrNull()
            val numSets = complexMatch.groupValues[6].toIntOrNull() ?: 1
            val timerMins = complexMatch.groupValues[7].toIntOrNull()
            val formatStr = if (timerMins != null) "E${timerMins}MOM" else ""

            val sets = List(numSets) {
                ParsedBlockSet(reps = 1, weight = weight)
            }

            return listOf(
                ParsedBlock(
                    name = "$mov1 + $mov2",
                    kind = BlockKind.STRENGTH,
                    format = formatStr,
                    repScheme = "${numSets}x1",
                    sets = sets,
                    movements = listOf(mov1, mov2),
                    description = sanitizedText
                )
            )
        }

        val emomAmrapRegex = Regex("""(?i)\b(EMOM|AMRAP|E\d+MOM)\s*(\d+)?\s*(?:of\s+)?(?:(\d+)\s+)?([a-zA-Z\s]+)""")
        val eaMatch = emomAmrapRegex.find(sanitizedText)
        if (eaMatch != null) {
            val formatType = eaMatch.groupValues[1].uppercase()
            val duration = eaMatch.groupValues[2].trim()
            val reps = eaMatch.groupValues[3].toIntOrNull() ?: 1
            val exName = eaMatch.groupValues[4].trim()
            val fullFormat = if (duration.isNotBlank()) "$formatType $duration" else formatType

            return listOf(
                ParsedBlock(
                    name = exName.ifBlank { "Metcon" },
                    kind = BlockKind.METCON,
                    format = fullFormat,
                    repScheme = "${reps} reps",
                    sets = listOf(ParsedBlockSet(reps = reps)),
                    description = sanitizedText
                )
            )
        }

        val setsxRepsRegex = Regex("""(?i)(?:(\d+)\s*sets?\s*(?:of\s*)?(\d+)|(?:(\d+)\s*[xX*]\s*(\d+)))\s+(.+?)(?:\s+(?:at|@)\s+(\d+(?:\.\d+)?)\s*(?:kg|lbs|kilos)?|$|\s*$)""")
        val srMatch = setsxRepsRegex.find(sanitizedText)
        if (srMatch != null) {
            val numSets = srMatch.groupValues[1].toIntOrNull() ?: srMatch.groupValues[3].toIntOrNull() ?: 1
            val numReps = srMatch.groupValues[2].toIntOrNull() ?: srMatch.groupValues[4].toIntOrNull() ?: 1
            val exName = srMatch.groupValues[5].trim()
            val weight = srMatch.groupValues[6].toDoubleOrNull()

            val sets = List(numSets) {
                ParsedBlockSet(reps = numReps, weight = weight)
            }

            return listOf(
                ParsedBlock(
                    name = exName,
                    kind = BlockKind.STRENGTH,
                    repScheme = "${numSets}x${numReps}",
                    sets = sets,
                    description = sanitizedText
                )
            )
        }

        return listOf(
            ParsedBlock(
                name = sanitizedText.take(40),
                kind = BlockKind.STRENGTH,
                sets = listOf(ParsedBlockSet(reps = 1)),
                description = sanitizedText
            )
        )
    }

    /**
     * Atomically persists a resolved workout journey:
     * 1. Pre-filters and inserts approved missing exercises into SQLite with in-transaction deduplication.
     * 2. If [saveAsRoutine] is true, creates/updates a [Routine] template with section-attributed [RoutineBlock]s.
     * 3. If [logAsSession] is true, creates a [Session] with section-attributed [SessionBlock]s and [BlockSet]s.
     *    For complexes, the [SessionBlock.mainExerciseId] points to the composite Exercise and
     *    component exercise IDs are serialized into [SessionBlock.exerciseIdsCsv].
     *
     * Everything executes strictly inside [withDatabaseTransaction]. Any failure triggers a complete rollback.
     */
    suspend fun persistWorkoutJourney(
        document: com.fractanomics.crosstraining.util.ParsedWorkoutDocument,
        resolutionResult: com.fractanomics.crosstraining.data.ai.WorkoutEntityResolutionResult,
        sessionDate: LocalDate = LocalDate.now(),
        cycleId: Long? = null,
        saveAsRoutine: Boolean = true,
        logAsSession: Boolean = true,
        customRoutineTitle: String? = null,
        customSessionTitle: String? = null
    ): Pair<Routine?, Session?> = withContext(Dispatchers.IO) {
        require(resolutionResult.blockResolutions.isNotEmpty()) { "Cannot persist workout journey with zero blocks" }

        withDatabaseTransaction {
            // Collect all movement names actively referenced by remaining blockResolutions
            val referencedMovementNames = mutableSetOf<String>()
            for (res in resolutionResult.blockResolutions) {
                referencedMovementNames.add(res.mainExercise.name.trim().lowercase())
                res.block.movements.forEach { referencedMovementNames.add(it.trim().lowercase()) }
                res.componentExercises.forEach { referencedMovementNames.add(it.name.trim().lowercase()) }
            }

            // 1. Insert deduplicated missing exercises that are actively referenced
            val existingInDb = exerciseDao.getAllOnce().associateBy { it.name.trim().lowercase() }.toMutableMap()
            val insertedExercises = mutableMapOf<String, Exercise>()

            // Deduplicate proposed exercises by normalized name and filter to referenced only
            val distinctMissing = resolutionResult.missingExercises
                .distinctBy { it.name.trim().lowercase() }
                .filter { referencedMovementNames.contains(it.name.trim().lowercase()) }

            for (missingEx in distinctMissing) {
                val key = missingEx.name.trim().lowercase()
                val existing = existingInDb[key]
                if (existing != null) {
                    insertedExercises[missingEx.name.trim()] = existing
                } else {
                    val id = exerciseDao.insert(missingEx.copy(id = 0))
                    val inserted = exerciseDao.byId(id) ?: exerciseDao.byName(missingEx.name.trim())
                        ?: missingEx.copy(id = id)
                    existingInDb[key] = inserted
                    insertedExercises[missingEx.name.trim()] = inserted
                }
            }

            // Function to resolve effective Exercise entity with database ID
            suspend fun getPersistedExercise(name: String): Exercise {
                val trimmed = name.trim()
                val lower = trimmed.lowercase()
                return existingInDb[lower]
                    ?: insertedExercises[trimmed]
                    ?: resolutionResult.matchedExisting[trimmed]
                    ?: exerciseDao.byName(trimmed)
                    ?: getOrCreateExercise(trimmed)
            }

            // 2. Save Routine template if requested
            var persistedRoutine: Routine? = null
            if (saveAsRoutine) {
                val routineTitle = (customRoutineTitle?.takeIf { it.isNotBlank() }
                    ?: document.routineTitle.takeIf { it.isNotBlank() }
                    ?: "Workout Routine").trim()

                val firstBlockExercise = resolutionResult.blockResolutions.firstOrNull()?.let {
                    getPersistedExercise(it.mainExercise.name)
                }

                val targetRoutine = Routine(
                    id = 0,
                    name = routineTitle,
                    mainExerciseId = firstBlockExercise?.id,
                    description = document.sections.joinToString(" • ")
                )

                val routineBlocks = resolutionResult.blockResolutions.mapIndexed { idx, res ->
                    val mainEx = getPersistedExercise(res.mainExercise.name)
                    val componentIdsCsv = if (res.componentExercises.isNotEmpty()) {
                        res.componentExercises.map { getPersistedExercise(it.name).id }.joinToString(",")
                    } else {
                        mainEx.id.toString()
                    }

                    RoutineBlock(
                        id = 0,
                        routineId = 0,
                        position = idx,
                        name = res.block.name,
                        kind = res.block.kind,
                        format = res.block.format,
                        setsCount = if (res.block.sets.isNotEmpty()) res.block.sets.size else 1,
                        targetRepsScheme = res.block.scheme,
                        exerciseIdsCsv = componentIdsCsv,
                        notes = res.block.rawText,
                        section = res.block.section,
                        subBlock = res.block.subBlock
                    )
                }

                val savedRoutineId = saveRoutineWithBlocks(targetRoutine, routineBlocks)
                persistedRoutine = targetRoutine.copy(id = savedRoutineId)
            }

            // 3. Save Session if requested
            var persistedSession: Session? = null
            if (logAsSession) {
                val resolvedCycleId = cycleId
                    ?: cycleDao.getAllOnce().find { it.isActive }?.id
                    ?: cycleDao.getAllOnce().firstOrNull()?.id
                    ?: saveCycle(Cycle(name = "General Training", startDate = sessionDate, isActive = true))

                val sessionTitle = (customSessionTitle?.takeIf { it.isNotBlank() }
                    ?: document.routineTitle.takeIf { it.isNotBlank() }
                    ?: if (document.sections.isNotEmpty()) document.sections.joinToString(" & ") else "Workout Session").trim()

                val session = Session(
                    id = 0,
                    cycleId = resolvedCycleId,
                    date = sessionDate,
                    title = sessionTitle,
                    notes = document.rawText
                )
                val sessionId = sessionDao.insertSession(session)

                val blockInserts = resolutionResult.blockResolutions.mapIndexed { blockIndex, res ->
                    val mainEx = getPersistedExercise(res.mainExercise.name)
                    val isComplex = res.block.kind == BlockKind.COMPLEX || res.componentExercises.isNotEmpty()

                    val componentIdsCsv = if (res.componentExercises.isNotEmpty()) {
                        res.componentExercises.map { getPersistedExercise(it.name).id }.joinToString(",")
                    } else if (isComplex) {
                        mainEx.id.toString()
                    } else {
                        ""
                    }

                    val sessionBlock = SessionBlock(
                        id = 0,
                        sessionId = sessionId,
                        position = blockIndex,
                        name = res.block.name,
                        kind = res.block.kind,
                        format = res.block.format,
                        scheme = res.block.scheme,
                        mainExerciseId = mainEx.id,
                        routineId = persistedRoutine?.id,
                        description = res.block.rawText,
                        section = res.block.section,
                        exerciseIdsCsv = componentIdsCsv,
                        subBlock = res.block.subBlock
                    )

                    val blockSets = if (res.block.sets.isNotEmpty()) {
                        res.block.sets.mapIndexed { setIndex, s ->
                            BlockSet(
                                id = 0,
                                blockId = 0,
                                position = setIndex,
                                reps = s.reps,
                                weight = s.weight,
                                metricValue = s.metricValue,
                                isWarmup = s.isWarmup,
                                isFailed = s.isFailed,
                                notes = s.notes
                            )
                        }
                    } else {
                        listOf(
                            BlockSet(
                                id = 0,
                                blockId = 0,
                                position = 0,
                                reps = res.block.targetReps ?: 1,
                                weight = null,
                                metricValue = null
                            )
                        )
                    }

                    BlockInsert(
                        block = sessionBlock,
                        sets = blockSets
                    )
                }

                blockInserts.forEachIndexed { bIdx, bi ->
                    val blockId = blockDao.insertBlock(
                        bi.block.copy(id = 0, sessionId = sessionId, position = bIdx)
                    )
                    if (bi.sets.isNotEmpty()) {
                        blockDao.insertSets(
                            bi.sets.mapIndexed { sIdx, bs ->
                                bs.copy(id = 0, blockId = blockId, position = sIdx)
                            }
                        )
                    }
                }

                persistedSession = session.copy(id = sessionId)
            }

            Pair(persistedRoutine, persistedSession)
        }
    }

    /**
     * Idempotent, parent-bounded backfill that upgrades legacy Monday functional fitness routines
     * and sessions from unassigned subBlock ("") to standardized subBlock tags and normalized section headers.
     *
     * Rules adhere to Scenarios 3, 5, and 8:
     * - Bounded to parent routines/sessions matching Monday program names/titles.
     * - Only modifies blocks where subBlock is blank ("") to protect user customizations.
     * - Matches section names case-insensitively using composite patterns (%Strengh%, %Strength%, %Accessories%).
     * - Normalizes section names to "Strength & Power" and "Accessories".
     */
    suspend fun reconcileLegacyWorkoutSubBlocks(): Unit = withContext(Dispatchers.IO) {
        withDatabaseTransaction {
            // 1. Reconcile matching Monday routines
            val allRoutines = routineDao.getAllWithBlocksOnce()
            for (rWithBlocks in allRoutines) {
                val rName = rWithBlocks.routine.name.trim()
                val isMondayRoutine = rName.startsWith("Monday", ignoreCase = true) ||
                        rName.contains("Mondays", ignoreCase = true)
                if (!isMondayRoutine) continue

                var routineChanged = false
                val updatedBlocks = rWithBlocks.blocks.map { b ->
                    if (b.subBlock.isNotBlank()) {
                        b
                    } else {
                        val secLower = b.section.trim().lowercase()
                        val isStrengthSection = secLower.contains("strengh") || secLower.contains("strength")
                        val isAccessorySection = secLower.contains("accessories") || secLower.contains("accessory")

                        val (targetSec, targetSub) = when {
                            isStrengthSection && b.name.equals("Clean + Hang Clean + Front Squat + Push to OverHead", ignoreCase = true) ->
                                Pair("Strength & Power", "E3MOM Complex")
                            isStrengthSection && b.name.equals("Front Squats", ignoreCase = true) ->
                                Pair("Strength & Power", "E3MOM Front Squats")
                            isAccessorySection && (b.name.equals("Romanian Deadlift", ignoreCase = true) ||
                                    b.name.equals("Pullups", ignoreCase = true) ||
                                    b.name.equals("DB Twist Curl", ignoreCase = true)) ->
                                Pair("Accessories", "E3MOM Trisets")
                            isAccessorySection && (b.name.equals("Barbell Calves Raises", ignoreCase = true) ||
                                    b.name.equals("Banded Reverse Flys", ignoreCase = true) ||
                                    b.name.equals("SkiErg", ignoreCase = true)) ->
                                Pair("Accessories", "E2,5MOM Trisets")
                            else -> Pair(b.section, b.subBlock)
                        }

                        if (targetSec != b.section || targetSub != b.subBlock) {
                            routineChanged = true
                            b.copy(section = targetSec, subBlock = targetSub)
                        } else {
                            b
                        }
                    }
                }

                if (routineChanged) {
                    routineDao.deleteBlocksForRoutine(rWithBlocks.routine.id)
                    routineDao.insertBlocks(updatedBlocks)
                }
            }

            // 2. Reconcile matching Monday sessions
            val allSessions = sessionDao.getAllSessionsOnce()
            for (s in allSessions) {
                val sTitle = s.title.trim()
                val isMondaySession = sTitle.startsWith("Monday", ignoreCase = true) ||
                        sTitle.contains("Mondays", ignoreCase = true)
                if (!isMondaySession) continue

                val sWithBlocks = sessionDao.getByIdOnce(s.id) ?: continue
                var sessionChanged = false
                val blockInserts = sWithBlocks.blocks.map { bWithSets ->
                    val b = bWithSets.block
                    val sets = bWithSets.sets
                    if (b.subBlock.isNotBlank()) {
                        BlockInsert(block = b, sets = sets)
                    } else {
                        val secLower = b.section.trim().lowercase()
                        val isStrengthSection = secLower.contains("strengh") || secLower.contains("strength")
                        val isAccessorySection = secLower.contains("accessories") || secLower.contains("accessory")

                        val (targetSec, targetSub) = when {
                            isStrengthSection && b.name.equals("Clean + Hang Clean + Front Squat + Push to OverHead", ignoreCase = true) ->
                                Pair("Strength & Power", "E3MOM Complex")
                            isStrengthSection && b.name.equals("Front Squats", ignoreCase = true) ->
                                Pair("Strength & Power", "E3MOM Front Squats")
                            isAccessorySection && (b.name.equals("Romanian Deadlift", ignoreCase = true) ||
                                    b.name.equals("Pullups", ignoreCase = true) ||
                                    b.name.equals("DB Twist Curl", ignoreCase = true)) ->
                                Pair("Accessories", "E3MOM Trisets")
                            isAccessorySection && (b.name.equals("Barbell Calves Raises", ignoreCase = true) ||
                                    b.name.equals("Banded Reverse Flys", ignoreCase = true) ||
                                    b.name.equals("SkiErg", ignoreCase = true)) ->
                                Pair("Accessories", "E2,5MOM Trisets")
                            else -> Pair(b.section, b.subBlock)
                        }

                        if (targetSec != b.section || targetSub != b.subBlock) {
                            sessionChanged = true
                            BlockInsert(
                                block = b.copy(section = targetSec, subBlock = targetSub),
                                sets = sets
                            )
                        } else {
                            BlockInsert(block = b, sets = sets)
                        }
                    }
                }

                if (sessionChanged) {
                    updateSession(s, blockInserts)
                }
            }
        }
    }
}
