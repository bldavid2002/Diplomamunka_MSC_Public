package com.example.runnerdata.data.datasource.local.workout

import android.content.Context
import android.util.Log
import com.example.runnerdata.data.datasource.local.MongoConnectionManager
import com.example.runnerdata.data.entity.DataPointEntity
import com.example.runnerdata.data.entity.GeoPointEntity
import com.example.runnerdata.data.entity.WorkoutEntity
import com.example.runnerdata.data.model.ChartDataPoint
import com.example.runnerdata.data.model.Workout
import com.example.runnerdata.data.model.WorkoutStats
import com.example.runnerdata.ui.history.WorkoutHistoryAdapter
import com.mongodb.client.model.geojson.Polygon
import com.mongodb.ConnectionString
import com.mongodb.MongoClientSettings
import com.mongodb.client.model.Accumulators
import com.mongodb.client.model.Accumulators.avg
import com.mongodb.client.model.Accumulators.first
import com.mongodb.client.model.Accumulators.last
import com.mongodb.client.model.Accumulators.max
import com.mongodb.client.model.Accumulators.min
import com.mongodb.client.model.Aggregates
import com.mongodb.client.model.CreateCollectionOptions
import com.mongodb.client.model.Filters
import com.mongodb.client.model.IndexOptions
import com.mongodb.client.model.Indexes
import com.mongodb.client.model.Projections
import com.mongodb.client.model.ReplaceOneModel
import com.mongodb.client.model.ReplaceOptions
import com.mongodb.client.model.Sorts
import com.mongodb.client.model.TimeSeriesGranularity
import com.mongodb.client.model.TimeSeriesOptions
import com.mongodb.client.model.geojson.LineString
import com.mongodb.client.model.geojson.Position
import com.mongodb.reactivestreams.client.MongoClient
import com.mongodb.reactivestreams.client.MongoClients
import com.mongodb.reactivestreams.client.MongoCollection
import com.mongodb.reactivestreams.client.MongoDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import org.bson.codecs.configuration.CodecRegistries.fromProviders
import org.bson.codecs.configuration.CodecRegistries.fromRegistries
import org.bson.codecs.pojo.PojoCodecProvider
import javax.inject.Inject
import io.reactivex.rxjava3.core.Single
import kotlinx.coroutines.rx3.await
import io.reactivex.rxjava3.core.Flowable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.reactive.awaitFirstOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.bson.BsonDocument
import org.bson.BsonInt32
import org.bson.BsonString
import org.bson.Document
import java.util.Arrays


class LocalWorkoutDataSourceImpl  @Inject constructor(private val connectionManager: MongoConnectionManager): LocalWorkoutDataSource{


    companion object{
        private const val TAG = "MongoWorkoutDataSource"
        private const val DATABASE_NAME = "RunnerDataLocal"
        private const val COLLECTION_WORKOUT = "localWorkouts"
        private const val COLLECTION_DATA_POINTS = "localDataPoints"
        private const val MONGO_LOCAL_URI = "URI"



    }

    override suspend fun initClient(mongoUri: String) {
        connectionManager.init(mongoUri)
        connectionManager.isInitialized()

    }

    override suspend fun saveWorkoutLoc(entity: WorkoutEntity) {

        if (entity.id.isBlank()){
            Log.e(TAG, "Attempting to save workout with empty _id. Aborting.")
            throw IllegalArgumentException("WorkoutEntity must have a non-blank _id for local save.")
        }
        if (!connectionManager.isInitialized()) {
            throw IllegalStateException("Database not initialized. Call initClient first.")
        }
        try {
            Log.d(TAG, "Attempting to save workout locally: ${entity.id}")
            val filter = Filters.eq("_id", entity.id)
            val option = ReplaceOptions().upsert(true)
            val workoutCollection = connectionManager.database.getCollection(COLLECTION_WORKOUT, WorkoutEntity::class.java)
            Log.d(TAG, "Attempting to save workout locally: ${entity.id}")
            Single.fromPublisher(workoutCollection.replaceOne(filter,entity,option)).await()
            Log.d(TAG, "Workout saved successfully to local MongoDB.")
        }catch (e: Exception){
            Log.e(TAG, "Failed to save workout to local MongoDB", e)
            throw e
        }

    }

    override suspend fun saveDataPointEntities(entities: List<DataPointEntity>) {
        if(entities.isEmpty()) return

        if (!connectionManager.isInitialized()) {
            throw IllegalStateException("Database not initialized.")
        }
        try {
            val dataPointCollection = connectionManager.database.getCollection(COLLECTION_DATA_POINTS, DataPointEntity::class.java)
            Log.d(TAG, "Attempting to save ${entities.size} data points to Time series data")
            Single.fromPublisher(dataPointCollection.insertMany(entities)).await()
        }catch (e: Exception){
            Log.e(TAG, "Faild to save data points to Time Series collection", e)
            throw e
        }
    }





    override suspend fun getDataPoints(workoutId: String): List<DataPointEntity> {
        if (!connectionManager.isInitialized()) return emptyList()
        val dataPointCollection = connectionManager.database.getCollection(COLLECTION_DATA_POINTS, DataPointEntity::class.java)
        Log.d(TAG, "getDataPoints: Querying data points for workoutId: '$workoutId'")
        val filter = Filters.eq("workoutId", workoutId)
        val sort = Sorts.ascending("timestamp")

        return try {
            val results = Flowable.fromPublisher(dataPointCollection.find(filter).sort(sort))
                .toList()
                .await()
            Log.d(TAG, "getDataPoints: Found ${results.size} data points.")
            results
        } catch (e: Exception) {
            Log.e(TAG, "getDataPoints: Query FAILED", e)
            emptyList()
        }
    }

    override suspend fun getWorkoutByUserLoc(userId: String, limit: Int, offest: Int): List<WorkoutEntity> {
        if (!connectionManager.isInitialized()) return emptyList()
        val workoutCollection = connectionManager.database.getCollection(COLLECTION_WORKOUT, WorkoutEntity::class.java)
        Log.d(TAG, "getWorkoutByUserLoc: Querying for userId: '$userId'")
        val resultPublisher = workoutCollection.find(Filters.eq("userId", userId))
            .sort(Sorts.descending("startTime"))
            .skip(offest)
            .limit(limit)

        val results = Flowable.fromPublisher(resultPublisher)
            .toList()
            .await()

        Log.d(TAG, "getWorkoutByUserLoc: MongoDB query found ${results.size} entities.")
        if (results.isNotEmpty()) {
            Log.d(TAG, "getWorkoutByUserLoc: First entity _id is: '${results[0].id}'")
        }
        return results
    }



}