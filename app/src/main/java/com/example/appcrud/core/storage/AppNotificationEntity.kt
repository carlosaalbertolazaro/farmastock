package com.example.appcrud.core.storage

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_notifications")
data class AppNotificationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val body: String,
    val deepLink: String,
    val route: String,
    val batchId: String? = null,
    val createdAt: Long,
    val readAt: Long? = null,
    val sourceMessageId: String? = null,
)
