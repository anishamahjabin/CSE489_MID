package com.cse489.landmarks.ui.add

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import coil.load
import com.cse489.landmarks.data.local.LandmarkEntity
import com.cse489.landmarks.databinding.FragmentAddViewBinding
import com.cse489.landmarks.ui.common.UiEvent
import com.cse489.landmarks.util.LocationHelper
import com.cse489.landmarks.util.showErrorDialog
import com.cse489.landmarks.util.toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Tab 4 "Add/View":
 *  - top: form to create a landmark (title, lat/lon auto-filled from GPS, image from Photo Picker)
 *  - below: current landmarks with Delete, and a "Deleted" section with Restore.
 */
class AddViewFragment : Fragment() {

    private var _binding: FragmentAddViewBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AddViewViewModel by viewModels()

    private val activeAdapter = ManageAdapter("Delete") { confirmDelete(it) }
    private val deletedAdapter = ManageAdapter("Restore") { viewModel.restore(it) }

    /** Android Photo Picker (falls back to the system file picker on old devices). */
    private val pickImage = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.selectedImage = uri
            showSelectedImage()
        }
    }

    private val locationPermission = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.any { it }) fillGpsLocation()
        else context?.toast("Location permission denied. Enter latitude/longitude manually.")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAddViewBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.activeList.layoutManager = LinearLayoutManager(requireContext())
        binding.activeList.adapter = activeAdapter
        binding.deletedList.layoutManager = LinearLayoutManager(requireContext())
        binding.deletedList.adapter = deletedAdapter

        binding.pickImageButton.setOnClickListener {
            pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        binding.gpsButton.setOnClickListener { requestGps() }
        binding.submitButton.setOnClickListener { submit() }
        showSelectedImage()

        // Auto-fetch GPS for a new entry the first time the form opens.
        if (savedInstanceState == null && binding.latInput.text.isNullOrBlank()) requestGps()

        observeViewModel()
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.active.collect {
                        activeAdapter.submitList(it)
                        binding.activeHeader.text = "Landmarks (${it.size})"
                        binding.activeEmpty.isVisible = it.isEmpty()
                    }
                }
                launch {
                    viewModel.deleted.collect {
                        deletedAdapter.submitList(it)
                        binding.deletedHeader.text = "Deleted (${it.size})"
                        binding.deletedEmpty.isVisible = it.isEmpty()
                    }
                }
                launch {
                    viewModel.busy.collect { busy ->
                        binding.progress.isVisible = busy
                        binding.submitButton.isEnabled = !busy
                    }
                }
                launch {
                    viewModel.events.collect { event ->
                        when (event) {
                            is UiEvent.Success -> requireContext().toast(event.message)
                            is UiEvent.Error -> requireContext().showErrorDialog(event.message)
                        }
                    }
                }
                launch { viewModel.created.collect { clearForm() } }
            }
        }
    }

    // ------------------------------------------------------------------ GPS

    private fun requestGps() {
        if (LocationHelper.hasPermission(requireContext())) fillGpsLocation()
        else locationPermission.launch(LocationHelper.PERMISSIONS)
    }

    private fun fillGpsLocation() {
        viewLifecycleOwner.lifecycleScope.launch {
            binding.gpsButton.isEnabled = false
            val location = LocationHelper.getCurrentLocation(requireContext())
            _binding ?: return@launch // view was destroyed while waiting
            binding.gpsButton.isEnabled = true
            if (location == null) {
                requireContext().toast("Could not get GPS location. Enter it manually.")
                return@launch
            }
            binding.latInput.setText(String.format(Locale.US, "%.6f", location.latitude))
            binding.lonInput.setText(String.format(Locale.US, "%.6f", location.longitude))
        }
    }

    // ------------------------------------------------------------------ form

    private fun showSelectedImage() {
        val uri = viewModel.selectedImage
        binding.preview.isVisible = uri != null
        if (uri != null) binding.preview.load(uri)
        binding.pickImageButton.text = if (uri == null) "Pick image" else "Change image"
    }

    /** Validates the form, then uploads (the ViewModel checks that we are online). */
    private fun submit() {
        binding.titleLayout.error = null
        binding.latLayout.error = null
        binding.lonLayout.error = null

        val title = binding.titleInput.text?.toString()?.trim().orEmpty()
        val lat = binding.latInput.text?.toString()?.trim()?.toDoubleOrNull()
        val lon = binding.lonInput.text?.toString()?.trim()?.toDoubleOrNull()

        var ok = true
        if (title.isEmpty()) { binding.titleLayout.error = "Title is required"; ok = false }
        if (lat == null || lat !in -90.0..90.0) { binding.latLayout.error = "Latitude must be -90 to 90"; ok = false }
        if (lon == null || lon !in -180.0..180.0) { binding.lonLayout.error = "Longitude must be -180 to 180"; ok = false }
        if (viewModel.selectedImage == null) {
            requireContext().showErrorDialog("Please pick an image for the landmark.", "Image required")
            ok = false
        }
        if (!ok) return

        viewModel.create(requireContext(), title, lat!!, lon!!)
    }

    private fun clearForm() {
        binding.titleInput.setText("")
        showSelectedImage()
    }

    private fun confirmDelete(landmark: LandmarkEntity) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Delete landmark?")
            .setMessage("\"${landmark.title}\" will be hidden. You can restore it from the Deleted section.")
            .setPositiveButton("Delete") { _, _ -> viewModel.delete(landmark) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.activeList.adapter = null
        binding.deletedList.adapter = null
        _binding = null
    }
}
