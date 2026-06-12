package com.example.runnerdata.data.datasource.local.workout

import com.example.runnerdata.data.entity.DataPointEntity
import com.example.runnerdata.data.entity.WorkoutEntity
import com.example.runnerdata.data.model.ChartDataPoint
import com.example.runnerdata.data.model.WorkoutStats
import io.reactivex.rxjava3.core.Single

interface LocalWorkoutDataSource {
    suspend fun saveWorkoutLoc(entity: WorkoutEntity): Unit

    suspend fun getWorkoutByUserLoc(userId: String, limit: Int = 20, offset: Int = 0): List<WorkoutEntity>

     suspend fun initClient(mongoUri: String)
     suspend fun saveDataPointEntities(entities: List<DataPointEntity>): Unit

    suspend fun getDataPoints(workoutId: String): List<DataPointEntity>



}





