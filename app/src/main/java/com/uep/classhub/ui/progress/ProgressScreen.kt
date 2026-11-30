package com.uep.classhub.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.uep.classhub.data.AttendanceEntity
import com.uep.classhub.data.GradeEntity
import com.uep.classhub.navigation.ClassHubBottomBar
import com.uep.classhub.ui.common.BackTopAppBar
import com.uep.classhub.ui.common.SectionCard
import com.uep.classhub.ui.common.StatTile
import com.uep.classhub.ui.common.backOrHome
import com.uep.classhub.viewmodel.ClassViewModel
import com.uep.classhub.viewmodel.StudentViewModel
import java.time.LocalDate

private val attendanceStatuses = listOf("Present", "Absent", "Late")

@Composable
fun ProgressScreen(navController: NavHostController) {
    val vm: StudentViewModel = viewModel(factory = StudentViewModel.Factory)
    val classVm: ClassViewModel = viewModel(factory = ClassViewModel.Factory)
    val attendance by vm.attendance.collectAsState()
    val grades by vm.grades.collectAsState()
    val classes by classVm.allClasses.collectAsState()

    val stats = vm.attendanceStats()
    val average = vm.gradeAverage()
    val recommendations = vm.studyRecommendations(classes)

    var showAttendanceDialog by remember { mutableStateOf(false) }
    var showGradeDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            BackTopAppBar(
                title = "Progress",
                onBack = { navController.backOrHome() },
                actions = {
                    TextButton(onClick = { navController.navigate("timer") }) {
                        Text("Study timer")
                    }
                }
            )
        },
        bottomBar = { ClassHubBottomBar(navController) }
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                SectionCard("Academic Progress Analytics", "Your week at a glance") {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatTile("${stats.percentage}%", "Attendance", Modifier.weight(1f))
                        StatTile("${vm.completedTasks()}", "Assignments done", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatTile("${vm.studyHoursThisWeek()}h", "Study hours", Modifier.weight(1f))
                        StatTile("${vm.upcomingDeadlines().size}", "Upcoming deadlines", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatTile(
                            average?.let { "$it%" } ?: "—",
                            "Academic performance",
                            Modifier.weight(1f)
                        )
                        StatTile(
                            "${classes.size}",
                            "Classes per week",
                            Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                SectionCard(
                    "Attendance Tracker",
                    "Present ${stats.present} · Late ${stats.late} · Absent ${stats.absent} this week"
                ) {
                    OutlinedButton(onClick = { showAttendanceDialog = true }) {
                        Text("Add attendance record")
                    }
                    if (attendance.isEmpty()) {
                        Text(
                            "No attendance records yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        attendance.take(8).forEach { record ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${vm.prettyDate(record.date)} · ${record.subject.ifBlank { "Class" }}")
                                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                    Text(
                                        record.status,
                                        color = when (record.status) {
                                            "Present" -> MaterialTheme.colorScheme.primary
                                            "Late" -> MaterialTheme.colorScheme.tertiary
                                            else -> MaterialTheme.colorScheme.error
                                        },
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    IconButton(onClick = { vm.deleteAttendance(record) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete record")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionCard(
                    "Grade Tracker",
                    average?.let { "Your average is $it%" } ?: "Add assessments to calculate your average"
                ) {
                    OutlinedButton(onClick = { showGradeDialog = true }) {
                        Text("Add grade")
                    }
                    if (grades.isEmpty()) {
                        Text(
                            "No grades recorded yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        grades.take(8).forEach { grade ->
                            val percent = if (grade.maxScore > 0) (grade.score * 100 / grade.maxScore).toInt() else 0
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(grade.assessment, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "${grade.subject.ifBlank { "General" }} · ${vm.prettyDate(grade.date)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                    Text("$percent%", style = MaterialTheme.typography.titleMedium)
                                    IconButton(onClick = { vm.deleteGrade(grade) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete grade")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionCard("Study Timer", "Pomodoro sessions are saved automatically") {
                    Text(
                        "You logged ${vm.studyHoursThisWeek()} hour(s) of focused study this week.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = { navController.navigate("timer") }) {
                        Text("Open 25-minute timer")
                    }
                }
            }

            item {
                SectionCard("Study Recommendations", "Based on your upcoming deadlines and free time") {
                    if (recommendations.isEmpty()) {
                        Text(
                            "Add tasks with due dates to get personalized study suggestions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        recommendations.forEach { rec ->
                            ElevatedCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.small
                            ) {
                                ListItem(
                                    headlineContent = { Text(rec.title) },
                                    supportingContent = { Text(rec.detail) }
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showAttendanceDialog) {
        AttendanceDialog(
            onDismiss = { showAttendanceDialog = false },
            onSave = { record -> vm.addAttendance(record); showAttendanceDialog = false }
        )
    }
    if (showGradeDialog) {
        GradeDialog(
            onDismiss = { showGradeDialog = false },
            onSave = { grade -> vm.addGrade(grade); showGradeDialog = false }
        )
    }
}

@Composable
private fun AttendanceDialog(
    onDismiss: () -> Unit,
    onSave: (AttendanceEntity) -> Unit
) {
    var date by remember { mutableStateOf(StudentViewModel.today()) }
    var subject by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Present") }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Attendance record") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(date, { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                OutlinedTextField(subject, { subject = it }, label = { Text("Subject") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    attendanceStatuses.forEach { value ->
                        FilterChip(
                            selected = status == value,
                            onClick = { status = value },
                            label = { Text(value) }
                        )
                    }
                }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    runCatching { LocalDate.parse(date) }.isFailure -> error = "Use a date like 2026-12-15."
                    else -> onSave(AttendanceEntity(date = date.trim(), subject = subject.trim(), status = status))
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun GradeDialog(
    onDismiss: () -> Unit,
    onSave: (GradeEntity) -> Unit
) {
    var subject by remember { mutableStateOf("") }
    var assessment by remember { mutableStateOf("") }
    var score by remember { mutableStateOf("") }
    var maxScore by remember { mutableStateOf("100") }
    var date by remember { mutableStateOf(StudentViewModel.today()) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add grade") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(subject, { subject = it }, label = { Text("Subject") }, singleLine = true)
                OutlinedTextField(assessment, { assessment = it }, label = { Text("Assessment") }, singleLine = true)
                OutlinedTextField(score, { score = it }, label = { Text("Score") }, singleLine = true)
                OutlinedTextField(maxScore, { maxScore = it }, label = { Text("Maximum score") }, singleLine = true)
                OutlinedTextField(date, { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsedScore = score.toDoubleOrNull()
                val parsedMax = maxScore.toDoubleOrNull()
                when {
                    assessment.isBlank() -> error = "Please enter an assessment name."
                    parsedScore == null || parsedMax == null || parsedMax <= 0 -> error = "Enter a valid score and maximum."
                    runCatching { LocalDate.parse(date) }.isFailure -> error = "Use a date like 2026-12-15."
                    else -> onSave(
                        GradeEntity(
                            subject = subject.trim(),
                            assessment = assessment.trim(),
                            score = parsedScore,
                            maxScore = parsedMax,
                            date = date.trim()
                        )
                    )
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
