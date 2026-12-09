package com.sunff.nosemorehealth.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * 把导出的 JSON 读回内存，并**先审后收**：
 * 链对不上就一个字节都不写，理由原样交给界面显示。
 *
 * 这里只做"这个文件本身自洽吗"，做不做恢复由 `Repo` 决定 ——
 * 解析器和写入策略分开，是因为它们错法的后果完全不同：
 * 前者最多读不出来，后者能覆盖掉真实数据。
 */
object Importer {

    /** 超过这个大小就不读了：一个正常快照不到 1 MB，读 32 MB 只会卡死主线程。 */
    const val MAX_BYTES = 32 * 1024 * 1024

    /** 能读的 schemaVersion。2 是加档案之前那版导出，3 是加了来源标记的。 */
    private val SUPPORTED_SCHEMA = 2..3

    sealed interface Result {
        data class Ok(val snapshot: Snapshot) : Result
        data class Failed(val reason: String) : Result
    }

    fun parse(raw: String): Result {
        if (raw.isBlank()) return Result.Failed("文件是空的")

        val root = try {
            JSONObject(raw)
        } catch (_: JSONException) {
            return Result.Failed("这不是本应用导出的 JSON 文件")
        }

        if (root.optString("app") != "NSMH") {
            return Result.Failed("文件头不是 NSMH，别拿别的备份往这里倒")
        }

        val schema = root.optInt("schemaVersion", 0)
        if (schema !in SUPPORTED_SCHEMA) {
            return Result.Failed("文件格式版本 $schema 不认识（支持 ${SUPPORTED_SCHEMA.first}–${SUPPORTED_SCHEMA.last}）")
        }

        val profiles = root.optJSONArray("profile").mapObjects { o ->
            ProfileEntity(
                id = o.optLong("id"),
                categoryId = o.optString("categoryId"),
                subTagId = o.optStringOrNull("subTagId"),
                displayName = o.optString("displayName"),
                goalDays = o.optInt("goalDays", Repo.DEFAULT_GOAL_DAYS),
                startedAt = o.optLong("startedAt"),
                endedAt = o.optLongOrNull("endedAt"),
                outcome = o.optString("outcome").ifEmpty { Outcome.ACTIVE },
                endReason = o.optStringOrNull("endReason"),
                createdAt = o.optLong("createdAt"),
                origin = o.optString("origin").ifEmpty { Origin.LOCAL },
                sourceHead = o.optStringOrNull("sourceHead")
            )
        }

        val relapses = root.optJSONArray("relapse").mapObjects { o ->
            RelapseEntity(
                id = o.optLong("id"),
                occurredAt = o.optLong("occurredAt"),
                // 优先还原**导出时那一列的原样字符串**：摘要就是对它算的，
                // 重新拼一遍 JSONArray 有极小概率改动转义，链就会凭空断掉。
                triggerTags = o.optStringOrNull("triggerTagsRaw")
                    ?: o.optJSONArray("triggerTags")?.toString()
                    ?: "[]",
                contextTag = o.optString("contextTag"),
                note = o.optString("note"),
                backfilled = o.optBoolean("backfilled"),
                createdAt = o.optLong("createdAt"),
                profileId = o.optLong("profileId", 1L),
                granularity = o.optString("granularity").ifEmpty { Granularity.EVENT },
                dayKey = o.optStringOrNull("dayKey")
            )
        }

        val urges = root.optJSONArray("urge").mapObjects { o ->
            UrgeEntity(
                id = o.optLong("id"),
                occurredAt = o.optLong("occurredAt"),
                outcome = o.optString("outcome"),
                flowDurationMs = o.optLong("flowDurationMs"),
                typedLine = o.optString("typedLine"),
                quoteId = o.optStringOrNull("quoteId"),
                createdAt = o.optLong("createdAt"),
                profileId = o.optLong("profileId", 1L)
            )
        }

        val journals = root.optJSONArray("journal").mapObjects { o ->
            JournalEntity(
                id = o.optLong("id"),
                dateKey = o.optString("dateKey"),
                dayIndex = o.optLong("dayIndex"),
                content = o.optString("content"),
                sealed = o.optBoolean("sealed", true),
                backfilled = o.optBoolean("backfilled"),
                quotesRead = o.optInt("quotesRead"),
                createdAt = o.optLong("createdAt"),
                profileId = o.optLong("profileId", 1L)
            )
        }

        val chain = root.optJSONArray("integrity").mapObjects { o ->
            IntegrityEntity(
                id = o.optLong("id"),
                recordType = o.optString("recordType"),
                recordId = o.optLong("recordId"),
                prevHash = o.optString("prevHash"),
                hash = o.optString("hash"),
                createdAt = o.optLong("createdAt"),
                payloadVersion = o.optInt("payloadVersion", PayloadVersion.V1)
            )
        }

        val meta = buildMap {
            val obj = root.optJSONObject("meta") ?: JSONObject()
            obj.keys().forEach { key -> put(key, obj.optString(key)) }
        }

        // 数目对不上就是文件被截断了。宁可拒绝，也不要导入半份。
        val counts = root.optJSONObject("counts")
        if (counts != null) {
            listOf(
                "profile" to profiles.size,
                "relapse" to relapses.size,
                "urge" to urges.size,
                "journal" to journals.size,
                "integrity" to chain.size
            ).forEach { (key, actual) ->
                if (counts.has(key) && counts.optInt(key) != actual) {
                    return Result.Failed("文件不完整：$key 声明 ${counts.optInt(key)} 条，实际读到 $actual 条")
                }
            }
        }

        val snapshot = Snapshot(
            exportedAt = root.optLong("exportedAt"),
            profiles = profiles,
            relapses = relapses,
            urges = urges,
            journals = journals,
            chain = chain,
            meta = meta
        )

        ChainAudit.verify(snapshot)?.let { return Result.Failed(it) }
        if (snapshot.profiles.isEmpty() && !snapshot.isEmpty) {
            return Result.Failed("有记录但没有任何档案，这份文件说不清数据属于谁")
        }
        return Result.Ok(snapshot)
    }

    private inline fun <T> JSONArray?.mapObjects(transform: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        val out = ArrayList<T>(length())
        for (i in 0 until length()) {
            val item = optJSONObject(i) ?: continue
            out += transform(item)
        }
        return out
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (isNull(key)) null else optString(key).ifEmpty { null }

    private fun JSONObject.optLongOrNull(key: String): Long? =
        if (isNull(key)) null else optLong(key)
}
