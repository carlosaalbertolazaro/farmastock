package com.example.appcrud.features.shrinkage.domain.repository

import com.example.appcrud.features.shrinkage.domain.model.ShrinkageReport
import com.example.appcrud.features.shrinkage.domain.model.ShrinkageReviewStatus
import kotlinx.coroutines.flow.Flow

interface ShrinkageRepository {
    fun observeReports(): Flow<List<ShrinkageReport>>
    suspend fun refreshReports(): Result<Unit>
    suspend fun submitReport(report: ShrinkageReport): Result<ShrinkageReport>
    suspend fun reviewReport(reportId: String, status: ShrinkageReviewStatus): Result<Unit>
}
