package com.example.runnerdata.ui.workoutDetails.detailChild.Stats

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.runnerdata.data.manager.AuthManager
import com.example.runnerdata.data.manager.WorkoutManager
import com.example.runnerdata.data.model.WorkoutStats
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject


sealed interface StatsUiState{
    data object Loading : StatsUiState
    data class Success(val stats: WorkoutStats, val calories: Int): StatsUiState
    data class Error(val message: String) : StatsUiState
}



@HiltViewModel
class StatsViewModel @Inject constructor(private val workoutManager: WorkoutManager, private val authManager: AuthManager): ViewModel() {

    private val _uiState = MutableStateFlow<StatsUiState>(StatsUiState.Loading)
    val uiState: StateFlow<StatsUiState> = _uiState


    fun loadStats(workoutId: String){
        Log.d("StatsViewModel", "loadStats: Received workoutId: '$workoutId'")
        viewModelScope.launch {
            _uiState.value = StatsUiState.Loading
            try {
                val userId = authManager.getUserId().firstOrNull()
                val userWeight = authManager.getWeight().first()
                if (userId == null) {
                    _uiState.value = StatsUiState.Error("User not found")
                    return@launch
                }

                val stats = workoutManager.getWorkoutStats(workoutId)
                val allWorkouts = workoutManager.getWorkoutsForUser(userId,20,0)
                val workout = allWorkouts.firstOrNull(){it._id == workoutId}
                Log.d("StatsViewModel", "loadStats: Stats received from manager: $stats")
                if (stats != null && workout != null){
                    val totalDistanceKm = workout.totalDistance /1000.0
                    val calories =(totalDistanceKm * userWeight *1.036).toInt()
                    _uiState.value = StatsUiState.Success(stats, calories)
                    Log.d("StatsViewModel", "Stats loaded: $stats")

                }else{
                    _uiState.value = StatsUiState.Error("No stats found for this workout")
                    Log.w("StatsViewModel", "No stats found for workoutId: $workoutId")
                }
            }catch (e: Exception){
                _uiState.value = StatsUiState.Error("Failed to load stats: ${e.message}")
                Log.e("StatsViewModel", "Error loading stats", e)
            }
        }
    }
}