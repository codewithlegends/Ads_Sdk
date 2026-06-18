package com.editore.vidiogen.ads

import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAd
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardItem
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd
import com.google.android.libraries.ads.mobile.sdk.rewardedinterstitial.RewardedInterstitialAd

interface AdCallback {
    fun onAdLoaded(nativeAd: NativeAd) {}
    fun onAdLoaded() {}
    fun onAdLoaded(interstitialAd: InterstitialAd) {}
    fun onAdLoaded(appOpenAd: AppOpenAd) {}
    fun onAdLoaded(rewardedAd: RewardedInterstitialAd) {}
    fun onAdLoaded(rewardedAd: RewardedAd) {}
    fun onAdFailedToLoad(error: String) {}
    fun onAdFailedToShow(error: String) {}
    fun onAdClosed() {}
    fun onRewardedAdClosed() {}
    fun onUserEarnedReward(rewardItem: RewardItem) {}
    fun onAdSplashReady() {}
    fun onAdImpression() {}
    fun onAdClicked() {}
}
