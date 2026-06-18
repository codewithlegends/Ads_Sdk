package com.ads

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings


object RemoteConfig {
    private const val TAG = "RemoteConfig"

    private val remoteConfig: FirebaseRemoteConfig by lazy {
        FirebaseRemoteConfig.getInstance()
    }

    fun init(context: Context, onComplete: () -> Unit = {}) {
        try {
            // Ensure Firebase is initialized
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context)
            }

            val configSettings = remoteConfigSettings {
                minimumFetchIntervalInSeconds = 3600
            }
            remoteConfig.setConfigSettingsAsync(configSettings)

            remoteConfig.fetchAndActivate()
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        Log.d(TAG, "Config params updated: ${task.result}")
                    } else {
                        Log.d(TAG, "Config fetch failed")
                    }
                    onComplete()
                }
        } catch (e: Exception) {
            Log.e(TAG, "RemoteConfig init error: ${e.message}")
            onComplete()
        }
    }

    fun getString(key: String): String {
        return try {
            remoteConfig.getString(key)
        } catch (e: Exception) {
            ""
        }
    }

    fun getBoolean(key: String): Boolean = try { remoteConfig.getBoolean(key) } catch (e: Exception) { false }
    fun getLong(key: String): Long = try { remoteConfig.getLong(key) } catch (e: Exception) { 0L }
    fun getDouble(key: String): Double = try { remoteConfig.getDouble(key) } catch (e: Exception) { 0.0 }
}
