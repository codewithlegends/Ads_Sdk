package com.editore.vidiogen.ads

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.webkit.WebView
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.RatingBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.ads.R
import com.facebook.FacebookSdk
import com.facebook.FacebookSdk.sdkInitialize
import com.facebook.FacebookSdk.setClientToken
import com.facebook.ads.AudienceNetworkAds
import com.facebook.shimmer.ShimmerFrameLayout
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.common.RequestConfiguration
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.nativead.MediaView
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object AdsManger {

    var isAllAdsDisble = false
    var openActivityAfterShowInterAds = false
    var disableAdResumeWhenClickAds = false
    var application: Application? = null
    var admobAppId: String = ""
    var resumeAdId: String = ""
    var facebookClientToken: String = ""
    var isEnableAdResume: Boolean = false
    var testDeviceList: List<String> = ArrayList()

    @Volatile
    public var isInitialized = false
    private var isInitializing = false
    private val initCallbacks = mutableListOf<(() -> Unit)>()


    private val adsScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    fun initAdsNetwork(onComplete: (() -> Unit)? = null) {

        Log.w("Admob", "initAdsNetwork START")
        synchronized(this) {
            if (isInitialized) {
                onComplete?.invoke(); return
            }
            if (onComplete != null) initCallbacks.add(onComplete)
            if (isInitializing) return
            isInitializing = true
        }

        val app = application ?: run {
            synchronized(this) {
                isInitializing = false
                val callbacks = initCallbacks.toList(); initCallbacks.clear()
                callbacks.forEach { it.invoke() }
            }
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val processName = Application.getProcessName()
            if (app.packageName != processName) {
                WebView.setDataDirectorySuffix(processName)
            }
        }

        adsScope.launch {
            try {
                // ✅ Pass RequestConfiguration INSIDE InitializationConfig, not separately
                val requestConfig = RequestConfiguration.Builder()
                    .setTestDeviceIds(testDeviceList)
                    .build()

                val initConfig = InitializationConfig.Builder(admobAppId)
                    .setRequestConfiguration(requestConfig) // ✅ correct way
                    .build()


                MobileAds.initialize(app, initConfig) { initializationStatus ->
                    // adapter init complete callback (optional to wait for)
                    Log.w("hardik", "Adapter init complete")
                    initializationStatus.adapterStatusMap.forEach { entry ->

                        val adapterClass = entry.key
                        val status = entry.value

                        Log.d(
                            "hardik",
                            """
            Adapter: $adapterClass
            State: ${status.initializationState}
            Latency: ${status.latency}
            Description: ${status.description}
            """.trimIndent()
                        )
                    }
                }

                // ✅ Treat SDK as ready RIGHT AFTER initialize() returns (not inside callback)
                // This matches the official Google Next-Gen sample
                Log.w("Admob", "MobileAds Initialization Complete")
                synchronized(this@AdsManger) {
                    isInitialized = true
                    isInitializing = false

                    if (isEnableAdResume) {
                        Handler(Looper.getMainLooper()).post {
                            AppOpenManager.instance?.init(app, resumeAdId)
                        }
                    }

                    val callbacks = initCallbacks.toList()
                    initCallbacks.clear()
                    Handler(Looper.getMainLooper()).post {
                        callbacks.forEach { it.invoke() }
                    }
                }

            } catch (e: Exception) {
                Log.e("Admob", "Error: ${e.message}")
                synchronized(this@AdsManger) {
                    isInitializing = false
                    val callbacks = initCallbacks.toList(); initCallbacks.clear()
                    Handler(Looper.getMainLooper()).post { callbacks.forEach { it.invoke() } }
                }
            }
        }
    }

    fun init(
        admobAppId: String,
        context: Application?,
        isEnableAdResume: Boolean,
        resumeAdId: String,
        testDeviceList: List<String>,
        facebookClientToken: String
    ) {
        this.admobAppId = admobAppId
        application = context
        this.testDeviceList = testDeviceList
        this.resumeAdId = resumeAdId
        this.isEnableAdResume = isEnableAdResume
        this.facebookClientToken = facebookClientToken
        initAdsNetwork {

        }
        facebookIntilizeNetwork(context)
    }

    private fun facebookIntilizeNetwork(context: Application?) {
        FacebookSdk.setClientToken(facebookClientToken)
        FacebookSdk.sdkInitialize(context!!)
    }

    fun splashInterAds(
        context: AppCompatActivity,
        adUnitIds: ArrayList<String>,
        maxTimeoutSec: Long = 8,
        onFinish: () -> Unit,
        callback: AdCallback
    ) {
        if (!isInitialized) {
            initAdsNetwork { splashInterAds(context, adUnitIds, maxTimeoutSec, onFinish, callback) }
            return
        }
        SplashInterAds.loadAndShowSplash(context, adUnitIds, maxTimeoutSec, onFinish, callback)
    }


    fun splashAppOpenAds(
        context: AppCompatActivity,
        adUnitIds: String,
        maxTimeDelaySec: Long = 8,
        maxTimeoutSec: Long = 8,
        isShowAdIfReady: Boolean,
        callback: AdCallback
    ) {
        Log.e("QQQQ", "isAllAdsDisble a: " + isAllAdsDisble)
        if (!isInitialized) {
            initAdsNetwork {
                splashAppOpenAds(
                    context,
                    adUnitIds,
                    maxTimeDelaySec,
                    maxTimeoutSec,
                    isShowAdIfReady,
                    callback
                )
            }
            return
        }
        Log.e("QQQQ", "isAllAdsDisble b: " + isAllAdsDisble)
        AppOpenManager.instance?.loadOpenAppAdSplash(
            context,
            adUnitIds,
            maxTimeDelaySec,
            maxTimeoutSec,
            isShowAdIfReady,
            callback
        )
    }

    fun splashAppOpenAdsAlterNative(
        context: AppCompatActivity,
        highAdUnitIds: String,
        normalAdUnitIds: String,
        maxTimeDelaySec: Long = 8,
        maxTimeoutSec: Long = 8,
        isShowAdIfReady: Boolean,
        callback: AdCallback
    ) {
        if (!isInitialized) {
            initAdsNetwork {
                splashAppOpenAdsAlterNative(
                    context,
                    highAdUnitIds,
                    normalAdUnitIds,
                    maxTimeDelaySec,
                    maxTimeoutSec,
                    isShowAdIfReady,
                    callback
                )
            }
            return
        }
        AppOpenManager.instance?.loadOpenAppAdSplashFloor(
            context,
            highAdUnitIds,
            normalAdUnitIds,
            isShowAdIfReady,
            maxTimeDelaySec,
            maxTimeoutSec,
            callback
        )
    }


    fun interAdsLoadAndShow(
        context: AppCompatActivity,
        adUnitIds: ArrayList<String>,
        onFinish: () -> Unit,
        callback: AdCallback
    ) {
        if (!isInitialized) {
            initAdsNetwork { interAdsLoadAndShow(context, adUnitIds, onFinish, callback) }
            return
        }
        InterAds.loadAndShow(context, adUnitIds, onFinish, callback)
    }

    /**
     * Preloads a native ad by trying a list of ad unit IDs sequentially.
     */
    fun preloadNativeAd(
        context: Context,
        adUnitIds: List<String>,
        callback: AdCallback? = null,
        InitializedCheck: () -> Unit,
    ) {
        if (!isInitialized) {
            initAdsNetwork {
                preloadNativeAd(context, adUnitIds, callback, InitializedCheck)
            }
            return
        }
        PreloadClass.loadAdFromList(context, adUnitIds, 0, callback)
    }

    fun loadAndShowNativeAd(
        context: Activity,
        adUnitIds: List<String>,
        layout: Int,
        callback: AdCallback? = null,
        adPlaceHolder: FrameLayout,
        shimmer: ShimmerFrameLayout
    ) {
        if (!isInitialized) {
            initAdsNetwork {
                loadAndShowNativeAd(
                    context,
                    adUnitIds,
                    layout,
                    callback,
                    adPlaceHolder,
                    shimmer
                )
            }
            return
        }
        PreloadClass.loadAndShow(context, adUnitIds, 0, callback, layout, adPlaceHolder, shimmer)
    }


    fun loadCollapsibleBanner(
        activity: Activity,
        adUnitIds: List<String>,
        gravity: String?,
        adCallback: AdCallback?
    ) {
        if (!isInitialized) {
            initAdsNetwork { loadCollapsibleBanner(activity, adUnitIds, gravity, adCallback) }
            return
        }
        PreloadClass.loadCollapsibleBanner(activity, adUnitIds, adCallback)
    }

    fun loadBanner(mActivity: Activity,  adUnitIds: List<String>, adCallback: AdCallback?) {
        if (!isInitialized) {
            initAdsNetwork { loadBanner(mActivity, adUnitIds, adCallback) }
            return
        }
        PreloadClass.loadBanner(mActivity, adUnitIds, adCallback)
    }



    /**
     * Populates a NativeAdView with the data from the NativeAd.
     */
    fun displayNativeAd(
        activity: Activity,
        nativeAd: NativeAd?,
        layout: Int,
        callback: AdCallback? = null,
        adPlaceHolder: FrameLayout,
        shimmer: ShimmerFrameLayout
    ) {
        activity.runOnUiThread {
            shimmer.stopShimmer()
            shimmer.visibility = View.GONE
            adPlaceHolder.visibility = View.VISIBLE

            if (nativeAd == null) {
                adPlaceHolder.visibility = View.GONE
                callback?.onAdFailedToShow("Native Ad is null")
                return@runOnUiThread
            }

            try {
                adPlaceHolder.removeAllViews()
                val adView =
                    activity.layoutInflater.inflate(
                        layout,
                        adPlaceHolder,
                        false
                    ) as NativeAdView
                val mediaView =
                    adView.findViewById<MediaView>(
                        R.id.ad_media
                    )

                try {
                    if (nativeAd.mediaContent != null) {
                        mediaView.mediaContent = nativeAd.mediaContent
                        mediaView.visibility = View.VISIBLE
                    } else mediaView.visibility = View.GONE
                } catch (e: Exception) {
                    Log.e("native", "populateUnifiedNativeAdView: mediaContent : error")
                }

                adView.headlineView = adView.headlineView ?: adView.findViewById(R.id.ad_headline)
                adView.bodyView = adView.bodyView ?: adView.findViewById(R.id.ad_body)
                adView.callToActionView =
                    adView.callToActionView ?: adView.findViewById(R.id.ad_call_to_action)
                adView.iconView = adView.iconView ?: adView.findViewById(R.id.ad_app_icon)
                adView.priceView = adView.priceView ?: adView.findViewById(R.id.ad_price)
                adView.starRatingView = adView.starRatingView ?: adView.findViewById(R.id.ad_stars)
                adView.advertiserView =
                    adView.advertiserView ?: adView.findViewById(R.id.ad_advertiser)

                (adView.headlineView as? TextView)?.text = nativeAd.headline

                if (nativeAd.body == null) {
                    adView.bodyView?.visibility = View.INVISIBLE
                } else {
                    adView.bodyView?.visibility = View.VISIBLE
                    (adView.bodyView as? TextView)?.text = nativeAd.body
                }

                if (nativeAd.callToAction == null) {
                    adView.callToActionView?.visibility = View.INVISIBLE
                } else {
                    adView.callToActionView?.visibility = View.VISIBLE
                    (adView.callToActionView as? Button)?.text = nativeAd.callToAction
                }

                if (nativeAd.icon == null) {
                    adView.iconView?.visibility = View.GONE
                } else {
                    (adView.iconView as? ImageView)?.setImageDrawable(nativeAd.icon?.drawable)
                    adView.iconView?.visibility = View.VISIBLE
                }

                if (nativeAd.price == null) {
                    adView.priceView?.visibility = View.INVISIBLE
                } else {
                    adView.priceView?.visibility = View.VISIBLE
                    (adView.priceView as? TextView)?.text = nativeAd.price
                }

                if (nativeAd.starRating == null) {
                    adView.starRatingView?.visibility = View.INVISIBLE
                } else {
                    (adView.starRatingView as? RatingBar)?.rating = nativeAd.starRating!!.toFloat()
                    adView.starRatingView?.visibility = View.VISIBLE
                }

                if (nativeAd.advertiser == null) {
                    adView.advertiserView?.visibility = View.INVISIBLE
                } else {
                    (adView.advertiserView as? TextView)?.text = nativeAd.advertiser
                    adView.advertiserView?.visibility = View.VISIBLE
                }

                adView.registerNativeAd(nativeAd, mediaView)
                adPlaceHolder.addView(adView)
                adView.visibility = View.VISIBLE
            } catch (e: Exception) {
                adPlaceHolder.visibility = View.GONE
                callback?.onAdFailedToShow("Error populating ad view: ${e.message}")
            }
        }
    }

    fun isTCFCheck(): String? {
        val strr: String? =
            application?.getSharedPreferences(application?.packageName + "_preferences", 0)
                ?.getString("IABTCF_PurposeConsents", "")
        return strr
    }

    fun isTCFCheckString(): String? {
        val IABTCF_TCString: String? =
            application?.getSharedPreferences(application?.packageName + "_preferences", 0)
                ?.getString("IABTCF_TCString", "")
        return IABTCF_TCString
    }
}
