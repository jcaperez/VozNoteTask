package com.voznote.app.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.voznote.app.data.local.dao.TaskDao
import com.voznote.app.data.remote.google.GoogleAuthManager
import com.voznote.app.data.remote.google.GoogleTasksApiService
import com.voznote.app.util.AppLogger
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Syncs locally extracted tasks to Google Tasks.
 * Gets all pending (non-synced) tasks for a recording and creates them
 * in the "VozNote" task list on Google Tasks.
 */
@HiltWorker
class TaskSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val googleTasksApi: GoogleTasksApiService,
    private val googleAuth: GoogleAuthManager,
    private val taskDao: TaskDao
) : CoroutineWorker(appContext, params) {

    companion object {
        private const val TAG = "TaskSyncWorker"
        const val KEY_RECORDING_ID = "recording_id"
    }

    override suspend fun doWork(): Result {
        val recordingId = inputData.getLong(KEY_RECORDING_ID, 0L)
        AppLogger.i(TAG, "Worker started", mapOf("recordingId" to recordingId, "attempt" to runAttemptCount))

        if (recordingId == 0L) {
            AppLogger.e(TAG, "Invalid recordingId: 0")
            return Result.failure()
        }

        // Get valid access token (auto-refreshes if needed)
        val accessToken = googleAuth.getValidAccessToken()
        if (accessToken == null) {
            AppLogger.e(TAG, "No valid Google access token available")
            return Result.failure()
        }

        // Get tasks for this recording
        val tasks = taskDao.getTasksByRecordingList(recordingId)
        if (tasks.isEmpty()) {
            AppLogger.i(TAG, "No tasks to sync for recording", mapOf("recordingId" to recordingId))
            return Result.success()
        }

        AppLogger.i(TAG, "Syncing tasks to Google Tasks", mapOf("count" to tasks.size))

        // Get or create VozNote task list
        val listId = googleTasksApi.getOrCreateTaskList(accessToken).getOrElse { error ->
            AppLogger.e(TAG, "Failed to get/create task list", error)
            return if (runAttemptCount < 3) Result.retry() else Result.failure()
        }

        // Create each task
        var synced = 0
        for (task in tasks) {
            val notes = buildString {
                if (task.description != null) appendLine(task.description)
                appendLine("[Prioridad: ${task.priority.name}]")
                appendLine("[VozNote Recording #$recordingId]")
            }

            val result = googleTasksApi.createTask(
                taskListId = listId,
                title = task.title,
                notes = notes,
                accessToken = accessToken
            )

            result.fold(
                onSuccess = { synced++ },
                onFailure = { error ->
                    AppLogger.w(TAG, "Failed to create task", data = mapOf(
                        "title" to task.title,
                        "error" to (error.message ?: "unknown")
                    ))
                }
            )
        }

        AppLogger.i(TAG, "Task sync completed", mapOf(
            "synced" to synced,
            "total" to tasks.size,
            "recordingId" to recordingId
        ))

        return if (synced > 0) Result.success() else {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}
