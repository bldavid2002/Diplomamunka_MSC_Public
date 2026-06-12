package com.example.runnerdata.data.repository

import android.R.attr.action
import android.content.Context
import android.content.Intent
import com.example.runnerdata.data.datasource.local.heartrate.BluetoothState
import com.example.runnerdata.data.datasource.local.heartrate.HeartRateService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class HeartRateRepositoryImpl(private val context: Context): HeartRateRepository {
    override fun getHeartRateFlow(): Flow<Int?> {
        return HeartRateService.bluetoothState
            .map {state ->
                if (state is BluetoothState.DataUpdate){
                    state.heartRate
                }else{
                    null
                }
            }
            .distinctUntilChanged()
    }

    override fun startHeartRateMonitoring() {
        val intent = Intent(context, HeartRateService::class.java).apply {
            action = HeartRateService.ACTION_START
        }
        context.startService(intent)
    }

    override fun stopHeartRateMonitoring() {
        val intent = Intent(context, HeartRateService::class.java).apply {
            action = HeartRateService.ACTION_STOP
        }
        context.startService(intent)
    }

    override fun getBluetoothStateFlow(): Flow<BluetoothState> {
        return HeartRateService.bluetoothState
    }
}