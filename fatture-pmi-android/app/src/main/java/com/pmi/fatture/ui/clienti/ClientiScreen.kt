package com.pmi.fatture.ui.clienti

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pmi.fatture.data.model.Cliente
import com.pmi.fatture.ui.common.BrandFab
import com.pmi.fatture.ui.common.EntityCard
import com.pmi.fatture.ui.common.ErrorText
import com.pmi.fatture.ui.common.ItemList
import com.pmi.fatture.ui.common.LoadingBox
import com.pmi.fatture.ui.common.ScreenScaffold
import com.pmi.fatture.ui.common.SearchField

@Composable
fun ClientiScreen(vm: ClientiViewModel, onEdit: (Long) -> Unit, onNuovo: () -> Unit) {
    LaunchedEffect(Unit) { vm.load() }
    var clienteDaEliminare by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf<Cliente?>(null)
    }
    clienteDaEliminare?.let { cliente ->
        AlertDialog(
            onDismissRequest = { clienteDaEliminare = null },
            title = { Text("Eliminare il cliente?") },
            text = { Text("Eliminare ${cliente.ragioneSociale}? L'operazione non è reversibile.") },
            confirmButton = {
                TextButton(onClick = {
                    clienteDaEliminare = null
                    vm.elimina(cliente.id)
                }) { Text("Elimina") }
            },
            dismissButton = {
                TextButton(onClick = { clienteDaEliminare = null }) { Text("Annulla") }
            }
        )
    }
    ScreenScaffold(
        title = "Clienti",
        floatingActionButton = {
            BrandFab(onClick = onNuovo) { Icon(Icons.Filled.Add, "Nuovo") }
        }
    ) {
        Column(Modifier.padding(it)) {
            SearchField(vm.query) { q -> vm.onQueryChange(q) }
            when {
                vm.loading -> LoadingBox()
                else -> ItemList(vm.clienti, "Nessun cliente trovato") { c ->
                    ClienteCard(c, onClick = { onEdit(c.id) }, onDelete = { clienteDaEliminare = c })
                }
            }
            ErrorText(vm.error)
        }
    }
}

@Composable
fun ClienteCard(c: Cliente, onClick: () -> Unit, onDelete: () -> Unit = {}) {
    EntityCard(onClick = onClick) {
        Column {
            Text(
                c.ragioneSociale,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            if (c.indirizzo.isNotBlank() || c.citta.isNotBlank()) {
                Text(
                    listOf(c.indirizzo, listOf(c.cap, c.citta).filter { it.isNotBlank() }.joinToString(" "))
                        .filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            if (c.email.isNotBlank()) {
                Text(
                    c.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
            Row(Modifier.fillMaxWidth().padding(top = 11.dp)) {
                if (c.piva.isNotBlank()) {
                    Text("P.IVA ${c.piva}", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.weight(1f))
                if (c.telefono.isNotBlank()) {
                    Text(c.telefono, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onDelete, modifier = Modifier.height(34.dp)) {
                    Icon(Icons.Filled.Delete, contentDescription = "Elimina cliente",
                        tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
