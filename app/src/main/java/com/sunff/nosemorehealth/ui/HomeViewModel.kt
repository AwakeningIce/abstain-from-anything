package com.sunff.nosemorehealth.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sunff.nosemorehealth.alarm.ReminderCenter
import com.sunff.nosemorehealth.data.Graph
import com.sunff.nosemorehealth.data.Granularity
import com.sunff.nosemorehealth.data.JournalEntity
import com.sunff.nosemorehealth.data.ProfileEntity
import com.sunff.nosemorehealth.data.RelapseEntity
import com.sunff.nosemorehealth.domain.Categories
import com.sunff.nosemorehealth.domain.Category
import com.sunff.nosemorehealth.domain.DayCut
import com.sunff.nosemorehealth.domain.GoalRule
import com.sunff.nosemorehealth.domain.TrackCalc
import com.sunff.nosemorehealth.domain.TrackStats
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUi(
    val profile: ProfileEntity? = null,
    val stats: TrackStats? = null,
    val lastRelapseAt: Long? = null,
    val clockTampered: Boolean = false,
    val chainIntact: Boolean = true,
    /** 当前档案的类目参数，界面文案与记录动作都从这里取，不做 if (类目 == ...)。 */
    val category: Category = Categories.PORN,
    /** 日结类目：一天最多记一次「今天失控了」。 */
    val dailyMode: Boolean = false,
    val todayRecorded: Boolean = false,
    /** 连续天数已到开档时设定的目标，且还没提示过。 */
    val achievementDue: Boolean = false,
    /**
     * 第一帧数据是否到齐。没有它就分不清「还没读到档案」和「一段都没开」——
     * 冷启动时会先闪一下「还没有开始的一段」，看起来像数据丢了。
     */
    val ready: Boolean = false
)

private data class Guards(val clockTampered: Boolean = false, val chainIntact: Boolean = true)

private data class Slice(
    val profile: ProfileEntity?,
    val relapses: List<RelapseEntity>,
    val journals: List<JournalEntity>
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = Graph.repo(app)
    private val guards = MutableStateFlow(Guards())

    /** 本次启动里用户对达标提示选了「以后再说」，界面就不再弹；下次开 app 还会问。 */
    private val achievementSnoozed = MutableStateFlow(false)

    /**
     * 只取**当前档案**的记录。换过类目之后，上一段的天数、破戒、日志都不能再进首页 ——
     * 否则「从 0 开始」就是假话。
     */
    private val slice: Flow<Slice> = repo.profileFlow.flatMapLatest { p ->
        if (p == null) {
            flowOf(Slice(null, emptyList(), emptyList()))
        } else {
            combine(repo.relapsesOf(p.id), repo.journalsOf(p.id)) { r, j -> Slice(p, r, j) }
        }
    }

    val ui: StateFlow<HomeUi> =
        combine(slice, guards, achievementSnoozed) { s, guard, snoozed ->
            val today = DayCut.todayIndex()
            val profile = s.profile
            val category = profile?.let { Categories.of(it.categoryId, it.subTagId).category }
                ?: Categories.PORN
            val stats = profile?.let { p ->
                TrackCalc.compute(
                    relapseDayIndexes = s.relapses.map { DayCut.dayIndexOf(it.occurredAt) },
                    firstOpenDay = DayCut.dayIndexOf(p.startedAt),
                    journalDayIndexes = s.journals.map { it.dayIndex }.toSet(),
                    today = today,
                    journalEnabled = true
                )
            }
            val todayKey = DayCut.dateKeyOf(System.currentTimeMillis())
            HomeUi(
                profile = profile,
                stats = stats,
                lastRelapseAt = s.relapses.lastOrNull()?.occurredAt,
                clockTampered = guard.clockTampered,
                chainIntact = guard.chainIntact,
                category = category,
                dailyMode = category.granularity == Granularity.DAILY,
                todayRecorded = s.relapses.any {
                    it.granularity == Granularity.DAILY && it.dayKey == todayKey
                },
                // 只在「还没达成过」时提示：达成后 outcome 变 achieved，天数后来回落也不再问。
                achievementDue = !snoozed && profile != null && stats != null &&
                    GoalRule.reached(profile.outcome, stats.currentDays, profile.goalDays),
                ready = true
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUi())

    init {
        viewModelScope.launch {
            guards.value = Guards(
                clockTampered = repo.isClockTampered(),
                chainIntact = repo.isChainIntact()
            )
        }
    }

    /**
     * 记一次破戒。事件级与日结级走同一个入口，由类目参数决定落哪种粒度 ——
     * 界面不该知道「戒手机是一天一次」，它只知道「记录」。
     *
     * @param occurredAt 事件级破戒**发生**的时刻（表单里选的，默认刚才）。
     *   日结级不用它：那种粒度只认「哪一天」，时刻是编出来的精度。
     */
    fun recordRelapse(
        tags: List<String>,
        context: String,
        note: String,
        occurredAt: Long = System.currentTimeMillis()
    ) {
        val daily = ui.value.dailyMode
        if (daily && ui.value.todayRecorded) return
        viewModelScope.launch {
            if (daily) {
                repo.recordDailyLapse(
                    triggerTags = tags,
                    contextTag = context,
                    note = note.trim()
                )
            } else {
                repo.recordRelapse(
                    occurredAt = occurredAt,
                    triggerTags = tags,
                    contextTag = context,
                    note = note.trim()
                )
            }
            ReminderCenter.refreshAsync(getApplication())
        }
    }

    /** 达标提示里选「继续」：只打一个标记，天数不停、档案不结束。 */
    fun keepGoing() {
        val id = ui.value.profile?.id ?: return
        viewModelScope.launch {
            repo.markAchieved(id)
        }
    }

    /** 选「以后再说」：本次运行不再弹，下次启动仍然会问。 */
    fun snoozeAchievement() {
        achievementSnoozed.value = true
    }
}
