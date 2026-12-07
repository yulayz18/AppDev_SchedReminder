# ClassHub - Android App (Full Source Bundle)

Generated: 2026-12-01
Repository: https://github.com/yulayz18/AppDev_SchedReminder

This single file contains every source file of the project so it can be pasted or uploaded to an AI assistant in one go.

## Tech stack

- Language: Kotlin
- UI: Jetpack Compose + Material 3
- Architecture: MVVM (ViewModel + Repository), manual DI via AppContainer
- Local storage: Room (SQLite), DataStore/SharedPreferences, JSON backup
- Navigation: androidx.navigation.compose
- Reminders: AlarmManager + BroadcastReceiver + notifications
- Min SDK 23, target/compile SDK 36, Java 17

## File tree

```text
ClassHub/
|-- build.gradle.kts
|-- settings.gradle.kts
|-- gradle.properties
|-- gradle/libs.versions.toml
|-- gradle/wrapper/gradle-wrapper.properties
|-- gradlew / gradlew.bat
|-- app/
    |-- build.gradle.kts
    |-- proguard-rules.pro
    |-- src/main/
        |-- AndroidManifest.xml
        |-- java/com/uep/classhub/
        |   |-- AppContainer.kt, ClassHubApp.kt, MainActivity.kt
        |   |-- data/       (Room entities, DAOs, repositories, preferences)
        |   |-- navigation/ (NavGraph.kt)
        |   |-- reminders/  (ReminderScheduler.kt, ReminderReceiver.kt)
        |   |-- ui/         (Compose screens: home, schedule, calendar, tasks, progress, timer, profile, auth, onboarding, details, addclass, notifications, common, theme)
        |   |-- viewmodel/  (Auth, Class, Data, Student, Timer view models)
        |-- res/
            |-- drawable/ic_notification.xml
            |-- values/strings.xml, styles.xml
```

## Screens included

Onboarding, Login, Sign Up, Home, Schedule, Calendar, Tasks, Progress, Study Timer, Profile, Class Details, Add Class, Notifications.

---

## [1/59] .gitignore

````text
# Local machine configuration
/local.properties

# Gradle / Kotlin caches
/.gradle/
/.kotlin/

# IDE files
/.idea/
*.iml

# Build outputs
/build/
/app/build/

# OS files
.DS_Store
Thumbs.db
````

## [2/59] app/build.gradle.kts

````kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.uep.classhub"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.uep.classhub"
        minSdk = 23
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    // Offline database: Room is SQLite on-device.
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.kotlinx.coroutines.android)
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
````

## [3/59] app/proguard-rules.pro

````text
# Add project-specific ProGuard/R8 rules here.
````

## [4/59] app/src/main/AndroidManifest.xml

````xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM" />
    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />

    <application
        android:name=".ClassHubApp"
        android:allowBackup="true"
        android:label="@string/app_name"
        android:supportsRtl="true"
        android:theme="@style/Theme.ClassHub">

        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:theme="@style/Theme.ClassHub">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

        <receiver
            android:name=".reminders.ReminderReceiver"
            android:exported="false" />
    </application>

</manifest>
````

## [5/59] app/src/main/java/com/uep/classhub/AppContainer.kt

````kotlin
package com.uep.classhub

import android.content.Context
import com.uep.classhub.data.AuthRepository
import com.uep.classhub.data.BackupRepository
import com.uep.classhub.data.ClassDatabase
import com.uep.classhub.data.ClassRepository
import com.uep.classhub.data.LocalFileSyncDestination
import com.uep.classhub.data.SettingsPreferences
import com.uep.classhub.data.StudentRepository
import com.uep.classhub.data.SyncRepository

/** Manual DI container so all screens share the same repositories and database. */
class AppContainer private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val database by lazy { ClassDatabase.get(appContext) }
    private val studentDao by lazy { database.studentDao() }

    val settingsPreferences by lazy { SettingsPreferences(appContext) }
    val authRepository by lazy { AuthRepository(appContext) }
    val classRepository by lazy { ClassRepository(database.classDao()) }
    val studentRepository by lazy { StudentRepository(studentDao) }
    val syncRepository by lazy {
        SyncRepository(studentDao, studentRepository, LocalFileSyncDestination(appContext))
    }
    val backupRepository by lazy {
        BackupRepository(appContext, studentRepository, syncRepository)
    }

    companion object {
        @Volatile
        private var INSTANCE: AppContainer? = null

        fun get(context: Context): AppContainer =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: AppContainer(context).also { INSTANCE = it }
            }
    }
}
````

## [6/59] app/src/main/java/com/uep/classhub/ClassHubApp.kt

````kotlin
package com.uep.classhub

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class ClassHubApp : Application() {

    override fun onCreate() {
        super.onCreate()
        instance = this
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val channel = NotificationChannel(
            REMINDER_CHANNEL_ID,
            "Class Reminders",
            NotificationManager.IMPORTANCE_HIGH
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        lateinit var instance: ClassHubApp
            private set

        const val REMINDER_CHANNEL_ID = "class_reminders"
    }
}
````

## [7/59] app/src/main/java/com/uep/classhub/MainActivity.kt

````kotlin
package com.uep.classhub

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.view.WindowCompat
import androidx.navigation.compose.rememberNavController
import com.uep.classhub.data.SettingsPreferences
import com.uep.classhub.navigation.ClassHubNavHost
import com.uep.classhub.ui.theme.ClassHubTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val settings = remember { AppContainer.get(this@MainActivity.applicationContext).settingsPreferences }
            val mode by settings.themeMode.collectAsState()
            val darkTheme = when (mode) {
                SettingsPreferences.THEME_LIGHT -> false
                SettingsPreferences.THEME_DARK -> true
                else -> isSystemInDarkTheme()
            }

            DisposableEffect(darkTheme) {
                WindowCompat.getInsetsController(window, window.decorView)
                    .isAppearanceLightStatusBars = !darkTheme
                onDispose { }
            }

            ClassHubTheme(darkTheme = darkTheme) {
                val navController = rememberNavController()
                ClassHubNavHost(navController = navController)
            }
        }
    }
}
````

## [8/59] app/src/main/java/com/uep/classhub/data/AuthRepository.kt

````kotlin
package com.uep.classhub.data

import android.content.Context

/** Local-only authentication backed by on-device SharedPreferences. */
class AuthRepository(context: Context) {

    private val prefs = UserPreferences(context)

    fun currentUser(): UserAccount? = prefs.currentUser()

    suspend fun signUp(name: String, email: String, password: String): AuthResult =
        prefs.signUp(name, email, password)

    suspend fun login(email: String, password: String): AuthResult {
        if (email.isBlank() || password.isBlank()) {
            return AuthResult.error("Please enter your email and password.")
        }
        return prefs.login(email, password)
    }

    fun logout() = prefs.logout()
}
````

## [9/59] app/src/main/java/com/uep/classhub/data/BackupJson.kt

````kotlin
package com.uep.classhub.data

import org.json.JSONArray
import org.json.JSONObject

/** Stable, dependency-free JSON format for offline backups and the sync outbox. */
object BackupJson {

    private const val VERSION = 1

    fun encode(snapshot: StudentSnapshot, changes: List<ChangeLogEntity> = emptyList()): String {
        val root = JSONObject()
            .put("version", VERSION)
            .put("exportedAt", System.currentTimeMillis())
            .put("tasks", array(snapshot.tasks) { t ->
                JSONObject()
                    .put("id", t.id)
                    .put("title", t.title)
                    .put("subject", t.subject)
                    .put("dueDate", t.dueDate)
                    .put("time", t.time)
                    .put("priority", t.priority)
                    .put("isDone", t.isDone)
                    .put("notes", t.notes)
            })
            .put("events", array(snapshot.events) { e ->
                JSONObject()
                    .put("id", e.id)
                    .put("title", e.title)
                    .put("type", e.type)
                    .put("date", e.date)
                    .put("time", e.time)
                    .put("important", e.important)
                    .put("notes", e.notes)
            })
            .put("attendance", array(snapshot.attendance) { a ->
                JSONObject()
                    .put("id", a.id)
                    .put("date", a.date)
                    .put("subject", a.subject)
                    .put("status", a.status)
            })
            .put("grades", array(snapshot.grades) { g ->
                JSONObject()
                    .put("id", g.id)
                    .put("subject", g.subject)
                    .put("assessment", g.assessment)
                    .put("score", g.score)
                    .put("maxScore", g.maxScore)
                    .put("date", g.date)
            })
            .put("notes", array(snapshot.notes) { n ->
                JSONObject()
                    .put("id", n.id)
                    .put("subject", n.subject)
                    .put("title", n.title)
                    .put("body", n.body)
                    .put("updatedAt", n.updatedAt)
            })
            .put("studySessions", array(snapshot.studySessions) { s ->
                JSONObject()
                    .put("id", s.id)
                    .put("date", s.date)
                    .put("minutes", s.minutes)
            })

        if (changes.isNotEmpty()) {
            root.put(
                "changes",
                array(changes) { c ->
                    JSONObject()
                        .put("entityType", c.entityType)
                        .put("entityId", c.entityId)
                        .put("operation", c.operation)
                        .put("changedAt", c.changedAt)
                }
            )
        }
        return root.toString()
    }

    fun decode(json: String): StudentSnapshot {
        val root = JSONObject(json)
        if (root.optInt("version", -1) != VERSION) {
            throw IllegalArgumentException("Unsupported backup version.")
        }
        return StudentSnapshot(
            tasks = objects(root, "tasks").map { o ->
                TaskEntity(
                    id = o.optLong("id"),
                    title = o.optString("title"),
                    subject = o.optString("subject"),
                    dueDate = o.optString("dueDate"),
                    time = o.optString("time"),
                    priority = o.optInt("priority", 1),
                    isDone = o.optBoolean("isDone"),
                    notes = o.optString("notes")
                )
            },
            events = objects(root, "events").map { o ->
                EventEntity(
                    id = o.optLong("id"),
                    title = o.optString("title"),
                    type = o.optString("type", "Event"),
                    date = o.optString("date"),
                    time = o.optString("time"),
                    important = o.optBoolean("important"),
                    notes = o.optString("notes")
                )
            },
            attendance = objects(root, "attendance").map { o ->
                AttendanceEntity(
                    id = o.optLong("id"),
                    date = o.optString("date"),
                    subject = o.optString("subject"),
                    status = o.optString("status", "Present")
                )
            },
            grades = objects(root, "grades").map { o ->
                GradeEntity(
                    id = o.optLong("id"),
                    subject = o.optString("subject"),
                    assessment = o.optString("assessment"),
                    score = o.optDouble("score", 0.0),
                    maxScore = o.optDouble("maxScore", 100.0),
                    date = o.optString("date")
                )
            },
            notes = objects(root, "notes").map { o ->
                NoteEntity(
                    id = o.optLong("id"),
                    subject = o.optString("subject"),
                    title = o.optString("title"),
                    body = o.optString("body"),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            },
            studySessions = objects(root, "studySessions").map { o ->
                StudySessionEntity(
                    id = o.optLong("id"),
                    date = o.optString("date"),
                    minutes = o.optInt("minutes")
                )
            }
        )
    }

    private fun <T> array(items: List<T>, encode: (T) -> JSONObject): JSONArray =
        JSONArray().apply { items.forEach { put(encode(it)) } }

    private fun objects(root: JSONObject, key: String): List<JSONObject> {
        val values = root.optJSONArray(key) ?: return emptyList()
        return (0 until values.length()).map { values.getJSONObject(it) }
    }
}
````

## [10/59] app/src/main/java/com/uep/classhub/data/BackupRepository.kt

````kotlin
package com.uep.classhub.data

import android.content.Context
import android.net.Uri

/** Exports and imports the entire offline dataset as a portable JSON document. */
class BackupRepository(
    private val context: Context,
    private val studentRepository: StudentRepository,
    private val syncRepository: SyncRepository
) {

    suspend fun export(uri: Uri): Result<Int> = runCatching {
        val snapshot = studentRepository.snapshot()
        val json = BackupJson.encode(snapshot)
        val stream = context.contentResolver.openOutputStream(uri)
            ?: throw IllegalStateException("Could not write to the selected file.")
        stream.use { it.write(json.toByteArray()) }
        syncRepository.markAllSynced()
        snapshot.count()
    }

    suspend fun import(uri: Uri): Result<Int> = runCatching {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Could not read the selected file.")
        val json = stream.bufferedReader().use { it.readText() }
        val snapshot = BackupJson.decode(json)
        studentRepository.replaceSnapshot(snapshot)
        snapshot.count()
    }

    private fun StudentSnapshot.count(): Int =
        tasks.size + events.size + attendance.size + grades.size + notes.size + studySessions.size
}
````

## [11/59] app/src/main/java/com/uep/classhub/data/ClassDao.kt

````kotlin
package com.uep.classhub.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ClassDao {
    @Query("SELECT * FROM classes ORDER BY dayOfWeek, startTime")
    fun getAll(): Flow<List<ClassEntity>>

    @Query("SELECT * FROM classes ORDER BY dayOfWeek, startTime")
    suspend fun getAllOnce(): List<ClassEntity>

    @Query("SELECT * FROM classes WHERE dayOfWeek = :day ORDER BY startTime")
    fun getByDay(day: Int): Flow<List<ClassEntity>>

    @Query("SELECT * FROM classes WHERE id = :id")
    suspend fun getById(id: Long): ClassEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ClassEntity): Long

    @Update
    suspend fun update(item: ClassEntity)

    @Delete
    suspend fun delete(item: ClassEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChange(item: ChangeLogEntity)

    @Transaction
    suspend fun commit(item: ClassEntity, now: Long): Long {
        val id = if (item.id == 0L) insert(item) else {
            update(item)
            item.id
        }
        insertChange(
            ChangeLogEntity(
                entityType = "class",
                entityId = id,
                operation = "upsert",
                changedAt = now
            )
        )
        return id
    }

    @Transaction
    suspend fun remove(item: ClassEntity, now: Long) {
        delete(item)
        insertChange(
            ChangeLogEntity(
                entityType = "class",
                entityId = item.id,
                operation = "delete",
                changedAt = now
            )
        )
    }
}
````

## [12/59] app/src/main/java/com/uep/classhub/data/ClassDatabase.kt

````kotlin
package com.uep.classhub.data

import android.content.Context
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
    version = 5,
    exportSchema = false
)
abstract class ClassDatabase : RoomDatabase() {
    abstract fun classDao(): ClassDao
    abstract fun studentDao(): StudentDao

    companion object {
        @Volatile
        private var INSTANCE: ClassDatabase? = null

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

        fun get(context: Context): ClassDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ClassDatabase::class.java,
                    "classhub.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5
                    )
                    .build().also { INSTANCE = it }
            }
    }
}
````

## [13/59] app/src/main/java/com/uep/classhub/data/ClassEntity.kt

````kotlin
package com.uep.classhub.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "classes")
data class ClassEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subject: String,
    val instructor: String = "",
    val room: String = "",
    val dayOfWeek: Int,          // 1 = Monday ... 7 = Sunday
    val startTime: String,       // "10:00"
    val endTime: String,         // "12:00"
    val notes: String = "",
    val reminderMinutes: Int = 15, // 5, 10, 15, 30, 60; 0 = off
    val professorPhotoPath: String = "", // local cached copy
    val photoUrl: String = ""            // legacy column, kept for DB compatibility
)
````

## [14/59] app/src/main/java/com/uep/classhub/data/ClassRepository.kt

````kotlin
package com.uep.classhub.data

import kotlinx.coroutines.flow.Flow

/**
 * Offline source of truth for classes. Room stores classes in a local SQLite database,
 * so every change works without a network connection. Writes are atomic and recorded
 * in the outbox so a future sync adapter can replay them.
 */
class ClassRepository(private val dao: ClassDao) {

    val allClasses: Flow<List<ClassEntity>> = dao.getAll()

    suspend fun save(item: ClassEntity): Long {
        require(item.subject.isNotBlank()) { "Subject is required." }
        return dao.commit(item, System.currentTimeMillis())
    }

    suspend fun delete(item: ClassEntity) {
        dao.remove(item, System.currentTimeMillis())
        PhotoStore.delete(item.professorPhotoPath)
    }
}
````

## [15/59] app/src/main/java/com/uep/classhub/data/PhotoStore.kt

````kotlin
package com.uep.classhub.data

import android.content.Context
import android.net.Uri
import java.io.File

/** Copies a picked image into app-private storage so it survives restarts. */
object PhotoStore {

    fun save(context: Context, uri: Uri): String? = runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return null
        write(bytes)
    }.getOrNull()

    private fun write(bytes: ByteArray): String {
        val file = File(ClassHubFiles.dir(), "prof_${System.currentTimeMillis()}.jpg")
        file.writeBytes(bytes)
        return file.absolutePath
    }

    fun delete(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }
}

private object ClassHubFiles {
    fun dir(): File = com.uep.classhub.ClassHubApp.instance.filesDir
}
````

## [16/59] app/src/main/java/com/uep/classhub/data/SettingsPreferences.kt

````kotlin
package com.uep.classhub.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** App-wide settings that survive restarts. */
class SettingsPreferences(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(prefs.getInt(KEY_THEME, THEME_SYSTEM))
    val themeMode: StateFlow<Int> = _themeMode

    private val _customSoundPath = MutableStateFlow(prefs.getString(KEY_SOUND, "").orEmpty())
    val customSoundPath: StateFlow<String> = _customSoundPath

    fun setThemeMode(mode: Int) {
        prefs.edit().putInt(KEY_THEME, mode).apply()
        _themeMode.value = mode
    }

    fun setCustomSoundPath(path: String) {
        prefs.edit().putString(KEY_SOUND, path).apply()
        _customSoundPath.value = path
    }

    companion object {
        const val THEME_SYSTEM = 0
        const val THEME_LIGHT = 1
        const val THEME_DARK = 2

        private const val PREFS_NAME = "classhub_settings"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_SOUND = "custom_sound_path"
    }
}
````

## [17/59] app/src/main/java/com/uep/classhub/data/SoundStore.kt

````kotlin
package com.uep.classhub.data

import android.content.Context
import android.net.Uri
import java.io.File

/** Copies a user-picked audio file into app-private storage for reminder sounds. */
object SoundStore {

    fun save(context: Context, uri: Uri): String? = runCatching {
        val file = File(context.applicationContext.filesDir, "reminder_${System.currentTimeMillis()}.mp3")
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        file.absolutePath
    }.getOrNull()

    fun delete(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }
}
````

## [18/59] app/src/main/java/com/uep/classhub/data/StudentDao.kt

````kotlin
package com.uep.classhub.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface StudentDao {

    // ---------- Observables ----------

    @Query(
        "SELECT * FROM tasks ORDER BY CASE WHEN isDone = 1 THEN 1 ELSE 0 END, dueDate, time"
    )
    fun tasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM events ORDER BY date, time")
    fun events(): Flow<List<EventEntity>>

    @Query("SELECT * FROM attendance ORDER BY date DESC, id DESC")
    fun attendance(): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM grades ORDER BY date DESC, id DESC")
    fun grades(): Flow<List<GradeEntity>>

    @Query("SELECT * FROM notes ORDER BY updatedAt DESC")
    fun notes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM study_sessions ORDER BY date DESC, id DESC")
    fun studySessions(): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM change_log ORDER BY changedAt, id")
    fun changeLog(): Flow<List<ChangeLogEntity>>

    // ---------- Snapshot reads (backup / sync) ----------

    @Query("SELECT * FROM tasks ORDER BY id")
    suspend fun allTasksOnce(): List<TaskEntity>

    @Query("SELECT * FROM events ORDER BY id")
    suspend fun allEventsOnce(): List<EventEntity>

    @Query("SELECT * FROM attendance ORDER BY id")
    suspend fun allAttendanceOnce(): List<AttendanceEntity>

    @Query("SELECT * FROM grades ORDER BY id")
    suspend fun allGradesOnce(): List<GradeEntity>

    @Query("SELECT * FROM notes ORDER BY id")
    suspend fun allNotesOnce(): List<NoteEntity>

    @Query("SELECT * FROM study_sessions ORDER BY id")
    suspend fun allStudySessionsOnce(): List<StudySessionEntity>

    @Query("SELECT COUNT(*) FROM change_log WHERE synced = 0")
    suspend fun pendingChangeCount(): Int

    @Query("SELECT * FROM change_log WHERE synced = 0 ORDER BY changedAt, id")
    suspend fun pendingChangesOnce(): List<ChangeLogEntity>

    // ---------- Low-level writes ----------

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(item: TaskEntity): Long

    @Update
    suspend fun updateTask(item: TaskEntity)

    @Delete
    suspend fun deleteTask(item: TaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(item: EventEntity): Long

    @Update
    suspend fun updateEvent(item: EventEntity)

    @Delete
    suspend fun deleteEvent(item: EventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendance(item: AttendanceEntity): Long

    @Delete
    suspend fun deleteAttendance(item: AttendanceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGrade(item: GradeEntity): Long

    @Update
    suspend fun updateGrade(item: GradeEntity)

    @Delete
    suspend fun deleteGrade(item: GradeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(item: NoteEntity): Long

    @Update
    suspend fun updateNote(item: NoteEntity)

    @Delete
    suspend fun deleteNote(item: NoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudySession(item: StudySessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChange(item: ChangeLogEntity): Long

    @Query("UPDATE change_log SET synced = 1 WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<Long>)

    // ---------- Atomic operations with outbox logging ----------

    @Transaction
    suspend fun commitTask(item: TaskEntity, now: Long) {
        val id = if (item.id == 0L) insertTask(item) else {
            updateTask(item)
            item.id
        }
        insertChange(ChangeLogEntity(entityType = "task", entityId = id, operation = "upsert", changedAt = now))
    }

    @Transaction
    suspend fun removeTask(item: TaskEntity, now: Long) {
        deleteTask(item)
        insertChange(ChangeLogEntity(entityType = "task", entityId = item.id, operation = "delete", changedAt = now))
    }

    @Transaction
    suspend fun commitEvent(item: EventEntity, now: Long) {
        val id = if (item.id == 0L) insertEvent(item) else {
            updateEvent(item)
            item.id
        }
        insertChange(ChangeLogEntity(entityType = "event", entityId = id, operation = "upsert", changedAt = now))
    }

    @Transaction
    suspend fun removeEvent(item: EventEntity, now: Long) {
        deleteEvent(item)
        insertChange(ChangeLogEntity(entityType = "event", entityId = item.id, operation = "delete", changedAt = now))
    }

    @Transaction
    suspend fun commitAttendance(item: AttendanceEntity, now: Long) {
        val id = insertAttendance(item)
        insertChange(ChangeLogEntity(entityType = "attendance", entityId = id, operation = "upsert", changedAt = now))
    }

    @Transaction
    suspend fun removeAttendance(item: AttendanceEntity, now: Long) {
        deleteAttendance(item)
        insertChange(ChangeLogEntity(entityType = "attendance", entityId = item.id, operation = "delete", changedAt = now))
    }

    @Transaction
    suspend fun commitGrade(item: GradeEntity, now: Long) {
        val id = insertGrade(item)
        insertChange(ChangeLogEntity(entityType = "grade", entityId = id, operation = "upsert", changedAt = now))
    }

    @Transaction
    suspend fun removeGrade(item: GradeEntity, now: Long) {
        deleteGrade(item)
        insertChange(ChangeLogEntity(entityType = "grade", entityId = item.id, operation = "delete", changedAt = now))
    }

    @Transaction
    suspend fun commitNote(item: NoteEntity, now: Long) {
        val id = if (item.id == 0L) insertNote(item) else {
            updateNote(item)
            item.id
        }
        insertChange(ChangeLogEntity(entityType = "note", entityId = id, operation = "upsert", changedAt = now))
    }

    @Transaction
    suspend fun removeNote(item: NoteEntity, now: Long) {
        deleteNote(item)
        insertChange(ChangeLogEntity(entityType = "note", entityId = item.id, operation = "delete", changedAt = now))
    }

    @Transaction
    suspend fun commitStudySession(item: StudySessionEntity, now: Long) {
        val id = insertStudySession(item)
        insertChange(ChangeLogEntity(entityType = "study_session", entityId = id, operation = "upsert", changedAt = now))
    }

    // ---------- Full snapshot replacement (offline import) ----------

    @Query("DELETE FROM tasks")
    suspend fun clearTasks()

    @Query("DELETE FROM events")
    suspend fun clearEvents()

    @Query("DELETE FROM attendance")
    suspend fun clearAttendance()

    @Query("DELETE FROM grades")
    suspend fun clearGrades()

    @Query("DELETE FROM notes")
    suspend fun clearNotes()

    @Query("DELETE FROM study_sessions")
    suspend fun clearStudySessions()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(items: List<TaskEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(items: List<EventEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendance(items: List<AttendanceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGrades(items: List<GradeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotes(items: List<NoteEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudySessions(items: List<StudySessionEntity>)

    @Transaction
    suspend fun replaceSnapshot(
        tasks: List<TaskEntity>,
        events: List<EventEntity>,
        attendance: List<AttendanceEntity>,
        grades: List<GradeEntity>,
        notes: List<NoteEntity>,
        sessions: List<StudySessionEntity>,
        now: Long
    ) {
        clearTasks()
        clearEvents()
        clearAttendance()
        clearGrades()
        clearNotes()
        clearStudySessions()
        insertTasks(tasks)
        insertEvents(events)
        insertAttendance(attendance)
        insertGrades(grades)
        insertNotes(notes)
        insertStudySessions(sessions)
        insertChange(
            ChangeLogEntity(
                entityType = "snapshot",
                entityId = 0,
                operation = "import",
                changedAt = now
            )
        )
    }
}
````

## [19/59] app/src/main/java/com/uep/classhub/data/StudentEntities.kt

````kotlin
package com.uep.classhub.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Assignments, homework and deadlines. Date format: yyyy-MM-dd. */
@Entity(
    tableName = "tasks",
    indices = [Index(value = ["dueDate", "isDone"], name = "index_tasks_due_done")]
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val subject: String = "",
    val dueDate: String,
    val time: String = "",
    val priority: Int = 1, // 0 = low, 1 = medium, 2 = high
    val isDone: Boolean = false,
    val notes: String = ""
)

/** Exams, holidays and school events shown on the academic calendar. */
@Entity(
    tableName = "events",
    indices = [Index(value = ["date"], name = "index_events_date")]
)
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: String = "Event", // Exam, Holiday, Event or Deadline
    val date: String,
    val time: String = "",
    val important: Boolean = false,
    val notes: String = ""
)

/** Present / absent / late records used by the attendance tracker. */
@Entity(
    tableName = "attendance",
    indices = [Index(value = ["date"], name = "index_attendance_date")]
)
data class AttendanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val subject: String,
    val status: String // Present, Absent or Late
)

/** Assessment results used to calculate averages. */
@Entity(
    tableName = "grades",
    indices = [Index(value = ["subject"], name = "index_grades_subject")]
)
data class GradeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subject: String,
    val assessment: String,
    val score: Double,
    val maxScore: Double,
    val date: String
)

/** Notes saved per subject. */
@Entity(
    tableName = "notes",
    indices = [Index(value = ["subject"], name = "index_notes_subject")]
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subject: String,
    val title: String,
    val body: String,
    val updatedAt: Long = System.currentTimeMillis()
)

/** Completed Pomodoro focus sessions, used by the analytics screen. */
@Entity(
    tableName = "study_sessions",
    indices = [Index(value = ["date"], name = "index_study_sessions_date")]
)
data class StudySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val minutes: Int
)

/** Offline-first outbox: every local change is recorded here for a future sync adapter. */
@Entity(
    tableName = "change_log",
    indices = [Index(value = ["synced", "changedAt"], name = "index_change_log_sync")]
)
data class ChangeLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entityType: String, // task, event, attendance, grade, note, study_session, class
    val entityId: Long,
    val operation: String, // upsert or delete
    val changedAt: Long = System.currentTimeMillis(),
    val synced: Boolean = false
)
````

## [20/59] app/src/main/java/com/uep/classhub/data/StudentRepository.kt

````kotlin
package com.uep.classhub.data

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.format.DateTimeParseException

data class StudentSnapshot(
    val tasks: List<TaskEntity>,
    val events: List<EventEntity>,
    val attendance: List<AttendanceEntity>,
    val grades: List<GradeEntity>,
    val notes: List<NoteEntity>,
    val studySessions: List<StudySessionEntity>
)

/** Offline source of truth for the student planner and analytics. */
class StudentRepository(private val dao: StudentDao) {

    val tasks: Flow<List<TaskEntity>> = dao.tasks()
    val events: Flow<List<EventEntity>> = dao.events()
    val attendance: Flow<List<AttendanceEntity>> = dao.attendance()
    val grades: Flow<List<GradeEntity>> = dao.grades()
    val notes: Flow<List<NoteEntity>> = dao.notes()
    val studySessions: Flow<List<StudySessionEntity>> = dao.studySessions()
    val changeLog: Flow<List<ChangeLogEntity>> = dao.changeLog()

    suspend fun saveTask(item: TaskEntity) {
        val clean = item.copy(
            title = required(item.title, "Title"),
            subject = item.subject.trim(),
            dueDate = isoDate(item.dueDate, "Due date"),
            time = optionalTime(item.time),
            notes = item.notes.trim()
        )
        dao.commitTask(clean, System.currentTimeMillis())
    }

    suspend fun deleteTask(item: TaskEntity) = dao.removeTask(item, System.currentTimeMillis())

    suspend fun saveEvent(item: EventEntity) {
        val clean = item.copy(
            title = required(item.title, "Title"),
            type = required(item.type, "Event type"),
            date = isoDate(item.date, "Date"),
            time = optionalTime(item.time),
            notes = item.notes.trim()
        )
        dao.commitEvent(clean, System.currentTimeMillis())
    }

    suspend fun deleteEvent(item: EventEntity) = dao.removeEvent(item, System.currentTimeMillis())

    suspend fun addAttendance(item: AttendanceEntity) {
        val clean = item.copy(
            date = isoDate(item.date, "Date"),
            subject = item.subject.trim(),
            status = required(item.status, "Status")
        )
        dao.commitAttendance(clean, System.currentTimeMillis())
    }

    suspend fun deleteAttendance(item: AttendanceEntity) =
        dao.removeAttendance(item, System.currentTimeMillis())

    suspend fun addGrade(item: GradeEntity) {
        require(item.score >= 0) { "Score cannot be negative." }
        require(item.maxScore > 0) { "Maximum score must be greater than zero." }
        val clean = item.copy(
            subject = item.subject.trim(),
            assessment = required(item.assessment, "Assessment"),
            date = isoDate(item.date, "Date")
        )
        dao.commitGrade(clean, System.currentTimeMillis())
    }

    suspend fun deleteGrade(item: GradeEntity) = dao.removeGrade(item, System.currentTimeMillis())

    suspend fun saveNote(item: NoteEntity) {
        val clean = item.copy(
            subject = item.subject.trim(),
            title = required(item.title, "Title"),
            body = item.body.trim(),
            updatedAt = System.currentTimeMillis()
        )
        dao.commitNote(clean, System.currentTimeMillis())
    }

    suspend fun deleteNote(item: NoteEntity) = dao.removeNote(item, System.currentTimeMillis())

    suspend fun addStudySession(minutes: Int) {
        require(minutes > 0) { "Study session must be longer than zero minutes." }
        dao.commitStudySession(
            StudySessionEntity(date = today(), minutes = minutes),
            System.currentTimeMillis()
        )
    }

    suspend fun snapshot(): StudentSnapshot = StudentSnapshot(
        tasks = dao.allTasksOnce(),
        events = dao.allEventsOnce(),
        attendance = dao.allAttendanceOnce(),
        grades = dao.allGradesOnce(),
        notes = dao.allNotesOnce(),
        studySessions = dao.allStudySessionsOnce()
    )

    suspend fun replaceSnapshot(snapshot: StudentSnapshot) {
        validateSnapshot(snapshot)
        dao.replaceSnapshot(
            tasks = snapshot.tasks,
            events = snapshot.events,
            attendance = snapshot.attendance,
            grades = snapshot.grades,
            notes = snapshot.notes,
            sessions = snapshot.studySessions,
            now = System.currentTimeMillis()
        )
    }

    private fun validateSnapshot(snapshot: StudentSnapshot) {
        snapshot.tasks.forEach {
            required(it.title, "Task title")
            isoDate(it.dueDate, "Task due date")
        }
        snapshot.events.forEach {
            required(it.title, "Event title")
            isoDate(it.date, "Event date")
        }
        snapshot.attendance.forEach { isoDate(it.date, "Attendance date") }
        snapshot.grades.forEach {
            required(it.assessment, "Assessment")
            require(it.maxScore > 0) { "Maximum score must be greater than zero." }
            isoDate(it.date, "Grade date")
        }
        snapshot.notes.forEach { required(it.title, "Note title") }
        snapshot.studySessions.forEach { isoDate(it.date, "Study session date") }
    }

    private fun required(value: String, label: String): String {
        val trimmed = value.trim()
        require(trimmed.isNotBlank()) { "$label is required." }
        return trimmed
    }

    private fun isoDate(value: String, label: String): String {
        val trimmed = value.trim()
        try {
            LocalDate.parse(trimmed)
        } catch (e: DateTimeParseException) {
            throw IllegalArgumentException("$label must be a date like 2026-12-15.", e)
        }
        return trimmed
    }

    private fun optionalTime(value: String): String {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return ""
        val parts = trimmed.split(":")
        if (parts.size != 2) throw IllegalArgumentException("Time must look like 09:30.")
        val hour = parts[0].toIntOrNull()
        val minute = parts[1].toIntOrNull()
        if (hour == null || minute == null || hour !in 0..23 || minute !in 0..59) {
            throw IllegalArgumentException("Time must look like 09:30.")
        }
        return "%02d:%02d".format(hour, minute)
    }

    companion object {
        fun today(): String = LocalDate.now().toString()
    }
}
````

## [21/59] app/src/main/java/com/uep/classhub/data/SyncRepository.kt

````kotlin
package com.uep.classhub.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import java.io.File

/**
 * A future remote API only needs to implement this interface. The app itself stays
 * fully offline: the built-in destination writes the outbox to app-private storage.
 */
interface SyncDestination {
    suspend fun push(payload: String): Result<Unit>
}

class LocalFileSyncDestination(context: Context) : SyncDestination {
    private val file = File(context.applicationContext.filesDir, "classhub-sync-outbox.json")

    override suspend fun push(payload: String): Result<Unit> = runCatching {
        file.writeText(payload)
    }
}

class SyncRepository(
    private val dao: StudentDao,
    private val studentRepository: StudentRepository,
    private val destination: SyncDestination
) {
    val pendingChanges: Flow<List<ChangeLogEntity>> = dao.changeLog()

    suspend fun pendingCount(): Int = dao.pendingChangeCount()

    /** Flushes the outbox to the offline destination, then marks changes as synced. */
    suspend fun syncOffline(): Result<Int> = runCatching {
        val changes = dao.pendingChangesOnce()
        if (changes.isEmpty()) return@runCatching 0

        val payload = BackupJson.encode(studentRepository.snapshot(), changes)
        destination.push(payload).getOrThrow()
        dao.markSynced(changes.map { it.id })
        changes.size
    }

    suspend fun markAllSynced() {
        val ids = dao.pendingChangesOnce().map { it.id }
        if (ids.isNotEmpty()) dao.markSynced(ids)
    }
}
````

## [22/59] app/src/main/java/com/uep/classhub/data/UserAccount.kt

````kotlin
package com.uep.classhub.data

data class UserAccount(
    val name: String,
    val email: String
)

data class AuthResult(
    val success: Boolean,
    val message: String? = null
) {
    companion object {
        fun ok() = AuthResult(success = true)

        fun error(message: String) = AuthResult(success = false, message = message)
    }
}
````

## [23/59] app/src/main/java/com/uep/classhub/data/UserPreferences.kt

````kotlin
package com.uep.classhub.data

import android.content.Context
import android.os.Build
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Local account store. Accounts stay on this device.
 *
 * Passwords use PBKDF2 with a per-account random salt. Legacy unsalted SHA-256
 * hashes are still accepted once, then transparently upgraded on the next login.
 * Repeated failed logins are throttled locally.
 */
class UserPreferences(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isLoggedIn(): Boolean = prefs.getBoolean(KEY_LOGGED_IN, false)

    fun currentUser(): UserAccount? {
        val email = prefs.getString(KEY_CURRENT_EMAIL, null) ?: return null
        val name = nameFor(email) ?: email.substringBefore('@')
        return UserAccount(name = name, email = email)
    }

    fun signUp(name: String, email: String, password: String): AuthResult {
        val error = validate(name, email, password)
        if (error != null) return AuthResult.error(error)
        if (hasLocalAccount(email)) {
            return AuthResult.error("An account with this email already exists.")
        }
        storeLocalAccount(name, email, password)
        return AuthResult.ok()
    }

    fun login(email: String, password: String): AuthResult {
        val normalizedEmail = normalized(email)
        val lockUntil = prefs.getLong(lockKey(normalizedEmail), 0L)
        if (System.currentTimeMillis() < lockUntil) {
            val seconds = ((lockUntil - System.currentTimeMillis()) / 1000).coerceAtLeast(1)
            return AuthResult.error("Too many attempts. Try again in $seconds seconds.")
        }

        val storedHash = prefs.getString(passwordKey(normalizedEmail), null)
            ?: return AuthResult.error("No account found for this email.")

        val name = nameFor(normalizedEmail)
        if (name == null || !verify(normalizedEmail, password, storedHash)) {
            return registerFailure(normalizedEmail)
        }

        prefs.edit()
            .remove(failedKey(normalizedEmail))
            .remove(lockKey(normalizedEmail))
            .apply()

        if (isLegacyHash(storedHash)) writeCredential(normalizedEmail, password)
        setCurrent(normalizedEmail, name)
        return AuthResult.ok()
    }

    fun storeLocalAccount(name: String, email: String, password: String) {
        val normalizedEmail = normalized(email)
        writeCredential(normalizedEmail, password)
        prefs.edit().putString(nameKey(normalizedEmail), name.trim()).apply()
        setCurrent(normalizedEmail, name.trim())
    }

    fun localAccountName(email: String, password: String): String? {
        val normalizedEmail = normalized(email)
        val storedHash = prefs.getString(passwordKey(normalizedEmail), null) ?: return null
        if (!verify(normalizedEmail, password, storedHash)) return null
        return prefs.getString(nameKey(normalizedEmail), null)
    }

    fun hasLocalAccount(email: String): Boolean =
        prefs.contains(passwordKey(normalized(email)))

    fun nameFor(email: String): String? =
        prefs.getString(nameKey(normalized(email)), null)

    fun markMigrated(email: String) {
        prefs.edit().putBoolean(migratedKey(normalized(email)), true).apply()
    }

    fun isMigrated(email: String): Boolean =
        prefs.getBoolean(migratedKey(normalized(email)), false)

    fun logout() {
        prefs.edit()
            .putBoolean(KEY_LOGGED_IN, false)
            .remove(KEY_CURRENT_EMAIL)
            .apply()
    }

    private fun registerFailure(email: String): AuthResult {
        val attempts = prefs.getInt(failedKey(email), 0) + 1
        if (attempts >= MAX_ATTEMPTS) {
            prefs.edit()
                .putInt(failedKey(email), 0)
                .putLong(lockKey(email), System.currentTimeMillis() + LOCK_DURATION_MS)
                .apply()
            return AuthResult.error("Too many attempts. Try again in ${LOCK_DURATION_MS / 1000} seconds.")
        }
        prefs.edit().putInt(failedKey(email), attempts).apply()
        return AuthResult.error("Incorrect password.")
    }

    private fun writeCredential(email: String, password: String) {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val algorithm = credentialAlgorithm()
        val hash = derive(password, salt, ITERATIONS, algorithm)
        prefs.edit()
            .putString(saltKey(email), Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(algorithmKey(email), algorithm)
            .putInt(iterationsKey(email), ITERATIONS)
            .putString(passwordKey(email), Base64.encodeToString(hash, Base64.NO_WRAP))
            .apply()
    }

    private fun verify(email: String, password: String, storedHash: String): Boolean {
        val encodedSalt = prefs.getString(saltKey(email), null)
        if (encodedSalt == null) {
            // Legacy unsalted SHA-256 account.
            return isLegacyHash(storedHash) && constantTime(legacyHash(password), storedHash)
        }

        val salt = runCatching { Base64.decode(encodedSalt, Base64.NO_WRAP) }.getOrNull()
            ?: return false
        val algorithm = prefs.getString(algorithmKey(email), credentialAlgorithm())!!
        val iterations = prefs.getInt(iterationsKey(email), ITERATIONS)
        val derived = runCatching { derive(password, salt, iterations, algorithm) }.getOrNull()
            ?: return false
        val stored = runCatching { Base64.decode(storedHash, Base64.NO_WRAP) }.getOrNull()
            ?: return false
        return MessageDigest.isEqual(derived, stored)
    }

    private fun derive(password: String, salt: ByteArray, iterations: Int, algorithm: String): ByteArray =
        SecretKeyFactory.getInstance(algorithm)
            .generateSecret(PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS))
            .encoded

    private fun credentialAlgorithm(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) "PBKDF2WithHmacSHA256"
        else "PBKDF2WithHmacSHA1"

    private fun constantTime(a: String, b: String): Boolean =
        MessageDigest.isEqual(a.toByteArray(), b.toByteArray())

    private fun isLegacyHash(value: String): Boolean = LEGACY_HASH.matches(value)

    private fun legacyHash(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray())
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }

    private fun setCurrent(email: String, name: String) {
        prefs.edit()
            .putBoolean(KEY_LOGGED_IN, true)
            .putString(KEY_CURRENT_EMAIL, email)
            .putString(nameKey(email), name)
            .apply()
    }

    private fun validate(name: String, email: String, password: String): String? = when {
        name.isBlank() -> "Please enter your name."
        !EMAIL_PATTERN.matches(email.trim()) -> "Please enter a valid email address."
        password.length < 6 -> "Password must be at least 6 characters."
        else -> null
    }

    private fun normalized(email: String) = email.trim().lowercase()

    private fun nameKey(email: String) = "${KEY_ACCOUNT}${email}:name"
    private fun passwordKey(email: String) = "${KEY_ACCOUNT}${email}:password"
    private fun saltKey(email: String) = "${KEY_ACCOUNT}${email}:salt"
    private fun algorithmKey(email: String) = "${KEY_ACCOUNT}${email}:algorithm"
    private fun iterationsKey(email: String) = "${KEY_ACCOUNT}${email}:iterations"
    private fun migratedKey(email: String) = "${KEY_ACCOUNT}${email}:migrated"
    private fun failedKey(email: String) = "${KEY_ACCOUNT}${email}:failed"
    private fun lockKey(email: String) = "${KEY_ACCOUNT}${email}:locked_until"

    private companion object {
        const val PREFS_NAME = "classhub_auth"
        const val KEY_LOGGED_IN = "logged_in"
        const val KEY_CURRENT_EMAIL = "current_email"
        const val KEY_ACCOUNT = "account_"

        const val SALT_BYTES = 16
        const val KEY_BITS = 256
        const val ITERATIONS = 65_000
        const val MAX_ATTEMPTS = 5
        const val LOCK_DURATION_MS = 60_000L

        val EMAIL_PATTERN = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
        val LEGACY_HASH = Regex("^[0-9a-f]{64}$")
    }
}
````

## [24/59] app/src/main/java/com/uep/classhub/navigation/NavGraph.kt

````kotlin
package com.uep.classhub.navigation

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import com.uep.classhub.AppContainer
import com.uep.classhub.ui.addclass.AddClassScreen
import com.uep.classhub.ui.auth.LoginScreen
import com.uep.classhub.ui.auth.SignUpScreen
import com.uep.classhub.ui.calendar.CalendarScreen
import com.uep.classhub.ui.details.ClassDetailsScreen
import com.uep.classhub.ui.home.HomeScreen
import com.uep.classhub.ui.notifications.NotificationsScreen
import com.uep.classhub.ui.onboarding.OnboardingScreen
import com.uep.classhub.ui.profile.ProfileScreen
import com.uep.classhub.ui.progress.ProgressScreen
import com.uep.classhub.ui.schedule.ScheduleScreen
import com.uep.classhub.ui.tasks.TasksScreen
import com.uep.classhub.ui.timer.StudyTimerScreen

sealed class Screen(val route: String) {
    object Onboarding : Screen("onboarding")
    object Login : Screen("login")
    object SignUp : Screen("signup")
    object Home : Screen("home")
    object Schedule : Screen("schedule")
    object Tasks : Screen("tasks")
    object Progress : Screen("progress")
    object Profile : Screen("profile")
    object AddClass : Screen("add")
    object EditClass : Screen("edit/{id}") {
        fun create(id: Long) = "edit/$id"
    }
    object Details : Screen("details/{id}") {
        fun create(id: Long) = "details/$id"
    }
    object Calendar : Screen("calendar")
    object Timer : Screen("timer")
    object Notifications : Screen("notifications")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassHubBottomBar(navController: NavHostController) {
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route

    val items = listOf(
        Triple(Screen.Home.route, "Home", "🏠"),
        Triple(Screen.Schedule.route, "Schedule", "📅"),
        Triple(Screen.Tasks.route, "Tasks", "✅"),
        Triple(Screen.Progress.route, "Progress", "📊"),
        Triple(Screen.Profile.route, "Profile", "👤")
    )

    NavigationBar {
        items.forEach { (route, label, icon) ->
            NavigationBarItem(
                selected = currentRoute == route,
                onClick = {
                    if (currentRoute != route) {
                        navController.navigate(route) {
                            popUpTo(Screen.Home.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                icon = { Text(icon) },
                label = { Text(label) }
            )
        }
    }
}

@Composable
fun ClassHubNavHost(navController: NavHostController) {
    val context = LocalContext.current
    val authRepository = remember { AppContainer.get(context).authRepository }
    val startDestination = remember {
        if (authRepository.currentUser() != null) Screen.Home.route else Screen.Onboarding.route
    }

    NavHost(navController, startDestination = startDestination) {
        composable(Screen.Onboarding.route) {
            OnboardingScreen(
                onLogin = { navController.navigate(Screen.Login.route) },
                onSignUp = { navController.navigate(Screen.SignUp.route) }
            )
        }

        composable(Screen.Login.route) {
            LoginScreen(
                onBack = { navController.navigateUp() },
                onSignUp = {
                    navController.navigate(Screen.SignUp.route) {
                        launchSingleTop = true
                    }
                },
                onSuccess = { navigateToHomeAfterAuth(navController) }
            )
        }

        composable(Screen.SignUp.route) {
            SignUpScreen(
                onBack = { navController.navigateUp() },
                onLogin = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(Screen.SignUp.route) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onSuccess = { navigateToHomeAfterAuth(navController) }
            )
        }

        composable(Screen.Home.route) { HomeScreen(navController) }
        composable(Screen.Schedule.route) { ScheduleScreen(navController) }
        composable(Screen.Tasks.route) { TasksScreen(navController) }
        composable(Screen.Progress.route) { ProgressScreen(navController) }
        composable(Screen.Profile.route) { ProfileScreen(navController) }
        composable(Screen.Calendar.route) { CalendarScreen(navController) }
        composable(Screen.Timer.route) { StudyTimerScreen(navController) }
        composable(Screen.AddClass.route) { AddClassScreen(navController) }
        composable(Screen.Notifications.route) { NotificationsScreen(navController) }
        composable(Screen.Details.route) { backStack ->
            val id = backStack.arguments?.getString("id")!!.toLong()
            ClassDetailsScreen(navController, id)
        }
        composable(Screen.EditClass.route) { backStack ->
            val id = backStack.arguments?.getString("id")!!.toLong()
            AddClassScreen(navController, editId = id)
        }
    }
}

private fun navigateToHomeAfterAuth(navController: NavHostController) {
    navController.navigate(Screen.Home.route) {
        popUpTo(0) { inclusive = true }
        launchSingleTop = true
    }
}
````

## [25/59] app/src/main/java/com/uep/classhub/reminders/ReminderReceiver.kt

````kotlin
package com.uep.classhub.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.uep.classhub.R
import com.uep.classhub.data.SettingsPreferences
import java.io.File

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val subject = intent.getStringExtra("subject") ?: return
        val room = intent.getStringExtra("room") ?: ""
        val start = intent.getStringExtra("start") ?: ""

        val soundPath = SettingsPreferences(context).customSoundPath.value
            .takeIf { it.isNotBlank() && File(it).exists() }
        val soundUri = soundPath?.let { Uri.fromFile(File(it)) }

        // A unique channel id makes Android apply the newly selected sound.
        val channelId = if (soundPath != null) "class_reminders_${soundPath.hashCode()}" else "class_reminders"
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Class Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                if (soundUri != null) {
                    setSound(
                        soundUri,
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                }
            }
            nm.createNotificationChannel(channel)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Upcoming: $subject")
            .setContentText("Starts at $start · Room $room")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .apply { if (soundUri != null) setSound(soundUri) }
            .build()

        nm.notify(subject.hashCode(), notification)
    }
}
````

## [26/59] app/src/main/java/com/uep/classhub/reminders/ReminderScheduler.kt

````kotlin
package com.uep.classhub.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.uep.classhub.data.ClassEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object ReminderScheduler {

    fun schedule(context: Context, item: ClassEntity) {
        if (item.reminderMinutes <= 0) return

        val trigger = nextOccurrence(item) ?: return
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("subject", item.subject)
            putExtra("room", item.room)
            putExtra("start", item.startTime)
        }
        val pending = PendingIntent.getBroadcast(
            context, item.id.toInt(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
        }
    }

    private fun nextOccurrence(item: ClassEntity): Long? {
        val now = LocalDateTime.now()
        // Find the next date whose dayOfWeek matches (1 = Monday ... 7 = Sunday).
        for (offset in 0..7) {
            val date = LocalDate.now().plusDays(offset.toLong())
            if (date.dayOfWeek.value == item.dayOfWeek) {
                val trigger = date.atTime(LocalTime.parse(item.startTime))
                    .minusMinutes(item.reminderMinutes.toLong())
                if (trigger.isAfter(now)) {
                    return trigger.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                }
            }
        }
        return null
    }

    fun cancel(context: Context, id: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            context, id.toInt(),
            Intent(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(pi)
    }
}
````

## [27/59] app/src/main/java/com/uep/classhub/ui/addclass/AddClassScreen.kt

````kotlin
package com.uep.classhub.ui.addclass

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.uep.classhub.data.ClassEntity
import com.uep.classhub.data.PhotoStore
import com.uep.classhub.navigation.ClassHubBottomBar
import com.uep.classhub.navigation.Screen
import com.uep.classhub.ui.common.BackTopAppBar
import com.uep.classhub.ui.common.ProfessorAvatar
import com.uep.classhub.ui.common.backOrHome
import com.uep.classhub.viewmodel.ClassViewModel

@Composable
fun AddClassScreen(navController: NavHostController, editId: Long? = null) {
    val vm: ClassViewModel = viewModel(factory = ClassViewModel.Factory)
    val ctx = LocalContext.current
    val classes by vm.allClasses.collectAsState()
    val existing = editId?.let { id -> classes.firstOrNull { it.id == id } }

    var subject by remember { mutableStateOf("") }
    var instructor by remember { mutableStateOf("") }
    var room by remember { mutableStateOf("") }
    var photoPath by remember { mutableStateOf("") }
    var day by remember { mutableIntStateOf(1) }
    var start by remember { mutableStateOf("10:00") }
    var end by remember { mutableStateOf("12:00") }
    var reminder by remember { mutableIntStateOf(15) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(existing?.id) {
        existing?.let {
            subject = it.subject
            instructor = it.instructor
            room = it.room
            photoPath = it.professorPhotoPath
            day = it.dayOfWeek
            start = it.startTime
            end = it.endTime
            reminder = it.reminderMinutes
        }
    }

    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            PhotoStore.save(ctx, uri)?.let { path ->
                if (photoPath.isNotBlank() && path != photoPath) PhotoStore.delete(photoPath)
                photoPath = path
            }
        }
    }

    val days = listOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")
    val intervals = listOf(0 to "Off", 5 to "5m", 10 to "10m", 15 to "15m", 30 to "30m", 60 to "1h")

    Scaffold(
        topBar = {
            BackTopAppBar(
                title = if (editId == null) "Add Class" else "Edit Class",
                onBack = { navController.backOrHome() }
            )
        },
        bottomBar = {
            if (editId == null) ClassHubBottomBar(navController)
        }
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SectionCard(
                title = "Professor photo",
                subtitle = "Add a picture so the class is easier to recognize."
            ) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    ProfessorAvatar(photoPath, instructor, size = 64.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        FilledTonalButton(onClick = { pickPhoto.launch("image/*") }) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (photoPath.isBlank()) "Choose photo" else "Change photo")
                        }
                        if (photoPath.isNotBlank()) {
                            TextButton(onClick = {
                                PhotoStore.delete(photoPath)
                                photoPath = ""
                            }) {
                                Text("Remove")
                            }
                        }
                    }
                }
            }

            SectionCard(title = "Class details") {
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it; error = null },
                    label = { Text("Subject / Course") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = instructor,
                    onValueChange = { instructor = it },
                    label = { Text("Professor / Instructor") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("Room / Location") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }

            SectionCard(title = "Schedule") {
                Text("Day", style = MaterialTheme.typography.labelLarge)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    days.forEach { (value, label) ->
                        FilterChip(
                            selected = day == value,
                            onClick = { day = value },
                            label = { Text(label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = start,
                        onValueChange = { start = it },
                        label = { Text("Start (HH:MM)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = end,
                        onValueChange = { end = it },
                        label = { Text("End (HH:MM)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
            }

            SectionCard(title = "Reminder") {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    intervals.forEach { (min, label) ->
                        FilterChip(
                            selected = reminder == min,
                            onClick = { reminder = min },
                            label = { Text(label) }
                        )
                    }
                }
            }

            Button(
                onClick = {
                    if (subject.isBlank()) {
                        error = "Please enter a subject before saving."
                        return@Button
                    }
                    val item = ClassEntity(
                        id = editId ?: 0L,
                        subject = subject.trim(),
                        instructor = instructor.trim(),
                        room = room.trim(),
                        dayOfWeek = day,
                        startTime = start,
                        endTime = end,
                        reminderMinutes = reminder,
                        professorPhotoPath = photoPath
                    )
                    vm.save(item, ctx) { savedId ->
                        if (editId == null) {
                            navController.navigate(Screen.Details.create(savedId)) {
                                popUpTo(Screen.AddClass.route) { inclusive = true }
                            }
                        } else {
                            navController.popBackStack()
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(if (editId == null) "Save Class" else "Save Changes")
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            content()
        }
    }
}
````

## [28/59] app/src/main/java/com/uep/classhub/ui/auth/LoginScreen.kt

````kotlin
package com.uep.classhub.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uep.classhub.ui.common.BackTopAppBar
import com.uep.classhub.viewmodel.AuthViewModel

@Composable
fun LoginScreen(
    onBack: () -> Unit,
    onSignUp: () -> Unit,
    onSuccess: () -> Unit,
    authViewModel: AuthViewModel = viewModel(factory = AuthViewModel.Factory)
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val isBusy by authViewModel.isBusy.collectAsState()

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = { BackTopAppBar(title = "Log in", onBack = onBack) }
        ) { pad ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                ) {
                    Column(
                        Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("Welcome back 👋", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "Log in to continue to ClassHub.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it; error = null },
                            label = { Text("Email") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it; error = null },
                            label = { Text("Password") },
                            singleLine = true,
                            visualTransformation = if (passwordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                val icon = if (passwordVisible) {
                                    Icons.Filled.VisibilityOff
                                } else {
                                    Icons.Filled.Visibility
                                }
                                val description = if (passwordVisible) {
                                    "Hide password"
                                } else {
                                    "Show password"
                                }
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(imageVector = icon, contentDescription = description)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        error?.let {
                            Text(
                                text = it,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        Spacer(Modifier.height(4.dp))

                        Button(
                            onClick = {
                                authViewModel.login(email, password) { result ->
                                    if (result.success) onSuccess() else error = result.message
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text(if (isBusy) "Please wait..." else "Log in")
                        }

                        TextButton(
                            onClick = onSignUp,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text("Don't have an account? Create one")
                        }
                    }
                }
            }
        }
    }
}
````

## [29/59] app/src/main/java/com/uep/classhub/ui/auth/SignUpScreen.kt

````kotlin
package com.uep.classhub.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uep.classhub.ui.common.BackTopAppBar
import com.uep.classhub.viewmodel.AuthViewModel

@Composable
fun SignUpScreen(
    onBack: () -> Unit,
    onLogin: () -> Unit,
    onSuccess: () -> Unit,
    authViewModel: AuthViewModel = viewModel(factory = AuthViewModel.Factory)
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val isBusy by authViewModel.isBusy.collectAsState()

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = { BackTopAppBar(title = "Create account", onBack = onBack) }
        ) { pad ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                ) {
                    Column(
                        Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Create your account ✨", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "Start organizing your class schedule in a few taps.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it; error = null },
                            label = { Text("Full name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it; error = null },
                            label = { Text("Email") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it; error = null },
                            label = { Text("Password") },
                            singleLine = true,
                            visualTransformation = if (passwordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                val icon = if (passwordVisible) {
                                    Icons.Filled.VisibilityOff
                                } else {
                                    Icons.Filled.Visibility
                                }
                                val description = if (passwordVisible) {
                                    "Hide password"
                                } else {
                                    "Show password"
                                }
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(imageVector = icon, contentDescription = description)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = confirmPassword,
                            onValueChange = { confirmPassword = it; error = null },
                            label = { Text("Confirm password") },
                            singleLine = true,
                            visualTransformation = if (confirmPasswordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                val icon = if (confirmPasswordVisible) {
                                    Icons.Filled.VisibilityOff
                                } else {
                                    Icons.Filled.Visibility
                                }
                                val description = if (confirmPasswordVisible) {
                                    "Hide password"
                                } else {
                                    "Show password"
                                }
                                IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                                    Icon(imageVector = icon, contentDescription = description)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        error?.let {
                            Text(
                                text = it,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        Spacer(Modifier.height(4.dp))

                        Button(
                            onClick = {
                                if (password != confirmPassword) {
                                    error = "Passwords do not match."
                                    return@Button
                                }
                                authViewModel.signUp(name, email, password) { result ->
                                    if (result.success) onSuccess() else error = result.message
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text(if (isBusy) "Please wait..." else "Create account")
                        }

                        TextButton(
                            onClick = onLogin,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text("Already have an account? Log in")
                        }
                    }
                }
            }
        }
    }
}
````

## [30/59] app/src/main/java/com/uep/classhub/ui/calendar/CalendarScreen.kt

````kotlin
package com.uep.classhub.ui.calendar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.uep.classhub.data.EventEntity
import com.uep.classhub.ui.common.BackTopAppBar
import com.uep.classhub.ui.common.SectionCard
import com.uep.classhub.ui.common.backOrHome
import com.uep.classhub.ui.tasks.EventDialog
import com.uep.classhub.ui.tasks.countdownLabel
import com.uep.classhub.viewmodel.StudentViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

private val weekdayHeaders = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

@Composable
fun CalendarScreen(navController: NavHostController) {
    val vm: StudentViewModel = viewModel(factory = StudentViewModel.Factory)
    val events by vm.events.collectAsState()
    val tasks by vm.tasks.collectAsState()

    var weekView by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    var eventDialog by remember { mutableStateOf<EventEntity?>(null) }
    var showEventDialog by remember { mutableStateOf(false) }

    val month = YearMonth.from(selected)
    val today = LocalDate.now()

    Scaffold(
        topBar = {
            BackTopAppBar(
                title = "Academic Calendar",
                onBack = { navController.backOrHome() }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                eventDialog = null
                showEventDialog = true
            }) {
                Icon(Icons.Default.Add, contentDescription = "Add event")
            }
        }
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !weekView,
                        onClick = { weekView = false },
                        label = { Text("Month") }
                    )
                    FilterChip(
                        selected = weekView,
                        onClick = { weekView = true },
                        label = { Text("Week") }
                    )
                }
            }

            if (weekView) {
                val monday = selected.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                items((0..6).map { monday.plusDays(it.toLong()) }) { date ->
                    DaySection(
                        title = fullDate(date),
                        events = events.filter { it.date == date.toString() },
                        tasks = tasks.filter { it.dueDate == date.toString() },
                        vm = vm
                    )
                }
            } else {
                item {
                    SectionCard(
                        title = "${month.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${month.year}"
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { selected = selected.minusMonths(1) }) {
                                Icon(Icons.Default.ChevronLeft, contentDescription = "Previous month")
                            }
                            Text(
                                "Tap a date to see exams, events and deadlines",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center
                            )
                            IconButton(onClick = { selected = selected.plusMonths(1) }) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "Next month")
                            }
                        }

                        Row {
                            weekdayHeaders.forEach { label ->
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        val offset = month.atDay(1).dayOfWeek.value - 1
                        val cells: List<LocalDate?> =
                            List(offset) { null } +
                                (1..month.lengthOfMonth()).map { month.atDay(it) }
                        val padded = cells + List((7 - cells.size % 7) % 7) { null }
                        padded.chunked(7).forEach { week ->
                            Row {
                                week.forEach { date ->
                                    DayCell(
                                        date = date,
                                        selected = date == selected,
                                        isToday = date == today,
                                        hasEvent = date?.let { d -> events.any { it.date == d.toString() } } ?: false,
                                        important = date?.let { d -> events.any { it.date == d.toString() && it.important } } ?: false,
                                        hasTask = date?.let { d -> tasks.any { it.dueDate == d.toString() && !it.isDone } } ?: false,
                                        onClick = { if (date != null) selected = date },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    DaySection(
                        title = fullDate(selected),
                        events = events.filter { it.date == selected.toString() },
                        tasks = tasks.filter { it.dueDate == selected.toString() },
                        vm = vm
                    )
                }
            }

            item {
                SectionCard("Upcoming deadlines", "Assignments and homework due soon") {
                    val upcoming = vm.upcomingDeadlines().take(5)
                    if (upcoming.isEmpty()) {
                        Text(
                            "Nothing due soon.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        upcoming.forEach { task ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(task.title, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        vm.prettyDate(task.dueDate),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(countdownLabel(task.dueDate), style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showEventDialog) {
        EventDialog(
            initial = eventDialog,
            onDismiss = { showEventDialog = false },
            onSave = { event -> vm.saveEvent(event); showEventDialog = false }
        )
    }
}

@Composable
private fun DayCell(
    date: LocalDate?,
    selected: Boolean,
    isToday: Boolean,
    hasEvent: Boolean,
    important: Boolean,
    hasTask: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val container = when {
        selected -> MaterialTheme.colorScheme.primaryContainer
        isToday -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    Card(
        modifier = modifier.padding(2.dp).then(if (date != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.cardColors(containerColor = container)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (date != null) {
                Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.bodyMedium)
                Text(
                    when {
                        important -> "⭐"
                        hasEvent -> "🔵"
                        hasTask -> "🟣"
                        else -> " "
                    },
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
private fun DaySection(
    title: String,
    events: List<EventEntity>,
    tasks: List<com.uep.classhub.data.TaskEntity>,
    vm: StudentViewModel
) {
    SectionCard(title, subtitle = "Exams, holidays, events and deadlines") {
        if (events.isEmpty() && tasks.isEmpty()) {
            Text(
                "Nothing scheduled for this day.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            events.forEach { event ->
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small
                ) {
                    ListItem(
                        leadingContent = { Text(if (event.important) "⭐" else "📌") },
                        headlineContent = { Text(event.title) },
                        supportingContent = {
                            Text("${event.type}${if (event.time.isNotBlank()) " · ${event.time}" else ""}")
                        }
                    )
                }
            }
            tasks.forEach { task ->
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small
                ) {
                    ListItem(
                        leadingContent = { Text(if (task.isDone) "✅" else "📝") },
                        headlineContent = { Text(task.title) },
                        supportingContent = { Text("Deadline${if (task.time.isNotBlank()) " · ${task.time}" else ""}") }
                    )
                }
            }
        }
    }
}

private fun fullDate(date: LocalDate): String {
    val day = date.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
    val month = date.month.name.lowercase().replaceFirstChar { it.uppercase() }
    return "$day, ${date.dayOfMonth} $month"
}
````

## [31/59] app/src/main/java/com/uep/classhub/ui/common/AppBars.kt

````kotlin
package com.uep.classhub.ui.common

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Top app bar used by every screen that needs a visible back button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackTopAppBar(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {}
) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back"
                )
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            actionIconContentColor = MaterialTheme.colorScheme.onSurface
        )
    )
}
````

## [32/59] app/src/main/java/com/uep/classhub/ui/common/CommonUi.kt

````kotlin
package com.uep.classhub.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun SectionCard(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            content()
        }
    }
}

@Composable
fun StatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.headlineSmall)
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun EmptyState(emoji: String, title: String, message: String) {
    Column(
        Modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(emoji, style = MaterialTheme.typography.displaySmall)
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
            message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
````

## [33/59] app/src/main/java/com/uep/classhub/ui/common/NavUtils.kt

````kotlin
package com.uep.classhub.ui.common

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.navigation.NavHostController
import com.uep.classhub.navigation.Screen

/** Goes back when possible; otherwise lands on Home so the button is never a no-op. */
fun NavHostController.backOrHome() {
    if (previousBackStackEntry != null) {
        navigateUp()
    } else {
        navigate(Screen.Home.route) { launchSingleTop = true }
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
````

## [34/59] app/src/main/java/com/uep/classhub/ui/common/ProfessorAvatar.kt

````kotlin
package com.uep.classhub.ui.common

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Shows the professor's locally saved photo, or an initials fallback. */
@Composable
fun ProfessorAvatar(
    photoPath: String?,
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp
) {
    val localBitmap = remember(photoPath) {
        photoPath?.takeIf { it.isNotBlank() }?.let { path ->
            runCatching { BitmapFactory.decodeFile(path) }.getOrNull()?.asImageBitmap()
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        if (localBitmap != null) {
            Image(
                bitmap = localBitmap,
                contentDescription = "Professor photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = name.trim().take(1).uppercase().ifBlank { "?" },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}
````

## [35/59] app/src/main/java/com/uep/classhub/ui/details/ClassDetailsScreen.kt

````kotlin
package com.uep.classhub.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.uep.classhub.navigation.Screen
import com.uep.classhub.ui.common.BackTopAppBar
import com.uep.classhub.ui.common.ProfessorAvatar
import com.uep.classhub.ui.common.backOrHome
import com.uep.classhub.viewmodel.ClassViewModel

@Composable
fun ClassDetailsScreen(navController: NavHostController, id: Long) {
    val vm: ClassViewModel = viewModel(factory = ClassViewModel.Factory)
    val ctx = LocalContext.current
    val classes by vm.allClasses.collectAsState()
    val item = classes.firstOrNull { it.id == id } ?: return

    Scaffold(
        topBar = {
            BackTopAppBar(
                title = item.subject,
                onBack = { navController.backOrHome() }
            )
        }
    ) { pad ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.secondary
                            )
                        ),
                        MaterialTheme.shapes.extraLarge
                    )
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(96.dp).background(Color.White.copy(alpha = 0.15f), CircleShape)) {
                        ProfessorAvatar(
                            photoPath = item.professorPhotoPath,
                            name = item.instructor,
                            modifier = Modifier.padding(8.dp).fillMaxWidth(),
                            size = 80.dp
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        item.subject,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                    if (item.instructor.isNotBlank()) {
                        Text(item.instructor, color = Color.White.copy(alpha = 0.85f))
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = {}, enabled = false, label = { Text(dayName(item.dayOfWeek)) })
                AssistChip(onClick = {}, enabled = false, label = { Text("${item.startTime} – ${item.endTime}") })
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DetailRow("Room", item.room)
                    DetailRow("Instructor", item.instructor)
                    DetailRow("Reminder", if (item.reminderMinutes == 0) "Off" else "${item.reminderMinutes} minutes before")
                }
            }

            FilledTonalButton(
                onClick = { navController.navigate(Screen.EditClass.create(item.id)) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(Icons.Default.Edit, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text("Edit Class")
            }

            OutlinedButton(
                onClick = { vm.delete(item, ctx); navController.popBackStack() },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Delete Class")
            }

            Text(
                "Tip: you can change the professor photo from Edit Class.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(value.ifBlank { "Not set" }, style = MaterialTheme.typography.bodyLarge)
    }
}

private fun dayName(day: Int): String = when (day) {
    1 -> "Monday"
    2 -> "Tuesday"
    3 -> "Wednesday"
    4 -> "Thursday"
    5 -> "Friday"
    6 -> "Saturday"
    7 -> "Sunday"
    else -> "Unknown"
}
````

## [36/59] app/src/main/java/com/uep/classhub/ui/home/HomeScreen.kt

````kotlin
package com.uep.classhub.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.uep.classhub.data.ClassEntity
import com.uep.classhub.navigation.ClassHubBottomBar
import com.uep.classhub.navigation.Screen
import com.uep.classhub.ui.common.BackTopAppBar
import com.uep.classhub.ui.common.ProfessorAvatar
import com.uep.classhub.ui.common.SectionCard
import com.uep.classhub.ui.common.findActivity
import com.uep.classhub.ui.tasks.countdownLabel
import com.uep.classhub.viewmodel.AuthViewModel
import com.uep.classhub.viewmodel.ClassViewModel
import com.uep.classhub.viewmodel.StudentViewModel
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

@Composable
fun HomeScreen(navController: NavHostController) {
    val vm: ClassViewModel = viewModel(factory = ClassViewModel.Factory)
    val studentVm: StudentViewModel = viewModel(factory = StudentViewModel.Factory)
    val authVm: AuthViewModel = viewModel(factory = AuthViewModel.Factory)
    val allClasses by vm.allClasses.collectAsState()
    val tasks by studentVm.tasks.collectAsState()
    val events by studentVm.events.collectAsState()
    val user by authVm.currentUser.collectAsState()
    val context = LocalContext.current

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = LocalDateTime.now()
        }
    }

    val nextMoment = nextClassMoment(allClasses, now)
    val next = nextMoment?.first
    val todayClasses = allClasses.filter { it.dayOfWeek == now.dayOfWeek.value }
        .sortedBy { it.startTime }
    val displayName = user?.name?.substringBefore(' ') ?: user?.email ?: "there"
    val todayTasks = tasks.filter { it.dueDate == now.toLocalDate().toString() }
    val doneToday = todayTasks.count { it.isDone }
    val progress = if (todayTasks.isEmpty()) 0f else doneToday.toFloat() / todayTasks.size
    val pending = studentVm.pendingTasks().take(4)
    val exams = studentVm.upcomingExams().take(3)

    Scaffold(
        topBar = {
            BackTopAppBar(
                title = "Good morning, $displayName 👋",
                onBack = { context.findActivity()?.finish() }
            )
        },
        bottomBar = { ClassHubBottomBar(navController) }
    ) { pad ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary
                                )
                            ),
                            RoundedCornerShape(28.dp)
                        )
                        .padding(24.dp)
                ) {
                    Column {
                        Text(
                            "NEXT CLASS",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            next?.subject ?: "No upcoming class",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                        if (next != null) {
                            Spacer(Modifier.height(12.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AssistChip(
                                    onClick = {},
                                    enabled = false,
                                    label = {
                                        Text(
                                            countdownUntil(now, nextMoment!!.second),
                                            color = Color.White
                                        )
                                    }
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "${next.startTime} · ${next.room.ifBlank { "Room not set" }}",
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            item {
                SectionCard(
                    title = "Daily progress",
                    subtitle = if (todayTasks.isEmpty()) {
                        "No tasks due today. Add one in the Tasks tab."
                    } else {
                        "$doneToday of ${todayTasks.size} task${if (todayTasks.size == 1) "" else "s"} completed today"
                    }
                ) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(8.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { navController.navigate(Screen.Calendar.route) }) {
                            Text("Calendar")
                        }
                        TextButton(onClick = { navController.navigate(Screen.Tasks.route) }) {
                            Text("Tasks")
                        }
                        TextButton(onClick = { navController.navigate(Screen.Timer.route) }) {
                            Text("Study timer")
                        }
                    }
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Today's Classes", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${todayClasses.size} class${if (todayClasses.size == 1) "" else "es"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (todayClasses.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("☕", style = MaterialTheme.typography.displaySmall)
                            Spacer(Modifier.height(8.dp))
                            Text("No classes today", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Enjoy the free time or add a new class.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(todayClasses, key = { it.id }) { c ->
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    onClick = { navController.navigate(Screen.Details.create(c.id)) }
                ) {
                    ListItem(
                        leadingContent = {
                            ProfessorAvatar(
                                photoPath = c.professorPhotoPath,
                                name = c.instructor,
                                size = 48.dp
                            )
                        },
                        headlineContent = { Text(c.subject, style = MaterialTheme.typography.titleMedium) },
                        supportingContent = {
                            Text("${c.startTime}–${c.endTime} · ${c.room.ifBlank { "Room not set" }}")
                        },
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                        }
                    )
                }
            }

            item {
                SectionCard("Pending assignments", "Assignments and homework due soon") {
                    if (pending.isEmpty()) {
                        Text(
                            "You're all caught up.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        pending.forEach { task ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(task.title, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "${task.subject.ifBlank { "General" }} · ${studentVm.prettyDate(task.dueDate)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(countdownLabel(task.dueDate), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    TextButton(onClick = { navController.navigate(Screen.Tasks.route) }) {
                        Text("Open tasks")
                    }
                }
            }

            item {
                SectionCard("Upcoming exams", "Exam countdown") {
                    if (exams.isEmpty()) {
                        Text(
                            "No exams on the calendar yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        exams.forEach { exam ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(exam.title, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        studentVm.prettyDate(exam.date),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(countdownLabel(exam.date), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    TextButton(onClick = { navController.navigate(Screen.Calendar.route) }) {
                        Text("Open calendar")
                    }
                }
            }

            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}

private fun nextClassMoment(
    classes: List<ClassEntity>,
    now: LocalDateTime
): Pair<ClassEntity, LocalDateTime>? {
    var best: Pair<ClassEntity, LocalDateTime>? = null
    classes.forEach { item ->
        val start = runCatching { LocalTime.parse(item.startTime) }.getOrNull() ?: return@forEach
        for (offset in 0..7) {
            val date = now.toLocalDate().plusDays(offset.toLong())
            if (date.dayOfWeek.value != item.dayOfWeek) continue
            val candidate = LocalDateTime.of(date, start)
            if (candidate.isAfter(now) && (best == null || candidate.isBefore(best!!.second))) {
                best = item to candidate
            }
            break
        }
    }
    return best
}

private fun countdownUntil(now: LocalDateTime, target: LocalDateTime): String {
    val duration = Duration.between(now, target)
    if (duration.isNegative) return "Now"
    val hours = duration.toHours()
    val minutes = duration.minusHours(hours).toMinutes()
    val seconds = duration.minusMinutes(duration.toMinutes()).seconds
    return when {
        hours > 0 -> "in ${hours}h ${minutes}m"
        minutes > 0 -> "in ${minutes}m ${seconds}s"
        else -> "in ${seconds}s"
    }
}
````

## [37/59] app/src/main/java/com/uep/classhub/ui/notifications/NotificationsScreen.kt

````kotlin
package com.uep.classhub.ui.notifications

import android.media.MediaPlayer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.uep.classhub.AppContainer
import com.uep.classhub.data.SoundStore
import com.uep.classhub.navigation.ClassHubBottomBar
import com.uep.classhub.ui.common.BackTopAppBar
import com.uep.classhub.ui.common.backOrHome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun NotificationsScreen(navController: NavHostController) {
    val ctx = LocalContext.current
    val settings = remember { AppContainer.get(ctx.applicationContext).settingsPreferences }
    val soundPath by settings.customSoundPath.collectAsState()
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }

    val pickSound = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            val path = SoundStore.save(ctx, uri)
            withContext(Dispatchers.Main) {
                if (path == null) {
                    error = "Could not read that sound. Try another audio file."
                } else {
                    val old = settings.customSoundPath.value
                    settings.setCustomSoundPath(path)
                    SoundStore.delete(old)
                    error = null
                }
            }
        }
    }

    Scaffold(
        topBar = {
            BackTopAppBar(
                title = "Notifications",
                onBack = { navController.backOrHome() }
            )
        },
        bottomBar = { ClassHubBottomBar(navController) }
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Stay on top of your day", style = MaterialTheme.typography.headlineSmall)

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Reminder sound", style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (soundPath.isBlank()) "Default notification sound" else File(soundPath).name,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        "Pick an audio file from your device. Class reminders will use it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { pickSound.launch("audio/*") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (soundPath.isBlank()) "Choose sound" else "Change sound")
                        }
                        if (soundPath.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    val old = soundPath
                                    settings.setCustomSoundPath("")
                                    SoundStore.delete(old)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Use default")
                            }
                        }
                    }
                    if (soundPath.isNotBlank()) {
                        Button(
                            onClick = {
                                runCatching {
                                    val player = MediaPlayer.create(ctx, Uri.fromFile(File(soundPath)))
                                    player?.setOnCompletionListener { it.release() }
                                    player?.start()
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Preview sound")
                        }
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("🔔", modifier = Modifier.size(56.dp), style = MaterialTheme.typography.displaySmall)
                    Text("All caught up!", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Upcoming class reminders will appear here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
````

## [38/59] app/src/main/java/com/uep/classhub/ui/onboarding/OnboardingScreen.kt

````kotlin
package com.uep.classhub.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun OnboardingScreen(
    onLogin: () -> Unit,
    onSignUp: () -> Unit
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier
                    .size(120.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("🎓", style = MaterialTheme.typography.displayMedium)
            }

            Spacer(Modifier.height(28.dp))

            Text(
                text = "Welcome to ClassHub",
                style = MaterialTheme.typography.headlineLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Keep track of your classes, your professor, and never miss a reminder.",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 16.dp)
            )

            Spacer(Modifier.height(16.dp))

            Button(onClick = onLogin, modifier = Modifier.fillMaxWidth(0.7f).height(56.dp)) {
                Text("Log in")
            }
            Spacer(Modifier.height(12.dp))
            FilledTonalButton(onClick = onSignUp, modifier = Modifier.fillMaxWidth(0.7f).height(56.dp)) {
                Text("Create account")
            }
        }
    }
}
````

## [39/59] app/src/main/java/com/uep/classhub/ui/profile/ProfileScreen.kt

````kotlin
package com.uep.classhub.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.uep.classhub.AppContainer
import com.uep.classhub.data.SettingsPreferences
import com.uep.classhub.navigation.ClassHubBottomBar
import com.uep.classhub.navigation.Screen
import com.uep.classhub.ui.common.BackTopAppBar
import com.uep.classhub.ui.common.backOrHome
import com.uep.classhub.viewmodel.AuthViewModel
import com.uep.classhub.viewmodel.DataViewModel

@Composable
fun ProfileScreen(navController: NavHostController) {
    val authVm: AuthViewModel = viewModel(factory = AuthViewModel.Factory)
    val user by authVm.currentUser.collectAsState()
    val ctx = LocalContext.current
    val settings = remember { AppContainer.get(ctx.applicationContext).settingsPreferences }
    val themeMode by settings.themeMode.collectAsState()
    val dataVm: DataViewModel = viewModel(factory = DataViewModel.Factory)
    val pendingChanges by dataVm.pendingCount.collectAsState()
    val dataStatus by dataVm.status.collectAsState()

    Scaffold(
        topBar = {
            BackTopAppBar(
                title = "Profile",
                onBack = { navController.backOrHome() }
            )
        },
        bottomBar = { ClassHubBottomBar(navController) }
    ) { pad ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pad).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.tertiary
                            )
                        ),
                        MaterialTheme.shapes.extraLarge
                    )
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(88.dp).background(Color.White.copy(alpha = 0.18f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            (user?.name?.firstOrNull() ?: 'G').uppercase(),
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(user?.name ?: "Guest", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                    Text(
                        user?.email ?: "Not signed in",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Account", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Signed in with ${user?.email ?: "a local account"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Choose how ClassHub looks.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            SettingsPreferences.THEME_SYSTEM to "System",
                            SettingsPreferences.THEME_LIGHT to "Light",
                            SettingsPreferences.THEME_DARK to "Dark"
                        ).forEach { (mode, label) ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { settings.setThemeMode(mode) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Tools & preferences", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { navController.navigate(Screen.Calendar.route) }) {
                        Text("Academic calendar")
                    }
                    TextButton(onClick = { navController.navigate(Screen.Timer.route) }) {
                        Text("Study timer")
                    }
                    TextButton(onClick = { navController.navigate(Screen.Notifications.route) }) {
                        Text("Notification preferences")
                    }
                    TextButton(onClick = { navController.navigate(Screen.Tasks.route) }) {
                        Text("Tasks & notes")
                    }
                    TextButton(onClick = { navController.navigate(Screen.Progress.route) }) {
                        Text("Attendance & grades")
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Offline data", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "$pendingChanges local change${if (pendingChanges == 1) "" else "s"} waiting to be flushed. The app needs no internet connection.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = { dataVm.syncOffline() }) {
                        Text("Flush changes offline")
                    }
                    if (dataStatus != null) {
                        Text(
                            dataStatus!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Button(
                onClick = {
                    authVm.logout()
                    navController.navigate(Screen.Onboarding.route) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Log out")
            }
        }
    }
}
````

## [40/59] app/src/main/java/com/uep/classhub/ui/progress/ProgressScreen.kt

````kotlin
package com.uep.classhub.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.uep.classhub.data.AttendanceEntity
import com.uep.classhub.data.GradeEntity
import com.uep.classhub.navigation.ClassHubBottomBar
import com.uep.classhub.ui.common.BackTopAppBar
import com.uep.classhub.ui.common.SectionCard
import com.uep.classhub.ui.common.StatTile
import com.uep.classhub.ui.common.backOrHome
import com.uep.classhub.viewmodel.ClassViewModel
import com.uep.classhub.viewmodel.StudentViewModel
import java.time.LocalDate

private val attendanceStatuses = listOf("Present", "Absent", "Late")

@Composable
fun ProgressScreen(navController: NavHostController) {
    val vm: StudentViewModel = viewModel(factory = StudentViewModel.Factory)
    val classVm: ClassViewModel = viewModel(factory = ClassViewModel.Factory)
    val attendance by vm.attendance.collectAsState()
    val grades by vm.grades.collectAsState()
    val classes by classVm.allClasses.collectAsState()

    val stats = vm.attendanceStats()
    val average = vm.gradeAverage()
    val recommendations = vm.studyRecommendations(classes)

    var showAttendanceDialog by remember { mutableStateOf(false) }
    var showGradeDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            BackTopAppBar(
                title = "Progress",
                onBack = { navController.backOrHome() },
                actions = {
                    TextButton(onClick = { navController.navigate("timer") }) {
                        Text("Study timer")
                    }
                }
            )
        },
        bottomBar = { ClassHubBottomBar(navController) }
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                SectionCard("Academic Progress Analytics", "Your week at a glance") {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatTile("${stats.percentage}%", "Attendance", Modifier.weight(1f))
                        StatTile("${vm.completedTasks()}", "Assignments done", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatTile("${vm.studyHoursThisWeek()}h", "Study hours", Modifier.weight(1f))
                        StatTile("${vm.upcomingDeadlines().size}", "Upcoming deadlines", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatTile(
                            average?.let { "$it%" } ?: "—",
                            "Academic performance",
                            Modifier.weight(1f)
                        )
                        StatTile(
                            "${classes.size}",
                            "Classes per week",
                            Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                SectionCard(
                    "Attendance Tracker",
                    "Present ${stats.present} · Late ${stats.late} · Absent ${stats.absent} this week"
                ) {
                    OutlinedButton(onClick = { showAttendanceDialog = true }) {
                        Text("Add attendance record")
                    }
                    if (attendance.isEmpty()) {
                        Text(
                            "No attendance records yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        attendance.take(8).forEach { record ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${vm.prettyDate(record.date)} · ${record.subject.ifBlank { "Class" }}")
                                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                    Text(
                                        record.status,
                                        color = when (record.status) {
                                            "Present" -> MaterialTheme.colorScheme.primary
                                            "Late" -> MaterialTheme.colorScheme.tertiary
                                            else -> MaterialTheme.colorScheme.error
                                        },
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    IconButton(onClick = { vm.deleteAttendance(record) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete record")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionCard(
                    "Grade Tracker",
                    average?.let { "Your average is $it%" } ?: "Add assessments to calculate your average"
                ) {
                    OutlinedButton(onClick = { showGradeDialog = true }) {
                        Text("Add grade")
                    }
                    if (grades.isEmpty()) {
                        Text(
                            "No grades recorded yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        grades.take(8).forEach { grade ->
                            val percent = if (grade.maxScore > 0) (grade.score * 100 / grade.maxScore).toInt() else 0
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(grade.assessment, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "${grade.subject.ifBlank { "General" }} · ${vm.prettyDate(grade.date)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                    Text("$percent%", style = MaterialTheme.typography.titleMedium)
                                    IconButton(onClick = { vm.deleteGrade(grade) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete grade")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionCard("Study Timer", "Pomodoro sessions are saved automatically") {
                    Text(
                        "You logged ${vm.studyHoursThisWeek()} hour(s) of focused study this week.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = { navController.navigate("timer") }) {
                        Text("Open 25-minute timer")
                    }
                }
            }

            item {
                SectionCard("Study Recommendations", "Based on your upcoming deadlines and free time") {
                    if (recommendations.isEmpty()) {
                        Text(
                            "Add tasks with due dates to get personalized study suggestions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        recommendations.forEach { rec ->
                            ElevatedCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.small
                            ) {
                                ListItem(
                                    headlineContent = { Text(rec.title) },
                                    supportingContent = { Text(rec.detail) }
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showAttendanceDialog) {
        AttendanceDialog(
            onDismiss = { showAttendanceDialog = false },
            onSave = { record -> vm.addAttendance(record); showAttendanceDialog = false }
        )
    }
    if (showGradeDialog) {
        GradeDialog(
            onDismiss = { showGradeDialog = false },
            onSave = { grade -> vm.addGrade(grade); showGradeDialog = false }
        )
    }
}

@Composable
private fun AttendanceDialog(
    onDismiss: () -> Unit,
    onSave: (AttendanceEntity) -> Unit
) {
    var date by remember { mutableStateOf(StudentViewModel.today()) }
    var subject by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Present") }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Attendance record") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(date, { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                OutlinedTextField(subject, { subject = it }, label = { Text("Subject") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    attendanceStatuses.forEach { value ->
                        FilterChip(
                            selected = status == value,
                            onClick = { status = value },
                            label = { Text(value) }
                        )
                    }
                }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    runCatching { LocalDate.parse(date) }.isFailure -> error = "Use a date like 2026-12-15."
                    else -> onSave(AttendanceEntity(date = date.trim(), subject = subject.trim(), status = status))
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun GradeDialog(
    onDismiss: () -> Unit,
    onSave: (GradeEntity) -> Unit
) {
    var subject by remember { mutableStateOf("") }
    var assessment by remember { mutableStateOf("") }
    var score by remember { mutableStateOf("") }
    var maxScore by remember { mutableStateOf("100") }
    var date by remember { mutableStateOf(StudentViewModel.today()) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add grade") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(subject, { subject = it }, label = { Text("Subject") }, singleLine = true)
                OutlinedTextField(assessment, { assessment = it }, label = { Text("Assessment") }, singleLine = true)
                OutlinedTextField(score, { score = it }, label = { Text("Score") }, singleLine = true)
                OutlinedTextField(maxScore, { maxScore = it }, label = { Text("Maximum score") }, singleLine = true)
                OutlinedTextField(date, { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsedScore = score.toDoubleOrNull()
                val parsedMax = maxScore.toDoubleOrNull()
                when {
                    assessment.isBlank() -> error = "Please enter an assessment name."
                    parsedScore == null || parsedMax == null || parsedMax <= 0 -> error = "Enter a valid score and maximum."
                    runCatching { LocalDate.parse(date) }.isFailure -> error = "Use a date like 2026-12-15."
                    else -> onSave(
                        GradeEntity(
                            subject = subject.trim(),
                            assessment = assessment.trim(),
                            score = parsedScore,
                            maxScore = parsedMax,
                            date = date.trim()
                        )
                    )
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
````

## [41/59] app/src/main/java/com/uep/classhub/ui/schedule/ScheduleScreen.kt

````kotlin
package com.uep.classhub.ui.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.uep.classhub.data.ClassEntity
import com.uep.classhub.navigation.ClassHubBottomBar
import com.uep.classhub.navigation.Screen
import com.uep.classhub.ui.common.BackTopAppBar
import com.uep.classhub.ui.common.ProfessorAvatar
import com.uep.classhub.ui.common.SectionCard
import com.uep.classhub.ui.common.backOrHome
import com.uep.classhub.viewmodel.ClassViewModel
import com.uep.classhub.viewmodel.StudentViewModel

private val dayNames = listOf("", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(navController: NavHostController) {
    val vm: ClassViewModel = viewModel(factory = ClassViewModel.Factory)
    val studentVm: StudentViewModel = viewModel(factory = StudentViewModel.Factory)
    val ctx = LocalContext.current
    val classes by vm.allClasses.collectAsState()
    val tasks by studentVm.tasks.collectAsState()
    val grouped = classes.groupBy { it.dayOfWeek }.toSortedMap()
    var pendingDelete by remember { mutableStateOf<ClassEntity?>(null) }

    Scaffold(
        topBar = {
            BackTopAppBar(
                title = "Schedule",
                onBack = { navController.backOrHome() },
                actions = {
                    TextButton(onClick = { navController.navigate(Screen.Calendar.route) }) {
                        Text("Calendar")
                    }
                }
            )
        },
        bottomBar = { ClassHubBottomBar(navController) },
        floatingActionButton = {
            FloatingActionButton(onClick = { navController.navigate(Screen.AddClass.route) }) {
                Icon(Icons.Default.Add, contentDescription = "Add class")
            }
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text("Weekly Schedule", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${classes.size} class${if (classes.size == 1) "" else "es"} this week",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (classes.isNotEmpty()) {
                        Text(
                            "Swipe a class to the left to delete it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item {
                    val today = java.time.LocalDate.now()
                    val todayClasses = classes.filter { it.dayOfWeek == today.dayOfWeek.value }
                        .map { it.startTime to it.subject }
                    val todayTasks = tasks.filter {
                        it.dueDate == today.toString() && !it.isDone && it.time.isNotBlank()
                    }.map { it.time to it.title }
                    val ordered = (todayClasses + todayTasks).sortedBy { it.first }

                    SectionCard("Smart Schedule", "Classes and tasks for today, organized by time") {
                        if (ordered.isEmpty()) {
                            Text(
                                "Nothing planned for today.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            ordered.take(8).forEach { (time, title) ->
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(time, style = MaterialTheme.typography.labelLarge)
                                    Text(title, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }

                item {
                    val free = studentVm.freeTimeForDay(
                        java.time.LocalDate.now().dayOfWeek.value,
                        classes
                    )
                    SectionCard(
                        "Free Time Finder",
                        "Open windows between 08:00 and 18:00 based on your timetable"
                    ) {
                        if (free.isEmpty()) {
                            Text(
                                "No free windows of 30 minutes or more today.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            free.take(6).forEach { slot ->
                                Text(slot.label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }

                grouped.forEach { (day, dayClasses) ->
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AssistChip(
                                onClick = {},
                                enabled = false,
                                label = { Text(dayNames.getOrElse(day) { "Day $day" }) }
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                "${dayClasses.size} class${if (dayClasses.size == 1) "" else "es"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(dayClasses, key = { it.id }) { c ->
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                if (value == SwipeToDismissBoxValue.EndToStart) {
                                    pendingDelete = c
                                    false
                                } else {
                                    true
                                }
                            }
                        )
                        SwipeToDismissBox(
                            state = dismissState,
                            modifier = Modifier.fillMaxWidth(),
                            enableDismissFromStartToEnd = false,
                            backgroundContent = {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .background(
                                            MaterialTheme.colorScheme.errorContainer,
                                            MaterialTheme.shapes.large
                                        ),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete",
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(horizontal = 20.dp)
                                    )
                                }
                            }
                        ) {
                            ElevatedCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                onClick = { navController.navigate(Screen.Details.create(c.id)) }
                            ) {
                                ListItem(
                                    leadingContent = {
                                        ProfessorAvatar(
                                            photoPath = c.professorPhotoPath,
                                            name = c.instructor,
                                            size = 48.dp
                                        )
                                    },
                                    headlineContent = {
                                        Text(c.subject, style = MaterialTheme.typography.titleMedium)
                                    },
                                    supportingContent = {
                                        Text("${c.startTime}–${c.endTime} · ${c.room.ifBlank { "Room not set" }}")
                                    },
                                    trailingContent = {
                                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                                    }
                                )
                            }
                        }
                    }
                }

                if (classes.isEmpty()) {
                    item {
                        Column(
                            Modifier.fillMaxWidth().padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("📅", style = MaterialTheme.typography.displayMedium)
                            Spacer(Modifier.height(8.dp))
                            Text("Your schedule is empty", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Tap Add Class to create your first one.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item { Spacer(Modifier.height(72.dp)) }
            }

            pendingDelete?.let { c ->
                AlertDialog(
                    onDismissRequest = { pendingDelete = null },
                    title = { Text("Delete class?") },
                    text = {
                        Text("“${c.subject}” will be removed from your schedule. This cannot be undone.")
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            vm.delete(c, ctx)
                            pendingDelete = null
                        }) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
                    }
                )
            }
        }
    }
}
````

## [42/59] app/src/main/java/com/uep/classhub/ui/tasks/TasksScreen.kt

````kotlin
package com.uep.classhub.ui.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.uep.classhub.data.EventEntity
import com.uep.classhub.data.NoteEntity
import com.uep.classhub.data.TaskEntity
import com.uep.classhub.navigation.ClassHubBottomBar
import com.uep.classhub.ui.common.BackTopAppBar
import com.uep.classhub.ui.common.EmptyState
import com.uep.classhub.ui.common.SectionCard
import com.uep.classhub.ui.common.StatTile
import com.uep.classhub.ui.common.backOrHome
import com.uep.classhub.viewmodel.StudentViewModel
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private val tabLabels = listOf("Tasks", "Exams & Events", "Notes")
private val priorityLabels = listOf("Low", "Medium", "High")
val eventTypes = listOf("Exam", "Holiday", "Event", "Deadline")

@Composable
fun TasksScreen(navController: NavHostController) {
    val vm: StudentViewModel = viewModel(factory = StudentViewModel.Factory)
    val tasks by vm.tasks.collectAsState()
    val events by vm.events.collectAsState()
    val notes by vm.notes.collectAsState()

    var tab by remember { mutableStateOf(0) }
    var taskDialog by remember { mutableStateOf<TaskEntity?>(null) }
    var showTaskDialog by remember { mutableStateOf(false) }
    var eventDialog by remember { mutableStateOf<EventEntity?>(null) }
    var showEventDialog by remember { mutableStateOf(false) }
    var noteDialog by remember { mutableStateOf<NoteEntity?>(null) }
    var showNoteDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            BackTopAppBar(
                title = "Tasks",
                onBack = { navController.backOrHome() },
                actions = {
                    TextButton(onClick = { navController.navigate("calendar") }) {
                        Text("Calendar")
                    }
                }
            )
        },
        bottomBar = { ClassHubBottomBar(navController) },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                when (tab) {
                    0 -> { taskDialog = null; showTaskDialog = true }
                    1 -> { eventDialog = null; showEventDialog = true }
                    else -> { noteDialog = null; showNoteDialog = true }
                }
            }) {
                Icon(Icons.Default.Add, contentDescription = "Add")
            }
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tabLabels.forEachIndexed { index, label ->
                    FilterChip(
                        selected = tab == index,
                        onClick = { tab = index },
                        label = { Text(label) }
                    )
                }
            }

            LazyColumn(
                Modifier.fillMaxSize().padding(top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (tab) {
                    0 -> {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                StatTile(
                                    value = "${tasks.count { it.isDone }}",
                                    label = "Completed",
                                    modifier = Modifier.weight(1f)
                                )
                                StatTile(
                                    value = "${tasks.count { !it.isDone }}",
                                    label = "Pending",
                                    modifier = Modifier.weight(1f)
                                )
                                StatTile(
                                    value = "${vm.upcomingDeadlines().size}",
                                    label = "Upcoming",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        if (tasks.isEmpty()) {
                            item {
                                EmptyState("✅", "No tasks yet", "Add an assignment or deadline to get started.")
                            }
                        }
                        items(tasks, key = { it.id }) { task ->
                            ElevatedCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                onClick = { taskDialog = task; showTaskDialog = true }
                            ) {
                                ListItem(
                                    leadingContent = {
                                        Checkbox(
                                            checked = task.isDone,
                                            onCheckedChange = { vm.toggleTask(task) }
                                        )
                                    },
                                    headlineContent = {
                                        Text(
                                            task.title,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    },
                                    supportingContent = {
                                        Column {
                                            Text(
                                                "Due ${vm.prettyDate(task.dueDate)}${if (task.time.isNotBlank()) " · ${task.time}" else ""}" +
                                                    if (task.subject.isNotBlank()) " · ${task.subject}" else ""
                                            )
                                            Text(
                                                priorityLabels.getOrElse(task.priority) { "Medium" },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    },
                                    trailingContent = {
                                        IconButton(onClick = { vm.deleteTask(task) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete task")
                                        }
                                    }
                                )
                            }
                        }
                    }
                    1 -> {
                        item {
                            SectionCard("Upcoming exams", "Countdown to your next examination") {
                                val exams = vm.upcomingExams()
                                if (exams.isEmpty()) {
                                    Text(
                                        "No exams scheduled. Add one with the + button.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    exams.forEach { exam ->
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column {
                                                Text(exam.title, style = MaterialTheme.typography.bodyLarge)
                                                Text(
                                                    vm.prettyDate(exam.date),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(countdownLabel(exam.date), style = MaterialTheme.typography.titleMedium)
                                        }
                                    }
                                }
                            }
                        }
                        if (events.isEmpty()) {
                            item {
                                EmptyState("🎓", "No events yet", "Add exams, holidays and school events.")
                            }
                        }
                        items(events, key = { it.id }) { event ->
                            ElevatedCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                onClick = { eventDialog = event; showEventDialog = true }
                            ) {
                                ListItem(
                                    leadingContent = { Text(if (event.important) "⭐" else "•") },
                                    headlineContent = { Text(event.title) },
                                    supportingContent = {
                                        Text("${event.type} · ${vm.prettyDate(event.date)}")
                                    },
                                    trailingContent = {
                                        IconButton(onClick = { vm.deleteEvent(event) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete event")
                                        }
                                    }
                                )
                            }
                        }
                    }
                    else -> {
                        if (notes.isEmpty()) {
                            item {
                                EmptyState("📝", "No notes yet", "Save notes for each subject.")
                            }
                        }
                        notes.groupBy { it.subject.ifBlank { "General" } }.forEach { (subject, subjectNotes) ->
                            item {
                                SectionCard(subject, "${subjectNotes.size} note${if (subjectNotes.size == 1) "" else "s"}") {
                                    subjectNotes.forEach { note ->
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(note.title, style = MaterialTheme.typography.bodyLarge)
                                                Text(
                                                    note.body.take(80) + if (note.body.length > 80) "…" else "",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Row {
                                                TextButton(onClick = { noteDialog = note; showNoteDialog = true }) {
                                                    Text("Edit")
                                                }
                                                IconButton(onClick = { vm.deleteNote(note) }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete note")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item { androidx.compose.foundation.layout.Spacer(Modifier.padding(bottom = 72.dp)) }
            }
        }
    }

    if (showTaskDialog) {
        TaskDialog(
            initial = taskDialog,
            onDismiss = { showTaskDialog = false },
            onSave = { task ->
                vm.saveTask(task)
                showTaskDialog = false
            }
        )
    }
    if (showEventDialog) {
        EventDialog(
            initial = eventDialog,
            onDismiss = { showEventDialog = false },
            onSave = { event -> vm.saveEvent(event); showEventDialog = false }
        )
    }
    if (showNoteDialog) {
        NoteDialog(
            initial = noteDialog,
            onDismiss = { showNoteDialog = false },
            onSave = { note -> vm.saveNote(note); showNoteDialog = false }
        )
    }
}

fun countdownLabel(date: String): String = runCatching {
    val days = ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(date))
    when {
        days == 0L -> "Today"
        days == 1L -> "Tomorrow"
        days > 0 -> "in $days days"
        else -> "${-days}d ago"
    }
}.getOrDefault(date)

@Composable
private fun TaskDialog(
    initial: TaskEntity?,
    onDismiss: () -> Unit,
    onSave: (TaskEntity) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var subject by remember { mutableStateOf(initial?.subject ?: "") }
    var dueDate by remember { mutableStateOf(initial?.dueDate ?: StudentViewModel.today()) }
    var time by remember { mutableStateOf(initial?.time ?: "") }
    var priority by remember { mutableStateOf(initial?.priority ?: 1) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New task" else "Edit task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(subject, { subject = it }, label = { Text("Subject (optional)") }, singleLine = true)
                OutlinedTextField(dueDate, { dueDate = it }, label = { Text("Due date (YYYY-MM-DD)") }, singleLine = true)
                OutlinedTextField(time, { time = it }, label = { Text("Time (HH:MM, optional)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    priorityLabels.forEachIndexed { index, label ->
                        FilterChip(
                            selected = priority == index,
                            onClick = { priority = index },
                            label = { Text(label) }
                        )
                    }
                }
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes (optional)") }, minLines = 2)
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    title.isBlank() -> error = "Please enter a title."
                    runCatching { LocalDate.parse(dueDate) }.isFailure -> error = "Use a date like 2026-12-15."
                    else -> onSave(
                        TaskEntity(
                            id = initial?.id ?: 0,
                            title = title.trim(),
                            subject = subject.trim(),
                            dueDate = dueDate.trim(),
                            time = time.trim(),
                            priority = priority,
                            isDone = initial?.isDone ?: false,
                            notes = notes.trim()
                        )
                    )
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun EventDialog(
    initial: EventEntity?,
    onDismiss: () -> Unit,
    onSave: (EventEntity) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var type by remember { mutableStateOf(initial?.type ?: "Exam") }
    var date by remember { mutableStateOf(initial?.date ?: StudentViewModel.today()) }
    var time by remember { mutableStateOf(initial?.time ?: "") }
    var important by remember { mutableStateOf(initial?.important ?: false) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New event" else "Edit event") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    eventTypes.forEach { value ->
                        FilterChip(selected = type == value, onClick = { type = value }, label = { Text(value) })
                    }
                }
                OutlinedTextField(date, { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                OutlinedTextField(time, { time = it }, label = { Text("Time (HH:MM, optional)") }, singleLine = true)
                FilterChip(
                    selected = important,
                    onClick = { important = !important },
                    label = { Text("Mark as important") },
                    leadingIcon = { Text("⭐") }
                )
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes (optional)") }, minLines = 2)
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    title.isBlank() -> error = "Please enter a title."
                    runCatching { LocalDate.parse(date) }.isFailure -> error = "Use a date like 2026-12-15."
                    else -> onSave(
                        EventEntity(
                            id = initial?.id ?: 0,
                            title = title.trim(),
                            type = type,
                            date = date.trim(),
                            time = time.trim(),
                            important = important,
                            notes = notes.trim()
                        )
                    )
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun NoteDialog(
    initial: NoteEntity?,
    onDismiss: () -> Unit,
    onSave: (NoteEntity) -> Unit
) {
    var subject by remember { mutableStateOf(initial?.subject ?: "") }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var body by remember { mutableStateOf(initial?.body ?: "") }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New note" else "Edit note") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(subject, { subject = it }, label = { Text("Subject") }, singleLine = true)
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(body, { body = it }, label = { Text("Note") }, minLines = 6)
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (title.isBlank()) {
                    error = "Please enter a title."
                } else {
                    onSave(
                        NoteEntity(
                            id = initial?.id ?: 0,
                            subject = subject.trim(),
                            title = title.trim(),
                            body = body.trim(),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
````

## [43/59] app/src/main/java/com/uep/classhub/ui/theme/ClassHubTheme.kt

````kotlin
package com.uep.classhub.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = Color(0xFF5B4AC8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7E1FF),
    onPrimaryContainer = Color(0xFF1D1460),
    secondary = Color(0xFF00897B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFB9F2E6),
    onSecondaryContainer = Color(0xFF00382F),
    tertiary = Color(0xFFE8608F),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD9E5),
    background = Color(0xFFF7F6FC),
    onBackground = Color(0xFF1B1A28),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1B1A28),
    surfaceVariant = Color(0xFFEFECF8),
    onSurfaceVariant = Color(0xFF4B4763),
    error = Color(0xFFB3261E),
    onError = Color.White,
    outline = Color(0xFFC9C4D8)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFC0ABFF),
    onPrimary = Color(0xFF261959),
    primaryContainer = Color(0xFF3D2F7C),
    onPrimaryContainer = Color(0xFFE9E2FF),
    secondary = Color(0xFF69DDC9),
    onSecondary = Color(0xFF00382F),
    secondaryContainer = Color(0xFF00564B),
    onSecondaryContainer = Color(0xFFB9F2E6),
    tertiary = Color(0xFFFF9EBD),
    onTertiary = Color(0xFF60123A),
    background = Color(0xFF11101A),
    onBackground = Color(0xFFEDEAF6),
    surface = Color(0xFF1D1C29),
    onSurface = Color(0xFFEDEAF6),
    surfaceVariant = Color(0xFF2D2B3D),
    onSurfaceVariant = Color(0xFFCDC8DD),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    outline = Color(0xFF4C4861)
)

private val ClassHubShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ClassHubTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        shapes = ClassHubShapes,
        typography = Typography(),
        content = content
    )
}
````

## [44/59] app/src/main/java/com/uep/classhub/ui/timer/StudyTimerScreen.kt

````kotlin
package com.uep.classhub.ui.timer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.uep.classhub.ui.common.BackTopAppBar
import com.uep.classhub.ui.common.StatTile
import com.uep.classhub.ui.common.backOrHome
import com.uep.classhub.viewmodel.TimerMode
import com.uep.classhub.viewmodel.TimerViewModel
import kotlinx.coroutines.delay

@Composable
fun StudyTimerScreen(navController: NavHostController) {
    val vm: TimerViewModel = viewModel(factory = TimerViewModel.Factory)
    val state by vm.state.collectAsState()

    LaunchedEffect(state.isRunning) {
        while (state.isRunning) {
            delay(1000)
            vm.tick()
        }
    }

    val minutes = state.secondsLeft / 60
    val seconds = state.secondsLeft % 60
    val progress = state.secondsLeft.toFloat() / (state.mode.minutes * 60).toFloat()

    Scaffold(
        topBar = {
            BackTopAppBar(
                title = "Study Timer",
                onBack = { navController.backOrHome() }
            )
        }
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimerMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.mode == mode,
                        onClick = { vm.selectMode(mode) },
                        label = { Text(mode.label) }
                    )
                }
            }

            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.size(240.dp),
                    strokeWidth = 14.dp
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "%02d:%02d".format(minutes, seconds),
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        state.mode.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { vm.toggle() }) {
                    Text(if (state.isRunning) "Pause" else "Start")
                }
                OutlinedButton(onClick = { vm.reset() }) {
                    Text("Reset")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(
                    value = "${state.focusSessions}",
                    label = "Focus sessions",
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    value = "${state.focusSessions * TimerMode.FOCUS.minutes / 60}h",
                    label = "Focus time logged",
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                "A completed 25-minute focus session is saved to your study analytics automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}
````

## [45/59] app/src/main/java/com/uep/classhub/viewmodel/AuthViewModel.kt

````kotlin
package com.uep.classhub.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.uep.classhub.AppContainer
import com.uep.classhub.ClassHubApp
import com.uep.classhub.data.AuthRepository
import com.uep.classhub.data.AuthResult
import com.uep.classhub.data.UserAccount
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class AuthViewModel(private val repository: AuthRepository) : ViewModel() {

    private val _currentUser = MutableStateFlow(repository.currentUser())
    val currentUser: StateFlow<UserAccount?> = _currentUser

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy

    fun signUp(name: String, email: String, password: String, onResult: (AuthResult) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.signUp(name, email, password)
            if (result.success) _currentUser.value = repository.currentUser()
            onResult(result)
            _isBusy.value = false
        }
    }

    fun login(email: String, password: String, onResult: (AuthResult) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.login(email, password)
            if (result.success) _currentUser.value = repository.currentUser()
            onResult(result)
            _isBusy.value = false
        }
    }

    fun logout() {
        repository.logout()
        _currentUser.value = null
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val repo = AppContainer.get(ClassHubApp.instance.applicationContext).authRepository
                return AuthViewModel(repo) as T
            }
        }
    }
}
````

## [46/59] app/src/main/java/com/uep/classhub/viewmodel/ClassViewModel.kt

````kotlin
package com.uep.classhub.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.uep.classhub.AppContainer
import com.uep.classhub.ClassHubApp
import com.uep.classhub.data.ClassEntity
import com.uep.classhub.data.ClassRepository
import com.uep.classhub.reminders.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

class ClassViewModel(private val repository: ClassRepository) : ViewModel() {

    val allClasses: StateFlow<List<ClassEntity>> =
        repository.allClasses.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    fun clearError() {
        _error.value = null
    }

    /** "Next class" for the dashboard — compares current time against today's classes. */
    fun nextClass(): ClassEntity? {
        val now = LocalTime.now()
        val today = LocalDate.now().dayOfWeek.value
        return allClasses.value
            .filter { it.dayOfWeek == today }
            .filter { LocalTime.parse(it.startTime).isAfter(now) }
            .minByOrNull { LocalTime.parse(it.startTime) }
    }

    fun classesForDay(day: Int): List<ClassEntity> =
        allClasses.value.filter { it.dayOfWeek == day }

    fun save(item: ClassEntity, context: Context, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            try {
                val savedId = repository.save(item)
                if (item.id != 0L) {
                    ReminderScheduler.cancel(context, item.id)
                }
                ReminderScheduler.schedule(context, item.copy(id = savedId))
                _error.value = null
                onSaved(savedId)
            } catch (e: IllegalArgumentException) {
                _error.value = e.message ?: "Please check the class details."
            } catch (e: Exception) {
                _error.value = "Could not save the class. Please try again."
            }
        }
    }

    fun delete(item: ClassEntity, context: Context) {
        viewModelScope.launch {
            try {
                ReminderScheduler.cancel(context, item.id)
                repository.delete(item)
                _error.value = null
            } catch (e: Exception) {
                _error.value = "Could not delete the class. Please try again."
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val repo = AppContainer.get(ClassHubApp.instance.applicationContext).classRepository
                return ClassViewModel(repo) as T
            }
        }
    }
}
````

## [47/59] app/src/main/java/com/uep/classhub/viewmodel/DataViewModel.kt

````kotlin
package com.uep.classhub.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.uep.classhub.AppContainer
import com.uep.classhub.ClassHubApp
import com.uep.classhub.data.BackupRepository
import com.uep.classhub.data.SyncRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DataViewModel(
    private val backupRepository: BackupRepository,
    private val syncRepository: SyncRepository
) : ViewModel() {

    val pendingCount: StateFlow<Int> = syncRepository.pendingChanges
        .map { changes -> changes.count { !it.synced } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status

    fun clearStatus() {
        _status.value = null
    }

    fun export(uri: Uri) = viewModelScope.launch {
        _status.value = backupRepository.export(uri).fold(
            onSuccess = { "Exported $it records to this device." },
            onFailure = { "Export failed: ${it.message ?: "Unknown error"}" }
        )
    }

    fun import(uri: Uri) = viewModelScope.launch {
        _status.value = backupRepository.import(uri).fold(
            onSuccess = { "Imported $it records." },
            onFailure = { "Import failed: ${it.message ?: "Unknown error"}" }
        )
    }

    fun syncOffline() = viewModelScope.launch {
        _status.value = syncRepository.syncOffline().fold(
            onSuccess = { if (it == 0) "Everything is already synced offline." else "Flushed $it local changes offline." },
            onFailure = { "Sync failed: ${it.message ?: "Unknown error"}" }
        )
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val container = AppContainer.get(ClassHubApp.instance.applicationContext)
                return DataViewModel(container.backupRepository, container.syncRepository) as T
            }
        }
    }
}
````

## [48/59] app/src/main/java/com/uep/classhub/viewmodel/StudentViewModel.kt

````kotlin
package com.uep.classhub.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.uep.classhub.AppContainer
import com.uep.classhub.ClassHubApp
import com.uep.classhub.data.AttendanceEntity
import com.uep.classhub.data.ClassEntity
import com.uep.classhub.data.EventEntity
import com.uep.classhub.data.GradeEntity
import com.uep.classhub.data.NoteEntity
import com.uep.classhub.data.StudentRepository
import com.uep.classhub.data.TaskEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

data class AttendanceStats(val present: Int, val late: Int, val absent: Int) {
    val total: Int get() = present + late + absent
    val percentage: Int get() = if (total == 0) 0 else (present * 100) / total
}

data class TimeRange(val start: LocalTime, val end: LocalTime) {
    val label: String get() = "${start.toString().take(5)} – ${end.toString().take(5)}"
}

data class StudyRecommendation(val title: String, val detail: String)

class StudentViewModel(private val repository: StudentRepository) : ViewModel() {

    val tasks: StateFlow<List<TaskEntity>> = repository.tasks.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val events: StateFlow<List<EventEntity>> = repository.events.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val attendance: StateFlow<List<AttendanceEntity>> = repository.attendance.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val grades: StateFlow<List<GradeEntity>> = repository.grades.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val notes: StateFlow<List<NoteEntity>> = repository.notes.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val studySessions = repository.studySessions.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    fun clearError() {
        _error.value = null
    }

    private fun runSafe(operation: suspend () -> Unit) = viewModelScope.launch {
        try {
            operation()
            _error.value = null
        } catch (e: IllegalArgumentException) {
            _error.value = e.message ?: "Please check the entered information."
        } catch (e: Exception) {
            _error.value = "Could not save changes. Please try again."
        }
    }

    fun saveTask(item: TaskEntity) = runSafe { repository.saveTask(item) }
    fun deleteTask(item: TaskEntity) = runSafe { repository.deleteTask(item) }
    fun toggleTask(item: TaskEntity) = runSafe { repository.saveTask(item.copy(isDone = !item.isDone)) }

    fun saveEvent(item: EventEntity) = runSafe { repository.saveEvent(item) }
    fun deleteEvent(item: EventEntity) = runSafe { repository.deleteEvent(item) }

    fun addAttendance(item: AttendanceEntity) = runSafe { repository.addAttendance(item) }
    fun deleteAttendance(item: AttendanceEntity) = runSafe { repository.deleteAttendance(item) }

    fun addGrade(item: GradeEntity) = runSafe { repository.addGrade(item) }
    fun deleteGrade(item: GradeEntity) = runSafe { repository.deleteGrade(item) }

    fun saveNote(item: NoteEntity) = runSafe { repository.saveNote(item) }
    fun deleteNote(item: NoteEntity) = runSafe { repository.deleteNote(item) }

    fun recordStudy(minutes: Int) = runSafe { repository.addStudySession(minutes) }

    // ---------- Dashboard / analytics helpers ----------

    fun todayTasks(): List<TaskEntity> =
        tasks.value.filter { it.dueDate == today() }

    fun pendingTasks(): List<TaskEntity> =
        tasks.value.filter { !it.isDone }.sortedBy { "${it.dueDate}${it.time}" }

    fun upcomingExams(): List<EventEntity> =
        events.value.filter { it.type == "Exam" && it.date >= today() }
            .sortedBy { "${it.date}${it.time}" }

    fun upcomingDeadlines(): List<TaskEntity> =
        tasks.value.filter { !it.isDone && it.dueDate >= today() }
            .sortedBy { "${it.dueDate}${it.time}" }

    fun attendanceStats(): AttendanceStats {
        val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val sunday = monday.plusDays(6)
        val weekRecords = attendance.value.filter {
            runCatching { LocalDate.parse(it.date) in monday..sunday }.getOrDefault(false)
        }
        return AttendanceStats(
            present = weekRecords.count { it.status == "Present" },
            late = weekRecords.count { it.status == "Late" },
            absent = weekRecords.count { it.status == "Absent" }
        )
    }

    fun gradeAverage(): Int? {
        val scores = grades.value.mapNotNull {
            if (it.maxScore > 0) it.score * 100.0 / it.maxScore else null
        }
        return if (scores.isEmpty()) null else scores.average().toInt()
    }

    fun studyHoursThisWeek(): Int {
        val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val sunday = monday.plusDays(6)
        val minutes = studySessions.value.filter {
            runCatching { LocalDate.parse(it.date) in monday..sunday }.getOrDefault(false)
        }.sumOf { it.minutes }
        return minutes / 60
    }

    fun completedTasks(): Int = tasks.value.count { it.isDone }

    /** Free windows between 08:00 and 18:00 for a weekday (1 = Monday). */
    fun freeTimeForDay(day: Int, classes: List<ClassEntity>): List<TimeRange> {
        val startOfDay = LocalTime.of(8, 0)
        val endOfDay = LocalTime.of(18, 0)
        val busy = classes.filter { it.dayOfWeek == day }
            .mapNotNull {
                runCatching { LocalTime.parse(it.startTime) to LocalTime.parse(it.endTime) }
                    .getOrNull()
            }
            .sortedBy { it.first }

        val ranges = mutableListOf<TimeRange>()
        var cursor = startOfDay
        busy.forEach { (from, to) ->
            if (from.isAfter(cursor)) ranges.add(TimeRange(cursor, from))
            if (to.isAfter(cursor)) cursor = to
        }
        if (cursor.isBefore(endOfDay)) ranges.add(TimeRange(cursor, endOfDay))
        return ranges.filter {
            java.time.Duration.between(it.start, it.end) >= java.time.Duration.ofMinutes(30)
        }
    }

    /** Suggests study slots for the nearest deadlines using today's free time. */
    fun studyRecommendations(classes: List<ClassEntity>): List<StudyRecommendation> {
        val slots = freeTimeForDay(LocalDate.now().dayOfWeek.value, classes)
        return upcomingDeadlines().take(3).mapIndexed { index, task ->
            val slot = slots.getOrNull(index)?.label ?: "after your last class"
            StudyRecommendation(
                title = task.title,
                detail = "Study ${task.subject.ifBlank { "this subject" }} $slot · due ${prettyDate(task.dueDate)}"
            )
        }
    }

    fun prettyDate(date: String): String = runCatching {
        val parsed = LocalDate.parse(date)
        parsed.dayOfMonth.toString() + " " + parsed.month.name.lowercase()
            .replaceFirstChar { it.uppercase() }
    }.getOrDefault(date)

    companion object {
        fun today(): String = StudentRepository.today()

        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val repo = AppContainer.get(ClassHubApp.instance.applicationContext).studentRepository
                return StudentViewModel(repo) as T
            }
        }
    }
}
````

## [49/59] app/src/main/java/com/uep/classhub/viewmodel/TimerViewModel.kt

````kotlin
package com.uep.classhub.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.uep.classhub.AppContainer
import com.uep.classhub.ClassHubApp
import com.uep.classhub.data.StudentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

enum class TimerMode(val label: String, val minutes: Int) {
    FOCUS("Focus", 25),
    SHORT_BREAK("Short break", 5),
    LONG_BREAK("Long break", 15)
}

data class TimerUiState(
    val mode: TimerMode = TimerMode.FOCUS,
    val secondsLeft: Int = TimerMode.FOCUS.minutes * 60,
    val isRunning: Boolean = false,
    val focusSessions: Int = 0
)

class TimerViewModel(private val repository: StudentRepository) : ViewModel() {

    private val _state = MutableStateFlow(TimerUiState())
    val state: StateFlow<TimerUiState> = _state

    fun selectMode(mode: TimerMode) {
        _state.value = TimerUiState(
            mode = mode,
            secondsLeft = mode.minutes * 60,
            focusSessions = _state.value.focusSessions
        )
    }

    fun toggle() {
        val current = _state.value
        _state.value = current.copy(isRunning = !current.isRunning)
    }

    fun reset() {
        val current = _state.value
        _state.value = current.copy(
            secondsLeft = current.mode.minutes * 60,
            isRunning = false
        )
    }

    fun tick() {
        val current = _state.value
        if (!current.isRunning) return

        if (current.secondsLeft > 1) {
            _state.value = current.copy(secondsLeft = current.secondsLeft - 1)
            return
        }

        val finishedFocus = current.mode == TimerMode.FOCUS
        val nextMode = if (finishedFocus) {
            if ((current.focusSessions + 1) % 4 == 0) TimerMode.LONG_BREAK else TimerMode.SHORT_BREAK
        } else {
            TimerMode.FOCUS
        }
        _state.value = TimerUiState(
            mode = nextMode,
            secondsLeft = nextMode.minutes * 60,
            isRunning = false,
            focusSessions = if (finishedFocus) current.focusSessions + 1 else current.focusSessions
        )
        if (finishedFocus) viewModelScope.launch { repository.addStudySession(TimerMode.FOCUS.minutes) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val repo = AppContainer.get(ClassHubApp.instance.applicationContext).studentRepository
                return TimerViewModel(repo) as T
            }
        }
    }
}
````

## [50/59] app/src/main/res/drawable/ic_notification.xml

````xml
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#FFFFFFFF"
        android:pathData="M12,2a6,6 0,0 0,-6 6v5l-2 3v2h16v-2l-2,-3V8a6,6 0,0 0,-6 -6zM9,20a3,3 0,0 0,6 0H9z" />
</vector>
````

## [51/59] app/src/main/res/values/strings.xml

````xml
<resources>
    <string name="app_name">ClassHub</string>
</resources>
````

## [52/59] app/src/main/res/values/styles.xml

````xml
<resources>
    <style name="Theme.ClassHub" parent="android:style/Theme.Material.Light.NoActionBar" />
</resources>
````

## [53/59] build.gradle.kts

````kotlin
plugins {
    id("com.android.application") version "8.13.2" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
    id("com.google.devtools.ksp") version "2.0.21-1.0.28" apply false
}
````

## [54/59] gradle.properties

````properties
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
android.useAndroidX=true
android.nonTransitiveRClass=true
kotlin.code.style=official
# Avoid Windows file-lock on Kotlin daemon incremental caches.
kotlin.compiler.execution.strategy=in-process
# Kotlin 2.0.x embedded compiler cannot run on Java 25; pin Gradle to the installed JDK 17.
org.gradle.java.home=C:\\Program Files\\Java\\jdk-17
````

## [55/59] gradle/libs.versions.toml

````toml
[versions]
agp = "8.13.2"
kotlin = "2.0.21"
ksp = "2.0.21-1.0.28"
coreKtx = "1.15.0"
junit = "4.13.2"
androidxJunit = "1.2.1"
espressoCore = "3.6.1"
lifecycle = "2.8.7"
activityCompose = "1.9.3"
composeBom = "2024.12.01"
navigation = "2.8.5"
room = "2.6.1"
coroutines = "1.9.0"
desugarJdkLibs = "2.1.5"

[libraries]
androidx-core-ktx = { group = "androidx.core", name = "core-ktx", version.ref = "coreKtx" }
androidx-activity-compose = { group = "androidx.activity", name = "activity-compose", version.ref = "activityCompose" }
androidx-compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
androidx-compose-ui = { group = "androidx.compose.ui", name = "ui" }
androidx-compose-ui-tooling = { group = "androidx.compose.ui", name = "ui-tooling" }
androidx-compose-ui-tooling-preview = { group = "androidx.compose.ui", name = "ui-tooling-preview" }
androidx-compose-ui-test-junit4 = { group = "androidx.compose.ui", name = "ui-test-junit4" }
androidx-compose-ui-test-manifest = { group = "androidx.compose.ui", name = "ui-test-manifest" }
androidx-compose-material3 = { group = "androidx.compose.material3", name = "material3" }
androidx-compose-material-icons-extended = { group = "androidx.compose.material", name = "material-icons-extended" }
androidx-lifecycle-runtime-ktx = { group = "androidx.lifecycle", name = "lifecycle-runtime-ktx", version.ref = "lifecycle" }
androidx-lifecycle-viewmodel-compose = { group = "androidx.lifecycle", name = "lifecycle-viewmodel-compose", version.ref = "lifecycle" }
androidx-navigation-compose = { group = "androidx.navigation", name = "navigation-compose", version.ref = "navigation" }
androidx-room-runtime = { group = "androidx.room", name = "room-runtime", version.ref = "room" }
androidx-room-ktx = { group = "androidx.room", name = "room-ktx", version.ref = "room" }
androidx-room-compiler = { group = "androidx.room", name = "room-compiler", version.ref = "room" }
kotlinx-coroutines-android = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-android", version.ref = "coroutines" }
desugar-jdk-libs = { group = "com.android.tools", name = "desugar_jdk_libs", version.ref = "desugarJdkLibs" }
junit = { group = "junit", name = "junit", version.ref = "junit" }
androidx-junit = { group = "androidx.test.ext", name = "junit", version.ref = "androidxJunit" }
androidx-espresso-core = { group = "androidx.test.espresso", name = "espresso-core", version.ref = "espressoCore" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
kotlin-android = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
````

## [56/59] gradle/wrapper/gradle-wrapper.properties

````properties
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-8.13-bin.zip
networkTimeout=10000
validateDistributionUrl=true
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
````

## [57/59] gradlew

````text
#!/bin/sh

#
# Copyright © 2015-2021 the original authors.
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#      https://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
#
# SPDX-License-Identifier: Apache-2.0
#

##############################################################################
#
#   Gradle start up script for POSIX generated by Gradle.
#
#   Important for running:
#
#   (1) You need a POSIX-compliant shell to run this script. If your /bin/sh is
#       noncompliant, but you have some other compliant shell such as ksh or
#       bash, then to run this script, type that shell name before the whole
#       command line, like:
#
#           ksh Gradle
#
#       Busybox and similar reduced shells will NOT work, because this script
#       requires all of these POSIX shell features:
#         * functions;
#         * expansions «$var», «${var}», «${var:-default}», «${var+SET}»,
#           «${var#prefix}», «${var%suffix}», and «$( cmd )»;
#         * compound commands having a testable exit status, especially «case»;
#         * various built-in commands including «command», «set», and «ulimit».
#
#   Important for patching:
#
#   (2) This script targets any POSIX shell, so it avoids extensions provided
#       by Bash, Ksh, etc; in particular arrays are avoided.
#
#       The "traditional" practice of packing multiple parameters into a
#       space-separated string is a well documented source of bugs and security
#       problems, so this is (mostly) avoided, by progressively accumulating
#       options in "$@", and eventually passing that to Java.
#
#       Where the inherited environment variables (DEFAULT_JVM_OPTS, JAVA_OPTS,
#       and GRADLE_OPTS) rely on word-splitting, this is performed explicitly;
#       see the in-line comments for details.
#
#       There are tweaks for specific operating systems such as AIX, CygWin,
#       Darwin, MinGW, and NonStop.
#
#   (3) This script is generated from the Groovy template
#       https://github.com/gradle/gradle/blob/HEAD/platforms/jvm/plugins-application/src/main/resources/org/gradle/api/internal/plugins/unixStartScript.txt
#       within the Gradle project.
#
#       You can find Gradle at https://github.com/gradle/gradle/.
#
##############################################################################

# Attempt to set APP_HOME

# Resolve links: $0 may be a link
app_path=$0

# Need this for daisy-chained symlinks.
while
    APP_HOME=${app_path%"${app_path##*/}"}  # leaves a trailing /; empty if no leading path
    [ -h "$app_path" ]
do
    ls=$( ls -ld "$app_path" )
    link=${ls#*' -> '}
    case $link in             #(
      /*)   app_path=$link ;; #(
      *)    app_path=$APP_HOME$link ;;
    esac
done

# This is normally unused
# shellcheck disable=SC2034
APP_BASE_NAME=${0##*/}
# Discard cd standard output in case $CDPATH is set (https://github.com/gradle/gradle/issues/25036)
APP_HOME=$( cd -P "${APP_HOME:-./}" > /dev/null && printf '%s
' "$PWD" ) || exit

# Use the maximum available, or set MAX_FD != -1 to use that value.
MAX_FD=maximum

warn () {
    echo "$*"
} >&2

die () {
    echo
    echo "$*"
    echo
    exit 1
} >&2

# OS specific support (must be 'true' or 'false').
cygwin=false
msys=false
darwin=false
nonstop=false
case "$( uname )" in                #(
  CYGWIN* )         cygwin=true  ;; #(
  Darwin* )         darwin=true  ;; #(
  MSYS* | MINGW* )  msys=true    ;; #(
  NONSTOP* )        nonstop=true ;;
esac

CLASSPATH=$APP_HOME/gradle/wrapper/gradle-wrapper.jar


# Determine the Java command to use to start the JVM.
if [ -n "$JAVA_HOME" ] ; then
    if [ -x "$JAVA_HOME/jre/sh/java" ] ; then
        # IBM's JDK on AIX uses strange locations for the executables
        JAVACMD=$JAVA_HOME/jre/sh/java
    else
        JAVACMD=$JAVA_HOME/bin/java
    fi
    if [ ! -x "$JAVACMD" ] ; then
        die "ERROR: JAVA_HOME is set to an invalid directory: $JAVA_HOME

Please set the JAVA_HOME variable in your environment to match the
location of your Java installation."
    fi
else
    JAVACMD=java
    if ! command -v java >/dev/null 2>&1
    then
        die "ERROR: JAVA_HOME is not set and no 'java' command could be found in your PATH.

Please set the JAVA_HOME variable in your environment to match the
location of your Java installation."
    fi
fi

# Increase the maximum file descriptors if we can.
if ! "$cygwin" && ! "$darwin" && ! "$nonstop" ; then
    case $MAX_FD in #(
      max*)
        # In POSIX sh, ulimit -H is undefined. That's why the result is checked to see if it worked.
        # shellcheck disable=SC2039,SC3045
        MAX_FD=$( ulimit -H -n ) ||
            warn "Could not query maximum file descriptor limit"
    esac
    case $MAX_FD in  #(
      '' | soft) :;; #(
      *)
        # In POSIX sh, ulimit -n is undefined. That's why the result is checked to see if it worked.
        # shellcheck disable=SC2039,SC3045
        ulimit -n "$MAX_FD" ||
            warn "Could not set maximum file descriptor limit to $MAX_FD"
    esac
fi

# Collect all arguments for the java command, stacking in reverse order:
#   * args from the command line
#   * the main class name
#   * -classpath
#   * -D...appname settings
#   * --module-path (only if needed)
#   * DEFAULT_JVM_OPTS, JAVA_OPTS, and GRADLE_OPTS environment variables.

# For Cygwin or MSYS, switch paths to Windows format before running java
if "$cygwin" || "$msys" ; then
    APP_HOME=$( cygpath --path --mixed "$APP_HOME" )
    CLASSPATH=$( cygpath --path --mixed "$CLASSPATH" )

    JAVACMD=$( cygpath --unix "$JAVACMD" )

    # Now convert the arguments - kludge to limit ourselves to /bin/sh
    for arg do
        if
            case $arg in                                #(
              -*)   false ;;                            # don't mess with options #(
              /?*)  t=${arg#/} t=/${t%%/*}              # looks like a POSIX filepath
                    [ -e "$t" ] ;;                      #(
              *)    false ;;
            esac
        then
            arg=$( cygpath --path --ignore --mixed "$arg" )
        fi
        # Roll the args list around exactly as many times as the number of
        # args, so each arg winds up back in the position where it started, but
        # possibly modified.
        #
        # NB: a `for` loop captures its iteration list before it begins, so
        # changing the positional parameters here affects neither the number of
        # iterations, nor the values presented in `arg`.
        shift                   # remove old arg
        set -- "$@" "$arg"      # push replacement arg
    done
fi


# Add default JVM options here. You can also use JAVA_OPTS and GRADLE_OPTS to pass JVM options to this script.
DEFAULT_JVM_OPTS='-Dfile.encoding=UTF-8 "-Xmx64m" "-Xms64m"'

# Collect all arguments for the java command:
#   * DEFAULT_JVM_OPTS, JAVA_OPTS, JAVA_OPTS, and optsEnvironmentVar are not allowed to contain shell fragments,
#     and any embedded shellness will be escaped.
#   * For example: A user cannot expect ${Hostname} to be expanded, as it is an environment variable and will be
#     treated as '${Hostname}' itself on the command line.

set -- \
        "-Dorg.gradle.appname=$APP_BASE_NAME" \
        -classpath "$CLASSPATH" \
        org.gradle.wrapper.GradleWrapperMain \
        "$@"

# Stop when "xargs" is not available.
if ! command -v xargs >/dev/null 2>&1
then
    die "xargs is not available"
fi

# Use "xargs" to parse quoted args.
#
# With -n1 it outputs one arg per line, with the quotes and backslashes removed.
#
# In Bash we could simply go:
#
#   readarray ARGS < <( xargs -n1 <<<"$var" ) &&
#   set -- "${ARGS[@]}" "$@"
#
# but POSIX shell has neither arrays nor command substitution, so instead we
# post-process each arg (as a line of input to sed) to backslash-escape any
# character that might be a shell metacharacter, then use eval to reverse
# that process (while maintaining the separation between arguments), and wrap
# the whole thing up as a single "set" statement.
#
# This will of course break if any of these variables contains a newline or
# an unmatched quote.
#

eval "set -- $(
        printf '%s\n' "$DEFAULT_JVM_OPTS $JAVA_OPTS $GRADLE_OPTS" |
        xargs -n1 |
        sed ' s~[^-[:alnum:]+,./:=@_]~\\&~g; ' |
        tr '\n' ' '
    )" '"$@"'

exec "$JAVACMD" "$@"
````

## [58/59] gradlew.bat

````bat
@rem
@rem Copyright 2015 the original author or authors.
@rem
@rem Licensed under the Apache License, Version 2.0 (the "License");
@rem you may not use this file except in compliance with the License.
@rem You may obtain a copy of the License at
@rem
@rem      https://www.apache.org/licenses/LICENSE-2.0
@rem
@rem Unless required by applicable law or agreed to in writing, software
@rem distributed under the License is distributed on an "AS IS" BASIS,
@rem WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
@rem See the License for the specific language governing permissions and
@rem limitations under the License.
@rem
@rem SPDX-License-Identifier: Apache-2.0
@rem

@if "%DEBUG%"=="" @echo off
@rem ##########################################################################
@rem
@rem  Gradle startup script for Windows
@rem
@rem ##########################################################################

@rem Set local scope for the variables with windows NT shell
if "%OS%"=="Windows_NT" setlocal

set DIRNAME=%~dp0
if "%DIRNAME%"=="" set DIRNAME=.
@rem This is normally unused
set APP_BASE_NAME=%~n0
set APP_HOME=%DIRNAME%

@rem Resolve any "." and ".." in APP_HOME to make it shorter.
for %%i in ("%APP_HOME%") do set APP_HOME=%%~fi

@rem Add default JVM options here. You can also use JAVA_OPTS and GRADLE_OPTS to pass JVM options to this script.
set DEFAULT_JVM_OPTS=-Dfile.encoding=UTF-8 "-Xmx64m" "-Xms64m"

@rem Find java.exe
if defined JAVA_HOME goto findJavaFromJavaHome

set JAVA_EXE=java.exe
%JAVA_EXE% -version >NUL 2>&1
if %ERRORLEVEL% equ 0 goto execute

echo. 1>&2
echo ERROR: JAVA_HOME is not set and no 'java' command could be found in your PATH. 1>&2
echo. 1>&2
echo Please set the JAVA_HOME variable in your environment to match the 1>&2
echo location of your Java installation. 1>&2

goto fail

:findJavaFromJavaHome
set JAVA_HOME=%JAVA_HOME:"=%
set JAVA_EXE=%JAVA_HOME%/bin/java.exe

if exist "%JAVA_EXE%" goto execute

echo. 1>&2
echo ERROR: JAVA_HOME is set to an invalid directory: %JAVA_HOME% 1>&2
echo. 1>&2
echo Please set the JAVA_HOME variable in your environment to match the 1>&2
echo location of your Java installation. 1>&2

goto fail

:execute
@rem Setup the command line

set CLASSPATH=%APP_HOME%\gradle\wrapper\gradle-wrapper.jar


@rem Execute Gradle
"%JAVA_EXE%" %DEFAULT_JVM_OPTS% %JAVA_OPTS% %GRADLE_OPTS% "-Dorg.gradle.appname=%APP_BASE_NAME%" -classpath "%CLASSPATH%" org.gradle.wrapper.GradleWrapperMain %*

:end
@rem End local scope for the variables with windows NT shell
if %ERRORLEVEL% equ 0 goto mainEnd

:fail
rem Set variable GRADLE_EXIT_CONSOLE if you need the _script_ return code instead of
rem the _cmd.exe /c_ return code!
set EXIT_CODE=%ERRORLEVEL%
if %EXIT_CODE% equ 0 set EXIT_CODE=1
if not ""=="%GRADLE_EXIT_CONSOLE%" exit %EXIT_CODE%
exit /b %EXIT_CODE%

:mainEnd
if "%OS%"=="Windows_NT" endlocal

:omega
````

## [59/59] settings.gradle.kts

````kotlin
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "ClassHub"
include(":app")
````

---

## Suggested prompt for the AI assistant

```text
Attached is the complete source of an Android app called ClassHub (Kotlin + Jetpack Compose + Material 3).
It is a class scheduler / student reminder app. The backend (Room, repositories, view models) must stay as is.
Task: redesign the FRONTEND only. Produce updated Jetpack Compose screen files for: onboarding, login, sign up,
home, schedule, calendar, tasks, progress, study timer, profile, class details, add class, notifications.
Use a modern, clean Material 3 design with a consistent color palette, rounded cards, good typography and spacing,
and reusable components. Keep all existing function names, parameters, navigation callbacks and state so it drops in
without breaking the app. Return complete files, not fragments.
```

