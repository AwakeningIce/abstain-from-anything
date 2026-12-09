package com.sunff.nosemorehealth.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ProfileEntity::class,
        RelapseEntity::class,
        UrgeEntity::class,
        JournalEntity::class,
        IntegrityEntity::class,
        MetaEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun relapseDao(): RelapseDao
    abstract fun urgeDao(): UrgeDao
    abstract fun journalDao(): JournalDao
    abstract fun integrityDao(): IntegrityDao
    abstract fun metaDao(): MetaDao
    abstract fun categoryEventDao(): CategoryEventDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "nsmh.db"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
                .also { instance = it }
        }
    }
}

/**
 * v1 → v2：加「档案」维度，并让破戒记录能表示「一天一次结算」。
 *
 * 三条纪律：
 * 1. 只加列、只加表，不动任何已有字段 —— 老数据原样保留。
 * 2. 加了默认值的列必须在实体里用 `@ColumnInfo(defaultValue = ...)` 声明同样的默认值，
 *    否则 Room 的 schema 校验会判定"迁移没有正确完成"并直接崩。
 * 3. 迁移本身是一次程序改写，所以要在链上留痕：写 `migration:1>2`，
 *    它的 `prevHash` 指向旧链末端，把 v1 段和 v2 段钉在一起。
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `profile` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `categoryId` TEXT NOT NULL,
                `subTagId` TEXT,
                `displayName` TEXT NOT NULL,
                `goalDays` INTEGER NOT NULL,
                `startedAt` INTEGER NOT NULL,
                `endedAt` INTEGER,
                `outcome` TEXT NOT NULL DEFAULT 'active',
                `endReason` TEXT,
                `createdAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL("ALTER TABLE `relapse` ADD COLUMN `profileId` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `relapse` ADD COLUMN `granularity` TEXT NOT NULL DEFAULT 'event'")
        db.execSQL("ALTER TABLE `relapse` ADD COLUMN `dayKey` TEXT")
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_relapse_profileId_dayKey` " +
                "ON `relapse` (`profileId`, `dayKey`)"
        )

        db.execSQL("ALTER TABLE `urge` ADD COLUMN `profileId` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `journal` ADD COLUMN `profileId` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `integrity` ADD COLUMN `payloadVersion` INTEGER NOT NULL DEFAULT 1")

        // 老数据全部归入第一个档案：戒色，从最早那条记录（或首次打开）算起。
        val now = System.currentTimeMillis()
        val startedAt = db.scalarLong("SELECT MIN(occurredAt) FROM relapse")
            ?: db.scalarString("SELECT value FROM meta WHERE key = 'first_open_at'")?.toLongOrNull()
            ?: now

        db.execSQL(
            "INSERT INTO `profile` " +
                "(categoryId, subTagId, displayName, goalDays, startedAt, endedAt, outcome, endReason, createdAt) " +
                "VALUES ('porn', NULL, '戒色', 90, ?, NULL, 'active', NULL, ?)",
            arrayOf<Any>(startedAt, now)
        )
        val profileId = db.scalarLong("SELECT id FROM profile ORDER BY id ASC LIMIT 1") ?: 1L

        var prev = db.scalarString("SELECT hash FROM integrity ORDER BY id DESC LIMIT 1")
            ?: HashChain.genesis()

        // ① 迁移记录：把旧链接到新链段上
        val migrationAt = now
        val migrationHash = HashChain.link(prev, HashChain.payloadOfMigration(1, 2, migrationAt))
        db.execSQL(
            "INSERT INTO `integrity` (recordType, recordId, prevHash, hash, createdAt, payloadVersion) " +
                "VALUES ('migration:1>2', 0, ?, ?, ?, 2)",
            arrayOf<Any>(prev, migrationHash, migrationAt)
        )
        prev = migrationHash

        // ② 第一个档案本身也进链，否则改 startedAt 就能凭空多出天数
        val profile = ProfileEntity(
            id = profileId,
            categoryId = "porn",
            subTagId = null,
            displayName = "戒色",
            goalDays = 90,
            startedAt = startedAt,
            createdAt = now
        )
        val profileHash = HashChain.link(prev, HashChain.payloadOfProfile(profile))
        db.execSQL(
            "INSERT INTO `integrity` (recordType, recordId, prevHash, hash, createdAt, payloadVersion) " +
                "VALUES ('profile', ?, ?, ?, ?, 2)",
            arrayOf<Any>(profileId, prev, profileHash, now)
        )

        db.execSQL(
            "INSERT OR REPLACE INTO `meta` (key, value) VALUES ('current_profile_id', ?)",
            arrayOf<Any>(profileId.toString())
        )
    }
}

/**
 * v2 → v3：档案多两个"从哪来"的旁注。
 *
 * 只加列，不动任何已有值；`origin` 默认 `local`，所以所有现存档案都还是本机的。
 * 照例在链上留一条 `migration:2>3` —— 迁移是一次程序改写，改了就该有痕。
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `profile` ADD COLUMN `origin` TEXT NOT NULL DEFAULT 'local'")
        db.execSQL("ALTER TABLE `profile` ADD COLUMN `sourceHead` TEXT")

        val now = System.currentTimeMillis()
        val prev = db.scalarString("SELECT hash FROM integrity ORDER BY id DESC LIMIT 1")
            ?: HashChain.genesis()
        val hash = HashChain.link(prev, HashChain.payloadOfMigration(2, 3, now))
        db.execSQL(
            "INSERT INTO `integrity` (recordType, recordId, prevHash, hash, createdAt, payloadVersion) " +
                "VALUES ('${ChainTypes.MIGRATION}2>3', 0, ?, ?, ?, 2)",
            arrayOf<Any>(prev, hash, now)
        )
    }
}

internal fun SupportSQLiteDatabase.scalarLong(sql: String): Long? =
    query(sql).use { if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else null }

internal fun SupportSQLiteDatabase.scalarString(sql: String): String? =
    query(sql).use { if (it.moveToFirst() && !it.isNull(0)) it.getString(0) else null }
