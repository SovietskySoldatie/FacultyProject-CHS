package com.smartalarm

import android.app.Application
import com.smartalarm.di.AppContainer

class SmartAlarmApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
