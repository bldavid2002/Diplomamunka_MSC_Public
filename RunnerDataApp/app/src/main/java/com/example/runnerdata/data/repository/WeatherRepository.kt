package com.example.runnerdata.data.repository

import android.util.Log
import com.example.runnerdata.data.datasource.remote.WeatherApiService
import com.example.runnerdata.data.model.WeatherApiResponse

class WeatherRepository(private val api: WeatherApiService) {

    suspend fun getWeather(lat: Double, lon: Double): WeatherApiResponse.CurrentWeather? {

        return try {
            val response = api.getWeather(lat, lon)
            if (response.currentWeather != null) {
                response.currentWeather
            } else {
                Log.w("WeatherRepository", "No current weather data in API response")
                null
            }
        } catch (e: Exception) {
            Log.e("WeatherRepository", "Error fetching weather", e)
            null
        }

    }
}