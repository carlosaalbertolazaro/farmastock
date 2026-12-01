package com.example.appcrud.features.notifications.domain.usecase

import com.example.appcrud.features.notifications.domain.repository.DeviceRepository
import javax.inject.Inject

class RegisterDeviceTokenUseCase @Inject constructor(
    private val repository: DeviceRepository,
) {
    suspend operator fun invoke(token: String): Result<Unit> {
        if (token.isBlank()) {
            return Result.failure(IllegalArgumentException("El token del dispositivo está vacío."))
        }
        return repository.registerToken(token)
    }
}
