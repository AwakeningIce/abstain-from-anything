package com.sunff.nosemorehealth.ui.stats

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sunff.nosemorehealth.alarm.ReminderCenter
import com.sunff.nosemorehealth.data.Graph
import com.sunff.nosemorehealth.data.Granularity
import com.sunff.nosemorehealth.data.RelapseEntity
import com.sunff.nosemorehealth.data.parseTags
import com.sunff.nosemorehealth.domain.Categories
import com.sunff.nosemorehealth.domain.DayCut
import com.sunff.nosemorehealth.domain.RiskProfile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StatsUi(
    val profile: RiskProfile = RiskProfile.EMPTY,
    /** 新的在前。 */
    val relapses: List<RelapseEntity> = emptyList(),
    val triggers: List<Pair<String, Int>> = emptyList(),
    val places: List<Pair<String, Int>> = emptyList(),
    /**
     * 日结类目（戒手机这类）一天只记一次，记录时刻是"按下按钮的时间"，
     * 不是"失控发生的时间"——所以时间线不能显示到分钟，小时网格也不能画。
     */
    val dailyMode: Boolean = false,
    /** 今天（切日序号）。改时间的窗口从它往回数。 */
    val today: Long = 0L,
    /** 一条记录最早能改到哪一天：窗口下沿，但不会早于「装上那天」。 */
    val amendableFrom: Long = 0L,
    /** 被改过日期的记录 id。时间线给它们打「改期」。 */
    val dayAmended: Set<Long> = emptySet()
)

@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = Graph.repo(app)

    /**
     * 两套口径并存，各有各的道理：
     * - 破戒列表 / 标签 / 地点：只看**当前档案**（这是成绩单，换一段就该重新数）
     * - 时段画像：看**同类目全部档案**（这是预警的原料，样本多一点才准）
     */
    val ui: StateFlow<StatsUi> =
        repo.profileFlow.flatMapLatest { p ->
            if (p == null) {
                flowOf(StatsUi())
            } else {
                combine(repo.relapsesOf(p.id), repo.urgeFlow) { relapses, _ ->
                    val triggers = mutableMapOf<String, Int>()
                    relapses.forEach { row ->
                        parseTags(row.triggerTags).forEach { tag ->
                            // 同一条记录里同一个标签只算一次，多选重复不该放大权重。
                            triggers[tag] = (triggers[tag] ?: 0) + 1
                        }
                    }
                    val places = relapses.groupingBy { it.contextTag }.eachCount()
                    val today = DayCut.todayIndex()

                    StatsUi(
                        profile = repo.riskProfileOfCategory(p.categoryId),
                        relapses = relapses.sortedByDescending { it.occurredAt },
                        triggers = triggers.entries
                            .sortedByDescending { it.value }
                            .map { it.key to it.value },
                        places = places.entries
                            .sortedByDescending { it.value }
                            .map { it.key to it.value },
                        dailyMode = Categories.of(p.categoryId, p.subTagId).category.granularity ==
                            Granularity.DAILY,
                        today = today,
                        amendableFrom = DayCut.amendableFromDay(today, p.startedAt),
                        dayAmended = repo.dayAmendedIds()
                    )
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUi())

    /**
     * 改一条记录的发生时刻。库、链、预警在 `Repo` 里一起更新；
     * 这里只负责把结果落到提醒上 —— 时刻挪了，预警时段也该跟着挪。
     */
    fun amendTime(id: Long, occurredAt: Long) {
        viewModelScope.launch {
            if (repo.amendRelapseTime(id, occurredAt)) {
                ReminderCenter.refreshAsync(getApplication())
            }
        }
    }
}
