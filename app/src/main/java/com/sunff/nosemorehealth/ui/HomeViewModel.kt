package com.sunff.nosemorehealth.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sunff.nosemorehealth.alarm.ReminderCenter
import com.sunff.nosemorehealth.data.Graph
import com.sunff.nosemorehealth.domain.DayCut
import com.sunff.nosemorehealth.domain.TrackCalc
import com.sunff.nosemorehealth.domain.TrackStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUi(
    val stats: TrackStats? = null,
    val lastRelapseAt: Long? = null,
    val clockTampered: Boolean = false,
    val chainIntact: Boolean = true
)

private data class Guards(val clockTampered: Boolean = false, val chainIntact: Boolean = true)

class HomeViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = Graph.repo(app)
    private val guards = MutableStateFlow(Guards())

    val ui: StateFlow<HomeUi> =
        combine(repo.relapseFlow, repo.journalFlow, guards) { relapses, journals, guard ->
            val firstOpen = repo.firstOpenAt()
            val today = DayCut.todayIndex()
            val stats = TrackCalc.compute(
                relapseDayIndexes = relapses.map { DayCut.dayIndexOf(it.occurredAt) },
                firstOpenDay = DayCut.dayIndexOf(firstOpen),
                journalDayIndexes = journals.map { it.dayIndex }.toSet(),
                today = today,
                journalEnabled = true
            )
            HomeUi(
                stats = stats,
                lastRelapseAt = relapses.lastOrNull()?.occurredAt,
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
