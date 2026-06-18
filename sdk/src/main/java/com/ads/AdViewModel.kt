package com.editore.vidiogen.ads

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import com.ads.AnalyticsManager.logAdsData
import com.ads.RemoteConfig

import com.editore.vidiogen.ads.AdsManger.initAdsNetwork
import com.editore.vidiogen.ads.AdsManger.isAllAdsDisble
import com.editore.vidiogen.ads.AdsManger.isInitialized
import com.editore.vidiogen.ads.PreloadClass.loadAdFromList


import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.collections.set
import kotlin.collections.toMutableMap
import kotlin.let
import kotlin.text.equals

enum class NativeAdState { IDLE, LOADING, SUCCESS, FAILED, SHOWING, DISABLE }



class AdViewModel(private val application: Application) : AndroidViewModel(application) {

    companion object {
        private const val TAG = "AdViewModel"
    }

    private val _adStates = MutableStateFlow<Map<String, NativeAdState>>(emptyMap())
    val adStates: StateFlow<Map<String, NativeAdState>> = _adStates.asStateFlow()

    private val adMap = mutableMapOf<String, NativeAd?>()

    fun preloadNativeSlotLanguge(
        slot: String,
        activity: Activity,
        adUnitIds: List<String>,
        offKey: String
    ) {

        if (!isInitialized) {
            initAdsNetwork {
                preloadNativeSlotLanguge(slot, activity, adUnitIds, offKey)
            }
            return
        }

        Log.d(TAG, "==============================")
        Log.d(TAG, "preloadNativeSlotLanguge()")
        Log.d(TAG, "Slot : $slot")

        if (isAllAdsDisble) {
            updateState(slot, NativeAdState.DISABLE)
            Log.e(TAG, " --> isAllAdsDisble : " + isAllAdsDisble)
            return
        }

        if (RemoteConfig.getString(offKey).equals("1", ignoreCase = true)) {
            Log.e(TAG, "Ad Disabled From Remote")
            updateState(slot, NativeAdState.DISABLE)
            return
        }



        Log.d(TAG, "Current State : ${_adStates.value[slot]}")

        if (_adStates.value[slot] == NativeAdState.LOADING ||
            _adStates.value[slot] == NativeAdState.SUCCESS
        ) {
            Log.e(TAG, "Already Loading/Loaded : $slot")
            return
        }


        updateState(slot, NativeAdState.LOADING)

        Log.d(TAG, "Start Loading Native Ad")




        loadAdFromList(activity, adUnitIds, 0, object : AdCallback {
            override fun onAdLoaded(nativeAd: NativeAd) {
                super.onAdLoaded(nativeAd)
                logAdsData(activity, slot + "__" + "LOADED",)

                Log.e(TAG, "Native Loaded Success : $slot")

                adMap[slot] = nativeAd
                updateState(slot, NativeAdState.SUCCESS)

                Log.d(TAG, "Ad Saved In Map : $slot")

            }

            override fun onAdFailedToLoad(error: String) {
                super.onAdFailedToLoad(error)
                logAdsData(activity, slot + "__" + "FAILED_TO_LOAD",)

                Log.e(TAG, "Native Failed : $slot | Error : ${error}")

                removeAdSlot(slot)
            }


            override fun onAdImpression() {
                super.onAdImpression()
                logAdsData(activity, slot + "__" + "IMPRESSION",)

                Log.e(TAG, "Native onAdImpression: $slot | SHOWING : ${NativeAdState.SHOWING}")

                updateState(slot, NativeAdState.SHOWING)
            }

            override fun onAdClicked() {
                super.onAdClicked()
                logAdsData(activity, slot + "__" + "CLICKED",)
                updateState(slot, NativeAdState.IDLE)
            }
        })

    }

    fun preloadNativeSlotOnBording(
        slot: String,
        firstSlotCheck: String,
        activity: Activity,
        adUnitIds: List<String>,

        offKey: String
    ) {
        if (!isInitialized) {
            initAdsNetwork {
                preloadNativeSlotLanguge(slot, activity, adUnitIds, offKey)
            }
            return
        }

        Log.v(TAG, "==============================")
        Log.d(TAG, "preloadNativeSlotOnBording()")
        Log.d(TAG, "Current Slot : $slot")
        Log.d(TAG, "First Slot Check : $firstSlotCheck")

        if (isAllAdsDisble) {
            updateState(slot, NativeAdState.DISABLE)
            Log.e(TAG, " --> isAllAdsDisble : " + isAllAdsDisble)
            return
        }
        if (RemoteConfig.getString(offKey).equals("1", ignoreCase = true)) {
            updateState(slot, NativeAdState.DISABLE)
            Log.e(TAG, "Ad Disabled From Remote")
            return
        }

        if (_adStates.value[firstSlotCheck] == NativeAdState.LOADING) {
            Log.e(TAG, "First Slot Still Loading : $firstSlotCheck")
            return
        }

        if (_adStates.value[slot] == NativeAdState.LOADING ||
            _adStates.value[slot] == NativeAdState.SUCCESS
        ) {
            Log.e(TAG, "Current Slot Already Loading/Loaded : $slot")
            return
        }

        val languageAd = adMap[firstSlotCheck]

        if (_adStates.value[firstSlotCheck] == NativeAdState.SUCCESS && languageAd != null
        ) {

            Log.e(TAG, "Using Existing Ad From : $firstSlotCheck")

            logAdsData(activity,  slot + "__" + "CACHE_DATA" + "__" + firstSlotCheck + "__" + "PRELOAD")
            adMap[slot] = languageAd
            updateState(slot, NativeAdState.SUCCESS)

            adMap[firstSlotCheck] = null
            updateState(firstSlotCheck, NativeAdState.IDLE)

            Log.e(TAG, "Transferred Ad -> $firstSlotCheck TO $slot")

            return
        }

        Log.d(TAG, "No Existing Ad Found -> Loading New Ad")

        updateState(slot, NativeAdState.LOADING)
        logAdsData(activity,slot + "__" + "PRELOAD")


        loadAdFromList(activity, adUnitIds, 0, object : AdCallback {
            override fun onAdLoaded(nativeAd: NativeAd) {
                super.onAdLoaded(nativeAd)
                logAdsData(activity,slot + "__" + "LOADED")
                Log.e(TAG, "OnBoarding Native Loaded : $slot")

                adMap[slot] = nativeAd
                updateState(slot, NativeAdState.SUCCESS)

            }

            override fun onAdFailedToLoad(error: String) {
                super.onAdFailedToLoad(error)
                logAdsData(activity, slot + "__" + "FAILED_TO_LOAD",)


                Log.e(
                    TAG,
                    "Native Failed : $slot | Error : ${error}"
                )

                removeAdSlot(slot)
            }


            override fun onAdImpression() {
                super.onAdImpression()
                logAdsData(activity, slot + "__" + "IMPRESSION",)


                Log.e(
                    TAG,
                    "Native onAdImpression: $slot | SHOWING : ${NativeAdState.SHOWING}"
                )

                updateState(slot, NativeAdState.SHOWING)
            }

            override fun onAdClicked() {
                super.onAdClicked()
                logAdsData(activity, slot + "__" + "CLICKED",)
                updateState(slot, NativeAdState.IDLE)

            }
        })


    }


    fun removeAdSlot(slot: String) {

        Log.e(TAG, "Remove Ad Slot : $slot")

        adMap[slot]?.let {
            Log.d(TAG, "Ad Removed From Map : $slot")
            adMap[slot] = null
        }

        updateState(slot, NativeAdState.IDLE)
    }

    public fun updateState(slot: String, state: NativeAdState) {

        Log.d(
            TAG,
            "State Changed : $slot -> $state"
        )

        val current = _adStates.value.toMutableMap()
        current[slot] = state
        _adStates.value = current
    }

    fun getAdForSlot(slot: String): NativeAd? {
        Log.d(
            TAG,
            "Get Ad For Slot : $slot | Available : ${adMap[slot] != null}"
        )
        return adMap[slot]
    }
}