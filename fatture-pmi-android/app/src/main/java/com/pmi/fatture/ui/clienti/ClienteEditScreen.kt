package com.pmi.fatture.ui.clienti

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pmi.fatture.data.model.Cliente
import com.pmi.fatture.ui.common.ErrorText
import com.pmi.fatture.ui.common.ScreenScaffold

@Composable
fun ClienteEditScreen(
    vm: ClientiViewModel,
    cliente: Cliente?,
    onSaved: () -> Unit,
    onBack: () -> Unit
) {
    val c = cliente ?: Cliente()
    var ragione by rememberSaveable(c.id) { mutableStateOf(c.ragioneSociale) }
    var piva by rememberSaveable(c.id) { mutableStateOf(c.piva) }
    var cf by rememberSaveable(c.id) { mutableStateOf(c.cf) }
    var indirizzo by rememberSaveable(c.id) { mutableStateOf(c.indirizzo) }
    var cap by rememberSaveable(c.id) { mutableStateOf(c.cap) }
    var citta by rememberSaveable(c.id) { mutableStateOf(c.citta) }
    var provincia by rememberSaveable(c.id) { mutableStateOf(c.provincia) }
    var nazione by rememberSaveable(c.id) { mutableStateOf(c.nazione.ifBlank { "IT" }) }
    var email by rememberSaveable(c.id) { mutableStateOf(c.email) }
    var telefono by rememberSaveable(c.id) { mutableStateOf(c.telefono) }
    var pec by rememberSaveable(c.id) { mutableStateOf(c.pec) }
    var codiceDestinatario by rememberSaveable(c.id) { mutableStateOf(c.codiceDestinatario) }

    ScreenScaffold(title = if (cliente == null) "Nuovo cliente" else "Modifica cliente", onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp)
        ) {
            Campo("Ragione sociale *", ragione) { ragione = it }
            Campo("Partita IVA", piva) { piva = it }
            Campo("Codice fiscale", cf) { cf = it }
            Campo("Indirizzo", indirizzo) { indirizzo = it }
            Campo("CAP", cap) { cap = it }
            Campo("Città", citta) { citta = it }
            Campo("Provincia", provincia) { provincia = it }
            Campo("Nazione (ISO)", nazione) { nazione = it }
            Campo("Email", email) { email = it }
            Campo("Telefono", telefono) { telefono = it }
            Campo("PEC", pec) { pec = it }
            Campo("Codice destinatario SDI", codiceDestinatario) { codiceDestinatario = it }
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = {
                    if (ragione.isBlank()) { vm.error = "Ragione sociale obbligatoria"; return@Button }
                    val codice = codiceDestinatario.trim().uppercase()
                    if (codice.isNotEmpty() && codice.length != 7) {
                        vm.error = "Il codice destinatario SDI deve avere 7 caratteri"
                        return@Button
                    }
                    val limiti = listOf(
                        "Ragione sociale" to (ragione to 150),
                        "Partita IVA" to (piva to 20),
                        "Codice fiscale" to (cf to 20),
                        "Indirizzo" to (indirizzo to 150),
                        "CAP" to (cap to 10),
                        "Città" to (citta to 100),
                        "Provincia" to (provincia to 50),
                        "Nazione" to (nazione to 2),
                        "Email" to (email to 120),
                        "Telefono" to (telefono to 30),
                        "PEC" to (pec to 120),
                        "Codice destinatario" to (codice to 7)
                    )
                    val campoTroppoLungo = limiti.firstOrNull { (_, campo) -> campo.first.length > campo.second }
                    if (campoTroppoLungo != null) {
                        vm.error = "${campoTroppoLungo.first}: massimo ${campoTroppoLungo.second.second} caratteri"
                        return@Button
                    }
                    vm.salva(
                        Cliente(
                            c.id, ragione, piva, cf, indirizzo, cap, citta, provincia, email, telefono,
                            pec, codice, nazione.trim().ifBlank { "IT" }
                        ),
                        onSaved
                    )
                },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Salva cliente") }
            Spacer(Modifier.height(8.dp))
            ErrorText(vm.error)
        }
    }
}

@Composable
private fun Campo(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) },
        singleLine = true, shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
    )
}
