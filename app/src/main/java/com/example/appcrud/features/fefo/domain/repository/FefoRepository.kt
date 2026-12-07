package com.example.appcrud.features.fefo.domain.repository

import com.example.appcrud.features.fefo.domain.model.Batch
import com.example.appcrud.features.fefo.domain.model.BatchEditDraft
import kotlinx.coroutines.flow.Flow

interface FefoRepository {
    fun observeBatches(): Flow<List<Batch>>
    suspend fun refreshInventory(): Result<Unit>
    suspend fun receiveBatch(batch: Batch): Result<Batch>
    suspend fun updateBatch(draft: BatchEditDraft): Result<Batch>
    suspend fun confirmPreventiveWithdrawal(batchId: String): Result<Unit>
}
