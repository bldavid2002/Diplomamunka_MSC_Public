package com.example.runnerdata.data.entity

import com.example.runnerdata.data.model.GeoPoint
import java.util.Date

data class DataPointEntity(
    var workoutId: String = "",
    var timestamp: Date? = null,
    var location: GeoPointEntity = GeoPointEntity(),
    var altitude: Double = 0.0,
    var speed: Float = 0.0f,
    var bearing: Float = 0.0f,
    var accuracy: Float = 0.0f,
    var verticalAccuracy: Float = 0.0f,
    var provider: String? = null,
    var temperature: Double? = null,
    var windSpeed: Double? = null,
    var windDirection: Int? = null,
    var weatherCode: Int? = null,
    var steps: Int? = null,
    var heartRate: Int? = null
)
