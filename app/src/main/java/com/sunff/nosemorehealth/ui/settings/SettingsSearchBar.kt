package com.sunff.nosemorehealth.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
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
    modifier: Modifier = Modifier
) {
    val vm: AppViewModel = viewModel()
    val settings by vm.settings.collectAsState()

    val groups = buildGroups(
        pureBlack = settings.pureBlack,
        alertsEnabled = settings.alertsEnabled,
        onOpenSection = onOpenSection,
        onReplayIntro = onReplayIntro
    )
    val q = query.trim()
    val visibleGroups = filterGroups(groups, q)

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
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            if (visibleGroups.isEmpty()) {
                Card(Modifier.fillMaxWidth()) {
                    NexioText(
                        "没有匹配的设置项",
                        style = NexioTheme.textStyles.body2,
                        color = NexioTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                    )
                }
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
