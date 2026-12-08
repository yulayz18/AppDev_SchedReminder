package com.uep.classhub.data

import android.content.Context
import androidx.core.content.edit
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ClassEntity::class,
        TaskEntity::class,
        EventEntity::class,
        AttendanceEntity::class,
        GradeEntity::class,
        NoteEntity::class,
        StudySessionEntity::class,
        ChangeLogEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class ClassDatabase : RoomDatabase() {
    abstract fun classDao(): ClassDao
    abstract fun studentDao(): StudentDao

    companion object {
        /**
         * One open database per account. Keeping them separate (instead of swapping a
         * single instance) means switching accounts never closes a database that a
         * still-alive ViewModel is reading, and going back to an old account reuses it.
         */
        private val instances = java.util.concurrent.ConcurrentHashMap<String, ClassDatabase>()

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE classes ADD COLUMN professorPhotoPath TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE classes ADD COLUMN photoUrl TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tasks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subject` TEXT NOT NULL,
                        `dueDate` TEXT NOT NULL,
                        `time` TEXT NOT NULL,
                        `priority` INTEGER NOT NULL,
                        `isDone` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `time` TEXT NOT NULL,
                        `important` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `attendance` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `date` TEXT NOT NULL,
                        `subject` TEXT NOT NULL,
                        `status` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `grades` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `subject` TEXT NOT NULL,
                        `assessment` TEXT NOT NULL,
                        `score` REAL NOT NULL,
                        `maxScore` REAL NOT NULL,
                        `date` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `subject` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `body` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `study_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `date` TEXT NOT NULL,
                        `minutes` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `change_log` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `entityType` TEXT NOT NULL,
                        `entityId` INTEGER NOT NULL,
                        `operation` TEXT NOT NULL,
                        `changedAt` INTEGER NOT NULL,
                        `synced` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_change_log_sync` ON `change_log` (`synced`, `changedAt`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_tasks_due_done` ON `tasks` (`dueDate`, `isDone`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_events_date` ON `events` (`date`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_attendance_date` ON `attendance` (`date`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_grades_subject` ON `grades` (`subject`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_notes_subject` ON `notes` (`subject`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_study_sessions_date` ON `study_sessions` (`date`)"
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE classes ADD COLUMN color INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        fun get(context: Context, userKey: String = "default"): ClassDatabase {
            val dbName = if (userKey == "default") "classhub.db" else "classhub_$userKey.db"
            migrateLegacyDatabaseIfNeeded(context.applicationContext, dbName)
            synchronized(instances) {
                instances[dbName]?.let { return it }
                return Room.databaseBuilder(
                    context.applicationContext,
                    ClassDatabase::class.java,
                    dbName
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6
                    )
                    .build()
                    .also { instances[dbName] = it }
            }
        }

        /**
         * If the old shared database exists and this user's database does not yet,
         * copy it over once for the first real account (the existing logged-in user)
         * so pre-migration data is preserved. New/other accounts get a fresh DB.
         */
        private fun migrateLegacyDatabaseIfNeeded(context: Context, dbName: String) {
            if (dbName == "classhub.db" || dbName == "classhub_guest.db") return
            val dbDir = context.getDatabasePath("classhub.db").parentFile ?: return
            val prefs = context.getSharedPreferences("classhub_migration", Context.MODE_PRIVATE)

            // The legacy shared database is handed out at most once, to the account that
            // predates per-account storage. After that it is never copied again, so every
            // account created afterwards always starts with an empty database.
            if (prefs.getString("legacy_db_claimed_by", null) != null) return

            val target = java.io.File(dbDir, dbName)
            val anotherAccountExists = (dbDir.listFiles() ?: emptyArray()).any {
                it.name.startsWith("classhub_u_") && it.name.endsWith(".db") && it.name != dbName
            }
            if (target.exists() || anotherAccountExists) {
                // This account is not the pre-upgrade one; keep its data isolated.
                prefs.edit { putString("legacy_db_claimed_by", dbName) }
                return
            }

            val legacy = java.io.File(dbDir, "classhub.db")
            if (legacy.exists()) {
                listOf("", "-wal", "-shm", "-journal").forEach { suffix ->
                    val from = java.io.File(dbDir, "classhub.db$suffix")
                    val to = java.io.File(dbDir, "$dbName$suffix")
                    if (from.exists() && !to.exists()) {
                        runCatching { from.copyTo(to, overwrite = false) }
                    }
                }
            }
            // Claim even if the copy was skipped or failed: no other account may inherit it.
            prefs.edit { putString("legacy_db_claimed_by", dbName) }
        }
    }
}
