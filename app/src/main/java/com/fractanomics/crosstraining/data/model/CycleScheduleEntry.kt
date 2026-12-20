package com.fractanomics.crosstraining.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * Weekly schedule slot assigning an ordered Daily Routine to a weekday within a training [Cycle].
 *
 * Uses a UUID String primary key and soft-delete tombstone ([deletedAtMillis]) for collision-free
 * multi-device Cloud Firestore last-write-wins (LWW) synchronization. Intentionally avoids hard Room
 * foreign-key CASCADE deletes so tombstones survive for the 90-day sync retention window.
 */
@Entity(
    tableName = "cycle_schedule_entries",
    indices = [
        Index("cycleId"),
        Index("routineId"),
        Index(value = ["cycleId", "dayOfWeek"])
    ]
)
data class CycleScheduleEntry(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val cycleId: Long,
    /** ISO day-of-week: 1 = Monday .. 7 = Sunday (matches [java.time.DayOfWeek.value]). */
    val dayOfWeek: Int,
    /** Zero-based ordering within `(cycleId, dayOfWeek)`. */
    val position: Int,
    val routineId: Long,
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val deletedAtMillis: Long? = null
)
