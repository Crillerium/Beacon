package com.example.beacon.domain

import com.example.beacon.domain.model.Item
import com.example.beacon.domain.model.LocationSnapshot
import java.util.Locale
import kotlin.math.abs

data class DisplayLocation(
    val primary: String,
    val secondary: String?,
    val coordinates: String?,
)

object LocationPresentation {
    fun forItem(item: Item): DisplayLocation = build(
        placeNote = item.placeNote,
        address = item.address,
        latitude = item.latitude,
        longitude = item.longitude,
        accuracyMeters = item.accuracyMeters,
        usedCoarseLocation = item.usedCoarseLocation,
    )

    fun forSnapshot(
        placeNote: String?,
        address: String?,
        location: LocationSnapshot?,
    ): DisplayLocation = build(
        placeNote = placeNote,
        address = address,
        latitude = location?.latitude,
        longitude = location?.longitude,
        accuracyMeters = location?.accuracyMeters,
        usedCoarseLocation = location?.usedCoarseLocation ?: false,
    )

    fun coordinates(
        latitude: Double,
        longitude: Double,
        accuracyMeters: Float?,
        usedCoarseLocation: Boolean,
    ): String {
        val accuracy = accuracyMeters ?: Float.MAX_VALUE
        val digits = when {
            usedCoarseLocation -> 3
            accuracy > 1_000f -> 2
            accuracy > 100f -> 3
            accuracy > 20f -> 4
            else -> 6
        }
        return String.format(
            Locale.US,
            "%.${digits}f, %.${digits}f",
            latitude,
            longitude,
        )
    }

    fun accuracyLabel(accuracyMeters: Float?): String? {
        if (accuracyMeters == null || accuracyMeters <= 0f) return null
        return "精度约 ${accuracyMeters.toInt()} 米"
    }

    private fun build(
        placeNote: String?,
        address: String?,
        latitude: Double?,
        longitude: Double?,
        accuracyMeters: Float?,
        usedCoarseLocation: Boolean,
    ): DisplayLocation {
        val note = placeNote?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedAddress = address?.trim()?.takeIf { it.isNotEmpty() }
        val coordinateText = if (latitude != null && longitude != null) {
            coordinates(latitude, longitude, accuracyMeters, usedCoarseLocation)
        } else {
            null
        }
        val primary = note ?: resolvedAddress ?: coordinateText ?: "未记录地点"
        val secondary = when {
            note != null && resolvedAddress != null -> resolvedAddress
            note != null && coordinateText != null -> coordinateText
            else -> null
        }
        return DisplayLocation(
            primary = primary,
            secondary = secondary,
            coordinates = coordinateText,
        )
    }
}
