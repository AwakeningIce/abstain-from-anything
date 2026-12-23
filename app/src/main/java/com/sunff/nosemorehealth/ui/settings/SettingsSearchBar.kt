package com.sunff.nosemorehealth.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.searchbar.InputField
import com.haooz.nexioui.searchbar.SearchBar
import com.haooz.nexioui.searchbar.SearchBarDefaults
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.sunff.nosemorehealth.ui.AppViewModel
import com.sunff.nosemorehealth.ui.theme.AppCardSpacing

/** 搜索栏占据的垂直高度：默认输入框最小高度 + 上下留白。 */
internal val SettingsSearchBarHeight = SearchBarDefaults.InputFieldMinHeight + 10.dp

/**
 * 「我的」页搜索栏，严格按 NexioUI 手册 §7.5 与 gallery 07 组合：
 * `SearchBar + InputField`，保留库内默认 `insideMargin`，右侧水滴动作按钮走
 * `NexioIcons.Close`，展开结果放 `SearchBar` 的 `content` 槽，不另开浮层。
 *
 * 本组合直接放在「我的」页滚动内容中，点开搜索框就在原位展开结果、替换下方设置分组，
 * 顶栏大标题和底栏都保持不动。`backdropAlpha = 0f` 走库内为录制层内控件提供的实色胶囊兜底
 * （见 `SearchBar` / `InputField` 的 `glassActive` 判据），避免玻璃节点采样自身；
 * 其余几何、展开动画与返回键处理全部由库内 `SearchBar` 负责。
 */
@Composable
internal fun SettingsSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onOpenSection: (SettingsSection) -> Unit,
    onReplayIntro: () -> Unit,
    backdrop: GlassBackdrop?,
    expandedContentMinHeight: Dp = 0.dp,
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
    // 展开后、输入关键词前不显示任何内容：背景保持纯空白，
    // 只有真正输入了关键词才在搜索框下方直接列出匹配项。
    val q = query.trim()
    val visibleGroups = if (q.isEmpty()) emptyList() else filterGroups(groups, q)

    SearchBar(
        inputField = {
            InputField(
                query = query,
                onQueryChange = onQueryChange,
                onSearch = { onExpandedChange(false) },
                expanded = expanded,
                onExpandedChange = onExpandedChange,
                label = "搜索设置项",
                backdrop = backdrop,
                backdropAlpha = 0f,
            )
        },
        onExpandedChange = onExpandedChange,
        expanded = expanded,
        actionIcon = NexioIcons.Close,
        onActionClick = {
            onExpandedChange(false)
            onQueryChange("")
        },
        backdrop = backdrop,
        backdropAlpha = 0f,
        modifier = modifier
    ) {
        // SearchBar 的 content 槽自带 surface 不透明底，展开时至少铺满一屏，
        // 把后方设置卡片完全遮住；关闭时由库内 AnimatedVisibility 连续收起。
        // 未输入时只显示居中提示，输入后才按关键词给出结果。
        if (q.isEmpty()) {
            Column(Modifier.fillMaxWidth().heightIn(min = expandedContentMinHeight)) {
                Spacer(Modifier.height(48.dp))
                NexioText(
                    "输入设置项名称或关键词",
                    style = NexioTheme.textStyles.body1,
                    color = NexioTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            // 不另套 verticalScroll：本 SearchBar 位于设置页外层滚动容器里，
            // 再嵌一层滚动会在测量期拿到无限高度约束而崩溃；外层滚动已覆盖结果区。
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = expandedContentMinHeight)
                    .padding(vertical = 12.dp)
            ) {
                if (visibleGroups.isEmpty()) {
                    NexioText(
                        "没有匹配的设置项",
                        style = NexioTheme.textStyles.body1,
                        color = NexioTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp)
                    )
                } else {
                    visibleGroups.forEachIndexed { index, group ->
                        if (index > 0) Spacer(Modifier.height(AppCardSpacing))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = androidx.compose.foundation.layout.PaddingValues(0.dp)
                        ) {
                            group.entries.forEach { entry ->
                                SettingRow(entry)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
