package com.sunff.nosemorehealth.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 一条待排的精确闹钟。slotId 在 7 天窗口内唯一，用于匹配/取消 PendingIntent。 */
data class AlarmSlot(
    val atMillis: Long,
    val slotId: Int,
    val windowLabel: String
)

/**
 * 把「高危时段」翻译成具体闹钟。
 *
 * 规则：高危时段是「某个小时」，预警放在它开始**前 30 分钟**。
 * 原因很实在——等到了那个小时再提醒，人可能已经在床上了。
 *
 * 数据不足（置信度低）时退回到你在设置页手填的两个时间点，
 * 因为前两周样本量在数学上不可能算出时段。
 */
object ReminderPlanner {
    const val LEAD_MINUTES = 30L
    const val DAYS_AHEAD = 7

    fun plan(
        now: Long,
        zone: ZoneId,
        fallbackMinutes: List<Int>,
        windows: List<RiskWindow>,
        days: Int = DAYS_AHEAD
    ): List<AlarmSlot> {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val slots = mutableListOf<AlarmSlot>()

        if (windows.isNotEmpty()) {
            for (offset in 0 until days) {
                val date = today.plusDays(offset.toLong())
                windows.forEachIndexed { index, window ->
                    val target = date.atTime(window.startHour, 0).minusMinutes(LEAD_MINUTES)
                    val matchesWeekday = window.weekday == null ||
                        target.dayOfWeek.value - 1 == window.weekday
                    val at = target.atZone(zone).toInstant().toEpochMilli()
                    if (matchesWeekday && at > now) {
                        slots += AlarmSlot(
                            atMillis = at,
                            slotId = offset * 10 + index,
                            windowLabel = "${window.weekdayLabel} ${window.hourLabel}"
                        )
                    }
                }
            }
        } else {
            for (offset in 0 until days) {
                val date = today.plusDays(offset.toLong())
                fallbackMinutes.distinct().forEachIndexed { index, minuteOfDay ->
                    val target = date.atStartOfDay().plusMinutes(minuteOfDay.toLong())
                    val at = target.atZone(zone).toInstant().toEpochMilli()
                    if (at > now) {
                        slots += AlarmSlot(
                            atMillis = at,
                            slotId = offset * 10 + index,
                            windowLabel = "%02d:%02d".format(minuteOfDay / 60, minuteOfDay % 60)
                        )
                    }
                }
            }
        }

        return slots.sortedBy { it.atMillis }
    }

    /** 设置页那两个时间点，用「距零点的分钟数」存，展示时再格式化。 */
    fun format(minuteOfDay: Int): String = "%02d:%02d".format(minuteOfDay / 60, minuteOfDay % 60)

    fun toMinuteOfDay(hour: Int, minute: Int): Int = hour * 60 + minute

    fun dateOf(atMillis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(atMillis).atZone(zone).toLocalDate()
}
