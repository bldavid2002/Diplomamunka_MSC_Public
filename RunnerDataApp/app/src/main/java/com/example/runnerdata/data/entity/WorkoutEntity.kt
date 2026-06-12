package com.example.runnerdata.data.entity

import android.health.connect.datatypes.units.Temperature
import com.squareup.moshi.Json
import org.bson.codecs.pojo.annotations.BsonId


data class WorkoutEntity(
    @BsonId
    @Json(name= "_id")
    var id: String = "",
    var userId: String = "",
    var startTime: Long = 0L,
    var endTime: Long? = null,
    var steps: Int = 0,
    var totalDistance: Double = 0.0,
    var totalElevationGain: Double = 0.0,
    var avgTemperature: Double? = null,
    var weatherCode: Int? = null
)
