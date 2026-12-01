package com.example.appcrud.core.storage

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class StoredSession(
    val token: String,
    val email: String,
    val role: String,
)

@Singleton
class SessionStorage @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val preferences: SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    private val _sessions = MutableStateFlow(readSession())
    val sessions: StateFlow<StoredSession?> = _sessions.asStateFlow()

    fun saveSession(token: String, email: String, role: String) {
        preferences.edit()
            .putString(KEY_TOKEN, token)
            .putString(KEY_EMAIL, email)
            .putString(KEY_ROLE, role)
            .apply()
        _sessions.value = StoredSession(token, email, role)
    }

    fun getToken(): String? = preferences.getString(KEY_TOKEN, null)

    fun currentSession(): StoredSession? = _sessions.value

    fun clearSession() {
        preferences.edit().clear().apply()
        _sessions.value = null
    }

    private fun readSession(): StoredSession? {
        val token = preferences.getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() }
            ?: return null
        return StoredSession(
            token = token,
            email = preferences.getString(KEY_EMAIL, null).orEmpty(),
            role = preferences.getString(KEY_ROLE, null) ?: DEFAULT_ROLE,
        )
    }

    private companion object {
        const val PREF_NAME = "farmastock_session"
        const val KEY_TOKEN = "access_token"
        const val KEY_EMAIL = "user_email"
        const val KEY_ROLE = "user_role"
        const val DEFAULT_ROLE = "operador"
    }
}
