package com.ganaderiafacil.app.data.sync

import com.ganaderiafacil.app.data.local.entity.SyncQueueEntity
import com.ganaderiafacil.app.data.remote.PhotoQueuePayload
import com.ganaderiafacil.app.data.remote.SheetRowUpsert
import com.ganaderiafacil.app.data.remote.SyncTransport
import com.ganaderiafacil.app.domain.model.PhotoSyncStatus
import com.ganaderiafacil.app.domain.model.SyncQueueEntityType
import com.ganaderiafacil.app.domain.model.SyncStatus
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * Storage abstraction used by SyncEngine so priority ordering and retry logic
 * can be unit-tested cleanly without requiring an Android device.
 */
interface SyncQueueStore {
    suspend fun getPendingByPriority(priority: Int): List<SyncQueueEntity>
    suspend fun markStatusBatch(queueKeys: List<String>, status: SyncStatus)
    suspend fun removeAll(queueKeys: List<String>)
    suspend fun remove(queueKey: String)
    suspend fun markFailed(queueKey: String, error: String?)
    suspend fun markEntitySynced(entityType: SyncQueueEntityType, entityId: String)
    suspend fun markPhotoSynced(animalId: String, driveUrl: String)
    suspend fun markPhotoFailed(animalId: String)
    suspend fun readPhotoBase64(localPhotoPath: String): String?
    suspend fun getEndpointConfig(): Pair<String, String> // url to secret
    suspend fun recordSuccessfulSync(epochMillis: Long)
}

data class SyncRunResult(
    val textItemsSynced: Int,
    val photosSynced: Int,
    val textFailed: Boolean,
    val photoFailedCount: Int,
    val skippedNoEndpoint: Boolean = false,
    val errorMessage: String? = null
) {
    val isFullySuccessful: Boolean
        get() = !skippedNoEndpoint && !textFailed && photoFailedCount == 0
}

/**
 * Two-phase priority sync engine:
 * 1. Phase 1 (Priority 1): Upload ALL pending text records (Compras, Ventas, Rentas, Resumen_Ganado)
 *    first via batch upsert by ID.
 * 2. Phase 2 (Priority 2): Only after Phase 1 succeeds without text errors, upload pending photos
 *    one by one to Google Drive in the background.
 */
class SyncEngine(
    private val store: SyncQueueStore,
    private val transport: SyncTransport,
    private val gson: Gson = Gson(),
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private val rowListType = object : TypeToken<List<SheetRowUpsert>>() {}.type

    suspend fun runSync(): SyncRunResult {
        val (endpointUrl, secret) = store.getEndpointConfig()
        if (endpointUrl.isBlank()) {
            return SyncRunResult(
                textItemsSynced = 0,
                photosSynced = 0,
                textFailed = false,
                photoFailedCount = 0,
                skippedNoEndpoint = true,
                errorMessage = "URL de Google Apps Script no configurada"
            )
        }

        // --- PHASE 1: TEXT RECORDS FIRST (PRIORITY 1) ---
        val pendingTextItems = store.getPendingByPriority(SyncQueueEntity.PRIORITY_TEXT)
        var textSyncedCount = 0

        if (pendingTextItems.isNotEmpty()) {
            val queueKeys = pendingTextItems.map { it.queueKey }
            store.markStatusBatch(queueKeys, SyncStatus.SYNCING)

            val allRows = mutableListOf<SheetRowUpsert>()
            for (item in pendingTextItems) {
                val parsed: List<SheetRowUpsert> = runCatching {
                    gson.fromJson<List<SheetRowUpsert>>(item.payloadJson, rowListType)
                }.getOrDefault(emptyList())
                allRows.addAll(parsed)
            }

            if (allRows.isNotEmpty()) {
                val result = transport.syncTextRows(endpointUrl, secret, allRows)
                if (result.isFailure) {
                    val err = result.exceptionOrNull()?.message ?: "Sin conexión a Google Sheets"
                    for (item in pendingTextItems) {
                        store.markFailed(item.queueKey, err)
                    }
                    // Network priority rule: do NOT upload heavy photos while text records failed
                    return SyncRunResult(
                        textItemsSynced = 0,
                        photosSynced = 0,
                        textFailed = true,
                        photoFailedCount = 0,
                        errorMessage = err
                    )
                }
            }

            store.removeAll(queueKeys)
            for (item in pendingTextItems) {
                store.markEntitySynced(item.entityType, item.entityId)
            }
            textSyncedCount = pendingTextItems.size
        }

        // --- PHASE 2: BACKGROUND PHOTOS TO GOOGLE DRIVE (PRIORITY 2) ---
        val pendingPhotos = store.getPendingByPriority(SyncQueueEntity.PRIORITY_PHOTO)
        var photosSyncedCount = 0
        var photoFailedCount = 0
        var lastPhotoError: String? = null

        for (photoItem in pendingPhotos) {
            store.markStatusBatch(listOf(photoItem.queueKey), SyncStatus.SYNCING)
            val payload = runCatching {
                gson.fromJson(photoItem.payloadJson, PhotoQueuePayload::class.java)
            }.getOrNull()

            if (payload == null) {
                store.remove(photoItem.queueKey)
                continue
            }

            val base64 = store.readPhotoBase64(payload.localPhotoPath)
            if (base64.isNullOrBlank()) {
                store.markFailed(photoItem.queueKey, "Archivo de foto no encontrado en el teléfono")
                store.markPhotoFailed(payload.animalId)
                photoFailedCount++
                lastPhotoError = "Archivo de foto no encontrado"
                continue
            }

            val fileName = "${payload.animalId}.jpg"
            val uploadResult = transport.uploadPhoto(
                endpointUrl = endpointUrl,
                secret = secret,
                animalId = payload.animalId,
                fileName = fileName,
                base64Data = base64
            )

            if (uploadResult.isSuccess) {
                val driveUrl = uploadResult.getOrNull()?.driveUrl.orEmpty()
                store.markPhotoSynced(payload.animalId, driveUrl)
                store.remove(photoItem.queueKey)
                photosSyncedCount++
            } else {
                val err = uploadResult.exceptionOrNull()?.message ?: "Error al subir foto"
                store.markFailed(photoItem.queueKey, err)
                store.markPhotoFailed(payload.animalId)
                photoFailedCount++
                lastPhotoError = err
            }
        }

        if (photoFailedCount == 0) {
            store.recordSuccessfulSync(clock())
        }

        return SyncRunResult(
            textItemsSynced = textSyncedCount,
            photosSynced = photosSyncedCount,
            textFailed = false,
            photoFailedCount = photoFailedCount,
            errorMessage = lastPhotoError
        )
    }
}
