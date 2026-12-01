package com.example.appcrud.features.notifications.data

import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.POST

interface NotificationApi {
    @POST("devices")
    suspend fun registerToken(@Body request: DeviceTokenRequestDto)
}

@Serializable
data class DeviceTokenRequestDto(
    val token: String,
    val platform: String = "ANDROID",
    val deviceName: String,
)
