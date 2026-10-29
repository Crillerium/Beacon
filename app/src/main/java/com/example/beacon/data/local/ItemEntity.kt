package com.example.beacon.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.beacon.domain.model.Category
import com.example.beacon.domain.model.Item

@Entity(tableName = "items")
data class ItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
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
    val usedCoarseLocation: Boolean,
) {
    fun toDomain(): Item = Item(
        id = id,
        name = name,
        category = Category.fromStorage(category),
        iconKey = iconKey,
        photoFileName = photoFileName,
        capturedAtEpochMillis = capturedAtEpochMillis,
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = accuracyMeters,
        address = address,
        placeNote = placeNote,
        createdAtEpochMillis = createdAtEpochMillis,
        updatedAtEpochMillis = updatedAtEpochMillis,
        usedCoarseLocation = usedCoarseLocation,
    )
}
