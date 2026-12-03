package com.cse489.landmarks.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cse489.landmarks.ServiceLocator
import com.cse489.landmarks.ui.common.UiEvent
import com.cse489.landmarks.util.isNetworkProblem
import com.cse489.landmarks.util.toUserMessage
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * Activity-level ViewModel: first data load, online/offline state and
 * auto-refresh when the connection comes back.
 */
class MainViewModel : ViewModel() {

    private val repository = ServiceLocator.repository
    private val network = ServiceLocator.networkMonitor

    val isOnline: StateFlow<Boolean> = network.isOnline
    val unshownResults = repository.unshownResults

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        refresh(initial = true)
        // When we go from offline -> online, refresh the cache and resume the visit queue.
        // (WorkManager also starts the worker by itself because of its CONNECTED constraint.)
        viewModelScope.launch {
            isOnline.drop(1).filter { it }.collect {
                refresh(initial = false)
                repository.resumePendingWork()
            }
        }
    }

    private fun refresh(initial: Boolean) = viewModelScope.launch {
        if (!network.checkNow()) {
            if (initial) _events.send(UiEvent.Success("Offline: showing cached landmarks"))
            return@launch
        }
        try {
            repository.refreshLandmarks()
            if (!initial) _events.send(UiEvent.Success("Back online: landmarks updated"))
        } catch (e: Exception) {
            // Network blips are expected (cache is still shown); real API errors get a dialog.
            if (e.isNetworkProblem()) {
                _events.send(UiEvent.Success("Could not refresh: ${e.toUserMessage()}"))
            } else {
                _events.send(UiEvent.Error(e.toUserMessage()))
            }
        }
    }

    // In-memory guard: Room may emit the same row again before the "shown" update is saved.
    private val handledResultIds = mutableSetOf<Long>()

    /** Returns true only the first time for a visit, and persists resultShown = 1. */
    fun consumeResult(localId: Long): Boolean {
        if (!handledResultIds.add(localId)) return false
        viewModelScope.launch { repository.markResultShown(localId) }
        return true
    }
}
