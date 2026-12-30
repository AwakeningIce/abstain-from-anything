package com.sunff.nosemorehealth.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.dropdown.OptionDropdownMenu
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.numberpicker.NumberPicker
import com.haooz.nexioui.progressbar.ProgressBar
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.segmentedcontrol.SegmentedControl
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.sunff.nosemorehealth.BuildConfig
import com.sunff.nosemorehealth.R
import com.sunff.nosemorehealth.alarm.ReminderCenter
import com.sunff.nosemorehealth.data.Exporter
import com.sunff.nosemorehealth.data.Graph
import com.sunff.nosemorehealth.data.QuotePack
import com.sunff.nosemorehealth.domain.Confidence
import com.sunff.nosemorehealth.domain.Quotes
import com.sunff.nosemorehealth.domain.ReminderPlanner
import com.sunff.nosemorehealth.domain.RiskWindow
import com.sunff.nosemorehealth.ui.AppViewModel
import com.sunff.nosemorehealth.ui.theme.AccentLabels
import com.sunff.nosemorehealth.ui.theme.AppCardSpacing
import com.sunff.nosemorehealth.ui.theme.CardDivider
import com.sunff.nosemorehealth.ui.theme.LocalPageBackdrop
import com.sunff.nosemorehealth.ui.theme.MaterialLevelLabels
import com.sunff.nosemorehealth.ui.theme.NoMelt
import com.sunff.nosemorehealth.ui.theme.PageHorizontalPadding
import com.sunff.nosemorehealth.ui.theme.PrimaryActionHeight
import com.sunff.nosemorehealth.ui.theme.SlotTextButton
import kotlinx.coroutines.launch

/** 「我的」页分组明细路由。分类首页只做导航，具体设置落在各自的二级页。 */
enum class SettingsSection(val title: String, val keywords: String = "") {
    Appearance("外观与玻璃材质", "纯黑 深色 材质 柔光 液态 磨砂 色调 颜色 墨绿 雾蓝 石墨 灰紫"),
    Alerts("高危时段预警", "提醒 预警 时段 来源 时间 通知 精确闹钟 电池优化"),
    Quotes("文案包与提示音", "格言 文案 联网 JSON 地址 更新 提示音"),
    DayCut("切日与作息分界线", "04:00 凌晨 熬夜 作息 两套数字 周期 最长纪录"),
    Update("检查更新", "版本 更新 GitHub 下载 新版本 beta"),
    About("关于应用", "版本 关于 账号 隐私 首次说明"),
    Data("数据备份与导出", "数据 记录链 系统时间 可改性 存放位置 导出 恢复 导入 JSON")
}

/**
 * 分类设置项的二级页。
 *
 * 按 NexioUI 手册 §10.4：二级页由 `NexioNavStack` 托管转场与返回手势，
 * 页内自建唯一采样层与 `Scaffold` 弹层宿主，再沿用标准设置页配方
 * （`SmallTitle` → `Card` → `SwitchPreference` / `ArrowPreference`）。
 */
@Composable
fun SettingsDetailScreen(
    section: SettingsSection,
    onBack: () -> Unit,
    onReplayIntro: () -> Unit,
    onRequestNotificationPermission: () -> Unit
) {
    val vm: AppViewModel = viewModel()
    val settings by vm.settings.collectAsState()
    val guard by vm.guard.collectAsState()
    val profile by vm.profile.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val backdrop = rememberLayerBackdrop()
    val scrollBehavior = rememberSharedScrollBehavior()
    val scrollState = rememberScrollState()
    val dialogBackdrop = overlayDialogBackdrop(backdrop)

    // 从系统设置页返回时刷新权限状态，否则「未授权」会一直挂在屏幕上。
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick += 1 }
    val notificationsOn = remember(tick) { ReminderCenter.notificationsAllowed(context) }
    val exactAlarmOn = remember(tick) { ReminderCenter.canScheduleExact(context) }
    val batteryFree = remember(tick) {
        context.getSystemService(PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(context.packageName) == true
    }

    var editingIndex by remember { mutableIntStateOf(-1) }
    var editHour by remember { mutableIntStateOf(0) }
    var editMinute by remember { mutableIntStateOf(0) }
    LaunchedEffect(editingIndex) {
        if (editingIndex == 0 || editingIndex == 1) {
            val minute = if (editingIndex == 0) settings.alertMinuteOne else settings.alertMinuteTwo
            editHour = minute / 60
            editMinute = minute % 60
        }
    }

    var urlDraft by remember(settings.quotesUrl) { mutableStateOf(settings.quotesUrl) }
    var packBusy by remember { mutableStateOf(false) }
    var packMessage by remember { mutableStateOf<String?>(null) }

    var exportBody by remember { mutableStateOf<String?>(null) }
    var exportMsg by remember { mutableStateOf<String?>(null) }
    val saveSnapshot = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val body = exportBody
        exportBody = null
        if (uri != null && body != null) {
            exportMsg = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(body.toByteArray(Charsets.UTF_8))
                } ?: error("拿不到写入通道")
                "已写入所选位置"
            }.getOrElse { "写不进去：${it.message ?: "未知原因"}" }
        }
    }

    CompositionLocalProvider(LocalPageBackdrop provides backdrop) {
        val topPadding = topBarContentTopPadding(scrollBehavior)
        // 手册 §2.3 / §12：二级页静态时停止离屏采样；设置项变更、滚动停稳、权限刷新都入指纹。
        val pageRecordKey = remember(
            section, settings, scrollState.value, topPadding, tick,
            editingIndex, urlDraft, packMessage, exportMsg
        ) {
            listOf(
                section, settings, scrollState.value, topPadding, tick,
                editingIndex, urlDraft, packMessage, exportMsg
            )
        }
        val pageMustRecord = remember(scrollState, scrollBehavior) {
            { scrollState.isScrollInProgress || scrollBehavior.edge.overScrollPx != 0f }
        }
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = NexioTheme.colorScheme.surface,
            topBar = {
                ProgressiveBlurTopBar(
                    backdrop = backdrop,
                    height = topPadding,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CollapsibleTopAppBar(
                        title = section.title,
                        showLargeTitle = false,
                        scrollBehavior = scrollBehavior,
                        startAction = { alpha, _ ->
                            IconButton(
                                onClick = onBack,
                                backdrop = backdrop,
                                icon = NexioIcons.ChevronBackward,
                                contentDescription = "返回",
                                backdropAlpha = alpha
                            )
                        }
                    )
                }
            }
        ) { inner ->
            Box(
                Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop, recordKey = pageRecordKey, mustRecord = pageMustRecord)
            ) {
                Box(Modifier.fillMaxSize().background(NexioTheme.colorScheme.surface))
                // 补足滚动内容高度：外观等分类只有一张卡，不足一屏时 verticalScroll 没有滚动区间，
                // 全局 NexioOverscrollFactory 进不了越界分支，下拉回弹会消失。
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val minContentHeight = maxHeight + 80.dp
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .scrollEdge(scrollState, scrollBehavior, overscroll = false)
                            .scrollEndHaptic()
                            .padding(horizontal = PageHorizontalPadding)
                    ) {
                        Column(Modifier.fillMaxWidth().heightIn(min = minContentHeight)) {
                    Spacer(Modifier.height(10.dp + topPadding))

                    when (section) {
                        SettingsSection.Appearance -> {
                            SmallTitle("材质", insideMargin = DetailSectionTitle)
                            Card(
                                Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp)
                            ) {
                                PresetPicker(
                                    options = MaterialLevelLabels,
                                    selectedIndex = settings.materialLevel,
                                    onSelect = { index -> vm.update { it.copy(materialLevel = index) } }
                                )
                            }

                            Spacer(Modifier.height(AppCardSpacing))
                            SmallTitle("色调", insideMargin = DetailSectionTitle)
                            Card(
                                Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp)
                            ) {
                                PresetPicker(
                                    options = AccentLabels,
                                    selectedIndex = settings.accentIndex,
                                    onSelect = { index -> vm.update { it.copy(accentIndex = index) } }
                                )
                                RowDivider()
                                NexioText(
                                    "低饱和中性色，冷静、不刺激；只提供预设，不开放自由调色。",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(NoteMargin)
                                )
                                RowDivider()
                                AccentPreview()
                            }
                        }

                        SettingsSection.Alerts -> {
                            SmallTitle("预警", insideMargin = DetailSectionTitle)
                            Card(
                                Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp)
                            ) {
                                SwitchPreference(
                                    checked = settings.alertsEnabled,
                                    onCheckedChange = { on -> vm.update { it.copy(alertsEnabled = on) } },
                                    title = "高危时段提醒",
                                    summary = "在你统计出来的时段前 30 分钟推一条"
                                )

                                if (settings.alertsEnabled) {
                                    RowDivider()

                                    OptionDropdownMenu(
                                        title = "时段来源",
                                        entry = DropdownEntry(
                                            items = listOf("数据统计", "手动指定").mapIndexed { index, name ->
                                                DropdownItem(
                                                    text = name,
                                                    selected = (index == 0) == settings.alertsFromData,
                                                    onClick = { vm.update { it.copy(alertsFromData = index == 0) } }
                                                )
                                            }
                                        ),
                                        liquidGlassBackdrop = dialogBackdrop
                                    )

                                    val usingData = settings.alertsFromData && profile.confidence != Confidence.LOW
                                    NexioText(
                                        text = if (usingData) {
                                            "按样本算出的时段：${profile.windows.size} 个 · 置信度 ${profile.confidence.label}"
                                        } else {
                                            "样本不足，暂时用下面两个时间点兜底 · 置信度 低"
                                        },
                                        style = NexioTheme.textStyles.footnote1,
                                        color = NexioTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                                    )

                                    if (usingData && profile.windows.isNotEmpty()) {
                                        profile.windows.forEach { window -> WindowLine(window) }
                                    }

                                    RowDivider()

                                    TimeRow(
                                        label = "时间一",
                                        minuteOfDay = settings.alertMinuteOne,
                                        onClick = { editingIndex = 0 }
                                    )
                                    TimeRow(
                                        label = "时间二",
                                        minuteOfDay = settings.alertMinuteTwo,
                                        onClick = { editingIndex = 1 }
                                    )

                                    NoteNexioText(
                                        "这两个时间只在样本不足时使用。数据够了会自动切到统计时段，不会悄悄改掉你手填的值。"
                                    )

                                    RowDivider()

                                    PermissionRow(
                                        title = "通知权限",
                                        granted = notificationsOn,
                                        grantedLabel = "已允许",
                                        hint = "没有通知权限，预警发不出来",
                                        onAction = { onRequestNotificationPermission() }
                                    )
                                    PermissionRow(
                                        title = "精确闹钟",
                                        granted = exactAlarmOn,
                                        grantedLabel = "已允许",
                                        hint = "没有它，提醒会迟到几十分钟",
                                        onAction = { openExactAlarmSettings(context) }
                                    )
                                    PermissionRow(
                                        title = "电池优化",
                                        granted = batteryFree,
                                        grantedLabel = "已豁免",
                                        hint = "国产系统会限制后台，建议把本应用设为不限制",
                                        onAction = { openBatterySettings(context) }
                                    )
                                }
                            }
                        }

                        SettingsSection.Quotes -> {
                            SmallTitle("文案包", insideMargin = DetailSectionTitle)
                            Card(
                                Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp)
                            ) {
                                SwitchPreference(
                                    checked = settings.remoteQuotesEnabled,
                                    onCheckedChange = { on -> vm.update { it.copy(remoteQuotesEnabled = on) } },
                                    title = "允许联网下载文案",
                                    summary = "只下载文本，不上传任何东西"
                                )

                                if (settings.remoteQuotesEnabled) {
                                    RowDivider()

                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 8.dp)
                                    ) {
                                        TextField(
                                            value = urlDraft,
                                            onValueChange = { urlDraft = it },
                                            modifier = Modifier.fillMaxWidth(),
                                            label = "JSON 地址",
                                            useLabelAsPlaceholder = true,
                                            singleLine = true
                                        )
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Button(
                                            onClick = {
                                                val url = urlDraft.trim()
                                                vm.update { it.copy(quotesUrl = url) }
                                                packBusy = true
                                                packMessage = null
                                                scope.launch {
                                                    val result = QuotePack.update(context, url)
                                                    result.onSuccess { count ->
                                                        Quotes.installExtra(QuotePack.cached(context))
                                                        vm.update { it.copy(lastPackUpdate = System.currentTimeMillis()) }
                                                        packMessage = "已更新 $count 条"
                                                    }.onFailure {
                                                        packMessage = "没更新成功：${it.message ?: "未知原因"}"
                                                    }
                                                    packBusy = false
                                                }
                                            },
                                        enabled = !packBusy && urlDraft.startsWith("http"),
                                        cornerRadius = 16.dp,
                                        minHeight = PrimaryActionHeight,
                                        colors = ButtonDefaults.buttonColorsPrimary()
                                        ) {
                                            NexioText(
                                                if (packBusy) "更新中…" else "立即更新",
                                                style = NexioTheme.textStyles.button
                                            )
                                        }
                                        Spacer(Modifier.weight(1f))
                                        NexioText(
                                            packMessage ?: lastUpdateNexioText(settings.lastPackUpdate),
                                            style = NexioTheme.textStyles.footnote1,
                                            color = NexioTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    NoteNexioText(
                                        "更新失败不影响使用：内置 ${Quotes.all.size} 条一直可用。请求里不带设备信息，也不带任何标识。"
                                    )
                                }
                            }
                        }

                        SettingsSection.DayCut -> {
                            SmallTitle("作息与计数", insideMargin = DetailSectionTitle)
                            Card(
                                Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp)
                            ) {
                                BasicComponent(
                                    title = "切日时间",
                                    summary = "凌晨 04:00 之前算前一天，熬夜不切两天"
                                )
                                RowDivider()
                                BasicComponent(
                                    title = "记录可改性",
                                    summary = "正文与标签只可追加；发生时间可改（最近 3 天），每次改动都写进链"
                                )
                                RowDivider()
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp)
                                ) {
                                    NexioText(
                                        "两套数字",
                                        style = NexioTheme.textStyles.title4,
                                        color = NexioTheme.colorScheme.onSurface
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    NexioText(
                                        "「当前周期」会归零，紧张感留着；「最长纪录」和「近 30 天次数」永不归零，真实进度留着。\n" +
                                            "一次失误抹掉四十天，才是让人卸载这个 app 的真正原因。",
                                        style = NexioTheme.textStyles.footnote1,
                                        color = NexioTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // 更新页已独立为 UpdateScreen，由 RootScreen 直接路由，不在这里混排。
                        SettingsSection.Update -> Unit

                        SettingsSection.About -> {
                            AboutHero()
                            SmallTitle("关于", insideMargin = DetailSectionTitle)
                            Card(
                                Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp)
                            ) {
                                BasicComponent(
                                    title = "版本",
                                    endActions = {
                                        NexioText(
                                            "${BuildConfig.VERSION_NAME} · Build ${BuildConfig.VERSION_CODE}",
                                            style = NexioTheme.textStyles.footnote1,
                                            color = NexioTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )
                                BasicComponent(title = "账号", summary = "没有账号，也没有服务器")
                                BasicComponent(
                                    title = "数据存放",
                                    summary = "只在本机数据库，不上传、不进系统备份"
                                )

                                RowDivider()

                                ArrowPreference(
                                    title = "重看一遍首次说明",
                                    onClick = onReplayIntro
                                )
                            }

                            Spacer(Modifier.height(16.dp))
                            SmallTitle("致谢", insideMargin = DetailSectionTitle)
                            Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(18.dp)) {
                                NexioText(
                                    "界面基于 NexioUI 与 SoftGlass 构建；图标与控件全部取自组件库标准集。",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        SettingsSection.Data -> {
                            SmallTitle("数据", insideMargin = DetailSectionTitle)
                            Card(
                                Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp)
                            ) {
                                BasicComponent(
                                    title = "记录链",
                                    summary = if (!guard.ready) {
                                        "检查中…"
                                    } else if (guard.chainIntact) {
                                        "完整"
                                    } else {
                                        "断裂：有记录被数据库层面改过"
                                    }
                                )
                                BasicComponent(
                                    title = "系统时间",
                                    summary = if (!guard.ready) {
                                        "检查中…"
                                    } else if (guard.clockTampered) {
                                        "检测到回拨"
                                    } else {
                                        "正常"
                                    }
                                )
                                BasicComponent(title = "存放位置", summary = "只在本机数据库，不上传、不备份")

                                RowDivider()

                                NoteNexioText(
                                    "手机丢了、刷机、误卸载，数据就是一次性消失——这是「不进系统备份」的代价。所以要留一份在外面。"
                                )

                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            exportMsg = null
                                            scope.launch {
                                                val json = runCatching { Graph.repo(context).exportJson() }.getOrElse {
                                                    exportMsg = "生成失败：${it.message ?: "未知原因"}"
                                                    return@launch
                                                }
                                                exportBody = json
                                                exportMsg = "选个位置保存"
                                                saveSnapshot.launch(Exporter.fileName())
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        cornerRadius = 16.dp,
                                        minHeight = PrimaryActionHeight,
                                        colors = ButtonDefaults.buttonColorsPrimary()
                                    ) {
                                        NexioText("导出快照（JSON）", style = NexioTheme.textStyles.button)
                                    }
                                }

                                if (exportMsg != null) {
                                    NexioText(
                                        exportMsg!!,
                                        style = NexioTheme.textStyles.footnote1,
                                        color = NexioTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
                                    )
                                }

                                NoteNexioText(
                                    "导出的文件是完整明文：破戒记录、欲望事件、日记正文都在里面，没有任何加密。" +
                                        "放在哪由你选，但也请记得用完删掉。"
                                )

                                RowDivider()

                                BasicComponent(
                                    title = "从备份恢复",
                                    summary = "只收本应用导出的 JSON，写库之前会先逐条重算记录链；对不上就一条都不写。" +
                                        "本机是空的就恢复成当前档案；已经有数据，就只作只读历史导入——现有记录不会被覆盖。"
                                )

                                ImportBackupButton(
                                    backdrop = backdrop,
                                    onImported = { vm.reloadAfterImport() }
                                )

                                NoteNexioText("换机时更快的路子：新机上先别走完首次说明，那一页底部就有同一个入口。")
                            }
                        }
                    }

                    Spacer(Modifier.height(inner.calculateBottomPadding() + 24.dp))
                        }
                    }
                }
            }
        }

        TimeSheet(
            show = editingIndex >= 0,
            hour = editHour,
            minute = editMinute,
            backdrop = backdrop,
            onHour = { editHour = it },
            onMinute = { editMinute = it },
            onDismiss = { editingIndex = -1 },
            onConfirm = {
                val minute = editHour * 60 + editMinute
                vm.update {
                    if (editingIndex == 0) it.copy(alertMinuteOne = minute)
                    else it.copy(alertMinuteTwo = minute)
                }
                editingIndex = -1
            }
        )
    }
}

/** 模板七：居中品牌 Hero，G2 连续圆角图标 + 主色品牌名 + tnum 版本号。 */
@Composable
private fun AboutHero() {
    val scheme = NexioTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 自适应图标 R.mipmap.ic_launcher 是 <adaptive-icon>，painterResource 不支持；
        // 按模板七叠加 background + 1.65f 缩放的 foreground，抵消图标主体收拢，
        // 使关于页 Hero 的主体视觉占比与桌面图标一致、边距正常。
        Box(
            modifier = Modifier
                .size(86.dp)
                .clip(ContinuousRoundedRectangle(22.dp)),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_background),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = "应用图标",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { scaleX = 1.65f; scaleY = 1.65f }
            )
        }
        Spacer(Modifier.height(14.dp))
        NexioText(
            "戒掉任何事",
            style = NexioTheme.textStyles.title3,
            color = scheme.primary
        )
        Spacer(Modifier.height(4.dp))
        NexioText(
            "${BuildConfig.VERSION_NAME} · Build ${BuildConfig.VERSION_CODE}",
            style = NexioTheme.textStyles.footnote2.copy(fontFeatureSettings = "tnum"),
            color = scheme.onSurfaceVariant
        )
    }
}

private val DetailSectionTitle = PaddingValues(start = 2.dp, end = 2.dp, top = 6.dp, bottom = 12.dp)
private val NoteMargin = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)

/**
 * 色调预览：全部用 NexioUI 现成控件搭，不自绘色块。
 * 切换上面的色调预设时，主按钮、次按钮、开关与进度条会同步呈现当前强调色。
 */
@Composable
private fun AccentPreview() {
    var previewSwitch by remember { mutableStateOf(true) }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        NexioText(
            "效果预览",
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                modifier = Modifier.weight(1f),
                cornerRadius = 16.dp,
                minHeight = PrimaryActionHeight,
                colors = ButtonDefaults.buttonColorsPrimary(),
                onClick = {}
            ) {
                NexioText("我有点想", style = NexioTheme.textStyles.button)
            }
            FlatTextButton(
                text = "记一笔",
                onClick = {},
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        SwitchPreference(
            checked = previewSwitch,
            onCheckedChange = { previewSwitch = it },
            title = "开关与状态",
            summary = "预览当前色调下的开关与进度"
        )
        ProgressBar(
            progress = 0.62f,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
        )
        NexioText(
            "仅预览配色，不产生记录。",
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * 预设档选择器：严格照 NexioUI gallery 的 `GlassStage` 写，材质档与色调档共用。
 *
 * 单独录一层不透明底色给 `SegmentedControl` 采样，玻璃滑块画在这层之外；
 * 不能直接把页面那个 `backdrop` 传进来，否则滑块会采样自己所在的录制层，
 * 造成 RenderNode 自引用、RenderThread 递归崩溃。
 */
@Composable
private fun PresetPicker(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val stage = rememberLayerBackdrop()
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 14.dp)
    ) {
        Box(
            Modifier
                .matchParentSize()
                .layerBackdrop(stage, recordKey = NexioTheme.isDark)
        ) {
            Box(Modifier.matchParentSize().background(NexioTheme.colorScheme.surfaceContainer))
        }
        SegmentedControl(
            options = options,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            backdrop = stage,
            modifier = Modifier.fillMaxWidth().align(Alignment.Center)
        )
    }
}

private fun lastUpdateNexioText(at: Long): String =
    if (at <= 0L) "还没有更新过" else "上次更新：${ReminderPlanner.dateOf(at).let { "${it.monthValue} 月 ${it.dayOfMonth} 日" }}"

@Composable
private fun RowDivider() {
    CardDivider(horizontalPadding = 16.dp)
}

@Composable
private fun NoteNexioText(text: String) {
    NexioText(
        text,
        style = NexioTheme.textStyles.footnote1,
        color = NexioTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(NoteMargin)
    )
}

@Composable
private fun WindowLine(window: RiskWindow) {
    val lead = (window.startHour * 60 - 30 + 24 * 60) % (24 * 60)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NexioText(
            "${window.weekdayLabel} ${window.hourLabel}",
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurface
        )
        Spacer(Modifier.weight(1f))
        NexioText(
            "预警 ${"%02d:%02d".format(lead / 60, lead % 60)}",
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.primary
        )
    }
}

@Composable
private fun TimeRow(label: String, minuteOfDay: Int, onClick: () -> Unit) {
    BasicComponent(
        title = label,
        onClick = onClick,
        endActions = {
            NexioText(
                ReminderPlanner.format(minuteOfDay),
                style = NexioTheme.textStyles.title4,
                color = NexioTheme.colorScheme.primary
            )
        }
    )
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    grantedLabel: String,
    hint: String,
    onAction: () -> Unit
) {
    BasicComponent(
        title = title,
        summary = if (granted) null else hint,
        endActions = {
            if (granted) {
                NexioText(
                    grantedLabel,
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.primary
                )
            } else {
                FlatTextButton(
                    text = "去开启",
                    onClick = onAction,
                    textStyle = NexioTheme.textStyles.footnote1,
                    colors = ButtonDefaults.textButtonColors(
                        alpha = 0f,
                        textColor = NexioTheme.colorScheme.primary
                    )
                )
            }
        }
    )
}

@Composable
private fun TimeSheet(
    show: Boolean,
    hour: Int,
    minute: Int,
    backdrop: GlassBackdrop,
    onHour: (Int) -> Unit,
    onMinute: (Int) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val sheetBackdrop = backdrop
    BlurBottomSheet(
        show = show,
        onDismissRequest = onDismiss,
        dimBackground = false,
        liquidGlassBackdrop = overlayDialogBackdrop(sheetBackdrop),
        title = "预警时间",
        startAction = {
            IconButton(
                onClick = onDismiss,
                backdrop = sheetBackdrop,
                icon = NexioIcons.Close,
                contentDescription = "关闭",
                modifier = Modifier.padding(start = 16.dp)
            )
        },
        endAction = {
            SlotTextButton(
                text = "确定",
                onClick = onConfirm,
                backdrop = sheetBackdrop,
                modifier = Modifier.padding(end = 16.dp)
            )
        }
    ) {
        NoMelt {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 66.dp)
                    .padding(horizontal = 16.dp)
                    .navigationBarsPadding()
            ) {
                NexioText(
                    "只有样本不足时才会用到这里的时间。",
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NumberPicker(
                        value = hour,
                        onValueChange = onHour,
                        range = 0..23,
                        label = { "%02d".format(it) },
                        modifier = Modifier.weight(1f)
                    )
                    NexioText(
                        ":",
                        style = NexioTheme.textStyles.title1,
                        color = NexioTheme.colorScheme.onBackground
                    )
                    NumberPicker(
                        value = minute,
                        onValueChange = onMinute,
                        range = 0..59,
                        label = { "%02d".format(it) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

private fun openNotificationSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }
}

private fun openExactAlarmSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(
                AndroidSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure { openNotificationSettings(context) }
}

private fun openBatterySettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(AndroidSettings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
