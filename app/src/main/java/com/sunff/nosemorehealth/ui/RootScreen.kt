package com.sunff.nosemorehealth.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.lifecycle.viewmodel.compose.viewModel
import com.haooz.nexioui.icon.extended.Home
import com.haooz.nexioui.icon.extended.GridView
import com.haooz.nexioui.icon.extended.NotesFill
import com.haooz.nexioui.icon.extended.Settings
import com.haooz.nexioui.icon.extended.Contacts
import com.haooz.nexioui.bottombar.BottomBar
import com.haooz.nexioui.bottombar.BottomBarItem
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.segmentedcontrol.SegmentedControl
import com.haooz.nexioui.segmentedcontrol.SegmentedControlDefaults
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textbutton.TextButton
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.nexioui.topbarmaterial.rememberTopBarMaterialState
import com.haooz.nexioui.window.isTabletWidth
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.sunff.nosemorehealth.data.ProfileEntity
import com.sunff.nosemorehealth.domain.Categories
import com.sunff.nosemorehealth.ui.home.HomeScreen
import com.sunff.nosemorehealth.ui.journal.JournalScreen
import com.sunff.nosemorehealth.ui.onboarding.OnboardingScreen
import com.sunff.nosemorehealth.ui.profile.EndProfileDialog
import com.sunff.nosemorehealth.ui.profile.ProfileDetailScreen
import com.sunff.nosemorehealth.ui.profile.ProfileSheet
import com.sunff.nosemorehealth.ui.profile.StartProfileSheet
import com.sunff.nosemorehealth.ui.rescue.RescueScreen
import com.sunff.nosemorehealth.ui.settings.SettingsScreen
import com.sunff.nosemorehealth.ui.stats.StatsScreen
import com.sunff.nosemorehealth.ui.theme.LocalPageBackdrop
import com.sunff.nosemorehealth.ui.theme.NexioSnackbar

/** 四个页签。图标一律取 NexioIcons（库内 160+ 矢量，不自造）。 */
private enum class Tab(
    val label: String,
    val icon: ImageVector
) {
    HOME("首页", NexioIcons.Home),
    STATS("统计", NexioIcons.GridView),
    JOURNAL("日志", NexioIcons.NotesFill),
    SETTINGS("设置", NexioIcons.Settings)
}

/** 顶栏标题：类目名按 Category.homeTitleOf 走，敏感类目显示「这一段」。 */
private fun homeTitle(profile: ProfileEntity?): String =
    if (profile == null) "还没有开始"
    else Categories.of(profile.categoryId, profile.subTagId).homeTitle

@Composable
fun RootScreen(rescueTicket: Int = 0) {
    val vm: AppViewModel = viewModel()
    val homeVm: HomeViewModel = viewModel()
    val settings by vm.settings.collectAsState()
    val guard by vm.guard.collectAsState()
    val active by vm.activeProfile.collectAsState()
    val profiles by vm.profiles.collectAsState()
    val activeStats by vm.activeStats.collectAsState()
    val homeUi by homeVm.ui.collectAsState()

    // 直接切换页签，滚动状态都留在 RootScreen，切回来仍在原处。
    // 这里不用 HorizontalPager：它在 layerBackdrop 录制层内会触发 HWUI RenderNode 树递归崩溃。
    var tabIndex by rememberSaveable { mutableIntStateOf(Tab.HOME.ordinal) }
    val currentTab = Tab.entries[tabIndex]

    var rescue by rememberSaveable { mutableStateOf(false) }
    var rescueSession by rememberSaveable { mutableIntStateOf(0) }
    var statsTab by rememberSaveable { mutableIntStateOf(0) }
    var introOpen by rememberSaveable { mutableStateOf(false) }
    var profileSheet by rememberSaveable { mutableStateOf(false) }
    var relapseSheet by rememberSaveable { mutableStateOf(false) }
    var startSheet by rememberSaveable { mutableStateOf(false) }
    var endDialog by rememberSaveable { mutableStateOf(false) }
    var detailProfileId by rememberSaveable { mutableStateOf<Long?>(null) }
    var snackbar by remember { mutableStateOf<String?>(null) }

    val notificationPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    LaunchedEffect(rescueTicket) {
        if (rescueTicket > 0) {
            rescueSession += 1
            rescue = true
        }
    }

    val introRequired = guard.ready && !settings.onboarded
    if (introRequired || introOpen) {
        OnboardingScreen(
            replay = !introRequired,
            onDone = { choice ->
                introOpen = false
                if (introRequired) {
                    vm.completeOnboarding()
                    if (choice != null) {
                        vm.startProfile(
                            categoryId = choice.categoryId,
                            subTagId = choice.subTagId,
                            displayName = choice.displayName,
                            goalDays = choice.goalDays
                        )
                    }
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onImported = { vm.reloadAfterImport() }
        )
        return
    }

    detailProfileId?.let { id ->
        ProfileDetailScreen(profileId = id, onBack = { detailProfileId = null })
        return
    }

    if (rescue) {
        // 救援页是独立全屏：它自己建整页采样层和 Scaffold 弹层宿主。
        RescueScreen(
            sessionKey = rescueSession,
            onClose = {
                rescue = false
                vm.refresh()
            }
        )
        return
    }

    // 整页唯一的采样层。NexioUI 手册 §1 / §2.5.2：
    // Scaffold 铺在 layerBackdrop 上，顶栏/底栏/弹窗共用这一个 backdrop 引用。
    val backdrop = rememberLayerBackdrop()
    val scrollBehavior = rememberSharedScrollBehavior()

    // 切页签时大标题重新展开，不把上一页的折叠状态带到新页。
    LaunchedEffect(currentTab) {
        scrollBehavior.state.heightOffset = 0f
    }

    val homeScroll = androidx.compose.foundation.rememberScrollState()
    val statsScroll = androidx.compose.foundation.rememberScrollState()
    val statsTimelineScroll = androidx.compose.foundation.rememberScrollState()
    val journalScroll = androidx.compose.foundation.rememberScrollState()
    val settingsScroll = androidx.compose.foundation.rememberScrollState()

    val navItems = remember {
        Tab.entries.map { t -> BottomBarItem(icon = t.icon, label = t.label) }
    }

    CompositionLocalProvider(LocalPageBackdrop provides backdrop) {
        val material = rememberTopBarMaterialState(scrollBehavior)
        // 顶栏（含状态栏）的展开高度，作为渐进模糊条高度与各页内容起点。
        val topPadding = topBarContentTopPadding(scrollBehavior)
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = NexioTheme.colorScheme.surface,
            topBar = {
                // CollapsibleTopAppBar 只画标题和按钮，模糊来自 ProgressiveBlurTopBar（§10.6）；
                // gallery 的 MaterialPhone 也是这一对组合。糊层在录制层之外，采的是下方滚动内容。
                ProgressiveBlurTopBar(
                    backdrop = backdrop,
                    height = topPadding,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CollapsibleTopAppBar(
                        title = if (currentTab == Tab.HOME) homeTitle(active) else currentTab.label,
                        largeTitle = if (currentTab == Tab.HOME) homeTitle(active) else currentTab.label,
                        scrollBehavior = scrollBehavior,
                        materialState = material,
                        titleStartAligned = isTabletWidth(),
                        // 首页没有返回键，「换一段」是动作按钮，按手册 §1 / §5.4 放 endAction；
                        // backdropAlpha / shadowAlpha 原样透传，顶栏收起时按钮才会一起变淡。
                        endAction = { backdropAlpha, shadowAlpha ->
                            if (currentTab == Tab.HOME) {
                                IconButton(
                                    onClick = { profileSheet = true },
                                    backdrop = backdrop,
                                    icon = NexioIcons.Contacts,
                                    contentDescription = "换一段",
                                    backdropAlpha = backdropAlpha,
                                    shadowAlpha = shadowAlpha
                                )
                            }
                        }
                    )
                }
            },
            bottomBar = {
                Column {
                    // 首页主操作固定在底栏上方（§5.2「底部主操作标准形态」），
                    // 不埋在滚动内容里被底栏裁切或逼着用户滚到底。
                    if (currentTab == Tab.HOME && homeUi.ready && homeUi.profile != null) {
                        HomeBottomActions(
                            dailyMode = homeUi.dailyMode,
                            todayRecorded = homeUi.todayRecorded,
                            backdrop = backdrop,
                            onRescue = {
                                rescueSession += 1
                                rescue = true
                            },
                            onRelapse = { relapseSheet = true }
                        )
                    }
                    // 底栏是悬浮玻璃胶囊：按 gallery 手机端样式留左右与手势条上方 16dp，
                    // 不贴底通栏，也不自造圆角或背景（§10.1）。
                    BottomBar(
                        items = navItems,
                        selectedIndex = tabIndex,
                        onSelect = { index ->
                            tabIndex = index
                        },
                        backdrop = backdrop,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 16.dp)
                    )
                }
            },
            snackbarHost = { NexioSnackbar(snackbar) }
        ) { inner ->
            // 内容铺满整屏（含顶栏和底栏背后），顶栏糊层与底栏胶囊才采得到真实内容；
            // 顶栏 / 底栏各自需要的留白由各页滚动内容的首尾 Spacer 承担。
            val bottomPadding = inner.calculateBottomPadding()
            Box(Modifier.fillMaxSize()) {
            // 录制层只包页面内容：顶栏、底栏、弹层、分段控件都是它的兄弟，玻璃才不会采到自己。
            Box(
                Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop, alwaysRecord = true)
            ) {
                // 采样层的空隙必须是不透明页面底，否则玻璃着色器在透明像素上糊成灰雾。
                Box(Modifier.fillMaxSize().background(NexioTheme.colorScheme.surface))
                Box(
                    Modifier
                        .fillMaxSize()
                        // 顶栏折叠由 SharedScrollBehavior.nestedScrollConnection 驱动；
                        // scrollEdge 只上报边缘状态，不接这一条，顶栏就永远不折叠。
                        .nestedScroll(scrollBehavior.nestedScrollConnection)
                        .clipToBounds()
                ) {
                when (currentTab) {
                    Tab.HOME -> HomeScreen(
                        onOpenJournal = {
                            tabIndex = Tab.JOURNAL.ordinal
                        },
                        onOpenProfiles = { profileSheet = true },
                        backdrop = backdrop,
                        scrollState = homeScroll,
                        scrollBehavior = scrollBehavior,
                        topPadding = topPadding,
                        bottomPadding = bottomPadding,
                        showRelapse = relapseSheet,
                        onRelapseSheetChange = { relapseSheet = it }
                    )

                    Tab.STATS -> StatsScreen(
                        backdrop = backdrop,
                        scrollState = statsScroll,
                        timelineScrollState = statsTimelineScroll,
                        statsTab = statsTab,
                        onStatsTabChange = { statsTab = it },
                        scrollBehavior = scrollBehavior,
                        topPadding = topPadding,
                        bottomPadding = bottomPadding,
                        onOutOfWindow = { snackbar = "只能改最近 3 天" }
                    )

                    Tab.JOURNAL -> JournalScreen(
                        scrollState = journalScroll,
                        scrollBehavior = scrollBehavior,
                        topPadding = topPadding,
                        bottomPadding = bottomPadding
                    )

                    Tab.SETTINGS -> SettingsScreen(
                        onReplayIntro = { introOpen = true },
                        onRequestNotificationPermission = {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        },
                        backdrop = backdrop,
                        scrollState = settingsScroll,
                        scrollBehavior = scrollBehavior,
                        topPadding = topPadding,
                        bottomPadding = bottomPadding
                    )
                }
                }
            }
            // 统计页「画像 / 记录」分段控件：玻璃组件必须留在录制层外，
            // 否则运行时玻璃着色器会递归采样自身并触发 RenderThread 崩溃。
            if (currentTab == Tab.STATS) {
                SegmentedControl(
                    options = listOf("画像", "记录"),
                    selectedIndex = statsTab,
                    onSelect = { statsTab = it },
                    backdrop = backdrop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(top = topPadding)
                        .padding(horizontal = 16.dp)
                )
            }
            }
        }

        // 三个浮层常驻、只靠 show 开关，关闭动画才播得完（手册 §14.12）。
        ProfileSheet(
            show = profileSheet,
            profiles = profiles,
            active = active,
            activeDays = activeStats?.currentDays ?: 0,
            backdrop = backdrop,
            onDismiss = { profileSheet = false },
            onOpenHistory = { p ->
                profileSheet = false
                detailProfileId = p.id
            },
            onEndActive = {
                profileSheet = false
                endDialog = true
            },
            onStartNew = {
                profileSheet = false
                startSheet = true
            }
        )

        StartProfileSheet(
            show = startSheet,
            backdrop = backdrop,
            onDismiss = { startSheet = false },
            onConfirm = { category, subTag, goal ->
                startSheet = false
                vm.startProfile(
                    categoryId = category.id,
                    subTagId = subTag?.id,
                    displayName = category.displayNameOf(subTag?.id),
                    goalDays = goal
                )
            }
        )

        LaunchedEffect(active) {
            if (active == null) endDialog = false
        }
        val ending = active
        EndProfileDialog(
            show = endDialog && ending != null,
            displayName = ending?.displayName ?: "",
            backdrop = backdrop,
            onDismiss = { endDialog = false },
            onConfirm = { reason ->
                endDialog = false
                ending?.let { vm.endProfile(it.id, reason) }
            }
        )
    }
}

/** 首页底部主操作：库内 TextButton 是「底部主操作」的标准形态（§5.2），常驻在底栏上方。 */
@Composable
private fun HomeBottomActions(
    dailyMode: Boolean,
    todayRecorded: Boolean,
    backdrop: GlassBackdrop,
    onRescue: () -> Unit,
    onRelapse: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(
            text = if (dailyMode) "我现在想做" else "我有点想",
            onClick = onRescue,
            backdrop = backdrop,
            primary = true,
            modifier = Modifier.weight(1f)
        )
        TextButton(
            text = when {
                !dailyMode -> "破戒了，记录一次"
                todayRecorded -> "今天已经记过了"
                else -> "今天失控了，记一次"
            },
            onClick = onRelapse,
            backdrop = backdrop,
            enabled = !dailyMode || !todayRecorded,
            primary = false,
            modifier = Modifier.weight(1f)
        )
    }
}
