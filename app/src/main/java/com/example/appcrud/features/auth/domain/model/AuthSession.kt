package com.example.appcrud.features.auth.domain.model

enum class UserRole(val apiValue: String) {
    ADMIN("admin"),
    OPERADOR("operador");

    companion object {
        fun fromApi(value: String?): UserRole = when (value?.trim()?.lowercase()) {
            "admin", "administrador" -> ADMIN
            else -> OPERADOR
        }
    }
}

data class AuthSession(
    val token: String,
    val email: String,
    val role: UserRole,
)
