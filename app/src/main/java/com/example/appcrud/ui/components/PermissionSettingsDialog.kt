package com.example.appcrud.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat

@Composable
fun PermissionSettingsDialog(
    message: String?,
    permanentlyDenied: Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    if (message == null) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (permanentlyDenied) "Permiso bloqueado" else "Permiso necesario") },
        text = { Text(message) },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    if (permanentlyDenied) context.openApplicationSettings()
                },
            ) {
                Text(if (permanentlyDenied) "Abrir Ajustes" else "Entendido")
            }
        },
        dismissButton = {
            if (permanentlyDenied) TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

fun isPermissionPermanentlyDenied(context: Context, permissions: Array<String>): Boolean {
    val activity = context.findActivity() ?: return false
    return permissions.none { permission ->
        ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
    }
}

private fun Context.openApplicationSettings() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        },
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
