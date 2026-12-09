package com.sunff.nosemorehealth.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackCalcTest {

    private fun stats(
        relapses: List<Long>,
        firstOpenDay: Long,
        today: Long,
        journals: Set<Long> = emptySet(),
        journalEnabled: Boolean = false
    ) = TrackCalc.compute(
        relapseDayIndexes = relapses,
        firstOpenDay = firstOpenDay,
        journalDayIndexes = journals,
        today = today,
        journalEnabled = journalEnabled
    )

    @Test
    fun `没有任何破戒时 当前周期等于装机以来的天数`() {
        val s = stats(emptyList(), firstOpenDay = 1000, today = 1010)
        assertEquals(10, s.currentDays)
        assertEquals(10, s.longestDays)
        assertEquals(0, s.totalCount)
        assertEquals(0, s.last30Count)
        assertTrue(s.trusted)
    }

    @Test
    fun `破戒当天当前周期归零 但最长纪录不归零`() {
        // 第 1000 天装上，第 1010 天破戒，今天是 1010
        val s = stats(listOf(1010), firstOpenDay = 1000, today = 1010)
        assertEquals(0, s.currentDays)
        assertEquals(10, s.longestDays)
        assertEquals(1, s.totalCount)
    }

    @Test
    fun `最长纪录取各段之间的最大值`() {
        // 1000 装上 -> 1010 破戒(10天) -> 1040 破戒(30天) -> 今天 1045(5天)
        val s = stats(listOf(1010, 1040), firstOpenDay = 1000, today = 1045)
        assertEquals(5, s.currentDays)
        assertEquals(30, s.longestDays)
        assertEquals(2, s.totalCount)
    }

    @Test
    fun `近30天只统计窗口内的破戒`() {
        // 今天 1045，窗口 1016..1045；1010 在窗口外
        val s = stats(listOf(1010, 1040), firstOpenDay = 1000, today = 1045)
        assertEquals(1, s.last30Count)
    }

    @Test
    fun `破戒记录多的日子在热力图上是破戒态`() {
        val s = stats(listOf(1044), firstOpenDay = 1000, today = 1045)
        val cells = s.cells.associateBy { it.dayIndex }
        assertEquals(DayState.RELAPSE, cells[1044]?.state)
        assertEquals(DayState.CLEAN, cells[1045]?.state)
        assertEquals(56, s.cells.size)
    }

    @Test
    fun `日志功能开启后 没记录的日子标为未确认 连续三天即不可信`() {
        // 关掉日志时：全绿
        val off = stats(listOf(1045), firstOpenDay = 1000, today = 1045, journalEnabled = false)
        assertTrue(off.trusted)

        // 开启日志后：最近三天都没写
        val on = stats(
            relapses = listOf(1045),
            firstOpenDay = 1040,
            today = 1045,
            journals = setOf(1040L, 1041L),
            journalEnabled = true
        )
        assertEquals(3, on.unconfirmedDays) // 1043 1044 1045
        assertFalse(on.trusted)
    }

    @Test
    fun `装机前的日子不参与统计`() {
        val s = stats(emptyList(), firstOpenDay = 1040, today = 1045)
        val cells = s.cells.associateBy { it.dayIndex }
        assertEquals(DayState.BLANK, cells[1030]?.state)
        assertEquals(5, s.currentDays)
    }
}
