package com.voznote.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import com.voznote.app.data.local.entity.ResourceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ResourceDao {

    @Query("SELECT * FROM resources WHERE taskId = :taskId ORDER BY name ASC")
    fun getByTaskId(taskId: Long): Flow<List<ResourceEntity>>

    @Query("SELECT * FROM resources WHERE taskId = :taskId ORDER BY name ASC")
    suspend fun getByTaskIdList(taskId: Long): List<ResourceEntity>

    @Insert
    suspend fun insert(resource: ResourceEntity): Long

    @Delete
    suspend fun delete(resource: ResourceEntity)
}
