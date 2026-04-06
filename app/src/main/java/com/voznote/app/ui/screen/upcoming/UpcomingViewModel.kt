package com.voznote.app.ui.screen.upcoming

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.voznote.app.data.local.dao.TaskDao
import com.voznote.app.data.local.entity.TaskEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

@HiltViewModel
class UpcomingViewModel @Inject constructor(
    private val taskDao: TaskDao
) : ViewModel() {

    private val thresholdMs: Long = System.currentTimeMillis() + 7 * 24 * 60 * 60 * 1000L

    val groupedTasks: StateFlow<Map<String, List<TaskEntity>>> =
        taskDao.getUpcomingTasks(thresholdMs)
            .map { tasks -> groupTasks(tasks) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private fun groupTasks(tasks: List<TaskEntity>): Map<String, List<TaskEntity>> {
        val now = System.currentTimeMillis()

        val todayStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val tomorrowStart = todayStart + 24 * 60 * 60 * 1000L
        val dayAfterTomorrowStart = tomorrowStart + 24 * 60 * 60 * 1000L

        val overdue = mutableListOf<TaskEntity>()
        val today = mutableListOf<TaskEntity>()
        val tomorrow = mutableListOf<TaskEntity>()
        val thisWeek = mutableListOf<TaskEntity>()

        for (task in tasks) {
            val endDate = task.endDate ?: continue
            when {
                endDate < now -> overdue.add(task)
                endDate < tomorrowStart -> today.add(task)
                endDate < dayAfterTomorrowStart -> tomorrow.add(task)
                else -> thisWeek.add(task)
            }
        }

        val result = LinkedHashMap<String, List<TaskEntity>>()
        if (overdue.isNotEmpty()) result["Vencidas"] = overdue
        if (today.isNotEmpty()) result["Hoy"] = today
        if (tomorrow.isNotEmpty()) result["Ma\u00f1ana"] = tomorrow
        if (thisWeek.isNotEmpty()) result["Esta semana"] = thisWeek
        return result
    }

    fun toggleCompleted(task: TaskEntity) {
        viewModelScope.launch {
            taskDao.setCompleted(task.id, !task.isCompleted)
        }
    }
}
