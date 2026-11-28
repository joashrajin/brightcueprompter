package com.brightcue.teleprompter

import android.app.Application

class BrightCueApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
