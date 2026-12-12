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
 *  - **不能到未来**：今天那一夜的上限就是现在这一分。
 *
 * 滚轮给的是钟点，日期单独选：一天从 04:00 起算，所以选 00:30 落到次日凌晨，
 * 选 23:40 落到当天深夜 —— 屏幕上那行小字会实时告诉你最后存成哪一刻。
 *
 * 改了日期会重算天数那套账，所以时间线上会给它打「改期」；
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

    // 窗口下沿再夹一次：装上那天的记录可能比窗口还晚（时钟被回拨过），
    // 那样会得到一个空区间，`coerceIn` 直接抛异常。
    val from = amendableFrom.coerceAtMost(today)
    // 可选的日子，新的在前。
    val candidates = remember(today, from) { (from..today).reversed().toList() }
    val rowDay = DayCut.dayIndexOf(target.occurredAt)
    // 窗口外的条目不会走到这里（时间线已经拦住），
    // 万一走到，夹到窗口里也比画出"昨天以前"的假选项安全。
    val initDay = rowDay.coerceIn(from, today)

    // 滚轮的值是「从这一天的 04:00 数起的第几个小时」，不是钟点：
    // 位置 0 是 04:00，位置 20 是次日 00:00。这样可选范围天然落在一天之内，
    // 又不用去处理「4、5…23、0、1、2、3」这种绕一圈的区间。
    var pickedDay by remember { mutableLongStateOf(initDay) }
    // 存的是**想选的**时刻，不是当前能选的时刻。今天那一夜只到「现在」，
    // 选「今天」时显示会被压下来；但压的是显示，不是这个值 —— 切回昨天，
    // 22:32 还得是 22:32，不能因为中途点错一下就丢了。
    var wantHour by remember { mutableIntStateOf(0) }
    var wantMinute by remember { mutableIntStateOf(0) }

    // 打开时把滚轮对到记录现在的时刻。
    LaunchedEffect(show, target.id, target.occurredAt) {
        if (show) {
            val start = DayCut.startMillisOf(rowDay)
            val offset = ((target.occurredAt - start) / 60_000L).toInt().coerceIn(0, 24 * 60 - 1)
            pickedDay = initDay
            wantHour = offset / 60
            wantMinute = offset % 60
        }
    }

    // 每个日子能选到哪：今天那一夜只到"现在"，前两天是整夜。
    val now = System.currentTimeMillis()
    val maxOffset = maxOffsetOf(pickedDay, now)
    val maxSlot = maxOffset / 60
    // 只有最后一小时才被封到「现在」的那一分；前面的小时整点都能选满 60 分。
    val edgeMinute = maxOffset % 60
    val hourSlot = wantHour.coerceAtMost(maxSlot)
    val maxMinute = if (hourSlot >= maxSlot) edgeMinute else 59
    val minute = wantMinute.coerceAtMost(maxMinute)

    // 位置 → 钟点。00:00–03:59 其实落在次日凌晨，但**显示**跟着时间线走：
    // 时间线写的是「这一夜」的日期 + 钟点，这里必须长得一样，否则改完对不上号。
    val clockHour = (DayCut.CUT_HOUR + hourSlot) % 24
    val picked = DayCut.startMillisOf(pickedDay) + (hourSlot * 60L + minute) * 60_000L
    val changed = picked != target.occurredAt
    val dayMoved = pickedDay != rowDay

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
                    dayMoved -> "改到别的日期会重算天数，改动会写进记录链。"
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
            if (candidates.size > 1) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    candidates.forEach { d ->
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
                                relativeLabel(d, today),
                                style = MiuixTheme.textStyles.button,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                "存为 ${dayLabel(pickedDay)} %02d:%02d".format(clockHour, minute),
                style = MiuixTheme.textStyles.subtitle,
                color = MiuixTheme.colorScheme.primary
            )

            Spacer(Modifier.height(4.dp))
            Text(
                "这一天从 04:00 数到次日 03:59。",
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
                    value = hourSlot,
                    onValueChange = { wantHour = it },
                    range = 0..maxSlot,
                    // 轮盘上写的是钟点，不是位置：位置 0 显示 04。
                    label = { "%02d".format((DayCut.CUT_HOUR + it) % 24) },
                    modifier = Modifier.weight(1f)
                )
                Text(
                    ":",
                    style = MiuixTheme.textStyles.title1,
                    color = MiuixTheme.colorScheme.onBackground
                )
                NumberPicker(
                    value = minute,
                    onValueChange = { wantMinute = it },
                    range = 0..maxMinute,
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

/** 某个切日能选到的最大分钟偏移：这一天结束，或者"现在"——取早的那个。 */
private fun maxOffsetOf(day: Long, now: Long): Int {
    val start = DayCut.startMillisOf(day)
    val end = minOf(DayCut.startMillisOf(day + 1) - 1, now)
    return ((end - start) / 60_000L).toInt().coerceIn(0, 24 * 60 - 1)
}

private fun relativeLabel(day: Long, today: Long): String = when (today - day) {
    0L -> "今天"
    1L -> "昨天"
    2L -> "前天"
    else -> "${DayCut.localDateOf(day).dayOfMonth} 日"
}

private fun dayLabel(day: Long): String {
    val date = DayCut.localDateOf(day)
    val weekday = WEEKDAYS[date.dayOfWeek.value - 1]
    return "${date.monthValue} 月 ${date.dayOfMonth} 日 · $weekday"
}
