package com.editore.vidiogen.ads

import android.app.Dialog
import android.content.Context
import android.os.Bundle
import android.widget.ImageView
import com.ads.R

class PrepareLoadingRewardAdsDialog(context: Context) : Dialog(context, R.style.AppTheme) {
    var iv_close: ImageView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.dialog_reward_loading_ads)
        setCancelable(false)
        iv_close = findViewById<ImageView?>(R.id.iv_close)

        iv_close?.setOnClickListener { dismiss() }
    }
}
