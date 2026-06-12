package com.example.runnerdata.data.repository

import android.util.Log
import com.example.runnerdata.data.datasource.remote.AuthApiService
import com.example.runnerdata.data.entity.LoginRequest
import com.example.runnerdata.data.entity.LoginResponse
import com.example.runnerdata.data.entity.RegisterRequest
import com.example.runnerdata.data.entity.RegisterResponse
import com.example.runnerdata.data.manager.AuthManager
import com.example.runnerdata.data.model.UserUpdate
import javax.inject.Inject

class AuthRepositoryImpl @Inject constructor(private val api: AuthApiService, private val authManager: AuthManager): AuthRepository {
    override suspend fun login(
        email: String,
        password: String
    ): LoginResponse {
        val response = api.login(LoginRequest(email, password))
        authManager.saveToken(response.access_token)
        try{
            val profile = api.getUserProfile()
            authManager.saveUserId(profile.validId)
            authManager.saveWeight(profile.weight)
            Log.d("AuthRepo", "Profile synced: ${profile.weight}kg")
        }catch (e: Exception){
            Log.e("AuthRepo", "Failed to sync profile on login", e)
            authManager.saveWeight(75.0)
        }
        return response
    }

    override suspend fun register(
        username: String,
        email: String,
        password: String
    ): RegisterResponse {
        return api.register(RegisterRequest(username, email, password))
    }

    override suspend fun fetchLatestProfile() {
        try {
            val profile = api.getUserProfile()
            authManager.saveUserId(profile.validId)
            authManager.saveWeight(profile.weight) // <--- This triggers the UI update
        } catch (e: Exception) {
            Log.e("AuthRepo", "Profile fetch failed", e)
        }
    }


    suspend fun updateUserWeight(weight: Double){
        try {
            val response = api.updateProfile(UserUpdate(weight))
            authManager.saveWeight(response.weight)

        }catch (e: Exception){
            Log.d("AuthRepo", "Error AuthImpl Weight sync",e)
        }

    }
}