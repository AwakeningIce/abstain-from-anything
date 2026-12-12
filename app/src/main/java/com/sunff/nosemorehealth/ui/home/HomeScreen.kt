package com.sunff.nosemorehealth.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.Dp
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
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 首页。`backdrop` 只给这个屏里的两个浮层用（破戒表单、达标提示），
 * 页面本身不挂记录层 —— 那是 `RootScreen` 的活，记录层铺的是整屏。
 *
 * @param scrollState 由 `RootScreen` 持有：顶栏要知道内容滚没滚下去。
 * @param topPadding 顶栏高度。塞进滚动内容的第一行，内容才会从顶栏底下穿过去。
 */
@Composable
fun HomeScreen(
    onRescue: () -> Unit,
    onOpenJournal: () -> Unit,
    onOpenProfiles: () -> Unit,
    backdrop: Backdrop? = null,
    scrollState: ScrollState = rememberScrollState(),
    topPadding: Dp = 0.dp,
    // 底栏占的高度。加在滚动内容末尾：内容整屏铺到最底（这样玻璃胶囊背后才有东西可磨），
    // 末尾留出这一段，最后一张卡才会停在胶囊上方。
    bottomPadding: Dp = 0.dp,
    // 滚动内容的最小高度。由 `RootScreen` 传视口高度 + 1dp 进来。
    //
    // 为什么需要：`verticalScroll` 的滚动余量是「内容高 − 视口高」。内容不足一屏时
    // 余量是 0，拖动整段被丢弃 —— 页面看着是死的（不滚、也不回弹），
    // 和内容较长的设置页完全是两种手感。补 1dp 余量之后拖动会被交给 overscroll，
    // 短页面也能像长页面那样有拉伸回弹。
    minContentHeight: Dp = 0.dp,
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
                .padding(top = topPadding)
                .padding(horizontal = 22.dp)
        ) {
            Spacer(Modifier.height(26.dp))
            Text(
                "还没有开始的一段",
                style = MiuixTheme.textStyles.title3,
                color = MiuixTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "选一类要戒的东西。记录只在本机，开了之后只能往后加，不能改也不能删。",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onBackgroundVariant
            )
            Spacer(Modifier.height(22.dp))
            Button(
                onClick = onOpenProfiles,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColorsPrimary()
            ) {
                Text("选一类开始", style = MiuixTheme.textStyles.button)
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .heightIn(min = minContentHeight)
            .padding(horizontal = 22.dp)
    ) {
        // 顶栏那份留白放在滚动内侧：往下滚时它跟着走，内容就从玻璃顶栏底下穿过去。
        Spacer(Modifier.height(topPadding + 18.dp))

        Text(
            text = "当前周期",
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onBackgroundVariant,
            letterSpacing = 3.sp
        )

        // 天数用 56sp，比 miuix 最大的 title1（32sp）还大一号 —— 这一屏只有一个数，
        // 它得占住视线。字重保持常规：数字本来就比中文粗，再加重会显得像警示。
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = "${stats?.currentDays ?: 0}",
                style = MiuixTheme.textStyles.title1,
                fontSize = 56.sp,
                lineHeight = 62.sp,
                color = if (trusted) {
                    MiuixTheme.colorScheme.onBackground
                } else {
                    Scar
                }
            )
            Text(
                text = "天",
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onBackgroundVariant,
                modifier = Modifier.padding(start = 8.dp, bottom = 14.dp)
            )
        }

        StatusLine(
            chainIntact = ui.chainIntact,
            clockTampered = ui.clockTampered,
            stats = stats,
            hasRelapse = ui.lastRelapseAt != null
        )

        Spacer(Modifier.height(18.dp))

        stats?.let { DualTrackCard(it, ui.dailyMode) }

        Spacer(Modifier.height(16.dp))

        if (stats != null && stats.cells.isNotEmpty()) {
            HeatmapCard(
                stats = stats,
                onTodayClick = onOpenJournal
            )
        }

        Spacer(Modifier.height(22.dp))

        Button(
            onClick = onRescue,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColorsPrimary()
        ) {
            Text(
                if (ui.dailyMode) "我现在想做" else "我有点想",
                style = MiuixTheme.textStyles.button
            )
        }

        // 日结类目的一天只有一次判定，记过就把入口关上 —— 一天「失控两次」在语义上不存在，
        // 让人重复点只会把记录变成情绪宣泄。
        if (ui.dailyMode) {
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { showRelapse = true },
                enabled = !ui.todayRecorded,
                modifier = Modifier.fillMaxWidth(),
                // 默认就是 secondaryVariant（中性灰），在这个页面上正好是「次要动作」。
                colors = ButtonDefaults.buttonColors()
            ) {
                Text(
                    if (ui.todayRecorded) "今天已经记过了" else "今天失控了，记一次",
                    style = MiuixTheme.textStyles.button
                )
            }
        } else {
            Spacer(Modifier.height(4.dp))
            TextButton(
                text = "破戒了，记录一次",
                onClick = { showRelapse = true },
                modifier = Modifier.fillMaxWidth(),
                textStyle = MiuixTheme.textStyles.footnote1,
                // 底色给透明：TextButton 默认填 secondaryVariant，连点两次会出现两个灰药丸。
                colors = ButtonDefaults.textButtonColors(
                    color = Color.Transparent,
                    disabledColor = Color.Transparent,
                    textColor = MiuixTheme.colorScheme.onBackgroundVariant
                )
            )
        }

        Spacer(Modifier.height(24.dp + bottomPadding))
    }

    val profile = ui.profile
    val resolved = Categories.of(profile?.categoryId, profile?.subTagId)

    // 常驻 + show 开关：收起动画要它一直在场才播得出来（P7 的教训）。
    RelapseSheet(
        show = showRelapse,
        backdrop = backdrop,
        onDismiss = { showRelapse = false },
        onSubmit = { tags, context, note, occurredAt ->
            vm.recordRelapse(tags, context, note, occurredAt)
            showRelapse = false
        },
        triggers = resolved.triggerTags,
        places = resolved.places,
        daily = ui.dailyMode
    )

    // 目标天数到了：只说一次，不给进度条、不庆祝、不倒计时。
    // 「还有一天就自由了」是这个 app 最想避免的那句话，所以这里把它翻译成「你可以走了」。
    GlassDialog(
        show = ui.achievementDue && profile != null,
        onDismissRequest = { vm.snoozeAchievement() },
        backdrop = backdrop,
        title = "你设定的 ${profile?.goalDays ?: 0} 天到了",
        summary = "接下来你可以结束这一段，也可以继续。继续的话天数不会归零，也不会有别的奖励。"
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassDialogButton(
                modifier = Modifier.weight(1f),
                role = GlassDialogButtonRole.Normal,
                onClick = {
                    vm.snoozeAchievement()
                    onOpenProfiles()
                }
            ) {
                Text("结束这一段", style = MiuixTheme.textStyles.button)
            }
            GlassDialogButton(
                modifier = Modifier.weight(1f),
                role = GlassDialogButtonRole.Primary,
                onClick = { vm.keepGoing() }
            ) {
                Text("继续", style = MiuixTheme.textStyles.button)
            }
        }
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
        style = MiuixTheme.textStyles.footnote2,
        color = if (warn) Scar else MiuixTheme.colorScheme.onBackgroundVariant,
        modifier = Modifier.padding(top = 2.dp)
    )
}

@Composable
private fun DualTrackCard(stats: TrackStats, dailyMode: Boolean) {
    // 日结类目一天最多一条，"次"会让人以为是几次事件，其实是几天。
    val unit = if (dailyMode) "天" else "次"
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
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
            .background(MiuixTheme.colorScheme.dividerLine)
    )
}

@Composable
private fun Trait(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MiuixTheme.textStyles.body1,
            color = MiuixTheme.colorScheme.onSurfaceContainer
        )
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceContainerVariant
        )
    }
}

@Composable
private fun HeatmapCard(stats: TrackStats, onTodayClick: () -> Unit) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "最近 8 周",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant
            )
            Spacer(Modifier.weight(1f))
            Text(
                "点今天那格写日志",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant.copy(alpha = 0.7f)
            )
        }

        Spacer(Modifier.height(14.dp))

        Heatmap(stats.cells, onTodayClick = onTodayClick)

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = MiuixTheme.colorScheme.dividerLine)
        Spacer(Modifier.height(12.dp))
        Legend()

        if (stats.totalCount == 0 && stats.currentDays == 0) {
            Spacer(Modifier.height(10.dp))
            Text(
                "刚装上，格子会一天一天长出来。",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant
            )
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
                                Modifier.background(cellColor(cellData.state))

                            // 还没到的那天：只描边不填色，免得读成「空白的一天」。
                            else -> Modifier.border(
                                width = 1.dp,
                                color = MiuixTheme.colorScheme.dividerLine,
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

/**
 * 卡片里的格子配色。「度过」用 primary 的 55% —— 和 P5 详情页保持同一套，
 * 两处的热力图读起来是同一个东西。
 */
@Composable
private fun cellColor(state: DayState?): Color = when (state) {
    DayState.CLEAN -> MiuixTheme.colorScheme.primary.copy(alpha = 0.55f)
    DayState.RELAPSE -> Scar
    DayState.UNCONFIRMED -> MiuixTheme.colorScheme.outline.copy(alpha = 0.55f)
    else -> Color.Transparent
}

@Composable
private fun Legend() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        LegendDot(cellColor(DayState.CLEAN), "度过")
        Spacer(Modifier.width(14.dp))
        LegendDot(Scar, "破戒")
        Spacer(Modifier.width(14.dp))
        LegendDot(cellColor(DayState.UNCONFIRMED), "未确认")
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
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceContainerVariant
        )
    }
}
