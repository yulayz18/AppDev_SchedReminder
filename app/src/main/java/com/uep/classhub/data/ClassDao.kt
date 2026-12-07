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
interface ClassDao {
    @Query("SELECT * FROM classes ORDER BY dayOfWeek, startTime")
    fun getAll(): Flow<List<ClassEntity>>

    @Query("SELECT * FROM classes ORDER BY dayOfWeek, startTime")
    suspend fun getAllOnce(): List<ClassEntity>

    @Query("SELECT * FROM classes WHERE dayOfWeek = :day ORDER BY startTime")
    fun getByDay(day: Int): Flow<List<ClassEntity>>

    @Query("SELECT * FROM classes WHERE id = :id")
    suspend fun getById(id: Long): ClassEntity?

    /** Keeps every class of the same subject on one shared color. */
    @Query(
        "UPDATE classes SET color = :color " +
            "WHERE id != :id AND LOWER(TRIM(subject)) = LOWER(TRIM(:subject))"
    )
    suspend fun updateSubjectColor(subject: String, id: Long, color: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ClassEntity): Long

    @Update
    suspend fun update(item: ClassEntity)

    @Delete
    suspend fun delete(item: ClassEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChange(item: ChangeLogEntity)

    @Transaction
    suspend fun commit(item: ClassEntity, now: Long): Long {
        val id = if (item.id == 0L) insert(item) else {
            update(item)
            item.id
        }
        insertChange(
            ChangeLogEntity(
                entityType = "class",
                entityId = id,
                operation = "upsert",
                changedAt = now
            )
        )
        return id
    }

    @Transaction
    suspend fun remove(item: ClassEntity, now: Long) {
        delete(item)
        insertChange(
            ChangeLogEntity(
                entityType = "class",
                entityId = item.id,
                operation = "delete",
                changedAt = now
            )
        )
    }
}
