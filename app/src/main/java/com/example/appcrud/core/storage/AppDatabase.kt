package com.example.appcrud.core.storage

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [BatchEntity::class, ShrinkageEntity::class, AppNotificationEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun batchDao(): BatchDao
    abstract fun shrinkageDao(): ShrinkageDao
    abstract fun appNotificationDao(): AppNotificationDao
}
