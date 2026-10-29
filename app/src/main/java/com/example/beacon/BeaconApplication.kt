package com.example.beacon

import android.app.Application
import kotlinx.coroutines.launch

class BeaconApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.applicationScope.launch {
            runCatching { container.beaconRepository.cleanupStartup() }
        }
    }
}
