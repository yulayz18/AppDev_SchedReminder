package com.uep.classhub.data

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.format.DateTimeParseException

data class StudentSnapshot(
    val tasks: List<TaskEntity>,
    val events: List<EventEntity>,
    val attendance: List<AttendanceEntity>,
    val grades: List<GradeEntity>,
    val notes: List<NoteEntity>,
    val studySessions: List<StudySessionEntity>
)

/** Offline source of truth for the student planner and analytics. */
class StudentRepository(private val dao: StudentDao) {

    val tasks: Flow<List<TaskEntity>> = dao.tasks()
    val events: Flow<List<EventEntity>> = dao.events()
    val attendance: Flow<List<AttendanceEntity>> = dao.attendance()
    val grades: Flow<List<GradeEntity>> = dao.grades()
    val notes: Flow<List<NoteEntity>> = dao.notes()
    val studySessions: Flow<List<StudySessionEntity>> = dao.studySessions()
    val changeLog: Flow<List<ChangeLogEntity>> = dao.changeLog()

    suspend fun saveTask(item: TaskEntity) {
        val clean = item.copy(
            title = required(item.title, "Title"),
            subject = item.subject.trim(),
            dueDate = isoDate(item.dueDate, "Due date"),
            time = optionalTime(item.time),
            notes = item.notes.trim()
        )
        dao.commitTask(clean, System.currentTimeMillis())
    }

    suspend fun deleteTask(item: TaskEntity) = dao.removeTask(item, System.currentTimeMillis())

    suspend fun saveEvent(item: EventEntity) {
        val clean = item.copy(
            title = required(item.title, "Title"),
            type = required(item.type, "Event type"),
            date = isoDate(item.date, "Date"),
            time = optionalTime(item.time),
            notes = item.notes.trim()
        )
        dao.commitEvent(clean, System.currentTimeMillis())
    }

    suspend fun deleteEvent(item: EventEntity) = dao.removeEvent(item, System.currentTimeMillis())

    suspend fun addAttendance(item: AttendanceEntity) {
        val clean = item.copy(
            date = isoDate(item.date, "Date"),
            subject = item.subject.trim(),
            status = required(item.status, "Status")
        )
        dao.commitAttendance(clean, System.currentTimeMillis())
    }

    suspend fun deleteAttendance(item: AttendanceEntity) =
        dao.removeAttendance(item, System.currentTimeMillis())

    suspend fun addGrade(item: GradeEntity) {
        require(item.score >= 0) { "Score cannot be negative." }
        require(item.maxScore > 0) { "Maximum score must be greater than zero." }
        val clean = item.copy(
            subject = item.subject.trim(),
            assessment = required(item.assessment, "Assessment"),
            date = isoDate(item.date, "Date")
        )
        dao.commitGrade(clean, System.currentTimeMillis())
    }

    suspend fun deleteGrade(item: GradeEntity) = dao.removeGrade(item, System.currentTimeMillis())

    suspend fun saveNote(item: NoteEntity) {
        val clean = item.copy(
            subject = item.subject.trim(),
            title = required(item.title, "Title"),
            body = item.body.trim(),
            updatedAt = System.currentTimeMillis()
        )
        dao.commitNote(clean, System.currentTimeMillis())
    }

    suspend fun deleteNote(item: NoteEntity) = dao.removeNote(item, System.currentTimeMillis())

    suspend fun addStudySession(minutes: Int) {
        require(minutes > 0) { "Study session must be longer than zero minutes." }
        dao.commitStudySession(
            StudySessionEntity(date = today(), minutes = minutes),
            System.currentTimeMillis()
        )
    }

    suspend fun snapshot(): StudentSnapshot = StudentSnapshot(
        tasks = dao.allTasksOnce(),
        events = dao.allEventsOnce(),
        attendance = dao.allAttendanceOnce(),
        grades = dao.allGradesOnce(),
        notes = dao.allNotesOnce(),
        studySessions = dao.allStudySessionsOnce()
    )

    suspend fun replaceSnapshot(snapshot: StudentSnapshot) {
        validateSnapshot(snapshot)
        dao.replaceSnapshot(
            tasks = snapshot.tasks,
            events = snapshot.events,
            attendance = snapshot.attendance,
            grades = snapshot.grades,
            notes = snapshot.notes,
            sessions = snapshot.studySessions,
            now = System.currentTimeMillis()
        )
    }

    private fun validateSnapshot(snapshot: StudentSnapshot) {
        snapshot.tasks.forEach {
            required(it.title, "Task title")
            isoDate(it.dueDate, "Task due date")
        }
        snapshot.events.forEach {
            required(it.title, "Event title")
            isoDate(it.date, "Event date")
        }
        snapshot.attendance.forEach { isoDate(it.date, "Attendance date") }
        snapshot.grades.forEach {
            required(it.assessment, "Assessment")
            require(it.maxScore > 0) { "Maximum score must be greater than zero." }
            isoDate(it.date, "Grade date")
        }
        snapshot.notes.forEach { required(it.title, "Note title") }
        snapshot.studySessions.forEach { isoDate(it.date, "Study session date") }
    }

    private fun required(value: String, label: String): String {
        val trimmed = value.trim()
        require(trimmed.isNotBlank()) { "$label is required." }
        return trimmed
    }

    private fun isoDate(value: String, label: String): String {
        val trimmed = value.trim()
        try {
            LocalDate.parse(trimmed)
        } catch (e: DateTimeParseException) {
            throw IllegalArgumentException("$label must be a date like 2026-12-15.", e)
        }
        return trimmed
    }

    private fun optionalTime(value: String): String {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return ""
        val parts = trimmed.split(":")
        if (parts.size != 2) throw IllegalArgumentException("Time must look like 09:30.")
        val hour = parts[0].toIntOrNull()
        val minute = parts[1].toIntOrNull()
        if (hour == null || minute == null || hour !in 0..23 || minute !in 0..59) {
            throw IllegalArgumentException("Time must look like 09:30.")
        }
        return "%02d:%02d".format(hour, minute)
    }

    companion object {
        fun today(): String = LocalDate.now().toString()
    }
}
