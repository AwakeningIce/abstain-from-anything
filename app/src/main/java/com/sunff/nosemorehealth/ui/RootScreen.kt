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
        RescueScreen(
            sessionKey = rescueSession,
            onClose = {
                rescue = false
                vm.refresh()
            }
        )
        return
    }

    if (profileSheet) {
        ProfileSheet(
            profiles = profiles,
            active = active,
            activeDays = activeStats?.currentDays ?: 0,
            onDismiss = { profileSheet = false },
            onOpenHistory = { p ->
                profileSheet = false
                detailProfileId = p.id
            },
            onEndActive = { endDialog = true },
            onStartNew = {
                profileSheet = false
                startSheet = true
            }
        )
    }

    if (startSheet) {
        StartProfileSheet(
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
    }

    if (endDialog) {
        val p = active
        if (p == null) {
            endDialog = false
        } else {
            EndProfileDialog(
                displayName = p.displayName,
                onDismiss = { endDialog = false },
                onConfirm = { reason ->
                    endDialog = false
                    vm.endProfile(p.id, reason)
                }
            )
        }
    }

    // ---- 玻璃导航栏 ----
    //
    // 玻璃要"看见"背后的东西，所以先在内容上挂一层记录。
    //
    // backgroundColor 是兜底，不能省：内容只铺到 innerPadding 之内，
    // 导航栏那一条（54dp + 系统手势条）内容是没画到的。没有这个底色，
    // 玻璃采样到的是透明，胶囊会变成一块空洞。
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
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .layerBackdrop(backdrop)
            ) {
                when (tab) {
                    Tab.HOME -> HomeScreen(
                        onRescue = {
                            rescueSession += 1
                            rescue = true
                        },
                        onOpenJournal = { tab = Tab.JOURNAL },
                        onOpenProfiles = { profileSheet = true }
                    )

                    Tab.STATS -> StatsScreen(backdrop = backdrop)
                    Tab.JOURNAL -> JournalScreen()
                    Tab.SETTINGS -> SettingsScreen(
                        onReplayIntro = { introOpen = true },
                        onRequestNotificationPermission = {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    )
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
    }
}
