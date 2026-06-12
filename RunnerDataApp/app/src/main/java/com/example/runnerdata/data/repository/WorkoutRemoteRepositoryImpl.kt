package com.example.runnerdata.data.repository

import android.util.Log
import com.example.runnerdata.data.datasource.remote.WorkoutApiService
import com.example.runnerdata.data.mapper.WorkoutMapper
import com.example.runnerdata.data.model.ChartDataPoint
import com.example.runnerdata.data.model.DataPoint
import com.example.runnerdata.data.model.Workout
import com.example.runnerdata.data.model.WorkoutStats


class WorkoutRemoteRepositoryImpl(private val api: WorkoutApiService): WorkoutDataRepository {

    private val TAG = "RemoteWorkoutRepo"
    override suspend fun saveWorkout(workout: Workout, userId: String) {
        val entity = WorkoutMapper.toEntity(workout, userId)
        Log.d(TAG, "Workout id that is sent to back end:${workout._id}")
        api.saveWorkout(entity)
    }

    override suspend fun getWorkoutsByUser(userId: String, limit: Int, offset: Int): List<Workout> {
        val allWorkouts = api.getWorkouts(userId)
        val fromIndex = offset
        val toIndex = (offset + limit).coerceAtMost(allWorkouts.size)

        if (fromIndex >= allWorkouts.size) return emptyList()

        val pagedEntities = allWorkouts.subList(fromIndex, toIndex)
        return pagedEntities.map { WorkoutMapper.fromEntity(it) }
    }

    override suspend fun saveDataPoints(
        dataPoint: List<DataPoint>,
        workoutId: String
    ) {
        val entities = dataPoint.map { WorkoutMapper.toEntity(it, workoutId) }
        api.saveDataPoints(entities)
    }

    override suspend fun getDataPointsForWorkout(workoutId: String): List<DataPoint> {
        try {
            val entities = api.getDataPoints(workoutId)
            return entities.map { WorkoutMapper.fromEntity(it) }
        }catch (e: Exception){
            Log.e(TAG, "Failed to get data points from remote", e)
            return emptyList()
        }
    }


    suspend fun  deleteWorkouts(workoutIds: List<String>){
        if(workoutIds.isEmpty()) return

        try {
            Log.i(TAG, "Deleting ${workoutIds.size} workouts from remote (atlas) buffer")
            api.deleteWorkouts(workoutIds)
        }catch (e: Exception){
            Log.e(TAG, "Failed to delete synced workouts")
        }
    }
}