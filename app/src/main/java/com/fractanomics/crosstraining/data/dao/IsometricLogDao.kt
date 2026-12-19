package com.fractanomics.crosstraining.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.fractanomics.crosstraining.data.model.IsometricLog
import kotlinx.coroutines.flow.Flow

@Dao
interface IsometricLogDao {

    @Upsert
    suspend fun upsert(log: IsometricLog)

    @Upsert
    suspend fun upsertAll(logs: List<IsometricLog>)

    @Query("SELECT * FROM isometric_logs WHERE deletedAtMillis IS NULL ORDER BY completedAtMillis DESC")
    fun observeAllActive(): Flow<List<IsometricLog>>

    @Query("SELECT * FROM isometric_logs WHERE exerciseId = :exerciseId AND deletedAtMillis IS NULL ORDER BY completedAtMillis DESC")
    fun observeForExercise(exerciseId: Long): Flow<List<IsometricLog>>

    @Query("SELECT * FROM isometric_logs WHERE deletedAtMillis IS NULL ORDER BY completedAtMillis DESC")
    suspend fun getAllActiveOnce(): List<IsometricLog>

    @Query("SELECT * FROM isometric_logs ORDER BY completedAtMillis DESC")
    suspend fun getAllIncludingTombstones(): List<IsometricLog>

    @Query("SELECT * FROM isometric_logs WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): IsometricLog?

    @Query("UPDATE isometric_logs SET deletedAtMillis = :deletedAt, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun markDeleted(id: String, deletedAt: Long, updatedAt: Long = deletedAt)

    @Query("UPDATE isometric_logs SET deletedAtMillis = NULL, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun restore(id: String, updatedAt: Long)

    /** Re-points logs referencing any of [fromIds] to [toId] (used by duplicate-exercise cleanup). */
    @Query("UPDATE isometric_logs SET exerciseId = :toId WHERE exerciseId IN (:fromIds)")
    suspend fun remapExerciseIds(fromIds: List<Long>, toId: Long)

    @Query("DELETE FROM isometric_logs WHERE deletedAtMillis IS NOT NULL AND deletedAtMillis < :cutoffMillis")
    suspend fun purgeOldTombstones(cutoffMillis: Long)

    @Query("DELETE FROM isometric_logs")
    suspend fun deleteAll()
}
