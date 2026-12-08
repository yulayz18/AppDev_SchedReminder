package com.uep.classhub.ui.addclass

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.uep.classhub.data.ClassEntity
import com.uep.classhub.data.PhotoStore
import com.uep.classhub.data.ScheduleConflict
import com.uep.classhub.data.ScheduleConflictDetector
import com.uep.classhub.navigation.ClassHubBottomBar
import com.uep.classhub.navigation.Screen
import com.uep.classhub.ui.common.BackTopAppBar
import com.uep.classhub.ui.common.ProfessorAvatar
import com.uep.classhub.ui.common.SubjectColors
import com.uep.classhub.ui.common.backOrHome
import com.uep.classhub.viewmodel.ClassViewModel
import com.uep.classhub.viewmodel.StudentViewModel
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun AddClassScreen(navController: NavHostController, editId: Long? = null) {
    val vm: ClassViewModel = viewModel(factory = ClassViewModel.Factory)
    val studentVm: StudentViewModel = viewModel(factory = StudentViewModel.Factory)
    val ctx = LocalContext.current
    val classes by vm.allClasses.collectAsState()
    val tasks by studentVm.tasks.collectAsState()
    val events by studentVm.events.collectAsState()
    val existing = editId?.let { id -> classes.firstOrNull { it.id == id } }

    var subject by remember { mutableStateOf("") }
    var instructor by remember { mutableStateOf("") }
    var room by remember { mutableStateOf("") }
    var photoPath by remember { mutableStateOf("") }
    // Each selected day keeps its own start/end, so two classes a week can meet at
    // different times. Every day is saved as a separate weekly class entry.
    val selectedDays = remember { mutableStateListOf(1) }
    val dayTimes = remember {
        mutableStateMapOf<Int, Pair<String, String>>().apply { put(1, "10:00" to "12:00") }
    }
    var reminder by remember { mutableIntStateOf(15) }
    var customReminder by remember { mutableStateOf(false) }
    var customMinutesText by remember { mutableStateOf("45") }
    var color by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingItems by remember { mutableStateOf<List<ClassEntity>>(emptyList()) }
    var pendingConflicts by remember { mutableStateOf<List<ScheduleConflict>>(emptyList()) }

    val weekDays = listOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")
    val intervals = listOf(0 to "Off", 5 to "5m", 10 to "10m", 15 to "15m", 30 to "30m", 60 to "1h")

    LaunchedEffect(existing?.id) {
        existing?.let {
            subject = it.subject
            instructor = it.instructor
            room = it.room
            photoPath = it.professorPhotoPath
            selectedDays.clear()
            selectedDays.add(it.dayOfWeek)
            dayTimes.clear()
            dayTimes[it.dayOfWeek] = it.startTime to it.endTime
            reminder = it.reminderMinutes
            customReminder = intervals.none { (min, _) -> min == it.reminderMinutes }
            customMinutesText = it.reminderMinutes.toString()
            color = it.color
        }
    }

    val autoColor = remember(subject, classes, editId, color) {
        SubjectColors.resolveForSave(subject, classes, editId, color)
    }

    fun saveNow(items: List<ClassEntity>) {
        vm.saveMany(items, ctx) { savedIds ->
            if (editId == null) {
                savedIds.firstOrNull()?.let { id ->
                    navController.navigate(Screen.Details.create(id)) {
                        popUpTo(Screen.AddClass.route) { inclusive = true }
                    }
                }
            } else {
                navController.popBackStack()
            }
        }
    }

    fun toggleDay(value: Int) {
        if (selectedDays.contains(value)) {
            // The class being edited keeps its original day so its row is not deleted.
            if (editId != null && value == existing?.dayOfWeek) return
            selectedDays.remove(value)
            dayTimes.remove(value)
        } else {
            val template = dayTimes.values.firstOrNull() ?: ("10:00" to "12:00")
            selectedDays.add(value)
            dayTimes[value] = template
        }
        error = null
    }

    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            PhotoStore.save(ctx, uri)?.let { path ->
                if (photoPath.isNotBlank() && path != photoPath) PhotoStore.delete(photoPath)
                photoPath = path
            }
        }
    }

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
                    onValueChange = {
                        // Moving an existing class to a different subject frees its color
                        // so the new subject gets its own automatic color.
                        if (existing != null && !it.equals(existing?.subject, ignoreCase = true)) {
                            color = 0
                        }
                        subject = it
                        error = null
                    },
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

            SectionCard(
                title = "Subject color",
                subtitle = "Every subject gets its own color so your week is easy to scan."
            ) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = color == 0,
                        onClick = { color = 0 },
                        label = { Text("Auto") }
                    )
                    SubjectColors.palette.forEach { swatch ->
                        val swatchArgb = swatch.toArgb()
                        Box(
                            Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(
                                    width = if (color == swatchArgb) 3.dp else 1.dp,
                                    color = if (color == swatchArgb) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                                .clickable { color = swatchArgb }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(Color(autoColor))
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (color == 0) "Automatic color for \"$subject\""
                        else "Custom color selected",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SectionCard(
                title = "Schedule",
                subtitle = "Pick one or more days. Each selected day can have its own time."
            ) {
                Text("Days", style = MaterialTheme.typography.labelLarge)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    weekDays.forEach { (value, label) ->
                        FilterChip(
                            selected = selectedDays.contains(value),
                            onClick = { toggleDay(value) },
                            label = { Text(label) }
                        )
                    }
                }

                val orderedDays = selectedDays.sorted()
                if (orderedDays.isEmpty()) {
                    Text(
                        "Pick at least one day for this class.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                orderedDays.forEach { dayValue ->
                    val times = dayTimes[dayValue] ?: ("10:00" to "12:00")
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                fullDayName(dayValue),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.weight(1f))
                            if (editId == null || dayValue != existing?.dayOfWeek) {
                                TextButton(onClick = { toggleDay(dayValue) }) { Text("Remove") }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                value = times.first,
                                onValueChange = { dayTimes[dayValue] = it to times.second },
                                label = { Text("Start (HH:MM)") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = times.second,
                                onValueChange = { dayTimes[dayValue] = times.first to it },
                                label = { Text("End (HH:MM)") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                        }
                    }
                }
            }

            SectionCard(
                title = "Reminder",
                subtitle = "Pick a preset, or choose Custom to type your own number of minutes before class."
            ) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    intervals.forEach { (min, label) ->
                        FilterChip(
                            selected = !customReminder && reminder == min,
                            onClick = {
                                customReminder = false
                                reminder = min
                                error = null
                            },
                            label = { Text(label) }
                        )
                    }
                    FilterChip(
                        selected = customReminder,
                        onClick = {
                            customReminder = true
                            error = null
                        },
                        label = { Text("Custom") }
                    )
                }
                if (customReminder) {
                    OutlinedTextField(
                        value = customMinutesText,
                        onValueChange = { customMinutesText = it.filter { ch -> ch.isDigit() }.take(5) },
                        label = { Text("Minutes before class") },
                        supportingText = { Text("For example 45 means 45 minutes before class starts.") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                val effectiveReminder = if (customReminder) customMinutesText.toIntOrNull() ?: 0 else reminder
                Text(
                    reminderHint(selectedDays.sorted(), dayTimes, effectiveReminder),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = {
                    if (subject.isBlank()) {
                        error = "Please enter a subject before saving."
                        return@Button
                    }
                    val orderedDays = selectedDays.sorted()
                    if (orderedDays.isEmpty()) {
                        error = "Pick at least one day for this class."
                        return@Button
                    }
                    val effectiveReminder =
                        if (customReminder) customMinutesText.trim().toIntOrNull() else reminder
                    if (effectiveReminder == null || (customReminder && effectiveReminder <= 0)) {
                        error = "Enter how many minutes before class to be reminded (for example 45)."
                        return@Button
                    }
                    val formatter = DateTimeFormatter.ofPattern("HH:mm")
                    val parsedDays = mutableListOf<Triple<Int, LocalTime, LocalTime>>()
                    for (dayValue in orderedDays) {
                        val times = dayTimes[dayValue] ?: ("10:00" to "12:00")
                        val parsedStart = runCatching { LocalTime.parse(times.first.trim()) }.getOrNull()
                        val parsedEnd = runCatching { LocalTime.parse(times.second.trim()) }.getOrNull()
                        if (parsedStart == null || parsedEnd == null) {
                            error = "Use 24-hour times like 09:30."
                            return@Button
                        }
                        if (!parsedEnd.isAfter(parsedStart)) {
                            error = "End time must be after the start time."
                            return@Button
                        }
                        parsedDays += Triple(dayValue, parsedStart, parsedEnd)
                    }
                    val items = parsedDays.map { (dayValue, parsedStart, parsedEnd) ->
                        ClassEntity(
                            id = if (editId != null && dayValue == existing?.dayOfWeek) editId else 0L,
                            subject = subject.trim(),
                            instructor = instructor.trim(),
                            room = room.trim(),
                            dayOfWeek = dayValue,
                            startTime = parsedStart.format(formatter),
                            endTime = parsedEnd.format(formatter),
                            reminderMinutes = effectiveReminder,
                            professorPhotoPath = photoPath,
                            color = autoColor
                        )
                    }
                    error = null
                    val conflicts = items
                        .flatMap { candidate ->
                            ScheduleConflictDetector.findConflicts(
                                candidate = candidate,
                                existingClasses = classes,
                                events = events,
                                tasks = tasks
                            )
                        }
                        .distinctBy { it.detail }
                    if (conflicts.isNotEmpty()) {
                        pendingConflicts = conflicts
                        pendingItems = items
                    } else {
                        saveNow(items)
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

    if (pendingItems.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = {
                pendingItems = emptyList()
                pendingConflicts = emptyList()
            },
            title = { Text("Schedule conflict detected") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("This class overlaps with something already on your timetable:")
                    pendingConflicts.forEach { conflict ->
                        Text("• ${conflict.detail}", style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        "You can go back and change the time, or save it anyway.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val items = pendingItems
                    pendingItems = emptyList()
                    pendingConflicts = emptyList()
                    saveNow(items)
                }) {
                    Text("Save anyway", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingItems = emptyList()
                    pendingConflicts = emptyList()
                }) {
                    Text("Go back")
                }
            }
        )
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

private fun fullDayName(day: Int): String = when (day) {
    1 -> "Monday"
    2 -> "Tuesday"
    3 -> "Wednesday"
    4 -> "Thursday"
    5 -> "Friday"
    6 -> "Saturday"
    7 -> "Sunday"
    else -> "Day $day"
}

private fun shortDayName(day: Int): String = when (day) {
    1 -> "Mon"
    2 -> "Tue"
    3 -> "Wed"
    4 -> "Thu"
    5 -> "Fri"
    6 -> "Sat"
    7 -> "Sun"
    else -> "Day $day"
}

/**
 * Human-readable summary of when the reminder will fire, so a custom number of
 * minutes is easy to understand ("Reminds you at 09:15 (Mon)").
 */
private fun reminderHint(
    days: List<Int>,
    times: Map<Int, Pair<String, String>>,
    minutes: Int
): String {
    if (minutes <= 0) return "Reminders are off for this class."
    val formatter = DateTimeFormatter.ofPattern("HH:mm")
    val parts = days.mapNotNull { day ->
        val start = times[day]?.first?.trim()
            ?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
            ?: return@mapNotNull null
        "${shortDayName(day)} ${start.minusMinutes(minutes.toLong()).format(formatter)}"
    }
    return if (parts.isEmpty()) {
        "We'll remind you $minutes minutes before class."
    } else {
        "Reminds you at ${parts.joinToString(", ")} ($minutes min before class)."
    }
}
