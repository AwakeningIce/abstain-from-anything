package com.sunff.nosemorehealth.data

import android.content.Context
import com.sunff.nosemorehealth.domain.Quote
import com.sunff.nosemorehealth.domain.QuoteCategory
import com.sunff.nosemorehealth.domain.QuotePackIds
import com.sunff.nosemorehealth.domain.QuoteSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * 文案包：只下载文本，不上传任何东西，不带任何标识。
 *
 * 这是整个 app 里唯一一处网络访问，所以规则写死在这里：
 * GET、无请求体、无自定义 header、无设备信息。URL 由你自己填，留空就等于没有这个功能。
 */
object QuotePack {

    private const val FILE_NAME = "quotes.json"
    private const val TIMEOUT_MS = 10_000

    fun cached(context: Context): List<Quote> = runCatching {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) emptyList() else parse(file.readText())
    }.getOrDefault(emptyList())

    suspend fun update(context: Context, url: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(url.startsWith("http")) { "地址要以 http 开头" }

            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                instanceFollowRedirects = true
            }
            try {
                if (connection.responseCode !in 200..299) {
                    error("服务器返回 ${connection.responseCode}")
                }
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val quotes = parse(body)
                require(quotes.isNotEmpty()) { "内容里没有解析到文案" }
                File(context.filesDir, FILE_NAME).writeText(body)
                quotes.size
            } finally {
                connection.disconnect()
            }
        }
    }

    /** 兼容三种写法：纯字符串数组、对象数组、以及带 version 的外层对象。 */
    fun parse(raw: String): List<Quote> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()

        val array = if (trimmed.startsWith("{")) {
            JSONObject(trimmed).optJSONArray("quotes") ?: JSONArray()
        } else {
            JSONArray(trimmed)
        }

        val out = ArrayList<Quote>(array.length())
        for (i in 0 until array.length()) {
            when (val item = array.opt(i)) {
                is String -> if (item.isNotBlank()) {
                    out += Quote("r${i + 1}", QuoteCategory.BOREDOM, item.trim())
                }

                is JSONObject -> {
                    val text = item.optString("text").trim()
                    if (text.isNotEmpty()) {
                        out += Quote(
                            id = item.optString("id").ifEmpty { "r${i + 1}" },
                            category = categoryOf(item.optString("category")),
                            text = text,
                            // 不写 pack 就进中立包：对任何类目都可见，不会因为包名写错而一条都用不上。
                            packs = packsOf(item),
                            source = item.optString("source").ifEmpty { QuoteSource.ORIGINAL },
                            from = item.optString("from").ifEmpty { null }
                        )
                    }
                }
            }
        }
        return out
    }

    private fun categoryOf(raw: String): QuoteCategory = when (raw.lowercase()) {
        "solitude", "alone" -> QuoteCategory.SOLITUDE
        "late_night", "night", "latenight" -> QuoteCategory.LATE_NIGHT
        "low_mood", "mood", "sad" -> QuoteCategory.LOW_MOOD
        "content", "feed", "scroll" -> QuoteCategory.CONTENT
        else -> QuoteCategory.BOREDOM
    }

    /** 支持 `"pack": "phone"` 与 `"packs": ["phone","neutral"]` 两种写法。 */
    private fun packsOf(item: JSONObject): Set<String> {
        val single = item.optString("pack").trim()
        if (single.isNotEmpty()) return setOf(single)

        val array = item.optJSONArray("packs") ?: return setOf(QuotePackIds.NEUTRAL)
        val out = buildSet {
            for (i in 0 until array.length()) {
                val value = array.optString(i).trim()
                if (value.isNotEmpty()) add(value)
            }
        }
        return out.ifEmpty { setOf(QuotePackIds.NEUTRAL) }
    }
}
