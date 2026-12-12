package com.sunff.nosemorehealth.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sunff.nosemorehealth.BuildConfig
import com.sunff.nosemorehealth.alarm.ReminderCenter
import com.sunff.nosemorehealth.data.Exporter
import com.sunff.nosemorehealth.data.Graph
import com.sunff.nosemorehealth.data.QuotePack
import com.sunff.nosemorehealth.domain.Confidence
import com.sunff.nosemorehealth.domain.Quotes
import com.sunff.nosemorehealth.domain.ReminderPlanner
import com.sunff.nosemorehealth.domain.RiskWindow
import com.sunff.nosemorehealth.ui.AppViewModel
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 页面横向内边距。卡片外边距与它对齐，段标题再多缩进 4dp。 */
private val PagePadding = 16.dp

/**
 * 段标题的内边距。`SmallTitle` 默认左右各 28dp，配 16dp 的页面边距会缩进到 44dp，
 * 比卡片正文还靠右。这里收到 2dp：光学上正好压在卡片左边缘上。
 */
private val SectionTitle = PaddingValues(start = 2.dp, end = 2.dp, top = 18.dp, bottom = 6.dp)

/** 卡片里单独成段的说明文字，左边缘与 `BasicComponent` 的标题对齐。 */
private val NoteMargin = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)

/** 时间面板内容统一用 16dp 横向内边距。 */
private val SheetInside = DpSize(16.dp, 0.dp)

@Composable
fun SettingsScreen(
    onReplayIntro: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    backdrop: Backdrop? = null,
    scrollState: ScrollState = rememberScrollState(),
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 0.dp,
    // 滚动内容的最小高度。由 `RootScreen` 传视口高度 + 1dp 进来。
    //
    // 为什么需要：`verticalScroll` 的滚动余量是「内容高 − 视口高」。内容不足一屏时
    // 余量是 0，拖动整段被丢弃 —— 页面看着是死的（不滚、也不回弹），
    // 和内容较长的设置页完全是两种手感。补 1dp 余量之后拖动会被交给 overscroll，
    // 短页面也能像长页面那样有拉伸回弹。
    minContentHeight: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val vm: AppViewModel = viewModel()
    val settings by vm.settings.collectAsState()
    val guard by vm.guard.collectAsState()
    val profile by vm.profile.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // 导出：先在后台拼好 JSON，再交给系统文件选择器落地。
    // 这样即使选目录时卡住，也不会持有一个打开的输出流。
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

    // 从系统设置页返回时刷新权限状态，否则「未授权」会一直挂在屏幕上。
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick += 1 }

    val notificationsOn = remember(tick) { ReminderCenter.notificationsAllowed(context) }
    val exactAlarmOn = remember(tick) { ReminderCenter.canScheduleExact(context) }
    val batteryFree = remember(tick) {
        context.getSystemService(PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(context.packageName) == true
    }

    // -1 = 面板没开，0 / 1 = 正在改哪一个时间点。
    var editingIndex by remember { mutableIntStateOf(-1) }
    var editHour by remember { mutableIntStateOf(0) }
    var editMinute by remember { mutableIntStateOf(0) }
    // 轮盘的值只在「打开那一刻」灌一次，不跟着 settings 走 ——
    // 否则拨到 07:30 还没按确定时，别处一刷新它就被拉回旧值。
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .heightIn(min = minContentHeight)
            .padding(horizontal = PagePadding)
    ) {
        // 顶栏那份留白进滚动内侧：往下滚时「预警」这张卡会从玻璃顶栏底下穿过去。
        // 大标题下面留一口气：0 的话展开态「设置」两个字几乎是贴着「预警」的。
        Spacer(Modifier.height(topPadding + 10.dp))

        // ---------- 预警 ----------
        SmallTitle("预警", insideMargin = SectionTitle)

        GlassCard(Modifier.fillMaxWidth()) {
            BasicComponent(
                title = "高危时段提醒",
                summary = "在你统计出来的时段前 30 分钟推一条",
                endActions = {
                    Switch(
                        checked = settings.alertsEnabled,
                        onCheckedChange = { on -> vm.update { it.copy(alertsEnabled = on) } }
                    )
                }
            )

            if (settings.alertsEnabled) {
                RowDivider()

                // 两个选项用下拉，不用分段按钮：分段按钮在这里放不下「数据统计」四个字，
                // 还会在卡片里多出一条和卡片边框打架的描边。
                GlassDropdownPreference(
                    onSelectedIndexChange = { index ->
                        vm.update { it.copy(alertsFromData = index == 0) }
                    },
                    items = listOf("数据统计", "手动指定"),
                    selectedIndex = if (settings.alertsFromData) 0 else 1,
                    title = "时段来源",
                    backdrop = backdrop
                )

                val usingData = settings.alertsFromData && profile.confidence != Confidence.LOW
                Text(
                    text = if (usingData) {
                        "按样本算出的时段：${profile.windows.size} 个 · 置信度 ${profile.confidence.label}"
                    } else {
                        "样本不足，暂时用下面两个时间点兜底 · 置信度 低"
                    },
                    style = MiuixTheme.textStyles.footnote2,
                    lineHeight = 19.sp,
                    color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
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

                NoteText(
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

        // ---------- 数据 ----------
        SmallTitle("数据", insideMargin = SectionTitle)

        GlassCard(Modifier.fillMaxWidth()) {
            BasicComponent(title = "切日时间", summary = "凌晨 04:00 之前算前一天，熬夜不切两天")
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
            BasicComponent(
                title = "记录可改性",
                summary = "正文与标签只可追加；发生时间可改（最近 3 天），每次改动都写进链"
            )
            BasicComponent(title = "存放位置", summary = "只在本机数据库，不上传、不备份")

            RowDivider()

            NoteText(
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
                    // 这一屏唯一「现在就做」的动作，用实心主按钮。
                    // （次要色不能用：它和卡片底色同值，按钮会看不见，见 ActionRow 的注释。）
                    colors = ButtonDefaults.buttonColorsPrimary()
                ) {
                    Text("导出快照（JSON）", style = MiuixTheme.textStyles.button)
                }
            }

            if (exportMsg != null) {
                Text(
                    exportMsg!!,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
                )
            }

            NoteText(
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

            NoteText("换机时更快的路子：新机上先别走完首次说明，那一页底部就有同一个入口。")
        }

        // ---------- 文案包 ----------
        SmallTitle("文案包", insideMargin = SectionTitle)

        GlassCard(Modifier.fillMaxWidth()) {
            BasicComponent(
                title = "允许联网下载文案",
                summary = "只下载文本，不上传任何东西",
                endActions = {
                    Switch(
                        checked = settings.remoteQuotesEnabled,
                        onCheckedChange = { on -> vm.update { it.copy(remoteQuotesEnabled = on) } }
                    )
                }
            )

            if (settings.remoteQuotesEnabled) {
                RowDivider()

                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    GlassTextField(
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
                        colors = ButtonDefaults.buttonColorsPrimary()
                    ) {
                        Text(
                            if (packBusy) "更新中…" else "立即更新",
                            style = MiuixTheme.textStyles.button
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        packMessage ?: lastUpdateText(settings.lastPackUpdate),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceContainerVariant
                    )
                }

                NoteText(
                    "更新失败不影响使用：内置 ${Quotes.all.size} 条一直可用。请求里不带设备信息，也不带任何标识。"
                )
            }
        }

        // ---------- 外观 ----------
        SmallTitle("外观", insideMargin = SectionTitle)

        GlassCard(Modifier.fillMaxWidth()) {
            BasicComponent(
                title = "不发光",
                summary = if (settings.pureBlack) {
                    "页面底压到纯黑，OLED 像素不点亮"
                } else {
                    "近黑深灰，卡片和页面底分得更清"
                },
                endActions = {
                    Switch(
                        checked = settings.pureBlack,
                        onCheckedChange = { on -> vm.update { it.copy(pureBlack = on) } }
                    )
                }
            )
        }

        // ---------- 关于 ----------
        SmallTitle("关于", insideMargin = SectionTitle)

        GlassCard(Modifier.fillMaxWidth()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp)
            ) {
                Text(
                    "两套数字",
                    style = MiuixTheme.textStyles.title4,
                    color = MiuixTheme.colorScheme.onSurfaceContainer
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "「当前周期」会归零，紧张感留着；「最长纪录」和「近 30 天次数」永不归零，真实进度留着。\n" +
                        "一次失误抹掉四十天，才是让人卸载这个 app 的真正原因。",
                    style = MiuixTheme.textStyles.footnote2,
                    lineHeight = 19.sp,
                    color = MiuixTheme.colorScheme.onSurfaceContainerVariant
                )
            }

            RowDivider()

            BasicComponent(
                title = "版本",
                endActions = {
                    Text(
                        BuildConfig.VERSION_NAME,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceContainerVariant
                    )
                }
            )
            // 查、下、装都在这一行里；不点它就不会联网。
            UpdateRow(backdrop = backdrop)
            BasicComponent(title = "账号", summary = "没有账号，也没有服务器")

            RowDivider()

            BasicComponent(
                title = "重看一遍首次说明",
                onClick = onReplayIntro,
                endActions = {
                    Icon(
                        imageVector = MiuixIcons.Symbol.ChevronForward.toImageVector(),
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )
        }

        Spacer(Modifier.height(8.dp))
        // 屏内的 navigationBarsPadding 撤了：底栏那一段（胶囊 + 手势条）已经由
        // RootScreen 算进 bottomPadding，两个叠加会多出一整条空白。
        Spacer(Modifier.height(bottomPadding + 16.dp))
    }

    // 时间面板常驻 + show 开关：收起动画要它一直在场才播得出来（P7 的教训）。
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

private fun lastUpdateText(at: Long): String =
    if (at <= 0L) "还没有更新过" else "上次更新：${ReminderPlanner.dateOf(at).let { "${it.monthValue} 月 ${it.dayOfMonth} 日" }}"

/**
 * 卡片里的「可点但不抢戏」按钮配色。
 *
 * `ButtonDefaults.buttonColors()` 的默认容器是 `secondaryVariant`，而 `GlassCard` 的填充
 * 恰好落在同一个值上（实测都是 `(40,40,44)`）—— 按钮在卡片里会退化成一行纯文字，
 * 看不出可以点。抬一档到 `surfaceContainerHigh`，保住「次要动作」的位置又不至于消失。
 */
/**
 * 卡片里的「打开一个流程」行：标题 + 右箭头，和「重看一遍首次说明」同一形态。
 *
 * 这里本来放的是一个次要按钮，但实测 `ButtonDefaults.buttonColors()` 的默认容器
 * `secondaryVariant` 和 `GlassCard` 的填充**完全同值**（都是 `(40,40,44)`），
 * 按钮在卡片里退化成一行纯文字；换成 `surfaceContainerHigh` 也只差 1 个灰阶。
 * miuix 的深色里这几档容器色本来就挤在一起，靠填充区分不出层级 —— 于是改用箭头行。
 */
@Composable
internal fun ActionRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    BasicComponent(
        modifier = modifier,
        title = title,
        onClick = onClick,
        enabled = enabled,
        endActions = {
            Icon(
                imageVector = MiuixIcons.Symbol.ChevronForward.toImageVector(),
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                modifier = Modifier.size(16.dp)
            )
        }
    )
}

/** 卡片里两行之间的分隔线，左右留出与行内容一致的 16dp。 */
@Composable
private fun RowDivider() {
    HorizontalDivider(
        color = MiuixTheme.colorScheme.dividerLine,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

/** 卡片里单独成段的说明文字。左边缘跟 BasicComponent 的标题对齐。 */
@Composable
private fun NoteText(text: String) {
    Text(
        text,
        style = MiuixTheme.textStyles.footnote2,
        lineHeight = 19.sp,
        color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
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
        Text(
            "${window.weekdayLabel} ${window.hourLabel}",
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceContainer
        )
        Spacer(Modifier.weight(1f))
        Text(
            "预警 ${"%02d:%02d".format(lead / 60, lead % 60)}",
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.primary
        )
    }
}

/**
 * 时间行。可点的 `BasicComponent`，右侧直接写时间、不再套一层按钮 ——
 * 这一行的全部含义就是「当前值 + 可改」，箭头是多余的。
 */
@Composable
private fun TimeRow(label: String, minuteOfDay: Int, onClick: () -> Unit) {
    BasicComponent(
        title = label,
        onClick = onClick,
        endActions = {
            Text(
                ReminderPlanner.format(minuteOfDay),
                style = MiuixTheme.textStyles.title4,
                color = MiuixTheme.colorScheme.primary
            )
        }
    )
}

/**
 * 权限行。已授权时不再显示提示语 —— 那行字本来就是在解释「没授权会怎样」，
 * 拿到了还留着它，等于每一行都在提醒你曾经缺过什么。
 */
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
                Text(
                    grantedLabel,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.primary
                )
            } else {
                TextButton(
                    text = "去开启",
                    onClick = onAction,
                    textStyle = MiuixTheme.textStyles.footnote1,
                    // 透明底：默认填 secondaryVariant，在卡片上会多出一个灰药丸（P8 的教训）。
                    colors = ButtonDefaults.textButtonColors(
                        color = Color.Transparent,
                        disabledColor = Color.Transparent,
                        textColor = MiuixTheme.colorScheme.primary
                    )
                )
            }
        }
    )
}

/**
 * 预警时间面板。
 *
 * 没有沿用 M3 的 `TimePicker`：那个是表盘式，跟这一屏的轮盘式设置项是两种语言，
 * 而且表盘在深色小面板里几乎看不见刻度。miuix 没有现成的 TimePicker，
 * 就用两列 `NumberPicker` 拼一个 —— 时与分各自滚，中间一个冒号。
 */
@Composable
private fun TimeSheet(
    show: Boolean,
    hour: Int,
    minute: Int,
    backdrop: Backdrop?,
    onHour: (Int) -> Unit,
    onMinute: (Int) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    GlassBottomSheet(
        show = show,
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        title = "预警时间",
        insideMargin = SheetInside,
        endAction = {
            GlassIconButton(onClick = onDismiss) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Close1.toImageVector(),
                    contentDescription = "关闭",
                    tint = MiuixTheme.colorScheme.onBackground
                )
            }
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = padding.calculateTopPadding())
        ) {
            Text(
                "只有样本不足时才会用到这里的时间。",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onBackgroundVariant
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
                Text(
                    ":",
                    style = MiuixTheme.textStyles.title1,
                    color = MiuixTheme.colorScheme.onBackground
                )
                NumberPicker(
                    value = minute,
                    onValueChange = onMinute,
                    range = 0..59,
                    label = { "%02d".format(it) },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(16.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors()
                ) {
                    Text("取消", style = MiuixTheme.textStyles.button)
                }
                Button(
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary()
                ) {
                    Text("确定", style = MiuixTheme.textStyles.button)
                }
            }

            Spacer(Modifier.height(24.dp))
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
