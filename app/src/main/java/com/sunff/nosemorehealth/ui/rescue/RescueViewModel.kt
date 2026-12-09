package com.sunff.nosemorehealth.ui.rescue

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sunff.nosemorehealth.alarm.ReminderCenter
import com.sunff.nosemorehealth.data.Graph
import com.sunff.nosemorehealth.data.Granularity
import com.sunff.nosemorehealth.domain.Categories
import com.sunff.nosemorehealth.domain.Quote
import com.sunff.nosemorehealth.domain.QuotePackIds
import com.sunff.nosemorehealth.domain.Quotes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalTime

const val OUTCOME_RESISTED = "RESISTED"
const val OUTCOME_GAVE_UP = "GAVE_UP"
const val OUTCOME_RELAPSED = "RELAPSED"

class RescueViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = Graph.repo(app)

    /**
     * 救援页那条文案。先给一条中立包的，等类目读出来再换成对应包 ——
     * 挑包必须等档案到位，否则「戒手机」的人会拿到戒色的句子。
     */
    private val _quote = MutableStateFlow(
        Quotes.pickForHour(LocalTime.now().hour, QuotePackIds.NEUTRAL)
    )
    val quote: StateFlow<Quote> = _quote.asStateFlow()

    /**
     * 当前档案的类目参数。救援页的**外壳**（计时 + 不许跳过 + 一条文案 + 三个出口）统一，
     * 中段动作和标签集跟着它走。加载完成前是 null，界面不渲染中段 ——
     * 否则会先闪一下呼吸再切到延迟，计时从错的秒数开始。
     */
    private val _resolved = MutableStateFlow<Categories.Resolved?>(null)
    val resolved: StateFlow<Categories.Resolved?> = _resolved.asStateFlow()

    /** 每次救援只允许落一条 urge，避免来回点击写入重复样本。 */
    private var recorded = false

    init {
        viewModelScope.launch {
            val profile = repo.profileFlow.first()
            val resolved = if (profile == null) {
                Categories.of("porn", null)
            } else {
                Categories.of(profile.categoryId, profile.subTagId)
            }
            _resolved.value = resolved
            _quote.value = Quotes.pickForHour(LocalTime.now().hour, resolved.quotePack)
        }
    }

    fun finish(outcome: String, durationMs: Long, typedLine: String) {
        if (recorded) return
        recorded = true
        viewModelScope.launch {
            repo.recordUrge(
                occurredAt = System.currentTimeMillis(),
                outcome = outcome,
                flowDurationMs = durationMs,
                typedLine = typedLine.trim(),
                quoteId = _quote.value.id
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
        val daily = _resolved.value?.category?.granularity == Granularity.DAILY
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            repo.recordUrge(now, OUTCOME_RELAPSED, durationMs, typedLine.trim(), _quote.value.id)
            if (daily) {
                repo.recordDailyLapse(tags, place, note)
            } else {
                repo.recordRelapse(now, tags, place, note)
            }
            onDone()
        }
    }
}
