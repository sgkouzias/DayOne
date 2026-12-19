package com.dayone.app

import android.app.Application
import com.dayone.app.di.AppContainer

/**
 * Application entry point initializing the manual dependency injection [AppContainer].
 */
class DayOneApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
