package com.sunff.nosemorehealth.ui

import android.Manifest
import android.view.RoundedCorner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp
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
import com.haooz.nexioui.navstack.LocalContentFrozen
import com.haooz.nexioui.navstack.LocalPageVisible
import com.haooz.nexioui.navstack.MainLayerTransition
import com.haooz.nexioui.navstack.NavStackDirection
import com.haooz.nexioui.navstack.NexioNavStack
import com.haooz.nexioui.navstack.rememberNavTransitionState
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
import com.haooz.nexioui.window.ScreenCornerRadiiPx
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
import com.sunff.nosemorehealth.ui.theme.NoMelt
import com.sunff.nosemorehealth.ui.theme.PageSwitchSpring
import com.sunff.nosemorehealth.ui.theme.PrimaryActionHeight
import kotlin.math.roundToInt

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

/**
 * 二级页路由。按 NexioUI 手册 §10.4 交给 NexioNavStack 管理：
 * 每层自带 SaveableStateHolder 与独立 GlassMeltGroup，避免跨页融球互认邻居。
 */
private sealed interface SecondaryPage {
    val routeKey: String

    data class Onboarding(val replay: Boolean) : SecondaryPage {
        override val routeKey = if (replay) "onboarding:replay" else "onboarding"
    }

    data class Detail(val profileId: Long) : SecondaryPage {
        override val routeKey = "detail:$profileId"
    }

    data class Rescue(val session: Int) : SecondaryPage {
        override val routeKey = "rescue:$session"
    }
}

/** 顶栏标题：类目名按 Category.homeTitleOf 走，敏感类目显示「这一段」。 */
private fun homeTitle(profile: ProfileEntity?): String =
    if (profile == null) "还没有开始"
    else Categories.of(profile.categoryId, profile.subTagId).homeTitle

/** 实测屏幕物理圆角，供 NexioNavStack 转场裁切；读不到时用兜底圆角，不露直角。 */
@Composable
private fun rememberScreenCornerRadii(): ScreenCornerRadiiPx {
    val view = LocalView.current
    val density = LocalDensity.current
    return remember(view, density) {
        val insets = view.rootWindowInsets
        fun radius(pos: Int) =
            insets?.getRoundedCorner(pos)?.radius?.toFloat() ?: 0f
        val measured = ScreenCornerRadiiPx(
            radius(RoundedCorner.POSITION_TOP_LEFT),
            radius(RoundedCorner.POSITION_TOP_RIGHT),
            radius(RoundedCorner.POSITION_BOTTOM_RIGHT),
            radius(RoundedCorner.POSITION_BOTTOM_LEFT),
        )
        if (measured.maxRadius > 0f) measured
        else ScreenCornerRadiiPx.uniform(with(density) { 24.dp.toPx() })
    }
}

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

    // 按 gallery GalleryApp.kt 的写法：四页横向平铺、只做位移，不做淡入淡出。
    // 不用 HorizontalPager：它在 layerBackdrop 录制层内会触发 HWUI RenderNode 树递归崩溃。
    var tabIndex by rememberSaveable { mutableIntStateOf(Tab.HOME.ordinal) }
    val currentTab = Tab.entries[tabIndex]
    val shift = remember { Animatable(tabIndex.toFloat()) }
    LaunchedEffect(tabIndex) {
        shift.animateTo(targetValue = tabIndex.toFloat(), animationSpec = PageSwitchSpring)
    }

    var rescueSession by rememberSaveable { mutableIntStateOf(0) }
    var statsTab by rememberSaveable { mutableIntStateOf(0) }
    var profileSheet by rememberSaveable { mutableStateOf(false) }
    var relapseSheet by rememberSaveable { mutableStateOf(false) }
    var startSheet by rememberSaveable { mutableStateOf(false) }
    var endDialog by rememberSaveable { mutableStateOf(false) }
    var snackbar by remember { mutableStateOf<String?>(null) }
    var rescueBackRequest by remember { mutableIntStateOf(0) }

    // 二级页统一走 NexioNavStack（§10.4）：栈顶裁成圆角卡片、下层视差推开、每层独立融球组。
    var stack by remember { mutableStateOf<List<SecondaryPage>>(emptyList()) }
    var navDirection by remember { mutableStateOf(NavStackDirection.Push) }
    var lastPopped by remember { mutableStateOf<SecondaryPage?>(null) }
    val mainTransition = rememberNavTransitionState(initialValue = if (stack.isEmpty()) 0f else 1f)
    val screenCornerRadii = rememberScreenCornerRadii()

    fun pushPage(page: SecondaryPage) {
        lastPopped = null
        navDirection = NavStackDirection.Push
        stack = stack + page
    }

    fun popPage() {
        lastPopped = stack.lastOrNull()
        navDirection = NavStackDirection.Pop
        stack = stack.dropLast(1)
    }

    val notificationPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    LaunchedEffect(rescueTicket) {
        if (rescueTicket > 0) {
            rescueSession += 1
            pushPage(SecondaryPage.Rescue(rescueSession))
        }
    }

    val introRequired = guard.ready && !settings.onboarded
    LaunchedEffect(introRequired) {
        if (introRequired && stack.none { it is SecondaryPage.Onboarding }) {
            pushPage(SecondaryPage.Onboarding(replay = false))
        }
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

    Box(Modifier.fillMaxSize()) {
    // 主界面是常驻底座：二级页推入时由 MainLayerTransition 施加视差并冻结动效（§10.4）。
    MainLayerTransition(state = mainTransition) {
    // SoftGlass 0.1.11 的融球 AGSL 在 Android Skia 上编译失败，按压靠近时出黑块与撕裂。
    // 用组件库公开的 GlassMeltGroup 开关关闭子树融球邻接入链，保留柔光玻璃与模糊。
    NoMelt {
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
                        title = "",
                        largeTitle = "",
                        showLargeTitle = false,
                        showSmallTitle = false,
                        scrollBehavior = scrollBehavior,
                        materialState = material,
                        // 大标题固定在顶栏那一行、与右侧按钮平齐，不随滚动折叠（对照 Glaze 顶栏）。
                        // 用库内 startAction 槽承载标题，坐标与垂直居中由 CollapsibleTopAppBar 统一排布。
                        startAction = { _, _ ->
                            NexioText(
                                text = if (currentTab == Tab.HOME) homeTitle(active) else currentTab.label,
                                style = NexioTheme.textStyles.title1,
                                color = NexioTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(end = 72.dp)
                            )
                        },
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
                                pushPage(SecondaryPage.Rescue(rescueSession))
                            },
                            onRelapse = { relapseSheet = true }
                        )
                    }
                    // 底栏是悬浮玻璃胶囊：尺寸按参考图实测（宽约屏宽 89%、高 58dp、图标 22dp、
                    // 标签 14sp，胶囊底缘留出手势条间隙）；仍走库内 BottomBar 参数，不自造容器。
                    BottomBar(
                        items = navItems,
                        selectedIndex = tabIndex,
                        onSelect = { index ->
                            tabIndex = index
                        },
                        backdrop = backdrop,
                        height = 58.dp,
                        tabWidthFraction = 0.242f,
                        iconSize = 22.dp,
                        labelFontSize = 14.sp,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp)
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
                // gallery GalleryApp.kt 的标准主 tab 切换：四页横向平铺，切页只做位移，
                // 用 Animatable + pageSpring 驱动，不淡入淡出、不重建录制层、不用 HorizontalPager。
                BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
                    val pageWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                    for (index in Tab.entries.indices) {
                        key(index) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .offset {
                                        IntOffset(((index - shift.value) * pageWidthPx).roundToInt(), 0)
                                    }
                                    // 顶栏折叠接的是当前页的嵌套滚动；非当前页不接，避免边缘状态串页。
                                    .then(
                                        if (index == tabIndex && Tab.entries[index] != Tab.STATS) {
                                            Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
                                        } else Modifier
                                    )
                            ) {
                                val pageBehavior = if (index == tabIndex) scrollBehavior else null
                                when (Tab.entries[index]) {
                                    Tab.HOME -> HomeScreen(
                                        onOpenJournal = {
                                            tabIndex = Tab.JOURNAL.ordinal
                                        },
                                        onOpenProfiles = { profileSheet = true },
                                        backdrop = backdrop,
                                        scrollState = homeScroll,
                                        scrollBehavior = pageBehavior,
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
                                        scrollBehavior = pageBehavior,
                                        topPadding = topPadding,
                                        bottomPadding = bottomPadding,
                                        onOutOfWindow = { snackbar = "只能改最近 3 天" }
                                    )

                                    Tab.JOURNAL -> JournalScreen(
                                        scrollState = journalScroll,
                                        scrollBehavior = pageBehavior,
                                        topPadding = topPadding,
                                        bottomPadding = bottomPadding
                                    )

                                    Tab.SETTINGS -> SettingsScreen(
                                        onReplayIntro = { pushPage(SecondaryPage.Onboarding(replay = true)) },
                                        onRequestNotificationPermission = {
                                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        },
                                        backdrop = backdrop,
                                        scrollState = settingsScroll,
                                        scrollBehavior = pageBehavior,
                                        topPadding = topPadding,
                                        bottomPadding = bottomPadding
                                    )
                                }
                            }
                        }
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
                pushPage(SecondaryPage.Detail(p.id))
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
    }

    NexioNavStack(
        routes = stack,
        current = stack.lastOrNull(),
        direction = navDirection,
        lastPopped = lastPopped,
        routeKey = { it.routeKey },
        mainTransition = mainTransition,
        screenCornerRadii = screenCornerRadii,
        onBack = {
            when (val top = stack.lastOrNull()) {
                // 首次引导不许跳过；重播引导、档案详情、救援按各自规则返回。
                is SecondaryPage.Onboarding -> if (top.replay) popPage()
                is SecondaryPage.Rescue -> rescueBackRequest += 1
                else -> popPage()
            }
        },
        predictiveBackEnabled = { true },
    ) { _, page ->
        // NexioNavStack 每层自带默认 GlassMeltGroup，这里再覆盖为关闭融球的子树。
        NoMelt {
        when (page) {
            is SecondaryPage.Onboarding -> OnboardingScreen(
                replay = page.replay,
                onDone = { choice ->
                    if (!page.replay) {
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
                    popPage()
                },
                onImported = { vm.reloadAfterImport() }
            )

            is SecondaryPage.Detail -> ProfileDetailScreen(
                profileId = page.profileId,
                onBack = { popPage() }
            )

            is SecondaryPage.Rescue -> RescueScreen(
                sessionKey = page.session,
                backRequest = rescueBackRequest,
                onClose = {
                    popPage()
                    vm.refresh()
                }
            )
        }
        }
    }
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
            modifier = Modifier.weight(1f).height(PrimaryActionHeight)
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
            modifier = Modifier.weight(1f).height(PrimaryActionHeight)
        )
    }
}
