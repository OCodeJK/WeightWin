package com.weightwin.tv

import android.app.Application

class WeightWinApp : Application() {

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        lateinit var instance: WeightWinApp
            private set
    }
}
