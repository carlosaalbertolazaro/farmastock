package com.example.appcrud.features.fefo.domain.usecase

import com.example.appcrud.features.fefo.domain.model.Batch
import com.example.appcrud.features.fefo.domain.model.BatchDraft
import com.example.appcrud.features.fefo.domain.model.BatchEditDraft
import com.example.appcrud.features.fefo.domain.model.FefoBatch
import com.example.appcrud.features.fefo.domain.model.FefoPolicy
import com.example.appcrud.features.fefo.domain.repository.FefoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

class ObserveBatchesUseCase @Inject constructor(
    private val repository: FefoRepository,
) {
    operator fun invoke(today: LocalDate = LocalDate.now()): Flow<List<FefoBatch>> =
        repository.observeBatches().map { batches ->
            batches.map { batch -> FefoPolicy.evaluate(batch, today) }
        }
}

class RefreshInventoryUseCase @Inject constructor(
    private val repository: FefoRepository,
) {
    suspend operator fun invoke(): Result<Unit> = repository.refreshInventory()
}

class ReceiveBatchUseCase @Inject constructor(
    private val repository: FefoRepository,
) {
    suspend operator fun invoke(draft: BatchDraft): Result<Batch> {
        if (draft.productName.isBlank()) return validationError("El producto es obligatorio.")
        if (draft.batchCode.isBlank()) return validationError("El número de lote es obligatorio.")
        if (draft.quantity <= 0) return validationError("La cantidad debe ser mayor que cero.")
        try {
            LocalDate.parse(draft.expirationDate)
        } catch (_: Exception) {
            return validationError("La caducidad debe usar el formato YYYY-MM-DD.")
        }
        if (draft.photoUri.isNullOrBlank()) {
            return validationError("Captura la evidencia fotográfica del empaque.")
        }
        if (draft.latitude == null || draft.longitude == null) {
            return validationError("Sella la ubicación GPS de recepción.")
        }

        val batch = Batch(
            id = UUID.randomUUID().toString(),
            productName = draft.productName.trim(),
            batchCode = draft.batchCode.trim(),
            expirationDate = draft.expirationDate,
            quantity = draft.quantity,
            branchName = "Sucursal Centro",
            photoUri = draft.photoUri,
            latitude = draft.latitude,
            longitude = draft.longitude,
        )
        return repository.receiveBatch(batch)
    }

    private fun <T> validationError(message: String): Result<T> =
        Result.failure(IllegalArgumentException(message))
}

class UpdateBatchUseCase @Inject constructor(
    private val repository: FefoRepository,
) {
    suspend operator fun invoke(draft: BatchEditDraft): Result<Batch> {
        if (draft.id.isBlank()) return validationError("El lote no tiene un identificador válido.")
        if (draft.productName.isBlank()) return validationError("El producto es obligatorio.")
        if (draft.batchCode.isBlank()) return validationError("El número de lote es obligatorio.")
        if (draft.quantity <= 0) return validationError("La cantidad debe ser mayor que cero.")
        try {
            LocalDate.parse(draft.expirationDate)
        } catch (_: Exception) {
            return validationError("La caducidad debe usar el formato YYYY-MM-DD.")
        }
        return repository.updateBatch(
            draft.copy(
                productName = draft.productName.trim(),
                batchCode = draft.batchCode.trim(),
            ),
        )
    }

    private fun <T> validationError(message: String): Result<T> =
        Result.failure(IllegalArgumentException(message))
}

class ConfirmPreventiveWithdrawalUseCase @Inject constructor(
    private val repository: FefoRepository,
) {
    suspend operator fun invoke(batchId: String): Result<Unit> {
        if (batchId.isBlank()) {
            return Result.failure(IllegalArgumentException("El lote no tiene un identificador válido."))
        }
        return repository.confirmPreventiveWithdrawal(batchId)
    }
}
