package com.pmi.fatture.ui.clienti

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pmi.fatture.data.model.Cliente
import com.pmi.fatture.ui.common.ErrorText
import com.pmi.fatture.ui.common.ItemList
import com.pmi.fatture.ui.common.ListDetailLayout
import com.pmi.fatture.ui.common.LoadingBox
import com.pmi.fatture.ui.common.LocalWidthSizeClass
import com.pmi.fatture.ui.common.ScreenScaffold
import com.pmi.fatture.ui.common.SearchField
import com.pmi.fatture.ui.common.WidthSizeClass

@Composable
fun ClientiScreen(vm: ClientiViewModel, onEdit: (Long) -> Unit, onNuovo: () -> Unit) {
    LaunchedEffect(vm.query) { vm.load() }
    var clienteDaEliminare by remember { mutableStateOf<Cliente?>(null) }
    var selectedId by remember { mutableStateOf<Long?>(null) }
    val expanded = LocalWidthSizeClass.current == WidthSizeClass.Expanded
    val selected = vm.clienti.find { it.id == selectedId }

    clienteDaEliminare?.let { cliente ->
        AlertDialog(
            onDismissRequest = { clienteDaEliminare = null },
            title = { Text("Eliminare il cliente?") },
            text = { Text("Eliminare ${cliente.ragioneSociale}? L'operazione non è reversibile.") },
            confirmButton = {
                TextButton(onClick = {
                    clienteDaEliminare = null
                    if (selectedId == cliente.id) selectedId = null
                    vm.elimina(cliente.id)
                }) { Text("Elimina") }
            },
            dismissButton = {
                TextButton(onClick = { clienteDaEliminare = null }) { Text("Annulla") }
            }
        )
    }

    val openEdit: (Long) -> Unit = { id ->
        if (expanded) selectedId = id else onEdit(id)
    }

    ScreenScaffold(
        title = "Clienti",
        floatingActionButton = {
            FloatingActionButton(onClick = {
                if (expanded) {
                    selectedId = -1L
                } else onNuovo()
            }) { Icon(Icons.Filled.Add, "Nuovo") }
        }
    ) { padding ->
        ListDetailLayout(
            selected = selected != null || selectedId == -1L,
            modifier = Modifier.padding(padding).fillMaxSize(),
            list = {
                Column {
                    SearchField(vm.query) { q -> vm.query = q }
                    when {
                        vm.loading -> LoadingBox()
                        else -> ItemList(vm.clienti, "Nessun cliente trovato") { c ->
                            ClienteCard(
                                c,
                                onClick = { openEdit(c.id) },
                                onDelete = { clienteDaEliminare = c },
                                highlighted = c.id == selectedId
                            )
                        }
                    }
                    ErrorText(vm.error)
                }
            },
            detail = {
                if (selectedId == -1L) {
                    ClienteEditScreen(
                        vm = vm,
                        cliente = null,
                        onSaved = { selectedId = null; vm.load() },
                        onBack = { selectedId = null }
                    )
                } else if (selected != null) {
                    ClienteEditScreen(
                        vm = vm,
                        cliente = selected,
                        onSaved = { selectedId = null; vm.load() },
                        onBack = { selectedId = null }
                    )
                }
            }
        )
    }
}

@Composable
fun ClienteCard(
    c: Cliente,
    onClick: () -> Unit,
    onDelete: () -> Unit = {},
    highlighted: Boolean = false
) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (highlighted) MaterialTheme.colorScheme.primaryContainer else Color.White
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)
        )
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 15.dp)) {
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
                    Text(
                        "P.IVA ${c.piva}", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.weight(1f))
                if (c.telefono.isNotBlank()) {
                    Text(
                        c.telefono, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Elimina")
                }
            }
        }
    }
}
