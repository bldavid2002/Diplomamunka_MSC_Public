package com.example.runnerdata.data.datasource.local.workout

import com.example.runnerdata.data.model.ChartDataPoint
import com.example.runnerdata.data.model.PeriodStats
import com.example.runnerdata.data.model.RunWeatherPoint
import com.example.runnerdata.data.model.TempStat
import com.example.runnerdata.data.model.WorkoutStats

interface WorkoutAnalyticsDataSource {
    suspend fun getWorkoutStats(workoutId: String): WorkoutStats?
    suspend fun getChartData(workoutId: String): List<ChartDataPoint>
    suspend fun getStatsInArea(workoutId: String, areaPoints: List<List<Double>>): List<WorkoutStats>
    suspend fun getPeriodStats(userId: String, mode: String, userWeight: Double): List<PeriodStats>
    suspend fun getOptimalTempStats(userId: String): List<TempStat>
    suspend fun getRunWeatherPoints(userId: String): List<RunWeatherPoint>
}