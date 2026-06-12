package com.example.runnerdata.data.mapper

import com.example.runnerdata.data.entity.DataPointEntity
import com.example.runnerdata.data.entity.GeoPointEntity
import com.example.runnerdata.data.entity.WorkoutEntity
import com.example.runnerdata.data.model.DataPoint
import com.example.runnerdata.data.model.GeoPoint
import com.example.runnerdata.data.model.Workout

object WorkoutMapper {

    fun toEntity(workout: Workout, userId: String): WorkoutEntity{
        return WorkoutEntity(
            id = workout._id,
            userId = userId,
            startTime = workout.startTime,
            endTime = workout.endTime,
            steps = workout.steps,
            totalDistance = workout.totalDistance,
            avgTemperature = workout.avgTemperature,
            weatherCode = workout.weatherCode,
            totalElevationGain = workout.totalElevationGain
        )
    }

    fun fromEntity(workoutEntity: WorkoutEntity): Workout {
        return Workout(
            _id = workoutEntity.id,
            userId = workoutEntity.userId,
            startTime = workoutEntity.startTime,
            endTime = workoutEntity.endTime,
            steps = workoutEntity.steps,
            totalDistance = workoutEntity.totalDistance,
            dataPoint = mutableListOf(),
            avgTemperature = workoutEntity.avgTemperature,
            weatherCode = workoutEntity.weatherCode,
            totalElevationGain = workoutEntity.totalElevationGain
        )
    }

    fun toEntity(dp: DataPoint, workoutId: String): DataPointEntity {
        return DataPointEntity(
            workoutId = workoutId,
            timestamp = dp.timestamp,
            location = geoToEntity(dp.location),
            altitude = dp.altitude,
            speed = dp.speed.toFloat(),
            bearing = dp.bearing.toFloat(),
            accuracy = dp.accuracy.toFloat(),
            verticalAccuracy = dp.verticalAccuracy.toFloat(),
            provider = dp.provider,
            temperature = dp.temperature,
            windSpeed = dp.windSpeed,
            windDirection = dp.windDirection,
            weatherCode = dp.weatherCode,
            steps = dp.steps,
            heartRate = dp.heartRate,

        )
    }

    fun fromEntity(dpEntity: DataPointEntity): DataPoint {
        return DataPoint(
            workoutId = dpEntity.workoutId,
            timestamp = dpEntity.timestamp?: throw IllegalArgumentException("DataPointEntity from DB is missing timestamp. ID: ${dpEntity.workoutId}"),
            location = geoFromEntity(dpEntity.location),
            altitude = dpEntity.altitude,
            speed = dpEntity.speed,
            bearing = dpEntity.bearing,
            accuracy = dpEntity.accuracy,
            verticalAccuracy = dpEntity.verticalAccuracy,
            provider = dpEntity.provider,
            temperature = dpEntity.temperature,
            windSpeed = dpEntity.windSpeed,
            windDirection = dpEntity.windDirection,
            weatherCode = dpEntity.weatherCode,
            steps = dpEntity.steps,
            heartRate = dpEntity.heartRate
        )
    }

    private fun geoToEntity(geo: GeoPoint): GeoPointEntity {
        return GeoPointEntity(
            type = geo.type,
            coordinates = geo.coordinates
        )
    }

    private fun geoFromEntity(geoEntity: GeoPointEntity): GeoPoint {
        return GeoPoint(
            type = geoEntity.type,
            coordinates = geoEntity.coordinates
        )
    }

    fun fromLatLonToModel(lat: Double, lon: Double): GeoPoint{
        val  geoEntity = GeoPointEntity.fromLatLon(lat, lon)
        return geoFromEntity(geoEntity)
    }
}