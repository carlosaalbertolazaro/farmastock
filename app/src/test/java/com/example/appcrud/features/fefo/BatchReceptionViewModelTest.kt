package com.example.appcrud.features.fefo

import com.example.appcrud.features.fefo.presentation.viewmodel.BatchReceptionViewModel
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Test

class BatchReceptionViewModelTest {
    @Test
    fun `selector de fecha publica formato ISO UTC esperado por la API`() {
        val viewModel = BatchReceptionViewModel(
            receiveBatch = mockk(),
            createPhotoUri = mockk(),
            deleteTempPhoto = mockk(),
            getCurrentLocation = mockk(),
        )

        viewModel.onExpirationDateSelected(1_798_761_600_000L)

        assertEquals("2027-01-01", viewModel.uiState.value.expirationDate)
    }
}
