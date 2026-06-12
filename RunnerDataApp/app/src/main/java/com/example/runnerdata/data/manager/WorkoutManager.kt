package com.example.runnerdata.data.manager

import android.content.Context
import android.graphics.Point
import android.location.Location
import android.util.Log
import android.widget.Toast
import com.example.runnerdata.data.datasource.local.heartrate.HeartRateService
import com.example.runnerdata.data.mapper.WorkoutMapper
import com.example.runnerdata.data.model.ChartDataPoint
import com.example.runnerdata.data.model.DataPoint
import com.example.runnerdata.data.model.PeriodStats
import com.example.runnerdata.data.model.RunWeatherPoint
import com.example.runnerdata.data.model.TempStat
import com.example.runnerdata.data.model.WeatherApiResponse
import com.example.runnerdata.data.model.Workout
import com.example.runnerdata.data.model.WorkoutStats
import com.example.runnerdata.data.repository.WorkoutRepository
import com.example.runnerdata.ui.workoutDetails.detailChild.Compare.CompareMode
import com.mongodb.client.model.geojson.Polygon
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkoutManager @Inject constructor(private val workoutRepository: WorkoutRepository) {

    private val TAG = "WorkoutManager"
    var currentWorkout: Workout? = null
    private var previousAltitude: Double? = null
    var currentElevationGain: Double = 0.0


    fun startWorkout(currentUserId: String?) {
        currentWorkout = Workout(
            _id = java.util.UUID.randomUUID().toString(),
            userId = currentUserId,
            startTime = System.currentTimeMillis()
        )

        previousAltitude = null
        currentElevationGain = 0.0
        Log.d(
            TAG,
            "Workout started: id= ${currentWorkout?._id}, startTime = ${currentWorkout?.startTime}"
        )
    }

    fun addLocation(location: Location, weather: WeatherApiResponse.CurrentWeather?, hr: Int?) {

        val point = WorkoutMapper.fromLatLonToModel(location.latitude, location.longitude)
        val currentWorkoutId = currentWorkout?._id ?: run {
            Log.e(TAG, "Cannot add location: currentWorkout or _id is null.")
            return
        }

        if (location.hasAltitude()) {
            val currentAlt = location.altitude


            if (previousAltitude != null) {
                val diff = currentAlt - previousAltitude!!
                if (diff > 0) {
                    currentElevationGain += diff
                }
            }
            previousAltitude = currentAlt
        }

            val dataPoint = DataPoint(
                workoutId = currentWorkoutId,
                timestamp = Date(location.time),
                location = point,
                altitude = location.altitude,
                speed = location.speed,
                bearing = location.bearing,
                accuracy = location.accuracy,
                verticalAccuracy = if (android.os.Build.VERSION.SDK_INT >= 26) {
                    location.verticalAccuracyMeters
                } else {
                    0f
                },
                provider = location.provider,
                temperature = weather?.temperature,
                windSpeed = weather?.windSpeed,
                weatherCode = weather?.weatherCode,
                steps = currentWorkout?.steps,
                heartRate = hr
            )
            currentWorkout?.totalElevationGain = currentElevationGain
            currentWorkout?.dataPoint?.add(dataPoint)

            Log.d(TAG, "Location added: $dataPoint")
            Log.d(TAG, "Total points so far: ${currentWorkout?.dataPoint?.size}")
        }

        fun stopWorkout(userId: String, context: Context) {
            currentWorkout?.endTime = System.currentTimeMillis()
            Log.d(
                TAG,
                "Workout stopped: id = ${currentWorkout?._id}, endTime: ${currentWorkout?.endTime}, totalPoints = ${currentWorkout?.dataPoint?.size}"
            )

            var totalDistanceMeters = 0.0
            val dataPoints = currentWorkout?.dataPoint ?: emptyList()

            if (dataPoints.isNotEmpty()) {
                val temps = dataPoints.mapNotNull { it.temperature }
                if (temps.isNotEmpty()) {
                    currentWorkout?.avgTemperature = temps.average()
                }
                currentWorkout?.weatherCode = dataPoints.firstNotNullOfOrNull { it.weatherCode }
            }

            if (dataPoints.size > 1) {
                for (i in 0 until dataPoints.size - 1) {
                    val p1 = dataPoints[i]
                    val p2 = dataPoints[i + 1]
                    val loc1 = Location("").apply {
                        latitude = p1.location.coordinates[1]
                        longitude = p1.location.coordinates[0]
                    }
                    val loc2 = Location("").apply {
                        latitude = p2.location.coordinates[1]
                        longitude = p2.location.coordinates[0]
                    }
                    totalDistanceMeters += loc1.distanceTo(loc2)
                }
            }
            currentWorkout?.totalDistance = totalDistanceMeters

            Log.d(
                TAG,
                "Workout stopped: id = ${currentWorkout?._id}, endTime: ${currentWorkout?.endTime}, totalPoints = ${currentWorkout?.dataPoint?.size}"
            )
            currentWorkout?.let { workout ->
                val dataPointsToSave = workout.dataPoint.toList()
                val workoutId = workout._id
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        workoutRepository.saveWorkout(workout, userId)
                        Log.d(TAG, "workout saved to backend successfully")

                        workoutRepository.saveDataPoints(dataPointsToSave, workoutId)
                        Log.d(TAG, "${dataPointsToSave.size} data point saved successfully")

                        withContext(Dispatchers.Main) {
                            Toast.makeText(
                                context,
                                "Workout saved successfully!",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to save workout", e)
                    }
                }
            }


        }

        fun updateSteps(stepCount: Int) {
            currentWorkout?.steps = stepCount
            Log.d(TAG, "Steps Updated: $stepCount")
        }


        fun updateHeartRate(hr: Int) {

            currentWorkout?.dataPoint?.lastOrNull()?.let { last ->
                last.heartRate = hr

            }
        }

        suspend fun getWorkoutsForUser(userId: String, limit: Int, offset: Int): List<Workout> {
            return try {
                workoutRepository.getWorkoutsByUser(userId, limit, offset)
            } catch (e: Exception) {
                Log.e(TAG, "Faild to fetch workouts", e)
                emptyList()
            }
        }

        suspend fun getWorkoutStats(workoutId: String): WorkoutStats? {
            Log.e(TAG, "GetStatas in manager")
            return workoutRepository.getWorkoutStats(workoutId)
        }

        suspend fun getChartData(workoutId: String): List<ChartDataPoint> {
            return workoutRepository.getChartData(workoutId)
        }

        suspend fun getWorkoutDataPoints(workoutId: String): List<DataPoint> {
            return workoutRepository.getDataPointsForWorkout(workoutId)
        }

        suspend fun getStatsInArea(
            workoutId: String,
            polygon: List<List<Double>>
        ): List<WorkoutStats> {
            return workoutRepository.getStatsInArea(workoutId, polygon)
        }

        suspend fun getPeriodStats(
            userId: String,
            mode: CompareMode,
            userWeight: Double
        ): List<PeriodStats> {
            val mongoMode = if (mode == CompareMode.WEEKLY) "week" else "month"
            return workoutRepository.getPeriodStats(userId, mongoMode, userWeight)
        }

        suspend fun getTemperatureStats(userId: String): List<TempStat> {
            return workoutRepository.getOptimalTempStats(userId)
        }

        suspend fun getRunWeatherPoints(userId: String): List<RunWeatherPoint> {
            return workoutRepository.getRunWeatherData(userId)
        }
    }



