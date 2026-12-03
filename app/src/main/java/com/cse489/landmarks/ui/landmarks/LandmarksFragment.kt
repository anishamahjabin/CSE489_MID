package com.cse489.landmarks.ui.landmarks

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.cse489.landmarks.data.local.LandmarkEntity
import com.cse489.landmarks.databinding.FragmentLandmarksBinding
import com.cse489.landmarks.ui.common.UiEvent
import com.cse489.landmarks.util.showErrorDialog
import com.cse489.landmarks.util.snackbar
import kotlinx.coroutines.launch

/** Tab 2: list of landmarks with sort, min-score filter, pull-to-refresh and Visit. */
class LandmarksFragment : Fragment() {

    private var _binding: FragmentLandmarksBinding? = null
    private val binding get() = _binding!!
    private val viewModel: LandmarksViewModel by viewModels()
    private val adapter = LandmarkAdapter(onVisit = ::onVisitClicked)

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentLandmarksBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.recycler.layoutManager = LinearLayoutManager(requireContext())
        binding.recycler.adapter = adapter

        binding.swipeRefresh.setOnRefreshListener { viewModel.refresh() }
        // The RecyclerView is inside a FrameLayout, so tell SwipeRefresh how to check scrolling.
        binding.swipeRefresh.setOnChildScrollUpCallback { _, _ -> binding.recycler.canScrollVertically(-1) }

        binding.sortButton.setOnClickListener { viewModel.toggleSort() }
        binding.minScoreInput.doAfterTextChanged { text ->
            // Empty or invalid text = no filter.
            viewModel.setMinScore(text?.toString()?.trim()?.toDoubleOrNull())
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.state.collect { state ->
                        adapter.submitList(state.items)
                        binding.emptyText.isVisible = state.items.isEmpty()
                        binding.countText.text = "Showing ${state.items.size} of ${state.totalCount}"
                    }
                }
                launch {
                    viewModel.isSortDescending.collect { desc ->
                        binding.sortButton.text = if (desc) "Score: high → low" else "Score: low → high"
                    }
                }
                launch { viewModel.refreshing.collect { binding.swipeRefresh.isRefreshing = it } }
                launch {
                    viewModel.events.collect { event ->
                        when (event) {
                            is UiEvent.Success -> binding.root.snackbar(event.message)
                            is UiEvent.Error -> requireContext().showErrorDialog(event.message)
                        }
                    }
                }
            }
        }
    }

    private fun onVisitClicked(landmark: LandmarkEntity) {
        // Wired to the visit flow in Phase 3.
        binding.root.snackbar("Visit: ${landmark.title}")
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.recycler.adapter = null
        _binding = null
    }
}
