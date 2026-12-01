package com.example.appcrud.core.network

import retrofit2.HttpException
import java.io.IOException

suspend fun <T> apiCall(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (error: HttpException) {
    val message = when (error.code()) {
        400 -> "La solicitud contiene datos inválidos."
        401 -> "Tu sesión expiró. Inicia sesión nuevamente."
        403 -> "No tienes permisos para realizar esta operación."
        404 -> "El servicio solicitado todavía no está disponible."
        in 500..599 -> "El servidor no está disponible. Inténtalo más tarde."
        else -> "Error HTTP ${error.code()} al comunicarse con el servidor."
    }
    Result.failure(IOException(message, error))
} catch (error: IOException) {
    Result.failure(IOException("No se pudo conectar. Se conservarán los datos locales.", error))
} catch (error: Exception) {
    Result.failure(error)
}
