package com.sunff.nosemorehealth.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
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
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.DigitalStatistics
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen as MiuixHome
import top.yukonga.miuix.kmp.icon.symbol.NotesFill
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 四个页签。图标走 miuix 自带的那套 HyperOS 字形（`MiuixIcons.Symbol.*`），
 * 不用 Material 的 vector：Material 的 home 字形只占 viewport 的 20/24，
 * 塞进 25dp 的槽里只有 17dp 高，和 MIUI 底栏那种「撑满、笔画粗」的观感对不上。
 *
 * `Max`（700）是字形轴的上限：底栏图标只有 25dp，Medium（430）在深色底上
 * 会细得像没画实，粗到 700 才接近系统底栏那种压得住的量感。
 */
private enum class Tab(
    val label: String,
    val symbol: VariableSymbol,
    val iconWeight: Float = SymbolWeights.Max
) {
    HOME("首页", MiuixIcons.Symbol.MiuixHome),
    STATS("统计", MiuixIcons.Symbol.DigitalStatistics),
    JOURNAL("日志", MiuixIcons.Symbol.NotesFill),
    SETTINGS("设置", MiuixIcons.Symbol.Settings)
}

/**
 * 顶栏标题。类目名按 `Category.homeTitleOf` 走：敏感类目显示「这一段」，
 * 其余照旧。这里不读 `profile.displayName`，否则改一次类目名就得迁移一次数据。
 */
private fun homeTitle(profile: ProfileEntity?): String =
    if (profile == null) "还没有开始"
    else Categories.of(profile.categoryId, profile.subTagId).homeTitle

/**
 * 顶栏文字的左边距。
 *
 * miuix 的 navigationIcon 槽自带 12dp 外边距，而标题（`TitlePadding`）是 26dp。
 * 想跟另外三页的标题对齐，就得把差的这 14dp 自己补上。
 */
private val BarTextInset = 14.dp

/**
 * 胶囊高度。
 *
 * 比 miuix 默认的 54dp 高 4dp：对着 MIUI 的浮层底栏量，胶囊高度约等于屏宽的 1/7，
 * 54dp 那个尺寸会显得扁（图标、文字挤在一起，选中块贴着上下边）。高 4dp 之后
 * 内容仍是居中，上下各留出一点呼吸。
 */
private val NavBarHeight = 58.dp

/**
 * 玻璃导航栏离屏幕底边有多远。
 *
 * 这条规则不是我们定的，是 `GlassNavigationBar` 自己算的
 * （`GlassNavigationBar.kt` 里的 `bottomPaddingProvider`）：手势条 ≤16dp 时固定留 20dp，
 * ≥28dp 时正好等于手势条，中间那档多垫 12dp。
 *
 * 为什么不能简单地写 `54.dp + navigationBars`：手势条 24dp 时那个公式给 36dp，
 * 只按手势条算只有 24dp —— 差出来的 12dp 正好是内容从玻璃胶囊底下露出的那一条。
 * 小屏（1080x1500）上「我有点想」按钮就被压住这么多。
 *
 * 抄一遍规则很难看，但两边必须一致：真要改，就去把导航栏的
 * `defaultWindowInsetsPadding` 关掉、两边共用这一个函数。
 */
@Composable
private fun glassBarBottomGap(): Dp {
    val systemBottom = WindowInsets.navigationBars
        .asPaddingValues()
        .calculateBottomPadding()
    return when {
        systemBottom <= 16.dp -> 20.dp
        systemBottom >= 28.dp -> systemBottom
        else -> 12.dp + systemBottom
    }
}

/**
 * 自己画的顶栏标题。
 *
 * `GlassTopAppBar` 的 title 只收 String，而首页的标题得能点（后面挂着档案面板）。
 * 用 `navigationIcon` 槽装它：那是顶栏内部唯一一个左对齐、又能接住点击的位置。
 *
 * 字号与配色跟 miuix 顶栏自己画标题时一样（`title3` / Medium / `onSurface`），
 * 这样和另外三个页签看不出接缝。
 */
@Composable
private fun BarTitle(
    text: String,
    onClick: (() -> Unit)?,
    collapseProgress: () -> Float
) {
    // 折叠进度每次重组都是个新 lambda，指针输入只起一次，得让它读到最新的那个。
    val progress by rememberUpdatedState(collapseProgress)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            // 展开态这一行是空的（大标题在下面两行），小标题得跟着折叠进度淡进来。
            // 读进度放在绘制阶段：滚动时每帧都要改透明度，走组合的话整棵树会被重组。
            .graphicsLayer {
                alpha = (collapseProgress() * 3f).coerceIn(0f, 1f)
            }
            .then(
                if (onClick != null) {
                    // 不给涟漪：只在文字上按一下，铺一层灰色反而像按坏了一个按钮。
                    //
                    // 透明的时候不能点：展开态这行是空的，若还接点击，用户点大标题
                    // 上方那片空白会莫名弹出档案面板。阈值跟 miuix 自己显示小标题的
                    // 节奏一致（collapsedFraction * 3 到 1 才算「看得见」）。
                    Modifier.pointerInput(onClick) {
                        detectTapGestures {
                            if (progress() > 0.3f) onClick()
                        }
                    }
                } else {
                    Modifier
                }
            )
            .padding(start = BarTextInset, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.title3,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onSurface
        )
        if (onClick != null) {
            Spacer(Modifier.width(6.dp))
            // ▾ 是「这里能换」的唯一提示。类目名本身在敏感类目下已经换成「这一段」了。
            Text(
                text = "▾",
                style = MiuixTheme.textStyles.title3,
                color = MiuixTheme.colorScheme.onSurfaceVariantActions
            )
        }
    }
}

@Composable
fun RootScreen(rescueTicket: Int = 0) {
    val vm: AppViewModel = viewModel()
    val settings by vm.settings.collectAsState()
    val guard by vm.guard.collectAsState()
    val active by vm.activeProfile.collectAsState()
    val profiles by vm.profiles.collectAsState()
    val activeStats by vm.activeStats.collectAsState()

    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var rescue by rememberSaveable { mutableStateOf(false) }
    var rescueSession by rememberSaveable { mutableIntStateOf(0) }
    var introOpen by rememberSaveable { mutableStateOf(false) }
    var profileSheet by rememberSaveable { mutableStateOf(false) }
    var startSheet by rememberSaveable { mutableStateOf(false) }
    var endDialog by rememberSaveable { mutableStateOf(false) }
    var detailProfileId by rememberSaveable { mutableStateOf<Long?>(null) }

    val notificationPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    // 从通知点进来：直接落在救援页，不经过首页。这是这条预警唯一有用的落点。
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
        // 救援页是从这里提前 return 出去的独立全屏，外面没有浮层宿主；
        // 而它里面的破戒表单已经是 miuix 玻璃面板，需要一个 miuix Scaffold 才画得出来。
        // 补一个只为托管的空壳：透明底、零 insets，布局上等于不存在。
        MiuixScaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { _ ->
            RescueScreen(
                sessionKey = rescueSession,
                onClose = {
                    rescue = false
                    vm.refresh()
                }
            )
        }
        return
    }

    // ---- 玻璃导航栏 ----
    //
    // 玻璃要"看见"背后的东西，所以先在内容上挂一层记录。
    //
    // backgroundColor 是兜底，不能省：内容只铺到 innerPadding 之内，
    // 导航栏那一条（54dp + 系统手势条）内容是没画到的。没有这个底色，
    // 玻璃采样到的是透明，胶囊会变成一块空洞。
    //
    // 这块记录层同时也是三个浮层（档案面板、开档面板、结束对话框）的取景来源：
    // 玻璃面板磨的就是它，所以面板必须画在它**外面**，不能落在被记录的那一层里。
    val backdrop = rememberLayerBackdrop(
        backgroundColor = MiuixTheme.colorScheme.surface
    )

    // 每一页各留一份滚动位置：切 tab 回来还是原来那一屏，不用重新往下翻。
    // 顶栏要知道「内容是不是已经滚下去了」—— 那个判断只能从 ScrollState 读出来，
    // 所以四个 state 都提到这一层。
    val homeScroll = rememberScrollState()
    val statsScroll = rememberScrollState()
    val journalScroll = rememberScrollState()
    val settingsScroll = rememberScrollState()
    val currentScroll = when (tab) {
        Tab.HOME -> homeScroll
        Tab.STATS -> statsScroll
        Tab.JOURNAL -> journalScroll
        Tab.SETTINGS -> settingsScroll
    }

    // 折叠大标题的滚动行为。
    //
    // 必须一页一份，不能共用：`heightOffsetLimit` 是「这一屏的大标题区域有多高」，
    // 四屏的大标题行数不同、内容起点也不同，共用一个会被最后测量到的那个高度顶掉，
    // 切页时还会把上一页的折叠进度带过来（表现为新页面一进来就是折叠态）。
    //
    // 这些 state 由 `MiuixScrollBehavior` 内部的 `rememberTopAppBarState()` 保管，
    // 进程内切 tab 回来时折叠进度还在，和滚动位置一致。
    val homeBehavior = MiuixScrollBehavior()
    val statsBehavior = MiuixScrollBehavior()
    val journalBehavior = MiuixScrollBehavior()
    val settingsBehavior = MiuixScrollBehavior()
    val currentBehavior = when (tab) {
        Tab.HOME -> homeBehavior
        Tab.STATS -> statsBehavior
        Tab.JOURNAL -> journalBehavior
        Tab.SETTINGS -> settingsBehavior
    }

    // miuix 的字形是 `VariableSymbol`（可变字形），`GlassNavigationItem` 只吃
    // `ImageVector`，所以要 `toImageVector()` 固化一份。固化要解一遍轮廓数据，
    // 不能每次重组都做，`remember` 一次。
    //
    // 顺序必须与 Tab 枚举一致（HOME / STATS / JOURNAL / SETTINGS），
    // `selectedIndex` 直接用 `tab.ordinal` 就靠这个对应关系。
    val navItems = remember {
        Tab.entries.map { t ->
            GlassNavigationItem(
                icon = t.symbol.toImageVector(weight = t.iconWeight),
                label = t.label,
                contentDescription = t.label
            )
        }
    }

    // miuix 的浮层不自己开窗口：面板和对话框都把自己注册进「最近的一个 miuix Scaffold」
    // 的 popup 槽位，由那个 Scaffold 统一画在所有内容之上。所以最外面得有一个这样的宿主。
    // 这一层只是宿主：透明底、不吃 insets、不放任何栏，布局上等于不存在。
    MiuixScaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { _ ->
        Box(Modifier.fillMaxSize()) {
            MiuixScaffold(
                containerColor = MiuixTheme.colorScheme.surface,
                topBar = {
                    GlassTopAppBar(
                        // 标题字符串留空，改从左边的 navigationIcon 槽里自己画。
                        //
                        // 为什么不用 `title`：`GlassTopAppBar` 的 title 只收 String，
                        // 而首页的标题是**可以点的**（换一段 / 结束这一段都在这后面）。
                        // 试过把整个顶栏包一层 clickable（contentModifier）—— 不生效：
                        // 顶栏自己在 Layout 上挂了 `detectTapGestures` 用来吞掉空白处的点击，
                        // 那个节点在 modifier 链里更靠内，事件先到它手里，外面的 clickable
                        // 永远等不到 up。navigationIcon 槽是顶栏的子节点，点得到。
                        //
                        // 顺带把四个页签的标题都改成左对齐：既然要自己画，就统一了。
                        // miuix 的 title 在放得下时是居中的（`canCenter`），四个页签
                        // 一半左一半右比全左更难看。
                        title = "",
                        // 内容从顶栏底下穿过去（内边距塞进了每屏自己的滚动里），
                        // 所以这条判断决定了磨砂带什么时候浮现。
                        isContentScrolled = currentScroll.canScrollBackward,
                        backdrop = backdrop,
                        // 折叠大标题：展开态是下面那行 32sp 的大字，滚起来折进紧凑顶栏。
                        // 首页的大标题放类目名 —— 这一屏正文顶上还有 56sp 的天数，
                        // 大标题再写一遍「首页」等于什么都没说。
                        expandable = true,
                        largeTitle = if (tab == Tab.HOME) homeTitle(active) else tab.label,
                        // 副标题先留空：迁移期不加新文案，等文案定了一起补。
                        // `TopAppBarLayout` 对空副标题会退回 `LargeTitleBottomPadding`，
                        // 不会留下一条空行。
                        scrollBehavior = currentBehavior,
                        progressiveBlur = true,
                        navigationIcon = {
                            BarTitle(
                                text = if (tab == Tab.HOME) homeTitle(active) else tab.label,
                                // 折叠态这一行才看得见（展开态 alpha 是 0），所以它仍然是
                                // 「顺手再点一下」的入口；展开态的入口在右边那个按钮上。
                                onClick = if (tab == Tab.HOME) {
                                    { profileSheet = true }
                                } else {
                                    null
                                },
                                collapseProgress = { currentBehavior.state.collapsedFraction }
                            )
                        },
                        actions = {
                            // 展开态没有可点的文字（大标题只是 Text），所以换段这个动作
                            // 得有个常驻的按钮。只在首页出现：另外三屏没有可切的东西。
                            if (tab == Tab.HOME) {
                                GlassIconButton(onClick = { profileSheet = true }) {
                                    Icon(
                                        imageVector = MiuixIcons.Symbol.ChevronForward.toImageVector(),
                                        contentDescription = "换一段",
                                        // 字形库里没有向下的 V，只有 ChevronForward 这个「>」，
                                        // 转 90° 就是下拉箭头。
                                        modifier = Modifier.size(24.dp).rotate(90f),
                                        tint = MiuixTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    )
                },
                bottomBar = {
                    // 透明占位。作用只有一个：让 Scaffold 的 innerPadding 把底部让出来，
                    // 内容不至于被玻璃胶囊压住。真正画出来的导航栏是外层那个浮层。
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(NavBarHeight + glassBarBottomGap())
                    )
                }
            ) { inner ->
                // 记录层铺满整屏 —— 注意是**整屏**，不是 `padding(inner)` 之后那一块。
                // 玻璃的采样按屏幕坐标取；记录层要是被顶栏和内边距让出一截，磨到的
                // 就不是面板正下方那块，而是它上面一截，看起来像「玻璃没生效」。
                Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                    // 顶部内边距**不**在这里加：四屏各有各的滚动容器，顶栏那份留白
                    // 由它们塞进滚动内容里，内容才可能从顶栏底下穿过去。
                    Box(
                        Modifier
                            .fillMaxSize()
                            // 折叠顶栏靠这条连接：一次滚动的第一段位移被它吃掉，
                            // 换成顶栏的折叠进度，剩下的才落到内容上。
                            .nestedScroll(currentBehavior.nestedScrollConnection)
                            .padding(bottom = inner.calculateBottomPadding())
                    ) {
                        val topPadding = inner.calculateTopPadding()
                        when (tab) {
                            Tab.HOME -> HomeScreen(
                                onRescue = {
                                    rescueSession += 1
                                    rescue = true
                                },
                                onOpenJournal = { tab = Tab.JOURNAL },
                                onOpenProfiles = { profileSheet = true },
                                backdrop = backdrop,
                                scrollState = homeScroll,
                                topPadding = topPadding
                            )

                            Tab.STATS -> StatsScreen(
                                backdrop = backdrop,
                                scrollState = statsScroll,
                                topPadding = topPadding
                            )

                            Tab.JOURNAL -> JournalScreen(
                                scrollState = journalScroll,
                                topPadding = topPadding
                            )

                            Tab.SETTINGS -> SettingsScreen(
                                onReplayIntro = { introOpen = true },
                                onRequestNotificationPermission = {
                                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                // 设置页里的时间面板和三个导入对话框都是玻璃的，
                                // backdrop 得从这一层传下去：它们磨的是整屏记录层。
                                backdrop = backdrop,
                                scrollState = settingsScroll,
                                topPadding = topPadding
                            )
                        }
                    }
                }
            }

            GlassNavigationBar(
                items = navItems,
                selectedIndex = tab.ordinal,
                onSelect = { tab = Tab.entries[it] },
                backdrop = backdrop,
                height = NavBarHeight,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    // 两侧留出跟卡片一样的一圈。miuix 的胶囊默认是贴满屏宽的
                    // （只有圆角），MIUI/HyperOS 的浮层底栏其实是「屏宽减去两指」。
                    // 官方的 Glass 示例页也是先套 `padding(horizontal = 24.dp)` 再放。
                    .padding(horizontal = 24.dp)
            )

            // ---- 三个浮层 ----
            //
            // 全部挂在最外层、无条件常驻，只靠 `show` 开关。收起的动画要它一直在场才播得出来；
            // 用 `if (open) ...` 条件组合，关闭瞬间整棵树被抽掉，只剩背景一黑再恢复。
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
                    // 先收面板再弹对话框：玻璃叠玻璃时两层材质几乎同色，对话框会糊在面板上
                    // 只剩几行字浮着。顺序换成「关面板 → 弹框」，对话框背后是页面本身，边界就清楚了。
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

            // active 被清空（比如刚结束掉那一段）时收起对话框，不留一个空标题的壳。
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
