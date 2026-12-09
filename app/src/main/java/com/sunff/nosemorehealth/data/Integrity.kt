package com.sunff.nosemorehealth.data

import java.security.MessageDigest

/** payload 格式版本。决定校验时用哪套拼接规则，而不是"改了就重算全链"。 */
object PayloadVersion {
    const val V1 = 1
    const val V2 = 2
}

/**
 * 链里两种"不指向某条记录"的条目。
 *
 * 它们的 payload 必须能**只从这一行自身**推出来（类型 + createdAt），
 * 否则导出到别处、几年后再校验时，会因为缺参数算不出同样的摘要。
 */
object ChainTypes {
    /** `migration:1>2`：schema 版本的接缝。 */
    const val MIGRATION = "migration:"

    /** `import:<源文件链头>`：导入事件本身。链头跟着类型走，就永远算得出来。 */
    const val IMPORT = "import:"
}

/**
 * 哈希链。每条不可变记录写入时，把「上一条的摘要 + 本条内容的摘要」串成新摘要。
 *
 * 能拦住的事：
 *  - 用 SQL 改掉某条记录的备注 / 时间 —— 内容摘要对不上
 *  - 删掉中间某条记录 —— 链接断开
 *  - 把当前档案的开始时间往前挪 —— 档案摘要对不上
 * 拦不住的事：
 *  - 你自己重新实现一遍哈希算法重算全链（但那已经不是"作弊"，是自建数据库）
 *
 * v1 与 v2 的差别：v2 把 `profileId / granularity / dayKey` 纳入了摘要。
 * 老记录在库里仍然带着迁移时补的默认值，所以校验必须按各自的版本走，
 * 否则一次 schema 升级就会让整条历史链"看起来断掉"。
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
    fun payloadOf(e: RelapseEntity, version: Int = PayloadVersion.V2): String =
        if (version == PayloadVersion.V1) {
            "relapse|${e.occurredAt}|${e.triggerTags}|${e.contextTag}|${e.note}|${e.backfilled}|${e.createdAt}"
        } else {
            "v2|relapse|${e.profileId}|${e.granularity}|${e.dayKey ?: ""}|${e.occurredAt}|" +
                "${e.triggerTags}|${e.contextTag}|${e.note}|${e.backfilled}|${e.createdAt}"
        }

    fun payloadOf(e: JournalEntity, version: Int = PayloadVersion.V2): String =
        if (version == PayloadVersion.V1) {
            "journal|${e.dateKey}|${e.dayIndex}|${e.content}|${e.sealed}|${e.backfilled}|${e.quotesRead}|${e.createdAt}"
        } else {
            "v2|journal|${e.profileId}|${e.dateKey}|${e.dayIndex}|${e.content}|" +
                "${e.sealed}|${e.backfilled}|${e.quotesRead}|${e.createdAt}"
        }

    fun payloadOf(e: UrgeEntity, version: Int = PayloadVersion.V2): String =
        if (version == PayloadVersion.V1) {
            "urge|${e.occurredAt}|${e.outcome}|${e.flowDurationMs}|${e.typedLine}|${e.quoteId ?: ""}|${e.createdAt}"
        } else {
            "v2|urge|${e.profileId}|${e.occurredAt}|${e.outcome}|${e.flowDurationMs}|" +
                "${e.typedLine}|${e.quoteId ?: ""}|${e.createdAt}"
        }

    /**
     * 档案只把**开档即定型**的字段纳入摘要。
     * `outcome` / `endedAt` / `endReason` 在结束时必然要改，纳进来等于每结束一个档案就断一次链。
     */
    fun payloadOfProfile(e: ProfileEntity): String =
        "v2|profile|${e.id}|${e.categoryId}|${e.subTagId ?: ""}|${e.displayName}|" +
            "${e.goalDays}|${e.startedAt}|${e.createdAt}"

    /** 迁移自身的记录。`from` / `to` 是 schema 版本，`at` 就是这条记录的 createdAt。 */
    fun payloadOfMigration(from: Int, to: Int, at: Long): String =
        "v2|migration|$from|$to|$at"

    /**
     * 导入事件。记的是"我在这台设备上，把那个链头为 X 的文件收下来了"。
     *
     * 导入的**明细**不进本机链：那些记录是别人设备上的写入，重映射 id 之后
     * 摘要必然不同，照抄等于替自己没看见的东西背书。所以只钉住源链头，
     * 承认它来自外部 —— 诚实的做法比看起来严密的做法重要。
     */
    fun payloadOfImport(sourceHead: String, at: Long): String =
        "v2|import|$sourceHead|$at"
}
