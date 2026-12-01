package com.example.appcrud.features.shrinkage

import com.example.appcrud.features.shrinkage.domain.model.ShrinkageDraft
import com.example.appcrud.features.shrinkage.domain.model.ShrinkageReport
import com.example.appcrud.features.shrinkage.domain.model.ShrinkageReviewStatus
import com.example.appcrud.features.shrinkage.domain.repository.ShrinkageRepository
import com.example.appcrud.features.shrinkage.domain.usecase.SubmitShrinkageReportUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubmitShrinkageReportUseCaseTest {
    private val repository = FakeShrinkageRepository()
    private val useCase = SubmitShrinkageReportUseCase(repository)

    @Test
    fun `reporte valido conserva audio foto y estado pendiente`() = runTest {
        val result = useCase(validDraft())

        assertTrue(result.isSuccess)
        assertEquals("/cache/audio/merma.m4a", repository.savedReport?.audioFilePath)
        assertEquals("content://dano", repository.savedReport?.photoUri)
        assertEquals(ShrinkageReviewStatus.PENDING, repository.savedReport?.reviewStatus)
    }

    @Test
    fun `no permite enviar merma sin nota de voz`() = runTest {
        val result = useCase(validDraft().copy(audioFilePath = null))

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
        assertNull(repository.savedReport)
    }

    @Test
    fun `no permite enviar merma sin fotografia`() = runTest {
        val result = useCase(validDraft().copy(photoUri = null))

        assertTrue(result.isFailure)
        assertNull(repository.savedReport)
    }

    private fun validDraft(): ShrinkageDraft = ShrinkageDraft(
        batchId = "batch-1",
        batchLabel = "Paracetamol · LOT-001",
        reason = "Cadena de frío",
        notes = "Empaque húmedo",
        audioFilePath = "/cache/audio/merma.m4a",
        photoUri = "content://dano",
    )

    private class FakeShrinkageRepository : ShrinkageRepository {
        var savedReport: ShrinkageReport? = null

        override fun observeReports(): Flow<List<ShrinkageReport>> = flowOf(emptyList())
        override suspend fun refreshReports(): Result<Unit> = Result.success(Unit)

        override suspend fun submitReport(report: ShrinkageReport): Result<ShrinkageReport> {
            savedReport = report
            return Result.success(report)
        }

        override suspend fun reviewReport(
            reportId: String,
            status: ShrinkageReviewStatus,
        ): Result<Unit> = Result.success(Unit)
    }
}
