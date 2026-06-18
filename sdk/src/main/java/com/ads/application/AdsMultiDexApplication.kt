package com.ads.application

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.multidex.MultiDexApplication
import com.editore.vidiogen.ads.AdViewModel
import com.editore.vidiogen.ads.AdViewModelFactory

abstract class AdsMultiDexApplication : MultiDexApplication(),ViewModelStoreOwner    {

    private val appViewModelStore: ViewModelStore by lazy { ViewModelStore() }

    override val viewModelStore: ViewModelStore
        get() = appViewModelStore

    val adViewModel: AdViewModel by lazy {
        ViewModelProvider(this, AdViewModelFactory.getInstance(this))[AdViewModel::class.java]
    }

    override fun onCreate() {
        super.onCreate()
    }
}
