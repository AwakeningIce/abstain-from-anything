package com.sunff.nosemorehealth.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** 计量粒度：一次行为，还是一天一次结算。 */
object Granularity {
    const val EVENT = "event"
    const val DAILY = "daily"
}

/** 档案结局。`achieved` 只表示达到过目标，不表示结束 —— 达成后仍可继续累积。 */
object Outcome {
    const val ACTIVE = "active"
    const val ACHIEVED = "achieved"
    const val ENDED = "ended_unsuccessful"
}

/** 档案来源。导入的档案在界面上标出来，并且永远是只读的。 */
object Origin {
    const val LOCAL = "local"
    const val IMPORT = "import"
}

/**
 * 一段「开戒」。换类目 = 结束一段、开始一段，旧档案封存可查。
 *
 * `outcome` / `endedAt` / `endReason` 是会变的（结束时要写），因此**不进哈希链**；
 * 进链的只有开档那一刻就定型、之后再也不能动的字段（见 `HashChain.payloadOfProfile`）。
 * 否则结束档案这一步会把整条链弄断。
 */
@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val categoryId: String,
    val subTagId: String?,
    val displayName: String,
    /** 目标天数。开档时定，之后不可改 —— 能改就等于能把 90 天改成 30 天通关。 */
    val goalDays: Int,
    val startedAt: Long,
    val endedAt: Long? = null,
    @ColumnInfo(defaultValue = "active") val outcome: String = Outcome.ACTIVE,
    val endReason: String? = null,
    val createdAt: Long,
    /**
     * 这一段是本机开始，还是从备份导入。
     *
     * 不进哈希链：它是"数据从哪来"的旁注，不是用户声称的事实；
     * 而链只覆盖开档瞬间定型的字段，加进来会让所有历史档案重算失败。
     */
    @ColumnInfo(defaultValue = "local") val origin: String = Origin.LOCAL,
    /** 导入时源文件的链头。只用于在详情页上对账，不参与任何校验。 */
    val sourceHead: String? = null
) {
    val isOpen: Boolean get() = endedAt == null

    val isImported: Boolean get() = origin == Origin.IMPORT
}

/**
 * 破戒记录。正文、标签、地点、档案归属**没有任何更新通道** —— DAO 里没有对应的
 * @Update / @Delete，这是 A 级防作弊的落地方式：不是"藏起来不给点"，是根本没有这条通道。
 *
 * 唯一的例外是 `occurredAt`：记错时刻是真实的痛（过了一阵才回来记、半夜记成第二天），
 * 所以留了一条只改时刻的窄通道。它也不是悄悄改 —— 每次更正都会往链上追加一条
 * `relapse-time`，写着"哪一刻被改成了哪一刻"。
 *
 * `dayKey` 只在日结粒度下有值（`yyyy-MM-dd`），配合 `(profileId, dayKey)` 唯一索引
 * 保证"一天最多记一条"。事件级记录该列为 null，而 SQLite 的唯一索引允许多个 NULL。
 */
@Entity(
    tableName = "relapse",
    indices = [Index(value = ["profileId", "dayKey"], unique = true)]
)
data class RelapseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val occurredAt: Long,
    val triggerTags: String,
    val contextTag: String,
    val note: String,
    val backfilled: Boolean,
    val createdAt: Long,
    @ColumnInfo(defaultValue = "1") val profileId: Long = 1L,
    @ColumnInfo(defaultValue = "event") val granularity: String = Granularity.EVENT,
    val dayKey: String? = null
)

/** 欲望事件：来自「我有点想」按钮，是预警统计的数据来源。 */
@Entity(tableName = "urge")
data class UrgeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val occurredAt: Long,
    val outcome: String,
    val flowDurationMs: Long,
    val typedLine: String,
    val quoteId: String?,
    val createdAt: Long,
    @ColumnInfo(defaultValue = "1") val profileId: Long = 1L
)

/** 每日日志。写完即 sealed，不可再编辑。 */
@Entity(tableName = "journal")
data class JournalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateKey: String,
    val dayIndex: Long,
    val content: String,
    val sealed: Boolean,
    val backfilled: Boolean,
    val quotesRead: Int,
    val createdAt: Long,
    @ColumnInfo(defaultValue = "1") val profileId: Long = 1L
)

/**
 * 哈希链：每条数据写入时串一个摘要，删中间一条或改一个字段都会断链。
 *
 * `payloadVersion` 决定校验时用哪种 payload 格式：v1 是加 profileId 之前的格式，
 * v2 是之后的。迁移时写一条 `migration:1>2` 记录把两段钉在一起，
 * 所以老记录不会被"重算"，新记录也不会被老规则误判。
 */
@Entity(tableName = "integrity")
data class IntegrityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val recordType: String,
    val recordId: Long,
    val prevHash: String,
    val hash: String,
    val createdAt: Long,
    @ColumnInfo(defaultValue = "1") val payloadVersion: Int = 1
)

/** 非用户数据（首次启动时间、最后可见时间），允许覆盖。 */
@Entity(tableName = "meta")
data class MetaEntity(
    @PrimaryKey val key: String,
    val value: String
)
