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
 * 改一条破戒记录的发生时刻。
 *
 * 为什么能改：记错时刻是真实会发生的 —— 过了一阵才回来记、半夜记完发现记成了"今天"。
 * 但改的边界卡得很死，因为它不是"编辑记录"：
 *  - **只改时刻**，正文、标签、地点一个字都不动；
 *  - **不跨切日**：只在记录所属的那一天里挪（04:00 到次日 03:59）。跨天会改写天数那套账，
 *    那是「补记」的事，不该藏在改时间里；
 *  - **不能到未来**：今天那条的上限就是现在这一分。
 *
 * 滚轮给的是钟点，日期是算出来的：一天从 04:00 起算，所以选 00:30 落到次日凌晨，
 * 选 23:40 落到当天深夜 —— 屏幕上那行小字会实时告诉你最后存成哪一刻。
 *
 * 每次真的改了，`Repo` 会往记录链上追加一条 `relapse-time` 更正。
 */
@Composable
fun RelapseTimeSheet(
    show: Boolean,
    row: RelapseEntity?,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    // 收起动画要在场：关掉时 `row` 先变 null，这里留一份上一帧的记录。
    var lastRow by remember { mutableStateOf<RelapseEntity?>(null) }
    LaunchedEffect(row) { if (row != null) lastRow = row }
    val target = row ?: lastRow ?: return

    // 滚轮的值是「从这一天的 04:00 数起的第几个小时」，不是钟点：
    // 位置 0 是 04:00，位置 20 是次日 00:00。这样可选范围天然落在一天之内，
    // 又不用去处理「4、5…23、0、1、2、3」这种绕一圈的区间。
    var hourSlot by remember { mutableIntStateOf(0) }
    var minute by remember { mutableIntStateOf(0) }

    val day = DayCut.dayIndexOf(target.occurredAt)
    val start = DayCut.startMillisOf(day)

    // 打开时把滚轮对到记录现在的时刻。
    LaunchedEffect(show, target.id, target.occurredAt) {
        if (show) {
            val offset = ((target.occurredAt - start) / 60_000L).toInt().coerceIn(0, 24 * 60 - 1)
            hourSlot = offset / 60
            minute = offset % 60
        }
    }

    // 上限：这一天结束，或者"现在"——取早的那个。
    val maxOffset = (((minOf(DayCut.startMillisOf(day + 1) - 1, System.currentTimeMillis()) - start) /
        60_000L).toInt()).coerceIn(0, 24 * 60 - 1)
    val maxSlot = maxOffset / 60
    val maxMinute = if (hourSlot >= maxSlot) maxOffset % 60 else 59

    // 位置 → 钟点。00:00–03:59 其实落在次日凌晨，但**显示**跟着时间线走：
    // 时间线写的是「这一夜」的日期 + 钟点，这里必须长得一样，否则改完对不上号。
    val clockHour = (DayCut.CUT_HOUR + hourSlot) % 24
    val picked = start + (hourSlot * 60L + minute) * 60_000L
    val changed = picked != target.occurredAt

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
                "只改时刻。正文和标签不动，天数也不变；改动会写进记录链。",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onBackgroundVariant
            )

            Spacer(Modifier.height(4.dp))
            Text(
                "这条算 ${dayLabel(day)} 那一天，从 04:00 数到次日 03:59。",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onBackgroundVariant.copy(alpha = 0.8f)
            )

            Spacer(Modifier.height(12.dp))
            Text(
                "存为 ${dayLabel(day)} %02d:%02d".format(clockHour, minute),
                style = MiuixTheme.textStyles.subtitle,
                color = MiuixTheme.colorScheme.primary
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
                    onValueChange = { hourSlot = it },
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
                    onValueChange = { minute = it },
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

private fun dayLabel(day: Long): String {
    val date = DayCut.localDateOf(day)
    val weekday = WEEKDAYS[date.dayOfWeek.value - 1]
    return "${date.monthValue} 月 ${date.dayOfMonth} 日 · $weekday"
}
