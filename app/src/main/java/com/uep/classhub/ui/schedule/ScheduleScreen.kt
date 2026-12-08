package com.uep.classhub.ui.schedule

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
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
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.uep.classhub.data.ClassEntity
import com.uep.classhub.navigation.ClassHubBottomBar
import com.uep.classhub.navigation.Screen
import com.uep.classhub.ui.common.ScreenTopAppBar
import com.uep.classhub.ui.common.ProfessorAvatar
import com.uep.classhub.ui.common.SectionCard
import com.uep.classhub.ui.common.SubjectColors
import com.uep.classhub.viewmodel.ClassViewModel
import com.uep.classhub.viewmodel.StudentViewModel

private val dayNames = listOf("", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(navController: NavHostController) {
    val vm: ClassViewModel = viewModel(factory = ClassViewModel.Factory)
    val studentVm: StudentViewModel = viewModel(factory = StudentViewModel.Factory)
    val ctx = LocalContext.current
    val classes by vm.allClasses.collectAsState()
    val tasks by studentVm.tasks.collectAsState()
    val grouped = classes.groupBy { it.dayOfWeek }.toSortedMap()
    var pendingDelete by remember { mutableStateOf<ClassEntity?>(null) }

    Scaffold(
        topBar = {
            ScreenTopAppBar(
                title = "Schedule",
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
            FloatingActionButton(onClick = { navController.navigate(Screen.AddClass.route) }) {
                Icon(Icons.Default.Add, contentDescription = "Add class")
            }
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text("Weekly Schedule", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${classes.size} class${if (classes.size == 1) "" else "es"} this week",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (classes.isNotEmpty()) {
                        Text(
                            "Swipe a class to the left to delete it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item {
                    val today = java.time.LocalDate.now()
                    val todayClasses = classes.filter { it.dayOfWeek == today.dayOfWeek.value }
                        .map { it.startTime to it.subject }
                    val todayTasks = tasks.filter {
                        it.dueDate == today.toString() && !it.isDone && it.time.isNotBlank()
                    }.map { it.time to it.title }
                    val ordered = (todayClasses + todayTasks).sortedBy { it.first }

                    SectionCard("Smart Schedule", subtitle = "Classes and tasks for today, organized by time") {
                        if (ordered.isEmpty()) {
                            Text(
                                "Nothing planned for today.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            ordered.take(8).forEach { (time, title) ->
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(time, style = MaterialTheme.typography.labelLarge)
                                    Text(title, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }

                item {
                    val free = studentVm.freeTimeForDay(
                        java.time.LocalDate.now().dayOfWeek.value,
                        classes
                    )
                    SectionCard(
                        "Free Time Finder",
                        subtitle = "Open windows between 08:00 and 18:00 based on your timetable"
                    ) {
                        if (free.isEmpty()) {
                            Text(
                                "No free windows of 30 minutes or more today.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            free.take(6).forEach { slot ->
                                Text(slot.label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }

                grouped.forEach { (day, dayClasses) ->
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AssistChip(
                                onClick = {},
                                enabled = false,
                                label = { Text(dayNames.getOrElse(day) { "Day $day" }) }
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                "${dayClasses.size} class${if (dayClasses.size == 1) "" else "es"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(dayClasses, key = { it.id }) { c ->
                        val classColor = SubjectColors.colorForClass(c)
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                if (value == SwipeToDismissBoxValue.EndToStart) {
                                    pendingDelete = c
                                    false
                                } else {
                                    true
                                }
                            }
                        )
                        SwipeToDismissBox(
                            state = dismissState,
                            modifier = Modifier.fillMaxWidth(),
                            enableDismissFromStartToEnd = false,
                            backgroundContent = {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .background(
                                            MaterialTheme.colorScheme.errorContainer,
                                            MaterialTheme.shapes.large
                                        ),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete",
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(horizontal = 20.dp)
                                    )
                                }
                            }
                        ) {
                            ElevatedCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                onClick = { navController.navigate(Screen.Details.create(c.id)) }
                            ) {
                                ListItem(
                                    leadingContent = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                Modifier
                                                    .width(5.dp)
                                                    .height(44.dp)
                                                    .background(classColor, MaterialTheme.shapes.small)
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            ProfessorAvatar(
                                                photoPath = c.professorPhotoPath,
                                                name = c.instructor,
                                                size = 48.dp
                                            )
                                        }
                                    },
                                    headlineContent = {
                                        Text(c.subject, style = MaterialTheme.typography.titleMedium)
                                    },
                                    supportingContent = {
                                        Text("${c.startTime}–${c.endTime} · ${c.room.ifBlank { "Room not set" }}")
                                    },
                                    trailingContent = {
                                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                                    }
                                )
                            }
                        }
                    }
                }

                if (classes.isEmpty()) {
                    item {
                        Column(
                            Modifier.fillMaxWidth().padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("📅", style = MaterialTheme.typography.displayMedium)
                            Spacer(Modifier.height(8.dp))
                            Text("Your schedule is empty", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Tap Add Class to create your first one.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item { Spacer(Modifier.height(72.dp)) }
            }

            pendingDelete?.let { c ->
                AlertDialog(
                    onDismissRequest = { pendingDelete = null },
                    title = { Text("Delete class?") },
                    text = {
                        Text("“${c.subject}” will be removed from your schedule. This cannot be undone.")
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            vm.delete(c, ctx)
                            pendingDelete = null
                        }) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
                    }
                )
            }
        }
    }
}
