package com.example.appcrud.features.notifications.data

import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.POST
import retrofit2.http.Path

interface NotificationApi {
    @POST("devices")
    suspend fun registerToken(@Body request: DeviceTokenRequestDto)

    @DELETE("devices/{token}")
    suspend fun unregisterToken(@Path("token") token: String)
}

@Serializable
data class DeviceTokenRequestDto(
    val token: String,
    val platform: String = "ANDROID",
    val deviceName: String,
)
