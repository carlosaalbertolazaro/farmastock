package com.example.appcrud.features.shrinkage.domain.usecase

import com.example.appcrud.features.shrinkage.domain.model.ShrinkageDraft
import com.example.appcrud.features.shrinkage.domain.model.ShrinkageReport
import com.example.appcrud.features.shrinkage.domain.model.ShrinkageReviewStatus
import com.example.appcrud.features.shrinkage.domain.repository.ShrinkageRepository
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject

class SubmitShrinkageReportUseCase @Inject constructor(
    private val repository: ShrinkageRepository,
) {
    suspend operator fun invoke(draft: ShrinkageDraft): Result<ShrinkageReport> {
        if (draft.batchId.isBlank()) return validationError("Selecciona un lote válido.")
        if (draft.reason.isBlank()) return validationError("Selecciona el motivo de la merma.")
        if (draft.audioFilePath.isNullOrBlank()) {
            return validationError("Graba la nota de voz de la incidencia.")
        }
        if (draft.photoUri.isNullOrBlank()) {
            return validationError("Adjunta la fotografía del daño.")
        }
        return repository.submitReport(
            ShrinkageReport(
                id = UUID.randomUUID().toString(),
                batchId = draft.batchId,
                batchLabel = draft.batchLabel.ifBlank { draft.batchId },
                reason = draft.reason,
                notes = draft.notes.trim(),
                audioFilePath = draft.audioFilePath,
                photoUri = draft.photoUri,
            ),
        )
    }

    private fun <T> validationError(message: String): Result<T> =
        Result.failure(IllegalArgumentException(message))
}

class ObserveShrinkageReportsUseCase @Inject constructor(
    private val repository: ShrinkageRepository,
) {
    operator fun invoke(): Flow<List<ShrinkageReport>> = repository.observeReports()
}

class RefreshShrinkageReportsUseCase @Inject constructor(
    private val repository: ShrinkageRepository,
) {
    suspend operator fun invoke(): Result<Unit> = repository.refreshReports()
}

class ReviewShrinkageReportUseCase @Inject constructor(
    private val repository: ShrinkageRepository,
) {
    suspend operator fun invoke(reportId: String, approved: Boolean): Result<Unit> {
        if (reportId.isBlank()) {
            return Result.failure(IllegalArgumentException("El reporte no tiene un identificador válido."))
        }
        return repository.reviewReport(
            reportId,
            if (approved) ShrinkageReviewStatus.APPROVED else ShrinkageReviewStatus.REJECTED,
        )
    }
}
