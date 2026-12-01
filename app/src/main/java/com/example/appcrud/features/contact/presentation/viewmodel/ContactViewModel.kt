package com.example.appcrud.features.contact.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.appcrud.features.contact.domain.usecase.SendContactMessageUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ContactUiState(
    val subject: String = "",
    val message: String = "",
    val isSending: Boolean = false,
    val feedbackMessage: String? = null,
    val isError: Boolean = false,
)

@HiltViewModel
class ContactViewModel @Inject constructor(
    private val sendContactMessage: SendContactMessageUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ContactUiState())
    val uiState: StateFlow<ContactUiState> = _uiState.asStateFlow()

    fun onSubjectChange(value: String) = _uiState.update {
        it.copy(subject = value, feedbackMessage = null)
    }

    fun onMessageChange(value: String) = _uiState.update {
        it.copy(message = value, feedbackMessage = null)
    }

    fun sendContactForm() {
        if (_uiState.value.isSending) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSending = true, feedbackMessage = null) }
            val state = _uiState.value
            val result = sendContactMessage(state.subject, state.message)
            _uiState.update {
                it.copy(
                    isSending = false,
                    feedbackMessage = if (result.isSuccess) {
                        "Tu solicitud fue enviada a soporte."
                    } else {
                        result.exceptionOrNull()?.message ?: "No se pudo enviar la solicitud."
                    },
                    isError = result.isFailure,
                )
            }
        }
    }
}
