package com.sunff.nosemorehealth.ui.journal

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sunff.nosemorehealth.data.Graph
import com.sunff.nosemorehealth.data.JournalEntity
import com.sunff.nosemorehealth.domain.DayCut
import com.sunff.nosemorehealth.domain.TrackCalc
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class JournalUi(
    val todayIndex: Long = 0,
    val today: JournalEntity? = null,
    val yesterdayIndex: Long = 0,
    val yesterday: JournalEntity? = null,
    val history: List<JournalEntity> = emptyList(),
    val relapseToday: Boolean = false,
    val unconfirmed: Int = 0
)

class JournalViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = Graph.repo(app)

    val ui: StateFlow<JournalUi> =
        combine(repo.journalFlow, repo.relapseFlow) { journals, relapses ->
            val today = DayCut.todayIndex()
            val firstOpen = repo.firstOpenAt()
            val relapseDays = relapses.map { DayCut.dayIndexOf(it.occurredAt) }
            val stats = TrackCalc.compute(
                relapseDayIndexes = relapseDays,
                firstOpenDay = DayCut.dayIndexOf(firstOpen),
                journalDayIndexes = journals.map { it.dayIndex }.toSet(),
                today = today,
                journalEnabled = true
            )
            JournalUi(
                todayIndex = today,
                today = journals.firstOrNull { it.dayIndex == today },
                yesterdayIndex = today - 1,
                yesterday = journals.firstOrNull { it.dayIndex == today - 1 },
                history = journals.sortedByDescending { it.dayIndex },
                relapseToday = today in relapseDays,
                unconfirmed = stats.unconfirmedDays
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), JournalUi())

    fun writeText(dayIndex: Long, text: String, backfilled: Boolean) {
        viewModelScope.launch {
            repo.recordJournal(
                dateKey = DayCut.localDateOf(dayIndex).toString(),
                dayIndex = dayIndex,
                content = text.trim(),
                backfilled = backfilled,
                quotesRead = 0
            )
        }
    }

    fun markQuoteRead(dayIndex: Long, backfilled: Boolean) {
        viewModelScope.launch {
            repo.recordJournal(
                dateKey = DayCut.localDateOf(dayIndex).toString(),
                dayIndex = dayIndex,
                content = "",
                backfilled = backfilled,
                quotesRead = 1
            )
        }
    }
}
