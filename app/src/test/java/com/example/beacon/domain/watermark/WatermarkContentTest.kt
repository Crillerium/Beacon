package com.example.beacon.domain.watermark

import com.example.beacon.domain.model.CaptureMetadata
import com.example.beacon.domain.model.LocationSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZonedDateTime

class WatermarkContentTest {
    private val metadata = CaptureMetadata(
        capturedAtEpochMillis = ZonedDateTime
            .of(2026, 10, 27, 18, 42, 0, 0, java.time.ZoneId.of("Asia/Shanghai"))
            .toInstant()
            .toEpochMilli(),
        location = LocationSnapshot(31.1887, 121.4370, 8f, false),
        address = "上海市徐汇区宜山路附近",
        timeZoneId = "Asia/Shanghai",
    )

    @Test
    fun content_contains_name_capture_time_and_location() {
        val content = WatermarkContent.create(
            itemName = "自行车",
            metadata = metadata,
            placeNote = "东门自行车棚 · 3 号车架",
        )

        assertEquals("自行车", content.itemName)
        assertEquals("2026 年 10 月 27 日  18:42", content.dateTime)
        assertEquals("东门自行车棚 · 3 号车架", content.placeNote)
        assertEquals("上海市徐汇区宜山路附近", content.address)
        assertEquals("31.188700, 121.437000", content.coordinate)
    }

    @Test
    fun coordinates_can_be_hidden_without_hiding_address() {
        val content = WatermarkContent.create(
            itemName = "耳机",
            metadata = metadata,
            placeNote = null,
            showCoordinates = false,
        )

        assertNull(content.coordinate)
        assertEquals("上海市徐汇区宜山路附近", content.address)
    }

    @Test
    fun blank_name_uses_custom_category_fallback() {
        val content = WatermarkContent.create(
            itemName = "  ",
            metadata = metadata.copy(location = null, address = null),
            placeNote = null,
        )

        assertEquals("自定义", content.itemName)
        assertNull(content.coordinate)
        assertNull(content.placeNote)
        assertNull(content.address)
    }
}
