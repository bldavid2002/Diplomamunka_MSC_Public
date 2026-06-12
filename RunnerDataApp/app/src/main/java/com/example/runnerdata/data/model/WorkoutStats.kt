package com.example.runnerdata.data.model

data class WorkoutStats(
    var avgHeartRate: Double? = null,
    var maxHeartRate: Int? = null,
    var minHeartRate: Int? = null,
    var avgSpeed: Double? = null,
    var maxSpeed: Double? = null,
    var totalSteps: Int? = null,
    var totalElevationGain: Double? = null
)
