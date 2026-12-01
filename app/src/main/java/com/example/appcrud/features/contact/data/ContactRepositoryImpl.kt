package com.example.appcrud.features.contact.data

import com.example.appcrud.core.network.apiCall
import com.example.appcrud.features.contact.domain.model.ContactMessage
import com.example.appcrud.features.contact.domain.repository.ContactRepository
import javax.inject.Inject

class ContactRepositoryImpl @Inject constructor(
    private val api: ContactApi,
) : ContactRepository {
    override suspend fun send(message: ContactMessage): Result<Unit> =
        apiCall { api.send(message.toDto()) }.map { }
}
