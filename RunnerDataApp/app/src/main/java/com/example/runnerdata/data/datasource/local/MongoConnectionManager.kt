package com.example.runnerdata.data.datasource.local

import android.util.Log
import com.example.runnerdata.data.entity.DataPointEntity
import com.example.runnerdata.data.entity.WorkoutEntity
import com.example.runnerdata.data.model.ChartDataPoint
import com.example.runnerdata.data.model.PeriodStats
import com.example.runnerdata.data.model.RunWeatherPoint
import com.example.runnerdata.data.model.TempStat
import com.example.runnerdata.data.model.WorkoutStats
import com.mongodb.ConnectionString
import com.mongodb.MongoClientSettings
import com.mongodb.client.model.CreateCollectionOptions
import com.mongodb.client.model.Indexes
import com.mongodb.client.model.TimeSeriesGranularity
import com.mongodb.client.model.TimeSeriesOptions
import com.mongodb.reactivestreams.client.MongoClient
import com.mongodb.reactivestreams.client.MongoClients
import com.mongodb.reactivestreams.client.MongoDatabase
import io.reactivex.rxjava3.core.Flowable
import kotlinx.coroutines.rx3.await
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.bson.codecs.configuration.CodecRegistries.fromProviders
import org.bson.codecs.configuration.CodecRegistries.fromRegistries
import org.bson.codecs.pojo.PojoCodecProvider
import org.jetbrains.annotations.Async
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MongoConnectionManager @Inject constructor(){

    private val TAG = "MongoManager"
    private lateinit var  client : MongoClient
    lateinit var database: MongoDatabase
        private set
    private val initMutex = Mutex()
    private var currentMongoUri: String = ""

    suspend fun init(mongoUri: String){
        initMutex.withLock {
            if (this::client.isInitialized && mongoUri == currentMongoUri)return
            if (this::client.isInitialized){
                try {
                    client.close()
                }catch (e: Exception){
                    Log.e(TAG ,"Error closing", e)
                }
            }

            currentMongoUri = mongoUri
            currentMongoUri = mongoUri
            val pojoCodecRegistry = fromProviders(
                PojoCodecProvider.builder().automatic(true).register(
                    WorkoutEntity::class.java,
                    DataPointEntity::class.java,
                    PeriodStats::class.java,
                    WorkoutStats::class.java,
                    ChartDataPoint::class.java,
                    TempStat::class.java,
                    RunWeatherPoint::class.java

                ).build()
            )

            val codecRegistry = fromRegistries(MongoClients.getDefaultCodecRegistry(), pojoCodecRegistry)
            val settings = MongoClientSettings.builder()
                .applyConnectionString(ConnectionString(mongoUri))
                .codecRegistry(codecRegistry)
                .build()

            client = MongoClients.create(settings)
            database = client.getDatabase("RunnerDataLocal")

            val collectionOption = CreateCollectionOptions().timeSeriesOptions(
                TimeSeriesOptions("timestamp")
                    .metaField("workoutId")
                    .granularity(TimeSeriesGranularity.SECONDS)
            )
            try {
                Flowable.fromPublisher(
                    database.createCollection("localDataPoints", collectionOption)
                ).ignoreElements().await()
            } catch (e: Exception) {
                Log.e(TAG,"Error during Time Series Check")
            }


            try {
                val dataPointCollection = database.getCollection("localDataPoints", DataPointEntity::class.java)
                Flowable.fromPublisher(
                    dataPointCollection.createIndex(Indexes.geo2dsphere("location"))
                ).ignoreElements().await()
            } catch (e: Exception) {
                Log.e(TAG, "ERROR during Geo Index",e)
            }


            Log.d(TAG, "Database initialized")
        }
    }
    fun isInitialized() = this::database.isInitialized
}