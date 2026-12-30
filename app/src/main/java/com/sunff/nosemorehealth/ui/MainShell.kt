package com.sunff.nosemorehealth.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.bottombar.BottomBar
import com.haooz.nexioui.bottombar.BottomBarItem
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Contacts
import com.haooz.nexioui.icon.extended.GridView
import com.haooz.nexioui.icon.extended.Home
import com.haooz.nexioui.icon.extended.NotesFill
import com.haooz.nexioui.icon.extended.Settings
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.segmentedcontrol.SegmentedControl
import com.haooz.nexioui.segmentedcontrol.SegmentedControlDefaults
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.CollapsibleTopAppBarDefaults
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topbarmaterial.rememberTopBarMaterialState
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.sunff.nosemorehealth.ui.home.HomeScreen
import com.sunff.nosemorehealth.ui.journal.JournalScreen
import com.sunff.nosemorehealth.ui.settings.SettingsScreen
import com.sunff.nosemorehealth.ui.settings.SettingsSection
import com.sunff.nosemorehealth.ui.stats.StatsScreen
import kotlin.math.abs
import kotlin.math.roundToInt

/** 四个主 Tab。图标一律取组件库矢量，不自造。 */
enum class MainTab(val label: String, val icon: ImageVector) {
    HOME("首页", NexioIcons.Home),
    STATS("统计", NexioIcons.GridView),
    JOURNAL("日志", NexioIcons.NotesFill),
    SETTINGS("我的", NexioIcons.Settings)
}

/**
 * 每个 Tab 一份独立的折叠滚动行为。
 *
 * 切页跳动的根因是所有页共用一份 [SharedScrollBehavior]：`currentHeightPx` 与
 * `heightOffsetLimit` 是它的可变状态，首页无大标题（-1f），其余页有大标题（-36f），
 * 共用一份就会在切页那一帧把标题高度和顶栏模糊高度整个改写，表现为「跳一下」。
 * 每页独立后，任何一页的折叠状态都不会被别的页触碰。
 */
class MainScrollBehaviors(
    val home: SharedScrollBehavior,
    val stats: SharedScrollBehavior,
    val journal: SharedScrollBehavior,
    val settings: SharedScrollBehavior,
) {
    fun of(tab: MainTab): SharedScrollBehavior = when (tab) {
        MainTab.HOME -> home
        MainTab.STATS -> stats
        MainTab.JOURNAL -> journal
        MainTab.SETTINGS -> settings
    }

    fun all(): List<SharedScrollBehavior> = listOf(home, stats, journal, settings)
}

@Composable
fun rememberMainScrollBehaviors(): MainScrollBehaviors = MainScrollBehaviors(
    home = rememberSharedScrollBehavior(),
    stats = rememberSharedScrollBehavior(),
    journal = rememberSharedScrollBehavior(),
    settings = rememberSharedScrollBehavior(),
)

class MainScrollStates(
    val home: ScrollState,
    val stats: ScrollState,
    val statsTimeline: ScrollState,
    val journal: ScrollState,
    val settings: ScrollState,
) {
    fun all(): List<ScrollState> =
        listOf(home, stats, statsTimeline, journal, settings)
}

/** 大标题页顶栏的展开高度，与 gallery `GlazeMainTopBar` 的 96.dp 一致。 */
private val LargeTitleBarHeight = 96.dp

/**
 * 主界面壳层：横向平铺四页，顶栏与底栏都跟页面同一份 [shift] 位移驱动。
 *
 * 零跳动的三个不变式：
 * 1. 每页一份 [SharedScrollBehavior]，折叠状态互不串写；
 * 2. 顶栏模糊高度、每页内容起点都是静止常量，不随切页改变；
 * 3. 录制层内的节点绝不在 layout 期读折叠状态，避免与顶栏测量互相触发
 *    HWUI RenderNode 树递归（真机 SIGSEGV 已复现并规避）。
 *
 * 顶栏与底栏都是录制层 `.layerBackdrop(...)` 的外部兄弟层（手册 §1 红线 5）。
 */
@Composable
fun MainShell(
    tabIndex: Int,
    onSelectTab: (Int) -> Unit,
    shift: Animatable<Float, AnimationVector1D>,
    pageWidthPx: Float,
    backdrop: LayerBackdrop,
    behaviors: MainScrollBehaviors,
    scrolls: MainScrollStates,
    homeTitle: String,
    statsTab: Int,
    onStatsTabChange: (Int) -> Unit,
    settingsQuery: String,
    onSettingsQueryChange: (String) -> Unit,
    settingsExpanded: Boolean,
    onSettingsExpandedChange: (Boolean) -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenJournal: () -> Unit,
    onRescue: () -> Unit,
    onOpenSection: (SettingsSection) -> Unit,
    onReplayIntro: () -> Unit,
    onOutOfWindow: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    // 内容起点恒定：首页固定大标题只用折叠行；其余页预留大标题展开高度，切页零位移跳变。
    val baseTopPadding: Dp = statusBarTop + CollapsibleTopAppBarDefaults.CollapsedHeight + 8.dp
    val largeTitleTopPadding: Dp = statusBarTop + LargeTitleBarHeight + 8.dp

    val navItems = remember {
        MainTab.entries.map { BottomBarItem(icon = it.icon, label = it.label) }
    }
    // 首页固定大标题：档案按钮常驻玻璃材质，不跟随滚动。
    val fixedMaterial = rememberTopBarMaterialState(visible = true)

    // 搜索展开时折叠「我的」页自己的大标题，绝不碰其他页的 scrollBehavior。
    val searchActive = settingsExpanded && tabIndex == MainTab.SETTINGS.ordinal
    LaunchedEffect(searchActive) {
        if (searchActive) behaviors.settings.collapse() else behaviors.settings.expand()
    }

    val scrollStates = scrolls.all()
    val scrollBehaviors = behaviors.all()
    val pageRecordKey = remember(
        tabIndex, statsTab, settingsExpanded, settingsQuery, homeTitle,
        behaviors.home.state.heightOffset, behaviors.stats.state.heightOffset,
        behaviors.journal.state.heightOffset, behaviors.settings.state.heightOffset,
        scrolls.home.value, scrolls.stats.value, scrolls.statsTimeline.value,
        scrolls.journal.value, scrolls.settings.value
    ) {
        listOf(
            tabIndex, statsTab, settingsExpanded, settingsQuery, homeTitle,
            behaviors.home.state.heightOffset, behaviors.stats.state.heightOffset,
            behaviors.journal.state.heightOffset, behaviors.settings.state.heightOffset,
            scrolls.home.value, scrolls.stats.value, scrolls.statsTimeline.value,
            scrolls.journal.value, scrolls.settings.value
        )
    }
    val pageMustRecord = remember(shift, scrollStates, scrollBehaviors) {
        {
            shift.isRunning ||
                scrollStates.any { it.isScrollInProgress } ||
                scrollBehaviors.any { it.edge.overScrollPx != 0f }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = scheme.surface,
        topBar = {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(statusBarTop + LargeTitleBarHeight + 8.dp + SegmentedControlDefaults.ContainerHeight + 8.dp)
                    .clipToBounds()
            ) {
                MainTab.entries.forEachIndexed { index, tab ->
                    // 过渡中挂载相邻页顶栏做同步平移；停稳后只留当前页，避免额外模糊节点常驻。
                    if (shift.isRunning || abs(index - shift.value) < 0.999f) {
                        key("main_top_${tab.name}") {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .offset {
                                        IntOffset(((index - shift.value) * pageWidthPx).roundToInt(), 0)
                                    }
                            ) {
                                val barHeight = if (tab == MainTab.HOME) {
                                    CollapsibleTopAppBarDefaults.CollapsedHeight
                                } else {
                                    LargeTitleBarHeight
                                }
                                ProgressiveBlurTopBar(
                                    backdrop = backdrop,
                                    height = statusBarTop + barHeight + 8.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (tab == MainTab.HOME) {
                                        // 首页：库内 CollapsibleTopAppBar 只当固定头容器用，
                                        // 大标题与档案钮都走库内 startAction / endAction 槽。
                                        CollapsibleTopAppBar(
                                            title = "",
                                            showLargeTitle = false,
                                            showSmallTitle = false,
                                            materialState = fixedMaterial,
                                            startAction = { _, _ ->
                                                NexioText(
                                                    text = homeTitle,
                                                    style = NexioTheme.textStyles.title1,
                                                    color = scheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(end = 72.dp)
                                                )
                                            },
                                            endAction = { alpha, shadow ->
                                                IconButton(
                                                    onClick = onOpenProfiles,
                                                    backdrop = backdrop,
                                                    icon = NexioIcons.Contacts,
                                                    contentDescription = "档案",
                                                    backdropAlpha = alpha,
                                                    shadowAlpha = shadow
                                                )
                                            }
                                        )
                                    } else {
                                        // 其余页：严格按组件库标准可折叠大标题，只接本页自己的滚动行为。
                                        CollapsibleTopAppBar(
                                            title = tab.label,
                                            largeTitle = tab.label,
                                            scrollBehavior = behaviors.of(tab)
                                        )
                                    }
                                    if (tab == MainTab.STATS) {
                                        // 指南 §4.1：分段控件与顶栏同属录制层外部兄弟层，
                                        // 位置静止，绝不在 layout 期读折叠状态。
                                        Box(
                                            Modifier
                                                .align(Alignment.TopCenter)
                                                .padding(top = largeTitleTopPadding)
                                                .padding(horizontal = 16.dp)
                                        ) {
                                            SegmentedControl(
                                                options = listOf("画像", "记录"),
                                                selectedIndex = statsTab,
                                                onSelect = onStatsTabChange,
                                                backdrop = backdrop
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            // 库内悬浮玻璃底栏常驻一只，不随切页重建；选中胶囊的弹簧与页面位移弹簧同参，
            // 因此底栏指示与标题、页面三者同步移动。
            BottomBar(
                items = navItems,
                selectedIndex = tabIndex,
                onSelect = onSelectTab,
                backdrop = backdrop,
                height = 58.dp,
                tabWidthFraction = 0.242f,
                iconSize = 22.dp,
                labelFontSize = 14.sp,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 8.dp)
            )
        }
    ) { inner ->
        val bottomPadding = inner.calculateBottomPadding()
        Box(Modifier.fillMaxSize().clipToBounds()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .layerBackdrop(
                        backdrop = backdrop,
                        recordKey = pageRecordKey,
                        mustRecord = pageMustRecord,
                    )
            ) {
                // 不透明底色在录制层内部，玻璃才不会采到透明像素。
                Box(Modifier.fillMaxSize().background(scheme.surface))
                Box(Modifier.fillMaxSize().clipToBounds()) {
                    MainTab.entries.forEachIndexed { index, tab ->
                        key("main_content_${tab.name}") {
                            val behavior = behaviors.of(tab)
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .offset {
                                        IntOffset(((index - shift.value) * pageWidthPx).roundToInt(), 0)
                                    }
                                    .then(
                                        if (index == tabIndex && tab != MainTab.STATS) {
                                            Modifier.nestedScroll(behavior.nestedScrollConnection)
                                        } else Modifier
                                    )
                            ) {
                                when (tab) {
                                    MainTab.HOME -> HomeScreen(
                                        onOpenJournal = onOpenJournal,
                                        onOpenProfiles = onOpenProfiles,
                                        onRescue = onRescue,
                                        backdrop = backdrop,
                                        scrollState = scrolls.home,
                                        scrollBehavior = null,
                                        topPadding = baseTopPadding,
                                        bottomPadding = bottomPadding
                                    )

                                    MainTab.STATS -> StatsScreen(
                                        backdrop = backdrop,
                                        scrollState = scrolls.stats,
                                        timelineScrollState = scrolls.statsTimeline,
                                        statsTab = statsTab,
                                        onStatsTabChange = onStatsTabChange,
                                        scrollBehavior = if (index == tabIndex) behavior else null,
                                        topPadding = largeTitleTopPadding,
                                        bottomPadding = bottomPadding,
                                        onOutOfWindow = onOutOfWindow
                                    )

                                    MainTab.JOURNAL -> JournalScreen(
                                        scrollState = scrolls.journal,
                                        scrollBehavior = if (index == tabIndex) behavior else null,
                                        topPadding = largeTitleTopPadding,
                                        bottomPadding = bottomPadding
                                    )

                                    MainTab.SETTINGS -> SettingsScreen(
                                        onOpenSection = onOpenSection,
                                        onReplayIntro = onReplayIntro,
                                        query = settingsQuery,
                                        onQueryChange = onSettingsQueryChange,
                                        expanded = settingsExpanded,
                                        onExpandedChange = onSettingsExpandedChange,
                                        backdrop = backdrop,
                                        scrollState = scrolls.settings,
                                        scrollBehavior = if (index == tabIndex) behavior else null,
                                        topPadding = largeTitleTopPadding,
                                        bottomPadding = bottomPadding
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
