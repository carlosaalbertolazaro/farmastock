package com.example.appcrud.features.fefo.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.appcrud.features.auth.domain.model.UserRole
import com.example.appcrud.features.auth.domain.usecase.GetStoredSessionUseCase
import com.example.appcrud.features.auth.domain.usecase.LogoutUseCase
import com.example.appcrud.features.fefo.domain.model.FefoStatus
import com.example.appcrud.features.fefo.domain.usecase.ConfirmPreventiveWithdrawalUseCase
import com.example.appcrud.features.fefo.domain.usecase.ObserveBatchesUseCase
import com.example.appcrud.features.fefo.domain.usecase.RefreshInventoryUseCase
import com.example.appcrud.features.notifications.domain.usecase.UnregisterDeviceTokenUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BatchItemUi(
    val id: String,
    val productName: String,
    val batchCode: String,
    val quantity: Int,
    val daysRemaining: Int,
    val status: FefoStatus,
    val branchName: String,
)

data class FefoDashboardUiState(
    val isLoading: Boolean = true,
    val isOffline: Boolean = false,
    val userRoleLabel: String = "Operador · Sucursal Centro",
    val isAdmin: Boolean = false,
    val expiringSoonCount: Int = 0,
    val expiredCount: Int = 0,
    val batches: List<BatchItemUi> = emptyList(),
    val errorMessage: String? = null,
)

@HiltViewModel
class FefoDashboardViewModel @Inject constructor(
    private val observeBatches: ObserveBatchesUseCase,
    private val refreshInventory: RefreshInventoryUseCase,
    private val confirmWithdrawal: ConfirmPreventiveWithdrawalUseCase,
    private val logoutUseCase: LogoutUseCase,
    private val unregisterDeviceToken: UnregisterDeviceTokenUseCase,
    getStoredSession: GetStoredSessionUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(FefoDashboardUiState())
    val uiState: StateFlow<FefoDashboardUiState> = _uiState.asStateFlow()

    init {
        val session = getStoredSession()
        _uiState.update {
            it.copy(
                isAdmin = session?.role == UserRole.ADMIN,
                userRoleLabel = if (session?.role == UserRole.ADMIN) {
                    "Gerente · Alertas globales"
                } else {
                    "Operador · Sucursal Centro"
                },
            )
        }
        viewModelScope.launch {
            observeBatches().collect { items ->
                val uiItems = items.map { item ->
                    BatchItemUi(
                        id = item.batch.id,
                        productName = item.batch.productName,
                        batchCode = item.batch.batchCode,
                        quantity = item.batch.quantity,
                        daysRemaining = item.daysRemaining,
                        status = item.status,
                        branchName = item.batch.branchName,
                    )
                }
                _uiState.update { state ->
                    state.copy(
                        batches = uiItems,
                        expiringSoonCount = uiItems.count { it.status == FefoStatus.AMBER },
                        expiredCount = uiItems.count { it.status == FefoStatus.RED },
                        isLoading = if (uiItems.isNotEmpty()) false else state.isLoading,
                        errorMessage = if (uiItems.isNotEmpty()) null else state.errorMessage,
                    )
                }
            }
        }
        loadInventory()
    }

    fun loadInventory() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = refreshInventory()
            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    isOffline = result.isFailure,
                    errorMessage = if (result.isFailure && state.batches.isEmpty()) {
                        result.exceptionOrNull()?.message ?: "No se pudo sincronizar el inventario."
                    } else {
                        null
                    },
                )
            }
        }
    }

    fun confirmPreventiveWithdrawal(batchId: String) {
        viewModelScope.launch {
            confirmWithdrawal(batchId).onFailure { error ->
                _uiState.update { it.copy(errorMessage = error.message) }
            }
        }
    }

    fun logout(onLoggedOut: () -> Unit) {
        viewModelScope.launch {
            unregisterDeviceToken()
            logoutUseCase()
            onLoggedOut()
        }
    }
}
