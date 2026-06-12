package com.example.runnerdata.ui.workoutDetails

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject


@HiltViewModel
class WorkoutDetailViewModel @Inject constructor(): ViewModel(){
    private  val _workoutId = MutableStateFlow<String?>(null)
    val workoutId: StateFlow<String?> = _workoutId

    fun setWorkoutId(id: String){
        _workoutId.value = id
    }
}