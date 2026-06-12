package com.example.runnerdata.data.datasource.remote

import com.example.runnerdata.data.entity.DataPointEntity
import com.example.runnerdata.data.entity.WorkoutEntity
import com.example.runnerdata.data.model.Workout
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.POST
import retrofit2.http.Path

interface WorkoutApiService {
    @POST("workouts")
    suspend fun saveWorkout(@Body workout: WorkoutEntity): ApiResponse

    @POST("workouts/datapoints")
    suspend fun saveDataPoints(@Body dataPoints: List<DataPointEntity>): ApiResponse

    @GET("workouts/{userId}")
    suspend fun getWorkouts(@Path("userId") userId: String): List<WorkoutEntity>

    @HTTP(method = "DELETE", path = "workouts/bulk", hasBody = true)
    suspend fun deleteWorkouts(@Body workoutIds: List<String>): ApiResponse

    @GET("workouts/data-points/{workoutId}")
    suspend fun getDataPoints(@Path("workoutId") workoutId: String): List<DataPointEntity>

}

data class ApiResponse(val status: String)
