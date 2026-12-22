package com.sunff.nosemorehealth.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.haooz.nexioui.divider.HorizontalDivider
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.dropdown.OptionDropdownMenu
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.numberpicker.NumberPicker
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switch.Switch
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.softglass.backdrop.GlassBackdrop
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

/** 页面横向内边距。卡片外边距与它对齐，段标题再多缩进 4dp。 */
private val PagePadding = 16.dp

/**
 * 段标题的内边距。`SmallTitle` 默认左右各 28dp，配 16dp 的页面边距会缩进到 44dp，
 * 比卡片正文还靠右。这里收到 2dp：光学上正好压在卡片左边缘上。
 */
private val SectionTitle = PaddingValues(start = 2.dp, end = 2.dp, top = 18.dp, bottom = 6.dp)

/** 卡片里单独成段的说明文字，左边缘与 `BasicComponent` 的标题对齐。 */
private val NoteMargin = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)

@Composable
fun SettingsScreen(
    onReplayIntro: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    backdrop: GlassBackdrop? = null,
    scrollState: ScrollState = rememberScrollState(),
    scrollBehavior: SharedScrollBehavior? = null,
    modifier: Modifier = Modifier
) {
    val vm: AppViewModel = viewModel()
    val settings by vm.settings.collectAsState()
    val guard by vm.guard.collectAsState()
    val profile by vm.profile.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dialogBackdrop = overlayDialogBackdrop(backdrop ?: com.sunff.nosemorehealth.ui.theme.requirePageBackdrop())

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
            .scrollEdge(scrollState, scrollBehavior)
            .padding(horizontal = PagePadding)
    ) {
        // 大标题下面留一口气：0 的话展开态「设置」两个字几乎是贴着「预警」的。
        Spacer(Modifier.height(10.dp))

        // ---------- 预警 ----------
        SmallTitle("预警", insideMargin = SectionTitle)

        Card(Modifier.fillMaxWidth()) {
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
                    style = NexioTheme.textStyles.footnote2,
                    lineHeight = 19.sp,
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

        // ---------- 数据 ----------
        SmallTitle("数据", insideMargin = SectionTitle)

        Card(Modifier.fillMaxWidth()) {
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
                    // 这一屏唯一「现在就做」的动作，用实心主按钮。
                    // （次要色不能用：它和卡片底色同值，按钮会看不见，见 ActionRow 的注释。）
                    colors = ButtonDefaults.buttonColorsPrimary()
                ) {
                    NexioText("导出快照（JSON）", style = NexioTheme.textStyles.button)
                }
            }

            if (exportMsg != null) {
                NexioText(
                    exportMsg!!,
                    style = NexioTheme.textStyles.footnote2,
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

        // ---------- 文案包 ----------
        SmallTitle("文案包", insideMargin = SectionTitle)

        Card(Modifier.fillMaxWidth()) {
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
                        style = NexioTheme.textStyles.footnote2,
                        color = NexioTheme.colorScheme.onSurfaceVariant
                    )
                }

                NoteNexioText(
                    "更新失败不影响使用：内置 ${Quotes.all.size} 条一直可用。请求里不带设备信息，也不带任何标识。"
                )
            }
        }

        // ---------- 外观 ----------
        SmallTitle("外观", insideMargin = SectionTitle)

        Card(Modifier.fillMaxWidth()) {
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

        Card(Modifier.fillMaxWidth()) {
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
                    style = NexioTheme.textStyles.footnote2,
                    lineHeight = 19.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariant
                )
            }

            RowDivider()

            BasicComponent(
                title = "版本",
                endActions = {
                    NexioText(
                        BuildConfig.VERSION_NAME,
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariant
                    )
                }
            )
            // 查、下、装都在这一行里；不点它就不会联网。
            UpdateRow(backdrop = backdrop)
            BasicComponent(title = "账号", summary = "没有账号，也没有服务器")

            RowDivider()

            ArrowPreference(
                title = "重看一遍首次说明",
                onClick = onReplayIntro
            )
        }

        Spacer(Modifier.height(8.dp))
        Spacer(Modifier.height(16.dp))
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

private fun lastUpdateNexioText(at: Long): String =
    if (at <= 0L) "还没有更新过" else "上次更新：${ReminderPlanner.dateOf(at).let { "${it.monthValue} 月 ${it.dayOfMonth} 日" }}"

/**
 * 卡片里的「打开一个流程」行：标题 + 右箭头，和「重看一遍首次说明」同一形态。
 *
 * 这里本来放的是一个次要按钮，但实测 `ButtonDefaults.buttonColors()` 的默认容器
 * `secondaryVariant` 和 `GlassCard` 的填充**完全同值**（都是 `(40,40,44)`），
 * 按钮在卡片里退化成一行纯文字；换成 `surfaceContainerHigh` 也只差 1 个灰阶。
 * NexioTheme 的深色里这几档容器色本来就挤在一起，靠填充区分不出层级 —— 于是改用箭头行。
 */
@Composable
internal fun ActionRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    ArrowPreference(
        modifier = modifier,
        title = title,
        onClick = onClick,
        enabled = enabled
    )
}

/** 卡片里两行之间的分隔线，左右留出与行内容一致的 16dp。 */
@Composable
private fun RowDivider() {
    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
}

/** 卡片里单独成段的说明文字。左边缘跟 BasicComponent 的标题对齐。 */
@Composable
private fun NoteNexioText(text: String) {
    NexioText(
        text,
        style = NexioTheme.textStyles.footnote2,
        lineHeight = 19.sp,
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
            style = NexioTheme.textStyles.footnote2,
            color = NexioTheme.colorScheme.primary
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
            NexioText(
                ReminderPlanner.format(minuteOfDay),
                style = NexioTheme.textStyles.title4,
                color = NexioTheme.colorScheme.primary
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

/**
 * 预警时间面板。
 *
 * 没有沿用 M3 的 `TimePicker`：那个是表盘式，跟这一屏的轮盘式设置项是两种语言，
 * 而且表盘在深色小面板里几乎看不见刻度。NexioUI 没有现成的 TimePicker，
 * 就用两列 `NumberPicker` 拼一个 —— 时与分各自滚，中间一个冒号。
 */
@Composable
private fun TimeSheet(
    show: Boolean,
    hour: Int,
    minute: Int,
    backdrop: GlassBackdrop?,
    onHour: (Int) -> Unit,
    onMinute: (Int) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val sheetBackdrop = backdrop ?: com.sunff.nosemorehealth.ui.theme.requirePageBackdrop()
    BlurBottomSheet(
        show = show,
        onDismissRequest = onDismiss,
        dimBackground = false,
        liquidGlassBackdrop = overlayDialogBackdrop(sheetBackdrop),
        title = "预警时间",
        endAction = {
            IconButton(
                onClick = onDismiss,
                backdrop = sheetBackdrop,
                icon = NexioIcons.Close,
                contentDescription = "关闭"
            )
        }
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            NexioText(
                "只有样本不足时才会用到这里的时间。",
                style = NexioTheme.textStyles.footnote2,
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

            Spacer(Modifier.height(16.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors()
                ) {
                    NexioText("取消", style = NexioTheme.textStyles.button)
                }
                Button(
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary()
                ) {
                    NexioText("确定", style = NexioTheme.textStyles.button)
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
