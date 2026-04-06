package com.voznote.app.ui.screen.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.voznote.app.data.local.dao.CategoryDao
import com.voznote.app.data.local.dao.ResourceDao
import com.voznote.app.data.local.dao.TaskDao
import com.voznote.app.data.local.entity.CategoryEntity
import com.voznote.app.data.local.entity.ResourceEntity
import com.voznote.app.data.local.entity.TaskEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TasksViewModel @Inject constructor(
    private val taskDao: TaskDao,
    private val resourceDao: ResourceDao,
    private val categoryDao: CategoryDao
) : ViewModel() {

    val rootTasks: StateFlow<List<TaskEntity>> = taskDao.getRootTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<CategoryEntity>> = categoryDao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun getSubTasks(parentId: Long): Flow<List<TaskEntity>> = taskDao.getSubTasks(parentId)

    fun getResources(taskId: Long): Flow<List<ResourceEntity>> = resourceDao.getByTaskId(taskId)

    fun toggleCompleted(task: TaskEntity) {
        viewModelScope.launch {
            taskDao.setCompleted(task.id, !task.isCompleted)
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            taskDao.delete(task)
        }
    }

    fun assignCategory(taskId: Long, category: String) {
        viewModelScope.launch {
            taskDao.updateCategory(taskId, category)
        }
    }

    fun addSubTask(parentId: Long, recordingId: Long, title: String) {
        viewModelScope.launch {
            val parentDepth = taskDao.getTaskDepth(parentId) ?: 0
            if (parentDepth >= 3) return@launch

            // Inherit category from parent
            val parent = taskDao.getById(parentId)
            val subTask = TaskEntity(
                title = title,
                recordingId = recordingId,
                parentTaskId = parentId,
                category = parent?.category ?: "general",
                startDate = System.currentTimeMillis()
            )
            taskDao.insert(subTask)
        }
    }

    fun addResource(taskId: Long, name: String) {
        viewModelScope.launch {
            resourceDao.insert(ResourceEntity(name = name, taskId = taskId))
        }
    }
}
