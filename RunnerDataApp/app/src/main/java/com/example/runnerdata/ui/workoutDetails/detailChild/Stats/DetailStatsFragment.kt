package com.example.runnerdata.ui.workoutDetails.detailChild.Stats

import android.os.Bundle
import android.util.Log
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.runnerdata.data.model.WorkoutStats
import com.example.runnerdata.databinding.FragmentDetailStatsBinding
import com.example.runnerdata.ui.workoutDetails.WorkoutDetailViewModel
import com.example.runnerdata.util.collectInLifecycle
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.DecimalFormat

@AndroidEntryPoint
class DetailStatsFragment : Fragment() {
    private var _binding: FragmentDetailStatsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: StatsViewModel by viewModels()
    private val sharedViewModel: WorkoutDetailViewModel by viewModels(
        ownerProducer = {
           requireParentFragment().requireParentFragment()
        }
    )
    private val decimalFormat = DecimalFormat("#.##")


    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentDetailStatsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Log.d("DetailStatsFragment", "Child's shared VM instance: ${sharedViewModel.hashCode()}")
        Log.d("DetailStatsFragment", "onViewCreated: Setting up observer.")
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED){
                Log.d("DetailStatsFragment", "Collector coroutine started, waiting for non-null ID...")

                val workoutId = sharedViewModel.workoutId.filterNotNull().first()
                Log.d("DetailStatsFragment", "Collector received valid ID: $workoutId")
                Log.d("DetailStatsFragment", "Calling viewModel.loadStats().")
                viewModel.loadStats(workoutId)
            }
        }

        viewModel.uiState.collectInLifecycle(viewLifecycleOwner) { state ->
            binding.progressBar.isVisible = state is StatsUiState.Loading

            binding.tvError.isVisible = state is StatsUiState.Error
            if (state is StatsUiState.Error) {
                binding.tvError.text = state.message
            }

            binding.statsContent.isVisible = state is StatsUiState.Success
            if (state is StatsUiState.Success) {
                populateUi(state.stats, state.calories)
            }

        }

    }

    private fun populateUi(stats: WorkoutStats, calories: Int) {

        binding.tvAvgHr.text = "Avg: ${stats.avgHeartRate?.toInt() ?: "--"} bpm"
        binding.tvMaxHr.text = "Max: ${stats.maxHeartRate ?: "--"} bpm"
        binding.tvMinHr.text = "Min: ${stats.minHeartRate ?: "--"} bpm"
        binding.tvCalories.text = "Calories: $calories kcal"
        val avgSpeedKmh = stats.avgSpeed?.times(3.6)
        val maxSpeedKmh = stats.maxSpeed?.times(3.6)
        binding.tvAvgSpeed.text =
            "Avg Speed: ${avgSpeedKmh?.let { decimalFormat.format(it) } ?: "--"} km/h"
        binding.tvMaxSpeed.text =
            "Max Speed: ${maxSpeedKmh?.let { decimalFormat.format(it) } ?: "--"} km/h"
        binding.tvElevationGain.text =
            "Elevation Gain: ${stats.totalElevationGain?.let { decimalFormat.format(it) } ?: "--"} m"
        binding.tvTotalSteps.text = "Total Steps: ${stats.totalSteps ?: "--"}"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null // Was onDestroy

    }
}


