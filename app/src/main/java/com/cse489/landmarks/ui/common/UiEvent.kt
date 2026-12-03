package com.cse489.landmarks.ui.common

/** One-time messages sent from a ViewModel to its screen. */
sealed class UiEvent {
    data class Success(val message: String) : UiEvent()   // shown as Toast/Snackbar
    data class Error(val message: String) : UiEvent()     // shown as a dialog
}
