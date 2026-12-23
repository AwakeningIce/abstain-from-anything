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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.divider.HorizontalDivider
import com.haooz.nexioui.divider.VerticalDivider
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textbutton.TextButton
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousBackground
import com.haooz.softglass.shape.continuousBorder
import com.haooz.softglass.shape.continuousClip
import com.sunff.nosemorehealth.domain.Categories
import com.sunff.nosemorehealth.domain.DayCell
import com.sunff.nosemorehealth.domain.DayCut
import com.sunff.nosemorehealth.domain.DayState
import com.sunff.nosemorehealth.domain.TrackStats
import com.sunff.nosemorehealth.ui.HomeViewModel
import com.sunff.nosemorehealth.ui.theme.CellClean
import com.sunff.nosemorehealth.ui.theme.CellUnconfirmed
import com.sunff.nosemorehealth.ui.theme.HeroNumber
import com.sunff.nosemorehealth.ui.theme.Scar
import com.sunff.nosemorehealth.ui.theme.requirePageBackdrop

/**
 * 首页。`backdrop` 只给这个屏里的两个浮层用（破戒表单、达标提示）；
 * 整页采样层由 RootScreen 的 Scaffold 创建并经 LocalPageBackdrop 下发。
 */
@Composable
fun HomeScreen(
    onRescue: () -> Unit,
    onOpenJournal: () -> Unit,
    onOpenProfiles: () -> Unit,
    backdrop: GlassBackdrop? = null,
    scrollState: ScrollState = rememberScrollState(),
    scrollBehavior: SharedScrollBehavior? = null,
    modifier: Modifier = Modifier
) {
    val vm: HomeViewModel = viewModel()
    val ui by vm.ui.collectAsState()
    var showRelapse by rememberSaveable { mutableStateOf(false) }

    val stats = ui.stats
    val trusted = ui.chainIntact && !ui.clockTampered

    if (!ui.ready) {
        Box(modifier.fillMaxSize())
        return
    }

    // 一段都没开：首页不该显示「0 天」，那看起来像刚破戒。
    if (ui.profile == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp)
        ) {
            Spacer(Modifier.height(26.dp))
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
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .scrollEdge(scrollState, scrollBehavior)
            .padding(horizontal = 22.dp)
    ) {
        Spacer(Modifier.height(18.dp))

        NexioText(
            text = "当前周期",
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 3.sp
        )

        Row(verticalAlignment = Alignment.Bottom) {
            NexioText(
                text = "${stats?.currentDays ?: 0}",
                style = HeroNumber,
                color = if (trusted) NexioTheme.colorScheme.onBackground else Scar
            )
            NexioText(
                text = "天",
                style = NexioTheme.textStyles.body1,
                color = NexioTheme.colorScheme.onSurfaceVariant,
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
            HeatmapCard(stats = stats, onTodayClick = onOpenJournal)
        }

        Spacer(Modifier.height(22.dp))

        Button(
            onClick = onRescue,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColorsPrimary()
        ) {
            NexioText(
                if (ui.dailyMode) "我现在想做" else "我有点想",
                style = NexioTheme.textStyles.button
            )
        }

        // 日结类目的一天只有一次判定，记过就把入口关上。
        if (ui.dailyMode) {
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { showRelapse = true },
                enabled = !ui.todayRecorded,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors()
            ) {
                NexioText(
                    if (ui.todayRecorded) "今天已经记过了" else "今天失控了，记一次",
                    style = NexioTheme.textStyles.button
                )
            }
        } else {
            Spacer(Modifier.height(4.dp))
            FlatTextButton(
                text = "破戒了，记录一次",
                onClick = { showRelapse = true },
                modifier = Modifier.fillMaxWidth(),
                textColor = NexioTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(24.dp))
    }

    val profile = ui.profile
    val resolved = Categories.of(profile?.categoryId, profile?.subTagId)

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
        style = NexioTheme.textStyles.footnote2,
        color = if (warn) Scar else NexioTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 2.dp)
    )
}

@Composable
private fun DualTrackCard(stats: TrackStats, dailyMode: Boolean) {
    val unit = if (dailyMode) "天" else "次"
    Card(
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
            style = NexioTheme.textStyles.footnote2,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HeatmapCard(stats: TrackStats, onTodayClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(18.dp)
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
                style = NexioTheme.textStyles.footnote2,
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
                style = NexioTheme.textStyles.footnote2,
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

                            else -> Modifier.continuousBorder(
                                1.dp,
                                NexioTheme.colorScheme.dividerLine,
                                radius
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
            style = NexioTheme.textStyles.footnote2,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )
    }
}
