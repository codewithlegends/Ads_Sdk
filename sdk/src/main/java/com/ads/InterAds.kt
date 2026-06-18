package com.editore.vidiogen.ads

import android.app.Dialog
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.whenResumed
import com.ads.AnalyticsManager
import com.editore.vidiogen.ads.AdsManger.isAllAdsDisble
import com.google.android.gms.ads.*
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import kotlinx.coroutines.launch

object InterAds {

    private const val TAG = "InterAdLoader"

    private var interstitialAd: InterstitialAd? = null
    private var isLoading = false
    private var isShowing = false
    private var isAdLoadedSuccess = false

    private val handler = Handler(Looper.getMainLooper())
    private var timeoutRunnable: Runnable? = null

    private var loadingDialog: Dialog? = null
    private var currentIndex = 0


    /**
     * PUBLIC API
     */
    fun loadAndShow(
        activity: AppCompatActivity,
        adIds: ArrayList<String>,     // 👈 SINGLE ARRAY MULTI IDS
        onFinish: () -> Unit,
        adCallback: AdCallback
    ) {

        if (isAllAdsDisble) {
            onFinish()
            adCallback.onAdClosed()
            return
        }

        if (interstitialAd == null) {

            if (isLoading || isShowing || activity.isFinishing || activity.isDestroyed) {
                onFinish()
                adCallback.onAdClosed()
                return
            }

            if (adIds.isEmpty()) {
                onFinish()
                adCallback.onAdClosed()
                return
            }

            isLoading = true
            currentIndex = 0

            loadingDialog = PrepareLoadingAdsDialog(activity)
            loadingDialog?.show()
            loadNext(activity, adIds, onFinish, adCallback)
        } else {
            showAds(activity, onFinish, adCallback)
        }


    }


    private fun loadNext(
        activity: AppCompatActivity,
        adIds: ArrayList<String>,
        onFinish: () -> Unit,
        adCallback: AdCallback
    ) {

        AppOpenManager.instance?.isInterstitialShowing = true
        val adId = adIds[currentIndex++]
        Log.d(TAG, "Loading Ad ID: $adId")
        val builder = AdRequest.Builder(adId).build()
        InterstitialAd.load(
            builder,
            object : AdLoadCallback<InterstitialAd> {

                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                    isAdLoadedSuccess = true
                    adCallback.onAdLoaded(ad)

                    Log.d(TAG, "onAdLoaded Ad ID: $adId")
                    showAds(activity, onFinish, adCallback)
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.d(TAG, "Load failed: ${error.message}")
                    AppOpenManager.instance?.isInterstitialShowing = false
                    if (currentIndex >= adIds.size) {
                        if (loadingDialog?.isShowing == true && !activity.isDestroyed) {
                            loadingDialog?.dismiss()
                        }
                        reset()
                        Log.d(TAG, "All ad IDs failed")
                        adCallback.onAdFailedToLoad(error.message)
                        if (!AdsManger.openActivityAfterShowInterAds) {
                            onFinish()
                        }
                        return
                    }

                    loadNext(activity, adIds, onFinish, adCallback)
                }
            }
        )
    }

    /**
     * SAFE SHOW (ON RESUME)
     */


    fun showAds(
        activity: AppCompatActivity,
        onFinish: () -> Unit,
        adCallback: AdCallback
    ) {

        Log.d(TAG, "showAdWithSplashDelay() called")

        if (interstitialAd == null) {
            Log.d(TAG, "Interstitial ad is NULL → finish immediately")
            onFinish()
            adCallback.onAdClosed()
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
                                }

                                override fun onAdDismissedFullScreenContent() {
                                    Log.d(TAG, "Ad dismissed")
                                    AppOpenManager.instance?.isInterstitialShowing = false
                                    interstitialAd = null
                                    if (loadingDialog?.isShowing == true && !activity.isDestroyed) {
                                        loadingDialog?.dismiss()
                                    }
                                    reset()
                                    adCallback.onAdClosed()
                                    if (!AdsManger.openActivityAfterShowInterAds) {
                                        onFinish()
                                    }

                                }

                                override fun onAdClicked() {
                                    super.onAdClicked()
                                    if (AdsManger.disableAdResumeWhenClickAds)
                                        AppOpenManager.instance?.disableAdResumeByClickAction()
                                }

                                override fun onAdFailedToShowFullScreenContent(
                                    fullScreenContentError: FullScreenContentError
                                ) {
                                    super.onAdFailedToShowFullScreenContent(fullScreenContentError)

                                    Log.d(
                                        TAG,
                                        "Ad failed to show → ${fullScreenContentError.message}"
                                    )
                                    reset()
                                    AppOpenManager.instance?.isInterstitialShowing = false
                                    if (loadingDialog?.isShowing == true && !activity.isDestroyed) {
                                        loadingDialog?.dismiss()
                                    }
                                    adCallback.onAdFailedToShow(fullScreenContentError.message)
                                    if (!AdsManger.openActivityAfterShowInterAds) {
                                        onFinish()
                                    }
                                }

                                override fun onAdPaid(adValue: AdValue) {
                                    super.onAdPaid(adValue)
                                    AnalyticsManager.logAdRevenue(activity, adValue, "interstitial")
                                }
                            }

                        interstitialAd?.show(activity)

                    } else {

                        Log.d(TAG, "Interstitial became NULL before show")

                        if (loadingDialog?.isShowing == true && !activity.isDestroyed) {
                            Log.d(TAG, "Dismissing loading dialog")
                            loadingDialog?.dismiss()
                        }
                        if (!AdsManger.openActivityAfterShowInterAds) {
                            onFinish()
                        }
                        adCallback.onAdClosed()
                    }
                }
            }

        }, 800)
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
//        interstitialAd = null
        isLoading = false
        isShowing = false
        currentIndex = 0
    }

}
