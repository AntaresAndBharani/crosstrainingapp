package com.fractanomics.crosstraining.data

import com.fractanomics.crosstraining.data.model.CycleScheduleEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CycleScheduleBackupCsvTest {

    @Test
    fun `BackupCsv round-trips cycleScheduleEntries including tombstones`() {
        val original = BackupData(
            cycleScheduleEntries = listOf(
                CycleScheduleEntry(
                    id = "sched-1",
                    cycleId = 3L,
                    dayOfWeek = 1,
                    position = 0,
                    routineId = 11L,
                    updatedAtMillis = 1766130000000L,
                    deletedAtMillis = null
                ),
                CycleScheduleEntry(
                    id = "sched-2",
                    cycleId = 3L,
                    dayOfWeek = 7,
                    position = 2,
                    routineId = 12L,
                    updatedAtMillis = 1766165000000L,
                    deletedAtMillis = 1766165000000L
                )
            )
        )

        val encoded = BackupCsv.encode(original)
        assertTrue(encoded.startsWith("#crosstraining-backup-v6\n"))
        assertTrue(encoded.contains("#cycleScheduleEntries\n"))

        val decoded = BackupCsv.decode(encoded)
        assertEquals(original.cycleScheduleEntries, decoded.cycleScheduleEntries)
    }

    @Test
    fun `BackupCsv decode skips malformed schedule rows and tolerates files without the section`() {
        val csv = """
            #crosstraining-backup-v6
            #cycleScheduleEntries
            id,cycleId,dayOfWeek,position,routineId,updatedAtMillis,deletedAtMillis
            ok,1,3,0,5,100,
            ,1,3,1,5,100,
            bad-day,1,8,0,5,100,
            bad-routine,1,2,0,0,100,
        """.trimIndent() + "\n"

        val decoded = BackupCsv.decode(csv)
        assertEquals(listOf("ok"), decoded.cycleScheduleEntries.map { it.id })

        val legacy = BackupCsv.decode("#crosstraining-backup-v6\n#cycles\nid,name\n")
        assertTrue(legacy.cycleScheduleEntries.isEmpty())
    }
}
