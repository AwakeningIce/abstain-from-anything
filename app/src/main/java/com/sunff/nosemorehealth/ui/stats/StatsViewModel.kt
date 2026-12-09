package com.sunff.nosemorehealth.ui.stats

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sunff.nosemorehealth.data.Graph
import com.sunff.nosemorehealth.data.RelapseEntity
import com.sunff.nosemorehealth.data.parseTags
import com.sunff.nosemorehealth.domain.RiskProfile
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class StatsUi(
    val profile: RiskProfile = RiskProfile.EMPTY,
    /** 新的在前。 */
    val relapses: List<RelapseEntity> = emptyList(),
    val triggers: List<Pair<String, Int>> = emptyList(),
    val places: List<Pair<String, Int>> = emptyList()
)

class StatsViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = Graph.repo(app)

    val ui: StateFlow<StatsUi> =
        combine(repo.relapseFlow, repo.urgeFlow) { relapses, urges ->
            val triggers = mutableMapOf<String, Int>()
            relapses.forEach { row ->
                parseTags(row.triggerTags).forEach { tag ->
                    // 同一条记录里同一个标签只算一次，多选重复不该放大权重。
                    triggers[tag] = (triggers[tag] ?: 0) + 1
                }
            }
            val places = relapses.groupingBy { it.contextTag }.eachCount()

            StatsUi(
                profile = repo.riskOf(relapses, urges),
                relapses = relapses.sortedByDescending { it.occurredAt },
                triggers = triggers.entries
                    .sortedByDescending { it.value }
                    .map { it.key to it.value },
                places = places.entries
                    .sortedByDescending { it.value }
                    .map { it.key to it.value }
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUi())
}
