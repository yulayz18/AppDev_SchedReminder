package com.uep.classhub.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.uep.classhub.AppContainer
import com.uep.classhub.ClassHubApp
import com.uep.classhub.data.AttendanceEntity
import com.uep.classhub.data.ClassEntity
import com.uep.classhub.data.EventEntity
import com.uep.classhub.data.GradeEntity
import com.uep.classhub.data.NoteEntity
import com.uep.classhub.data.StudentRepository
import com.uep.classhub.data.TaskEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

data class AttendanceStats(val present: Int, val late: Int, val absent: Int) {
    val total: Int get() = present + late + absent
    val percentage: Int get() = if (total == 0) 0 else (present * 100) / total
}

data class TimeRange(val start: LocalTime, val end: LocalTime) {
    val label: String get() = "${start.toString().take(5)} – ${end.toString().take(5)}"
}

data class StudyRecommendation(val title: String, val detail: String)

class StudentViewModel(private val repository: StudentRepository) : ViewModel() {

    val tasks: StateFlow<List<TaskEntity>> = repository.tasks.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val events: StateFlow<List<EventEntity>> = repository.events.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val attendance: StateFlow<List<AttendanceEntity>> = repository.attendance.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val grades: StateFlow<List<GradeEntity>> = repository.grades.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val notes: StateFlow<List<NoteEntity>> = repository.notes.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val studySessions = repository.studySessions.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    fun clearError() {
        _error.value = null
    }

    private fun runSafe(operation: suspend () -> Unit) = viewModelScope.launch {
        try {
            operation()
            _error.value = null
        } catch (e: IllegalArgumentException) {
            _error.value = e.message ?: "Please check the entered information."
        } catch (e: Exception) {
            _error.value = "Could not save changes. Please try again."
        }
    }

    fun saveTask(item: TaskEntity) = runSafe { repository.saveTask(item) }
    fun deleteTask(item: TaskEntity) = runSafe { repository.deleteTask(item) }
    fun toggleTask(item: TaskEntity) = runSafe { repository.saveTask(item.copy(isDone = !item.isDone)) }

    fun saveEvent(item: EventEntity) = runSafe { repository.saveEvent(item) }
    fun deleteEvent(item: EventEntity) = runSafe { repository.deleteEvent(item) }

    fun addAttendance(item: AttendanceEntity) = runSafe { repository.addAttendance(item) }
    fun deleteAttendance(item: AttendanceEntity) = runSafe { repository.deleteAttendance(item) }

    fun addGrade(item: GradeEntity) = runSafe { repository.addGrade(item) }
    fun deleteGrade(item: GradeEntity) = runSafe { repository.deleteGrade(item) }

    fun saveNote(item: NoteEntity) = runSafe { repository.saveNote(item) }
    fun deleteNote(item: NoteEntity) = runSafe { repository.deleteNote(item) }

    fun recordStudy(minutes: Int) = runSafe { repository.addStudySession(minutes) }

    // ---------- Dashboard / analytics helpers ----------

    fun todayTasks(): List<TaskEntity> =
        tasks.value.filter { it.dueDate == today() }

    fun pendingTasks(): List<TaskEntity> =
        tasks.value.filter { !it.isDone }.sortedBy { "${it.dueDate}${it.time}" }

    fun upcomingExams(): List<EventEntity> =
        events.value.filter { it.type == "Exam" && it.date >= today() }
            .sortedBy { "${it.date}${it.time}" }

    fun upcomingDeadlines(): List<TaskEntity> =
        tasks.value.filter { !it.isDone && it.dueDate >= today() }
            .sortedBy { "${it.dueDate}${it.time}" }

    fun attendanceStats(): AttendanceStats {
        val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val sunday = monday.plusDays(6)
        val weekRecords = attendance.value.filter {
            runCatching { LocalDate.parse(it.date) in monday..sunday }.getOrDefault(false)
        }
        return AttendanceStats(
            present = weekRecords.count { it.status == "Present" },
            late = weekRecords.count { it.status == "Late" },
            absent = weekRecords.count { it.status == "Absent" }
        )
    }

    fun gradeAverage(): Int? {
        val scores = grades.value.mapNotNull {
            if (it.maxScore > 0) it.score * 100.0 / it.maxScore else null
        }
        return if (scores.isEmpty()) null else scores.average().toInt()
    }

    fun studyHoursThisWeek(): Int {
        val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val sunday = monday.plusDays(6)
        val minutes = studySessions.value.filter {
            runCatching { LocalDate.parse(it.date) in monday..sunday }.getOrDefault(false)
        }.sumOf { it.minutes }
        return minutes / 60
    }

    fun completedTasks(): Int = tasks.value.count { it.isDone }

    /** Free windows between 08:00 and 18:00 for a weekday (1 = Monday). */
    fun freeTimeForDay(day: Int, classes: List<ClassEntity>): List<TimeRange> {
        val startOfDay = LocalTime.of(8, 0)
        val endOfDay = LocalTime.of(18, 0)
        val busy = classes.filter { it.dayOfWeek == day }
            .mapNotNull {
                runCatching { LocalTime.parse(it.startTime) to LocalTime.parse(it.endTime) }
                    .getOrNull()
            }
            .sortedBy { it.first }

        val ranges = mutableListOf<TimeRange>()
        var cursor = startOfDay
        busy.forEach { (from, to) ->
            if (from.isAfter(cursor)) ranges.add(TimeRange(cursor, from))
            if (to.isAfter(cursor)) cursor = to
        }
        if (cursor.isBefore(endOfDay)) ranges.add(TimeRange(cursor, endOfDay))
        return ranges.filter {
            java.time.Duration.between(it.start, it.end) >= java.time.Duration.ofMinutes(30)
        }
    }

    /** Suggests study slots for the nearest deadlines using today's free time. */
    fun studyRecommendations(classes: List<ClassEntity>): List<StudyRecommendation> {
        val slots = freeTimeForDay(LocalDate.now().dayOfWeek.value, classes)
        return upcomingDeadlines().take(3).mapIndexed { index, task ->
            val slot = slots.getOrNull(index)?.label ?: "after your last class"
            StudyRecommendation(
                title = task.title,
                detail = "Study ${task.subject.ifBlank { "this subject" }} $slot · due ${prettyDate(task.dueDate)}"
            )
        }
    }

    fun prettyDate(date: String): String = runCatching {
        val parsed = LocalDate.parse(date)
        parsed.dayOfMonth.toString() + " " + parsed.month.name.lowercase()
            .replaceFirstChar { it.uppercase() }
    }.getOrDefault(date)

    companion object {
        fun today(): String = StudentRepository.today()

        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val repo = AppContainer.get(ClassHubApp.instance.applicationContext).studentRepository
                return StudentViewModel(repo) as T
            }
        }
    }
}
