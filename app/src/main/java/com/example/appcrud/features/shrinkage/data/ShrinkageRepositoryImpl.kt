package com.example.appcrud.features.shrinkage.data

import com.example.appcrud.core.network.apiCall
import com.example.appcrud.core.storage.ShrinkageDao
import com.example.appcrud.core.storage.ShrinkageEntity
import com.example.appcrud.features.shrinkage.domain.model.ShrinkageReport
import com.example.appcrud.features.shrinkage.domain.model.ShrinkageReviewStatus
import com.example.appcrud.features.shrinkage.domain.repository.ShrinkageRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject

class ShrinkageRepositoryImpl @Inject constructor(
    private val api: ShrinkageApi,
    private val shrinkageDao: ShrinkageDao,
) : ShrinkageRepository {
    override fun observeReports(): Flow<List<ShrinkageReport>> =
        shrinkageDao.observeReports().map { rows -> rows.map(ShrinkageEntity::toDomain) }

    override suspend fun refreshReports(): Result<Unit> {
        val pendingSynchronized = syncPendingReports()
        val remote = apiCall { api.getReports() }
        remote.onSuccess { reports ->
            val stillPending = shrinkageDao.getPendingReports().associateBy(ShrinkageEntity::id)
            val merged = reports.map { dto ->
                stillPending[dto.id] ?: dto.toDomain().toEntity("SYNCED")
            }
            shrinkageDao.upsertAll(merged)
        }
        return if (remote.isFailure) {
            remote.map { }
        } else if (!pendingSynchronized) {
            Result.failure(IOException("Hay reportes locales pendientes de sincronizar."))
        } else {
            Result.success(Unit)
        }
    }

    override suspend fun submitReport(report: ShrinkageReport): Result<ShrinkageReport> {
        val local = report.copy(isSynced = false)
        try {
            shrinkageDao.upsert(local.toEntity("PENDING"))
        } catch (error: Exception) {
            return Result.failure(error)
        }
        return apiCall { api.submitReport(local.toDto()) }.fold(
            onSuccess = { response ->
                val synced = response.toDomain()
                shrinkageDao.upsert(synced.toEntity("SYNCED"))
                Result.success(synced)
            },
            onFailure = { Result.success(local) },
        )
    }

    override suspend fun reviewReport(
        reportId: String,
        status: ShrinkageReviewStatus,
    ): Result<Unit> = try {
        shrinkageDao.markReviewed(reportId, status.name)
        apiCall {
            api.reviewReport(reportId, ReviewShrinkageRequestDto(status.name))
        }.onSuccess { response ->
            shrinkageDao.upsert(response.toDomain().toEntity("SYNCED"))
        }
        Result.success(Unit)
    } catch (error: Exception) {
        Result.failure(error)
    }

    private suspend fun syncPendingReports(): Boolean {
        var allSynchronized = true
        shrinkageDao.getPendingReports().forEach { entity ->
            val domain = entity.toDomain()
            val result = if (domain.reviewStatus == ShrinkageReviewStatus.PENDING) {
                apiCall { api.submitReport(domain.toDto()) }
            } else {
                apiCall {
                    api.reviewReport(
                        entity.id,
                        ReviewShrinkageRequestDto(domain.reviewStatus.name),
                    )
                }
            }
            result.onSuccess { response ->
                shrinkageDao.upsert(response.toDomain().toEntity("SYNCED"))
            }.onFailure { allSynchronized = false }
        }
        return allSynchronized
    }
}
