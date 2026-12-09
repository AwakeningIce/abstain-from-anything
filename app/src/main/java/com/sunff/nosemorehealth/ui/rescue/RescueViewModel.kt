package com.sunff.nosemorehealth.ui.rescue

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sunff.nosemorehealth.alarm.ReminderCenter
import com.sunff.nosemorehealth.data.Graph
import com.sunff.nosemorehealth.domain.Quote
import com.sunff.nosemorehealth.domain.Quotes
import kotlinx.coroutines.launch
import java.time.LocalTime

const val OUTCOME_RESISTED = "RESISTED"
const val OUTCOME_GAVE_UP = "GAVE_UP"
const val OUTCOME_RELAPSED = "RELAPSED"

class RescueViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = Graph.repo(app)

    val quote: Quote = Quotes.pickForHour(LocalTime.now().hour)

    /** 每次救援只允许落一条 urge，避免来回点击写入重复样本。 */
    private var recorded = false

    fun finish(outcome: String, durationMs: Long, typedLine: String) {
        if (recorded) return
        recorded = true
        viewModelScope.launch {
            repo.recordUrge(
                occurredAt = System.currentTimeMillis(),
                outcome = outcome,
                flowDurationMs = durationMs,
                typedLine = typedLine.trim(),
                quoteId = quote.id
            )
            // 新样本会改变高危时段，排程必须跟着重算。
            ReminderCenter.refreshAsync(getApplication())
        }
    }

    fun relapseAndFinish(
        tags: List<String>,
        place: String,
        note: String,
        durationMs: Long,
        typedLine: String,
        onDone: () -> Unit
    ) {
        if (recorded) return
        recorded = true
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            repo.recordUrge(now, OUTCOME_RELAPSED, durationMs, typedLine.trim(), quote.id)
            repo.recordRelapse(now, tags, place, note)
            onDone()
        }
    }
}
