package com.example.runnerdata.dependencyInjection

import android.content.Context
import com.example.runnerdata.data.datasource.local.MongoConnectionManager
import com.example.runnerdata.data.datasource.local.WorkoutTrackingService
import com.example.runnerdata.data.datasource.local.location.LocationServices
import com.example.runnerdata.data.datasource.local.stepcounter.StepCounterService
import com.example.runnerdata.data.datasource.local.workout.LocalWorkoutDataSource
import com.example.runnerdata.data.datasource.local.workout.LocalWorkoutDataSourceImpl
import com.example.runnerdata.data.datasource.local.workout.MongoAnalyticsDataSource
import com.example.runnerdata.data.datasource.local.workout.WorkoutAnalyticsDataSource
import com.example.runnerdata.data.datasource.remote.AuthApiService
import com.example.runnerdata.data.datasource.remote.ServiceBuilder
import com.example.runnerdata.data.datasource.remote.WeatherApiService
import com.example.runnerdata.data.datasource.remote.WorkoutApiService
import com.example.runnerdata.data.manager.AuthManager
import com.example.runnerdata.data.manager.WorkoutManager
import com.example.runnerdata.data.repository.HeartRateRepository
import com.example.runnerdata.data.repository.HeartRateRepositoryImpl
import com.example.runnerdata.data.repository.StepRepository
import com.example.runnerdata.data.repository.StepRepositoryImpl
import com.example.runnerdata.data.repository.WeatherRepository
import com.example.runnerdata.data.repository.WorkoutDataRepository
import com.example.runnerdata.data.repository.WorkoutLocalRepositoryImpl
import com.example.runnerdata.data.repository.WorkoutRemoteRepositoryImpl
import com.example.runnerdata.data.repository.WorkoutRepository
import com.example.runnerdata.data.repository.WorkoutTrackingRepository
import com.example.runnerdata.data.repository.WorkoutTrackingRepositoryImpl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton


@Module
@InstallIn(SingletonComponent::class)
object DipInjModule {

    @Provides
    @Singleton
    fun provideAuthManager(@ApplicationContext context: Context): AuthManager{
        return AuthManager(context)
    }

    @Provides
    fun provideWeatherApi(): WeatherApiService = ServiceBuilder.builderService( "https://api.open-meteo.com/",
        WeatherApiService::class.java)


    @Provides
    fun provideWorkoutApi(authManager: AuthManager): WorkoutApiService = ServiceBuilder.builderService( "URL",
        WorkoutApiService::class.java, authManager)


    @Provides
    fun provideWeatherRepository(weatherApiService: WeatherApiService): WeatherRepository =
        WeatherRepository(weatherApiService)


    @Provides
    fun provideStepRepository(stepCounterService: StepCounterService ): StepRepository =
        StepRepositoryImpl(stepCounterService)

    @Provides
    fun providesHeartRateRepository(@ApplicationContext context: Context): HeartRateRepository =
        HeartRateRepositoryImpl(context)

    @Provides
    fun providesLocationService(@ApplicationContext context: Context): LocationServices =
        LocationServices(context)

    @Provides
    @Singleton
    fun provideAuthApi(authManager: AuthManager): AuthApiService = ServiceBuilder.builderService(
        "https://smartrun-backend.onrender.com",
        AuthApiService::class.java,
        authManager
    )

    @Provides
    fun providesStepCounterService(@ApplicationContext context: Context): StepCounterService {
        return StepCounterService(context)
    }

    @Provides
    @Singleton
    fun provideLocalWorkoutDataSource(
        manager: MongoConnectionManager
    ): LocalWorkoutDataSource {
        return LocalWorkoutDataSourceImpl(manager)
    }

    @Provides
    fun provideRemoteWorkoutRepository(workoutApi: WorkoutApiService): WorkoutDataRepository =
        WorkoutRemoteRepositoryImpl(workoutApi)

    @Provides
    fun provideWorkoutRepository(
        remoteRepo: WorkoutDataRepository,
        localDataSource: LocalWorkoutDataSource,
        analyticsDataSource: WorkoutAnalyticsDataSource,
        mongoConnectionManager: MongoConnectionManager
    ): WorkoutRepository = WorkoutLocalRepositoryImpl(remoteRepo, localDataSource, mongoConnectionManager, analyticsDataSource )

    @Provides
    fun providesWorkoutManager(repository: WorkoutRepository): WorkoutManager =
        WorkoutManager(repository)

    @Provides
    @Singleton
    fun provideWorkoutTrackingRepository(
        @ApplicationContext context: Context
    ): WorkoutTrackingRepository {
        return WorkoutTrackingRepositoryImpl(context)
    }

    @Provides
    @Singleton
    fun provideMongoConnectionManager(): MongoConnectionManager {
        return MongoConnectionManager()
    }

    @Provides
    @Singleton
    fun provideWorkoutAnalyticsDataSource(
        manager: MongoConnectionManager
    ): WorkoutAnalyticsDataSource {
        return MongoAnalyticsDataSource(manager)
    }

}
