package com.cse489.landmarks.ui.landmarks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cse489.landmarks.ServiceLocator
import com.cse489.landmarks.data.local.LandmarkEntity
import com.cse489.landmarks.ui.common.UiEvent
import com.cse489.landmarks.util.toUserMessage
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the list screen shows: the filtered/sorted items plus how many exist in total. */
data class LandmarkListState(val items: List<LandmarkEntity>, val totalCount: Int)

class LandmarksViewModel : ViewModel() {

    private val repository = ServiceLocator.repository

    private val sortDescending = MutableStateFlow(true)   // highest score first by default
    private val minScore = MutableStateFlow<Double?>(null) // null = no filter
    val isSortDescending: StateFlow<Boolean> = sortDescending.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    /** Room data + sort + filter, recomputed whenever any of them changes. */
    val state: StateFlow<LandmarkListState> =
        combine(repository.activeLandmarks, sortDescending, minScore) { all, desc, min ->
            val filtered = if (min == null) all else all.filter { (it.score ?: Double.NEGATIVE_INFINITY) >= min }
            // Landmarks without a score always go to the bottom.
            val withScore = filtered.filter { it.score != null }
            val noScore = filtered.filter { it.score == null }
            val sorted = if (desc) withScore.sortedByDescending { it.score } else withScore.sortedBy { it.score }
            LandmarkListState(sorted + noScore, all.size)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LandmarkListState(emptyList(), 0))

    fun toggleSort() { sortDescending.value = !sortDescending.value }

    fun setMinScore(value: Double?) { minScore.value = value }

    /** Pull-to-refresh. */
    fun refresh() = viewModelScope.launch {
        // Offline: keep showing the cache and say so, instead of an error dialog.
        if (!ServiceLocator.networkMonitor.checkNow()) {
            _events.send(UiEvent.Success("Offline: showing cached landmarks"))
            _refreshing.value = false
            return@launch
        }
        _refreshing.value = true
        try {
            repository.refreshLandmarks()
            _events.send(UiEvent.Success("Landmarks updated"))
        } catch (e: Exception) {
            _events.send(UiEvent.Error(e.toUserMessage()))
        } finally {
            _refreshing.value = false
        }
    }
}
