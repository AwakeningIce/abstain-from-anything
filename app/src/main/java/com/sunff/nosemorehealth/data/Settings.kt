package com.sunff.nosemorehealth.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 设置项。刻意不引入 DataStore：
 * 这里已经有一张可写的 meta 表，再开一条持久化通道只会多一份"两处不同步"的风险。
 * 而且这些值本来就该跟数据一起待在这个不进备份的数据库里。
 */
data class AppSettings(
    val alertsEnabled: Boolean = true,
    /** true = 用统计出来的高危时段；false = 只用下面两个手填时间。 */
    val alertsFromData: Boolean = true,
    val alertMinuteOne: Int = 12 * 60 + 50,
    val alertMinuteTwo: Int = 22 * 60 + 40,
    val remoteQuotesEnabled: Boolean = false,
    val quotesUrl: String = "",
    val onboarded: Boolean = false,
    val lastPackUpdate: Long = 0L
) {
    val fallbackMinutes: List<Int> get() = listOf(alertMinuteOne, alertMinuteTwo).distinct()
}

class SettingsStore(private val meta: MetaDao) {

    private val state = MutableStateFlow(AppSettings())
    val flow: StateFlow<AppSettings> = state.asStateFlow()

    suspend fun load(): AppSettings {
        val loaded = AppSettings(
            alertsEnabled = bool(KEY_ALERTS, true),
            alertsFromData = bool(KEY_FROM_DATA, true),
            alertMinuteOne = int(KEY_MIN_ONE, 12 * 60 + 50),
            alertMinuteTwo = int(KEY_MIN_TWO, 22 * 60 + 40),
            remoteQuotesEnabled = bool(KEY_REMOTE, false),
            quotesUrl = meta.get(KEY_URL).orEmpty(),
            onboarded = bool(KEY_ONBOARDED, false),
            lastPackUpdate = meta.get(KEY_PACK_AT)?.toLongOrNull() ?: 0L
        )
        state.value = loaded
        return loaded
    }

    suspend fun update(transform: (AppSettings) -> AppSettings): AppSettings {
        val next = transform(state.value)
        if (next == state.value) return next

        put(KEY_ALERTS, next.alertsEnabled.toString())
        put(KEY_FROM_DATA, next.alertsFromData.toString())
        put(KEY_MIN_ONE, next.alertMinuteOne.toString())
        put(KEY_MIN_TWO, next.alertMinuteTwo.toString())
        put(KEY_REMOTE, next.remoteQuotesEnabled.toString())
        put(KEY_URL, next.quotesUrl)
        put(KEY_ONBOARDED, next.onboarded.toString())
        put(KEY_PACK_AT, next.lastPackUpdate.toString())

        state.value = next
        return next
    }

    private suspend fun bool(key: String, fallback: Boolean): Boolean =
        meta.get(key)?.toBooleanStrictOrNull() ?: fallback

    private suspend fun int(key: String, fallback: Int): Int =
        meta.get(key)?.toIntOrNull() ?: fallback

    private suspend fun put(key: String, value: String) = meta.put(MetaEntity(key, value))

    private companion object {
        const val KEY_ALERTS = "alerts_enabled"
        const val KEY_FROM_DATA = "alerts_from_data"
        const val KEY_MIN_ONE = "alert_minute_one"
        const val KEY_MIN_TWO = "alert_minute_two"
        const val KEY_REMOTE = "quotes_remote"
        const val KEY_URL = "quotes_url"
        const val KEY_ONBOARDED = "onboarded"
        const val KEY_PACK_AT = "quotes_pack_at"
    }
}
