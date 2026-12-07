package com.example.appcrud.core.storage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AppNotificationDao {
    @Query("SELECT * FROM app_notifications ORDER BY createdAt DESC")
    fun observeNotifications(): Flow<List<AppNotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun upsert(notification: AppNotificationEntity)

    @Query("SELECT COUNT(*) FROM app_notifications WHERE readAt IS NULL")
    fun observeUnreadCount(): Flow<Int>

    @Query("UPDATE app_notifications SET readAt = :readAt WHERE id = :id AND readAt IS NULL")
    suspend fun markRead(id: String, readAt: Long = System.currentTimeMillis())

    @Query("UPDATE app_notifications SET readAt = :readAt WHERE readAt IS NULL")
    suspend fun markAllRead(readAt: Long = System.currentTimeMillis())
}
