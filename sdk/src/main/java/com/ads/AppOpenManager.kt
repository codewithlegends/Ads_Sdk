package com.editore.vidiogen.ads

import android.app.Activity
import android.app.Application
import android.app.Application.ActivityLifecycleCallbacks
import android.app.Dialog
import android.content.Context
import android.net.ConnectivityManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.ads.AnalyticsManager
import com.ads.AnalyticsManager.logAdsData
import com.ads.ResumeLoadingDialog

import com.editore.vidiogen.ads.AdsManger.isAllAdsDisble
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAd
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.google.firebase.analytics.FirebaseAnalytics


import java.util.Date
import kotlin.math.max

class AppOpenManager private constructor() : ActivityLifecycleCallbacks, DefaultLifecycleObserver {
    private var appResumeAd: AppOpenAd? = null
    private var splashAd: AppOpenAd? = null
    private var loadCallback: AdLoadCallback<AppOpenAd>? = null

    var fullScreenContentCallback: AppOpenAdEventCallback? = null

    var isAppResumeClose: Boolean = false

    private var appResumeAdId: String? = null
    private var splashAdId: String? = null

    private var currentActivity: Activity? = null

    private var myApplication: Application? = null

    private var appResumeLoadTime: Long = 0
    private var splashLoadTime: Long = 0
    private var splashTimeout = 0

    var isInitialized: Boolean = false
    private var isAppResumeEnabled = true
    var isInterstitialShowing: Boolean = false
    private var enableScreenContentCallback = false
    private var disableAdResumeByClickAction = false
    private val disabledAppOpenList: MutableList<Class<*>>
    private var splashActivity: Class<*>? = null
    private var isTimeout = false
    private var splashAdHigh: AppOpenAd? = null
    private var splashAdAll: AppOpenAd? = null


    private var statusHigh = -1
    private var statusAll = -1


    private val Type_Load_Fail = 2
    private val Type_Show_Fail = 4

    var isAppOpenShowed = false
    private var dialog: Dialog? = null
    private var dialogSplash: Dialog? = null

    private var timeoutHandler: Handler? = null

    fun getSplashAd(): AppOpenAd? {
        return splashAd
    }

    fun setSplashAd(splashAd: AppOpenAd?) {
        this.splashAd = splashAd
    }

    fun init(application: Application?, appOpenAdId: String?) {
        Log.d("HD", "showAd isSplash : init ")
        isInitialized = true
        disableAdResumeByClickAction = false
        this.myApplication = application
        this.myApplication?.registerActivityLifecycleCallbacks(this)
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
        Log.d("HD", "showAd isSplash : init 3")
        this.appResumeAdId = appOpenAdId
        fetchAd(false)
    }

    fun setEnableScreenContentCallback(enableScreenContentCallback: Boolean) {
        this.enableScreenContentCallback = enableScreenContentCallback
    }

    fun disableAdResumeByClickAction() {
        disableAdResumeByClickAction = true
    }

    fun setDisableAdResumeByClickAction(disableAdResumeByClickAction: Boolean) {
        this.disableAdResumeByClickAction = disableAdResumeByClickAction
    }

    val isShowingAd: Boolean
        get() = Companion.isShowingAd

    fun disableAppResumeWithActivity(activityClass: Class<*>) {
        Log.d(TAG, "disableAppResumeWithActivity: " + activityClass.name)
        disabledAppOpenList.add(activityClass)
    }

    fun enableAppResumeWithActivity(activityClass: Class<*>) {
        Log.d(TAG, "enableAppResumeWithActivity: " + activityClass.name)
        disabledAppOpenList.remove(activityClass)
    }

    fun disableAppResume() {
        isAppResumeEnabled = false
    }

    fun enableAppResume() {
        isAppResumeEnabled = true
    }

    fun setSplashActivity(splashActivity: Class<*>?) {
        this.splashActivity = splashActivity
    }

    fun setSplashActivity(splashActivity: Class<*>?, adId: String, timeoutInMillis: Int) {
        this.splashActivity = splashActivity
        splashAdId = adId
        this.splashTimeout = timeoutInMillis
    }

    fun setAppResumeAdId(appResumeAdId: String?) {
        this.appResumeAdId = appResumeAdId
    }

    fun removeFullScreenContentCallback() {
        this.fullScreenContentCallback = null
    }


    fun fetchAd(isSplash: Boolean) {
        Log.d(TAG, "fetchAd: isSplash = $isSplash")
        if (isAllAdsDisble) {
            return
        }

        if (isAdAvailable(isSplash)) {
            return
        }

        val adId = if (isSplash) splashAdId else appResumeAdId
        if (adId == null) {
            Log.e(TAG, "fetchAd: Ad ID is null")
            return
        }

        loadCallback = object : AdLoadCallback<AppOpenAd> {
            override fun onAdLoaded(ad: AppOpenAd) {
                Log.d(TAG, "onAppOpenAdLoaded: isSplash = $isSplash")

                if (!isSplash) {
                    this@AppOpenManager.appResumeAd = ad
                    this@AppOpenManager.appResumeLoadTime = Date().time
                } else {
                    this@AppOpenManager.splashAd = ad
                    this@AppOpenManager.splashLoadTime = Date().time
                }
            }

            override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                Log.d(
                    TAG,
                    "onAppOpenAdFailedToLoad: isSplash $isSplash message ${loadAdError.message}"
                )
            }
        }

        val request = AdRequest.Builder(adId).build()
        AppOpenAd.load(request, loadCallback!!)
    }


    private fun wasLoadTimeLessThanNHoursAgo(loadTime: Long, numHours: Long): Boolean {
        val dateDifference = Date().time - loadTime
        val numMilliSecondsPerHour: Long = 3600000
        return (dateDifference < (numMilliSecondsPerHour * numHours))
    }

    fun isAdAvailable(isSplash: Boolean): Boolean {
        val loadTime = if (isSplash) splashLoadTime else appResumeLoadTime
        val wasLoadTimeLessThanNHoursAgo = wasLoadTimeLessThanNHoursAgo(loadTime, 4)
        Log.d(TAG, "isAdAvailable: $wasLoadTimeLessThanNHoursAgo")
        return (if (isSplash) splashAd != null else appResumeAd != null) && wasLoadTimeLessThanNHoursAgo
    }


    override fun onActivityCreated(activity: Activity, bundle: Bundle?) {
        Log.d(TAG, "onActivityCreated: $currentActivity")
        currentActivity = activity
    }

    override fun onActivityStarted(activity: Activity) {
        Log.d(TAG, "onActivityStarted: $currentActivity")
        currentActivity = activity

    }


    override fun onStart(owner: LifecycleOwner) {
        currentActivity?.let { activity ->
            Log.d("HD", "onResume: acadcsa")
            if (!isInitialized) {
                Log.d(TAG, "onResume: app resume is isInitialized")
                return
            }

            if (!isAppResumeEnabled) {
                Log.d("HD", "onResume: app resume is disabled")
                return
            }

            if (isInterstitialShowing) {
                Log.d("HD", "onResume: interstitial is showing")
                return
            }

            if (disableAdResumeByClickAction) {
                Log.d("HD", "onResume:ad resume disable ad by action")
                disableAdResumeByClickAction = false
                return
            }

            if (splashActivity != null && splashActivity!!.getName() == currentActivity!!.javaClass.getName()) {
                val adId = splashAdId
                if (adId == null) {
                    Log.e("HD", "splash ad id must not be null")
                }
                Log.d("HD", "onStart: load and show splash ads")
                loadAndShowSplashAds(adId)
                return
            }

            Log.d("HD", "onStart: show resume ads :" + currentActivity!!.javaClass.getName())
            showAdIfAvailable(false)
        }
    }


    /*
            override fun onActivityStarted(activity: Activity) {
                Log.d(TAG, "onActivityStarted: $currentActivity")
                currentActivity = activity

                Log.d(TAG, "onStart: app Start")
                if (!isInitialized) return
                Log.d(TAG, "onStart: app Start 1")
                if (!isAppResumeEnabled) return
                Log.d(TAG, "onStart: app Start 2")
                if (isInterstitialShowing) return
                Log.d(TAG, "onStart: app Start 3")
                if (disableAdResumeByClickAction) {
                    disableAdResumeByClickAction = false
                    return
                }
                Log.d(TAG, "onStart: app Start 4")

                Log.d(TAG, "onStart: app Start 5")
                if (splashActivity != null && splashActivity?.name == currentActivity?.javaClass?.name) {
                    val adId = splashAdId
                    Log.d(TAG, "onStart: load and show splash ads")
                    loadAndShowSplashAds(adId)
                    return
                }
                Log.d(TAG, "onStart: app Start 6")
                Log.d(TAG, "onStart: show resume ads: ${currentActivity?.javaClass?.name}")
                showAdIfAvailable(false)
            }*/


    override fun onActivityDestroyed(activity: Activity) {
        if (currentActivity == activity) {
            currentActivity = null
        }
        Log.d(TAG, "onActivityDestroyed: $activity")
    }

    override fun onActivityPaused(activity: Activity) {}

    override fun onActivityResumed(activity: Activity) {
        currentActivity = activity
        Log.d(TAG, "onActivityResumed: $activity")
        /*        if (!isInitialized) {
                    Log.d(TAG, "onResume: app resume is isInitialized")
                    return
                }

                if (!isAppResumeEnabled) {
                    Log.d(TAG, "onResume: app resume is disabled")
                    return
                }

                if (isInterstitialShowing) {
                    Log.d(TAG, "onResume: interstitial is showing")
                    return
                }

                if (disableAdResumeByClickAction) {
                    Log.d(TAG, "onResume:ad resume disable ad by action")
                    disableAdResumeByClickAction = false
                    return
                }

                if (splashActivity != null && splashActivity!!.getName() == currentActivity!!.javaClass.getName()) {
                    val adId = splashAdId
                    if (adId == null) {
                        Log.e(TAG, "splash ad id must not be null")
                    }
                    Log.d(TAG, "onStart: load and show splash ads")
                    loadAndShowSplashAds(adId)
                    return
                }

                Log.d(TAG, "onStart: show resume ads :" + currentActivity!!.javaClass.getName())
                showAdIfAvailable(false)
                Log.d(TAG, "onActivityResumed: $currentActivity")*/
    }

    override fun onActivitySaveInstanceState(activity: Activity, bundle: Bundle) {}

    override fun onActivityStopped(activity: Activity) {}


    fun showAdIfAvailable(isSplash: Boolean) {
        val activity = currentActivity
        Log.d("HD", "showAdIfAvailable: isAllAdsDisble :  ${isAllAdsDisble}")
        if (activity == null || isAllAdsDisble) {
            if (fullScreenContentCallback != null && enableScreenContentCallback) {
                fullScreenContentCallback?.onAdDismissedFullScreenContent()
            }
            return
        }

        Log.d("HD", "showAdIfAvailable: ${ProcessLifecycleOwner.get().lifecycle.currentState}")
        Log.d(
            "HD",
            "showAd currentState: ${
                ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            }"
        )
        if (!ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            Log.d("HD", "showAdIfAvailable: return")
            if (fullScreenContentCallback != null && enableScreenContentCallback) {
                fullScreenContentCallback?.onAdDismissedFullScreenContent()
            }
            return
        }
        Log.d("HD", "showAd isSplash:aa ")
        if (!Companion.isShowingAd && isAdAvailable(isSplash)) {
            Log.d("HD", "Will show ad isSplash: $isSplash")
            for (disabledActivity in disabledAppOpenList) {
                if (disabledActivity.name == activity.javaClass.name) {
                    Log.d("HD", "onStart: activity is disabled")
                    return
                }
            }
            if (isSplash) {
                showAdsWithLoading()
            } else {
                showResumeAds()
            }
        } else {
            Log.d(TAG, "Ad is not ready $isSplash")
            if (!isSplash) {
                fetchAd(false)
            }
            if (isSplash && Companion.isShowingAd && isAdAvailable(true)) {
                showAdsWithLoading()
            }
        }
    }

    private fun showAdsWithLoading() {
        val activity = currentActivity ?: return
        if (ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            dialogSplash = null
            try {
                dialogSplash = PrepareLoadingAdsDialog(activity)
                dialogSplash?.show()
            } catch (e: Exception) {
                Log.e(TAG, "showAdsWithLoading: dialog error ${e.message}")
                if (fullScreenContentCallback != null && enableScreenContentCallback) {
                    fullScreenContentCallback?.onAdDismissedFullScreenContent()
                }
                return
            }

            Handler(Looper.getMainLooper()).postDelayed({
                val currentAd = splashAd
                val currentAct = currentActivity
                if (currentAd != null && currentAct != null && !currentAct.isDestroyed) {
                    currentAd.adEventCallback = object : AppOpenAdEventCallback {
                        override fun onAdDismissedFullScreenContent() {
                            logAdsData(currentActivity!!,"APP_OPEN__CLOSED")
                            appResumeAd = null
                            isAppResumeClose = true
                            if (fullScreenContentCallback != null && enableScreenContentCallback) {
                                fullScreenContentCallback?.onAdDismissedFullScreenContent()
                                enableScreenContentCallback = false
                            }
                            Companion.isShowingAd = false
                            fetchAd(true)
                        }

                        override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                            super.onAdFailedToShowFullScreenContent(fullScreenContentError)
                            logAdsData(currentActivity!!,"APP_OPEN__FAILED_SHOW")
                            if (fullScreenContentCallback != null && enableScreenContentCallback) {
                                fullScreenContentCallback?.onAdFailedToShowFullScreenContent(
                                    fullScreenContentError
                                )
                            }
                        }

                        override fun onAdShowedFullScreenContent() {
                            logAdsData(currentActivity!!,"APP_OPEN__SHOW")
                            if (fullScreenContentCallback != null && enableScreenContentCallback) {
                                fullScreenContentCallback?.onAdShowedFullScreenContent()
                            }
                            Companion.isShowingAd = true
                            splashAd = null
                        }

                        override fun onAdClicked() {
                            super.onAdClicked()
                            logAdsData(currentActivity!!,"APP_OPEN__CLICK")
                            fullScreenContentCallback?.onAdClicked()
                        }

                        override fun onAdImpression() {
                            super.onAdImpression()
                            logAdsData(currentActivity!!,"APP_OPEN__IMPRESSION")
                            fullScreenContentCallback?.onAdImpression()
                        }

                        override fun onAdPaid(adValue: AdValue) {
                            super.onAdPaid(adValue)

                            AnalyticsManager.logAdRevenue(activity, adValue, "app_open")
                        }
                    }
                    currentAd.show(currentAct)
                }
            }, 800)
        }
    }

    var isSplashScreen: Boolean = false

    private fun showResumeAds() {
        val activity = currentActivity
        if (appResumeAd == null || activity == null || isAllAdsDisble) {
            return
        }

        if (ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            try {
                dismissDialogLoading()
                dialog = ResumeLoadingDialog(activity)
                dialog?.show()
            } catch (e: Exception) {
                Log.e(TAG, "showResumeAds: dialog error ${e.message}")
                if (fullScreenContentCallback != null && enableScreenContentCallback) {
                    fullScreenContentCallback?.onAdDismissedFullScreenContent()
                }
                return
            }

            val currentAd = appResumeAd
            if (currentAd != null) {
                currentAd.adEventCallback = object : AppOpenAdEventCallback {
                    override fun onAdDismissedFullScreenContent() {
                        logAdsData(currentActivity!!,"APP_OPEN__CLOSED")
                        appResumeAd = null
                        isAppResumeClose = true
                        if (fullScreenContentCallback != null && enableScreenContentCallback) {
                            fullScreenContentCallback?.onAdDismissedFullScreenContent()
                        }
                        Companion.isShowingAd = false
                        fetchAd(false)
                        dismissDialogLoading()
                    }

                    override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                        super.onAdFailedToShowFullScreenContent(fullScreenContentError)
                        logAdsData(currentActivity!!,"APP_OPEN__FAILED_SHOW")
                        Log.e(
                            TAG,
                            "onAdFailedToShowFullScreenContent: ${fullScreenContentError.message}"
                        )
                        if (fullScreenContentCallback != null && enableScreenContentCallback) {
                            fullScreenContentCallback?.onAdFailedToShowFullScreenContent(
                                fullScreenContentError
                            )
                        }

                        dismissDialogLoading()
                        appResumeAd = null
                        Companion.isShowingAd = false
                        fetchAd(false)
                    }

                    override fun onAdShowedFullScreenContent() {
                        logAdsData(currentActivity!!,"APP_OPEN__SHOW")
                        if (fullScreenContentCallback != null && enableScreenContentCallback) {
                            fullScreenContentCallback?.onAdShowedFullScreenContent()
                        }
                        Companion.isShowingAd = true
                        appResumeAd = null
                    }

                    override fun onAdClicked() {
                        super.onAdClicked()
                        logAdsData(currentActivity!!,"APP_OPEN__CLICK")
                        fullScreenContentCallback?.onAdClicked()
                    }



                    override fun onAdPaid(adValue: AdValue) {
                        super.onAdPaid(adValue)

                        AnalyticsManager.logAdRevenue(activity, adValue, "app_open")
                    }

                    override fun onAdImpression() {
                        super.onAdImpression()
                        logAdsData(currentActivity!!,"APP_OPEN__IMPRESSION")
                        fullScreenContentCallback?.onAdImpression()
                    }
                }
                currentAd.show(activity)
            } else {
                dismissDialogLoading()
            }
        }
    }


    fun loadAndShowSplashAds(adId: String?) {
        loadAndShowSplashAds(adId, 0)
    }

    fun loadAndShowSplashAds(adId: String?, delay: Long) {
        isTimeout = false
        enableScreenContentCallback = true
        if (currentActivity != null && isAllAdsDisble) {
            if (fullScreenContentCallback != null && enableScreenContentCallback) {
                Handler(Looper.getMainLooper()).postDelayed({
                    fullScreenContentCallback?.onAdDismissedFullScreenContent()
                }, delay)
            }
            return
        }

        val targetAdId = splashAdId
        if (targetAdId == null) {
            Log.e(TAG, "loadAndShowSplashAds: Ad ID is null")
            return
        }

        loadCallback = object : AdLoadCallback<AppOpenAd> {
            override fun onAdLoaded(appOpenAd: AppOpenAd) {
                logAdsData(currentActivity!!,"APP_OPEN__LOADED")
                Log.d(TAG, "onAppOpenAdLoaded: splash")
                timeoutHandler?.removeCallbacks(runnableTimeout)

                if (isTimeout) {
                    Log.e(TAG, "onAppOpenAdLoaded: splash timeout")
                } else {
                    this@AppOpenManager.splashAd = appOpenAd
                    splashLoadTime = Date().time
                    Handler(Looper.getMainLooper()).postDelayed({ showAdIfAvailable(true) }, delay)
                }
            }

            override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                logAdsData(currentActivity!!,"APP_OPEN__FAILED_LOAD")
                Log.e(TAG, "onAppOpenAdFailedToLoad: splash ${loadAdError.message}")
                if (isTimeout) return
                if (fullScreenContentCallback != null && enableScreenContentCallback) {
                    Handler(Looper.getMainLooper()).postDelayed({
                        fullScreenContentCallback?.onAdDismissedFullScreenContent()
                    }, delay)
                    enableScreenContentCallback = false
                }
            }
        }

        val request = AdRequest.Builder(targetAdId).build()
        AppOpenAd.load(request, loadCallback!!)

        if (splashTimeout > 0) {
            timeoutHandler = Handler(Looper.getMainLooper())
            timeoutHandler?.postDelayed(runnableTimeout, splashTimeout.toLong())
        }
    }

    private var runnableTimeout: Runnable = Runnable {
        Log.e(TAG, "timeout load ad ")
        isTimeout = true
        enableScreenContentCallback = false
        fullScreenContentCallback?.onAdDismissedFullScreenContent()
    }

    init {
        disabledAppOpenList = ArrayList()
    }

    fun onCheckShowAppOpenSplashWhenFail(
        activity: AppCompatActivity,
        callback: AdCallback,
        timeDelay: Int
    ) {
        Handler(Looper.getMainLooper()).postDelayed({
            if (!isAppOpenShowed) {
                if (splashAdHigh != null && (statusHigh == Type_Load_Fail || statusHigh == Type_Show_Fail)) {
                    splashAd = splashAdHigh
                    showAppOpenSplash(activity, callback)
                } else if (splashAdAll != null && (statusAll == Type_Load_Fail || statusAll == Type_Show_Fail)) {
                    splashAd = splashAdAll
                    showAppOpenSplash(activity, callback)
                }
            }
        }, timeDelay.toLong())
    }

    fun showAppOpenSplash(context: Activity?, adCallback: AdCallback) {
        val currentAd = splashAd
        if (currentAd == null) {
            adCallback.onAdClosed()
            return
        }
        Log.e("QQQQ", "onAdLoaded isShowingAd : " + Companion.isShowingAd)
        currentActivity=context
        val activity = currentActivity
        if (activity == null) {

            Log.e(TAG, "showAppOpenSplash: currentActivity is null")
            adCallback.onAdClosed()
            return
        }

        dialogSplash = null
        try {
            dialogSplash = PrepareLoadingAdsDialog(activity)
            dialogSplash?.show()
        } catch (e: Exception) {
            Log.e(TAG, "showAppOpenSplash: Dialog error ${e.message}")
        }

        Handler(Looper.getMainLooper()).postDelayed({
            val adToLaunch = splashAd
            val actToLaunch = currentActivity
            if (adToLaunch != null && actToLaunch != null && !actToLaunch.isDestroyed) {
                adToLaunch.adEventCallback = object : AppOpenAdEventCallback {
                    override fun onAdDismissedFullScreenContent() {
                        adCallback.onAdClosed()
                        logAdsData(activity,"APP_OPEN__CLOSE")
                        isAppOpenShowed = false
                        splashAd = null
                        val dialog = dialogSplash
                        if (dialog != null && !actToLaunch.isDestroyed) {
                            try {
                                dialog.dismiss()
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }
                    }

                    override fun onAdClicked() {
                        super.onAdClicked()
                        logAdsData(activity,"APP_OPEN__CLICKED")


                    }

                    override fun onAdImpression() {
                        super.onAdImpression()
                        logAdsData(activity,"APP_OPEN__IMPRESSION")

                    }

                    override fun onAdPaid(adValue: AdValue) {
                        super.onAdPaid(adValue)

                        AnalyticsManager.logAdRevenue(activity, adValue, "app_open")
                    }

                    override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                        super.onAdFailedToShowFullScreenContent(fullScreenContentError)
                        adCallback.onAdFailedToShow(fullScreenContentError.message)
                        logAdsData(activity,"APP_OPEN__FAILED_SHOW")

                        isAppOpenShowed = false
                        val dialog = dialogSplash
                        if (dialog != null && !actToLaunch.isDestroyed) {
                            try {
                                dialog.dismiss()
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }
                    }

                    override fun onAdShowedFullScreenContent() {
                        logAdsData(activity,"APP_OPEN__SHOW")
                        isAppOpenShowed = true
                    }
                }
                adToLaunch.show(actToLaunch)
            } else {
                adCallback.onAdClosed()
                val dialog = dialogSplash
                if (dialog != null && actToLaunch != null && !actToLaunch.isDestroyed) {
                    try {
                        dialog.dismiss()
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }, 800)
    }


    private fun dismissDialogLoading() {
        val d = dialog
        if (d != null && d.isShowing) {
            try {
                d.dismiss()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }


    fun showAdsSplashAppOpen(
        activity: AppCompatActivity,
        onFinish: () -> Unit
    ) {

        Log.d(TAG, "showAdsSplashAppOpen() called")

        if (splashAd == null) {
            Log.d(TAG, "Interstitial ad is NULL → finish immediately")
            onFinish.invoke()
            return
        }


        splashAd?.adEventCallback = object : AppOpenAdEventCallback {
            override fun onAdDismissedFullScreenContent() {
                splashAd = null
                isAppOpenShowed = false
                onFinish.invoke()
                logAdsData(activity,"SPLASH_APP_OPEN__CLOSED")
            }

            override fun onAdClicked() {
                super.onAdClicked()
                logAdsData(activity,"SPLASH_APP_OPEN__CLICK")

            }
            override fun onAdImpression() {
                super.onAdImpression()
                logAdsData(currentActivity!!,"APP_OPEN__IMPRESSION")
            }

            override fun onAdPaid(adValue: AdValue) {
                super.onAdPaid(adValue)

                AnalyticsManager.logAdRevenue(activity, adValue, "splash_app_open")
            }

            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                super.onAdFailedToShowFullScreenContent(fullScreenContentError)
                isAppOpenShowed = false
                logAdsData(activity,"SPLASH_APP_OPEN__FAILED_SHOW")
                onFinish.invoke()
            }

            override fun onAdShowedFullScreenContent() {
                logAdsData(activity,"SPLASH_APP_OPEN__SHOW")
                isAppOpenShowed = true
            }
        }
        splashAd?.show(activity)


    }

    fun loadOpenAppAdSplash(
        context: Activity,
        idResumeSplash: String,
        timeDelay: Long,
        timeOut: Long,
        isShowAdIfReady: Boolean,
        adCallback: AdCallback?
    ) {
        Log.e("QQQQ", "isAllAdsDisble : " + isAllAdsDisble)
        if (isAllAdsDisble) {
            adCallback?.onAdClosed()
            return
        }
        Log.e("QQQQ", "isAllAdsDisble : " + isAllAdsDisble)
        currentActivity = context

        this.splashAdId = idResumeSplash
        if (!isNetworkConnected(context)) {
            Log.e("QQQQ", "isAllAdsDisble if: " + isAllAdsDisble)
            Handler(Looper.getMainLooper()).postDelayed({ adCallback?.onAdClosed() }, timeDelay)
        } else {
            Log.e("QQQQ", "isAllAdsDisble else: " + isAllAdsDisble)
            val currentTimeMillis = System.currentTimeMillis()
            val timeOutRunnable = Runnable {
                adCallback?.onAdClosed()
                Companion.isShowingAd = false
            }
            val handler = Handler(Looper.getMainLooper())
            handler.postDelayed(timeOutRunnable, timeOut)

            val adRequest = AdRequest.Builder(idResumeSplash).build()
            val appOpenAdLoadCallback: AdLoadCallback<AppOpenAd> =
                object : AdLoadCallback<AppOpenAd> {
                    override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                        super.onAdFailedToLoad(loadAdError)
                        handler.removeCallbacks(timeOutRunnable)
                        adCallback?.onAdFailedToLoad(loadAdError.message)
                        logAdsData(context,"SPLASH_APP_OPEN__FAILED_LOAD")
                    }

                    override fun onAdLoaded(appOpenAd: AppOpenAd) {
                        super.onAdLoaded(appOpenAd)
                        logAdsData(context,"SPLASH_APP_OPEN__FAILED_LOADED")
                        handler.removeCallbacks(timeOutRunnable)
                        this@AppOpenManager.splashAd = appOpenAd
                        Log.e("QQQQ", "onAdLoaded : ")

                        if (isShowAdIfReady) {
                            val elapsedTime = System.currentTimeMillis() - currentTimeMillis
                            val delay =
                                if (elapsedTime >= timeDelay) 0L else timeDelay - elapsedTime
                            Handler(Looper.getMainLooper()).postDelayed({
                                showAppOpenSplash(context, adCallback!!)
                            }, delay)
                        } else {
                            adCallback?.onAdSplashReady()
                        }
                    }
                }
            AppOpenAd.load(adRequest, appOpenAdLoadCallback)
        }
    }


    fun loadOpenAppAdSplashFloor(
        context: Activity,
        highId: String,
        normalId: String?,
        isShowAdIfReady: Boolean,
        timeDelay: Long,
        timeOut: Long,
        adCallback: AdCallback?
    ) {
        if (isAllAdsDisble) {
            adCallback?.onAdClosed()
            return
        }
        if (!isNetworkConnected(context)) {
            adCallback?.onAdFailedToLoad("No Network")
            return
        }

        val handler = Handler(Looper.getMainLooper())
        loadAdWithId(
            context,
            highId,
            isShowAdIfReady,
            timeDelay,
            timeOut,
            adCallback!!,
            handler,
            normalId
        )
    }

    private fun loadAdWithId(
        context: Activity,
        adId: String,
        isShowAdIfReady: Boolean,
        timeDelay: Long,
        timeOut: Long,
        adCallback: AdCallback,
        handler: Handler,
        fallbackId: String?
    ) {
        val currentTimeMillis = System.currentTimeMillis()
        val timeOutRunnable = Runnable {
            adCallback.onAdClosed()
            Companion.isShowingAd = false
        }
        handler.postDelayed(timeOutRunnable, timeOut)

        val adRequest = AdRequest.Builder(adId).build()
        val appOpenAdLoadCallback: AdLoadCallback<AppOpenAd> = object : AdLoadCallback<AppOpenAd> {
            override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                super.onAdFailedToLoad(loadAdError)


                handler.removeCallbacks(timeOutRunnable)
                Log.e("QQQQ", "onAdFailedToLoad e: " + isAllAdsDisble)
                if (fallbackId != null) {
                    loadAdWithId(
                        context,
                        fallbackId,
                        isShowAdIfReady,
                        timeDelay,
                        timeOut,
                        adCallback,
                        handler,
                        null
                    )
                } else {
                    logAdsData(context,"SPLASH_APP_OPEN__FAILED_LOAD")
                    adCallback.onAdFailedToLoad(loadAdError.message)
                }
            }

            override fun onAdLoaded(appOpenAd: AppOpenAd) {
                super.onAdLoaded(appOpenAd)
                logAdsData(context,"SPLASH_APP_OPEN__LOADED")

                Log.e("QQQQ", "onAdLoaded e: " + isShowAdIfReady)
                handler.removeCallbacks(timeOutRunnable)
                this@AppOpenManager.splashAd = appOpenAd
                Log.e("QQQQ", "onAdLoaded isShowingAd : " + Companion.isShowingAd)
                if (isShowAdIfReady) {
                    val elapsedTime = System.currentTimeMillis() - currentTimeMillis
                    val remainingDelay = max(0, timeDelay - elapsedTime)
                    handler.postDelayed({
                        if (!Companion.isShowingAd) {
                            showAppOpenSplash(context, adCallback)
                        }
                    }, remainingDelay)
                } else {
                    adCallback.onAdSplashReady()
                }
            }
        }

        logAdsData(context,"SPLASH_APP_OPEN__PRELOAD")
        AppOpenAd.load(adRequest, appOpenAdLoadCallback)
    }

    fun onCheckShowSplashWhenFail(
        activity: AppCompatActivity,
        callback: AdCallback,
        timeDelay: Int
    ) {
        Handler(Looper.getMainLooper()).postDelayed({
            if (this@AppOpenManager.splashAd != null && !Companion.isShowingAd) {
                instance?.showAppOpenSplash(activity, callback)
            }
        }, timeDelay.toLong())
    }

    private fun isNetworkConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val netInfo = cm.activeNetworkInfo
        return netInfo != null && netInfo.isConnected
    }


    companion object {
        private const val TAG = "AppOpenManager"
        private var INSTANCE: AppOpenManager? = null
        private var isShowingAd = false

        @get:Synchronized
        val instance: AppOpenManager?
            get() {
                if (INSTANCE == null) {
                    INSTANCE = AppOpenManager()
                }
                return INSTANCE
            }
    }
}