package com.example.runnerdata.data.model

import android.health.connect.datatypes.units.Temperature
import org.bson.codecs.pojo.annotations.BsonId

data class RunWeatherPoint(
    @BsonId
    var _id: String? = null,
    var avgTemperature: Double = 0.0,
    var avgSpeed: Double = 0.0
){
    constructor(): this(null, 0.0,0.0)
}
