package com.pmi.fatture.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("session")

enum class DataMode {
    LOCAL,
    REMOTE
}

class SessionManager(private val context: Context) {

    private val KEY_TOKEN = stringPreferencesKey("token")
    private val KEY_BASE_URL = stringPreferencesKey("base_url")
    private val KEY_DATA_MODE = stringPreferencesKey("data_mode")
    private val KEY_SMTP_PASSWORD = stringPreferencesKey("smtp_password")
    private val KEY_LICENSE = stringPreferencesKey("license_key")
    private val KEY_CLOUD_PROFILES = stringPreferencesKey("cloud_profiles_json")

    val token: Flow<String?> = context.dataStore.data.map { it[KEY_TOKEN] }
    val baseUrl: Flow<String?> = context.dataStore.data.map { it[KEY_BASE_URL] }
    val smtpPassword: Flow<String?> = context.dataStore.data.map { it[KEY_SMTP_PASSWORD] }
    val licenseKey: Flow<String?> = context.dataStore.data.map { it[KEY_LICENSE] }
    val cloudProfilesJson: Flow<String?> = context.dataStore.data.map { it[KEY_CLOUD_PROFILES] }
    val dataMode: Flow<DataMode> = context.dataStore.data.map {
        if (it[KEY_DATA_MODE] == DataMode.LOCAL.name) DataMode.LOCAL else DataMode.REMOTE
    }

    suspend fun currentDataMode(): DataMode = dataMode.first()

    suspend fun saveSession(token: String, baseUrl: String) {
        context.dataStore.edit {
            it[KEY_TOKEN] = token
            it[KEY_BASE_URL] = baseUrl
            it[KEY_DATA_MODE] = DataMode.REMOTE.name
        }
    }

    suspend fun startLocalMode() {
        context.dataStore.edit {
            it[KEY_DATA_MODE] = DataMode.LOCAL.name
        }
    }

    suspend fun saveBaseUrl(baseUrl: String) {
        context.dataStore.edit { it[KEY_BASE_URL] = baseUrl }
    }

    suspend fun saveSmtpPassword(password: String) {
        context.dataStore.edit { it[KEY_SMTP_PASSWORD] = password }
    }

    suspend fun saveLicenseKey(key: String) {
        context.dataStore.edit { it[KEY_LICENSE] = key }
    }

    suspend fun isLicensed(): Boolean = !licenseKey.first().isNullOrBlank()

    suspend fun saveCloudProfilesJson(json: String) {
        context.dataStore.edit { it[KEY_CLOUD_PROFILES] = json }
    }

    suspend fun clear() {
        context.dataStore.edit { it.clear() }
    }
}

data class CloudProfile(
    val name: String,
    val baseUrl: String,
    val token: String
)
