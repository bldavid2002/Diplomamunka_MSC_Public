package com.example.runnerdata.ui.workout

import android.Manifest
import com.example.runnerdata.R
import android.content.ComponentName
import android.content.Context.BIND_AUTO_CREATE
import android.content.Intent

import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.runnerdata.data.datasource.local.WorkoutTrackingService
import com.example.runnerdata.data.manager.AuthManager
import com.example.runnerdata.databinding.FragmentWorkoutBinding
import com.example.runnerdata.util.collectInLifecycle
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.firstOrNull
import javax.inject.Inject

@AndroidEntryPoint
class WorkoutFragment : Fragment() {
    @Inject
    lateinit var authManager: AuthManager

    private val viewModel: WorkoutViewModel by viewModels()
    private var _binding: FragmentWorkoutBinding? = null
    private val binding get() = _binding!!


    companion object{
        const val EXTRA_USER_ID = "extra_user_id"
    }
    

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentWorkoutBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?)
    {
        super.onViewCreated(view, savedInstanceState)

        requestAllPermission()
        checkBatterOptimization()


        binding.btnStart.setOnClickListener {
            val userId: String? = runBlocking { authManager.getUserId().firstOrNull() }
            if (userId == null) {
                Log.e("WorkoutStart", "UserId is missing")
                return@setOnClickListener
            }
            viewModel.startWorkout(userId)
            startCollectingServiceFlows()
        }


        binding.btnStop.setOnClickListener {
            viewModel.stopWorkout()
        }


        binding.btnHistory.setOnClickListener {
            findNavController().navigate(R.id.action_workout_to_history)
        }

        binding.btnSettings.setOnClickListener {
            findNavController().navigate(R.id.action_workout_to_profile)
        }

    }

    private fun startCollectingServiceFlows() {
        viewModel.stepFlow.collectInLifecycle(viewLifecycleOwner){stepText ->
            binding.tvSteps.text = stepText
        }

        viewModel.hrFlow.collectInLifecycle(viewLifecycleOwner) { hrText ->
            binding.tvHeartRate.text = hrText
        }


        viewModel.speedFlow.collectInLifecycle(viewLifecycleOwner) { speedText ->
            binding.tvSpeed.text = speedText
        }


        viewModel.elevationFlow.collectInLifecycle(viewLifecycleOwner) { elevationText ->
            binding.tvElevation.text = elevationText
        }


        viewModel.workoutTimeFlow.collectInLifecycle(viewLifecycleOwner) { timeText ->
            binding.tvWorkoutTime.text = timeText
        }


        viewModel.temperatureFlow.collectInLifecycle(viewLifecycleOwner) { tempText ->
            binding.tvTemperature.text = tempText
        }


        viewModel.windFlow.collectInLifecycle(viewLifecycleOwner) { windText ->
            binding.tvWindSpeed.text = windText
        }
    }

    private fun requestAllPermission() {
        val requestedPermissions = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION
        )


        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q){
            requestedPermissions.add(Manifest.permission.ACTIVITY_RECOGNITION)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S){
            requestedPermissions.add(Manifest.permission.BLUETOOTH_SCAN)
            requestedPermissions.add(Manifest.permission.BLUETOOTH_CONNECT)
        }


        val notGranted = requestedPermissions.filter {
            ContextCompat.checkSelfPermission(requireContext(), it) != PackageManager.PERMISSION_GRANTED
        }

        if (notGranted.isNotEmpty()) {
            requestPermissionLauncher.launch(notGranted.toTypedArray())
        }else{
            Log.d("PERMISSIONS", "All Permissions Granted")

        }

    }

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permission ->
            val denied = permission.filterValues { granted -> !granted }
            if (denied.isEmpty()){
                Log.d("PERMISSIONS", "All Permissions Granted")

            }else{
                Log.w("PERMISSIONS", "Some Permissions Denied: $denied")
            }
        }

    private  fun checkBatterOptimization(){
        if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.M){
            val pm = requireContext().getSystemService(android.os.PowerManager::class.java)
            if (!pm.isIgnoringBatteryOptimizations(requireContext().packageName)){
                val intent = Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                intent.data = android.net.Uri.parse("package:${requireContext().packageName}")
                startActivity(intent)
            }
        }
    }
}