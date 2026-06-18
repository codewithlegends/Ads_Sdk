package com.ads

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import kotlin.apply
import kotlin.run

object AnalyticsManager {
    var firebaseAnalytics: FirebaseAnalytics? = null
    fun logEvent(context: Context, eventName: String, params: Bundle? = null) {

        val analytics = firebaseAnalytics ?: run {
            val instance = FirebaseAnalytics.getInstance(context)
            firebaseAnalytics = instance
            instance
        }
        analytics.logEvent(eventName, params)
    }

    fun logActivityOpened(context: Context, activityName: String) {
        val bundle = Bundle().apply {
            putString("activity_name", activityName)
        }
        logEvent(context, "activity_opened", bundle)
    }

    fun logLanguageSelected(context: Context, languageCode: String) {
        val bundle = Bundle().apply {
            putString("language_code", languageCode)
        }
        logEvent(context, "language_selected", bundle)
    }

    fun logOnboardingScreen(context: Context, screenName: String) {
        val bundle = Bundle().apply {
            putString("screen_name", screenName)
        }
        logEvent(context, "onboarding_view", bundle)
    }


    fun logAdsData(context: Context, screenName: String) {

        logEvent(context, screenName, Bundle())
    }

    fun logNotificationOpen(context: Context) {
        logEvent(context, "notification_open")
    }

    fun logAdRevenue(context: Context, adValue: AdValue, adType: String) {
        val valueMicros: Double = adValue.valueMicros / 1000000.0
        val currency = adValue.currencyCode
        val precisionType: String = adValue.precisionType.name

        val bundle = Bundle().apply {
            putString("ad_type", adType)
            putDouble("value", valueMicros) // Standard Firebase parameter
            putString("currency", currency)
            putString("precision", precisionType)
            putDouble("value_micros", valueMicros) // User's requested parameter
        }

        logEvent(context, "ad_revenue_paid", bundle)
        
        // Also log as the standard Firebase "ad_impression" event for better dashboard integration if needed
        // but the user specifically asked for "ad_revenue_paid"
    }
}
