package com.editore.vidiogen.ads

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.ads.AnalyticsManager
import com.ads.R

import com.editore.vidiogen.ads.AdsManger.displayNativeAd
import com.editore.vidiogen.ads.AdsManger.isAllAdsDisble
import com.facebook.shimmer.ShimmerFrameLayout
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoader
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoaderCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdRequest
import com.google.firebase.analytics.FirebaseAnalytics

object PreloadClass {


    //////////////////////// native ads  //////////////////////////////////////
    fun loadAdFromList(
        context: Context,
        adUnitIds: List<String>,
        index: Int,
        callback: AdCallback?
    ) {

        if (index >= adUnitIds.size) {
            Log.e("NativeAds", " --> size : " + adUnitIds.size)
            callback?.onAdFailedToLoad("All ad units failed to load")
            return
        }


        val adRequest = NativeAdRequest
            .Builder(adUnitIds[index], listOf(NativeAd.NativeAdType.NATIVE))
            .build()


        val adCallback =
            object : NativeAdLoaderCallback {
                override fun onNativeAdLoaded(nativeAd: NativeAd) {
                    // Called when a native ad has loaded.
                    Log.e(
                        "NativeAds",
                        " --> onNativeAdLoaded : " + adUnitIds[index]
                    )
                    nativeAd.adEventCallback = object : NativeAdEventCallback {
                        override fun onAdClicked() {
                            super.onAdClicked()
                            callback?.onAdClicked()
                            loadAdFromList(context, adUnitIds, 0, callback)
                            if (AdsManger.disableAdResumeWhenClickAds)
                                AppOpenManager.instance?.disableAdResumeByClickAction()
                        }

                        override fun onAdImpression() {
                            super.onAdImpression()
                            callback?.onAdImpression()
                        }

                        override fun onAdPaid(adValue: AdValue) {
                            super.onAdPaid(adValue)

                            AnalyticsManager.logAdRevenue(context, adValue, "ad_revenue_paid")
                        }
                    }
                    callback?.onAdLoaded(nativeAd)
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    // Called when a native ad has failed to load.

                    Log.e("NativeAds", " --> onAdFailedToLoad : " + adError.message)
                    loadAdFromList(context, adUnitIds, index + 1, callback)
                }
            }

        NativeAdLoader.load(adRequest, adCallback)
    }


    var nativeAdStore: NativeAd? = null

    fun loadAndShow(
        context: Activity,
        adUnitIds: List<String>,
        index: Int,
        callback: AdCallback?,
        layout: Int,
        adPlaceHolder: FrameLayout,
        shimmer: ShimmerFrameLayout
    ) {
        if (isAllAdsDisble) {
            Log.e("NativeAds", " --> isAllAdsDisble : " + isAllAdsDisble)
            context.runOnUiThread {
                adPlaceHolder.visibility = View.GONE
                shimmer.visibility = View.GONE
            }
            return
        }

        if (nativeAdStore == null) {

            if (index >= adUnitIds.size) {
                Log.e("NativeAds", " --> index : " + adUnitIds.size)
                context.runOnUiThread {
                    adPlaceHolder.visibility = View.GONE
                    shimmer.visibility = View.GONE
                }
                callback?.onAdFailedToLoad("All ad units failed to load")
                return
            }

            val adRequest = NativeAdRequest
                .Builder(adUnitIds[index], listOf(NativeAd.NativeAdType.NATIVE))
                .build()

            val adCallback =
                object : NativeAdLoaderCallback {
                    override fun onNativeAdLoaded(nativeAd: NativeAd) {
                        // Called when a native ad has loaded.
                        nativeAdStore = nativeAd
                        nativeAd.adEventCallback = object : NativeAdEventCallback {
                            override fun onAdClicked() {
                                super.onAdClicked()
                                loadAndShow(
                                    context,
                                    adUnitIds,
                                    0,
                                    callback,
                                    layout,
                                    adPlaceHolder,
                                    shimmer
                                )
                                if (AdsManger.disableAdResumeWhenClickAds)
                                    AppOpenManager.instance?.disableAdResumeByClickAction()
                            }

                            override fun onAdImpression() {
                                super.onAdImpression()
                                nativeAdStore = null
                            }

                            override fun onAdPaid(value: AdValue) {
                                super.onAdPaid(value)


                                AnalyticsManager.logAdRevenue(context, value, "ad_revenue_paid")
                            }
                        }

                        Log.e(
                            "NativeAds",
                            " --> onNativeAdLoaded : " + adUnitIds[index]
                        )


                        callback?.onAdLoaded(nativeAd)
                        displayNativeAd(context, nativeAd, layout, callback, adPlaceHolder, shimmer)
                    }

                    override fun onAdFailedToLoad(adError: LoadAdError) {
                        // Called when a native ad has failed to load.
                        Log.e("NativeAds", " --> onAdFailedToLoad : " + adError.message)
                        loadAndShow(
                            context,
                            adUnitIds,
                            index + 1,
                            callback,
                            layout,
                            adPlaceHolder,
                            shimmer
                        )
                    }
                }

            NativeAdLoader.load(adRequest, adCallback)
        } else {
            callback?.onAdLoaded(nativeAdStore!!)
            displayNativeAd(context, nativeAdStore, layout, callback, adPlaceHolder, shimmer)
        }
    }


    fun loadCollapsibleBanner(
        mActivity: Activity,
        adUnitIds: List<String>,

        callback: AdCallback?
    ) {
        val adContainer = mActivity.findViewById<FrameLayout?>(R.id.banner_container)
        val containerShimmer =
            mActivity.findViewById<ShimmerFrameLayout?>(R.id.shimmer_container_banner)
        loadCollapsibleBanner(mActivity, adUnitIds, adContainer, containerShimmer, callback)
    }


    fun loadBanner(mActivity: Activity, adUnitIds: List<String>, callback: AdCallback?) {
        val adContainer = mActivity.findViewById<FrameLayout?>(R.id.banner_container)
        val containerShimmer =
            mActivity.findViewById<ShimmerFrameLayout?>(R.id.shimmer_container_banner)
        loadBanner(
            mActivity,
            adUnitIds,
            adContainer,
            containerShimmer,
            callback,
            false,
            BANNER_INLINE_LARGE_STYLE
        )
    }

    private var bannerState = BannerState.IDLE
    private var loadedBannerAd: BannerAd? = null
    private var loadedAdView: AdView? = null
    private fun loadBanner(
        activity: Activity,
        adUnitIds: List<String>,
        adContainer: FrameLayout?,
        shimmer: ShimmerFrameLayout,
        callback: AdCallback?,
        useInlineAdaptive: Boolean,
        inlineStyle: String,
        index: Int = 0
    ) {

        try {

            if (isAllAdsDisble) {

                activity.runOnUiThread {
                    shimmer.visibility = View.GONE
                    adContainer?.visibility = View.GONE
                }

                return
            }

            if (adContainer == null) return

            when (bannerState) {

                BannerState.LOADING -> {
                    Log.e("BannerAds", "Already Loading")
                    return
                }

                BannerState.LOADED -> {

                    Log.e("BannerAds", "Using Cached Banner")

                    showBanner(
                        activity,
                        adContainer,
                        shimmer,
                        callback,
                        "Banner"
                    )

                    return
                }

                BannerState.IDLE -> {}
            }

            bannerState = BannerState.LOADING

            activity.runOnUiThread {
                shimmer.visibility = View.VISIBLE
                shimmer.startShimmer()
            }

            val adView = AdView(activity)

            val adRequest = BannerAdRequest.Builder(
                adUnitIds[index],
                AdSize.BANNER
            ).build()

            adView.loadAd(adRequest, object : AdLoadCallback<BannerAd> {

                override fun onAdLoaded(ad: BannerAd) {
                    super.onAdLoaded(ad)

                    Log.e("BannerAds", "onAdLoaded : ${adUnitIds[index]}")

                    loadedBannerAd = ad
                    loadedAdView = adView

                    bannerState = BannerState.LOADED

                    loadedBannerAd?.adEventCallback =
                        object : BannerAdEventCallback {

                            override fun onAdPaid(adValue: AdValue) {
                                super.onAdPaid(adValue)

                                val valueMicros: Double = adValue.valueMicros / 1000000.0
                                val currency = adValue.currencyCode
                                val precisionType: String = adValue.precisionType.name

                                val bundle = Bundle().apply {
                                    putString("ad_type", "Banner")
                                    putDouble("value_micros", valueMicros)
                                    putString("currency", "USD")
                                    putString("precision", precisionType)
                                }

                                FirebaseAnalytics
                                    .getInstance(activity)
                                    .logEvent("ad_revenue_paid", bundle)

                            }

                            override fun onAdClicked() {
                                super.onAdClicked()
                                loadBanner(
                                    activity,
                                    adUnitIds,
                                    adContainer,
                                    shimmer,
                                    callback,
                                    useInlineAdaptive,
                                    inlineStyle
                                )

                                if (AdsManger.disableAdResumeWhenClickAds) {
                                    AppOpenManager.instance
                                        ?.disableAdResumeByClickAction()
                                }
                            }
                        }

                    showBanner(
                        activity,
                        adContainer,
                        shimmer,
                        callback,
                        "Banner"
                    )
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    super.onAdFailedToLoad(adError)

                    Log.e(
                        "BannerAds",
                        "onAdFailedToLoad : ${adError.message}"
                    )
                    bannerState = BannerState.IDLE

                    loadedBannerAd = null
                    loadedAdView = null

                    val position = index + 1

                    if (position >= adUnitIds.size) {
                        activity.runOnUiThread {
                            shimmer.stopShimmer()
                            shimmer.visibility = View.GONE

                            adContainer.visibility = View.GONE
                        }

                        callback?.onAdFailedToLoad(adError.message)
                        return
                    }

                    loadBanner(
                        activity,
                        adUnitIds,
                        adContainer,
                        shimmer,
                        callback,
                        useInlineAdaptive,
                        inlineStyle,
                        position
                    )

                }
            })

        } catch (e: Exception) {

            bannerState = BannerState.IDLE

            activity.runOnUiThread {
                shimmer.visibility = View.GONE
                adContainer?.visibility = View.GONE
            }

            callback?.onAdFailedToLoad(e.message ?: "Error")
        }
    }


    fun loadCollapsibleBanner(
        activity: Activity,
        adUnitIds: List<String>,
        adContainer: FrameLayout?,
        shimmer: ShimmerFrameLayout,
        callback: AdCallback?,
        index: Int = 0
    ) {

        if (isAllAdsDisble) {
            Log.e("NativeAds", " --> isAllAdsDisble : " + isAllAdsDisble)
            shimmer.visibility = View.GONE
            adContainer?.visibility = View.GONE
            shimmer.stopShimmer()
            return
        }

        when (bannerState) {

            BannerState.LOADING -> {
                Log.e("BannerAds", "Already Loading")
                return
            }

            BannerState.LOADED -> {

                Log.e("BannerAds", "Show Cached Banner")

                showBanner(
                    activity,
                    adContainer,
                    shimmer,
                    callback,
                    "collapsingBanner"
                )

                return
            }

            BannerState.IDLE -> {
                Log.e("BannerAds", "Continue loading")
                // Continue loading
            }
        }

        bannerState = BannerState.LOADING

        activity.runOnUiThread {
            shimmer.visibility = View.VISIBLE
            shimmer.startShimmer()
        }

        val adView = AdView(activity)

        val extras = Bundle().apply {
            putString("collapsible", "bottom")
        }

        val adRequest = BannerAdRequest.Builder(
            adUnitIds[index],
            AdSize.BANNER
        )
            .setGoogleExtrasBundle(extras)
            .build()

        adView.loadAd(adRequest, object : AdLoadCallback<BannerAd> {

            override fun onAdLoaded(ad: BannerAd) {
                super.onAdLoaded(ad)

                loadedBannerAd = ad
                loadedAdView = adView

                bannerState = BannerState.LOADED

                Log.e("BannerAds", "Loaded")



                loadedBannerAd?.adEventCallback =
                    object : BannerAdEventCallback {

                        override fun onAdPaid(adValue: AdValue) {
                            super.onAdPaid(adValue)

                            val valueMicros: Double = adValue.valueMicros / 1000000.0
                            val currency = adValue.currencyCode
                            val precisionType: String = adValue.precisionType.name

                            val bundle = Bundle().apply {
                                putString("ad_type", "collapsingBanner")
                                putDouble("value_micros", valueMicros)
                                putString("currency", "USD")
                                putString("precision", precisionType)
                            }

                            FirebaseAnalytics
                                .getInstance(activity)
                                .logEvent("ad_revenue_paid", bundle)

                        }

                        override fun onAdClicked() {
                            super.onAdClicked()
                            loadCollapsibleBanner(
                                activity,
                                adUnitIds,
                                adContainer,
                                shimmer,
                                callback
                            )

                            if (AdsManger.disableAdResumeWhenClickAds) {
                                AppOpenManager.instance?.disableAdResumeByClickAction()
                            }
                        }
                    }

                showBanner(
                    activity,
                    adContainer,
                    shimmer,
                    callback,
                    "collapsingBanner"
                )
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                super.onAdFailedToLoad(error)
                Log.e("BannerAds", "onAdFailedToLoad " + error.message)
                bannerState = BannerState.IDLE
                loadedBannerAd = null
                loadedAdView = null
                val position = index + 1

                if (position >= adUnitIds.size) {
                    activity.runOnUiThread {
                        shimmer.stopShimmer()
                        shimmer.visibility = View.GONE

                        adContainer?.visibility = View.GONE
                    }

                    callback?.onAdFailedToLoad(error.message)
                    return
                }

                loadCollapsibleBanner(
                    activity,
                    adUnitIds,
                    adContainer,
                    shimmer,
                    callback,
                    position
                )

            }
        })
    }

    private fun showBanner(
        activity: Activity,
        adContainer: FrameLayout?,
        shimmer: ShimmerFrameLayout,
        callback: AdCallback?,
        eventKey: String
    ) {

        Log.e("BannerAds", "Loaded : " + eventKey)
        val adView = loadedAdView ?: return

        bannerState = BannerState.IDLE

        activity.runOnUiThread {

            try {

                shimmer.stopShimmer()
                shimmer.visibility = View.GONE

                val parent = adView.parent
                if (parent is ViewGroup) {
                    parent.removeView(adView)
                }

                Log.e("BannerAds", "Loaded aa: " + eventKey)
                adContainer?.removeAllViews()
                adContainer?.addView(adView)

                adContainer?.visibility = View.VISIBLE

                callback?.onAdLoaded()

            } catch (e: Exception) {
                Log.e("BannerAds", "Loaded cc: " + eventKey)
                bannerState = BannerState.IDLE

                e.printStackTrace()
            }
        }

    }


    const val BANNER_INLINE_LARGE_STYLE: String = "BANNER_INLINE_LARGE_STYLE"


}
