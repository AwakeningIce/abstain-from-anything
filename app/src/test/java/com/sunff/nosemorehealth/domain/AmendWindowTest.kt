package com.sunff.nosemorehealth.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * 「能改到哪一刻」的算术。
 *
 * 这里钉住的是一个真实 bug：按 04:00 切日给日期行编号时，「12 月 12 日 01:00」被算成
 * 11 日那一夜，选「今天」滚轮里只有 04–14 点，01 根本滚不到 —— 用户没法选。
 * 现在表盘时刻按日历日给，切日只在计数时生效。
 */
class AmendWindowTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun day(y: Int, m: Int, d: Int): Long = LocalDate.of(y, m, d).toEpochDay()

    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int): Long =
        LocalDate.of(y, m, d).atTime(h, min).atZone(zone).toInstant().toEpochMilli()

    /** 12 日 01:00 必须能选，且算进 11 日那一夜。 */
    @Test
    fun `凌晨一点属于前一夜晚，但表盘上还是当天`() {
        val lower = at(2026, 12, 10, 4, 0)
        val upper = at(2026, 12, 12, 14, 22)
        val bounds = AmendWindow.minutesOf(day(2026, 12, 12), lower, upper, zone)!!

        assertTrue("01:00 必须在可选区间里，实际是 $bounds", 60 in bounds)

        val picked = AmendWindow.instantOf(day(2026, 12, 12), 60, zone)
        // 表盘上还是 12 日……
        assertEquals(day(2026, 12, 12), DayCut.calendarDayOf(picked, zone))
        // ……但计数归 11 日那一夜。
        assertEquals(day(2026, 12, 11), DayCut.dayIndexOf(picked, zone))
    }

    /** 今天只到「现在」，未来的分钟不能选。 */
    @Test
    fun `今天止于现在这一分`() {
        val now = at(2026, 12, 12, 14, 22)
        val bounds =
            AmendWindow.minutesOf(day(2026, 12, 12), at(2026, 12, 10, 4, 0), now, zone)!!
        assertEquals(0, bounds.first)
        assertEquals(14 * 60 + 22, bounds.last)
    }

    /** 窗口下沿那天：04:00 之前的分钟不可选（那时还没有这条窗口）。 */
    @Test
    fun `下沿那天从四点起`() {
        val bounds = AmendWindow.minutesOf(
            day(2026, 12, 10),
            at(2026, 12, 10, 4, 0),
            at(2026, 12, 12, 14, 22),
            zone
        )!!
        assertEquals(4 * 60, bounds.first)
        assertEquals(24 * 60 - 1, bounds.last)
    }

    /** 下沿落在 04:00:30，那一分钟也算过了，从 04:01 起。 */
    @Test
    fun `下沿不整分时往上取整`() {
        val bounds = AmendWindow.minutesOf(
            day(2026, 12, 10),
            at(2026, 12, 10, 4, 0) + 30_000L,
            at(2026, 12, 12, 14, 22),
            zone
        )!!
        assertEquals(4 * 60 + 1, bounds.first)
    }

    @Test
    fun `窗口之外的日期没得选`() {
        assertNull(
            AmendWindow.minutesOf(
                day(2026, 12, 9),
                at(2026, 12, 10, 4, 0),
                at(2026, 12, 12, 14, 22),
                zone
            )
        )
    }

    @Test
    fun `下午打开是三个日历日`() {
        val days = AmendWindow.daysOf(at(2026, 12, 10, 4, 0), at(2026, 12, 12, 14, 22), zone)
        assertEquals(listOf(day(2026, 12, 12), day(2026, 12, 11), day(2026, 12, 10)), days)
    }

    /**
     * 凌晨一点打开：切日的「今天」还是 12 日，表盘上的今天已经是 13 日了。
     * 于是窗口里会出现四个日历日 —— 这是对的，不是多给了一天：
     * 10 日 04:00 到 13 日 01:30 确实横跨了四个日期。
     */
    @Test
    fun `凌晨打开会多出今天这一截`() {
        val days = AmendWindow.daysOf(at(2026, 12, 10, 4, 0), at(2026, 12, 13, 1, 30), zone)
        assertEquals(
            listOf(day(2026, 12, 13), day(2026, 12, 12), day(2026, 12, 11), day(2026, 12, 10)),
            days
        )
        val today =
            AmendWindow.minutesOf(days.first(), at(2026, 12, 10, 4, 0), at(2026, 12, 13, 1, 30), zone)!!
        // 13 日只有 00:00–01:30 这一截可选。
        assertEquals(0, today.first)
        assertEquals(90, today.last)
    }

    /** 分钟偏移就是当天的钟点，不再有「从 04:00 数起」的绕圈。 */
    @Test
    fun `分钟偏移对着钟点`() {
        assertEquals(
            at(2026, 12, 12, 23, 59),
            AmendWindow.instantOf(day(2026, 12, 12), 23 * 60 + 59, zone)
        )
        assertEquals(at(2026, 12, 12, 0, 0), AmendWindow.instantOf(day(2026, 12, 12), 0, zone))
    }
}
