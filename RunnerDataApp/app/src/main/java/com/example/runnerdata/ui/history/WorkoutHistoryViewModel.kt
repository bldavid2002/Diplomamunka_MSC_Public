package com.example.runnerdata.ui.history

import android.R
import android.graphics.pdf.PdfDocument
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.runnerdata.data.manager.AuthManager
import com.example.runnerdata.data.manager.WorkoutManager
import com.example.runnerdata.data.model.Workout
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject


sealed class HistoryState{
    data object Loading : HistoryState()
    data class Success(val workouts: List<Workout>) : HistoryState()
    data class  Error(val message: String) : HistoryState()
}


@HiltViewModel
class WorkoutHistoryViewModel @Inject constructor(private val workoutManager: WorkoutManager, private val authManager: AuthManager) : ViewModel(){
    private val _uiSate = MutableStateFlow<HistoryState>(HistoryState.Loading)
    val uiState: StateFlow<HistoryState> = _uiSate

    private var currentPage = 0
    private val PAGE_SIZE = 20
    private var isLastPage = false
    private var isLoadingMore = false

    init {
        loadWorkouts(reset = true)
    }

    fun loadWorkouts(reset: Boolean = false){
        if (isLoadingMore) {
            return
            Log.d("HistoryVM", "Already loading more, ignoring request.")
        }
        Log.d("HistoryVM", "loadWorkouts called. Reset: $reset, CurrentPage: $currentPage")

        if (!reset && isLastPage) {
            Log.d("HistoryVM", "End of list reached. Ignoring request.")
            return
        }

        if(reset){
            currentPage = 0
            isLastPage = false
            _uiSate.value = HistoryState.Loading
        }

        viewModelScope.launch {
            isLoadingMore = true
            try {
                val userId = authManager.getUserId().firstOrNull() ?: return@launch
                Log.d("HistoryVM", "Fetching workouts for user: $userId")
                val offset = currentPage * PAGE_SIZE
                val newWorkout = workoutManager.getWorkoutsForUser(userId, PAGE_SIZE,offset)
                Log.d("HistoryVM", "Fetched ${newWorkout.size} workouts")
                if (newWorkout.size < PAGE_SIZE){
                    isLastPage = true
                }
                val currentList = if (reset){
                    emptyList()
                }else{
                    (uiState.value as? HistoryState.Success)?.workouts ?: emptyList()
                }
                val combinedList = currentList + newWorkout
                _uiSate.value = HistoryState.Success(combinedList)
                if (newWorkout.isNotEmpty()){
                    currentPage++
                }
            }catch (e: Exception){
                Log.e("HistoryVM", "Failed to load workouts", e)
                if (reset) _uiSate.value = HistoryState.Error(e.message ?: "Error workoutHistory")
            }finally {
                isLoadingMore = false
            }
        }
    }

}