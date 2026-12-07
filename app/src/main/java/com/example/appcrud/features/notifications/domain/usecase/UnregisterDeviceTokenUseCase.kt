package com.example.appcrud.features.notifications.domain.usecase

import com.example.appcrud.core.storage.SessionStore
import com.example.appcrud.features.notifications.domain.repository.DeviceRepository
import javax.inject.Inject

class UnregisterDeviceTokenUseCase @Inject constructor(
    private val repository: DeviceRepository,
    private val sessionStorage: SessionStore,
) {
    suspend operator fun invoke(): Result<Unit> {
        val token = sessionStorage.getDeviceToken() ?: return Result.success(Unit)
        if (sessionStorage.getToken().isNullOrBlank()) {
            sessionStorage.clearDeviceToken()
            return Result.success(Unit)
        }
        val result = repository.unregisterToken(token)
        // Aunque la API falle, no dejamos un token local que ya no se puede usar.
        sessionStorage.clearDeviceToken()
        return result
    }
}

