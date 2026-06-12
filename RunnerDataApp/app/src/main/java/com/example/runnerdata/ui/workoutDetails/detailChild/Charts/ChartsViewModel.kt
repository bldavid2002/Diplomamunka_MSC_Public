package com.example.runnerdata.ui.workoutDetails.detailChild.Charts

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.runnerdata.data.manager.AuthManager
import com.example.runnerdata.data.manager.WorkoutManager
import com.example.runnerdata.data.model.ChartDataPoint
import com.example.runnerdata.data.model.RunWeatherPoint
import com.example.runnerdata.data.model.TempStat
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject


sealed interface ChartsUiState{
    data object Loading : ChartsUiState
    data class Success(val data: List<ChartDataPoint>, val weatherStats: List<TempStat>, val scatterChartData: List<RunWeatherPoint>): ChartsUiState
    data class Error(val message: String) : ChartsUiState
}

@HiltViewModel
class ChartsViewModel @Inject constructor(private val workoutManager: WorkoutManager, private val authManager: AuthManager) : ViewModel() {


    private val _uiState = MutableStateFlow<ChartsUiState>(ChartsUiState.Loading)
    val uiState: StateFlow<ChartsUiState> = _uiState

    fun loadChartData(workoutId: String){
        viewModelScope.launch {

            _uiState.value = ChartsUiState.Loading
            try {

                val data = workoutManager.getChartData(workoutId)
                val userId = authManager.getUserId().firstOrNull()
                val weatherStats = if (userId != null){
                    workoutManager.getTemperatureStats(userId)
                }else{
                    emptyList()
                }
                val scatterData = if (userId != null){
                    workoutManager.getRunWeatherPoints(userId)
                }else{
                    emptyList()
                }

                if(data.isNotEmpty()){
                    _uiState.value = ChartsUiState.Success(data, weatherStats,scatterData)
                    Log.e("ChartsViewModel", "data successfully loaded")
                }else {
                    _uiState.value = ChartsUiState.Error("No chart data found.")
                    Log.e("ChartsViewModel", "data not loaded")
                }
            }catch (e: Exception){
                _uiState.value = ChartsUiState.Error(e.message ?: "Failed to load charts")
                Log.e("ChartsViewModel", "Error loading chart data", e)
            }
        }
    }

}