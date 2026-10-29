package com.example.beacon.domain

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

object RelativeTimeFormatter {
    private val locale = Locale.SIMPLIFIED_CHINESE
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", locale)
    private val monthDayTimeFormatter = DateTimeFormatter.ofPattern("M 月 d 日 HH:mm", locale)
    private val yearMonthDayTimeFormatter = DateTimeFormatter.ofPattern("yyyy 年 M 月 d 日 HH:mm", locale)

    fun relative(
        timestampMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val elapsed = max(0L, nowMillis - timestampMillis)
        if (elapsed < 60_000L) return "刚刚"
        if (elapsed < 3_600_000L) return "${elapsed / 60_000L} 分钟前"
        if (elapsed < 86_400_000L) return "${elapsed / 3_600_000L} 小时前"
        if (elapsed < 604_800_000L) return "${elapsed / 86_400_000L} 天前"
        return absolute(timestampMillis, nowMillis, zoneId)
    }

    fun absolute(
        timestampMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val target = Instant.ofEpochMilli(timestampMillis).atZone(zoneId)
        val now = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        return when {
            target.toLocalDate() == now.toLocalDate() -> "今天 ${target.format(timeFormatter)}"
            target.toLocalDate() == now.toLocalDate().minusDays(1) ->
                "昨天 ${target.format(timeFormatter)}"
            target.year == now.year -> target.format(monthDayTimeFormatter)
            else -> target.format(yearMonthDayTimeFormatter)
        }
    }

    fun staleLabel(
        timestampMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
    ): String? {
        val days = max(0L, nowMillis - timestampMillis) / 86_400_000L
        return if (days >= 7L) "${days} 天未更新" else null
    }
}
