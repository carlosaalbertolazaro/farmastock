package com.example.appcrud.features.fefo.presentation.components

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.appcrud.ui.theme.TealContainer
import com.example.appcrud.ui.theme.TealPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun BatchPhoto(
    photoUri: String?,
    modifier: Modifier = Modifier,
    contentDescription: String? = "Foto del lote",
) {
    val context = LocalContext.current
    val imageBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = photoUri) {
        value = photoUri?.takeIf { it.isNotBlank() }?.let { loadImage(context, it) }
    }

    val loaded = imageBitmap
    if (loaded != null) {
        Image(
            bitmap = loaded,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        Box(
            modifier = modifier.background(TealContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Default.Medication,
                contentDescription = null,
                tint = TealPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private suspend fun loadImage(context: Context, rawUri: String): ImageBitmap? =
    withContext(Dispatchers.IO) {
        try {
            if (rawUri.startsWith("data:image/")) {
                val encoded = rawUri.substringAfter(',').trim()
                val bytes = Base64.decode(encoded, Base64.DEFAULT)
                return@withContext BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }
            val uri = if (rawUri.startsWith("/")) {
                Uri.fromFile(File(rawUri))
            } else {
                Uri.parse(rawUri)
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        } catch (_: Exception) {
            null
        }
    }
