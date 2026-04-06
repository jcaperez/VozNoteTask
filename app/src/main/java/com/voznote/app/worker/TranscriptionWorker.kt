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
import com.voznote.app.data.local.entity.TranscriptionStatus
import com.voznote.app.data.remote.whisper.WhisperApiService
import com.voznote.app.util.AppLogger
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.File
import java.util.concurrent.TimeUnit

@HiltWorker
class TranscriptionWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val whisperApi: WhisperApiService,
    private val recordingDao: RecordingDao,
    private val prefs: SharedPreferences
) : CoroutineWorker(appContext, params) {

    companion object {
        private const val TAG = "TranscriptionWorker"
        const val KEY_RECORDING_ID = "recording_id"
        const val KEY_PARENT_TASK_ID = "parent_task_id"
        const val PREF_WHISPER_API_KEY = "whisper_api_key"
    }

    override suspend fun doWork(): Result {
        val recordingId = inputData.getLong(KEY_RECORDING_ID, 0L)
        AppLogger.i(TAG, "Worker started", mapOf("recordingId" to recordingId, "attempt" to runAttemptCount))

        if (recordingId == 0L) {
            AppLogger.e(TAG, "Invalid recordingId: 0")
            return Result.failure()
        }

        val apiKey = prefs.getString(PREF_WHISPER_API_KEY, null)
        if (apiKey.isNullOrBlank()) {
            AppLogger.e(TAG, "Whisper API key not configured")
            return Result.failure()
        }
        AppLogger.d(TAG, "API key present")

        val recording = recordingDao.getById(recordingId)
        if (recording == null) {
            AppLogger.e(TAG, "Recording not found in DB", data = mapOf("recordingId" to recordingId))
            return Result.failure()
        }

        val audioFile = File(recording.filePath)
        if (!audioFile.exists()) {
            AppLogger.e(TAG, "Audio file not found", data = mapOf("path" to recording.filePath))
            return Result.failure()
        }
        AppLogger.d(TAG, "Audio file validated", mapOf(
            "path" to audioFile.absolutePath,
            "size" to audioFile.length(),
            "fileName" to audioFile.name
        ))

        // Marcar como en progreso
        recordingDao.updateTranscription(recordingId, null, TranscriptionStatus.IN_PROGRESS)
        AppLogger.i(TAG, "Status set to IN_PROGRESS, calling Whisper API")

        val language = prefs.getString("recording_language", "es") ?: "es"
        AppLogger.d(TAG, "Whisper config", mapOf("language" to language, "model" to "whisper-1"))

        val result = whisperApi.transcribe(audioFile, apiKey, language)

        return result.fold(
            onSuccess = { text ->
                AppLogger.i(TAG, "Transcription successful", mapOf(
                    "recordingId" to recordingId,
                    "textLength" to text.length,
                    "preview" to text.take(100)
                ))
                recordingDao.updateTranscription(recordingId, text, TranscriptionStatus.COMPLETED)
                enqueueAnalysis(recordingId)
                Result.success()
            },
            onFailure = { error ->
                AppLogger.e(TAG, "Transcription failed", error, mapOf(
                    "recordingId" to recordingId,
                    "attempt" to runAttemptCount
                ))
                error.printStackTrace()
                recordingDao.updateTranscription(
                    recordingId,
                    "Error: ${error.message}",
                    TranscriptionStatus.FAILED
                )
                if (runAttemptCount < 3) {
                    AppLogger.w(TAG, "Will retry", mapOf("nextAttempt" to runAttemptCount + 1))
                    Result.retry()
                } else {
                    AppLogger.e(TAG, "Max retries reached, giving up")
                    Result.failure()
                }
            }
        )
    }

    private fun enqueueAnalysis(recordingId: Long) {
        val claudeKey = prefs.getString(AnalysisWorker.PREF_CLAUDE_API_KEY, null)
        if (claudeKey.isNullOrBlank()) {
            AppLogger.w(TAG, "Claude API key not configured, skipping analysis", mapOf("recordingId" to recordingId))
            return
        }

        val parentTaskId = inputData.getLong(KEY_PARENT_TASK_ID, -1L)

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val dataBuilder = androidx.work.Data.Builder()
            .putLong(AnalysisWorker.KEY_RECORDING_ID, recordingId)
        if (parentTaskId > 0) {
            dataBuilder.putLong(AnalysisWorker.KEY_PARENT_TASK_ID, parentTaskId)
        }

        val request = OneTimeWorkRequestBuilder<AnalysisWorker>()
            .setInputData(dataBuilder.build())
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30_000L, TimeUnit.MILLISECONDS)
            .addTag("analysis_$recordingId")
            .build()

        WorkManager.getInstance(applicationContext).enqueue(request)
        AppLogger.i(TAG, "Analysis worker enqueued", mapOf("recordingId" to recordingId))
    }
}
