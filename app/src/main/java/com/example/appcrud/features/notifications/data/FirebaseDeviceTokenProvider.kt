package com.example.appcrud.features.notifications.data

import android.content.Context
import com.example.appcrud.features.notifications.domain.repository.DeviceTokenProvider
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import kotlin.coroutines.resume

class FirebaseDeviceTokenProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) : DeviceTokenProvider {
    override suspend fun currentToken(): Result<String> {
        if (FirebaseApp.getApps(context).isEmpty()) {
            return Result.failure(
                IllegalStateException(
                    "Firebase no está configurado. Agrega google-services.json para habilitar FCM.",
                ),
            )
        }
        return try {
            suspendCancellableCoroutine { continuation ->
                FirebaseMessaging.getInstance().token
                    .addOnSuccessListener { token ->
                        if (continuation.isActive) continuation.resume(Result.success(token))
                    }
                    .addOnFailureListener { error ->
                        if (continuation.isActive) continuation.resume(Result.failure(error))
                    }
            }
        } catch (error: Exception) {
            Result.failure(error)
        }
    }
}
