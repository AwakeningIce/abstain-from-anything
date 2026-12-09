package com.sunff.nosemorehealth.data

import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import android.content.Context

@Database(
    entities = [
        RelapseEntity::class,
        UrgeEntity::class,
        JournalEntity::class,
        IntegrityEntity::class,
        MetaEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun relapseDao(): RelapseDao
    abstract fun urgeDao(): UrgeDao
    abstract fun journalDao(): JournalDao
    abstract fun integrityDao(): IntegrityDao
    abstract fun metaDao(): MetaDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "nsmh.db"
            ).build().also { instance = it }
        }
    }
}
