package com.example.appcrud.features.notifications.domain.repository

interface DeviceTokenProvider {
    suspend fun currentToken(): Result<String>
}
