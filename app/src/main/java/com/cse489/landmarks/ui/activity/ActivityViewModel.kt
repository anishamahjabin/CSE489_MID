package com.cse489.landmarks.ui.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cse489.landmarks.ServiceLocator
import com.cse489.landmarks.data.local.VisitEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class ActivityViewModel : ViewModel() {
    /** Visit history from Room, newest first (ordered in the DAO query). */
    val visits: StateFlow<List<VisitEntity>> = ServiceLocator.repository.visits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
