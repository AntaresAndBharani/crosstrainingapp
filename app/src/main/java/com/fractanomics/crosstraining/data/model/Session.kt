package com.fractanomics.crosstraining.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * A training day. A session is a container that owns an ordered list of
 * [SessionBlock]s (warm-up, strength, accessory, WOD…). The structured
 * prescription (format, rep scheme, target lift, sets) lives on the blocks.
 */
@Entity(
    tableName = "sessions",
    foreignKeys = [
        ForeignKey(
            entity = Cycle::class,
            parentColumns = ["id"],
            childColumns = ["cycleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("cycleId")]
)
data class Session(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cycleId: Long,
    val date: LocalDate,
    val title: String = "",
    val notes: String = "",
    /** Wall-clock start (epoch millis) of the timed workout, or null for untimed sessions. */
    val startedAtEpochMillis: Long? = null,
    val endedAtEpochMillis: Long? = null,
    /** Wall-clock (or manually entered) total duration in seconds. */
    val durationSeconds: Int? = null,
    /** Compact JSON of ordered stage/transition segments (see SessionTimingCodec). */
    val timingBreakdownJson: String? = null
)
