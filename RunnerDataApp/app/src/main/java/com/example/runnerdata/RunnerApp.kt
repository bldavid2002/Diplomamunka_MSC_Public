package com.example.runnerdata

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.ApplicationInfo
import android.os.Build
import android.util.Log
import androidx.activity.result.PickVisualMediaRequest
import com.example.runnerdata.data.model.Workout
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class RunnerApp: Application() {
    override fun onCreate() {
        super.onCreate()

        try {
            val appInfo: ApplicationInfo = packageManager.getApplicationInfo(
                packageName,
                android.content.pm.PackageManager.GET_META_DATA
            )
            val apiKey = appInfo.metaData.getString("com.google.android.geo.API_KEY")

            if (apiKey != null && apiKey != "DEFAULT_KEY_IF_MISSING") {
                Log.i("API_KEY_TEST", "Successfully loaded API Key!")
            } else if (apiKey == "DEFAULT_KEY_IF_MISSING") {
                Log.e("API_KEY_TEST", "ERROR: API Key is the DEFAULT_KEY_IF_MISSING. Check build.gradle.kts.")
            } else {
                Log.e("API_KEY_TEST", "ERROR: API Key is NULL. Check AndroidManifest.xml.")
            }
        } catch (e: Exception) {
            Log.e("API_KEY_TEST", "Error reading API Key from metadata", e)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O){
            val channel = NotificationChannel(
                "workout_channel",
                "Workout Tracking",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }


    }


}