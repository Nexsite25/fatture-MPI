package com.pmi.fatture.ui.fatture

import android.print.PrintManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.pmi.fatture.data.model.Fattura
import com.pmi.fatture.ui.common.DateField
import com.pmi.fatture.ui.common.ErrorText
import com.pmi.fatture.ui.common.coloreStato
import com.pmi.fatture.data.model.etichettaStato
import com.pmi.fatture.ui.common.ItemList
import com.pmi.fatture.ui.common.LoadingBox
import com.pmi.fatture.ui.common.ScreenScaffold
import com.pmi.fatture.ui.common.SearchField
import com.pmi.fatture.ui.common.ShareUtils
import com.pmi.fatture.ui.common.eur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.time.format.DateTimeFormatter

@Composable
fun FattureScreen(vm: FattureViewModel, onDetail: (Long) -> Unit, onNuova: () -> Unit) {
    LaunchedEffect(vm.query) { vm.load() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingEmail by remember { mutableStateOf<Fattura?>(null) }
    var pendingDelete by remember { mutableStateOf<Fattura?>(null) }
    var pdfInAttesa by remember { mutableStateOf<ByteArray?>(null) }
    var stampaDopoDownload by remember { mutableStateOf(false) }
    val creaDocumento = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val pdf = pdfInAttesa
        pdfInAttesa = null
        vm.consumaPdf()
        if (uri != null && pdf != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(pdf) }
                            ?: error("Impossibile aprire il file PDF scelto.")
                    }
                    vm.notice = "PDF esportato correttamente."
                } catch (e: Exception) {
                    vm.error = e.message ?: "Impossibile salvare il PDF."
                }
            }
        }
    }
    LaunchedEffect(vm.pdfContent) {
        val content = vm.pdfContent
        if (content != null) {
            val name = vm.pdfName ?: "fattura.pdf"
            if (stampaDopoDownload) {
                stampaDopoDownload = false
                val printManager = context.getSystemService(PrintManager::class.java)
                printManager.print(name, InvoicePdfPrintAdapter(name, content), null)
                vm.consumaPdf()
            } else {
                pdfInAttesa = content
                creaDocumento.launch(name)
            }
        }
    }
    pendingEmail?.let { fattura ->
        AlertDialog(
            onDismissRequest = { pendingEmail = null },
            title = { Text("Inviare la fattura?") },
            text = { Text("Il server la invierà all'indirizzo email registrato per ${fattura.clienteDenominazione}.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingEmail = null
                    vm.inviaEmail(fattura)
                }) { Text("Invia") }
            },
            dismissButton = {
                TextButton(onClick = { pendingEmail = null }) { Text("Annulla") }
            }
        )
    }
    pendingDelete?.let { fattura ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Eliminare la fattura?") },
            text = { Text("Eliminare ${fattura.numeroFormattato}? L'operazione non è reversibile.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    vm.elimina(fattura)
                }) { Text("Elimina") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Annulla") }
            }
        )
    }
    ScreenScaffold(
        title = "Fatture",
        floatingActionButton = {
            FloatingActionButton(onClick = onNuova) { Icon(Icons.Filled.Add, "Nuova fattura") }
        }
    ) { padding ->
        Column(Modifier.padding(padding)) {
            SearchField(vm.query) { q -> vm.query = q }
            InvoiceFilters(vm)
            TextButton(
                onClick = {
                    vm.esportaExcel { bytes ->
                        ShareUtils.shareBytes(
                            context,
                            bytes,
                            "fatture.xlsx",
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                        )
                    }
                },
                modifier = Modifier.padding(horizontal = 12.dp)
            ) { Text("Esporta Excel") }
            vm.notice?.let {
                Text(it, color = Color(0xFF18855B),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            }
            if (vm.savingPdf) {
                androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            when {
                vm.loading -> LoadingBox()
                else -> ItemList(vm.fatture, "Nessuna fattura trovata") { f ->
                    FatturaCard(
                        f,
                        onClick = { onDetail(f.id) },
                        onMarkPaid = { vm.cambiaStato(f) },
                        onEmail = { pendingEmail = f },
                        onPdf = {
                            stampaDopoDownload = false
                            vm.preparaPdf(f)
                        },
                        onPrint = {
                            stampaDopoDownload = true
                            vm.preparaPdf(f)
                        },
                        onDelete = { pendingDelete = f }
                    )
                }
            }
            ErrorText(vm.error)
        }
    }
}

@Composable
private fun InvoiceFilters(vm: FattureViewModel) {
    var expanded by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        TextButton(onClick = { expanded = !expanded }) {
            Icon(Icons.Filled.Tune, contentDescription = null)
            Text(if (expanded) "Nascondi filtri" else "Filtri e ordinamento")
        }
        if (expanded) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DateField("Data da", vm.dataDa, { vm.dataDa = it }, Modifier.weight(1f), allowEmpty = true)
                DateField("Data a", vm.dataA, { vm.dataA = it }, Modifier.weight(1f), allowEmpty = true)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterField("Ora da", vm.oraDa, { vm.oraDa = it }, Modifier.weight(1f), KeyboardType.Ascii)
                FilterField("Ora a", vm.oraA, { vm.oraA = it }, Modifier.weight(1f), KeyboardType.Ascii)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                var statusMenu by remember { mutableStateOf(false) }
                androidx.compose.foundation.layout.Box {
                    TextButton(onClick = { statusMenu = true }) {
                        Text(when (vm.stato) {
                            "EMESSA" -> "Emesse"
                            "PAGATA" -> "Pagate"
                            "IN_SCADENZA" -> "In scadenza"
                            "SCADUTA" -> "Scadute"
                            else -> "Tutte"
                        })
                    }
                    DropdownMenu(expanded = statusMenu, onDismissRequest = { statusMenu = false }) {
                        listOf(
                            "" to "Tutte",
                            "EMESSA" to "Emesse / non pagate",
                            "PAGATA" to "Pagate",
                            "IN_SCADENZA" to "In scadenza",
                            "SCADUTA" to "Scadute"
                        )
                            .forEach { (value, label) ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    onClick = { vm.stato = value; statusMenu = false }
                                )
                            }
                    }
                }
                Spacer(Modifier.weight(1f))
                var sortMenu by remember { mutableStateOf(false) }
                androidx.compose.foundation.layout.Box {
                    TextButton(onClick = { sortMenu = true }) { Text("Ordina") }
                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                        listOf(
                            "emessa_desc" to "Data: recenti",
                            "emessa_asc" to "Data: meno recenti",
                            "importo_asc" to "Importo crescente",
                            "importo_desc" to "Importo decrescente",
                            "priorita_incasso" to "Priorità incasso"
                        ).forEach { (value, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = { vm.ordine = value; sortMenu = false }
                            )
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = vm::pulisciFiltri) { Text("Pulisci") }
                TextButton(onClick = vm::applicaFiltri) { Text("Applica") }
            }
        }
    }
}

@Composable
private fun FilterField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier,
    keyboardType: KeyboardType = KeyboardType.Number
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        placeholder = { Text(if (label.startsWith("Data")) "AAAA-MM-GG" else "HH:MM") },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = true,
        shape = MaterialTheme.shapes.small,
        modifier = modifier.padding(vertical = 3.dp)
    )
}

@Composable
fun FatturaCard(
    f: Fattura,
    onClick: () -> Unit,
    onMarkPaid: () -> Unit = {},
    onEmail: () -> Unit = {},
    onPdf: () -> Unit = {},
    onPrint: () -> Unit = {},
    onDelete: () -> Unit = {}
) {
    val pagata = f.stato == "PAGATA"
    val etichetta = etichettaStato(pagata, f.dataScadenza)
    val (stateColor, stateBackground) = coloreStato(etichetta)
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = androidx.compose.foundation.BorderStroke(
            1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)
        )
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 15.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Text(f.numeroFormattato, style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text(dataBreve(f.data), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(f.clienteDenominazione, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp))
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Surface(color = stateBackground, shape = RoundedCornerShape(50)) {
                    Text(etichetta, style = MaterialTheme.typography.labelMedium,
                        color = stateColor, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                }
                Spacer(Modifier.weight(1f))
                Text(eur(f.totale), style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
            }
            Text(
                "Emessa: ${oraBreve(f.emessaIl)} · ${tempoIncasso(f)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 7.dp)
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onMarkPaid) {
                    Icon(if (pagata) Icons.Filled.Close else Icons.Filled.Check,
                        contentDescription = if (pagata) "Riapri fattura" else "Segna fattura pagata",
                        tint = if (pagata) Color(0xFFB87D18) else Color(0xFF18855B))
                }
                IconButton(onClick = onEmail) {
                    Icon(Icons.Filled.Email, contentDescription = "Invia fattura via email",
                        tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onPdf) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = "Esporta PDF",
                        tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onPrint) {
                    Icon(Icons.Filled.Print, contentDescription = "Stampa fattura",
                        tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Elimina fattura",
                        tint = MaterialTheme.colorScheme.error)
                }
            }

        }
    }
}

private fun dataBreve(value: String): String =
    runCatching { LocalDate.parse(value).format(DateTimeFormatter.ofPattern("dd/MM/uuuu")) }
        .getOrElse { value }

private fun oraBreve(value: String?): String =
    value?.let { raw ->
        runCatching {
            LocalDateTime.parse(raw).format(DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm"))
        }.getOrDefault(raw)
    } ?: "orario non disponibile"

private fun tempoIncasso(fattura: Fattura): String {
    val dataEmissione = runCatching { LocalDate.parse(fattura.data) }.getOrNull()
    if (fattura.stato == "PAGATA") {
        val dataSaldo = fattura.pagataIl?.let {
            runCatching { LocalDateTime.parse(it).toLocalDate() }.getOrNull()
        }
        if (dataEmissione != null && dataSaldo != null) {
            val giorni = ChronoUnit.DAYS.between(dataEmissione, dataSaldo).coerceAtLeast(0)
            return "incassata in $giorni gg"
        }
        return "incasso storico non disponibile"
    }
    if (dataEmissione == null) return "da incassare"
    val giorni = ChronoUnit.DAYS.between(dataEmissione, LocalDate.now())
    return if (giorni < 0) "data futura" else "da incassare: $giorni gg"
}
