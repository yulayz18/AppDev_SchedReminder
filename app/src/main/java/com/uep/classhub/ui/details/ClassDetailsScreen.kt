package com.uep.classhub.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.uep.classhub.navigation.Screen
import com.uep.classhub.ui.common.BackTopAppBar
import com.uep.classhub.ui.common.ProfessorAvatar
import com.uep.classhub.ui.common.SubjectColors
import com.uep.classhub.ui.common.backOrHome
import com.uep.classhub.viewmodel.ClassViewModel

@Composable
fun ClassDetailsScreen(navController: NavHostController, id: Long) {
    val vm: ClassViewModel = viewModel(factory = ClassViewModel.Factory)
    val ctx = LocalContext.current
    val classes by vm.allClasses.collectAsState()
    val item = classes.firstOrNull { it.id == id } ?: return
    val classColor = SubjectColors.colorForClass(item)

    Scaffold(
        topBar = {
            BackTopAppBar(
                title = item.subject,
                onBack = { navController.backOrHome() }
            )
        }
    ) { pad ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                lerp(classColor, Color.Black, 0.35f),
                                MaterialTheme.colorScheme.primary
                            )
                        ),
                        MaterialTheme.shapes.extraLarge
                    )
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(96.dp).background(Color.White.copy(alpha = 0.15f), CircleShape)) {
                        ProfessorAvatar(
                            photoPath = item.professorPhotoPath,
                            name = item.instructor,
                            modifier = Modifier.padding(8.dp).fillMaxWidth(),
                            size = 80.dp
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        item.subject,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                    if (item.instructor.isNotBlank()) {
                        Text(item.instructor, color = Color.White.copy(alpha = 0.85f))
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = {}, enabled = false, label = { Text(dayName(item.dayOfWeek)) })
                AssistChip(onClick = {}, enabled = false, label = { Text("${item.startTime} – ${item.endTime}") })
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DetailRow("Room", item.room)
                    DetailRow("Instructor", item.instructor)
                    DetailRow("Reminder", if (item.reminderMinutes == 0) "Off" else "${item.reminderMinutes} minutes before")
                }
            }

            FilledTonalButton(
                onClick = { navController.navigate(Screen.EditClass.create(item.id)) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(Icons.Default.Edit, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text("Edit Class")
            }

            OutlinedButton(
                onClick = { vm.delete(item, ctx); navController.popBackStack() },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Delete Class")
            }

            Text(
                "Tip: you can change the professor photo from Edit Class.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(value.ifBlank { "Not set" }, style = MaterialTheme.typography.bodyLarge)
    }
}

private fun dayName(day: Int): String = when (day) {
    1 -> "Monday"
    2 -> "Tuesday"
    3 -> "Wednesday"
    4 -> "Thursday"
    5 -> "Friday"
    6 -> "Saturday"
    7 -> "Sunday"
    else -> "Unknown"
}
