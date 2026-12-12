package com.sunff.nosemorehealth.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * 导入前的审计。这里每一条都对应一种真实的坏文件：
 * 改过一个字、删掉一条、删掉整段链、把记录挪到别的档案下。
 *
 * 它必须"宁可拒绝"：放过一份改过的备份，等于给作弊开一个后门；
 * 拒绝一份好备份，用户只是多试一次。
 */
class ChainAuditTest {

    private val profile = ProfileEntity(
        id = 1L,
        categoryId = "porn",
        subTagId = null,
        displayName = "戒色",
        goalDays = 90,
        startedAt = 1_000L,
        endedAt = null,
        outcome = Outcome.ACTIVE,
        endReason = null,
        createdAt = 2_000L
    )

    private val relapse = RelapseEntity(
        id = 1L,
        occurredAt = 5_000L,
        triggerTags = "[\"无聊\"]",
        contextTag = "床上",
        note = "原本写的内容",
        backfilled = false,
        createdAt = 6_000L,
        profileId = 1L
    )

    private val journal = JournalEntity(
        id = 1L,
        dateKey = "2026-12-09",
        dayIndex = 100L,
        content = "今天还好",
        sealed = true,
        backfilled = false,
        quotesRead = 2,
        createdAt = 7_000L,
        profileId = 1L
    )

    /** 按应用的写入顺序拼一条真链：迁移 → 档案 → 破戒 → 日志。 */
    private fun snapshot(
        relapseRow: RelapseEntity = relapse,
        chain: List<IntegrityEntity>? = null,
        profiles: List<ProfileEntity> = listOf(profile)
    ): Snapshot {
        val built = chain ?: buildChain(profiles, listOf(relapseRow), listOf(journal))
        return Snapshot(
            exportedAt = 9_000L,
            profiles = profiles,
            relapses = listOf(relapseRow),
            urges = emptyList(),
            journals = listOf(journal),
            chain = built,
            meta = emptyMap()
        )
    }

    private fun buildChain(
        profiles: List<ProfileEntity>,
        relapses: List<RelapseEntity>,
        journals: List<JournalEntity>
    ): List<IntegrityEntity> {
        var prev = HashChain.genesis()
        var id = 0L
        val out = ArrayList<IntegrityEntity>()

        fun append(type: String, recordId: Long, payload: String, at: Long) {
            val hash = HashChain.link(prev, payload)
            out += IntegrityEntity(
                id = ++id,
                recordType = type,
                recordId = recordId,
                prevHash = prev,
                hash = hash,
                createdAt = at,
                payloadVersion = PayloadVersion.V2
            )
            prev = hash
        }

        append("${ChainTypes.MIGRATION}1>2", 0L, HashChain.payloadOfMigration(1, 2, 1_500L), 1_500L)
        profiles.forEach { append("profile", it.id, HashChain.payloadOfProfile(it), 2_000L) }
        relapses.forEach { append("relapse", it.id, HashChain.payloadOf(it), 6_000L) }
        journals.forEach { append("journal", it.id, HashChain.payloadOf(it), 7_000L) }
        return out
    }

    @Test
    fun `完整快照通过审计`() {
        assertNull(ChainAudit.verify(snapshot()))
    }

    @Test
    fun `改一个字的备注会被发现`() {
        val tampered = relapse.copy(note = "改过的内容")
        // 链是按**原记录**算的，数据换成改过的 —— 这正是"用 SQL 改了库"的样子
        val reason = ChainAudit.verify(
            snapshot(relapseRow = tampered, chain = buildChain(listOf(profile), listOf(relapse), listOf(journal)))
        )
        assertNotNull(reason)
        // 链记录里存的是原摘要，用改过的内容重算必然对不上
        assertEquals("第 3 条链记录的内容与摘要不符：relapse #1", reason)
    }

    @Test
    fun `删掉一条链记录会被发现`() {
        val cut = buildChain(listOf(profile), listOf(relapse), listOf(journal)).filterNot { it.recordType == "relapse" }
        val reason = ChainAudit.verify(snapshot(chain = cut))
        assertNotNull(reason)
    }

    @Test
    fun `删掉整段链会被发现`() {
        val reason = ChainAudit.verify(snapshot(chain = emptyList()))
        assertNotNull(reason)
        assertEquals("有 3 条记录不在链上（比如 profile:1），无法证明没被改过", reason)
    }

    @Test
    fun `改掉接缝的 prevHash 会被发现`() {
        val broken = buildChain(listOf(profile), listOf(relapse), listOf(journal)).toMutableList()
        val row = broken[2]
        broken[2] = row.copy(prevHash = HashChain.genesis())
        assertNotNull(ChainAudit.verify(snapshot(chain = broken)))
    }

    @Test
    fun `重复的记录 id 会被拒绝`() {
        val doubled = listOf(relapse, relapse.copy(occurredAt = 8_000L))
        val s = Snapshot(
            exportedAt = 9_000L,
            profiles = listOf(profile),
            relapses = doubled,
            urges = emptyList(),
            journals = listOf(journal),
            chain = buildChain(listOf(profile), listOf(relapse), listOf(journal)),
            meta = emptyMap()
        )
        assertNotNull(ChainAudit.verify(s))
    }

    @Test
    fun `导入记录本身也能被校验`() {
        val head = HashChain.sha256("上辈子的链头")
        val withImport = sealWith(
            buildChain(listOf(profile), listOf(relapse), listOf(journal)),
            head,
            8_500L
        )
        assertNull(ChainAudit.verify(snapshot(chain = withImport)))
    }

    /**
     * 同一份备份被导入两次，库里会有两条一模一样的 `import:<链头>`。
     * 那是真实发生过两次的导入，不是伪造 —— 这种库导出之后还必须过得了审计，
     * 否则"多导了一次"会把整份数据变成再也导不出去的死数据。
     */
    @Test
    fun `同一份备份导入两次之后仍然可审计`() {
        val head = HashChain.sha256("上辈子的链头")
        val twice = sealWith(sealWith(buildChain(listOf(profile), listOf(relapse), listOf(journal)), head, 8_500L), head, 9_500L)
        assertNull(ChainAudit.verify(snapshot(chain = twice)))
    }

    /**
     * 只读导入的明细刻意不上链（id 重映射后摘要必然不同），链上只留一条封条。
     * 这种库导出之后再导入，必须还能通过审计 —— 否则"导入过一次"就等于
     * "从此备份再也恢复不了"，那是比作弊更糟的坏事。
     */
    @Test
    fun `导入进来的只读历史，整份导出之后仍然可审计`() {
        val head = HashChain.sha256("上辈子的链头")
        val importedProfile = profile.copy(
            id = 2L,
            endedAt = 5_500L,
            outcome = Outcome.ENDED,
            origin = Origin.IMPORT,
            sourceHead = head
        )
        val importedRelapse = relapse.copy(id = 2L, profileId = 2L)

        val chain = sealWith(
            buildChain(listOf(profile), listOf(relapse), emptyList()),
            head,
            8_500L
        )
        val s = snapshotOf(
            profiles = listOf(profile, importedProfile),
            relapses = listOf(relapse, importedRelapse),
            chain = chain
        )
        assertNull(ChainAudit.verify(s))
    }

    /** 不能拿"我导入过东西"当挡箭牌，把本机档案的链记录删掉。 */
    @Test
    fun `本机档案的链记录被删掉，不能用导入封条糊过去`() {
        val head = HashChain.sha256("上辈子的链头")
        val importedProfile = profile.copy(
            id = 2L,
            endedAt = 5_500L,
            outcome = Outcome.ENDED,
            origin = Origin.IMPORT,
            sourceHead = head
        )
        val importedRelapse = relapse.copy(id = 2L, profileId = 2L)

        // 一份"从没给档案 #1 记过链"的文件，末尾钉一条导入封条
        val chain = sealWith(
            buildChain(emptyList(), listOf(relapse), emptyList()),
            head,
            8_500L
        )
        val reason = ChainAudit.verify(
            snapshotOf(
                profiles = listOf(profile, importedProfile),
                relapses = listOf(relapse, importedRelapse),
                chain = chain
            )
        )
        assertEquals("档案 #1 不在链上，也不是从备份导入的：这一条来路不明", reason)
    }

    /** 明细跟着档案走：档案还在链上，明细却不在，就是来路不明。 */
    @Test
    fun `档案在链上而明细不在链上，同样会被拦下`() {
        val head = HashChain.sha256("上辈子的链头")
        val chain = sealWith(
            buildChain(listOf(profile), emptyList(), emptyList()),
            head,
            8_500L
        )
        val reason = ChainAudit.verify(snapshot(chain = chain))
        assertEquals("破戒记录 #1 不在链上，但它所属的档案在链上：这一条来路不明", reason)
    }

    /** 在链尾追加一条改时间更正，模拟 `Repo.amendRelapseTime` 写下的那一条。 */
    private fun withEdit(
        base: List<IntegrityEntity>,
        fromAt: Long,
        toAt: Long,
        at: Long,
        recordId: Long = relapse.id
    ): List<IntegrityEntity> {
        val prev = base.last().hash
        val hash = HashChain.link(prev, HashChain.payloadOfRelapseTime(recordId, fromAt, toAt, at))
        return base + IntegrityEntity(
            id = base.size + 1L,
            recordType = RelapseTimeEdit.typeOf(fromAt, toAt, at),
            recordId = recordId,
            prevHash = prev,
            hash = hash,
            createdAt = at,
            payloadVersion = PayloadVersion.V2
        )
    }

    /**
     * 改时间是**合法操作**，链必须认。原插入条目按 5_000 算的摘要，
     * 库里存的是 8_000 —— 校验要从更正条目里把最初的时刻还原出来才不会误判。
     */
    @Test
    fun `改过发生时刻的记录仍然可审计`() {
        val chain = withEdit(
            buildChain(listOf(profile), listOf(relapse), listOf(journal)),
            5_000L, 8_000L, 9_500L
        )
        assertNull(ChainAudit.verify(snapshot(relapseRow = relapse.copy(occurredAt = 8_000L), chain = chain)))
    }

    /** 改多次也一样：最早那条更正的 from 才是当初写下的值。 */
    @Test
    fun `改过两次时间仍然可审计`() {
        val chain = withEdit(
            withEdit(buildChain(listOf(profile), listOf(relapse), listOf(journal)), 5_000L, 8_000L, 9_500L),
            8_000L, 9_000L, 9_600L
        )
        assertNull(ChainAudit.verify(snapshot(relapseRow = relapse.copy(occurredAt = 9_000L), chain = chain)))
    }

    /** 有更正条目，但库里的时刻跟它对不上 —— 那是绕开更正直接改库，必须拦下。 */
    @Test
    fun `绕过更正条目直接改时刻会被发现`() {
        val chain = withEdit(
            buildChain(listOf(profile), listOf(relapse), listOf(journal)),
            5_000L, 8_000L, 9_500L
        )
        val reason = ChainAudit.verify(snapshot(relapseRow = relapse.copy(occurredAt = 9_999L), chain = chain))
        assertEquals("第 3 条链记录的时刻与更正对不上：relapse #1", reason)
    }

    /** 更正条目自己的摘要被改过，同样过不了。 */
    @Test
    fun `伪造的更正条目会被发现`() {
        val chain = withEdit(
            buildChain(listOf(profile), listOf(relapse), listOf(journal)),
            5_000L, 8_000L, 9_500L
        ).toMutableList()
        chain[chain.lastIndex] = chain.last().copy(hash = HashChain.sha256("我编的"))
        assertNotNull(ChainAudit.verify(snapshot(relapseRow = relapse.copy(occurredAt = 8_000L), chain = chain)))
    }

    @Test
    fun `改时间标记能原样解回来`() {
        val type = RelapseTimeEdit.typeOf(5_000L, 8_000L, 9_500L)
        assertEquals(Triple(5_000L, 8_000L, 9_500L), RelapseTimeEdit.parse(type))
        assertNull(RelapseTimeEdit.parse("relapse"))
        assertNull(RelapseTimeEdit.parse("${ChainTypes.RELAPSE_TIME}abc"))
    }

    /**
     * 「改期」的判据：挪没挪切日。
     *
     * 同一夜里 22:30 → 23:40 只是改钟点，天数那套账不该动；
     * 跨到前一夜（03:00 属于前一天、05:00 属于今天）才是改了账，时间线要留痕。
     */
    @Test
    fun `同一夜里挪时刻不算改期`() {
        val zone = ZoneId.systemDefault()
        val d = LocalDate.of(2026, 12, 11)
        val a = d.atTime(22, 30).atZone(zone).toInstant().toEpochMilli()
        val b = d.atTime(23, 40).atZone(zone).toInstant().toEpochMilli()
        assertFalse(RelapseTimeEdit.movesDay(a, b))
    }

    @Test
    fun `跨切日才算改期`() {
        val zone = ZoneId.systemDefault()
        val d = LocalDate.of(2026, 12, 11)
        // 03:00 属于前一天（04:00 才切），05:00 属于当天。
        val early = d.atTime(3, 0).atZone(zone).toInstant().toEpochMilli()
        val later = d.atTime(5, 0).atZone(zone).toInstant().toEpochMilli()
        assertTrue(RelapseTimeEdit.movesDay(early, later))
        // 反过来也是同一次改动，判定要和方向无关。
        assertTrue(RelapseTimeEdit.movesDay(later, early))
    }

    /** 在链尾钉一条导入封条：`Repo` 做完只读导入之后写的就是这一条。 */
    private fun sealWith(base: List<IntegrityEntity>, head: String, at: Long): List<IntegrityEntity> {
        val prev = base.last().hash
        val hash = HashChain.link(prev, HashChain.payloadOfImport(head, at))
        return base + IntegrityEntity(
            id = base.size + 1L,
            recordType = ChainTypes.IMPORT + head,
            recordId = 0L,
            prevHash = prev,
            hash = hash,
            createdAt = at,
            payloadVersion = PayloadVersion.V2
        )
    }

    private fun snapshotOf(
        profiles: List<ProfileEntity>,
        relapses: List<RelapseEntity>,
        journals: List<JournalEntity> = emptyList(),
        chain: List<IntegrityEntity>
    ) = Snapshot(
        exportedAt = 9_000L,
        profiles = profiles,
        relapses = relapses,
        urges = emptyList(),
        journals = journals,
        chain = chain,
        meta = emptyMap()
    )
}
