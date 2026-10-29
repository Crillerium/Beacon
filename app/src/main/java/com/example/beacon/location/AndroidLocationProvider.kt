package com.example.beacon.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.beacon.domain.model.LocationSnapshot
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

sealed interface LocationStatus {
    data object PermissionDenied : LocationStatus
    data object Searching : LocationStatus
    data class Ready(val snapshot: LocationSnapshot) : LocationStatus
    data class LowAccuracy(val snapshot: LocationSnapshot) : LocationStatus
    data object NoFix : LocationStatus
}

class AndroidLocationProvider(private val context: Context) {
    fun observe(): Flow<LocationStatus> = callbackFlow {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        if (!fineGranted && !coarseGranted) {
            trySend(LocationStatus.PermissionDenied)
            awaitClose { }
            return@callbackFlow
        }

        val manager = context.getSystemService(LocationManager::class.java)
        if (manager == null) {
            trySend(LocationStatus.NoFix)
            awaitClose { }
            return@callbackFlow
        }

        var lastSentLocation: Location? = null
        fun publish(location: Location) {
            lastSentLocation = location
            val snapshot = LocationSnapshot(
                latitude = location.latitude,
                longitude = location.longitude,
                accuracyMeters = location.accuracy.takeIf { location.hasAccuracy() && it > 0f },
                usedCoarseLocation = !fineGranted,
            )
            trySend(
                if (location.accuracy in 0f..50f) {
                    LocationStatus.Ready(snapshot)
                } else {
                    LocationStatus.LowAccuracy(snapshot)
                },
            )
        }

        val listener = LocationListener { location -> publish(location) }
        trySend(LocationStatus.Searching)

        runCatching {
            manager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?.takeIf { System.currentTimeMillis() - it.time < LAST_KNOWN_MAX_AGE_MILLIS }
                ?.let(::publish)
            manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?.takeIf { System.currentTimeMillis() - it.time < LAST_KNOWN_MAX_AGE_MILLIS }
                ?.let(::publish)
        }

        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { provider -> runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false) }
            .forEach { provider ->
                runCatching {
                    manager.requestLocationUpdates(
                        provider,
                        1_000L,
                        0f,
                        listener,
                        Looper.getMainLooper(),
                    )
                }
            }

        launch {
            delay(NO_FIX_TIMEOUT_MILLIS)
            if (lastSentLocation == null) {
                trySend(LocationStatus.NoFix)
            }
        }

        awaitClose {
            runCatching { manager.removeUpdates(listener) }
        }
    }

    companion object {
        private const val LAST_KNOWN_MAX_AGE_MILLIS = 2 * 60_000L
        private const val NO_FIX_TIMEOUT_MILLIS = 12_000L
    }
}
