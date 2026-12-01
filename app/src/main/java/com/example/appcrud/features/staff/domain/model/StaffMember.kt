package com.example.appcrud.features.staff.domain.model

import com.example.appcrud.features.auth.domain.model.UserRole

data class StaffMember(
    val id: String,
    val name: String,
    val email: String,
    val role: UserRole,
)
