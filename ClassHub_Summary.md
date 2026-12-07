# ClassHub — One-Page Summary

**Native Android student planner** · `com.uep.classhub` · Kotlin + Jetpack Compose · `minSdk 23` / `targetSdk 36`
**Full review:** `ClassHub_Full_Review.md` · **Deep reference:** `ClassHub_Code_Explained.md`

## What it does
Weekly class schedule with reminders, tasks/deadlines, exams/events/notes, attendance & grade analytics, free-time finder, and a 25/5/15 Pomodoro timer.

## Architecture
```
Compose UI  →  ViewModels  →  Repositories  →  DAOs  →  Room/SQLite
   ▲ collectAsState()   ▲ StateFlow     ▲ Flow     ▲ live queries
```
One-way data flow; the database is the single source of truth. Manual DI via `AppContainer`. No server calls anywhere.

## Stack
| Layer | Tech |
|---|---|
| UI | Jetpack Compose + Material 3, Navigation Compose |
| State | ViewModel + Coroutines/Flow (`StateFlow`) |
| DB | Room 2.6.1 over SQLite, KSP codegen, DB v5 + migrations |
| Prefs/Files | SharedPreferences, app-private `filesDir` (photos, sounds, JSON) |
| Background | AlarmManager → BroadcastReceiver → Notification |
| Build | Gradle 8.13.2 / Kotlin 2.0.21 / JDK 17 |

## Data
8 tables: `classes`, `tasks`, `events`, `attendance`, `grades`, `notes`, `study_sessions`, `change_log`.
Every write is a `@Transaction` that also appends to `change_log` (a sync outbox). Repositories validate before writing. UI updates automatically via Room `Flow`s.

## Backend status: none (by design)
Offline-first; the phone is the backend. "Sync" writes JSON to `filesDir/classhub-sync-outbox.json`. Accounts are local (PBKDF2 in SharedPreferences). The `SyncDestination` interface and `change_log` outbox are the seams for a future server.

## Save-a-class flow
`AddClassScreen` → `ClassViewModel.save()` → `ClassRepository.save()` (validate) → `ClassDao.commit()` (insert/update + outbox, atomic) → Room invalidates Flow → `StateFlow` → Compose redraws → `ReminderScheduler` sets the alarm.

## Build & ship
```powershell
.\gradlew.bat assembleDebug      # app/build/outputs/apk/debug/app-debug.apk
.\gradlew.bat assembleRelease    # signed with classhub-release.jks (secrets in keystore.properties)
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

## Top risks
1. **Reminders don't survive reboot or reschedule after firing** — `RECEIVE_BOOT_COMPLETED` declared but no boot receiver; only one occurrence queued.
2. **No real backend** — data is device-bound; uninstall = data loss unless exported.
3. **Local `Long` ids** — not globally unique, blocks multi-device sync until UUIDs are added.
4. **Import is destructive** and excludes classes.
5. **Timer stops** when the screen/process dies; session count is in-memory.
6. **Unencrypted prefs** hold password hashes/salts.

## Where to look
- Entry: `MainActivity.kt`, `ClassHubApp.kt`, `AppContainer.kt`
- Routes: `navigation/NavGraph.kt`
- Schema: `data/ClassDatabase.kt`, `ClassEntity.kt`, `StudentEntities.kt`
- Queries/transactions: `data/ClassDao.kt`, `StudentDao.kt`
- Logic: `data/*Repository.kt`, `viewmodel/*.kt`
- Reminders: `reminders/ReminderScheduler.kt`, `ReminderReceiver.kt`
- Screens: `ui/**` (Home, Schedule, Tasks, Calendar, Progress, Timer, Profile, Auth, …)

## Next steps
Phase 1: boot receiver + reschedule, persist timer, add tests. Phase 2: non-destructive import, encrypted prefs, `exportSchema`. Phase 3: UUID/updatedAt migration + Ktor/Postgres `/sync`. See `ClassHub_Full_Review.md` §7 and §12.
