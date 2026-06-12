package com.example.runnerdata.ui.auth


import android.util.Base64
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.runnerdata.data.manager.AuthManager
import com.example.runnerdata.data.repository.AuthRepositoryImpl
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import javax.inject.Inject
import kotlin.math.log
import com.auth0.android.jwt.JWT


sealed class AuthState {
    object Idle: AuthState()
    object Loading: AuthState()
    data class Success(val message: String): AuthState()
    data class Error(val error: String): AuthState()
}

@HiltViewModel
class AuthViewModel @Inject constructor(private val repository: AuthRepositoryImpl, private val authManager: AuthManager): ViewModel() {

    private val _state = MutableStateFlow<AuthState>(AuthState.Idle)
    val state: StateFlow<AuthState> = _state
    private val TAG = "AuthViewModel"

    private fun extractUserFromToken(token: String): String?{
        return try {
            val jwt = JWT(token)
            val userId = jwt.subject
            Log.d(TAG, "JWT Decoded. Subject: $userId")
            userId
        }catch (e: Exception){
            Log.e(TAG, "Failed to extract JWT")
            null
        }
    }

    fun login(email: String, password: String){
        viewModelScope.launch {
            _state.value = AuthState.Loading
            try {
                val response = repository.login(email, password)
                Log.d(TAG, "Login successful. Received access token ${response.access_token}")
                val userId = extractUserFromToken(response.access_token)
                if (userId != null){
                    authManager.saveToken(response.access_token)
                    authManager.saveUserId(userId)
                    Log.d(TAG, "Token saving initiated.| user id (${userId})")
                    _state.value = AuthState.Success("Login Successful (${userId})")
                }else{
                    _state.value = AuthState.Error("Login successful but User Id could not be extracted or something")
                }

            } catch (e: Exception){
                _state.value = AuthState.Error(e.message ?: "Unknown Error")

            }
        }
    }


    fun register(username: String, email: String, password: String){
        viewModelScope.launch {
            _state.value = AuthState.Loading
            Log.d(TAG, "Attempting registration for username: $username, email: $email")
            try {
                repository.register(username, email, password)
                val loginResponse = repository.login(email, password)
                authManager.saveToken(loginResponse.access_token)

                val userId = extractUserFromToken(loginResponse.access_token)
                if (userId != null){
                    authManager.saveToken(loginResponse.access_token)
                    authManager.saveUserId(userId)
                    Log.d(TAG, "Registration successful, user id: (${userId})")
                    _state.value = AuthState.Success("Login Successful")
                }else{
                    _state.value = AuthState.Error("Registration successful but User Id could not be extracted or something")
                }

            }catch (e: Exception){
                _state.value = AuthState.Error(e.message ?: "Unknown Error")
                Log.e(TAG, "Registration failed: ${e.message}", e)
            }
        }

    }
}