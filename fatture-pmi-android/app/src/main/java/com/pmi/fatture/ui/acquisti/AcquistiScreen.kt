package com.pmi.fatture.ui.acquisti

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pmi.fatture.data.model.DocumentoFornitore
import com.pmi.fatture.data.model.RigaFatturaFornitore
import com.pmi.fatture.ui.common.BrandFab
import com.pmi.fatture.ui.common.EntityCard
import com.pmi.fatture.ui.common.ErrorText
import com.pmi.fatture.ui.common.ItemList
import com.pmi.fatture.ui.common.LoadingBox
import com.pmi.fatture.ui.common.ScreenScaffold
import com.pmi.fatture.ui.common.StatusChip
import com.pmi.fatture.ui.common.eur
import com.pmi.fatture.ui.theme.StatAmber
import com.pmi.fatture.ui.theme.StatAmberText
import com.pmi.fatture.ui.theme.StatGreen
import com.pmi.fatture.ui.theme.StatGreenText
import java.time.LocalDate

@Composable
fun AcquistiScreen(vm: AcquistiViewModel) {
    LaunchedEffect(vm.filtroStato) { vm.load() }
    var editing by remember { mutableStateOf<DocumentoFornitore?>(null) }
    var createNew by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<DocumentoFornitore?>(null) }
    if (createNew || editing != null) {
        AcquistoDialog(vm, editing, onDismiss = {
            createNew = false
            editing = null
        }, onSave = {
            createNew = false
            editing = null
            vm.save(it)
        })
    }
    pendingDelete?.let { invoice ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Eliminare la fattura fornitore?") },
            text = { Text("Eliminare ${invoice.numero}? L'operazione non è reversibile.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    vm.delete(invoice)
                }) { Text("Elimina") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Annulla") } }
        )
    }
    ScreenScaffold(
        title = "Acquisti fornitori",
        floatingActionButton = {
            BrandFab(onClick = { createNew = true }) {
                androidx.compose.material3.Icon(Icons.Default.Add, "Nuova fattura fornitore")
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding)) {
            vm.notice?.let { Text(it, Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
            Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                FilterChip(selected = vm.filtroStato == null, onClick = { vm.filtroStato = null },
                    label = { Text("Tutti") }, modifier = Modifier.padding(end = 6.dp))
                FilterChip(selected = vm.filtroStato == "DA_PAGARE", onClick = { vm.filtroStato = "DA_PAGARE" },
                    label = { Text("Da pagare") }, modifier = Modifier.padding(end = 6.dp))
                FilterChip(selected = vm.filtroStato == "PAGATA", onClick = { vm.filtroStato = "PAGATA" },
                    label = { Text("Pagate") })
            }
            when {
                vm.loading -> LoadingBox()
                else -> ItemList(vm.documenti, "Nessun documento") { d ->
                    EntityCard {
                        Column {
                            Row(Modifier.fillMaxWidth()) {
                                Text(if (d.tipo == "FATTURA") "Fattura" else "Ordine",
                                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.weight(1f))
                                Text(d.numero, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(d.fornitoreNome, style = MaterialTheme.typography.bodyMedium)
                            Text("del ${d.data}${d.scadenza?.let { "  ·  scad. $it" } ?: ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(Modifier.fillMaxWidth().padding(top = 11.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                val regolare = d.stato == "PAGATA" || d.stato == "EVASA"
                                StatusChip(
                                    d.stato.replace('_', ' '),
                                    if (regolare) StatGreenText else StatAmberText,
                                    if (regolare) StatGreen else StatAmber
                                )
                                Spacer(Modifier.weight(1f))
                                Text(eur(d.totale), style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                            }
                            Row {
                                TextButton(onClick = { vm.setPaid(d, d.stato != "PAGATA") }) {
                                    Text(if (d.stato == "PAGATA") "Riapri" else "Segna pagata")
                                }
                                TextButton(onClick = { pendingDelete = d }) {
                                    Text("Elimina")
                                }
                                TextButton(onClick = { editing = d }) {
                                    androidx.compose.material3.Icon(Icons.Default.Edit, contentDescription = "Modifica")
                                }
                            }
                        }
                    }
                }
            }
            ErrorText(vm.error)
        }
    }
}

    @Composable
    private fun AcquistoDialog(
        vm: AcquistiViewModel,
        initial: DocumentoFornitore?,
        onDismiss: () -> Unit,
        onSave: (DocumentoFornitore) -> Unit
    ) {
        var supplierId by remember(initial, vm.fornitori) {
            mutableStateOf(initial?.fornitoreId ?: vm.fornitori.firstOrNull()?.id ?: 0L)
        }
        var supplierMenu by remember { mutableStateOf(false) }
        var number by remember(initial) { mutableStateOf(initial?.numero.orEmpty()) }
        var date by remember(initial) { mutableStateOf(initial?.data ?: LocalDate.now().toString()) }
        var dueDate by remember(initial) { mutableStateOf(initial?.scadenza.orEmpty()) }
        var paymentMethod by remember(initial) { mutableStateOf(initial?.metodoPagamento.orEmpty()) }
        var note by remember(initial) { mutableStateOf(initial?.note.orEmpty()) }
        val rows = remember(initial) {
            mutableStateListOf<RigaFatturaFornitore>().apply {
                addAll(initial?.righe.orEmpty().ifEmpty { listOf(RigaFatturaFornitore()) })
            }
        }
        var validationError by remember { mutableStateOf<String?>(null) }
        val supplier = vm.fornitori.firstOrNull { it.id == supplierId }

        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(if (initial == null) "Nuova fattura fornitore" else "Modifica fattura fornitore") },
            text = {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(7.dp)
                ) {
                    androidx.compose.foundation.layout.Box {
                        TextButton(onClick = { supplierMenu = true }) {
                            Text(supplier?.ragioneSociale ?: "Seleziona fornitore")
                        }
                        DropdownMenu(
                            expanded = supplierMenu,
                            onDismissRequest = { supplierMenu = false }
                        ) {
                            vm.fornitori.forEach { item ->
                                DropdownMenuItem(
                                    text = { Text(item.ragioneSociale) },
                                    onClick = {
                                        supplierId = item.id
                                        supplierMenu = false
                                    }
                                )
                            }
                        }
                    }
                    PurchaseField("Numero fattura *", number) { number = it }
                    PurchaseField("Data (AAAA-MM-GG) *", date) { date = it }
                    PurchaseField("Scadenza (AAAA-MM-GG)", dueDate) { dueDate = it }
                    rows.forEachIndexed { index, row ->
                        Text("Riga ${index + 1}", style = MaterialTheme.typography.labelLarge)
                        PurchaseField("Descrizione *", row.descrizione) {
                            rows[index] = row.copy(descrizione = it)
                        }
                        PurchaseField("Quantità", row.quantita.toPlainString()) {
                            rows[index] = row.copy(quantita = it.toBigDecimalOrNull() ?: java.math.BigDecimal.ZERO)
                        }
                        PurchaseField("Prezzo unitario", row.prezzoUnitario.toPlainString()) {
                            rows[index] = row.copy(prezzoUnitario = it.toBigDecimalOrNull() ?: java.math.BigDecimal.ZERO)
                        }
                        PurchaseField("Sconto (%)", row.scontoPercentuale.toPlainString()) {
                            rows[index] = row.copy(scontoPercentuale = it.toBigDecimalOrNull() ?: java.math.BigDecimal.ZERO)
                        }
                        PurchaseField("Aliquota IVA (%)", row.aliquotaIva.toPlainString()) {
                            rows[index] = row.copy(aliquotaIva = it.toBigDecimalOrNull() ?: java.math.BigDecimal.ZERO)
                        }
                        if (rows.size > 1) TextButton(onClick = { rows.removeAt(index) }) {
                            Text("Rimuovi riga")
                        }
                    }
                    TextButton(onClick = { rows.add(RigaFatturaFornitore()) }) {
                        androidx.compose.material3.Icon(Icons.Default.Add, contentDescription = null)
                        Text("Aggiungi riga")
                    }
                    PurchaseField("Metodo pagamento", paymentMethod) { paymentMethod = it }
                    PurchaseField("Note", note) { note = it }
                    validationError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val parsedDate = runCatching { LocalDate.parse(date) }.getOrNull()
                    val parsedDueDate = dueDate.takeIf { it.isNotBlank() }
                        ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    val validRows = vm.righeDaCampi(
                        rows.map { it.descrizione },
                        rows.map { it.quantita.toPlainString() },
                        rows.map { it.prezzoUnitario.toPlainString() },
                        rows.map { it.scontoPercentuale.toPlainString() },
                        rows.map { it.aliquotaIva.toPlainString() }
                    )
                    if (supplier == null || number.isBlank() || validRows == null
                        || number.length > 100 || parsedDate == null
                        || runCatching { LocalDate.parse(date) }.isFailure
                        || (dueDate.isNotBlank() && parsedDueDate == null)
                    ) {
                        validationError = "Controlla fornitore, numero, date e tutte le righe."
                    } else {
                        onSave(
                            DocumentoFornitore(
                                id = initial?.id ?: 0,
                                fornitoreId = supplier.id,
                                fornitoreNome = supplier.ragioneSociale,
                                numero = number.trim(),
                                data = date,
                                scadenza = dueDate.ifBlank { null },
                                metodoPagamento = paymentMethod.trim(),
                                note = note.trim(),
                                pagataIl = initial?.pagataIl,
                                righe = validRows
                            )
                        )
                    }
                }) { Text("Salva") }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
        )
    }

    @Composable
    private fun PurchaseField(label: String, value: String, onChange: (String) -> Unit) {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            label = { Text(label) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
