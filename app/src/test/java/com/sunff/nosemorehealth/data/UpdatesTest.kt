package com.sunff.nosemorehealth.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 版本号比大小。
 *
 * 这几条不是"顺手补的"：`1.10.0` 小于 `1.9.9`、`beta-2.04` 被当成正式版，
 * 都会直接表现成"明明有新版本却说已是最新"或者反过来引导用户降级，
 * 而且出问题时人眼看不出来 —— 只能靠测试钉住。
 */
class UpdatesTest {

    @Test
    fun `逐段按数字比，不是按字符串`() {
        // 字符串比 `1.10.0` < `1.9.9`，这里必须是 false。
        assertTrue(Updates.isNewer(Updates.parseVersion("1.10.0")!!, Updates.parseVersion("1.9.9")!!))
        assertFalse(Updates.isNewer(Updates.parseVersion("1.9.9")!!, Updates.parseVersion("1.10.0")!!))
    }

    @Test
    fun `段数不一样按缺 0 算`() {
        assertFalse(Updates.isNewer(Updates.parseVersion("1.5")!!, Updates.parseVersion("1.5.0")!!))
        assertFalse(Updates.isNewer(Updates.parseVersion("1.5.0")!!, Updates.parseVersion("1.5")!!))
        assertTrue(Updates.isNewer(Updates.parseVersion("1.6")!!, Updates.parseVersion("1.5.9")!!))
    }

    @Test
    fun `同样的版本不算更新`() {
        assertFalse(Updates.isNewer(Updates.parseVersion("1.5.0")!!, Updates.parseVersion("1.5.0")!!))
    }

    @Test
    fun `v 前缀和后缀不参与比较`() {
        assertEquals(listOf(1, 5, 0), Updates.parseVersion("v1.5.0"))
        assertEquals(listOf(1, 5, 0), Updates.parseVersion("v1.5.0+build7"))
        assertEquals(listOf(2, 0, 1), Updates.parseVersion("2.0.1-beta.3"))
    }

    /** 测试包的版本号不是 x.y.z，不能拿去跟正式版排先后 —— 排出来的顺序没有意义。 */
    @Test
    fun `测试包版本号解析不出来`() {
        assertNull(Updates.parseVersion("beta-2.04"))
        assertNull(Updates.parseVersion("re-0.1.9"))
        assertNull(Updates.parseVersion("beta"))
        assertNull(Updates.parseVersion(""))
        assertNull(Updates.parseVersion("1.5.0.1"))
        assertNull(Updates.parseVersion("1.x.0"))
    }

    @Test
    fun `远端与当前同 tag 一律算已是最新`() {
        assertEquals(VersionRelation.SAME, Updates.compareVersions("re-0.1.9", "re-0.1.9"))
        assertEquals(VersionRelation.SAME, Updates.compareVersions("v1.6.0", "1.6.0"))
    }

    @Test
    fun `只有两边都是纯数字版本才排先后`() {
        assertEquals(VersionRelation.REMOTE_NEWER, Updates.compareVersions("1.7.0", "1.6.0"))
        assertEquals(VersionRelation.REMOTE_OLDER, Updates.compareVersions("1.5.0", "1.6.0"))
        assertEquals(VersionRelation.OTHER_LINE, Updates.compareVersions("1.6.0", "re-0.1.9"))
        assertEquals(VersionRelation.OTHER_LINE, Updates.compareVersions("re-0.1.9", "1.6.0"))
    }

    @Test
    fun `显示版本号时只给数字版补 v 前缀`() {
        assertEquals("v1.6.0", Updates.displayTag("1.6.0"))
        assertEquals("re-0.1.9", Updates.displayTag("re-0.1.9"))
    }

    @Test
    fun `只有 beta 测试包识别为可直升正式版`() {
        assertTrue(Updates.isBetaVersion("beta-2.39"))
        assertTrue(Updates.isBetaVersion("vbeta-2.39"))
        assertFalse(Updates.isBetaVersion("re-0.1.10"))
        assertFalse(Updates.isBetaVersion("1.6.0"))
    }
}
