package com.sunff.nosemorehealth.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sunff.nosemorehealth.R
import com.sunff.nosemorehealth.ui.home.HomeScreen
import com.sunff.nosemorehealth.ui.journal.JournalScreen
import com.sunff.nosemorehealth.ui.onboarding.OnboardingScreen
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

    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var rescue by rememberSaveable { mutableStateOf(false) }
    var rescueSession by rememberSaveable { mutableIntStateOf(0) }
    var introOpen by rememberSaveable { mutableStateOf(false) }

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
            onDone = {
                introOpen = false
                if (introRequired) {
                    vm.completeOnboarding()
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        )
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (tab != Tab.HOME) {
                CenterAlignedTopAppBar(
                    title = { Text(tab.label, style = MaterialTheme.typography.titleLarge) },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            }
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
                    onOpenJournal = { tab = Tab.JOURNAL }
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
