package com.example.appcrud.features.auth.data

import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.POST

interface AuthApi {
    @POST("login")
    suspend fun login(@Body request: AuthRequestDto): AuthResponseDto

    @POST("register")
    suspend fun register(@Body request: AuthRequestDto): AuthResponseDto
}

@Serializable
data class AuthRequestDto(
    val email: String,
    val password: String,
    val role: String? = null,
)

@Serializable
data class AuthResponseDto(
    val accessToken: String? = null,
    val user: AuthUserDto? = null,
)

@Serializable
data class AuthUserDto(
    val email: String? = null,
    val role: String? = null,
)
