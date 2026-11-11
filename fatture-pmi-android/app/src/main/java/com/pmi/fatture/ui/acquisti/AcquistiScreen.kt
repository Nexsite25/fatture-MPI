package com.pmi.fatture.ui.acquisti

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pmi.fatture.data.model.DocumentoFornitore
import com.pmi.fatture.data.model.RigaFatturaFornitore
import com.pmi.fatture.ui.common.DateField
import com.pmi.fatture.ui.common.ErrorText
import com.pmi.fatture.ui.common.coloreStato
import com.pmi.fatture.data.model.etichettaStato
import com.pmi.fatture.ui.common.ItemList
import com.pmi.fatture.ui.common.LoadingBox
import com.pmi.fatture.ui.common.ScreenScaffold
import com.pmi.fatture.ui.common.eur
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
            FloatingActionButton(
                onClick = { createNew = true }
            ) { androidx.compose.material3.Icon(Icons.Default.Add, "Nuova fattura fornitore") }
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
                    Card(
                        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)
                        )
                    ) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 15.dp)) {
                            Row(Modifier.fillMaxWidth()) {
                                Text(when (d.tipoRegistrato) {
                                    "PREVISTO" -> "Previsto"
                                    "ORDINE_LAVORO" -> "Ordine di lavoro"
                                    else -> "Fattura"
                                },
                                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.weight(1f))
                                Text(d.numero, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(d.fornitoreNome, style = MaterialTheme.typography.bodyMedium)
                            Text("del ${d.data}${d.scadenza?.let { "  ·  scad. $it" } ?: ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(Modifier.fillMaxWidth().padding(top = 11.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                val etichetta = etichettaStato(d.pagataIl != null, d.scadenza)
                                val (stateColor, stateBackground) = coloreStato(etichetta)
                                Surface(
                                    color = stateBackground,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(etichetta,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = stateColor,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                                }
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
        var purchaseType by remember(initial) {
            mutableStateOf(initial?.tipoRegistrato ?: "FATTURA_EFFETTIVA")
        }
        var typeMenu by remember { mutableStateOf(false) }
        val purchaseTypes = listOf(
            "FATTURA_EFFETTIVA" to "Fattura effettiva",
            "PREVISTO" to "Previsto",
            "ORDINE_LAVORO" to "Ordine di lavoro"
        )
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
                    androidx.compose.foundation.layout.Box {
                        TextButton(onClick = { typeMenu = true }) {
                            Text(purchaseTypes.firstOrNull { it.first == purchaseType }?.second
                                ?: "Tipo acquisto")
                        }
                        DropdownMenu(expanded = typeMenu, onDismissRequest = { typeMenu = false }) {
                            purchaseTypes.forEach { (value, label) ->
                                DropdownMenuItem(text = { Text(label) }, onClick = {
                                    purchaseType = value
                                    typeMenu = false
                                })
                            }
                        }
                    }
                    PurchaseField("Numero fattura *", number) { number = it }
                    DateField("Data fattura", date, { date = it })
                    DateField("Scadenza", dueDate, { dueDate = it }, allowEmpty = true, suggestDueDate = true)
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
                                tipoAcquisto = purchaseType,
                                numero = number.trim(),
                                data = date,
                                scadenza = dueDate.ifBlank { null },
                                metodoPagamento = paymentMethod.trim(),
                                note = note.trim(),
                                pagataIl = initial?.pagataIl,
                                metodoPagamentoDettaglio = initial?.metodoPagamentoDettaglio.orEmpty(),
                                importoPrevisto = initial?.importoPrevisto,
                                riferimentoOrdineLavoro = initial?.riferimentoOrdineLavoro.orEmpty(),
                                statoFatturazione = initial?.statoFatturazione.orEmpty(),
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
