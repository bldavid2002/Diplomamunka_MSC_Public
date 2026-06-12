package com.example.runnerdata.ui.profile

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.runnerdata.data.manager.AuthManager
import com.example.runnerdata.data.repository.AuthRepositoryImpl
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

    sealed class ProfileState {
        object Idle : ProfileState()
        object Loading : ProfileState()
        data class Success(val message: String) : ProfileState()
        data class Error(val message: String) : ProfileState()
    }

    @HiltViewModel
    class ProfileViewModel @Inject constructor(
        private val repository: AuthRepositoryImpl,
        private val authManager: AuthManager
    ) : ViewModel() {

        private val _state = MutableStateFlow<ProfileState>(ProfileState.Idle)
        val state: StateFlow<ProfileState> = _state


        val currentWeight = authManager.getWeight()

        init {
            viewModelScope.launch {
                repository.fetchLatestProfile()
            }
        }

        fun saveWeight(weightInput: String) {
            val weight = weightInput.toDoubleOrNull()
            if (weight == null || weight <= 0 || weight > 300) {
                _state.value = ProfileState.Error("Invalid weight")
                return
            }

            viewModelScope.launch {
                _state.value = ProfileState.Loading
                try {
                    repository.updateUserWeight(weight)
                    _state.value = ProfileState.Success("Weight updated!")
                } catch (e: Exception) {
                    _state.value = ProfileState.Error("Failed: ${e.message}")
                    Log.e("ProfileDEBUG", "CRASH REPORT: ", e)
                }
            }
        }

        fun logout() {
            viewModelScope.launch {
                authManager.clearAll()
            }
        }
    }
