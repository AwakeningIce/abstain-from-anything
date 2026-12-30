package com.sunff.nosemorehealth.ui.settings

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Alarm
import com.haooz.nexioui.icon.extended.Backup
import com.haooz.nexioui.icon.extended.Info
import com.haooz.nexioui.icon.extended.Messages
import com.haooz.nexioui.icon.extended.Recent
import com.haooz.nexioui.icon.extended.Tasks
import com.haooz.nexioui.icon.extended.Theme
import com.haooz.nexioui.icon.extended.Update
import com.haooz.nexioui.icon.extended.WorldClock
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.sunff.nosemorehealth.BuildConfig
import com.sunff.nosemorehealth.domain.Quotes
import com.sunff.nosemorehealth.ui.AppViewModel
import com.sunff.nosemorehealth.ui.theme.AccentLabels
import com.sunff.nosemorehealth.ui.theme.AppCardSpacing
import com.sunff.nosemorehealth.ui.theme.MaterialLevelLabels
import com.sunff.nosemorehealth.ui.theme.PageHorizontalPadding

/** 分类图标底色：与参考图同一组彩色圆角方块，深色底下压一档饱和度。 */
private val TileBlue = Color(0xFF3B82F6)
private val TilePurple = Color(0xFF8B5CF6)
private val TileGreen = Color(0xFF22C55E)
private val TileCoral = Color(0xFFEF4444)
private val TileSlate = Color(0xFF6B7280)
private val TileAmber = Color(0xFFF59E0B)

private val BadgeFill = Color(0xFF3B82F6).copy(alpha = 0.20f)
private val BadgeText = Color(0xFF93C5FD)

/** 行高 64dp：40dp 图标块 + 上下各 12dp，与库内 BasicComponent 的 56dp 最小行高兼容。 */
private val RowMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
private val IconTileSize = 40.dp
private val IconTileRadius = 12.dp
private val IconGlyphSize = 22.dp

internal data class SettingEntry(
    val title: String,
    val icon: ImageVector,
    val tint: Color,
    val onClick: () -> Unit,
    val summary: String? = null,
    val value: String? = null,
    val badge: String? = null,
    val keywords: String = ""
)

internal data class SettingGroup(val entries: List<SettingEntry>)

internal fun filterGroups(groups: List<SettingGroup>, q: String): List<SettingGroup> {
    val keyword = q.trim()
    if (keyword.isEmpty()) return groups
    return groups.mapNotNull { group ->
        val matched = group.entries.filter { entry ->
            listOfNotNull(entry.title, entry.summary, entry.value, entry.badge, entry.keywords)
                .any { it.contains(keyword, ignoreCase = true) }
        }
        if (matched.isEmpty()) null else SettingGroup(matched)
    }
}

/**
 * 「我的」分类设置首页。
 *
 * 严格按组件库组合：页内 `SearchBar + InputField` 就地展开筛选结果，
 * 若干 `Card(insideMargin = 0.dp)`，每张卡里是一组 `ArrowPreference`
 * （`startAction` 放彩色图标块，`endActions` 放当前值），与 NexioUI gallery 的标准设置配方一致。
 * 所有具体开关与流程收进二级页，由 `NexioNavStack` 提供库内转场与返回手势。
 */
@Composable
fun SettingsScreen(
    onOpenSection: (SettingsSection) -> Unit,
    onReplayIntro: () -> Unit,
    query: String = "",
    onQueryChange: (String) -> Unit = {},
    expanded: Boolean = false,
    onExpandedChange: (Boolean) -> Unit = {},
    backdrop: GlassBackdrop? = null,
    scrollState: ScrollState = rememberScrollState(),
    scrollBehavior: SharedScrollBehavior? = null,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val vm: AppViewModel = viewModel()
    val settings by vm.settings.collectAsState()

    val groups = buildGroups(
        materialLevel = settings.materialLevel,
        accentIndex = settings.accentIndex,
        alertsEnabled = settings.alertsEnabled,
        onOpenSection = onOpenSection,
        onReplayIntro = onReplayIntro
    )

    // 展开搜索时归零滚动位置，让搜索框与顶栏折叠动画同步；
    // SearchBar 始终处在同一组合位置，库内的 AnimatedVisibility 展开/收起动画才不会被打断。
    LaunchedEffect(expanded) {
        if (expanded) scrollState.scrollTo(0)
    }

    // 内容不足一屏时 verticalScroll 没有滚动区间，全局 NexioOverscrollFactory 进不了越界分支；
    // 与统计页记录子页同样按容器高度补足滚动余量，回弹仍只来自全局唯一来源。
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val minContentHeight = maxHeight + 80.dp
        val expandedContentMinHeight = maxHeight
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .scrollEdge(scrollState, scrollBehavior, overscroll = false)
                .scrollEndHaptic()
                .padding(horizontal = PageHorizontalPadding)
        ) {
            // 顶栏折叠时搜索框留在原位（与参考图一致），只有大标题收成小标题，
            // 内容位移不另加动画，避免与小标题挤在一起。
            Column(Modifier.fillMaxWidth().heightIn(min = minContentHeight)) {
                Spacer(Modifier.height(16.dp + topPadding))

                SettingsSearchBar(
                    query = query,
                    onQueryChange = onQueryChange,
                    expanded = expanded,
                    onExpandedChange = onExpandedChange,
                    onOpenSection = onOpenSection,
                    onReplayIntro = onReplayIntro,
                    backdrop = backdrop,
                    expandedContentMinHeight = expandedContentMinHeight
                )

                Spacer(Modifier.height(18.dp))
                groups.forEachIndexed { index, group ->
                    if (index > 0) Spacer(Modifier.height(AppCardSpacing))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(0.dp)
                    ) {
                        group.entries.forEach { entry ->
                            SettingRow(entry)
                        }
                    }
                }

                Spacer(Modifier.height(16.dp + bottomPadding))
            }
        }
    }
}

@Composable
internal fun SettingRow(entry: SettingEntry) {
    ArrowPreference(
        title = entry.title,
        summary = entry.summary,
        startAction = { IconTile(entry.icon, entry.tint) },
        endActions = {
            if (entry.badge != null) {
                Box(
                    modifier = Modifier
                        .clip(ContinuousCapsule())
                        .background(BadgeFill)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    NexioText(
                        entry.badge,
                        style = NexioTheme.textStyles.footnote2,
                        color = BadgeText,
                        textAlign = TextAlign.Center
                    )
                }
            } else if (entry.value != null) {
                NexioText(
                    entry.value,
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariantActions,
                    textAlign = TextAlign.End
                )
            }
        },
        insideMargin = RowMargin,
        onClick = entry.onClick
    )
}

/** 彩色圆角图标块：轮廓走 SoftGlass G2 连续圆角，图标全部取 NexioIcons。 */
@Composable
private fun IconTile(icon: ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .size(IconTileSize)
            .clip(ContinuousRoundedRectangle(IconTileRadius))
            .background(tint),
        contentAlignment = Alignment.Center
    ) {
        Image(
            imageVector = icon,
            contentDescription = null,
            colorFilter = ColorFilter.tint(Color.White),
            modifier = Modifier.size(IconGlyphSize)
        )
    }
}

internal fun buildGroups(
    materialLevel: Int,
    accentIndex: Int,
    alertsEnabled: Boolean,
    onOpenSection: (SettingsSection) -> Unit,
    onReplayIntro: () -> Unit
): List<SettingGroup> = listOf(
    SettingGroup(
        listOf(
            SettingEntry(
                title = "戒掉任何事",
                summary = "通透本地记录空间",
                icon = NexioIcons.Recent,
                tint = TileBlue,
                badge = BuildConfig.VERSION_NAME,
                keywords = "应用 版本 名称 关于",
                onClick = { onOpenSection(SettingsSection.About) }
            )
        )
    ),
    SettingGroup(
        listOf(
            SettingEntry(
                title = "外观与玻璃材质",
                icon = NexioIcons.Theme,
                tint = TilePurple,
                value = "${MaterialLevelLabels.getOrElse(materialLevel) { "柔光" }} · ${AccentLabels.getOrElse(accentIndex) { "墨绿" }}",
                keywords = SettingsSection.Appearance.keywords,
                onClick = { onOpenSection(SettingsSection.Appearance) }
            ),
            SettingEntry(
                title = "高危时段预警",
                icon = NexioIcons.Alarm,
                tint = TileCoral,
                value = if (alertsEnabled) "已开启" else "已关闭",
                keywords = SettingsSection.Alerts.keywords,
                onClick = { onOpenSection(SettingsSection.Alerts) }
            ),
            SettingEntry(
                title = "文案包与提示音",
                icon = NexioIcons.Messages,
                tint = TileSlate,
                value = "${Quotes.all.size} 条",
                keywords = SettingsSection.Quotes.keywords,
                onClick = { onOpenSection(SettingsSection.Quotes) }
            )
        )
    ),
    SettingGroup(
        listOf(
            SettingEntry(
                title = "切日与作息分界线",
                icon = NexioIcons.WorldClock,
                tint = TileAmber,
                value = "04:00",
                keywords = SettingsSection.DayCut.keywords,
                onClick = { onOpenSection(SettingsSection.DayCut) }
            ),
            SettingEntry(
                title = "首次说明",
                icon = NexioIcons.Tasks,
                tint = TileCoral,
                keywords = "引导 重看 首次 说明",
                onClick = onReplayIntro
            ),
        )
    ),
    SettingGroup(
        listOf(
            SettingEntry(
                title = "数据备份与导出",
                icon = NexioIcons.Backup,
                tint = TileBlue,
                keywords = SettingsSection.Data.keywords,
                onClick = { onOpenSection(SettingsSection.Data) }
            ),
            SettingEntry(
                title = "检查更新",
                icon = NexioIcons.Update,
                tint = TileGreen,
                keywords = SettingsSection.Update.keywords,
                onClick = { onOpenSection(SettingsSection.Update) }
            ),
            SettingEntry(
                title = "关于应用",
                icon = NexioIcons.Info,
                tint = TileBlue,
                keywords = SettingsSection.About.keywords,
                onClick = { onOpenSection(SettingsSection.About) }
            )
        )
    )
)

/**
 * 卡片里的「打开一个流程」行：标题 + 右箭头，和「重看一遍首次说明」同一形态。
 *
 * 这里不用次要按钮：`ButtonDefaults.buttonColors()` 的容器色与 `Card` 底色
 * 在深色主题里几乎同值，按钮在卡片里会退化成一行纯文字。改用箭头行，
 * 与「重看一遍首次说明」保持同一形态。
 */
@Composable
internal fun ActionRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    ArrowPreference(
        modifier = modifier,
        title = title,
        onClick = onClick,
        enabled = enabled
    )
}
