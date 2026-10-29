package com.example.beacon.location

import android.content.Context
import android.location.Geocoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Locale

interface AddressProvider {
    suspend fun resolve(latitude: Double, longitude: Double): String?
}

class AndroidAddressProvider(private val context: Context) : AddressProvider {
    @Suppress("DEPRECATION")
    override suspend fun resolve(latitude: Double, longitude: Double): String? =
        withContext(Dispatchers.IO) {
            if (!Geocoder.isPresent()) return@withContext null
            runCatching {
                val geocoder = Geocoder(context, Locale.SIMPLIFIED_CHINESE)
                val address = geocoder.getFromLocation(latitude, longitude, 1)
                    ?.firstOrNull()
                    ?: return@withContext null
                address.getAddressLine(0)?.trim()?.takeIf { it.isNotEmpty() }
                    ?: listOfNotNull(
                        address.adminArea,
                        address.locality,
                        address.subLocality,
                        address.thoroughfare,
                        address.subThoroughfare,
                    ).distinct().joinToString("").takeIf { it.isNotEmpty() }
            }.getOrElse { error ->
                if (error is IOException) null else null
            }
        }
}
