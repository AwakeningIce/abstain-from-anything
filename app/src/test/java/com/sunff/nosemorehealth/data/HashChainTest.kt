package com.sunff.nosemorehealth.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * 防作弊的地基：摘要只依赖内容，改任何字段都会变；链接只依赖前一条的摘要。
 * 这两条成立，删中间一条或改一个字符就会断链。
 */
class HashChainTest {

    private val sample = RelapseEntity(
        id = 1L,
        occurredAt = 1_000L,
        triggerTags = "[\"无聊\"]",
        contextTag = "床上",
        note = "原本写的内容",
        backfilled = false,
        createdAt = 2_000L
    )

    @Test
    fun `同样的内容摘要稳定`() {
        assertEquals(HashChain.payloadOf(sample), HashChain.payloadOf(sample.copy()))
        assertEquals(
            HashChain.link(HashChain.genesis(), HashChain.payloadOf(sample)),
            HashChain.link(HashChain.genesis(), HashChain.payloadOf(sample))
        )
    }

    @Test
    fun `改动备注会改变摘要`() {
        val tampered = sample.copy(note = "改过的内容")
        assertNotEquals(HashChain.payloadOf(sample), HashChain.payloadOf(tampered))
        assertNotEquals(
            HashChain.link(HashChain.genesis(), HashChain.payloadOf(sample)),
            HashChain.link(HashChain.genesis(), HashChain.payloadOf(tampered))
        )
    }

    @Test
    fun `改动时间或标签也会改变摘要`() {
        assertNotEquals(HashChain.payloadOf(sample), HashChain.payloadOf(sample.copy(occurredAt = 1_001L)))
        assertNotEquals(HashChain.payloadOf(sample), HashChain.payloadOf(sample.copy(triggerTags = "[\"熬夜\"]")))
        assertNotEquals(HashChain.payloadOf(sample), HashChain.payloadOf(sample.copy(backfilled = true)))
    }

    @Test
    fun `前一条摘要不同 链接结果就不同`() {
        val payload = HashChain.payloadOf(sample)
        assertNotEquals(HashChain.link("aaaa", payload), HashChain.link("bbbb", payload))
    }

    @Test
    fun `长度为固定的 64 位十六进制`() {
        val hash = HashChain.link(HashChain.genesis(), HashChain.payloadOf(sample))
        assertEquals(64, hash.length)
        assertEquals(true, hash.all { it in "0123456789abcdef" })
    }
}
