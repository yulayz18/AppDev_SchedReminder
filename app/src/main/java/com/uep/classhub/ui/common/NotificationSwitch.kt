package com.uep.classhub.ui.common

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.core.content.ContextCompat
import com.uep.classhub.AppContainer
import com.uep.classhub.data.ClassEntity
import com.uep.classhub.reminders.ReminderScheduler

/**
 * Master switch for class reminders. Turning it off cancels every pending
 * alarm; turning it back on reschedules all classes.
 */
@Composable
fun NotificationSwitch(
    classes: List<ClassEntity>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings = remember { AppContainer.get(context.applicationContext).settingsPreferences }
    val enabled by settings.notificationsEnabled.collectAsState()
    var permissionDenied by remember { mutableStateOf(false) }

    fun apply(value: Boolean) {
        settings.setNotificationsEnabled(value)
        permissionDenied = false
        ReminderScheduler.rescheduleAll(context, classes)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            apply(true)
        } else {
            permissionDenied = true
        }
    }

    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (enabled) Icons.Default.NotificationsActive
            else Icons.Default.NotificationsOff,
            contentDescription = null,
            tint = if (enabled) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Class reminders", style = MaterialTheme.typography.titleMedium)
            Text(
                if (enabled) "On — you'll be notified before each class."
                else "Off — all class reminders are paused.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (permissionDenied) {
                Text(
                    "Notification permission is blocked. Allow it in system settings to receive reminders.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = enabled,
            onCheckedChange = { value ->
                val needsPermission = value &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                if (needsPermission) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    apply(value)
                }
            }
        )
    }
}
