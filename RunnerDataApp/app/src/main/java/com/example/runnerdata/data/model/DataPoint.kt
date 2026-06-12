package com.example.runnerdata.data.model

import android.health.connect.datatypes.units.Pressure
import android.health.connect.datatypes.units.Temperature
import com.squareup.moshi.JsonClass
import kotlinx.coroutines.flow.Flow
import java.util.Date


@JsonClass(generateAdapter = true)
data class DataPoint (
    val workoutId: String,
    val timestamp: Date,
    val location: GeoPoint,
    val altitude: Double,
    val speed: Float,
    val bearing: Float,
    val accuracy: Float,
    val verticalAccuracy: Float,
    val provider: String?,
    val temperature: Double? = null,
    val windSpeed: Double? = null,
    val windDirection: Int? = null,
    val weatherCode: Int? = null,
    val steps: Int? = null,
    var heartRate: Int? = null
)
