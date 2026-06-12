package com.example.runnerdata.ui.workoutDetails.detailChild.Compare


import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.runnerdata.data.manager.AuthManager
import com.example.runnerdata.data.manager.WorkoutManager
import com.example.runnerdata.data.model.PeriodStats
import com.example.runnerdata.data.model.Workout
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first


sealed class  CompareUiState{
    data object Loading: CompareUiState()
    data class PeriodSuccess(val periods: List<PeriodStats>): CompareUiState()
    data class RunComparisonSuccess(val run1: Workout, val run2: Workout): CompareUiState()
    data class ReadyToSelectRuns(val allWorkouts: List<Workout>): CompareUiState()
    data class Error(val message: String): CompareUiState()
}

enum class CompareMode{WEEKLY, MONTHLY, RUN_VS_RUN}
@HiltViewModel
class CompareViewModel  @Inject constructor(private val  workoutManager: WorkoutManager, private  val authManager: AuthManager): ViewModel(){

    private val _uiState = MutableStateFlow<CompareUiState>(CompareUiState.Loading)
    val uiState: StateFlow<CompareUiState> = _uiState

    private var allWorkoutCache: List<Workout> = emptyList()
    private val DEFAULT_WEIGHT = 75.0

    fun loadData(mode: CompareMode) {
        Log.d("CompareVM", "loadData called with mode: $mode") // <--- Add this Log
        viewModelScope.launch {
            _uiState.value = CompareUiState.Loading

            val userId = authManager.getUserId().firstOrNull()
            if (userId == null) {
                _uiState.value = CompareUiState.Error("User is not logged in")
                return@launch
            }

            try {
                when (mode) {
                    CompareMode.WEEKLY, CompareMode.MONTHLY -> {
                        val userWeight = authManager.getWeight().first()
                        val stats = workoutManager.getPeriodStats(userId, mode,userWeight)

                        if (stats.isNotEmpty()) {
                            _uiState.value = CompareUiState.PeriodSuccess(stats)
                        } else {
                            _uiState.value = CompareUiState.Error("No data found.")
                        }
                    }

                    CompareMode.RUN_VS_RUN -> {
                        Log.d("CompareVM", "Loading individual runs for dropdowns...")
                        if (allWorkoutCache.isEmpty()) {
                            val workouts = workoutManager.getWorkoutsForUser(userId, 20,0)
                            allWorkoutCache = workouts.sortedByDescending { it.startTime }
                            Log.d("CompareVM", "Fetched ${allWorkoutCache.size} workouts from DB")
                        }

                        if (allWorkoutCache.isEmpty()) {
                            Log.e("CompareVM", "No workouts found!")
                            _uiState.value = CompareUiState.Error("No workouts found to compare")
                        } else {
                            Log.d("CompareVM", "Emitting ReadyToSelectRuns")
                            _uiState.value = CompareUiState.ReadyToSelectRuns(allWorkoutCache)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("CompareViewModel", "Error loading data", e)
                _uiState.value = CompareUiState.Error("Failed to load data: ${e.message}")
            }
        }
    }

    fun compareSpecificRuns(runId1: String, runId2: String){
        viewModelScope.launch {
        val run1 = allWorkoutCache.find { it._id == runId1}
        val run2 = allWorkoutCache.find { it._id == runId2}
        if(run1 != null && run2 != null){
            try {
                _uiState.value = CompareUiState.Loading
                val run1Header = allWorkoutCache.find { it._id == runId1 }
                val run2Header = allWorkoutCache.find { it._id == runId2 }
                val points1Deferred = async { workoutManager.getWorkoutDataPoints(runId1) }
                val points2Deferred = async { workoutManager.getWorkoutDataPoints(runId2) }
                val points1 = points1Deferred.await()
                val points2 = points2Deferred.await()
                val run1Full = run1Header!!.copy(dataPoint = points1.toMutableList())
                val run2Full = run2Header!!.copy(dataPoint = points2.toMutableList())
                _uiState.value = CompareUiState.RunComparisonSuccess(run1Full, run2Full)
            } catch (e: Exception) {
                Log.e("CompareVM", "Failed to fetch details", e)
                _uiState.value = CompareUiState.Error("Failed to load run details")
            }
        } else {
            _uiState.value = CompareUiState.Error("Could not find run details")
        }
    }
    }


    private fun formatLabel(rawLabel: String, mode: CompareMode): String{
        return try {
            val date = SimpleDateFormat("EEE MMM dd HH:mm:ss zzz yyyy", Locale.US).parse(rawLabel) ?: Date()

            if (mode == CompareMode.WEEKLY) {
                "Week " + SimpleDateFormat("w", Locale.getDefault()).format(date)
            } else {
                SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(date)
            }
        } catch (e: Exception) {
            rawLabel
        }
    }

}