package com.example.runnerdata.ui.workoutDetails

import android.os.Bundle
import android.util.Log
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.fragment.navArgs
import androidx.navigation.ui.setupWithNavController
import com.example.runnerdata.R
import com.example.runnerdata.databinding.FragmentWorkoutDetailBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class WorkoutDetailFragment : Fragment() {
    private var _binding: FragmentWorkoutDetailBinding? =null
    private val binding get() = _binding!!

    private val viewModel: WorkoutDetailViewModel by viewModels()

    private val args: WorkoutDetailFragmentArgs by navArgs()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentWorkoutDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        Log.d("WorkoutDetailFragment", "Parent VM instance: ${viewModel.hashCode()}")
        Log.d("WorkoutDetailFragment", "Setting workoutId in shared VM: ${args.workoutId}")
        viewModel.setWorkoutId(args.workoutId)

        val navHostFragment = childFragmentManager
            .findFragmentById(R.id.detail_nav_host_fragment) as NavHostFragment
        val navController = navHostFragment.navController

        binding.bottomNavView.setupWithNavController(navController)
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }
}