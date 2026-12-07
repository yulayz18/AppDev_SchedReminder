package com.uep.classhub.ui.notifications

import android.media.MediaPlayer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.uep.classhub.AppContainer
import com.uep.classhub.data.SoundStore
import com.uep.classhub.navigation.ClassHubBottomBar
import com.uep.classhub.ui.common.BackTopAppBar
import com.uep.classhub.ui.common.NotificationSwitch
import com.uep.classhub.ui.common.backOrHome
import com.uep.classhub.viewmodel.ClassViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun NotificationsScreen(navController: NavHostController) {
    val ctx = LocalContext.current
    val settings = remember { AppContainer.get(ctx.applicationContext).settingsPreferences }
    val soundPath by settings.customSoundPath.collectAsState()
    val classVm: ClassViewModel = viewModel(factory = ClassViewModel.Factory)
    val classes by classVm.allClasses.collectAsState()
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var previewPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPreviewing by remember { mutableStateOf(false) }

    fun stopPreview() {
        runCatching {
            previewPlayer?.stop()
            previewPlayer?.release()
        }
        previewPlayer = null
        isPreviewing = false
    }

    DisposableEffect(Unit) {
        onDispose { stopPreview() }
    }

    val pickSound = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            val path = SoundStore.save(ctx, uri)
            withContext(Dispatchers.Main) {
                if (path == null) {
                    error = "Could not read that sound. Try another audio file."
                } else {
                    stopPreview()
                    val old = settings.customSoundPath.value
                    settings.setCustomSoundPath(path)
                    SoundStore.delete(old)
                    error = null
                }
            }
        }
    }

    Scaffold(
        topBar = {
            BackTopAppBar(
                title = "Notifications",
                onBack = { navController.backOrHome() }
            )
        },
        bottomBar = { ClassHubBottomBar(navController) }
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Stay on top of your day", style = MaterialTheme.typography.headlineSmall)

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NotificationSwitch(classes = classes)
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Reminder sound", style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (soundPath.isBlank()) "Default notification sound" else File(soundPath).name,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        "Pick an audio file from your device. Class reminders will use it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { pickSound.launch("audio/*") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (soundPath.isBlank()) "Choose sound" else "Change sound")
                        }
                        if (soundPath.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    stopPreview()
                                    val old = soundPath
                                    settings.setCustomSoundPath("")
                                    SoundStore.delete(old)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Use default")
                            }
                        }
                    }
                    if (soundPath.isNotBlank()) {
                        Button(
                            onClick = {
                                if (isPreviewing) {
                                    stopPreview()
                                } else {
                                    runCatching {
                                        stopPreview()
                                        val player = MediaPlayer.create(ctx, Uri.fromFile(File(soundPath)))
                                        if (player == null) {
                                            error = "Could not play this sound."
                                        } else {
                                            previewPlayer = player
                                            isPreviewing = true
                                            player.setOnCompletionListener {
                                                runCatching { it.release() }
                                                if (previewPlayer === it) {
                                                    previewPlayer = null
                                                    isPreviewing = false
                                                }
                                            }
                                            player.start()
                                        }
                                    }.onFailure {
                                        error = "Could not play this sound."
                                        stopPreview()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text(if (isPreviewing) "Stop preview" else "Preview sound")
                        }
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("🔔", modifier = Modifier.size(56.dp), style = MaterialTheme.typography.displaySmall)
                    Text("All caught up!", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Upcoming class reminders will appear here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
