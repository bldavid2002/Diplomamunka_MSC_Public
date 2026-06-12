package com.example.runnerdata.data.datasource.local.heartrate

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.ParcelUuid
import androidx.core.app.ActivityCompat
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.UUID
import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothGattService
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.StateFlow


@AndroidEntryPoint
class HeartRateService: Service() {

    private val TAG = "HeartRateService"
    private lateinit var notificationManager: NotificationManager

    private lateinit var  bluetoothAdapter: BluetoothAdapter

    private val ScanPeriod: Long = 10000
    private lateinit var handler: Handler

    private var gatt: BluetoothGatt? = null

    private var hrCharacteristic: BluetoothGattCharacteristic? = null
    private var hrService: BluetoothGattService? = null


    companion object{
        private const val NOTIFICATION_ID = 102
        private const val CHANNEL_ID = "HeartRateTrackerChannel"
        const val ACTION_START = "com.example.runnerdata.START_HR_MONITORING"
        const val ACTION_STOP = "com.example.runnerdata.STOP_HR_MONITORING"
        private val _bluetoothState = MutableStateFlow<BluetoothState>(BluetoothState.Initial)
        val bluetoothState: StateFlow<BluetoothState> = _bluetoothState
        private const val HEART_RATE_SERVICE_UUID = "0000180d-0000-1000-8000-00805f9b34fb"
        private const val HEART_RATE_MEASUREMENT_UUID = "00002a37-0000-1000-8000-00805f9b34fb"
        private const val CLIENT_CHARACTERISTIC_CONFIG = "00002902-0000-1000-8000-00805f9b34fb"

        fun updateState(newState: BluetoothState){
            Log.d("HeartRateService", "new bluetoothState: $newState")
            _bluetoothState.value = newState
        }
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    override fun onCreate() {
        super.onCreate()
        handler = Handler(mainLooper)

        val bluetoothManager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothAdapter = bluetoothManager.adapter

        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification("Disconnected",0))
        Log.i(TAG, "HeartRateService created.")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.i(TAG, "Service onStartCommand: ${intent?.action}")
        when(intent?.action){
            ACTION_START -> startScan()
            ACTION_STOP -> stopSelf()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        Log.i(TAG, "HearRate Service destroyed")
        stop()
        updateState(BluetoothState.Disconnected)
        super.onDestroy()
    }
    @SuppressLint("MissingPermissions")
    fun startScan(){
        if (!hasBluetoothPermissions(this)){
            Log.w(TAG, "[HR] Missing Bluetooth Permissions")
            updateState(BluetoothState.Error("Missing Permissions"))
            return
        }
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) {
            Log.d(TAG, "[HR] Bluetooth adapter is null or not enabled")
            updateState(BluetoothState.Error("Bluetooth adapter is off or unavailable."))
            return
        }
        Log.d(TAG, "[HR] SCAN_STARTED")
        updateState(BluetoothState.Scanning)
        val scanner = bluetoothAdapter?.bluetoothLeScanner

        val filter = ScanFilter.Builder()
            .setServiceUuid(ParcelUuid(UUID.fromString(HEART_RATE_SERVICE_UUID)))
            .build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        scanner?.startScan(listOf(filter), settings, leScanCallback)

        handler.postDelayed({
            if(gatt == null && bluetoothState.value is BluetoothState.Scanning){
                scanner?.stopScan(leScanCallback)
                updateState(BluetoothState.Disconnected)
            }
        }, ScanPeriod)
    }


    @SuppressLint("MissingPermissions")
    private val leScanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult?) {
            bluetoothAdapter?.bluetoothLeScanner?.stopScan(this)
            Log.i(TAG, "[HR] SCAN_STOPPED")

            result?.device.let { device ->
                if (device != null) {
                    Log.i(TAG, "[HR] DEVICE_FOUND: ${device.name ?: "UNKNOWN"} (${device.address})")
                    updateState(BluetoothState.Connecting(device.name ?: device.address))

                    if (hasBluetoothPermissions(this@HeartRateService)) {
                        Log.i(TAG, "CONNECTING to Device.....")

                        gatt = device.connectGatt(this@HeartRateService, false, gattCallback)
                    } else {
                        Log.w(TAG, "[HR] Permissions lost during connection phase.")
                        updateState(BluetoothState.Error("Permissions lost."))
                    }
            }else {
                updateState(BluetoothState.Error("No Heart rate device found"))
                }

            }
            bluetoothAdapter?.bluetoothLeScanner?.stopScan(this)
            Log.i(TAG, "[HR] SCAN_STOPPED")
        }
    }
    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt?, status: Int, newState: Int) {
            when(newState){
                BluetoothProfile.STATE_CONNECTED -> {
                    Log.i(TAG, "[HR] CONNECTED (status=$status)")
                    Log.i(TAG, "[HR] DISCOVERING_SERVICE....")

                    gatt?.discoverServices()
                }

                BluetoothProfile.STATE_DISCONNECTED -> {
                    Log.w(TAG, "[HR] DISCONNECTED (status=$status)")
                    hrService = null
                    hrCharacteristic = null
                    stop()
                    updateState(BluetoothState.Disconnected)
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt?, status: Int) {
            if(status != BluetoothGatt.GATT_SUCCESS) {
                Log.w(TAG, "[HR] Service discovery failed: $status")
                updateState(BluetoothState.Error("Service discovery failed."))
                return
            }

            Log.i(TAG,"[HR] SERVICES_DISCOVERED (status=$status)")

            hrService = gatt?.getService(UUID.fromString(HEART_RATE_SERVICE_UUID))
            hrCharacteristic = hrService?.getCharacteristic(UUID.fromString(HEART_RATE_MEASUREMENT_UUID))

            if(hrCharacteristic == null){
                Log.w(TAG,"[HR] Standard Hear Rate characteristic not found, scanning services....")

                loop@ for (service in gatt!!.services){
                   for (char in service.characteristics){
                        if (char.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0){
                            Log.i(TAG,"[HR] Using ${char.uuid} fom ${service.uuid}")
                            hrService = service
                            hrCharacteristic = char
                            break@loop
                        }
                    }
                }
            }

            if (hrCharacteristic == null) {
                Log.e(TAG, "[HR] No suitable  heart rate characteristic found!")
                updateState(BluetoothState.Error("No suitable HR characteristic found."))
                return
            }

            gatt?.setCharacteristicNotification(hrCharacteristic, true)
            if (hrService == null){
                Log.d("TAG", "[HR] Heart Rate service not found")
                return
            }


            val descriptor = hrCharacteristic?.getDescriptor(UUID.fromString(CLIENT_CHARACTERISTIC_CONFIG))
            descriptor?.let {
                it.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                val success = gatt?.writeDescriptor(it)
                Log.i(TAG, "[HR] Descriptor write: $success")
            } ?: run{
                Log.w(TAG, "[HR] CCCD descriptor not found for HR characteristic.")
            }

            Log.i(TAG, "[HR] Notification enabled for ${hrCharacteristic!!.uuid}")
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {

            if (characteristic.uuid == UUID.fromString(HEART_RATE_MEASUREMENT_UUID)){
                val flag = characteristic.properties
                val format = if(flag and 0x01 != 0)
                    BluetoothGattCharacteristic.FORMAT_UINT16
                else
                    BluetoothGattCharacteristic.FORMAT_UINT8

                val heartRate = characteristic.getIntValue(format, 1)
                val batteryLevel = 100 //TODO

                Log.d(TAG, "[HR] DATA: $heartRate bpm")
                updateState(BluetoothState.DataUpdate(heartRate, batteryLevel))
                notificationManager.notify(NOTIFICATION_ID, buildNotification("HR: $heartRate BPM", heartRate))
            }
        }


    }

    @SuppressLint("MissingPermissions")
    fun stop(){
        gatt?.disconnect()
        gatt?.close()
        gatt = null
        hrService = null
        hrCharacteristic = null
    }

    private fun hasBluetoothPermissions(context: Context): Boolean{
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_SCAN
            ) == PackageManager.PERMISSION_GRANTED &&
                    ActivityCompat.checkSelfPermission(
                        context,
                        Manifest.permission.BLUETOOTH_CONNECT
                    ) == PackageManager.PERMISSION_GRANTED
        }else{
            true
        }
    }


    private fun buildNotification(status: String, heartRate: Int): Notification {
        val title = if(heartRate > 0) "HR: $heartRate BPM" else "HR Monitoring"
        val content = "Status: $status"

        val notificationIntent = packageManager.getLaunchIntentForPackage(packageName)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            notificationIntent,
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(content)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

     @SuppressLint("ObsoleteSdkInt")
    private fun createNotificationChannel(){
        if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.O){
            val name = "Heart Rate Monitor"
            val descriptionText = "Display current heart rate and connection status"
            val importance = NotificationManager.IMPORTANCE_LOW
            val channel = NotificationChannel(CHANNEL_ID, name,importance).apply {
                description = descriptionText
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

}