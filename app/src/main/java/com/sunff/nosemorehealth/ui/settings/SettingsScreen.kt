package com.sunff.nosemorehealth.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
@Composable
fun SettingsScreen(
    onReplayIntro: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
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

    // 从系统设置页返回时刷新权限状态，否则"未授权"会一直挂在屏幕上。
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick += 1 }

    val notificationsOn = remember(tick) { ReminderCenter.notificationsAllowed(context) }
    val exactAlarmOn = remember(tick) { ReminderCenter.canScheduleExact(context) }
    val batteryFree = remember(tick) {
        context.getSystemService(PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(context.packageName) == true
    }

    var editingIndex by remember { mutableStateOf(-1) }
    var urlDraft by remember(settings.quotesUrl) { mutableStateOf(settings.quotesUrl) }
    var packBusy by remember { mutableStateOf(false) }
    var packMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp)
    ) {
        Spacer(Modifier.height(8.dp))

        // ---------- 预警 ----------
        SectionCard("预警") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "高危时段提醒",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "在你统计出来的时段前 30 分钟推一条",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.alertsEnabled,
                    onCheckedChange = { on -> vm.update { it.copy(alertsEnabled = on) } }
                )
            }

            if (settings.alertsEnabled) {
                SectionDivider()

                Text(
                    "时段来源",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = settings.alertsFromData,
                        onClick = { vm.update { it.copy(alertsFromData = true) } },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) { Text("数据统计", fontSize = 13.sp) }
                    SegmentedButton(
                        selected = !settings.alertsFromData,
                        onClick = { vm.update { it.copy(alertsFromData = false) } },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) { Text("手动指定", fontSize = 13.sp) }
                }

                Spacer(Modifier.height(10.dp))

                val usingData = settings.alertsFromData && profile.confidence != Confidence.LOW
                Text(
                    text = if (usingData) {
                        "按样本算出的时段：${profile.windows.size} 个 · 置信度 ${profile.confidence.label}"
                    } else {
                        "样本不足，暂时用下面两个时间点兜底 · 置信度 低"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (usingData && profile.windows.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    profile.windows.forEach { window ->
                        WindowLine(window)
                    }
                }

                Spacer(Modifier.height(12.dp))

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

                Spacer(Modifier.height(12.dp))
                Text(
                    "这两个时间只在样本不足时使用。数据够了会自动切到统计时段，不会悄悄改掉你手填的值。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )

                SectionDivider()

                PermissionRow(
                    title = "通知权限",
                    granted = notificationsOn,
                    hint = if (notificationsOn) "已允许" else "没有通知权限，预警发不出来",
                    action = "去开启",
                    onAction = { onRequestNotificationPermission() }
                )
                PermissionRow(
                    title = "精确闹钟",
                    granted = exactAlarmOn,
                    hint = if (exactAlarmOn) "已允许" else "没有它，提醒会迟到几十分钟",
                    action = "去开启",
                    onAction = { openExactAlarmSettings(context) }
                )
                PermissionRow(
                    title = "电池优化",
                    granted = batteryFree,
                    hint = if (batteryFree) "已豁免" else "国产系统会限制后台，建议把本应用设为不限制",
                    action = "去设置",
                    onAction = { openBatterySettings(context) }
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // ---------- 数据 ----------
        SectionCard("数据") {
            InfoRow("切日时间", "凌晨 04:00 之前算前一天，熬夜不切两天")
            InfoRow(
                "记录链",
                if (!guard.ready) "检查中…" else if (guard.chainIntact) "完整" else "断裂：有记录被数据库层面改过"
            )
            InfoRow(
                "系统时间",
                if (!guard.ready) "检查中…" else if (guard.clockTampered) "检测到回拨" else "正常"
            )
            InfoRow("记录可改性", "只可追加，没有编辑与删除通道")
            InfoRow("存放位置", "只在本机数据库，不上传、不备份")

            SectionDivider()

            Text(
                "手机丢了、刷机、误卸载，数据就是一次性消失——这是「不进系统备份」的代价。所以要留一份在外面。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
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
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Text("导出快照（JSON）", fontSize = 13.sp)
            }
            if (exportMsg != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    exportMsg!!,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "导出的文件是完整明文：破戒记录、欲望事件、日记正文都在里面，没有任何加密。放在哪由你选，但也请记得用完删掉。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SectionDivider()

            Text(
                "从备份恢复",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "只收本应用导出的 JSON，写库之前会先逐条重算记录链；对不上就一条都不写。\n" +
                    "本机是空的就恢复成当前档案；已经有数据，就只作只读历史导入——现有记录不会被覆盖。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            ImportBackupButton(onImported = { vm.reloadAfterImport() })
            Spacer(Modifier.height(8.dp))
            Text(
                "换机时更快的路子：新机上先别走完首次说明，那一页底部就有同一个入口。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
        }

        Spacer(Modifier.height(14.dp))

        // ---------- 文案包 ----------
        SectionCard("文案包") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "允许联网下载文案",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "只下载文本，不上传任何东西",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.remoteQuotesEnabled,
                    onCheckedChange = { on -> vm.update { it.copy(remoteQuotesEnabled = on) } }
                )
            }

            if (settings.remoteQuotesEnabled) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = urlDraft,
                    onValueChange = { urlDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("JSON 地址", fontSize = 12.sp) },
                    placeholder = { Text("https://raw.githubusercontent.com/…/quotes.json", fontSize = 12.sp) },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    )
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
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
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text(if (packBusy) "更新中…" else "立即更新", fontSize = 13.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        packMessage ?: lastUpdateText(settings.lastPackUpdate),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "更新失败不影响使用：内置 ${Quotes.all.size} 条一直可用。请求里不带设备信息，也不带任何标识。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // ---------- 关于 ----------
        SectionCard("关于") {
            Text(
                "两套数字",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "「当前周期」会归零，紧张感留着；「最长纪录」和「近 30 天次数」永不归零，真实进度留着。\n" +
                    "一次失误抹掉四十天，才是让人卸载这个 app 的真正原因。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SectionDivider()

            InfoRow("版本", BuildConfig.VERSION_NAME)
            InfoRow("账号", "没有账号，也没有服务器")

            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onReplayIntro, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "重看一遍首次说明",
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 13.sp
                )
            }
        }

        Spacer(Modifier.height(28.dp))
        Spacer(Modifier.navigationBarsPadding())
    }

    if (editingIndex >= 0) {
        val initial = if (editingIndex == 0) settings.alertMinuteOne else settings.alertMinuteTwo
        TimeSheet(
            initialMinute = initial,
            onDismiss = { editingIndex = -1 },
            onConfirm = { minute ->
                vm.update {
                    if (editingIndex == 0) it.copy(alertMinuteOne = minute)
                    else it.copy(alertMinuteTwo = minute)
                }
                editingIndex = -1
            }
        )
    }
}

private fun lastUpdateText(at: Long): String =
    if (at <= 0L) "还没有更新过" else "上次更新：${ReminderPlanner.dateOf(at).let { "${it.monthValue} 月 ${it.dayOfMonth} 日" }}"

@Composable
private fun WindowLine(window: RiskWindow) {
    val lead = (window.startHour * 60 - 30 + 24 * 60) % (24 * 60)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "${window.weekdayLabel} ${window.hourLabel}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.weight(1f))
        Text(
            "预警 ${"%02d:%02d".format(lead / 60, lead % 60)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun TimeRow(label: String, minuteOfDay: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.weight(1f))
        Text(
            ReminderPlanner.format(minuteOfDay),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    hint: String,
    action: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                hint,
                style = MaterialTheme.typography.labelSmall,
                color = if (granted) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
        if (!granted) {
            TextButton(onClick = onAction) {
                Text(action, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
            }
        } else {
            Text(
                "✓",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(84.dp)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Start
        )
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 2.sp
            )
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SectionDivider() {
    Spacer(Modifier.height(14.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Spacer(Modifier.height(14.dp))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeSheet(initialMinute: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val state = rememberTimePickerState(
        initialHour = initialMinute / 60,
        initialMinute = initialMinute % 60,
        is24Hour = true
    )
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
        ) {
            Text(
                "预警时间",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "只有样本不足时才会用到这里的时间。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))

            TimePicker(state = state, modifier = Modifier.fillMaxWidth())

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("取消", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.padding(horizontal = 4.dp))
                Button(
                    onClick = { onConfirm(state.hour * 60 + state.minute) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("确定", fontWeight = FontWeight.Medium)
                }
            }
            Spacer(Modifier.height(16.dp))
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
