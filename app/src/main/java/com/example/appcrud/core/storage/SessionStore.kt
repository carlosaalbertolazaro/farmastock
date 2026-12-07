package com.example.appcrud.core.storage

import kotlinx.coroutines.flow.StateFlow

/**
 * Abstracción de sesión para que dominio y presentación no dependan de
 * SharedPreferences. La implementación actual vive en SessionStorage.
 */
interface SessionStore {
    val sessions: StateFlow<StoredSession?>

    fun saveSession(token: String, email: String, role: String)
    fun getToken(): String?
    fun currentSession(): StoredSession?
    fun saveDeviceToken(token: String)
    fun getDeviceToken(): String?
    fun clearDeviceToken()
    fun clearSession()
}
