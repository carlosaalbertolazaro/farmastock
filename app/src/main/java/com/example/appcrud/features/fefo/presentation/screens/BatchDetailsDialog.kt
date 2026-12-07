package com.example.appcrud.features.fefo.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.appcrud.features.fefo.domain.model.FefoStatus
import com.example.appcrud.features.fefo.presentation.components.BatchPhoto
import com.example.appcrud.features.fefo.presentation.viewmodel.BatchItemUi
import com.example.appcrud.ui.theme.TextSecondary

@Composable
fun BatchDetailsDialog(
    batch: BatchItemUi,
    onDismissRequest: () -> Unit,
    onEditRequest: () -> Unit,
    canEdit: Boolean = false,
) {
    val statusLabel = when (batch.status) {
        FefoStatus.GREEN -> "Vigente · ${batch.daysRemaining} días"
        FefoStatus.AMBER -> "Por vencer · ${batch.daysRemaining} días"
        FefoStatus.RED -> "Caducado · retirar"
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text("Detalles del lote", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BatchPhoto(
                    photoUri = batch.photoUri,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(14.dp)),
                    contentDescription = "Foto del empaque de ${batch.productName}",
                )
                Spacer(Modifier.height(4.dp))
                Text(batch.productName, style = MaterialTheme.typography.titleMedium)
                DetailLine("Número de lote", batch.batchCode)
                DetailLine("Cantidad", "${batch.quantity} cajas")
                DetailLine("Caducidad", batch.expirationDate)
                DetailLine("Estado", statusLabel)
                DetailLine("Sucursal", batch.branchName)
            }
        },
        confirmButton = {
            if (canEdit) {
                Button(onClick = {
                    onDismissRequest()
                    onEditRequest()
                }) { Text("Editar") }
            } else {
                TextButton(onClick = onDismissRequest) { Text("Cerrar") }
            }
        },
        dismissButton = if (canEdit) {
            { TextButton(onClick = onDismissRequest) { Text("Cerrar") } }
        } else null,
    )
}

@Composable
private fun DetailLine(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
