package com.sunff.nosemorehealth.domain

import java.time.ZoneId

/**
 * 「可以改到哪一刻」的算术，只关心时刻，不关心界面。
 *
 * 边界只有两个输入：`lower`（窗口下沿，`DayCut.startMillisOf(amendableFrom)`）和
 * `upper`（上限，通常是"现在"）。可选的时刻是闭区间 `[lower, upper]`。
 *
 * 为什么按**日历日**切分、而不是按 04:00 切日：
 * 用户心里想的是"12 月 12 日凌晨 1 点"，那是表盘上的 12 日 01:00。切日只负责
 * 「这一条算哪一夜」（计数），不负责「几点几分」。把两者混在一起，01:00 会被
 * 归到 11 日，选「今天」时滚轮里根本没有 01 —— 这就是原来那个 bug。
 *
 * 这里全部用"当天 00:00 起的分钟偏移"表示，避免再出现"从 04:00 数起"的偏移量。
 */
object AmendWindow {

    /** 某一天能选的分钟偏移区间（0 = 00:00，1439 = 23:59）；和窗口没有交集时返回 null。 */
    fun minutesOf(
        calendarDay: Long,
        lower: Long,
        upper: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): IntRange? {
        val start = DayCut.calendarStartOf(calendarDay, zone)
        val end = DayCut.calendarStartOf(calendarDay + 1, zone) - 1
        val from = maxOf(start, lower)
        val to = minOf(end, upper)
        if (to < from) return null
        // 往上取整：下沿落在 04:00:30 时，04:00 那一分已经不可选了。
        val first = ((from - start + 59_999L) / 60_000L).toInt()
        val last = ((to - start) / 60_000L).toInt()
        if (last < first) return null
        return first.coerceIn(0, 24 * 60 - 1)..last.coerceIn(0, 24 * 60 - 1)
    }

    /** 分钟偏移 → 那一分整的时刻。 */
    fun instantOf(calendarDay: Long, minuteOfDay: Int, zone: ZoneId = ZoneId.systemDefault()): Long =
        DayCut.calendarStartOf(calendarDay, zone) + minuteOfDay * 60_000L

    /** 窗口覆盖到的日历日，新的在前。 */
    fun daysOf(lower: Long, upper: Long, zone: ZoneId = ZoneId.systemDefault()): List<Long> {
        if (upper < lower) return emptyList()
        val first = DayCut.calendarDayOf(lower, zone)
        val last = DayCut.calendarDayOf(upper, zone)
        return (first..last).reversed().toList()
    }
}
