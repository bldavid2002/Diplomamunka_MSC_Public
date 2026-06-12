package com.example.runnerdata.data.datasource.local.workout

import android.util.Log
import com.example.runnerdata.data.datasource.local.MongoConnectionManager
import com.example.runnerdata.data.entity.DataPointEntity
import com.example.runnerdata.data.entity.WorkoutEntity
import com.example.runnerdata.data.model.ChartDataPoint
import com.example.runnerdata.data.model.PeriodStats
import com.example.runnerdata.data.model.RunWeatherPoint
import com.example.runnerdata.data.model.TempStat
import com.example.runnerdata.data.model.Workout
import com.example.runnerdata.data.model.WorkoutStats
import com.mongodb.client.model.Accumulators
import com.mongodb.client.model.Accumulators.avg
import com.mongodb.client.model.Accumulators.max
import com.mongodb.client.model.Accumulators.min
import com.mongodb.client.model.Aggregates
import com.mongodb.client.model.BsonField
import com.mongodb.client.model.Filters
import com.mongodb.client.model.Projections
import com.mongodb.client.model.Sorts
import com.mongodb.client.model.geojson.Polygon
import com.mongodb.client.model.geojson.Position
import com.mongodb.reactivestreams.client.MongoCollection
import io.reactivex.rxjava3.core.Flowable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.reactive.awaitFirstOrNull
import kotlinx.coroutines.rx3.await
import org.bson.BsonDocument
import org.bson.BsonInt32
import org.bson.BsonString
import org.bson.Document
import java.util.Arrays
import javax.inject.Inject
import com.mongodb.client.model.BucketOptions
import com.mongodb.client.model.WindowOutputFields
import com.mongodb.client.model.Windows

class MongoAnalyticsDataSource @Inject constructor(private val connectionManager: MongoConnectionManager): WorkoutAnalyticsDataSource {
    private val TAG = "MongoAnalyticsDataSource"


    private fun getDataPointCollection(): MongoCollection<DataPointEntity>? {
        if (!connectionManager.isInitialized()) return null
        return connectionManager.database.getCollection("localDataPoints", DataPointEntity::class.java)
    }

    override suspend fun getWorkoutStats(workoutId: String): WorkoutStats? {
        val dataPointCollection = getDataPointCollection() ?: return null
        Log.d(TAG, "getWorkoutStats: Attempting aggregation for workoutId: '$workoutId'")
        val pipeline = listOf(
            Aggregates.match(Filters.eq("workoutId", workoutId)),

            Aggregates.sort(Sorts.ascending("timestamp")),

            Document("\$setWindowFields", Document()
                .append("sortBy", Document("timestamp", 1))
                .append("output", Document("prevAltitude", Document()
                    .append("\$shift", Document()
                        .append("output", "\$altitude")
                        .append("by", -1)
                    )
                ))
            ),

            Aggregates.addFields(
                com.mongodb.client.model.Field("elevationDiff",
                    Document("\$subtract", Arrays.asList("\$altitude", "\$prevAltitude"))
                )
            ),

            Aggregates.group(
                "\$workoutId",
                avg("avgHeartRate", "\$heartRate"),
                max("maxHeartRate", "\$heartRate"),
                min("minHeartRate", "\$heartRate"),
                avg("avgSpeed", "\$speed"),
                max("maxSpeed", "\$speed"),
                min("minAltitude", "\$altitude"),
                max("maxAltitude", "\$altitude"),
                max("totalSteps", "\$steps"),

                Accumulators.sum("totalElevationGain",
                    Document("\$cond", Arrays.asList(
                        Document("\$gt", Arrays.asList("\$elevationDiff", 0.0)),
                        "\$elevationDiff",
                        0.0
                    ))
                )
            ),

            Aggregates.project(
                Projections.fields(
                    Projections.excludeId(),
                    Projections.include(
                        "avgHeartRate", "maxHeartRate", "minHeartRate",
                        "avgSpeed", "maxSpeed", "totalSteps", "totalElevationGain"
                    )
                )
            )
        )

        Log.d(TAG, "getWorkoutStats: Pipeline created. Starting aggregation query...")
        val resultPublisher = dataPointCollection.aggregate(pipeline, WorkoutStats::class.java)

        return try {
            val statsResult = Flowable.fromPublisher(resultPublisher).awaitFirstOrNull()
            Log.d(TAG, "getWorkoutStats: Aggregation finished. Result: $statsResult")
            statsResult
        } catch (e: Exception) {
            Log.e(TAG, "getWorkoutStats: Aggregation FAILED with exception", e)
            null
        }
    }

    override suspend fun getChartData(workoutId: String): List<ChartDataPoint> {
        val dataPointCollection = getDataPointCollection() ?: return emptyList()

        Log.d(TAG, "getChartsData: Aggegation chart data for $workoutId")

        val pipeline = listOf(
            Aggregates.match(Filters.eq("workoutId",workoutId)),
            Aggregates.group(
                BsonDocument("\$dateTrunc", BsonDocument()
                    .append("date", BsonString("\$timestamp"))
                    .append("unit", BsonString("second"))
                    .append("binSize", BsonInt32(15))
                ),

                Accumulators.avg("avgHeartRate", "\$heartRate"),
                Accumulators.avg("avgSpeed", "\$speed"),
                Accumulators.avg("avgAltitude", "\$altitude")

            ),
            Aggregates.project(
                Projections.fields(
                    Projections.computed("timeStamp" ,"\$_id"),
                    Projections.include("avgHeartRate", "avgSpeed", "avgAltitude"),
                    Projections.excludeId()
                )
            ),

            Aggregates.sort(Sorts.ascending("timeStamp"))
        )
        val resultPublisher = dataPointCollection.aggregate(pipeline, ChartDataPoint::class.java)

        return try {
            val result = Flowable.fromPublisher(resultPublisher).toList().await()
            Log.d(TAG, "getChartData: Found ${result.size} chart data points")
            result
        }catch (e: Exception){
            Log.e(TAG, "getChartData: Aggregation Faild", e)
            emptyList()
        }
    }

    override suspend fun getStatsInArea(
        workoutId: String,
        areaPoints: List<List<Double>>
    ): List<WorkoutStats> {
        val dataPointCollection = getDataPointCollection() ?: return emptyList()
        Log.d(TAG, "getStatsInArea: Calculating segmented stats for polygon in MongoDB")
        val position = areaPoints.map { Position(it[0], it[1]) }
        val finalPositions = if (position.isNotEmpty() && position.first() != position.last()){
            position + position.first()
        } else {
            position
        }
        if (finalPositions.size < 4 ) return emptyList()
        val geometry = Polygon(finalPositions)

        val pipeline = listOf(

            Aggregates.match(
                Filters.and(
                    Filters.eq("workoutId", workoutId),
                    Filters.geoWithin("location", geometry)
                )
            ),
            Aggregates.sort(Sorts.ascending("timestamp")),
            Document("\$setWindowFields", Document()
                .append("sortBy", Document("timestamp", 1))
                .append("output", Document("prevTimestamp", Document()
                    .append("\$shift", Document()
                        .append("output", "\$timestamp")
                        .append("by", -1)
                        .append("default", null)
                    )
                ))
            ),
            Aggregates.addFields(
                com.mongodb.client.model.Field("timeDiffMillis",
                    Document("\$subtract", Arrays.asList("\$timestamp", "\$prevTimestamp"))
                )
            ),
            Aggregates.addFields(
                com.mongodb.client.model.Field("isNewSegment",
                    Document("\$cond", Arrays.asList(
                        Document("\$or", Arrays.asList(
                            Document("\$eq", Arrays.asList("\$prevTimestamp", null)),
                            Document("\$gt", Arrays.asList("\$timeDiffMillis", 30000L))
                        )),
                        1,
                        0
                    ))
                )
            ),
            Document("\$setWindowFields", Document()
                .append("sortBy", Document("timestamp", 1))
                .append("output", Document("segmentId", Document()
                    .append("\$sum", "\$isNewSegment")
                    .append("window", Document()
                        .append("documents", Arrays.asList("unbounded", "current"))
                    )
                ))
            ),
            Aggregates.group(
                "\$segmentId",
                Accumulators.avg("avgHeartRate", "\$heartRate"),
                Accumulators.avg("avgSpeed", "\$speed"),
                Accumulators.max("maxSpeed", "\$speed"),
                Accumulators.max("maxHeartRate", "\$heartRate"),
                Accumulators.min("minAltInSeg", "\$altitude"),
                Accumulators.max("maxAltInSeg", "\$altitude"),
                Accumulators.min("startTime", "\$timestamp"),
                Accumulators.max("endTime", "\$timestamp")
            ),
            Aggregates.project(
                Projections.fields(
                    Projections.excludeId(),
                    Projections.include("avgHeartRate", "avgSpeed", "maxSpeed", "maxHeartRate"),
                    Projections.computed("totalElevationGain",
                        Document("\$subtract", Arrays.asList("\$maxAltInSeg", "\$minAltInSeg"))
                    ),
                    Projections.computed("totalSteps",
                        Document("\$toInt",
                            Document("\$divide", Arrays.asList(
                                Document("\$subtract", Arrays.asList("\$endTime", "\$startTime")),
                                1000L
                            ))
                        )
                    )
                )
            ),
            Aggregates.sort(Sorts.ascending("_id"))
        )

        val resultPublisher = dataPointCollection.aggregate(pipeline, WorkoutStats::class.java)

        return try {
            val result = Flowable.fromPublisher(resultPublisher).toList().await()
            Log.d(TAG, "getStatsInArea: Calculated ${result.size} segments via MongoDB aggregation.")
            result
        } catch (e: Exception) {
            Log.e(TAG, "getStatsInArea: Aggregation Failed", e)
            emptyList()
        }
    }

    override suspend fun getPeriodStats(
        userId: String,
        mode: String,
        userWeight: Double
    ): List<PeriodStats> {
        if(!connectionManager.isInitialized()) return  emptyList()
        val workoutCollection = connectionManager.database.getCollection("localWorkouts", WorkoutEntity::class.java)
        Log.d(TAG, "Aggregation period Stats for $userId by $mode")
        val pipeline = listOf(
            Aggregates.match(Filters.eq("userId", userId)),

            Aggregates.project(
                Projections.fields(
                    Projections.computed("startTimeDate", Document("\$toDate", "\$startTime")),
                    Projections.computed("distDouble", Document("\$toDouble", "\$totalDistance")),
                    Projections.computed("stepsInt", Document("\$toInt", "\$steps"))
                )
            ),
            Aggregates.group(
                Document("\$dateTrunc", Document("date", "\$startTimeDate")
                    .append("unit", mode)
                    .append("binSize", 1)),

                Accumulators.sum("totalDistance", "\$distDouble"),
                Accumulators.sum("totalSteps", "\$stepsInt"),
                Accumulators.sum("runCount", 1),
                Accumulators.min("label", "\$startTimeDate")
            ),
            Aggregates.project(
                Projections.fields(
                    Projections.excludeId(),
                    Projections.include("label","totalDistance","runCount"),
                    Projections.computed("totalSteps","\$totalSteps"),
                    Projections.computed("totalCalories",
                        Document("\$toInt",
                            Document("\$multiply", Arrays.asList(
                                Document("\$divide", Arrays.asList("\$totalDistance", 1000)),
                                userWeight,
                                1.036
                            ))
                        )
                    ),
                    Projections.computed("avgSpeed", Document("\$literal", 0.0)),
                    Projections.computed("avgHeartRate", Document("\$literal", 0))
                )
            ),
            Aggregates.sort(Sorts.ascending("label"))
        )

        return try {
            val resultPublisher = workoutCollection.aggregate(pipeline, PeriodStats::class.java)
            val results = Flowable.fromPublisher(resultPublisher).toList().await()
            Log.d(TAG, "Aggregation found ${results.size} periods")
            if (results.isNotEmpty()) {
                Log.d(TAG, "First result: Distance=${results[0].totalDistance}, Label=${results[0].label}")
            }
            results
        } catch (e: Exception) {
            Log.e(TAG, "Period Aggregation Failed", e)
            emptyList()
        }
    }

    override suspend fun getOptimalTempStats(userId: String): List<TempStat> {
        if (!connectionManager.isInitialized()) return emptyList()

        val collection = connectionManager.database.getCollection("localWorkouts", WorkoutEntity::class.java)
        val bucketOptions = BucketOptions()
            .defaultBucket(999)
            .output(
                listOf(
                    Accumulators.avg("avgSpeed", "\$calculatedSpeedKmh"),
                    Accumulators.sum("count", 1)
                )
            )

        val pipeline = listOf(

            Aggregates.match(Filters.and(
                Filters.eq("userId", userId),
                Filters.ne("avgTemperature", null),
                Filters.ne("endTime", null)
            )),

            Aggregates.project(
                Projections.fields(
                    Projections.include("avgTemperature"),
                    Projections.computed("calculatedSpeedKmh",
                        Document("\$multiply", Arrays.asList(
                            Document("\$divide", Arrays.asList(
                                "\$totalDistance",
                                Document("\$divide", Arrays.asList(
                                    Document("\$subtract", Arrays.asList("\$endTime", "\$startTime")),
                                    1000.0
                                ))
                            )),
                            3.6
                        ))
                    )
                )
            ),


            Aggregates.bucket(
                "\$avgTemperature",
                listOf(-5.0, 5.0, 15.0, 25.0, 35.0),
                bucketOptions
            )
        )

        return try {
            val results = Flowable.fromPublisher(collection.aggregate(pipeline, TempStat::class.java))
                .toList()
                .await()
            Log.d(TAG, "getOptimalTempStats: Found ${results.size} buckets")
            results
        } catch (e: Exception) {
            Log.e(TAG, "getOptimalTempStats: Failed", e)
            emptyList()
        }
    }

    override suspend fun getRunWeatherPoints(userId: String): List<RunWeatherPoint> {
        if (!connectionManager.isInitialized()) return emptyList()
        val collection = connectionManager.database.getCollection("localWorkouts", WorkoutEntity::class.java)

        val pipeline = listOf(
            Aggregates.match(Filters.and(
                Filters.eq("userId", userId),
                Filters.ne("avgTemperature", null),
                Filters.ne("endTime", null)
            )),
            Aggregates.project(
                Projections.fields(
                    Projections.include("avgTemperature"),
                    Projections.computed("avgSpeed",
                        Document("\$multiply", Arrays.asList(
                            Document("\$divide", Arrays.asList(
                                "\$totalDistance",
                                Document("\$divide", Arrays.asList(
                                    Document("\$subtract", Arrays.asList("\$endTime", "\$startTime")),
                                    1000.0
                                ))
                            )),
                            3.6
                        ))
                    )
                )
            )
        )

        return try {
            val result =
                Flowable.fromPublisher(collection.aggregate(pipeline, RunWeatherPoint::class.java))
                    .toList()
                    .await()
            Log.d(TAG, "getRunPoints found ${result.size} data points")
            result
        }catch (e: Exception){
            Log.e(TAG, "getRunWeatherPoints Failed", e)
            emptyList()
        }
    }
}