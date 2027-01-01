package com.ganaderiafacil.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ganaderiafacil.app.data.repository.GanaderiaRepository
import com.ganaderiafacil.app.domain.model.DailySummary
import com.ganaderiafacil.app.domain.model.LastEditableRecord
import com.ganaderiafacil.app.domain.model.SyncOverview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class HomeViewModel(
    private val repository: GanaderiaRepository
) : ViewModel() {

    val todayIso: String = LocalDate.now().toString()

    val handsBusyMode: StateFlow<Boolean> = repository.handsBusyMode.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), false
    )

    val dailySummary: StateFlow<DailySummary> = repository.observeDailySummary(todayIso).stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), DailySummary(todayIso)
    )

    val syncOverview: StateFlow<SyncOverview> = repository.syncOverview.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), SyncOverview()
    )

    val lastEditableRecord: StateFlow<LastEditableRecord?> = repository.lastEditableRecord.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), null
    )

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private val _syncSecret = MutableStateFlow("")
    val syncSecret: StateFlow<String> = _syncSecret.asStateFlow()

    init {
        viewModelScope.launch {
            _syncSecret.value = repository.getSyncSecretOnce()
        }
    }

    fun toggleHandsBusyMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setHandsBusyMode(enabled)
        }
    }

    fun saveSyncConfig(url: String, secret: String) {
        viewModelScope.launch {
            repository.saveSyncConfig(url, secret)
            _syncSecret.value = secret.trim()
            _syncMessage.value = "Conexión guardada. Sincronización automática activada."
        }
    }

    fun syncNow() {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            _syncMessage.value = null
            val result = repository.triggerManualSync()
            _syncMessage.value = when {
                result.skippedNoEndpoint -> "Primero pega y guarda la URL de Google Apps Script."
                result.textFailed -> "Sin conexión para subir datos: ${result.errorMessage ?: "reintenta luego"}"
                result.photoFailedCount > 0 ->
                    "Datos subidos (${result.textItemsSynced}). Faltan ${result.photoFailedCount} foto(s) por subir."
                result.textItemsSynced == 0 && result.photosSynced == 0 ->
                    "Todo ya está al día en Google Sheets."
                else ->
                    "Listo: ${result.textItemsSynced} dato(s) y ${result.photosSynced} foto(s) sincronizados."
            }
            _isSyncing.value = false
        }
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }
}
