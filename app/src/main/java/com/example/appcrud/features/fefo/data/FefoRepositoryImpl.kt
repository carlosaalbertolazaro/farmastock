package com.example.appcrud.features.fefo.data

import com.example.appcrud.core.network.apiCall
import com.example.appcrud.core.storage.BatchDao
import com.example.appcrud.core.storage.BatchEntity
import com.example.appcrud.features.fefo.domain.model.Batch
import com.example.appcrud.features.fefo.domain.model.BatchEditDraft
import com.example.appcrud.features.fefo.domain.repository.FefoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject

class FefoRepositoryImpl @Inject constructor(
    private val api: FefoApi,
    private val batchDao: BatchDao,
) : FefoRepository {
    override fun observeBatches(): Flow<List<Batch>> = batchDao.observeActiveBatches().map { rows ->
        rows.map(BatchEntity::toDomain)
    }

    override suspend fun refreshInventory(): Result<Unit> {
        val pendingSynchronized = syncPendingBatches()
        val remoteResult = apiCall { api.getBatches() }
        remoteResult.onSuccess { remote ->
            val stillPending = batchDao.getPendingBatches().associateBy(BatchEntity::id)
            val merged = remote.map { dto ->
                stillPending[dto.id] ?: dto.toDomain().toEntity("SYNCED")
            }
            batchDao.upsertAll(merged)
        }
        return if (remoteResult.isFailure) {
            remoteResult.map { }
        } else if (!pendingSynchronized) {
            Result.failure(IOException("Hay cambios locales pendientes de sincronizar."))
        } else {
            Result.success(Unit)
        }
    }

    override suspend fun receiveBatch(batch: Batch): Result<Batch> {
        val localBatch = batch.copy(isSynced = false)
        try {
            batchDao.upsert(localBatch.toEntity("PENDING"))
        } catch (error: Exception) {
            return Result.failure(error)
        }

        return apiCall { api.receiveBatch(localBatch.toDto()) }.fold(
            onSuccess = { response ->
                val synced = response.toDomain()
                batchDao.upsert(synced.toEntity("SYNCED"))
                Result.success(synced)
            },
            onFailure = { Result.success(localBatch) },
        )
    }

    override suspend fun updateBatch(draft: BatchEditDraft): Result<Batch> = try {
        apiCall {
            api.updateBatch(
                batchId = draft.id,
                request = BatchUpdateRequestDto(
                    productName = draft.productName,
                    batchCode = draft.batchCode,
                    expirationDate = draft.expirationDate,
                    quantity = draft.quantity,
                ),
            )
        }.fold(
            onSuccess = { response ->
                val updated = response.toDomain()
                batchDao.upsert(updated.toEntity("SYNCED"))
                Result.success(updated)
            },
            onFailure = { error -> Result.failure(error) },
        )
    } catch (error: Exception) {
        Result.failure(error)
    }

    override suspend fun confirmPreventiveWithdrawal(batchId: String): Result<Unit> = try {
        batchDao.markWithdrawn(batchId)
        apiCall { api.withdrawBatch(batchId) }.onSuccess {
            // El lote sigue en Room como historial; deja de mostrarse porque
            // observeActiveBatches filtra isWithdrawn = 0.
            batchDao.markSynced(batchId)
        }
        Result.success(Unit)
    } catch (error: Exception) {
        Result.failure(error)
    }

    private suspend fun syncPendingBatches(): Boolean {
        val pending = batchDao.getPendingBatches()
        var allSynchronized = true
        pending.forEach { entity ->
            val result = if (entity.isWithdrawn) {
                apiCall { api.withdrawBatch(entity.id) }
            } else {
                apiCall { api.receiveBatch(entity.toDomain().toDto()) }
            }
            result.onSuccess {
                if (entity.isWithdrawn) {
                    batchDao.markSynced(entity.id)
                } else {
                    batchDao.upsert(entity.copy(syncStatus = "SYNCED"))
                }
            }.onFailure { allSynchronized = false }
        }
        return allSynchronized
    }
}
