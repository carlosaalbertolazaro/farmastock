package com.example.appcrud.features.auth.data

import com.example.appcrud.core.network.apiCall
import com.example.appcrud.core.storage.SessionStorage
import com.example.appcrud.core.storage.StoredSession
import com.example.appcrud.features.auth.domain.model.AuthSession
import com.example.appcrud.features.auth.domain.model.UserRole
import com.example.appcrud.features.auth.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class AuthRepositoryImpl @Inject constructor(
    private val api: AuthApi,
    private val sessionStorage: SessionStorage,
) : AuthRepository {
    override suspend fun login(email: String, password: String): Result<AuthSession> =
        authenticate {
            api.login(AuthRequestDto(email = email, password = password))
        }

    override suspend fun register(email: String, password: String): Result<AuthSession> =
        authenticate {
            api.register(
                AuthRequestDto(
                    email = email,
                    password = password,
                    role = UserRole.OPERADOR.apiValue,
                ),
            )
        }

    override fun getStoredSession(): AuthSession? = sessionStorage.currentSession()?.toDomain()

    override fun observeSession(): Flow<AuthSession?> = sessionStorage.sessions.map { it?.toDomain() }

    override fun logout() = sessionStorage.clearSession()

    private suspend fun authenticate(
        request: suspend () -> AuthResponseDto,
    ): Result<AuthSession> = apiCall(request).mapCatching { response ->
        val token = response.accessToken?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("El servidor no devolvió un token de acceso.")
        val session = AuthSession(
            token = token,
            email = response.user?.email.orEmpty(),
            role = UserRole.fromApi(response.user?.role),
        )
        sessionStorage.saveSession(
            token = session.token,
            email = session.email,
            role = session.role.apiValue,
        )
        session
    }

    private fun StoredSession.toDomain(): AuthSession = AuthSession(
        token = token,
        email = email,
        role = UserRole.fromApi(role),
    )
}
