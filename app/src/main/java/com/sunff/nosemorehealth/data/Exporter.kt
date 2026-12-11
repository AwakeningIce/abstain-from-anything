package com.sunff.nosemorehealth.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 明文快照导出。
 *
 * 存在的理由很简单：这个 app 不允许系统备份（allowBackup=false），release 版连
 * adb 都读不到私有目录 —— 也就是说，手机丢了、刷机了、误卸载了，数据就是一次性消失，
 * 没有任何挽回余地。所以"能导出一份"不是附加功能，是这套设计的前提条件。
 *
 * 同时它只做导出，不做恢复：恢复要处理哈希链跨设备重建的问题，
 * 而现在没有比"看得见、拿得走"更急的需求。
 */
object Exporter {

    const val SCHEMA = 3

    private val FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    fun fileName(now: Long = System.currentTimeMillis()): String {
        val d = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
        return "nsmh-%04d%02d%02d.json".format(d.year, d.monthValue, d.dayOfMonth)
    }

    suspend fun build(db: AppDatabase): String {
        val profiles = db.profileDao().all()
        val relapses = db.relapseDao().all()
        val urges = db.urgeDao().all()
        val journals = db.journalDao().all()
        val chain = db.integrityDao().all()
        val metas = db.metaDao().all()

        val now = System.currentTimeMillis()
        val root = JSONObject()

        root.put("app", "NSMH")
        root.put("schemaVersion", SCHEMA)
        root.put("exportedAt", now)
        root.put("exportedAtLocal", readable(now))
        root.put(
            "note",
            "明文快照，只用于人工留底，不是同步。里面是完整内容，别放在会被云同步或备份的目录。"
        )

        root.put(
            "counts",
            JSONObject().apply {
                put("profile", profiles.size)
                put("relapse", relapses.size)
                put("urge", urges.size)
                put("journal", journals.size)
                put("integrity", chain.size)
            }
        )

        root.put(
            "profile",
            JSONArray().apply {
                profiles.forEach { p ->
                    put(
                        JSONObject().apply {
                            put("id", p.id)
                            put("categoryId", p.categoryId)
                            put("subTagId", p.subTagId ?: JSONObject.NULL)
                            put("displayName", p.displayName)
                            put("goalDays", p.goalDays)
                            put("startedAt", p.startedAt)
                            put("startedAtLocal", readable(p.startedAt))
                            put("endedAt", p.endedAt ?: JSONObject.NULL)
                            put("outcome", p.outcome)
                            put("endReason", p.endReason ?: JSONObject.NULL)
                            put("createdAt", p.createdAt)
                            put("origin", p.origin)
                            put("sourceHead", p.sourceHead ?: JSONObject.NULL)
                        }
                    )
                }
            }
        )

        root.put(
            "relapse",
            JSONArray().apply {
                relapses.forEach { r ->
                    put(
                        JSONObject().apply {
                            put("id", r.id)
                            put("occurredAt", r.occurredAt)
                            put("occurredAtLocal", readable(r.occurredAt))
                            put("triggerTags", JSONArray(parseTags(r.triggerTags)))
                            // 原样字符串也存一份：导入时按它还原，摘要才不会因为重新拼 JSON 而变。
                            put("triggerTagsRaw", r.triggerTags)
                            put("contextTag", r.contextTag)
                            put("note", r.note)
                            put("backfilled", r.backfilled)
                            put("createdAt", r.createdAt)
                            put("profileId", r.profileId)
                            put("granularity", r.granularity)
                            put("dayKey", r.dayKey ?: JSONObject.NULL)
                        }
                    )
                }
            }
        )

        root.put(
            "urge",
            JSONArray().apply {
                urges.forEach { u ->
                    put(
                        JSONObject().apply {
                            put("id", u.id)
                            put("occurredAt", u.occurredAt)
                            put("occurredAtLocal", readable(u.occurredAt))
                            put("outcome", u.outcome)
                            put("flowDurationMs", u.flowDurationMs)
                            put("typedLine", u.typedLine)
                            put("quoteId", u.quoteId ?: JSONObject.NULL)
                            // createdAt 在链摘要里（`payloadOf(UrgeEntity)`）。
                            // 漏掉它，导入时 `optLong` 读成 0，摘要必然对不上 ——
                            // 只要这一段有过一次「我有点想」，文件就再也导不回来。
                            put("createdAt", u.createdAt)
                            put("profileId", u.profileId)
                        }
                    )
                }
            }
        )

        root.put(
            "journal",
            JSONArray().apply {
                journals.forEach { j ->
                    put(
                        JSONObject().apply {
                            put("id", j.id)
                            put("dateKey", j.dateKey)
                            put("dayIndex", j.dayIndex)
                            put("content", j.content)
                            put("sealed", j.sealed)
                            put("backfilled", j.backfilled)
                            put("quotesRead", j.quotesRead)
                            // 同上：日记的 createdAt 也在摘要里，漏了就是「有日记就导不回来」。
                            put("createdAt", j.createdAt)
                            put("profileId", j.profileId)
                        }
                    )
                }
            }
        )

        // 链只作留证：本机的链是"这台设备上这一串写入"的指纹，
        // 换台设备重建时 id 会变，链本来就不可能续上。
        root.put(
            "integrity",
            JSONArray().apply {
                chain.forEach { c ->
                    put(
                        JSONObject().apply {
                            put("id", c.id)
                            put("recordType", c.recordType)
                            put("recordId", c.recordId)
                            put("prevHash", c.prevHash)
                            put("hash", c.hash)
                            put("createdAt", c.createdAt)
                            put("payloadVersion", c.payloadVersion)
                        }
                    )
                }
            }
        )

        root.put(
            "meta",
            JSONObject().apply {
                metas.forEach { m -> put(m.key, m.value) }
            }
        )

        return root.toString(2)
    }

    private fun readable(ms: Long): String =
        Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(FMT)
}
