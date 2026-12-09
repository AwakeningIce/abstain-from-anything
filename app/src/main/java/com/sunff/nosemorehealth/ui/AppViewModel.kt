package com.sunff.nosemorehealth.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sunff.nosemorehealth.alarm.ReminderCenter
import com.sunff.nosemorehealth.data.AppSettings
import com.sunff.nosemorehealth.data.Graph
import com.sunff.nosemorehealth.domain.RiskProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** 完整性状态。ready=false 表示还没读完库，界面不该据此下结论。 */
data class GuardState(
    val chainIntact: Boolean = true,
    val clockTampered: Boolean = false,
    val ready: Boolean = false
)

/**
 * 跨页面共用的状态：设置、高危画像、防作弊校验结果。
 * `viewModel()` 在同一 Activity 内复用实例，所以首页和设置页拿到的是同一份。
 */
class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = Graph.repo(app)

    val settings: StateFlow<AppSettings> = repo.settings.flow

    private val _profile = MutableStateFlow(RiskProfile.EMPTY)
    val profile: StateFlow<RiskProfile> = _profile.asStateFlow()

    private val _guard = MutableStateFlow(GuardState())
    val guard: StateFlow<GuardState> = _guard.asStateFlow()

    init {
        viewModelScope.launch {
            repo.settings.load()
            refresh()
        }
    }

    /** 读画像 + 重算校验，顺带重排闹钟（时段可能变了）。 */
    fun refresh() {
        viewModelScope.launch {
            _profile.value = repo.riskProfile()
            _guard.value = GuardState(
                chainIntact = repo.isChainIntact(),
                clockTampered = repo.isClockTampered(),
                ready = true
            )
        }
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            repo.settings.update(transform)
            ReminderCenter.refreshAsync(getApplication())
            _profile.value = repo.riskProfile()
        }
    }

    fun completeOnboarding() = update { it.copy(onboarded = true) }
}
