package com.sunff.nosemorehealth.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sunff.nosemorehealth.alarm.ReminderCenter
import com.sunff.nosemorehealth.data.AppSettings
import com.sunff.nosemorehealth.data.Graph
import com.sunff.nosemorehealth.data.ProfileEntity
import com.sunff.nosemorehealth.domain.DayCut
import com.sunff.nosemorehealth.domain.RiskProfile
import com.sunff.nosemorehealth.domain.TrackCalc
import com.sunff.nosemorehealth.domain.TrackStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 完整性状态。ready=false 表示还没读完库，界面不该据此下结论。 */
data class GuardState(
    val chainIntact: Boolean = true,
    val clockTampered: Boolean = false,
    val ready: Boolean = false
)

/**
 * 跨页面共用的状态：设置、高危画像、防作弊校验结果、档案列表。
 * `viewModel()` 在同一 Activity 内复用实例，所以首页和设置页拿到的是同一份。
 */
class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = Graph.repo(app)

    val settings: StateFlow<AppSettings> = repo.settings.flow

    /** 当前档案。为 null 表示一段都没开（全部结束了）。 */
    val activeProfile: StateFlow<ProfileEntity?> = repo.profileFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** 含已结束的，按开始时间升序。 */
    val profiles: StateFlow<List<ProfileEntity>> = repo.profilesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** 当前档案的统计，档案面板显示「第 N 天」用。 */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeStats: StateFlow<TrackStats?> = repo.profileFlow.flatMapLatest { p ->
        if (p == null) {
            kotlinx.coroutines.flow.flowOf(null)
        } else {
            kotlinx.coroutines.flow.combine(
                repo.relapsesOf(p.id),
                repo.journalsOf(p.id)
            ) { relapses, journals ->
                TrackCalc.compute(
                    relapseDayIndexes = relapses.map { DayCut.dayIndexOf(it.occurredAt) },
                    firstOpenDay = DayCut.dayIndexOf(p.startedAt),
                    journalDayIndexes = journals.map { it.dayIndex }.toSet(),
                    today = DayCut.todayIndex(),
                    journalEnabled = true
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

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

    /**
     * 读画像 + 重算校验，顺带重排闹钟（时段可能变了）。
     * 画像按**同类目全部档案**取：换一段不必重新冷启动，但成绩单仍然只看当前档案。
     */
    fun refresh() {
        viewModelScope.launch {
            val active = repo.profileFlow.first()
            _profile.value = if (active != null) {
                repo.riskProfileOfCategory(active.categoryId)
            } else {
                RiskProfile.EMPTY
            }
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
            refresh()
        }
    }

    fun completeOnboarding() = update { it.copy(onboarded = true) }

    /**
     * 导入之后必须走这一条：设置是被直接写进 meta 的，不重新 load 一遍，
     * 界面会停在旧状态（最典型的是"恢复完成，但还在首次说明页"）。
     */
    fun reloadAfterImport() {
        viewModelScope.launch {
            repo.settings.load()
            ReminderCenter.refreshAsync(getApplication())
            refresh()
        }
    }

    /**
     * 开一段新档案。返回 false 表示已经有进行中的档案 —— 必须先结束当前那段。
     * 不自动替用户结束，因为「为什么结束」是必须由人写的一条数据。
     */
    fun startProfile(
        categoryId: String,
        subTagId: String?,
        displayName: String,
        goalDays: Int,
        onDone: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val started = repo.startProfile(categoryId, subTagId, displayName, goalDays) != null
            if (started) {
                ReminderCenter.refreshAsync(getApplication())
                refresh()
            }
            onDone(started)
        }
    }

    /** 结束当前档案，理由必填。结束后档案永久留在列表里，标为未成功。 */
    fun endProfile(profileId: Long, reason: String, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = repo.endProfile(profileId, reason)
            if (ok) {
                ReminderCenter.refreshAsync(getApplication())
                refresh()
            }
            onDone(ok)
        }
    }
}
