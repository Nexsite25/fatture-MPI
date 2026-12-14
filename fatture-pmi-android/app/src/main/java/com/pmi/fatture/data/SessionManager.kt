package com.pmi.fatture.data

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val Context.sessionMetaStore by preferencesDataStore("session_meta")
/** Vecchio DataStore in chiaro (pre EncryptedSharedPreferences). */
private val Context.legacySessionStore by preferencesDataStore("session")

enum class DataMode {
    LOCAL,
    REMOTE
}

class SessionManager(private val context: Context) {

    private val KEY_TOKEN = stringPreferencesKey("token")
    private val KEY_BASE_URL = stringPreferencesKey("base_url")
    private val KEY_DATA_MODE = stringPreferencesKey("data_mode")
    private val KEY_LAST_SYNC = stringPreferencesKey("last_full_sync_at")

    private val migrateMutex = Mutex()
    @Volatile private var migrated = false

    private val securePrefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "secure_session",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private val _token = MutableStateFlow<String?>(null)
    private val _baseUrl = MutableStateFlow<String?>(null)

    val token: Flow<String?> = _token.asStateFlow()
    val baseUrl: Flow<String?> = _baseUrl.asStateFlow()
    val lastFullSyncAt: Flow<String?> = context.sessionMetaStore.data.map { it[KEY_LAST_SYNC] }
    val dataMode: Flow<DataMode> = context.sessionMetaStore.data.map {
        if (it[KEY_DATA_MODE] == DataMode.LOCAL.name) DataMode.LOCAL else DataMode.REMOTE
    }

    suspend fun currentDataMode(): DataMode = dataMode.first()

    /** Carica secure prefs e migra eventuali credenziali legacy in chiaro. */
    suspend fun bootstrap() {
        migrateLegacyPlaintextIfNeeded()
        _token.value = securePrefs.getString(PREF_TOKEN, null)
        _baseUrl.value = securePrefs.getString(PREF_BASE_URL, null)
    }

    suspend fun saveSession(token: String, baseUrl: String) {
        migrateLegacyPlaintextIfNeeded()
        securePrefs.edit()
            .putString(PREF_TOKEN, token)
            .putString(PREF_BASE_URL, baseUrl)
            .apply()
        _token.value = token
        _baseUrl.value = baseUrl
        context.sessionMetaStore.edit {
            it[KEY_DATA_MODE] = DataMode.REMOTE.name
        }
    }

    suspend fun startLocalMode() {
        migrateLegacyPlaintextIfNeeded()
        context.sessionMetaStore.edit {
            it[KEY_DATA_MODE] = DataMode.LOCAL.name
        }
    }

    suspend fun saveBaseUrl(baseUrl: String) {
        migrateLegacyPlaintextIfNeeded()
        securePrefs.edit().putString(PREF_BASE_URL, baseUrl).apply()
        _baseUrl.value = baseUrl
    }

    suspend fun saveLastFullSyncAt(isoInstant: String) {
        context.sessionMetaStore.edit { it[KEY_LAST_SYNC] = isoInstant }
    }

    suspend fun clear() {
        migrateLegacyPlaintextIfNeeded()
        securePrefs.edit().clear().apply()
        _token.value = null
        _baseUrl.value = null
        context.sessionMetaStore.edit { it.clear() }
        context.legacySessionStore.edit { it.clear() }
    }

    /**
     * Copia token/URL dal DataStore `session` (plaintext) verso EncryptedSharedPreferences,
     * poi rimuove le chiavi sensibili dal legacy store.
     */
    suspend fun migrateLegacyPlaintextIfNeeded() = migrateMutex.withLock {
        if (migrated) return
        val legacy = context.legacySessionStore.data.first()
        val legacyToken = legacy[KEY_TOKEN]
        val legacyUrl = legacy[KEY_BASE_URL]
        val legacyMode = legacy[KEY_DATA_MODE]
        val legacySync = legacy[KEY_LAST_SYNC]

        val secureToken = securePrefs.getString(PREF_TOKEN, null)
        val secureUrl = securePrefs.getString(PREF_BASE_URL, null)

        if (!legacyToken.isNullOrBlank() && secureToken.isNullOrBlank()) {
            securePrefs.edit().putString(PREF_TOKEN, legacyToken).apply()
            _token.value = legacyToken
        }
        if (!legacyUrl.isNullOrBlank() && secureUrl.isNullOrBlank()) {
            securePrefs.edit().putString(PREF_BASE_URL, legacyUrl).apply()
            _baseUrl.value = legacyUrl
        }

        if (!legacyMode.isNullOrBlank() || !legacySync.isNullOrBlank()) {
            context.sessionMetaStore.edit { meta ->
                if (!legacyMode.isNullOrBlank() && meta[KEY_DATA_MODE] == null) {
                    meta[KEY_DATA_MODE] = legacyMode
                }
                if (!legacySync.isNullOrBlank() && meta[KEY_LAST_SYNC] == null) {
                    meta[KEY_LAST_SYNC] = legacySync
                }
            }
        }

        if (legacyToken != null || legacyUrl != null || legacyMode != null || legacySync != null) {
            context.legacySessionStore.edit { it.clear() }
        }
        migrated = true
    }

    companion object {
        private const val PREF_TOKEN = "token"
        private const val PREF_BASE_URL = "base_url"
    }
}
