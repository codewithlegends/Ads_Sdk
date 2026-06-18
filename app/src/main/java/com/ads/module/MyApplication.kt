package com.ads.module

import android.provider.Settings
import androidx.lifecycle.MutableLiveData
import com.ads.RemoteConfig
import com.ads.application.AdsMultiDexApplication
import com.editore.vidiogen.ads.AdsManger
import com.editore.vidiogen.ads.AppOpenManager
import java.security.MessageDigest
import java.util.Locale

class MyApplication : AdsMultiDexApplication() {




    @JvmField
    var intterialID: String = "ca-app-pub-3940256099942544/1033173712"
    @JvmField
    var bannerId: String = "ca-app-pub-3940256099942544/9214589741"
    @JvmField
    var nativeId: String = "ca-app-pub-3940256099942544/2247696110"
    var bannerCollapsingId: String = "ca-app-pub-3940256099942544/2014213617"
    @JvmField
    var rewardAdID: String = "ca-app-pub-3940256099942544/5224354917"
    @JvmField
    var appopenResumeId: String = "ca-app-pub-3940256099942544/9257395921"

    var isAdCloseSplash: MutableLiveData<Boolean?> = MutableLiveData<Boolean?>()

    val isDebugMode=false

    override fun onCreate() {
        super.onCreate()
        application = this



        initAds()
        //        initBilling();
//        AppOpenManager.getInstance().setEnableScreenContentCallback(true);
//        AppOpenManager.getInstance().setFullScreenContentCallback(new FullScreenContentCallback() {
//            @Override
//            public void onAdClicked() {
//                super.onAdClicked();
//                Log.e("ONREUMEAD", "==> onAdClicked");
//            }
//
//            @Override
//            public void onAdDismissedFullScreenContent() {
//                super.onAdDismissedFullScreenContent();
//                Log.e("ONREUMEAD", "==> onAdDismissedFullScreenContent");
//            }
//
//            @Override
//            public void onAdFailedToShowFullScreenContent(@NonNull AdError adError) {
//                super.onAdFailedToShowFullScreenContent(adError);
//                Log.e("ONREUMEAD", "==> onAdFailedToShowFullScreenContent");
//            }
//
//            @Override
//            public void onAdImpression() {
//                super.onAdImpression();
//                Log.e("ONREUMEAD", "==> onAdImpression");
//            }
//
//            @Override
//            public void onAdShowedFullScreenContent() {
//                super.onAdShowedFullScreenContent();
//                Log.e("ONREUMEAD", "==> onAdShowedFullScreenContent.");
//            }
//        });
    }

    private fun initAds() {
        RemoteConfig.init(this) {
        }

        var listDeviceTest = ArrayList<String>()
        if (isDebugMode) {
            val androidId =
                Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID)
            listDeviceTest.add(md5(androidId).uppercase(Locale.getDefault()))
        }

        AdsManger.init(
            getString(R.string.admob_app_id),
            this,
            true,
            getString(R.string.resume_app_open),
            listDeviceTest,""
        )

        AppOpenManager.instance?.disableAppResumeWithActivity(SplashActivity::class.java)


    }


    private fun md5(s: String): String {
        return try {
            val digest = MessageDigest.getInstance("MD5").digest(s.toByteArray())
            digest.joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            ""
        }
    }


    companion object {
        var application: MyApplication? = null
            private set
    }
}
