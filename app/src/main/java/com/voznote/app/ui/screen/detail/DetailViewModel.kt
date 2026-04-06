package com.voznote.app.ui.screen.detail

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.voznote.app.data.local.dao.RecordingDao
import com.voznote.app.data.local.dao.TaskDao
import com.voznote.app.data.local.entity.RecordingEntity
import com.voznote.app.data.local.entity.TaskEntity
import com.voznote.app.data.local.entity.TranscriptionStatus
import com.voznote.app.data.repository.RecordingRepository
import com.voznote.app.util.AppLogger
import com.voznote.app.worker.TranscriptionWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltViewModel
class DetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: RecordingRepository,
    private val recordingDao: RecordingDao,
    private val taskDao: TaskDao,
    @ApplicationContext private val appContext: Context
) : ViewModel() {

    private val recordingId: Long = savedStateHandle["recordingId"] ?: 0L

    private val _recording = MutableStateFlow<RecordingEntity?>(null)
    val recording: StateFlow<RecordingEntity?> = _recording.asStateFlow()

    val tasks: StateFlow<List<TaskEntity>> = taskDao.getTasksByRecording(recordingId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        loadRecording()
    }

    private fun loadRecording() {
        viewModelScope.launch {
            _recording.value = repository.getById(recordingId)
        }
    }

    fun toggleTaskCompleted(task: TaskEntity) {
        viewModelScope.launch {
            taskDao.setCompleted(task.id, !task.isCompleted)
        }
    }

    fun forceTranscription() {
        AppLogger.i("DetailViewModel", "Force transcription requested", mapOf("recordingId" to recordingId))
        viewModelScope.launch {
            // Reset status to PENDING
            recordingDao.updateTranscription(recordingId, null, TranscriptionStatus.PENDING)
            _recording.value = repository.getById(recordingId)
            AppLogger.d("DetailViewModel", "Status reset to PENDING", mapOf("recordingId" to recordingId))

            // Enqueue transcription worker
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequestBuilder<TranscriptionWorker>()
                .setInputData(workDataOf(TranscriptionWorker.KEY_RECORDING_ID to recordingId))
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30_000L, TimeUnit.MILLISECONDS)
                .addTag("transcription_force_$recordingId")
                .build()

            WorkManager.getInstance(appContext).enqueue(request)
            AppLogger.i("DetailViewModel", "Transcription worker enqueued (forced)", mapOf("recordingId" to recordingId))
        }
    }
}
