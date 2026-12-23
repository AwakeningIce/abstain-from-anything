package com.sunff.nosemorehealth.ui.profile

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.navstack.LocalContentFrozen
import com.haooz.nexioui.navstack.LocalPageVisible
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.sunff.nosemorehealth.data.Graph
import com.sunff.nosemorehealth.data.ProfileEntity
import com.sunff.nosemorehealth.domain.DayState
import com.sunff.nosemorehealth.domain.TrackStats
import com.sunff.nosemorehealth.ui.theme.AppCardPadding
import com.sunff.nosemorehealth.ui.theme.AppCardSpacing
import com.sunff.nosemorehealth.ui.theme.CellClean
import com.sunff.nosemorehealth.ui.theme.LocalPageBackdrop
import com.sunff.nosemorehealth.ui.theme.PageHorizontalPadding
import com.sunff.nosemorehealth.ui.theme.Scar

/**
 * 已结束档案的只读视图。
 *
 * 「只读」不是懒得做编辑：这一段已经封存，天数与热力图都按结束那天定格，
 * 和主数据同一套规则 —— 能改就能洗白。
 */
@Composable
fun ProfileDetailScreen(profileId: Long, onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { Graph.repo(context) }
    var profile by remember { mutableStateOf<ProfileEntity?>(null) }
    var stats by remember { mutableStateOf<TrackStats?>(null) }

    LaunchedEffect(profileId) {
        val p = repo.profileById(profileId)
        profile = p
        stats = p?.let { repo.statsOf(it) }
    }

    // 二级页由 NexioNavStack 管理返回手势与融球分组，这里只建本页采样层与 Scaffold 弹层宿主（§10.4）。
    val backdrop = rememberLayerBackdrop()
    val scrollBehavior = rememberSharedScrollBehavior()
    val scrollState = rememberScrollState()
    val pageVisible = LocalPageVisible.current
    val contentFrozen = LocalContentFrozen.current

    CompositionLocalProvider(LocalPageBackdrop provides backdrop) {
        val topPadding = topBarContentTopPadding(scrollBehavior)
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = NexioTheme.colorScheme.surface,
            topBar = {
                ProgressiveBlurTopBar(
                    backdrop = backdrop,
                    height = topPadding,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CollapsibleTopAppBar(
                        title = "历史档案",
                        showLargeTitle = false,
                        scrollBehavior = scrollBehavior,
                        startAction = { alpha, _ ->
                            IconButton(
                                onClick = onBack,
                                backdrop = backdrop,
                                icon = NexioIcons.ChevronBackward,
                                contentDescription = "返回",
                                backdropAlpha = alpha
                            )
                        }
                    )
                }
            }
        ) { inner ->
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop, alwaysRecord = pageVisible && !contentFrozen)) {
                Box(Modifier.fillMaxSize().background(NexioTheme.colorScheme.surface))
                // 补足滚动内容高度，保证不足一屏时也能进入全局弹簧回弹。
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val minContentHeight = maxHeight + 80.dp
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .scrollEdge(scrollState, scrollBehavior, overscroll = false)
                            .scrollEndHaptic()
                            .padding(bottom = inner.calculateBottomPadding())
                            .padding(horizontal = PageHorizontalPadding)
                    ) {
                        Column(Modifier.fillMaxWidth().heightIn(min = minContentHeight)) {
                val p = profile
                if (p == null || stats == null) {
                    Spacer(Modifier.height(40.dp + topPadding))
                    NexioText(
                        "这一段找不到了。",
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                    )
                    return@Column
                }

                Spacer(Modifier.height(12.dp + topPadding))
                NexioText(
                    p.displayName,
                    style = NexioTheme.textStyles.title1,
                    color = NexioTheme.colorScheme.onBackground,
                    modifier = Modifier
                )
                Spacer(Modifier.height(6.dp))
                NexioText(
                    "${dateOf(p.startedAt)} → ${p.endedAt?.let { dateOf(it) } ?: "现在"} · " +
                        outcomeLabel(p.outcome, p.endedAt != null),
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                )

                // 导入的档案要说清楚它凭什么可信：本机只认得那个链头，认不得逐条内容。
                if (p.isImported) {
                    Spacer(Modifier.height(8.dp))
                    NexioText(
                        "从备份导入 · 源链头 ${p.sourceHead?.take(10) ?: "—"}…\n" +
                            "这一段的明细不在本机记录链上：本机能对账的只有导入时那个链头。",
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                    )
                }

                if (!p.endReason.isNullOrBlank()) {
                    Spacer(Modifier.height(AppCardSpacing))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = AppCardPadding
                    ) {
                        NexioText(
                            "为什么结束",
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        NexioText(
                            p.endReason,
                            style = NexioTheme.textStyles.body2,
                            color = NexioTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(Modifier.height(AppCardSpacing))

                val s = stats!!
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(vertical = 18.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        BigStat("${s.longestDays}", "最长")
                        BigStat("${s.last30Count}", "结束前 30 天")
                        BigStat("${s.totalCount}", "累计破戒")
                    }
                }

                Spacer(Modifier.height(AppCardSpacing))
                NexioText(
                    "这一段已封存：记录只能看，不能改也不能删。",
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                )

                Spacer(Modifier.height(18.dp))
                MiniHeatmap(s)

                Spacer(Modifier.height(28.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BigStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        NexioText(
            value,
            style = NexioTheme.textStyles.title2,
            color = NexioTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(4.dp))
        NexioText(
            label,
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MiniHeatmap(stats: TrackStats) {
    val cells = stats.cells
    val cleanColor = CellClean
    val unconfirmedColor = NexioTheme.colorScheme.surfaceContainerHighest
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        cells.chunked(7).forEach { week ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { cell ->
                    val color = when (cell.state) {
                        DayState.CLEAN -> cleanColor
                        DayState.RELAPSE -> Scar
                        DayState.UNCONFIRMED -> unconfirmedColor
                        // 没有记录的那天画成页面底色，等于留空。
                        DayState.BLANK -> NexioTheme.colorScheme.surface
                    }
                    Box(
                        Modifier
                            .size(16.dp)
                            .continuousBackground(color, 4.dp)
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        LegendDot(cleanColor, "度过")
        LegendDot(Scar, "破戒")
        LegendDot(unconfirmedColor, "未确认")
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(8.dp)
                .continuousBackground(color, 2.dp)
        )
        Spacer(Modifier.size(5.dp))
        NexioText(
            label,
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )
    }
}
