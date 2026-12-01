package com.example.appcrud.features.fefo.presentation.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.appcrud.core.hardware.camera.domain.usecase.CreatePhotoUriUseCase
import com.example.appcrud.core.hardware.camera.domain.usecase.DeleteTempPhotoUseCase
import com.example.appcrud.core.hardware.location.domain.usecase.GetCurrentLocationUseCase
import com.example.appcrud.features.fefo.domain.model.BatchDraft
import com.example.appcrud.features.fefo.domain.usecase.ReceiveBatchUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneOffset
import javax.inject.Inject

data class BatchReceptionUiState(
    val productName: String = "",
    val batchCode: String = "",
    val expirationDate: String = "",
    val quantity: String = "",
    val photoUri: Uri? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isLoadingLocation: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val isSavedSuccess: Boolean = false,
)

@HiltViewModel
class BatchReceptionViewModel @Inject constructor(
    private val receiveBatch: ReceiveBatchUseCase,
    private val createPhotoUri: CreatePhotoUriUseCase,
    private val deleteTempPhoto: DeleteTempPhotoUseCase,
    private val getCurrentLocation: GetCurrentLocationUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(BatchReceptionUiState())
    val uiState: StateFlow<BatchReceptionUiState> = _uiState.asStateFlow()
    private var pendingPhotoPath: String? = null

    fun onProductNameChange(value: String) = updateField { copy(productName = value) }
    fun onBatchCodeChange(value: String) = updateField { copy(batchCode = value) }
    fun onExpirationDateSelected(selection: Long) {
        val isoDate = Instant.ofEpochMilli(selection).atZone(ZoneOffset.UTC).toLocalDate().toString()
        updateField { copy(expirationDate = isoDate) }
    }

    fun onQuantityChange(value: String) = updateField { copy(quantity = value) }

    fun preparePhotoUri(onReady: (Uri) -> Unit) {
        createPhotoUri().fold(
            onSuccess = { photo ->
                pendingPhotoPath?.let(deleteTempPhoto::invoke)
                pendingPhotoPath = photo.filePath
                _uiState.update { it.copy(photoUri = photo.uri, errorMessage = null) }
                onReady(photo.uri)
            },
            onFailure = { error -> showError(error.message) },
        )
    }

    fun onPhotoCaptured(success: Boolean) {
        if (!success) discardPhoto()
    }

    fun captureCurrentLocation() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingLocation = true, errorMessage = null) }
            val result = getCurrentLocation()
            _uiState.update {
                it.copy(
                    latitude = result.getOrNull()?.latitude,
                    longitude = result.getOrNull()?.longitude,
                    isLoadingLocation = false,
                    errorMessage = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun saveAuditedBatch() {
        if (_uiState.value.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            val state = _uiState.value
            val draft = BatchDraft(
                productName = state.productName,
                batchCode = state.batchCode,
                expirationDate = state.expirationDate,
                quantity = state.quantity.toIntOrNull() ?: 0,
                photoUri = state.photoUri?.toString(),
                latitude = state.latitude,
                longitude = state.longitude,
            )
            val result = receiveBatch(draft)
            _uiState.update {
                it.copy(
                    isSaving = false,
                    isSavedSuccess = result.isSuccess,
                    errorMessage = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun discardTemporaryMedia() {
        if (!_uiState.value.isSavedSuccess) discardPhoto()
    }

    private fun discardPhoto() {
        pendingPhotoPath?.let(deleteTempPhoto::invoke)
        pendingPhotoPath = null
        _uiState.update { it.copy(photoUri = null) }
    }

    private fun updateField(change: BatchReceptionUiState.() -> BatchReceptionUiState) {
        _uiState.update { it.change().copy(errorMessage = null) }
    }

    private fun showError(message: String?) = _uiState.update { it.copy(errorMessage = message) }
}
