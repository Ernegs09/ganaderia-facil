package com.ganaderiafacil.app.data.sync

import com.ganaderiafacil.app.data.local.GanaderiaDatabase
import com.ganaderiafacil.app.data.local.entity.SyncQueueEntity
import com.ganaderiafacil.app.data.local.prefs.AppPreferences
import com.ganaderiafacil.app.domain.model.PhotoSyncStatus
import com.ganaderiafacil.app.domain.model.SyncQueueEntityType
import com.ganaderiafacil.app.domain.model.SyncStatus

class RoomSyncQueueStore(
    private val db: GanaderiaDatabase,
    private val prefs: AppPreferences
) : SyncQueueStore {

    override suspend fun getPendingByPriority(priority: Int): List<SyncQueueEntity> =
        db.syncQueueDao().getPendingByPriority(priority)

    override suspend fun markStatusBatch(queueKeys: List<String>, status: SyncStatus) {
        if (queueKeys.isNotEmpty()) {
            db.syncQueueDao().markStatusBatch(queueKeys, status, System.currentTimeMillis())
        }
    }

    override suspend fun removeAll(queueKeys: List<String>) {
        if (queueKeys.isNotEmpty()) {
            db.syncQueueDao().removeAll(queueKeys)
        }
    }

    override suspend fun remove(queueKey: String) {
        db.syncQueueDao().remove(queueKey)
    }

    override suspend fun markFailed(queueKey: String, error: String?) {
        db.syncQueueDao().markFailed(queueKey, SyncStatus.FAILED, error, System.currentTimeMillis())
    }

    override suspend fun markEntitySynced(entityType: SyncQueueEntityType, entityId: String) {
        val now = System.currentTimeMillis()
        when (entityType) {
            SyncQueueEntityType.PURCHASE_OPERATION,
            SyncQueueEntityType.SALE_OPERATION -> db.operationDao().updateSyncStatus(entityId, SyncStatus.SYNCED, now)
            SyncQueueEntityType.RENTAL -> db.rentalDao().updateSyncStatus(entityId, SyncStatus.SYNCED, now)
            SyncQueueEntityType.ANIMAL_SUMMARY -> db.animalDao().updateSyncStatus(entityId, SyncStatus.SYNCED, now)
            SyncQueueEntityType.ANIMAL_PHOTO -> Unit
        }
    }

    override suspend fun markPhotoSynced(animalId: String, driveUrl: String) {
        db.animalDao().updatePhotoSync(
            animalId = animalId,
            driveUrl = driveUrl,
            photoStatus = PhotoSyncStatus.SYNCED,
            updatedAt = System.currentTimeMillis()
        )
    }

    override suspend fun markPhotoFailed(animalId: String) {
        db.animalDao().updatePhotoSync(
            animalId = animalId,
            driveUrl = null,
            photoStatus = PhotoSyncStatus.FAILED,
            updatedAt = System.currentTimeMillis()
        )
    }

    override suspend fun readPhotoBase64(localPhotoPath: String): String? =
        PhotoStorageHelper.encodeCompressedBase64(localPhotoPath)

    override suspend fun getEndpointConfig(): Pair<String, String> =
        prefs.getAppsScriptUrlOnce() to prefs.getSyncSecretOnce()

    override suspend fun recordSuccessfulSync(epochMillis: Long) {
        prefs.setLastSyncEpochMillis(epochMillis)
    }
}
