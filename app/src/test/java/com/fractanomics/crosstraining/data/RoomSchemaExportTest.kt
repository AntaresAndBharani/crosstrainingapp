package com.fractanomics.crosstraining.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Unit tests verifying Issue #502:
 * "[Subtask #501.0] Schema Export Infrastructure & v5 Baseline Generation"
 *
 * Gherkin Acceptance Scenarios:
 * Scenario: Room Schema Export Configuration
 *   Given the Android build configuration in app/build.gradle.kts
 *   When the KSP schemaLocation argument is configured pointing to $projectDir/schemas
 *   And exportSchema = true is enabled in AppDatabase.kt at database version 5
 *   Then building the project generates the schema artifact at app/schemas/com.fractanomics.crosstraining.data.AppDatabase/5.json
 */
class RoomSchemaExportTest {

    @Test
    fun appDatabaseSource_hasExportSchemaEnabledAtVersion17() {
        val candidatePaths = listOf(
            File("src/main/java/com/fractanomics/crosstraining/data/AppDatabase.kt"),
            File("app/src/main/java/com/fractanomics/crosstraining/data/AppDatabase.kt"),
            File("../app/src/main/java/com/fractanomics/crosstraining/data/AppDatabase.kt")
        )
        val sourceFile = candidatePaths.firstOrNull { it.exists() }
        assertNotNull("AppDatabase.kt source file must be found", sourceFile)

        val content = sourceFile!!.readText()
        assertTrue("AppDatabase must have version = 17", Regex("""version\s*=\s*17""").containsMatchIn(content))
        assertTrue("AppDatabase must have exportSchema = true", Regex("""exportSchema\s*=\s*true""").containsMatchIn(content))
    }

    @Test
    fun gradleConfiguration_hasKspSchemaLocationAndDependencies() {
        val candidatePaths = listOf(
            File("build.gradle.kts"),
            File("app/build.gradle.kts"),
            File("../app/build.gradle.kts")
        )
        val gradleFile = candidatePaths.firstOrNull { it.exists() }
        assertNotNull("app/build.gradle.kts must be found", gradleFile)

        val content = gradleFile!!.readText()
        assertTrue(
            "app/build.gradle.kts must configure room.schemaLocation pointing to schemas directory",
            content.contains("room.schemaLocation") && content.contains("\$projectDir/schemas")
        )
        assertTrue(
            "app/build.gradle.kts must declare room.testing in androidTest",
            content.contains("androidTestImplementation(libs.androidx.room.testing)")
        )
        assertTrue(
            "app/build.gradle.kts must declare test.runner in androidTest",
            content.contains("androidTestImplementation(libs.androidx.test.runner)")
        )
    }

    @Test
    fun schemaArtifact_existsAndMatchesVersion5And6And7And8Contracts() {
        val candidatePaths5 = listOf(
            File("schemas/com.fractanomics.crosstraining.data.AppDatabase/5.json"),
            File("app/schemas/com.fractanomics.crosstraining.data.AppDatabase/5.json"),
            File("../app/schemas/com.fractanomics.crosstraining.data.AppDatabase/5.json")
        )
        val schemaFile5 = candidatePaths5.firstOrNull { it.exists() }
        assertNotNull("Baseline schema artifact 5.json must exist in schemas directory", schemaFile5)

        val content5 = schemaFile5!!.readText()
        assertTrue("Schema 5.json must have formatVersion 1", content5.contains("\"formatVersion\": 1"))
        assertTrue("Schema 5.json must specify database version 5", content5.contains("\"version\": 5"))
        assertTrue("Schema 5.json must contain identityHash", content5.contains("\"identityHash\":"))

        // Check required v5 tables
        val expectedTables = listOf(
            "\"tableName\": \"cycles\"",
            "\"tableName\": \"exercises\"",
            "\"tableName\": \"routines\"",
            "\"tableName\": \"routine_blocks\"",
            "\"tableName\": \"sessions\"",
            "\"tableName\": \"session_blocks\"",
            "\"tableName\": \"block_sets\"",
            "\"tableName\": \"rep_maxes\"",
            "\"tableName\": \"cycle_goals\""
        )
        for (table in expectedTables) {
            assertTrue("Schema 5.json must contain table definition: $table", content5.contains(table))
        }

        // Must not contain weight_entries in version 5 baseline
        assertFalse("Schema 5.json must not contain weight_entries before v6 migration", content5.contains("weight_entries"))

        // Now verify 6.json
        val candidatePaths6 = listOf(
            File("schemas/com.fractanomics.crosstraining.data.AppDatabase/6.json"),
            File("app/schemas/com.fractanomics.crosstraining.data.AppDatabase/6.json"),
            File("../app/schemas/com.fractanomics.crosstraining.data.AppDatabase/6.json")
        )
        val schemaFile6 = candidatePaths6.firstOrNull { it.exists() }
        assertNotNull("Schema artifact 6.json must exist in schemas directory", schemaFile6)

        val content6 = schemaFile6!!.readText()
        assertTrue("Schema 6.json must have formatVersion 1", content6.contains("\"formatVersion\": 1"))
        assertTrue("Schema 6.json must specify database version 6", content6.contains("\"version\": 6"))
        assertTrue("Schema 6.json must contain identityHash", content6.contains("\"identityHash\":"))
        assertTrue("Schema 6.json must contain weight_entries table", content6.contains("\"tableName\": \"weight_entries\""))

        // Now verify 7.json
        val candidatePaths7 = listOf(
            File("schemas/com.fractanomics.crosstraining.data.AppDatabase/7.json"),
            File("app/schemas/com.fractanomics.crosstraining.data.AppDatabase/7.json"),
            File("../app/schemas/com.fractanomics.crosstraining.data.AppDatabase/7.json")
        )
        val schemaFile7 = candidatePaths7.firstOrNull { it.exists() }
        assertNotNull("Schema artifact 7.json must exist in schemas directory", schemaFile7)

        val content7 = schemaFile7!!.readText()
        assertTrue("Schema 7.json must have formatVersion 1", content7.contains("\"formatVersion\": 1"))
        assertTrue("Schema 7.json must specify database version 7", content7.contains("\"version\": 7"))
        assertTrue("Schema 7.json must contain identityHash", content7.contains("\"identityHash\":"))
        assertTrue("Schema 7.json must contain section in routine_blocks", content7.contains("\"columnName\": \"section\""))
        assertTrue("Schema 7.json must contain exerciseIdsCsv in session_blocks", content7.contains("\"columnName\": \"exerciseIdsCsv\""))

        // Now verify 8.json
        val candidatePaths8 = listOf(
            File("schemas/com.fractanomics.crosstraining.data.AppDatabase/8.json"),
            File("app/schemas/com.fractanomics.crosstraining.data.AppDatabase/8.json"),
            File("../app/schemas/com.fractanomics.crosstraining.data.AppDatabase/8.json")
        )
        val schemaFile8 = candidatePaths8.firstOrNull { it.exists() }
        assertNotNull("Schema artifact 8.json must exist in schemas directory", schemaFile8)

        val content8 = schemaFile8!!.readText()
        assertTrue("Schema 8.json must have formatVersion 1", content8.contains("\"formatVersion\": 1"))
        assertTrue("Schema 8.json must specify database version 8", content8.contains("\"version\": 8"))
        assertTrue("Schema 8.json must contain identityHash", content8.contains("\"identityHash\":"))
        assertTrue("Schema 8.json must contain subBlock in routine_blocks and session_blocks", content8.contains("\"columnName\": \"subBlock\""))

        // Now verify 9.json
        val candidatePaths9 = listOf(
            File("schemas/com.fractanomics.crosstraining.data.AppDatabase/9.json"),
            File("app/schemas/com.fractanomics.crosstraining.data.AppDatabase/9.json"),
            File("../app/schemas/com.fractanomics.crosstraining.data.AppDatabase/9.json")
        )
        val schemaFile9 = candidatePaths9.firstOrNull { it.exists() }
        assertNotNull("Schema artifact 9.json must exist in schemas directory", schemaFile9)

        val content9 = schemaFile9!!.readText()
        assertTrue("Schema 9.json must have formatVersion 1", content9.contains("\"formatVersion\": 1"))
        assertTrue("Schema 9.json must specify database version 9", content9.contains("\"version\": 9"))
        assertTrue("Schema 9.json must contain identityHash", content9.contains("\"identityHash\":"))
        assertTrue("Schema 9.json must contain daily_logs table", content9.contains("\"tableName\": \"daily_logs\""))
        assertTrue("Schema 9.json must contain type in cycles", content9.contains("\"columnName\": \"type\""))
        assertTrue("Schema 9.json must contain fastDaysOfWeek in cycles", content9.contains("\"columnName\": \"fastDaysOfWeek\""))
        assertTrue("Schema 9.json must contain restDaysOfWeek in cycles", content9.contains("\"columnName\": \"restDaysOfWeek\""))
        assertTrue("Schema 9.json must contain isCompleted in session_blocks", content9.contains("\"columnName\": \"isCompleted\""))

        // Now verify 10.json
        val candidatePaths10 = listOf(
            File("schemas/com.fractanomics.crosstraining.data.AppDatabase/10.json"),
            File("app/schemas/com.fractanomics.crosstraining.data.AppDatabase/10.json"),
            File("../app/schemas/com.fractanomics.crosstraining.data.AppDatabase/10.json")
        )
        val schemaFile10 = candidatePaths10.firstOrNull { it.exists() }
        assertNotNull("Schema artifact 10.json must exist in schemas directory", schemaFile10)

        val content10 = schemaFile10!!.readText()
        assertTrue("Schema 10.json must have formatVersion 1", content10.contains("\"formatVersion\": 1"))
        assertTrue("Schema 10.json must specify database version 10", content10.contains("\"version\": 10"))
        assertTrue("Schema 10.json must contain identityHash", content10.contains("\"identityHash\":"))
        assertTrue("Schema 10.json must contain startingWeightKg in cycles", content10.contains("\"columnName\": \"startingWeightKg\""))
        assertTrue("Schema 10.json must contain targetWeightKg in cycles", content10.contains("\"columnName\": \"targetWeightKg\""))
        assertTrue("Schema 10.json must contain isBaselineAutoDerived in cycles", content10.contains("\"columnName\": \"isBaselineAutoDerived\""))

        // Now verify 11.json
        val candidatePaths11 = listOf(
            File("schemas/com.fractanomics.crosstraining.data.AppDatabase/11.json"),
            File("app/schemas/com.fractanomics.crosstraining.data.AppDatabase/11.json"),
            File("../app/schemas/com.fractanomics.crosstraining.data.AppDatabase/11.json")
        )
        val schemaFile11 = candidatePaths11.firstOrNull { it.exists() }
        assertNotNull("Schema artifact 11.json must exist in schemas directory", schemaFile11)

        val content11 = schemaFile11!!.readText()
        assertTrue("Schema 11.json must have formatVersion 1", content11.contains("\"formatVersion\": 1"))
        assertTrue("Schema 11.json must specify database version 11", content11.contains("\"version\": 11"))
        assertTrue("Schema 11.json must contain startedAtEpochMillis in sessions", content11.contains("\"columnName\": \"startedAtEpochMillis\""))
        assertTrue("Schema 11.json must contain endedAtEpochMillis in sessions", content11.contains("\"columnName\": \"endedAtEpochMillis\""))
        assertTrue("Schema 11.json must contain durationSeconds in sessions", content11.contains("\"columnName\": \"durationSeconds\""))
        assertTrue("Schema 11.json must contain timingBreakdownJson in sessions", content11.contains("\"columnName\": \"timingBreakdownJson\""))

        // Now verify 12.json
        val candidatePaths12 = listOf(
            File("schemas/com.fractanomics.crosstraining.data.AppDatabase/12.json"),
            File("app/schemas/com.fractanomics.crosstraining.data.AppDatabase/12.json"),
            File("../app/schemas/com.fractanomics.crosstraining.data.AppDatabase/12.json")
        )
        val schemaFile12 = candidatePaths12.firstOrNull { it.exists() }
        assertNotNull("Schema artifact 12.json must exist in schemas directory", schemaFile12)

        val content12 = schemaFile12!!.readText()
        assertTrue("Schema 12.json must have formatVersion 1", content12.contains("\"formatVersion\": 1"))
        assertTrue("Schema 12.json must specify database version 12", content12.contains("\"version\": 12"))
        assertTrue("Schema 12.json must contain identityHash", content12.contains("\"identityHash\":"))
        assertTrue("Schema 12.json must contain dailyRoutineId columns", content12.contains("\"columnName\": \"dailyRoutineId\""))
        assertTrue("Schema 12.json must contain index_sessions_dailyRoutineId", content12.contains("\"name\": \"index_sessions_dailyRoutineId\""))
        assertTrue("Schema 12.json must contain index_session_blocks_dailyRoutineId", content12.contains("\"name\": \"index_session_blocks_dailyRoutineId\""))

        // Now verify 13.json
        val candidatePaths13 = listOf(
            File("schemas/com.fractanomics.crosstraining.data.AppDatabase/13.json"),
            File("app/schemas/com.fractanomics.crosstraining.data.AppDatabase/13.json"),
            File("../app/schemas/com.fractanomics.crosstraining.data.AppDatabase/13.json")
        )
        val schemaFile13 = candidatePaths13.firstOrNull { it.exists() }
        assertNotNull("Schema artifact 13.json must exist in schemas directory", schemaFile13)

        val content13 = schemaFile13!!.readText()
        assertTrue("Schema 13.json must have formatVersion 1", content13.contains("\"formatVersion\": 1"))
        assertTrue("Schema 13.json must specify database version 13", content13.contains("\"version\": 13"))
        assertTrue("Schema 13.json must contain identityHash", content13.contains("\"identityHash\":"))
        assertTrue("Schema 13.json must contain isometric_logs table", content13.contains("\"tableName\": \"isometric_logs\""))
        assertTrue("Schema 13.json must contain index_isometric_logs_exerciseId", content13.contains("\"name\": \"index_isometric_logs_exerciseId\""))
        assertTrue("Schema 13.json must contain index_isometric_logs_completedAtMillis", content13.contains("\"name\": \"index_isometric_logs_completedAtMillis\""))

        // Now verify 14.json
        val candidatePaths14 = listOf(
            File("schemas/com.fractanomics.crosstraining.data.AppDatabase/14.json"),
            File("app/schemas/com.fractanomics.crosstraining.data.AppDatabase/14.json"),
            File("../app/schemas/com.fractanomics.crosstraining.data.AppDatabase/14.json")
        )
        val schemaFile14 = candidatePaths14.firstOrNull { it.exists() }
        assertNotNull("Schema artifact 14.json must exist in schemas directory", schemaFile14)

        val content14 = schemaFile14!!.readText()
        assertTrue("Schema 14.json must have formatVersion 1", content14.contains("\"formatVersion\": 1"))
        assertTrue("Schema 14.json must specify database version 14", content14.contains("\"version\": 14"))
        assertTrue("Schema 14.json must contain identityHash", content14.contains("\"identityHash\":"))
        assertTrue("Schema 14.json must contain cycle_schedule_entries table", content14.contains("\"tableName\": \"cycle_schedule_entries\""))
        assertTrue("Schema 14.json must contain index_cycle_schedule_entries_cycleId", content14.contains("\"name\": \"index_cycle_schedule_entries_cycleId\""))
        assertTrue("Schema 14.json must contain index_cycle_schedule_entries_routineId", content14.contains("\"name\": \"index_cycle_schedule_entries_routineId\""))
        assertTrue("Schema 14.json must contain index_cycle_schedule_entries_cycleId_dayOfWeek", content14.contains("\"name\": \"index_cycle_schedule_entries_cycleId_dayOfWeek\""))

        // Now verify 15.json
        val candidatePaths15 = listOf(
            File("schemas/com.fractanomics.crosstraining.data.AppDatabase/15.json"),
            File("app/schemas/com.fractanomics.crosstraining.data.AppDatabase/15.json"),
            File("../app/schemas/com.fractanomics.crosstraining.data.AppDatabase/15.json")
        )
        val schemaFile15 = candidatePaths15.firstOrNull { it.exists() }
        assertNotNull("Schema artifact 15.json must exist in schemas directory", schemaFile15)

        val content15 = schemaFile15!!.readText()
        assertTrue("Schema 15.json must have formatVersion 1", content15.contains("\"formatVersion\": 1"))
        assertTrue("Schema 15.json must specify database version 15", content15.contains("\"version\": 15"))
        assertTrue("Schema 15.json must contain identityHash", content15.contains("\"identityHash\":"))
        assertTrue("Schema 15.json must contain usesBodyWeight in exercises", content15.contains("\"columnName\": \"usesBodyWeight\""))
        assertTrue("Schema 15.json must contain bodyWeightKgSnapshot in block_sets", content15.contains("\"columnName\": \"bodyWeightKgSnapshot\""))
        assertTrue("Schema 15.json must contain bandMode in block_sets", content15.contains("\"columnName\": \"bandMode\""))
        assertTrue("Schema 15.json must contain bandLabel in block_sets", content15.contains("\"columnName\": \"bandLabel\""))

        // Now verify 16.json (Foot Rehab catalog seed migration; no table changes)
        val candidatePaths16 = listOf(
            File("schemas/com.fractanomics.crosstraining.data.AppDatabase/16.json"),
            File("app/schemas/com.fractanomics.crosstraining.data.AppDatabase/16.json"),
            File("../app/schemas/com.fractanomics.crosstraining.data.AppDatabase/16.json")
        )
        val schemaFile16 = candidatePaths16.firstOrNull { it.exists() }
        assertNotNull("Schema artifact 16.json must exist in schemas directory", schemaFile16)
        val content16 = schemaFile16!!.readText()
        assertTrue("Schema 16.json must specify database version 16", content16.contains("\"version\": 16"))
        assertTrue("Schema 16.json must contain identityHash", content16.contains("\"identityHash\":"))

        // Now verify 17.json (Foot Strength catalog expansion seed migration; no table changes)
        val candidatePaths17 = listOf(
            File("schemas/com.fractanomics.crosstraining.data.AppDatabase/17.json"),
            File("app/schemas/com.fractanomics.crosstraining.data.AppDatabase/17.json"),
            File("../app/schemas/com.fractanomics.crosstraining.data.AppDatabase/17.json")
        )
        val schemaFile17 = candidatePaths17.firstOrNull { it.exists() }
        assertNotNull("Schema artifact 17.json must exist in schemas directory", schemaFile17)
        val content17 = schemaFile17!!.readText()
        assertTrue("Schema 17.json must specify database version 17", content17.contains("\"version\": 17"))
        assertTrue("Schema 17.json must contain identityHash", content17.contains("\"identityHash\":"))
    }
}
