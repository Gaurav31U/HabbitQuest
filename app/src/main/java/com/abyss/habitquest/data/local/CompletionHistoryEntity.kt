package com.abyss.habitquest.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "completion_history")
data class CompletionHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val taskTitle: String,
    val category: String,
    val completedAt: Long = System.currentTimeMillis(),
    val xpGained: Int
)
