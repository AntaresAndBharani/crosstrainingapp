package com.fractanomics.crosstraining.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/** Source discriminator for an [IsometricLog] completion event. */
object IsometricLogSource {
    const val STANDALONE = "STANDALONE"
    const val ROUTINE = "ROUTINE"
}

/**
 * Append-only completion timestamp record for an isometric exercise.
 *
 * Uses a UUID String primary key for collision-free offline multi-device LWW sync.
 * Intentionally stores no sets, reps, load, or hold-duration progression metrics.
 */
@Entity(
    tableName = "isometric_logs",
    indices = [
        Index("exerciseId"),
        Index("completedAtMillis")
    ]
)
data class IsometricLog(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val exerciseId: Long,
    val completedAtMillis: Long,
    val sourceType: String = IsometricLogSource.STANDALONE,
    val routineId: Long? = null,
    val updatedAtMillis: Long = completedAtMillis,
    val deletedAtMillis: Long? = null
)
