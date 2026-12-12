package com.sunff.nosemorehealth.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

sealed interface UpdateUi {
    data object Idle : UpdateUi
    data object Checking : UpdateUi
    data class UpToDate(val version: String) : UpdateUi

    /** 测试包：能查出远端是哪个版本，但不给装 —— 让测试用户"降级"不是更新。 */
    data class Beta(val latest: String) : UpdateUi
    data class Available(val info: UpdateInfo) : UpdateUi

    /** 带上版本号：面板要能写「正在下载 v9.9.9」，而不是干巴巴一句「正在下载」。 */
    data class Downloading(val version: String) : UpdateUi
    data class Ready(val file: File) : UpdateUi

    /**
     * `duringDownload` 只影响措辞：下载断了和查不到是两回事。
     * `info` 留着是为了让「重试」能直接续传，而不是从检查重新走一遍。
     */
    data class Error(
        val message: String,
        val duringDownload: Boolean = false,
        val info: UpdateInfo? = null
    ) : UpdateUi
}

/**
 * 更新的进程级状态。
 *
 * 为什么不放在 `remember` 里：一次下载要几分钟，用户中途切到别的页、屏幕转一下，
 * 组合就没了 —— 下载被取消、进度条归零，回来还得从头再下 9MB。
 * 这里的协程挂在应用级 scope 上，跟界面在不在无关；界面只负责观察。
 */
object UpdateCenter {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow<UpdateUi>(UpdateUi.Idle)
    val state: StateFlow<UpdateUi> = _state.asStateFlow()

    private val _percent = MutableStateFlow(0)
    val percent: StateFlow<Int> = _percent.asStateFlow()

    fun check() {
        if (_state.value is UpdateUi.Checking || _state.value is UpdateUi.Downloading) return
        _state.value = UpdateUi.Checking
        scope.launch {
            _state.value = when (val r = Updates.check()) {
                is UpdateCheck.Available -> UpdateUi.Available(r.info)
                is UpdateCheck.UpToDate -> UpdateUi.UpToDate(r.version)
                is UpdateCheck.BetaChannel -> UpdateUi.Beta(r.latest)
                is UpdateCheck.Failed -> UpdateUi.Error(r.message)
            }
        }
    }

    fun download(context: Context, info: UpdateInfo) {
        if (_state.value is UpdateUi.Downloading) return
        _state.value = UpdateUi.Downloading(info.version)
        _percent.value = 0
        val dir = File(context.cacheDir, "update")
        scope.launch {
            val result = Updates.download(info, dir) { _percent.value = it }
            _state.value = result.fold(
                onSuccess = { UpdateUi.Ready(it) },
                onFailure = {
                    UpdateUi.Error(it.message ?: "下载失败", duringDownload = true, info = info)
                }
            )
        }
    }
}
