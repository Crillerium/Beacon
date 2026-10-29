package com.example.beacon.domain

import java.util.Locale

object MapLocationUri {
    fun forCoordinates(latitude: Double, longitude: Double): String {
        require(latitude.isFinite() && latitude in -90.0..90.0) {
            "纬度超出有效范围"
        }
        require(longitude.isFinite() && longitude in -180.0..180.0) {
            "经度超出有效范围"
        }
        return String.format(
            Locale.US,
            "geo:%.6f,%.6f?z=18",
            latitude,
            longitude,
        )
    }
}
