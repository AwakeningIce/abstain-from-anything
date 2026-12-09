package com.sunff.nosemorehealth.domain

import java.time.Instant
import java.time.ZoneId

/** 预警的置信度。样本不够时宁可不说，也不要瞎猜。 */
enum class Confidence(val label: String) {
    LOW("低"),
    MEDIUM("中"),
    HIGH("高")
}

/**
 * 一条"高危"样本。破戒权重高于欲望事件：
 * 一个是"确实发生了"，一个是"忍住了但当时很危险"，后者同样是真实的信号。
 */
data class RiskSample(val at: Long, val weight: Int)

/**
 * 统计出来的一个高危时段。
 * [weekday] 为 null 表示每天都算；非 null 表示只在那一天预警（周一 = 0）。
 */
data class RiskWindow(
    val startHour: Int,
    val weekday: Int?,
    val score: Int
) {
    val endHour: Int get() = (startHour + 1) % 24

    val hourLabel: String get() = "%02d:00–%02d:00".format(startHour, endHour)

    val weekdayLabel: String get() = weekday?.let { WEEKDAY_NAMES[it] } ?: "每天"

    companion object {
        val WEEKDAY_NAMES = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    }
}

data class RiskProfile(
    /** 7 行（周一…周日）× 24 列的权重矩阵。 */
    val grid: List<List<Int>>,
    val samples: Int,
    val totalWeight: Int,
    val confidence: Confidence,
    /** 最多两个时段，按权重降序。 */
    val windows: List<RiskWindow>
) {
    val peakWeight: Int get() = grid.maxOfOrNull { row -> row.maxOrNull() ?: 0 } ?: 0

    val isEmpty: Boolean get() = samples == 0

    fun weightAt(weekday: Int, hour: Int): Int =
        grid.getOrNull(weekday)?.getOrNull(hour) ?: 0

    /** 有数据的格子占多少（用于决定统计页是否画网格）。 */
    val filledCells: Int get() = grid.sumOf { row -> row.count { it > 0 } }

    companion object {
        val EMPTY = RiskProfile(
            grid = List(7) { List(24) { 0 } },
            samples = 0,
            totalWeight = 0,
            confidence = Confidence.LOW,
            windows = emptyList()
        )
    }
}

/**
 * 「小时 × 星期」直方图 + 峰值时段。
 *
 * 纯函数，不碰 Android，因此预警逻辑可以被单元测试钉死——
 * 这个功能要是算错了，它会在错误的时间打扰你，或者在正确的时间沉默。
 */
object RiskCalc {
    const val RELAPSE_WEIGHT = 3
    const val URGE_WEIGHT = 1

    private const val MIN_SAMPLES_MEDIUM = 5
    private const val MIN_SAMPLES_HIGH = 15
    private const val WEEKDAY_SHARE = 0.6
    private const val WEEKDAY_MIN_WEIGHT = 3

    fun compute(samples: List<RiskSample>, zone: ZoneId = ZoneId.systemDefault()): RiskProfile {
        val rows = MutableList(7) { MutableList(24) { 0 } }
        var total = 0

        samples.forEach { sample ->
            val zoned = Instant.ofEpochMilli(sample.at).atZone(zone)
            val weekday = zoned.dayOfWeek.value - 1
            val hour = zoned.hour
            rows[weekday][hour] = rows[weekday][hour] + sample.weight
            total += sample.weight
        }

        val confidence = when {
            samples.size >= MIN_SAMPLES_HIGH -> Confidence.HIGH
            samples.size >= MIN_SAMPLES_MEDIUM -> Confidence.MEDIUM
            else -> Confidence.LOW
        }

        return RiskProfile(
            grid = rows.map { it.toList() },
            samples = samples.size,
            totalWeight = total,
            confidence = confidence,
            windows = windowsOf(rows)
        )
    }

    /** 峰值小时：动一小时再动两小时，峰值可能漂到别的格子，所以先平滑再取 Top2。 */
    private fun windowsOf(rows: List<List<Int>>): List<RiskWindow> {
        val scores = (0 until 24).map { h ->
            val prev = (h + 23) % 24
            val next = (h + 1) % 24
            rows.sumOf { row -> row[h] * 2 + row[prev] + row[next] }
        }

        val picked = mutableListOf<Int>()
        scores.indices
            .filter { scores[it] > 0 }
            .sortedByDescending { scores[it] }
            .forEach { h ->
                if (picked.size < 2 && picked.none { kotlin.math.abs(it - h) <= 1 }) picked += h
            }

        return picked.map { h ->
            val perWeekday = rows.map { it[h] }
            val topWeight = perWeekday.maxOrNull() ?: 0
            val topDay = perWeekday.indexOf(topWeight)
            val hourTotal = perWeekday.sum()
            val weekday = if (
                topWeight >= WEEKDAY_MIN_WEIGHT &&
                hourTotal > 0 &&
                topWeight.toFloat() / hourTotal >= WEEKDAY_SHARE
            ) topDay else null
            RiskWindow(startHour = h, weekday = weekday, score = scores[h])
        }
    }
}
