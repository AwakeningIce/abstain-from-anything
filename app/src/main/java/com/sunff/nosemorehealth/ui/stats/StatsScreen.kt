package com.sunff.nosemorehealth.ui.stats

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sunff.nosemorehealth.data.RelapseEntity
import com.sunff.nosemorehealth.data.parseTags
import com.sunff.nosemorehealth.domain.Confidence
import com.sunff.nosemorehealth.domain.DayCut
import com.sunff.nosemorehealth.domain.RiskProfile
import com.sunff.nosemorehealth.domain.RiskWindow
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

private val CardInside = PaddingValues(18.dp)

/**
 * 统计页。
 *
 * 这一页原来是一整条长滚：预警画像 → 分布 → 触发因素 → 时间线，三屏才能到底。
 * 现在拆成两个 tab：**画像**（结论 + 分布 + 因素）与 **记录**（破戒明细）。
 * 拆的理由不是好看，是这两件事的读法不一样 —— 画像是「看一眼就走的结论」，
 * 记录是「要往下找的明细」，混在一条滚里，找明细就得先滚过三张卡。
 *
 * 那条「画像 / 记录」的分段控件**不在这里画**：它是顶栏的一部分（`bottomContent`），
 * 由 `RootScreen` 跟着顶栏一起画。这里只负责剩下的一半 —— 内容区。
 *
 * @param timelineScrollState 「记录」那一半的滚动位置。两条分开记：切回来还是原来那屏。
 * @param statsTab 当前选中的子页签（0 = 画像，1 = 记录），由 `RootScreen` 保管，
 *   因为顶栏里的那条控件要用它。
 * @param headerBlock 顶栏里那一段分段控件占的高度。本页内容要从它下面开始，
 *   而 `RootScreen` 给的 `topPadding` 已经把它减掉了。
 */
@Composable
fun StatsScreen(
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
    scrollState: ScrollState = rememberScrollState(),
    timelineScrollState: ScrollState = rememberScrollState(),
    statsTab: Int = 0,
    onStatsTabChange: (Int) -> Unit = {},
    headerBlock: Dp = 0.dp,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 0.dp,
    // 滚动内容的最小高度。由 `RootScreen` 传视口高度 + 24dp 进来。
    //
    // 为什么需要：`verticalScroll` 的滚动余量是「内容高 − 视口高」。内容不足一屏时
    // 余量是 0，拖动整段被丢弃 —— 页面看着是死的（不滚、也不回弹），
    // 和内容较长的设置页完全是两种手感。补一点余量之后拖动会被交给 overscroll，
    // 短页面也能像长页面那样有拉伸回弹。
    minContentHeight: Dp = 0.dp,
) {
    val vm: StatsViewModel = viewModel()
    val ui by vm.ui.collectAsState()

    // 正在改时刻的那一条。为 null 就是没开面板。
    var editing by remember { mutableStateOf<RelapseEntity?>(null) }

    // 超出 3 天窗口的条目点不动时，用它说一句原因 —— 默默没反应最糟。
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Box(modifier.fillMaxSize()) {

        // 两半各是一条独立的长滚，切换时横向平移；两边的阅读位置互不干扰。
        AnimatedContent(
            targetState = statsTab,
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (
                    slideInHorizontally(tween(240)) { w -> dir * w } togetherWith
                        slideOutHorizontally(tween(240)) { w -> -dir * w }
                    )
            },
            modifier = Modifier.fillMaxSize().clipToBounds(),
            label = "statsTab"
        ) { which ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(if (which == 0) scrollState else timelineScrollState)
                    .heightIn(min = minContentHeight)
                    .padding(horizontal = 16.dp)
            ) {
                // 顶栏留白 + 顶栏里那段分段控件的高度：内容起点落在它下面，
                // 滚起来才会从玻璃底下穿过去。
                Spacer(Modifier.height(topPadding + headerBlock + 12.dp))

                when (which) {
                    0 -> {
                        RiskSummaryCard(ui.profile, ui.dailyMode)

                        Spacer(Modifier.height(16.dp))

                        // 日结类目的「失控了」没记时刻，24 列的小时网格会把"按下按钮的时间"
                        // 画成"发生的时刻"——那是编出来的精度。换成星期分布。
                        if (ui.dailyMode) WeekdayCard(ui.profile) else HeatTableCard(ui.profile)

                        Spacer(Modifier.height(16.dp))

                        FactorCard(ui.triggers, ui.places)
                    }

                    else -> TimelineCard(
                        relapses = ui.relapses,
                        dailyMode = ui.dailyMode,
                        today = ui.today,
                        amendableFrom = ui.amendableFrom,
                        dayAmended = ui.dayAmended,
                        onEditTime = { editing = it },
                        onOutOfWindow = {
                            scope.launch {
                                snackbar.showSnackbar("只能改最近 ${DayCut.EDIT_WINDOW_DAYS} 天的记录。")
                            }
                        }
                    )
                }

                Spacer(Modifier.height(28.dp + bottomPadding))
            }
        }

        // 提示条浮在内容之上。本页的 Box 一直铺到屏幕底边（Scaffold 没有替
        // 底栏裁内容），所以这里要自己让出胶囊的高度，否则会被底栏压住半截。
        SnackbarHost(
            state = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 16.dp, end = 16.dp, bottom = bottomPadding + 12.dp)
        )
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
    GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = CardInside) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "预警画像",
                style = MiuixTheme.textStyles.subtitle,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant
            )
            Spacer(Modifier.weight(1f))
            ConfidenceBadge(profile.confidence)
        }

        Spacer(Modifier.height(12.dp))

        if (profile.isEmpty) {
            Text(
                "还没有样本。按一次「我有点想」，哪怕最后忍住了，也算一条。",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant
            )
        } else {
            Text(
                "${profile.samples} 个样本 · 权重 ${profile.totalWeight}",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant
            )
            Spacer(Modifier.height(12.dp))

            if (profile.windows.isEmpty()) {
                Text(
                    "小时分布还不集中，暂时给不出时段。",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceContainerVariant
                )
            } else {
                profile.windows.forEach { window ->
                    WindowRow(window)
                    Spacer(Modifier.height(8.dp))
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = when (profile.confidence) {
                    Confidence.LOW -> "样本不足 5 个，暂不使用统计结果，预警走你手设的两个时间点。"
                    Confidence.MEDIUM -> "样本够算出时段了，但仍在累积。出现偏差时告诉你去调，不自动改。"
                    Confidence.HIGH -> "样本已足够，预警按上面的时段提前 30 分钟。"
                },
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant
            )

            if (dailyMode) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "这一类是整天记账，「失控了」按下的时刻不等于发生时刻；" +
                        "所以时段主要来自「我现在想做」那几次记录。",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceContainerVariant.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
private fun WindowRow(window: RiskWindow) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MiuixTheme.colorScheme.surfaceContainerHighest)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                window.hourLabel,
                style = MiuixTheme.textStyles.subtitle,
                color = MiuixTheme.colorScheme.onSurfaceContainer
            )
            Text(
                "${window.weekdayLabel} · 权重 ${window.score}",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant
            )
        }
        Text(
            "预警 ${leadLabel(window)}",
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.primary
        )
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
        Confidence.LOW -> MiuixTheme.colorScheme.onSurfaceContainerVariant
        Confidence.MEDIUM -> MiuixTheme.colorScheme.primary
        Confidence.HIGH -> MiuixTheme.colorScheme.primary
    }
    Text(
        "置信度 ${confidence.label}",
        style = MiuixTheme.textStyles.footnote2,
        color = color
    )
}

@Composable
private fun WeekdayCard(profile: RiskProfile) {
    GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = CardInside) {
        Text(
            "星期分布",
            style = MiuixTheme.textStyles.subtitle,
            color = MiuixTheme.colorScheme.onSurfaceContainerVariant
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "日结类目只记到「哪一天」，不记时刻 —— 所以这里按星期统计，不画小时。",
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceContainerVariant.copy(alpha = 0.8f)
        )
        Spacer(Modifier.height(14.dp))

        val totals = (0 until 7).map { day ->
            (0 until 24).sumOf { hour -> profile.weightAt(day, hour) }
        }
        val max = totals.maxOrNull()?.coerceAtLeast(1) ?: 1

        if (totals.all { it == 0 }) {
            Text(
                "还没有权重。按一次「我现在想做」，或者记一次「今天失控了」。",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant
            )
        } else {
            totals.forEachIndexed { day, weight ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        RiskWindow.WEEKDAY_NAMES[day],
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceContainer,
                        modifier = Modifier.width(44.dp)
                    )
                    LinearProgressIndicator(
                        progress = { weight.toFloat() / max },
                        modifier = Modifier
                            .weight(1f)
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "$weight",
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                        modifier = Modifier.width(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeatTableCard(profile: RiskProfile) {
    GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = CardInside) {
        Text(
            "小时 × 星期",
            style = MiuixTheme.textStyles.subtitle,
            color = MiuixTheme.colorScheme.onSurfaceContainerVariant
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "颜色越深，那个时刻留下的样本越多。",
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceContainerVariant.copy(alpha = 0.8f)
        )
        Spacer(Modifier.height(14.dp))

        val names = RiskWindow.WEEKDAY_NAMES
        for (day in 0 until 7) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 1.5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    names[day].removePrefix("周"),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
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
                Text(
                    label,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceContainerVariant.copy(alpha = 0.6f),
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
    val color = when {
        weight <= 0 -> MiuixTheme.colorScheme.outline.copy(alpha = 0.35f)
        else -> MiuixTheme.colorScheme.primary.copy(alpha = 0.16f + 0.74f * ratio)
    }
    Box(
        modifier
            .clip(RoundedCornerShape(2.dp))
            .background(color)
    )
}

@Composable
private fun FactorCard(triggers: List<Pair<String, Int>>, places: List<Pair<String, Int>>) {
    if (triggers.isEmpty() && places.isEmpty()) return

    GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = CardInside) {
        Text(
            "触发因素",
            style = MiuixTheme.textStyles.subtitle,
            color = MiuixTheme.colorScheme.onSurfaceContainerVariant
        )
        Spacer(Modifier.height(12.dp))
        BarGroup(triggers)
        if (places.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(
                color = MiuixTheme.colorScheme.dividerLine,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(16.dp))
            Text(
                "地点",
                style = MiuixTheme.textStyles.subtitle,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                label,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceContainer,
                modifier = Modifier.width(64.dp)
            )
            LinearProgressIndicator(
                progress = { count.toFloat() / max },
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )
            Spacer(Modifier.width(10.dp))
            Text(
                "$count",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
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
    GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 6.dp)) {
            Text(
                if (dailyMode) "失控的日子" else "破戒时间线",
                style = MiuixTheme.textStyles.subtitle,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                when {
                    relapses.isEmpty() -> "还没有记录。"
                    dailyMode -> "只读。日结类目一天一条，记的是「哪一天」，不是几点几分。"
                    else -> "点一条可以改发生时间，最多往回 ${DayCut.EDIT_WINDOW_DAYS} 天。" +
                        "写的是表盘上的时刻；凌晨 04:00 前的算前一晚，会标「算前夜」。" +
                        "改过日期的标「改期」，改动都写进记录链。"
                },
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant.copy(alpha = 0.8f)
            )
        }

        relapses.take(30).forEachIndexed { index, row ->
            if (index > 0) {
                HorizontalDivider(
                    color = MiuixTheme.colorScheme.dividerLine,
                    modifier = Modifier.padding(horizontal = 18.dp)
                )
            }
            // 窗口外的条目仍然可点，但只弹一句原因 —— 点了没任何反应最糟。
            val inWindow = !dailyMode && DayCut.dayIndexOf(row.occurredAt) >= amendableFrom
            RelapseRow(
                row = row,
                dailyMode = dailyMode,
                dayAmended = row.id in dayAmended,
                showsChevron = inWindow,
                onClick = when {
                    dailyMode -> null
                    inWindow -> ({ onEditTime(row) })
                    else -> ({ onOutOfWindow() })
                }
            )
        }

        if (relapses.size > 30) {
            Text(
                "只显示最近 30 条，共 ${relapses.size} 条。",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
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
    // 日结记录记的是「哪一天」，用切日；事件记录写的是**表盘上的时刻**，用日历日 ——
    // 12 日 01:00 就得写 12 日，写 11 日是错的（这一天差着 24 小时）。
    val date = if (dailyMode) DayCut.localDateOf(nightIndex) else zoned.toLocalDate()
    // 但「算哪一夜」仍是切日说了算：热力图标的、天数算的都是前一夜，这里给个记号。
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
                    Text(
                        "补写",
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceContainerVariant
                    )
                }
                // 改了日期就得留痕：分不清「当时记的」和「后来改的」，这条时间线就没有证据力了。
                if (dayAmended) {
                    if (row.backfilled) Spacer(Modifier.width(6.dp))
                    Text(
                        "改期",
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.primary
                    )
                }
                if (beforeCut) {
                    if (row.backfilled || dayAmended) Spacer(Modifier.width(6.dp))
                    Text(
                        "算前夜",
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceContainerVariant
                    )
                }
                if (showsChevron) {
                    if (row.backfilled || dayAmended || beforeCut) Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = MiuixIcons.Symbol.ChevronForward.toImageVector(),
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        } else {
            null
        }
    ) {
        Text(
            // 日结记录的时刻只代表"按下按钮的时间"，写出来会被当成发生时刻。
            "${date.monthValue} 月 ${date.dayOfMonth} 日 · $weekday" +
                if (dailyMode) "" else " $time",
            style = MiuixTheme.textStyles.subtitle,
            color = MiuixTheme.colorScheme.onSurfaceContainer
        )
        Column {
            if (tags.isNotEmpty()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    "$tags · ${row.contextTag}",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceContainerVariant
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                row.note,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
