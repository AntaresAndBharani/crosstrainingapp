package com.fractanomics.crosstraining.data

import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.IsometricLog
import com.fractanomics.crosstraining.data.model.IsometricLogSource
import com.fractanomics.crosstraining.data.model.MetricType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IsometricBackupCsvV6Test {

    @Test
    fun `BackupCsv v6 round-trips isometricLogs including tombstones and routine source`() {
        val original = BackupData(
            exercises = listOf(
                Exercise(
                    id = 42L,
                    name = "Spanish Squat Isometric Hold",
                    category = ExerciseCategory.ISOMETRIC,
                    metricType = MetricType.TIME,
                    unit = "sec",
                    tracksRepMax = false
                )
            ),
            isometricLogs = listOf(
                IsometricLog(
                    id = "iso-1",
                    exerciseId = 42L,
                    completedAtMillis = 1766130000000L,
                    sourceType = IsometricLogSource.STANDALONE,
                    routineId = null,
                    updatedAtMillis = 1766130000000L,
                    deletedAtMillis = null
                ),
                IsometricLog(
                    id = "iso-2",
                    exerciseId = 42L,
                    completedAtMillis = 1766160000000L,
                    sourceType = IsometricLogSource.ROUTINE,
                    routineId = 7L,
                    updatedAtMillis = 1766165000000L,
                    deletedAtMillis = 1766165000000L
                )
            )
        )

        val encoded = BackupCsv.encode(original)
        assertTrue(encoded.startsWith("#crosstraining-backup-v6\n"))
        assertTrue(encoded.contains("#isometricLogs\n"))

        val decoded = BackupCsv.decode(encoded)
        assertEquals(ExerciseCategory.ISOMETRIC, decoded.exercises.single().category)
        assertEquals(original.isometricLogs, decoded.isometricLogs)
    }

    @Test
    fun `BackupCsv decode remains backward-compatible with v5 files without isometricLogs section`() {
        val v5Csv = """
            #crosstraining-backup-v5
            #exercises
            id,name,category,metricType,unit,tracksRepMax,notes
            1,Back Squat,BARBELL,WEIGHT,kg,1,
        """.trimIndent() + "\n"

        val decoded = BackupCsv.decode(v5Csv)
        assertEquals(1, decoded.exercises.size)
        assertTrue(decoded.isometricLogs.isEmpty())
    }
}
