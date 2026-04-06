package com.voznote.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.voznote.app.data.local.entity.TaskEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

    @Query("SELECT * FROM tasks ORDER BY isCompleted ASC, priority ASC, createdAt DESC")
    fun getAllTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE isCompleted = 0 ORDER BY priority ASC, createdAt DESC")
    fun getPendingTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun getById(id: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE recordingId = :recordingId ORDER BY priority ASC")
    fun getTasksByRecording(recordingId: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE isCompleted = 0")
    suspend fun getAllPendingTasksList(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE recordingId = :recordingId ORDER BY priority ASC")
    suspend fun getTasksByRecordingList(recordingId: Long): List<TaskEntity>

    @Insert
    suspend fun insert(task: TaskEntity): Long

    @Insert
    suspend fun insertAll(tasks: List<TaskEntity>)

    @Update
    suspend fun update(task: TaskEntity)

    @Delete
    suspend fun delete(task: TaskEntity)

    @Query("UPDATE tasks SET isCompleted = :completed WHERE id = :id")
    suspend fun setCompleted(id: Long, completed: Boolean)

    // Sub-tasks
    @Query("SELECT * FROM tasks WHERE parentTaskId = :parentId ORDER BY priority ASC, createdAt ASC")
    fun getSubTasks(parentId: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE parentTaskId = :parentId")
    suspend fun getSubTasksList(parentId: Long): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE parentTaskId IS NULL ORDER BY isCompleted ASC, priority ASC, createdAt DESC")
    fun getRootTasks(): Flow<List<TaskEntity>>

    // Upcoming tasks (endDate within range and not completed)
    @Query("SELECT * FROM tasks WHERE endDate IS NOT NULL AND endDate <= :thresholdMs AND isCompleted = 0 ORDER BY endDate ASC")
    fun getUpcomingTasks(thresholdMs: Long): Flow<List<TaskEntity>>

    // Tasks in date range (for calendar)
    @Query("SELECT * FROM tasks WHERE ((startDate >= :startMs AND startDate <= :endMs) OR (endDate >= :startMs AND endDate <= :endMs) OR (startDate <= :startMs AND endDate >= :endMs)) ORDER BY startDate ASC")
    fun getTasksInRange(startMs: Long, endMs: Long): Flow<List<TaskEntity>>

    // Task depth check for sub-task limit
    @Query("""
        WITH RECURSIVE ancestors AS (
            SELECT id, parentTaskId, 0 AS depth FROM tasks WHERE id = :taskId
            UNION ALL
            SELECT t.id, t.parentTaskId, a.depth + 1 FROM tasks t JOIN ancestors a ON a.parentTaskId = t.id
        )
        SELECT MAX(depth) FROM ancestors
    """)
    suspend fun getTaskDepth(taskId: Long): Int?

    // Update dates
    @Query("UPDATE tasks SET startDate = :startDate, endDate = :endDate WHERE id = :id")
    suspend fun updateDates(id: Long, startDate: Long?, endDate: Long?)

    @Query("UPDATE tasks SET category = :category WHERE id = :id")
    suspend fun updateCategory(id: Long, category: String)
}
