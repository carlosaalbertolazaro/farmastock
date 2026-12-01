package com.example.appcrud.features.shrinkage.presentation.viewmodel

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.appcrud.core.hardware.audio.domain.usecase.CancelAudioRecordingUseCase
import com.example.appcrud.core.hardware.audio.domain.usecase.DeleteAudioRecordingUseCase
import com.example.appcrud.core.hardware.audio.domain.usecase.ReleaseAudioRecorderUseCase
import com.example.appcrud.core.hardware.audio.domain.usecase.StartAudioRecordingUseCase
import com.example.appcrud.core.hardware.audio.domain.usecase.StopAudioRecordingUseCase
import com.example.appcrud.core.hardware.camera.domain.usecase.CreatePhotoUriUseCase
import com.example.appcrud.core.hardware.camera.domain.usecase.DeleteTempPhotoUseCase
import com.example.appcrud.features.shrinkage.domain.model.ShrinkageDraft
import com.example.appcrud.features.shrinkage.domain.usecase.SubmitShrinkageReportUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ShrinkageUiState(
    val batchLabel: String = "",
    val selectedReason: String = "Cadena de frío",
    val isRecording: Boolean = false,
    val audioFilePath: String? = null,
    val photoUri: Uri? = null,
    val notes: String = "",
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val isSubmitted: Boolean = false,
)

@HiltViewModel
class ShrinkageReportViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val submitReport: SubmitShrinkageReportUseCase,
    private val startRecording: StartAudioRecordingUseCase,
    private val stopRecording: StopAudioRecordingUseCase,
    private val cancelRecording: CancelAudioRecordingUseCase,
    private val releaseRecorder: ReleaseAudioRecorderUseCase,
    private val deleteAudioRecording: DeleteAudioRecordingUseCase,
    private val createPhotoUri: CreatePhotoUriUseCase,
    private val deleteTempPhoto: DeleteTempPhotoUseCase,
) : ViewModel() {
    private val batchId: String = savedStateHandle.get<String>("batchId").orEmpty()
    private val _uiState = MutableStateFlow(
        ShrinkageUiState(batchLabel = savedStateHandle.get<String>("batchLabel").orEmpty()),
    )
    val uiState: StateFlow<ShrinkageUiState> = _uiState.asStateFlow()
    private var pendingPhotoPath: String? = null

    fun onReasonSelected(value: String) = _uiState.update {
        it.copy(selectedReason = value, errorMessage = null)
    }

    fun onNotesChange(value: String) = _uiState.update {
        it.copy(notes = value, errorMessage = null)
    }

    fun toggleRecording() {
        if (_uiState.value.isRecording) {
            val result = stopRecording()
            _uiState.update {
                it.copy(
                    isRecording = false,
                    audioFilePath = result.getOrNull()?.filePath ?: it.audioFilePath,
                    errorMessage = result.exceptionOrNull()?.message,
                )
            }
        } else {
            _uiState.value.audioFilePath?.let(deleteAudioRecording::invoke)
            val result = startRecording()
            _uiState.update {
                it.copy(
                    isRecording = result.isSuccess,
                    audioFilePath = if (result.isSuccess) null else it.audioFilePath,
                    errorMessage = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun preparePhotoUri(onReady: (Uri) -> Unit) {
        createPhotoUri().fold(
            onSuccess = { photo ->
                pendingPhotoPath?.let(deleteTempPhoto::invoke)
                pendingPhotoPath = photo.filePath
                _uiState.update { it.copy(photoUri = photo.uri, errorMessage = null) }
                onReady(photo.uri)
            },
            onFailure = { error -> _uiState.update { it.copy(errorMessage = error.message) } },
        )
    }

    fun onPhotoCaptured(success: Boolean) {
        if (!success) discardPhoto()
    }

    fun submitShrinkageReport() {
        if (_uiState.value.isSubmitting || _uiState.value.isRecording) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val state = _uiState.value
            val result = submitReport(
                ShrinkageDraft(
                    batchId = batchId,
                    batchLabel = state.batchLabel,
                    reason = state.selectedReason,
                    notes = state.notes,
                    audioFilePath = state.audioFilePath,
                    photoUri = state.photoUri?.toString(),
                ),
            )
            _uiState.update {
                it.copy(
                    isSubmitting = false,
                    isSubmitted = result.isSuccess,
                    errorMessage = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun releaseAudioResource() {
        if (_uiState.value.isRecording) cancelRecording()
        releaseRecorder()
        _uiState.update { it.copy(isRecording = false) }
    }

    fun discardTemporaryMedia() {
        releaseAudioResource()
        if (!_uiState.value.isSubmitted) {
            discardPhoto()
            _uiState.value.audioFilePath?.let(deleteAudioRecording::invoke)
            _uiState.update { it.copy(audioFilePath = null) }
        }
    }

    private fun discardPhoto() {
        pendingPhotoPath?.let(deleteTempPhoto::invoke)
        pendingPhotoPath = null
        _uiState.update { it.copy(photoUri = null) }
    }
}
