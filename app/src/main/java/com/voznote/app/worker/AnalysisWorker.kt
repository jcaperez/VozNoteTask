package com.voznote.app.worker

import android.content.Context
import android.content.SharedPreferences
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.voznote.app.data.local.dao.RecordingDao
import com.voznote.app.data.local.dao.TaskDao
import com.voznote.app.data.local.entity.TaskEntity
import com.voznote.app.data.local.entity.TaskPriority
import com.voznote.app.data.remote.claude.ClaudeApiService
import com.voznote.app.data.remote.google.GoogleAuthManager
import com.voznote.app.util.AppLogger
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

@HiltWorker
class AnalysisWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val claudeApi: ClaudeApiService,
    private val recordingDao: RecordingDao,
    private val taskDao: TaskDao,
    private val prefs: SharedPreferences
) : CoroutineWorker(appContext, params) {

    companion object {
        private const val TAG = "AnalysisWorker"
        const val KEY_RECORDING_ID = "recording_id"
        const val KEY_PARENT_TASK_ID = "parent_task_id"
        const val PREF_CLAUDE_API_KEY = "claude_api_key"
    }

    override suspend fun doWork(): Result {
        val recordingId = inputData.getLong(KEY_RECORDING_ID, 0L)
        AppLogger.i(TAG, "Worker started", mapOf("recordingId" to recordingId, "attempt" to runAttemptCount))

        if (recordingId == 0L) {
            AppLogger.e(TAG, "Invalid recordingId: 0")
            return Result.failure()
        }

        val apiKey = prefs.getString(PREF_CLAUDE_API_KEY, null)
        if (apiKey.isNullOrBlank()) {
            AppLogger.e(TAG, "Claude API key not configured")
            return Result.failure()
        }

        val recording = recordingDao.getById(recordingId)
        if (recording == null) {
            AppLogger.e(TAG, "Recording not found", data = mapOf("recordingId" to recordingId))
            return Result.failure()
        }

        val transcription = recording.transcription
        if (transcription.isNullOrBlank()) {
            AppLogger.e(TAG, "Transcription is empty", data = mapOf("recordingId" to recordingId))
            return Result.failure()
        }

        AppLogger.i(TAG, "Calling Claude API", mapOf("textLength" to transcription.length))
        val result = claudeApi.analyzeTranscription(transcription, apiKey)

        return result.fold(
            onSuccess = { analysis ->
                AppLogger.i(TAG, "Analysis successful", mapOf(
                    "recordingId" to recordingId,
                    "summary" to (analysis.summary?.take(80) ?: "null"),
                    "category" to (analysis.category ?: "null"),
                    "tagsCount" to analysis.tags.size,
                    "tasksCount" to analysis.tasks.size
                ))

                recordingDao.updateAnalysis(
                    id = recordingId,
                    summary = analysis.summary,
                    category = analysis.category,
                    tags = analysis.tags.joinToString(",")
                )

                if (analysis.tasks.isNotEmpty()) {
                    val parentTaskId = inputData.getLong(KEY_PARENT_TASK_ID, -1L)
                        .let { if (it > 0) it else null }

                    // If sub-task mode, inherit category/tags from parent task
                    val parentTask = parentTaskId?.let { taskDao.getById(it) }

                    val taskEntities = analysis.tasks.map { task ->
                        TaskEntity(
                            title = task.title,
                            description = task.description,
                            priority = parsePriority(task.priority),
                            category = parentTask?.category ?: task.category,
                            recordingId = recordingId,
                            parentTaskId = parentTaskId,
                            startDate = System.currentTimeMillis()
                        )
                    }
                    taskDao.insertAll(taskEntities)
                    AppLogger.i(TAG, "Tasks created", mapOf(
                        "count" to taskEntities.size,
                        "parentTaskId" to (parentTaskId ?: "root")
                    ))

                    // Inherit parent's tags on the recording if in sub-task mode
                    if (parentTask != null && recording.tags.isNullOrBlank()) {
                        val parentRecording = recordingDao.getById(parentTask.recordingId)
                        if (parentRecording?.tags != null) {
                            val mergedTags = buildSet {
                                addAll(parentRecording.tags.split(",").map { it.trim() })
                                addAll(analysis.tags)
                            }.joinToString(",")
                            recordingDao.updateAnalysis(
                                id = recordingId,
                                summary = analysis.summary,
                                category = analysis.category,
                                tags = mergedTags
                            )
                        }
                    }
                }

                enqueueTaskSync(recordingId)
                enqueueDriveSync(recordingId)
                Result.success()
            },
            onFailure = { error ->
                AppLogger.e(TAG, "Analysis failed", error, mapOf(
                    "recordingId" to recordingId,
                    "attempt" to runAttemptCount
                ))
                error.printStackTrace()
                if (runAttemptCount < 3) {
                    AppLogger.w(TAG, "Will retry")
                    Result.retry()
                } else {
                    AppLogger.e(TAG, "Max retries reached, giving up")
                    Result.failure()
                }
            }
        )
    }

    private fun parsePriority(value: String): TaskPriority = when (value.uppercase()) {
        "HIGH" -> TaskPriority.HIGH
        "LOW" -> TaskPriority.LOW
        else -> TaskPriority.MEDIUM
    }

    private fun enqueueTaskSync(recordingId: Long) {
        val refreshToken = prefs.getString(GoogleAuthManager.PREF_REFRESH_TOKEN, null)
        if (refreshToken.isNullOrBlank()) {
            AppLogger.w(TAG, "Google not signed in, skipping task sync", mapOf("recordingId" to recordingId))
            return
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<TaskSyncWorker>()
            .setInputData(workDataOf(TaskSyncWorker.KEY_RECORDING_ID to recordingId))
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30_000L, TimeUnit.MILLISECONDS)
            .addTag("task_sync_$recordingId")
            .build()

        WorkManager.getInstance(applicationContext).enqueue(request)
        AppLogger.i(TAG, "Task sync worker enqueued", mapOf("recordingId" to recordingId))
    }

    private fun enqueueDriveSync(recordingId: Long) {
        val driveToken = prefs.getString(DriveSyncWorker.PREF_DRIVE_ACCESS_TOKEN, null)
        if (driveToken.isNullOrBlank()) {
            AppLogger.w(TAG, "Drive token not configured, skipping sync", mapOf("recordingId" to recordingId))
            return
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<DriveSyncWorker>()
            .setInputData(workDataOf(DriveSyncWorker.KEY_RECORDING_ID to recordingId))
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30_000L, TimeUnit.MILLISECONDS)
            .addTag("drive_sync_$recordingId")
            .build()

        WorkManager.getInstance(applicationContext).enqueue(request)
        AppLogger.i(TAG, "Drive sync worker enqueued", mapOf("recordingId" to recordingId))
    }
}
