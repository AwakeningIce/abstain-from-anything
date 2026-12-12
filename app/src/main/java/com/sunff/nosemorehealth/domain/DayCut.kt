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

    /**
     * 破戒记录的发生时间可以往回改几天（含今天）。
     *
     * 定 3 天是个折中：刚记完发现日期不对、昨晚记成今天，都在窗口里；
     * 再往前就是"擦掉历史"了 —— 那不是修正，是改成绩。
     */
    const val EDIT_WINDOW_DAYS = 3

    /**
     * 一条记录最早能改到哪一天：窗口下沿，但不会早于「装上那天」。
     *
     * UI 拿它决定哪些条目可点、日期可选哪几天；`Repo` 拿它做同一条裁剪 ——
     * 两边必须是同一份算术，否则会出现"界面上能选、存下去被拒"。
     */
    fun amendableFromDay(today: Long, firstOpenAt: Long): Long =
        maxOf(today - (EDIT_WINDOW_DAYS - 1), dayIndexOf(firstOpenAt))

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

    /**
     * 某一刻**表盘上的**日期（日历日序号，00:00 起算），不走 04:00 切日。
     *
     * 和 [dayIndexOf] 的分工：切日决定「算哪一夜」（计数、热力图、天数），
     * 日历日决定「几点几分是几点」—— 界面上给人看的时刻必须用后者。
     * 凌晨 01:00 说成"11 日 01:00"是错的：它比 11 日 01:00 晚了整整一天。
     */
    fun calendarDayOf(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate().toEpochDay()

    /** 日历日当天 00:00 的那个时刻。 */
    fun calendarStartOf(calendarDay: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        LocalDate.ofEpochDay(calendarDay).atStartOfDay(zone).toInstant().toEpochMilli()

    fun localDateOf(dayIndex: Long): LocalDate = LocalDate.ofEpochDay(dayIndex)

    /**
     * 日结记录的日期键（`yyyy-MM-dd`，按 04:00 切日）。
     *
     * 用日期键而不是天数序号当唯一约束，是因为库里要能直接看懂，
     * 而且跨时区迁移时字符串还能对得上人眼看到的那一天。
     */
    fun dateKeyOf(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        localDateOf(dayIndexOf(epochMillis, zone)).toString()
}
