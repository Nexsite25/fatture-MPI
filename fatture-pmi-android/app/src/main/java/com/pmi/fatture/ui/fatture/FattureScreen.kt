package com.pmi.fatture.ui.fatture

import android.print.PrintManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.pmi.fatture.ui.common.BrandFab
import com.pmi.fatture.ui.common.EntityCard
import com.pmi.fatture.ui.common.ErrorText
import com.pmi.fatture.ui.common.ItemList
import com.pmi.fatture.ui.common.LoadingBox
import com.pmi.fatture.ui.common.ScreenScaffold
import com.pmi.fatture.ui.common.SearchField
import com.pmi.fatture.ui.common.StatusChip
import com.pmi.fatture.ui.common.eur
import com.pmi.fatture.ui.theme.StatAmber
import com.pmi.fatture.ui.theme.StatAmberText
import com.pmi.fatture.ui.theme.StatGreen
import com.pmi.fatture.ui.theme.StatGreenText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.time.format.DateTimeFormatter

@Composable
fun FattureScreen(
    vm: FattureViewModel,
    onDetail: (Long) -> Unit,
    onNuova: () -> Unit,
    isRemote: Boolean = true,
    onPreview: ((Long) -> Unit)? = null
) {
    LaunchedEffect(Unit) { vm.load() }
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
            BrandFab(onClick = onNuova) { Icon(Icons.Filled.Add, "Nuova fattura") }
        }
    ) { padding ->
        Column(Modifier.padding(padding)) {
            SearchField(vm.query) { q -> vm.onQueryChange(q) }
            InvoiceFilters(vm)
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
                        onDelete = { pendingDelete = f },
                        onPreview = onPreview?.let { preview -> { preview(f.id) } },
                        showCloudActions = isRemote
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
            Icon(Icons.Filled.Tune, contentDescription = "Filtri fatture")
            Text(if (expanded) "Nascondi filtri" else "Filtri e ordinamento")
        }
        if (expanded) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterField("Data da", vm.dataDa, { vm.dataDa = it }, Modifier.weight(1f))
                FilterField("Data a", vm.dataA, { vm.dataA = it }, Modifier.weight(1f))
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
                            else -> "Tutte"
                        })
                    }
                    DropdownMenu(expanded = statusMenu, onDismissRequest = { statusMenu = false }) {
                        listOf("" to "Tutte", "EMESSA" to "Emesse / non pagate", "PAGATA" to "Pagate")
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
    onDelete: () -> Unit = {},
    onPreview: (() -> Unit)? = null,
    showCloudActions: Boolean = true
) {
    val pagata = f.stato == "PAGATA"
    val stateColor = if (pagata) StatGreenText else StatAmberText
    val stateBackground = if (pagata) StatGreen else StatAmber
    EntityCard(onClick = onClick) {
        Column {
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
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusChip(f.stato.replace('_', ' '), stateColor, stateBackground)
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
                if (onPreview != null) {
                    IconButton(onClick = onPreview) {
                        Icon(
                            Icons.Filled.Visibility,
                            contentDescription = "Anteprima fattura",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(onClick = onMarkPaid) {
                    Icon(if (pagata) Icons.Filled.Close else Icons.Filled.Check,
                        contentDescription = if (pagata) "Riapri fattura" else "Segna fattura pagata",
                        tint = if (pagata) StatAmberText else StatGreenText)
                }
                if (showCloudActions) {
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
