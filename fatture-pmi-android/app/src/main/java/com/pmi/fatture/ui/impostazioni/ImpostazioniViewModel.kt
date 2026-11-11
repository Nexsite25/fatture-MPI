package com.pmi.fatture.ui.impostazioni

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pmi.fatture.data.Repository
import com.pmi.fatture.data.model.AziendaSettings
import com.pmi.fatture.data.model.SmtpSettingsRequest
import com.pmi.fatture.data.model.SyncItem
import com.pmi.fatture.data.model.SyncSide
import com.pmi.fatture.data.model.TestSmtpRequest
import kotlinx.coroutines.launch

class ImpostazioniViewModel(private val repo: Repository) : ViewModel() {
    var settings by mutableStateOf<AziendaSettings?>(null)
    var smtpPassword by mutableStateOf("")
    var loading by mutableStateOf(false)
    var saving by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var notice by mutableStateOf<String?>(null)
    var syncItems by mutableStateOf<List<SyncItem>>(emptyList())
    var syncLoading by mutableStateOf(false)
    var syncApplying by mutableStateOf(false)
    val syncResolutions = androidx.compose.runtime.mutableStateMapOf<String, SyncSide>()
    var cloudProfiles by mutableStateOf<List<com.pmi.fatture.data.CloudProfile>>(emptyList())
    var pickBranding by mutableStateOf<String?>(null)

    fun loadCloudProfiles() {
        viewModelScope.launch {
            cloudProfiles = repo.cloudProfiles()
        }
    }

    fun aggiungiProfilo(name: String, url: String, token: String) {
        viewModelScope.launch {
            try {
                val updated = cloudProfiles + com.pmi.fatture.data.CloudProfile(
                    name = name.trim(),
                    baseUrl = url.trim(),
                    token = token.trim()
                )
                repo.salvaCloudProfiles(updated)
                cloudProfiles = updated
                notice = "Profilo cloud salvato."
            } catch (e: Exception) {
                error = e.message ?: "Impossibile salvare il profilo."
            }
        }
    }

    fun eliminaProfilo(profile: com.pmi.fatture.data.CloudProfile) {
        viewModelScope.launch {
            val updated = cloudProfiles.filterNot {
                it.name == profile.name && it.baseUrl == profile.baseUrl
            }
            repo.salvaCloudProfiles(updated)
            cloudProfiles = updated
        }
    }

    fun attivaProfilo(profile: com.pmi.fatture.data.CloudProfile) {
        viewModelScope.launch {
            try {
                repo.attivaProfiloCloud(profile)
                notice = "Profilo «${profile.name}» attivato."
            } catch (e: Exception) {
                error = e.message ?: "Attivazione profilo non riuscita."
            }
        }
    }

    fun salvaBranding(kind: String, bytes: ByteArray, extension: String) {
        saving = true
        error = null
        notice = null
        viewModelScope.launch {
            try {
                val path = repo.salvaBrandingAsset(kind, bytes, extension)
                settings = repo.impostazioniAzienda()
                notice = "File $kind salvato in $path"
            } catch (e: Exception) {
                error = e.message ?: "Salvataggio branding non riuscito."
            } finally {
                saving = false
                pickBranding = null
            }
        }
    }

    fun previewSync() {
        syncLoading = true
        error = null
        notice = null
        syncResolutions.clear()
        viewModelScope.launch {
            try {
                syncItems = repo.previewManualSync()
                notice = if (syncItems.isEmpty()) "Gli archivi sono già allineati."
                    else "Anteprima pronta: scegli un archivio per ogni conflitto."
            } catch (e: Exception) {
                error = e.message ?: "Impossibile preparare l'anteprima di sincronizzazione."
            } finally {
                syncLoading = false
            }
        }
    }

    fun scegliArchivio(key: String, side: SyncSide) {
        syncResolutions[key] = side
    }

    fun applicaSync() {
        val unresolved = syncItems.any { it.conflict && it.key !in syncResolutions }
        if (unresolved) {
            error = "Scegliere l'archivio da mantenere per ogni conflitto."
            return
        }
        syncApplying = true
        error = null
        notice = null
        viewModelScope.launch {
            try {
                val notes = repo.applyManualSync(syncItems, syncResolutions.toMap())
                syncItems = emptyList()
                syncResolutions.clear()
                notice = if (notes.isEmpty()) "Sincronizzazione completata."
                    else "Sincronizzazione completata. ${notes.joinToString(" ")}"
            } catch (e: Exception) {
                error = e.message ?: "Sincronizzazione interrotta. Verificare l'anteprima e riprovare."
            } finally {
                syncApplying = false
            }
        }
    }

    fun load() {
        loading = true
        error = null
        viewModelScope.launch {
            try {
                settings = repo.impostazioniAzienda()
            } catch (e: Exception) {
                error = e.message ?: "Impossibile caricare le impostazioni aziendali."
            } finally {
                loading = false
            }
        }
    }

    fun salva() {
        val current = settings ?: return
        if (current.ragioneSociale.isBlank()) {
            error = "La ragione sociale aziendale è obbligatoria."
            return
        }
        saving = true
        error = null
        notice = null
        viewModelScope.launch {
            try {
                val updated = repo.salvaImpostazioniAzienda(current)
                if (current.smtpHost.isNotBlank() && current.smtpSender.isNotBlank()) {
                    repo.salvaSmtp(smtpRequest(current))
                }
                settings = updated.copy(
                    smtpHost = current.smtpHost,
                    smtpPort = current.smtpPort,
                    smtpSecurity = current.smtpSecurity,
                    smtpUsername = current.smtpUsername,
                    smtpSender = current.smtpSender,
                    smtpConfigured = current.smtpConfigured
                        || (current.smtpHost.isNotBlank() && current.smtpSender.isNotBlank())
                )
                smtpPassword = ""
                notice = "Impostazioni salvate."
            } catch (e: Exception) {
                error = e.message ?: "Impossibile salvare le impostazioni."
            } finally {
                saving = false
            }
        }
    }

    fun attivaLicenza(offline: Boolean, key: String, activationUrl: String = "") {
        saving = true
        error = null
        notice = null
        viewModelScope.launch {
            try {
                notice = if (offline) repo.attivaLicenzaOffline(key)
                else repo.attivaLicenzaOnline(key, activationUrl)
            } catch (e: Exception) {
                error = e.message ?: "Attivazione non riuscita."
            } finally {
                saving = false
            }
        }
    }

    fun testaSmtp() {
        val current = settings ?: return
        saving = true
        error = null
        notice = null
        viewModelScope.launch {
            try {
                val request = smtpRequest(current)
                repo.testaSmtp(
                    TestSmtpRequest(
                        request.host, request.port, request.security,
                        request.username, request.password, request.sender
                    )
                )
                notice = "Test SMTP completato: il server ha accettato la configurazione."
            } catch (e: Exception) {
                error = e.message ?: "Test SMTP non riuscito."
            } finally {
                saving = false
            }
        }
    }

    fun updateSettings(update: (AziendaSettings) -> AziendaSettings) {
        settings = settings?.let(update)
    }

    private fun smtpRequest(current: AziendaSettings): SmtpSettingsRequest {
        if (current.smtpPort !in 1..65535) {
            throw IllegalArgumentException("La porta SMTP deve essere compresa tra 1 e 65535.")
        }
        if (current.smtpHost.isBlank() || current.smtpSender.isBlank()) {
            throw IllegalArgumentException("Inserire server SMTP e indirizzo mittente.")
        }
        return SmtpSettingsRequest(
            host = current.smtpHost.trim(),
            port = current.smtpPort,
            security = current.smtpSecurity,
            username = current.smtpUsername.trim(),
            password = smtpPassword,
            sender = current.smtpSender.trim()
        )
    }
}
