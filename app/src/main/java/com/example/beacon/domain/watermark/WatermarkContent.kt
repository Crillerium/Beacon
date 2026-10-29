package com.example.beacon.domain.watermark

import com.example.beacon.domain.LocationPresentation
import com.example.beacon.domain.model.CaptureMetadata
import com.example.beacon.domain.model.Category
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class WatermarkContent(
    val itemName: String,
    val dateTime: String,
    val placeNote: String?,
    val address: String?,
    val coordinate: String?,
) {
    companion object {
        fun create(
            itemName: String,
            metadata: CaptureMetadata,
            placeNote: String?,
            showCoordinates: Boolean = true,
        ): WatermarkContent {
            val zone = runCatching { ZoneId.of(metadata.timeZoneId) }
                .getOrDefault(ZoneId.systemDefault())
            val dateTime = DateTimeFormatter
                .ofPattern("yyyy 年 M 月 d 日  HH:mm", Locale.SIMPLIFIED_CHINESE)
                .format(Instant.ofEpochMilli(metadata.capturedAtEpochMillis).atZone(zone))
            val location = metadata.location
            val coordinate = if (showCoordinates && location != null) {
                LocationPresentation.coordinates(
                    location.latitude,
                    location.longitude,
                    location.accuracyMeters,
                    location.usedCoarseLocation,
                )
            } else {
                null
            }
            return WatermarkContent(
                itemName = itemName.trim().ifBlank { Category.CUSTOM.displayName },
                dateTime = dateTime,
                placeNote = placeNote?.trim()?.takeIf { it.isNotEmpty() },
                address = metadata.address?.trim()?.takeIf { it.isNotEmpty() },
                coordinate = coordinate,
            )
        }
    }
}
