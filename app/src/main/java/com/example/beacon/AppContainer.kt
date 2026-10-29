package com.example.beacon

import android.content.Context
import com.example.beacon.data.BeaconRepository
import com.example.beacon.data.SettingsRepository
import com.example.beacon.data.local.BeaconDatabase
import com.example.beacon.location.AndroidAddressProvider
import com.example.beacon.location.AndroidLocationProvider
import com.example.beacon.photo.PhotoFileStore
import com.example.beacon.photo.WatermarkRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AppContainer(context: Context) {
    private val applicationContext = context.applicationContext
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val database = BeaconDatabase.get(applicationContext)
    val photoFileStore = PhotoFileStore(applicationContext)
    val settingsRepository = SettingsRepository(applicationContext)
    val addressProvider = AndroidAddressProvider(applicationContext)
    val locationProvider = AndroidLocationProvider(applicationContext)
    val watermarkRenderer = WatermarkRenderer()
    val beaconRepository = BeaconRepository(
        itemDao = database.itemDao(),
        photoFileStore = photoFileStore,
        applicationScope = applicationScope,
    )
}
