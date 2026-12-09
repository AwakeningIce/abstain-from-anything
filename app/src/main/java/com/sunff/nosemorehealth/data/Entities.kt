package com.sunff.nosemorehealth.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 破戒记录。只允许 INSERT —— DAO 里没有 @Update / @Delete，
 * 这是 A 级防作弊的落地方式：不是"藏起来不给点"，是根本没有这条通道。
 */
@Entity(tableName = "relapse")
data class RelapseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val occurredAt: Long,
    val triggerTags: String,
    val contextTag: String,
    val note: String,
    val backfilled: Boolean,
    val createdAt: Long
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
    val createdAt: Long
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
    val createdAt: Long
)

/** 哈希链：每条数据写入时串一个摘要，删中间一条或改一个字段都会断链。 */
@Entity(tableName = "integrity")
data class IntegrityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val recordType: String,
    val recordId: Long,
    val prevHash: String,
    val hash: String,
    val createdAt: Long
)

/** 非用户数据（首次启动时间、最后可见时间），允许覆盖。 */
@Entity(tableName = "meta")
data class MetaEntity(
    @PrimaryKey val key: String,
    val value: String
)
