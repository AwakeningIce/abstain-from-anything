package com.sunff.nosemorehealth.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class DayCutTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val day = LocalDate.of(2026, 12, 9)

    private fun millisAt(time: LocalTime): Long =
        day.atTime(time).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `凌晨四点前算前一天`() {
        assertEquals("2026-12-08", DayCut.dateKeyOf(millisAt(LocalTime.of(3, 59)), zone))
        assertEquals("2026-12-08", DayCut.dateKeyOf(millisAt(LocalTime.MIDNIGHT), zone))
    }

    @Test
    fun `四点整算新的一天`() {
        assertEquals("2026-12-09", DayCut.dateKeyOf(millisAt(LocalTime.of(4, 0)), zone))
    }

    @Test
    fun `白天和深夜都落在同一天`() {
        assertEquals("2026-12-09", DayCut.dateKeyOf(millisAt(LocalTime.of(12, 30)), zone))
        assertEquals("2026-12-09", DayCut.dateKeyOf(millisAt(LocalTime.of(23, 30)), zone))
    }

    @Test
    fun `日期键与天数序号互相对得上`() {
        val millis = millisAt(LocalTime.of(22, 0))
        val key = DayCut.dateKeyOf(millis, zone)
        assertEquals(DayCut.localDateOf(DayCut.dayIndexOf(millis, zone)).toString(), key)
    }

    /**
     * 这一条是日结唯一约束的前提：同一个晚上连着记两次（01:00 和 03:00），
     * 必须落在同一个日期键上，否则「一天最多一条」会被切日切成两条。
     */
    @Test
    fun `同一个夜晚跨过零点仍是同一天`() {
        val beforeMidnight = millisAt(LocalTime.of(23, 40))
        val afterMidnight = millisAt(LocalTime.of(1, 20)).let { it }
        val nextDayEarly = day.plusDays(1).atTime(1, 20).atZone(zone).toInstant().toEpochMilli()
        assertEquals(DayCut.dateKeyOf(beforeMidnight, zone), DayCut.dateKeyOf(nextDayEarly, zone))
        // 顺手确认 afterMidnight 本身没被写错（同一天 01:20 属于前一天的账）
        assertEquals("2026-12-08", DayCut.dateKeyOf(afterMidnight, zone))
    }
}
