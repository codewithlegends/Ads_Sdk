package com.editore.vidiogen.ads

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.whenResumed
import com.ads.AnalyticsManager
import com.ads.AnalyticsManager.logAdsData

import com.editore.vidiogen.ads.AdsManger.isAllAdsDisble
import com.google.android.gms.ads.*
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.rewardedinterstitial.RewardedInterstitialAd
import com.google.android.libraries.ads.mobile.sdk.rewardedinterstitial.RewardedInterstitialAdEventCallback

import kotlinx.coroutines.launch

object RewardVideoAds {

    private const val TAG = "RewardAdsLoader"

    private var rewardedInterstitialAd: RewardedAd? = null
    private var isLoading = false
    private var isShowing = false
    private var isRewardAdLoaded = false
    private var isCloseBtnClick = false

    private var loadingDialog: PrepareLoadingRewardAdsDialog? = null
    private var currentIndex = 0


    fun loadAndShow(
        activity: AppCompatActivity,
        adIds: ArrayList<String>,
        onFinish: () -> Unit,
        adCallback: AdCallback
    ) {

        if (isAllAdsDisble) {
            onFinish()
            adCallback.onRewardedAdClosed()
            return
        }

        if (rewardedInterstitialAd == null) {

            if (isLoading || isShowing || activity.isFinishing || activity.isDestroyed) {
                onFinish()
                adCallback.onRewardedAdClosed()
                return
            }

            if (adIds.isEmpty()) {
                onFinish()
                adCallback.onRewardedAdClosed()
                return
            }

            resetFlags()
            isLoading = true
            currentIndex = 0

            loadingDialog = PrepareLoadingRewardAdsDialog(activity)
            loadingDialog?.show()

            Handler(Looper.getMainLooper()).postDelayed({
                if (!isRewardAdLoaded) {
                    loadingDialog?.iv_close?.visibility = View.VISIBLE
                }
            }, 7000)

            loadingDialog?.iv_close?.setOnClickListener {
                logAdsData(activity,"REWARD__SYSTEM_CLOSE")
                isCloseBtnClick = true
                loadingDialog?.iv_close?.visibility = View.GONE
                if (loadingDialog?.isShowing == true && !activity.isDestroyed) {
                    loadingDialog?.dismiss()
                    loadingDialog = null
                }
                onFinish()
                adCallback.onRewardedAdClosed()
            }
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

        RewardedAd.load(

            builder,
            object : AdLoadCallback<RewardedAd> {
                override fun onAdLoaded(p0: RewardedAd) {
                    super.onAdLoaded(p0)
                    logAdsData(activity,"REWARD__LOADED")
                    rewardedInterstitialAd = p0
                    isRewardAdLoaded = true
                    isLoading = false
                    adCallback.onAdLoaded(p0)

                    Log.d(TAG, "onAdLoaded Ad ID: $adId")
                    if (!isCloseBtnClick) {
                        showAds(activity, onFinish, adCallback)
                    }
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.d(TAG, "Load failed: ${error.message}")
                    logAdsData(activity,"REWARD__FAILED_TO_LOAD")
                    AppOpenManager.instance?.isInterstitialShowing = false
                    if (currentIndex >= adIds.size) {
                        Log.d(TAG, "All ad IDs failed")
                        isLoading = false
                        onFinish()
                        adCallback.onAdFailedToLoad(error.message)

                        if (loadingDialog?.isShowing == true && !activity.isDestroyed) {
                            loadingDialog?.dismiss()
                            loadingDialog = null
                        }
                        return
                    }
                    loadNext(activity, adIds, onFinish, adCallback)
                }
            }
        )
    }

    fun showAds(
        activity: AppCompatActivity,
        onFinish: () -> Unit,
        adCallback: AdCallback
    ) {

        if (rewardedInterstitialAd == null) {
            onFinish()
            adCallback.onRewardedAdClosed()
            return
        }

        isShowing = true

        Handler(Looper.getMainLooper()).postDelayed({
            activity.lifecycleScope.launch {
                activity.lifecycle.whenResumed {

                    if (AdsManger.openActivityAfterShowInterAds) {
                        finish(onFinish)
                        Handler(Looper.getMainLooper()).postDelayed({
                            if (loadingDialog?.isShowing == true && !activity.isDestroyed) {
                                loadingDialog?.dismiss()
                                loadingDialog = null
                            }
                        }, 1500)
                    }

                    if (rewardedInterstitialAd != null) {
                        rewardedInterstitialAd?.adEventCallback =
                            object : RewardedAdEventCallback {
                                override fun onAdShowedFullScreenContent() {
                                    logAdsData(activity,"REWARD__SHOW")
                                    AppOpenManager.instance?.isInterstitialShowing=true
                                    if (loadingDialog?.isShowing == true && !activity.isDestroyed) {
                                        loadingDialog?.dismiss()
                                        loadingDialog = null
                                    }
                                }
                                override fun onAdDismissedFullScreenContent() {
                                    logAdsData(activity,"REWARD__CLOSE")
                                    AppOpenManager.instance?.isInterstitialShowing=false
                                    rewardedInterstitialAd = null
                                    isShowing = false
                                    if (loadingDialog?.isShowing == true && !activity.isDestroyed) {
                                        loadingDialog?.dismiss()
                                        loadingDialog = null
                                    }
                                    adCallback.onAdClosed()
                                    if (!AdsManger.openActivityAfterShowInterAds) {
                                        finish(onFinish)
                                    }
                                }
                                override fun onAdClicked() {
                                    super.onAdClicked()
                                    logAdsData(activity,"REWARD__CLICKED")
                                    if (AdsManger.disableAdResumeWhenClickAds)
                                        AppOpenManager.instance?.disableAdResumeByClickAction()
                                }

                                override fun onAdPaid(adValue: AdValue) {
                                    super.onAdPaid(adValue)
                                    AnalyticsManager.logAdRevenue(activity, adValue, "reward_ad")
                                }

                                override fun onAdFailedToShowFullScreenContent(
                                    fullScreenContentError: FullScreenContentError
                                ) {
                                    super.onAdFailedToShowFullScreenContent(fullScreenContentError)
                                    logAdsData(activity,"REWARD__FAILD_TO_SHOW")
                                    AppOpenManager.instance?.isInterstitialShowing = false
                                    rewardedInterstitialAd = null
                                    isShowing = false
                                    adCallback.onAdFailedToShow(fullScreenContentError.message)
                                    if (loadingDialog?.isShowing == true && !activity.isDestroyed) {
                                        loadingDialog?.dismiss()
                                        loadingDialog = null
                                    }
                                    if (!AdsManger.openActivityAfterShowInterAds) {
                                        finish(onFinish)
                                    }
                                }
                            }

                        rewardedInterstitialAd?.show(activity) { rewardItem ->
                            isRewardAdLoaded = false
                            adCallback.onUserEarnedReward(rewardItem)
                        }

                    } else {
                        isShowing = false
                        if (loadingDialog?.isShowing == true && !activity.isDestroyed) {
                            loadingDialog?.dismiss()
                            loadingDialog = null
                        }
                        if (!AdsManger.openActivityAfterShowInterAds) {
                            finish(onFinish)
                        }
                    }
                }
            }

        }, 800)
    }

    private fun finish(onFinish: () -> Unit) {
        resetFlags()
        onFinish()
    }

    private fun resetFlags() {
        isLoading = false
        isShowing = false
        isRewardAdLoaded = false
        isCloseBtnClick = false
        currentIndex = 0
    }
}
