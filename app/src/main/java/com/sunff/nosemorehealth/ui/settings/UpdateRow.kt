package com.sunff.nosemorehealth.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.softglass.backdrop.GlassBackdrop
import com.sunff.nosemorehealth.data.UpdateCenter
import com.sunff.nosemorehealth.data.UpdateUi
import com.sunff.nosemorehealth.data.Updates

/**
 * 「检查更新」这一行。点开是一个弹窗，内容全在 [UpdateDialog] 里。
 *
 * 行上只留一句状态摘要：下载中可以走开去干别的，回来扫一眼就知道下到哪了，
 * 不必再点开面板。
 *
 * 状态放在 [UpdateCenter]（进程级），不在这里 —— 下 9MB 要几分钟，
 * 用户切个页回来进度不能归零。
 */
@Composable
fun UpdateRow(backdrop: GlassBackdrop? = null) {
    val state by UpdateCenter.state.collectAsState()
    val percent by UpdateCenter.percent.collectAsState()
    var show by remember { mutableStateOf(false) }

    ArrowPreference(
        title = "检查更新",
        summary = summaryOf(state, percent),
        onClick = {
            show = true
            // 只在"该问的时候"才重新问：正在下载、已有新版、已下完，直接让他看面板；
            // 下载断掉的那种失败要留着 —— 重试才能续传，一进门就覆盖成新检查就白下了。
            when (val s = state) {
                is UpdateUi.Available, is UpdateUi.Downloading, is UpdateUi.Ready -> Unit
                is UpdateUi.Error -> if (!s.duringDownload) UpdateCenter.check()
                else -> UpdateCenter.check()
            }
        }
    )

    UpdateDialog(
        show = show,
        backdrop = backdrop,
        onDismiss = { show = false }
    )
}

private fun summaryOf(state: UpdateUi, percent: Int): String = when (state) {
    UpdateUi.Idle -> "当前 ${Updates.currentVersion()}"
    UpdateUi.Checking -> "正在查 GitHub 上的最新发布…"
    is UpdateUi.UpToDate -> "已是最新（远端 ${Updates.displayTag(state.version)}）"
    is UpdateUi.OtherLine -> "当前 ${Updates.currentVersion()} · 远端 ${Updates.displayTag(state.latest)}"
    is UpdateUi.Available -> "有新版本 ${Updates.displayTag(state.info.version)}，点开更新"
    is UpdateUi.Downloading -> "正在下载 ${state.version}，$percent%"
    is UpdateUi.Ready -> "下载完成，点开安装"
    is UpdateUi.Error ->
        if (state.duringDownload) "上次下载没完成，点开可续传" else "上次没查成，点开重试"
}
