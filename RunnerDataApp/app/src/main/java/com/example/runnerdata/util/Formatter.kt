package com.example.runnerdata.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object Formatter {
    fun formatDate(timestamp: Long): String {
        val sdf = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
        return  sdf.format(Date(timestamp))
    }

    fun formatDuration(millis: Long): String {
        val hours = TimeUnit.MILLISECONDS.toHours(millis)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(millis) % 60
        val seconds = TimeUnit.MILLISECONDS.toSeconds(millis) % 60

        return  if (hours > 0){
            String.format("%02d:%02d:%02d", hours, minutes, seconds)
        }else{
            String.format("%02d:%02d", minutes, seconds)
        }
    }

    fun formatDistance(meters: Double): String{
        val kilometers = meters / 1000.0
        return String.format("%.2f km", kilometers)
    }
}