package com.example.runnerdata.data.datasource.remote

import android.R.attr.timeZone
import com.squareup.moshi.FromJson
import com.squareup.moshi.ToJson
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class DateAdapter {
    private val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    @ToJson
    fun dateToJson(date: Date): String {
        return isoFormat.format(date)
    }

    @FromJson
    fun jsonToDate(dateString: String): Date {
        return isoFormat.parse(dateString) ?: Date(0)
    }
}