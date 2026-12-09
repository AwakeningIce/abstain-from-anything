package com.sunff.nosemorehealth.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sunff.nosemorehealth.domain.Categories
import com.sunff.nosemorehealth.domain.DayCell
import com.sunff.nosemorehealth.domain.DayCut
import com.sunff.nosemorehealth.domain.DayState
import com.sunff.nosemorehealth.domain.TrackStats
import com.sunff.nosemorehealth.ui.HomeViewModel
import com.sunff.nosemorehealth.ui.theme.Scar

@Composable
fun HomeScreen(
    onRescue: () -> Unit,
    onOpenJournal: () -> Unit,
    onOpenProfiles: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vm: HomeViewModel = viewModel()
    val ui by vm.ui.collectAsState()
    var showRelapse by rememberSaveable { mutableStateOf(false) }

    val stats = ui.stats
    val trusted = ui.chainIntact && !ui.clockTampered

    // 数据还没到：留白，别先渲染「还没有开始的一段」——冷启动那半秒会像数据丢了。
    if (!ui.ready) {
        Box(modifier.fillMaxSize())
        return
    }

    // 一段都没开（第一次装，或者全部结束了）：首页不该显示「0 天」，那看起来像刚破戒。
    if (ui.profile == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp)
        ) {
            Spacer(Modifier.height(28.dp))
            Text(
                "还没有开始的一段",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "选一类要戒的东西。记录只在本机，开了之后只能往后加，不能改也不能删。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(22.dp))
            Button(
                onClick = onOpenProfiles,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("选一类开始", fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp)
    ) {
        Spacer(Modifier.height(22.dp))

        Text(
            text = "当前周期",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 3.sp
        )

        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = "${stats?.currentDays ?: 0}",
                style = MaterialTheme.typography.displayLarge,
                color = if (trusted) MaterialTheme.colorScheme.onBackground else Scar
            )
            Text(
                text = "天",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 18.dp, start = 8.dp)
            )
        }

        StatusLine(
            chainIntact = ui.chainIntact,
            clockTampered = ui.clockTampered,
            stats = stats,
            hasRelapse = ui.lastRelapseAt != null
        )

        Spacer(Modifier.height(20.dp))

        stats?.let { DualTrackCard(it, ui.dailyMode) }

        Spacer(Modifier.height(18.dp))

        if (stats != null && stats.cells.isNotEmpty()) {
            HeatmapCard(
                stats = stats,
                onTodayClick = onOpenJournal
            )
        }

        Spacer(Modifier.height(24.dp))

        Button(
            onClick = onRescue,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Text(
                if (ui.dailyMode) "我现在想做" else "我有点想",
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium
            )
        }

        // 日结类目的一天只有一次判定，记过就把入口关上 —— 一天「失控两次」在语义上不存在，
        // 让人重复点只会把记录变成情绪宣泄。
        if (ui.dailyMode) {
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { showRelapse = true },
                enabled = !ui.todayRecorded,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                Text(
                    if (ui.todayRecorded) "今天已经记过了" else "今天失控了，记一次",
                    fontSize = 13.sp
                )
            }
        } else {
            TextButton(
                onClick = { showRelapse = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "破戒了，记录一次",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    if (showRelapse) {
        val resolved = Categories.of(ui.profile?.categoryId, ui.profile?.subTagId)
        RelapseSheet(
            onDismiss = { showRelapse = false },
            onSubmit = { tags, context, note ->
                vm.recordRelapse(tags, context, note)
                showRelapse = false
            },
            triggers = resolved.triggerTags,
            places = resolved.places,
            daily = ui.dailyMode
        )
    }

    // 目标天数到了：只说一次，不给进度条、不庆祝、不倒计时。
    // 「还有一天就自由了」是这个 app 最想避免的那句话，所以这里把它翻译成「你可以走了」。
    val profile = ui.profile
    if (ui.achievementDue && profile != null) {
        AlertDialog(
            onDismissRequest = { vm.snoozeAchievement() },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = {
                Text(
                    "你设定的 ${profile.goalDays} 天到了",
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Text(
                    "接下来你可以结束这一段，也可以继续。继续的话天数不会归零，也不会有别的奖励。",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.keepGoing() }) {
                    Text("继续", color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    vm.snoozeAchievement()
                    onOpenProfiles()
                }) {
                    Text("结束这一段", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
private fun StatusLine(
    chainIntact: Boolean,
    clockTampered: Boolean,
    stats: TrackStats?,
    hasRelapse: Boolean
) {
    val (text, warn) = when {
        !chainIntact -> "记录链断裂：数据在数据库层面被改过" to true
        clockTampered -> "检测到系统时间被回拨" to true
        stats != null && !stats.trusted -> "最近 ${stats.unconfirmedDays} 天未确认，数字不可信" to true
        stats != null && stats.currentDays == 0 && hasRelapse -> "从今天重新开始" to false
        else -> "正常" to false
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = if (warn) Scar else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 2.dp)
    )
}

@Composable
private fun DualTrackCard(stats: TrackStats, dailyMode: Boolean) {
    // 日结类目一天最多一条，"次"会让人以为是几次事件，其实是几天。
    val unit = if (dailyMode) "天" else "次"
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Row(
            modifier = Modifier.padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Trait("最长", "${stats.longestDays} 天", Modifier.weight(1f))
            VerticalRule()
            Trait("近 30 天", "${stats.last30Count} $unit", Modifier.weight(1f))
            VerticalRule()
            Trait("累计记录", "${stats.totalCount} $unit", Modifier.weight(1f))
        }
    }
}

@Composable
private fun VerticalRule() {
    Box(
        Modifier
            .width(1.dp)
            .height(26.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}

@Composable
private fun Trait(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HeatmapCard(stats: TrackStats, onTodayClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "最近 8 周",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "点今天那格写日志",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }

            Spacer(Modifier.height(14.dp))

            Heatmap(stats.cells, onTodayClick = onTodayClick)

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(12.dp))
            Legend()

            if (stats.totalCount == 0 && stats.currentDays == 0) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "刚装上，格子会一天一天长出来。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun Heatmap(cells: List<DayCell>, onTodayClick: () -> Unit) {
    val firstDow = DayCut.localDateOf(cells.first().dayIndex).dayOfWeek.value - 1
    val todayIndex = cells.last().dayIndex
    val padded = buildList {
        repeat(firstDow) { add(null) }
        addAll(cells)
    }
    val weeks = padded.chunked(7)

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 5.dp
        val columns = weeks.size.coerceAtLeast(1)
        val cell = ((maxWidth - gap * (columns - 1)) / columns).coerceAtMost(26.dp)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            weeks.forEachIndexed { weekIndex, week ->
                if (weekIndex > 0) Spacer(Modifier.width(gap))
                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    for (i in 0 until 7) {
                        val cellData = week.getOrNull(i)
                        val shape = RoundedCornerShape(5.dp)
                        val fill = when (cellData?.state) {
                            DayState.CLEAN, DayState.RELAPSE, DayState.UNCONFIRMED ->
                                Modifier.background(cellColor(cellData))

                            else -> Modifier.border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                shape = shape
                            )
                        }
                        Box(
                            Modifier
                                .size(cell)
                                .clip(shape)
                                .then(fill)
                                .then(
                                    if (cellData?.dayIndex == todayIndex) {
                                        Modifier.clickable { onTodayClick() }
                                    } else {
                                        Modifier
                                    }
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun cellColor(cell: DayCell?): Color = when (cell?.state) {
    DayState.CLEAN -> Color(0xFF3E5A4C)
    DayState.RELAPSE -> Scar
    DayState.UNCONFIRMED -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    else -> Color.Transparent
}

@Composable
private fun Legend() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        LegendDot(Color(0xFF3E5A4C), "度过")
        Spacer(Modifier.width(14.dp))
        LegendDot(Scar, "破戒")
        Spacer(Modifier.width(14.dp))
        LegendDot(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), "未确认")
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(9.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
