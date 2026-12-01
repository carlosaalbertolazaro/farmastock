package com.example.appcrud.features.contact.data

import com.example.appcrud.features.contact.domain.model.ContactMessage
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.POST

interface ContactApi {
    @POST("contacto")
    suspend fun send(@Body request: ContactRequestDto): ContactResponseDto
}

@Serializable
data class ContactRequestDto(
    val subject: String,
    val message: String,
)

@Serializable
data class ContactResponseDto(
    val id: String? = null,
    val status: String? = null,
)

fun ContactMessage.toDto(): ContactRequestDto = ContactRequestDto(subject, message)
