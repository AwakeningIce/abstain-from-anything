package com.sunff.nosemorehealth.data

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.sunff.nosemorehealth.domain.DayCut
import com.sunff.nosemorehealth.domain.RiskCalc
import com.sunff.nosemorehealth.domain.RiskProfile
import com.sunff.nosemorehealth.domain.RiskSample
import com.sunff.nosemorehealth.domain.TrackCalc
import com.sunff.nosemorehealth.domain.TrackStats
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray

/**
 * 数据访问的唯一入口。
 * 对外的改动只有四件：记破戒、**改破戒的发生时刻**、记欲望、写日志 ——
 * 后三件与正文相关的都不可撤销；改时刻是唯一的"更正"，并且会在链上留一条记录。
 *
 * v2 起所有记录都挂在一条「档案」上：换类目不是切换视图，而是结束一段、开始一段。
 */
class Repo(private val db: AppDatabase) {

    private val profiles = db.profileDao()
    private val relapses = db.relapseDao()
    private val urges = db.urgeDao()
    private val journals = db.journalDao()
    private val integrity = db.integrityDao()
    private val meta = db.metaDao()
    private val categoryEvents = db.categoryEventDao()

    val relapseFlow: Flow<List<RelapseEntity>> = relapses.observeAll()
    val journalFlow: Flow<List<JournalEntity>> = journals.observeAll()
    val urgeFlow: Flow<List<UrgeEntity>> = urges.observeAll()
    val profileFlow: Flow<ProfileEntity?> = profiles.observeActive()
    val profilesFlow: Flow<List<ProfileEntity>> = profiles.observeAll()

    /** 只要当前这一段档案的数据。换过类目之后，旧档案的记录不能漏进首页和统计。 */
    fun relapsesOf(profileId: Long): Flow<List<RelapseEntity>> = relapses.observeOf(profileId)

    fun journalsOf(profileId: Long): Flow<List<JournalEntity>> = journals.observeOf(profileId)

    /** 设置项也走这张库，附带的后果是：设置不会随系统备份离开这台设备。 */
    val settings = SettingsStore(meta)

    suspend fun journalOf(dayIndex: Long): JournalEntity? = journals.byDay(dayIndex)

    suspend fun relapseAll(): List<RelapseEntity> = relapses.all()

    suspend fun urgeAll(): List<UrgeEntity> = urges.all()

    suspend fun journalAll(): List<JournalEntity> = journals.all()

    suspend fun profileAll(): List<ProfileEntity> = profiles.all()

    suspend fun profileById(id: Long): ProfileEntity? = profiles.byId(id)

    /**
     * 当前档案。没有就开一条「戒色」——保证任何写入都有归属，
     * 也让 M1 阶段（还没有选类目界面）的行为与 v1 完全一致。
     */
    suspend fun currentProfile(): ProfileEntity = db.withTransaction {
        profiles.active()?.let { return@withTransaction it }

        val now = System.currentTimeMillis()
        val draft = ProfileEntity(
            categoryId = "porn",
            subTagId = null,
            displayName = "戒色",
            goalDays = DEFAULT_GOAL_DAYS,
            startedAt = firstOpenAt(),
            createdAt = now
        )
        val id = profiles.insert(draft)
        val saved = draft.copy(id = id)
        appendIntegrity("profile", id, HashChain.payloadOfProfile(saved))
        meta.put(MetaEntity(KEY_CURRENT_PROFILE, id.toString()))
        saved
    }

    suspend fun currentProfileId(): Long = currentProfile().id

    /**
     * 结束档案。必须写理由（哪怕一句），且只能结束一次 —— `endedAt IS NULL` 是那道锁。
     * 结束后档案永久留在列表里，显示"未成功"：放弃本身也是一条该被记下的数据。
     */
    suspend fun endProfile(
        profileId: Long,
        reason: String,
        outcome: String = Outcome.ENDED,
        endedAt: Long = System.currentTimeMillis()
    ): Boolean {
        val changed = profiles.close(profileId, endedAt, outcome, reason.trim().ifBlank { null })
        if (changed > 0) meta.put(MetaEntity(KEY_CURRENT_PROFILE, ""))
        return changed > 0
    }

    /** 达标只留一个标记，不结束档案 —— 达成后仍然继续累积。 */
    suspend fun markAchieved(profileId: Long): Boolean =
        profiles.markAchieved(profileId, Outcome.ACHIEVED) > 0

    /**
     * 开一段新档案。已有进行中的档案时返回 null —— 不自动替用户结束上一段，
     * 因为结束必须带理由，那是「我放弃了」这条数据本身。
     *
     * 开档本身也进链：`startedAt` / `goalDays` 定型后不可改，改了就等于凭空多出天数
     * 或把 90 天换成 30 天。
     */
    suspend fun startProfile(
        categoryId: String,
        subTagId: String?,
        displayName: String,
        goalDays: Int,
        startedAt: Long = System.currentTimeMillis()
    ): ProfileEntity? = db.withTransaction {
        if (profiles.active() != null) return@withTransaction null

        val draft = ProfileEntity(
            categoryId = categoryId,
            subTagId = subTagId,
            displayName = displayName,
            goalDays = goalDays,
            startedAt = startedAt,
            createdAt = System.currentTimeMillis()
        )
        val id = profiles.insert(draft)
        val saved = draft.copy(id = id)
        appendIntegrity("profile", id, HashChain.payloadOfProfile(saved))
        meta.put(MetaEntity(KEY_CURRENT_PROFILE, id.toString()))
        saved
    }

    /**
     * 单个档案的统计。已结束的档案以 `endedAt` 为「今天」，
     * 否则热力图会一直往右长，看起来像那段还在继续。
     */
    suspend fun statsOf(profile: ProfileEntity, today: Long = DayCut.todayIndex()): TrackStats {
        val startDay = DayCut.dayIndexOf(profile.startedAt)
        val endDay = profile.endedAt?.let { DayCut.dayIndexOf(it) } ?: today
        return TrackCalc.compute(
            relapseDayIndexes = relapses.allOf(profile.id).map { DayCut.dayIndexOf(it.occurredAt) },
            firstOpenDay = startDay,
            journalDayIndexes = journals.allOf(profile.id).map { it.dayIndex }.toSet(),
            today = endDay,
            journalEnabled = true
        )
    }

    /** 导出明文快照。只读，不改库。 */
    suspend fun exportJson(): String = Exporter.build(db)

    /**
     * 把一份校验过的快照收进来。
     *
     * 两条路，判据只有一条：**库里有没有数据**。
     *
     * - 空库 → `RESTORE`：id 原样写回，链原样续上。换机时天数接着算，
     *   设置也一起回来（否则重配一遍闹钟这件事会让人放弃恢复）。
     * - 已有数据 → `HISTORY`：全部重新编号、全部封存成只读历史，现有档案一条不动。
     *   明细不进本机链（见 `HashChain.payloadOfImport` 的理由），只在链上钉一条导入记录。
     *
     * 无论哪条路，写完都再算一次链；算不过就抛异常，Room 会把整笔事务回滚。
     * "导入了一半"比"没导入"更糟 —— 那是一个既不是旧库也不是新库的东西。
     */
    suspend fun importSnapshot(snapshot: Snapshot): ImportReport = db.withTransaction {
        val empty = !hasAnyData()

        val report = if (empty) restoreSnapshot(snapshot) else appendAsHistory(snapshot)
        if (!isChainIntact()) error("导入后记录链校验没通过，已整笔回滚，库没有变")
        report
    }

    /** 库里有没有任何东西。导入走哪条路、界面上说哪套话，都看这个。 */
    suspend fun hasAnyData(): Boolean =
        profiles.all().isNotEmpty() ||
            relapses.all().isNotEmpty() ||
            urges.all().isNotEmpty() ||
            journals.all().isNotEmpty() ||
            integrity.all().isNotEmpty()

    private suspend fun restoreSnapshot(s: Snapshot): ImportReport {
        val head = s.head
        // 档案先落，id 原样 —— 档案摘要里含 id，改了 id 这条链就废了。
        s.profiles.forEach { profiles.insert(it.copy(origin = Origin.IMPORT, sourceHead = head)) }
        s.relapses.forEach { relapses.insert(it) }
        s.urges.forEach { urges.insert(it) }
        s.journals.forEach { journals.insert(it) }
        s.chain.forEach { integrity.insert(it) }

        SettingKeys.ALL.forEach { key -> s.meta[key]?.let { meta.put(MetaEntity(key, it)) } }
        s.meta[KEY_FIRST_OPEN]?.let { meta.put(MetaEntity(KEY_FIRST_OPEN, it)) }
        // 恢复完就是"用过的库"，不该再走一遍首次说明。
        meta.put(MetaEntity(SettingKeys.ONBOARDED, "true"))
        // last_seen_at 故意不恢复：那是"这台设备见过的时间"，抄过来会触发自家的回拨检测。
        val open = s.profiles.filter { it.endedAt == null }.maxByOrNull { it.startedAt }
        meta.put(MetaEntity(KEY_CURRENT_PROFILE, open?.id?.toString() ?: ""))

        return ImportReport(
            mode = ImportMode.RESTORE,
            profiles = s.profiles.size,
            relapses = s.relapses.size,
            urges = s.urges.size,
            journals = s.journals.size,
            sealedProfiles = 0,
            head = head
        )
    }

    private suspend fun appendAsHistory(s: Snapshot): ImportReport {
        val head = s.head
        // 导出那一刻就是这份数据"最后一次为真"的时刻。用现在的时间封存，
        // 会让一段两年前的档案看起来昨天才结束。
        val sealAt = if (s.exportedAt > 0L) s.exportedAt else System.currentTimeMillis()
        var sealed = 0

        val idMap = HashMap<Long, Long>()
        s.profiles.sortedBy { it.id }.forEach { p ->
            val openInSource = p.endedAt == null
            if (openInSource) sealed++
            val draft = p.copy(
                id = 0L,
                endedAt = p.endedAt ?: sealAt,
                endReason = p.endReason ?: if (openInSource) IMPORT_SEAL_REASON else null,
                origin = Origin.IMPORT,
                sourceHead = head
            )
            idMap[p.id] = profiles.insert(draft)
        }

        fun map(profileId: Long): Long =
            idMap[profileId] ?: error("文件里有一条记录挂在不存在的档案 $profileId 上")

        s.relapses.forEach { relapses.insert(it.copy(id = 0L, profileId = map(it.profileId))) }
        s.urges.forEach { urges.insert(it.copy(id = 0L, profileId = map(it.profileId))) }
        s.journals.forEach { journals.insert(it.copy(id = 0L, profileId = map(it.profileId))) }

        appendImportRecord(head)

        return ImportReport(
            mode = ImportMode.HISTORY,
            profiles = s.profiles.size,
            relapses = s.relapses.size,
            urges = s.urges.size,
            journals = s.journals.size,
            sealedProfiles = sealed,
            head = head
        )
    }

    private suspend fun appendImportRecord(sourceHead: String) {
        val prev = integrity.last()?.hash ?: HashChain.genesis()
        val at = System.currentTimeMillis()
        integrity.insert(
            IntegrityEntity(
                recordType = ChainTypes.IMPORT + sourceHead,
                recordId = 0L,
                prevHash = prev,
                hash = HashChain.link(prev, HashChain.payloadOfImport(sourceHead, at)),
                createdAt = at,
                payloadVersion = PayloadVersion.V2
            )
        )
    }

    /**
     * 高危时段画像。破戒记 3 分，欲望事件记 1 分；
     * 已经破戒的那次不再从 urge 表重复计分，否则同一次事件会被算两遍。
     */
    suspend fun riskProfile(): RiskProfile = riskOf(relapses.all(), urges.all())

    /**
     * 按类目取画像：同一类目下所有档案的事件都参与（换档案不必重新冷启动），
     * 但统计页仍然只看当前档案。参考 `RiskCalc` 的置信度门槛。
     */
    suspend fun riskProfileOfCategory(categoryId: String): RiskProfile =
        riskOf(categoryEvents.relapsesOfCategory(categoryId), categoryEvents.urgesOfCategory(categoryId))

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

    /**
     * 记一次破戒。`granularity = daily` 时必须给 `dayKey`（切日后的 yyyy-MM-dd），
     * 否则唯一索引拦不住同一天记第二次。
     */
    suspend fun recordRelapse(
        occurredAt: Long,
        triggerTags: List<String>,
        contextTag: String,
        note: String,
        backfilled: Boolean = false,
        granularity: String = Granularity.EVENT,
        dayKey: String? = null
    ): Long = db.withTransaction {
        val now = System.currentTimeMillis()
        val profileId = currentProfile().id
        val entity = RelapseEntity(
            occurredAt = occurredAt,
            triggerTags = tagsToJson(triggerTags),
            contextTag = contextTag,
            note = note,
            backfilled = backfilled,
            createdAt = now,
            profileId = profileId,
            granularity = granularity,
            dayKey = if (granularity == Granularity.DAILY) dayKey else null
        )
        val id = relapses.insert(entity)
        appendIntegrity("relapse", id, HashChain.payloadOf(entity.copy(id = id)))
        touchLastSeen(now)
        id
    }

    /**
     * 日结类目（戒手机这类）记一次「今天失控了」。
     *
     * 一天最多一条，由 `(profileId, dayKey)` 唯一索引兜底；这里先查一次只是为了
     * 把「已经记过」变成返回值而不是异常。**不覆盖、不合并**：记过的就是记过的。
     *
     * 语义上它和事件级破戒是同一种东西，只是粒度是天，所以仍然落 `relapse` 表 ——
     * 一套记录、一套统计、一条链、一份导出。
     */
    suspend fun recordDailyLapse(
        triggerTags: List<String>,
        contextTag: String,
        note: String,
        occurredAt: Long = System.currentTimeMillis()
    ): Long? = db.withTransaction {
        val now = System.currentTimeMillis()
        val profile = currentProfile()
        val dayKey = DayCut.dateKeyOf(occurredAt)
        if (relapses.byDayKey(profile.id, dayKey) != null) return@withTransaction null

        val entity = RelapseEntity(
            occurredAt = occurredAt,
            triggerTags = tagsToJson(triggerTags),
            contextTag = contextTag,
            note = note,
            backfilled = false,
            createdAt = now,
            profileId = profile.id,
            granularity = Granularity.DAILY,
            dayKey = dayKey
        )
        val id = try {
            relapses.insert(entity)
        } catch (_: SQLiteConstraintException) {
            return@withTransaction null
        }
        appendIntegrity("relapse", id, HashChain.payloadOf(entity.copy(id = id)))
        touchLastSeen(now)
        id
    }

    /**
     * 改一条破戒记录的发生时间。返回是否真的改了。
     *
     * 窗口是**最近 3 天（含今天）**，且不早于「装上那天」。3 天够覆盖真会犯的错
     * ——记完发现日期不对、昨晚那次记成了今天；再往前就是擦历史了，那不是修正，是改成绩。
     * 上限永远是「现在」，记不出未来。
     *
     * 改日期会让天数、最长、近 30 天、热力图跟着重算 —— 这些值本来就没有单独存，
     * 全都是从 `occurredAt` 现算的，所以这里不需要"同步"任何东西。
     *
     * 正文、标签、地点一个字都不动；库里只有 `UPDATE relapse SET occurredAt` 这一条更新通道。
     * 改完追加一条 `relapse-time` 更正进链 —— 原插入条目的摘要按当时那一刻算的，
     * 不留下这条更正，链就会被判成"被数据库层面改过"。
     */
    suspend fun amendRelapseTime(id: Long, requestedAt: Long): Boolean = db.withTransaction {
        val row = relapses.byId(id) ?: return@withTransaction false
        if (row.granularity != Granularity.EVENT) return@withTransaction false

        val now = System.currentTimeMillis()
        val today = DayCut.todayIndex()
        val firstOpenAt = profiles.byId(row.profileId)?.startedAt ?: row.createdAt
        val earliest = DayCut.amendableFromDay(today, firstOpenAt)
        // 记录本身已经在窗口外：不给改，否则等于把历史挪到现在。
        if (DayCut.dayIndexOf(row.occurredAt) < earliest) return@withTransaction false

        val lower = DayCut.startMillisOf(earliest)
        val upper = minOf(DayCut.startMillisOf(today + 1) - 1, now)
        if (upper <= lower) return@withTransaction false
        val at = requestedAt.coerceIn(lower, upper)
        if (at == row.occurredAt) return@withTransaction false

        if (relapses.updateOccurredAt(id, at) == 0) return@withTransaction false

        appendIntegrity(
            type = RelapseTimeEdit.typeOf(row.occurredAt, at, now),
            recordId = id,
            payload = HashChain.payloadOfRelapseTime(id, row.occurredAt, at, now),
            at = now
        )
        true
    }

    /**
     * 哪些破戒记录被改过**日期**（不是同一夜里的时刻微调）。
     *
     * 时间线靠它打上「改期」标记 —— 改了账就得留痕，不然翻旧账时分不清
     * 「当时记的」和「后来改的」。只读链，不动任何数据。
     */
    suspend fun dayAmendedIds(): Set<Long> {
        val out = HashSet<Long>()
        integrity.all().forEach { row ->
            val edit = RelapseTimeEdit.parse(row.recordType) ?: return@forEach
            if (RelapseTimeEdit.movesDay(edit.first, edit.second)) out += row.recordId
        }
        return out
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
            createdAt = now,
            profileId = currentProfile().id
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
            createdAt = now,
            profileId = currentProfile().id
        )
        val id = journals.insert(entity)
        appendIntegrity("journal", id, HashChain.payloadOf(entity.copy(id = id)))
        touchLastSeen(now)
        id
    }

    private suspend fun appendIntegrity(
        type: String,
        recordId: Long,
        payload: String,
        /** 与 payload 里用的时刻**必须是同一个值**，差一毫秒摘要就对不上。 */
        at: Long = System.currentTimeMillis()
    ) {
        val prev = integrity.last()?.hash ?: HashChain.genesis()
        integrity.insert(
            IntegrityEntity(
                recordType = type,
                recordId = recordId,
                prevHash = prev,
                hash = HashChain.link(prev, payload),
                createdAt = at,
                payloadVersion = PayloadVersion.V2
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
     * 校验链：逐条取回原记录，按**它自己写入时的格式版本**重算摘要，再与存下的摘要比对。
     *
     * v1 的老记录在迁移后被补了 `profileId = 1` 等默认值，如果统一用 v2 规则重算，
     * 一条本来完好的历史链会"看起来断了"——所以版本分派不是洁癖，是迁移能不能验收的前提。
     */
    suspend fun isChainIntact(): Boolean {
        val chain = integrity.all()
        // 改过时间的记录：库里是新时刻，链按当初那一刻算过 —— 先还原，否则合法更正要被误判。
        val replay = occurredAtReplayOf(chain)
        var prev = HashChain.genesis()
        for (row in chain) {
            if (row.prevHash != prev) return false
            val payload = when {
                row.recordType.startsWith(ChainTypes.MIGRATION) -> {
                    val (from, to) = parseMigration(row.recordType) ?: return false
                    HashChain.payloadOfMigration(from, to, row.createdAt)
                }
                row.recordType.startsWith(ChainTypes.IMPORT) -> {
                    val head = row.recordType.removePrefix(ChainTypes.IMPORT)
                    if (head.length != 64) return false
                    HashChain.payloadOfImport(head, row.createdAt)
                }
                row.recordType.startsWith(ChainTypes.RELAPSE_TIME) -> {
                    val (from, to, at) = RelapseTimeEdit.parse(row.recordType) ?: return false
                    HashChain.payloadOfRelapseTime(row.recordId, from, to, at)
                }
                row.recordType == "profile" ->
                    profiles.byId(row.recordId)?.let { HashChain.payloadOfProfile(it) }
                row.recordType == "relapse" -> {
                    val relapse = relapses.byId(row.recordId) ?: return false
                    val seen = replay[relapse.id]
                    // 有更正，库里的时刻却不等于最后一次更正的结果 —— 绕开链改过。
                    if (seen != null && relapse.occurredAt != seen.latestAt) return false
                    HashChain.payloadOf(
                        relapse.copy(occurredAt = seen?.originalAt ?: relapse.occurredAt),
                        row.payloadVersion
                    )
                }
                row.recordType == "urge" ->
                    urges.byId(row.recordId)?.let { HashChain.payloadOf(it, row.payloadVersion) }
                row.recordType == "journal" ->
                    journals.byId(row.recordId)?.let { HashChain.payloadOf(it, row.payloadVersion) }
                else -> null
            } ?: return false
            if (HashChain.link(prev, payload) != row.hash) return false
            prev = row.hash
        }
        return true
    }

    private fun parseMigration(type: String): Pair<Int, Int>? {
        val body = type.removePrefix(ChainTypes.MIGRATION)
        val parts = body.split(">")
        if (parts.size != 2) return null
        return parts[0].toIntOrNull()?.let { from -> parts[1].toIntOrNull()?.let { to -> from to to } }
    }

    private fun tagsToJson(tags: List<String>): String {
        val arr = JSONArray()
        tags.forEach { arr.put(it) }
        return arr.toString()
    }

    companion object {
        private const val KEY_FIRST_OPEN = "first_open_at"
        private const val KEY_LAST_SEEN = "last_seen_at"
        private const val KEY_CURRENT_PROFILE = "current_profile_id"
        const val DEFAULT_GOAL_DAYS = 90

        /** 历史导入时，原本还在进行的那一段被封存的理由。 */
        const val IMPORT_SEAL_REASON = "从备份导入：这一段在导出时还在进行，按导出时间封存"
    }
}

/** 导入模式。空库是恢复，已有数据是只读历史 —— 判据只有这一条。 */
object ImportMode {
    const val RESTORE = "restore"
    const val HISTORY = "history"
}

data class ImportReport(
    val mode: String,
    val profiles: Int,
    val relapses: Int,
    val urges: Int,
    val journals: Int,
    /** 因为库里已有数据、被按导出时间封存的档案数。 */
    val sealedProfiles: Int,
    val head: String
) {
    val isRestore: Boolean get() = mode == ImportMode.RESTORE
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
