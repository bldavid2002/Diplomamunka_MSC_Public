package com.example.runnerdata.data.repository


import com.example.runnerdata.data.entity.LoginResponse
import com.example.runnerdata.data.entity.RegisterResponse

interface AuthRepository {
    suspend fun login(email: String, password: String): LoginResponse
    suspend fun register(username: String, email: String, password: String): RegisterResponse

    suspend fun fetchLatestProfile()
}