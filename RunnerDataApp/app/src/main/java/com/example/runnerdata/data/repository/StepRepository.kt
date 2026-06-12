package com.example.runnerdata.data.repository

import kotlinx.coroutines.flow.Flow

interface StepRepository {
    fun getStepFlow(): Flow<Int>
    fun startStepCounting()
    fun stopStepCounting()
}