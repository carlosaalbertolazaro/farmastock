package com.example.appcrud.features.fefo.presentation.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.appcrud.features.fefo.domain.model.FefoStatus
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
import com.example.appcrud.ui.theme.TealContainer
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
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionMessage = "Activa las notificaciones para recibir alertas de caducidad y mermas."
            permissionPermanent = isPermissionPermanentlyDenied(
                context,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
            )
        }
    }

    PermissionSettingsDialog(permissionMessage, permissionPermanent) {
        permissionMessage = null
    }

    FefoDashboardContent(
        uiState = uiState,
        onRetry = viewModel::loadInventory,
        onWithdrawBatch = viewModel::confirmPreventiveWithdrawal,
        onNavigateToReceiveBatch = onNavigateToReceiveBatch,
        onNavigateToReportShrinkage = onNavigateToReportShrinkage,
        onNavigateToReviewShrinkage = onNavigateToReviewShrinkage,
        onNavigateToContact = onNavigateToContact,
        onNavigateToStaff = onNavigateToStaff,
        onRequestNotifications = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        onLogout = {
            viewModel.logout()
            onLogout()
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FefoDashboardContent(
    uiState: FefoDashboardUiState,
    onRetry: () -> Unit,
    onWithdrawBatch: (String) -> Unit,
    onNavigateToReceiveBatch: () -> Unit,
    onNavigateToReportShrinkage: (String, String) -> Unit,
    onNavigateToReviewShrinkage: () -> Unit,
    onNavigateToContact: () -> Unit,
    onNavigateToStaff: () -> Unit,
    onRequestNotifications: () -> Unit,
    onLogout: () -> Unit,
) {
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
                        Text("FarmaStock", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            uiState.userRoleLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                    }
                },
                actions = {
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        ) {
                            Icon(
                                if (uiState.isOffline) Icons.Default.CloudOff else Icons.Default.CloudDone,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (uiState.isOffline) "Offline" else "Online",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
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
                else -> {
                    uiState.errorMessage?.let {
                        ErrorRetryCard(it, onRetry)
                        Spacer(Modifier.height(10.dp))
                    }
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 88.dp),
                    ) {
                        items(uiState.batches, key = { it.id }) { batch ->
                            BatchFefoCard(
                                batch = batch,
                                showOperations = !uiState.isAdmin,
                                onWithdraw = { onWithdrawBatch(batch.id) },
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
private fun BatchFefoCard(
    batch: BatchItemUi,
    showOperations: Boolean,
    onWithdraw: () -> Unit,
    onReportShrinkage: () -> Unit,
) {
    val (badgeBg, badgeText, badgeLabel) = when (batch.status) {
        FefoStatus.GREEN -> Triple(FefoGreenBg, FefoGreenText, "Vigente · ${batch.daysRemaining} días")
        FefoStatus.AMBER -> Triple(FefoAmberBg, FefoAmberText, "Vence en ${batch.daysRemaining} días")
        FefoStatus.RED -> Triple(FefoRedBg, FefoRedText, "Caducado · Retirar")
    }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(TealContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.Medication, contentDescription = null, tint = TealPrimary)
                }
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
            if (showOperations && batch.status != FefoStatus.GREEN) {
                Spacer(Modifier.height(10.dp))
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
}
