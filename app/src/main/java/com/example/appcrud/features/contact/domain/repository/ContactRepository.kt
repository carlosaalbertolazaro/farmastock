package com.example.appcrud.features.contact.domain.repository

import com.example.appcrud.features.contact.domain.model.ContactMessage

interface ContactRepository {
    suspend fun send(message: ContactMessage): Result<Unit>
}
