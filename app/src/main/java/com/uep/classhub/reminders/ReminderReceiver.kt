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

        val settings = SettingsPreferences(context)
        // The master switch may have been turned off after this alarm was queued.
        if (!settings.notificationsEnabled.value) return

        val soundPath = settings.customSoundPath.value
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
