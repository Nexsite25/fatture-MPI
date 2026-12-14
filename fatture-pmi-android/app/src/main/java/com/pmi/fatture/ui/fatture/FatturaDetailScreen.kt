package com.pmi.fatture.ui.fatture

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pmi.fatture.ui.common.ErrorText
import com.pmi.fatture.ui.common.InfoRow
import com.pmi.fatture.ui.common.LoadingBox
import com.pmi.fatture.ui.common.ScreenScaffold
import com.pmi.fatture.ui.common.eur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun FatturaDetailScreen(
    vm: FatturaDetailViewModel,
    onBack: () -> Unit,
    onPreview: (() -> Unit)? = null
) {
    LaunchedEffect(Unit) { vm.load() }
    val f = vm.fattura
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pdfInAttesa by remember { mutableStateOf<ByteArray?>(null) }
    val mime = if (vm.pdfName?.endsWith(".xml", ignoreCase = true) == true)
        "application/xml" else "application/pdf"
    val creaDocumento = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(mime)
    ) { uri ->
        val bytes = pdfInAttesa
        pdfInAttesa = null
        vm.consumaPdf()
        if (uri != null && bytes != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                            ?: error("Impossibile aprire il file scelto.")
                    }
                    vm.notice = "File esportato correttamente."
                } catch (e: Exception) {
                    vm.error = e.message ?: "Impossibile salvare il file."
                }
            }
        }
    }
    LaunchedEffect(vm.pdfContent) {
        val content = vm.pdfContent
        if (content != null) {
            pdfInAttesa = content
            creaDocumento.launch(vm.pdfName ?: "fattura.pdf")
        }
    }

    ScreenScaffold(title = if (f == null) "Fattura" else f.numeroFormattato, onBack = onBack) { padding ->
        when {
            f == null && vm.error != null -> {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(24.dp)
                ) {
                    ErrorText(vm.error)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { vm.load() }) { Text("Riprova") }
                }
            }
            f == null -> LoadingBox()
            else -> Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                Card(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        InfoRow("Cliente", f.clienteDenominazione)
                        InfoRow(
                            "Data",
                            runCatching {
                                java.time.LocalDate.parse(f.data)
                                    .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu"))
                            }.getOrElse { f.data }
                        )
                        f.emessaIl?.let { InfoRow("Emessa il", it.replace('T', ' ')) }
                        InfoRow("Stato", f.stato)
                        InfoRow("Stato FE", f.statoFe)
                        f.pagataIl?.let { InfoRow("Pagata il", it.replace('T', ' ')) }
                        if (f.pagamento.isNotBlank()) InfoRow("Pagamento", f.pagamento)
                        if (f.note.isNotBlank()) InfoRow("Note", f.note)
                    }
                }

                Text("Azioni", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                if (onPreview != null) {
                    OutlinedButton(onClick = onPreview, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Visibility, contentDescription = "Anteprima fattura")
                        Spacer(Modifier.padding(horizontal = 4.dp))
                        Text("Anteprima")
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Button(
                    onClick = { vm.cambiaStato() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        if (f.stato == "PAGATA") Icons.Filled.Close else Icons.Filled.Check,
                        contentDescription = null
                    )
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    Text(if (f.stato == "PAGATA") "Riapri fattura" else "Segna come pagata")
                }
                if (vm.isRemote) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { vm.preparaPdf() },
                        enabled = !vm.savingPdf,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = "Esporta PDF")
                        Spacer(Modifier.padding(horizontal = 4.dp))
                        Text("Esporta PDF")
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { vm.inviaEmail() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Email, contentDescription = "Invia email")
                        Spacer(Modifier.padding(horizontal = 4.dp))
                        Text("Invia email al cliente")
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = { vm.preparaFatturaPa() },
                        enabled = !vm.savingPdf,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Esporta FatturaPA (XML)")
                    }
                }

                if (f.scadenze.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("Rate", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    f.scadenze.forEach { s ->
                        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Row(Modifier.fillMaxWidth().padding(12.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "Rata ${s.numeroRata} • ${s.dataScadenza}",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        if (s.pagataIl != null) "Pagata" else "Aperta",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                Text(
                                    eur(s.importo),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Righe", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                f.righe.forEach { r ->
                    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Row(Modifier.fillMaxWidth().padding(12.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(r.descrizione, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${r.quantita} × ${eur(r.prezzoUnitario)}  •  IVA ${r.aliquotaIva}%",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Text(
                                eur(r.imponibile),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 10.dp))
                InfoRow("Imponibile", eur(f.imponibile))
                InfoRow("IVA", eur(f.iva))
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text("TOTALE", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Text(eur(f.totale), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                vm.notice?.let {
                    Text(it, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
                }
                ErrorText(vm.error)
            }
        }
    }
}
