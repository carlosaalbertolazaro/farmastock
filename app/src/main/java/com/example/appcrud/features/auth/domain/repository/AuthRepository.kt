package com.example.appcrud.features.auth.domain.repository

import com.example.appcrud.features.auth.domain.model.AuthSession
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    suspend fun login(email: String, password: String): Result<AuthSession>
    suspend fun register(email: String, password: String): Result<AuthSession>
    fun getStoredSession(): AuthSession?
    fun observeSession(): Flow<AuthSession?>
    fun logout()
}
