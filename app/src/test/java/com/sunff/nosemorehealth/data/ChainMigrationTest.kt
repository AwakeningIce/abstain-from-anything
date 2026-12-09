package com.sunff.nosemorehealth.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * 迁移的验收线：v1 的 payload 格式一个字都不能变。
 *
 * 只要 v1 的字符串变了，库里所有老记录重算出来的摘要就会对不上，
 * 结果是升级之后用户看到"记录链已损坏"——而其实谁也没改过任何东西。
 * 所以这里断言的是**字面量**，不是"两次调用相等"这种自证式断言。
 */
class ChainMigrationTest {

    private val relapseV1 = RelapseEntity(
        id = 1L,
        occurredAt = 1_000L,
        triggerTags = "[\"无聊\"]",
        contextTag = "床上",
        note = "原本写的内容",
        backfilled = false,
        createdAt = 2_000L
    )

    @Test
    fun `v1 破戒 payload 与升级前逐字一致`() {
        assertEquals(
            "relapse|1000|[\"无聊\"]|床上|原本写的内容|false|2000",
            HashChain.payloadOf(relapseV1, PayloadVersion.V1)
        )
    }

    @Test
    fun `v1 日志 payload 与升级前逐字一致`() {
        val journal = JournalEntity(
            id = 1L,
            dateKey = "2026-12-09",
            dayIndex = 5L,
            content = "今天还好",
            sealed = true,
            backfilled = false,
            quotesRead = 3,
            createdAt = 2_000L
        )
        assertEquals(
            "journal|2026-12-09|5|今天还好|true|false|3|2000",
            HashChain.payloadOf(journal, PayloadVersion.V1)
        )
    }

    @Test
    fun `v1 欲望 payload 与升级前逐字一致`() {
        val urge = UrgeEntity(
            id = 1L,
            occurredAt = 1_000L,
            outcome = "KEPT",
            flowDurationMs = 60_000L,
            typedLine = "再等一会",
            quoteId = null,
            createdAt = 2_000L
        )
        assertEquals(
            "urge|1000|KEPT|60000|再等一会||2000",
            HashChain.payloadOf(urge, PayloadVersion.V1)
        )
    }

    @Test
    fun `v2 破戒 payload 带上档案与粒度`() {
        assertEquals(
            "v2|relapse|1|event||1000|[\"无聊\"]|床上|原本写的内容|false|2000",
            HashChain.payloadOf(relapseV1, PayloadVersion.V2)
        )
        val daily = relapseV1.copy(granularity = Granularity.DAILY, dayKey = "2026-12-09")
        assertEquals(
            "v2|relapse|1|daily|2026-12-09|1000|[\"无聊\"]|床上|原本写的内容|false|2000",
            HashChain.payloadOf(daily, PayloadVersion.V2)
        )
    }

    @Test
    fun `挪动档案归属会改变 v2 摘要`() {
        assertNotEquals(
            HashChain.payloadOf(relapseV1, PayloadVersion.V2),
            HashChain.payloadOf(relapseV1.copy(profileId = 2L), PayloadVersion.V2)
        )
    }

    @Test
    fun `日结的 dayKey 参与摘要`() {
        val a = relapseV1.copy(granularity = Granularity.DAILY, dayKey = "2026-12-08")
        val b = a.copy(dayKey = "2026-12-09")
        assertNotEquals(HashChain.payloadOf(a, PayloadVersion.V2), HashChain.payloadOf(b, PayloadVersion.V2))
    }

    @Test
    fun `结束档案不会弄断链 —— 可变字段不进摘要`() {
        val open = ProfileEntity(
            id = 7L,
            categoryId = "porn",
            subTagId = null,
            displayName = "戒色",
            goalDays = 90,
            startedAt = 1_000L,
            createdAt = 2_000L
        )
        val closed = open.copy(
            endedAt = 9_000L,
            outcome = Outcome.ENDED,
            endReason = "换了目标"
        )
        assertEquals(HashChain.payloadOfProfile(open), HashChain.payloadOfProfile(closed))
    }

    @Test
    fun `改档案开始时间会断链 —— 否则天数可以凭空造`() {
        val open = ProfileEntity(
            id = 7L,
            categoryId = "porn",
            subTagId = null,
            displayName = "戒色",
            goalDays = 90,
            startedAt = 1_000L,
            createdAt = 2_000L
        )
        assertNotEquals(
            HashChain.payloadOfProfile(open),
            HashChain.payloadOfProfile(open.copy(startedAt = 500L))
        )
    }

    @Test
    fun `档案 payload 格式固定`() {
        val profile = ProfileEntity(
            id = 7L,
            categoryId = "phone",
            subTagId = "shortvideo",
            displayName = "戒手机·短视频",
            goalDays = 30,
            startedAt = 1_000L,
            createdAt = 2_000L
        )
        assertEquals(
            "v2|profile|7|phone|shortvideo|戒手机·短视频|30|1000|2000",
            HashChain.payloadOfProfile(profile)
        )
    }

    @Test
    fun `迁移记录把自己接到旧链末端`() {
        val prevChainEnd = "a".repeat(64)
        val payload = HashChain.payloadOfMigration(1, 2, 2_000L)
        assertEquals("v2|migration|1|2|2000", payload)

        val chained = HashChain.link(prevChainEnd, payload)
        assertEquals(HashChain.sha256("$prevChainEnd|$payload"), chained)
        // 换个起点，摘要必然不同 —— 说明这条记录确实被旧链锚住了
        assertNotEquals(HashChain.link(HashChain.genesis(), payload), chained)
    }
}
