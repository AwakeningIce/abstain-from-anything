package com.sunff.nosemorehealth.ui.stats

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.divider.HorizontalDivider
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.progressindicator.LinearProgressIndicator
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.segmentedcontrol.SegmentedControlDefaults
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.haooz.softglass.shape.continuousClip
import com.sunff.nosemorehealth.data.RelapseEntity
import com.sunff.nosemorehealth.data.parseTags
import com.sunff.nosemorehealth.domain.Confidence
import com.sunff.nosemorehealth.domain.DayCut
import com.sunff.nosemorehealth.domain.RiskProfile
import com.sunff.nosemorehealth.domain.RiskWindow
import com.sunff.nosemorehealth.ui.theme.AppCardPadding
import com.sunff.nosemorehealth.ui.theme.AppCardSpacing
import com.sunff.nosemorehealth.ui.theme.HeatEmpty
import com.sunff.nosemorehealth.ui.theme.PageHorizontalPadding
import com.sunff.nosemorehealth.ui.theme.PageSwitchSpring
import com.sunff.nosemorehealth.ui.theme.heatColor
import com.sunff.nosemorehealth.ui.theme.requirePageBackdrop
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * 统计页：「画像」（结论 + 分布 + 因素）与「记录」（破戒明细）两半。
 * 「画像 / 记录」分段控件由 RootScreen 放在顶栏（录制层之外，玻璃不采自己），
 * 两条独立滚动位置互不干扰。
 */
@Composable
fun StatsScreen(
    modifier: Modifier = Modifier,
    backdrop: GlassBackdrop? = null,
    scrollState: ScrollState = rememberScrollState(),
    timelineScrollState: ScrollState = rememberScrollState(),
    statsTab: Int = 0,
    onStatsTabChange: (Int) -> Unit = {},
    scrollBehavior: SharedScrollBehavior? = null,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 0.dp,
    onOutOfWindow: () -> Unit = {}
) {
    val vm: StatsViewModel = viewModel()
    val ui by vm.ui.collectAsState()
    val sheetBackdrop = backdrop ?: requirePageBackdrop()

    var editing by remember { mutableStateOf<RelapseEntity?>(null) }

    // 按 gallery GalleryApp.kt 的标准切换：画像 / 记录两页横向平铺，
    // 用 Animatable + PageSwitchSpring 驱动 offset，切页只做位移，不瞬切、不重建录制层。
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val pageWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        // 任一子页内容不足一屏时 verticalScroll 都没有滚动区间，
        // 主题层的全局回弹工厂进不了越界分支；按容器高度补足内容，画像 / 记录两页统一回弹。
        val minContentHeight = maxHeight + 80.dp
        val shift = remember { Animatable(statsTab.toFloat()) }
        LaunchedEffect(statsTab) {
            shift.animateTo(targetValue = statsTab.toFloat(), animationSpec = PageSwitchSpring)
        }
        for (index in 0..1) {
            key(index) {
                val pageScroll = if (index == 0) scrollState else timelineScrollState
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .offset {
                            IntOffset(((index - shift.value) * pageWidthPx).roundToInt(), 0)
                        }
                        // 折叠顶栏只接当前分段；非当前分段不接，避免边缘状态串页。
                        .then(
                            if (index == statsTab && scrollBehavior != null) {
                                Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
                            } else Modifier
                        )
                        .verticalScroll(pageScroll)
                        .scrollEdge(
                            pageScroll,
                            if (index == statsTab) scrollBehavior else null,
                            overscroll = false
                        )
                        .scrollEndHaptic()
                        .padding(horizontal = PageHorizontalPadding)
                ) {
                    Column(Modifier.fillMaxWidth().heightIn(min = minContentHeight)) {
                    // 给录制层外、顶栏下的「画像 / 记录」分段控件让位：
                    // 控件高度取库内默认 42dp，下方再留 8dp 间距（§6.4）。
                    Spacer(Modifier.height(topPadding + SegmentedControlDefaults.ContainerHeight + 8.dp))

                    if (index == 0) {
                        RiskSummaryCard(ui.profile, ui.dailyMode)
                        Spacer(Modifier.height(AppCardSpacing))
                        // 日结类目没记时刻，24 列小时网格会编出精度，换成星期分布。
                        if (ui.dailyMode) WeekdayCard(ui.profile) else HeatTableCard(ui.profile)
                        Spacer(Modifier.height(AppCardSpacing))
                        FactorCard(ui.triggers, ui.places)
                    } else {
                        TimelineCard(
                            relapses = ui.relapses,
                            dailyMode = ui.dailyMode,
                            today = ui.today,
                            amendableFrom = ui.amendableFrom,
                            dayAmended = ui.dayAmended,
                            onEditTime = { editing = it },
                            onOutOfWindow = onOutOfWindow
                        )
                    }
                    Spacer(Modifier.height(28.dp + bottomPadding))
                    }
                }
            }
        }
    }

    RelapseTimeSheet(
        show = editing != null,
        row = editing,
        today = ui.today,
        amendableFrom = ui.amendableFrom,
        backdrop = backdrop,
        onDismiss = { editing = null },
        onConfirm = { at ->
            editing?.let { vm.amendTime(it.id, at) }
            editing = null
        }
    )
}

@Composable
private fun RiskSummaryCard(profile: RiskProfile, dailyMode: Boolean) {
    Card(modifier = Modifier.fillMaxWidth(), insideMargin = AppCardPadding) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NexioText(
                "预警画像",
                style = NexioTheme.textStyles.subtitle,
                color = NexioTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.weight(1f))
            ConfidenceBadge(profile.confidence)
        }

        Spacer(Modifier.height(12.dp))

        if (profile.isEmpty) {
            NexioText(
                "还没有样本。按一次「我有点想」，哪怕最后忍住了，也算一条。",
                style = NexioTheme.textStyles.body2,
                color = NexioTheme.colorScheme.onSurfaceVariant
            )
        } else {
            NexioText(
                "${profile.samples} 个样本 · 权重 ${profile.totalWeight}",
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))

            if (profile.windows.isEmpty()) {
                NexioText(
                    "小时分布还不集中，暂时给不出时段。",
                    style = NexioTheme.textStyles.body2,
                    color = NexioTheme.colorScheme.onSurfaceVariant
                )
            } else {
                profile.windows.forEach { window ->
                    WindowRow(window)
                    Spacer(Modifier.height(8.dp))
                }
            }

            Spacer(Modifier.height(6.dp))
            NexioText(
                text = when (profile.confidence) {
                    Confidence.LOW -> "样本不足 5 个，暂不使用统计结果，预警走你手设的两个时间点。"
                    Confidence.MEDIUM -> "样本够算出时段了，但仍在累积。出现偏差时告诉你去调，不自动改。"
                    Confidence.HIGH -> "样本已足够，预警按上面的时段提前 30 分钟。"
                },
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariant
            )

            if (dailyMode) {
                Spacer(Modifier.height(8.dp))
                NexioText(
                    "这一类是整天记账，「失控了」按下的时刻不等于发生时刻；" +
                        "所以时段主要来自「我现在想做」那几次记录。",
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary
                )
            }
        }
    }
}

@Composable
private fun WindowRow(window: RiskWindow) {
    // 预警时段行也是卡片：与外层一样走 NexioUI Card + SoftGlass G2 连续圆角，
    // 不另造背景块。抬高一级语义色以区分内外层。
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        colors = CardDefaults.defaultColors(color = NexioTheme.colorScheme.surfaceContainerHighest)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                NexioText(
                    window.hourLabel,
                    style = NexioTheme.textStyles.subtitle,
                    color = NexioTheme.colorScheme.onSurfaceContainer
                )
                NexioText(
                    "${window.weekdayLabel} · 权重 ${window.score}",
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariant
                )
            }
            NexioText(
                "预警 ${leadLabel(window)}",
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.primary
            )
        }
    }
}

private fun leadLabel(window: RiskWindow): String {
    val startMinute = window.startHour * 60 - 30
    val normalized = (startMinute + 24 * 60) % (24 * 60)
    return "%02d:%02d".format(normalized / 60, normalized % 60)
}

@Composable
private fun ConfidenceBadge(confidence: Confidence) {
    val color = when (confidence) {
        Confidence.LOW -> NexioTheme.colorScheme.onSurfaceVariant
        Confidence.MEDIUM, Confidence.HIGH -> NexioTheme.colorScheme.primary
    }
    NexioText(
        "置信度 ${confidence.label}",
        style = NexioTheme.textStyles.footnote1,
        color = color
    )
}

@Composable
private fun WeekdayCard(profile: RiskProfile) {
    Card(modifier = Modifier.fillMaxWidth(), insideMargin = AppCardPadding) {
        NexioText(
            "星期分布",
            style = NexioTheme.textStyles.subtitle,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        NexioText(
            "日结类目只记到「哪一天」，不记时刻 —— 所以这里按星期统计，不画小时。",
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary
        )
        Spacer(Modifier.height(14.dp))

        val totals = (0 until 7).map { day ->
            (0 until 24).sumOf { hour -> profile.weightAt(day, hour) }
        }
        val max = totals.maxOrNull()?.coerceAtLeast(1) ?: 1

        if (totals.all { it == 0 }) {
            NexioText(
                "还没有权重。按一次「我现在想做」，或者记一次「今天失控了」。",
                style = NexioTheme.textStyles.body2,
                color = NexioTheme.colorScheme.onSurfaceVariant
            )
        } else {
            totals.forEachIndexed { day, weight ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NexioText(
                        RiskWindow.WEEKDAY_NAMES[day],
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceContainer,
                        modifier = Modifier.width(44.dp)
                    )
                    LinearProgressIndicator(
                        progress = weight.toFloat() / max,
                        modifier = Modifier.weight(1f).height(8.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    NexioText(
                        "$weight",
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeatTableCard(profile: RiskProfile) {
    Card(modifier = Modifier.fillMaxWidth(), insideMargin = AppCardPadding) {
        NexioText(
            "小时 × 星期",
            style = NexioTheme.textStyles.subtitle,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        NexioText(
            "颜色越深，那个时刻留下的样本越多。",
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary
        )
        Spacer(Modifier.height(14.dp))

        val names = RiskWindow.WEEKDAY_NAMES
        for (day in 0 until 7) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 1.5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NexioText(
                    names[day].removePrefix("周"),
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                for (hour in 0 until 24) {
                    HeatCell(
                        weight = profile.weightAt(day, hour),
                        peak = profile.peakWeight,
                        modifier = Modifier
                            .weight(1f)
                            .height(11.dp)
                            .padding(horizontal = 1.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(20.dp))
            listOf("0", "6", "12", "18", "23").forEachIndexed { index, label ->
                NexioText(
                    label,
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.weight(1f)
                )
                if (index == 4) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HeatCell(weight: Int, peak: Int, modifier: Modifier = Modifier) {
    val ratio = if (peak <= 0) 0f else weight.toFloat() / peak
    val color = if (weight <= 0) HeatEmpty else heatColor(ratio)
    Box(modifier.continuousClip(2.dp).continuousBackground(color, 2.dp))
}

@Composable
private fun FactorCard(triggers: List<Pair<String, Int>>, places: List<Pair<String, Int>>) {
    if (triggers.isEmpty() && places.isEmpty()) return

    Card(modifier = Modifier.fillMaxWidth(), insideMargin = AppCardPadding) {
        NexioText(
            "触发因素",
            style = NexioTheme.textStyles.subtitle,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        BarGroup(triggers)
        if (places.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(modifier = Modifier.padding(horizontal = 4.dp))
            Spacer(Modifier.height(16.dp))
            NexioText(
                "地点",
                style = NexioTheme.textStyles.subtitle,
                color = NexioTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            BarGroup(places)
        }
    }
}

@Composable
private fun BarGroup(items: List<Pair<String, Int>>) {
    val max = items.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
    items.forEach { (label, count) ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NexioText(
                label,
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceContainer,
                modifier = Modifier.width(64.dp)
            )
            LinearProgressIndicator(
                progress = count.toFloat() / max,
                modifier = Modifier.weight(1f).height(6.dp)
            )
            Spacer(Modifier.width(10.dp))
            NexioText(
                "$count",
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(20.dp)
            )
        }
    }
}

@Composable
private fun TimelineCard(
    relapses: List<RelapseEntity>,
    dailyMode: Boolean,
    today: Long,
    amendableFrom: Long,
    dayAmended: Set<Long>,
    onEditTime: (RelapseEntity) -> Unit,
    onOutOfWindow: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 6.dp)) {
            NexioText(
                if (dailyMode) "失控的日子" else "破戒时间线",
                style = NexioTheme.textStyles.subtitle,
                color = NexioTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            NexioText(
                when {
                    relapses.isEmpty() -> "还没有记录。"
                    dailyMode -> "只读。日结类目一天一条，记的是「哪一天」，不是几点几分。"
                    else -> "点一条可以改发生时间，最多往回 ${DayCut.EDIT_WINDOW_DAYS} 天。" +
                        "写的是表盘上的时刻；凌晨 04:00 前的算前一晚，会标「算前夜」。" +
                        "改过日期的标「改期」，改动都写进记录链。"
                },
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary
            )
        }

        relapses.take(30).forEachIndexed { index, row ->
            if (index > 0) {
                HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp))
            }
            val inWindow = !dailyMode && DayCut.dayIndexOf(row.occurredAt) >= amendableFrom
            RelapseRow(
                row = row,
                dailyMode = dailyMode,
                dayAmended = row.id in dayAmended,
                showsChevron = inWindow,
                onClick = when {
                    dailyMode -> null
                    inWindow -> ({ onEditTime(row) })
                    else -> onOutOfWindow
                }
            )
        }

        if (relapses.size > 30) {
            NexioText(
                "只显示最近 30 条，共 ${relapses.size} 条。",
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(18.dp)
            )
        } else {
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun RelapseRow(
    row: RelapseEntity,
    dailyMode: Boolean,
    dayAmended: Boolean,
    showsChevron: Boolean,
    onClick: (() -> Unit)?
) {
    val zoned = Instant.ofEpochMilli(row.occurredAt).atZone(ZoneId.systemDefault())
    val nightIndex = DayCut.dayIndexOf(row.occurredAt)
    val date = if (dailyMode) DayCut.localDateOf(nightIndex) else zoned.toLocalDate()
    val beforeCut = !dailyMode && nightIndex != date.toEpochDay()
    val weekday = "周" + listOf("一", "二", "三", "四", "五", "六", "日")[date.dayOfWeek.value - 1]
    val time = "%02d:%02d".format(zoned.hour, zoned.minute)
    val tags = parseTags(row.triggerTags).joinToString(" · ")

    BasicComponent(
        insideMargin = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        onClick = onClick,
        onClickLabel = when {
            onClick == null -> null
            showsChevron -> "改发生时间"
            else -> "超出可改范围"
        },
        endActions = if (row.backfilled || dayAmended || showsChevron || beforeCut) {
            {
                if (row.backfilled) {
                    NexioText(
                        "补写",
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (dayAmended) {
                    if (row.backfilled) Spacer(Modifier.width(6.dp))
                    NexioText(
                        "改期",
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.primary
                    )
                }
                if (beforeCut) {
                    if (row.backfilled || dayAmended) Spacer(Modifier.width(6.dp))
                    NexioText(
                        "算前夜",
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (showsChevron) {
                    if (row.backfilled || dayAmended || beforeCut) Spacer(Modifier.width(6.dp))
                    Image(
                        imageVector = ChevronForwardIcon,
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(NexioTheme.colorScheme.onSurfaceVariantActions),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        } else {
            null
        }
    ) {
        NexioText(
            "${date.monthValue} 月 ${date.dayOfMonth} 日 · $weekday" +
                if (dailyMode) "" else " $time",
            style = NexioTheme.textStyles.subtitle,
            color = NexioTheme.colorScheme.onSurfaceContainer
        )
        Column {
            if (tags.isNotEmpty()) {
                Spacer(Modifier.height(3.dp))
                NexioText(
                    "$tags · ${row.contextTag}",
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(3.dp))
            NexioText(
                row.note,
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private val ChevronForwardIcon: ImageVector get() = NexioIcons.ChevronForward
