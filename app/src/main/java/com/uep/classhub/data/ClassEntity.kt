package com.uep.classhub.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "classes")
data class ClassEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subject: String,
    val instructor: String = "",
    val room: String = "",
    val dayOfWeek: Int,          // 1 = Monday ... 7 = Sunday
    val startTime: String,       // "10:00"
    val endTime: String,         // "12:00"
    val notes: String = "",
    val reminderMinutes: Int = 15, // 5, 10, 15, 30, 60; 0 = off
    val professorPhotoPath: String = "", // local cached copy
    val photoUrl: String = "",            // legacy column, kept for DB compatibility
    // ARGB color shared by every class with the same subject. 0 = derive automatically.
    @ColumnInfo(defaultValue = "0") val color: Int = 0
)
