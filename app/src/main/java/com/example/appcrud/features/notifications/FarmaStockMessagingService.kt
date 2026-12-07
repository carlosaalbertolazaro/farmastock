package com.example.appcrud.features.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.appcrud.MainActivity
import com.example.appcrud.R
import com.example.appcrud.core.storage.AppNotificationDao
import com.example.appcrud.core.storage.AppNotificationEntity
import com.example.appcrud.features.notifications.domain.usecase.RegisterDeviceTokenUseCase
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@AndroidEntryPoint
class FarmaStockMessagingService : FirebaseMessagingService() {
    @Inject lateinit var registerDeviceToken: RegisterDeviceTokenUseCase
    @Inject lateinit var appNotificationDao: AppNotificationDao
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel(this)
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        serviceScope.launch { registerDeviceToken(token) }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.notification?.title ?: message.data["title"] ?: "Alerta FarmaStock"
        val body = message.notification?.body
            ?: message.data["body"]
            ?: "Revisa la prioridad de salida de tus lotes."
        val batchId = message.data["batchId"]
        val route = message.data["route"].orEmpty()
        val deepLink = deepLinkFor(route, batchId)
        val notificationId = message.messageId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val createdAt = System.currentTimeMillis()

        serviceScope.launch {
            appNotificationDao.upsert(
                AppNotificationEntity(
                    id = notificationId,
                    title = title,
                    body = body,
                    deepLink = deepLink,
                    route = route,
                    batchId = batchId,
                    createdAt = createdAt,
                    readAt = null,
                    sourceMessageId = message.messageId,
                ),
            )
        }

        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(deepLink), this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            notificationId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(notificationId.hashCode(), notification)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun deepLinkFor(route: String, batchId: String?): String = when {
        route == "shrinkage-review" -> "farmastock://mermas/revision"
        route == "contact" -> "farmastock://contacto"
        route == "staff" -> "farmastock://admin/staff"
        route == "shrinkage" && !batchId.isNullOrBlank() -> "farmastock://shrinkage/$batchId"
        !batchId.isNullOrBlank() -> "farmastock://shrinkage/$batchId"
        else -> "farmastock://dashboard"
    }

    companion object {
        const val CHANNEL_ID = "fefo_alerts"

        fun ensureNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Alertas FEFO",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "Caducidades, retiros preventivos y revisión de mermas"
                },
            )
        }
    }
}
