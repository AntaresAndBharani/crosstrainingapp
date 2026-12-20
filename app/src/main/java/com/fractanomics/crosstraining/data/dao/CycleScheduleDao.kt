package com.fractanomics.crosstraining.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.fractanomics.crosstraining.data.model.CycleScheduleEntry
import kotlinx.coroutines.flow.Flow

@Dao
interface CycleScheduleDao {

    @Upsert
    suspend fun upsert(entry: CycleScheduleEntry)

    @Upsert
    suspend fun upsertAll(entries: List<CycleScheduleEntry>)

    @Query("SELECT * FROM cycle_schedule_entries WHERE deletedAtMillis IS NULL ORDER BY cycleId ASC, dayOfWeek ASC, position ASC")
    fun observeAllActive(): Flow<List<CycleScheduleEntry>>

    @Query("SELECT * FROM cycle_schedule_entries WHERE cycleId = :cycleId AND deletedAtMillis IS NULL ORDER BY dayOfWeek ASC, position ASC")
    suspend fun getActiveForCycleOnce(cycleId: Long): List<CycleScheduleEntry>

    @Query("SELECT * FROM cycle_schedule_entries WHERE deletedAtMillis IS NULL ORDER BY cycleId ASC, dayOfWeek ASC, position ASC")
    suspend fun getAllActiveOnce(): List<CycleScheduleEntry>

    @Query("SELECT * FROM cycle_schedule_entries ORDER BY cycleId ASC, dayOfWeek ASC, position ASC")
    suspend fun getAllIncludingTombstones(): List<CycleScheduleEntry>

    @Query("SELECT * FROM cycle_schedule_entries WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CycleScheduleEntry?

    @Query("UPDATE cycle_schedule_entries SET deletedAtMillis = :deletedAt, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun markDeleted(id: String, deletedAt: Long, updatedAt: Long = deletedAt)

    @Query("UPDATE cycle_schedule_entries SET deletedAtMillis = :deletedAt, updatedAtMillis = :updatedAt WHERE cycleId = :cycleId AND deletedAtMillis IS NULL")
    suspend fun markDeletedForCycle(cycleId: Long, deletedAt: Long, updatedAt: Long = deletedAt)

    @Query("UPDATE cycle_schedule_entries SET deletedAtMillis = :deletedAt, updatedAtMillis = :updatedAt WHERE routineId = :routineId AND deletedAtMillis IS NULL")
    suspend fun markDeletedForRoutine(routineId: Long, deletedAt: Long, updatedAt: Long = deletedAt)

    @Query("UPDATE cycle_schedule_entries SET routineId = :toId, updatedAtMillis = :updatedAt WHERE routineId IN (:fromIds)")
    suspend fun remapRoutineIds(fromIds: List<Long>, toId: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM cycle_schedule_entries WHERE deletedAtMillis IS NOT NULL AND deletedAtMillis < :cutoffMillis")
    suspend fun purgeOldTombstones(cutoffMillis: Long)

    @Query("DELETE FROM cycle_schedule_entries")
    suspend fun deleteAll()
}
