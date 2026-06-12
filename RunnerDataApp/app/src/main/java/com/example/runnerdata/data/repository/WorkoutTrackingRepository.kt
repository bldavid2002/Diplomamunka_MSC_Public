package com.example.runnerdata.data.repository

import android.location.Location
import kotlinx.coroutines.flow.StateFlow

interface WorkoutTrackingRepository {
    val stepFlow: StateFlow<Int>
    val hrFLow: StateFlow<Int>
    val locationFlow: StateFlow<Location?>
    val temperatureFlow: StateFlow<Double?>
    val windFlow: StateFlow<Double?>
    val workStartTime: StateFlow<Long?>
    val elevationGainFlow: StateFlow<Double>

    suspend fun startTracking(userId: String)
    suspend fun stopTracking()

}