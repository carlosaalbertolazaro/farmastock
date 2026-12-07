package com.example.appcrud.core.storage

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object StorageModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "farmastock.db")
            .addMigrations(MIGRATION_1_2)
            .build()

    @Provides
    fun provideBatchDao(database: AppDatabase): BatchDao = database.batchDao()

    @Provides
    fun provideShrinkageDao(database: AppDatabase): ShrinkageDao = database.shrinkageDao()

    @Provides
    fun provideAppNotificationDao(database: AppDatabase): AppNotificationDao = database.appNotificationDao()
}

private val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS app_notifications (
                id TEXT NOT NULL PRIMARY KEY,
                title TEXT NOT NULL,
                body TEXT NOT NULL,
                deepLink TEXT NOT NULL,
                route TEXT NOT NULL,
                batchId TEXT,
                createdAt INTEGER NOT NULL,
                readAt INTEGER,
                sourceMessageId TEXT
            )
            """.trimIndent(),
        )
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class StorageBindingsModule {
    @Binds
    @Singleton
    abstract fun bindSessionStore(impl: SessionStorage): SessionStore
}
