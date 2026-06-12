package com.example.runnerdata.data.model

import java.util.Date

data class ChartDataPoint(
    var timeStamp: Date? = null,
    var avgHeartRate: Double? = null,
    var avgSpeed: Double? = null,
    var avgAltitude: Double? =null
)
