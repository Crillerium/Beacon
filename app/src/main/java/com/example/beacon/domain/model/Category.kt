package com.example.beacon.domain.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.ui.graphics.vector.ImageVector

enum class Category(
    val displayName: String,
    val iconKey: String,
) {
    BICYCLE("自行车", "bicycle"),
    CAR("汽车", "car"),
    HEADPHONES("耳机", "headphones"),
    LUGGAGE("行李", "luggage"),
    KEYS("钥匙", "keys"),
    CUSTOM("自定义", "custom");

    val icon: ImageVector
        get() = when (this) {
            BICYCLE -> Icons.Rounded.DirectionsBike
            CAR -> Icons.Rounded.DirectionsCar
            HEADPHONES -> Icons.Rounded.Headphones
            LUGGAGE -> Icons.Rounded.Luggage
            KEYS -> Icons.Rounded.Key
            CUSTOM -> Icons.Rounded.Category
        }

    companion object {
        fun fromStorage(value: String): Category =
            entries.firstOrNull { it.name == value } ?: CUSTOM
    }
}
