# ClassHub — Full Architecture, Code & Backend Review

> **Purpose of this document.** A single, reviewable walkthrough of how ClassHub works: the UI ("frontend"), the on-device database, the (absent) server backend, the background/reminder system, and a concrete design for adding a real backend with sync. It reflects the actual source in `app/src/main/java/com/uep/classhub/`.
>
> **Repository:** `https://github.com/yulayz18/AppDev_SchedReminder`
> **Package:** `com.uep.classhub` · **App name:** ClassHub
> **Platform:** Native Android (Kotlin + Jetpack Compose), `minSdk 23`, `targetSdk 36`
> **Companion doc:** `ClassHub_Code_Explained.md` (screen-by-screen reference). This document complements it with the backend design and feature walkthroughs.

---

## Contents

1. [Executive summary](#1-executive-summary)
2. [Technology stack](#2-technology-stack)
3. [System architecture](#3-system-architecture)
4. [End-to-end data flow](#4-end-to-end-data-flow)
5. [Frontend — Jetpack Compose UI](#5-frontend--jetpack-compose-ui)
6. [Database — Room / SQLite](#6-database--room--sqlite)
7. [Backend — current reality and how to add one](#7-backend--current-reality-and-how-to-add-one)
8. [Feature walkthroughs](#8-feature-walkthroughs)
9. [Build, signing and distribution](#9-build-signing-and-distribution)
10. [File map](#10-file-map)
11. [Known limitations and risks](#11-known-limitations-and-risks)
12. [Suggested roadmap](#12-suggested-roadmap)
13. [Glossary](#13-glossary)

---

## 1. Executive summary

ClassHub is an **offline-first student planner**. One app replaces five tools:

| Feature | What the user does |
|---|---|
| Weekly class schedule | Add classes with subject, professor, room, weekday, start/end time, reminder offset, professor photo |
| Reminders | Get a notification before class (AlarmManager + Notification) |
| Tasks & deadlines | Create assignments with due date/time, priority, notes; mark done |
| Exams / events / notes | Track exams, holidays, events; write notes per subject |
| Progress analytics | Attendance %, grade average, weekly study hours, free-time finder, study suggestions |
| Study timer | 25/5/15-minute Pomodoro that saves completed focus sessions |

Three defining facts:

1. **No server.** There is no REST API, Firebase, or cloud database. All data lives on the phone.
2. **The UI is reactive.** Compose observes Kotlin `Flow`s from the database; when a row changes, the screen redraws automatically.
3. **The code is layered.** UI → ViewModel → Repository → DAO → Room, with a small manual DI container.

---

## 2. Technology stack

| Concern | Technology | Version | Where configured |
|---|---|---|---|
| Language | Kotlin | 2.0.21 | `gradle/libs.versions.toml` |
| UI toolkit | Jetpack Compose + Material 3 | BOM 2024.12.01 | `app/build.gradle.kts` |
| Navigation | Navigation Compose | 2.8.5 | `libs.versions.toml` |
| State / async | ViewModel + Coroutines + Flow | 2.8.7 / 1.9.0 | `libs.versions.toml` |
| Local DB | Room over SQLite | 2.6.1 | `ClassDatabase.kt` |
| DB codegen | KSP (`room-compiler`) | 2.0.21-1.0.28 | `app/build.gradle.kts` |
| Preferences | SharedPreferences | built-in | `UserPreferences.kt`, `SettingsPreferences.kt` |
| File storage | App-private `filesDir` | built-in | `PhotoStore.kt`, `SoundStore.kt` |
| Serialization | `org.json` (hand-written) | built-in | `BackupJson.kt` |
| Background | AlarmManager + BroadcastReceiver | built-in | `reminders/` |
| Build | Gradle + Android Gradle Plugin | 8.13.2 | `build.gradle.kts` |
| Java | JDK 17, core-library desugaring | — | `gradle.properties` |
| Signing | keystore + `apksigner` | — | `keystore.properties` (git-ignored) |

**Minimum supported OS:** Android 6.0 (API 23). `java.time` is used freely because core-library desugaring is enabled for API 23–25.

---

## 3. System architecture

```
┌─────────────────────────────────────────────────────────────────────┐
│ PRESENTATION ("frontend")                                            │
│  ui/**  — Compose screens, Material 3, Navigation Compose            │
│  Renders StateFlow state; sends events to ViewModels. No SQL.        │
└───────────────────────────┬─────────────────────────────────────────┘
                            │ function calls          ▲ StateFlow
                            ▼                          │
┌─────────────────────────────────────────────────────────────────────┐
│ VIEWMODEL LAYER                                                      │
│  viewmodel/**  — auth, classes, student analytics, timer, data       │
│  Runs coroutines in viewModelScope; converts Flow → StateFlow.       │
└───────────────────────────┬─────────────────────────────────────────┘
                            │ suspend calls            ▲ Flow<List<…>>
                            ▼                          │
┌─────────────────────────────────────────────────────────────────────┐
│ DATA LAYER ("backend of the app")                                    │
│  data/**  — repositories, validation, DAOs, entities, preferences,   │
│             file stores, JSON backup, sync outbox                    │
└───────────────────────────┬─────────────────────────────────────────┘
                            │ SQL (generated)          ▲ invalidation
                            ▼                          │
┌─────────────────────────────────────────────────────────────────────┐
│ STORAGE                                                              │
│  Room/SQLite `classhub.db` · SharedPreferences · app-private files   │
└─────────────────────────────────────────────────────────────────────┘

Background/OS services: AlarmManager → ReminderReceiver → NotificationManager
```

**Manual dependency injection — `AppContainer.kt`.** A process-wide singleton lazily creates the database and one repository per domain, then hands them to ViewModel factories. Each ViewModel exposes a `companion object Factory` so `viewModel(factory = …)` can construct it.

```
ClassHubApp (Application)
  └─ instance (global)
MainActivity
  └─ AppContainer.get(context)
       ├─ ClassDatabase → classDao, studentDao
       ├─ ClassRepository
       ├─ StudentRepository
       ├─ SyncRepository (LocalFileSyncDestination)
       ├─ BackupRepository
       ├─ AuthRepository → UserPreferences
       └─ SettingsPreferences
```

Why it matters: screens never construct a database, and `AppContainer` is the only place to swap an implementation (for example, pointing `SyncDestination` at a real server later).

---

## 4. End-to-end data flow

Example: the user adds a **class**.

1. **UI** — `AddClassScreen` keeps form fields in `remember { mutableStateOf(...) }`. On "Save" it builds a `ClassEntity` and calls `ClassViewModel.save(item, context)`.
2. **ViewModel** — `ClassViewModel.save()` launches a coroutine in `viewModelScope`; calls `ClassRepository.save(item)`.
3. **Repository** — validates (`subject` must not be blank), then calls `ClassDao.commit(item, now)`.
4. **DAO** — `commit()` is an `@Transaction` default method:
   - inserts if `id == 0`, otherwise updates,
   - appends a `ChangeLogEntity(entityType="class", operation="upsert")` to the outbox,
   - returns the row id. Both writes commit atomically.
5. **Room** — SQLite changes; Room invalidates the query behind `getAll(): Flow<List<ClassEntity>>`.
6. **Reactive propagation** — `ClassRepository.allClasses` re-emits → `ClassViewModel.allClasses` (`stateIn`) updates → Compose recomposes the screens collecting it.
7. **Reminder** — the ViewModel cancels any old alarm and calls `ReminderScheduler.schedule(context, saved)`.
8. **Error path** — validation exceptions are caught and written to `ClassViewModel.error`, which the screen observes and displays.

There is no manual refresh and no global event bus. **The database is the single source of truth.**

---

## 5. Frontend — Jetpack Compose UI

### 5.1 Entry point

`MainActivity.kt` is a `ComponentActivity`. Its entire job:

```kotlin
setContent {
    val settings = remember { AppContainer.get(applicationContext).settingsPreferences }
    val mode by settings.themeMode.collectAsState()
    val darkTheme = when (mode) { … }           // system / light / dark
    ClassHubTheme(darkTheme) {
        val navController = rememberNavController()
        ClassHubNavHost(navController)
    }
}
```

`ClassHubApp` (the `Application`) creates the base notification channel at startup and exposes `instance` for factories that need a context.

### 5.2 Composable screens and state

Under `ui/`, each screen is one or more `@Composable` functions. The pattern is always:

```kotlin
val vm: ClassViewModel = viewModel(factory = ClassViewModel.Factory)
val classes by vm.allClasses.collectAsState()
Scaffold(topBar = { … }, bottomBar = { ClassHubBottomBar(navController) }) { pad ->
    LazyColumn(Modifier.padding(pad)) { items(classes) { … } }
}
```

- **State flows down** as immutable values; **events flow up** as lambdas.
- Long-lived screen state lives in ViewModels; transient form state lives in `remember`.
- `LaunchedEffect` is used for time-based work (live clock on Home, one-second ticks on the timer).
- Material 3 components used throughout: `Scaffold`, `Card`, `ElevatedCard`, `ListItem`, `FilterChip`, `AssistChip`, `AlertDialog`, `OutlinedTextField`, `NavigationBar`, `CircularProgressIndicator`, `LinearProgressIndicator`.

**Screen inventory**

| Screen | Route | Purpose |
|---|---|---|
| Onboarding | `onboarding` | First run; login/sign-up |
| Login | `login` | Local email/password login |
| SignUp | `signup` | Local account creation |
| Home | `home` | Next class, daily progress, today's classes, pending tasks, exams |
| Schedule | `schedule` | Weekly timetable; add class |
| Class details | `details/{id}` | View/edit/delete a class |
| Add/Edit class | `add`, `edit/{id}` | Form + professor photo picker |
| Tasks | `tasks` | Task CRUD, priorities, done toggle |
| Calendar | `calendar` | Month view: exams, holidays, events, deadlines |
| Progress | `progress` | Attendance, grades, study hours, recommendations |
| Study timer | `timer` | Pomodoro focus/break timer |
| Notifications | `notifications` | Reminder list / recent items |
| Profile | `profile` | User info, theme, custom sound, backup/export, sync |

### 5.3 Navigation

`navigation/NavGraph.kt`:

- A `sealed class Screen(val route: String)` is the single source of routes.
- Parameterized routes have helpers: `Screen.EditClass.create(id) → "edit/$id"`.
- `NavHost` maps routes to composables; `id` arguments are read from `backStackEntry.arguments`.
- Start destination is decided once: `home` if `authRepository.currentUser() != null`, else `onboarding`.
- `ClassHubBottomBar` is the five-tab bar (Home, Schedule, Tasks, Progress, Profile). Tab switches use `popUpTo(Home) { saveState = true }`, `launchSingleTop = true`, `restoreState = true` to avoid stacking duplicates.
- After auth, `navigateToHomeAfterAuth()` clears the back stack with `popUpTo(0) { inclusive = true }`.

### 5.4 Theme

`ui/theme/ClassHubTheme.kt` defines a custom `lightColorScheme` / `darkColorScheme` (indigo primary `#5B4AC8`, teal secondary `#00897B`, pink tertiary), custom rounded `Shapes`, and default Material 3 `Typography`. Theme mode is persisted by `SettingsPreferences` and applied at the root, so switching updates the whole app instantly.

### 5.5 Forms, pickers and files

- Forms use `OutlinedTextField` + `FilterChip`.
- `AddClassScreen` uses `rememberLauncherForActivityResult(ActivityResultContracts.GetContent())` to pick a photo; `PhotoStore.save()` copies the bytes into `filesDir`, and the stored path is what goes in the database. Replacing a photo deletes the old file.
- Custom reminder sounds are picked similarly and stored via `SoundStore`.
- Dates are plain text in `YYYY-MM-DD`; validation happens in the repository.

### 5.6 Why Compose (and not XML)

Compose is declarative: UI is a function of state. Combined with Room `Flow`s, this removes the classic "refresh the list after insert" bug class. There are no XML layouts, no adapters, and no `findViewById`.

---

## 6. Database — Room / SQLite

### 6.1 Configuration and migrations

`data/ClassDatabase.kt`:

```kotlin
@Database(
    entities = [ClassEntity, TaskEntity, EventEntity, AttendanceEntity,
                GradeEntity, NoteEntity, StudySessionEntity, ChangeLogEntity],
    version = 5,
    exportSchema = false
)
abstract class ClassDatabase : RoomDatabase() {
    abstract fun classDao(): ClassDao
    abstract fun studentDao(): StudentDao
}
```

Built once (thread-safe double-checked singleton) with `.addMigrations(MIGRATION_1_2 … MIGRATION_4_5)`. Migrations use real SQL (`ALTER TABLE … ADD COLUMN`, `CREATE TABLE`, `CREATE INDEX`), so upgrading preserves user data. Database name: `classhub.db`.

### 6.2 Schema (version 5)

| Table | Entity | Key columns | Indexes |
|---|---|---|---|
| `classes` | `ClassEntity` | subject, instructor, room, dayOfWeek (1=Mon), startTime, endTime, notes, reminderMinutes, professorPhotoPath, photoUrl (legacy) | PK |
| `tasks` | `TaskEntity` | title, subject, dueDate (`yyyy-MM-dd`), time, priority (0/1/2), isDone, notes | `(dueDate, isDone)` |
| `events` | `EventEntity` | title, type (Exam/Holiday/Event/Deadline), date, time, important, notes | `(date)` |
| `attendance` | `AttendanceEntity` | date, subject, status (Present/Absent/Late) | `(date)` |
| `grades` | `GradeEntity` | subject, assessment, score, maxScore, date | `(subject)` |
| `notes` | `NoteEntity` | subject, title, body, updatedAt | `(subject)` |
| `study_sessions` | `StudySessionEntity` | date, minutes | `(date)` |
| `change_log` | `ChangeLogEntity` | entityType, entityId, operation, changedAt, synced | `(synced, changedAt)` |

Notes:
- All ids are `Long` auto-generated by SQLite (`AUTOINCREMENT`). **This matters for the backend design** (Section 7).
- Dates and times are stored as strings, not SQLite date types, to keep formatting simple and deterministic.
- `photoUrl` is a legacy column kept for DB compatibility; the app uses `professorPhotoPath`.
- Booleans are stored as `INTEGER` 0/1 by Room.

### 6.3 DAOs and reactivity

`@Dao` interfaces: `ClassDao` (classes) and `StudentDao` (everything else).

- **Reads** return `Flow<List<T>>`, so queries are live. There are also suspend "snapshot" reads (`allTasksOnce()`, etc.) for export/sync.
- **Writes** are `suspend`, executed by Room on a background dispatcher.
- **Composite writes** are `@Transaction` default methods: `commitTask`, `removeTask`, `commitEvent`, `commitAttendance`, `commitGrade`, `commitNote`, `commitStudySession`, `replaceSnapshot`. Each writes the entity *and* the outbox row atomically.
- **Ordering** is intentional: classes by `dayOfWeek, startTime`; tasks with done items last, then by due date; attendance/grades newest first; notes by `updatedAt DESC`.

SQL is generated at compile time by Room's KSP processor; there are no raw queries in the UI.

### 6.4 The outbox (`change_log`)

Every mutation records `{entityType, entityId, operation: "upsert"|"delete", changedAt, synced=false}`. This is a classic **transactional outbox**, a prerequisite for reliable sync. Today it is only consumed by the local "sync" button (Section 7.2); a server sync adapter would read pending rows, push them, then call `markSynced(ids)`.

### 6.5 Repositories and validation

`ClassRepository`:

```kotlin
suspend fun save(item: ClassEntity): Long {
    require(item.subject.isNotBlank()) { "Subject is required." }
    return dao.commit(item, System.currentTimeMillis())
}
suspend fun delete(item: ClassEntity) {
    dao.remove(item, System.currentTimeMillis())
    PhotoStore.delete(item.professorPhotoPath)
}
```

`StudentRepository` is the validation/business layer for tasks, events, attendance, grades, notes and study sessions:

- trims strings, requires non-blank titles,
- validates ISO dates (`LocalDate.parse`) and `HH:mm` times,
- rejects negative scores and non-positive max scores,
- timestamps notes on save,
- validates an entire snapshot before import,
- exposes `snapshot()` and `replaceSnapshot()` for backup/restore.

ViewModels never call DAOs directly, so these rules cannot be bypassed by a screen.

### 6.6 Non-SQL persistence

| Store | File/key space | Contents | Notes |
|---|---|---|---|
| `UserPreferences` | SharedPreferences `classhub_auth` | accounts, current user, lockout counters | PBKDF2-HMAC-SHA256, 16-byte random salt, 65 000 iterations, 256-bit key; SHA-1 fallback below API 26; legacy SHA-256 hashes auto-upgraded on login; 5 failed attempts → 60 s lock |
| `SettingsPreferences` | SharedPreferences `classhub_settings` | theme mode, custom sound path | Exposed as `StateFlow` so UI reacts |
| `PhotoStore` | `filesDir/prof_<timestamp>.jpg` | professor photos | Copied from the picked content URI so it survives restarts/permission loss |
| `SoundStore` | `filesDir/reminder_<timestamp>.mp3` | custom notification sounds | |
| `BackupJson` | — | stable JSON (version 1) | Hand-written with `org.json`; no Gson/Moshi dependency |
| `BackupRepository` | SAF `Uri` | full dataset export/import | Export counts records and marks outbox synced; import is a **destructive full replace** |
| `SyncRepository` | `filesDir/classhub-sync-outbox.json` | outbox payload | `LocalFileSyncDestination` writes the JSON; this is the server seam |

Security note: `UserPreferences` hashing is reasonable for a local demo, but SharedPreferences is not encrypted. For production, move tokens to `EncryptedSharedPreferences`/Keystore and authenticate against a server.

---

## 7. Backend — current reality and how to add one

### 7.1 Current reality: there is no backend

Search the codebase: there is no `HttpURLConnection`, Retrofit, OkHttp, Firebase, or socket call in `app/src/main`. The app works in airplane mode. "Sync" writes a JSON file locally.

Consequences (be explicit with users/reviewers):

- Accounts are **per-device**; creating one on phone A does nothing on phone B.
- Data is **not backed up to the cloud**; uninstalling or losing the phone loses data unless exported first.
- There is **no multi-device sync or conflict resolution** today.
- The `change_log` outbox is prepared but unconsumed by any network code.

This is a legitimate architecture for a school project; it is not a production SaaS backend.

### 7.2 The seams already in place

`data/SyncRepository.kt`:

```kotlin
interface SyncDestination {
    suspend fun push(payload: String): Result<Unit>
}

class LocalFileSyncDestination(context: Context) : SyncDestination {
    private val file = File(context.filesDir, "classhub-sync-outbox.json")
    override suspend fun push(payload: String) = runCatching { file.writeText(payload) }
}

class SyncRepository(dao, studentRepository, destination) {
    suspend fun syncOffline(): Result<Int> { … }
}
```

`AppContainer` wires `LocalFileSyncDestination`. **Swapping in an HTTP destination is the smallest possible backend integration.** A fuller implementation (two-way pull, auth, conflict handling) also needs the changes described below.

### 7.3 Step 1 — data model changes required for real sync

The current auto-increment `Long` ids are locally generated and will collide across devices. Before syncing, add:

1. **Stable UUID per row**, e.g. `val uuid: String = UUID.randomUUID().toString()` in every entity, unique-indexed. All sync uses `uuid`, not the local `id`.
2. **`updatedAt: Long`** on every entity (server timestamp or monotonic logical clock) for conflict resolution.
3. **Tombstones** for deletes: either keep a `deletedAt: Long?` column (soft delete) or rely on the existing `change_log` `delete` rows. Soft deletes are simpler and survive out-of-order delivery.
4. **Per-user scoping**: the DB currently has no `userId`; if one phone can hold multiple accounts, add it to every table (or separate DB files per account).
5. **Migration** from DB v5 → v6: `ALTER TABLE … ADD COLUMN uuid TEXT`, backfill with UUIDs, add unique indexes. Then bump `@Database(version = 6)` and add `MIGRATION_5_6`.

Example entity change:

```kotlin
@Entity(
    tableName = "tasks",
    indices = [
        Index(value = ["uuid"], unique = true),
        Index(value = ["dueDate", "isDone"])
    ]
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = UUID.randomUUID().toString(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null,
    // existing fields…
)
```

### 7.4 Step 2 — API design

Minimal REST surface:

| Method | Path | Auth | Purpose |
|---|---|---|---|
| `POST` | `/auth/register` | none | Create account, return JWT |
| `POST` | `/auth/login` | none | Verify password, return JWT |
| `POST` | `/auth/refresh` | refresh token | Rotate access token |
| `GET` | `/me` | Bearer | Current profile |
| `POST` | `/sync` | Bearer | Push local changes, pull remote changes |
| `GET` | `/health` | none | Liveness probe |

**Sync payload (push/pull in one round-trip):**

```json
{
  "lastSyncAt": "2026-12-01T10:00:00Z",
  "changes": [
    {
      "entityType": "task",
      "entityId": "0f0f2e3a-…-uuid",
      "operation": "upsert",
      "changedAt": "2026-12-03T09:15:00Z",
      "data": { "title": "Essay", "dueDate": "2026-12-10", "isDone": false }
    }
  ]
}
```

**Response:**

```json
{
  "serverTime": "2026-12-03T09:15:02Z",
  "changes": [
    {
      "entityType": "task",
      "entityId": "0f0f2e3a-…-uuid",
      "operation": "upsert",
      "changedAt": "2026-12-03T08:00:00Z",
      "data": { … }
    },
    {
      "entityType": "note",
      "entityId": "aa11…-uuid",
      "operation": "delete",
      "changedAt": "2026-12-02T18:30:00Z"
    }
  ]
}
```

Rules:

- `lastSyncAt` is the server time from the previous response (not the phone clock).
- `entityId` is the row's UUID.
- Upserts include the full row so the server is a dumb mirror; deletes are tombstones.
- The client applies remote changes in `changedAt` order, then marks local outbox rows synced.
- Idempotency: server upserts by `(userId, entityType, entityId)`; re-sending is safe.

### 7.5 Step 3 — server implementation (Kotlin/Ktor + PostgreSQL)

Kotlin keeps one language across app and server. Any stack works; the contract above is what matters.

**Server dependencies (sketch):**

```kotlin
// server/build.gradle.kts
plugins {
    kotlin("jvm") version "2.0.21"
    kotlin("plugin.serialization") version "2.0.21"
    id("io.ktor.plugin") version "3.0.0"
}
dependencies {
    implementation("io.ktor:ktor-server-core")
    implementation("io.ktor:ktor-server-netty")
    implementation("io.ktor:ktor-server-content-negotiation")
    implementation("io.ktor:ktor-serialization-kotlinx-json")
    implementation("io.ktor:ktor-server-auth")
    implementation("io.ktor:ktor-server-auth-jwt")
    implementation("org.postgresql:postgresql:42.7.4")
    implementation("org.jetbrains.exposed:exposed-core:0.55.0")
    implementation("org.jetbrains.exposed:exposed-jdbc:0.55.0")
    implementation("at.favre.lib:bcrypt:0.10.2")
}
```

**PostgreSQL schema (sketch):**

```sql
create table users (
  id            uuid primary key default gen_random_uuid(),
  email         text unique not null,
  password_hash text not null,
  created_at    timestamptz not null default now()
);

create table entities (
  user_id      uuid not null references users(id) on delete cascade,
  entity_type  text not null,              -- task, event, attendance, grade, note, study_session, class
  entity_id    uuid not null,              -- the row UUID from the phone
  data         jsonb not null,             -- full row as JSON
  updated_at   timestamptz not null,
  deleted_at   timestamptz,
  primary key (user_id, entity_type, entity_id)
);

create index entities_sync_idx on entities (user_id, updated_at);

create table change_log (
  id          bigserial primary key,
  user_id     uuid not null references users(id) on delete cascade,
  entity_type text not null,
  entity_id   uuid not null,
  operation   text not null,               -- upsert | delete
  changed_at  timestamptz not null,
  applied     boolean not null default false
);
```

A `jsonb` mirror table is the fastest way to ship; normalize later if you need reporting/foreign keys.

**Ktor routes (sketch):**

```kotlin
fun Application.module() {
    install(ContentNegotiation) { json() }
    install(Authentication) {
        jwt("auth-jwt") {
            verifier(JWT.require(Algorithm.HMAC256(secret)).build())
            validate { credential -> JWTPrincipal(credential.payload) }
        }
    }

    routing {
        post("/auth/register") {
            val body = call.receive<RegisterRequest>()
            // validate email, hash password with BCrypt, insert user, return JWT
            call.respond(registerUser(body))
        }
        post("/auth/login") {
            val body = call.receive<LoginRequest>()
            // look up user, BCrypt.verifyer().verify(...), return JWT
            call.respond(loginUser(body))
        }
        authenticate("auth-jwt") {
            post("/sync") {
                val userId = call.principal<JWTPrincipal>()!!.payload.getClaim("uid").asString()
                val req = call.receive<SyncRequest>()
                val now = Instant.now()
                // 1. apply req.changes into `entities` (LWW by updated_at)
                // 2. select entities where user_id = ? and updated_at > req.lastSyncAt
                call.respond(SyncResponse(serverTime = now.toString(), changes = pullChanges(userId, req.lastSyncAt)))
            }
        }
    }
}
```

**Conflict resolution — last write wins (LWW), with a tie-break:**

```sql
insert into entities (user_id, entity_type, entity_id, data, updated_at, deleted_at)
values (?, ?, ?, ?::jsonb, ?, ?)
on conflict (user_id, entity_type, entity_id)
do update set
  data = excluded.data,
  updated_at = greatest(entities.updated_at, excluded.updated_at),
  deleted_at = excluded.deleted_at
where excluded.updated_at > entities.updated_at;
```

LWW is simple and good enough for a planner. If two devices edit the same note offline, the later timestamp wins and the other edit is lost — document that. For finer control, add per-field merge or a "conflict" table the user can resolve.

### 7.6 Step 4 — Android client changes

**Add network dependencies** (Retrofit + OkHttp, or Ktor client):

```kotlin
implementation("com.squareup.retrofit2:retrofit:2.11.0")
implementation("com.squareup.retrofit2:converter-kotlinx-serialization:2.11.0")
implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
implementation("androidx.security:security-crypto:1.1.0-alpha06")
implementation("androidx.work:work-runtime-ktx:2.10.0")
```

**API interface:**

```kotlin
interface ClassHubApi {
    @POST("auth/register") suspend fun register(@Body body: RegisterRequest): AuthResponse
    @POST("auth/login")    suspend fun login(@Body body: LoginRequest): AuthResponse
    @POST("sync")          suspend fun sync(
        @Header("Authorization") bearer: String,
        @Body body: SyncRequest
    ): SyncResponse
}

data class SyncRequest(val lastSyncAt: String?, val changes: List<ChangeDto>)
data class SyncResponse(val serverTime: String, val changes: List<ChangeDto>)
data class ChangeDto(
    val entityType: String,
    val entityId: String,
    val operation: String,
    val changedAt: String,
    val data: Map<String, Any?>? = null
)
```

**Wire it into the existing repository layer.** Two options:

*Minimal (one-way push):* implement `SyncDestination` as `HttpSyncDestination` that POSTs the current JSON payload with the bearer token. Keeps the rest of the app unchanged, but cannot pull.

*Full two-way (recommended):* add a `RemoteSyncRepository` that:

1. reads `pendingChangesOnce()` + `snapshot()`,
2. converts local ids → UUIDs and builds `SyncRequest`,
3. calls `api.sync(token, request)`,
4. applies `response.changes` to Room in a transaction (upsert/tombstone),
5. updates `lastSyncAt` in Preferences,
6. calls `markSynced(ids)`.

Expose it through `DataViewModel.syncNow()` and keep the existing offline export/import as fallback.

**Token storage:** put the JWT in `EncryptedSharedPreferences` (or DataStore + Keystore). Never store it in plain `SharedPreferences`. Add an OkHttp `Interceptor` that attaches `Authorization: Bearer …` and refreshes on `401`.

**Background sync:** schedule periodic work with WorkManager:

```kotlin
val request = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS)
    .setConstraints(Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build())
    .build()
WorkManager.getInstance(context)
    .enqueueUniquePeriodicWork("classhub-sync", ExistingPeriodicWorkPolicy.KEEP, request)
```

Run the same worker on app start and after local writes if you want near-real-time sync.

### 7.7 Auth migration

Current `AuthRepository` is local-only. For a server-backed account:

1. Keep `signUp`/`login` signatures so ViewModels and screens don't change.
2. Inside, call the API, store the JWT + user profile, and mirror the local password hash only if you still want an offline login fallback.
3. Decide the offline policy: (a) allow offline access to already-loaded data and sync later, or (b) require one online login per install then cache the token. Offline-first apps usually choose (a).
4. Add logout that clears the token and optionally wipes the local DB.

### 7.8 Security checklist for the backend

- HTTPS only; `network_security_config.xml` disallows cleartext.
- Server-side password hashing with **Argon2id** or **bcrypt** (never PBKDF2 on the phone as the only protection).
- Short-lived access JWT (15–60 min) + rotating refresh token.
- Per-user authorization on every sync query (`user_id` from the token, never from the request body).
- Rate-limit `/auth/login` and `/auth/register`; log auth failures.
- Validate and cap payload size (e.g. 1 MB) to prevent abuse.
- Database backups + migrations (Flyway/Liquibase).
- Don't log request bodies containing passwords or tokens.

### 7.9 Rollout plan

1. Ship v6 of the Android DB with UUID/updatedAt/deletedAt (no behavior change).
2. Add the Ktor server + Postgres; expose `/sync` behind a feature flag.
3. Implement two-way sync; keep manual export/import as a safety net.
4. Add WorkManager background sync and a "Last synced" indicator in Profile.
5. Add server-side tests for idempotency, LWW, and tombstones.
6. Only then deprecate local-only accounts.

---

## 8. Feature walkthroughs

### 8.1 Add / edit / delete a class (+ reminder)

- `AddClassScreen` loads an existing class when `editId != null` via `LaunchedEffect(existing?.id)`, pre-filling fields.
- On save, `ClassViewModel.save()` persists, then:
  - if editing (`item.id != 0`), cancels the old alarm,
  - schedules a new alarm for the next occurrence.
- On delete, `ClassViewModel.delete()` cancels the alarm, deletes the row (outbox logs it), and `ClassRepository.delete()` removes the photo file.
- Validation errors surface through `ClassViewModel.error`.

### 8.2 Authentication

- `AuthViewModel` wraps `AuthRepository`, which wraps `UserPreferences`.
- Sign-up validates name/email/password (`email` regex, password ≥ 6 chars), rejects duplicates, derives PBKDF2, stores salt/algorithm/iterations/hash, and marks the user current.
- Login enforces a per-email lockout: 5 failures → 60 seconds.
- Legacy unsalted SHA-256 hashes are accepted once and transparently re-hashed with PBKDF2 on successful login.
- `AuthViewModel.currentUser: StateFlow<UserAccount?>` drives Home greeting and Profile.
- Limitation: it is device-local; there is no recovery, email verification, or cross-device account.

### 8.3 Pomodoro timer

`TimerViewModel`:

```kotlin
enum class TimerMode(val label: String, val minutes: Int) {
    FOCUS("Focus", 25), SHORT_BREAK("Short break", 5), LONG_BREAK("Long break", 15)
}
data class TimerUiState(
    val mode: TimerMode = TimerMode.FOCUS,
    val secondsLeft: Int = 25 * 60,
    val isRunning: Boolean = false,
    val focusSessions: Int = 0
)
```

- `toggle()` starts/pauses; `reset()` restores the mode's duration.
- `tick()` runs once per second (driven by `StudyTimerScreen`'s `LaunchedEffect` + `delay(1000)` while running).
- When focus reaches 0: after every 4th focus session it switches to a long break, otherwise a short break; breaks return to focus. Completed focus sessions call `repository.addStudySession(25)` → `study_sessions` row → weekly study hours update.
- UI: `CircularProgressIndicator` with `minutes:seconds`, mode chips, Start/Pause + Reset, and two stat tiles.
- Limitations: it stops if the screen leaves composition/process is killed; `focusSessions` is in-memory and resets on recreation. A production version would use a foreground service or `AlarmManager`/`WorkManager` persistence.

### 8.4 Attendance and grade analytics

All in `StudentViewModel`:

```kotlin
data class AttendanceStats(val present: Int, val late: Int, val absent: Int) {
    val total get() = present + late + absent
    val percentage get() = if (total == 0) 0 else (present * 100) / total
}
```

- `attendanceStats()` filters to the **current week** (Monday–Sunday via `TemporalAdjusters.previousOrSame(MONDAY)`) and counts statuses.
- `gradeAverage()` maps each grade to `score * 100 / maxScore`, averages, truncates to `Int`. It is an unweighted mean of all assessments.
- `studyHoursThisWeek()` sums session minutes for the current week and integer-divides by 60.
- `completedTasks()` counts done tasks; `upcomingDeadlines()` filters future, not-done tasks.
- `ProgressScreen` renders these as `StatTile`s and provides dialogs to add/delete attendance and grades. Dialog-level date validation uses `LocalDate.parse`.

**Interpretation caveats:** "late" counts in the denominator but not the numerator, so a late is treated as not-present for the percentage; unweighted grade averaging can be misleading if assessments have different weights.

### 8.5 Free time and study recommendations

```kotlin
fun freeTimeForDay(day: Int, classes: List<ClassEntity>): List<TimeRange> {
    // window 08:00–18:00, subtract class intervals, keep gaps >= 30 minutes
}
```

- Classes for the weekday are parsed to `LocalTime` pairs, sorted by start.
- The algorithm walks a cursor from 08:00; if a class starts after the cursor, the gap is free; the cursor advances to the class end. A trailing gap to 18:00 is added. Gaps under 30 minutes are dropped.
- `studyRecommendations()` pairs the nearest upcoming deadlines (up to 3) with today's free slots by index, falling back to "after your last class".
- Unparseable times are ignored, so malformed data degrades gracefully rather than crashing.

### 8.6 Backup, export and import

- `BackupRepository.export(uri)` snapshots the six student tables, encodes with `BackupJson` (version 1), writes via `ContentResolver.openOutputStream`, marks all outbox rows synced, and returns the record count.
- `import(uri)` reads the JSON, decodes, **validates every row**, then `dao.replaceSnapshot(...)` clears all six tables and re-inserts inside one transaction, logging a `snapshot/import` outbox entry.
- Important: import **replaces** everything (destructive). It does not merge. Classes are **not** included in `StudentSnapshot`; only tasks, events, attendance, grades, notes, and study sessions are backed up.
- `BackupJson` is dependency-free and versioned, which is good for longevity.

### 8.7 Reminders internals

- `ReminderScheduler.schedule()` returns early if `reminderMinutes <= 0`.
- `nextOccurrence()` scans today + 0–7 days for a matching `dayOfWeek`, subtracts the reminder offset from the start time, and returns the first future instant.
- Uses `setExactAndAllowWhileIdle` when allowed; otherwise `setAndAllowWhileIdle`. Request code = class `id`, so alarms are unique per class.
- `ReminderReceiver` builds a high-importance channel. If a custom sound exists, it creates a **new channel id derived from the file path hash** (Android caches channel sounds, so a new channel is the way to change it), sets audio attributes, checks `POST_NOTIFICATIONS` on Android 13+, and posts with a unique notification id.
- Manifest declares `RECEIVE_BOOT_COMPLETED` but **no boot receiver exists**, and only the next occurrence is scheduled. Practical consequences: after a reboot, reminders may not fire until the app is opened/rescheduled; after a reminder fires, the next week's alarm isn't automatically queued unless the class is saved again. This is the highest-impact correctness gap in the app.

---

## 9. Build, signing and distribution

### 9.1 Debug build

```powershell
.\gradlew.bat assembleDebug
# app/build/outputs/apk/debug/app-debug.apk
```

Signed with the auto-generated debug key. Install with:

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

### 9.2 Release signing (already configured)

- Keystore: `classhub-release.jks` (project root).
- Credentials: `keystore.properties` (git-ignored) with `storeFile`, `storePassword`, `keyAlias`, `keyPassword`.
- `app/build.gradle.kts` loads the properties, creates a `release` signing config only if the file exists, and attaches it to the release build type. Missing file → an unsigned release build, not a broken build.

```powershell
.\gradlew.bat assembleRelease
# app/build/outputs/apk/release/app-release.apk
```

Verify:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0\apksigner.bat" verify --print-certs app\build\outputs\apk\release\app-release.apk
```

**Critical:** back up `classhub-release.jks` and `keystore.properties`. Losing the key means you can never publish an update accepted as the same app; leaking it lets someone else sign malicious updates.

### 9.3 Versioning

`versionCode = 1`, `versionName = "1.0"` in `app/build.gradle.kts`. Bump both for every release; Android uses `versionCode` to decide upgrades. Debug and release use different keys, so one cannot replace the other — uninstall the debug copy first (wipes data).

### 9.4 CI (suggested)

A GitHub Actions workflow can:

1. Set up JDK 17.
2. Restore the keystore from an encrypted secret (base64) into `keystore.properties`/`.jks`.
3. Run `./gradlew lint test assembleRelease`.
4. Upload `app-release.apk` as an artifact or attach it to a GitHub Release.

Never commit secrets; use repository secrets and mask them in logs.

---

## 10. File map

```
app/src/main/java/com/uep/classhub/
├─ ClassHubApp.kt              Application; notification channel; global instance
├─ MainActivity.kt             Compose entry; theme; NavHost
├─ AppContainer.kt             Manual DI singleton (DB + repositories)
│
├─ data/
│  ├─ ClassEntity.kt           classes table
│  ├─ StudentEntities.kt       tasks, events, attendance, grades, notes, sessions, change_log
│  ├─ ClassDatabase.kt         @Database v5 + migrations 1→5
│  ├─ ClassDao.kt              class queries + transactional commit/remove
│  ├─ StudentDao.kt            student queries + transactional commits + snapshot replace
│  ├─ ClassRepository.kt       class validation + photo cleanup
│  ├─ StudentRepository.kt     validation, snapshot/restore, analytics inputs
│  ├─ AuthRepository.kt        local auth facade
│  ├─ UserPreferences.kt       SharedPreferences accounts, PBKDF2, lockout
│  ├─ UserAccount.kt           UserAccount + AuthResult models
│  ├─ SettingsPreferences.kt   theme + custom sound (StateFlow)
│  ├─ PhotoStore.kt            professor photo files
│  ├─ SoundStore.kt            reminder sound files
│  ├─ BackupJson.kt            JSON v1 encode/decode
│  ├─ BackupRepository.kt      SAF export/import
│  └─ SyncRepository.kt        outbox + SyncDestination seam
│
├─ viewmodel/
│  ├─ AuthViewModel.kt         current user, busy state, login/signup/logout
│  ├─ ClassViewModel.kt        classes, next class, save/delete + reminders
│  ├─ StudentViewModel.kt      tasks/events/notes/grades/attendance + analytics
│  ├─ TimerViewModel.kt        Pomodoro state machine
│  └─ DataViewModel.kt         export/import/sync status
│
├─ navigation/
│  └─ NavGraph.kt              routes, NavHost, bottom bar
│
├─ reminders/
│  ├─ ReminderScheduler.kt     AlarmManager scheduling/cancel
│  └─ ReminderReceiver.kt      notification delivery
│
└─ ui/
   ├─ theme/ClassHubTheme.kt   colors, shapes, typography
   ├─ common/                  AppBars, CommonUi (SectionCard/StatTile), avatar, nav utils
   ├─ onboarding/              OnboardingScreen
   ├─ auth/                    LoginScreen, SignUpScreen
   ├─ home/                    HomeScreen
   ├─ schedule/                ScheduleScreen
   ├─ addclass/                AddClassScreen (add + edit)
   ├─ details/                 ClassDetailsScreen
   ├─ tasks/                   TasksScreen
   ├─ calendar/                CalendarScreen
   ├─ notifications/           NotificationsScreen
   ├─ progress/                ProgressScreen
   ├─ timer/                   StudyTimerScreen
   └─ profile/                 ProfileScreen
```

---

## 11. Known limitations and risks

Prioritized by impact:

1. **No reminder rescheduling after reboot or after firing.** `RECEIVE_BOOT_COMPLETED` is declared but not handled; only one occurrence is scheduled. Fix with a `BootReceiver` + reschedule on app start, or use `WorkManager`/a repeating alarm with exact-alarm handling.
2. **No real backend/sync.** Data is device-bound; loss of device = loss of data unless exported.
3. **Local ids are not globally unique.** Blocks multi-device sync until UUIDs are added.
4. **Destructive import** replaces all student data and does not include classes.
5. **Local-only accounts** with no recovery, verification, or cross-device support.
6. **Unencrypted SharedPreferences** for password hashes/salts. Rooted devices or backups could expose them; hashing helps but isn't a vault.
7. **Attendance math** treats late as absent for the percentage; grade average is unweighted.
8. **Timer stops** when the screen/process dies; in-memory session count resets.
9. **Silent failures in some helpers** (`runCatching` returns null/empty) can hide malformed data instead of flagging it.
10. **No tests** for repositories/migrations/sync. Unit tests for validation and DAO migration tests would pay off.
11. **Debug/release key mismatch** — uninstalling debug wipes data when switching.
12. **No `exportSchema = true`**, so Room JSON schema history isn't checked in; enabling it improves migration safety.

---

## 12. Suggested roadmap

**Phase 1 — correctness**
- Boot receiver + reschedule alarms on startup; reschedule after a notification fires.
- Add a foreground service or persisted deadline for the study timer.
- Add unit tests for `StudentRepository` validation and analytics.

**Phase 2 — data safety**
- Enable Room `exportSchema` and add migration tests.
- Non-destructive import (merge by UUID) and include classes.
- Encrypt preferences (`EncryptedSharedPreferences`) or move to DataStore + Keystore.

**Phase 3 — backend**
- Add UUID/updatedAt/tombstones (DB v6).
- Stand up Ktor + Postgres with `/auth/*` and `/sync`.
- Implement two-way sync + WorkManager; keep export/import as fallback.

**Phase 4 — product**
- Cloud backup/restore, password reset, email verification.
- Push notifications instead of device alarms (optional FCM).
- Widgets / quick-add, tablet layouts, accessibility pass, localization.

---

## 13. Glossary

| Term | Meaning |
|---|---|
| **Compose** | Android's declarative UI toolkit; UI is a function of state |
| **ViewModel** | Lifecycle-aware holder of screen state and coroutines |
| **StateFlow / Flow** | Kotlin reactive streams; `StateFlow` always has a current value |
| **`stateIn`** | Converts a cold `Flow` into a hot `StateFlow` with a scope/start policy |
| **DAO** | Data Access Object; the interface Room implements with generated SQL |
| **Entity** | A Kotlin data class mapped to a SQLite table |
| **KSP** | Kotlin Symbol Processing; generates Room code at build time |
| **Transaction** | All-or-nothing SQL group; used for entity + outbox writes |
| **Outbox** | Table of pending changes for reliable later sync |
| **Tombstone** | A "deleted" marker kept so deletes can sync |
| **LWW** | Last-write-wins conflict resolution by timestamp |
| **SAF** | Storage Access Framework; system file picker used for export/import |
| **AlarmManager** | OS scheduler for exact/inexact background wakeups |
| **BroadcastReceiver** | OS entry point that runs code in response to an intent/alarm |
| **JWT** | Signed token carrying identity claims, used for API auth |
| **WorkManager** | Android's deferrable, constraint-aware background job scheduler |

---

*End of document. For a screen-by-screen line reference, see `ClassHub_Code_Explained.md`.*
