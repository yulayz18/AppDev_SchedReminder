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
