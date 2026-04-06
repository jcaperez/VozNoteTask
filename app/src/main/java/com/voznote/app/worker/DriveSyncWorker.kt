package com.voznote.app.worker

import android.content.Context
import android.content.SharedPreferences
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.voznote.app.data.local.dao.RecordingDao
import com.voznote.app.data.local.entity.SyncStatus
import com.voznote.app.data.remote.drive.DriveApiService
import com.voznote.app.data.remote.google.GoogleAuthManager
import com.voznote.app.util.AppLogger
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.File

@HiltWorker
class DriveSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val driveApi: DriveApiService,
    private val recordingDao: RecordingDao,
    private val prefs: SharedPreferences,
    private val googleAuth: GoogleAuthManager
) : CoroutineWorker(appContext, params) {

    companion object {
        private const val TAG = "DriveSyncWorker"
        const val KEY_RECORDING_ID = "recording_id"
        const val PREF_DRIVE_ACCESS_TOKEN = "drive_access_token"
    }

    override suspend fun doWork(): Result {
        val recordingId = inputData.getLong(KEY_RECORDING_ID, 0L)
        AppLogger.i(TAG, "Worker started", mapOf("recordingId" to recordingId, "attempt" to runAttemptCount))

        if (recordingId == 0L) {
            AppLogger.e(TAG, "Invalid recordingId: 0")
            return Result.failure()
        }

        // Try to get a fresh token via GoogleAuthManager, fallback to manual token
        val accessToken = googleAuth.getValidAccessToken()
            ?: prefs.getString(PREF_DRIVE_ACCESS_TOKEN, null)
        if (accessToken.isNullOrBlank()) {
            AppLogger.e(TAG, "Drive access token not configured")
            return Result.failure()
        }

        val recording = recordingDao.getById(recordingId)
        if (recording == null) {
            AppLogger.e(TAG, "Recording not found", data = mapOf("recordingId" to recordingId))
            return Result.failure()
        }

        val audioFile = File(recording.filePath)
        if (!audioFile.exists()) {
            AppLogger.e(TAG, "Audio file not found", data = mapOf("path" to recording.filePath))
            return Result.failure()
        }

        recordingDao.updateSyncStatus(recordingId, null, SyncStatus.SYNCING)
        AppLogger.i(TAG, "Getting/creating Drive folder")

        val folderResult = driveApi.getOrCreateFolder(accessToken)
        val folderId = folderResult.getOrElse { error ->
            AppLogger.e(TAG, "Failed to get/create folder", error)
            error.printStackTrace()
            recordingDao.updateSyncStatus(recordingId, null, SyncStatus.FAILED)
            return if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
        AppLogger.d(TAG, "Folder ready", mapOf("folderId" to folderId))

        AppLogger.i(TAG, "Uploading file", mapOf("fileName" to audioFile.name, "size" to audioFile.length()))
        val uploadResult = driveApi.uploadFile(audioFile, folderId, accessToken)

        return uploadResult.fold(
            onSuccess = { driveFileId ->
                AppLogger.i(TAG, "Upload successful", mapOf("driveFileId" to driveFileId, "recordingId" to recordingId))
                recordingDao.updateSyncStatus(recordingId, driveFileId, SyncStatus.SYNCED)
                Result.success()
            },
            onFailure = { error ->
                AppLogger.e(TAG, "Upload failed", error, mapOf("recordingId" to recordingId))
                error.printStackTrace()
                recordingDao.updateSyncStatus(recordingId, null, SyncStatus.FAILED)
                if (runAttemptCount < 3) Result.retry() else Result.failure()
            }
        )
    }
}
