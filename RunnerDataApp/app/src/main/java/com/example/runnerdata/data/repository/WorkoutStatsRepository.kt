package com.example.runnerdata.data.repository

import com.example.runnerdata.data.model.ChartDataPoint
import com.example.runnerdata.data.model.PeriodStats
import com.example.runnerdata.data.model.RunWeatherPoint
import com.example.runnerdata.data.model.TempStat
import com.example.runnerdata.data.model.WorkoutStats
import com.mongodb.client.model.geojson.Polygon

interface WorkoutStatsRepository {
    suspend fun getWorkoutStats(workoutId: String): WorkoutStats?
    suspend fun getChartData(workoutId: String): List<ChartDataPoint>

    suspend fun getStatsInArea(workoutId: String, polygon: List<List<Double>>): List<WorkoutStats>

    suspend fun getPeriodStats(userId: String, mode: String, userWeight: Double): List<PeriodStats>

    suspend fun getOptimalTempStats(userId: String): List<TempStat>
    suspend fun getRunWeatherData(userId: String): List<RunWeatherPoint>
}