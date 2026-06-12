package com.example.runnerdata.data.datasource.local.heartrate

sealed class BluetoothState {
    data object Initial: BluetoothState()
    data object Scanning: BluetoothState()
    data object Disconnected: BluetoothState()
    data class  Connecting(val deviceName: String): BluetoothState()
    data class  Connected(val deviceName: String): BluetoothState()
    data class  DataUpdate(val heartRate: Int, val batteryLevel: Int): BluetoothState()
    data class Error(val message: String): BluetoothState()
}