package com.example.appcrud.features.notifications.domain.usecase

import com.example.appcrud.core.storage.SessionStore
import com.example.appcrud.features.notifications.domain.repository.DeviceRepository
import com.example.appcrud.features.notifications.domain.repository.DeviceTokenProvider
import javax.inject.Inject

class RegisterDeviceTokenUseCase @Inject constructor(
    private val repository: DeviceRepository,
    private val tokenProvider: DeviceTokenProvider,
    private val sessionStorage: SessionStore,
) {
    /**
     * Guarda el token localmente aunque todavÃ­a no haya sesiÃ³n. Si ya hay
     * access token, lo asocia al usuario en la API.
     */
    suspend operator fun invoke(tokenOverride: String? = null): Result<Unit> {
        val token = tokenOverride?.takeIf { it.isNotBlank() }
            ?: sessionStorage.getDeviceToken()
            ?: tokenProvider.currentToken().getOrNull()
            ?: return Result.failure(
                IllegalStateException("Firebase no estÃ¡ configurado o no entregÃ³ un token FCM."),
            )

        sessionStorage.saveDeviceToken(token)
        if (sessionStorage.getToken().isNullOrBlank()) return Result.success(Unit)
        return repository.registerToken(token)
    }
}

