package com.example.runnerdata.data.model

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GeoPoint (
    val type: String = "Point",
    val coordinates: List<Double>
)
