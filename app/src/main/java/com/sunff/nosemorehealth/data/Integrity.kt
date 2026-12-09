package com.sunff.nosemorehealth.data

import java.security.MessageDigest

/**
 * 哈希链。每条不可变记录写入时，把「上一条的摘要 + 本条内容的摘要」串成新摘要。
 *
 * 能拦住的事：
 *  - 用 SQL 改掉某条记录的备注 / 时间 —— 内容摘要对不上
 *  - 删掉中间某条记录 —— 链接断开
 * 拦不住的事：
 *  - 你自己重新实现一遍哈希算法重算全链（但那已经不是"作弊"，是自建数据库）
 */
object HashChain {
    private const val GENESIS = "0000000000000000000000000000000000000000000000000000000000000000"

    fun genesis(): String = GENESIS

    fun link(prevHash: String, payload: String): String =
        sha256("$prevHash|$payload")

    fun sha256(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            val v = b.toInt() and 0xFF
            sb.append(HEX[v ushr 4]).append(HEX[v and 0x0F])
        }
        return sb.toString()
    }

    private val HEX = "0123456789abcdef".toCharArray()

    /** 规范化摘要文本。写入与校验都必须走这里，任何字段遗漏都会让校验永远失败。 */
    fun payloadOf(e: RelapseEntity): String =
        "relapse|${e.occurredAt}|${e.triggerTags}|${e.contextTag}|${e.note}|${e.backfilled}|${e.createdAt}"

    fun payloadOf(e: JournalEntity): String =
        "journal|${e.dateKey}|${e.dayIndex}|${e.content}|${e.sealed}|${e.backfilled}|${e.quotesRead}|${e.createdAt}"

    fun payloadOf(e: UrgeEntity): String =
        "urge|${e.occurredAt}|${e.outcome}|${e.flowDurationMs}|${e.typedLine}|${e.quoteId ?: ""}|${e.createdAt}"
}
