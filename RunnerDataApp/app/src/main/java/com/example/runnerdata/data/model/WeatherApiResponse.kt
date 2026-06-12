package com.example.runnerdata.data.model

import android.R
import android.health.connect.datatypes.units.Pressure
import com.squareup.moshi.Json

data class WeatherApiResponse(
    val latitude: Double,
    val longitude: Double,
    @Json(name = "current_weather")
    val currentWeather: CurrentWeather?
){
    data class CurrentWeather(
        val temperature: Double,
        @Json(name = "windspeed")val windSpeed: Double,
        @Json(name = "weathercode") val weatherCode: Int,
        val time: String
    )


}

