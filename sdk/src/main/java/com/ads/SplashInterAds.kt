package com.editore.vidiogen.ads

import android.app.Dialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.whenResumed
import com.ads.AnalyticsManager
import com.ads.AnalyticsManager.logAdsData

import com.editore.vidiogen.ads.AdsManger.isAllAdsDisble
import com.google.android.gms.ads.*
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback

import kotlinx.coroutines.launch

object SplashInterAds {

    private const val TAG = "SmartInterAdLoader"

    private var interstitialAd: InterstitialAd? = null
    private var isLoading = false
    private var isShowing = false
    private var isAdLoadedSuccess = false

    private val handler = Handler(Looper.getMainLooper())
    private var timeoutRunnable: Runnable? = null
    private var timeoutReached = false

    private var loadingDialog: Dialog? = null
    private var currentIndex = 0


    /**
     * PUBLIC API
     */
    fun loadAndShowSplash(
        activity: AppCompatActivity,
        adIds: ArrayList<String>,     // 👈 SINGLE ARRAY MULTI IDS
        maxTimeoutSec: Long = 8,
        onFinish: () -> Unit,
        adCallback: AdCallback
    ) {

        if (isAllAdsDisble) {
            adCallback.onAdClosed()
            onFinish()
            return
        }

        if (isLoading || isShowing || activity.isFinishing || activity.isDestroyed) {
            adCallback.onAdClosed()
            onFinish()
            return
        }

        if (adIds.isEmpty()) {
            adCallback.onAdClosed()
            onFinish()
            return
        }

        isLoading = true
        timeoutReached = false
        currentIndex = 0

        loadingDialog = PrepareLoadingAdsDialog(activity)
        loadingDialog?.show()

        startTimeout(maxTimeoutSec * 1000, onFinish, adCallback)
        loadNext(activity, adIds, onFinish, adCallback)
    }


    private fun startTimeout(
        timeoutMs: Long,
        onFinish: () -> Unit,
        adCallback: AdCallback
    ) {
        timeoutRunnable = Runnable {
            Log.d(TAG, "Max timeout reached")
            timeoutReached = true
            if (!isAdLoadedSuccess) {
                finish(onFinish)
                adCallback.onAdClosed()
            }
        }
        handler.postDelayed(timeoutRunnable!!, timeoutMs)
    }


    private fun loadNext(
        activity: AppCompatActivity,
        adIds: ArrayList<String>,
        onFinish: () -> Unit,
        adCallback: AdCallback
    ) {
        if (timeoutReached) return

        val adId = adIds[currentIndex++]
        Log.d(TAG, "Loading Ad ID: $adId")
        val builder = AdRequest.Builder(adId).build()

        logAdsData(activity,"SPLASH_INTER_AD__PRELOAD")

        InterstitialAd.load(

            builder,
            object : AdLoadCallback<InterstitialAd> {

                override fun onAdLoaded(ad: InterstitialAd) {

                    logAdsData(activity,"SPLASH_INTER_AD__LOADED")

                    interstitialAd = ad
                    isAdLoadedSuccess = true
                    adCallback.onAdLoaded(ad)


                    if (timeoutReached) return
                    Log.d(TAG, "onAdLoaded Ad ID: $adId")
                    showAdWithSplashDelay(activity, onFinish, adCallback)
                }

                override fun onAdFailedToLoad(error: LoadAdError) {


                    logAdsData(activity,"SPLASH_INTER_AD__FAILED_TO_LOAD")


                    if (currentIndex >= adIds.size) {
                        adCallback.onAdFailedToLoad(error.message)
                        Log.d(TAG, "Load failed: ${error.message}")
                        Log.d(TAG, "All ad IDs failed")
                        finish(onFinish)
                        return
                    }

                    if (timeoutReached) return
                    Log.d(TAG, "Load failed: ${error.code}")

                    loadNext(activity, adIds, onFinish, adCallback)
                }
            }
        )
    }

    /**
     * SAFE SHOW (ON RESUME)
     */


    fun showAdWithSplashDelay(
        activity: AppCompatActivity,
        onFinish: () -> Unit,
        adCallback: AdCallback
    ) {

        Log.d(TAG, "showAdWithSplashDelay() called")

        if (interstitialAd == null) {
            Log.d(TAG, "Interstitial ad is NULL → finish immediately")
            finish(onFinish)
            return
        }

        Log.d(TAG, "Interstitial ad available → waiting 800ms delay")

        Handler(Looper.getMainLooper()).postDelayed({

            Log.d(TAG, "800ms delay completed")

            activity.lifecycleScope.launch {

                Log.d(TAG, "Coroutine launched → waiting for ON_RESUME")

                activity.lifecycle.whenResumed {

                    Log.d(TAG, "Activity is RESUMED")

                    if (AdsManger.openActivityAfterShowInterAds) {
                        Log.d(TAG, "openActivityAfterShowInterAds = TRUE → finish before ad")

                        finish(onFinish)

                        Handler(Looper.getMainLooper()).postDelayed({
                            if (loadingDialog?.isShowing == true && !activity.isDestroyed) {
                                Log.d(TAG, "Dismissing loading dialog after delay")
                                loadingDialog?.dismiss()
                            }
                        }, 1500)
                    }

                    if (interstitialAd != null) {

                        Log.d(TAG, "Showing interstitial ad")

                        interstitialAd?.adEventCallback =
                            object : InterstitialAdEventCallback {

                                override fun onAdShowedFullScreenContent() {
                                    AppOpenManager.instance?.isInterstitialShowing = true
                                    Log.d(TAG, "Ad showed fullscreen")
                                    if (loadingDialog?.isShowing == true && !activity.isDestroyed) {
                                        loadingDialog?.dismiss()
                                    }
                                    logAdsData(activity,"SPLASH_INTER_AD__SHOW_AD")


                                }

                                override fun onAdDismissedFullScreenContent() {
                                    Log.d(TAG, "Ad dismissed")
                                    AppOpenManager.instance?.isInterstitialShowing = false
                                    interstitialAd = null

                                    logAdsData(activity,"SPLASH_INTER_AD__CLOSE_AD")


                                    if (loadingDialog?.isShowing == true && !activity.isDestroyed) {
                                        loadingDialog?.dismiss()
                                    }
                                    if (!AdsManger.openActivityAfterShowInterAds) {
                                        Log.d(TAG, "Finishing after ad dismissed")
                                        finish(onFinish)
                                    }
                                    adCallback.onAdClosed()

                                }

                                override fun onAdClicked() {
                                    super.onAdClicked()

                                    logAdsData(activity,"SPLASH_INTER_AD__CLICKED")
                                    if (AdsManger.disableAdResumeWhenClickAds)
                                        AppOpenManager.instance?.disableAdResumeByClickAction()
                                }

                                override fun onAdImpression() {
                                    super.onAdImpression()
                                    logAdsData(activity,"SPLASH_INTER_AD__IMPRESSION")

                                }

                                override fun onAdPaid(adValue: AdValue) {
                                    super.onAdPaid(adValue)

                                    AnalyticsManager.logAdRevenue(activity, adValue, "interstitial_splash")

                                }

                                override fun onAdFailedToShowFullScreenContent(
                                    fullScreenContentError: FullScreenContentError
                                ) {
                                    super.onAdFailedToShowFullScreenContent(fullScreenContentError)

                                    logAdsData(activity,"SPLASH_INTER_AD__FAIL_SHOW")

                                    Log.d(
                                        TAG,
                                        "Ad failed to show → ${fullScreenContentError.message}"
                                    )

                                    AppOpenManager.instance?.isInterstitialShowing = false
                                    adCallback.onAdFailedToShow(fullScreenContentError.message)
                                    if (loadingDialog?.isShowing == true && !activity.isDestroyed) {
                                        loadingDialog?.dismiss()
                                    }
                                    if (!AdsManger.openActivityAfterShowInterAds) {
                                        Log.d(TAG, "Finishing after show failed")
                                        finish(onFinish)
                                    }
                                }


                            }

                        interstitialAd?.show(activity)

                    } else {

                        Log.d(TAG, "Interstitial became NULL before show")

                        if (loadingDialog?.isShowing == true && !activity.isDestroyed) {
                            Log.d(TAG, "Dismissing loading dialog")
                            loadingDialog?.dismiss()
                        }
                        adCallback.onAdClosed()
                        if (!AdsManger.openActivityAfterShowInterAds) {
                            Log.d(TAG, "Finishing because ad is NULL")
                            finish(onFinish)
                        }
                    }
                }
            }

        }, 800)
    }


    fun showAdsSplashInater(
        activity: AppCompatActivity,
        onFinish: () -> Unit
    ) {

        Log.d(TAG, "showAdWithSplashDelay() called")

        if (interstitialAd == null) {
            Log.d(TAG, "Interstitial ad is NULL → finish immediately")
            finish(onFinish)
            return
        }


        if (interstitialAd != null) {

            Log.d(TAG, "Showing interstitial ad")

            interstitialAd?.adEventCallback  =
                object : InterstitialAdEventCallback  {

                    override fun onAdShowedFullScreenContent() {
                        AppOpenManager.instance?.isInterstitialShowing = true
                        Log.d(TAG, "Ad showed fullscreen")

                        logAdsData(activity,"SPLASH_INTER_AD__SHOW_OTHER_SCREEN")


                    }

                    override fun onAdDismissedFullScreenContent() {
                        Log.d(TAG, "Ad dismissed")
                        AppOpenManager.instance?.isInterstitialShowing = false
                        interstitialAd = null

                        logAdsData(activity,"SPLASH_INTER_AD__CLOSED_OTHER_SCREEN")


                        finish(onFinish)
                    }


                    override fun onAdClicked() {
                        super.onAdClicked()

                        logAdsData(activity,"SPLASH_INTER_AD__CLICKED_OTHER_SCREEN")

                        if (AdsManger.disableAdResumeWhenClickAds)
                            AppOpenManager.instance?.disableAdResumeByClickAction()
                    }

                    override fun onAdPaid(adValue: AdValue) {
                        super.onAdPaid(adValue)

                        AnalyticsManager.logAdRevenue(activity, adValue, "interstitial_splash")
                    }

                    override fun onAdImpression() {
                        super.onAdImpression()
                        logAdsData(activity,"SPLASH_INTER_AD__IMPRESSION")

                    }

                    override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                        super.onAdFailedToShowFullScreenContent(fullScreenContentError)
                        logAdsData(activity,"SPLASH_INTER_AD__FAILED_SHOW_OTHER_SCREEN")

                        Log.d(
                            TAG,
                            "Ad failed to show → ${fullScreenContentError.message}"
                        )
                        AppOpenManager.instance?.isInterstitialShowing = false

                        finish(onFinish)
                    }


                }

            interstitialAd?.show(activity)

        } else {

            Log.d(TAG, "Interstitial became NULL before show")


            finish(onFinish)
        }


    }

    /**
     * CLEAN FINISH
     */
    private fun finish(onFinish: () -> Unit) {
        reset()
        try {
            if (loadingDialog!!.isShowing) {
                loadingDialog!!.dismiss()
            }
        } catch (e: Exception) {
        }
        onFinish()
    }

    /**
     * RESET STATE
     */
    private fun reset() {
        cancelTimeout()
//        interstitialAd = null
        isLoading = false
        isShowing = false
        currentIndex = 0
    }

    private fun cancelTimeout() {
        timeoutRunnable?.let { handler.removeCallbacks(it) }
        timeoutRunnable = null
    }
}
