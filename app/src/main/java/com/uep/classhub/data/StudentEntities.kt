package com.uep.classhub.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Assignments, homework and deadlines. Date format: yyyy-MM-dd. */
@Entity(
    tableName = "tasks",
    indices = [Index(value = ["dueDate", "isDone"], name = "index_tasks_due_done")]
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val subject: String = "",
    val dueDate: String,
    val time: String = "",
    val priority: Int = 1, // 0 = low, 1 = medium, 2 = high
    val isDone: Boolean = false,
    val notes: String = ""
)

/** Exams, holidays and school events shown on the academic calendar. */
@Entity(
    tableName = "events",
    indices = [Index(value = ["date"], name = "index_events_date")]
)
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: String = "Event", // Exam, Holiday, Event or Deadline
    val date: String,
    val time: String = "",
    val important: Boolean = false,
    val notes: String = ""
)

/** Present / absent / late records used by the attendance tracker. */
@Entity(
    tableName = "attendance",
    indices = [Index(value = ["date"], name = "index_attendance_date")]
)
data class AttendanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val subject: String,
    val status: String // Present, Absent or Late
)

/** Assessment results used to calculate averages. */
@Entity(
    tableName = "grades",
    indices = [Index(value = ["subject"], name = "index_grades_subject")]
)
data class GradeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subject: String,
    val assessment: String,
    val score: Double,
    val maxScore: Double,
    val date: String
)

/** Notes saved per subject. */
@Entity(
    tableName = "notes",
    indices = [Index(value = ["subject"], name = "index_notes_subject")]
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subject: String,
    val title: String,
    val body: String,
    val updatedAt: Long = System.currentTimeMillis()
)

/** Completed Pomodoro focus sessions, used by the analytics screen. */
@Entity(
    tableName = "study_sessions",
    indices = [Index(value = ["date"], name = "index_study_sessions_date")]
)
data class StudySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val minutes: Int
)

/** Offline-first outbox: every local change is recorded here for a future sync adapter. */
@Entity(
    tableName = "change_log",
    indices = [Index(value = ["synced", "changedAt"], name = "index_change_log_sync")]
)
data class ChangeLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entityType: String, // task, event, attendance, grade, note, study_session, class
    val entityId: Long,
    val operation: String, // upsert or delete
    val changedAt: Long = System.currentTimeMillis(),
    val synced: Boolean = false
)
