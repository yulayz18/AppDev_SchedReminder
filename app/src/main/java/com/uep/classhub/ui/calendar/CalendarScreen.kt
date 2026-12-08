package com.uep.classhub.ui.calendar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.uep.classhub.data.EventEntity
import com.uep.classhub.ui.common.BackTopAppBar
import com.uep.classhub.ui.common.SectionCard
import com.uep.classhub.ui.common.backOrHome
import com.uep.classhub.ui.tasks.EventDialog
import com.uep.classhub.ui.tasks.countdownLabel
import com.uep.classhub.viewmodel.ClassViewModel
import com.uep.classhub.viewmodel.StudentViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

private val weekdayHeaders = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

@Composable
fun CalendarScreen(navController: NavHostController) {
    val vm: StudentViewModel = viewModel(factory = StudentViewModel.Factory)
    val classVm: ClassViewModel = viewModel(factory = ClassViewModel.Factory)
    val events by vm.events.collectAsState()
    val tasks by vm.tasks.collectAsState()
    val classes by classVm.allClasses.collectAsState()

    var weekView by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    var eventDialog by remember { mutableStateOf<EventEntity?>(null) }
    var showEventDialog by remember { mutableStateOf(false) }

    val month = YearMonth.from(selected)
    val today = LocalDate.now()

    Scaffold(
        topBar = {
            BackTopAppBar(
                title = "Academic Calendar",
                onBack = { navController.backOrHome() }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                eventDialog = null
                showEventDialog = true
            }) {
                Icon(Icons.Default.Add, contentDescription = "Add event")
            }
        }
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !weekView,
                        onClick = { weekView = false },
                        label = { Text("Month") }
                    )
                    FilterChip(
                        selected = weekView,
                        onClick = { weekView = true },
                        label = { Text("Week") }
                    )
                }
            }

            if (weekView) {
                val monday = selected.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                items((0..6).map { monday.plusDays(it.toLong()) }) { date ->
                    DaySection(
                        title = fullDate(date),
                        events = events.filter { it.date == date.toString() },
                        tasks = tasks.filter { it.dueDate == date.toString() },
                        vm = vm
                    )
                }
            } else {
                item {
                    SectionCard(
                        title = "${month.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${month.year}"
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { selected = selected.minusMonths(1) }) {
                                Icon(Icons.Default.ChevronLeft, contentDescription = "Previous month")
                            }
                            Text(
                                "Tap a date to see exams, events and deadlines",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center
                            )
                            IconButton(onClick = { selected = selected.plusMonths(1) }) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "Next month")
                            }
                        }

                        Row {
                            weekdayHeaders.forEach { label ->
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        val offset = month.atDay(1).dayOfWeek.value - 1
                        val cells: List<LocalDate?> =
                            List(offset) { null } +
                                (1..month.lengthOfMonth()).map { month.atDay(it) }
                        val padded = cells + List((7 - cells.size % 7) % 7) { null }
                        padded.chunked(7).forEach { week ->
                            Row {
                                week.forEach { date ->
                                    DayCell(
                                        date = date,
                                        selected = date == selected,
                                        isToday = date == today,
                                        hasEvent = date?.let { d -> events.any { it.date == d.toString() } } ?: false,
                                        important = date?.let { d -> events.any { it.date == d.toString() && it.important } } ?: false,
                                        hasTask = date?.let { d -> tasks.any { it.dueDate == d.toString() && !it.isDone } } ?: false,
                                        onClick = { if (date != null) selected = date },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    DaySection(
                        title = fullDate(selected),
                        events = events.filter { it.date == selected.toString() },
                        tasks = tasks.filter { it.dueDate == selected.toString() },
                        vm = vm
                    )
                }
            }

            item {
                SectionCard("Upcoming deadlines", subtitle = "Assignments and homework due soon") {
                    val upcoming = vm.upcomingDeadlines().take(5)
                    if (upcoming.isEmpty()) {
                        Text(
                            "Nothing due soon.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        upcoming.forEach { task ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(task.title, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        vm.prettyDate(task.dueDate),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(countdownLabel(task.dueDate), style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showEventDialog) {
        EventDialog(
            initial = eventDialog,
            classes = classes,
            onDismiss = { showEventDialog = false },
            onSave = { event -> vm.saveEvent(event); showEventDialog = false }
        )
    }
}

@Composable
private fun DayCell(
    date: LocalDate?,
    selected: Boolean,
    isToday: Boolean,
    hasEvent: Boolean,
    important: Boolean,
    hasTask: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val container = when {
        selected -> MaterialTheme.colorScheme.primaryContainer
        isToday -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    Card(
        modifier = modifier.padding(2.dp).then(if (date != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.cardColors(containerColor = container)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (date != null) {
                Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.bodyMedium)
                Text(
                    when {
                        important -> "⭐"
                        hasEvent -> "🔵"
                        hasTask -> "🟣"
                        else -> " "
                    },
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
private fun DaySection(
    title: String,
    events: List<EventEntity>,
    tasks: List<com.uep.classhub.data.TaskEntity>,
    vm: StudentViewModel
) {
    SectionCard(title, subtitle = "Exams, holidays, events and deadlines") {
        if (events.isEmpty() && tasks.isEmpty()) {
            Text(
                "Nothing scheduled for this day.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            events.forEach { event ->
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small
                ) {
                    ListItem(
                        leadingContent = { Text(if (event.important) "⭐" else "📌") },
                        headlineContent = { Text(event.title) },
                        supportingContent = {
                            Text("${event.type}${if (event.time.isNotBlank()) " · ${event.time}" else ""}")
                        }
                    )
                }
            }
            tasks.forEach { task ->
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small
                ) {
                    ListItem(
                        leadingContent = { Text(if (task.isDone) "✅" else "📝") },
                        headlineContent = { Text(task.title) },
                        supportingContent = { Text("Deadline${if (task.time.isNotBlank()) " · ${task.time}" else ""}") }
                    )
                }
            }
        }
    }
}

private fun fullDate(date: LocalDate): String {
    val day = date.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
    val month = date.month.name.lowercase().replaceFirstChar { it.uppercase() }
    return "$day, ${date.dayOfMonth} $month"
}
