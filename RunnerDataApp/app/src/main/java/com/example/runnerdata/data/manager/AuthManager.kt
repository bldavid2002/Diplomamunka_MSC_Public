package com.example.runnerdata.data.manager

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow

class AuthManager(private val context: Context) {


    companion object{
        private const val  PREFS_NAME = "secure_auth_prefs"
        private val TOKEN_KEY = "jwt_token"
        private val USER_ID_KEY = "user_id"
        private val WEIGHT_KEY = "user_weight"

    }

    private val masterKey = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)

    private val sharedPreferences : SharedPreferences = EncryptedSharedPreferences.create(
        PREFS_NAME,
        masterKey,
        context,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    suspend fun saveToken(token: String){
       sharedPreferences.edit().putString(TOKEN_KEY, token).apply()
    }

    fun getToken(): Flow<String?> = getFlowForString(TOKEN_KEY)

    suspend fun clearToken(){
        sharedPreferences.edit().remove(TOKEN_KEY).apply()
    }

    suspend fun saveUserId(userId: String){
        sharedPreferences.edit().putString(USER_ID_KEY, userId).apply()
    }

    suspend fun clearUserId(){
        sharedPreferences.edit().remove(USER_ID_KEY).apply()
    }

    fun getUserId(): Flow<String?> = getFlowForString(USER_ID_KEY)

    suspend fun saveWeight(weight: Double){
        sharedPreferences.edit().putFloat(WEIGHT_KEY, weight.toFloat()).apply()

    }

    fun getWeight(): Flow<Double> = callbackFlow{
        val listener = SharedPreferences.OnSharedPreferenceChangeListener{ prefs, key ->
            if (key == WEIGHT_KEY){
                val weight = prefs.getFloat(WEIGHT_KEY, 75.0f).toDouble()
                trySend(weight)
            }
        }
        sharedPreferences.registerOnSharedPreferenceChangeListener(listener)
        val initialiWeight = sharedPreferences.getFloat(WEIGHT_KEY, 75.0f).toDouble()
        trySend(initialiWeight)
        awaitClose { sharedPreferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    suspend fun clearAll(){
        sharedPreferences.edit().clear().apply()
    }

    private fun getFlowForString(targetKey: String): Flow<String?> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
            if (key == targetKey) {
                trySend(prefs.getString(targetKey, null))
            }
        }
        sharedPreferences.registerOnSharedPreferenceChangeListener(listener)
        trySend(sharedPreferences.getString(targetKey, null))

        awaitClose { sharedPreferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

}