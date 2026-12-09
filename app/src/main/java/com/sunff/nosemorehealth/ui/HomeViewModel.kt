package com.sunff.nosemorehealth.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sunff.nosemorehealth.alarm.ReminderCenter
import com.sunff.nosemorehealth.data.Graph
import com.sunff.nosemorehealth.data.JournalEntity
import com.sunff.nosemorehealth.data.ProfileEntity
import com.sunff.nosemorehealth.data.RelapseEntity
import com.sunff.nosemorehealth.domain.DayCut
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
    val chainIntact: Boolean = true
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
        combine(slice, guards) { s, guard ->
            val today = DayCut.todayIndex()
            val stats = s.profile?.let { p ->
                TrackCalc.compute(
                    relapseDayIndexes = s.relapses.map { DayCut.dayIndexOf(it.occurredAt) },
                    firstOpenDay = DayCut.dayIndexOf(p.startedAt),
                    journalDayIndexes = s.journals.map { it.dayIndex }.toSet(),
                    today = today,
                    journalEnabled = true
                )
            }
            HomeUi(
                profile = s.profile,
                stats = stats,
                lastRelapseAt = s.relapses.lastOrNull()?.occurredAt,
                clockTampered = guard.clockTampered,
                chainIntact = guard.chainIntact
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

    fun recordRelapse(tags: List<String>, context: String, note: String) {
        viewModelScope.launch {
            repo.recordRelapse(
                occurredAt = System.currentTimeMillis(),
                triggerTags = tags,
                contextTag = context,
                note = note.trim()
            )
            ReminderCenter.refreshAsync(getApplication())
        }
    }
}
