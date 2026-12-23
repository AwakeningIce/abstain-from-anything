package com.sunff.nosemorehealth.ui.settings

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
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
 * `SearchBar + InputField`，传真实 `backdrop` / `backdropAlpha = 1f`，保留库内默认
 * `insideMargin`，右侧水滴动作按钮走 `NexioIcons.Basic.Close`，展开结果放 `content` 槽。
 *
 * 玻璃控件必须留在主页面的 `layerBackdrop` 之外（否则运行时着色器递归采样自身），
 * 因此本组合由 RootScreen 与统计页分段控件并列放置，随主 tab 横移。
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

    BoxWithConstraints(modifier) {
        val resultsMaxHeight = (maxHeight - SettingsSearchBarHeight - 16.dp).coerceAtLeast(160.dp)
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
                    backdropAlpha = 1f,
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
            backdropAlpha = 1f,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = resultsMaxHeight)
                    .verticalScroll(rememberScrollState())
                    .scrollEndHaptic()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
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
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
