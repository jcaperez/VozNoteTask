package com.voznote.app.ui.screen.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.voznote.app.data.local.dao.TaskDao
import com.voznote.app.data.local.entity.TaskEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val taskDao: TaskDao
) : ViewModel() {

    private val _selectedMonth = MutableStateFlow(YearMonth.now())
    val selectedMonth: StateFlow<YearMonth> = _selectedMonth.asStateFlow()

    private val _selectedDay = MutableStateFlow<LocalDate?>(null)
    val selectedDay: StateFlow<LocalDate?> = _selectedDay.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val tasksForMonth: StateFlow<List<TaskEntity>> = _selectedMonth
        .flatMapLatest { month ->
            val zone = ZoneId.systemDefault()
            val startMs = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val endMs = month.atEndOfMonth().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
            taskDao.getTasksInRange(startMs, endMs)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tasksForSelectedDay: StateFlow<List<TaskEntity>> =
        combine(tasksForMonth, _selectedDay) { tasks, day ->
            if (day == null) return@combine emptyList()
            val zone = ZoneId.systemDefault()
            val dayStartMs = day.atStartOfDay(zone).toInstant().toEpochMilli()
            val dayEndMs = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
            tasks.filter { task ->
                val start = task.startDate
                val end = task.endDate
                // Task overlaps with the selected day
                (end == null && start in dayStartMs..dayEndMs) ||
                        (end != null && start <= dayEndMs && end >= dayStartMs)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun previousMonth() {
        _selectedMonth.value = _selectedMonth.value.minusMonths(1)
        _selectedDay.value = null
    }

    fun nextMonth() {
        _selectedMonth.value = _selectedMonth.value.plusMonths(1)
        _selectedDay.value = null
    }

    fun selectDay(day: LocalDate) {
        _selectedDay.value = if (_selectedDay.value == day) null else day
    }

    fun toggleCompleted(task: TaskEntity) {
        viewModelScope.launch {
            taskDao.setCompleted(task.id, !task.isCompleted)
        }
    }
}
