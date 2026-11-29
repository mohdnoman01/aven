package com.aven.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class AvenApplication : Application() {
    override fun onCreate() {
        super.onCreate()
    }
}
