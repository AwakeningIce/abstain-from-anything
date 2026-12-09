package com.sunff.nosemorehealth.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 切日规则：凌晨 04:00 之前算前一天。
 * 目的是把"熬夜到 1 点"划进同一个夜晚，而不是割裂成两天。
 */
object DayCut {
    const val CUT_HOUR = 4

    fun dayIndexOf(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(epochMillis)
            .atZone(zone)
            .minusHours(CUT_HOUR.toLong())
            .toLocalDate()
            .toEpochDay()

    fun todayIndex(zone: ZoneId = ZoneId.systemDefault()): Long =
        dayIndexOf(System.currentTimeMillis(), zone)

    fun startMillisOf(dayIndex: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        LocalDate.ofEpochDay(dayIndex).atTime(CUT_HOUR, 0).atZone(zone).toInstant().toEpochMilli()

    fun localDateOf(dayIndex: Long): LocalDate = LocalDate.ofEpochDay(dayIndex)
}
