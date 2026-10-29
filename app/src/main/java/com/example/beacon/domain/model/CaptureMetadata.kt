package com.example.beacon.domain.model

data class LocationSnapshot(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float?,
    val usedCoarseLocation: Boolean,
)

data class CaptureMetadata(
    val capturedAtEpochMillis: Long,
    val location: LocationSnapshot?,
    val address: String?,
    val timeZoneId: String,
)
