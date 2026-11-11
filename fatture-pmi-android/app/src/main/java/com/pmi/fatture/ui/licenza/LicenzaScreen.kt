package com.pmi.fatture.ui.licenza

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pmi.fatture.data.Repository
import com.pmi.fatture.ui.common.ErrorText
import kotlinx.coroutines.launch

@Composable
fun LicenzaScreen(
    repository: Repository,
    onActivated: () -> Unit
) {
    var key by remember { mutableStateOf("") }
    var offline by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Attivazione licenza", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            "Inserisci una chiave DEMO-XXXX (offline) oppure una chiave online.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = key,
            onValueChange = { key = it },
            label = { Text("Chiave di attivazione") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        TextButton(onClick = { offline = !offline }) {
            Text(if (offline) "Modalità offline" else "Modalità online")
        }
        Button(
            onClick = {
                loading = true
                error = null
                notice = null
                scope.launch {
                    try {
                        notice = if (offline) repository.attivaLicenzaOffline(key)
                        else repository.attivaLicenzaOnline(key, "")
                        onActivated()
                    } catch (e: Exception) {
                        error = e.message ?: "Attivazione non riuscita."
                    } finally {
                        loading = false
                    }
                }
            },
            enabled = !loading && key.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (loading) "Attivazione…" else "Attiva")
        }
        notice?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        ErrorText(error)
    }
}
