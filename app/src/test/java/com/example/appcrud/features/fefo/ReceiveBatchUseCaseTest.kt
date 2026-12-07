package com.example.appcrud.features.fefo

import com.example.appcrud.features.fefo.domain.model.Batch
import com.example.appcrud.features.fefo.domain.model.BatchDraft
import com.example.appcrud.features.fefo.domain.repository.FefoRepository
import com.example.appcrud.features.fefo.domain.usecase.ReceiveBatchUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiveBatchUseCaseTest {
    private val repository = FakeFefoRepository()
    private val useCase = ReceiveBatchUseCase(repository)

    @Test
    fun `recepcion valida conserva evidencia y coordenadas`() = runTest {
        val result = useCase(validDraft())

        assertTrue(result.isSuccess)
        assertEquals("LOT-001", repository.savedBatch?.batchCode)
        assertEquals("content://foto", repository.savedBatch?.photoUri)
        assertEquals(16.61582, repository.savedBatch?.latitude)
        assertEquals(-93.09024, repository.savedBatch?.longitude)
    }

    @Test
    fun `rechaza una caducidad invalida antes de guardar`() = runTest {
        val result = useCase(validDraft().copy(expirationDate = "31/12/2027"))

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
        assertNull(repository.savedBatch)
    }

    @Test
    fun `exige fotografia y gps para auditar la recepcion`() = runTest {
        val withoutPhoto = useCase(validDraft().copy(photoUri = null))
        val withoutGps = useCase(validDraft().copy(latitude = null))

        assertTrue(withoutPhoto.isFailure)
        assertTrue(withoutGps.isFailure)
        assertNull(repository.savedBatch)
    }

    private fun validDraft(): BatchDraft = BatchDraft(
        productName = "Paracetamol 500 mg",
        batchCode = "LOT-001",
        expirationDate = "2027-12-31",
        quantity = 40,
        photoUri = "content://foto",
        latitude = 16.61582,
        longitude = -93.09024,
    )

    private class FakeFefoRepository : FefoRepository {
        var savedBatch: Batch? = null

        override fun observeBatches(): Flow<List<Batch>> = flowOf(emptyList())
        override suspend fun refreshInventory(): Result<Unit> = Result.success(Unit)

        override suspend fun receiveBatch(batch: Batch): Result<Batch> {
            savedBatch = batch
            return Result.success(batch)
        }

        override suspend fun updateBatch(
            draft: com.example.appcrud.features.fefo.domain.model.BatchEditDraft,
        ): Result<Batch> = Result.success(savedBatch ?: error("No hay lote"))

        override suspend fun confirmPreventiveWithdrawal(batchId: String): Result<Unit> =
            Result.success(Unit)
    }
}
