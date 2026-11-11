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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.pmi.fatture.ui.common.DateField
import com.pmi.fatture.ui.common.ErrorText
import com.pmi.fatture.ui.common.InfoRow
import com.pmi.fatture.ui.common.ScreenScaffold
import com.pmi.fatture.ui.common.eur

@Composable
fun FatturaEditScreen(vm: FatturaEditViewModel, onSaved: (Long) -> Unit, onBack: () -> Unit) {
    LaunchedEffect(Unit) { vm.load() }
    LaunchedEffect(vm.savedFatturaId) { vm.savedFatturaId?.let(onSaved) }

    ScreenScaffold(title = "Nuova fattura", onBack = onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp)) {

            // --- Cliente ---
            Text("Cliente", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = vm.ricercaCliente,
                onValueChange = { vm.ricercaCliente = it; vm.clienteSelezionato = null },
                label = { Text("Cerca cliente…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (vm.clienteSelezionato == null) {
                LazyRow(Modifier.padding(vertical = 6.dp)) {
                    items(vm.filtraClienti()) { c ->
                        FilterChip(
                            selected = false,
                            onClick = { vm.clienteSelezionato = c; vm.ricercaCliente = c.ragioneSociale },
                            label = { Text(c.ragioneSociale) },
                            modifier = Modifier.padding(end = 6.dp)
                        )
                    }
                }
            } else {
                Text("✓ ${vm.clienteSelezionato!!.ragioneSociale}",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 4.dp))
            }

            DateField("Data fattura", vm.data, { vm.data = it })
            DateField(
                "Scadenza",
                vm.scadenza,
                { vm.scadenza = it },
                allowEmpty = true,
                suggestDueDate = true
            )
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
            Button(
                onClick = { vm.salva() },
                enabled = !vm.saving,
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                if (vm.saving) CircularProgressIndicator(Modifier.height(24.dp))
                else {
                    Icon(Icons.Filled.Check, contentDescription = null)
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
                NumField("IVA %", riga.aliquotaIva, Modifier.weight(1f)) { onChange(riga.copy(aliquotaIva = it)) }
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
