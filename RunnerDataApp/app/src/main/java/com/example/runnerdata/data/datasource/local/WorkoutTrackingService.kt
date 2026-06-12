package com.example.runnerdata.data.datasource.local

import android.app.Notification
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.runnerdata.R
import com.example.runnerdata.data.datasource.local.heartrate.BluetoothState
import com.example.runnerdata.data.datasource.local.location.LocationServices
import com.example.runnerdata.data.manager.WorkoutManager
import com.example.runnerdata.data.model.WeatherApiResponse
import com.example.runnerdata.data.repository.HeartRateRepository
import com.example.runnerdata.data.repository.StepRepository
import com.example.runnerdata.data.repository.WeatherRepository
import com.example.runnerdata.ui.workout.WorkoutFragment
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.lang.Exception
import javax.inject.Inject

@AndroidEntryPoint
class WorkoutTrackingService : Service() {

    private val binder = LocalBinder()
    inner class LocalBinder : Binder(){
        fun getService() = this@WorkoutTrackingService
    }
    @Inject
    lateinit var locationServices: LocationServices
    @Inject
    lateinit var stepRepository: StepRepository
    @Inject
    lateinit var heartRateRepository: HeartRateRepository
    @Inject
    lateinit var workoutManager: WorkoutManager
    @Inject
    lateinit var weatherRepository: WeatherRepository
    private val serviceScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default)
    private val _stepFlow = MutableStateFlow(0)
    val stepFlow: StateFlow<Int> = _stepFlow

    private val _hrFlow = MutableStateFlow(0)
    val hrFlow: StateFlow<Int> = _hrFlow

    private val _locationFlow = MutableStateFlow<android.location.Location?>(null)
    val locationFlow: StateFlow<android.location.Location?> = _locationFlow

    private val _temperatureFlow = MutableStateFlow<Double?>(null)
    val temperatureFlow: StateFlow<Double?> = _temperatureFlow

    private val _windFlow = MutableStateFlow<Double?>(null)
    val windFlow: StateFlow<Double?> = _windFlow

    private val _workoutStartTime = MutableStateFlow<Long?>(null)
    val workoutStartTimeFlow: StateFlow<Long?> = _workoutStartTime.asStateFlow()

    private val _elevationGainFlow = MutableStateFlow(0.0)
    val elevationGainFlow: StateFlow<Double> = _elevationGainFlow.asStateFlow()

    private var currentUSerId: String? = null
    private val _lastKnownWeather = MutableStateFlow<WeatherApiResponse.CurrentWeather?>(null)

    private var lastWeatherUpdateTime: Long = 0
    private val WEATHER_UPDATE_INERVAL = 15*60*1000L
    private val TAG = "Workout"

    override fun onCreate() {
        super.onCreate()
    }


    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {

        val userId = intent?.getStringExtra(WorkoutFragment.EXTRA_USER_ID)
        if (userId == null){
            Log.e(TAG, "Userid is missing from start intent. Stopping service.")
            stopSelf()

            return START_NOT_STICKY
        }
        currentUSerId = userId
        val notification = buildNotification()
        val serviceTypeFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE){
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION or ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE or ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC

        }else{
            0
        }

        if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(1, notification, serviceTypeFlags)
        }else {
            startForeground(1, notification)
        }

        if(workoutManager.currentWorkout == null){
            Log.i(TAG, "Starting NEW workout for user: $userId")
            serviceScope.launch {
                val success = withTimeoutOrNull(60000L) {
                    startTracking(userId)
                }

                if (success == true) {
                    Log.i(TAG, "Initial data collected. Starting continuous tracking.")
                    startContinuousCollection()
                } else {
                    Log.e(TAG, "Initialization failed: Timeout (15s) or error in startNewWorkout. Stopping service.")
                    stopSelf()
                }

            }
        }else {
            Log.i(TAG, "Resuming existing workout for user: $userId. Workout ID: ${workoutManager.currentWorkout?._id}")
            startContinuousCollection()
        }

        return START_REDELIVER_INTENT
    }

    private fun buildNotification(): Notification{
        return NotificationCompat.Builder(this, "workout_channel")
            .setContentTitle("Workout in progress")
            .setContentText("Collecting GPS, steps, and, heart rate")
            .setSmallIcon(R.drawable.ic_run)
            .build()
    }

    private suspend fun startTracking(currentUserId: String?): Boolean {


        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) {
            locationServices.startLocationUpdate()
        }

        stepRepository.startStepCounting()
        heartRateRepository.startHeartRateMonitoring()

        val initialHrState = try {
            heartRateRepository.getBluetoothStateFlow()
                .filter { it !is BluetoothState.Initial }
                .filter { it !is BluetoothState.Scanning }
                .first()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get stabilized HR state within timeout")
            BluetoothState.Disconnected
        }


        val shouldWaitForHeartRate = initialHrState !is BluetoothState.Disconnected

        var initialLocation: Location? = null
        var initialWeather: WeatherApiResponse.CurrentWeather? = null
        var initialHeartRate: Int? = null
        var initialStep: Int? = null

        coroutineScope {
            launch {
                locationServices.locationFlow.filterNotNull().take(1).collect { location ->
                    initialLocation = location
                    initialWeather =
                        weatherRepository.getWeather(location.latitude, location.longitude)
                    Log.i(TAG, "Initial weather received.")
                }
            }

            launch {
                stepRepository.getStepFlow().take(1).collect { steps ->
                    initialStep = steps
                    Log.i(TAG, "Initial Steps received.")
                }
            }

            if (shouldWaitForHeartRate) {
                launch {
                    heartRateRepository.getHeartRateFlow()
                        .filterNotNull()
                        .take(1)
                        .collect { hr ->
                            initialHeartRate = hr
                        }
                    Log.i(TAG, "Initial heart rate received.")
                }
            } else {
                Log.i(TAG, "Skipping heart rate bcs no device is connected")
            }
        }
        if (initialLocation == null) {
            Log.e(TAG, "Failed to get initial location, cancelling tracking start.")
            return false
        }

        initialLocation?.let { loc ->

            workoutManager.startWorkout(currentUserId)
            initialStep?.let { workoutManager.updateSteps(it) }
            initialHeartRate?.let { hr -> workoutManager.updateHeartRate(hr) }

            workoutManager.addLocation(loc, initialWeather, initialHeartRate)
            _lastKnownWeather.value = initialWeather
            _locationFlow.value = loc
            _temperatureFlow.value = initialWeather?.temperature
            _windFlow.value = initialWeather?.windSpeed
            _hrFlow.value = initialHeartRate ?: 0
            _stepFlow.value = initialStep ?: 0
            _workoutStartTime.value = workoutManager.currentWorkout?.startTime



            Log.i(TAG, "First  DataPoint saved. Starting continuous tracking.")
        }
        return true
    }

        private fun startContinuousCollection() {
            Log.i(TAG, "Starting continuous data collection coroutines.")

            serviceScope.launch {
                locationServices.locationFlow.collect { loc ->
                    loc?.let {
                        val currentHeartRate = _hrFlow.value
                        val weatherToLog = _lastKnownWeather.value
                        workoutManager.addLocation(loc, weatherToLog, currentHeartRate)
                        _locationFlow.value = loc
                        _temperatureFlow.value = weatherToLog?.temperature
                        _windFlow.value = weatherToLog?.windSpeed
                        _elevationGainFlow.value = workoutManager.currentElevationGain
                        val currentTime = System.currentTimeMillis()
                        if (currentTime - lastWeatherUpdateTime  > WEATHER_UPDATE_INERVAL){
                            lastWeatherUpdateTime = currentTime
                            serviceScope.launch {
                                try {
                                    val latestWeather =
                                        weatherRepository.getWeather(loc.latitude, loc.longitude)
                                    latestWeather?.let { newWeather ->
                                        _lastKnownWeather.value = newWeather
                                        Log.d(
                                            TAG,
                                            "Weather updated in background. Next location point will use fresh data."
                                        )
                                    }
                                }catch (e: Exception){
                                    Log.e(TAG, "Failed to update weather")
                                }
                            }
                        }
                    }
                }
            }


        serviceScope.launch {
            stepRepository.getStepFlow().collect{steps ->
                workoutManager.updateSteps(steps)
                _stepFlow.value = steps
            }
        }

        serviceScope.launch {
            heartRateRepository.getHeartRateFlow().collect{ hr ->
                hr?.let {
                    _hrFlow.value = it
                }
            }
        }


    }

    override fun onDestroy() {
        super.onDestroy()
        stopTracking(currentUSerId)
        serviceScope.cancel()
    }

    private fun stopTracking(userId: String?){
        locationServices.stopLocationUpdates()
        heartRateRepository.stopHeartRateMonitoring()
        userId?.let {
            workoutManager.stopWorkout(it, applicationContext)
        }?:run{
            Log.e("WTS", "cannot save workout. USer id was null at the time of stop")
        }
    }

    val currentWorkoutStartTime: Long?
        get() = workoutManager.currentWorkout?.startTime
}