package com.pmi.fatture.ui.magazzino

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pmi.fatture.data.model.Giacenza
import com.pmi.fatture.ui.common.EntityCard
import com.pmi.fatture.ui.common.ErrorText
import com.pmi.fatture.ui.common.ItemList
import com.pmi.fatture.ui.common.LoadingBox
import com.pmi.fatture.ui.common.ScreenScaffold
import com.pmi.fatture.ui.common.SearchField
import com.pmi.fatture.ui.theme.StatAmberText
import com.pmi.fatture.ui.theme.StatGreenText
import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

@Composable
fun MagazzinoScreen(vm: MagazzinoViewModel) {
    var query by remember { mutableStateOf("") }
    var confermaRicostruzione by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.load() }

    if (confermaRicostruzione) {
        AlertDialog(
            onDismissRequest = { confermaRicostruzione = false },
            title = { Text("Ricostruire da DDT?") },
            text = {
                Text(
                    "I movimenti da DDT esistenti verranno sostituiti. " +
                        "Le rettifiche manuali restano. Operazione riservata ad ADMIN."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confermaRicostruzione = false
                    vm.ricostruisci()
                }) { Text("Ricostruisci") }
            },
            dismissButton = {
                TextButton(onClick = { confermaRicostruzione = false }) { Text("Annulla") }
            }
        )
    }

    ScreenScaffold(title = "Magazzino") { padding ->
        Column(Modifier.padding(padding)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { vm.load() }, enabled = !vm.loading && !vm.rebuilding) {
                    Text("Aggiorna")
                }
                TextButton(
                    onClick = { confermaRicostruzione = true },
                    enabled = !vm.loading && !vm.rebuilding
                ) {
                    Text(if (vm.rebuilding) "Ricostruzione…" else "Ricostruisci da DDT")
                }
            }
            SearchField(query) { query = it }
            when {
                vm.loading && vm.giacenze.isEmpty() -> LoadingBox()
                else -> ItemList(
                    vm.giacenze.filter {
                        it.descrizione.contains(query, true) || it.codice.contains(query, true)
                    },
                    "Nessuna giacenza trovata"
                ) { g -> GiacenzaRow(g) }
            }
            vm.info?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
            ErrorText(vm.error)
        }
    }
}

@Composable
private fun GiacenzaRow(g: Giacenza) {
    EntityCard {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    g.descrizione.ifBlank { "Prodotto #${g.prodottoId}" },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    g.codice.ifBlank { "—" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            Text(
                formatQty(g.quantita),
                style = MaterialTheme.typography.titleMedium,
                color = qtyColor(g.quantita),
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private val qtyFmt = DecimalFormat("#,##0.###", DecimalFormatSymbols(Locale.ITALY))

private fun formatQty(value: BigDecimal): String = qtyFmt.format(value)

@Composable
private fun qtyColor(value: BigDecimal): Color =
    when {
        value.signum() < 0 -> MaterialTheme.colorScheme.error
        value.signum() == 0 -> StatAmberText
        else -> StatGreenText
    }
