package com.cse489.landmarks.ui.add

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cse489.landmarks.ServiceLocator
import com.cse489.landmarks.data.local.LandmarkEntity
import com.cse489.landmarks.ui.common.UiEvent
import com.cse489.landmarks.util.ImageCompressor
import com.cse489.landmarks.util.toUserMessage
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Tab 4: create a landmark, and delete/restore existing ones. These need internet. */
class AddViewViewModel : ViewModel() {

    private val repository = ServiceLocator.repository
    private val network = ServiceLocator.networkMonitor

    val active: StateFlow<List<LandmarkEntity>> = repository.activeLandmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val deleted: StateFlow<List<LandmarkEntity>> = repository.deletedLandmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The picked image survives rotation because it lives in the ViewModel. */
    var selectedImage: Uri? = null

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    /** Event sent after a successful upload so the screen can clear the form. */
    private val _created = Channel<Unit>(Channel.BUFFERED)
    val created = _created.receiveAsFlow()

    fun create(context: Context, title: String, lat: Double, lon: Double) {
        val image = selectedImage ?: return
        runOnline("Landmark \"$title\" added") {
            val jpeg = ImageCompressor.compress(context.applicationContext, image)
            repository.createLandmark(title, lat, lon, jpeg)
            selectedImage = null
            _created.send(Unit)
        }
    }

    fun delete(landmark: LandmarkEntity) =
        runOnline("\"${landmark.title}\" deleted") { repository.deleteLandmark(landmark.id) }

    fun restore(landmark: LandmarkEntity) =
        runOnline("\"${landmark.title}\" restored") { repository.restoreLandmark(landmark.id) }

    /** Runs a server action: refuses offline, shows a spinner, reports success or error. */
    private fun runOnline(successMessage: String, action: suspend () -> Unit) {
        if (_busy.value) return
        viewModelScope.launch {
            if (!network.checkNow()) {
                _events.send(UiEvent.Error("You are offline. This action needs an internet connection."))
                return@launch
            }
            _busy.value = true
            try {
                action()
                _events.send(UiEvent.Success(successMessage))
            } catch (e: Exception) {
                _events.send(UiEvent.Error(e.toUserMessage()))
            } finally {
                _busy.value = false
            }
        }
    }
}
