package com.uaybalam.worldhop.platform

import android.app.Application
import android.content.res.Configuration
import com.pico.spatial.ui.foundation.dsl.launch
import com.uaybalam.worldhop.log.GhLog

class GlobeHopApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        if (getProcessName().endsWith(RestartActivity.PROCESS_SUFFIX)) return
        GhLog.evt("app_started")
        container = AppContainer(this)
        container.debugHooks.install(container)
        container.start()
        launch(::mainApp)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (this::container.isInitialized) container.restart.onConfigurationChanged(newConfig)
    }
}
