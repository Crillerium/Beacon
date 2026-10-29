package com.example.beacon.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.beaconSettings by preferencesDataStore(name = "beacon_settings")

class SettingsRepository(private val context: Context) {
    private val showCoordinatesKey = booleanPreferencesKey("show_coordinates")

    val showCoordinates: Flow<Boolean> = context.beaconSettings.data
        .map { it[showCoordinatesKey] ?: true }

    suspend fun setShowCoordinates(enabled: Boolean) {
        context.beaconSettings.edit { it[showCoordinatesKey] = enabled }
    }
}
