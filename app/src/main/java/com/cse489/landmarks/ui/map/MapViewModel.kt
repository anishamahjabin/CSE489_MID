package com.cse489.landmarks.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cse489.landmarks.ServiceLocator
import com.cse489.landmarks.data.local.LandmarkEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class MapViewModel : ViewModel() {
    /** Visible (not deleted) landmarks straight from Room. */
    val landmarks: StateFlow<List<LandmarkEntity>> = ServiceLocator.repository.activeLandmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
