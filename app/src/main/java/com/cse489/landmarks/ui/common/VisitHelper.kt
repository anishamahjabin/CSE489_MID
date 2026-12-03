package com.cse489.landmarks.ui.common

import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.cse489.landmarks.ServiceLocator
import com.cse489.landmarks.data.local.LandmarkEntity
import com.cse489.landmarks.util.LocationHelper
import com.cse489.landmarks.util.showErrorDialog
import com.cse489.landmarks.util.toast
import kotlinx.coroutines.launch

/**
 * Shared "Visit" flow used by the Landmarks list and the Map:
 *  1. make sure we have location permission (ask at runtime if needed)
 *  2. get the current GPS position
 *  3. save the visit in Room as QUEUED and enqueue the WorkManager job
 * The distance arrives later from the worker; MainActivity shows the result once.
 *
 * Must be created as a Fragment property (before onCreate) because it registers
 * a permission launcher.
 */
class VisitHelper(private val fragment: Fragment) {

    private var waitingLandmark: LandmarkEntity? = null

    private val permissionLauncher = fragment.registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val landmark = waitingLandmark
        waitingLandmark = null
        if (landmark == null) return@registerForActivityResult
        if (result.values.any { it }) {
            visitWithLocation(landmark)
        } else {
            fragment.context?.showErrorDialog(
                "Location permission is required to visit a landmark.", "Permission denied"
            )
        }
    }

    fun visit(landmark: LandmarkEntity) {
        if (LocationHelper.hasPermission(fragment.requireContext())) {
            visitWithLocation(landmark)
        } else {
            waitingLandmark = landmark
            permissionLauncher.launch(LocationHelper.PERMISSIONS)
        }
    }

    private fun visitWithLocation(landmark: LandmarkEntity) {
        val context = fragment.requireContext().applicationContext
        fragment.lifecycleScope.launch {
            context.toast("Getting your location…")
            val location = LocationHelper.getCurrentLocation(context)
            if (location == null) {
                fragment.context?.showErrorDialog(
                    "Could not get your GPS location. Turn on location services and try again.",
                    "Location unavailable"
                )
                return@launch
            }
            ServiceLocator.repository.queueVisit(landmark, location.latitude, location.longitude)
            val online = ServiceLocator.networkMonitor.checkNow()
            context.toast(
                if (online) "Visit sent for ${landmark.title}. Waiting for the result…"
                else "Offline: visit queued. It will sync when you're back online."
            )
        }
    }
}
