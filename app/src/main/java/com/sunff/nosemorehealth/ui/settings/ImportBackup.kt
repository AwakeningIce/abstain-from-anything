package com.sunff.nosemorehealth.ui.settings

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sunff.nosemorehealth.data.Graph
import com.sunff.nosemorehealth.data.ImportReport
import com.sunff.nosemorehealth.data.Importer
import com.sunff.nosemorehealth.data.Snapshot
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
 */
@Composable
fun ImportBackupButton(
    modifier: Modifier = Modifier,
    label: String = "从备份恢复（JSON）",
    subtle: Boolean = false,
    onImported: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pending by remember { mutableStateOf<Pending?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }
    var report by remember { mutableStateOf<ImportReport?>(null) }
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
                return@launch
            }
            when (val parsed = Importer.parse(read.getOrThrow())) {
                is Importer.Result.Ok -> {
                    val hasData = withContext(Dispatchers.IO) {
                        runCatching { Graph.repo(context).hasAnyData() }.getOrDefault(true)
                    }
                    pending = Pending(parsed.snapshot, hasData)
                }

                is Importer.Result.Failed -> failure = parsed.reason
            }
        }
    }

    val open = {
        failure = null
        report = null
        // 有的机型把 .json 识别成 octet-stream，只给 application/json 会看不到文件。
        picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
    }

    if (subtle) {
        TextButton(onClick = { open() }, modifier = modifier.fillMaxWidth()) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
    } else {
        OutlinedButton(
            onClick = { open() },
            enabled = !busy,
            modifier = modifier,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.primary
            )
        ) {
            Text(if (busy) "读取中…" else label, fontSize = 13.sp)
        }
    }

    pending?.let { plan ->
        ConfirmDialog(
            plan = plan,
            onDismiss = { pending = null },
            onConfirm = {
                pending = null
                busy = true
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching { Graph.repo(context).importSnapshot(plan.snapshot) }
                    }
                    busy = false
                    // 先让人把「导入完成」看完再走：从引导页恢复时，
                    // 一旦触发 reload，这个按钮所在的整页就会被替换掉，弹窗也跟着没了。
                    result.onSuccess { report = it }.onFailure {
                        failure = "没有导入：${it.message ?: "未知原因"}"
                    }
                }
            }
        )
    }

    report?.let { r ->
        ResultDialog(
            report = r,
            onDismiss = {
                report = null
                onImported()
            }
        )
    }

    failure?.let { reason ->
        AlertDialog(
            onDismissRequest = { failure = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("这个备份没有导入", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column {
                    Text(reason, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "库没有任何变化。链校验不通过通常意味着文件被改过、被截断，或者不是这个 app 导出的。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { failure = null }) { Text("知道了") }
            }
        )
    }
}

private data class Pending(val snapshot: Snapshot, val hasLocalData: Boolean)

@Composable
private fun ConfirmDialog(plan: Pending, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val s = plan.snapshot
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                if (plan.hasLocalData) "作为只读历史导入" else "恢复这份备份",
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column {
                Text(s.countLabel, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "记录链 ${s.chain.size} 条，校验通过（链头 ${s.head.take(8)}…）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(12.dp))
                Text(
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
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "文件是完整明文，导入后它就变成了这台设备上的数据 —— 原来那份记得删掉。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("导入") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

@Composable
private fun ResultDialog(report: ImportReport, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("导入完成", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column {
                Text(
                    "档案 ${report.profiles} 段 · 破戒 ${report.relapses} 条 · " +
                        "欲望 ${report.urges} 条 · 日志 ${report.journals} 篇",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    if (report.isRestore) {
                        "已经是当前档案，天数接着算。首页往下滑能看到原来的热力图。"
                    } else {
                        "作为只读历史导入完成" +
                            if (report.sealedProfiles > 0) {
                                "；其中 ${report.sealedProfiles} 段原本还在进行，已按导出时间封存。" +
                                    "想继续戒，从「开始新的」另开一段。"
                            } else {
                                "。现有档案没有动。"
                            }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "记录链：完整（链头 ${report.head.take(8)}…）",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) { Text("好") }
        }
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
