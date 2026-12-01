package com.example.appcrud.features.staff.data

import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.POST

interface StaffApi {
    @POST("users")
    suspend fun createUser(@Body request: CreateStaffRequestDto): StaffResponseDto
}

@Serializable
data class CreateStaffRequestDto(
    val name: String,
    val email: String,
    val password: String,
    val role: String,
)

@Serializable
data class StaffResponseDto(
    val id: String,
    val name: String,
    val email: String,
    val role: String,
)
