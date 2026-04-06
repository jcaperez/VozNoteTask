package com.voznote.app.data.repository

import com.voznote.app.data.local.dao.RecordingDao
import com.voznote.app.data.local.entity.RecordingEntity
import kotlinx.coroutines.flow.Flow
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecordingRepository @Inject constructor(
    private val recordingDao: RecordingDao
) {

    fun getAllRecordings(): Flow<List<RecordingEntity>> =
        recordingDao.getAllRecordings()

    suspend fun getById(id: Long): RecordingEntity? =
        recordingDao.getById(id)

    suspend fun insert(recording: RecordingEntity): Long =
        recordingDao.insert(recording)

    suspend fun delete(recording: RecordingEntity) {
        // Eliminar archivo fisico
        val file = File(recording.filePath)
        if (file.exists()) file.delete()
        // Eliminar de BD (las tareas se borran en cascada)
        recordingDao.delete(recording)
    }

    suspend fun deleteMultiple(ids: List<Long>) {
        val recordings = recordingDao.getByIds(ids)
        recordings.forEach { rec ->
            val file = File(rec.filePath)
            if (file.exists()) file.delete()
        }
        recordingDao.deleteByIds(ids)
    }

    suspend fun toggleFavorite(recording: RecordingEntity) {
        recordingDao.updateFavorite(recording.id, !recording.isFavorite)
    }

    suspend fun updateTags(id: Long, tags: String?) {
        recordingDao.updateTags(id, tags)
    }

    fun getAllTags(): Flow<List<String>> = recordingDao.getAllTags()
}
