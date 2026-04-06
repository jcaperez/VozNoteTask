package com.voznote.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.voznote.app.data.local.entity.RecordingEntity
import com.voznote.app.data.local.entity.SyncStatus
import com.voznote.app.data.local.entity.TranscriptionStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordingDao {

    @Query("SELECT * FROM recordings ORDER BY createdAt DESC")
    fun getAllRecordings(): Flow<List<RecordingEntity>>

    @Query("SELECT * FROM recordings WHERE id = :id")
    suspend fun getById(id: Long): RecordingEntity?

    @Insert
    suspend fun insert(recording: RecordingEntity): Long

    @Update
    suspend fun update(recording: RecordingEntity)

    @Delete
    suspend fun delete(recording: RecordingEntity)

    @Query("UPDATE recordings SET transcription = :text, transcriptionStatus = :status WHERE id = :id")
    suspend fun updateTranscription(id: Long, text: String?, status: TranscriptionStatus)

    @Query("UPDATE recordings SET summary = :summary, category = :category, tags = :tags WHERE id = :id")
    suspend fun updateAnalysis(id: Long, summary: String?, category: String?, tags: String?)

    @Query("UPDATE recordings SET driveFileId = :driveId, syncStatus = :status WHERE id = :id")
    suspend fun updateSyncStatus(id: Long, driveId: String?, status: SyncStatus)

    @Query("SELECT COUNT(*) FROM recordings")
    suspend fun getCount(): Int

    @Query("UPDATE recordings SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun updateFavorite(id: Long, isFavorite: Boolean)

    @Query("UPDATE recordings SET tags = :tags WHERE id = :id")
    suspend fun updateTags(id: Long, tags: String?)

    @Query("SELECT DISTINCT tags FROM recordings WHERE tags IS NOT NULL AND tags != ''")
    fun getAllTags(): Flow<List<String>>

    @Query("UPDATE recordings SET categoryId = :categoryId WHERE id = :id")
    suspend fun updateCategoryId(id: Long, categoryId: Long?)

    @Query("UPDATE recordings SET latitude = :lat, longitude = :lng WHERE id = :id")
    suspend fun updateLocation(id: Long, lat: Double?, lng: Double?)

    @Query("DELETE FROM recordings WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("SELECT * FROM recordings WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<RecordingEntity>
}
