package com.sunff.nosemorehealth.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sunff.nosemorehealth.R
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
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold

private enum class Tab(val label: String, @DrawableRes val icon: Int) {
    HOME("首页", R.drawable.ic_tab_home),
    STATS("统计", R.drawable.ic_tab_stats),
    JOURNAL("日志", R.drawable.ic_tab_journal),
    SETTINGS("设置", R.drawable.ic_tab_settings)
}

/**
 * 顶栏标题。类目名按 `Category.homeTitleOf` 走：敏感类目显示「这一段」，
 * 其余照旧。这里不读 `profile.displayName`，否则改一次类目名就得迁移一次数据。
 */
private fun homeTitle(profile: ProfileEntity?): String =
    if (profile == null) "还没有开始"
    else Categories.of(profile.categoryId, profile.subTagId).homeTitle

@OptIn(ExperimentalMaterial3Api::class)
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
        backgroundColor = MaterialTheme.colorScheme.background
    )

    // 图标是 24dp 的 vector drawable，GlassNavigationItem 要 ImageVector，就地转。
    //
    // 这里没有用 Tab.entries.map { } 是有原因的：ImageVector.vectorResource 是
    // @Composable，放进 map 的 lambda 里过不了编译器。所以逐个取，顺序必须与
    // Tab 枚举保持一致（HOME / STATS / JOURNAL / SETTINGS），selectedIndex
    // 直接用 tab.ordinal 就靠这个对应关系。
    val homeIcon = ImageVector.vectorResource(R.drawable.ic_tab_home)
    val statsIcon = ImageVector.vectorResource(R.drawable.ic_tab_stats)
    val journalIcon = ImageVector.vectorResource(R.drawable.ic_tab_journal)
    val settingsIcon = ImageVector.vectorResource(R.drawable.ic_tab_settings)

    val navItems = listOf(
        GlassNavigationItem(homeIcon, Tab.HOME.label, Tab.HOME.label),
        GlassNavigationItem(statsIcon, Tab.STATS.label, Tab.STATS.label),
        GlassNavigationItem(journalIcon, Tab.JOURNAL.label, Tab.JOURNAL.label),
        GlassNavigationItem(settingsIcon, Tab.SETTINGS.label, Tab.SETTINGS.label)
    )

    // miuix 的浮层不自己开窗口：面板和对话框都把自己注册进「最近的一个 miuix Scaffold」
    // 的 popup 槽位，由那个 Scaffold 统一画在所有内容之上。所以最外面得有一个这样的宿主。
    // 这一层只是宿主：透明底、不吃 insets、不放任何栏，布局上等于不存在。
    MiuixScaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { _ ->
        Box(Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            if (tab == Tab.HOME) {
                                TextButton(onClick = { profileSheet = true }) {
                                    Row {
                                        Text(
                                            // 敏感类目在顶栏隐去，换成「这一段」——
                                            // 手机是会被旁人瞥见的东西，而这个标题就在最上面。
                                            homeTitle(active),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            "▾",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            } else {
                                Text(tab.label, style = MaterialTheme.typography.titleLarge)
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        )
                    )
                },
                bottomBar = {
                    // 透明占位。作用只有一个：让 Scaffold 的 innerPadding 把底部让出来，
                    // 内容不至于被玻璃胶囊压住。真正画出来的导航栏是外层那个浮层。
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(GlassNavigationBarDefaults.Height)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    )
                }
            ) { inner ->
                // 记录层铺满整屏 —— 注意是**整屏**，不是 `padding(inner)` 之后那一块。
                // 玻璃的采样按屏幕坐标取；记录层要是被顶栏和内边距让出一截，磨到的
                // 就不是面板正下方那块，而是它上面一截，看起来像「玻璃没生效」。
                Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                    Box(Modifier.fillMaxSize().padding(inner)) {
                        when (tab) {
                            Tab.HOME -> HomeScreen(
                                onRescue = {
                                    rescueSession += 1
                                    rescue = true
                                },
                                onOpenJournal = { tab = Tab.JOURNAL },
                                onOpenProfiles = { profileSheet = true },
                                backdrop = backdrop
                            )

                            Tab.STATS -> StatsScreen(backdrop = backdrop)
                            Tab.JOURNAL -> JournalScreen()
                            Tab.SETTINGS -> SettingsScreen(
                                onReplayIntro = { introOpen = true },
                                onRequestNotificationPermission = {
                                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                // 设置页里的时间面板和三个导入对话框都是玻璃的，
                                // backdrop 得从这一层传下去：它们磨的是整屏记录层。
                                backdrop = backdrop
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
                modifier = Modifier.align(Alignment.BottomCenter)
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
