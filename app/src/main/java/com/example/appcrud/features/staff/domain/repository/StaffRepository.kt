package com.example.appcrud.features.staff.domain.repository

import com.example.appcrud.features.auth.domain.model.UserRole
import com.example.appcrud.features.staff.domain.model.StaffMember

interface StaffRepository {
    suspend fun createMember(
        name: String,
        email: String,
        temporaryPassword: String,
        role: UserRole,
    ): Result<StaffMember>
}
