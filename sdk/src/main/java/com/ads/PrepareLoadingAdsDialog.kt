package com.editore.vidiogen.ads

import android.app.Dialog
import android.content.Context
import android.os.Bundle
import com.ads.R

class PrepareLoadingAdsDialog(context: Context) : Dialog(context, R.style.AppTheme) {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.dialog_prepair_loading_ads)
    }
}
