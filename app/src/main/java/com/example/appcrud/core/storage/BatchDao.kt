package com.example.appcrud.core.storage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BatchDao {
    @Query("SELECT * FROM batches WHERE isWithdrawn = 0 ORDER BY expirationDate ASC")
    fun observeActiveBatches(): Flow<List<BatchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(batch: BatchEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(batches: List<BatchEntity>)

    @Query("SELECT * FROM batches WHERE syncStatus = 'PENDING'")
    suspend fun getPendingBatches(): List<BatchEntity>

    @Query("UPDATE batches SET isWithdrawn = 1, syncStatus = 'PENDING', updatedAt = :updatedAt WHERE id = :batchId")
    suspend fun markWithdrawn(batchId: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE batches SET syncStatus = 'SYNCED', updatedAt = :updatedAt WHERE id = :batchId")
    suspend fun markSynced(batchId: String, updatedAt: Long = System.currentTimeMillis())
}
