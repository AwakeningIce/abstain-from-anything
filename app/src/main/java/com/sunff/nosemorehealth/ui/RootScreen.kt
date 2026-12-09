package com.sunff.nosemorehealth.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sunff.nosemorehealth.R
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

private enum class Tab(val label: String, @DrawableRes val icon: Int) {
    HOME("首页", R.drawable.ic_tab_home),
    STATS("统计", R.drawable.ic_tab_stats),
    JOURNAL("日志", R.drawable.ic_tab_journal),
    SETTINGS("设置", R.drawable.ic_tab_settings)
}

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
            }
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    if (tab == Tab.HOME) {
                        TextButton(onClick = { profileSheet = true }) {
                            Row {
                                Text(
                                    active?.displayName ?: "还没有开始",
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
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Tab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tab = item },
                        icon = {
                            Icon(
                                painter = painterResource(item.icon),
                                contentDescription = item.label
                            )
                        },
                        label = { Text(item.label, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }
        }
    ) { inner ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(inner)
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

                Tab.STATS -> StatsScreen()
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
}
