package com.uep.classhub.ui.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.uep.classhub.data.ClassEntity
import com.uep.classhub.data.EventEntity
import com.uep.classhub.data.NoteEntity
import com.uep.classhub.data.ScheduleConflictDetector
import com.uep.classhub.data.TaskEntity
import com.uep.classhub.navigation.ClassHubBottomBar
import com.uep.classhub.navigation.Screen
import com.uep.classhub.ui.common.ScreenTopAppBar
import com.uep.classhub.ui.common.EmptyState
import com.uep.classhub.ui.common.SectionCard
import com.uep.classhub.ui.common.StatTile
import com.uep.classhub.ui.common.SubjectColors
import com.uep.classhub.viewmodel.ClassViewModel
import com.uep.classhub.viewmodel.StudentViewModel
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private val tabLabels = listOf("Tasks", "Exams & Events", "Notes")
private val priorityLabels = listOf("Low", "Medium", "High")
val eventTypes = listOf("Exam", "Holiday", "Event", "Deadline")

@Composable
fun TasksScreen(navController: NavHostController) {
    val vm: StudentViewModel = viewModel(factory = StudentViewModel.Factory)
    val classVm: ClassViewModel = viewModel(factory = ClassViewModel.Factory)
    val tasks by vm.tasks.collectAsState()
    val events by vm.events.collectAsState()
    val notes by vm.notes.collectAsState()
    val classes by classVm.allClasses.collectAsState()

    var tab by remember { mutableIntStateOf(0) }
    var taskDialog by remember { mutableStateOf<TaskEntity?>(null) }
    var showTaskDialog by remember { mutableStateOf(false) }
    var eventDialog by remember { mutableStateOf<EventEntity?>(null) }
    var showEventDialog by remember { mutableStateOf(false) }
    var noteDialog by remember { mutableStateOf<NoteEntity?>(null) }
    var showNoteDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            ScreenTopAppBar(
                title = "Tasks",
                actions = {
                    IconButton(onClick = { navController.navigate(Screen.Calendar.route) }) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "Calendar"
                        )
                    }
                }
            )
        },
        bottomBar = { ClassHubBottomBar(navController) },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                when (tab) {
                    0 -> { taskDialog = null; showTaskDialog = true }
                    1 -> { eventDialog = null; showEventDialog = true }
                    else -> { noteDialog = null; showNoteDialog = true }
                }
            }) {
                Icon(Icons.Default.Add, contentDescription = "Add")
            }
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tabLabels.forEachIndexed { index, label ->
                    FilterChip(
                        selected = tab == index,
                        onClick = { tab = index },
                        label = { Text(label) }
                    )
                }
            }

            LazyColumn(
                Modifier.fillMaxSize().padding(top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (tab) {
                    0 -> {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                StatTile(
                                    value = "${tasks.count { it.isDone }}",
                                    label = "Completed",
                                    modifier = Modifier.weight(1f)
                                )
                                StatTile(
                                    value = "${tasks.count { !it.isDone }}",
                                    label = "Pending",
                                    modifier = Modifier.weight(1f)
                                )
                                StatTile(
                                    value = "${vm.upcomingDeadlines().size}",
                                    label = "Upcoming",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        if (tasks.isEmpty()) {
                            item {
                                EmptyState("✅", "No tasks yet", "Add an assignment or deadline to get started.")
                            }
                        }
                        items(tasks, key = { it.id }) { task ->
                            ElevatedCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                onClick = { taskDialog = task; showTaskDialog = true }
                            ) {
                                ListItem(
                                    leadingContent = {
                                        Checkbox(
                                            checked = task.isDone,
                                            onCheckedChange = { vm.toggleTask(task) }
                                        )
                                    },
                                    headlineContent = {
                                        Text(
                                            task.title,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    },
                                    supportingContent = {
                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (task.subject.isNotBlank()) {
                                                    Box(
                                                        Modifier
                                                            .size(9.dp)
                                                            .background(
                                                                SubjectColors.colorForSubject(task.subject),
                                                                CircleShape
                                                            )
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                }
                                                Text(
                                                    "Due ${vm.prettyDate(task.dueDate)}${if (task.time.isNotBlank()) " · ${task.time}" else ""}" +
                                                        if (task.subject.isNotBlank()) " · ${task.subject}" else ""
                                                )
                                            }
                                            Text(
                                                priorityLabels.getOrElse(task.priority) { "Medium" },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    },
                                    trailingContent = {
                                        IconButton(onClick = { vm.deleteTask(task) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete task")
                                        }
                                    }
                                )
                            }
                        }
                    }
                    1 -> {
                        item {
                            SectionCard("Upcoming exams", subtitle = "Countdown to your next examination") {
                                val exams = vm.upcomingExams()
                                if (exams.isEmpty()) {
                                    Text(
                                        "No exams scheduled. Add one with the + button.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    exams.forEach { exam ->
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column {
                                                Text(exam.title, style = MaterialTheme.typography.bodyLarge)
                                                Text(
                                                    vm.prettyDate(exam.date),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(countdownLabel(exam.date), style = MaterialTheme.typography.titleMedium)
                                        }
                                    }
                                }
                            }
                        }
                        if (events.isEmpty()) {
                            item {
                                EmptyState("🎓", "No events yet", "Add exams, holidays and school events.")
                            }
                        }
                        items(events, key = { it.id }) { event ->
                            ElevatedCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                onClick = { eventDialog = event; showEventDialog = true }
                            ) {
                                ListItem(
                                    leadingContent = { Text(if (event.important) "⭐" else "•") },
                                    headlineContent = { Text(event.title) },
                                    supportingContent = {
                                        Text("${event.type} · ${vm.prettyDate(event.date)}")
                                    },
                                    trailingContent = {
                                        IconButton(onClick = { vm.deleteEvent(event) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete event")
                                        }
                                    }
                                )
                            }
                        }
                    }
                    else -> {
                        if (notes.isEmpty()) {
                            item {
                                EmptyState("📝", "No notes yet", "Save notes for each subject.")
                            }
                        }
                        notes.groupBy { it.subject.ifBlank { "General" } }.forEach { (subject, subjectNotes) ->
                            item {
                                SectionCard(subject, subtitle = "${subjectNotes.size} note${if (subjectNotes.size == 1) "" else "s"}") {
                                    subjectNotes.forEach { note ->
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(note.title, style = MaterialTheme.typography.bodyLarge)
                                                Text(
                                                    note.body.take(80) + if (note.body.length > 80) "…" else "",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Row {
                                                TextButton(onClick = { noteDialog = note; showNoteDialog = true }) {
                                                    Text("Edit")
                                                }
                                                IconButton(onClick = { vm.deleteNote(note) }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete note")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item { androidx.compose.foundation.layout.Spacer(Modifier.padding(bottom = 72.dp)) }
            }
        }
    }

    if (showTaskDialog) {
        TaskDialog(
            initial = taskDialog,
            classes = classes,
            onDismiss = { showTaskDialog = false },
            onSave = { task ->
                vm.saveTask(task)
                showTaskDialog = false
            }
        )
    }
    if (showEventDialog) {
        EventDialog(
            initial = eventDialog,
            classes = classes,
            onDismiss = { showEventDialog = false },
            onSave = { event -> vm.saveEvent(event); showEventDialog = false }
        )
    }
    if (showNoteDialog) {
        NoteDialog(
            initial = noteDialog,
            onDismiss = { showNoteDialog = false },
            onSave = { note -> vm.saveNote(note); showNoteDialog = false }
        )
    }
}

fun countdownLabel(date: String): String = runCatching {
    val days = ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(date))
    when {
        days == 0L -> "Today"
        days == 1L -> "Tomorrow"
        days > 0 -> "in $days days"
        else -> "${-days}d ago"
    }
}.getOrDefault(date)

@Composable
private fun TaskDialog(
    initial: TaskEntity?,
    classes: List<ClassEntity>,
    onDismiss: () -> Unit,
    onSave: (TaskEntity) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var subject by remember { mutableStateOf(initial?.subject ?: "") }
    var dueDate by remember { mutableStateOf(initial?.dueDate ?: StudentViewModel.today()) }
    var time by remember { mutableStateOf(initial?.time ?: "") }
    var priority by remember { mutableIntStateOf(initial?.priority ?: 1) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var error by remember { mutableStateOf("") }
    var conflicts by remember { mutableStateOf(emptyList<String>()) }
    var confirmAnyway by remember { mutableStateOf(false) }

    LaunchedEffect(dueDate, time) {
        conflicts = emptyList()
        confirmAnyway = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New task" else "Edit task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(subject, { subject = it }, label = { Text("Subject (optional)") }, singleLine = true)
                OutlinedTextField(dueDate, { dueDate = it }, label = { Text("Due date (YYYY-MM-DD)") }, singleLine = true)
                OutlinedTextField(time, { time = it }, label = { Text("Time (HH:MM, optional)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    priorityLabels.forEachIndexed { index, label ->
                        FilterChip(
                            selected = priority == index,
                            onClick = { priority = index },
                            label = { Text(label) }
                        )
                    }
                }
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes (optional)") }, minLines = 2)
                ConflictWarning(conflicts)
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (title.isBlank()) {
                    error = "Please enter a title."
                    return@TextButton
                }
                if (runCatching { LocalDate.parse(dueDate) }.isFailure) {
                    error = "Use a date like 2026-12-15."
                    return@TextButton
                }
                if (!confirmAnyway) {
                    val found = ScheduleConflictDetector.findActivityConflicts(
                        date = dueDate.trim(),
                        time = time.trim(),
                        classes = classes
                    )
                    if (found.isNotEmpty()) {
                        conflicts = found
                        confirmAnyway = true
                        error = ""
                        return@TextButton
                    }
                }
                onSave(
                    TaskEntity(
                        id = initial?.id ?: 0,
                        title = title.trim(),
                        subject = subject.trim(),
                        dueDate = dueDate.trim(),
                        time = time.trim(),
                        priority = priority,
                        isDone = initial?.isDone ?: false,
                        notes = notes.trim()
                    )
                )
            }) {
                Text(if (confirmAnyway && conflicts.isNotEmpty()) "Save anyway" else "Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun EventDialog(
    initial: EventEntity?,
    classes: List<ClassEntity>,
    onDismiss: () -> Unit,
    onSave: (EventEntity) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var type by remember { mutableStateOf(initial?.type ?: "Exam") }
    var date by remember { mutableStateOf(initial?.date ?: StudentViewModel.today()) }
    var time by remember { mutableStateOf(initial?.time ?: "") }
    var important by remember { mutableStateOf(initial?.important ?: false) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var error by remember { mutableStateOf("") }
    var conflicts by remember { mutableStateOf(emptyList<String>()) }
    var confirmAnyway by remember { mutableStateOf(false) }

    LaunchedEffect(date, time) {
        conflicts = emptyList()
        confirmAnyway = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New event" else "Edit event") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    eventTypes.forEach { value ->
                        FilterChip(selected = type == value, onClick = { type = value }, label = { Text(value) })
                    }
                }
                OutlinedTextField(date, { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                OutlinedTextField(time, { time = it }, label = { Text("Time (HH:MM, optional)") }, singleLine = true)
                FilterChip(
                    selected = important,
                    onClick = { important = !important },
                    label = { Text("Mark as important") },
                    leadingIcon = { Text("⭐") }
                )
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes (optional)") }, minLines = 2)
                ConflictWarning(conflicts)
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (title.isBlank()) {
                    error = "Please enter a title."
                    return@TextButton
                }
                if (runCatching { LocalDate.parse(date) }.isFailure) {
                    error = "Use a date like 2026-12-15."
                    return@TextButton
                }
                if (!confirmAnyway) {
                    val found = ScheduleConflictDetector.findActivityConflicts(
                        date = date.trim(),
                        time = time.trim(),
                        classes = classes
                    )
                    if (found.isNotEmpty()) {
                        conflicts = found
                        confirmAnyway = true
                        error = ""
                        return@TextButton
                    }
                }
                onSave(
                    EventEntity(
                        id = initial?.id ?: 0,
                        title = title.trim(),
                        type = type,
                        date = date.trim(),
                        time = time.trim(),
                        important = important,
                        notes = notes.trim()
                    )
                )
            }) {
                Text(if (confirmAnyway && conflicts.isNotEmpty()) "Save anyway" else "Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ConflictWarning(conflicts: List<String>) {
    if (conflicts.isEmpty()) return
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(
            Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                "This overlaps a class",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            conflicts.forEach { line ->
                Text(
                    "• $line",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Text(
                "Tap Save anyway to keep it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        }
    }
}

@Composable
private fun NoteDialog(
    initial: NoteEntity?,
    onDismiss: () -> Unit,
    onSave: (NoteEntity) -> Unit
) {
    var subject by remember { mutableStateOf(initial?.subject ?: "") }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var body by remember { mutableStateOf(initial?.body ?: "") }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New note" else "Edit note") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(subject, { subject = it }, label = { Text("Subject") }, singleLine = true)
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(body, { body = it }, label = { Text("Note") }, minLines = 6)
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (title.isBlank()) {
                    error = "Please enter a title."
                } else {
                    onSave(
                        NoteEntity(
                            id = initial?.id ?: 0,
                            subject = subject.trim(),
                            title = title.trim(),
                            body = body.trim(),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
