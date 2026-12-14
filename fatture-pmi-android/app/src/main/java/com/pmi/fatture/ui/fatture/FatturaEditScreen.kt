package com.pmi.fatture.ui.fatture

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.pmi.fatture.ui.common.ErrorText
import com.pmi.fatture.ui.common.InfoRow
import com.pmi.fatture.ui.common.ScreenScaffold
import com.pmi.fatture.ui.common.eur
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val NATURA_IVA_OPTIONS = listOf(
    "" to "Nessuna",
    "N1" to "N1 Escluse art.15",
    "N2.1" to "N2.1 Non soggette",
    "N2.2" to "N2.2 Non soggette altri",
    "N3.1" to "N3.1 Non imponibili",
    "N3.2" to "N3.2 Non imponibili",
    "N3.3" to "N3.3 Non imponibili",
    "N3.4" to "N3.4 Non imponibili",
    "N3.5" to "N3.5 Non imponibili",
    "N3.6" to "N3.6 Non imponibili",
    "N4" to "N4 Esenti",
    "N5" to "N5 Regime del margine",
    "N6.1" to "N6.1 Inversione contabile",
    "N6.9" to "N6.9 Inversione contabile altri",
    "N7" to "N7 IVA non esposta"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FatturaEditScreen(
    vm: FatturaEditViewModel,
    onSaved: (Long) -> Unit,
    onBack: () -> Unit,
    onPreview: (() -> Unit)? = null
) {
    LaunchedEffect(Unit) { vm.load() }
    LaunchedEffect(vm.savedFatturaId) { vm.savedFatturaId?.let(onSaved) }
    var showClientMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    val displayDate = remember(vm.data) {
        runCatching {
            LocalDate.parse(vm.data).format(DateTimeFormatter.ofPattern("dd/MM/uuuu"))
        }.getOrElse { vm.data }
    }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = runCatching {
            LocalDate.parse(vm.data).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }.getOrNull()
    )

    ScreenScaffold(title = "Nuova fattura", onBack = onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp)) {

            // --- Cliente (autocomplete) ---
            Text("Cliente", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = vm.ricercaCliente,
                onValueChange = {
                    vm.ricercaCliente = it
                    vm.clienteSelezionato = null
                    showClientMenu = it.isNotBlank()
                },
                label = { Text("Cerca cliente…") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused && vm.ricercaCliente.isNotBlank()) showClientMenu = true }
            )
            DropdownMenu(
                expanded = showClientMenu && vm.clienteSelezionato == null && vm.filtraClienti().isNotEmpty(),
                onDismissRequest = { showClientMenu = false }
            ) {
                vm.filtraClienti().take(12).forEach { c ->
                    DropdownMenuItem(
                        text = { Text(c.ragioneSociale) },
                        onClick = {
                            vm.clienteSelezionato = c
                            vm.ricercaCliente = c.ragioneSociale
                            showClientMenu = false
                        }
                    )
                }
            }
            if (vm.clienteSelezionato != null) {
                Text(
                    "Selezionato: ${vm.clienteSelezionato!!.ragioneSociale}",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }

            OutlinedTextField(
                value = displayDate,
                onValueChange = {},
                readOnly = true,
                label = { Text("Data") },
                trailingIcon = {
                    IconButton(onClick = { showDatePicker = true }) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = "Scegli data")
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp)
                    .clickable { showDatePicker = true }
            )
            if (showDatePicker) {
                DatePickerDialog(
                    onDismissRequest = { showDatePicker = false },
                    confirmButton = {
                        TextButton(onClick = {
                            datePickerState.selectedDateMillis?.let { millis ->
                                vm.data = Instant.ofEpochMilli(millis)
                                    .atZone(ZoneOffset.UTC)
                                    .toLocalDate()
                                    .toString()
                            }
                            showDatePicker = false
                        }) { Text("OK") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDatePicker = false }) { Text("Annulla") }
                    }
                ) {
                    DatePicker(state = datePickerState)
                }
            }
            Campo("Pagamento", vm.pagamento) { vm.pagamento = it }
            Campo("Note", vm.note) { vm.note = it }

            // --- Righe ---
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                Text("Righe (${vm.righe.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                var showPicker by remember { mutableStateOf(false) }
                TextButton(onClick = { showPicker = true }) { Icon(Icons.Filled.Add, null); Text("Da listino") }
                if (showPicker) {
                    AlertDialog(
                        onDismissRequest = { showPicker = false },
                        title = { Text("Scegli prodotto/servizio") },
                        text = {
                            Column {
                                vm.prodotti.filter { it.attivo }.forEach { p ->
                                    Text(
                                        "${p.descrizione} — ${eur(p.prezzo)}",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { vm.aggiungiRigaDaProdotto(p); showPicker = false }
                                            .padding(vertical = 10.dp)
                                    )
                                }
                            }
                        },
                        confirmButton = { TextButton(onClick = { showPicker = false }) { Text("Chiudi") } }
                    )
                }
            }

            vm.righe.forEachIndexed { i, r ->
                RigaEditor(
                    riga = r,
                    onChange = { vm.aggiornaRiga(i, it) },
                    onRemove = { vm.rimuoviRiga(i) }
                )
            }

            HorizontalDivider(Modifier.padding(vertical = 10.dp))
            InfoRow("Imponibile", eur(vm.imponibile))
            InfoRow("IVA", eur(vm.iva))
            Row(Modifier.fillMaxWidth()) {
                Text("Totale", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text(eur(vm.totale), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(16.dp))
            if (onPreview != null) {
                OutlinedButton(
                    onClick = {
                        val bozza = vm.buildBozza()
                        if (bozza == null) {
                            vm.error = "Selezionare un cliente e almeno una riga per l'anteprima."
                        } else {
                            InvoicePreviewDraftStore.draft = bozza
                            onPreview()
                        }
                    },
                    enabled = !vm.saving,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Filled.Visibility, contentDescription = "Anteprima")
                    Spacer(Modifier.width(6.dp))
                    Text("Anteprima")
                }
                Spacer(Modifier.height(8.dp))
            }
            Button(
                onClick = { vm.salva() },
                enabled = !vm.saving,
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                if (vm.saving) CircularProgressIndicator(Modifier.height(24.dp))
                else {
                    Icon(Icons.Filled.Check, contentDescription = "Salva fattura")
                    Spacer(Modifier.width(6.dp))
                    Text("Salva fattura", fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(8.dp))
            ErrorText(vm.error)
        }
    }
}

@Composable
private fun Campo(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) },
        singleLine = true, shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
    )
}

@Composable
private fun RigaEditor(riga: com.pmi.fatture.data.model.RigaFattura,
                       onChange: (com.pmi.fatture.data.model.RigaFattura) -> Unit,
                       onRemove: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = riga.descrizione,
                    onValueChange = { onChange(riga.copy(descrizione = it)) },
                    label = { Text("Descrizione") },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onRemove) { Icon(Icons.Filled.Delete, "Rimuovi") }
            }
            Row {
                NumField("Q.tà", riga.quantita, Modifier.weight(1f)) { onChange(riga.copy(quantita = it)) }
                Spacer(Modifier.padding(2.dp))
                NumField("Prezzo", riga.prezzoUnitario, Modifier.weight(1.4f)) { onChange(riga.copy(prezzoUnitario = it)) }
                Spacer(Modifier.padding(2.dp))
                NumField("Sconto %", riga.scontoPercentuale, Modifier.weight(1f)) { onChange(riga.copy(scontoPercentuale = it)) }
                Spacer(Modifier.padding(2.dp))
                NumField("IVA %", riga.aliquotaIva, Modifier.weight(1f)) {
                    val updated = riga.copy(aliquotaIva = it)
                    onChange(
                        if (it.compareTo(BigDecimal.ZERO) != 0 && updated.naturaIva.isNotBlank())
                            updated.copy(naturaIva = "")
                        else updated
                    )
                }
            }
            var showNatura by remember { mutableStateOf(false) }
            val naturaLabel = NATURA_IVA_OPTIONS.find { it.first == riga.naturaIva }?.second
                ?: riga.naturaIva.ifBlank { "Nessuna" }
            OutlinedTextField(
                value = naturaLabel,
                onValueChange = {},
                readOnly = true,
                label = { Text("Natura IVA") },
                trailingIcon = {
                    TextButton(onClick = { showNatura = true }) { Text("Scegli") }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clickable { showNatura = true }
            )
            DropdownMenu(expanded = showNatura, onDismissRequest = { showNatura = false }) {
                NATURA_IVA_OPTIONS.forEach { (code, label) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            onChange(
                                riga.copy(
                                    naturaIva = code,
                                    aliquotaIva = if (code.isNotBlank()) BigDecimal.ZERO else riga.aliquotaIva
                                )
                            )
                            showNatura = false
                        }
                    )
                }
            }
            Text("Importo: ${eur(riga.imponibile)} + IVA ${eur(riga.iva)}",
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.align(Alignment.End))
        }
    }
}

@Composable
private fun NumField(label: String, value: java.math.BigDecimal, modifier: Modifier,
                     onChange: (java.math.BigDecimal) -> Unit) {
    OutlinedTextField(
        value = value.toPlainString(),
        onValueChange = { v ->
            v.replace(",", ".").toBigDecimalOrNull()?.let(onChange)
        },
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = modifier
    )
}
