package com.ganaderiafacil.app.data.local.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ganaderiafacil.app.domain.model.LastEditableRecord
import com.ganaderiafacil.app.domain.model.RecordKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ganaderia_facil_prefs")

class AppPreferences(private val context: Context) {

    private object Keys {
        val HANDS_BUSY_MODE = booleanPreferencesKey("hands_busy_mode")
        val LAST_RECORD_KIND = stringPreferencesKey("last_record_kind")
        val LAST_RECORD_ID = stringPreferencesKey("last_record_id")
        val APPS_SCRIPT_URL = stringPreferencesKey("apps_script_url")
        val SYNC_SECRET = stringPreferencesKey("sync_secret")
        val LAST_SYNC_EPOCH = longPreferencesKey("last_sync_epoch")
    }

    val handsBusyMode: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.HANDS_BUSY_MODE] ?: false
    }

    val lastEditableRecord: Flow<LastEditableRecord?> = context.dataStore.data.map { prefs ->
        val kindStr = prefs[Keys.LAST_RECORD_KIND]
        val id = prefs[Keys.LAST_RECORD_ID]
        if (kindStr != null && !id.isNullOrBlank()) {
            runCatching { LastEditableRecord(RecordKind.valueOf(kindStr), id) }.getOrNull()
        } else {
            null
        }
    }

    val appsScriptUrl: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.APPS_SCRIPT_URL] ?: ""
    }

    val syncSecret: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.SYNC_SECRET] ?: ""
    }

    val lastSyncEpochMillis: Flow<Long?> = context.dataStore.data.map { prefs ->
        prefs[Keys.LAST_SYNC_EPOCH]
    }

    suspend fun setHandsBusyMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HANDS_BUSY_MODE] = enabled }
    }

    suspend fun setLastEditableRecord(kind: RecordKind, recordId: String) {
        context.dataStore.edit {
            it[Keys.LAST_RECORD_KIND] = kind.name
            it[Keys.LAST_RECORD_ID] = recordId
        }
    }

    suspend fun setSyncEndpoint(url: String, secret: String) {
        context.dataStore.edit {
            it[Keys.APPS_SCRIPT_URL] = url.trim()
            it[Keys.SYNC_SECRET] = secret.trim()
        }
    }

    suspend fun setLastSyncEpochMillis(epochMillis: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNC_EPOCH] = epochMillis }
    }

    suspend fun getAppsScriptUrlOnce(): String = appsScriptUrl.first()
    suspend fun getSyncSecretOnce(): String = syncSecret.first()
}
