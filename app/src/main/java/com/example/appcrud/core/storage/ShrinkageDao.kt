package com.example.appcrud.core.storage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ShrinkageDao {
    @Query("SELECT * FROM shrinkage_reports ORDER BY createdAt DESC")
    fun observeReports(): Flow<List<ShrinkageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(report: ShrinkageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(reports: List<ShrinkageEntity>)

    @Query("SELECT * FROM shrinkage_reports WHERE syncStatus = 'PENDING'")
    suspend fun getPendingReports(): List<ShrinkageEntity>

    @Query("UPDATE shrinkage_reports SET reviewStatus = :status, syncStatus = 'PENDING' WHERE id = :reportId")
    suspend fun markReviewed(reportId: String, status: String)
}
