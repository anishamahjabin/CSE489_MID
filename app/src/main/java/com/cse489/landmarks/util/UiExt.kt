package com.cse489.landmarks.util

import android.content.Context
import android.view.View
import android.widget.Toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar

/* Shared UI helpers: Toast/Snackbar for success, dialogs for errors (requirement 9). */

fun Context.toast(message: String) =
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

fun View.snackbar(message: String) =
    Snackbar.make(this, message, Snackbar.LENGTH_LONG).show()

fun Context.showErrorDialog(message: String, title: String = "Error") {
    MaterialAlertDialogBuilder(this)
        .setTitle(title)
        .setMessage(message)
        .setPositiveButton("OK", null)
        .show()
}
