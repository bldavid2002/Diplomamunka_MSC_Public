package com.example.runnerdata.data.datasource.remote

import android.util.Log
import com.example.runnerdata.data.manager.AuthManager
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response

class AuthInterceptor(private val authManager: AuthManager): Interceptor {
    private val TAG = "AuthInterceptor"
    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()

        val token = runBlocking {
            authManager.getToken().firstOrNull()
        }

        if (token != null){
            Log.d(TAG, "Token found in DataStore. Using token for request: $token")
            val newRequest = originalRequest.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
            return chain.proceed(newRequest)
        }else{
            Log.w(TAG, "No token found in DataStore. Proceeding without authentication.")
        }
        return chain.proceed(originalRequest)
    }
}