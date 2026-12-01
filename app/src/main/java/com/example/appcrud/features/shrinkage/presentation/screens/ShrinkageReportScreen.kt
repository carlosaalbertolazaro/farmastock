package com.example.appcrud.features.shrinkage.presentation.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.appcrud.features.shrinkage.presentation.viewmodel.ShrinkageReportViewModel
import com.example.appcrud.ui.components.PermissionSettingsDialog
import com.example.appcrud.ui.components.isPermissionPermanentlyDenied
import com.example.appcrud.ui.theme.BackgroundSurface
import com.example.appcrud.ui.theme.CardSurface
import com.example.appcrud.ui.theme.FefoRedText
import com.example.appcrud.ui.theme.TealPrimary
import com.example.appcrud.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShrinkageReportScreen(
    viewModel: ShrinkageReportViewModel,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var permissionMessage by remember { mutableStateOf<String?>(null) }
    var permissionPermanent by remember { mutableStateOf(false) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { success -> viewModel.onPhotoCaptured(success) }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.preparePhotoUri(takePictureLauncher::launch)
        } else {
            permissionMessage = "Se requiere la cámara para adjuntar evidencia fotográfica."
            permissionPermanent = isPermissionPermanentlyDenied(
                context,
                arrayOf(Manifest.permission.CAMERA),
            )
        }
    }
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.toggleRecording()
        } else {
            permissionMessage = "Se requiere el micrófono para grabar la nota de voz de merma."
            permissionPermanent = isPermissionPermanentlyDenied(
                context,
                arrayOf(Manifest.permission.RECORD_AUDIO),
            )
        }
    }

    LaunchedEffect(uiState.isSubmitted) {
        if (uiState.isSubmitted) onNavigateBack()
    }
    DisposableEffect(Unit) {
        onDispose(viewModel::discardTemporaryMedia)
    }
    PermissionSettingsDialog(permissionMessage, permissionPermanent) {
        permissionMessage = null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = TealPrimary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                ),
                title = { Text("Reportar Merma", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Regresar")
                    }
                },
            )
        },
        containerColor = BackgroundSurface,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (uiState.batchLabel.isNotBlank()) {
                Text(uiState.batchLabel, style = MaterialTheme.typography.titleMedium, color = TealPrimary)
            }
            Text("Motivo de merma", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = uiState.selectedReason == "Cadena de frío",
                    onClick = { viewModel.onReasonSelected("Cadena de frío") },
                    label = { Text("Cadena de frío") },
                    leadingIcon = {
                        Icon(Icons.Default.AcUnit, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                )
                FilterChip(
                    selected = uiState.selectedReason == "Empaque dañado",
                    onClick = { viewModel.onReasonSelected("Empaque dañado") },
                    label = { Text("Empaque dañado") },
                    leadingIcon = {
                        Icon(Icons.Default.BrokenImage, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                )
            }
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Nota de Voz Manos Libres (.m4a)", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilledIconButton(
                            onClick = {
                                if (uiState.isRecording) {
                                    viewModel.toggleRecording()
                                } else {
                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            shape = CircleShape,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (uiState.isRecording) FefoRedText else TealPrimary,
                            ),
                            modifier = Modifier.size(52.dp),
                        ) {
                            Icon(
                                if (uiState.isRecording) Icons.Default.Stop else Icons.Default.Mic,
                                contentDescription = "Grabar o detener nota de voz",
                                tint = Color.White,
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(
                                when {
                                    uiState.isRecording -> "Grabando audio en curso..."
                                    uiState.audioFilePath != null -> "Audio grabado listo para enviar"
                                    else -> "Toca el micrófono para dictar la falla"
                                },
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                "El recurso se libera al detener o salir",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Fotografía de evidencia", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (uiState.photoUri != null) "Evidencia adjuntada · Volver a tomar" else "Adjuntar foto del daño")
                    }
                }
            }
            OutlinedTextField(
                value = uiState.notes,
                onValueChange = viewModel::onNotesChange,
                label = { Text("Observaciones adicionales (opcional)") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
            )
            uiState.errorMessage?.let { Text(it, color = FefoRedText) }
            Button(
                onClick = viewModel::submitShrinkageReport,
                enabled = !uiState.isSubmitting && !uiState.isRecording,
                colors = ButtonDefaults.buttonColors(containerColor = FefoRedText),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                if (uiState.isSubmitting) {
                    CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text("Enviar Reporte de Merma", fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}
