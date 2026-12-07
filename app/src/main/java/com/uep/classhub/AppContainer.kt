package com.uep.classhub

import android.content.Context
import com.uep.classhub.data.AuthRepository
import com.uep.classhub.data.BackupRepository
import com.uep.classhub.data.ClassDatabase
import com.uep.classhub.data.ClassRepository
import com.uep.classhub.data.LocalFileSyncDestination
import com.uep.classhub.data.PhotoStore
import com.uep.classhub.data.SettingsPreferences
import com.uep.classhub.data.SoundStore
import com.uep.classhub.data.StudentRepository
import com.uep.classhub.data.SyncRepository
import com.uep.classhub.data.UserPreferences
import com.uep.classhub.data.accountStorageKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/**
 * Manual DI container scoped to the currently signed-in account.
 * Each account gets its own Room database and private file directory so data
 * never leaks between accounts. A new account starts with empty data.
 */
class AppContainer private constructor(context: Context, val userKey: String) {

    private val appContext = context.applicationContext
    val userFilesDir: File by lazy {
        File(appContext.filesDir, "users/$userKey").also { it.mkdirs() }
    }

    private val database by lazy { ClassDatabase.get(appContext, userKey) }
    private val studentDao by lazy { database.studentDao() }

    val settingsPreferences by lazy { SettingsPreferences(appContext) }
    val authRepository by lazy { AuthRepository(appContext) }
    val classRepository by lazy { ClassRepository(database.classDao()) }
    val studentRepository by lazy { StudentRepository(studentDao) }
    val syncRepository by lazy {
        SyncRepository(studentDao, studentRepository, LocalFileSyncDestination(userFilesDir))
    }
    val backupRepository by lazy {
        BackupRepository(appContext, studentRepository, syncRepository)
    }

    companion object {
        @Volatile
        private var INSTANCE: AppContainer? = null

        fun get(context: Context): AppContainer {
            val appContext = context.applicationContext
            val key = currentUserKey(appContext)
            synchronized(this) {
                val existing = INSTANCE
                if (existing != null && existing.userKey == key) return existing
                // Close previous DB when switching accounts.
                existing?.let { /* old instance will be GC'd; DB closed by ClassDatabase swap */ }
                return AppContainer(appContext, key).also { INSTANCE = it }
            }
        }

        /** Force next get() to rebuild for the (now-current) user. */
        fun invalidate(context: Context) {
            val appContext = context.applicationContext
            synchronized(this) { INSTANCE = null }
            // Notifies the UI so it can drop every ViewModel/state of the previous account.
            accountKeyState.value = currentUserKey(appContext)
        }

        /**
         * Observable storage key of the signed-in account ("guest" when logged out).
         * MainActivity keys the whole navigation graph on this value, so switching
         * accounts rebuilds the UI and never leaks the previous account's data.
         */
        private val accountKeyState = MutableStateFlow<String?>(null)
        val accountKey: StateFlow<String?> get() = accountKeyState

        /** Seeds the account key once per process (called from Application.onCreate). */
        fun seedAccountKey(context: Context) {
            if (accountKeyState.value == null) {
                accountKeyState.value = currentUserKey(context.applicationContext)
            }
        }

        fun currentUserKey(context: Context): String {
            val email = UserPreferences(context.applicationContext).currentUser()?.email
            return if (email.isNullOrBlank()) "guest" else accountStorageKey(email)
        }

        fun userFilesDir(context: Context): File {
            val appContext = context.applicationContext
            val dir = File(appContext.filesDir, "users/${currentUserKey(appContext)}")
            dir.mkdirs()
            return dir
        }
    }
}
