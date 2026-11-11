package com.pmi.fatture.ui.importa

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pmi.fatture.ui.common.ErrorText
import com.pmi.fatture.ui.theme.BrandMuted
import java.io.File

@Composable
fun ImportaScreen(vm: ImportaViewModel) {
    val context = LocalContext.current
    var fileName by rememberSaveable { mutableStateOf<String?>(null) }
    var localType by rememberSaveable { mutableStateOf("csv-clienti") }
    val sqlPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val name = uri.lastPathSegment?.substringAfterLast('/') ?: "dump.sql"
        fileName = name
        val dest = File(context.cacheDir, "import-dump.sql")
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { input.copyTo(it) }
        } ?: return@rememberLauncherForActivityResult
        vm.importa(dest)
    }
    val localPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "import.csv"
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: return@rememberLauncherForActivityResult
        vm.importaLocale(localType, text)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            "Importa dump SQL sul server cloud, oppure CSV/TXT/JSON nell'archivio locale.",
            style = MaterialTheme.typography.bodyMedium,
            color = BrandMuted
        )
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Dump SQL (remoto)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(fileName ?: "Nessun file selezionato", color = BrandMuted, style = MaterialTheme.typography.bodyMedium)
                Button(
                    onClick = { sqlPicker.launch(arrayOf("*/*", "application/sql", "text/plain")) },
                    enabled = !vm.loading,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (vm.loading) {
                        CircularProgressIndicator(
                            Modifier.height(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Text("  Importazione…", modifier = Modifier.padding(start = 8.dp))
                    } else {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                        Text("Scegli dump .sql", modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("CSV / TXT / JSON (locale)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Formati: csv-clienti, csv-prodotti, json-clienti (prima riga intestazione per CSV).",
                    color = BrandMuted,
                    style = MaterialTheme.typography.bodySmall
                )
                androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("csv-clienti", "csv-prodotti", "json-clienti").forEach { type ->
                        FilterChip(
                            selected = localType == type,
                            onClick = { localType = type },
                            label = { Text(type) }
                        )
                    }
                }
                Button(
                    onClick = {
                        localPicker.launch(
                            arrayOf("text/*", "application/json", "text/csv", "text/plain", "*/*")
                        )
                    },
                    enabled = !vm.loading,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                    Text("Scegli file locale", modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
        AnimatedVisibility(visible = vm.esito != null, enter = fadeIn() + slideInVertically { it / 3 }) {
            Text(vm.esito.orEmpty(), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
        ErrorText(vm.error)
        vm.dettagli.forEach { line: String ->
            Text(line, style = MaterialTheme.typography.bodySmall, color = BrandMuted)
        }
        Spacer(Modifier.height(8.dp))
    }
}
