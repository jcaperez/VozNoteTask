package com.voznote.app.ui.screen.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.voznote.app.data.local.dao.RecordingDao
import com.voznote.app.data.local.entity.RecordingEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class MapViewModel @Inject constructor(
    recordingDao: RecordingDao
) : ViewModel() {

    val recordings: StateFlow<List<RecordingEntity>> = recordingDao.getAllRecordings()
        .map { list -> list.filter { it.latitude != null && it.longitude != null } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}
