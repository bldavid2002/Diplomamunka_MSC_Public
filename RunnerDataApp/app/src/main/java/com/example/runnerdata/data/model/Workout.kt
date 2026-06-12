package com.example.runnerdata.data.model

import android.health.connect.datatypes.units.Temperature
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class Workout (
    val _id: String,
    val userId: String?,
    val startTime: Long,
    var endTime: Long? = null,
    val dataPoint: MutableList<DataPoint> = mutableListOf(),
    var steps: Int = 0,
    var totalDistance: Double = 0.0,
    var avgTemperature: Double? = null,
    var totalElevationGain: Double = 0.0,
    var weatherCode: Int? = null
)
