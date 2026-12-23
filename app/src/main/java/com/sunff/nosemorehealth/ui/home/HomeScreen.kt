package com.sunff.nosemorehealth.ui.home

import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.divider.HorizontalDivider
import com.haooz.nexioui.divider.VerticalDivider
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textbutton.TextButton
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousBackground
import com.haooz.softglass.shape.continuousClip
import com.sunff.nosemorehealth.domain.Categories
import com.sunff.nosemorehealth.domain.DayCell
import com.sunff.nosemorehealth.domain.DayCut
import com.sunff.nosemorehealth.domain.DayState
import com.sunff.nosemorehealth.domain.TrackStats
import com.sunff.nosemorehealth.ui.HomeViewModel
import com.sunff.nosemorehealth.ui.theme.AppCardPadding
import com.sunff.nosemorehealth.ui.theme.AppCardSpacing
import com.sunff.nosemorehealth.ui.theme.CellClean
import com.sunff.nosemorehealth.ui.theme.CellUnconfirmed
import com.sunff.nosemorehealth.ui.theme.HeroNumber
import com.sunff.nosemorehealth.ui.theme.KickerStyle
import com.sunff.nosemorehealth.ui.theme.PageHorizontalPadding
import com.sunff.nosemorehealth.ui.theme.PrimaryActionHeight
import com.sunff.nosemorehealth.ui.theme.Scar
import com.sunff.nosemorehealth.ui.theme.requirePageBackdrop

/**
 * 首页。`backdrop` 只给这个屏里的两个浮层用（破戒表单、达标提示）；
 * 整页采样层由 RootScreen 的 Scaffold 创建并经 LocalPageBackdrop 下发。
 */
@Composable
fun HomeScreen(
    onOpenJournal: () -> Unit,
    onOpenProfiles: () -> Unit,
    onRescue: () -> Unit = {},
    backdrop: GlassBackdrop? = null,
    scrollState: ScrollState = rememberScrollState(),
    scrollBehavior: SharedScrollBehavior? = null,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 0.dp,
    showRelapse: Boolean = false,
    onRelapseSheetChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val vm: HomeViewModel = viewModel()
    val ui by vm.ui.collectAsState()

    val stats = ui.stats
    val trusted = ui.chainIntact && !ui.clockTampered


    if (!ui.ready) {
        Box(modifier.fillMaxSize())
        return
    }

    // 一段都没开：首页不该显示「0 天」，那看起来像刚破戒。
    // 内容不足一屏时 verticalScroll 没有滚动区间，全局 NexioOverscrollFactory 进不了越界分支，
    // 因此按容器高度补足滚动内容，保证首页各态都有同一套下拉回弹。
    if (ui.profile == null) {
        BoxWithConstraints(modifier.fillMaxSize()) {
            val minContentHeight = maxHeight + 80.dp
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .scrollEdge(scrollState, scrollBehavior, overscroll = false)
                    .scrollEndHaptic()
                    .padding(horizontal = PageHorizontalPadding)
            ) {
                Column(Modifier.fillMaxWidth().heightIn(min = minContentHeight)) {
                    Spacer(Modifier.height(26.dp + topPadding))
                    NexioText(
                        "还没有开始的一段",
                        style = NexioTheme.textStyles.title3,
                        color = NexioTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(10.dp))
                    NexioText(
                        "选一类要戒的东西。记录只在本机，开了之后只能往后加，改动都会留痕。",
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(22.dp))
                    Button(
                        onClick = onOpenProfiles,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColorsPrimary()
                    ) {
                        NexioText("选一类开始", style = NexioTheme.textStyles.button)
                    }
                    Spacer(Modifier.height(bottomPadding))
                }
            }
        }
        return
    }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .padding(horizontal = PageHorizontalPadding)
    ) {
    val minContentHeight = maxHeight + 80.dp
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .scrollEdge(scrollState, scrollBehavior, overscroll = false)
            .scrollEndHaptic()
    ) {
        Column(Modifier.fillMaxWidth().heightIn(min = minContentHeight)) {
        Spacer(Modifier.height(18.dp + topPadding))

        NexioText(
            text = "当前周期",
            style = KickerStyle,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )

        Row(verticalAlignment = Alignment.Bottom) {
            NexioText(
                text = "${stats?.currentDays ?: 0}",
                style = HeroNumber,
                color = if (trusted) NexioTheme.colorScheme.onBackground else Scar,
                // 略扁：横向稍展、纵向稍收，锚在左下基线，与「天」字贴齐。
                modifier = Modifier.graphicsLayer(
                    scaleX = 1.06f,
                    scaleY = 0.88f,
                    transformOrigin = TransformOrigin(0f, 1f)
                )
            )
            NexioText(
                text = "天",
                style = NexioTheme.textStyles.body1,
                color = NexioTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp, bottom = 16.dp)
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
        Spacer(Modifier.height(AppCardSpacing))

        if (stats != null && stats.cells.isNotEmpty()) {
            HeatmapCard(stats = stats, onTodayClick = onOpenJournal)
        }

        // 主操作属于首页内容本身，随页面滚动，不再悬浮钉在底栏上方。
        Spacer(Modifier.height(AppCardSpacing))
        HomeInlineActions(
            dailyMode = ui.dailyMode,
            todayRecorded = ui.todayRecorded,
            onRescue = onRescue,
            onRelapse = { onRelapseSheetChange(true) }
        )

        Spacer(Modifier.height(120.dp + bottomPadding))
        }
    }
    }

    val profile = ui.profile
    val resolved = Categories.of(profile?.categoryId, profile?.subTagId)

    RelapseSheet(
        show = showRelapse,
        backdrop = backdrop,
        onDismiss = { onRelapseSheetChange(false) },
        onSubmit = { tags, context, note, occurredAt ->
            vm.recordRelapse(tags, context, note, occurredAt)
            onRelapseSheetChange(false)
        },
        triggers = resolved.triggerTags,
        places = resolved.places,
        daily = ui.dailyMode
    )

    // 目标天数到了：只说一次，不给进度条、不庆祝、不倒计时。
    val sheetBackdrop = backdrop ?: requirePageBackdrop()
    var openProfilesAfterDismiss by remember { mutableStateOf(false) }
    OverlayDialog(
        show = ui.achievementDue && profile != null,
        title = "你设定的 ${profile?.goalDays ?: 0} 天到了",
        summary = "接下来你可以结束这一段，也可以继续。继续的话天数不会归零，也不会有别的奖励。",
        liquidGlassBackdrop = overlayDialogBackdrop(sheetBackdrop),
        onDismissRequest = { vm.snoozeAchievement() },
        // 退场播完再开档案面板：两个弹层不叠加，也不截断退场动画（手册 §14.12）。
        onDismissFinished = {
            if (openProfilesAfterDismiss) {
                openProfilesAfterDismiss = false
                onOpenProfiles()
            }
        }
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TextButton(
                text = "结束这一段",
                onClick = {
                    openProfilesAfterDismiss = true
                    vm.snoozeAchievement()
                },
                backdrop = sheetBackdrop,
                modifier = Modifier.weight(1f),
                primary = false
            )
            TextButton(
                text = "继续",
                onClick = { vm.keepGoing() },
                backdrop = sheetBackdrop,
                modifier = Modifier.weight(1f),
                primary = true
            )
        }
    }
}

/**
 * 首页主操作：位于录制层内，因此用库内 G2 连续圆角 `Button`（不自采样 backdrop；
 * 玻璃 `TextButton` 在 layerBackdrop 内会递归采样自身触发 RenderThread 栈溢出）。
 * 锁高 48dp，随首页内容一起滚动。
 */
@Composable
private fun HomeInlineActions(
    dailyMode: Boolean,
    todayRecorded: Boolean,
    onRescue: () -> Unit,
    onRelapse: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AppCardSpacing)
    ) {
        Button(
            onClick = onRescue,
            colors = ButtonDefaults.buttonColorsPrimary(),
            modifier = Modifier.weight(1f).height(PrimaryActionHeight)
        ) {
            NexioText(
                if (dailyMode) "我现在想做" else "我有点想",
                style = NexioTheme.textStyles.button
            )
        }
        Button(
            onClick = onRelapse,
            colors = ButtonDefaults.buttonColors(),
            enabled = !dailyMode || !todayRecorded,
            modifier = Modifier.weight(1f).height(PrimaryActionHeight)
        ) {
            NexioText(
                when {
                    !dailyMode -> "破戒了，记录一次"
                    todayRecorded -> "今天已经记过了"
                    else -> "今天失控了，记一次"
                },
                style = NexioTheme.textStyles.button
            )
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
    NexioText(
        text = text,
        style = NexioTheme.textStyles.footnote1,
        color = if (warn) Scar else NexioTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 2.dp)
    )
}

@Composable
private fun DualTrackCard(stats: TrackStats, dailyMode: Boolean) {
    val unit = if (dailyMode) "天" else "次"
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(vertical = 18.dp)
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
    VerticalDivider(Modifier.height(26.dp))
}

@Composable
private fun Trait(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        NexioText(
            value,
            style = NexioTheme.textStyles.body1,
            color = NexioTheme.colorScheme.onSurfaceContainer
        )
        Spacer(Modifier.height(2.dp))
        NexioText(
            label,
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HeatmapCard(stats: TrackStats, onTodayClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = AppCardPadding
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NexioText(
                "最近 8 周",
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.weight(1f))
            NexioText(
                "点今天那格写日志",
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary
            )
        }

        Spacer(Modifier.height(14.dp))
        Heatmap(stats.cells, onTodayClick = onTodayClick)
        Spacer(Modifier.height(14.dp))
        HorizontalDivider()
        Spacer(Modifier.height(12.dp))
        Legend()

        if (stats.totalCount == 0 && stats.currentDays == 0) {
            Spacer(Modifier.height(10.dp))
            NexioText(
                "刚装上，格子会一天一天长出来。",
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariant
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
                        val radius = 5.dp
                        val fill = when (cellData?.state) {
                            DayState.CLEAN, DayState.RELAPSE, DayState.UNCONFIRMED ->
                                Modifier.continuousBackground(cellColor(cellData.state), radius)

                            // 不用 continuousBorder：库内 Outline.toPath() 硬转 Outline.Generic，
                            // 尺寸凑成圆形时真机会抛 ClassCastException。用两层底色 + padding 画 1dp 描边。
                            else -> Modifier
                                .continuousBackground(NexioTheme.colorScheme.dividerLine, radius)
                                .padding(1.dp)
                                .continuousBackground(
                                    NexioTheme.colorScheme.surface,
                                    (radius - 1.dp).coerceAtLeast(0.dp)
                                )
                        }
                        Box(
                            Modifier
                                .size(cell)
                                .continuousClip(radius)
                                .then(fill)
                                .then(
                                    if (cellData?.dayIndex == todayIndex) {
                                        Modifier.clickable(
                                            onClickLabel = "打开今天的日志",
                                            role = Role.Button
                                        ) { onTodayClick() }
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

/** 卡片里的格子配色，统一取主题层定义好的语义派生色。 */
@Composable
private fun cellColor(state: DayState?): Color = when (state) {
    DayState.CLEAN -> CellClean
    DayState.RELAPSE -> Scar
    DayState.UNCONFIRMED -> CellUnconfirmed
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
                .continuousClip(3.dp)
                .continuousBackground(color, 3.dp)
        )
        Spacer(Modifier.width(5.dp))
        NexioText(
            label,
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )
    }
}
