package com.example.runnerdata.data.repository

import com.example.runnerdata.data.datasource.local.heartrate.BluetoothState
import kotlinx.coroutines.flow.Flow

interface HeartRateRepository {
    fun getHeartRateFlow(): Flow<Int?>
    fun startHeartRateMonitoring()
    fun stopHeartRateMonitoring()
    fun getBluetoothStateFlow(): Flow<BluetoothState>
}