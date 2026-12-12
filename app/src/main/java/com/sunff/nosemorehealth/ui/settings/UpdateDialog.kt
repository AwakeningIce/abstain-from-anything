package com.sunff.nosemorehealth.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.sunff.nosemorehealth.data.UpdateCenter
import com.sunff.nosemorehealth.data.UpdateUi
import com.sunff.nosemorehealth.data.Updates
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File
import java.util.Locale

/**
 * 「检查更新」的弹窗。
 *
 * 状态还是从 [UpdateCenter] 来（进程级），这里只负责画 —— 所以关掉弹窗不会中止下载，
 * 再打开还是接着刚才那个进度条。所有控件都取自 miuix：外壳 `GlassDialog`，
 * 动作 `GlassDialogButton`，进度 `LinearProgressIndicator`。
 *
 * @param show 面板是否可见。收起只是不画，状态留着。
 */
@Composable
fun UpdateDialog(
    show: Boolean,
    backdrop: Backdrop?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val state by UpdateCenter.state.collectAsState()
    val percent by UpdateCenter.percent.collectAsState()

    // 装不了时的原因要说清楚，别让用户以为是 app 坏了。换状态时清掉。
    var notice by remember { mutableStateOf<String?>(null) }

    GlassDialog(
        show = show,
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        title = "检查更新"
    ) {
        Column(Modifier.fillMaxWidth()) {
            when (val s = state) {
                UpdateUi.Idle, UpdateUi.Checking -> CheckingBody()

                is UpdateUi.UpToDate -> {
                    Headline("已经是最新")
                    Spacer(Modifier.height(8.dp))
                    Note("远端最新是 v${s.version}，你手上是 ${Updates.currentVersion()}。")
                    Actions {
                        GlassDialogButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            role = GlassDialogButtonRole.Primary
                        ) {
                            Text("知道了", style = MiuixTheme.textStyles.button)
                        }
                    }
                }

                is UpdateUi.Beta -> {
                    Headline("这是测试包")
                    Spacer(Modifier.height(8.dp))
                    // 说清"为什么这里没有更新按钮"：测试包的版本号跟正式版排不出先后，
                    // 而且 beta 的 versionCode 比正式版高，硬装正式版会被系统判成降级。
                    Note(
                        "远端正式版是 v${s.latest}。测试包不参与更新，所以这里不提示升级。"
                    )
                    Actions {
                        GlassDialogButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            role = GlassDialogButtonRole.Primary
                        ) {
                            Text("知道了", style = MiuixTheme.textStyles.button)
                        }
                    }
                }

                is UpdateUi.Available -> {
                    Headline("有新版本 v${s.info.version}")
                    Spacer(Modifier.height(6.dp))
                    Note(
                        "${megabytes(s.info.size)} · 你手上是 ${Updates.currentVersion()}" +
                            " · 下载完会核对 sha256"
                    )
                    val notes = readableNotes(s.info.notes)
                    if (notes.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        // 说明按行截断：按钮必须一直露在外面，全文去 release 页看。
                        Text(
                            notes,
                            style = MiuixTheme.textStyles.footnote2,
                            lineHeight = 19.sp,
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis,
                            color = MiuixTheme.colorScheme.onSurfaceContainerVariant
                        )
                    }
                    Actions {
                        GlassDialogButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            role = GlassDialogButtonRole.Normal
                        ) {
                            Text("以后再说", style = MiuixTheme.textStyles.button)
                        }
                        GlassDialogButton(
                            onClick = {
                                notice = null
                                UpdateCenter.download(context, s.info)
                            },
                            modifier = Modifier.weight(1f),
                            role = GlassDialogButtonRole.Primary
                        ) {
                            Text("更新", style = MiuixTheme.textStyles.button)
                        }
                    }
                }

                is UpdateUi.Downloading -> {
                    Headline("正在下载 v${s.version}")
                    Spacer(Modifier.height(14.dp))
                    LinearProgressIndicator(
                        progress = percent / 100f,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Note("可以关掉这个窗口，下载会继续")
                        Spacer(Modifier.weight(1f))
                        Text(
                            "$percent%",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.primary
                        )
                    }
                    Actions {
                        GlassDialogButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            role = GlassDialogButtonRole.Normal
                        ) {
                            Text("后台继续", style = MiuixTheme.textStyles.button)
                        }
                    }
                }

                is UpdateUi.Ready -> {
                    Headline("下载完成")
                    Spacer(Modifier.height(8.dp))
                    Note(notice ?: "点「安装」交给系统；装不装系统还会再问你一次。")
                    Actions {
                        GlassDialogButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            role = GlassDialogButtonRole.Normal
                        ) {
                            Text("稍后", style = MiuixTheme.textStyles.button)
                        }
                        GlassDialogButton(
                            onClick = { notice = installApk(context, s.file) },
                            modifier = Modifier.weight(1f),
                            role = GlassDialogButtonRole.Primary
                        ) {
                            Text("安装", style = MiuixTheme.textStyles.button)
                        }
                    }
                }

                is UpdateUi.Error -> {
                    Headline(if (s.duringDownload) "下载没完成" else "没查成")
                    Spacer(Modifier.height(8.dp))
                    // 下载断了就把"再点一次会接着下"说出来，不然用户以为要重新等五分钟。
                    Note(
                        if (s.duringDownload) "${s.message}；重试会接着下" else s.message
                    )
                    Actions {
                        GlassDialogButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            role = GlassDialogButtonRole.Normal
                        ) {
                            Text("关闭", style = MiuixTheme.textStyles.button)
                        }
                        GlassDialogButton(
                            onClick = {
                                notice = null
                                val info = s.info
                                if (info != null) UpdateCenter.download(context, info)
                                else UpdateCenter.check()
                            },
                            modifier = Modifier.weight(1f),
                            role = GlassDialogButtonRole.Primary
                        ) {
                            Text("重试", style = MiuixTheme.textStyles.button)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckingBody() {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(size = 20.dp)
        Spacer(Modifier.width(12.dp))
        Note("正在问 GitHub 上的最新发布…")
    }
}

@Composable
private fun Headline(text: String) {
    Text(
        text,
        style = MiuixTheme.textStyles.subtitle,
        color = MiuixTheme.colorScheme.onSurface
    )
}

@Composable
private fun Note(text: String) {
    Text(
        text,
        style = MiuixTheme.textStyles.footnote2,
        lineHeight = 19.sp,
        color = MiuixTheme.colorScheme.onSurfaceContainerVariant
    )
}

@Composable
private fun Actions(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

/**
 * 交给系统装。返回 null 表示已经拉起安装器，否则是没能拉起的原因。
 *
 * Android 8 起「安装未知来源应用」是按应用授权的；没授权时不能干等着失败，
 * 要把用户送到那一页 —— 但只送到门口，开不开由他自己决定。
 */
private fun installApk(context: Context, file: File): String? {
    if (!context.packageManager.canRequestPackageInstalls()) {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        return "先去允许「安装未知应用」，回来再点一次"
    }
    return runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        context.startActivity(
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        null
    }.getOrElse { "系统没接住安装请求：${it.message ?: "未知原因"}" }
}

private fun megabytes(bytes: Long): String =
    if (bytes <= 0) "大小未知"
    else String.format(Locale.ROOT, "%.1f MB", bytes / 1024.0 / 1024.0)

/**
 * release 说明是 Markdown，原样贴进 Text 会看见一堆 `##` 和 `**`。
 * 只做最轻的清理：去掉标题井号、粗体星号、反引号，列表符号换中文间隔号。
 * 表格和链接不动 —— 那种东西本来也该去网页里看。
 */
private fun readableNotes(raw: String): String =
    raw.lineSequence()
        .map { it.trimEnd() }
        .map { line ->
            line.trimStart()
                .removePrefix("### ").removePrefix("## ").removePrefix("# ")
                .let { if (it.startsWith("- ") || it.startsWith("* ")) "· " + it.drop(2) else it }
                .replace("**", "")
                .replace("`", "")
        }
        .joinToString("\n")
        .replace(Regex("\\n{3,}"), "\n\n")
        .trim()
