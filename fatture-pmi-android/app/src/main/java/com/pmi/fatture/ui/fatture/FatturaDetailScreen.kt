package com.pmi.fatture.ui.fatture

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pmi.fatture.data.model.etichettaStato
import com.pmi.fatture.ui.common.ErrorText
import com.pmi.fatture.ui.common.InfoRow
import com.pmi.fatture.ui.common.LoadingBox
import com.pmi.fatture.ui.common.ScreenScaffold
import com.pmi.fatture.ui.common.eur

@Composable
fun FatturaDetailScreen(vm: FatturaDetailViewModel, onBack: () -> Unit) {
    LaunchedEffect(Unit) { vm.load() }
    val f = vm.fattura
    ScreenScaffold(title = if (f == null) "Fattura" else f.numeroFormattato, onBack = onBack) { padding ->
        if (f == null) { LoadingBox(); return@ScreenScaffold }
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp)) {
            Card(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                Column(Modifier.padding(14.dp)) {
                    InfoRow("Cliente", f.clienteDenominazione)
                    InfoRow("Data", runCatching {
                        java.time.LocalDate.parse(f.data)
                            .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu"))
                    }.getOrElse { f.data })
                    f.emessaIl?.let { InfoRow("Emessa il", it.replace('T', ' ')) }
                    InfoRow("Stato", etichettaStato(f.stato == "PAGATA", f.dataScadenza))
                    f.pagataIl?.let { InfoRow("Pagata il", it.replace('T', ' ')) }
                    if (f.pagamento.isNotBlank()) InfoRow("Pagamento", f.pagamento)
                    if (f.note.isNotBlank()) InfoRow("Note", f.note)
                }
            }
            Text("Righe", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            f.righe.forEach { r ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(r.descrizione, style = MaterialTheme.typography.bodyMedium)
                            Text("${r.quantita} × ${eur(r.prezzoUnitario)}  •  IVA ${r.aliquotaIva}%",
                                style = MaterialTheme.typography.labelSmall)
                        }
                        Text(eur(r.imponibile), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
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
            Button(
                onClick = vm::duplica,
                enabled = !vm.duplicating,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            ) { Text(if (vm.duplicating) "Duplicazione…" else "Duplica fattura") }
            vm.notice?.let {
                Text(it, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
            }
            ErrorText(vm.error)
        }
    }
}
