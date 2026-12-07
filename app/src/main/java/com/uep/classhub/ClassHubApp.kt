package com.uep.classhub

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class ClassHubApp : Application() {

    override fun onCreate() {
        super.onCreate()
        instance = this
        AppContainer.seedAccountKey(this)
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
