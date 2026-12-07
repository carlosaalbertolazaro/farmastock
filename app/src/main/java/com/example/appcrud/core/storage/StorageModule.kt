package com.example.appcrud.core.storage

import android.content.Context
import androidx.room.Room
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
        Room.databaseBuilder(context, AppDatabase::class.java, "farmastock.db").build()

    @Provides
    fun provideBatchDao(database: AppDatabase): BatchDao = database.batchDao()

    @Provides
    fun provideShrinkageDao(database: AppDatabase): ShrinkageDao = database.shrinkageDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class StorageBindingsModule {
    @Binds
    @Singleton
    abstract fun bindSessionStore(impl: SessionStorage): SessionStore
}
