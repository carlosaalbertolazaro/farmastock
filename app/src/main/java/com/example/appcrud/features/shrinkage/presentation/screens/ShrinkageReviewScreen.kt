package com.example.appcrud.features.shrinkage.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.appcrud.features.shrinkage.domain.model.ShrinkageReviewStatus
import com.example.appcrud.features.shrinkage.presentation.viewmodel.ShrinkageReviewViewModel
import com.example.appcrud.ui.components.EmptyState
import com.example.appcrud.ui.components.ErrorRetryCard
import com.example.appcrud.ui.components.OfflineBanner
import com.example.appcrud.ui.theme.BackgroundSurface
import com.example.appcrud.ui.theme.FefoAmberBg
import com.example.appcrud.ui.theme.FefoAmberText
import com.example.appcrud.ui.theme.FefoGreenBg
import com.example.appcrud.ui.theme.FefoGreenText
import com.example.appcrud.ui.theme.FefoRedBg
import com.example.appcrud.ui.theme.FefoRedText
import com.example.appcrud.ui.theme.TealPrimary
import com.example.appcrud.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShrinkageReviewScreen(
    viewModel: ShrinkageReviewViewModel,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = TealPrimary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                ),
                title = { Text("Aprobación de Mermas") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Regresar")
                    }
                },
            )
        },
        containerColor = BackgroundSurface,
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            if (uiState.isOffline) {
                OfflineBanner()
                Spacer(Modifier.height(12.dp))
            }
            when {
                uiState.isLoading && uiState.reports.isEmpty() -> {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                uiState.errorMessage != null && uiState.reports.isEmpty() -> {
                    ErrorRetryCard(uiState.errorMessage.orEmpty(), viewModel::loadReports)
                }
                uiState.reports.isEmpty() -> {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        EmptyState("No hay reportes de merma para revisar.")
                    }
                }
                else -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(uiState.reports, key = { it.id }) { report ->
                            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp)) {
                                    Text(report.batchLabel, style = MaterialTheme.typography.titleMedium)
                                    Text(report.reason, color = TextSecondary)
                                    if (report.notes.isNotBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(report.notes, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    val (label, background, foreground) = when (report.reviewStatus) {
                                        ShrinkageReviewStatus.PENDING -> Triple("Pendiente", FefoAmberBg, FefoAmberText)
                                        ShrinkageReviewStatus.APPROVED -> Triple("Aprobada", FefoGreenBg, FefoGreenText)
                                        ShrinkageReviewStatus.REJECTED -> Triple("Rechazada", FefoRedBg, FefoRedText)
                                    }
                                    Surface(color = background, shape = RoundedCornerShape(20.dp)) {
                                        Text(label, color = foreground, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                                    }
                                    if (report.reviewStatus == ShrinkageReviewStatus.PENDING) {
                                        Spacer(Modifier.height(12.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { viewModel.review(report.id, true) },
                                                modifier = Modifier.weight(1f),
                                            ) { Text("Aprobar") }
                                            OutlinedButton(
                                                onClick = { viewModel.review(report.id, false) },
                                                modifier = Modifier.weight(1f),
                                            ) { Text("Rechazar") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
