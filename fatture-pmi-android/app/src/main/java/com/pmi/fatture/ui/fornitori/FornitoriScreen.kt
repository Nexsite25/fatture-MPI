package com.pmi.fatture.ui.fornitori

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pmi.fatture.data.model.Fornitore
import com.pmi.fatture.ui.common.BrandFab
import com.pmi.fatture.ui.common.EntityCard
import com.pmi.fatture.ui.common.ErrorText
import com.pmi.fatture.ui.common.ItemList
import com.pmi.fatture.ui.common.LoadingBox
import com.pmi.fatture.ui.common.ScreenScaffold

@Composable
fun FornitoriScreen(viewModel: FornitoriViewModel) {
    LaunchedEffect(Unit) { viewModel.load() }
    var editing by remember { mutableStateOf<Fornitore?>(null) }
    var deleting by remember { mutableStateOf<Fornitore?>(null) }

    editing?.let { initial ->
        FornitoreDialog(initial, onDismiss = { editing = null }, onSave = {
            editing = null
            viewModel.save(it)
        })
    }
    deleting?.let { supplier ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Eliminare il fornitore?") },
            text = { Text("Eliminare ${supplier.ragioneSociale} dall'archivio?") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    viewModel.delete(supplier)
                }) { Text("Elimina") }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text("Annulla") }
            }
        )
    }

    ScreenScaffold(
        title = "Fornitori",
        floatingActionButton = {
            BrandFab(onClick = { editing = Fornitore() }) {
                Icon(Icons.Default.Add, contentDescription = "Aggiungi fornitore")
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding)) {
            viewModel.notice?.let { Text(it, Modifier.padding(horizontal = 16.dp)) }
            when {
                viewModel.loading -> LoadingBox()
                else -> ItemList(viewModel.fornitori, "Nessun fornitore registrato") { supplier ->
                    EntityCard {
                        androidx.compose.foundation.layout.Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    supplier.ragioneSociale,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    listOf(supplier.piva, supplier.email, supplier.telefono)
                                        .filter(String::isNotBlank).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    listOf(supplier.indirizzo, supplier.cap, supplier.citta)
                                        .filter(String::isNotBlank).joinToString(" "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { editing = supplier }) {
                                Icon(Icons.Default.Edit, contentDescription = "Modifica")
                            }
                            IconButton(onClick = { deleting = supplier }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Elimina",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
            ErrorText(viewModel.error)
        }
    }
}

@Composable
private fun FornitoreDialog(
    initial: Fornitore,
    onDismiss: () -> Unit,
    onSave: (Fornitore) -> Unit
) {
    var value by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "Nuovo fornitore" else "Modifica fornitore") },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SupplierField("Ragione sociale *", value.ragioneSociale) { value = value.copy(ragioneSociale = it) }
                SupplierField("Partita IVA", value.piva) { value = value.copy(piva = it) }
                SupplierField("Codice fiscale", value.cf) { value = value.copy(cf = it) }
                SupplierField("Indirizzo", value.indirizzo) { value = value.copy(indirizzo = it) }
                SupplierField("CAP", value.cap) { value = value.copy(cap = it) }
                SupplierField("Città", value.citta) { value = value.copy(citta = it) }
                SupplierField("Provincia", value.provincia) { value = value.copy(provincia = it) }
                SupplierField("Email", value.email) { value = value.copy(email = it) }
                SupplierField("Telefono", value.telefono) { value = value.copy(telefono = it) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(value) }) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}

@Composable
private fun SupplierField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}
