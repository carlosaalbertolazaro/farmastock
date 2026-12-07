package com.example.appcrud.features.fefo.presentation.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.appcrud.features.fefo.domain.model.BatchEditDraft
import com.example.appcrud.features.fefo.presentation.viewmodel.BatchItemUi
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchEditDialog(
    batch: BatchItemUi,
    onDismissRequest: () -> Unit,
    onSave: (BatchEditDraft) -> Unit,
) {
    var productName by remember(batch.id) { mutableStateOf(batch.productName) }
    var batchCode by remember(batch.id) { mutableStateOf(batch.batchCode) }
    var expirationDate by remember(batch.id) { mutableStateOf(batch.expirationDate) }
    var quantity by remember(batch.id) { mutableStateOf(batch.quantity.toString()) }
    var validationError by remember(batch.id) { mutableStateOf<String?>(null) }
    var showDatePicker by remember(batch.id) { mutableStateOf(false) }

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = expirationToPickerMillis(expirationDate),
    )

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            expirationDate = pickerMillisToExpiration(millis)
                        }
                        showDatePicker = false
                    },
                    enabled = datePickerState.selectedDateMillis != null,
                ) { Text("Aceptar") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancelar") }
            },
        ) {
            DatePicker(state = datePickerState, showModeToggle = false)
        }
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text("Editar lote", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = productName,
                    onValueChange = { productName = it; validationError = null },
                    label = { Text("Producto") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = batchCode,
                    onValueChange = { batchCode = it; validationError = null },
                    label = { Text("Número de Lote") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = expirationDate,
                        onValueChange = {},
                        label = { Text("Caducidad") },
                        placeholder = { Text("Seleccionar") },
                        readOnly = true,
                        singleLine = true,
                        trailingIcon = {
                            Icon(Icons.Default.CalendarMonth, contentDescription = "Seleccionar caducidad")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Box(
                        Modifier
                            .matchParentSize()
                            .clickable(onClickLabel = "Seleccionar fecha de caducidad") {
                                showDatePicker = true
                            },
                    )
                }
                OutlinedTextField(
                    value = quantity,
                    onValueChange = { quantity = it; validationError = null },
                    label = { Text("Cantidad") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                validationError?.let { Text(it) }
            }
        },
        confirmButton = {
            Button(onClick = {
                val parsedQuantity = quantity.toIntOrNull()
                when {
                    productName.isBlank() -> validationError = "El producto es obligatorio."
                    batchCode.isBlank() -> validationError = "El número de lote es obligatorio."
                    expirationToPickerMillis(expirationDate) == null -> {
                        validationError = "La caducidad debe usar el formato YYYY-MM-DD."
                    }
                    parsedQuantity == null || parsedQuantity <= 0 -> {
                        validationError = "La cantidad debe ser mayor que cero."
                    }
                    else -> onSave(
                        BatchEditDraft(
                            id = batch.id,
                            productName = productName.trim(),
                            batchCode = batchCode.trim(),
                            expirationDate = expirationDate,
                            quantity = parsedQuantity,
                        ),
                    )
                }
            }) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) { Text("Cancelar") }
        },
    )
}

private fun expirationToPickerMillis(value: String): Long? = try {
    LocalDate.parse(value)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli()
} catch (_: Exception) {
    null
}

private fun pickerMillisToExpiration(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()
