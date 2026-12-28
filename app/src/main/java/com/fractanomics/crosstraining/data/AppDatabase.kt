package com.fractanomics.crosstraining.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.fractanomics.crosstraining.data.dao.BlockDao
import com.fractanomics.crosstraining.data.dao.CycleDao
import com.fractanomics.crosstraining.data.dao.CycleGoalDao
import com.fractanomics.crosstraining.data.dao.CycleScheduleDao
import com.fractanomics.crosstraining.data.dao.DailyLogDao
import com.fractanomics.crosstraining.data.dao.ExerciseDao
import com.fractanomics.crosstraining.data.dao.IsometricLogDao
import com.fractanomics.crosstraining.data.dao.RepMaxDao
import com.fractanomics.crosstraining.data.dao.RoutineDao
import com.fractanomics.crosstraining.data.dao.SessionDao
import com.fractanomics.crosstraining.data.dao.WeightDao
import com.fractanomics.crosstraining.data.model.BlockSet
import com.fractanomics.crosstraining.data.model.Cycle
import com.fractanomics.crosstraining.data.model.CycleGoal
import com.fractanomics.crosstraining.data.model.CycleScheduleEntry
import com.fractanomics.crosstraining.data.model.DailyLog
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.IsometricLog
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.data.model.RepMax
import com.fractanomics.crosstraining.data.model.Routine
import com.fractanomics.crosstraining.data.model.RoutineBlock
import com.fractanomics.crosstraining.data.model.Session
import com.fractanomics.crosstraining.data.model.SessionBlock
import com.fractanomics.crosstraining.data.model.WeightEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate

@Database(
    entities = [
        Cycle::class,
        Exercise::class,
        Routine::class,
        RoutineBlock::class,
        Session::class,
        SessionBlock::class,
        BlockSet::class,
        RepMax::class,
        CycleGoal::class,
        WeightEntry::class,
        DailyLog::class,
        IsometricLog::class,
        CycleScheduleEntry::class
    ],
    version = 17,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun cycleDao(): CycleDao
    abstract fun exerciseDao(): ExerciseDao
    abstract fun routineDao(): RoutineDao
    abstract fun sessionDao(): SessionDao
    abstract fun blockDao(): BlockDao
    abstract fun repMaxDao(): RepMaxDao
    abstract fun cycleGoalDao(): CycleGoalDao
    abstract fun weightDao(): WeightDao
    abstract fun dailyLogDao(): DailyLogDao
    abstract fun isometricLogDao(): IsometricLogDao
    abstract fun cycleScheduleDao(): CycleScheduleDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `routine_blocks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `routineId` INTEGER NOT NULL,
                        `position` INTEGER NOT NULL,
                        `name` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `format` TEXT NOT NULL,
                        `setsCount` INTEGER NOT NULL,
                        `exerciseIdsCsv` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        FOREIGN KEY(`routineId`) REFERENCES `routines`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_blocks_routineId` ON `routine_blocks` (`routineId`)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Version 2 to 3 migration placeholder
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `routine_blocks` ADD COLUMN `targetRepsScheme` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `cycle_goals` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `cycleId` INTEGER NOT NULL,
                        `exerciseId` INTEGER NOT NULL,
                        `targetReps` INTEGER NOT NULL DEFAULT 1,
                        `startWeight` REAL NOT NULL DEFAULT 0.0,
                        `targetWeight` REAL NOT NULL DEFAULT 0.0,
                        `notes` TEXT NOT NULL DEFAULT '',
                        FOREIGN KEY(`cycleId`) REFERENCES `cycles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`exerciseId`) REFERENCES `exercises`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cycle_goals_cycleId` ON `cycle_goals` (`cycleId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cycle_goals_exerciseId` ON `cycle_goals` (`exerciseId`)")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `weight_entries` (
                        `date` INTEGER NOT NULL,
                        `weightKg` REAL NOT NULL,
                        `notes` TEXT NOT NULL DEFAULT '',
                        `updatedAtMillis` INTEGER NOT NULL,
                        `deletedAtMillis` INTEGER,
                        PRIMARY KEY(`date`)
                    )
                """.trimIndent())
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `routine_blocks` ADD COLUMN `section` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `session_blocks` ADD COLUMN `section` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `session_blocks` ADD COLUMN `exerciseIdsCsv` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `session_blocks` ADD COLUMN `subBlock` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `routine_blocks` ADD COLUMN `subBlock` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `cycles` ADD COLUMN `type` TEXT NOT NULL DEFAULT 'STRENGTH_WEIGHTLIFTING'")
                db.execSQL("ALTER TABLE `cycles` ADD COLUMN `fastDaysOfWeek` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `cycles` ADD COLUMN `restDaysOfWeek` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `session_blocks` ADD COLUMN `isCompleted` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `daily_logs` (
                        `date` INTEGER NOT NULL PRIMARY KEY,
                        `fastCompleted` INTEGER,
                        `isRestDay` INTEGER NOT NULL DEFAULT 0,
                        `caloriesKcal` INTEGER,
                        `proteinGrams` INTEGER,
                        `carbsGrams` INTEGER,
                        `fatGrams` INTEGER,
                        `notes` TEXT NOT NULL DEFAULT '',
                        `updatedAtMillis` INTEGER NOT NULL,
                        `deletedAtMillis` INTEGER
                    )
                """.trimIndent())
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `cycles` ADD COLUMN `startingWeightKg` REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE `cycles` ADD COLUMN `targetWeightKg` REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE `cycles` ADD COLUMN `isBaselineAutoDerived` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `startedAtEpochMillis` INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `endedAtEpochMillis` INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `durationSeconds` INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `timingBreakdownJson` TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `dailyRoutineId` INTEGER REFERENCES `routines`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sessions_dailyRoutineId` ON `sessions` (`dailyRoutineId`)")
                db.execSQL("ALTER TABLE `session_blocks` ADD COLUMN `dailyRoutineId` INTEGER REFERENCES `routines`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_session_blocks_dailyRoutineId` ON `session_blocks` (`dailyRoutineId`)")
                db.execSQL(
                    """
                    UPDATE `sessions`
                    SET `dailyRoutineId` = (
                        SELECT r.`id`
                        FROM `routines` r
                        WHERE r.`defaultFormat` = 'DAILY_ROUTINE'
                          AND LOWER(TRIM(r.`name`)) = LOWER(TRIM(`sessions`.`title`))
                          AND (
                              SELECT COUNT(*)
                              FROM `routines` r2
                              WHERE r2.`defaultFormat` = 'DAILY_ROUTINE'
                                AND LOWER(TRIM(r2.`name`)) = LOWER(TRIM(`sessions`.`title`))
                          ) = 1
                        LIMIT 1
                    )
                    WHERE TRIM(`sessions`.`title`) != '' AND `dailyRoutineId` IS NULL
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    UPDATE `session_blocks`
                    SET `dailyRoutineId` = (
                        SELECT s.`dailyRoutineId` FROM `sessions` s WHERE s.`id` = `session_blocks`.`sessionId`
                    )
                    WHERE `dailyRoutineId` IS NULL
                      AND (SELECT s.`dailyRoutineId` FROM `sessions` s WHERE s.`id` = `session_blocks`.`sessionId`) IS NOT NULL
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `isometric_logs` (
                        `id` TEXT NOT NULL,
                        `exerciseId` INTEGER NOT NULL,
                        `completedAtMillis` INTEGER NOT NULL,
                        `sourceType` TEXT NOT NULL,
                        `routineId` INTEGER,
                        `updatedAtMillis` INTEGER NOT NULL,
                        `deletedAtMillis` INTEGER,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_isometric_logs_exerciseId` ON `isometric_logs` (`exerciseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_isometric_logs_completedAtMillis` ON `isometric_logs` (`completedAtMillis`)")
                val insertSql = """
                    INSERT OR IGNORE INTO `exercises` (`name`, `category`, `metricType`, `unit`, `tracksRepMax`, `notes`)
                    VALUES (?, ?, ?, ?, ?, ?)
                """.trimIndent()
                for (meta in IsometricCatalog.entries) {
                    db.execSQL(
                        insertSql,
                        arrayOf(
                            meta.name,
                            ExerciseCategory.ISOMETRIC.name,
                            MetricType.TIME.name,
                            MetricType.TIME.defaultUnit,
                            0,
                            meta.cueText
                        )
                    )
                }
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cycle_schedule_entries` (
                        `id` TEXT NOT NULL,
                        `cycleId` INTEGER NOT NULL,
                        `dayOfWeek` INTEGER NOT NULL,
                        `position` INTEGER NOT NULL,
                        `routineId` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        `deletedAtMillis` INTEGER,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cycle_schedule_entries_cycleId` ON `cycle_schedule_entries` (`cycleId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cycle_schedule_entries_routineId` ON `cycle_schedule_entries` (`routineId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cycle_schedule_entries_cycleId_dayOfWeek` ON `cycle_schedule_entries` (`cycleId`, `dayOfWeek`)")
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `usesBodyWeight` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `block_sets` ADD COLUMN `bodyWeightKgSnapshot` REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE `block_sets` ADD COLUMN `bandMode` TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE `block_sets` ADD COLUMN `bandLabel` TEXT DEFAULT NULL")

                val insertSql = """
                    INSERT OR IGNORE INTO `exercises` (`name`, `category`, `metricType`, `unit`, `tracksRepMax`, `notes`, `usesBodyWeight`)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                """.trimIndent()
                val newCalisthenics = listOf("Dips", "Chin-ups", "Muscle-ups")
                for (name in newCalisthenics) {
                    db.execSQL(
                        insertSql,
                        arrayOf(
                            name,
                            ExerciseCategory.GYMNASTICS.name,
                            MetricType.WEIGHT.name,
                            MetricType.WEIGHT.defaultUnit,
                            1,
                            "",
                            1
                        )
                    )
                }

                db.execSQL(
                    """
                    UPDATE `exercises`
                    SET `usesBodyWeight` = 1
                    WHERE `name` IN ('Pull-ups', 'Push-ups', 'Dips', 'Chin-ups', 'Muscle-ups', 'Air Squat', 'Toes to Bar', 'Box Jumps')
                    """.trimIndent()
                )
            }
        }


        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Foot Rehab is a bundled catalog (no schema change): seed its exercises and
                // the two starter Daily Routines idempotently.
                FootRehabStarterRoutines.seedForMigration(db)
            }
        }

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Foot Strength catalog expansion (20 -> 36 exercises, +1 Mobility starter routine); no table schema changes.
                // Seed only the v17 additions so original exercises/starters deleted on v16 are not resurrected.
                FootRehabStarterRoutines.seedForMigration(
                    db,
                    entries = FootRehabCatalog.entries.filter { it.slug in FootRehabCatalog.v17AddedSlugs },
                    starters = FootRehabCatalog.starterRoutines.filter { it.name in FootRehabCatalog.v17AddedStarterNames }
                )
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        @Volatile
        private var DEMO: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: build(context).also { INSTANCE = it }
            }

        /**
         * Separate database file backing demo mode. Populated from [DemoData]
         * by [DataModeManager]; never mixes with the real database.
         */
        fun demo(context: Context): AppDatabase =
            DEMO ?: synchronized(this) {
                DEMO ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "crosstraining-demo.db"
                )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17)
                .fallbackToDestructiveMigrationOnDowngrade()
                .build().also { DEMO = it }
            }

        /**
         * Provisions a default active training cycle ("General Training") if the database has no cycles.
         * Ensures fresh and upgraded production installs can immediately log workouts without error.
         */
        suspend fun provisionDefaultCycleIfNeeded(database: AppDatabase): Cycle? {
            val cycleDao = database.cycleDao()
            val existing = cycleDao.getAllOnce()
            if (existing.isEmpty()) {
                val defaultCycle = Cycle(
                    name = "General Training",
                    startDate = LocalDate.now(),
                    isActive = true
                )
                val id = cycleDao.insert(defaultCycle)
                return defaultCycle.copy(id = id)
            }
            return null
        }

        private fun build(context: Context): AppDatabase {
            lateinit var database: AppDatabase
            val callback = object : Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    // Seed the starter library of common lifts and machines.
                    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                        val isProduction = com.fractanomics.crosstraining.BuildConfig.APP_ENV == "production"
                        SeedData.populate(
                            database.exerciseDao(),
                            database.routineDao(),
                            database.cycleDao(),
                            database.cycleGoalDao(),
                            isProduction = isProduction
                        )
                        provisionDefaultCycleIfNeeded(database)
                        val repo = Repository(database)
                        repo.reconcileLegacyWorkoutSubBlocks()
                        repo.cleanupDuplicateData()
                    }
                }

                override fun onOpen(db: SupportSQLiteDatabase) {
                    super.onOpen(db)
                    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                        provisionDefaultCycleIfNeeded(database)
                        val repo = Repository(database)
                        repo.reconcileLegacyWorkoutSubBlocks()
                        repo.cleanupDuplicateData()
                    }
                }
            }

            database = Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "crosstraining.db"
            )
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17)
            .fallbackToDestructiveMigrationOnDowngrade()
            .addCallback(callback)
            .build()

            return database
        }
    }
}
