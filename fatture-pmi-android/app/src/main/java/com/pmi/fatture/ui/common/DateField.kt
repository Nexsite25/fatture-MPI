package com.pmi.fatture.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val displayFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    allowEmpty: Boolean = false,
    suggestDueDate: Boolean = false
) {
    var open by remember { mutableStateOf(false) }
    val parsed = remember(value) { runCatching { LocalDate.parse(value) }.getOrNull() }
    val shown = parsed?.format(displayFormat) ?: if (value.isBlank()) "" else value
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        OutlinedTextField(
            value = shown,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(label) },
            placeholder = { Text("Seleziona data") },
            trailingIcon = {
                IconButton(onClick = { open = true }) {
                    Icon(Icons.Filled.DateRange, contentDescription = "Apri calendario")
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { onChange(LocalDate.now().toString()) }) { Text("Oggi") }
            if (suggestDueDate) {
                TextButton(onClick = {
                    val base = parsed ?: LocalDate.now()
                    onChange(base.plusDays(30).toString())
                }) { Text("+30 giorni") }
            }
            if (allowEmpty && value.isNotBlank()) {
                TextButton(onClick = { onChange("") }) { Text("Cancella") }
            }
        }
    }
    if (open) {
        val initial = (parsed ?: LocalDate.now())
            .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        onChange(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString())
                    }
                    open = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { open = false }) { Text("Annulla") }
            }
        ) {
            DatePicker(state)
        }
    }
}

fun coloreStato(etichetta: String): Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color> =
    when (etichetta) {
        "Pagata" -> androidx.compose.ui.graphics.Color(0xFF18855B) to androidx.compose.ui.graphics.Color(0xFFE5FAF0)
        "In scadenza" -> androidx.compose.ui.graphics.Color(0xFFB87D18) to androidx.compose.ui.graphics.Color(0xFFFFF7DE)
        "Scaduta" -> androidx.compose.ui.graphics.Color(0xFFB93A3A) to androidx.compose.ui.graphics.Color(0xFFFDECEC)
        else -> androidx.compose.ui.graphics.Color(0xFF2563EB) to androidx.compose.ui.graphics.Color(0xFFE8F0FE)
    }
