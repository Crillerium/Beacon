package com.example.beacon.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MapLocationUriTest {
    @Test
    fun coordinates_use_standard_geo_uri_without_encoded_label() {
        assertEquals(
            "geo:31.188700,121.437000?z=18",
            MapLocationUri.forCoordinates(31.1887, 121.4370),
        )
    }

    @Test
    fun invalid_coordinates_are_rejected() {
        assertThrows(IllegalArgumentException::class.java) {
            MapLocationUri.forCoordinates(91.0, 121.4370)
        }
        assertThrows(IllegalArgumentException::class.java) {
            MapLocationUri.forCoordinates(31.1887, 181.0)
        }
    }
}
