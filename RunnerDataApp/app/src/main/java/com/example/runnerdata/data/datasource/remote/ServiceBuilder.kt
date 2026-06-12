package com.example.runnerdata.data.datasource.remote

import com.example.runnerdata.data.manager.AuthManager
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

object ServiceBuilder {
    private val moshi = Moshi.Builder()
        .add (KotlinJsonAdapterFactory())
        .add (DateAdapter())
        .build()

    fun createOkHttpClient(authManager: AuthManager? = null): OkHttpClient {
        val builder =  OkHttpClient.Builder()
            .connectTimeout(90, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(90, TimeUnit.SECONDS)
        authManager?.let {
            builder.addInterceptor(AuthInterceptor(it))
        }
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }
        builder.addInterceptor(loggingInterceptor)

        authManager?.let {
            builder.addInterceptor(AuthInterceptor(it))
        }

        return builder.build()
    }


    fun <T> builderService(baseUrl: String, service: Class<T>, authManager: AuthManager? = null): T {
        val retrofit = Retrofit.Builder()
            .baseUrl(baseUrl)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .client(createOkHttpClient(authManager))
            .build()
        return retrofit.create(service)
    }


}