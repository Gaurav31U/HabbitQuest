package com.abyss.habitquest.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

    // Tasks queries
    @Query("SELECT * FROM tasks ORDER BY createdDate DESC")
    fun getAllTasksFlow(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :taskId")
    suspend fun getTaskById(taskId: Long): TaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Delete
    suspend fun deleteTask(task: TaskEntity)

    // Completion history queries
    @Query("SELECT * FROM completion_history ORDER BY completedAt DESC")
    fun getAllCompletionHistoryFlow(): Flow<List<CompletionHistoryEntity>>

    @Query("SELECT * FROM completion_history WHERE completedAt >= :startTime ORDER BY completedAt DESC")
    suspend fun getCompletionHistorySince(startTime: Long): List<CompletionHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompletion(history: CompletionHistoryEntity): Long

    // User stats queries
    @Query("SELECT * FROM user_stats WHERE id = 1")
    fun getUserStatsFlow(): Flow<UserStatsEntity?>

    @Query("SELECT * FROM user_stats WHERE id = 1")
    suspend fun getUserStats(): UserStatsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserStats(stats: UserStatsEntity)
}
