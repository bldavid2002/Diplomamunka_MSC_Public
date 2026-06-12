package com.example.runnerdata.ui.history

import com.example.runnerdata.R
import  android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.runnerdata.databinding.FragmentWorkoutHistoryBinding
import com.example.runnerdata.util.collectInLifecycle
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class WorkoutHistoryFragment : Fragment(){
    private  var _binding: FragmentWorkoutHistoryBinding? = null
    private val binding get() = _binding!!

    private val viewModel: WorkoutHistoryViewModel by viewModels()
    private lateinit var workoutAdapter: WorkoutHistoryAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentWorkoutHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupReceylerView()
        binding.btnCompare.setOnClickListener {
            findNavController().navigate(R.id.action_history_to_compare)
        }
        viewModel.uiState.collectInLifecycle(viewLifecycleOwner){state ->
            binding.progressBar.isVisible = state is HistoryState.Loading
            binding.tvError.isVisible = state is HistoryState.Error

            when (state){
                is HistoryState.Success -> {
                    binding.rvWorkoutHistory.isVisible = true
                    workoutAdapter.submitList(state.workouts)
                }
                is HistoryState.Error -> {
                    binding.rvWorkoutHistory.isVisible = false
                    binding.tvError.text = state.message
                }
                HistoryState.Loading -> {
                    binding.rvWorkoutHistory.isVisible = false
                }
            }
        }


    }

    private fun setupReceylerView() {
        workoutAdapter = WorkoutHistoryAdapter { workout ->
            Log.d("HistoryFragment", "Clicked on workout. ID is: '${workout._id}', StartTime is: ${workout.startTime}")
            val action = WorkoutHistoryFragmentDirections.actionWorkoutHistoryFragmentToWorkoutDetails(workout._id)
            findNavController().navigate(action)

            Toast.makeText(requireContext(), "Clicked on workout: ${workout._id}", Toast.LENGTH_SHORT).show()
        }
        binding.rvWorkoutHistory.adapter = workoutAdapter

        binding.rvWorkoutHistory.addOnScrollListener(object : RecyclerView.OnScrollListener(){
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                super.onScrolled(recyclerView, dx, dy)
                val layoutManager = recyclerView.layoutManager as LinearLayoutManager
                val visibleItemCount = layoutManager.childCount
                val totalItemCount = layoutManager.itemCount
                val firstVisibleItemPosition = layoutManager.findFirstVisibleItemPosition()

                if ((visibleItemCount + firstVisibleItemPosition) >= totalItemCount - 5 &&  firstVisibleItemPosition >= 0){
                    viewModel.loadWorkouts(reset = false)
                }
            }
        })
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}