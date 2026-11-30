package com.uep.classhub.ui.addclass

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.uep.classhub.data.ClassEntity
import com.uep.classhub.data.PhotoStore
import com.uep.classhub.navigation.ClassHubBottomBar
import com.uep.classhub.navigation.Screen
import com.uep.classhub.ui.common.BackTopAppBar
import com.uep.classhub.ui.common.ProfessorAvatar
import com.uep.classhub.ui.common.backOrHome
import com.uep.classhub.viewmodel.ClassViewModel

@Composable
fun AddClassScreen(navController: NavHostController, editId: Long? = null) {
    val vm: ClassViewModel = viewModel(factory = ClassViewModel.Factory)
    val ctx = LocalContext.current
    val classes by vm.allClasses.collectAsState()
    val existing = editId?.let { id -> classes.firstOrNull { it.id == id } }

    var subject by remember { mutableStateOf("") }
    var instructor by remember { mutableStateOf("") }
    var room by remember { mutableStateOf("") }
    var photoPath by remember { mutableStateOf("") }
    var day by remember { mutableIntStateOf(1) }
    var start by remember { mutableStateOf("10:00") }
    var end by remember { mutableStateOf("12:00") }
    var reminder by remember { mutableIntStateOf(15) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(existing?.id) {
        existing?.let {
            subject = it.subject
            instructor = it.instructor
            room = it.room
            photoPath = it.professorPhotoPath
            day = it.dayOfWeek
            start = it.startTime
            end = it.endTime
            reminder = it.reminderMinutes
        }
    }

    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            PhotoStore.save(ctx, uri)?.let { path ->
                if (photoPath.isNotBlank() && path != photoPath) PhotoStore.delete(photoPath)
                photoPath = path
            }
        }
    }

    val days = listOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")
    val intervals = listOf(0 to "Off", 5 to "5m", 10 to "10m", 15 to "15m", 30 to "30m", 60 to "1h")

    Scaffold(
        topBar = {
            BackTopAppBar(
                title = if (editId == null) "Add Class" else "Edit Class",
                onBack = { navController.backOrHome() }
            )
        },
        bottomBar = {
            if (editId == null) ClassHubBottomBar(navController)
        }
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SectionCard(
                title = "Professor photo",
                subtitle = "Add a picture so the class is easier to recognize."
            ) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    ProfessorAvatar(photoPath, instructor, size = 64.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        FilledTonalButton(onClick = { pickPhoto.launch("image/*") }) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (photoPath.isBlank()) "Choose photo" else "Change photo")
                        }
                        if (photoPath.isNotBlank()) {
                            TextButton(onClick = {
                                PhotoStore.delete(photoPath)
                                photoPath = ""
                            }) {
                                Text("Remove")
                            }
                        }
                    }
                }
            }

            SectionCard(title = "Class details") {
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it; error = null },
                    label = { Text("Subject / Course") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = instructor,
                    onValueChange = { instructor = it },
                    label = { Text("Professor / Instructor") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("Room / Location") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }

            SectionCard(title = "Schedule") {
                Text("Day", style = MaterialTheme.typography.labelLarge)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    days.forEach { (value, label) ->
                        FilterChip(
                            selected = day == value,
                            onClick = { day = value },
                            label = { Text(label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = start,
                        onValueChange = { start = it },
                        label = { Text("Start (HH:MM)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = end,
                        onValueChange = { end = it },
                        label = { Text("End (HH:MM)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
            }

            SectionCard(title = "Reminder") {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    intervals.forEach { (min, label) ->
                        FilterChip(
                            selected = reminder == min,
                            onClick = { reminder = min },
                            label = { Text(label) }
                        )
                    }
                }
            }

            Button(
                onClick = {
                    if (subject.isBlank()) {
                        error = "Please enter a subject before saving."
                        return@Button
                    }
                    val item = ClassEntity(
                        id = editId ?: 0L,
                        subject = subject.trim(),
                        instructor = instructor.trim(),
                        room = room.trim(),
                        dayOfWeek = day,
                        startTime = start,
                        endTime = end,
                        reminderMinutes = reminder,
                        professorPhotoPath = photoPath
                    )
                    vm.save(item, ctx) { savedId ->
                        if (editId == null) {
                            navController.navigate(Screen.Details.create(savedId)) {
                                popUpTo(Screen.AddClass.route) { inclusive = true }
                            }
                        } else {
                            navController.popBackStack()
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(if (editId == null) "Save Class" else "Save Changes")
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            content()
        }
    }
}
