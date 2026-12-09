package com.sunff.nosemorehealth.domain

/** 热力图上一天的状态。 */
enum class DayState {
    /** 确认度过的一天。 */
    CLEAN,

    /** 发生过破戒的日子。 */
    RELAPSE,

    /** 没有任何记录，也没写日志 —— 数据不可信。 */
    UNCONFIRMED,

    /** 安装之前的日子，不画。 */
    BLANK
}

data class DayCell(val dayIndex: Long, val state: DayState)

data class TrackStats(
    /** 当前周期：会归零。 */
    val currentDays: Int,
    /** 历史最长一段：永不归零。 */
    val longestDays: Int,
    /** 近 30 天破戒次数：永不归零。 */
    val last30Count: Int,
    /** 累计记录次数。 */
    val totalCount: Int,
    /** 最近窗口内既无破戒也无日志的天数。 */
    val unconfirmedDays: Int,
    /** 数据是否可信（连续未确认 < 3 天）。 */
    val trusted: Boolean,
    val cells: List<DayCell>
)

/**
 * 纯函数计算，不依赖 Android，因此可以被单元测试直接覆盖。
 * 所有参数都是"天序号"，时区换算在调用方一次做完。
 */
object TrackCalc {
    const val HEAT_WINDOW_DAYS = 56
    const val TRUST_ALARM_DAYS = 3

    fun compute(
        relapseDayIndexes: List<Long>,
        firstOpenDay: Long,
        journalDayIndexes: Set<Long>,
        today: Long,
        journalEnabled: Boolean,
        windowDays: Int = HEAT_WINDOW_DAYS
    ): TrackStats {
        val relapseDays = relapseDayIndexes.sorted().distinct()
        val start = minOf(firstOpenDay, today)
        val relapseSet = relapseDays.toSet()

        val current = if (relapseDays.isEmpty()) {
            (today - start).coerceAtLeast(0)
        } else {
            (today - relapseDays.last()).coerceAtLeast(0)
        }

        // 一段一段地切：装上那天 -> 第一次破戒 -> …… -> 今天
        val segments = buildList {
            if (relapseDays.isEmpty()) {
                add(today - start)
            } else {
                add(relapseDays.first() - start)
                for (i in 1 until relapseDays.size) {
                    add(relapseDays[i] - relapseDays[i - 1])
                }
                add(today - relapseDays.last())
            }
        }
        val longest = segments.maxOrNull()?.coerceAtLeast(0) ?: 0

        val last30 = relapseDays.count { it >= today - 29 }

        var unconfirmed = 0
        if (journalEnabled) {
            for (d in (today - windowDays + 1)..today) {
                if (d >= start && d !in relapseSet && d !in journalDayIndexes) unconfirmed++
            }
        }

        val cells = (today - windowDays + 1..today).map { d ->
            val state = when {
                d < start -> DayState.BLANK
                d > today -> DayState.BLANK
                d in relapseSet -> DayState.RELAPSE
                journalEnabled && d !in journalDayIndexes -> DayState.UNCONFIRMED
                else -> DayState.CLEAN
            }
            DayCell(d, state)
        }

        return TrackStats(
            currentDays = current.toInt(),
            longestDays = longest.toInt().coerceAtLeast(current.toInt()),
            last30Count = last30,
            totalCount = relapseDays.size,
            unconfirmedDays = unconfirmed,
            trusted = !journalEnabled || unconfirmed < TRUST_ALARM_DAYS,
            cells = cells
        )
    }
}
