package com.example.beacon.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class RelativeTimeFormatterTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val now = ZonedDateTime.of(2026, 10, 27, 18, 0, 0, 0, zone)
        .toInstant()
        .toEpochMilli()

    @Test
    fun relative_time_uses_expected_units() {
        assertEquals("刚刚", RelativeTimeFormatter.relative(now - 59_000L, now, zone))
        assertEquals("3 分钟前", RelativeTimeFormatter.relative(now - 180_000L, now, zone))
        assertEquals("2 小时前", RelativeTimeFormatter.relative(now - 7_200_000L, now, zone))
        assertEquals("2 天前", RelativeTimeFormatter.relative(now - 172_800_000L, now, zone))
    }

    @Test
    fun future_timestamp_does_not_show_a_negative_duration() {
        assertEquals("刚刚", RelativeTimeFormatter.relative(now + 60_000L, now, zone))
    }

    @Test
    fun absolute_time_handles_today_yesterday_and_previous_year() {
        assertEquals("今天 17:42", RelativeTimeFormatter.absolute(now - 1_080_000L, now, zone))
        assertEquals(
            "昨天 18:00",
            RelativeTimeFormatter.absolute(now - 86_400_000L, now, zone),
        )
        val lastYear = ZonedDateTime.of(2025, 12, 31, 8, 5, 0, 0, zone)
            .toInstant()
            .toEpochMilli()
        assertEquals(
            "2025 年 12 月 31 日 08:05",
            RelativeTimeFormatter.absolute(lastYear, now, zone),
        )
    }

    @Test
    fun stale_label_starts_after_a_full_week() {
        assertNull(RelativeTimeFormatter.staleLabel(now - 6 * 86_400_000L, now))
        assertEquals("7 天未更新", RelativeTimeFormatter.staleLabel(now - 7 * 86_400_000L, now))
    }
}
