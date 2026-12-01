package com.example.appcrud.features.notifications.domain.repository

interface DeviceRepository {
    suspend fun registerToken(token: String): Result<Unit>
}
