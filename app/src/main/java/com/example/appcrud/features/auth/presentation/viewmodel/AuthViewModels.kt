package com.example.appcrud.features.auth.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.appcrud.features.auth.domain.model.AuthSession
import com.example.appcrud.features.auth.domain.usecase.GetStoredSessionUseCase
import com.example.appcrud.features.auth.domain.usecase.LoginUseCase
import com.example.appcrud.features.auth.domain.usecase.ObserveSessionUseCase
import com.example.appcrud.features.auth.domain.usecase.RegisterUseCase
import com.example.appcrud.features.notifications.domain.usecase.RegisterDeviceTokenUseCase
import com.example.appcrud.features.notifications.domain.usecase.UnregisterDeviceTokenUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val session: AuthSession? = null,
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val loginUseCase: LoginUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEmailChange(value: String) = _uiState.update {
        it.copy(email = value, errorMessage = null)
    }

    fun onPasswordChange(value: String) = _uiState.update {
        it.copy(password = value, errorMessage = null)
    }

    fun login() {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = loginUseCase(_uiState.value.email, _uiState.value.password)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    session = result.getOrNull(),
                    errorMessage = result.exceptionOrNull()?.message,
                )
            }
        }
    }
}

data class RegisterUiState(
    val email: String = "",
    val password: String = "",
    val confirmation: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val session: AuthSession? = null,
)

@HiltViewModel
class RegisterViewModel @Inject constructor(
    private val registerUseCase: RegisterUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    fun onEmailChange(value: String) = _uiState.update {
        it.copy(email = value, errorMessage = null)
    }

    fun onPasswordChange(value: String) = _uiState.update {
        it.copy(password = value, errorMessage = null)
    }

    fun onConfirmationChange(value: String) = _uiState.update {
        it.copy(confirmation = value, errorMessage = null)
    }

    fun register() {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val state = _uiState.value
            val result = registerUseCase(state.email, state.password, state.confirmation)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    session = result.getOrNull(),
                    errorMessage = result.exceptionOrNull()?.message,
                )
            }
        }
    }
}

data class SessionUiState(val session: AuthSession?)

@HiltViewModel
class SessionViewModel @Inject constructor(
    getStoredSession: GetStoredSessionUseCase,
    observeSession: ObserveSessionUseCase,
    private val registerDeviceToken: RegisterDeviceTokenUseCase,
    private val unregisterDeviceToken: UnregisterDeviceTokenUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(SessionUiState(getStoredSession()))
    val uiState: StateFlow<SessionUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            observeSession().collect { session ->
                _uiState.update { it.copy(session = session) }
                if (session != null) {
                    // El token FCM se asocia al usuario al iniciar o restaurar sesión.
                    registerDeviceToken()
                } else {
                    unregisterDeviceToken()
                }
            }
        }
    }
}
