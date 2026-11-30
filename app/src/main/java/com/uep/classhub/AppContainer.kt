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
