package com.sunff.nosemorehealth.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryTest {

    @Test
    fun `敏感类目的顶栏标题被隐去`() {
        assertEquals("这一段", Categories.PORN.homeTitleOf(null))
        // 名字本身还在：档案面板、历史详情仍然写全，藏起来的只是首页最上面那一行
        assertEquals("戒色", Categories.PORN.displayNameOf(null))
    }

    @Test
    fun `其余类目的顶栏标题照旧`() {
        assertEquals("戒手机·短视频", Categories.PHONE.homeTitleOf("shortvideo"))
        assertEquals("戒酒", Categories.ALCOHOL.homeTitleOf(null))
        assertEquals("自定义", Categories.CUSTOM.homeTitleOf(null))
    }

    @Test
    fun `文案包按类目取，认不出的一律走中立包`() {
        assertEquals(QuotePackIds.PORN, Categories.packOf("porn"))
        assertEquals(QuotePackIds.PHONE, Categories.packOf("phone"))
        assertEquals(QuotePackIds.NEUTRAL, Categories.packOf("alcohol"))
        assertEquals(QuotePackIds.NEUTRAL, Categories.packOf("gambling"))
        assertEquals(QuotePackIds.NEUTRAL, Categories.packOf(null))
        // 已下线的类目 id 不能让挑选崩掉
        assertEquals(QuotePackIds.NEUTRAL, Categories.of("retired", null).quotePack)
    }

    @Test
    fun `子标签缺省时退回大类名`() {
        assertEquals("戒手机", Categories.PHONE.homeTitleOf("不存在的子标签"))
    }
}
