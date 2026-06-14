package com.abyss.habitquest.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.abyss.habitquest.data.model.Category
import com.abyss.habitquest.data.model.Priority

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String, // Stored as string for simplicity
    val priority: String, // Stored as string for simplicity
    val reminderHour: Int,
    val reminderMinute: Int,
    val isCompleted: Boolean = false,
    val streakCount: Int = 0,
    val postponedCount: Int = 0,
    val lastCompletedDate: Long? = null,
    val xpReward: Int = 50,
    val postponementReason: String? = null,
    val notes: String? = null,
    val createdDate: Long = System.currentTimeMillis()
)
