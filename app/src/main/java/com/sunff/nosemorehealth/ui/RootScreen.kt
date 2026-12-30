package com.sunff.nosemorehealth.ui

import android.Manifest
import android.view.RoundedCorner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.haooz.nexioui.navstack.LocalContentFrozen
import com.haooz.nexioui.navstack.LocalPageVisible
import com.haooz.nexioui.navstack.MainLayerTransition
import com.haooz.nexioui.navstack.NavStackDirection
import com.haooz.nexioui.navstack.NexioNavStack
import com.haooz.nexioui.navstack.rememberNavTransitionState
import com.haooz.nexioui.window.ScreenCornerRadiiPx
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.sunff.nosemorehealth.data.ProfileEntity
import com.sunff.nosemorehealth.domain.Categories
import com.sunff.nosemorehealth.ui.onboarding.OnboardingScreen
import com.sunff.nosemorehealth.ui.profile.EndProfileDialog
import com.sunff.nosemorehealth.ui.profile.ProfileDetailScreen
import com.sunff.nosemorehealth.ui.profile.ProfileSheet
import com.sunff.nosemorehealth.ui.profile.StartProfileSheet
import com.sunff.nosemorehealth.ui.rescue.RescueScreen
import com.sunff.nosemorehealth.ui.settings.SettingsDetailScreen
import com.sunff.nosemorehealth.ui.settings.SettingsSection
import com.sunff.nosemorehealth.ui.settings.UpdateScreen
import com.sunff.nosemorehealth.ui.theme.LocalAppToast
import com.sunff.nosemorehealth.ui.theme.LocalPageBackdrop
import com.sunff.nosemorehealth.ui.theme.NoMelt
import com.sunff.nosemorehealth.ui.theme.PageSwitchSpring
import com.sunff.nosemorehealth.ui.theme.rememberAppToast

/** 二级页路由。按 NexioUI 手册 §10.4 交给 NexioNavStack 管理。 */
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

    data class Settings(val section: SettingsSection) : SecondaryPage {
        override val routeKey = "settings:${section.name}"
    }

    data object Update : SecondaryPage {
        override val routeKey = "update"
    }
}

/** 首页大标题：自定义类目显示用户填的名字，敏感类目显示「这一段」。 */
private fun homeTitle(profile: ProfileEntity?): String =
    if (profile == null) {
        "还没有开始"
    } else if (profile.categoryId == Categories.CUSTOM.id && profile.displayName.isNotBlank()) {
        profile.displayName
    } else {
        Categories.of(profile.categoryId, profile.subTagId).homeTitle
    }

/** 实测屏幕物理圆角，供 NexioNavStack 转场裁切；读不到时用兜底圆角，不露直角。 */
@Composable
private fun rememberScreenCornerRadii(): ScreenCornerRadiiPx {
    val view = LocalView.current
    val density = LocalDensity.current
    return remember(view, density) {
        val insets = view.rootWindowInsets
        fun radius(pos: Int) = insets?.getRoundedCorner(pos)?.radius?.toFloat() ?: 0f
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
    val settings by vm.settings.collectAsState()
    val guard by vm.guard.collectAsState()
    val active by vm.activeProfile.collectAsState()
    val profiles by vm.profiles.collectAsState()
    val activeStats by vm.activeStats.collectAsState()

    var tabIndex by rememberSaveable { mutableIntStateOf(MainTab.HOME.ordinal) }
    val shift = remember { androidx.compose.animation.core.Animatable(tabIndex.toFloat()) }
    LaunchedEffect(tabIndex) {
        shift.animateTo(targetValue = tabIndex.toFloat(), animationSpec = PageSwitchSpring)
    }

    val behaviors = rememberMainScrollBehaviors()
    val scrolls = MainScrollStates(
        home = rememberScrollState(),
        stats = rememberScrollState(),
        statsTimeline = rememberScrollState(),
        journal = rememberScrollState(),
        settings = rememberScrollState(),
    )

    var rescueSession by rememberSaveable { mutableIntStateOf(0) }
    var statsTab by rememberSaveable { mutableIntStateOf(0) }
    var profileSheet by rememberSaveable { mutableStateOf(false) }
    var startSheet by rememberSaveable { mutableStateOf(false) }
    var endDialog by rememberSaveable { mutableStateOf(false) }
    var rescueBackRequest by remember { mutableIntStateOf(0) }
    var settingsQuery by remember { mutableStateOf("") }
    var settingsExpanded by remember { mutableStateOf(false) }

    // 结果提示统一走系统 Toast（红线 9）：自动取消上一条防堆积。
    val toast = rememberAppToast()
    fun notice(text: String) = toast.show(text)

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
            rescueBackRequest = 0
            pushPage(SecondaryPage.Rescue(rescueSession))
        }
    }

    val introRequired = guard.ready && !settings.onboarded
    LaunchedEffect(introRequired, stack) {
        if (introRequired &&
            stack.none { it is SecondaryPage.Onboarding } &&
            stack.none { it is SecondaryPage.Rescue }
        ) {
            pushPage(SecondaryPage.Onboarding(replay = false))
        }
    }

    // 整页唯一采样层：Scaffold 顶栏/底栏/浮层共用这一个 backdrop 引用（手册 §1 / §2.5.2）。
    val backdrop = rememberLayerBackdrop()

    CompositionLocalProvider(LocalAppToast provides toast) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val pageWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            MainLayerTransition(state = mainTransition) {
                NoMelt {
                    CompositionLocalProvider(LocalPageBackdrop provides backdrop) {
                        MainShell(
                            tabIndex = tabIndex,
                            onSelectTab = { index ->
                                tabIndex = index
                                if (MainTab.entries[index] != MainTab.SETTINGS) {
                                    settingsExpanded = false
                                    settingsQuery = ""
                                }
                            },
                            shift = shift,
                            pageWidthPx = pageWidthPx,
                            backdrop = backdrop,
                            behaviors = behaviors,
                            scrolls = scrolls,
                            homeTitle = homeTitle(active),
                            statsTab = statsTab,
                            onStatsTabChange = { statsTab = it },
                            settingsQuery = settingsQuery,
                            onSettingsQueryChange = { settingsQuery = it },
                            settingsExpanded = settingsExpanded,
                            onSettingsExpandedChange = { settingsExpanded = it },
                            onOpenProfiles = { profileSheet = true },
                            onOpenJournal = { tabIndex = MainTab.JOURNAL.ordinal },
                            onRescue = {
                                rescueSession += 1
                                rescueBackRequest = 0
                                pushPage(SecondaryPage.Rescue(rescueSession))
                            },
                            onOpenSection = {
                                settingsExpanded = false
                                pushPage(
                                    if (it == SettingsSection.Update) SecondaryPage.Update
                                    else SecondaryPage.Settings(it)
                                )
                            },
                            onReplayIntro = {
                                settingsExpanded = false
                                pushPage(SecondaryPage.Onboarding(replay = true))
                            },
                            onOutOfWindow = { notice("只能改最近 3 天") },
                        )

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
                            onConfirm = { category, subTag, goal, displayName ->
                                startSheet = false
                                vm.startProfile(
                                    categoryId = category.id,
                                    subTagId = subTag?.id,
                                    displayName = displayName,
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
                        is SecondaryPage.Onboarding -> if (top.replay) popPage()
                        is SecondaryPage.Rescue -> rescueBackRequest += 1
                        else -> popPage()
                    }
                },
                predictiveBackEnabled = { false },
            ) { _, page ->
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
                            onNotice = ::notice,
                            onClose = {
                                popPage()
                                vm.refresh()
                            }
                        )

                        is SecondaryPage.Settings -> SettingsDetailScreen(
                            section = page.section,
                            onBack = { popPage() },
                            onReplayIntro = { pushPage(SecondaryPage.Onboarding(replay = true)) },
                            onRequestNotificationPermission = {
                                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        )

                        is SecondaryPage.Update -> UpdateScreen(onBack = { popPage() })
                    }
                }
            }
        }
    }
}
