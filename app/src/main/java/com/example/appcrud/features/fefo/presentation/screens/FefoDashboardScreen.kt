package com.example.appcrud.features.fefo.presentation.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.appcrud.features.fefo.domain.model.FefoStatus
import com.example.appcrud.features.notifications.FarmaStockMessagingService
import com.example.appcrud.features.fefo.presentation.viewmodel.BatchItemUi
import com.example.appcrud.features.fefo.presentation.viewmodel.FefoDashboardUiState
import com.example.appcrud.features.fefo.presentation.viewmodel.FefoDashboardViewModel
import com.example.appcrud.ui.components.EmptyState
import com.example.appcrud.ui.components.ErrorRetryCard
import com.example.appcrud.ui.components.OfflineBanner
import com.example.appcrud.ui.components.PermissionSettingsDialog
import com.example.appcrud.ui.components.isPermissionPermanentlyDenied
import com.example.appcrud.ui.theme.BackgroundSurface
import com.example.appcrud.ui.theme.CardSurface
import com.example.appcrud.ui.theme.FefoAmberBg
import com.example.appcrud.ui.theme.FefoAmberText
import com.example.appcrud.ui.theme.FefoGreenBg
import com.example.appcrud.ui.theme.FefoGreenText
import com.example.appcrud.ui.theme.FefoRedBg
import com.example.appcrud.ui.theme.FefoRedText
import com.example.appcrud.ui.theme.TealPrimary
import com.example.appcrud.ui.theme.TextPrimary
import com.example.appcrud.ui.theme.TextSecondary

@Composable
fun FefoDashboardScreen(
    viewModel: FefoDashboardViewModel,
    onNavigateToReceiveBatch: () -> Unit,
    onNavigateToReportShrinkage: (String, String) -> Unit,
    onNavigateToReviewShrinkage: () -> Unit,
    onNavigateToContact: () -> Unit,
    onNavigateToStaff: () -> Unit,
    onLogout: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var permissionMessage by remember { mutableStateOf<String?>(null) }
    var permissionPermanent by remember { mutableStateOf(false) }

    fun showNotificationStatus() {
        FarmaStockMessagingService.ensureNotificationChannel(context)
        if (notificationsEnabled(context)) {
            permissionMessage = "Notificaciones FarmaStock activadas. Canal: Alertas FEFO."
            permissionPermanent = false
        } else {
            permissionMessage = "Las notificaciones están bloqueadas. Actívalas para recibir alertas de caducidad y mermas."
            permissionPermanent = true
        }
    }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            showNotificationStatus()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionMessage = "Activa las notificaciones para recibir alertas de caducidad y mermas."
            permissionPermanent = isPermissionPermanentlyDenied(
                context,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
            )
        }
    }

    NotificationSettingsDialog(
        message = permissionMessage,
        permanentlyDenied = permissionPermanent,
        onDismiss = { permissionMessage = null },
        onOpenSettings = { context.openNotificationSettings() },
    )

    FefoDashboardContent(
        uiState = uiState,
        onRetry = viewModel::loadInventory,
        onWithdrawBatch = viewModel::confirmPreventiveWithdrawal,
        onEditBatch = viewModel::updateBatch,
        onNavigateToReceiveBatch = onNavigateToReceiveBatch,
        onNavigateToReportShrinkage = onNavigateToReportShrinkage,
        onNavigateToReviewShrinkage = onNavigateToReviewShrinkage,
        onNavigateToContact = onNavigateToContact,
        onNavigateToStaff = onNavigateToStaff,
        onRequestNotifications = {
            FarmaStockMessagingService.ensureNotificationChannel(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                showNotificationStatus()
            }
        },
        onLogout = {
            viewModel.logout(onLogout)
        },
    )
}

private enum class FefoFilter { ALL, EXPIRING, EXPIRED, VALID }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FefoDashboardContent(
    uiState: FefoDashboardUiState,
    onRetry: () -> Unit,
    onWithdrawBatch: (String) -> Unit,
    onEditBatch: (com.example.appcrud.features.fefo.domain.model.BatchEditDraft) -> Unit,
    onNavigateToReceiveBatch: () -> Unit,
    onNavigateToReportShrinkage: (String, String) -> Unit,
    onNavigateToReviewShrinkage: () -> Unit,
    onNavigateToContact: () -> Unit,
    onNavigateToStaff: () -> Unit,
    onRequestNotifications: () -> Unit,
    onLogout: () -> Unit,
) {
    var filter by remember { mutableStateOf(FefoFilter.ALL) }
    val visibleBatches = when (filter) {
        FefoFilter.ALL -> uiState.batches
        FefoFilter.EXPIRING -> uiState.batches.filter { it.status == FefoStatus.AMBER }
        FefoFilter.EXPIRED -> uiState.batches.filter { it.status == FefoStatus.RED }
        FefoFilter.VALID -> uiState.batches.filter { it.status == FefoStatus.GREEN }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = TealPrimary,
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White,
                ),
                title = {
                    Column {
                        Text(
                            "FarmaStock",
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 1,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (uiState.isOffline) Icons.Default.CloudOff else Icons.Default.CloudDone,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (uiState.isOffline) {
                                    "${uiState.userRoleLabel} · Offline"
                                } else {
                                    uiState.userRoleLabel
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                            )
                        }
                    }
                },
                actions = {
                    if (uiState.isAdmin) {
                        IconButton(onClick = onNavigateToReviewShrinkage) {
                            Icon(Icons.Default.FactCheck, contentDescription = "Revisar mermas")
                        }
                        IconButton(onClick = onNavigateToStaff) {
                            Icon(Icons.Default.PersonAdd, contentDescription = "Administración de personal")
                        }
                    }
                    IconButton(onClick = onRequestNotifications) {
                        Icon(Icons.Default.Notifications, contentDescription = "Activar notificaciones")
                    }
                    IconButton(onClick = onNavigateToContact) {
                        Icon(Icons.Default.SupportAgent, contentDescription = "Contáctame")
                    }
                    IconButton(onClick = onLogout) {
                        Icon(Icons.Default.Logout, contentDescription = "Cerrar sesión")
                    }
                },
            )
        },
        floatingActionButton = {
            if (!uiState.isAdmin) {
                ExtendedFloatingActionButton(
                    onClick = onNavigateToReceiveBatch,
                    containerColor = TealPrimary,
                    contentColor = Color.White,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Recibir Lote", fontWeight = FontWeight.SemiBold) },
                )
            }
        },
        containerColor = BackgroundSurface,
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AlertSummaryCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.WarningAmber,
                    label = "Por vencer: ${uiState.expiringSoonCount}",
                    bgColor = FefoAmberBg,
                    contentColor = FefoAmberText,
                )
                AlertSummaryCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.ErrorOutline,
                    label = "Caducados: ${uiState.expiredCount}",
                    bgColor = FefoRedBg,
                    contentColor = FefoRedText,
                )
            }
            if (uiState.isOffline) {
                Spacer(Modifier.height(10.dp))
                OfflineBanner()
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "Inventario FEFO · Prioridad de salida",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = filter == FefoFilter.ALL,
                    onClick = { filter = FefoFilter.ALL },
                    label = { Text("Todos") },
                )
                FilterChip(
                    selected = filter == FefoFilter.EXPIRING,
                    onClick = { filter = FefoFilter.EXPIRING },
                    label = { Text("Por vencer ${uiState.expiringSoonCount}") },
                )
                FilterChip(
                    selected = filter == FefoFilter.EXPIRED,
                    onClick = { filter = FefoFilter.EXPIRED },
                    label = { Text("Caducados ${uiState.expiredCount}") },
                )
                FilterChip(
                    selected = filter == FefoFilter.VALID,
                    onClick = { filter = FefoFilter.VALID },
                    label = { Text("Vigentes") },
                )
            }
            Spacer(Modifier.height(10.dp))
            when {
                uiState.isLoading && uiState.batches.isEmpty() -> {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = TealPrimary)
                    }
                }
                uiState.errorMessage != null && uiState.batches.isEmpty() -> {
                    ErrorRetryCard(uiState.errorMessage.orEmpty(), onRetry)
                }
                uiState.batches.isEmpty() -> {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        EmptyState("No hay lotes registrados en esta sucursal.")
                    }
                }
                visibleBatches.isEmpty() -> {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        EmptyState("No hay lotes en este filtro.")
                    }
                }
                else -> {
                    uiState.errorMessage?.let {
                        ErrorRetryCard(it, onRetry)
                        Spacer(Modifier.height(10.dp))
                    }
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 88.dp),
                    ) {
                        items(visibleBatches, key = { it.id }) { batch ->
                            BatchFefoCard(
                                batch = batch,
                                showOperations = !uiState.isAdmin,
                                onWithdraw = { onWithdrawBatch(batch.id) },
                                onEdit = onEditBatch,
                                onReportShrinkage = {
                                    onNavigateToReportShrinkage(
                                        batch.id,
                                        "${batch.productName} · ${batch.batchCode}",
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlertSummaryCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    bgColor: Color,
    contentColor: Color,
) {
    Surface(
        modifier = modifier,
        color = bgColor,
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, contentColor.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, color = contentColor)
        }
    }
}

@Composable
private fun NotificationSettingsDialog(
    message: String?,
    permanentlyDenied: Boolean,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    if (message == null) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (permanentlyDenied) "Permiso bloqueado" else "Permiso necesario") },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                if (permanentlyDenied) onOpenSettings()
            }) {
                Text(if (permanentlyDenied) "Abrir Ajustes" else "Entendido")
            }
        },
        dismissButton = {
            if (permanentlyDenied) TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

private fun notificationsEnabled(context: Context): Boolean {
    val manager = context.getSystemService(android.app.NotificationManager::class.java)
    if (!manager.areNotificationsEnabled()) return false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = manager.getNotificationChannel(FarmaStockMessagingService.CHANNEL_ID)
        return channel == null || channel.importance != android.app.NotificationManager.IMPORTANCE_NONE
    }
    return true
}

private fun Context.openNotificationSettings() {
    startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        },
    )
}

@Composable
private fun BatchFefoCard(
    batch: BatchItemUi,
    showOperations: Boolean,
    onWithdraw: () -> Unit,
    onReportShrinkage: () -> Unit,
    onEdit: (com.example.appcrud.features.fefo.domain.model.BatchEditDraft) -> Unit,
) {
    val (badgeBg, badgeText, badgeLabel) = when (batch.status) {
        FefoStatus.GREEN -> Triple(FefoGreenBg, FefoGreenText, "Vigente · ${batch.daysRemaining} días")
        FefoStatus.AMBER -> Triple(FefoAmberBg, FefoAmberText, "Vence en ${batch.daysRemaining} días")
        FefoStatus.RED -> Triple(FefoRedBg, FefoRedText, "Caducado · Retirar")
    }
    var showDetails by remember(batch.id) { mutableStateOf(false) }
    var showEdit by remember(batch.id) { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                com.example.appcrud.features.fefo.presentation.components.BatchPhoto(
                    photoUri = batch.photoUri,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)),
                    contentDescription = "Foto de ${batch.productName}",
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(batch.productName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(
                        "Lote ${batch.batchCode} · ${batch.quantity} cajas",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                    Text(batch.branchName, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                }
            }
            Spacer(Modifier.height(10.dp))
            Surface(color = badgeBg, shape = RoundedCornerShape(20.dp)) {
                Text(
                    badgeLabel,
                    color = badgeText,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { showDetails = true }) { Text("Detalles") }
                TextButton(onClick = { showEdit = true }) { Text("Editar") }
            }
            if (showOperations && batch.status != FefoStatus.GREEN) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onWithdraw, modifier = Modifier.weight(1f)) {
                        Text("Confirmar Retiro")
                    }
                    TextButton(onClick = onReportShrinkage) {
                        Icon(Icons.Default.ReportProblem, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Merma")
                    }
                }
            }
        }
    }

    if (showDetails) {
        BatchDetailsDialog(
            batch = batch,
            onDismissRequest = { showDetails = false },
            onEditRequest = { showEdit = true },
        )
    }
    if (showEdit) {
        BatchEditDialog(
            batch = batch,
            onDismissRequest = { showEdit = false },
            onSave = { draft ->
                onEdit(draft)
                showEdit = false
            },
        )
    }
}
