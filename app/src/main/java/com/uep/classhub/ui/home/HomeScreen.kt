package com.uep.classhub.ui.home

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.uep.classhub.data.ClassEntity
import com.uep.classhub.navigation.ClassHubBottomBar
import com.uep.classhub.navigation.Screen
import com.uep.classhub.navigation.navigateToTab
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBar
import com.uep.classhub.ui.common.ProfessorAvatar
import com.uep.classhub.ui.common.SectionCard
import com.uep.classhub.ui.common.SubjectColors
import com.uep.classhub.ui.common.findActivity
import com.uep.classhub.ui.tasks.countdownLabel
import com.uep.classhub.viewmodel.AuthViewModel
import com.uep.classhub.viewmodel.ClassViewModel
import com.uep.classhub.viewmodel.StudentViewModel
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

@Composable
fun HomeScreen(navController: NavHostController) {
    val vm: ClassViewModel = viewModel(factory = ClassViewModel.Factory)
    val studentVm: StudentViewModel = viewModel(factory = StudentViewModel.Factory)
    val authVm: AuthViewModel = viewModel(factory = AuthViewModel.Factory)
    val allClasses by vm.allClasses.collectAsState()
    val tasks by studentVm.tasks.collectAsState()
    val events by studentVm.events.collectAsState()
    val user by authVm.currentUser.collectAsState()
    val context = LocalContext.current

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = LocalDateTime.now()
        }
    }

    val nextMoment = nextClassMoment(allClasses, now)
    val next = nextMoment?.first
    val todayClasses = allClasses.filter { it.dayOfWeek == now.dayOfWeek.value }
        .sortedBy { it.startTime }
    val displayName = user?.name?.substringBefore(' ') ?: user?.email ?: "there"
    val todayTasks = tasks.filter { it.dueDate == now.toLocalDate().toString() }
    val doneToday = todayTasks.count { it.isDone }
    val progress = if (todayTasks.isEmpty()) 0f else doneToday.toFloat() / todayTasks.size
    val pending = studentVm.pendingTasks().take(4)
    val exams = studentVm.upcomingExams().take(3)

    Scaffold(
        topBar = {
            @OptIn(ExperimentalMaterial3Api::class)
            TopAppBar(
                title = { Text("Good morning, $displayName 👋") },
                actions = {
                    IconButton(onClick = { navController.navigate(Screen.Notifications.route) }) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "Notifications"
                        )
                    }
                }
            )
        },
        bottomBar = { ClassHubBottomBar(navController) }
    ) { pad ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary
                                )
                            ),
                            RoundedCornerShape(28.dp)
                        )
                        .padding(24.dp)
                ) {
                    Column {
                        Text(
                            "NEXT CLASS",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            next?.subject ?: "No upcoming class",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                        if (next != null) {
                            Spacer(Modifier.height(12.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AssistChip(
                                    onClick = {},
                                    enabled = false,
                                    label = {
                                        Text(
                                            countdownUntil(now, nextMoment!!.second),
                                            color = Color.White
                                        )
                                    }
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "${next.startTime} · ${next.room.ifBlank { "Room not set" }}",
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            item {
                SectionCard(
                    title = "Daily progress",
                    subtitle = if (todayTasks.isEmpty()) {
                        "No tasks due today. Add one in the Tasks tab."
                    } else {
                        "$doneToday of ${todayTasks.size} task${if (todayTasks.size == 1) "" else "s"} completed today"
                    }
                ) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(8.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { navController.navigate(Screen.Calendar.route) }) {
                            Text("Calendar")
                        }
                        TextButton(onClick = { navigateToTab(navController, Screen.Tasks.route) }) {
                            Text("Tasks")
                        }
                        TextButton(onClick = { navController.navigate(Screen.Timer.route) }) {
                            Text("Study timer")
                        }
                    }
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Today's Classes", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${todayClasses.size} class${if (todayClasses.size == 1) "" else "es"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (todayClasses.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("☕", style = MaterialTheme.typography.displaySmall)
                            Spacer(Modifier.height(8.dp))
                            Text("No classes today", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Enjoy the free time or add a new class.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(todayClasses, key = { it.id }) { c ->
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
                                        .background(
                                            SubjectColors.colorForClass(c),
                                            RoundedCornerShape(3.dp)
                                        )
                                )
                                Spacer(Modifier.width(10.dp))
                                ProfessorAvatar(
                                    photoPath = c.professorPhotoPath,
                                    name = c.instructor,
                                    size = 48.dp
                                )
                            }
                        },
                        headlineContent = { Text(c.subject, style = MaterialTheme.typography.titleMedium) },
                        supportingContent = {
                            Text("${c.startTime}–${c.endTime} · ${c.room.ifBlank { "Room not set" }}")
                        },
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                        }
                    )
                }
            }

            if (pending.isNotEmpty()) {
                item {
                    SectionCard("Pending assignments", subtitle = "Assignments and homework due soon") {
                        pending.forEach { task ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(task.title, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "${task.subject.ifBlank { "General" }} · ${studentVm.prettyDate(task.dueDate)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(countdownLabel(task.dueDate), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        TextButton(onClick = { navigateToTab(navController, Screen.Tasks.route) }) {
                            Text("Open tasks")
                        }
                    }
                }
            }

            if (exams.isNotEmpty()) {
                item {
                    SectionCard("Upcoming exams", subtitle = "Exam countdown") {
                        exams.forEach { exam ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(exam.title, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        studentVm.prettyDate(exam.date),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(countdownLabel(exam.date), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        TextButton(onClick = { navController.navigate(Screen.Calendar.route) }) {
                            Text("Open calendar")
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}

private fun nextClassMoment(
    classes: List<ClassEntity>,
    now: LocalDateTime
): Pair<ClassEntity, LocalDateTime>? {
    var best: Pair<ClassEntity, LocalDateTime>? = null
    classes.forEach { item ->
        val start = runCatching { LocalTime.parse(item.startTime) }.getOrNull() ?: return@forEach
        for (offset in 0..7) {
            val date = now.toLocalDate().plusDays(offset.toLong())
            if (date.dayOfWeek.value != item.dayOfWeek) continue
            val candidate = LocalDateTime.of(date, start)
            if (candidate.isAfter(now) && (best == null || candidate.isBefore(best!!.second))) {
                best = item to candidate
            }
            break
        }
    }
    return best
}

private fun countdownUntil(now: LocalDateTime, target: LocalDateTime): String {
    val duration = Duration.between(now, target)
    if (duration.isNegative) return "Now"
    val hours = duration.toHours()
    val minutes = duration.minusHours(hours).toMinutes()
    val seconds = duration.minusMinutes(duration.toMinutes()).seconds
    return when {
        hours > 0 -> "in ${hours}h ${minutes}m"
        minutes > 0 -> "in ${minutes}m ${seconds}s"
        else -> "in ${seconds}s"
    }
}
