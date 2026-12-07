package com.example.appcrud.features.fefo.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.appcrud.core.network.apiCall
import com.example.appcrud.core.storage.BatchDao
import com.example.appcrud.core.storage.BatchEntity
import com.example.appcrud.features.fefo.domain.model.Batch
import com.example.appcrud.features.fefo.domain.model.BatchEditDraft
import com.example.appcrud.features.fefo.domain.repository.FefoRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import javax.inject.Inject

class FefoRepositoryImpl @Inject constructor(
    private val api: FefoApi,
    private val batchDao: BatchDao,
    @ApplicationContext private val appContext: Context,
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

        return apiCall { api.receiveBatch(sharedBatchDto(localBatch)) }.fold(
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

    private suspend fun sharedBatchDto(batch: Batch): BatchDto =
        batch.toDto().copy(photoUri = sharedPhotoUri(batch.photoUri))

    private suspend fun sharedPhotoUri(rawUri: String?): String? {
        if (rawUri == null || rawUri.isBlank()) return rawUri
        if (
            rawUri.startsWith("data:image/") ||
            rawUri.startsWith("http://") ||
            rawUri.startsWith("https://")
        ) return rawUri

        val shared = withContext(Dispatchers.IO) {
            val sourceUri = if (rawUri.startsWith("/")) {
                Uri.fromFile(File(rawUri))
            } else {
                Uri.parse(rawUri)
            }
            val originalBytes = appContext.contentResolver.openInputStream(sourceUri)?.use { stream ->
                stream.readBytes()
            } ?: throw IOException("No se pudo leer la foto original.")
            val compressedBytes = compressImageToJpeg(originalBytes)
            val encoded = Base64.encodeToString(compressedBytes, Base64.NO_WRAP)
            "data:image/jpeg;base64,$encoded"
        }
        return shared
    }

    private fun compressImageToJpeg(originalBytes: ByteArray, maxDimension: Int = 1280): ByteArray {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(originalBytes, 0, originalBytes.size, bounds)
        val sourceWidth = bounds.outWidth.coerceAtLeast(1)
        val sourceHeight = bounds.outHeight.coerceAtLeast(1)
        val largestSide = maxOf(sourceWidth, sourceHeight)
        var sampleSize = 1
        while (largestSide / sampleSize > maxDimension * 2) sampleSize *= 2

        val decoded = BitmapFactory.decodeByteArray(
            originalBytes,
            0,
            originalBytes.size,
            BitmapFactory.Options().apply { inSampleSize = sampleSize },
        ) ?: throw IOException("No se pudo decodificar la foto.")

        val scale = minOf(1.0, maxDimension.toDouble() / maxOf(decoded.width, decoded.height))
        val scaled = if (scale < 1.0) {
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true,
            )
        } else decoded

        val output = ByteArrayOutputStream()
        try {
            check(scaled.compress(Bitmap.CompressFormat.JPEG, 80, output)) {
                "No se pudo comprimir la foto."
            }
        } finally {
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()
        }
        return output.toByteArray()
    }

    private suspend fun syncPendingBatches(): Boolean {
        val pending = batchDao.getPendingBatches()
        var allSynchronized = true
        pending.forEach { entity ->
            val result = if (entity.isWithdrawn) {
                apiCall { api.withdrawBatch(entity.id) }
            } else {
                apiCall { api.receiveBatch(sharedBatchDto(entity.toDomain())) }
            }
            result.onSuccess { response ->
                if (entity.isWithdrawn) {
                    batchDao.markSynced(entity.id)
                } else {
                    batchDao.upsert(response.toDomain().toEntity("SYNCED"))
                }
            }.onFailure { allSynchronized = false }
        }
        return allSynchronized
    }
}
