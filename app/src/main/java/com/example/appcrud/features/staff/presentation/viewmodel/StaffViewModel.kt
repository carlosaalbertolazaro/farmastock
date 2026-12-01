package com.example.appcrud.features.staff.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.appcrud.features.auth.domain.model.UserRole
import com.example.appcrud.features.staff.domain.usecase.CreateStaffMemberUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StaffUiState(
    val name: String = "",
    val email: String = "",
    val temporaryPassword: String = "",
    val confirmation: String = "",
    val role: UserRole = UserRole.OPERADOR,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null,
)

@HiltViewModel
class StaffViewModel @Inject constructor(
    private val createStaffMember: CreateStaffMemberUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(StaffUiState())
    val uiState: StateFlow<StaffUiState> = _uiState.asStateFlow()

    fun onNameChange(value: String) = _uiState.update { it.copy(name = value, errorMessage = null) }
    fun onEmailChange(value: String) = _uiState.update { it.copy(email = value, errorMessage = null) }
    fun onTemporaryPasswordChange(value: String) = _uiState.update {
        it.copy(temporaryPassword = value, errorMessage = null)
    }
    fun onConfirmationChange(value: String) = _uiState.update {
        it.copy(confirmation = value, errorMessage = null)
    }
    fun onRoleChange(role: UserRole) = _uiState.update { it.copy(role = role, errorMessage = null) }

    fun createMember() {
        if (_uiState.value.isSaving) return
        val state = _uiState.value
        if (state.temporaryPassword != state.confirmation) {
            _uiState.update { it.copy(errorMessage = "Las contraseñas temporales no coinciden.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null, feedbackMessage = null) }
            val result = createStaffMember(
                name = state.name,
                email = state.email,
                temporaryPassword = state.temporaryPassword,
                role = state.role,
            )
            _uiState.update { current ->
                if (result.isSuccess) {
                    current.copy(
                        name = "",
                        email = "",
                        temporaryPassword = "",
                        confirmation = "",
                        role = UserRole.OPERADOR,
                        isSaving = false,
                        feedbackMessage = "Cuenta creada. Comparte la contraseña temporal de forma segura.",
                    )
                } else {
                    current.copy(
                        isSaving = false,
                        errorMessage = result.exceptionOrNull()?.message ?: "No se pudo crear la cuenta.",
                    )
                }
            }
        }
    }
}
