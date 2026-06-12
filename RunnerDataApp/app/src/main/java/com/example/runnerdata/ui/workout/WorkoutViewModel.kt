package com.example.runnerdata.ui.workout

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.runnerdata.data.datasource.local.WorkoutTrackingService
import com.example.runnerdata.data.manager.AuthManager
import com.example.runnerdata.data.repository.WorkoutTrackingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
@HiltViewModel
class WorkoutViewModel @Inject constructor(
    private val trackingRepo: WorkoutTrackingRepository,
    private val authManager: AuthManager
): ViewModel() {

    private var userWeight = 75.0

    init {
        viewModelScope.launch {
            authManager.getWeight().collect{ storedWeight ->
                 userWeight = storedWeight
                Log.d("WorkoutVM", "Weight updated to: $userWeight")
            }
        }
    }

    val stepFlow: StateFlow<String> = trackingRepo.stepFlow
        .map { "$it Steps" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "0 Steps")

    val hrFlow: StateFlow<String> = trackingRepo.hrFLow
        .map { "$it bpm" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "0 bpm")

    val speedFlow: StateFlow<String> = trackingRepo.locationFlow
        .map { loc ->
            loc?.let {
                val df = java.text.DecimalFormat("#.#")
                "${df.format(it.speed * 3.6)} km/h"
            } ?: "-- km/h"
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "-- km/h")

    val elevationFlow: StateFlow<String> = trackingRepo.elevationGainFlow
        .map { gain ->
            "Up: ${gain.toInt()} m"
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Up: 0 m")
    val temperatureFlow: StateFlow<String> = trackingRepo.temperatureFlow
        .map { temp -> temp?.let { "${it} °C" } ?: "-- °C" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "-- °C")

    val windFlow: StateFlow<String> = trackingRepo.windFlow
        .map { wind -> wind?.let { "Wind: ${it} m/s" } ?: "Wind: -- m/s" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Wind: -- m/s")

    private val tickerFlow = flow { while (true) { emit(Unit); delay(1000) } }

    val workoutTimeFlow: StateFlow<String> = trackingRepo.workStartTime
        .flatMapLatest { startTime ->
            if (startTime == null) return@flatMapLatest flowOf("00:00")

            tickerFlow.map {
                val elapsed = (System.currentTimeMillis() - startTime) / 1000
                val minutes = elapsed / 60
                val seconds = elapsed % 60
                String.format("%02d:%02d", minutes, seconds)
            }
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "00:00")


    fun startWorkout(userId: String) {
        viewModelScope.launch {
            trackingRepo.startTracking(userId)
    }
}

    fun stopWorkout() {
        viewModelScope.launch {
            trackingRepo.stopTracking()
        }
    }

    fun calculateCalories(distanceKm: Double): Int {
        return (distanceKm * userWeight * 1.036).toInt()
    }


}