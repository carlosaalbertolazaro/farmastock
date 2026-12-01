package com.example.appcrud.core.storage

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "shrinkage_reports")
data class ShrinkageEntity(
    @PrimaryKey val id: String,
    val batchId: String,
    val batchLabel: String,
    val reason: String,
    val notes: String,
    val audioFilePath: String,
    val photoUri: String,
    val reviewStatus: String = "PENDING",
    val syncStatus: String = "PENDING",
    val createdAt: Long = System.currentTimeMillis(),
)
