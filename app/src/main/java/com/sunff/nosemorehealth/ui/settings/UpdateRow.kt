package com.sunff.nosemorehealth.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.sunff.nosemorehealth.data.UpdateCenter
import com.sunff.nosemorehealth.data.UpdateUi
import com.sunff.nosemorehealth.data.Updates
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File
import java.util.Locale

/**
 * 「检查更新」这一行。
 *
 * 整个过程都是**用户点一下**才发生的：不轮询、不在启动时偷偷查。
 * 下载走同一个 GitHub 地址，下完先核大小与 sha256 再让系统装 ——
 * 系统的签名校验只保证"跟已装的是同一个签名"，挡不住下载被截断或替换。
 *
 * 状态放在 [UpdateCenter]（进程级），不在这里 —— 下 9MB 要几分钟，
 * 用户切个页回来进度不能归零。
 */
@Composable
fun UpdateRow() {
    val context = LocalContext.current
    val state by UpdateCenter.state.collectAsState()
    val percent by UpdateCenter.percent.collectAsState()

    // 装不了时的原因要说清楚，别让用户以为是 app 坏了。
    var notice by remember { mutableStateOf<String?>(null) }

    when (val s = state) {
        UpdateUi.Idle -> BasicComponent(
            title = "检查更新",
            summary = "当前 ${Updates.currentVersion()}。只在点这里时联网查一次",
            onClick = {
                notice = null
                UpdateCenter.check()
            },
            endActions = {
                Text(
                    "检查",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.primary
                )
            }
        )

        UpdateUi.Checking -> BasicComponent(title = "检查更新", summary = "正在查 GitHub 上的最新发布…")

        is UpdateUi.UpToDate -> BasicComponent(
            title = "已是最新",
            summary = "远端最新是 v${s.version}",
            onClick = { UpdateCenter.reset() }
        )

        is UpdateUi.Beta -> BasicComponent(
            title = "测试包",
            // 说清楚"为什么这里没有下载按钮"：测试包的版本号跟正式版排不出先后，
            // 而且 beta 的 versionCode 比正式版高，硬装正式版会被系统判成降级。
            summary = notice
                ?: "远端正式版是 v${s.latest}。测试包的版本号排不出先后，这里不提示升级",
            onClick = { UpdateCenter.reset() }
        )

        is UpdateUi.Available -> BasicComponent(
            title = "有新版本 v${s.info.version}",
            summary = notice ?: "${megabytes(s.info.size)} · 点这里下载",
            onClick = { UpdateCenter.download(context, s.info) },
            endActions = {
                Text(
                    "下载",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.primary
                )
            }
        )

        UpdateUi.Downloading -> BasicComponent(
            title = "正在下载",
            summary = if (percent <= 0) "连接中…" else "$percent%"
        )

        is UpdateUi.Ready -> BasicComponent(
            title = "下载完成",
            summary = notice ?: "点这里交给系统安装",
            onClick = { notice = installApk(context, s.file) },
            endActions = {
                Text(
                    "安装",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.primary
                )
            }
        )

        is UpdateUi.Error -> BasicComponent(
            title = if (s.duringDownload) "下载没完成" else "检查更新",
            // 下载断了就把"再点一次会接着下"说出来，不然用户以为要重新等五分钟。
            summary = if (s.duringDownload) "${s.message}；再点一次会接着下" else s.message,
            onClick = {
                notice = null
                UpdateCenter.reset()
            },
            endActions = {
                Text(
                    "重试",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.primary
                )
            }
        )
    }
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
