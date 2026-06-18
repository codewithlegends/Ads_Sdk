// AdViewModelFactory.kt
package com.editore.vidiogen.ads

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

class AdViewModelFactory private constructor(
    private val application: Application
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AdViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AdViewModel(application) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }

    companion object {
        @Volatile
        private var INSTANCE: AdViewModelFactory? = null

        fun getInstance(application: Application): AdViewModelFactory {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AdViewModelFactory(application).also { INSTANCE = it }
            }
        }
    }
}