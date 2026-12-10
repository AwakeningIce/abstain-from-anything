package com.sunff.nosemorehealth.ui.profile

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sunff.nosemorehealth.data.Graph
import com.sunff.nosemorehealth.data.ProfileEntity
import com.sunff.nosemorehealth.domain.DayState
import com.sunff.nosemorehealth.domain.TrackStats
import com.sunff.nosemorehealth.ui.theme.Scar
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val CardInside = PaddingValues(18.dp)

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

    // 这一屏没有底部导航（RootScreen 在进详情页之前就 return 了），
    // 顶栏是唯一的浮层。它要"看见"下面滚过去的内容，所以内容仍然挂一层记录，
    // 而且不能用 Scaffold 的 innerPadding 把内容挡在顶栏下面 —— 那样玻璃采到的
    // 永远是页面底色，等于在磨砂玻璃后面贴了一张纯色纸。
    // 做法是把顶部内边距塞进滚动内容里（跟着内容一起滚走），内容就能从顶栏底下穿过。
    val backdrop = rememberLayerBackdrop(
        backgroundColor = MiuixTheme.colorScheme.surface
    )
    val scrollState = rememberScrollState()

    Scaffold(
        containerColor = MiuixTheme.colorScheme.surface,
        topBar = {
            GlassTopAppBar(
                title = "历史档案",
                backdrop = backdrop,
                // 这一屏自己已经用 displayName 当大标题了，顶栏再展开一次大标题
                // 就是两个标题叠在一起。所以固定紧凑态。
                expandable = false,
                isContentScrolled = scrollState.canScrollBackward,
                progressiveBlur = true,
                navigationIcon = {
                    GlassIconButton(onClick = onBack) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.ChevronBackward.toImageVector(),
                            contentDescription = "返回",
                            tint = MiuixTheme.colorScheme.onSurface
                        )
                    }
                }
            )
        }
    ) { inner ->
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
        ) {
            val p = profile
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    // padding 在 verticalScroll 内侧：这段留白会随内容一起滚走，
                    // 于是滚动时内容能从顶栏下面穿过去。
                    .padding(top = inner.calculateTopPadding())
                    .padding(horizontal = 16.dp)
            ) {
                if (p == null || stats == null) {
                    Spacer(Modifier.height(40.dp))
                    Text(
                        "这一段找不到了。",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onBackgroundVariant,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    return@Column
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    p.displayName,
                    style = MiuixTheme.textStyles.title1,
                    color = MiuixTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "${dateOf(p.startedAt)} → ${p.endedAt?.let { dateOf(it) } ?: "现在"} · " +
                        outcomeLabel(p.outcome, p.endedAt != null),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )

                // 导入的档案要说清楚它凭什么可信：本机只认得那个链头，认不得逐条内容。
                if (p.isImported) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "从备份导入 · 源链头 ${p.sourceHead?.take(10) ?: "—"}…\n" +
                            "这一段的明细不在本机记录链上：本机能对账的只有导入时那个链头。",
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onBackgroundVariant,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }

                if (!p.endReason.isNullOrBlank()) {
                    Spacer(Modifier.height(16.dp))
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = CardInside
                    ) {
                        Text(
                            "为什么结束",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceContainerVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            p.endReason,
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceContainer
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                val s = stats!!
                GlassCard(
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

                Spacer(Modifier.height(16.dp))
                Text(
                    "这一段已封存：记录只能看，不能改也不能删。",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )

                Spacer(Modifier.height(18.dp))
                MiniHeatmap(s)

                Spacer(Modifier.height(28.dp))
                Spacer(Modifier.height(inner.calculateBottomPadding()))
            }
        }
    }
}

@Composable
private fun BigStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MiuixTheme.textStyles.title2,
            color = MiuixTheme.colorScheme.onSurfaceContainer
        )
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceContainerVariant
        )
    }
}

@Composable
private fun MiniHeatmap(stats: TrackStats) {
    val cells = stats.cells
    val cleanColor = MiuixTheme.colorScheme.primary.copy(alpha = 0.55f)
    val unconfirmedColor = MiuixTheme.colorScheme.surfaceContainerHighest
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        cells.chunked(7).forEach { week ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { cell ->
                    val color = when (cell.state) {
                        DayState.CLEAN -> cleanColor
                        DayState.RELAPSE -> Scar
                        DayState.UNCONFIRMED -> unconfirmedColor
                        // 没有记录的那天画成页面底色，等于留空。
                        DayState.BLANK -> MiuixTheme.colorScheme.surface
                    }
                    Box(
                        Modifier
                            .size(16.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(color)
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
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Spacer(Modifier.size(5.dp))
        Text(
            label,
            style = MiuixTheme.textStyles.footnote2,
            fontSize = 10.sp,
            color = MiuixTheme.colorScheme.onBackgroundVariant
        )
    }
}
