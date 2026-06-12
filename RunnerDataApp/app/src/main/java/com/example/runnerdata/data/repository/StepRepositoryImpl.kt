package com.example.runnerdata.data.repository

import com.example.runnerdata.data.datasource.local.stepcounter.StepCounterService
import kotlinx.coroutines.flow.Flow

class StepRepositoryImpl(private val stepCounterSercive: StepCounterService): StepRepository {
    override fun getStepFlow(): Flow<Int> = stepCounterSercive.stepFlow

    override fun startStepCounting() = stepCounterSercive.startStepCounting()

    override fun stopStepCounting() = stepCounterSercive.stopStepCount()

}