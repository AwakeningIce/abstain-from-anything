package com.sunff.nosemorehealth.ui.journal

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sunff.nosemorehealth.data.Graph
import com.sunff.nosemorehealth.data.JournalEntity
import com.sunff.nosemorehealth.domain.DayCut
import com.sunff.nosemorehealth.domain.TrackCalc
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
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

@OptIn(ExperimentalCoroutinesApi::class)
class JournalViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = Graph.repo(app)

    /** 日志也按档案隔离：上一段的日记不该出现在新一段里。 */
    val ui: StateFlow<JournalUi> =
        repo.profileFlow.flatMapLatest { p ->
            val today = DayCut.todayIndex()
            if (p == null) {
                flowOf(JournalUi(todayIndex = today, yesterdayIndex = today - 1))
            } else {
                combine(repo.journalsOf(p.id), repo.relapsesOf(p.id)) { journals, relapses ->
                    val relapseDays = relapses.map { DayCut.dayIndexOf(it.occurredAt) }
                    val stats = TrackCalc.compute(
                        relapseDayIndexes = relapseDays,
                        firstOpenDay = DayCut.dayIndexOf(p.startedAt),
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
                }
            }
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
