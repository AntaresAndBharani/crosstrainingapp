package com.fractanomics.crosstraining.data

import com.fractanomics.crosstraining.data.dao.IsometricLogDao
import com.fractanomics.crosstraining.data.model.IsometricLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory test double for [IsometricLogDao] shared across fake test AppDatabase classes. */
class FakeIsometricLogDao : IsometricLogDao {
    private val storage = MutableStateFlow<List<IsometricLog>>(emptyList())

    override suspend fun upsert(log: IsometricLog) {
        val current = storage.value.toMutableList()
        val idx = current.indexOfFirst { it.id == log.id }
        if (idx >= 0) current[idx] = log else current.add(log)
        storage.value = current
    }

    override suspend fun upsertAll(logs: List<IsometricLog>) {
        logs.forEach { upsert(it) }
    }

    override fun observeAllActive(): Flow<List<IsometricLog>> =
        storage.map { list ->
            list.filter { it.deletedAtMillis == null }.sortedByDescending { it.completedAtMillis }
        }

    override fun observeForExercise(exerciseId: Long): Flow<List<IsometricLog>> =
        storage.map { list ->
            list.filter { it.exerciseId == exerciseId && it.deletedAtMillis == null }
                .sortedByDescending { it.completedAtMillis }
        }

    override suspend fun getAllActiveOnce(): List<IsometricLog> =
        storage.value.filter { it.deletedAtMillis == null }.sortedByDescending { it.completedAtMillis }

    override suspend fun getAllIncludingTombstones(): List<IsometricLog> =
        storage.value.sortedByDescending { it.completedAtMillis }

    override suspend fun getById(id: String): IsometricLog? =
        storage.value.firstOrNull { it.id == id }

    override suspend fun markDeleted(id: String, deletedAt: Long, updatedAt: Long) {
        val current = storage.value.toMutableList()
        val idx = current.indexOfFirst { it.id == id }
        if (idx >= 0) {
            current[idx] = current[idx].copy(deletedAtMillis = deletedAt, updatedAtMillis = updatedAt)
            storage.value = current
        }
    }

    override suspend fun restore(id: String, updatedAt: Long) {
        val current = storage.value.toMutableList()
        val idx = current.indexOfFirst { it.id == id }
        if (idx >= 0) {
            current[idx] = current[idx].copy(deletedAtMillis = null, updatedAtMillis = updatedAt)
            storage.value = current
        }
    }

    override suspend fun remapExerciseIds(fromIds: List<Long>, toId: Long) {
        val from = fromIds.toSet()
        storage.value = storage.value.map { if (it.exerciseId in from) it.copy(exerciseId = toId) else it }
    }

    override suspend fun purgeOldTombstones(cutoffMillis: Long) {
        storage.value = storage.value.filterNot {
            it.deletedAtMillis != null && it.deletedAtMillis < cutoffMillis
        }
    }

    override suspend fun deleteAll() {
        storage.value = emptyList()
    }
}
