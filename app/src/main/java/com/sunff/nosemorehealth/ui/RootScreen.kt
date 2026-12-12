package com.sunff.nosemorehealth.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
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
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.DigitalStatistics
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen as MiuixHome
import top.yukonga.miuix.kmp.icon.symbol.NotesFill
import top.yukonga.miuix.kmp.icon.symbol.Contacts
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 四个页签。图标走 miuix 自带的那套 HyperOS 字形（`MiuixIcons.Symbol.*`），
 * 不用 Material 的 vector：Material 的 home 字形只占 viewport 的 20/24，
 * 塞进 25dp 的槽里只有 17dp 高，和 MIUI 底栏那种「撑满」的观感对不上。
 *
 * 字重**不指定**，走 `VariableSymbol.defaultWeight`（Regular，330）。
 * 这是字形本身的设计基准，也是 `GlassNavigationItem` 的 `IconSize`（25dp）
 * 配平时假定的那一档；把它拉到 700 等于在组件库之外自己加粗一倍多，
 * 笔画在 25dp 上会互相挤，四个图标也失去同一套笔画的匀称感。
 */
private enum class Tab(
    val label: String,
    val symbol: VariableSymbol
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
 * 胶囊高度。
 *
 * 对着小爱音箱的浮层底栏量的：胶囊高度约等于屏宽的 1/7，54dp 那个尺寸会显得扁
 * （图标、文字挤在一起，选中块贴着上下边）。58dp 是这一档。
 *
 * 组件内部的 `ContentPaddingVertical` 6dp / `IndicatorPaddingVertical` 3dp 是按 54dp
 * 配平的，拔高到 58dp 后内容仍然居中，只是上下各多留 2dp 呼吸 —— 这一点跟
 * 「把 25dp 图标和 11dp 文字撑满」是两件事，别混。
 */
private val NavBarHeight = 58.dp

/**
 * 统计页那条「画像 / 记录」分段控件占的一整块：轨道 40dp（`GlassSegmentedTabRowDefaults.Height`）
 * 加上它与标题之间 12dp 的间距。
 *
 * 为什么这里要把它写成常量：这条控件不是页面内容，是**顶栏的一部分**
 * （`GlassTopAppBar` 的 `bottomContent` 槽）。顶栏因此比另外三屏高出一整块，
 * `Scaffold` 给的 topPadding 也跟着变 —— 四屏共用同一个内边距的话，
 * 切页那一瞬间所有内容会整体往下掉 52dp。所以下面把这个块高从 topPadding 里减掉，
 * 让「内容起点」在所有页、所有时刻都是同一个值。
 */
private val StatsTabBlock = 52.dp

/** 「画像 / 记录」两段的文案，顶栏和统计页共用这一份。 */
private val StatsTabs = listOf("画像", "记录")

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

@Composable
fun RootScreen(rescueTicket: Int = 0) {
    val vm: AppViewModel = viewModel()
    val settings by vm.settings.collectAsState()
    val guard by vm.guard.collectAsState()
    val active by vm.activeProfile.collectAsState()
    val profiles by vm.profiles.collectAsState()
    val activeStats by vm.activeStats.collectAsState()

    // 页签不再是「一个变量 + 一段转场」，而是 pager 的当前页。
    //
    // 上一版用 `AnimatedContent` 自己搭滑入/滑出：能看，但它是「一次性的过场」——
    // 手指往下拖的时候页面纹丝不动，松手后才播一段 320ms 的动画，中间还有淡入淡出
    // 把两页糊在一起。四页本来就是平级的兄弟，摆在一起横着排才对：`HorizontalPager`
    // 就是这条 —— 拖动时左右两页跟着手指走，切换时是同一段连续的位移，没有淡入淡出。
    //
    // `rememberPagerState` 自带 saver，转屏/进程恢复后仍停在原来那一页，不需要再存一份 tab。
    val pagerState = rememberPagerState(initialPage = Tab.HOME.ordinal) { Tab.entries.size }
    val scope = rememberCoroutineScope()

    // 顶栏标题、底栏高亮、折叠行为都跟着「当前页」走（滑过一半就换）。
    //
    // 这里踩过一次坑：上一版用 `settledPage`（等页面停稳再换），本意是别让顶栏在拖动
    // 中途变样。实测反过来 —— 横滑回首页时，正文已经滑过来大半屏，顶栏还挂着「统计」和
    // 它那条画像/记录；等完全停稳，顶栏才"啪"地换成首页那版，看起来像晚了一拍。
    // 顶栏和正文是同一件事的两半，判断只能用一个：`currentPage`。
    val currentTab = Tab.entries[pagerState.currentPage]

    var rescue by rememberSaveable { mutableStateOf(false) }
    var rescueSession by rememberSaveable { mutableIntStateOf(0) }
    // 「画像 / 记录」这两个子页签选中谁 —— 提到这一层，因为那条分段控件是**顶栏的一部分**
    // （塞在 `GlassTopAppBar` 的 `bottomContent` 槽里），顶栏在这里画。
    var statsTab by rememberSaveable { mutableIntStateOf(0) }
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
    // `backgroundColor` **必须传**，而且必须是页面底色。它决定的是「这一层的空隙
    // 里是什么」：录制层 `GraphicsLayer.record` 会把没画到的像素清成透明，
    // 于是卡片之间的缝、顶栏和胶囊背后那些没铺内容的区域 alpha = 0。
    //
    // 采样层一旦带这种半透明空洞，玻璃的着色链就会把这些像素做成一片**灰雾**：
    // 材质层（`puredThinGlass` 的 Luminosity / Overlay / SoftLight 三层）是直接
    // 作用在采样颜色上的，颜色和 alpha 各自被拉开之后，空处只剩材质自己那点亮度，
    // 叠上薄纱就成了一块平整的中灰，既不发白也不透 —— 表现就是「玻璃没了，只剩一块
    // 脏灰」，顶栏、胶囊、抽屉、对话框全中（它们磨的都是这一层）。
    //
    // 传了底色之后整层是不透明的：有内容的地方磨内容，没内容的地方磨页面底，
    // 磨出来还是页面底，玻璃才像玻璃。
    //
    // 这块记录层同时也是三个浮层（档案面板、开档面板、结束对话框）的取景来源：
    // 玻璃面板磨的就是它，所以面板必须画在它**外面**，不能落在被记录的那一层里。
    val backdrop = rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)

    // 每一页各留一份滚动位置：切 tab 回来还是原来那一屏，不用重新往下翻。
    // 顶栏要知道「内容是不是已经滚下去了」—— 那个判断只能从 ScrollState 读出来，
    // 所以四个 state 都提到这一层。
    val homeScroll = rememberScrollState()
    val statsScroll = rememberScrollState()
    // 统计页的「记录」是另一条独立的滚：切换画像/记录不该把对方的阅读位置带过来。
    // 两条都提到这一层，页签划出屏幕外被回收时位置还在。
    val statsTimelineScroll = rememberScrollState()
    val journalScroll = rememberScrollState()
    val settingsScroll = rememberScrollState()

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
    val currentBehavior = when (currentTab) {
        Tab.HOME -> homeBehavior
        Tab.STATS -> statsBehavior
        Tab.JOURNAL -> journalBehavior
        Tab.SETTINGS -> settingsBehavior
    }

    // 切「画像 / 记录」时，把顶栏的折叠进度对齐到新子页的滚动位置。
    //
    // 两个子页各有一条独立的长滚，却共用同一个 `statsBehavior`：画像滚到一半切过去、
    // 记录还停在顶上，顶栏就留着「已经滚下去了」的折叠量 —— 内容按展开态留白、顶栏是折的，
    // 中间空出一整块（正好等于折叠高度 52dp）；反过来（切到一条滚着的子页）则会让内容
    // 直接钻到顶栏底下。
    //
    // 折叠量和滚动量本来一一对应，换页时补一次就对齐了：**内容只要滚过 1px，顶栏就一定是
    // 完全折叠** —— miuix 的嵌套滚动是先把顶栏折完，剩下的位移才交给内容；反过来内容在顶上，
    // 顶栏就该展开。所以这里只有两档，不用去算「折了多少」。
    //
    // 等 `heightOffsetLimit` 量出来再动手：冷启动第一帧它是 0，照着它设等于强制展开，
    // 会把进程恢复后「内容已经滚下去了」的那一页顶到顶栏底下。
    LaunchedEffect(statsTab, statsBehavior.state.heightOffsetLimit) {
        val limit = statsBehavior.state.heightOffsetLimit
        if (limit != 0f) {
            val scrolled = if (statsTab == 0) statsScroll.value else statsTimelineScroll.value
            statsBehavior.state.heightOffset = if (scrolled > 0) limit else 0f
        }
    }

    // miuix 的字形是 `VariableSymbol`（可变字形），`GlassNavigationItem` 只吃
    // `ImageVector`，所以要 `toImageVector()` 固化一份。固化要解一遍轮廓数据，
    // 不能每次重组都做，`remember` 一次。
    //
    // 不传 weight、不传 defaultSize：字形自带的设计字重和 24dp 基准就是组件库
    // 的默认用法，跟 `GlassNavigationBarDefaults.IconSize` 是配套的。
    //
    // 顺序必须与 Tab 枚举一致（HOME / STATS / JOURNAL / SETTINGS），
    // `selectedIndex` 直接用 `tab.ordinal` 就靠这个对应关系。
    val navItems = remember {
        Tab.entries.map { t ->
            GlassNavigationItem(
                icon = t.symbol.toImageVector(),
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
                        // 紧凑态这一行由组件自己排：标题居中、左右各一个圆形玻璃按钮。
                        //
                        // 上一版把 title 置空、用 navigationIcon 槽自己画了一行左对齐标题，
                        // 那是把组件的布局当画布：折叠后标题贴在屏幕左边，副标题和
                        // 居中排法全没了，和组件「图标按钮夹住居中标题」的那套间距对不上。
                        // 首页标题要能点这件事，改成左边的圆形按钮承担 —— 它常驻，
                        // 展开态和折叠态都有入口，也不用再靠「点那行会淡入的小标题」。
                        title = if (currentTab == Tab.HOME) homeTitle(active) else currentTab.label,
                        backdrop = backdrop,
                        // 折叠大标题：展开态是下面那行 32sp 的大字，滚起来折进紧凑顶栏。
                        // 首页的大标题放类目名 —— 这一屏正文顶上还有 56sp 的天数，
                        // 大标题再写一遍「首页」等于什么都没说。
                        expandable = true,
                        largeTitle = if (currentTab == Tab.HOME) homeTitle(active) else currentTab.label,
                        // 副标题留空：迁移期不加新文案。`TopAppBarLayout` 对空副标题会退回
                        // `LargeTitleBottomPadding`，不会留下一条空行；等文案定了再补。
                        //
                        // 只传 behavior、不传 `isContentScrolled`：那条布尔量由组件自己从
                        // `state.contentOffset` 读（同一个 behavior 又是挂给内容的那个连接，
                        // 两边口径不会错开）。自己按 `ScrollState.canScrollBackward` 喂一个值
                        // 就得在 RootScreen 里攒一份「当前是哪页的滚动容器」，
                        // 页签划走之后那份引用还要跟着换 —— 交给组件省掉这层状态。
                        scrollBehavior = currentBehavior,
                        progressiveBlur = true,
                        navigationIcon = {
                            // 只在首页出现：另外三屏没有可换的东西。
                            if (currentTab == Tab.HOME) {
                                GlassIconButton(onClick = { profileSheet = true }) {
                                    Icon(
                                        imageVector = MiuixIcons.Symbol.Contacts.toImageVector(),
                                        contentDescription = "换一段",
                                        tint = MiuixTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        },
                        // 「画像 / 记录」就在顶栏里面，压在标题下面那一条。
                        //
                        // 上一版把它当页面内容钉在顶栏下沿，靠顶栏的折叠量算 y 往上让它跟着走：
                        // 位置算对了，但它画在内容层里 —— 一滚起来顶栏的磨砂带往下铺，
                        // 整条控件被盖在带子底下糊成一团。顶栏本来就有这个槽位
                        // （`bottomContent`：「Content pinned below the title inside the bar」），
                        // 塞进去之后带子高度、模糊起点都由组件按 `bottomContentHeight` 让位，
                        // 折叠时它也跟着标题一起收 —— 这才是「和顶栏一起」。
                        bottomContent = {
                            if (currentTab == Tab.STATS) {
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                ) {
                                    // 40dp 是轨道高，12dp 是它与标题的间距，合起来就是
                                    // 上面 `StatsTabBlock` 那个常量 —— 三处必须一致。
                                    Spacer(Modifier.height(12.dp))
                                    GlassSegmentedTabRow(
                                        tabs = StatsTabs,
                                        selectedIndex = statsTab,
                                        onSelect = { statsTab = it },
                                        backdrop = backdrop,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    )
                },
            ) { inner ->
                // 记录层铺满整屏 —— 注意是**整屏**，不是 `padding(inner)` 之后那一块。
                // 玻璃的采样按屏幕坐标取；记录层要是被顶栏和内边距让出一截，磨到的
                // 就不是面板正下方那块，而是它上面一截，看起来像「玻璃没生效」。
                Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                    // 顶部留白**不**在这里加：四屏各有各的滚动容器，顶栏那份留白
                    // 由它们塞进滚动内容里，内容才可能从顶栏底下穿过去。
                    //
                    // 底部同理，而且更关键：内容必须**铺到屏幕最底**，滚起来才会从
                    // 玻璃胶囊底下经过 —— 玻璃采样的就是它背后的那一层，内容只到胶囊
                    // 上方就停住，胶囊下面永远是一片背景色，磨出来只能是实心色块，
                    // 看起来就是「玻璃没了，只剩描边」。所以不留 innerPadding（bottomBar
                    // 槽也一起删了），留白改成各屏滚动内容末尾自己的 `bottomPadding`。
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        // 内容起点。这里**不能**用 `inner` 现算。
                        //
                        // 统计页的顶栏比另外三屏多一整块分段控件，`Scaffold` 的 topPadding
                        // 也跟着高 52dp；原本写的是 `inner - (统计 ？ 52dp : 0)`，看着能对上，
                        // 实测切页那一帧会闪：`currentTab` 是马上变的，而 `inner` 是 Scaffold
                        // 在布局阶段写进 `contentPadding` 的 —— 内容这一帧读到的还是**旧高度**，
                        // 于是内容先跳 52dp，下一帧再跳回来。日志实测：
                        // `tab=STATS inner=126.4 top=74.4` → `tab=STATS inner=178.6 top=126.6`。
                        //
                        // 改成把「展开态顶栏 + 状态栏」冻成常量 `baseTop`：四屏的内容起点
                        // 从此是同一个值，切页时一个像素都不动；统计页自己再把分段条那块加回来。
                        // 关键是 `inner` 给的是**当前**高度，会随折叠在 74.4 ↔ 126.4 之间变，
                        // 所以采样只在顶栏展开时做 —— 见下面的 `SideEffect`。
                        var baseTop by remember { mutableStateOf(Dp.Unspecified) }
                        var prevTab by remember { mutableStateOf(currentTab) }
                        val measuredTop = inner.calculateTopPadding()
                        // 还没采到基准时（冷启动第一帧、或进程被回收后恢复到某一页的滚动位置）
                        // 先用「当前高度 + 折进去的那一截」顶上 —— 两者相加就是这一页展开态的
                        // 真实高度。进程恢复那条路尤其需要：`measured` 此时是折叠态，直接用会让
                        // 内容整体高 52dp，等用户滚回顶部才「咔」地跳一下。
                        //
                        // 这个读法只在没有基准的那一两帧发生，平时走不到 —— `heightOffset`
                        // 是每帧都变的滚动量，在组合期常读会让这一整块跟着滚动反复重组。
                        val density = LocalDensity.current
                        fun expandedFallback(measured: Dp): Dp {
                            val px = currentBehavior.state.heightOffset
                            return if (px.isNaN()) {
                                measured
                            } else {
                                measured + with(density) { (-px).toDp() }
                            }
                        }
                        val topPadding = when {
                            baseTop != Dp.Unspecified -> baseTop
                            // 冷启动就落在统计页（没采过样）：这一帧的 measured 里已经含分段条，
                            // 先把它减掉顶上，等顶栏展开后再采样。
                            currentTab == Tab.STATS -> expandedFallback(measuredTop) - StatsTabBlock
                            else -> expandedFallback(measuredTop)
                        }
                        // 采样基准：**只在顶栏完全展开时采**。
                        //
                        // 这里踩过两次坑，第二次是 beta-2.01 的统计页：
                        //
                        // ① 切页那一帧 `measured` 还是上一页的顶栏高度（Scaffold 的 contentPadding
                        //    在布局阶段才写），在这一帧采样会把 52dp 的误差冻进去 —— 回首页时内容
                        //    先掉下去再弹回来，就是「闪一下」。所以要求 `prevTab == currentTab`。
                        // ② 更糟的是上一版「不在统计页就采」：首页滚到一半时顶栏是折叠态（74dp），
                        //    这个高度被当成基准冻住；统计页的顶栏比它高 52dp（多一条分段控件），
                        //    内容起点于是整体少了 52dp —— 第一张卡的标题被压在「画像 / 记录」底下，
                        //    往回滚到顶部也翻不出来，因为基准冻住了、不会自己改回来。
                        //
                        // 折叠位移在 `state.heightOffset` 里（px，0 = 展开，负值是折进去的那一截）。
                        // 只在它为 0 时采样，采到的就一定是「状态栏 + 展开态顶栏」这个真实起点；
                        // 四屏的这个值本来就一样（同一套大标题字号、同一个折叠高度），统计页那
                        // 一块分段条由本页自己加回去。`measuredTop > 0` 是冷启动第一帧的守卫：
                        // 那时 `inner` 还是默认的 0，采进去会让内容顶到状态栏上。
                        SideEffect {
                            val settled = prevTab == currentTab
                            val offset = currentBehavior.state.heightOffset
                            val expanded = !offset.isNaN() && offset >= -0.5f
                            if (settled && expanded && measuredTop > 0.dp) {
                                val sample = if (currentTab == Tab.STATS) {
                                    measuredTop - StatsTabBlock
                                } else {
                                    measuredTop
                                }
                                // 非统计页采到的就是四屏共用的基准，随时更新；统计页只在还没有
                                // 基准时补采一次 —— 它的 52dp 是减出来的，和另外三屏会有零点几
                                // dp 的差，反复采会把内容推得来回动一个像素。
                                if (baseTop == Dp.Unspecified ||
                                    (currentTab != Tab.STATS && baseTop != sample)
                                ) {
                                    baseTop = sample
                                }
                            }
                            prevTab = currentTab
                        }
                        // 底栏占的高度：胶囊 + 它离屏幕底边的那段。各屏把它加在滚动
                        // 内容末尾，最后一张卡才会停在胶囊上方，而不是被压住。
                        val bottomPadding = NavBarHeight + glassBarBottomGap()

                        // 滚动内容的最小高度 = 视口 + 1dp。
                        //
                        // `verticalScroll` 的滚动余量是「内容高 − 视口高」。数据少的时候
                        // （新装、日志空着、统计只有几个样本）内容不足一屏，余量就是 0，
                        // Compose 会把整段拖动直接丢掉：页面不滚、也不回弹，手感是死的。
                        // 同一台机器上只有设置页（内容长、有余量）才像样，差别就在这。
                        //
                        // 补 1dp 余量就够把拖动交还给 overscroll：短页面也能拉伸回弹，
                        // 1dp 本身滚不出来，视觉上等于没有。
                        val minContentHeight = maxHeight + 24.dp

                        // 四页横着排成一条，但**不带任何转场**。
                        //
                        // 用 pager 不是为了滑动，而是为了四页同时留在组合树里：每页的滚动位置、
                        // 顶栏折叠进度、统计页的两条子滚动都各自记着，切回来还是原来那屏。
                        // 平移与淡入淡出全关掉 —— `userScrollEnabled = false` 挡住了手势，
                        // 切换一律走 `scrollToPage`（瞬时落位）。点击底栏就是直接换页，
                        // 中间不滑过任何一页。
                        //
                        // `beyondViewportPageCount = 1`：预组合左右各一页。玻璃顶栏和底栏
                        // 磨的是整屏记录层，切过去时相邻页已经在里面画好了，不会空一帧。
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier
                                .fillMaxSize()
                                // 页在屏幕外沿还有一截，不裁会和顶栏磨砂带的采样区叠在一起。
                                .clipToBounds(),
                            userScrollEnabled = false,
                            beyondViewportPageCount = 1,
                            key = { Tab.entries[it] }
                        ) { page ->
                            val current = Tab.entries[page]

                            // 折叠顶栏靠这条连接：一次滚动的第一段位移被它吃掉，
                            // 换成顶栏的折叠进度，剩下的才落到内容上。
                            //
                            // 挂在**每一页**上（不是 pager 外面）：四页的大标题高度不同，
                            // 折叠进度各记各的；挂外面就只能挂当前页那一个，
                            // 页一划走连接还指着上一页，折叠进度会串。
                            val pageBehavior = when (current) {
                                Tab.HOME -> homeBehavior
                                Tab.STATS -> statsBehavior
                                Tab.JOURNAL -> journalBehavior
                                Tab.SETTINGS -> settingsBehavior
                            }

                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .nestedScroll(pageBehavior.nestedScrollConnection)
                            ) {
                                when (current) {
                                    Tab.HOME -> HomeScreen(
                                        onRescue = {
                                            rescueSession += 1
                                            rescue = true
                                        },
                                        onOpenJournal = {
                                            scope.launch {
                                                pagerState.scrollToPage(Tab.JOURNAL.ordinal)
                                            }
                                        },
                                        onOpenProfiles = { profileSheet = true },
                                        backdrop = backdrop,
                                        scrollState = homeScroll,
                                        topPadding = topPadding,
                                        bottomPadding = bottomPadding,
                                        minContentHeight = minContentHeight
                                    )

                                    Tab.STATS -> StatsScreen(
                                        backdrop = backdrop,
                                        scrollState = statsScroll,
                                        timelineScrollState = statsTimelineScroll,
                                        statsTab = statsTab,
                                        onStatsTabChange = { statsTab = it },
                                        // 分段控件在顶栏里，这一屏的内容要从它下面开始。
                                        headerBlock = StatsTabBlock,
                                        topPadding = topPadding,
                                        bottomPadding = bottomPadding,
                                        minContentHeight = minContentHeight
                                    )

                                    Tab.JOURNAL -> JournalScreen(
                                        scrollState = journalScroll,
                                        topPadding = topPadding,
                                        bottomPadding = bottomPadding,
                                        minContentHeight = minContentHeight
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
                                        topPadding = topPadding,
                                        bottomPadding = bottomPadding,
                                        minContentHeight = minContentHeight
                                    )
                                }
                            }
                        }
                    }
                }
            }

            GlassNavigationBar(
                items = navItems,
                // 高亮跟着「当前页」走。切换是瞬时的，这一项和正文永远在同一帧到位。
                selectedIndex = pagerState.currentPage,
                // 点底栏直接换页，没有滑过中间页的动画。
                //
                // 跨页点击曾经会一页页滑过去（首页 → 设置要经过统计、日志），顶栏标题连着
                // 翻三次、统计页的分段控件装上又卸下，顶栏高度来回跳。现在整条转场都去掉了：
                // 点哪一页就是哪一页，`scrollToPage` 不带插值。
                onSelect = { index ->
                    scope.launch {
                        pagerState.scrollToPage(index)
                    }
                },
                backdrop = backdrop,
                height = NavBarHeight,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    // 内容改成整屏铺开之后，底栏和内容是重叠的。显式抬一层：
                    // 组件的 visible 动画在 graphicsLayer 里做缩放/模糊，不保证
                    // 兄弟节点的绘制顺序不被这层影响。
                    .zIndex(1f)
                    // 两侧留出跟卡片一样的一圈：MIUI/HyperOS 的浮层底栏是「屏宽减两指」，
                    // miuix 的官方示例同样先套 `padding(horizontal = 24.dp)` 再放。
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
