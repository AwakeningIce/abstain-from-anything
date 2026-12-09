package com.sunff.nosemorehealth.data

import android.content.Context
import androidx.room.withTransaction
import com.sunff.nosemorehealth.domain.RiskCalc
import com.sunff.nosemorehealth.domain.RiskProfile
import com.sunff.nosemorehealth.domain.RiskSample
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray

/**
 * 数据访问的唯一入口。
 * 对外的写操作只有三个：记破戒、记欲望、写日志 —— 并且都没有对应的撤销方法。
 */
class Repo(private val db: AppDatabase) {

    private val relapses = db.relapseDao()
    private val urges = db.urgeDao()
    private val journals = db.journalDao()
    private val integrity = db.integrityDao()
    private val meta = db.metaDao()

    val relapseFlow: Flow<List<RelapseEntity>> = relapses.observeAll()
    val journalFlow: Flow<List<JournalEntity>> = journals.observeAll()
    val urgeFlow: Flow<List<UrgeEntity>> = urges.observeAll()

    /** 设置项也走这张库，附带的后果是：设置不会随系统备份离开这台设备。 */
    val settings = SettingsStore(meta)

    suspend fun journalOf(dayIndex: Long): JournalEntity? = journals.byDay(dayIndex)

    suspend fun relapseAll(): List<RelapseEntity> = relapses.all()

    suspend fun urgeAll(): List<UrgeEntity> = urges.all()

    suspend fun journalAll(): List<JournalEntity> = journals.all()

    /** 导出明文快照。只读，不改库。 */
    suspend fun exportJson(): String = Exporter.build(db)

    /**
     * 高危时段画像。破戒记 3 分，欲望事件记 1 分；
     * 已经破戒的那次不再从 urge 表重复计分，否则同一次事件会被算两遍。
     */
    suspend fun riskProfile(): RiskProfile = riskOf(relapses.all(), urges.all())

    /** 纯计算版本：已经拿到列表时不必再查一次库。 */
    fun riskOf(relapseRows: List<RelapseEntity>, urgeRows: List<UrgeEntity>): RiskProfile {
        val samples = buildList {
            relapseRows.forEach { add(RiskSample(it.occurredAt, RiskCalc.RELAPSE_WEIGHT)) }
            urgeRows
                .filter { it.outcome != "RELAPSED" }
                .forEach { add(RiskSample(it.occurredAt, RiskCalc.URGE_WEIGHT)) }
        }
        return RiskCalc.compute(samples)
    }

    /** 第一次打开的时间，作为"最长纪录"的起点。 */
    suspend fun firstOpenAt(): Long {
        meta.get(KEY_FIRST_OPEN)?.toLongOrNull()?.let { return it }
        val now = System.currentTimeMillis()
        meta.put(MetaEntity(KEY_FIRST_OPEN, now.toString()))
        return now
    }

    suspend fun recordRelapse(
        occurredAt: Long,
        triggerTags: List<String>,
        contextTag: String,
        note: String,
        backfilled: Boolean = false
    ): Long = db.withTransaction {
        val now = System.currentTimeMillis()
        val entity = RelapseEntity(
            occurredAt = occurredAt,
            triggerTags = tagsToJson(triggerTags),
            contextTag = contextTag,
            note = note,
            backfilled = backfilled,
            createdAt = now
        )
        val id = relapses.insert(entity)
        appendIntegrity("relapse", id, HashChain.payloadOf(entity.copy(id = id)))
        touchLastSeen(now)
        id
    }

    suspend fun recordUrge(
        occurredAt: Long,
        outcome: String,
        flowDurationMs: Long,
        typedLine: String,
        quoteId: String?
    ): Long = db.withTransaction {
        val now = System.currentTimeMillis()
        val entity = UrgeEntity(
            occurredAt = occurredAt,
            outcome = outcome,
            flowDurationMs = flowDurationMs,
            typedLine = typedLine,
            quoteId = quoteId,
            createdAt = now
        )
        val id = urges.insert(entity)
        appendIntegrity("urge", id, HashChain.payloadOf(entity.copy(id = id)))
        touchLastSeen(now)
        id
    }

    suspend fun recordJournal(
        dateKey: String,
        dayIndex: Long,
        content: String,
        backfilled: Boolean,
        quotesRead: Int
    ): Long = db.withTransaction {
        val now = System.currentTimeMillis()
        val entity = JournalEntity(
            dateKey = dateKey,
            dayIndex = dayIndex,
            content = content,
            sealed = true,
            backfilled = backfilled,
            quotesRead = quotesRead,
            createdAt = now
        )
        val id = journals.insert(entity)
        appendIntegrity("journal", id, HashChain.payloadOf(entity.copy(id = id)))
        touchLastSeen(now)
        id
    }

    private suspend fun appendIntegrity(type: String, recordId: Long, payload: String) {
        val prev = integrity.last()?.hash ?: HashChain.genesis()
        integrity.insert(
            IntegrityEntity(
                recordType = type,
                recordId = recordId,
                prevHash = prev,
                hash = HashChain.link(prev, payload),
                createdAt = System.currentTimeMillis()
            )
        )
    }

    private suspend fun touchLastSeen(now: Long) {
        val last = meta.get(KEY_LAST_SEEN)?.toLongOrNull() ?: 0L
        if (now > last) meta.put(MetaEntity(KEY_LAST_SEEN, now.toString()))
    }

    /**
     * 时间回拨检测：留存"见过的最大时间"，这次的时间比它还早（超过容差）就判定被调过。
     */
    suspend fun isClockTampered(toleranceMs: Long = 5 * 60 * 1000L): Boolean = db.withTransaction {
        val now = System.currentTimeMillis()
        val lastSeen = meta.get(KEY_LAST_SEEN)?.toLongOrNull() ?: 0L
        val tampered = lastSeen > 0 && now + toleranceMs < lastSeen
        if (now > lastSeen) meta.put(MetaEntity(KEY_LAST_SEEN, now.toString()))
        tampered
    }

    /**
     * 校验链：逐条取回原记录，用当前字段重算摘要，与存下的摘要比对。
     */
    suspend fun isChainIntact(): Boolean {
        var prev = HashChain.genesis()
        for (row in integrity.all()) {
            if (row.prevHash != prev) return false
            val payload = when (row.recordType) {
                "relapse" -> relapses.byId(row.recordId)?.let { HashChain.payloadOf(it) }
                "urge" -> urges.byId(row.recordId)?.let { HashChain.payloadOf(it) }
                "journal" -> journals.byId(row.recordId)?.let { HashChain.payloadOf(it) }
                else -> null
            } ?: return false
            if (HashChain.link(prev, payload) != row.hash) return false
            prev = row.hash
        }
        return true
    }

    private fun tagsToJson(tags: List<String>): String {
        val arr = JSONArray()
        tags.forEach { arr.put(it) }
        return arr.toString()
    }

    companion object {
        private const val KEY_FIRST_OPEN = "first_open_at"
        private const val KEY_LAST_SEEN = "last_seen_at"
    }
}

object Graph {
    @Volatile
    private var repo: Repo? = null

    fun repo(context: Context): Repo = repo ?: synchronized(this) {
        repo ?: Repo(AppDatabase.get(context)).also { repo = it }
    }
}

fun parseTags(json: String): List<String> = runCatching {
    val arr = JSONArray(json)
    (0 until arr.length()).map { arr.getString(it) }
}.getOrDefault(emptyList())
