package com.ads.module

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import com.ads.RemoteConfig
import com.editore.vidiogen.ads.AdCallback
import com.editore.vidiogen.ads.AdsConsentManager
import com.editore.vidiogen.ads.SplashInterAds
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import java.util.Locale


@SuppressLint("CustomSplashScreen")
class SplashActivity : AppCompatActivity() {
    var isEnableUMP: Boolean = true
    var isSplashOpen = false
    var adsConsentManager: AdsConsentManager? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)
        Log.e("requestUMP", "Onspasl")

        val android_id =
            Settings.Secure.getString(this.getContentResolver(), Settings.Secure.ANDROID_ID)


        val deviceId: String = md5(android_id).uppercase(Locale.getDefault())

        adsConsentManager = AdsConsentManager(this)
//        adsConsentManager?.requestUMP(true,deviceId,true) {
        adsConsentManager?.requestUMP {
            runOnUiThread(Runnable {
                if (!isSplashOpen) {
                    isSplashOpen = true
                    Log.e("AdsConsentManager", "initcall: ")
                    initData()
                }
            })
        }

        loadSplashInterAd()
    }


    private fun loadSplashInterAd() {
        val listAds = ArrayList<String>()
        val value = RemoteConfig.getString("splash_inter_high")
        if (value=="1") {
            listAds.add(MyApplication.application!!.intterialID)
        }else{
            listAds.add(MyApplication.application!!.intterialID)
        }

        SplashInterAds.loadAndShowSplash(this, listAds, 30, {
            navigateToNextScreen()
        }, object : AdCallback {
            override fun onAdLoaded() {
                super.onAdLoaded()
            }
        })


    }


    var isAdClicked: Boolean = false

    override fun onStart() {
        super.onStart()
    }

    fun md5(s: String): String {
        try {
            // Create MD5 Hash
            val digest = MessageDigest
                .getInstance("MD5")
            digest.update(s.toByteArray())
            val messageDigest = digest.digest()

            // Create Hex String
            val hexString = StringBuffer()
            for (i in messageDigest.indices) {
                var h = Integer.toHexString(0xFF and messageDigest[i].toInt())
                while (h.length < 2) h = "0" + h
                hexString.append(h)
            }
            return hexString.toString()
        } catch (e: NoSuchAlgorithmException) {
        }
        return ""
    }


    private fun navigateToNextScreen() {
        if (isDestroyed() || isFinishing()) {
            return
        }
        startActivity(Intent(this@SplashActivity, MainActivity::class.java))
        finish()
    }


    override fun onResume() {
        super.onResume()
    }

    override fun onPause() {
        super.onPause()
        isAdClicked = true
    }
}

private fun initData() {
}
