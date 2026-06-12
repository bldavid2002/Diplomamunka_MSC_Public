package com.example.runnerdata.data.datasource.remote

import com.example.runnerdata.data.entity.LoginRequest
import com.example.runnerdata.data.entity.LoginResponse
import com.example.runnerdata.data.entity.RegisterRequest
import com.example.runnerdata.data.entity.RegisterResponse
import com.example.runnerdata.data.model.UserProfileResponse
import com.example.runnerdata.data.model.UserUpdate
import okhttp3.Request
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT

interface AuthApiService {
    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): RegisterResponse

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): LoginResponse


    @GET("auth/me")
    suspend fun getUserProfile(): UserProfileResponse

    @PUT("auth/profile")
    suspend fun updateProfile(@Body request: UserUpdate): UserProfileResponse
}