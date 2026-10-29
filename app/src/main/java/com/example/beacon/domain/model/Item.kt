package com.example.beacon.domain.model

data class Item(
    val id: String,
    val name: String,
    val category: Category,
    val iconKey: String,
    val photoFileName: String,
    val capturedAtEpochMillis: Long,
    val latitude: Double?,
    val longitude: Double?,
    val accuracyMeters: Float?,
    val address: String?,
    val placeNote: String?,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val usedCoarseLocation: Boolean = false,
) {
    val hasPhoto: Boolean
        get() = photoFileName.isNotBlank()

    val hasCoordinates: Boolean
        get() = latitude != null && longitude != null
}
