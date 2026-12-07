# ClassHub — Complete Walkthrough (Every File, Every Screen)

> **What this is.** A file-by-file explanation of the entire ClassHub Android app: build setup, manifest, startup, data layer, ViewModels, navigation, every UI screen, reminders, backup/sync, and the build/release process. It is meant to be read top-to-bottom or used as a reference.
>
> **Project:** ClassHub · `com.uep.classhub` · Kotlin 2.0.21 + Jetpack Compose · Room 2.6.1 · `minSdk 23` / `targetSdk 36`
> **Related docs:** `ClassHub_Full_Review.md` (architecture + backend design), `ClassHub_Summary.md` (one page), `ClassHub_Code_Explained.md` (older deep reference).

---

## Contents

1. [Project layout and build](#1-project-layout-and-build)
2. [Manifest and resources](#2-manifest-and-resources)
3. [App startup and dependency injection](#3-app-startup-and-dependency-injection)
4. [Data layer, file by file](#4-data-layer-file-by-file)
5. [ViewModels, file by file](#5-viewmodels-file-by-file)
6. [Navigation](#6-navigation)
7. [UI layer: theme, common components, screens](#7-ui-layer-theme-common-components-screens)
8. [Reminders and background work](#8-reminders-and-background-work)
9. [End-to-end flows](#9-end-to-end-flows)
10. [Backend status and sync seams](#10-backend-status-and-sync-seams)
11. [Build, signing, install](#11-build-signing-install)
12. [Gaps, risks and limitations](#12-gaps-risks-and-limitations)
13. [File index](#13-file-index)

---

## 1. Project layout and build

### 1.1 Root

```
APPDEV/
├─ settings.gradle.kts        project name + :app module, repos
├─ build.gradle.kts           plugin versions (AGP, Kotlin, KSP) declared, not applied
├─ gradle.properties          JVM args, AndroidX, JDK 17 pin, in-process Kotlin
├─ gradle/libs.versions.toml  version catalog (all dependency versions)
├─ gradlew / gradlew.bat      Gradle wrappers
├─ local.properties           local Android SDK path (git-ignored)
├─ keystore.properties        release signing secrets (git-ignored, created for release)
├─ classhub-release.jks       release keystore (git-ignored, created for release)
├─ .gitignore                 ignores caches, build outputs, secrets
└─ app/                       the Android application module
```

- `settings.gradle.kts` sets `rootProject.name = "ClassHub"`, includes `:app`, and uses `google()` + `mavenCentral()` with `FAIL_ON_PROJECT_REPOS` (repositories may only be declared centrally).
- Root `build.gradle.kts` only declares plugin versions: `com.android.application 8.13.2`, `org.jetbrains.kotlin.android 2.0.21`, `kotlin.plugin.compose 2.0.21`, `com.google.devtools.ksp 2.0.21-1.0.28`.
- `gradle.properties` pins `org.gradle.java.home` to JDK 17 (Kotlin 2.0.x can't run on Java 25), sets `kotlin.compiler.execution.strategy=in-process` to avoid a Windows file lock on the Kotlin daemon cache, and enables AndroidX/non-transitive R classes.

### 1.2 `gradle/libs.versions.toml`

Single source of versions. Key entries:

| Alias | Version |
|---|---|
| `agp` | 8.13.2 |
| `kotlin` | 2.0.21 |
| `ksp` | 2.0.21-1.0.28 |
| `composeBom` | 2024.12.01 |
| `room` | 2.6.1 |
| `navigation` | 2.8.5 |
| `lifecycle` | 2.8.7 |
| `coroutines` | 1.9.0 |
| `activityCompose` | 1.9.3 |
| `coreKtx` | 1.15.0 |
| `desugarJdkLibs` | 2.1.5 |

Plugins: `android-application`, `kotlin-android`, `kotlin-compose`, `ksp`.

### 1.3 `app/build.gradle.kts`

- Applies the four plugins above.
- `namespace = "com.uep.classhub"`, `applicationId = "com.uep.classhub"`, `compileSdk = 36`, `minSdk = 23`, `targetSdk = 36`, `versionCode = 1`, `versionName = "1.0"`.
- Java/Kotlin target 17; **core-library desugaring** enabled (so `java.time` works down to API 23).
- `buildFeatures { compose = true }`; Kotlin 2.0 Compose compiler plugin handles codegen.
- Dependencies: core-ktx, activity-compose, Compose BOM + ui/material3/icons-extended, lifecycle-runtime/viewmodel-compose, navigation-compose, Room runtime/ktx + **KSP compiler**, coroutines-android, desugaring, plus JUnit/Espresso/Compose test dependencies.
- **Release signing block** was added: it loads `keystore.properties` from the project root (if present), builds a `release` signing config, and attaches it to the release build type. If the file is absent, the build still works (unsigned release).

---

## 2. Manifest and resources

### 2.1 `app/src/main/AndroidManifest.xml`

- Permissions:
  - `POST_NOTIFICATIONS` — required on Android 13+ to show reminders.
  - `SCHEDULE_EXACT_ALARM` — for exact class alarms on Android 12+.
  - `RECEIVE_BOOT_COMPLETED` — declared, **but no boot receiver is registered**.
  - **No `INTERNET` permission** — a deliberate signal that the app makes no network calls.
- Application: `android:name=".ClassHubApp"`, label `@string/app_name`, backup allowed, RTL supported, theme `@style/Theme.ClassHub`.
- Components:
  - `.MainActivity` — `exported=true`, `MAIN`/`LAUNCHER` intent filter.
  - `.reminders.ReminderReceiver` — `exported=false` broadcast receiver.

### 2.2 Resources (`app/src/main/res`)

| File | Contents |
|---|---|
| `values/strings.xml` | Only `app_name = ClassHub`; the rest of the UI text is hardcoded in Kotlin |
| `values/styles.xml` | `Theme.ClassHub` inherits `android:style/Theme.Material.Light.NoActionBar`; Compose owns the real theming |
| `drawable/ic_notification.xml` | White 24dp vector bell used as the notification small icon |

No mipmap/launcher icon resources are checked in (the default Android Studio launcher icon set is absent from this tree), and there are no localized values folders, no `themes.xml`, and no network security config.

### 2.3 Tests

There are **no files** under `app/src/test` or `app/src/androidTest` even though the dependencies are configured. Test source sets are empty.

---

## 3. App startup and dependency injection

### 3.1 `ClassHubApp.kt`

`Application` subclass. On `onCreate()` it:

1. stores `instance = this` (a global escape hatch used by ViewModel factories and file stores),
2. creates the `class_reminders` `NotificationChannel` with `IMPORTANCE_HIGH` on Android 8+.

Companion: `lateinit var instance: ClassHubApp` (private set) and `REMINDER_CHANNEL_ID = "class_reminders"`.

### 3.2 `MainActivity.kt`

A `ComponentActivity` whose `setContent` does the following:

1. `AppContainer.get(applicationContext).settingsPreferences` → collect `themeMode`.
2. Resolve `darkTheme` from system/light/dark, set status-bar icon appearance with `WindowCompat`, then wrap everything in `ClassHubTheme`.
3. Create `rememberNavController()` and call `ClassHubNavHost(navController)`.

There is no XML layout and no `setContentView`.

### 3.3 `AppContainer.kt` — manual DI

A private-constructor singleton with `@Volatile INSTANCE` + `synchronized` double-check. Everything is `by lazy`:

```
ClassDatabase.get(appContext)        → classDao(), studentDao()
settingsPreferences, authRepository
classRepository(database.classDao())
studentRepository(studentDao)
syncRepository(studentDao, studentRepository, LocalFileSyncDestination(appContext))
backupRepository(appContext, studentRepository, syncRepository)
```

Purpose: one database and one repository instance for the whole process, no DI framework needed. It is also the single swap point for future implementations (e.g., an HTTP `SyncDestination`).

---

## 4. Data layer, file by file

### 4.1 Entities

**`ClassEntity.kt` → `classes`**
`id` (auto Long PK), `subject`, `instructor`, `room`, `dayOfWeek` (1=Mon…7=Sun), `startTime`/`endTime` (`"HH:mm"`), `notes`, `reminderMinutes` (0 = off), `professorPhotoPath` (local file), `photoUrl` (legacy column).

**`StudentEntities.kt`** — seven more entities:

| Entity / table | Fields | Notes |
|---|---|---|
| `TaskEntity` / `tasks` | id, title, subject, dueDate, time, priority (0/1/2), isDone, notes | index `(dueDate, isDone)` |
| `EventEntity` / `events` | id, title, type, date, time, important, notes | type = Exam/Holiday/Event/Deadline; index `(date)` |
| `AttendanceEntity` / `attendance` | id, date, subject, status | Present/Absent/Late; index `(date)` |
| `GradeEntity` / `grades` | id, subject, assessment, score, maxScore, date | index `(subject)` |
| `NoteEntity` / `notes` | id, subject, title, body, updatedAt | index `(subject)` |
| `StudySessionEntity` / `study_sessions` | id, date, minutes | index `(date)` |
| `ChangeLogEntity` / `change_log` | id, entityType, entityId, operation, changedAt, synced | sync outbox; index `(synced, changedAt)` |

Dates are strings `yyyy-MM-dd`; times are strings `HH:mm`; booleans are SQLite integers.

### 4.2 `ClassDatabase.kt`

- `@Database(version = 5, exportSchema = false)` with the eight entities; exposes `classDao()` and `studentDao()`.
- Thread-safe singleton via `Room.databaseBuilder(appContext, ClassDatabase::class.java, "classhub.db")`.
- **Migrations are real SQL, not destructive fallback:**
  - `1→2`: add `classes.professorPhotoPath`.
  - `2→3`: add `classes.photoUrl`.
  - `3→4`: create `tasks`, `events`, `attendance`, `grades`, `notes`, `study_sessions`.
  - `4→5`: create `change_log`; add indexes for outbox, tasks, events, attendance, grades, notes, sessions.
- Because `exportSchema = false`, there is no checked-in schema JSON to validate migrations against (one of the limitations).

### 4.3 DAOs

**`ClassDao.kt`**
- `getAll(): Flow<List<ClassEntity>>` ordered by `dayOfWeek, startTime`.
- `getAllOnce(): suspend List<ClassEntity>`, `getByDay(day)`, `getById(id)`.
- `insert` (`REPLACE`), `update`, `delete`, `insertChange`.
- `commit(item, now)` — `@Transaction` insert-or-update + outbox upsert; returns id.
- `remove(item, now)` — `@Transaction` delete + outbox delete.

**`StudentDao.kt`** (the big one)
- Observable reads: `tasks()` (done last, then due date/time), `events()`, `attendance()`, `grades()`, `notes()` (by `updatedAt DESC`), `studySessions()`, `changeLog()`.
- Snapshot reads for backup/sync: `allTasksOnce()`, `allEventsOnce()`, `allAttendanceOnce()`, `allGradesOnce()`, `allNotesOnce()`, `allStudySessionsOnce()`.
- Outbox helpers: `pendingChangeCount()`, `pendingChangesOnce()`, `markSynced(ids)`.
- Low-level writes for every entity.
- Atomic commits with outbox: `commitTask`, `removeTask`, `commitEvent`, `removeEvent`, `commitAttendance`, `removeAttendance`, `commitGrade`, `removeGrade`, `commitNote`, `removeNote`, `commitStudySession`.
- `replaceSnapshot(...)` — `@Transaction` clears all six student tables, bulk-inserts new rows, and logs a `snapshot/import` outbox row. Used by import.

### 4.4 Repositories

**`ClassRepository.kt`**
- `allClasses` = DAO flow.
- `save()` requires a non-blank subject, then `dao.commit(..., now)`.
- `delete()` removes the row/outbox entry and deletes the professor photo file.

**`StudentRepository.kt`**
- Exposes flows for tasks, events, attendance, grades, notes, sessions, change log.
- `StudentSnapshot` is a data class bundling the six student lists.
- Validation helpers:
  - `required()` trims and rejects blank,
  - `isoDate()` parses with `LocalDate.parse` and throws a friendly message,
  - `optionalTime()` parses `HH:MM` and normalizes (`%02d:%02d`).
- `saveTask`, `saveEvent`, `addAttendance`, `addGrade`, `saveNote`, `addStudySession` all clean/validate before calling the DAO's transactional commit.
- `snapshot()` reads all six tables; `replaceSnapshot()` validates the entire snapshot then replaces it.

**`AuthRepository.kt`**
- Thin facade over `UserPreferences`: `currentUser()`, `signUp()`, `login()` (extra blank check), `logout()`.
- No network; local-only accounts.

### 4.5 Preferences and files

**`UserPreferences.kt`** — SharedPreferences `classhub_auth`:
- `signUp()` validates name/email/password (email regex, password ≥ 6), rejects duplicate emails, stores PBKDF2 credentials, marks the user current.
- `login()` enforces a 5-attempt lockout for 60 s; verifies PBKDF2 (or a legacy unsalted SHA-256 hash, then upgrades it).
- PBKDF2: 16-byte `SecureRandom` salt, 256-bit key, 65 000 iterations, `PBKDF2WithHmacSHA256` on API 26+ and `PBKDF2WithHmacSHA1` below.
- Stores per email: name, hash, salt, algorithm, iterations, migrated flag, failure count, lockout time.
- `logout()` clears the logged-in flag and current email.
- This is local only: no email verification, recovery, or cross-device identity.

**`UserAccount.kt`** — `UserAccount(name, email)` and `AuthResult(success, message?)` with `ok()`/`error()` helpers.

**`SettingsPreferences.kt`** — SharedPreferences `classhub_settings`:
- theme mode (`THEME_SYSTEM/LIGHT/DARK`) as a `StateFlow`,
- custom sound path as a `StateFlow`,
- setters write prefs and update the flows.

**`PhotoStore.kt`** — copies a picked image's bytes into `filesDir/prof_<timestamp>.jpg`, returns the absolute path; `delete()` removes a file. Uses `ClassHubApp.instance.filesDir`.

**`SoundStore.kt`** — copies a picked audio file into `filesDir/reminder_<timestamp>.mp3`; `delete()` removes it.

### 4.6 Backup and sync

**`BackupJson.kt`**
- Versioned JSON format (`VERSION = 1`) built by hand with `org.json`.
- `encode(snapshot, changes?)` writes tasks, events, attendance, grades, notes, study sessions, optional change log, plus `exportedAt`.
- `decode(json)` checks the version and rebuilds a `StudentSnapshot` using `opt*` defaults.
- Dependency-free and stable; not the same as the Room schema.

**`BackupRepository.kt`**
- `export(uri)`: snapshot → JSON → write through `ContentResolver.openOutputStream` → mark all outbox rows synced → return record count.
- `import(uri)`: read → decode → validate → `replaceSnapshot` (destructive full replace) → return count.
- **Not currently wired to any screen** (see Profile), but available for a future UI.

**`SyncRepository.kt`**
- `interface SyncDestination { suspend fun push(payload: String): Result<Unit> }`.
- `LocalFileSyncDestination`: writes the payload to `filesDir/classhub-sync-outbox.json`.
- `pendingChanges` flow + `pendingCount()`.
- `syncOffline()`: if no pending changes return 0; else encode snapshot + pending changes, push through the destination, mark the pushed ids synced, return count.
- Example of a clean seam: replace `LocalFileSyncDestination` with an HTTP implementation to add a backend.

---

## 5. ViewModels, file by file

All ViewModels extend `ViewModel`, use `viewModelScope`, and expose a `companion object Factory: ViewModelProvider.Factory` that pulls dependencies from `AppContainer.get(ClassHubApp.instance.applicationContext)`.

### 5.1 `AuthViewModel.kt`
State: `currentUser: StateFlow<UserAccount?>`, `isBusy: StateFlow<Boolean>`.
Methods: `signUp(...)`, `login(...)` (both set busy, call the repository, update the user on success, invoke a result callback), `logout()`.

### 5.2 `ClassViewModel.kt`
State: `allClasses: StateFlow<List<ClassEntity>>` via `stateIn(WhileSubscribed(5000))`, `error: StateFlow<String?>`.
Methods:
- `nextClass()` — today's classes starting after now, earliest one.
- `classesForDay(day)`.
- `save(item, context, onSaved)` — persists, cancels the old alarm if editing, schedules the new alarm, surfaces validation exceptions into `error`.
- `delete(item, context)` — cancels the alarm, deletes, surfaces errors.

### 5.3 `StudentViewModel.kt`
State: flows for tasks, events, attendance, grades, notes, study sessions; `error`.
CRUD: `saveTask`, `deleteTask`, `toggleTask`, `saveEvent`, `deleteEvent`, `addAttendance`, `deleteAttendance`, `addGrade`, `deleteGrade`, `saveNote`, `deleteNote`, `recordStudy`.
All funnel through `runSafe { }`, which catches `IllegalArgumentException` (shows its message) and generic exceptions (shows a generic message).

Analytics helpers:
- `todayTasks()`, `pendingTasks()`, `upcomingExams()`, `upcomingDeadlines()`, `completedTasks()`.
- `attendanceStats()` → current week (Mon–Sun) counts; `percentage = present * 100 / total` (late counts in total, not present).
- `gradeAverage()` → mean of `score/maxScore*100`, truncated to `Int`.
- `studyHoursThisWeek()` → sum of session minutes this week / 60.
- `freeTimeForDay(day, classes)` → free windows 08:00–18:00, gaps ≥ 30 min.
- `studyRecommendations(classes)` → nearest 3 deadlines paired with today's free slots.
- `prettyDate(date)` → e.g. "3 December" with a fallback to the raw string.
- `today()` → `StudentRepository.today()`.

### 5.4 `TimerViewModel.kt`
- `TimerMode`: FOCUS 25, SHORT_BREAK 5, LONG_BREAK 15.
- `TimerUiState(mode, secondsLeft, isRunning, focusSessions)`.
- `selectMode()`, `toggle()`, `reset()`.
- `tick()`: if running, decrement; at zero, pick the next mode (long break after every 4th focus, otherwise short break; breaks → focus) and, for a completed focus session, persist 25 minutes via `repository.addStudySession(25)`.
- The ticking clock is driven by the screen, not the ViewModel.

### 5.5 `DataViewModel.kt`
- `pendingCount: StateFlow<Int>` = unsynced outbox rows.
- `status: StateFlow<String?>` for UI messages.
- `export(uri)`, `import(uri)`, `syncOffline()` → call repositories and set a human-readable status.

---

## 6. Navigation

`navigation/NavGraph.kt`:

- `sealed class Screen(val route: String)`:
  `onboarding`, `login`, `signup`, `home`, `schedule`, `tasks`, `progress`, `profile`, `add`, `edit/{id}`, `details/{id}`, `calendar`, `timer`, `notifications`.
  Helpers: `EditClass.create(id)`, `Details.create(id)`.
- `ClassHubBottomBar`: five tabs (Home 🏠, Schedule 📅, Tasks ✅, Progress 📊, Profile 👤). Selecting a tab navigates with `popUpTo(Home) { saveState = true }`, `launchSingleTop`, `restoreState` so tabs preserve their state and don't stack.
- `ClassHubNavHost`:
  - reads `authRepository.currentUser()` once to choose `home` or `onboarding` as the start destination,
  - maps every route to its screen,
  - parses `id` from `arguments` for details/edit,
  - `navigateToHomeAfterAuth()` clears the back stack (`popUpTo(0)`).
- `ui/common/NavUtils.kt`: `backOrHome()` goes back if possible, otherwise Home; `Context.findActivity()` walks `ContextWrapper`s (used by Home's back button to finish the activity).

---

## 7. UI layer: theme, common components, screens

### 7.1 Theme — `ui/theme/ClassHubTheme.kt`
- `LightColors`: indigo primary `#5B4AC8`, teal secondary `#00897B`, pink tertiary `#E8608F`, light background/surface, error red.
- `DarkColors`: lighter violet primary, mint secondary, pink tertiary, dark background/surface.
- `ClassHubShapes`: 8/12/18/24/32 dp rounded corners.
- `ClassHubTheme(darkTheme, content)` applies `MaterialTheme(colorScheme, shapes, Typography(), content)`.

### 7.2 Common components (`ui/common/`)

| File | What it does |
|---|---|
| `AppBars.kt` | `BackTopAppBar(title, onBack, actions)` — transparent `TopAppBar` with an auto-mirrored back arrow |
| `CommonUi.kt` | `SectionCard(title, subtitle, content)` (surfaceVariant card), `StatTile(value, label)`, `EmptyState(emoji, title, message)` |
| `NavUtils.kt` | `backOrHome()`, `Context.findActivity()` |
| `ProfessorAvatar.kt` | decodes the saved photo with `BitmapFactory.decodeFile` inside `remember(photoPath)`; shows a circular image or the instructor's initial; primaryContainer fallback |

Note: `AddClassScreen` defines its **own private** `SectionCard` (white surface, elevation 2dp, primary-colored title) because it predates or intentionally differs from the shared one.

### 7.3 Onboarding — `OnboardingScreen.kt`
Full-screen vertical gradient (`primaryContainer` → `background`), a 🎓 circle, "Welcome to ClassHub", explanatory text, and two buttons: **Log in** (`onLogin`) and **Create account** (`onSignUp`). Pure presentation; no ViewModel.

### 7.4 Login — `LoginScreen.kt`
- Gradient background + transparent `Scaffold` + `BackTopAppBar`.
- Elevated `Card` with email and password fields.
- Password visibility toggle (`Visibility`/`VisibilityOff` icons) and `PasswordVisualTransformation`.
- Button disabled while `isBusy`; calls `authViewModel.login(email, password) { result -> … }`; on success `onSuccess()`, on failure shows `result.message`.
- Link to sign-up.

### 7.5 Sign-up — `SignUpScreen.kt`
Same visual pattern. Fields: full name, email, password, confirm password (each password with a visibility toggle). On submit it checks `password == confirmPassword`, then calls `authViewModel.signUp(name, email, password)`. The repository handles real validation (email regex, length ≥ 6, duplicate email). Link back to login.

### 7.6 Home — `HomeScreen.kt` (356 lines)
The dashboard. Collects classes, tasks, events, and current user. A `LaunchedEffect(Unit)` loop updates `now` every second for live countdowns.

Content:
1. Gradient "NEXT CLASS" card — subject, countdown chip (`in 2h 13m`, or seconds when close), start time and room.
2. "Daily progress" card — today's tasks done/total + `LinearProgressIndicator`, with shortcuts to Calendar, Tasks, Study timer.
3. "Today's Classes" — count + list of `ElevatedCard`s with professor avatar, time range, room; tap → details; friendly empty state.
4. "Pending assignments" — first 4 pending tasks with subject, pretty date, countdown label.
5. "Upcoming exams" — first 3 exams with date + countdown.
6. Bottom spacer.

Helpers: `nextClassMoment()` scans today + 0–7 days for each class and returns the earliest future occurrence; `countdownUntil()` formats `Duration` into hours/minutes/seconds.

### 7.7 Schedule — `ScheduleScreen.kt`
- Top bar with a calendar action; FAB → Add Class.
- "Smart Schedule" card merges today's classes and timed, not-done tasks, sorted by time, first 8.
- "Free Time Finder" card uses `freeTimeForDay(today, classes)` and lists windows (first 6) or an explanatory empty message.
- Classes grouped by weekday (`groupBy(dayOfWeek).toSortedMap()`), each day header a disabled `AssistChip` with the day name and count.
- Each class is a `SwipeToDismissBox` (end-to-start only) revealing a red delete background. The swipe does **not** delete immediately: `confirmValueChange` stores `pendingDelete` and returns `false`, then an `AlertDialog` asks for confirmation; confirming calls `vm.delete(c, ctx)`.
- Tapping a card opens class details.
- Empty state: 📅 "Your schedule is empty".

### 7.8 Add/Edit class — `AddClassScreen.kt`
- `editId: Long?` distinguishes add vs edit; `LaunchedEffect(existing?.id)` pre-fills fields from the matching class.
- State: subject, instructor, room, photo path, day, start, end, reminder minutes, error.
- Photo section: `ProfessorAvatar`, `FilledTonalButton` launching `ActivityResultContracts.GetContent()` with `image/*`, `PhotoStore.save()`; replacing deletes the old file; a Remove button deletes and clears.
- Class details section: subject, instructor, room.
- Schedule section: weekday `FilterChip`s (horizontal scroll) and start/end text fields (`HH:MM`).
- Reminder section: chips Off/5/10/15/30/60 minutes.
- Save: checks subject client-side, builds `ClassEntity` (`id = editId ?: 0`), calls `vm.save(item, ctx) { savedId -> … }`; on add it navigates to details and removes the add screen from the back stack; on edit it pops back. Server/repository validation errors appear in `error`.
- Bottom bar only on the add flow (not edit).

### 7.9 Class details — `ClassDetailsScreen.kt`
- Looks up the class from the collected list by `id`; if it disappears, returns early.
- Gradient header with professor avatar, subject, instructor.
- Chips: weekday and time range.
- Info card: Room, Instructor, Reminder ("Off" or "N minutes before").
- **Edit Class** → `Screen.EditClass.create(id)`.
- **Delete Class** → `vm.delete(item, ctx)` then `popBackStack()` (no confirmation dialog here).
- Tip text about changing the photo in Edit.

### 7.10 Tasks / Exams & Events / Notes — `TasksScreen.kt` (478 lines)
Three tabs controlled by `FilterChip`s and a shared FAB whose action depends on the tab.

**Tab 0 — Tasks**
- Three `StatTile`s: completed, pending, upcoming.
- Task cards: checkbox (`vm.toggleTask`), title, "Due …" + optional time/subject, priority label, delete icon.
- Tap → edit dialog.
- Empty state.

**Tab 1 — Exams & Events**
- "Upcoming exams" card with countdowns.
- Event cards: ⭐ if important, title, type + pretty date, delete icon.
- Tap → edit dialog.
- Empty state.

**Tab 2 — Notes**
- Notes grouped by subject (`ifBlank { "General" }`), each in a `SectionCard` with count.
- Each note shows title and a body preview (first 80 chars + …), Edit and Delete actions.
- Empty state.

**Dialogs**
- `TaskDialog`: title, subject, due date, time, priority chips, notes; validates title and date; preserves `isDone` when editing.
- `EventDialog` (public, reused by Calendar): title, type chips (Exam/Holiday/Event/Deadline), date, time, important chip, notes; validates title/date.
- `NoteDialog`: subject, title, multi-line body; validates title; stamps `updatedAt`.
- `countdownLabel(date)` is a top-level helper reused by Home and Calendar: Today / Tomorrow / in N days / Nd ago, with a raw-string fallback.

### 7.11 Calendar — `CalendarScreen.kt`
- Month/Week toggle chips.
- **Month view**: month name header with ‹ › navigation; weekday headers; a grid built from leading nulls for the first weekday offset, days `1..lengthOfMonth`, and trailing nulls to complete weeks. Each `DayCell` shows the day number and a marker: ⭐ important event, 🔵 event, 🟣 unfinished task. Selected day uses `primaryContainer`; today uses `secondaryContainer`.
- Below the grid: a `DaySection` for the selected date listing events (⭐/📌) and tasks (✅/📝) with time when present.
- **Week view**: seven `DaySection`s starting Monday.
- "Upcoming deadlines" card: first 5 upcoming tasks with countdowns.
- FAB opens the shared `EventDialog` to add an event.
- `fullDate()` formats e.g. "Thursday, 3 December".

### 7.12 Progress — `ProgressScreen.kt`
- "Academic Progress Analytics" card with six `StatTile`s: attendance %, assignments done, study hours, upcoming deadlines, grade average (or "—"), classes per week.
- "Attendance Tracker": add-record button; list of up to 8 records with color-coded status; delete icons. Dialog validates `yyyy-MM-dd`.
- "Grade Tracker": add-grade button; list of up to 8 with computed percent; delete icons. Dialog validates assessment, numeric score/max (max > 0), and date.
- "Study Timer" card: weekly hours + button to open the timer.
- "Study Recommendations": cards from `studyRecommendations(classes)`, or an empty hint.
- Bottom bar.
- Note: analytics are computed on every recomposition from the collected lists; small data sets make this fine.

### 7.13 Study timer — `StudyTimerScreen.kt`
- Mode chips (Focus/Short break/Long break).
- 240dp `CircularProgressIndicator` with `minutes:seconds` and the current mode label.
- Start/Pause (`vm.toggle`) and Reset (`vm.reset`).
- Two stat tiles: focus sessions and focus time (`sessions × 25 / 60` h).
- Explainer text that completed focus sessions are saved automatically.
- The actual clock: `LaunchedEffect(state.isRunning) { while (state.isRunning) { delay(1000); vm.tick() } }`. Leaving the screen cancels ticking.

### 7.14 Notifications — `NotificationsScreen.kt`
- Custom reminder sound section: shows the current file name or "Default notification sound"; **Choose/Change sound** launches `ActivityResultContracts.GetContent()` with `audio/*`; `SoundStore.save()` runs on `Dispatchers.IO`, then `settings.setCustomSoundPath(path)` and deletes the old file on the main thread.
- **Use default** clears the path and deletes the file.
- **Preview sound** uses `MediaPlayer.create(uri).start()` and releases on completion.
- A static "All caught up!" card is a placeholder; **this screen does not list actual notifications**.
- Error text if the sound can't be read.
- Bottom bar.

### 7.15 Profile — `ProfileScreen.kt`
- Gradient header with the user's initial, name, and email (or Guest / Not signed in).
- "Account" card.
- "Appearance" card with System/Light/Dark chips writing to `SettingsPreferences`.
- "Offline data" card: pending change count, "Flush changes offline" (`DataViewModel.syncOffline()`), and the status message.
- Red **Log out** button → `authVm.logout()`, then navigates to onboarding clearing the back stack.
- **What's missing:** the screen does not expose export/import even though `DataViewModel` and `BackupRepository` implement them.

---

## 8. Reminders and background work

### 8.1 `ReminderScheduler.kt`
- `schedule(context, item)`: returns if `reminderMinutes <= 0`; computes `nextOccurrence`; gets `AlarmManager`; builds an `Intent` for `ReminderReceiver` carrying subject/room/start; creates a `PendingIntent.getBroadcast` with request code = class `id` (`FLAG_UPDATE_CURRENT | FLAG_IMMUTABLE`).
- On Android 12+, uses `setExactAndAllowWhileIdle` only if `canScheduleExactAlarms()`, else `setAndAllowWhileIdle`.
- `nextOccurrence(item)`: scans today + up to 7 days for the matching weekday; computes start minus reminder; returns the first future epoch millis.
- `cancel(context, id)`: rebuilds the same `PendingIntent` and cancels it.

### 8.2 `ReminderReceiver.kt`
- Reads subject/room/start extras.
- Reads the custom sound path from `SettingsPreferences`; uses it only if the file exists.
- Derives a channel id from the sound path hash when a custom sound is used (new channel = new sound), otherwise `class_reminders`; creates the high-importance channel with the sound's `AudioAttributes`.
- Checks `POST_NOTIFICATIONS` on Android 13+ and returns if not granted.
- Builds a high-priority notification with `ic_notification`, title "Upcoming: subject", text "Starts at time · Room room", optional sound, auto-cancel.
- Notification id = `subject.hashCode()` (subjects can collide).

### 8.3 Gap
`RECEIVE_BOOT_COMPLETED` is declared, but there is no boot receiver and no rescheduling after a reminder fires. Only one future occurrence is ever queued. In practice, after a reboot or after the notification fires, that class may not remind again until the app re-saves/reschedules it.

---

## 9. End-to-end flows

This section follows a single request through every layer: what the user sees, what the code does, how data moves, and how background work fits in. Read it top-to-bottom to build a mental model, or jump to the flow you need.

### 9.1 Cold-start flow (launching the app)

```
Android launches the process
   │
   ▼
ClassHubApp.onCreate()
   ├─ instance = this
   └─ create "class_reminders" notification channel
   │
   ▼
MainActivity.onCreate()
   └─ setContent {
        read themeMode from SettingsPreferences
        ClassHubTheme(darkTheme)
        ClassHubNavHost(navController)
      }
   │
   ▼
ClassHubNavHost decides the start destination:
   authRepository.currentUser() != null ? "home" : "onboarding"
```

If a user is already logged in, the first frame is Home with data already flowing from Room. If not, it is Onboarding.

### 9.2 First-run / auth flow

```
Onboarding
  ├─ "Log in"         → LoginScreen
  └─ "Create account" → SignUpScreen

SignUpScreen
  └─ AuthViewModel.signUp(name, email, password)
       └─ AuthRepository.signUp()
            └─ UserPreferences.signUp()
                 ├─ validate name/email/password
                 ├─ reject duplicate email
                 ├─ PBKDF2 hash + salt
                 └─ mark user as current
       └─ currentUser StateFlow updates
       └─ onSuccess()
            └─ navigate("home") { popUpTo(0) }   // clears the back stack

LoginScreen
  └─ AuthViewModel.login(email, password)
       └─ AuthRepository.login()
            └─ UserPreferences.login()
                 ├─ lockout check
                 ├─ PBKDF2 verify (legacy SHA-256 upgrade if needed)
                 └─ setCurrent()
       └─ onSuccess() → Home
```

Logout is the reverse: `ProfileScreen` → `AuthViewModel.logout()` → `UserPreferences.logout()` → navigate to Onboarding with `popUpTo(0)`.

### 9.3 Read flow — how data reaches the UI

This is the reactive half. Nothing is "refreshed" manually.

```
SQLite row changes
   │
   ▼
Room invalidates the query behind a Flow
   │
   ▼
DAO Flow<List<Entity>> re-emits
   │
   ▼
Repository Flow (just passes it through)
   │
   ▼
ViewModel .stateIn(viewModelScope, WhileSubscribed(5000), emptyList())
   │
   ▼
Compose collectAsState()
   │
   ▼
Recomposition → the list/card/stat redraws
```

Two details worth knowing:
- `WhileSubscribed(5000)` means the database observation stops 5 seconds after the last screen stops collecting. This saves work when you leave a screen.
- The `Flow` is cold until collected; `stateIn` makes it hot and always has a current value (the initial value, then the real data).

### 9.4 Write flow — one user action through the stack

Every save/delete follows the same command path. Example: **adding a class**.

```
AddClassScreen "Save"
  │ builds ClassEntity
  ▼
ClassViewModel.save(item, context, onSaved)
  │ viewModelScope.launch { ... }
  ▼
ClassRepository.save(item)
  │ require(subject.isNotBlank())
  ▼
ClassDao.commit(item, now)   @Transaction
  ├─ insert or update `classes`
  └─ insert `change_log` outbox row (upsert)
  │ both commit atomically
  ▼
Room invalidates `SELECT * FROM classes`
  │
  ▼
read flow from 9.3 → Home/Schedule recompose
  │
  ▼
ReminderScheduler.schedule(context, saved)
  └─ AlarmManager alarm for the next occurrence
```

If validation fails, the exception is caught in the ViewModel and written to `error: StateFlow<String?>`, which the screen shows. The DB is never touched.

The same shape applies to tasks, events, grades, attendance, notes, and study sessions — only the repository method and DAO commit differ.

### 9.5 Screen-to-screen navigation flow

There are two kinds of navigation:

**Tabs (bottom bar)** — the five main destinations:
```
Home ─ Schedule ─ Tasks ─ Progress ─ Profile
```
Each tap does `navigate(route) { popUpTo(Home) { saveState = true }; launchSingleTop = true; restoreState = true }`. That means tabs don't stack infinitely and each remembers its scroll/state.

**Push screens** — opened on top of a tab:
```
Home/Schedule → class details → edit class
Tasks → add task dialog (dialogs, not routes)
Schedule/Tasks → Calendar
Home/Progress → Study timer
Home → Notifications
Header → Profile
```
`backOrHome()` handles the back arrow: `navigateUp()` if there is a previous entry, otherwise Home.

A subtle but important point: inside a `NavHost`, `viewModel()` is scoped to the **current destination's back-stack entry**. So Home and Schedule each get their own `ClassViewModel` instance, but both observe the same singleton repository/database. Data stays consistent; transient state (like `error`) is per-screen. It also means the timer's ViewModel dies when you leave the timer screen — which is why the countdown stops.

### 9.6 Feature flows

**Add a class**
```
AddClassScreen → ClassViewModel.save() → ClassRepository.save() (subject check)
  → ClassDao.commit() transaction (insert/update + change_log upsert)
  → Room emits getAll() → ClassViewModel.allClasses updates
  → Schedule/Home recompose → ReminderScheduler.schedule()
```

**Toggle a task**
```
Checkbox → StudentViewModel.toggleTask(task)
  → StudentRepository.saveTask(task.copy(isDone = !isDone))
  → StudentDao.commitTask() (update + outbox)
  → tasks Flow re-emits
  → Tasks list checkbox, Home daily progress, Progress "done" count all update
```

**Pomodoro timer**
```
StudyTimerScreen: LaunchedEffect(state.isRunning) {
    while (running) { delay(1000); vm.tick() }
}

tick():
  secondsLeft > 1  → decrement
  secondsLeft == 1 → mode finished:
       FOCUS → after every 4th, LONG_BREAK, else SHORT_BREAK
       break → FOCUS
       if it was FOCUS: repository.addStudySession(25)
            → study_sessions row + outbox
            → Progress weekly hours update
```
The clock lives in the screen, not the ViewModel, so leaving the screen pauses/ends it.

**Attendance / grade**
```
Progress dialog → StudentViewModel.addAttendance/addGrade
  → repository validation (date, score/max)
  → DAO commit (insert + outbox)
  → attendance/grades Flow re-emits
  → ProgressScreen recomputes stats and redraws
```
`attendanceStats()` filters the current Mon–Sun week; `gradeAverage()` averages `score/maxScore` percentages.

**Calendar / events**
```
Calendar FAB → shared EventDialog → StudentViewModel.saveEvent
  → repository validates date
  → commitEvent (insert/update + outbox)
  → events Flow re-emits
  → month grid markers and day section redraw
```

### 9.7 Background flow — reminders

```
Class saved/edited
  → ReminderScheduler.schedule()
      nextOccurrence(): scan 0..7 days for matching weekday,
                        start time − reminder minutes
      AlarmManager.setExactAndAllowWhileIdle(...)
      PendingIntent → ReminderReceiver (requestCode = class id)

Alarm fires (app may be dead)
  → ReminderReceiver.onReceive()
      read custom sound from SettingsPreferences
      create/choose notification channel
      check POST_NOTIFICATIONS (Android 13+)
      NotificationManager.notify()
```
Important gap: only **one** next occurrence is scheduled, there is **no boot receiver**, and nothing reschedules after a notification fires. So after a reboot or after the alarm triggers, that class may not remind again until it is saved/rescheduled.

### 9.8 Backup / sync flow

Currently exposed in Profile only as "Flush changes offline":
```
Profile → DataViewModel.syncOffline()
  → SyncRepository.syncOffline()
      read unsynced change_log rows
      if none → return 0
      encode full snapshot + changes (BackupJson)
      LocalFileSyncDestination.push()
          → writes filesDir/classhub-sync-outbox.json
      dao.markSynced(ids)
  → status message shown in Profile
```

Export/import exist in code (`DataViewModel.export/import` → `BackupRepository` → Storage Access Framework) but **are not wired to any button**. Import would replace all six student tables and excludes classes.

### 9.9 The whole thing in one line

> A screen collects a `StateFlow`; a user action calls a ViewModel; the ViewModel asks a repository; the repository validates and tells a DAO; the DAO writes entity + outbox in one transaction; Room announces the change; the `Flow` travels back up; Compose redraws. Reminders and file stores are side effects layered on top.

---

## 10. Backend status and sync seams

There is **no server**: no `INTERNET` permission, no HTTP client, no Firebase. All data is local. The app is intentionally offline-first.

The prepared seams:
- `SyncDestination` interface + `LocalFileSyncDestination` (swap for HTTP).
- `change_log` outbox recording every upsert/delete.
- Snapshot export/import as data portability.

For a full design (UUID/updatedAt/tombstones, REST endpoints, Ktor + PostgreSQL, LWW conflicts, Retrofit client, WorkManager, security), see **`ClassHub_Full_Review.md` §7**. Short version: local auto-increment ids are not globally unique, so a real backend needs stable UUIDs and timestamps before two-way sync is safe.

---

## 11. Build, signing, install

```powershell
# Debug
.\gradlew.bat assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk

# Release (signed if keystore.properties exists)
.\gradlew.bat assembleRelease
adb install "app\build\outputs\apk\release\app-release.apk"
```

- Debug APK: signed with the debug key.
- Release APK: signed with `classhub-release.jks` via `keystore.properties`; `apksigner verify --print-certs` shows `CN=ClassHub`.
- Debug and release keys differ → you must uninstall the debug copy before installing release (this wipes app data).
- Bump `versionCode`/`versionName` for each release; Android upgrades by `versionCode`.
- Keep the keystore backed up and secret; losing it prevents future updates, leaking it allows impersonation.

---

## 12. Gaps, risks and limitations

1. **Reminders don't survive reboot or reschedule after firing** (no boot receiver; one occurrence queued).
2. **No backend/sync** → data is device-bound; uninstall loses data unless exported.
3. **Export/import is implemented but not exposed in the UI**; import is destructive and excludes classes.
4. **Local-only accounts**; no recovery/verification/cross-device login.
5. **Password material in unencrypted SharedPreferences** (hashed with PBKDF2, but not encrypted at rest).
6. **Local auto-increment ids** block multi-device sync until UUIDs are added.
7. **Attendance percentage treats Late as not present**; grade average is unweighted.
8. **Timer stops** when the screen/process dies; session count is in-memory.
9. **No tests**; `exportSchema = false` means no checked-in Room schema.
10. **Hardcoded UI strings**, no localization; only `app_name` is a resource.
11. **Notification id uses subject hash** → possible collisions; custom-sound channels accumulate.
12. **No launcher icon resources** in this tree (relies on defaults / missing mipmaps).
13. **No edge-to-edge / insets handling** beyond status-bar icon color.
14. **`photoUrl` legacy column** unused by current code.

---

## 13. File index

```
app/src/main/java/com/uep/classhub/
├─ ClassHubApp.kt        Application, notification channel, global instance
├─ MainActivity.kt       Compose host, theme mode, NavHost
├─ AppContainer.kt       Manual DI singleton
├─ data/
│  ├─ ClassEntity.kt         classes table
│  ├─ StudentEntities.kt     7 student/outbox tables
│  ├─ ClassDatabase.kt       Room DB v5 + migrations
│  ├─ ClassDao.kt            class queries + transactional commits
│  ├─ StudentDao.kt          student queries, snapshot, outbox
│  ├─ ClassRepository.kt     class validation + photo cleanup
│  ├─ StudentRepository.kt   validation, snapshot, analytics inputs
│  ├─ AuthRepository.kt      local auth facade
│  ├─ UserPreferences.kt     accounts, PBKDF2, lockout
│  ├─ UserAccount.kt         UserAccount/AuthResult
│  ├─ SettingsPreferences.kt theme + sound StateFlows
│  ├─ PhotoStore.kt          professor photo files
│  ├─ SoundStore.kt          reminder sound files
│  ├─ BackupJson.kt          JSON v1 encode/decode
│  ├─ BackupRepository.kt    SAF export/import
│  └─ SyncRepository.kt      outbox + SyncDestination
├─ viewmodel/
│  ├─ AuthViewModel.kt       user/busy, login/signup/logout
│  ├─ ClassViewModel.kt      classes, next class, save/delete + reminders
│  ├─ StudentViewModel.kt    CRUD + analytics helpers
│  ├─ TimerViewModel.kt      Pomodoro state machine
│  └─ DataViewModel.kt       export/import/sync status
├─ navigation/NavGraph.kt    routes, bottom bar, NavHost
├─ reminders/
│  ├─ ReminderScheduler.kt   AlarmManager schedule/cancel
│  └─ ReminderReceiver.kt    notification delivery
└─ ui/
   ├─ theme/ClassHubTheme.kt
   ├─ common/AppBars.kt, CommonUi.kt, NavUtils.kt, ProfessorAvatar.kt
   ├─ onboarding/OnboardingScreen.kt
   ├─ auth/LoginScreen.kt, SignUpScreen.kt
   ├─ home/HomeScreen.kt
   ├─ schedule/ScheduleScreen.kt
   ├─ addclass/AddClassScreen.kt
   ├─ details/ClassDetailsScreen.kt
   ├─ tasks/TasksScreen.kt
   ├─ calendar/CalendarScreen.kt
   ├─ notifications/NotificationsScreen.kt
   ├─ progress/ProgressScreen.kt
   ├─ timer/StudyTimerScreen.kt
   └─ profile/ProfileScreen.kt
```

---

*End of complete walkthrough.*
