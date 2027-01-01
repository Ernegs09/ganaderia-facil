package com.ganaderiafacil.app

import android.app.Application
import com.ganaderiafacil.app.di.AppContainer

class GanaderiaApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.syncScheduler.schedulePeriodicSync()
    }
}
