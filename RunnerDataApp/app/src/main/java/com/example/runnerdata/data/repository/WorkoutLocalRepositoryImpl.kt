package com.example.runnerdata.data.repository


import android.util.Log
import com.example.runnerdata.data.datasource.local.MongoConnectionManager
import com.example.runnerdata.data.datasource.local.workout.LocalWorkoutDataSource
import com.example.runnerdata.data.datasource.local.workout.WorkoutAnalyticsDataSource
import com.example.runnerdata.data.mapper.WorkoutMapper
import com.example.runnerdata.data.model.ChartDataPoint
import com.example.runnerdata.data.model.DataPoint
import com.example.runnerdata.data.model.PeriodStats
import com.example.runnerdata.data.model.RunWeatherPoint
import com.example.runnerdata.data.model.TempStat
import com.example.runnerdata.data.model.Workout
import com.example.runnerdata.data.model.WorkoutStats
import io.reactivex.rxjava3.core.Flowable
import javax.inject.Inject

class WorkoutLocalRepositoryImpl @Inject constructor(private val remoteRepositoryImpl: WorkoutDataRepository, private val localDataSource: LocalWorkoutDataSource, private val mongoConnectionManager: MongoConnectionManager, private val analyticsDataSource: WorkoutAnalyticsDataSource): WorkoutRepository{
    private val TAG = "WorkoutLocalRepository"
    private val PRIMARY_IP = "IP"
    private val SECOUNDARY_IP = "IP"


    private suspend fun initLocalClient(){
        try {
            Log.d(TAG, "Attempting Primary database")
            localDataSource.initClient(PRIMARY_IP)

            val database = mongoConnectionManager.database
            Flowable.fromPublisher(
                database.runCommand(org.bson.Document("ping", 1))
            ).firstOrError().blockingGet()

            Log.d(TAG, "Primary database connected and verified.")
        }catch (e: Exception){
            try {
                Log.d(TAG, "Attempting Secondary database")
                localDataSource.initClient(SECOUNDARY_IP)
            }catch (e2: Exception){
                Log.d(TAG, "Both data bases offline")
                throw IllegalStateException("Both local database offline",e2)
            }
        }
    }


    override suspend fun saveWorkout(
        workout: Workout,
        userId: String
    ) {
        val entity = WorkoutMapper.toEntity(workout, userId)
        try {
            initLocalClient()
            localDataSource.saveWorkoutLoc(entity)
            Log.i(TAG,"Workout successfully saved to local")
        }catch (e: Exception){
            Log.w(TAG,"local save failed.", e)
            try {
                remoteRepositoryImpl.saveWorkout(workout, userId)
                Log.i(TAG,"Workout successfully saved to remote Atlas buffer.")
            }catch (e: Exception){
                Log.e(TAG,"CRITICAL: Both Local and Remote saves failed.", e)
                throw IllegalStateException("Failed to save workout to any store.", e)
        }

        }
    }

    override suspend fun getWorkoutsByUser(userId: String, limit: Int, offset: Int): List<Workout> {
            try {
                initLocalClient()
                Log.i(TAG, "Local DB connected. Syncing from remote")
                if (offset == 0) {
                    Log.d(TAG, "Loading first page: Attempting to sync remote data to local DB...")
                    syncRemoteToLocal(userId)
                }
                val localEntity = localDataSource.getWorkoutByUserLoc(userId, limit, offset)
                Log.i(TAG, "Found ${localEntity.size} local workouts after sync.")
                return localEntity.map { WorkoutMapper.fromEntity(it) }
            }catch (e: Exception){
                Log.e(TAG, "Local read failed Reading directly from remote Atlas buffer.", e)
                return remoteRepositoryImpl.getWorkoutsByUser(userId)
            }
    }

    override suspend fun saveDataPoints(
        dataPoint: List<DataPoint>,
        workoutId: String
    ) {
        val entities = dataPoint.map{ WorkoutMapper.toEntity(it, workoutId) }
        try {
            initLocalClient()
            localDataSource.saveDataPointEntities(entities)
            Log.i(TAG, "${entities.size} data points successfully saved to local Time Series collection.")
        }catch (e: Exception){
            try {
                remoteRepositoryImpl.saveDataPoints(dataPoint, workoutId)
                Log.i(TAG, "${dataPoint.size} data points successfully saved to remote Atlas buffer.")
            }catch (e: Exception){
                Log.e(TAG, "Both Local and Remote saves for Data Points failed.", e)
                throw IllegalStateException("Failed to save data points to any store.", e)
            }
        }
    }

    override suspend fun getWorkoutStats(workoutId: String): WorkoutStats? {
        Log.i(TAG,"Getting stats")
        try {
            initLocalClient()
            Log.i(TAG,"Getting stats for $workoutId")
            return analyticsDataSource.getWorkoutStats(workoutId)

        }catch (e: Exception){
            Log.e(TAG, "Failed to get local stats for $workoutId", e)
            return null
        }

    }

    override suspend fun getChartData(workoutId: String): List<ChartDataPoint> {

        try {
            initLocalClient()
            return analyticsDataSource.getChartData(workoutId)

        }catch (e: Exception){
            Log.e(TAG, "Failed to get local chart data for $workoutId", e)
            return emptyList()
        }
    }

    override suspend fun getStatsInArea(
        workoutId: String,
        polygon: List<List<Double>>
    ): List<WorkoutStats> {
        try {
            return analyticsDataSource.getStatsInArea(workoutId, polygon)
        }catch (e: Exception){
            Log.e("Repo", "Error in getStatsInArea", e)
            return emptyList()
        }
    }

    override suspend fun getPeriodStats(
        userId: String,
        mode: String,
        userWeight: Double
    ): List<PeriodStats> {
        return try {
            initLocalClient()
            analyticsDataSource.getPeriodStats(userId, mode, userWeight)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to aggregate period stats", e)
            emptyList()
        }
    }

    override suspend fun getOptimalTempStats(userId: String): List<TempStat> {
        return try {
            analyticsDataSource.getOptimalTempStats(userId)
        }catch (e: Exception) {
            Log.e(TAG, "Error fetching temp stats",e)
            emptyList()
        }
    }

    override suspend fun getRunWeatherData(userId: String): List<RunWeatherPoint> {
        return try {
            analyticsDataSource.getRunWeatherPoints(userId)
        }catch (e: Exception){
            Log.e(TAG, "Error fetching data RunweatherPoints",e)
            emptyList()
        }
    }

    override suspend fun getDataPointsForWorkout(workoutId: String): List<DataPoint> {
        try {
            initLocalClient()
            val localEntities = localDataSource.getDataPoints(workoutId)
            if (localEntities.isNotEmpty()) {
                Log.d(TAG, "Found ${localEntities.size} data points in local storage")
                return localEntities.map { WorkoutMapper.fromEntity(it) }
            } else {
                Log.w(TAG, "Local storage has 0 points for $workoutId remote fetching")
            }

//            val entities = localDataSource.getDataPoints(workoutId)
//            return entities.map { WorkoutMapper.fromEntity(it) }

        } catch (e: Exception) {
            Log.e(TAG, "Failed to get data points from local store", e)
        }
        return try {
            val remotePoints = remoteRepositoryImpl.getDataPointsForWorkout(workoutId)
            Log.d(TAG, "Found ${remotePoints.size} data points on remote")
            remotePoints
        }catch (e: Exception){
            Log.e(TAG, "Failed to fetch data from remote as well")
            emptyList()
        }
    }

    private suspend fun syncRemoteToLocal(userId: String){
        val remoteWorkout: List<Workout>
        try {
            remoteWorkout = remoteRepositoryImpl.getWorkoutsByUser(userId)
            if(remoteWorkout.isEmpty()){
                Log.i(TAG,"Atlas is empty")
                return
            }
            Log.i(TAG, "Found ${remoteWorkout.size} workouts to sync")
        }catch (e: Exception){
            Log.w(TAG, "Failed to connect to remote Atlas buffer during sync attempt. Skipping sync.", e)
            return
        }

        val successfullySyncedIds = mutableListOf<String>()
        val remoteImpl = remoteRepositoryImpl as? WorkoutRemoteRepositoryImpl
        for (workout in remoteWorkout){
            try {
                localDataSource.saveWorkoutLoc(WorkoutMapper.toEntity(workout, userId))
                Log.d(TAG, "Syncing data points for workout: ${workout._id}")
                val dataPoints = remoteRepositoryImpl.getDataPointsForWorkout(workout._id)
                if (dataPoints.isNotEmpty()){
                    val dataPointsEntities = dataPoints.map{
                        WorkoutMapper.toEntity(it , workout._id)
                    }
                    localDataSource.saveDataPointEntities(dataPointsEntities)
                    Log.d(TAG, "Successfully synced ${dataPoints.size} data points for ${workout._id}")
                }else{
                    Log.w(TAG, "No data points found in remote for workout ${workout._id}")
                }
                successfullySyncedIds.add(workout._id)

            }catch (e: Exception){
                Log.w(TAG, "Failed to insert workout ${workout._id} into Local Primary. Assuming Duplicate ID or transient issue. Skipping this workout.", e)
            }
        }

        if (successfullySyncedIds.isNotEmpty()){
            remoteImpl?.deleteWorkouts(successfullySyncedIds)
            Log.i(TAG, "Successfully synced")
        }else{
            Log.w(TAG, "Failed to snyc")
        }

    }



}