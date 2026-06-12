package com.example.runnerdata.data.datasource.local.stepcounter

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

class StepCounterService @Inject constructor(context: Context): SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val stepCounterSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private var initialStep: Float? = null

    private val _stepsFLow = MutableStateFlow(0)
    val stepFlow = _stepsFLow.asStateFlow()

    fun startStepCounting(){
        stepCounterSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    fun stopStepCount(){
        sensorManager.unregisterListener(this)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onSensorChanged(event: SensorEvent?) {
        if(initialStep == null){
            initialStep = event?.values[0]
        }
        _stepsFLow.value = (event?.values[0]?.minus((initialStep ?: 0f)))?.toInt() ?: 0
    }



}