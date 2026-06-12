package com.example.runnerdata.data.repository

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.util.Log
import com.example.runnerdata.data.datasource.local.WorkoutTrackingService
import com.example.runnerdata.ui.workout.WorkoutFragment
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import javax.inject.Singleton


@Singleton
class WorkoutTrackingRepositoryImpl @Inject constructor(@ApplicationContext private val context: Context): WorkoutTrackingRepository {

    private val TAG = "WorkoutTrackingRepo"
    private val _service = MutableStateFlow<WorkoutTrackingService?>(null)
    private val repoScope = GlobalScope

    override val stepFlow: StateFlow<Int> = _service.flatMapLatest { it?.stepFlow ?: flowOf(0) }
        .stateIn(repoScope, SharingStarted.Eagerly, 0)

    override val hrFLow: StateFlow<Int> = _service.flatMapLatest { it?.hrFlow ?: flowOf(0) }
        .stateIn(repoScope, SharingStarted.Eagerly, 0)

    override val locationFlow: StateFlow<Location?> = _service.flatMapLatest { it?.locationFlow ?: flowOf(null) }
        .stateIn(repoScope, SharingStarted.Eagerly, null)

    override val temperatureFlow: StateFlow<Double?> = _service.flatMapLatest { it?.temperatureFlow ?: flowOf(null) }
        .stateIn(repoScope, SharingStarted.Eagerly, null)

    override val windFlow: StateFlow<Double?> = _service.flatMapLatest { it?.windFlow ?: flowOf(null) }
        .stateIn(repoScope, SharingStarted.Eagerly, null)

    override val workStartTime: StateFlow<Long?> = _service.flatMapLatest { service ->
        service?.workoutStartTimeFlow ?: flowOf(null)
    }
        .stateIn(repoScope, SharingStarted.Eagerly, null)

    override val elevationGainFlow: StateFlow<Double> = _service.flatMapLatest { service ->
        service?.elevationGainFlow ?: flowOf(0.0)
    }
        .stateIn(repoScope, SharingStarted.Eagerly, 0.0)
    private var currentUserId: String? = null
    private var isBound = false

    private val serviceConnection = object : ServiceConnection{
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as WorkoutTrackingService.LocalBinder
            _service.value = binder.getService()
            isBound = true
            Log.d(TAG, "Tracking service connected")
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            _service.value = null
            isBound = false
            Log.d(TAG," Tracking service disconnected")
        }

    }

    override suspend fun startTracking(userId: String) {
        if (isBound){
            Log.w(TAG,"startTracking is called but service i already bound")
            return
        }

        currentUserId = userId
        val intent = Intent(context, WorkoutTrackingService::class.java).apply{
            putExtra(WorkoutFragment.EXTRA_USER_ID,userId)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
        context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
        Log.d(TAG, "Start and binding to service")
    }

    override suspend fun stopTracking() {
        if (!isBound){
            Log.w(TAG, "stopTracking called but service was no bound")
            val stopIntent = Intent(context, WorkoutTrackingService::class.java)
            context.stopService(stopIntent)
            return
        }
        context.unbindService(serviceConnection)
        isBound = false
        _service.value = null

        val stopIntent = Intent(context, WorkoutTrackingService::class.java)
        context.stopService(stopIntent)
        Log.d(TAG,"Stopping and unbinding form service")
    }


}