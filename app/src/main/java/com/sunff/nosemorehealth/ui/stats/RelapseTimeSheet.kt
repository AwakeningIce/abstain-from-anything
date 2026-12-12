package com.sunff.nosemorehealth.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.sunff.nosemorehealth.data.RelapseEntity
import com.sunff.nosemorehealth.domain.AmendWindow
import com.sunff.nosemorehealth.domain.DayCut
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val SheetInside = DpSize(16.dp, 0.dp)
private val WEEKDAYS = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

/**
 * 改一条破戒记录的发生时间。
 *
 * 为什么能改：记错时间是真实会发生的 —— 过了一阵才回来记、半夜记完发现记成了"今天"。
 * 但改的边界卡得很死，因为它不是"编辑记录"：
 *  - **只改时间**，正文、标签、地点一个字都不动；
 *  - **只能往回 3 天**（含今天），且不早于装上那天。再往前是擦历史，不是修正；
 *  - **不能到未来**：上限就是现在这一分。
 *
 * 选的是**日历时刻**（12 月 12 日 01:00 就是 12 日 01:00），不是「哪一夜」。
 * 04:00 切日只在计数时生效：这一刻会被算进 11 日那一夜，界面上会写明。
 *
 * 改了「哪一夜」会重算天数那套账，所以时间线上会给它打「改期」；
 * 每次都还会往记录链追加一条 `relapse-time` 更正。
 */
@Composable
fun RelapseTimeSheet(
    show: Boolean,
    row: RelapseEntity?,
    today: Long,
    amendableFrom: Long,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    // 收起动画要在场：关掉时 `row` 先变 null，这里留一份上一帧的记录。
    var lastRow by remember { mutableStateOf<RelapseEntity?>(null) }
    LaunchedEffect(row) { if (row != null) lastRow = row }
    val target = row ?: lastRow ?: return

    val now = System.currentTimeMillis()
    // 可选的时刻就是这条闭区间：窗口下沿 → 现在。
    // 下沿再夹一次：装上那天的记录可能比窗口还晚（时钟被回拨过），否则会得到空区间。
    val lower = DayCut.startMillisOf(amendableFrom.coerceAtMost(today))
    // 只算几项、都是整型算术，不值得 remember；`now` 跨零点时这样还能自己跟上。
    val days = AmendWindow.daysOf(lower, now)

    val rowNight = DayCut.dayIndexOf(target.occurredAt)
    // 打开时对到记录**表盘上**的日期；窗口外的条目不会走到这里（时间线已经拦住）。
    val initDay = DayCut.calendarDayOf(target.occurredAt)
        .let { d -> if (d in days) d else days.firstOrNull() ?: d }
    val initWant = run {
        val bounds = AmendWindow.minutesOf(initDay, lower, now) ?: (0..0)
        ((target.occurredAt - DayCut.calendarStartOf(initDay)) / 60_000L)
            .toInt()
            .coerceIn(bounds.first, bounds.last)
    }

    var pickedDay by remember { mutableLongStateOf(initDay) }
    // 存的是**想选的**分钟偏移（当天 00:00 起算），不是当前能选的那一分。
    // 今天只到「现在」，显示会被压下来；但压的是显示，不是这个值 ——
    // 切去昨天再切回来，14:50 还得是 14:50，不能因为中途点错一下就丢了。
    var want by remember { mutableIntStateOf(initWant) }

    LaunchedEffect(show, target.id, target.occurredAt, lower) {
        if (show) {
            pickedDay = initDay
            want = initWant
        }
    }

    val bounds = AmendWindow.minutesOf(pickedDay, lower, now) ?: (0..0)
    val minSlot = bounds.first / 60
    val maxSlot = bounds.last / 60
    val wantHour = want / 60
    val hour = wantHour.coerceIn(minSlot, maxSlot)
    // 只有第一天的最前一小时、最后一天的最后半小时才被窗口切掉，中间整点都能选满。
    val minMinute = if (hour == minSlot) bounds.first % 60 else 0
    val maxMinute = if (hour == maxSlot) bounds.last % 60 else 59
    val minute = (want % 60).coerceIn(minMinute, maxMinute)

    val picked = AmendWindow.instantOf(pickedDay, hour * 60 + minute)
    val changed = picked != target.occurredAt
    // 「改期」看的是**哪一夜**变了，不是表盘日期变了：
    // 12 日 01:00 → 12 日 02:00 还在同一夜，天数不动。
    val dayMoved = DayCut.dayIndexOf(picked) != rowNight

    val pickedNight = DayCut.localDateOf(DayCut.dayIndexOf(picked))
    val pickedClock = DayCut.localDateOf(pickedDay)

    GlassBottomSheet(
        show = show,
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        title = "改发生时间",
        insideMargin = SheetInside,
        endAction = {
            GlassIconButton(onClick = onDismiss) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Close1.toImageVector(),
                    contentDescription = "关闭",
                    tint = MiuixTheme.colorScheme.onBackground
                )
            }
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = padding.calculateTopPadding())
        ) {
            Text(
                when {
                    dayMoved -> "改到别的夜晚会重算天数，改动会写进记录链。"
                    else -> "只改时间。正文和标签不动，天数也不变；改动会写进记录链。"
                },
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onBackgroundVariant
            )

            Spacer(Modifier.height(4.dp))
            Text(
                "最多往回改 ${DayCut.EDIT_WINDOW_DAYS} 天（今天也算一天），不能改到未来。",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onBackgroundVariant.copy(alpha = 0.8f)
            )

            // 只有一天可选时（刚装上）不画这一行 —— 一个按钮的"选择"没有意义。
            if (days.size > 1) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    days.forEach { d ->
                        val on = d == pickedDay
                        Button(
                            onClick = { pickedDay = d },
                            modifier = Modifier.weight(1f),
                            colors = if (on) {
                                ButtonDefaults.buttonColorsPrimary()
                            } else {
                                ButtonDefaults.buttonColors()
                            }
                        ) {
                            Text(
                                relativeLabel(d, DayCut.calendarDayOf(now)),
                                style = MiuixTheme.textStyles.button,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                "存为 ${dayLabel(pickedDay)} %02d:%02d".format(hour, minute),
                style = MiuixTheme.textStyles.subtitle,
                color = MiuixTheme.colorScheme.primary
            )

            Spacer(Modifier.height(4.dp))
            Text(
                // 说清"表盘时刻"和"算哪一夜"的关系，否则热力图和这里有 1 天的错觉。
                if (pickedNight != pickedClock) {
                    "凌晨 04:00 前算前一晚：这一条记在 ${pickedNight.monthValue} 月 " +
                        "${pickedNight.dayOfMonth} 日那一夜，天数与热力图按那一夜走。"
                } else {
                    "选 00:00–03:59 会算进前一晚，天数与热力图按那一夜走。"
                },
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onBackgroundVariant.copy(alpha = 0.7f)
            )

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "时",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "分",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NumberPicker(
                    value = hour,
                    onValueChange = { want = it * 60 + (want % 60) },
                    range = minSlot..maxSlot,
                    label = { "%02d".format(it) },
                    modifier = Modifier.weight(1f)
                )
                Text(
                    ":",
                    style = MiuixTheme.textStyles.title1,
                    color = MiuixTheme.colorScheme.onBackground
                )
                NumberPicker(
                    value = minute,
                    onValueChange = { want = hour * 60 + it },
                    range = minMinute..maxMinute,
                    label = { "%02d".format(it) },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(16.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors()
                ) {
                    Text("取消", style = MiuixTheme.textStyles.button)
                }
                Button(
                    onClick = { onConfirm(picked) },
                    enabled = changed,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary()
                ) {
                    Text("保存", style = MiuixTheme.textStyles.button)
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

/** 日历日的相对称呼：按**表盘上的今天**算，不按切日。 */
private fun relativeLabel(calendarDay: Long, todayCalendar: Long): String =
    when (todayCalendar - calendarDay) {
        0L -> "今天"
        1L -> "昨天"
        2L -> "前天"
        3L -> "大前天"
        else -> DayCut.localDateOf(calendarDay).let { "${it.monthValue}/${it.dayOfMonth}" }
    }

private fun dayLabel(calendarDay: Long): String {
    val date = DayCut.localDateOf(calendarDay)
    val weekday = WEEKDAYS[date.dayOfWeek.value - 1]
    return "${date.monthValue} 月 ${date.dayOfMonth} 日 · $weekday"
}
