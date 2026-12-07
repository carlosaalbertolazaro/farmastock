package com.example.appcrud.features.fefo

import com.example.appcrud.MainDispatcherRule
import com.example.appcrud.core.storage.SessionStore
import com.example.appcrud.core.storage.StoredSession
import com.example.appcrud.features.auth.domain.model.AuthSession
import com.example.appcrud.features.auth.domain.model.UserRole
import com.example.appcrud.features.auth.domain.repository.AuthRepository
import com.example.appcrud.features.auth.domain.usecase.GetStoredSessionUseCase
import com.example.appcrud.features.auth.domain.usecase.LogoutUseCase
import com.example.appcrud.features.fefo.domain.model.Batch
import com.example.appcrud.features.fefo.domain.model.FefoStatus
import com.example.appcrud.features.fefo.domain.repository.FefoRepository
import com.example.appcrud.features.fefo.domain.usecase.ConfirmPreventiveWithdrawalUseCase
import com.example.appcrud.features.fefo.domain.usecase.ObserveBatchesUseCase
import com.example.appcrud.features.fefo.domain.usecase.RefreshInventoryUseCase
import com.example.appcrud.features.fefo.domain.usecase.UpdateBatchUseCase
import com.example.appcrud.features.fefo.presentation.viewmodel.FefoDashboardViewModel
import com.example.appcrud.features.notifications.domain.repository.DeviceRepository
import com.example.appcrud.features.notifications.domain.usecase.UnregisterDeviceTokenUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

class FefoDashboardViewModelTest {
    @get:Rule
    val dispatcherRule = MainDispatcherRule()

    @Test
    fun `muestra cache y semaforo cuando la sincronizacion falla`() = runTest {
        val today = LocalDate.now()
        val repository = FakeFefoRepository(
            batches = listOf(
                batch("amber", today.plusDays(10).toString()),
                batch("red", today.minusDays(1).toString()),
            ),
            refreshResult = Result.failure(IOException("Sin conexión")),
        )

        val viewModel = createViewModel(repository)

        assertEquals(2, viewModel.uiState.value.batches.size)
        assertEquals(1, viewModel.uiState.value.expiringSoonCount)
        assertEquals(1, viewModel.uiState.value.expiredCount)
        assertEquals(FefoStatus.AMBER, viewModel.uiState.value.batches[0].status)
        assertEquals(FefoStatus.RED, viewModel.uiState.value.batches[1].status)
        assertTrue(viewModel.uiState.value.isOffline)
        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun `sin cache un fallo muestra error y permite reintentar`() = runTest {
        val repository = FakeFefoRepository(
            refreshResult = Result.failure(IOException("API no disponible")),
        )
        val viewModel = createViewModel(repository)

        assertTrue(viewModel.uiState.value.batches.isEmpty())
        assertEquals("API no disponible", viewModel.uiState.value.errorMessage)

        repository.refreshResult = Result.success(Unit)
        viewModel.loadInventory()

        assertFalse(viewModel.uiState.value.isOffline)
        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals(2, repository.refreshCalls)
    }

    @Test
    fun `rol administrador habilita el destino de revision`() = runTest {
        val viewModel = createViewModel(FakeFefoRepository(), role = UserRole.ADMIN)

        assertTrue(viewModel.uiState.value.isAdmin)
        assertEquals("Gerente", viewModel.uiState.value.userRoleLabel)
    }

    private fun createViewModel(
        repository: FakeFefoRepository,
        role: UserRole = UserRole.OPERADOR,
    ): FefoDashboardViewModel {
        val authRepository = FakeAuthRepository(role)
        val sessionStore = FakeSessionStore(role)
        return FefoDashboardViewModel(
            observeBatches = ObserveBatchesUseCase(repository),
            refreshInventory = RefreshInventoryUseCase(repository),
            updateBatchUseCase = UpdateBatchUseCase(repository),
            confirmWithdrawal = ConfirmPreventiveWithdrawalUseCase(repository),
            logoutUseCase = LogoutUseCase(authRepository),
            unregisterDeviceToken = UnregisterDeviceTokenUseCase(
                repository = FakeDeviceRepository(),
                sessionStorage = sessionStore,
            ),
            getStoredSession = GetStoredSessionUseCase(authRepository),
        )
    }

    private fun batch(id: String, expirationDate: String): Batch = Batch(
        id = id,
        productName = "Medicamento $id",
        batchCode = "LOT-$id",
        expirationDate = expirationDate,
        quantity = 10,
        branchName = "Sucursal Centro",
    )

    private class FakeFefoRepository(
        batches: List<Batch> = emptyList(),
        var refreshResult: Result<Unit> = Result.success(Unit),
    ) : FefoRepository {
        private val batchesFlow = MutableStateFlow(batches)
        var refreshCalls = 0

        override fun observeBatches(): Flow<List<Batch>> = batchesFlow

        override suspend fun refreshInventory(): Result<Unit> {
            refreshCalls++
            return refreshResult
        }

        override suspend fun receiveBatch(batch: Batch): Result<Batch> = Result.success(batch)

        override suspend fun updateBatch(
            draft: com.example.appcrud.features.fefo.domain.model.BatchEditDraft,
        ): Result<Batch> = Result.success(
            Batch(
                id = draft.id,
                productName = draft.productName,
                batchCode = draft.batchCode,
                expirationDate = draft.expirationDate,
                quantity = draft.quantity,
                branchName = "Sucursal Centro",
            ),
        )

        override suspend fun confirmPreventiveWithdrawal(batchId: String): Result<Unit> =
            Result.success(Unit)
    }

    private class FakeAuthRepository(role: UserRole) : AuthRepository {
        private val session = AuthSession("token", "test@farmastock.mx", role)

        override suspend fun login(email: String, password: String): Result<AuthSession> =
            Result.success(session)

        override suspend fun register(email: String, password: String): Result<AuthSession> =
            Result.success(session)

        override fun getStoredSession(): AuthSession = session
        override fun observeSession(): Flow<AuthSession?> = flowOf(session)
        override fun logout() = Unit
    }

    private class FakeDeviceRepository : DeviceRepository {
        override suspend fun registerToken(token: String): Result<Unit> = Result.success(Unit)
        override suspend fun unregisterToken(token: String): Result<Unit> = Result.success(Unit)
    }

    private class FakeSessionStore(role: UserRole) : SessionStore {
        private val state = MutableStateFlow<StoredSession?>(
            StoredSession("token", "test@farmastock.mx", role.apiValue),
        )
        override val sessions = state
        private var deviceToken: String? = "fcm-test"

        override fun saveSession(token: String, email: String, role: String) {
            state.value = StoredSession(token, email, role)
        }

        override fun getToken(): String? = state.value?.token

        override fun currentSession(): StoredSession? = state.value

        override fun saveDeviceToken(token: String) {
            deviceToken = token
        }

        override fun getDeviceToken(): String? = deviceToken

        override fun clearDeviceToken() {
            deviceToken = null
        }

        override fun clearSession() {
            state.value = null
        }
    }
}
