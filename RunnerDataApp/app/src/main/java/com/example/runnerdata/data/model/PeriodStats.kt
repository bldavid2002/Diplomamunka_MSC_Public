package com.example.runnerdata.data.model

import org.bson.codecs.pojo.annotations.BsonProperty
import java.util.Date

data class PeriodStats (
    @BsonProperty("label")
    var label: Date? = null,
    var totalDistance: Double = 0.0,
    var totalCalories: Int = 0,
    var avgSpeed: Double = 0.0,
    var avgHeartRate: Int = 0,
    var runCount: Int = 0
){
    constructor() : this(null, 0.0,0 , 0.0, 0 ,0)
}
