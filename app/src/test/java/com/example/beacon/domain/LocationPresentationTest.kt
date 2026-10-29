package com.example.beacon.domain

import com.example.beacon.domain.model.Category
import com.example.beacon.domain.model.Item
import com.example.beacon.domain.model.LocationSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocationPresentationTest {
    @Test
    fun manual_note_has_priority_and_address_is_secondary() {
        val result = LocationPresentation.forItem(
            item(
                placeNote = "东门自行车棚",
                address = "上海市徐汇区宜山路",
                latitude = 31.1887,
                longitude = 121.4370,
            ),
        )

        assertEquals("东门自行车棚", result.primary)
        assertEquals("上海市徐汇区宜山路", result.secondary)
    }

    @Test
    fun address_has_priority_over_coordinates() {
        val result = LocationPresentation.forSnapshot(
            placeNote = null,
            address = "上海市徐汇区宜山路",
            location = LocationSnapshot(31.1887, 121.4370, 8f, false),
        )

        assertEquals("上海市徐汇区宜山路", result.primary)
        assertNull(result.secondary)
    }

    @Test
    fun missing_location_uses_fallback_text() {
        val result = LocationPresentation.forSnapshot(
            placeNote = " ",
            address = "",
            location = null,
        )

        assertEquals("未记录地点", result.primary)
        assertNull(result.coordinates)
    }

    @Test
    fun coarse_location_is_limited_to_three_decimal_places() {
        val result = LocationPresentation.forSnapshot(
            placeNote = null,
            address = null,
            location = LocationSnapshot(31.1887123, 121.4370987, 1_500f, true),
        )

        assertEquals("31.189, 121.437", result.coordinates)
        assertEquals("精度约 1500 米", LocationPresentation.accuracyLabel(1_500f))
    }

    private fun item(
        placeNote: String?,
        address: String?,
        latitude: Double?,
        longitude: Double?,
    ) = Item(
        id = "item",
        name = "自行车",
        category = Category.BICYCLE,
        iconKey = Category.BICYCLE.iconKey,
        photoFileName = "photo.jpg",
        capturedAtEpochMillis = 0L,
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = 8f,
        address = address,
        placeNote = placeNote,
        createdAtEpochMillis = 0L,
        updatedAtEpochMillis = 0L,
    )
}
