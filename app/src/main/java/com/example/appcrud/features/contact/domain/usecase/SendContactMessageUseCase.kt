package com.example.appcrud.features.contact.domain.usecase

import com.example.appcrud.features.contact.domain.model.ContactMessage
import com.example.appcrud.features.contact.domain.repository.ContactRepository
import javax.inject.Inject

class SendContactMessageUseCase @Inject constructor(
    private val repository: ContactRepository,
) {
    suspend operator fun invoke(subject: String, message: String): Result<Unit> {
        if (subject.trim().length < 3) {
            return Result.failure(IllegalArgumentException("Escribe un asunto de al menos 3 caracteres."))
        }
        if (message.trim().length < 10) {
            return Result.failure(IllegalArgumentException("Describe tu solicitud en al menos 10 caracteres."))
        }
        return repository.send(ContactMessage(subject.trim(), message.trim()))
    }
}
