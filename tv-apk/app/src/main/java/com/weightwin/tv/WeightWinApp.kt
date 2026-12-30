package com.weightwin.tv

import android.app.Application
import com.serenegiant.utils.UVCUtils

class WeightWinApp : Application() {

    override fun onCreate() {
        super.onCreate()
        instance = this
        UVCUtils.init(this)
    }

    companion object {
        lateinit var instance: WeightWinApp
            private set
    }
}
