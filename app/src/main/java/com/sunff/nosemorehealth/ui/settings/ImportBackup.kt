package com.sunff.nosemorehealth.ui.settings

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.sunff.nosemorehealth.data.Graph
import com.sunff.nosemorehealth.data.ImportReport
import com.sunff.nosemorehealth.data.Importer
import com.sunff.nosemorehealth.data.Snapshot
import com.sunff.nosemorehealth.ui.theme.NoMelt
import com.sunff.nosemorehealth.ui.theme.requirePageBackdrop
import com.sunff.nosemorehealth.ui.theme.PrimaryActionHeight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream

/**
 * 「从备份恢复」整套流程：选文件 → 校验 → 说清楚会发生什么 → 才写库。
 *
 * 做成一个自包含的按钮，是因为它要在两个地方出现：设置页（已有数据）和
 * 首次说明页（刚换机、库是空的）。**换机这件事恰恰只能从引导页发起** ——
 * 那是 app 唯一还没逼你开新档案的时刻；一旦走完引导，库就不再是空的了，
 * 「恢复成当前档案」这条路也就永远关上了。
 *
 * `backdrop` 只影响三个对话框磨的是谁；留空时取当前页面的整页采样层。
 */
@Composable
fun ImportBackupButton(
    modifier: Modifier = Modifier,
    label: String = "从备份恢复（JSON）",
    subtle: Boolean = false,
    backdrop: GlassBackdrop? = null,
    onImported: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dialogBackdrop = overlayDialogBackdrop(backdrop ?: requirePageBackdrop())

    // 三个弹窗的 show 与数据分开存：手册 §14.12 要求先置 show = false 播完退场，
    // 再在 onDismissFinished 里清数据，直接把数据置 null 会截断关闭动画。
    var pending by remember { mutableStateOf<Pending?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }
    var report by remember { mutableStateOf<ImportReport?>(null) }
    var confirmOpen by remember { mutableStateOf(false) }
    var failureOpen by remember { mutableStateOf(false) }
    var reportOpen by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val read = withContext(Dispatchers.IO) {
                runCatching { readSnapshot(context, uri) }
            }
            busy = false
            read.onFailure {
                failure = "读不了这个文件：${it.message ?: "未知原因"}"
                failureOpen = true
                return@launch
            }
            when (val parsed = Importer.parse(read.getOrThrow())) {
                is Importer.Result.Ok -> {
                    val hasData = withContext(Dispatchers.IO) {
                        runCatching { Graph.repo(context).hasAnyData() }.getOrDefault(true)
                    }
                    pending = Pending(parsed.snapshot, hasData)
                    confirmOpen = true
                }

                is Importer.Result.Failed -> {
                    failure = parsed.reason
                    failureOpen = true
                }
            }
        }
    }

    val open = {
        // 有的机型把 .json 识别成 octet-stream，只给 application/json 会看不到文件。
        picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
    }

    if (subtle) {
        FlatTextButton(
            text = label,
            onClick = { open() },
            modifier = modifier.fillMaxWidth(),
            textStyle = NexioTheme.textStyles.footnote1,
            textColor = NexioTheme.colorScheme.onSurfaceVariant
        )
    } else {
        // 默认形态是「箭头行」而不是按钮：这个动作在设置页的卡片里，
        // 而卡片内任何次要色填充都和卡片底色同值（详见 ActionRow 的注释）。
        ActionRow(
            title = if (busy) "读取中…" else label,
            modifier = modifier,
            enabled = !busy,
            onClick = { open() }
        )
    }

    val plan = pending
    OverlayDialog(
        show = confirmOpen,
        onDismissRequest = { confirmOpen = false },
        onDismissFinished = { pending = null },
        liquidGlassBackdrop = dialogBackdrop,
        renderInRootScaffold = true,
        title = if (plan?.hasLocalData == true) "作为只读历史导入" else "恢复这份备份",
        summary = plan?.snapshot?.countLabel
    ) {
        NoMelt {
        if (plan != null) {
            ConfirmBody(
                plan = plan,
                onDismiss = { confirmOpen = false },
                onConfirm = {
                    confirmOpen = false
                    busy = true
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching { Graph.repo(context).importSnapshot(plan.snapshot) }
                        }
                        busy = false
                        // 先让人把「导入完成」看完再走：从引导页恢复时，
                        // 一旦触发 reload，这个按钮所在的整页就会被替换掉，弹窗也跟着没了。
                        result.onSuccess {
                            report = it
                            reportOpen = true
                        }.onFailure {
                            failure = "没有导入：${it.message ?: "未知原因"}"
                            failureOpen = true
                        }
                    }
                }
            )
        }
        }
    }

    OverlayDialog(
        show = reportOpen,
        onDismissRequest = { reportOpen = false },
        onDismissFinished = {
            val done = report != null
            report = null
            // 退场播完才 reload：从引导页恢复时不会把弹窗动画截掉。
            if (done) onImported()
        },
        liquidGlassBackdrop = dialogBackdrop,
        renderInRootScaffold = true,
        title = "导入完成",
        summary = report?.let {
            "档案 ${it.profiles} 段 · 破戒 ${it.relapses} 条 · " +
                "欲望 ${it.urges} 条 · 日志 ${it.journals} 篇"
        }
    ) {
        NoMelt {
        val r = report
        if (r != null) {
            Column(Modifier.fillMaxWidth()) {
                DialogNote(
                    if (r.isRestore) {
                        "已经是当前档案，天数接着算。首页往下滑能看到原来的热力图。"
                    } else {
                        "作为只读历史导入完成" +
                            if (r.sealedProfiles > 0) {
                                "；其中 ${r.sealedProfiles} 段原本还在进行，已按导出时间封存。" +
                                    "想继续戒，从「开始新的」另开一段。"
                            } else {
                                "。现有档案没有动。"
                            }
                    }
                )
                Spacer(Modifier.height(8.dp))
                NexioText(
                    "记录链：完整（链头 ${r.head.take(8)}…）",
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.primary
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { reportOpen = false },
                    modifier = Modifier.fillMaxWidth().height(PrimaryActionHeight),
                    colors = ButtonDefaults.buttonColorsPrimary()
                ) {
                    NexioText("好", style = NexioTheme.textStyles.button)
                }
            }
        }
        }
    }

    OverlayDialog(
        show = failureOpen,
        onDismissRequest = { failureOpen = false },
        onDismissFinished = { failure = null },
        liquidGlassBackdrop = dialogBackdrop,
        renderInRootScaffold = true,
        title = "这个备份没有导入",
        summary = failure
    ) {
        NoMelt {
        Column(Modifier.fillMaxWidth()) {
            DialogNote(
                "库没有任何变化。链校验不通过通常意味着文件被改过、被截断，" +
                    "或者不是这个 app 导出的。"
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { failureOpen = false },
                modifier = Modifier.fillMaxWidth().height(PrimaryActionHeight),
                colors = ButtonDefaults.buttonColors()
            ) {
                NexioText("知道了", style = NexioTheme.textStyles.button)
            }
        }
        }
    }
}

private data class Pending(val snapshot: Snapshot, val hasLocalData: Boolean)

@Composable
private fun ConfirmBody(plan: Pending, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val s = plan.snapshot
    Column(Modifier.fillMaxWidth()) {
        NexioText(
            "记录链 ${s.chain.size} 条，校验通过（链头 ${s.head.take(8)}…）",
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.primary
        )
        Spacer(Modifier.height(10.dp))
        DialogNote(
            if (plan.hasLocalData) {
                "本机已经有数据，所以这一段会以「只读历史」的身份进来：\n" +
                    "· 现有档案和记录一条都不会动\n" +
                    "· 导入的那一段按导出时间封存，不能继续累加\n" +
                    "· 想接着戒，另外开一段新的"
            } else {
                "本机是空的，所以会恢复成当前档案：\n" +
                    "· 天数接着原来算，记录原样搬回来\n" +
                    "· 预警时间等设置一起恢复\n" +
                    "· 这一段会标上「导入」，链头留在档案详情里"
            }
        )
        Spacer(Modifier.height(10.dp))
        DialogNote("文件是完整明文，导入后它就变成了这台设备上的数据 —— 原来那份记得删掉。")
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onDismiss,
                modifier = Modifier.weight(1f).height(PrimaryActionHeight),
                colors = ButtonDefaults.buttonColors()
            ) {
                NexioText("取消", style = NexioTheme.textStyles.button)
            }
            Button(
                onClick = onConfirm,
                modifier = Modifier.weight(1f).height(PrimaryActionHeight),
                colors = ButtonDefaults.buttonColorsPrimary()
            ) {
                NexioText("导入", style = NexioTheme.textStyles.button)
            }
        }
    }
}

/** 对话框里的说明文字，字号与行高统一走 footnote2。 */
@Composable
private fun DialogNote(text: String) {
    NexioText(
        text,
        style = NexioTheme.textStyles.footnote1,
        color = NexioTheme.colorScheme.onSurfaceVariant
    )
}

/**
 * 读文件。上限卡在 [Importer.MAX_BYTES]：读之前先看大小，读的时候再卡一道，
 * 免得某个 uri 报的 size 是 -1（流式来源常见）时把内存吃满。
 */
private fun readSnapshot(context: Context, uri: Uri): String {
    val stream: InputStream = context.contentResolver.openInputStream(uri)
        ?: error("拿不到读取通道")
    stream.use { input ->
        val buffer = ByteArray(64 * 1024)
        val out = java.io.ByteArrayOutputStream()
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            out.write(buffer, 0, read)
            if (out.size() > Importer.MAX_BYTES) error("文件超过 ${Importer.MAX_BYTES / 1024 / 1024} MB，不像是一份快照")
        }
        return out.toByteArray().toString(Charsets.UTF_8)
    }
}
