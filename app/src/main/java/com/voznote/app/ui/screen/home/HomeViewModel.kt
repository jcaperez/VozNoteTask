package com.voznote.app.ui.screen.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.voznote.app.data.local.dao.CategoryDao
import com.voznote.app.data.local.dao.RecordingDao
import com.voznote.app.data.local.entity.CategoryEntity
import com.voznote.app.data.local.entity.RecordingEntity
import com.voznote.app.data.repository.RecordingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class SortOrder { NEWEST_FIRST, OLDEST_FIRST }

enum class FilterMode { ALL, FAVORITES, TAG, CATEGORY }

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: RecordingRepository,
    private val recordingDao: RecordingDao,
    private val categoryDao: CategoryDao
) : ViewModel() {

    private val _sortOrder = MutableStateFlow(SortOrder.NEWEST_FIRST)
    val sortOrder: StateFlow<SortOrder> = _sortOrder.asStateFlow()

    private val _filterMode = MutableStateFlow(FilterMode.ALL)
    val filterMode: StateFlow<FilterMode> = _filterMode.asStateFlow()

    private val _selectedTag = MutableStateFlow<String?>(null)
    val selectedTag: StateFlow<String?> = _selectedTag.asStateFlow()

    private val _selectedCategoryId = MutableStateFlow<Long?>(null)
    val selectedCategoryId: StateFlow<Long?> = _selectedCategoryId.asStateFlow()

    // Selection mode
    private val _selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedIds: StateFlow<Set<Long>> = _selectedIds.asStateFlow()
    val isSelectionMode: StateFlow<Boolean> = _selectedIds
        .map { it.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val categories: StateFlow<List<CategoryEntity>> = categoryDao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTags: StateFlow<List<String>> = repository.getAllTags()
        .map { rawTags ->
            rawTags.flatMap { it.split(",") }
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .sorted()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recordings: StateFlow<List<RecordingEntity>> = combine(
        repository.getAllRecordings(),
        _sortOrder,
        _filterMode,
        _selectedTag,
        _selectedCategoryId
    ) { args ->
        val allRecordings = args[0] as List<RecordingEntity>
        val sort = args[1] as SortOrder
        val filter = args[2] as FilterMode
        val tag = args[3] as String?
        val catId = args[4] as Long?

        val filtered = when (filter) {
            FilterMode.ALL -> allRecordings
            FilterMode.FAVORITES -> allRecordings.filter { it.isFavorite }
            FilterMode.TAG -> {
                if (tag != null) {
                    allRecordings.filter { rec ->
                        rec.tags?.split(",")?.map { it.trim() }?.contains(tag) == true
                    }
                } else allRecordings
            }
            FilterMode.CATEGORY -> {
                if (catId != null) allRecordings.filter { it.categoryId == catId }
                else allRecordings
            }
        }
        when (sort) {
            SortOrder.NEWEST_FIRST -> filtered.sortedByDescending { it.createdAt }
            SortOrder.OLDEST_FIRST -> filtered.sortedBy { it.createdAt }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun toggleSortOrder() {
        _sortOrder.value = when (_sortOrder.value) {
            SortOrder.NEWEST_FIRST -> SortOrder.OLDEST_FIRST
            SortOrder.OLDEST_FIRST -> SortOrder.NEWEST_FIRST
        }
    }

    fun setFilter(mode: FilterMode, tag: String? = null, categoryId: Long? = null) {
        _filterMode.value = mode
        _selectedTag.value = tag
        _selectedCategoryId.value = categoryId
    }

    fun deleteRecording(recording: RecordingEntity) {
        viewModelScope.launch {
            repository.delete(recording)
        }
    }

    fun toggleFavorite(recording: RecordingEntity) {
        viewModelScope.launch {
            repository.toggleFavorite(recording)
        }
    }

    fun assignCategory(recordingId: Long, categoryId: Long?) {
        viewModelScope.launch {
            recordingDao.updateCategoryId(recordingId, categoryId)
        }
    }

    fun addTag(recordingId: Long, currentTags: String?, newTag: String) {
        viewModelScope.launch {
            val tagList = currentTags?.split(",")?.map { it.trim() }?.toMutableList() ?: mutableListOf()
            if (!tagList.contains(newTag.trim())) {
                tagList.add(newTag.trim())
            }
            repository.updateTags(recordingId, tagList.joinToString(","))
        }
    }

    fun removeTag(recordingId: Long, currentTags: String?, tagToRemove: String) {
        viewModelScope.launch {
            val tagList = currentTags?.split(",")?.map { it.trim() }?.toMutableList() ?: return@launch
            tagList.remove(tagToRemove.trim())
            repository.updateTags(recordingId, tagList.ifEmpty { null }?.joinToString(","))
        }
    }

    // Selection mode
    fun toggleSelection(id: Long) {
        _selectedIds.value = _selectedIds.value.let {
            if (id in it) it - id else it + id
        }
    }

    fun selectAll() {
        _selectedIds.value = recordings.value.map { it.id }.toSet()
    }

    fun clearSelection() {
        _selectedIds.value = emptySet()
    }

    fun deleteSelected() {
        viewModelScope.launch {
            val ids = _selectedIds.value.toList()
            repository.deleteMultiple(ids)
            _selectedIds.value = emptySet()
        }
    }
}
