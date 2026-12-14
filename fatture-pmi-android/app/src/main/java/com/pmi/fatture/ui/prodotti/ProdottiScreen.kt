package com.pmi.fatture.ui.prodotti

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pmi.fatture.data.model.Prodotto
import com.pmi.fatture.ui.common.BrandFab
import com.pmi.fatture.ui.common.EntityCard
import com.pmi.fatture.ui.common.ErrorText
import com.pmi.fatture.ui.common.ItemList
import com.pmi.fatture.ui.common.LoadingBox
import com.pmi.fatture.ui.common.ScreenScaffold
import com.pmi.fatture.ui.common.SearchField
import com.pmi.fatture.ui.common.StatusChip
import com.pmi.fatture.ui.common.eur
import com.pmi.fatture.ui.theme.StatGreen
import com.pmi.fatture.ui.theme.StatGreenText
import java.math.BigDecimal

@Composable
fun ProdottiScreen(vm: ProdottiViewModel) {
    var query by remember { mutableStateOf("") }
    var prodottoDaModificare by remember { mutableStateOf<Prodotto?>(null) }
    var nuovo by remember { mutableStateOf(false) }
    var prodottoDaEliminare by remember { mutableStateOf<Prodotto?>(null) }
    LaunchedEffect(Unit) { vm.load() }

    if (nuovo || prodottoDaModificare != null) {
        ProductEditor(
            prodotto = prodottoDaModificare,
            onDismiss = { nuovo = false; prodottoDaModificare = null },
            onSave = { prodotto ->
                vm.salva(prodotto) {
                    nuovo = false
                    prodottoDaModificare = null
                }
            }
        )
    }
    prodottoDaEliminare?.let { prodotto ->
        AlertDialog(
            onDismissRequest = { prodottoDaEliminare = null },
            title = { Text("Eliminare la voce di listino?") },
            text = { Text("Eliminare “${prodotto.descrizione}”?") },
            confirmButton = {
                TextButton(onClick = {
                    prodottoDaEliminare = null
                    vm.elimina(prodotto)
                }) { Text("Elimina") }
            },
            dismissButton = {
                TextButton(onClick = { prodottoDaEliminare = null }) { Text("Annulla") }
            }
        )
    }

    ScreenScaffold(
        title = "Prodotti e servizi",
        floatingActionButton = {
            BrandFab(onClick = { nuovo = true }) { Icon(Icons.Filled.Add, "Nuovo prodotto") }
        }
    ) { padding ->
        Column(Modifier.padding(padding)) {
            SearchField(query) { query = it }
            when {
                vm.loading -> LoadingBox()
                else -> ItemList(
                    vm.prodotti.filter {
                        it.descrizione.contains(query, true) || it.codice.contains(query, true)
                    },
                    "Nessun prodotto trovato"
                ) { p ->
                    EntityCard(onClick = { prodottoDaModificare = p }) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    p.descrizione,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "${p.codice.ifBlank { "—" }} · ${p.unitaMisura}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                if (p.attivo) {
                                    StatusChip(
                                        "Attivo",
                                        StatGreenText,
                                        StatGreen,
                                        Modifier.padding(top = 8.dp)
                                    )
                                }
                            }
                            Text(
                                eur(p.prezzo),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { prodottoDaEliminare = p }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    "Elimina voce",
                                    tint = MaterialTheme.colorScheme.error
                                )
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
private fun ProductEditor(prodotto: Prodotto?, onDismiss: () -> Unit, onSave: (Prodotto) -> Unit) {
    var codice by remember(prodotto?.id) { mutableStateOf(prodotto?.codice.orEmpty()) }
    var descrizione by remember(prodotto?.id) { mutableStateOf(prodotto?.descrizione.orEmpty()) }
    var prezzo by remember(prodotto?.id) { mutableStateOf(prodotto?.prezzo?.toPlainString().orEmpty()) }
    var unita by remember(prodotto?.id) { mutableStateOf(prodotto?.unitaMisura ?: "pz") }
    var attivo by remember(prodotto?.id) { mutableStateOf(prodotto?.attivo ?: true) }
    var errore by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (prodotto == null) "Nuovo prodotto o servizio" else "Modifica voce") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                OutlinedTextField(codice, { codice = it }, label = { Text("Codice") },
                    singleLine = true, shape = MaterialTheme.shapes.medium)
                OutlinedTextField(descrizione, { descrizione = it }, label = { Text("Descrizione *") },
                    singleLine = true, shape = MaterialTheme.shapes.medium)
                OutlinedTextField(prezzo, { prezzo = it }, label = { Text("Prezzo (€) *") },
                    singleLine = true, shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(unita, { unita = it }, label = { Text("Unità di misura") },
                    singleLine = true, shape = MaterialTheme.shapes.medium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Voce attiva", modifier = Modifier.weight(1f))
                    Switch(attivo, onCheckedChange = { attivo = it })
                }
                errore?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val value = prezzo.trim().replace(',', '.').toBigDecimalOrNull()
                if (descrizione.isBlank() || value == null || value < BigDecimal.ZERO) {
                    errore = "Inserire una descrizione e un prezzo valido non negativo."
                } else {
                    onSave(Prodotto(
                        id = prodotto?.id ?: 0,
                        codice = codice.trim(),
                        descrizione = descrizione.trim(),
                        prezzo = value,
                        unitaMisura = unita.trim().ifBlank { "pz" },
                        attivo = attivo
                    ))
                }
            }) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}
