# ClassHub — Complete Code Walkthrough

**Project:** ClassHub (`com.uep.classhub`)
**Type:** Native Android app — Kotlin + Jetpack Compose + Material 3
**Repository:** https://github.com/yulayz18/AppDev_SchedReminder

---

## Contents

1. **The big picture** — features, architecture diagram, data flow, design decisions
2. **Build and configuration** — Gradle, version catalog, manifest basics
3. **App entry points** — `ClassHubApp`, `MainActivity`, `AppContainer`
4. **Data layer** — 8 entities, 2 DAOs, database + migrations, repositories, backup, sync, stores
5. **Reminders** — `AlarmManager` scheduling and the notification receiver
6. **ViewModels** — auth, classes, student analytics, Pomodoro timer, backup/sync
7. **Navigation** — routes, bottom bar, NavHost, helpers
8. **Theme and shared UI** — color schemes, shapes, `SectionCard`, `StatTile`, top bar, avatar
9. **Screens** — all 13 screens explained
10. **Resources** — strings, styles, notification icon
11. **Reference tables** — schema, routes, screen/ViewModel map, file index
12. **Building and running** — commands and first-run walkthrough
13. **Known limitations** — 14 concrete behaviours to be aware of
14. **Glossary**

Key reference sections: [database schema](#111-database-schema-v5) · [routes](#112-routes) · [ViewModel API](#114-viewmodel-api-summary) · [file index](#115-file-index) · [limitations](#part-13--known-limitations-and-notes)

---

## How to read this document

The app is explained in the same order data travels through it:

1. **Build & configuration** — how the project is assembled
2. **App entry points** — what starts the app
3. **Data layer** — entities, database, DAOs, repositories
4. **Reminders** — alarms and notifications
5. **ViewModels** — screen logic and state
6. **Navigation** — how screens connect
7. **Theme and shared UI** — the design system
8. **Screens** — every Compose screen, line by line in plain language
9. **Resources** — XML files
10. **Reference tables** — schema, routes, functions
11. **How to run** and known limitations

Every file in `app/src/main` is covered. File names in headings match the real paths.

---

# Part 1 — The big picture

## 1.1 What ClassHub does

ClassHub is an **offline-first student planner**. It combines five tools in one app:

| Tool | What the user can do |
|---|---|
| Weekly class schedule | Add classes with subject, professor, room, day, start/end time, reminder offset, professor photo |
| Reminders | Get a notification before each class (alarm-based, custom sound supported) |
| Tasks & deadlines | Create assignments with due date, time, priority, notes; tick them done |
| Exams / events / notes | Track exams, holidays, events; write notes grouped by subject |
| Progress analytics | Attendance percentage, grade average, study hours, free-time finder, study recommendations |
| Study timer | 25/5/15-minute Pomodoro timer that saves completed focus sessions |

Everything is stored **on the device**. There is no server call anywhere in the code; the "sync" feature writes a JSON outbox to app-private storage instead.

## 1.2 Architecture in one picture

```
┌─────────────────────────────────────────────────────────────┐
│                        UI LAYER                              │
│  Compose screens (ui/...) — collect StateFlow, render, call  │
│  ViewModel functions. No SQL, no business rules.             │
└──────────────────────────┬──────────────────────────────────┘
                           │ events (save/delete)      ▲ state
                           ▼                           │
┌─────────────────────────────────────────────────────────────┐
│                    VIEWMODEL LAYER                           │
│  AuthViewModel, ClassViewModel, StudentViewModel,            │
│  TimerViewModel, DataViewModel                               │
│  Holds screen state (StateFlow), runs coroutines, converts   │
│  repository Flows into state, catches validation errors.     │
└──────────────────────────┬──────────────────────────────────┘
                           │ suspend calls              ▲ Flow
                           ▼                           │
┌─────────────────────────────────────────────────────────────┐
│                   REPOSITORY LAYER                           │
│  ClassRepository, StudentRepository, AuthRepository,         │
│  BackupRepository, SyncRepository                            │
│  Validation, defaults, snapshot import/export, outbox sync.  │
└──────────────────────────┬──────────────────────────────────┘
                           │ SQL / SharedPreferences      ▲ rows
                           ▼                              │
┌─────────────────────────────────────────────────────────────┐
│                     DATA LAYER                               │
│  Room: ClassDatabase + ClassDao + StudentDao (8 tables)      │
│  SharedPreferences: UserPreferences, SettingsPreferences     │
│  Files: PhotoStore, SoundStore, sync outbox JSON             │
└─────────────────────────────────────────────────────────────┘
```

**Pattern:** MVVM (Model–View–ViewModel) with a repository layer.
**Dependency injection:** manual, via a single `AppContainer` singleton — no Hilt/Dagger.
**Concurrency:** Kotlin coroutines + `Flow`. Room queries return `Flow`, so any database change automatically re-renders every screen watching that table.

## 1.3 How one user action travels

Example: the user saves a new class.

```
AddClassScreen "Save Class" button
   → ClassViewModel.save(item, context)
       → ClassRepository.save(item)
           → checks subject is not blank
           → ClassDao.commit(item, now)          ← one SQL transaction
               ├─ INSERT into classes
               └─ INSERT into change_log (outbox row)
       → ReminderScheduler.cancel(old id)        (edit case)
       → ReminderScheduler.schedule(new item)    (AlarmManager)
   → onSaved(savedId) → navigate to Details screen
   → Room emits a new list through ClassDao.getAll(): Flow
   → ClassViewModel.allClasses updates
   → every screen collecting it (Home, Schedule, Progress) recomposes
```

Two important consequences:

1. **Screens never poll the database.** They observe it.
2. **Every write is logged** in `change_log`, so a future server sync can replay the changes (that is what the outbox is for).

## 1.4 Key design decisions

| Decision | Why it matters |
|---|---|
| Offline-first (Room + SharedPreferences) | The app works with no internet and no login server |
| Manual DI (`AppContainer`) | No annotation processor, fewer build failures, easy to trace |
| `StateFlow` in ViewModels | Survives configuration changes and recomposition |
| `Flow` from Room | Single source of truth, automatic UI refresh |
| Validation in the repository | Screens stay thin; bad data never reaches SQL |
| Soft "sync" to a local file | Demonstrates an outbox pattern without needing a backend |
| Local accounts with PBKDF2 | Real password hashing even though accounts stay on-device |
| Emoji + `MaterialTheme` colors | Fast, dependency-free visual identity |

---

# Part 2 — Build and configuration

## 2.1 `settings.gradle.kts`

Declares where Gradle finds plugins and libraries, then defines the project.

```kotlin
pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "ClassHub"
include(":app")
```

- `pluginManagement` → where Gradle downloads the Android and Kotlin plugins.
- `dependencyResolutionManagement` with `FAIL_ON_PROJECT_REPOS` → libraries may only be declared centrally here, not inside modules. Keeps dependency sources consistent.
- The app is a single-module project: root `ClassHub` plus module `:app`.

## 2.2 Root `build.gradle.kts`

```kotlin
plugins {
    id("com.android.application") version "8.13.2" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
    id("com.google.devtools.ksp") version "2.0.21-1.0.28" apply false
}
```

Declares plugin versions once for the whole build; `apply false` means "resolve it, but do not apply it to the root project". The `:app` module applies them.

- `com.android.application` — Android build system (AGP 8.13.2).
- `org.jetbrains.kotlin.android` — Kotlin compiler for Android.
- `org.jetbrains.kotlin.plugin.compose` — the Compose compiler plugin (required from Kotlin 2.0 onward).
- `com.google.devtools.ksp` — Kotlin Symbol Processing, used to generate Room's database code.

## 2.3 `gradle/libs.versions.toml`

A **version catalog**: one place that defines every library version, so modules reference aliases instead of hard-coded coordinates.

| Key | Version | Purpose |
|---|---|---|
| `agp` | 8.13.2 | Android Gradle Plugin |
| `kotlin` | 2.0.21 | Kotlin language/compiler |
| `ksp` | 2.0.21-1.0.28 | Symbol processing for Room |
| `coreKtx` | 1.15.0 | Kotlin extensions for Android framework |
| `lifecycle` | 2.8.7 | ViewModel + `collectAsStateWithLifecycle` family |
| `activityCompose` | 1.9.3 | `setContent`, `rememberLauncherForActivityResult` |
| `composeBom` | 2024.12.01 | Compose Bill of Materials (keeps all Compose artifacts in sync) |
| `navigation` | 2.8.5 | Navigation Compose |
| `room` | 2.6.1 | SQLite ORM |
| `coroutines` | 1.9.0 | Coroutine runtime for Android |
| `desugarJdkLibs` | 2.1.5 | Lets `java.time` work on API 23–25 |
| `junit`, `androidxJunit`, `espressoCore` | 4.13.2 / 1.2.1 / 3.6.1 | Test dependencies |

Why the catalog matters: bumping Room to a new version is a one-line edit, and every module stays consistent.

## 2.4 `gradle.properties`

```properties
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
android.useAndroidX=true
android.nonTransitiveRClass=true
kotlin.code.style=official
kotlin.compiler.execution.strategy=in-process
org.gradle.java.home=C:\\Program Files\\Java\\jdk-17
```

- `-Xmx2048m` — Gradle daemon gets up to 2 GB RAM.
- `nonTransitiveRClass=true` — each module only sees its own `R` class (faster builds).
- `kotlin.compiler.execution.strategy=in-process` — avoids a Windows file-lock issue with the Kotlin daemon's incremental caches. Comment explains it.
- `org.gradle.java.home` — pins Gradle to JDK 17, because the Kotlin 2.0.x embedded compiler cannot run on Java 25.

## 2.5 `app/build.gradle.kts`

The module configuration. Key sections:

```kotlin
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
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}
```

- `namespace` → base package used to generate `R` and resolve `.MainActivity` names in the manifest.
- `minSdk 23` / `targetSdk 36` → runs on Android 6.0 and up, built against Android 16 APIs.
- **Core library desugaring** → `java.time.LocalDate`, `LocalTime`, `YearMonth` and `TemporalAdjusters` are used heavily, but they only exist natively from API 26. Desugaring back-ports them to API 23.
- Java/Kotlin target 17 → modern language features, consistent bytecode level.
- `compose = true` → enables the Compose compiler plugin.

Dependencies:

```kotlin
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
implementation(libs.androidx.room.runtime)
implementation(libs.androidx.room.ktx)
ksp(libs.androidx.room.compiler)
implementation(libs.kotlinx.coroutines.android)
coreLibraryDesugaring(libs.desugar.jdk.libs)
```

`ksp(...)` is a compile-time dependency: Room's compiler reads `@Entity`/`@Dao` annotations and generates `ClassDatabase_Impl`, DAO implementations and validation code at build time.

`debugImplementation(libs.androidx.compose.ui.tooling)` enables the Layout Inspector/Preview in debug builds only; `testImplementation`/`androidTestImplementation` add JUnit and Compose UI test support.

## 2.6 `app/proguard-rules.pro`

```text
# Add project specific ProGuard rules here.
```

Empty placeholder. Release builds currently have `isMinifyEnabled = false`, so no shrinking/obfuscation rules are needed.

## 2.7 Gradle wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/*`)

Pins the exact Gradle version for the project, so every machine builds with the same Gradle. `gradle-wrapper.jar` is the bootstrap that downloads/executes that version; `gradle-wrapper.properties` stores the distribution URL. You never edit these by hand — Android Studio regenerates them.

## 2.8 `local.properties` (not in git)

```properties
sdk.dir=C\:\\Andriod
```

Machine-specific path to the Android SDK. It is intentionally git-ignored because it differs on every computer.

## 2.9 `.gitignore`

```text
/local.properties
/.gradle/
/.kotlin/
/.idea/
*.iml
/build/
/app/build/
.DS_Store
Thumbs.db
```

Keeps the repository clean: no local SDK path, no caches, no IDE state, no build output.

---

# Part 3 — App entry points

## 3.1 `AndroidManifest.xml`

```xml
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
<uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM" />
<uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />

<application
    android:name=".ClassHubApp"
    android:allowBackup="true"
    android:label="@string/app_name"
    android:supportsRtl="true"
    android:theme="@style/Theme.ClassHub">

    <activity android:name=".MainActivity" android:exported="true" ...>
        <intent-filter>
            <action android:name="android.intent.action.MAIN" />
            <category android:name="android.intent.category.LAUNCHER" />
        </intent-filter>
    </activity>

    <receiver android:name=".reminders.ReminderReceiver" android:exported="false" />
</application>
```

Line by line:

- `POST_NOTIFICATIONS` → required from Android 13 to show any notification.
- `SCHEDULE_EXACT_ALARM` → needed for `AlarmManager.setExactAndAllowWhileIdle`, so a class reminder fires at the exact minute.
- `RECEIVE_BOOT_COMPLETED` → declared so the app *may* listen for reboots (note: there is no boot receiver class yet, so alarms are not rescheduled after a restart — see limitations).
- `android:name=".ClassHubApp"` → uses the custom `Application` subclass (creates the notification channel).
- `MainActivity` with `MAIN`/`LAUNCHER` → this is the icon the user taps.
- `ReminderReceiver` registered with `exported="false"` → only this app can send it broadcasts; it is the target of the `PendingIntent` created by the scheduler.

## 3.2 `ClassHubApp.kt`

```kotlin
class ClassHubApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        createNotificationChannel()
    }
    ...
    companion object {
        lateinit var instance: ClassHubApp
            private set
        const val REMINDER_CHANNEL_ID = "class_reminders"
    }
}
```

What it does:

1. Runs before any activity when the process starts.
2. Saves a global `instance` — used by `PhotoStore` (for `filesDir`) and by every ViewModel factory (`ClassHubApp.instance.applicationContext`).
3. Creates the "Class Reminders" `NotificationChannel` with `IMPORTANCE_HIGH` on Android 8+ (`createNotificationChannel` returns early below API 26 because channels did not exist).

## 3.3 `MainActivity.kt`

```kotlin
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val settings = remember { AppContainer.get(applicationContext).settingsPreferences }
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
```

- The only Activity in the app; everything else is a Compose screen.
- Reads the saved theme preference as a `StateFlow`, so changing the theme in Profile instantly recreates the colors.
- `DisposableEffect` sets the status-bar icon color to match light/dark mode.
- `rememberNavController()` + `ClassHubNavHost` is the root of the whole navigation tree.

## 3.4 `AppContainer.kt`

```kotlin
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
        @Volatile private var INSTANCE: AppContainer? = null
        fun get(context: Context): AppContainer =
            INSTANCE ?: synchronized(this) { INSTANCE ?: AppContainer(context).also { INSTANCE = it } }
    }
}
```

- The **single object graph** of the app. Private constructor prevents accidental duplicates.
- Everything is `by lazy`: created the first time it is used, then reused. The database is therefore opened once per process.
- `@Volatile` + `synchronized` = thread-safe double-checked singleton (Compose and background coroutines can ask for it concurrently).
- `applicationContext` is stored, not an Activity, so nothing leaks.
- `LocalFileSyncDestination` is injected into `SyncRepository` as the `SyncDestination` interface — the only place where swapping in a real HTTP client later would be needed.

---

# Part 4 — Data layer

The data layer has four kinds of files:

1. **Entities** — Kotlin classes that describe database tables (`ClassEntity`, `StudentEntities.kt`).
2. **DAOs** — interfaces with SQL queries, implemented by Room at build time (`ClassDao`, `StudentDao`).
3. **Database** — owns the tables, version number and migrations (`ClassDatabase`).
4. **Repositories / stores** — validation and convenience APIs used by ViewModels (`ClassRepository`, `StudentRepository`, `AuthRepository`, `UserPreferences`, `SettingsPreferences`, `BackupRepository`, `BackupJson`, `SyncRepository`, `PhotoStore`, `SoundStore`).

## 4.1 `ClassEntity.kt`

```kotlin
@Entity(tableName = "classes")
data class ClassEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subject: String,
    val instructor: String = "",
    val room: String = "",
    val dayOfWeek: Int,             // 1 = Monday ... 7 = Sunday
    val startTime: String,          // "10:00"
    val endTime: String,            // "12:00"
    val notes: String = "",
    val reminderMinutes: Int = 15,  // 5, 10, 15, 30, 60; 0 = off
    val professorPhotoPath: String = "",
    val photoUrl: String = ""       // legacy column, kept for DB compatibility
)
```

Field by field:

| Field | Meaning and rules |
|---|---|
| `id` | Auto-generated primary key. `0` means "not saved yet" — the repositories use that as the insert signal. |
| `subject` | Course name. The only required field; the repository rejects blanks. |
| `instructor` | Professor name. Also used to build the initials avatar. |
| `room` | Free text; empty is shown as "Room not set". |
| `dayOfWeek` | `Int` matching `java.time.DayOfWeek.value` (Mon=1 … Sun=7). This is why the code can compare it directly to `LocalDate.now().dayOfWeek.value`. |
| `startTime` / `endTime` | `"HH:mm"` strings, chosen so they can be compared and parsed by `LocalTime.parse`. |
| `notes` | Unused by the current screens but available for the entity. |
| `reminderMinutes` | Minutes before class to fire the alarm. `0` disables it. |
| `professorPhotoPath` | Absolute path to a copy of the photo inside app-private storage. |
| `photoUrl` | Legacy column kept so old databases still migrate cleanly. |

`@Entity(tableName = "classes")` tells Room to generate a `classes` table; each property becomes a column with the same name.

## 4.2 `StudentEntities.kt`

Seven more tables, all in one file. Each is a plain `data class` plus Room annotations.

### `TaskEntity` → table `tasks`

```kotlin
@Entity(
    tableName = "tasks",
    indices = [Index(value = ["dueDate", "isDone"], name = "index_tasks_due_done")]
)
data class TaskEntity(
    val title: String, val subject: String = "", val dueDate: String,
    val time: String = "", val priority: Int = 1, val isDone: Boolean = false,
    val notes: String = ""
)
```

- `dueDate` is a `yyyy-MM-dd` string, which makes lexicographic sorting identical to date sorting and keeps SQL simple.
- `priority`: `0 = low`, `1 = medium`, `2 = high` (indexes into `priorityLabels` in the UI).
- `isDone` drives the checkbox and the dashboard progress bar.
- The composite index `(dueDate, isDone)` speeds up the two most common filters: "due today" and "not done yet".

### `EventEntity` → table `events`

```kotlin
@Entity(tableName = "events", indices = [Index(value = ["date"], name = "index_events_date")])
data class EventEntity(
    val title: String, val type: String = "Event",
    val date: String, val time: String = "",
    val important: Boolean = false, val notes: String = ""
)
```

- `type` is one of `Exam`, `Holiday`, `Event`, `Deadline` (the UI list `eventTypes`).
- `important` adds a ⭐ in the calendar and lists.
- Indexed on `date` because the calendar filters events per day.

### `AttendanceEntity` → table `attendance`

```kotlin
data class AttendanceEntity(
    val date: String, val subject: String, val status: String // Present, Absent, Late
)
```

- One row per class meeting. `status` is compared as a string in `attendanceStats()` and colored in the UI.
- Indexed on `date` for the "this week" query used by the progress screen.

### `GradeEntity` → table `grades`

```kotlin
data class GradeEntity(
    val subject: String, val assessment: String,
    val score: Double, val maxScore: Double, val date: String
)
```

- `score`/`maxScore` are stored separately, so any grading scale works. The average is always computed as a percentage.

### `NoteEntity` → table `notes`

```kotlin
data class NoteEntity(
    val subject: String, val title: String, val body: String,
    val updatedAt: Long = System.currentTimeMillis()
)
```

- `updatedAt` is an epoch-millis timestamp; notes are sorted newest-first and the value is refreshed on every save.

### `StudySessionEntity` → table `study_sessions`

```kotlin
data class StudySessionEntity(val date: String, val minutes: Int)
```

- One row per completed Pomodoro focus block. Progress screen sums the rows in the current week and divides by 60.

### `ChangeLogEntity` → table `change_log`

```kotlin
data class ChangeLogEntity(
    val entityType: String, // task, event, attendance, grade, note, study_session, class
    val entityId: Long,
    val operation: String,  // upsert or delete
    val changedAt: Long = System.currentTimeMillis(),
    val synced: Boolean = false
)
```

- This is the **outbox**. Every write also appends a row here, inside the same transaction.
- `synced = false` means "waiting for a future sync". `SyncRepository` flushes these and flips the flag.
- Indexed on `(synced, changedAt)` because the sync query is "unsynced, oldest first".

## 4.3 `ClassDatabase.kt`

```kotlin
@Database(
    entities = [ClassEntity::class, TaskEntity::class, EventEntity::class,
                AttendanceEntity::class, GradeEntity::class, NoteEntity::class,
                StudySessionEntity::class, ChangeLogEntity::class],
    version = 5,
    exportSchema = false
)
abstract class ClassDatabase : RoomDatabase() {
    abstract fun classDao(): ClassDao
    abstract fun studentDao(): StudentDao
}
```

- Room generates the concrete implementation of this abstract class plus both DAOs.
- `version = 5` is the schema version. `exportSchema = false` means no JSON schema is committed (fine for this project; normally you would export it).
- Two DAOs split responsibilities: `ClassDao` for `classes`, `StudentDao` for everything else.

### Migrations

The class defines four migrations so old installs do not crash or lose data:

| Migration | What it adds |
|---|---|
| `MIGRATION_1_2` | `ALTER TABLE classes ADD COLUMN professorPhotoPath` |
| `MIGRATION_2_3` | `ALTER TABLE classes ADD COLUMN photoUrl` (legacy) |
| `MIGRATION_3_4` | Creates `tasks`, `events`, `attendance`, `grades`, `notes`, `study_sessions` |
| `MIGRATION_4_5` | Creates `change_log`, then creates all seven indexes |

`MIGRATION_3_4` and `MIGRATION_4_5` use `CREATE TABLE IF NOT EXISTS` with the exact column types Room expects (`TEXT`, `INTEGER`, `REAL`, `INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL`). This must match the generated schema or Room's validation will fail at runtime.

### Singleton builder

```kotlin
fun get(context: Context): ClassDatabase =
    INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
            context.applicationContext, ClassDatabase::class.java, "classhub.db"
        ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
         .build().also { INSTANCE = it }
    }
```

- Same double-checked singleton idea as `AppContainer`.
- `"classhub.db"` is the SQLite file name in the app's private database directory.
- `.addMigrations(...)` registers the four migrations; without them Room would throw `IllegalStateException` when it finds an old version.

## 4.4 `ClassDao.kt`

```kotlin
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

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insert(item: ClassEntity): Long
    @Update suspend fun update(item: ClassEntity)
    @Delete suspend fun delete(item: ClassEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertChange(item: ChangeLogEntity)
    ...
}
```

Query by query:

| Function | SQL | Used by |
|---|---|---|
| `getAll()` | all classes ordered by weekday then time | `ClassRepository.allClasses` → every schedule UI |
| `getAllOnce()` | same, but one-shot | not called in the current UI (kept for backup/parity) |
| `getByDay(day)` | filter one weekday | available for per-day views (the screens currently filter in Kotlin) |
| `getById(id)` | single row | available for details lookups (the details screen filters the Flow instead) |
| `insert` / `update` / `delete` | CRUD | only called from the transaction helpers below |
| `insertChange` | append an outbox row | every commit/remove |

`REPLACE` conflict strategy means inserting an existing primary key updates that row instead of throwing.

### Transaction helpers

```kotlin
@Transaction
suspend fun commit(item: ClassEntity, now: Long): Long {
    val id = if (item.id == 0L) insert(item) else { update(item); item.id }
    insertChange(ChangeLogEntity(entityType = "class", entityId = id,
                                 operation = "upsert", changedAt = now))
    return id
}

@Transaction
suspend fun remove(item: ClassEntity, now: Long) {
    delete(item)
    insertChange(ChangeLogEntity(entityType = "class", entityId = item.id,
                                 operation = "delete", changedAt = now))
}
```

- `@Transaction` guarantees the data row and the outbox row are written together — either both succeed or neither does.
- `commit` returns the id, so a new class can be navigated to immediately.
- These are `suspend` because Room executes them off the main thread.

## 4.5 `StudentDao.kt`

Same idea, one DAO for the seven student tables. It is organised into five groups.

### 1. Observables (return `Flow`)

```kotlin
@Query("SELECT * FROM tasks ORDER BY CASE WHEN isDone = 1 THEN 1 ELSE 0 END, dueDate, time")
fun tasks(): Flow<List<TaskEntity>>
```

- Unfinished tasks first (`isDone = 1` sorts last), then by date, then time. That ordering is what the Tasks screen shows.
- `events()`, `attendance()`, `grades()`, `notes()`, `studySessions()` and `changeLog()` follow the same pattern with their own ordering (most recent first for records, oldest first for the outbox).

### 2. Snapshot reads (`suspend`, one-shot)

`allTasksOnce()`, `allEventsOnce()`, `allAttendanceOnce()`, `allGradesOnce()`, `allNotesOnce()`, `allStudySessionsOnce()` return plain lists ordered by id. These feed `StudentRepository.snapshot()` for export/sync.

`pendingChangeCount()` and `pendingChangesOnce()` are the two queries behind the sync badge and the flush operation:
```sql
SELECT COUNT(*) FROM change_log WHERE synced = 0
SELECT * FROM change_log WHERE synced = 0 ORDER BY changedAt, id
```

### 3. Low-level writes

Plain `@Insert`, `@Update`, `@Delete` for each entity, plus `insertStudySession`, `insertChange`, and:

```kotlin
@Query("UPDATE change_log SET synced = 1 WHERE id IN (:ids)")
suspend fun markSynced(ids: List<Long>)
```

Room expands `:ids` into a SQL `IN (...)` list.

### 4. Atomic operations with outbox logging

One `commitX`/`removeX` pair per entity: `commitTask`/`removeTask`, `commitEvent`/`removeEvent`, `commitAttendance`/`removeAttendance`, `commitGrade`/`removeGrade`, `commitNote`/`removeNote`, `commitStudySession`.

Pattern (tasks shown):

```kotlin
@Transaction
suspend fun commitTask(item: TaskEntity, now: Long) {
    val id = if (item.id == 0L) insertTask(item) else { updateTask(item); item.id }
    insertChange(ChangeLogEntity(entityType = "task", entityId = id,
                                 operation = "upsert", changedAt = now))
}
```

Note the differences per entity: attendance and grades are insert-only in the UI (no edit flow), so they always `insert` and log an `upsert`; notes and tasks support editing, so they branch on `id == 0L`.

### 5. Full snapshot replacement

```kotlin
@Transaction
suspend fun replaceSnapshot(tasks, events, attendance, grades, notes, sessions, now) {
    clearTasks(); clearEvents(); clearAttendance()
    clearGrades(); clearNotes(); clearStudySessions()
    insertTasks(tasks); ...
    insertChange(ChangeLogEntity(entityType = "snapshot", entityId = 0,
                                 operation = "import", changedAt = now))
}
```

- "Replace everything" semantics for backup import: delete all six tables, insert the imported rows, log one `snapshot/import` outbox entry.
- One transaction → an interrupted import cannot leave half the data.
- `clearX()` and the list `insertX(items)` helpers exist only for this.

## 4.6 `ClassRepository.kt`

```kotlin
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
```

- Exposes the database Flow directly — no transformation needed.
- Validation lives here: `require(...)` throws `IllegalArgumentException`, which `ClassViewModel` catches and turns into a UI error message.
- Deleting a class also deletes its copied professor photo, so private storage does not grow forever.
- `System.currentTimeMillis()` is passed into the DAO so the timestamp is captured in one place (and could be replaced by a clock injection in tests).

## 4.7 `StudentRepository.kt`

The biggest validation layer. It exposes seven Flows and one save/delete method per entity, plus snapshot import/export.

```kotlin
data class StudentSnapshot(
    val tasks: List<TaskEntity>, val events: List<EventEntity>,
    val attendance: List<AttendanceEntity>, val grades: List<GradeEntity>,
    val notes: List<NoteEntity>, val studySessions: List<StudySessionEntity>
)
```

`StudentSnapshot` is the in-memory shape of "the whole student dataset", used by backup and sync.

### Validation helpers

```kotlin
private fun required(value: String, label: String): String {
    val trimmed = value.trim()
    require(trimmed.isNotBlank()) { "$label is required." }
    return trimmed
}

private fun isoDate(value: String, label: String): String {
    val trimmed = value.trim()
    try { LocalDate.parse(trimmed) }
    catch (e: DateTimeParseException) {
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
```

- `required` trims and rejects blanks with a human-readable message.
- `isoDate` uses `LocalDate.parse` as the validator, which accepts exactly `yyyy-MM-dd`.
- `optionalTime` accepts `""`, otherwise expects `H:MM`/`HH:MM`, and **normalizes** to two-digit form (`9:5` → `09:05`).

### Save methods — the same recipe everywhere

```kotlin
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
```

1. Build a cleaned copy (trim + validate).
2. Write it atomically with its outbox row.

Special cases:

- `addGrade` additionally asserts `score >= 0` and `maxScore > 0`.
- `saveNote` forces `updatedAt = System.currentTimeMillis()` so the sort order is correct.
- `addStudySession(minutes)` rejects `<= 0` and stamps `date = today()`.
- `deleteX` simply forwards to the DAO's `removeX` with the current time.

### Snapshot methods

```kotlin
suspend fun snapshot(): StudentSnapshot = StudentSnapshot(
    tasks = dao.allTasksOnce(), events = dao.allEventsOnce(), ...
)

suspend fun replaceSnapshot(snapshot: StudentSnapshot) {
    validateSnapshot(snapshot)
    dao.replaceSnapshot(..., now = System.currentTimeMillis())
}
```

- `snapshot()` is the export/backup read path.
- `replaceSnapshot()` validates the whole document **before** touching the database (`validateSnapshot`), so a malformed backup cannot wipe real data.
- `companion object { fun today(): String = LocalDate.now().toString() }` is the shared "today as yyyy-MM-dd" helper used by the UI dialogs and the timer.

## 4.8 `UserAccount.kt`

```kotlin
data class UserAccount(val name: String, val email: String)

data class AuthResult(val success: Boolean, val message: String? = null) {
    companion object {
        fun ok() = AuthResult(success = true)
        fun error(message: String) = AuthResult(success = false, message = message)
    }
}
```

Two tiny value types: the logged-in user and the outcome of a login/signup (success flag + optional error message shown in the UI).

## 4.9 `UserPreferences.kt` and `AuthRepository.kt`

### `AuthRepository` — thin façade

```kotlin
class AuthRepository(context: Context) {
    private val prefs = UserPreferences(context)
    fun currentUser(): UserAccount? = prefs.currentUser()
    suspend fun signUp(name, email, password) = prefs.signUp(name, email, password)
    suspend fun login(email, password): AuthResult {
        if (email.isBlank() || password.isBlank())
            return AuthResult.error("Please enter your email and password.")
        return prefs.login(email, password)
    }
    fun logout() = prefs.logout()
}
```

Keeps `AuthViewModel` independent of `SharedPreferences` details and adds one extra blank-check before delegating.

### `UserPreferences` — the real account store

Backed by `SharedPreferences("classhub_auth")`. Key facts:

**Validation**
```kotlin
private fun validate(name, email, password): String? = when {
    name.isBlank() -> "Please enter your name."
    !EMAIL_PATTERN.matches(email.trim()) -> "Please enter a valid email address."
    password.length < 6 -> "Password must be at least 6 characters."
    else -> null
}
```
Email regex: `^[^@\s]+@[^@\s]+\.[^@\s]+$`.

**Password hashing**
```kotlin
private fun writeCredential(email: String, password: String) {
    val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
    val algorithm = credentialAlgorithm()      // PBKDF2WithHmacSHA256 on API 26+, SHA1 below
    val hash = derive(password, salt, ITERATIONS, algorithm)
    prefs.edit()
        .putString(saltKey(email), Base64.encodeToString(salt, Base64.NO_WRAP))
        .putString(algorithmKey(email), algorithm)
        .putInt(iterationsKey(email), ITERATIONS)
        .putString(passwordKey(email), Base64.encodeToString(hash, Base64.NO_WRAP))
        .apply()
}
```
- PBKDF2, 16-byte random salt per account, 65,000 iterations, 256-bit key.
- The algorithm and iteration count are stored **with** the hash, so future upgrades can re-hash without breaking old accounts.
- `derive(...)` wraps `SecretKeyFactory` + `PBEKeySpec`.

**Verification**
```kotlin
private fun verify(email, password, storedHash): Boolean {
    val encodedSalt = prefs.getString(saltKey(email), null)
    if (encodedSalt == null) {                          // legacy unsalted SHA-256
        return isLegacyHash(storedHash) && constantTime(legacyHash(password), storedHash)
    }
    ...
    return MessageDigest.isEqual(derived, stored)        // constant-time comparison
}
```
- Legacy hashes (64 hex chars) are accepted once and then transparently upgraded on successful login (`if (isLegacyHash(storedHash)) writeCredential(...)`).
- `MessageDigest.isEqual` prevents timing attacks.

**Brute-force throttling**
```kotlin
private fun registerFailure(email: String): AuthResult {
    val attempts = prefs.getInt(failedKey(email), 0) + 1
    if (attempts >= MAX_ATTEMPTS) {          // 5
        prefs.edit().putInt(failedKey(email), 0)
            .putLong(lockKey(email), System.currentTimeMillis() + LOCK_DURATION_MS) // 60 s
            .apply()
        return AuthResult.error("Too many attempts. Try again in ${LOCK_DURATION_MS / 1000} seconds.")
    }
    ...
    return AuthResult.error("Incorrect password.")
}
```
- Lock state is checked at the start of `login()` and the remaining seconds are reported.

**Session**
- `setCurrent(email, name)` stores `logged_in = true` and `current_email`; `currentUser()` rebuilds `UserAccount` from those.
- `logout()` clears the session but keeps the account (passwords are not deleted).
- `nameKey/passwordKey/saltKey/...` build per-account preference keys like `account_yul@x.com:password`.
- `normalized(email)` lowercases and trims, so `A@B.com` and `a@b.com` are the same account.

## 4.10 `SettingsPreferences.kt`

```kotlin
class SettingsPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("classhub_settings", MODE_PRIVATE)
    private val _themeMode = MutableStateFlow(prefs.getInt(KEY_THEME, THEME_SYSTEM))
    val themeMode: StateFlow<Int> = _themeMode
    private val _customSoundPath = MutableStateFlow(prefs.getString(KEY_SOUND, "").orEmpty())
    val customSoundPath: StateFlow<String> = _customSoundPath
    fun setThemeMode(mode: Int) { prefs.edit().putInt(KEY_THEME, mode).apply(); _themeMode.value = mode }
    fun setCustomSoundPath(path: String) { ... }
    companion object { const val THEME_SYSTEM = 0; ... }
}
```

- Wraps two persisted settings — theme mode and reminder sound path — and republishes them as `StateFlow`, so Compose can react immediately.
- The same object is created lazily by `AppContainer`, so every screen sees the same values.
- `THEME_SYSTEM / LIGHT / DARK` constants are the values `MainActivity` switches on.

## 4.11 `PhotoStore.kt`

```kotlin
object PhotoStore {
    fun save(context: Context, uri: Uri): String? = runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        write(bytes)
    }.getOrNull()

    private fun write(bytes: ByteArray): String {
        val file = File(ClassHubFiles.dir(), "prof_${System.currentTimeMillis()}.jpg")
        file.writeBytes(bytes)
        return file.absolutePath
    }

    fun delete(path: String?) { if (path.isNullOrBlank()) return; runCatching { File(path).delete() } }
}
```

- **Why copy the image?** A `content://` URI from the photo picker is temporary permission-based; copying the bytes into `filesDir` means the photo still exists after a restart.
- File name uses the timestamp, so two photos never collide.
- `runCatching` makes every failure non-fatal (returns `null` instead of crashing).
- `delete` is used when the user removes/replaces a photo or deletes a class.
- `ClassHubFiles.dir()` reads `ClassHubApp.instance.filesDir` — the private app folder.

## 4.12 `SoundStore.kt`

Same pattern as `PhotoStore`, for audio:

```kotlin
object SoundStore {
    fun save(context: Context, uri: Uri): String? = runCatching {
        val file = File(context.applicationContext.filesDir, "reminder_${System.currentTimeMillis()}.mp3")
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        file.absolutePath
    }.getOrNull()
    fun delete(path: String?) { ... }
}
```

- Streams with `copyTo` (better than loading a whole song in memory).
- The extension is always `.mp3`, but Android's media frameworks sniff content, so other formats usually play fine.
- The saved path goes into `SettingsPreferences`; `ReminderReceiver` reads it when building the notification.

## 4.13 `BackupJson.kt`

A dependency-free JSON codec (uses `org.json` from the Android SDK) for the whole dataset.

```kotlin
object BackupJson {
    private const val VERSION = 1

    fun encode(snapshot: StudentSnapshot, changes: List<ChangeLogEntity> = emptyList()): String
    fun decode(json: String): StudentSnapshot
}
```

**Encode** builds one `JSONObject`:

```json
{
  "version": 1,
  "exportedAt": 1764...,
  "tasks":        [ { "id":1, "title":"...", "dueDate":"2026-12-15", ... } ],
  "events":       [ ... ],
  "attendance":   [ ... ],
  "grades":       [ ... ],
  "notes":        [ ... ],
  "studySessions":[ ... ],
  "changes":      [ { "entityType":"task", "entityId":1, "operation":"upsert", "changedAt":... } ]
}
```

- `changes` is only present when syncing (it is the outbox), not for normal backups.
- Every entity gets its own `array(...)` helper:
  ```kotlin
  private fun <T> array(items: List<T>, encode: (T) -> JSONObject): JSONArray =
      JSONArray().apply { items.forEach { put(encode(it)) } }
  ```

**Decode** is the exact inverse:

- Rejects unknown versions: `if (root.optInt("version", -1) != VERSION) throw IllegalArgumentException("Unsupported backup version.")`.
- Uses `optString`/`optInt`/`optBoolean` with defaults everywhere, so missing fields do not crash.
- `objects(root, key)` turns an optional JSON array into `List<JSONObject>`; a missing key becomes an empty list.

Because the format is plain and versioned, a backup made today can still be imported after the app changes.

## 4.14 `BackupRepository.kt`

```kotlin
class BackupRepository(context, studentRepository, syncRepository) {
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
```

- Works with any `Uri` from the Storage Access Framework, so the user can choose Google Drive, Downloads, etc.
- `use { }` closes streams automatically.
- **Export also marks the outbox as synced** — exporting is treated as "the data left the device".
- Both methods return `Result<Int>` where the `Int` is the number of records, which `DataViewModel` turns into "Exported 12 records".
- `count()` is an extension function scoped to the class, keeping the summary logic in one place.

## 4.15 `SyncRepository.kt`

```kotlin
interface SyncDestination { suspend fun push(payload: String): Result<Unit> }

class LocalFileSyncDestination(context: Context) : SyncDestination {
    private val file = File(context.applicationContext.filesDir, "classhub-sync-outbox.json")
    override suspend fun push(payload: String): Result<Unit> = runCatching { file.writeText(payload) }
}

class SyncRepository(dao, studentRepository, destination) {
    val pendingChanges: Flow<List<ChangeLogEntity>> = dao.changeLog()
    suspend fun pendingCount(): Int = dao.pendingChangeCount()

    suspend fun syncOffline(): Result<Int> = runCatching {
        val changes = dao.pendingChangesOnce()
        if (changes.isEmpty()) return@runCatching 0
        val payload = BackupJson.encode(studentRepository.snapshot(), changes)
        destination.push(payload).getOrThrow()
        dao.markSynced(changes.map { it.id })
        changes.size
    }

    suspend fun markAllSynced() { ... }
}
```

- `SyncDestination` is the seam for a real backend: implement `push` with an HTTP call and nothing else changes.
- The bundled implementation writes `classhub-sync-outbox.json` into app-private storage, so the whole outbox flow is demonstrable offline.
- `syncOffline()` sends **one payload containing the full snapshot plus the pending changes**, then marks exactly those change rows synced.
- Returns `0` when there is nothing to do, which the UI shows as "Everything is already synced offline."
- `markAllSynced()` is the bulk version used after a backup export.

---

# Part 5 — Reminders (alarms and notifications)

Class reminders are the only part of the app that runs outside the UI process. Two files do all the work.

## 5.1 `ReminderScheduler.kt`

```kotlin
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
```

Step by step:

1. **`reminderMinutes <= 0` → return.** `0` is the "Off" chip in Add Class, so no alarm is registered.
2. **Compute the next trigger** with `nextOccurrence`.
3. **Build an explicit `Intent`** targeting `ReminderReceiver`, carrying the three strings a notification needs.
4. **Request code = `item.id.toInt()`.** Android identifies pending intents by (request code, intent filter), so each class gets its own alarm slot. `FLAG_UPDATE_CURRENT` rewrites the extras when rescheduling; `FLAG_IMMUTABLE` is required from Android 12 for security.
5. **Exact vs inexact alarm.** From Android 12 (API 31), `SCHEDULE_EXACT_ALARM` can be denied by the user; the code checks `canScheduleExactAlarms()` and falls back to an inexact `setAndAllowWhileIdle`, which still fires approximately on time. `RTC_WAKEUP` means "wall-clock time, wake the device", and `AllowWhileIdle` lets it fire in Doze.

### Computing the next occurrence

```kotlin
private fun nextOccurrence(item: ClassEntity): Long? {
    val now = LocalDateTime.now()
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
```

- Looks at today plus the next seven days, so a class on any weekday is found exactly once, even if today's time has already passed (it then targets next week).
- `atTime(startTime).minusMinutes(reminder)` gives the notification moment.
- Converted to epoch milliseconds in the system time zone, which is what `AlarmManager` expects.
- Returns `null` if this week's instant is already in the past — the caller simply schedules nothing (a weekly alarm is not repeated automatically; see limitations).

### Cancelling

```kotlin
fun cancel(context: Context, id: Long) {
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pi = PendingIntent.getBroadcast(
        context, id.toInt(),
        Intent(context, ReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    am.cancel(pi)
}
```

Recreates the same pending intent (same request code + receiver) and cancels it. `ClassViewModel.save` calls it before rescheduling an edited class, and `delete` calls it so no alarm survives a deleted class.

## 5.2 `ReminderReceiver.kt`

```kotlin
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val subject = intent.getStringExtra("subject") ?: return
        val room = intent.getStringExtra("room") ?: ""
        val start = intent.getStringExtra("start") ?: ""
        ...
    }
}
```

The alarm fires → Android calls `onReceive` in your app process → the code builds and posts a notification.

**Custom sound handling**

```kotlin
val soundPath = SettingsPreferences(context).customSoundPath.value
    .takeIf { it.isNotBlank() && File(it).exists() }
val soundUri = soundPath?.let { Uri.fromFile(File(it)) }

val channelId = if (soundPath != null) "class_reminders_${soundPath.hashCode()}" else "class_reminders"
```

- Uses the stored custom sound only if the file still exists.
- **Why a new channel id per sound?** Notification channels are immutable after creation. To apply a newly chosen sound, the code creates a brand-new channel id derived from the sound path.
- Falls back to `class_reminders` (the channel created in `ClassHubApp`).

**Channel creation**

```kotlin
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    val channel = NotificationChannel(channelId, "Class Reminders", IMPORTANCE_HIGH).apply {
        if (soundUri != null) {
            setSound(soundUri, AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build())
        }
    }
    nm.createNotificationChannel(channel)
}
```

`IMPORTANCE_HIGH` gives heads-up notifications. Creating the channel again with the same id is a no-op, which is why this is safe to run on every alarm.

**Permission guard**

```kotlin
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
    != PackageManager.PERMISSION_GRANTED
) return
```

On Android 13+ a notification is silently dropped if the permission is missing, so the receiver returns early instead of pretending to post.

**Posting**

```kotlin
val notification = NotificationCompat.Builder(context, channelId)
    .setSmallIcon(R.drawable.ic_notification)
    .setContentTitle("Upcoming: $subject")
    .setContentText("Starts at $start · Room $room")
    .setPriority(NotificationCompat.PRIORITY_HIGH)
    .setAutoCancel(true)
    .apply { if (soundUri != null) setSound(soundUri) }
    .build()

nm.notify(subject.hashCode(), notification)
```

- `setAutoCancel(true)` removes it when tapped.
- `notify(id = subject.hashCode())` means two classes with the same name replace each other's notification instead of stacking.
- `setPriority` is the pre-Android 8 equivalent of channel importance.

---

# Part 6 — ViewModels

ViewModels hold screen state and talk to repositories. Every factory pulls its dependencies from `AppContainer`, which is why screens can call `viewModel(factory = XViewModel.Factory)` without arguments.

## 6.1 `AuthViewModel.kt`

```kotlin
class AuthViewModel(private val repository: AuthRepository) : ViewModel() {
    private val _currentUser = MutableStateFlow(repository.currentUser())
    val currentUser: StateFlow<UserAccount?> = _currentUser
    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy

    fun signUp(name, email, password, onResult: (AuthResult) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.signUp(name, email, password)
            if (result.success) _currentUser.value = repository.currentUser()
            onResult(result)
            _isBusy.value = false
        }
    }
    fun login(...) { /* same shape */ }
    fun logout() { repository.logout(); _currentUser.value = null }
}
```

- `currentUser` starts from the persisted session, so Home can greet the user immediately.
- `isBusy` disables the buttons and changes the label to "Please wait...".
- The result is delivered through an `onResult` callback rather than another state flow, which keeps the error text local to each form.
- The factory injects `AppContainer.get(ClassHubApp.instance.applicationContext).authRepository`.

## 6.2 `ClassViewModel.kt`

```kotlin
val allClasses: StateFlow<List<ClassEntity>> =
    repository.allClasses.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
```

- `stateIn` converts the Room `Flow` into a `StateFlow` with an immediate `emptyList()` value, so Compose never has to handle `null`.
- `WhileSubscribed(5000)` stops the database subscription 5 s after the last collector leaves (e.g., screen rotated), then restarts automatically.

**Derived queries (pure functions on the current list)**

```kotlin
fun nextClass(): ClassEntity? {
    val now = LocalTime.now()
    val today = LocalDate.now().dayOfWeek.value
    return allClasses.value
        .filter { it.dayOfWeek == today }
        .filter { LocalTime.parse(it.startTime).isAfter(now) }
        .minByOrNull { LocalTime.parse(it.startTime) }
}

fun classesForDay(day: Int): List<ClassEntity> = allClasses.value.filter { it.dayOfWeek == day }
```

`nextClass()` = today's classes that have not started yet, earliest first. (Home actually uses its own `nextClassMoment` helper so it can also show a countdown across days, but this is the same idea.)

**Save with side effects**

```kotlin
fun save(item: ClassEntity, context: Context, onSaved: (Long) -> Unit = {}) {
    viewModelScope.launch {
        try {
            val savedId = repository.save(item)
            if (item.id != 0L) ReminderScheduler.cancel(context, item.id)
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
```

- Persists first, then schedules the alarm using the **saved** id.
- On edit, the old alarm is cancelled first so the old time never fires.
- Validation messages from the repository surface through `error`; unexpected failures get a generic message.
- `onSaved` lets the screen navigate only after success.

`delete()` cancels the alarm, deletes the row (and photo), and reports failures the same way. `clearError()` resets the message when the user types again.

## 6.3 `StudentViewModel.kt`

The largest ViewModel: six data flows plus all the analytics the Progress and Home screens display.

**Flows**

```kotlin
val tasks: StateFlow<List<TaskEntity>> = repository.tasks.stateIn(...)
val events: StateFlow<List<EventEntity>> = repository.events.stateIn(...)
val attendance: StateFlow<List<AttendanceEntity>> = repository.attendance.stateIn(...)
val grades: StateFlow<List<GradeEntity>> = repository.grades.stateIn(...)
val notes: StateFlow<List<NoteEntity>> = repository.notes.stateIn(...)
val studySessions = repository.studySessions.stateIn(...)
```

**Error wrapper**

```kotlin
private fun runSafe(operation: suspend () -> Unit) = viewModelScope.launch {
    try { operation(); _error.value = null }
    catch (e: IllegalArgumentException) { _error.value = e.message ?: "Please check the entered information." }
    catch (e: Exception) { _error.value = "Could not save changes. Please try again." }
}
```

Every write method is one line on top of it, e.g.:

```kotlin
fun saveTask(item: TaskEntity) = runSafe { repository.saveTask(item) }
fun toggleTask(item: TaskEntity) = runSafe { repository.saveTask(item.copy(isDone = !item.isDone)) }
```

`toggleTask` is the checkbox: it flips the flag and re-saves the same row (which also logs a new outbox entry).

**Dashboard helpers**

```kotlin
fun todayTasks() = tasks.value.filter { it.dueDate == today() }
fun pendingTasks() = tasks.value.filter { !it.isDone }.sortedBy { "${it.dueDate}${it.time}" }
fun upcomingExams() = events.value.filter { it.type == "Exam" && it.date >= today() }.sortedBy { "${it.date}${it.time}" }
fun upcomingDeadlines() = tasks.value.filter { !it.isDone && it.dueDate >= today() }.sortedBy { "${it.dueDate}${it.time}" }
```

Sorting by the concatenation `"date" + "time"` works because both are zero-padded fixed-width strings (`2026-12-15` + `09:30`).

**Attendance statistics (current week)**

```kotlin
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
```

`AttendanceStats.percentage = present * 100 / total` (0 when empty). `TemporalAdjusters.previousOrSame(MONDAY)` means "this week's Monday, or today if today is Monday".

**Grade average**

```kotlin
fun gradeAverage(): Int? {
    val scores = grades.value.mapNotNull { if (it.maxScore > 0) it.score * 100.0 / it.maxScore else null }
    return if (scores.isEmpty()) null else scores.average().toInt()
}
```
Every grade becomes a percentage, then the mean. `null` tells the UI to show "—".

**Study hours this week**

```kotlin
fun studyHoursThisWeek(): Int {
    val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val sunday = monday.plusDays(6)
    val minutes = studySessions.value.filter {
        runCatching { LocalDate.parse(it.date) in monday..sunday }.getOrDefault(false)
    }.sumOf { it.minutes }
    return minutes / 60
}
```

**Free-time finder**

```kotlin
/** Free windows between 08:00 and 18:00 for a weekday (1 = Monday). */
fun freeTimeForDay(day: Int, classes: List<ClassEntity>): List<TimeRange> {
    val startOfDay = LocalTime.of(8, 0)
    val endOfDay = LocalTime.of(18, 0)
    val busy = classes.filter { it.dayOfWeek == day }
        .mapNotNull { runCatching { LocalTime.parse(it.startTime) to LocalTime.parse(it.endTime) }.getOrNull() }
        .sortedBy { it.first }

    val ranges = mutableListOf<TimeRange>()
    var cursor = startOfDay
    busy.forEach { (from, to) ->
        if (from.isAfter(cursor)) ranges.add(TimeRange(cursor, from))
        if (to.isAfter(cursor)) cursor = to
    }
    if (cursor.isBefore(endOfDay)) ranges.add(TimeRange(cursor, endOfDay))
    return ranges.filter { java.time.Duration.between(it.start, it.end) >= java.time.Duration.ofMinutes(30) }
}
```

This is an interval-subtraction algorithm: walk through the day's classes in order, keep a `cursor` at the end of the last busy block, and record the gap before each class. Overlapping classes are handled by `if (to.isAfter(cursor)) cursor = to`. Only gaps ≥ 30 minutes are returned.

**Study recommendations**

```kotlin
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
```

Pairs the three nearest deadlines with today's first three free slots (falling back to a text suggestion).

**Formatting**

```kotlin
fun prettyDate(date: String): String = runCatching {
    val parsed = LocalDate.parse(date)
    parsed.dayOfMonth.toString() + " " + parsed.month.name.lowercase().replaceFirstChar { it.uppercase() }
}.getOrDefault(date)
```
`2026-12-15` → `15 December`; invalid input is returned unchanged instead of throwing.

The file also defines the small value types used above:

```kotlin
data class AttendanceStats(val present: Int, val late: Int, val absent: Int) {
    val total: Int get() = present + late + absent
    val percentage: Int get() = if (total == 0) 0 else (present * 100) / total
}
data class TimeRange(val start: LocalTime, val end: LocalTime) {
    val label: String get() = "${start.toString().take(5)} – ${end.toString().take(5)}"
}
data class StudyRecommendation(val title: String, val detail: String)
```

## 6.4 `TimerViewModel.kt`

```kotlin
enum class TimerMode(val label: String, val minutes: Int) {
    FOCUS("Focus", 25), SHORT_BREAK("Short break", 5), LONG_BREAK("Long break", 15)
}

data class TimerUiState(
    val mode: TimerMode = TimerMode.FOCUS,
    val secondsLeft: Int = TimerMode.FOCUS.minutes * 60,
    val isRunning: Boolean = false,
    val focusSessions: Int = 0
)
```

The whole timer is one immutable state object updated by `copy(...)`.

```kotlin
fun selectMode(mode: TimerMode) {
    _state.value = TimerUiState(mode = mode, secondsLeft = mode.minutes * 60,
                                focusSessions = _state.value.focusSessions)
}
fun toggle() { _state.value = _state.value.copy(isRunning = !_state.value.isRunning) }
fun reset() { _state.value = _state.value.copy(secondsLeft = _state.value.mode.minutes * 60, isRunning = false) }
```

**The tick**

```kotlin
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
    } else TimerMode.FOCUS

    _state.value = TimerUiState(
        mode = nextMode,
        secondsLeft = nextMode.minutes * 60,
        isRunning = false,
        focusSessions = if (finishedFocus) current.focusSessions + 1 else current.focusSessions
    )
    if (finishedFocus) viewModelScope.launch { repository.addStudySession(TimerMode.FOCUS.minutes) }
}
```

- Counts down to **1**, then finishes.
- A finished focus block is always saved as 25 minutes, then followed by a break (every 4th → long break).
- A finished break returns to focus without incrementing the counter or saving anything.
- The screen drives `tick()` once per second while running:
  ```kotlin
  LaunchedEffect(state.isRunning) {
      while (state.isRunning) { delay(1000); vm.tick() }
  }
  ```
  `LaunchedEffect` keyed on `isRunning` cancels the loop on pause and restarts it on resume, so there is exactly one ticking coroutine.

## 6.5 `DataViewModel.kt`

```kotlin
val pendingCount: StateFlow<Int> = syncRepository.pendingChanges
    .map { changes -> changes.count { !it.synced } }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

private val _status = MutableStateFlow<String?>(null)
val status: StateFlow<String?> = _status

fun export(uri: Uri) = viewModelScope.launch {
    _status.value = backupRepository.export(uri).fold(
        onSuccess = { "Exported $it records to this device." },
        onFailure = { "Export failed: ${it.message ?: "Unknown error"}" }
    )
}
fun import(uri: Uri) = viewModelScope.launch { ... }
fun syncOffline() = viewModelScope.launch {
    _status.value = syncRepository.syncOffline().fold(
        onSuccess = { if (it == 0) "Everything is already synced offline." else "Flushed $it local changes offline." },
        onFailure = { "Sync failed: ${it.message ?: "Unknown error"}" }
    )
}
```

- `pendingCount` is a derived `StateFlow` — the Profile screen's "N local changes waiting".
- `status` holds a human-readable success/failure message; `Result.fold` keeps the two paths explicit.
- Only `syncOffline()` is currently wired to a button (Profile). `export`/`import` are ready but no screen calls them yet — see limitations.

---

# Part 7 — Navigation

## 7.1 `NavGraph.kt` — routes

```kotlin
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
    object EditClass : Screen("edit/{id}") { fun create(id: Long) = "edit/$id" }
    object Details : Screen("details/{id}") { fun create(id: Long) = "details/$id" }
    object Calendar : Screen("calendar")
    object Timer : Screen("timer")
    object Notifications : Screen("notifications")
}
```

Why a sealed class instead of raw strings: typos become compile errors, and the parameterised routes get type-safe `create(...)` helpers so no screen hand-builds `"details/$id"`.

## 7.2 Bottom bar

```kotlin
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
                icon = { Text(icon) }, label = { Text(label) }
            )
        }
    }
}
```

- `currentBackStackEntryAsState()` makes the selected item follow real navigation (including back presses).
- `popUpTo(Home) { saveState = true }` + `restoreState = true` = classic bottom-navigation behaviour: switching tabs does not stack duplicates, and each tab remembers its scroll position.
- `launchSingleTop` prevents re-navigating to the tab you are already on.
- Emoji are used as icons so no icon resources are needed.

## 7.3 Nav host

```kotlin
@Composable
fun ClassHubNavHost(navController: NavHostController) {
    val context = LocalContext.current
    val authRepository = remember { AppContainer.get(context).authRepository }
    val startDestination = remember {
        if (authRepository.currentUser() != null) Screen.Home.route else Screen.Onboarding.route
    }

    NavHost(navController, startDestination = startDestination) {
        composable(Screen.Onboarding.route) { OnboardingScreen(onLogin = ..., onSignUp = ...) }
        composable(Screen.Login.route) { LoginScreen(onBack, onSignUp, onSuccess) }
        composable(Screen.SignUp.route) { SignUpScreen(onBack, onLogin, onSuccess) }
        composable(Screen.Home.route) { HomeScreen(navController) }
        ...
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
```

- **Start destination is decided at runtime.** A remembered session goes straight to Home; otherwise the welcome screen appears. That is why the emulator opened on Home after the previous login.
- Screens receive callbacks (`onLogin`, `onSuccess`) instead of the `NavHostController` where possible, keeping them decoupled. The main tab screens do receive the controller because they use the bottom bar.
- `{id}` placeholders are read from `backStack.arguments` and converted to `Long`.
- `EditClass` and `AddClass` share the same composable (`AddClassScreen(editId = id)`).

```kotlin
private fun navigateToHomeAfterAuth(navController: NavHostController) {
    navController.navigate(Screen.Home.route) {
        popUpTo(0) { inclusive = true }
        launchSingleTop = true
    }
}
```

`popUpTo(0)` clears the **entire** back stack, so pressing Back on Home after signing in exits the app instead of returning to the login form.

## 7.4 Navigation utilities (`ui/common/NavUtils.kt`)

```kotlin
fun NavHostController.backOrHome() {
    if (previousBackStackEntry != null) navigateUp()
    else navigate(Screen.Home.route) { launchSingleTop = true }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
```

- `backOrHome()` makes the top-bar arrow never a no-op: normally it goes back, but if a screen was opened as the root (e.g., after a deep start destination) it lands on Home.
- `findActivity()` unwraps wrapper contexts (`ContextThemeWrapper` etc.) to get the real Activity. Home uses it to call `finish()` when the back arrow is pressed, so Back on the dashboard exits the app.

---

# Part 8 — Theme and shared UI

## 8.1 `ClassHubTheme.kt`

Two complete Material 3 color schemes plus custom shapes.

```kotlin
private val LightColors = lightColorScheme(
    primary = Color(0xFF5B4AC8),            // indigo/violet
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7E1FF),
    onPrimaryContainer = Color(0xFF1D1460),
    secondary = Color(0xFF00897B),          // teal
    secondaryContainer = Color(0xFFB9F2E6),
    tertiary = Color(0xFFE8608F),           // pink
    tertiaryContainer = Color(0xFFFFD9E5),
    background = Color(0xFFF7F6FC),         // very light lavender
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEFECF8),
    onSurfaceVariant = Color(0xFF4B4763),
    error = Color(0xFFB3261E),
    outline = Color(0xFFC9C4D8)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFC0ABFF),
    primaryContainer = Color(0xFF3D2F7C),
    secondary = Color(0xFF69DDC9),
    tertiary = Color(0xFFFF9EBD),
    background = Color(0xFF11101A),
    surface = Color(0xFF1D1C29),
    surfaceVariant = Color(0xFF2D2B3D),
    error = Color(0xFFFFB4AB),
    outline = Color(0xFF4C4861)
)
```

- The dark palette is not a mechanical inversion: containers get deeper shades and "on" colors get lighter, which is what Material 3 expects for contrast.
- Every screen uses `MaterialTheme.colorScheme.*`, so switching this one file restyles the whole app.

```kotlin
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
        typography = Typography(),   // Material 3 defaults
        content = content
    )
}
```

Very rounded corners (8→32 dp) give the app its soft, card-heavy look. Typography is left at Material defaults.

## 8.2 `CommonUi.kt` — reusable building blocks

### `SectionCard`

```kotlin
@Composable
fun SectionCard(title: String, subtitle: String? = null, modifier: Modifier = Modifier,
                content: @Composable () -> Unit) {
    Card(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
         colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}
```

A titled card with an optional caption — the base container for almost every section in the app (daily progress, attendance, grades, free time, …). Having one version keeps padding and corner radius consistent.

### `StatTile`

```kotlin
@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Card(...surface...) {
        Column(...padding(12.dp), horizontalAlignment = CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.headlineSmall)
            Text(label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
        }
    }
}
```

Big number on top, small caption below. Used in grids of two or three (Tasks counters, Progress analytics, timer stats).

### `EmptyState`

```kotlin
@Composable
fun EmptyState(emoji: String, title: String, message: String) { ... }
```
Centered emoji + title + explanation, shown when a list is empty ("No tasks yet", "No events yet", "No notes yet").

## 8.3 `AppBars.kt`

```kotlin
@Composable
fun BackTopAppBar(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = { IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        } },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            actionIconContentColor = MaterialTheme.colorScheme.onSurface
        )
    )
}
```

- One top bar for the entire app, so the back arrow, spacing and transparent background are identical everywhere.
- `actions` is an optional trailing slot (used for "Calendar", "Study timer").
- `AutoMirrored` arrow flips correctly in right-to-left languages, matching `supportsRtl="true"` in the manifest.
- `@OptIn(ExperimentalMaterial3Api::class)` is required because `TopAppBar` is still experimental in this Compose version.

## 8.4 `ProfessorAvatar.kt`

```kotlin
@Composable
fun ProfessorAvatar(photoPath: String?, name: String, modifier: Modifier = Modifier, size: Dp = 48.dp) {
    val localBitmap = remember(photoPath) {
        photoPath?.takeIf { it.isNotBlank() }?.let { path ->
            runCatching { BitmapFactory.decodeFile(path) }.getOrNull()?.asImageBitmap()
        }
    }
    Box(modifier.size(size).clip(CircleShape).background(primaryContainer), contentAlignment = Center) {
        if (localBitmap != null) {
            Image(bitmap = localBitmap, contentDescription = "Professor photo",
                  contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Text(name.trim().take(1).uppercase().ifBlank { "?" }, ...)
        }
    }
}
```

- Decodes the saved JPEG from disk once per path (`remember(photoPath)`), crops it into a circle.
- Falls back to the instructor's initial, or `?` if the name is empty.
- `runCatching` means a deleted/corrupt file simply shows the initial instead of crashing.

---

# Part 9 — Screens (UI layer)

Every screen follows the same structure:

```
@Composable fun XScreen(navController) {
    val vm = viewModel(factory = ...Factory)      // state
    val data by vm.someFlow.collectAsState()      // observe

    Scaffold(topBar = ..., bottomBar = ..., floatingActionButton = ...) { padding ->
        LazyColumn / Column {                      // layout
            ... UI built from Material 3 components
        }
    }
}
```

## 9.1 `OnboardingScreen.kt`

```kotlin
@Composable
fun OnboardingScreen(onLogin: () -> Unit, onSignUp: () -> Unit)
```

**Purpose:** the welcome screen shown when nobody is signed in.

Layout:

- A `Box` filled with a vertical gradient from `primaryContainer` to `background` — the lavender-to-white look shared by the auth screens.
- A centered `Column` containing:
  - a 120 dp white circle with the 🎓 emoji,
  - "Welcome to ClassHub" (`headlineLarge`),
  - a one-sentence description,
  - a filled **Log in** button (70% width, 56 dp tall),
  - a tonal **Create account** button.

Everything is a callback: the screen knows nothing about navigation, so `NavGraph` decides where each button leads. It is not scrollable, which is fine because the content fits on any phone.

## 9.2 `LoginScreen.kt`

```kotlin
@Composable
fun LoginScreen(
    onBack: () -> Unit,
    onSignUp: () -> Unit,
    onSuccess: () -> Unit,
    authViewModel: AuthViewModel = viewModel(factory = AuthViewModel.Factory)
)
```

**Local state** (`remember { mutableStateOf(...) }`):

| Variable | Purpose |
|---|---|
| `email`, `password` | text fields |
| `passwordVisible` | toggles the eye icon |
| `error` | inline error message |

**Observed state:** `isBusy` from the ViewModel.

Layout:

- Gradient `Box` → transparent `Scaffold` with `BackTopAppBar("Log in")`.
- Scrollable centered `Column` → white `Card` (`extraLarge` shape, 6 dp elevation) → `Column(24.dp padding, spacedBy(14.dp))`.
- Inside the card: title "Welcome back 👋", subtitle, email field (`KeyboardType.Email`), password field with `PasswordVisualTransformation` and visibility toggle, optional error text, and a 56 dp Log in button.
- Button text becomes "Please wait..." and the button is disabled while `isBusy`.
- A `TextButton` at the bottom goes to Sign Up.

**Submit logic**

```kotlin
authViewModel.login(email, password) { result ->
    if (result.success) onSuccess() else error = result.message
}
```

- Typing in either field clears the error (`onValueChange = { email = it; error = null }`) so stale messages disappear.
- Error text uses `MaterialTheme.colorScheme.error`.

## 9.3 `SignUpScreen.kt`

```kotlin
@Composable
fun SignUpScreen(onBack, onLogin, onSuccess, authViewModel = viewModel(factory = AuthViewModel.Factory))
```

Same visual shell as Login, with four fields: full name, email, password, confirm password. Each password field has its own visibility toggle.

**Extra validation before the repository is called**

```kotlin
onClick = {
    if (password != confirmPassword) {
        error = "Passwords do not match."
        return@Button
    }
    authViewModel.signUp(name, email, password) { result ->
        if (result.success) onSuccess() else error = result.message
    }
}
```

Password length and email format are validated inside `UserPreferences`, so both screens share exactly one set of rules. The bottom link switches to Login.

## 9.4 `HomeScreen.kt`

The dashboard — the most data-dense screen.

```kotlin
@Composable
fun HomeScreen(navController: NavHostController) {
    val vm: ClassViewModel = viewModel(factory = ClassViewModel.Factory)
    val studentVm: StudentViewModel = viewModel(factory = StudentViewModel.Factory)
    val authVm: AuthViewModel = viewModel(factory = AuthViewModel.Factory)
    val allClasses by vm.allClasses.collectAsState()
    val tasks by studentVm.tasks.collectAsState()
    val events by studentVm.events.collectAsState()
    val user by authVm.currentUser.collectAsState()
```

**Live clock**

```kotlin
var now by remember { mutableStateOf(LocalDateTime.now()) }
LaunchedEffect(Unit) {
    while (true) { delay(1000); now = LocalDateTime.now() }
}
```

A new value every second recomposes the countdown chip ("in 2h 14m"), which is why the screen needs it.

**Derived values**

```kotlin
val nextMoment = nextClassMoment(allClasses, now)
val next = nextMoment?.first
val todayClasses = allClasses.filter { it.dayOfWeek == now.dayOfWeek.value }.sortedBy { it.startTime }
val displayName = user?.name?.substringBefore(' ') ?: user?.email ?: "there"
val todayTasks = tasks.filter { it.dueDate == now.toLocalDate().toString() }
val doneToday = todayTasks.count { it.isDone }
val progress = if (todayTasks.isEmpty()) 0f else doneToday.toFloat() / todayTasks.size
val pending = studentVm.pendingTasks().take(4)
val exams = studentVm.upcomingExams().take(3)
```

`nextClassMoment` scans today + the next 7 days for every class and keeps the earliest future start:

```kotlin
private fun nextClassMoment(classes: List<ClassEntity>, now: LocalDateTime): Pair<ClassEntity, LocalDateTime>? {
    var best: Pair<ClassEntity, LocalDateTime>? = null
    classes.forEach { item ->
        val start = runCatching { LocalTime.parse(item.startTime) }.getOrNull() ?: return@forEach
        for (offset in 0..7) {
            val date = now.toLocalDate().plusDays(offset.toLong())
            if (date.dayOfWeek.value != item.dayOfWeek) continue
            val candidate = LocalDateTime.of(date, start)
            if (candidate.isAfter(now) && (best == null || candidate.isBefore(best!!.second))) best = item to candidate
            break
        }
    }
    return best
}
```

**Layout** — `Scaffold` (top bar shows the greeting, back arrow calls `findActivity()?.finish()`) + `LazyColumn` with 16 dp spacing:

1. **Next class banner** — gradient from `primary` to `secondary`, 28 dp corners:
   - "NEXT CLASS" label, subject (or "No upcoming class"),
   - if a class exists: an `AssistChip` with `countdownUntil(now, target)` and a line "10:00 · Room 204".
2. **Daily progress** `SectionCard` — `LinearProgressIndicator(progress)` and three `TextButton`s: Calendar, Tasks, Study timer.
3. **Today's Classes** header with "N classes".
4. Either a ☕ empty card ("No classes today") or one `ElevatedCard` per class — avatar, subject, "start–end · room", arrow; tapping opens `details/{id}`.
5. **Pending assignments** — up to four tasks with "subject · prettyDate" and a `countdownLabel` ("in 3 days"); button "Open tasks".
6. **Upcoming exams** — up to three, each with a countdown; button "Open calendar".
7. Bottom spacer.

**Countdown helper**

```kotlin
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
```

## 9.5 `ScheduleScreen.kt`

```kotlin
private val dayNames = listOf("", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
```

`dayNames[dayOfWeek]` converts 1–7 into a label; index 0 is a blank placeholder so no arithmetic is needed.

**State**

```kotlin
val classes by vm.allClasses.collectAsState()
val tasks by studentVm.tasks.collectAsState()
val grouped = classes.groupBy { it.dayOfWeek }.toSortedMap()
var pendingDelete by remember { mutableStateOf<ClassEntity?>(null) }
```

`groupBy` + `toSortedMap()` gives Monday→Sunday order automatically.

**Scaffold:** top bar with a "Calendar" action, the bottom bar, and a `FloatingActionButton` (+) that opens `add`.

**Sections inside the LazyColumn**

1. Header: "Weekly Schedule", "N classes this week", and a hint about swiping.
2. **Smart Schedule** `SectionCard` — merges today's classes and timed tasks into one list sorted by time:
   ```kotlin
   val todayClasses = classes.filter { it.dayOfWeek == today.dayOfWeek.value }.map { it.startTime to it.subject }
   val todayTasks = tasks.filter { it.dueDate == today.toString() && !it.isDone && it.time.isNotBlank() }
                        .map { it.time to it.title }
   val ordered = (todayClasses + todayTasks).sortedBy { it.first }
   ```
3. **Free Time Finder** `SectionCard` — calls `studentVm.freeTimeForDay(today, classes)` and lists the gaps (08:00–18:00, ≥30 min).
4. Per-day groups: a chip with the day name and a count, then one card per class.
5. Empty state when there are no classes at all.

**Swipe to delete**

```kotlin
val dismissState = rememberSwipeToDismissBoxState(
    confirmValueChange = { value ->
        if (value == SwipeToDismissBoxValue.EndToStart) { pendingDelete = c; false } else true
    }
)
SwipeToDismissBox(
    state = dismissState,
    enableDismissFromStartToEnd = false,
    backgroundContent = { /* red errorContainer box with a trash icon */ }
) { ElevatedCard(...) }
```

- Only right-to-left swipes are enabled.
- Returning `false` **cancels** the dismissal, so the card snaps back while an `AlertDialog` asks for confirmation. This prevents accidental data loss.
- Confirming calls `vm.delete(c, ctx)` (which cancels the alarm and removes the photo), then clears the dialog.

## 9.6 `AddClassScreen.kt` (also Edit Class)

```kotlin
@Composable
fun AddClassScreen(navController: NavHostController, editId: Long? = null)
```

One composable serves both modes: `editId == null` means create.

**Form state**

```kotlin
var subject by remember { mutableStateOf("") }
var instructor by remember { mutableStateOf("") }
var room by remember { mutableStateOf("") }
var photoPath by remember { mutableStateOf("") }
var day by remember { mutableIntStateOf(1) }
var start by remember { mutableStateOf("10:00") }
var end by remember { mutableStateOf("12:00") }
var reminder by remember { mutableIntStateOf(15) }
var error by remember { mutableStateOf<String?>(null) }
```

**Prefilling on edit**

```kotlin
val existing = editId?.let { id -> classes.firstOrNull { it.id == id } }
LaunchedEffect(existing?.id) {
    existing?.let {
        subject = it.subject; instructor = it.instructor; room = it.room
        photoPath = it.professorPhotoPath; day = it.dayOfWeek
        start = it.startTime; end = it.endTime; reminder = it.reminderMinutes
    }
}
```

Keyed on the id so it runs once when the class arrives from the database (the list starts empty, then the Flow delivers).

**Photo picker**

```kotlin
val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
    if (uri != null) {
        PhotoStore.save(ctx, uri)?.let { path ->
            if (photoPath.isNotBlank() && path != photoPath) PhotoStore.delete(photoPath)
            photoPath = path
        }
    }
}
```
`GetContent()` opens the system picker for `image/*`; the selected bytes are copied into private storage and the old file is deleted.

**Chips**

```kotlin
val days = listOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")
val intervals = listOf(0 to "Off", 5 to "5m", 10 to "10m", 15 to "15m", 30 to "30m", 60 to "1h")
```

Both rows are `horizontalScroll` + `FilterChip`, so they work on narrow screens without wrapping.

**Layout:** custom `SectionCard` variants (a private one at the bottom of this file, with elevated white cards and a primary-colored title) for **Professor photo**, **Class details** (subject, instructor, room), **Schedule** (day chips, start/end), **Reminder** (interval chips), then a full-width Save button.

**Save**

```kotlin
val item = ClassEntity(
    id = editId ?: 0L, subject = subject.trim(), instructor = instructor.trim(), room = room.trim(),
    dayOfWeek = day, startTime = start, endTime = end,
    reminderMinutes = reminder, professorPhotoPath = photoPath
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
```

- Create → replace the form with the new class's details screen (`popUpTo(add){inclusive=true}` removes the form from the back stack).
- Edit → simply go back.
- Blank subject is caught immediately in the UI with a friendly message; the repository validates too.
- `id = editId ?: 0L` is what makes the DAO update instead of insert.

## 9.7 `ClassDetailsScreen.kt`

```kotlin
@Composable
fun ClassDetailsScreen(navController: NavHostController, id: Long) {
    val vm: ClassViewModel = viewModel(factory = ClassViewModel.Factory)
    val classes by vm.allClasses.collectAsState()
    val item = classes.firstOrNull { it.id == id } ?: return
```

- Looks the class up from the observed list instead of a separate query, so edits appear instantly.
- `?: return` renders nothing for a frame if the id is gone (e.g., deleted), avoiding a crash.

Layout:

1. **Hero banner** — gradient `primary → secondary`, rounded 32 dp, centered avatar inside a translucent white circle, subject and instructor in white.
2. Two `AssistChip`s: day name and "start – end".
3. A `surfaceVariant` card with `DetailRow`s: Room, Instructor, Reminder ("Off" or "15 minutes before"). `DetailRow(label, value)` shows a primary-colored label above the value, falling back to "Not set".
4. **Edit Class** tonal button → `edit/{id}`.
5. **Delete Class** outlined button in error color → `vm.delete(item, ctx)` then `popBackStack()`.
6. A tip line about changing the photo.

`dayName(day)` is a local `when` 1–7 → "Monday" … "Sunday".

## 9.8 `TasksScreen.kt`

A three-tab workspace (Tasks / Exams & Events / Notes) with a dialog per tab, all in one file.

```kotlin
private val tabLabels = listOf("Tasks", "Exams & Events", "Notes")
private val priorityLabels = listOf("Low", "Medium", "High")
val eventTypes = listOf("Exam", "Holiday", "Event", "Deadline")
```

`eventTypes` and `EventDialog` are **public** because the Calendar screen reuses them.

**State**

```kotlin
var tab by remember { mutableStateOf(0) }
var taskDialog by remember { mutableStateOf<TaskEntity?>(null) }
var showTaskDialog by remember { mutableStateOf(false) }
var eventDialog by remember { mutableStateOf<EventEntity?>(null) }
var showEventDialog by remember { mutableStateOf(false) }
var noteDialog by remember { mutableStateOf<NoteEntity?>(null) }
var showNoteDialog by remember { mutableStateOf(false) }
```

Each pair is "editing this row" + "is the dialog open". `null` + `true` means "create new".

**FAB behaviour**

```kotlin
FloatingActionButton(onClick = {
    when (tab) {
        0 -> { taskDialog = null; showTaskDialog = true }
        1 -> { eventDialog = null; showEventDialog = true }
        else -> { noteDialog = null; showNoteDialog = true }
    }
})
```
One button that opens the right dialog for the active tab.

**Tab 0 — Tasks**

- Three `StatTile`s: Completed / Pending / Upcoming deadlines.
- `EmptyState("✅", ...)` when there are none.
- One `ElevatedCard` per task: checkbox on the left (`vm.toggleTask(task)`), title, "Due 15 December · 09:30 · Math", priority label in primary color, delete icon on the right.
- Tapping the card opens the dialog pre-filled for editing.

**Tab 1 — Exams & Events**

- A "Upcoming exams" `SectionCard` listing `vm.upcomingExams()` with a countdown.
- Event cards: ⭐ if important, title, "Exam · 15 December", delete icon. Tap to edit.

**Tab 2 — Notes**

- Notes grouped by subject: `notes.groupBy { it.subject.ifBlank { "General" } }`, each group inside a `SectionCard` with a count.
- Preview shows the first 80 characters plus "…".
- Edit and delete buttons per note.

**Countdown helper (public, reused by Home and Calendar)**

```kotlin
fun countdownLabel(date: String): String = runCatching {
    val days = ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(date))
    when {
        days == 0L -> "Today"
        days == 1L -> "Tomorrow"
        days > 0 -> "in $days days"
        else -> "${-days}d ago"
    }
}.getOrDefault(date)
```

### The three dialogs

All three are `AlertDialog`s built from `OutlinedTextField`s and `FilterChip`s with inline `error` text.

**`TaskDialog`** — fields: title, subject (optional), due date (defaults to today), time (optional), priority chips, notes. On Save:

```kotlin
when {
    title.isBlank() -> error = "Please enter a title."
    runCatching { LocalDate.parse(dueDate) }.isFailure -> error = "Use a date like 2026-12-15."
    else -> onSave(TaskEntity(id = initial?.id ?: 0, ...))
}
```

**`EventDialog`** — title, type chips (Exam/Holiday/Event/Deadline), date, time, "Mark as important" star chip, notes. Same validation pattern.

**`NoteDialog`** — subject, title, 6-line note body; only the title is required. `updatedAt` is refreshed on save.

Note that the dialogs do **not** dismiss themselves: they call `onSave(...)`, and the screen's lambda both saves and sets `showXDialog = false`, keeping dialog visibility under one owner.

## 9.9 `CalendarScreen.kt`

```kotlin
private val weekdayHeaders = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
```

**State**

```kotlin
var weekView by remember { mutableStateOf(false) }
var selected by remember { mutableStateOf(LocalDate.now()) }
var eventDialog by remember { mutableStateOf<EventEntity?>(null) }
var showEventDialog by remember { mutableStateOf(false) }

val month = YearMonth.from(selected)
val today = LocalDate.now()
```

**Month/Week switch** — two `FilterChip`s.

### Week view

```kotlin
val monday = selected.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
items((0..6).map { monday.plusDays(it.toLong()) }) { date ->
    DaySection(title = fullDate(date),
               events = events.filter { it.date == date.toString() },
               tasks = tasks.filter { it.dueDate == date.toString() }, vm = vm)
}
```
Seven `DaySection` cards, Monday to Sunday, each listing that day's events and deadlines.

### Month view — the grid

```kotlin
val offset = month.atDay(1).dayOfWeek.value - 1
val cells: List<LocalDate?> = List(offset) { null } +
        (1..month.lengthOfMonth()).map { month.atDay(it) }
val padded = cells + List((7 - cells.size % 7) % 7) { null }
padded.chunked(7).forEach { week -> Row { week.forEach { date -> DayCell(...) } } }
```

- `offset` = empty cells before the 1st (Monday-first week).
- `padded` = trailing `null`s to complete the final row.
- `chunked(7)` turns the flat list into rows.

`DayCell` colors itself by state: selected → `primaryContainer`, today → `secondaryContainer`, otherwise `surface`. Under the day number it shows a marker: ⭐ important event, 🔵 event, 🟣 pending task, or a blank space (keeps row heights equal). Tapping selects the date.

Below the grid, a `DaySection` shows the selected day's events and tasks, then an **Upcoming deadlines** card (next 5, with countdowns).

`DaySection` renders events with ⭐/📌 and tasks with ✅/📝, using `ElevatedCard` + `ListItem`.

`fullDate(date)` → "Monday, 15 December".

The FAB (+) and the reused `EventDialog` add events straight from the calendar.

## 9.10 `ProgressScreen.kt`

**State and derived values**

```kotlin
val attendance by vm.attendance.collectAsState()
val grades by vm.grades.collectAsState()
val classes by classVm.allClasses.collectAsState()

val stats = vm.attendanceStats()
val average = vm.gradeAverage()
val recommendations = vm.studyRecommendations(classes)

var showAttendanceDialog by remember { mutableStateOf(false) }
var showGradeDialog by remember { mutableStateOf(false) }
```

**Sections**

1. **Academic Progress Analytics** — a 2×3 grid of `StatTile`s: Attendance %, Assignments done, Study hours, Upcoming deadlines, Academic performance (or "—"), Classes per week.
2. **Attendance Tracker** — "Present X · Late Y · Absent Z this week", an "Add attendance record" outlined button, then the latest 8 records. Status text is colored: Present → primary, Late → tertiary, Absent → error. Each row has a delete button.
3. **Grade Tracker** — average in the subtitle, "Add grade" button, latest 8 grades with a computed percentage `score * 100 / maxScore` and delete.
4. **Study Timer** — total hours this week and a button that navigates to `"timer"`.
5. **Study Recommendations** — cards from `studyRecommendations(classes)`.

**Dialogs**

`AttendanceDialog`: date (default today), subject, status chips. Save validates the date with `LocalDate.parse` before creating `AttendanceEntity`.

`GradeDialog`: subject, assessment, score, maximum score (default "100"), date. On save:

```kotlin
val parsedScore = score.toDoubleOrNull()
val parsedMax = maxScore.toDoubleOrNull()
when {
    assessment.isBlank() -> error = "Please enter an assessment name."
    parsedScore == null || parsedMax == null || parsedMax <= 0 -> error = "Enter a valid score and maximum."
    runCatching { LocalDate.parse(date) }.isFailure -> error = "Use a date like 2026-12-15."
    else -> onSave(GradeEntity(...))
}
```

## 9.11 `StudyTimerScreen.kt`

```kotlin
val state by vm.state.collectAsState()

LaunchedEffect(state.isRunning) {
    while (state.isRunning) { delay(1000); vm.tick() }
}

val minutes = state.secondsLeft / 60
val seconds = state.secondsLeft % 60
val progress = state.secondsLeft.toFloat() / (state.mode.minutes * 60).toFloat()
```

- The screen owns the ticking loop; the ViewModel owns the state machine (`tick()`).
- `progress` drives the ring and shrinks from 1.0 to 0.

Layout:

1. Three mode chips from `TimerMode.entries` (Focus / Short break / Long break).
2. A `Box` with a 240 dp `CircularProgressIndicator` (14 dp stroke) and, centered on top, the time `"%02d:%02d"` in `displayMedium` bold plus the mode label.
3. **Start/Pause** (label changes with `state.isRunning`) and **Reset**.
4. Two `StatTile`s: focus sessions and logged hours (`focusSessions * 25 / 60`).
5. A note explaining that completed focus sessions are saved automatically.

The top bar has the usual back arrow (`backOrHome()`); the timer itself is not a tab, so no bottom bar.

## 9.12 `ProfileScreen.kt`

```kotlin
val authVm: AuthViewModel = viewModel(factory = AuthViewModel.Factory)
val user by authVm.currentUser.collectAsState()
val settings = remember { AppContainer.get(ctx.applicationContext).settingsPreferences }
val themeMode by settings.themeMode.collectAsState()
val dataVm: DataViewModel = viewModel(factory = DataViewModel.Factory)
val pendingChanges by dataVm.pendingCount.collectAsState()
val dataStatus by dataVm.status.collectAsState()
```

Sections:

1. **Identity card** — gradient `primary → tertiary`, a circle with the user's initial, full name, email (or "Guest" / "Not signed in").
2. **Account** card — "Signed in with …".
3. **Appearance** card — three chips: System / Light / Dark, writing straight to `settings.setThemeMode(mode)`. Because `MainActivity` observes the same flow, the whole app re-themes instantly.
4. **Tools & preferences** — text buttons to Academic calendar, Study timer, Notification preferences, Tasks & notes, Attendance & grades.
5. **Offline data** — "N local changes waiting to be flushed…", a **Flush changes offline** button (`dataVm.syncOffline()`), and the returned status message.
6. **Log out** — error-colored full-width button:
   ```kotlin
   authVm.logout()
   navController.navigate(Screen.Onboarding.route) { popUpTo(0) { inclusive = true }; launchSingleTop = true }
   ```
   Clearing the whole back stack means Back cannot return to an authenticated screen.

The screen body is a `Column` with `verticalScroll` because the content is taller than a typical phone screen.

## 9.13 `NotificationsScreen.kt`

**Sound picker**

```kotlin
val settings = remember { AppContainer.get(ctx.applicationContext).settingsPreferences }
val soundPath by settings.customSoundPath.collectAsState()
val scope = rememberCoroutineScope()
var error by remember { mutableStateOf<String?>(null) }

val pickSound = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
    if (uri == null) return@rememberLauncherForActivityResult
    scope.launch(Dispatchers.IO) {
        val path = SoundStore.save(ctx, uri)
        withContext(Dispatchers.Main) {
            if (path == null) error = "Could not read that sound. Try another audio file."
            else {
                val old = settings.customSoundPath.value
                settings.setCustomSoundPath(path)
                SoundStore.delete(old)
                error = null
            }
        }
    }
}
```

- Copying the file is I/O, so it happens on `Dispatchers.IO`; UI updates are switched back to `Dispatchers.Main`.
- The previously chosen sound is deleted after a successful replacement.

**UI**

1. Title "Stay on top of your day".
2. A **Reminder sound** card: music icon, current file name (or "Default notification sound"), explanation, **Choose/Change sound**, **Use default** (when a custom one exists), and **Preview sound**.
3. Preview uses `MediaPlayer` and releases it when playback finishes:
   ```kotlin
   val player = MediaPlayer.create(ctx, Uri.fromFile(File(soundPath)))
   player?.setOnCompletionListener { it.release() }
   player?.start()
   ```
4. An "All caught up!" card with 🔔 explaining that reminders appear as notifications.
5. Any copy error is shown in error color.

This is a settings screen only — it does not list posted notifications; class reminders arrive in the system notification shade.

---

# Part 10 — Resources and assets

## 10.1 `res/values/strings.xml`

```xml
<resources>
    <string name="app_name">ClassHub</string>
</resources>
```

Only one string: the launcher label, referenced from the manifest as `@string/app_name`. All other user-facing text is written directly in Kotlin, which is quick for a student project but would normally be extracted here for translation.

## 10.2 `res/values/styles.xml`

```xml
<resources>
    <style name="Theme.ClassHub" parent="android:style/Theme.Material.Light.NoActionBar" />
</resources>
```

- The **Android theme** (not the Compose theme) used by the Activity before Compose draws anything.
- `NoActionBar` removes the platform title bar, because every screen draws its own top bar.
- It is a light theme, so the app never flashes a dark window background at launch, even in dark mode. Once Compose is running, `ClassHubTheme` takes over the actual colors.

## 10.3 `res/drawable/ic_notification.xml`

```xml
<vector android:width="24dp" android:height="24dp"
        android:viewportWidth="24" android:viewportHeight="24">
    <path android:fillColor="#FFFFFFFF"
          android:pathData="M12,2a6,6 0,0 0,-6 6v5l-2 3v2h16v-2l-2,-3V8a6,6 0,0 0,-6 -6zM9,20a3,3 0,0 0,6 0H9z" />
</vector>
```

A hand-written vector **bell** used as the notification small icon (`R.drawable.ic_notification` in `ReminderReceiver`). Vector drawables scale to any density and are required to be a simple white silhouette for status-bar icons.

---

# Part 11 — Reference tables

## 11.1 Database schema (v5)

| Table | Entity | Columns | Indexes |
|---|---|---|---|
| `classes` | `ClassEntity` | id, subject, instructor, room, dayOfWeek, startTime, endTime, notes, reminderMinutes, professorPhotoPath, photoUrl | — |
| `tasks` | `TaskEntity` | id, title, subject, dueDate, time, priority, isDone, notes | `(dueDate, isDone)` |
| `events` | `EventEntity` | id, title, type, date, time, important, notes | `(date)` |
| `attendance` | `AttendanceEntity` | id, date, subject, status | `(date)` |
| `grades` | `GradeEntity` | id, subject, assessment, score, maxScore, date | `(subject)` |
| `notes` | `NoteEntity` | id, subject, title, body, updatedAt | `(subject)` |
| `study_sessions` | `StudySessionEntity` | id, date, minutes | `(date)` |
| `change_log` | `ChangeLogEntity` | id, entityType, entityId, operation, changedAt, synced | `(synced, changedAt)` |

Database file: `classhub.db`. Migrations: 1→2, 2→3, 3→4, 4→5.

## 11.2 Routes

| Route | Screen | Parameters | Reached from |
|---|---|---|---|
| `onboarding` | `OnboardingScreen` | — | app start when logged out, logout |
| `login` | `LoginScreen` | — | onboarding, sign-up link |
| `signup` | `SignUpScreen` | — | onboarding, login link |
| `home` | `HomeScreen` | — | start when logged in, bottom bar, back-after-auth |
| `schedule` | `ScheduleScreen` | — | bottom bar |
| `tasks` | `TasksScreen` | — | bottom bar, Home, Profile |
| `progress` | `ProgressScreen` | — | bottom bar, Profile |
| `profile` | `ProfileScreen` | — | bottom bar |
| `add` | `AddClassScreen` | — | Schedule FAB |
| `edit/{id}` | `AddClassScreen(editId)` | `id: Long` | Class details |
| `details/{id}` | `ClassDetailsScreen` | `id: Long` | Home cards, Schedule cards |
| `calendar` | `CalendarScreen` | — | Home, Schedule, Tasks, Profile |
| `timer` | `StudyTimerScreen` | — | Home, Progress, Profile |
| `notifications` | `NotificationsScreen` | — | Profile |

## 11.3 Screen → ViewModel → data

| Screen | ViewModels | Reads | Writes |
|---|---|---|---|
| Onboarding | — | — | — |
| Login / Sign Up | `AuthViewModel` | — | `UserPreferences` |
| Home | `Class`, `Student`, `Auth` | classes, tasks, events, user | — |
| Schedule | `Class`, `Student` | classes, tasks | delete class |
| Add / Edit Class | `Class` | classes (for edit) | save class, photo file, alarm |
| Class Details | `Class` | classes | delete class |
| Tasks | `Student` | tasks, events, notes | CRUD tasks/events/notes |
| Calendar | `Student` | events, tasks | save event |
| Progress | `Student`, `Class` | attendance, grades, classes, sessions | add/delete attendance, grades |
| Study Timer | `Timer` | timer state | save study session |
| Profile | `Auth`, `Data` | user, theme, pending count | logout, theme, sync |
| Notifications | — (`SettingsPreferences`) | sound path | sound file + path |

## 11.4 ViewModel API summary

| ViewModel | Public state | Public functions |
|---|---|---|
| `AuthViewModel` | `currentUser: StateFlow<UserAccount?>`, `isBusy: StateFlow<Boolean>` | `signUp`, `login`, `logout` |
| `ClassViewModel` | `allClasses: StateFlow<List<ClassEntity>>`, `error: StateFlow<String?>` | `nextClass`, `classesForDay`, `save`, `delete`, `clearError` |
| `StudentViewModel` | `tasks`, `events`, `attendance`, `grades`, `notes`, `studySessions`, `error` | `saveTask`, `deleteTask`, `toggleTask`, `saveEvent`, `deleteEvent`, `addAttendance`, `deleteAttendance`, `addGrade`, `deleteGrade`, `saveNote`, `deleteNote`, `recordStudy`, `todayTasks`, `pendingTasks`, `upcomingExams`, `upcomingDeadlines`, `attendanceStats`, `gradeAverage`, `studyHoursThisWeek`, `completedTasks`, `freeTimeForDay`, `studyRecommendations`, `prettyDate` |
| `TimerViewModel` | `state: StateFlow<TimerUiState>` | `selectMode`, `toggle`, `reset`, `tick` |
| `DataViewModel` | `pendingCount: StateFlow<Int>`, `status: StateFlow<String?>` | `export`, `import`, `syncOffline`, `clearStatus` |

## 11.5 File index

| File | Layer | One-line role |
|---|---|---|
| `ClassHubApp.kt` | entry | Application class, global instance, notification channel |
| `MainActivity.kt` | entry | Single activity, theme selection, NavHost |
| `AppContainer.kt` | DI | Manual singleton dependency graph |
| `MainActivity` → `navigation/NavGraph.kt` | navigation | Routes, bottom bar, NavHost |
| `data/ClassEntity.kt` | data | `classes` table |
| `data/StudentEntities.kt` | data | 7 student/outbox tables |
| `data/ClassDatabase.kt` | data | Room database + 4 migrations |
| `data/ClassDao.kt` | data | Class SQL + atomic commit/remove |
| `data/StudentDao.kt` | data | Student SQL, outbox, snapshot replace |
| `data/ClassRepository.kt` | repo | Class validation + photo cleanup |
| `data/StudentRepository.kt` | repo | Student validation, analytics inputs, snapshots |
| `data/AuthRepository.kt` | repo | Login/signup façade |
| `data/UserPreferences.kt` | repo | Password hashing, session, throttling |
| `data/UserAccount.kt` | model | `UserAccount`, `AuthResult` |
| `data/SettingsPreferences.kt` | repo | Theme + custom sound settings |
| `data/BackupRepository.kt` | repo | JSON export/import via SAF URIs |
| `data/BackupJson.kt` | repo | JSON encode/decode of the dataset |
| `data/SyncRepository.kt` | repo | Outbox flush to a sync destination |
| `data/PhotoStore.kt` | storage | Copy/delete professor photos |
| `data/SoundStore.kt` | storage | Copy/delete custom reminder sounds |
| `reminders/ReminderScheduler.kt` | system | Exact/inexact alarms per class |
| `reminders/ReminderReceiver.kt` | system | Builds and posts the notification |
| `viewmodel/AuthViewModel.kt` | VM | Session state, busy flag |
| `viewmodel/ClassViewModel.kt` | VM | Classes + alarm side effects |
| `viewmodel/StudentViewModel.kt` | VM | All student data + analytics |
| `viewmodel/TimerViewModel.kt` | VM | Pomodoro state machine |
| `viewmodel/DataViewModel.kt` | VM | Backup/sync status |
| `ui/theme/ClassHubTheme.kt` | UI | Colors, shapes, MaterialTheme wrapper |
| `ui/common/CommonUi.kt` | UI | `SectionCard`, `StatTile`, `EmptyState` |
| `ui/common/AppBars.kt` | UI | Shared `BackTopAppBar` |
| `ui/common/ProfessorAvatar.kt` | UI | Photo or initials avatar |
| `ui/common/NavUtils.kt` | UI | `backOrHome`, `findActivity` |
| `ui/onboarding/OnboardingScreen.kt` | screen | Welcome + auth entry |
| `ui/auth/LoginScreen.kt` | screen | Login form |
| `ui/auth/SignUpScreen.kt` | screen | Registration form |
| `ui/home/HomeScreen.kt` | screen | Dashboard |
| `ui/schedule/ScheduleScreen.kt` | screen | Weekly timetable |
| `ui/addclass/AddClassScreen.kt` | screen | Create/edit class |
| `ui/details/ClassDetailsScreen.kt` | screen | Class profile |
| `ui/tasks/TasksScreen.kt` | screen | Tasks, events, notes + dialogs |
| `ui/calendar/CalendarScreen.kt` | screen | Month/week academic calendar |
| `ui/progress/ProgressScreen.kt` | screen | Attendance, grades, analytics |
| `ui/timer/StudyTimerScreen.kt` | screen | Pomodoro timer |
| `ui/profile/ProfileScreen.kt` | screen | Account, theme, tools, sync, logout |
| `ui/notifications/NotificationsScreen.kt` | screen | Reminder sound settings |

---

# Part 12 — Building and running

## 12.1 Requirements

- Android Studio (Ladybug or newer recommended)
- JDK 17 — already pinned in `gradle.properties`
- Android SDK with **API 36** platform
- An emulator or device on API 23+

## 12.2 Commands

```powershell
cd C:\Users\Admin\AndroidStudioProjects\APPDEV

# Build the debug APK
.\gradlew.bat assembleDebug

# Build + install on the running device/emulator
.\gradlew.bat installDebug

# Launch it
C:\Andriod\platform-tools\adb.exe shell am start -n com.uep.classhub/.MainActivity

# Start an emulator (AVD name)
C:\Andriod\emulator\emulator.exe -avd Resizable_Experimental
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`

Or simply press **Run ▶** in Android Studio.

## 12.3 First-run walkthrough

1. **Onboarding** → *Create account* (name, email, password ≥ 6 chars).
2. **Schedule** tab → **+** → fill subject, professor, room, day, times, reminder → **Save Class**.
3. The app opens **Class Details**; the reminder is now registered with `AlarmManager`.
4. **Tasks** tab → **+** → add a task due today → it appears on **Home** and in **Daily progress**.
5. **Progress** tab → add attendance and a grade → the tiles update.
6. **Profile** → switch Light/Dark to see the whole app re-theme; "Flush changes offline" writes the outbox JSON.

---

# Part 13 — Known limitations and notes

These are real behaviours of the current code, useful to know when extending it.

1. **Reminders are one-shot.** `ReminderScheduler.schedule` registers only the next occurrence (today or up to 7 days ahead). After it fires, nothing re-arms it for the following week; the alarm is recreated only when the class is saved again. A repeating weekly alarm or a boot receiver would fix this.
2. **`RECEIVE_BOOT_COMPLETED` is declared but unused.** There is no `BOOT_COMPLETED` receiver, so alarms do not survive a device reboot.
3. **No notification tap action.** `ReminderReceiver` builds the notification without `setContentIntent`, so tapping it only dismisses it rather than opening the class.
4. **Notification ids use `subject.hashCode()`**, so two classes with the same subject replace each other's notification.
5. **Backup covers student data only.** `StudentSnapshot` contains tasks, events, attendance, grades, notes and study sessions — **not** `classes` or photos. `BackupRepository.export/import` and `DataViewModel.export/import` exist but no screen calls them yet, so only the "Flush changes offline" sync is reachable from the UI.
6. **Home greeting is always "Good morning"**, regardless of the device time.
7. **`photoUrl` is a legacy column** and is never written by the current UI.
8. **Photos are stored as `.jpg` regardless of the source format.** `BitmapFactory` sniffs the real format when reading, so most images still work.
9. **Duplicate `SectionCard`**: `AddClassScreen.kt` defines its own private `SectionCard` (white, elevated, primary title) that shadows the shared one in `ui/common/CommonUi.kt`. Deliberate styling, but worth consolidating.
10. **Some routes are string literals**: `TasksScreen` navigates to `"calendar"` and `ProgressScreen` to `"timer"` instead of `Screen.Calendar.route` / `Screen.Timer.route`. Works, but a rename would silently break them.
11. **Unused DAO queries kept for parity**: `ClassDao.getAllOnce`, `getByDay`, `getById`, and `ClassViewModel.nextClass()` are not called by current screens (Home has its own cross-day `nextClassMoment`).
12. **Attendance and grades are insert-only** — there is no edit flow, only add and delete.
13. **No unit or instrumentation tests** — `app/src/test` and `app/src/androidTest` do not exist yet, even though JUnit and Compose test dependencies are declared.
14. **Manual DI**: repositories are singletons for the process. That is fine for this app; a larger app would use Hilt for scoped/testable graphs.

---

# Part 14 — Glossary

| Term | Meaning in this project |
|---|---|
| **Composable** | A function annotated `@Composable` that describes part of the UI |
| **StateFlow** | A hot observable value that Compose collects and recomposes on |
| **Flow (Room)** | A stream that re-emits a query result whenever the table changes |
| **DAO** | Data Access Object — interface of SQL queries, implemented by Room |
| **Entity** | Kotlin class mapped to a SQLite table |
| **Migration** | SQL steps that upgrade an existing database to a new version |
| **Outbox / change_log** | Queue of local changes waiting to be synced |
| **Snapshot** | A full copy of the dataset used for backup/import |
| **Desugaring** | Back-porting newer Java APIs (`java.time`) to older Android versions |
| **PendingIntent** | A token that lets `AlarmManager` fire your receiver later |
| **ViewModel factory** | Object that constructs a ViewModel with its dependencies |
| **Scaffold** | Material 3 layout shell providing top bar, bottom bar, FAB and padding |
| **SAF** | Storage Access Framework — system file picker returning a `content://` URI |

---

# Document summary

- **45 Kotlin files, 5,741 lines**, plus manifest, three resource XML files, and Gradle configuration.
- **8 database tables**, version 5, with four migrations and one outbox table.
- **14 navigation routes**, 13 screens, 5 ViewModels.
- **Architecture:** Compose UI → ViewModel (`StateFlow`) → Repository (validation) → Room/SharedPreferences/files.
- **Offline by design:** no network code exists; "sync" writes a JSON outbox to private storage.
- **Extensible seams:** `SyncDestination` (real backend), `AppContainer` (dependency swap), `BackupJson` versioned format, repository validation.

*End of document.*
