package com.uep.classhub.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface StudentDao {

    // ---------- Observables ----------

    @Query(
        "SELECT * FROM tasks ORDER BY CASE WHEN isDone = 1 THEN 1 ELSE 0 END, dueDate, time"
    )
    fun tasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM events ORDER BY date, time")
    fun events(): Flow<List<EventEntity>>

    @Query("SELECT * FROM attendance ORDER BY date DESC, id DESC")
    fun attendance(): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM grades ORDER BY date DESC, id DESC")
    fun grades(): Flow<List<GradeEntity>>

    @Query("SELECT * FROM notes ORDER BY updatedAt DESC")
    fun notes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM study_sessions ORDER BY date DESC, id DESC")
    fun studySessions(): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM change_log ORDER BY changedAt, id")
    fun changeLog(): Flow<List<ChangeLogEntity>>

    // ---------- Snapshot reads (backup / sync) ----------

    @Query("SELECT * FROM tasks ORDER BY id")
    suspend fun allTasksOnce(): List<TaskEntity>

    @Query("SELECT * FROM events ORDER BY id")
    suspend fun allEventsOnce(): List<EventEntity>

    @Query("SELECT * FROM attendance ORDER BY id")
    suspend fun allAttendanceOnce(): List<AttendanceEntity>

    @Query("SELECT * FROM grades ORDER BY id")
    suspend fun allGradesOnce(): List<GradeEntity>

    @Query("SELECT * FROM notes ORDER BY id")
    suspend fun allNotesOnce(): List<NoteEntity>

    @Query("SELECT * FROM study_sessions ORDER BY id")
    suspend fun allStudySessionsOnce(): List<StudySessionEntity>

    @Query("SELECT COUNT(*) FROM change_log WHERE synced = 0")
    suspend fun pendingChangeCount(): Int

    @Query("SELECT * FROM change_log WHERE synced = 0 ORDER BY changedAt, id")
    suspend fun pendingChangesOnce(): List<ChangeLogEntity>

    // ---------- Low-level writes ----------

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(item: TaskEntity): Long

    @Update
    suspend fun updateTask(item: TaskEntity)

    @Delete
    suspend fun deleteTask(item: TaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(item: EventEntity): Long

    @Update
    suspend fun updateEvent(item: EventEntity)

    @Delete
    suspend fun deleteEvent(item: EventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendance(item: AttendanceEntity): Long

    @Delete
    suspend fun deleteAttendance(item: AttendanceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGrade(item: GradeEntity): Long

    @Update
    suspend fun updateGrade(item: GradeEntity)

    @Delete
    suspend fun deleteGrade(item: GradeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(item: NoteEntity): Long

    @Update
    suspend fun updateNote(item: NoteEntity)

    @Delete
    suspend fun deleteNote(item: NoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudySession(item: StudySessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChange(item: ChangeLogEntity): Long

    @Query("UPDATE change_log SET synced = 1 WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<Long>)

    // ---------- Atomic operations with outbox logging ----------

    @Transaction
    suspend fun commitTask(item: TaskEntity, now: Long) {
        val id = if (item.id == 0L) insertTask(item) else {
            updateTask(item)
            item.id
        }
        insertChange(ChangeLogEntity(entityType = "task", entityId = id, operation = "upsert", changedAt = now))
    }

    @Transaction
    suspend fun removeTask(item: TaskEntity, now: Long) {
        deleteTask(item)
        insertChange(ChangeLogEntity(entityType = "task", entityId = item.id, operation = "delete", changedAt = now))
    }

    @Transaction
    suspend fun commitEvent(item: EventEntity, now: Long) {
        val id = if (item.id == 0L) insertEvent(item) else {
            updateEvent(item)
            item.id
        }
        insertChange(ChangeLogEntity(entityType = "event", entityId = id, operation = "upsert", changedAt = now))
    }

    @Transaction
    suspend fun removeEvent(item: EventEntity, now: Long) {
        deleteEvent(item)
        insertChange(ChangeLogEntity(entityType = "event", entityId = item.id, operation = "delete", changedAt = now))
    }

    @Transaction
    suspend fun commitAttendance(item: AttendanceEntity, now: Long) {
        val id = insertAttendance(item)
        insertChange(ChangeLogEntity(entityType = "attendance", entityId = id, operation = "upsert", changedAt = now))
    }

    @Transaction
    suspend fun removeAttendance(item: AttendanceEntity, now: Long) {
        deleteAttendance(item)
        insertChange(ChangeLogEntity(entityType = "attendance", entityId = item.id, operation = "delete", changedAt = now))
    }

    @Transaction
    suspend fun commitGrade(item: GradeEntity, now: Long) {
        val id = insertGrade(item)
        insertChange(ChangeLogEntity(entityType = "grade", entityId = id, operation = "upsert", changedAt = now))
    }

    @Transaction
    suspend fun removeGrade(item: GradeEntity, now: Long) {
        deleteGrade(item)
        insertChange(ChangeLogEntity(entityType = "grade", entityId = item.id, operation = "delete", changedAt = now))
    }

    @Transaction
    suspend fun commitNote(item: NoteEntity, now: Long) {
        val id = if (item.id == 0L) insertNote(item) else {
            updateNote(item)
            item.id
        }
        insertChange(ChangeLogEntity(entityType = "note", entityId = id, operation = "upsert", changedAt = now))
    }

    @Transaction
    suspend fun removeNote(item: NoteEntity, now: Long) {
        deleteNote(item)
        insertChange(ChangeLogEntity(entityType = "note", entityId = item.id, operation = "delete", changedAt = now))
    }

    @Transaction
    suspend fun commitStudySession(item: StudySessionEntity, now: Long) {
        val id = insertStudySession(item)
        insertChange(ChangeLogEntity(entityType = "study_session", entityId = id, operation = "upsert", changedAt = now))
    }

    // ---------- Full snapshot replacement (offline import) ----------

    @Query("DELETE FROM tasks")
    suspend fun clearTasks()

    @Query("DELETE FROM events")
    suspend fun clearEvents()

    @Query("DELETE FROM attendance")
    suspend fun clearAttendance()

    @Query("DELETE FROM grades")
    suspend fun clearGrades()

    @Query("DELETE FROM notes")
    suspend fun clearNotes()

    @Query("DELETE FROM study_sessions")
    suspend fun clearStudySessions()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(items: List<TaskEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(items: List<EventEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendance(items: List<AttendanceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGrades(items: List<GradeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotes(items: List<NoteEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudySessions(items: List<StudySessionEntity>)

    @Transaction
    suspend fun replaceSnapshot(
        tasks: List<TaskEntity>,
        events: List<EventEntity>,
        attendance: List<AttendanceEntity>,
        grades: List<GradeEntity>,
        notes: List<NoteEntity>,
        sessions: List<StudySessionEntity>,
        now: Long
    ) {
        clearTasks()
        clearEvents()
        clearAttendance()
        clearGrades()
        clearNotes()
        clearStudySessions()
        insertTasks(tasks)
        insertEvents(events)
        insertAttendance(attendance)
        insertGrades(grades)
        insertNotes(notes)
        insertStudySessions(sessions)
        insertChange(
            ChangeLogEntity(
                entityType = "snapshot",
                entityId = 0,
                operation = "import",
                changedAt = now
            )
        )
    }
}
