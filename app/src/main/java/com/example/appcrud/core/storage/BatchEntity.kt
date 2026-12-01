package com.example.appcrud.core.storage

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "batches")
data class BatchEntity(
    @PrimaryKey val id: String,
    val productName: String,
    val batchCode: String,
    val expirationDate: String,
    val quantity: Int,
    val branchName: String,
    val photoUri: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isWithdrawn: Boolean = false,
    val syncStatus: String = "PENDING",
    val updatedAt: Long = System.currentTimeMillis(),
)
