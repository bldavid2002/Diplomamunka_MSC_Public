package com.example.runnerdata.data.manager

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore

val Context.authDataStore by preferencesDataStore("auth_prefs")