package com.pmi.fatture.ui.impostazioni

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.pmi.fatture.data.model.AziendaSettings
import com.pmi.fatture.data.model.SyncSide
import com.pmi.fatture.ui.common.ErrorText
import com.pmi.fatture.ui.common.LoadingBox

@Composable
fun ImpostazioniScreen(vm: ImpostazioniViewModel) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { vm.load() }
    val brandingPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val kind = vm.pickBranding ?: return@rememberLauncherForActivityResult
        if (uri == null) {
            vm.pickBranding = null
            return@rememberLauncherForActivityResult
        }
        val name = uri.lastPathSegment?.substringAfterLast('/') ?: "asset.bin"
        val ext = name.substringAfterLast('.', "png")
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        if (bytes != null) vm.salvaBranding(kind, bytes, ext) else vm.pickBranding = null
    }
    LaunchedEffect(vm.pickBranding) {
        if (vm.pickBranding != null) {
            brandingPicker.launch(arrayOf("image/*"))
        }
    }
    val settings = vm.settings
    if (settings == null) {
        if (vm.loading) LoadingBox() else Column(Modifier.padding(20.dp)) {
            ErrorText(vm.error)
            TextButton(onClick = vm::load) { Text("Riprova") }
        }
        return
    }
    var ivaText by remember(settings) { mutableStateOf(settings.ivaDefault.stripTrailingZeros().toPlainString()) }
    var numeroPorta by remember(settings) { mutableStateOf(settings.smtpPort.toString()) }
    var securityMenu by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SectionCard("Sincronizzazione manuale") {
            Text(
                "Il trasferimento parte solo su richiesta. Le divergenze non vengono sovrascritte: scegli esplicitamente quale versione mantenere.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = vm::previewSync,
                    enabled = !vm.syncLoading && !vm.syncApplying
                ) {
                    if (vm.syncLoading) CircularProgressIndicator(Modifier.height(20.dp), strokeWidth = 2.dp)
                    else Text("Confronta archivi")
                }
                if (vm.syncItems.isNotEmpty()) {
                    Button(
                        onClick = vm::applicaSync,
                        enabled = !vm.syncLoading && !vm.syncApplying
                            && vm.syncItems.filter { it.conflict }.all { it.key in vm.syncResolutions }
                    ) {
                        if (vm.syncApplying) CircularProgressIndicator(Modifier.height(20.dp), strokeWidth = 2.dp)
                        else Text("Sincronizza")
                    }
                }
            }
            vm.syncItems.forEach { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (item.conflict) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            item.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (item.conflict) {
                            Text("Locale: ${item.localSummary}", style = MaterialTheme.typography.bodySmall)
                            Text("Cloud: ${item.cloudSummary}", style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = {
                                    vm.scegliArchivio(item.key, SyncSide.LOCAL)
                                }) {
                                    Text(if (vm.syncResolutions[item.key] == SyncSide.LOCAL)
                                        "✓ Mantieni locale" else "Mantieni locale")
                                }
                                TextButton(onClick = {
                                    vm.scegliArchivio(item.key, SyncSide.CLOUD)
                                }) {
                                    Text(if (vm.syncResolutions[item.key] == SyncSide.CLOUD)
                                        "✓ Mantieni cloud" else "Mantieni cloud")
                                }
                            }
                        } else {
                            val source = if (item.localPayload != null) "locale" else "cloud"
                            Text("Nuovo record nell'archivio $source.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        SectionCard("Dati dell'azienda") {
            SettingField("Ragione sociale *", settings.ragioneSociale) {
                vm.updateSettings { s -> s.copy(ragioneSociale = it) }
            }
            SettingField("Partita IVA", settings.piva) {
                vm.updateSettings { s -> s.copy(piva = it) }
            }
            SettingField("Indirizzo", settings.indirizzo) {
                vm.updateSettings { s -> s.copy(indirizzo = it) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingField("CAP", settings.cap, Modifier.weight(1f)) {
                    vm.updateSettings { s -> s.copy(cap = it) }
                }
                SettingField("Città", settings.citta, Modifier.weight(2f)) {
                    vm.updateSettings { s -> s.copy(citta = it) }
                }
            }
            SettingField("Provincia", settings.provincia) {
                vm.updateSettings { s -> s.copy(provincia = it) }
            }
            SettingField("Email aziendale", settings.email, keyboard = KeyboardType.Email) {
                vm.updateSettings { s -> s.copy(email = it) }
            }
            SettingField("Telefono", settings.telefono, keyboard = KeyboardType.Phone) {
                vm.updateSettings { s -> s.copy(telefono = it) }
            }
            SettingField("IBAN da riportare in fattura", settings.iban) {
                vm.updateSettings { s -> s.copy(iban = it) }
            }
            SettingField("IVA predefinita (%)", ivaText, keyboard = KeyboardType.Decimal) {
                ivaText = it
                it.toBigDecimalOrNull()?.let { rate ->
                    vm.updateSettings { s -> s.copy(ivaDefault = rate) }
                }
            }
            SettingField("Pagamento predefinito", settings.pagamentoDefault) {
                vm.updateSettings { s -> s.copy(pagamentoDefault = it) }
            }
        }

        SectionCard("Branding documenti") {
            Text(
                "Logo e firma vengono salvati in locale e sincronizzati sulle impostazioni aziendali.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Logo: ${settings.logoPath.ifBlank { "non impostato" }}",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                "Firma: ${settings.firmaPath.ifBlank { "non impostata" }}",
                style = MaterialTheme.typography.bodySmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { vm.pickBranding = "logo" }) { Text("Carica logo") }
                TextButton(onClick = { vm.pickBranding = "firma" }) { Text("Carica firma") }
            }
            SettingField("Font PDF", settings.documentFont) {
                vm.updateSettings { s -> s.copy(documentFont = it) }
            }
            SettingField("Colore primario", settings.documentPrimaryColor) {
                vm.updateSettings { s -> s.copy(documentPrimaryColor = it) }
            }
            SettingField("Colore accento", settings.documentAccentColor) {
                vm.updateSettings { s -> s.copy(documentAccentColor = it) }
            }
            SettingField("Margine pagina (mm)", settings.documentPageMargin.toString(), keyboard = KeyboardType.Number) {
                it.toIntOrNull()?.let { margin ->
                    vm.updateSettings { s -> s.copy(documentPageMargin = margin.coerceIn(5, 40)) }
                }
            }
            SettingField("Layout JSON", settings.documentLayoutJson) {
                vm.updateSettings { s -> s.copy(documentLayoutJson = it) }
            }
            TextButton(onClick = {
                vm.updateSettings { s ->
                    s.copy(
                        documentFont = "Arial",
                        documentPrimaryColor = "#1E3A8A",
                        documentAccentColor = "#2563EB",
                        documentPageMargin = 15,
                        documentLayoutJson = ""
                    )
                }
            }) { Text("Ripristina layout predefinito") }
        }

        SectionCard("Licenza") {
            var licenseKey by remember { mutableStateOf("") }
            var offline by remember { mutableStateOf(true) }
            SettingField("Chiave (DEMO-XXXX o online)", licenseKey) { licenseKey = it }
            TextButton(onClick = { offline = !offline }) {
                Text(if (offline) "Modalità: offline" else "Modalità: online")
            }
            Button(
                onClick = { vm.attivaLicenza(offline, licenseKey) },
                enabled = !vm.saving && licenseKey.isNotBlank()
            ) { Text("Attiva licenza") }
        }

        SectionCard("Profili cloud") {
            var profileName by remember { mutableStateOf("") }
            var profileUrl by remember { mutableStateOf("") }
            var profileToken by remember { mutableStateOf("") }
            LaunchedEffect(Unit) { vm.loadCloudProfiles() }
            vm.cloudProfiles.forEach { profile ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(profile.name, fontWeight = FontWeight.SemiBold)
                        Text(profile.baseUrl, style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { vm.attivaProfilo(profile) }) { Text("Usa") }
                    TextButton(onClick = { vm.eliminaProfilo(profile) }) { Text("Elimina") }
                }
            }
            SettingField("Nome profilo", profileName) { profileName = it }
            SettingField("URL server", profileUrl) { profileUrl = it }
            SettingField("Token", profileToken) { profileToken = it }
            Button(
                onClick = {
                    vm.aggiungiProfilo(profileName, profileUrl, profileToken)
                    profileName = ""
                    profileUrl = ""
                    profileToken = ""
                },
                enabled = profileName.isNotBlank() && profileUrl.isNotBlank() && profileToken.isNotBlank()
            ) { Text("Salva profilo") }
        }

        SectionCard("Posta aziendale (SMTP)") {
            Text(
                "In locale le credenziali restano sul dispositivo. In remoto restano sul server aziendale.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SettingField("Server SMTP", settings.smtpHost) {
                vm.updateSettings { s -> s.copy(smtpHost = it) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingField("Porta", numeroPorta, Modifier.weight(1f), KeyboardType.Number) {
                    numeroPorta = it
                    it.toIntOrNull()?.let { port -> vm.updateSettings { s -> s.copy(smtpPort = port) } }
                }
                androidx.compose.foundation.layout.Box(Modifier.weight(2f)) {
                    TextButton(onClick = { securityMenu = true }) {
                        Text("Sicurezza: ${settings.smtpSecurity}")
                    }
                    DropdownMenu(
                        expanded = securityMenu,
                        onDismissRequest = { securityMenu = false }
                    ) {
                        listOf("STARTTLS", "SSL_TLS").forEach { security ->
                            DropdownMenuItem(
                                text = { Text(when (security) {
                                    "SSL_TLS" -> "SSL/TLS"
                                    else -> "STARTTLS"
                                }) },
                                onClick = {
                                    securityMenu = false
                                    vm.updateSettings { s -> s.copy(smtpSecurity = security) }
                                }
                            )
                        }
                    }
                }
            }
            SettingField("Utente SMTP (email completa)", settings.smtpUsername,
                keyboard = KeyboardType.Email) {
                vm.updateSettings { s -> s.copy(smtpUsername = it) }
            }
            OutlinedTextField(
                value = vm.smtpPassword,
                onValueChange = { vm.smtpPassword = it },
                label = { Text(if (settings.smtpConfigured) "Nuova password SMTP (vuoto = invariata)"
                    else "Password SMTP") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
            SettingField("Indirizzo mittente", settings.smtpSender, keyboard = KeyboardType.Email) {
                vm.updateSettings { s -> s.copy(smtpSender = it) }
            }
            Text(
                if (settings.smtpConfigured) "Server SMTP configurato" else "Configurazione SMTP non ancora verificata",
                color = if (settings.smtpConfigured) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium
            )
        }

        vm.notice?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        ErrorText(vm.error)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(onClick = vm::testaSmtp, enabled = !vm.saving) { Text("Test SMTP") }
            Spacer(Modifier.weight(1f))
            Button(onClick = {
                ivaText.toBigDecimalOrNull()?.let { rate ->
                    vm.updateSettings { s -> s.copy(ivaDefault = rate) }
                    numeroPorta.toIntOrNull()?.let { port ->
                        vm.updateSettings { s -> s.copy(smtpPort = port) }
                        vm.salva()
                    } ?: run { vm.error = "La porta SMTP deve essere un numero." }
                } ?: run { vm.error = "L'aliquota IVA deve essere un numero." }
            }, enabled = !vm.saving) {
                if (vm.saving) CircularProgressIndicator(Modifier.height(20.dp), strokeWidth = 2.dp)
                else Text("Salva impostazioni")
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(
            1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)
        ),
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun SettingField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Text,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth()
    )
}
