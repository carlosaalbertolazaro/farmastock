package com.example.appcrud.features.fefo

import com.example.appcrud.features.fefo.domain.model.Batch
import com.example.appcrud.features.fefo.domain.model.BatchEditDraft
import com.example.appcrud.features.fefo.domain.repository.FefoRepository
import com.example.appcrud.features.fefo.domain.usecase.UpdateBatchUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateBatchUseCaseTest {
    private val repository = FakeFefoRepository()
    private val useCase = UpdateBatchUseCase(repository)

    @Test
    fun `edita campos validos y recorta texto`() = runTest {
        val result = useCase(validDraft())

        assertTrue(result.isSuccess)
        assertEquals(" Paracetamol 500 mg ".trim(), repository.received?.productName)
        assertEquals(" LOT-001 ".trim(), repository.received?.batchCode)
        assertEquals("2027-12-31", repository.received?.expirationDate)
        assertEquals(42, repository.received?.quantity)
    }

    @Test
    fun `rechaza campos invalidos antes de llamar API`() = runTest {
        val invalid = listOf(
            validDraft().copy(id = ""),
            validDraft().copy(productName = " "),
            validDraft().copy(batchCode = ""),
            validDraft().copy(expirationDate = "31/12/2027"),
            validDraft().copy(quantity = 0),
        )

        invalid.forEach { draft ->
            assertTrue(useCase(draft).isFailure)
        }
        assertNull(repository.received)
    }

    private fun validDraft(): BatchEditDraft = BatchEditDraft(
        id = "batch-1",
        productName = " Paracetamol 500 mg ",
        batchCode = " LOT-001 ",
        expirationDate = "2027-12-31",
        quantity = 42,
    )

    private class FakeFefoRepository : FefoRepository {
        var received: BatchEditDraft? = null

        override fun observeBatches(): Flow<List<Batch>> = flowOf(emptyList())
        override suspend fun refreshInventory(): Result<Unit> = Result.success(Unit)
        override suspend fun receiveBatch(batch: Batch): Result<Batch> = Result.success(batch)

        override suspend fun updateBatch(draft: BatchEditDraft): Result<Batch> {
            received = draft
            return Result.success(
                Batch(
                    id = draft.id,
                    productName = draft.productName,
                    batchCode = draft.batchCode,
                    expirationDate = draft.expirationDate,
                    quantity = draft.quantity,
                    branchName = "Sucursal Centro",
                ),
            )
        }

        override suspend fun confirmPreventiveWithdrawal(batchId: String): Result<Unit> =
            Result.success(Unit)
    }
}
