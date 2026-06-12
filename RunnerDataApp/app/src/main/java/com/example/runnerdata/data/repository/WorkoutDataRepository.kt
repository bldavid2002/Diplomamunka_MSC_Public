package com.example.runnerdata.data.repository

import com.example.runnerdata.data.model.DataPoint
import com.example.runnerdata.data.model.Workout

interface WorkoutDataRepository {
    suspend fun saveWorkout(workout: Workout, userId: String)
    suspend fun getWorkoutsByUser(userId: String, limit: Int = 20, offset: Int = 0): List<Workout>
    suspend fun saveDataPoints(dataPoint: List<DataPoint>, workoutId: String)
    suspend fun getDataPointsForWorkout(workoutId: String): List<DataPoint>
}