package com.pmi.fatture.ui.registri

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.pmi.fatture.data.model.DocumentoCommerciale
import com.pmi.fatture.data.model.DocumentoTrasporto
import com.pmi.fatture.data.model.RigaDocumentoCommerciale
import com.pmi.fatture.data.model.RigaDocumentoTrasporto
import com.pmi.fatture.data.model.RiepilogoIva
import com.pmi.fatture.data.model.VersamentoIva
import com.pmi.fatture.ui.common.DateField
import com.pmi.fatture.ui.common.ErrorText
import com.pmi.fatture.ui.common.ItemList
import com.pmi.fatture.ui.common.LoadingBox
import com.pmi.fatture.ui.common.ScreenScaffold
import com.pmi.fatture.ui.common.ShareUtils
import com.pmi.fatture.ui.common.eur
import java.math.BigDecimal
import java.time.LocalDate

@Composable
fun DocumentiCommercialiScreen(vm: RegistriViewModel) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { vm.loadCommerciali() }
    var editing by remember { mutableStateOf<DocumentoCommerciale?>(null) }
    var deleting by remember { mutableStateOf<DocumentoCommerciale?>(null) }
    var purchaseConversion by remember { mutableStateOf<DocumentoCommerciale?>(null) }
    purchaseConversion?.let { document ->
        PurchaseConversionDialog(
            onDismiss = { purchaseConversion = null },
            onConfirm = { details ->
                purchaseConversion = null
                vm.convert(document, "purchase-invoice", details)
            }
        )
    }
    editing?.let { initial ->
        CommercialeDialog(initial, onDismiss = { editing = null }) {
            editing = null
            vm.save(it)
        }
    }
    deleting?.let { document ->
        DeleteDialog("documento commerciale", document.numeroCommerciale(), {
            deleting = null
            vm.delete(document)
        }) { deleting = null }
    }
    ScreenScaffold(
        title = "Preventivi e ordini",
        floatingActionButton = {
            FloatingActionButton(onClick = { editing = DocumentoCommerciale(anno = LocalDate.now().year) }) {
                Icon(Icons.Default.Add, contentDescription = "Nuovo documento")
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding)) {
            vm.notice?.let { Text(it, Modifier.padding(horizontal = 16.dp)) }
            TextButton(
                onClick = {
                    vm.esportaExcelCommerciali { bytes ->
                        ShareUtils.shareBytes(
                            context,
                            bytes,
                            "documenti-commerciali.xlsx",
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                        )
                    }
                },
                modifier = Modifier.padding(horizontal = 12.dp)
            ) { Text("Esporta Excel") }
            when {
                vm.loading -> LoadingBox()
                else -> ItemList(vm.documentiCommerciali, "Nessun preventivo o ordine") { document ->
                    Card(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(
                                "${document.categoria} · ${document.tipo}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(document.numeroCommerciale(), style = MaterialTheme.typography.labelMedium)
                            Text(document.controparte, style = MaterialTheme.typography.bodyMedium)
                            Text(document.oggetto, style = MaterialTheme.typography.bodySmall)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                Text(eur(document.totale), style = MaterialTheme.typography.titleMedium)
                                TextButton(onClick = { vm.duplicaCommerciale(document) }) { Text("Duplica") }
                                TextButton(onClick = {
                                    vm.esportaPdfCommerciale(document) { bytes ->
                                        ShareUtils.shareBytes(
                                            context,
                                            bytes,
                                            "${document.numeroCommerciale()}.pdf",
                                            "application/pdf"
                                        )
                                    }
                                }) { Text("PDF") }
                                val converted = document.conversione.isNotBlank()
                                        || document.ddtCreato || document.fatturaVenditaCreata
                                        || document.fatturaFornitoreRegistrata
                                if (!converted) {
                                    IconButton(onClick = { editing = document }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Modifica")
                                    }
                                    IconButton(onClick = { deleting = document }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Elimina")
                                    }
                                }
                            }
                            if (document.tipo == "VENDITA" && !document.ddtCreato) {
                                TextButton(onClick = { vm.convert(document, "delivery-note") }) {
                                    Text("Crea DDT")
                                }
                            }
                            if (document.tipo == "VENDITA" && !document.fatturaVenditaCreata) {
                                TextButton(onClick = { vm.convert(document, "sales-invoice") }) {
                                    Text("Crea fattura")
                                }
                            }
                            if (document.tipo == "ACQUISTO" && !document.fatturaFornitoreRegistrata) {
                                TextButton(onClick = { purchaseConversion = document }) {
                                    Text("Registra fattura fornitore")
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
private fun CommercialeDialog(
    initial: DocumentoCommerciale,
    onDismiss: () -> Unit,
    onSave: (DocumentoCommerciale) -> Unit
) {
    var value by remember(initial) { mutableStateOf(initial) }
    var date by remember(initial) { mutableStateOf(initial.data.ifBlank { LocalDate.now().toString() }) }
    val rows = remember(initial) {
        mutableStateListOf<RigaDocumentoCommerciale>().apply {
            addAll(initial.righe.ifEmpty { listOf(RigaDocumentoCommerciale()) })
        }
    }
    var validation by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "Nuovo documento" else "Modifica documento") },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("PREVENTIVO", "ORDINE").forEach { category ->
                        FilterChip(
                            selected = value.categoria == category,
                            onClick = { value = value.copy(categoria = category) },
                            label = { Text(category) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("VENDITA", "ACQUISTO").forEach { type ->
                        FilterChip(
                            selected = value.tipo == type,
                            onClick = { value = value.copy(tipo = type) },
                            label = { Text(type) }
                        )
                    }
                }
                RegisterField("ID cliente/fornitore", value.controparteId.takeIf { it > 0 }?.toString().orEmpty()) {
                    value = value.copy(controparteId = it.toLongOrNull() ?: 0)
                }
                RegisterField("Controparte", value.controparte) { value = value.copy(controparte = it) }
                DateField("Data", date, { date = it })
                RegisterField("Oggetto", value.oggetto) { value = value.copy(oggetto = it) }
                rows.forEachIndexed { index, row ->
                    Text("Riga ${index + 1}", style = MaterialTheme.typography.labelLarge)
                    RegisterField("Descrizione", row.descrizione) {
                        rows[index] = row.copy(descrizione = it)
                    }
                    RegisterField("Quantità", row.quantita.toPlainString()) {
                        rows[index] = row.copy(quantita = it.toBigDecimalOrNull() ?: BigDecimal.ZERO)
                    }
                    RegisterField("Prezzo unitario", row.prezzoUnitario.toPlainString()) {
                        rows[index] = row.copy(prezzoUnitario = it.toBigDecimalOrNull() ?: BigDecimal.ZERO)
                    }
                    RegisterField("Sconto %", row.scontoPercentuale.toPlainString()) {
                        rows[index] = row.copy(scontoPercentuale = it.toBigDecimalOrNull() ?: BigDecimal.ZERO)
                    }
                    RegisterField("Aliquota IVA %", row.aliquotaIva.toPlainString()) {
                        rows[index] = row.copy(aliquotaIva = it.toBigDecimalOrNull() ?: BigDecimal.ZERO)
                    }
                    if (rows.size > 1) {
                        TextButton(onClick = { rows.removeAt(index) }) { Text("Rimuovi riga") }
                    }
                }
                TextButton(onClick = { rows.add(RigaDocumentoCommerciale()) }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text("Aggiungi riga")
                }
                RegisterField("Stato", value.stato) { value = value.copy(stato = it) }
                RegisterField("Note", value.note) { value = value.copy(note = it) }
                validation?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (value.controparteId <= 0 || value.controparte.isBlank()
                    || rows.isEmpty() || rows.any {
                        it.descrizione.isBlank() || it.quantita.signum() <= 0
                                || it.prezzoUnitario.signum() < 0
                                || it.scontoPercentuale < BigDecimal.ZERO
                                || it.scontoPercentuale > BigDecimal("100")
                                || it.aliquotaIva.signum() < 0
                                || it.aliquotaIva > BigDecimal("100")
                    }
                    || runCatching { LocalDate.parse(date) }.isFailure
                ) {
                    validation = "Inserisci una controparte, una data valida e righe con quantità, importi e IVA corretti."
                } else {
                    onSave(value.copy(
                        data = date,
                        anno = runCatching { LocalDate.parse(date).year }.getOrDefault(value.anno),
                        righe = rows.map { it.copy(descrizione = it.descrizione.trim()) }
                    ))
                }
            }) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}

@Composable
fun DdtScreen(vm: RegistriViewModel) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { vm.loadDdt() }
    var editing by remember { mutableStateOf<DocumentoTrasporto?>(null) }
    var deleting by remember { mutableStateOf<DocumentoTrasporto?>(null) }
    var creditNoteFor by remember { mutableStateOf<DocumentoTrasporto?>(null) }
    var linkInvoiceFor by remember { mutableStateOf<DocumentoTrasporto?>(null) }
    var attachFor by remember { mutableStateOf<DocumentoTrasporto?>(null) }
    val attachPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val document = attachFor ?: return@rememberLauncherForActivityResult
        attachFor = null
        if (uri == null) return@rememberLauncherForActivityResult
        val name = uri.lastPathSegment?.substringAfterLast('/') ?: "allegato.bin"
        val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@rememberLauncherForActivityResult
        vm.caricaAllegatoDdt(document, name, mime, bytes)
    }
    editing?.let { initial ->
        DdtDialog(initial, onDismiss = { editing = null }) {
            editing = null
            vm.save(it)
        }
    }
    deleting?.let { document ->
        DeleteDialog("documento di trasporto", document.numeroDdt(), {
            deleting = null
            vm.delete(document)
        }) { deleting = null }
    }
    creditNoteFor?.let { document ->
        NotaCreditoDialog(
            document = document,
            onDismiss = { creditNoteFor = null },
            onConfirm = { causale, note, rows ->
                creditNoteFor = null
                vm.creaNotaCredito(document, causale, note, rows)
            }
        )
    }
    linkInvoiceFor?.let { document ->
        var fatturaIdText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { linkInvoiceFor = null },
            title = { Text("Collega fattura") },
            text = {
                OutlinedTextField(
                    value = fatturaIdText,
                    onValueChange = { fatturaIdText = it },
                    label = { Text("ID fattura") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val id = fatturaIdText.toLongOrNull() ?: 0L
                    if (id > 0) {
                        linkInvoiceFor = null
                        vm.collegaFattura(document, id)
                    }
                }) { Text("Collega") }
            },
            dismissButton = { TextButton(onClick = { linkInvoiceFor = null }) { Text("Annulla") } }
        )
    }
    ScreenScaffold(
        title = "Documenti di trasporto",
        floatingActionButton = {
            FloatingActionButton(onClick = {
                editing = DocumentoTrasporto(anno = LocalDate.now().year)
            }) { Icon(Icons.Default.Add, contentDescription = "Nuovo DDT") }
        }
    ) { padding ->
        Column(Modifier.padding(padding)) {
            vm.notice?.let { Text(it, Modifier.padding(horizontal = 16.dp)) }
            when {
                vm.loading -> LoadingBox()
                else -> ItemList(vm.ddt, "Nessun documento di trasporto") { document ->
                    Card(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text("${document.tipo} · ${document.numeroDdt()}",
                                style = MaterialTheme.typography.titleMedium)
                            Text(document.controparte, style = MaterialTheme.typography.bodyMedium)
                            Text("${document.data} · ${document.causale}", style = MaterialTheme.typography.bodySmall)
                            if (document.fatturaNumero.isNotBlank()) {
                                Text("Fattura: ${document.fatturaNumero}", style = MaterialTheme.typography.labelMedium)
                            }
                            if (document.notaCreditoNumero.isNotBlank()) {
                                Text("NC: ${document.notaCreditoNumero}", style = MaterialTheme.typography.labelMedium)
                            }
                            if (document.allegati > 0) {
                                Text("Allegati: ${document.allegati}", style = MaterialTheme.typography.labelMedium)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                IconButton(onClick = { editing = document }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Modifica")
                                }
                                IconButton(onClick = { deleting = document }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Elimina")
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = { vm.duplica(document) }) { Text("Duplica") }
                                TextButton(onClick = {
                                    vm.esportaPdfDdt(document) { bytes ->
                                        ShareUtils.shareBytes(
                                            context,
                                            bytes,
                                            "${document.numeroDdt()}.pdf",
                                            "application/pdf"
                                        )
                                    }
                                }) { Text("PDF") }
                                if (document.id > 0) {
                                    TextButton(onClick = {
                                        attachFor = document
                                        attachPicker.launch(arrayOf("*/*"))
                                    }) { Text("Allegato") }
                                }
                                if (document.tipo == "VENDITA" && document.fatturaId == null) {
                                    TextButton(onClick = { vm.generaFattura(document) }) { Text("Genera FT") }
                                    TextButton(onClick = { linkInvoiceFor = document }) { Text("Collega FT") }
                                }
                                if (document.fatturaId != null && document.notaCreditoId == null) {
                                    TextButton(onClick = { vm.scollegaFattura(document) }) { Text("Scollega") }
                                    if (document.tipo == "VENDITA") {
                                        TextButton(onClick = { creditNoteFor = document }) { Text("Nota credito") }
                                    }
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
private fun NotaCreditoDialog(
    document: DocumentoTrasporto,
    onDismiss: () -> Unit,
    onConfirm: (String, String, List<Pair<Long, BigDecimal>>) -> Unit
) {
    var causale by remember { mutableStateOf("Storno merce") }
    var note by remember { mutableStateOf("") }
    val quantities = remember(document) {
        mutableStateListOf<String>().apply {
            addAll(document.righe.map { it.quantita.toPlainString() })
        }
    }
    var validation by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nota di credito da ${document.numeroDdt()}") },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = causale,
                    onValueChange = { causale = it },
                    label = { Text("Causale") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note") },
                    modifier = Modifier.fillMaxWidth()
                )
                document.righe.forEachIndexed { index, row ->
                    Text(row.descrizione, style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = quantities[index],
                        onValueChange = { quantities[index] = it },
                        label = { Text("Quantità (max ${row.quantita})") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                validation?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (causale.isBlank()) {
                    validation = "Causale obbligatoria."
                    return@TextButton
                }
                val selected = document.righe.mapIndexedNotNull { index, row ->
                    val qty = quantities[index].toBigDecimalOrNull() ?: return@mapIndexedNotNull null
                    if (qty.signum() <= 0) return@mapIndexedNotNull null
                    if (qty > row.quantita) {
                        validation = "Quantità eccessiva su ${row.descrizione}."
                        return@TextButton
                    }
                    row.id to qty
                }
                if (selected.isEmpty()) {
                    validation = "Selezionare almeno una riga con quantità."
                    return@TextButton
                }
                onConfirm(causale.trim(), note.trim(), selected)
            }) { Text("Crea NC") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}

@Composable
private fun DdtDialog(
    initial: DocumentoTrasporto,
    onDismiss: () -> Unit,
    onSave: (DocumentoTrasporto) -> Unit
) {
    var value by remember(initial) { mutableStateOf(initial) }
    var date by remember(initial) { mutableStateOf(initial.data.ifBlank { LocalDate.now().toString() }) }
    val rows = remember(initial) {
        mutableStateListOf<RigaDocumentoTrasporto>().apply {
            addAll(initial.righe.ifEmpty { listOf(RigaDocumentoTrasporto()) })
        }
    }
    var validation by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "Nuovo DDT" else "Modifica DDT") },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("VENDITA", "ACQUISTO").forEach { type ->
                        FilterChip(
                            selected = value.tipo == type,
                            onClick = { value = value.copy(tipo = type) },
                            label = { Text(type) }
                        )
                    }
                }
                RegisterField("ID cliente/fornitore", value.controparteId.takeIf { it > 0 }?.toString().orEmpty()) {
                    value = value.copy(controparteId = it.toLongOrNull() ?: 0)
                }
                RegisterField("Controparte", value.controparte) { value = value.copy(controparte = it) }
                DateField("Data", date, { date = it })
                RegisterField("Destinazione merce", value.destinazioneMerce) {
                    value = value.copy(destinazioneMerce = it)
                }
                RegisterField("Causale", value.causale) { value = value.copy(causale = it) }
                RegisterField("Note", value.note) { value = value.copy(note = it) }
                rows.forEachIndexed { index, row ->
                    Text("Riga ${index + 1}", style = MaterialTheme.typography.labelLarge)
                    RegisterField("Descrizione", row.descrizione) {
                        rows[index] = row.copy(descrizione = it)
                    }
                    RegisterField("Quantità", row.quantita.toPlainString()) {
                        rows[index] = row.copy(quantita = it.toBigDecimalOrNull() ?: BigDecimal.ZERO)
                    }
                    RegisterField("Prezzo unitario", row.prezzoUnitario.toPlainString()) {
                        rows[index] = row.copy(prezzoUnitario = it.toBigDecimalOrNull() ?: BigDecimal.ZERO)
                    }
                    RegisterField("Sconto %", row.scontoPercentuale.toPlainString()) {
                        rows[index] = row.copy(scontoPercentuale = it.toBigDecimalOrNull() ?: BigDecimal.ZERO)
                    }
                    RegisterField("Aliquota IVA %", row.aliquotaIva.toPlainString()) {
                        rows[index] = row.copy(aliquotaIva = it.toBigDecimalOrNull() ?: BigDecimal.ZERO)
                    }
                    if (rows.size > 1) {
                        TextButton(onClick = { rows.removeAt(index) }) { Text("Rimuovi riga") }
                    }
                }
                TextButton(onClick = { rows.add(RigaDocumentoTrasporto()) }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text("Aggiungi riga")
                }
                validation?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (value.controparteId <= 0 || value.controparte.isBlank()
                    || rows.isEmpty() || rows.any {
                        it.descrizione.isBlank() || it.quantita.signum() <= 0
                                || it.prezzoUnitario.signum() < 0
                                || it.scontoPercentuale < BigDecimal.ZERO
                                || it.scontoPercentuale > BigDecimal("100")
                                || it.aliquotaIva.signum() < 0
                                || it.aliquotaIva > BigDecimal("100")
                    } || runCatching { LocalDate.parse(date) }.isFailure
                ) validation = "Inserisci una controparte, una data valida e righe con quantità e importi corretti."
                else onSave(value.copy(
                    data = date,
                    anno = runCatching { LocalDate.parse(date).year }.getOrDefault(value.anno),
                    righe = rows.map { it.copy(descrizione = it.descrizione.trim()) }
                ))
            }) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}

@Composable
private fun PurchaseConversionDialog(
    onDismiss: () -> Unit,
    onConfirm: (Map<String, String>) -> Unit
) {
    var number by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var dueDate by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("") }
    var validation by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Registra fattura fornitore") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                RegisterField("Numero fattura", number) { number = it }
                DateField("Data", date, { date = it })
                DateField("Scadenza", dueDate, { dueDate = it }, allowEmpty = true, suggestDueDate = true)
                RegisterField("Metodo pagamento", paymentMethod) { paymentMethod = it }
                validation?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val validDate = runCatching { LocalDate.parse(date) }.isSuccess
                val validDueDate = dueDate.isBlank() || runCatching { LocalDate.parse(dueDate) }.isSuccess
                if (number.isBlank() || !validDate || !validDueDate) {
                    validation = "Inserisci un numero e date valide."
                } else {
                    onConfirm(buildMap {
                        put("number", number.trim())
                        put("date", date)
                        if (dueDate.isNotBlank()) put("dueDate", dueDate)
                        if (paymentMethod.isNotBlank()) put("paymentMethod", paymentMethod.trim())
                    })
                }
            }) { Text("Registra") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}

@Composable
fun IvaScreen(vm: RegistriViewModel) {
    LaunchedEffect(vm.anno, vm.periodoIva) { vm.loadIva() }
    var editing by remember { mutableStateOf<VersamentoIva?>(null) }
    var deleting by remember { mutableStateOf<VersamentoIva?>(null) }
    editing?.let { initial ->
        VersamentoDialog(initial, onDismiss = { editing = null }) {
            editing = null
            vm.save(it)
        }
    }
    deleting?.let { payment ->
        DeleteDialog("versamento IVA", payment.etichetta(), {
            deleting = null
            vm.delete(payment)
        }) { deleting = null }
    }
    ScreenScaffold(
        title = "Gestione IVA",
        floatingActionButton = {
            FloatingActionButton(onClick = { editing = VersamentoIva(anno = vm.anno) }) {
                Icon(Icons.Default.Add, contentDescription = "Nuovo versamento IVA")
            }
        }
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            vm.notice?.let { Text(it, Modifier.padding(horizontal = 16.dp)) }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = { vm.anno-- }) { Text("‹") }
                TextButton(onClick = { vm.anno++ }) { Text(vm.anno.toString()) }
                listOf("MENSILE", "TRIMESTRALE").forEach { type ->
                    FilterChip(
                        selected = vm.periodoIva == type,
                        onClick = { vm.periodoIva = type },
                        label = { Text(if (type == "MENSILE") "Mese" else "Trimestre") }
                    )
                }
            }
            Text("Riepilogo IVA", Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.titleMedium)
            vm.riepilogoIva.forEach { item -> IvaSummaryCard(item) }
            Text("Versamenti registrati", Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.titleMedium)
            when {
                vm.loading -> LoadingBox()
                vm.versamenti.isEmpty() -> Text("Nessun versamento per l'anno selezionato.",
                    Modifier.padding(horizontal = 16.dp))
                else -> vm.versamenti.forEach { payment ->
                    Card(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(payment.etichetta(), style = MaterialTheme.typography.titleSmall)
                                Text("${payment.dataVersamento} · ${eur(payment.importo)}")
                                Text(payment.riferimento, style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { editing = payment }) {
                                Icon(Icons.Default.Edit, contentDescription = "Modifica versamento")
                            }
                            IconButton(onClick = { deleting = payment }) {
                                Icon(Icons.Default.Delete, contentDescription = "Elimina versamento")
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
private fun IvaSummaryCard(item: RiepilogoIva) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(item.etichetta, style = MaterialTheme.typography.titleSmall)
            Text("IVA vendite: ${eur(item.ivaVendite)}")
            Text("IVA acquisti: ${eur(item.ivaAcquisti)}")
            Text("Versamenti: ${eur(item.versamentiRegistrati)}")
            Text("Differenza informativa: ${eur(item.differenzaInformativa)}")
        }
    }
}

@Composable
private fun VersamentoDialog(
    initial: VersamentoIva,
    onDismiss: () -> Unit,
    onSave: (VersamentoIva) -> Unit
) {
    var value by remember(initial) { mutableStateOf(initial) }
    var validation by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "Nuovo versamento IVA" else "Modifica versamento IVA") },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("MENSILE", "TRIMESTRALE").forEach { type ->
                        FilterChip(
                            selected = value.tipoPeriodo == type,
                            onClick = { value = value.copy(tipoPeriodo = type) },
                            label = { Text(type) }
                        )
                    }
                }
                RegisterField("Anno", value.anno.toString()) {
                    value = value.copy(anno = it.toIntOrNull() ?: 0)
                }
                RegisterField("Periodo (mese o trimestre)", value.periodo.toString()) {
                    value = value.copy(periodo = it.toIntOrNull() ?: 0)
                }
                DateField("Data versamento", value.dataVersamento, { date ->
                    value = value.copy(dataVersamento = date)
                })
                RegisterField("Importo", value.importo.toPlainString()) {
                    value = value.copy(importo = it.toBigDecimalOrNull() ?: BigDecimal.ZERO)
                }
                RegisterField("Riferimento", value.riferimento) { value = value.copy(riferimento = it) }
                RegisterField("Note", value.note) { value = value.copy(note = it) }
                validation?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val periodCount = if (value.tipoPeriodo == "MENSILE") 12 else 4
                if (value.anno !in 2000..2100 || value.periodo !in 1..periodCount
                    || value.importo.signum() < 0
                    || runCatching { LocalDate.parse(value.dataVersamento) }.isFailure
                ) validation = "Controlla anno, periodo, data e importo."
                else onSave(value)
            }) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}

@Composable
private fun RegisterField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun DeleteDialog(
    name: String,
    identifier: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Eliminare $name?") },
        text = { Text("Eliminare $identifier? L'operazione non è reversibile.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Elimina") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}

private fun VersamentoIva.etichetta(): String =
    if (tipoPeriodo == "MENSILE") "%02d/%d".format(periodo, anno) else "T%d/%d".format(periodo, anno)

private fun DocumentoCommerciale.numeroCommerciale(): String {
    val prefisso = if (serie.isBlank()) "" else "$serie/"
    return "$prefisso$anno/%03d".format(numero)
}

private fun DocumentoTrasporto.numeroDdt(): String {
    val prefisso = if (serie.isBlank()) "" else "$serie/"
    return "$prefisso$anno/%03d".format(numero)
}
