package com.voznote.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "recordings",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("categoryId")]
)
data class RecordingEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val filePath: String,
    val fileName: String,
    val durationMs: Long,
    val createdAt: Long,
    val fileSizeBytes: Long,
    val transcription: String? = null,
    val transcriptionStatus: TranscriptionStatus = TranscriptionStatus.PENDING,
    val summary: String? = null,
    val category: String? = null,
    val tags: String? = null, // Comma-separated tags
    val isFavorite: Boolean = false,
    val categoryId: Long? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val driveFileId: String? = null,
    val syncStatus: SyncStatus = SyncStatus.NOT_SYNCED
)

enum class TranscriptionStatus {
    PENDING,
    IN_PROGRESS,
    COMPLETED,
    FAILED
}

enum class SyncStatus {
    NOT_SYNCED,
    SYNCING,
    SYNCED,
    FAILED
}
