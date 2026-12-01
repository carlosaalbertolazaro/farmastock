package com.example.appcrud.features.staff.domain.usecase

import com.example.appcrud.features.auth.domain.model.UserRole
import com.example.appcrud.features.staff.domain.model.StaffMember
import com.example.appcrud.features.staff.domain.repository.StaffRepository
import javax.inject.Inject

class CreateStaffMemberUseCase @Inject constructor(
    private val repository: StaffRepository,
) {
    suspend operator fun invoke(
        name: String,
        email: String,
        temporaryPassword: String,
        role: UserRole,
    ): Result<StaffMember> {
        val cleanName = name.trim()
        val cleanEmail = email.trim()
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Escribe el nombre del trabajador."))
        }
        if (!EMAIL_PATTERN.matches(cleanEmail)) {
            return Result.failure(IllegalArgumentException("Ingresa un correo electrónico válido."))
        }
        if (temporaryPassword.length < 6) {
            return Result.failure(IllegalArgumentException("La contraseña temporal debe tener al menos 6 caracteres."))
        }
        return repository.createMember(cleanName, cleanEmail, temporaryPassword, role)
    }

    private companion object {
        val EMAIL_PATTERN = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
    }
}
