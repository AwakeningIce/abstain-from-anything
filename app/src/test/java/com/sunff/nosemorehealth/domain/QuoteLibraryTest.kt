package com.sunff.nosemorehealth.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 文案库的验收线只有几条，但每条都对应一种"上线之后才会发现"的坑：
 * 条数不对（说好每类 60 却少了几条）、id 撞了（导出引用错文案）、
 * 文案重复（同一个包里出现两遍，读到两次一模一样的句子）、
 * 出处写给了自写句子（copyright 口径崩掉）。
 */
class QuoteLibraryTest {

    @Test
    fun `总数与三包条数对得上`() {
        assertEquals(160, Quotes.all.size)
        assertEquals(60, Quotes.all.count { it.packs == setOf(QuotePackIds.PORN) })
        assertEquals(60, Quotes.all.count { it.packs == setOf(QuotePackIds.PHONE) })
        assertEquals(40, Quotes.all.count { it.packs == setOf(QuotePackIds.NEUTRAL) })
    }

    @Test
    fun `每个类目实际可用的是自己的包加中立包`() {
        assertEquals(100, Quotes.countOf(QuotePackIds.PORN))
        assertEquals(100, Quotes.countOf(QuotePackIds.PHONE))
        assertEquals(40, Quotes.countOf(QuotePackIds.NEUTRAL))
    }

    @Test
    fun `id 与正文都不重复`() {
        assertEquals(Quotes.all.size, Quotes.all.map { it.id }.toSet().size)
        assertEquals(Quotes.all.size, Quotes.all.map { it.text }.toSet().size)
        assertTrue(Quotes.all.all { it.text.isNotBlank() })
    }

    @Test
    fun `古文都有出处，自写的都不带出处`() {
        val classics = Quotes.all.filter { it.isClassic }
        assertEquals(12, classics.size)
        assertTrue(classics.all { !it.from.isNullOrBlank() })
        assertTrue(Quotes.all.filterNot { it.isClassic }.all { it.from == null })
    }

    @Test
    fun `按包挑文案不会越界`() {
        // 每个小时都挑一遍，班次对齐且包过滤生效
        for (hour in 0 until 24) {
            val quote = Quotes.pickForHour(hour, QuotePackIds.PHONE, seedMinute = hour * 7L)
            assertEquals(Quotes.slotOf(hour), quote.category)
            assertTrue(
                "第 $hour 点挑到了不属于手机包的文案：${quote.id}",
                quote.packs.contains(QuotePackIds.PHONE) || quote.packs.contains(QuotePackIds.NEUTRAL)
            )
        }
    }

    @Test
    fun `不同分钟不会永远撞到同一条`() {
        val seen = (0L until 12L).map { Quotes.pickForHour(22, QuotePackIds.PORN, seedMinute = it) }
        assertNotEquals(1, seen.map { it.id }.toSet().size)
    }
}
