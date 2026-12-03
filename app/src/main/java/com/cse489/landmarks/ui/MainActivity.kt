package com.cse489.landmarks.ui

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.setupActionBarWithNavController
import androidx.navigation.ui.setupWithNavController
import com.cse489.landmarks.R
import com.cse489.landmarks.data.local.VisitEntity
import com.cse489.landmarks.data.remote.ApiConfig
import com.cse489.landmarks.databinding.ActivityMainBinding
import com.cse489.landmarks.ui.common.UiEvent
import com.cse489.landmarks.util.Formatters
import com.cse489.landmarks.util.showErrorDialog
import com.cse489.landmarks.util.snackbar
import kotlinx.coroutines.launch

/** Hosts the 4 tabs (Map, Landmarks, Activity, Add/View) with a BottomNavigationView. */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)

        // Edge-to-edge: the green toolbar extends under the status bar (so the white status
        // icons stay readable) and the content stays above the keyboard.
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.updatePadding(left = bars.left, right = bars.right, bottom = ime.bottom)
            binding.toolbar.updatePadding(top = bars.top)
            insets
        }

        // Navigation: each bottom tab is a top-level destination (no back arrow).
        val navHost = supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment
        val navController = navHost.navController
        val topLevel = AppBarConfiguration(
            setOf(R.id.mapFragment, R.id.landmarksFragment, R.id.activityFragment, R.id.addViewFragment)
        )
        setupActionBarWithNavController(navController, topLevel)
        binding.bottomNav.setupWithNavController(navController)

        observeViewModel()

        // Friendly reminder for the developer/marker if the key placeholder was not replaced.
        if (savedInstanceState == null && ApiConfig.isKeyMissing) {
            showErrorDialog(
                "No API key was built into the app. Add the line landmark.apiKey=YOUR_KEY " +
                    "to local.properties and rebuild. Requests will fail with HTTP 403.",
                "API key missing"
            )
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                // Offline banner
                launch {
                    viewModel.isOnline.collect { online -> binding.offlineBanner.isVisible = !online }
                }
                // Visit results written by the worker: show each one exactly once.
                launch {
                    viewModel.unshownResults.collect { results ->
                        results.forEach { showVisitResult(it) }
                    }
                }
                // General messages from the first load / reconnect refresh
                launch {
                    viewModel.events.collect { event ->
                        when (event) {
                            is UiEvent.Success -> binding.navHost.snackbar(event.message)
                            is UiEvent.Error -> showErrorDialog(event.message)
                        }
                    }
                }
            }
        }
    }

    private fun showVisitResult(visit: VisitEntity) {
        if (!viewModel.consumeResult(visit.localId)) return // already shown
        if (visit.status == VisitEntity.STATUS_DONE) {
            binding.navHost.snackbar(
                "Visit to ${visit.landmarkTitle} complete. Distance: ${Formatters.distance(visit.distance)}"
            )
        } else {
            showErrorDialog(
                visit.errorMessage ?: "The visit could not be completed.",
                "Visit to ${visit.landmarkTitle} failed"
            )
        }
    }
}
