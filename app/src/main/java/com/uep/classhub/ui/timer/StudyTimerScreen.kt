package com.uep.classhub.ui.timer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.uep.classhub.ui.common.BackTopAppBar
import com.uep.classhub.ui.common.StatTile
import com.uep.classhub.ui.common.backOrHome
import com.uep.classhub.viewmodel.TimerMode
import com.uep.classhub.viewmodel.TimerViewModel
import kotlinx.coroutines.delay

@Composable
fun StudyTimerScreen(navController: NavHostController) {
    val vm: TimerViewModel = viewModel(factory = TimerViewModel.Factory)
    val state by vm.state.collectAsState()

    LaunchedEffect(state.isRunning) {
        while (state.isRunning) {
            delay(1000)
            vm.tick()
        }
    }

    val minutes = state.secondsLeft / 60
    val seconds = state.secondsLeft % 60
    val progress = state.secondsLeft.toFloat() / (state.mode.minutes * 60).toFloat()

    Scaffold(
        topBar = {
            BackTopAppBar(
                title = "Study Timer",
                onBack = { navController.backOrHome() }
            )
        }
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimerMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.mode == mode,
                        onClick = { vm.selectMode(mode) },
                        label = { Text(mode.label) }
                    )
                }
            }

            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.size(240.dp),
                    strokeWidth = 14.dp
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "%02d:%02d".format(minutes, seconds),
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        state.mode.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { vm.toggle() }) {
                    Text(if (state.isRunning) "Pause" else "Start")
                }
                OutlinedButton(onClick = { vm.reset() }) {
                    Text("Reset")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(
                    value = "${state.focusSessions}",
                    label = "Focus sessions",
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    value = "${state.focusSessions * TimerMode.FOCUS.minutes / 60}h",
                    label = "Focus time logged",
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                "A completed 25-minute focus session is saved to your study analytics automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}
