package com.editore.vidiogen.ads

import android.app.Activity
import android.util.Log
import com.ads.UMPResultListener
import com.editore.vidiogen.ads.AdsManger.initAdsNetwork
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.FormError
import com.google.android.ump.UserMessagingPlatform
import com.google.firebase.analytics.FirebaseAnalytics
import java.util.concurrent.atomic.AtomicBoolean

class AdsConsentManager(
    private val activity: Activity
) {

    private var consentInformation: ConsentInformation? = null
    private val isMobileAdsInitialized = AtomicBoolean(false)

    fun requestUMP(listener: UMPResultListener) {
        requestUMP(
            enableDebug = false,
            testDevice = "",
            resetData = false,
            listener = listener
        )
    }

    fun requestUMP(
        enableDebug: Boolean,
        testDevice: String,
        resetData: Boolean,
        listener: UMPResultListener
    ) {

        isMobileAdsInitialized.set(false)

        val paramsBuilder = ConsentRequestParameters.Builder()
            .setTagForUnderAgeOfConsent(false)

        if (enableDebug) {

            val debugSettings =
                ConsentDebugSettings.Builder(activity)
                    .setDebugGeography(
                        ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA
                    )
                    .addTestDeviceHashedId(testDevice)
                    .build()

            paramsBuilder.setConsentDebugSettings(debugSettings)
        }

        val params = paramsBuilder.build()

        consentInformation =
            UserMessagingPlatform.getConsentInformation(activity)

        if (resetData) {
            consentInformation?.reset()
        }


        consentInformation?.requestConsentInfoUpdate(
            activity,
            params,
            {

                Log.d(
                    TAG,
                    "Consent Status = ${consentInformation?.consentStatus}"
                )

                Log.d(
                    TAG,
                    "Can Request Ads = ${consentInformation?.canRequestAds()}"
                )

                Log.d(
                    TAG,
                    "Form Available = ${consentInformation?.isConsentFormAvailable}"
                )

                UserMessagingPlatform.loadAndShowConsentFormIfRequired(
                    activity
                ) { formError ->

                    if (formError != null) {

                        Log.e(
                            TAG,
                            "Consent Form Error: ${formError.errorCode} ${formError.message}"
                        )
                    }

                    updateAnalyticsConsent()

                    initializeAdsIfNeeded(listener)
                }

                if (consentInformation?.canRequestAds() == true) {
                    initializeAdsIfNeeded(listener)
                }
            },
            { requestError ->

                Log.e(
                    TAG,
                    "Consent Info Error: ${requestError.errorCode} ${requestError.message}"
                )

                initializeAdsIfNeeded(listener)
            }
        )
    }

    private fun initializeAdsIfNeeded(
        listener: UMPResultListener
    ) {

        if (isMobileAdsInitialized.getAndSet(true)) {
            return
        }

        val canRequestAds =
            consentInformation?.canRequestAds() ?: true

        initAdsNetwork {

            listener.onCheckUMPSuccess(
                canRequestAds
            )
        }
    }

    private fun updateAnalyticsConsent() {

        val analytics =
            FirebaseAnalytics.getInstance(activity)

        analytics.setAnalyticsCollectionEnabled(true)

        val granted =
            consentInformation?.canRequestAds() ?: false

        analytics.setUserProperty(
            "ad_personalization",
            if (granted) "granted" else "denied"
        )

        analytics.setUserProperty(
            "ad_user_data",
            if (granted) "granted" else "denied"
        )

        Log.d(
            TAG,
            "Analytics Consent = $granted"
        )
    }

    fun showPrivacyOptions(
        activity: Activity,
        listener: UMPResultListener
    ) {

        UserMessagingPlatform.showPrivacyOptionsForm(
            activity
        ) { formError ->

            if (formError != null) {

                Log.e(
                    TAG,
                    "Privacy Options Error: ${formError.message}"
                )
            }

            listener.onCheckUMPSuccess(
                consentInformation?.canRequestAds() ?: true
            )
        }
    }

    fun isPrivacyOptionsRequired(): Boolean {

        return consentInformation?.privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }

    companion object {
        private const val TAG = "AdsConsentManager"
    }

}
