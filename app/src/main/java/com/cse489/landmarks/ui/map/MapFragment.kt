package com.cse489.landmarks.ui.map

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import coil.load
import com.cse489.landmarks.R
import com.cse489.landmarks.data.local.LandmarkEntity
import com.cse489.landmarks.databinding.DialogLandmarkDetailsBinding
import com.cse489.landmarks.databinding.FragmentMapBinding
import com.cse489.landmarks.ui.common.VisitHelper
import com.cse489.landmarks.util.Formatters
import com.cse489.landmarks.util.ScoreColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.Marker
import java.io.File
import java.util.Locale

/** Tab 1: OpenStreetMap (osmdroid) centred on Bangladesh with one coloured marker per landmark. */
class MapFragment : Fragment() {

    private var _binding: FragmentMapBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MapViewModel by viewModels()
    private val visitHelper = VisitHelper(this)

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        // osmdroid setup: identify the app to the tile server and keep tile cache in app storage
        // (cached tiles are also what lets the map show offline).
        val ctx = requireContext().applicationContext
        Configuration.getInstance().apply {
            userAgentValue = ctx.packageName
            osmdroidBasePath = File(ctx.cacheDir, "osmdroid")
            osmdroidTileCache = File(ctx.cacheDir, "osmdroid/tiles")
        }
        _binding = FragmentMapBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.map.apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(BANGLADESH_ZOOM)
            controller.setCenter(BANGLADESH_CENTER)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.landmarks.collect { showMarkers(it) }
            }
        }
    }

    /** Rebuilds all markers whenever the Room data changes. */
    private fun showMarkers(landmarks: List<LandmarkEntity>) {
        val map = binding.map
        map.overlays.removeAll { it is Marker }

        val scores = landmarks.mapNotNull { it.score }
        val min = scores.minOrNull()
        val max = scores.maxOrNull()

        val withLocation = landmarks.filter { it.lat != null && it.lon != null }
        for (landmark in withLocation) {
            val marker = Marker(map).apply {
                position = GeoPoint(landmark.lat!!, landmark.lon!!)
                title = landmark.title
                icon = pinIcon(ScoreColors.colorFor(landmark.score, min, max))
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                setOnMarkerClickListener { _, _ ->
                    showDetails(landmark, min, max)
                    true
                }
            }
            map.overlays.add(marker)
        }
        map.invalidate()

        binding.emptyText.isVisible = withLocation.isEmpty()
        binding.legendRange.text = if (min == null || max == null) "No scores yet"
        else String.format(Locale.US, "Score %.1f (red) → %.1f (green)", min, max)
    }

    private fun pinIcon(color: Int) =
        ContextCompat.getDrawable(requireContext(), R.drawable.ic_map_pin)!!.mutate().apply { setTint(color) }

    /** Marker click: details + Visit button. */
    private fun showDetails(landmark: LandmarkEntity, min: Double?, max: Double?) {
        val dialogBinding = DialogLandmarkDetailsBinding.inflate(layoutInflater)
        with(dialogBinding) {
            image.load(landmark.imageUrl) {
                placeholder(R.drawable.ic_image_placeholder)
                error(R.drawable.ic_image_placeholder)
            }
            score.text = Formatters.score(landmark.score)
            score.setTextColor(ScoreColors.colorFor(landmark.score, min, max))
            details.text = buildString {
                append("Visits: ${landmark.visitCount ?: "—"}\n")
                append("Avg distance: ${Formatters.distance(landmark.avgDistance)}\n")
                append("Location: ${Formatters.coords(landmark.lat, landmark.lon)}")
            }
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(landmark.title)
            .setView(dialogBinding.root)
            .setPositiveButton(R.string.visit) { _, _ -> visitHelper.visit(landmark) }
            .setNegativeButton("Close", null)
            .show()
    }

    override fun onResume() {
        super.onResume()
        binding.map.onResume()
    }

    override fun onPause() {
        binding.map.onPause()
        super.onPause()
    }

    override fun onDestroyView() {
        binding.map.onDetach()
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private val BANGLADESH_CENTER = GeoPoint(23.685, 90.356)
        private const val BANGLADESH_ZOOM = 7.0
    }
}
