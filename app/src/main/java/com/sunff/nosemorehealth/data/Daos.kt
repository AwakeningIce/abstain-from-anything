package com.sunff.nosemorehealth.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RelapseDao {
    @Insert
    suspend fun insert(entity: RelapseEntity): Long

    @Query("SELECT * FROM relapse ORDER BY occurredAt ASC")
    fun observeAll(): Flow<List<RelapseEntity>>

    @Query("SELECT * FROM relapse ORDER BY occurredAt ASC")
    suspend fun all(): List<RelapseEntity>

    @Query("SELECT * FROM relapse WHERE id = :id LIMIT 1")
    suspend fun byId(id: Long): RelapseEntity?
}

@Dao
interface UrgeDao {
    @Insert
    suspend fun insert(entity: UrgeEntity): Long

    @Query("SELECT * FROM urge ORDER BY occurredAt ASC")
    suspend fun all(): List<UrgeEntity>

    @Query("SELECT * FROM urge ORDER BY occurredAt ASC")
    fun observeAll(): Flow<List<UrgeEntity>>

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
