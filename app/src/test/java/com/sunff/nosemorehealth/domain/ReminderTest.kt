package com.sunff.nosemorehealth.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class ReminderTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun at(day: LocalDate, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(day, java.time.LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `peak hour wins`() {
        val base = LocalDate.of(2026, 12, 1)
        val samples = (0 until 6).map { i ->
            RiskSample(at(base.plusDays(i.toLong()), 23, 10), RiskCalc.URGE_WEIGHT)
        }
        val profile = RiskCalc.compute(samples, zone)

        assertEquals(6, profile.samples)
        assertEquals(Confidence.MEDIUM, profile.confidence)
        assertEquals(23, profile.windows.first().startHour)
    }

    @Test
    fun `relapse weighs more than urge`() {
        val base = LocalDate.of(2026, 12, 1)
        val samples = listOf(
            RiskSample(at(base, 15), RiskCalc.URGE_WEIGHT),
            RiskSample(at(base.plusDays(7), 15), RiskCalc.URGE_WEIGHT),
            RiskSample(at(base.plusDays(14), 23), RiskCalc.RELAPSE_WEIGHT)
        )
        val profile = RiskCalc.compute(samples, zone)

        // 1 + 1 < 3：两次"忍住了"不该压过一次真实破戒
        assertEquals(23, profile.windows.first().startHour)
    }

    @Test
    fun `concentrated weekday is pinned`() {
        val monday = LocalDate.of(2026, 12, 7) // 周一
        val samples = (0 until 5).map { RiskSample(at(monday.plusWeeks(it.toLong()), 15), 1) } +
            RiskSample(at(monday.plusDays(1), 15), 1)

        val profile = RiskCalc.compute(samples, zone)

        assertEquals(15, profile.windows.first().startHour)
        assertEquals(0, profile.windows.first().weekday)
        assertEquals("周一", profile.windows.first().weekdayLabel)
    }

    @Test
    fun `spread across weekdays is not pinned`() {
        val base = LocalDate.of(2026, 12, 7)
        val samples = (0 until 6).map { RiskSample(at(base.plusDays(it.toLong()), 15), 1) }

        val profile = RiskCalc.compute(samples, zone)

        assertNull(profile.windows.first().weekday)
        assertEquals("每天", profile.windows.first().weekdayLabel)
    }

    @Test
    fun `fewer than five samples stays low confidence`() {
        val base = LocalDate.of(2026, 12, 1)
        val samples = (0 until 4).map { RiskSample(at(base.plusDays(it.toLong()), 22), 1) }

        val profile = RiskCalc.compute(samples, zone)

        assertEquals(Confidence.LOW, profile.confidence)
        // 时段照样算出来，只是排程时不会用它
        assertTrue(profile.windows.isNotEmpty())
    }

    @Test
    fun `fallback plan covers seven days twice a day`() {
        val now = at(LocalDate.of(2026, 12, 9), 10)
        val slots = ReminderPlanner.plan(
            now = now,
            zone = zone,
            fallbackMinutes = listOf(12 * 60 + 50, 22 * 60 + 40),
            windows = emptyList()
        )

        assertEquals(14, slots.size)
        val first = slots.first()
        assertEquals(12 * 60 + 50, minutesOf(first.atMillis))
        assertEquals(22 * 60 + 40, minutesOf(slots[1].atMillis))
    }

    @Test
    fun `window is planned thirty minutes before it starts`() {
        val now = at(LocalDate.of(2026, 12, 9), 8)
        val slots = ReminderPlanner.plan(
            now = now,
            zone = zone,
            fallbackMinutes = emptyList(),
            windows = listOf(RiskWindow(startHour = 23, weekday = null, score = 12))
        )

        assertEquals(7, slots.size)
        assertEquals(22 * 60 + 30, minutesOf(slots.first().atMillis))
        assertEquals("每天 23:00–00:00", slots.first().windowLabel)
    }

    @Test
    fun `past slot for today is skipped`() {
        val now = at(LocalDate.of(2026, 12, 9), 23, 30)
        val slots = ReminderPlanner.plan(
            now = now,
            zone = zone,
            fallbackMinutes = emptyList(),
            windows = listOf(RiskWindow(startHour = 23, weekday = null, score = 12))
        )

        // 今天的 22:30 已经过去，只剩后面 6 天
        assertEquals(6, slots.size)
        assertTrue(slots.all { it.atMillis > now })
    }

    @Test
    fun `weekday window only lands on that weekday`() {
        val now = at(LocalDate.of(2026, 12, 9), 6) // 周三
        val slots = ReminderPlanner.plan(
            now = now,
            zone = zone,
            fallbackMinutes = emptyList(),
            windows = listOf(RiskWindow(startHour = 15, weekday = 0, score = 9))
        )

        assertNotNull(slots.firstOrNull())
        assertTrue(
            slots.all {
                java.time.Instant.ofEpochMilli(it.atMillis).atZone(zone).dayOfWeek.value == 1
            }
        )
    }

    private fun minutesOf(millis: Long): Int {
        val time = java.time.Instant.ofEpochMilli(millis).atZone(zone).toLocalTime()
        return time.hour * 60 + time.minute
    }
}
