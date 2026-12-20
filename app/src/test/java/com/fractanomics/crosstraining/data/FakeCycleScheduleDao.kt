package com.fractanomics.crosstraining.data

import com.fractanomics.crosstraining.data.dao.CycleScheduleDao
import com.fractanomics.crosstraining.data.model.CycleScheduleEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeCycleScheduleDao : CycleScheduleDao {
    private val storage = LinkedHashMap<String, CycleScheduleEntry>()
    private val flow = MutableStateFlow<List<CycleScheduleEntry>>(emptyList())

    private fun emit() {
        flow.value = storage.values.sortedWith(
            compareBy<CycleScheduleEntry> { it.cycleId }.thenBy { it.dayOfWeek }.thenBy { it.position }
        )
    }

    override suspend fun upsert(entry: CycleScheduleEntry) {
        storage[entry.id] = entry
        emit()
    }

    override suspend fun upsertAll(entries: List<CycleScheduleEntry>) {
        entries.forEach { storage[it.id] = it }
        emit()
    }

    override fun observeAllActive(): Flow<List<CycleScheduleEntry>> =
        flow.map { list -> list.filter { it.deletedAtMillis == null } }

    override suspend fun getActiveForCycleOnce(cycleId: Long): List<CycleScheduleEntry> =
        storage.values
            .filter { it.cycleId == cycleId && it.deletedAtMillis == null }
            .sortedWith(compareBy<CycleScheduleEntry> { it.dayOfWeek }.thenBy { it.position })

    override suspend fun getAllActiveOnce(): List<CycleScheduleEntry> =
        flow.value.filter { it.deletedAtMillis == null }

    override suspend fun getAllIncludingTombstones(): List<CycleScheduleEntry> =
        flow.value

    override suspend fun getById(id: String): CycleScheduleEntry? = storage[id]

    override suspend fun markDeleted(id: String, deletedAt: Long, updatedAt: Long) {
        storage[id]?.let {
            storage[id] = it.copy(deletedAtMillis = deletedAt, updatedAtMillis = updatedAt)
            emit()
        }
    }

    override suspend fun markDeletedForCycle(cycleId: Long, deletedAt: Long, updatedAt: Long) {
        var changed = false
        storage.values.filter { it.cycleId == cycleId && it.deletedAtMillis == null }.forEach {
            storage[it.id] = it.copy(deletedAtMillis = deletedAt, updatedAtMillis = updatedAt)
            changed = true
        }
        if (changed) emit()
    }

    override suspend fun markDeletedForRoutine(routineId: Long, deletedAt: Long, updatedAt: Long) {
        var changed = false
        storage.values.filter { it.routineId == routineId && it.deletedAtMillis == null }.forEach {
            storage[it.id] = it.copy(deletedAtMillis = deletedAt, updatedAtMillis = updatedAt)
            changed = true
        }
        if (changed) emit()
    }

    override suspend fun remapRoutineIds(fromIds: List<Long>, toId: Long, updatedAt: Long) {
        val fromSet = fromIds.toSet()
        var changed = false
        storage.values.filter { it.routineId in fromSet }.forEach {
            storage[it.id] = it.copy(routineId = toId, updatedAtMillis = updatedAt)
            changed = true
        }
        if (changed) emit()
    }

    override suspend fun purgeOldTombstones(cutoffMillis: Long) {
        val removed = storage.entries.removeAll { it.value.deletedAtMillis != null && it.value.deletedAtMillis!! < cutoffMillis }
        if (removed) emit()
    }

    override suspend fun deleteAll() {
        storage.clear()
        emit()
    }
}
