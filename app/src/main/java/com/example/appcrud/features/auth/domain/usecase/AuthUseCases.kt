package com.example.appcrud.features.auth.domain.usecase

import com.example.appcrud.features.auth.domain.model.AuthSession
import com.example.appcrud.features.auth.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

private val EMAIL_PATTERN = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

class LoginUseCase @Inject constructor(
    private val repository: AuthRepository,
) {
    suspend operator fun invoke(email: String, password: String): Result<AuthSession> {
        val cleanEmail = email.trim()
        if (!EMAIL_PATTERN.matches(cleanEmail)) {
            return Result.failure(IllegalArgumentException("Ingresa un correo electrónico válido."))
        }
        if (password.isBlank()) {
            return Result.failure(IllegalArgumentException("Ingresa tu contraseña."))
        }
        return repository.login(cleanEmail, password)
    }
}

class RegisterUseCase @Inject constructor(
    private val repository: AuthRepository,
) {
    suspend operator fun invoke(
        email: String,
        password: String,
        confirmation: String,
    ): Result<AuthSession> {
        val cleanEmail = email.trim()
        if (!EMAIL_PATTERN.matches(cleanEmail)) {
            return Result.failure(IllegalArgumentException("Ingresa un correo electrónico válido."))
        }
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("La contraseña debe tener al menos 6 caracteres."))
        }
        if (password != confirmation) {
            return Result.failure(IllegalArgumentException("Las contraseñas no coinciden."))
        }
        return repository.register(cleanEmail, password)
    }
}

class GetStoredSessionUseCase @Inject constructor(
    private val repository: AuthRepository,
) {
    operator fun invoke(): AuthSession? = repository.getStoredSession()
}

class ObserveSessionUseCase @Inject constructor(
    private val repository: AuthRepository,
) {
    operator fun invoke(): Flow<AuthSession?> = repository.observeSession()
}

class LogoutUseCase @Inject constructor(
    private val repository: AuthRepository,
) {
    operator fun invoke() = repository.logout()
}
