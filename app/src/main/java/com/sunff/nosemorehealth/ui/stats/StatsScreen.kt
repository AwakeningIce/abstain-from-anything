package com.sunff.nosemorehealth.ui.stats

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.theme.MiuixTheme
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
 * @param backdrop 由 `RootScreen` 传下来的内容记录层，给顶部的玻璃 tab 采样用。
 *   传 null 时 tab 退化成不带模糊的胶囊（描边与投影仍在）。
 */
@Composable
fun StatsScreen(
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
    scrollState: ScrollState = rememberScrollState(),
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 0.dp
) {
    val vm: StatsViewModel = viewModel()
    val ui by vm.ui.collectAsState()

    var tab by rememberSaveable { mutableIntStateOf(0) }

    // `GlassSegmentedTabRow` 的 backdrop 不接受 null（`GlassTabRow` 收可空）。
    // 调用方没传时拿一个空的采样层顶上：玻璃材质退回轨道底色，
    // 指示块、描边、弹簧动画都还在，不会因为空指针崩。
    val emptyBackdrop = rememberLayerBackdrop()

    Column(modifier.fillMaxSize()) {
        // 顶栏那份留白加在最前面（不在滚动里）：这一屏的 tab 行是钉住的，
        // 内容在它下面那个独立的滚动区里滚，没有东西会从顶栏底下穿过去。
        Spacer(Modifier.height(topPadding))

        // tab 行钉在页面顶上，自己占一行；内容在它下面的独立滚动区里滚。
        //
        // 试过让它浮在滚动内容上（内容从轨道底下穿过），不行：玻璃只覆盖轨道本身，
        // 两侧的缝里，底下的文字是**清楚地**露出来的 —— 玻璃没模糊，因为采样的是
        // "它自己所在的那一层"，正录着，采不到。要在漂浮态下好看，得给它垫一条
        // 通栏玻璃带（`GlassTopAppBar` 的 bottomContent 就是这么做的）。
        //
        // 这一屏不做那条带：顶栏已经有一条「统计」了，再加一条浮带，屏幕上三分之一全是壳。
        // 固定成一行之后，没有任何东西从它下面过，模糊是名义上的 —— 留的是分段轨道、
        // 内缩指示块、描边、投影和切换时的弹簧动画，这几样是这套控件真正看得见的部分。
        //
        // 用的是分段款而不是普通的 `GlassTabRow`：两个互斥选项，语义上就是「二选一」，
        // 分段控件的指示块内缩在轨道里、带 8dp 的段间距，读起来是"当前选了哪个"，
        // 而不是"下面还有几页"。
        GlassSegmentedTabRow(
            tabs = listOf("画像", "记录"),
            selectedIndex = tab,
            onSelect = { tab = it },
            backdrop = backdrop ?: emptyBackdrop,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 10.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(16.dp))

            when (tab) {
                0 -> {
                    RiskSummaryCard(ui.profile, ui.dailyMode)

                    Spacer(Modifier.height(16.dp))

                    // 日结类目的「失控了」没记时刻，24 列的小时网格会把"按下按钮的时间"
                    // 画成"发生的时刻"——那是编出来的精度。换成星期分布。
                    if (ui.dailyMode) WeekdayCard(ui.profile) else HeatTableCard(ui.profile)

                    Spacer(Modifier.height(16.dp))

                    FactorCard(ui.triggers, ui.places)
                }

                else -> TimelineCard(ui.relapses, ui.dailyMode)
            }

            Spacer(Modifier.height(28.dp + bottomPadding))
        }
    }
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
private fun TimelineCard(relapses: List<RelapseEntity>, dailyMode: Boolean) {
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
                    else -> "只读。没有编辑和删除入口——这是刻意的。"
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
            RelapseRow(row, dailyMode)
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
private fun RelapseRow(row: RelapseEntity, dailyMode: Boolean) {
    val zoned = Instant.ofEpochMilli(row.occurredAt).atZone(ZoneId.systemDefault())
    val date = DayCut.localDateOf(DayCut.dayIndexOf(row.occurredAt))
    val weekday = "周" + listOf("一", "二", "三", "四", "五", "六", "日")[date.dayOfWeek.value - 1]
    val time = "%02d:%02d".format(zoned.hour, zoned.minute)
    val tags = parseTags(row.triggerTags).joinToString(" · ")

    BasicComponent(
        insideMargin = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        endActions = if (row.backfilled) {
            {
                Text(
                    "补写",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceContainerVariant
                )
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
