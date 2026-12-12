package com.sunff.nosemorehealth.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Insert
    suspend fun insert(entity: ProfileEntity): Long

    @Query("SELECT * FROM profile ORDER BY startedAt ASC")
    suspend fun all(): List<ProfileEntity>

    @Query("SELECT * FROM profile ORDER BY startedAt ASC")
    fun observeAll(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profile WHERE id = :id LIMIT 1")
    suspend fun byId(id: Long): ProfileEntity?

    /** 进行中的档案。模型上最多一个，历史上可能因为迁移遗留而为空。 */
    @Query("SELECT * FROM profile WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun active(): ProfileEntity?

    @Query("SELECT * FROM profile WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    fun observeActive(): Flow<ProfileEntity?>

    /**
     * 结束档案。只能结束一次：`endedAt IS NULL` 这个条件就是防重入的锁。
     *
     * 已经达成过的档案，结局不会被改写成「未成功」：达成是既成事实，
     * 「他到了 90 天然后又结束了」和「他中途放弃了」不是同一件事。
     */
    @Query(
        "UPDATE profile SET endedAt = :endedAt, endReason = :reason, " +
            "outcome = CASE WHEN outcome = 'achieved' THEN 'achieved' ELSE :outcome END " +
            "WHERE id = :id AND endedAt IS NULL"
    )
    suspend fun close(id: Long, endedAt: Long, outcome: String, reason: String?): Int

    /** 达标只改结局标记，不影响 `endedAt` —— 达成后仍然继续累积。 */
    @Query("UPDATE profile SET outcome = :outcome WHERE id = :id AND endedAt IS NULL")
    suspend fun markAchieved(id: Long, outcome: String): Int
}

@Dao
interface RelapseDao {
    @Insert
    suspend fun insert(entity: RelapseEntity): Long

    @Query("SELECT * FROM relapse ORDER BY occurredAt ASC")
    fun observeAll(): Flow<List<RelapseEntity>>

    @Query("SELECT * FROM relapse ORDER BY occurredAt ASC")
    suspend fun all(): List<RelapseEntity>

    @Query("SELECT * FROM relapse WHERE profileId = :profileId ORDER BY occurredAt ASC")
    suspend fun allOf(profileId: Long): List<RelapseEntity>

    @Query("SELECT * FROM relapse WHERE profileId = :profileId ORDER BY occurredAt ASC")
    fun observeOf(profileId: Long): Flow<List<RelapseEntity>>

    @Query("SELECT * FROM relapse WHERE id = :id LIMIT 1")
    suspend fun byId(id: Long): RelapseEntity?

    @Query("SELECT * FROM relapse WHERE profileId = :profileId AND dayKey = :dayKey LIMIT 1")
    suspend fun byDayKey(profileId: Long, dayKey: String): RelapseEntity?

    /**
     * 改发生时刻。**只有这一条更新通道** —— 正文、标签、地点、档案归属都没有 update，
     * 防作弊那条线没被拆掉；改时间本身会在链上留一条 `relapse-time` 更正。
     *
     * 日结记录不在内：那种粒度只认「哪一天」，时刻是按下按钮的时间，改了没有意义。
     */
    @Query("UPDATE relapse SET occurredAt = :occurredAt WHERE id = :id AND granularity = 'event'")
    suspend fun updateOccurredAt(id: Long, occurredAt: Long): Int
}

/** 按类目取事件，用于跨档案累积时段先验（统计仍然只看当前档案）。 */
@Dao
interface CategoryEventDao {
    @Query(
        "SELECT r.* FROM relapse r JOIN profile p ON p.id = r.profileId " +
            "WHERE p.categoryId = :categoryId ORDER BY r.occurredAt ASC"
    )
    suspend fun relapsesOfCategory(categoryId: String): List<RelapseEntity>

    @Query(
        "SELECT u.* FROM urge u JOIN profile p ON p.id = u.profileId " +
            "WHERE p.categoryId = :categoryId ORDER BY u.occurredAt ASC"
    )
    suspend fun urgesOfCategory(categoryId: String): List<UrgeEntity>
}

@Dao
interface UrgeDao {
    @Insert
    suspend fun insert(entity: UrgeEntity): Long

    @Query("SELECT * FROM urge ORDER BY occurredAt ASC")
    suspend fun all(): List<UrgeEntity>

    @Query("SELECT * FROM urge ORDER BY occurredAt ASC")
    fun observeAll(): Flow<List<UrgeEntity>>

    @Query("SELECT * FROM urge WHERE profileId = :profileId ORDER BY occurredAt ASC")
    suspend fun allOf(profileId: Long): List<UrgeEntity>

    @Query("SELECT * FROM urge WHERE id = :id LIMIT 1")
    suspend fun byId(id: Long): UrgeEntity?
}

@Dao
interface JournalDao {
    @Insert
    suspend fun insert(entity: JournalEntity): Long

    @Query("SELECT * FROM journal ORDER BY dayIndex ASC")
    fun observeAll(): Flow<List<JournalEntity>>

    @Query("SELECT * FROM journal ORDER BY dayIndex ASC")
    suspend fun all(): List<JournalEntity>

    @Query("SELECT * FROM journal WHERE profileId = :profileId ORDER BY dayIndex ASC")
    suspend fun allOf(profileId: Long): List<JournalEntity>

    @Query("SELECT * FROM journal WHERE profileId = :profileId ORDER BY dayIndex ASC")
    fun observeOf(profileId: Long): Flow<List<JournalEntity>>

    @Query("SELECT * FROM journal WHERE id = :id LIMIT 1")
    suspend fun byId(id: Long): JournalEntity?

    @Query("SELECT * FROM journal WHERE dayIndex = :dayIndex LIMIT 1")
    suspend fun byDay(dayIndex: Long): JournalEntity?
}

@Dao
interface IntegrityDao {
    @Insert
    suspend fun insert(entity: IntegrityEntity): Long

    @Query("SELECT * FROM integrity ORDER BY id ASC")
    suspend fun all(): List<IntegrityEntity>

    @Query("SELECT * FROM integrity ORDER BY id DESC LIMIT 1")
    suspend fun last(): IntegrityEntity?
}

@Dao
interface MetaDao {
    @Query("SELECT value FROM meta WHERE key = :key LIMIT 1")
    suspend fun get(key: String): String?

    @Query("SELECT * FROM meta ORDER BY key ASC")
    suspend fun all(): List<MetaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: MetaEntity)
}
