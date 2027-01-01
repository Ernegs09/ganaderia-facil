package com.ganaderiafacil.app

import com.ganaderiafacil.app.data.local.entity.AnimalEntity
import com.ganaderiafacil.app.data.local.entity.OperationAnimalEntity
import com.ganaderiafacil.app.data.local.entity.OperationEntity
import com.ganaderiafacil.app.data.local.entity.SyncQueueEntity
import com.ganaderiafacil.app.data.remote.PhotoQueuePayload
import com.ganaderiafacil.app.data.remote.PhotoUploadResponse
import com.ganaderiafacil.app.data.remote.SheetRowUpsert
import com.ganaderiafacil.app.data.remote.SyncTransport
import com.ganaderiafacil.app.data.remote.TextSyncBatchResponse
import com.ganaderiafacil.app.data.sync.SheetRowMapper
import com.ganaderiafacil.app.data.sync.SyncEngine
import com.ganaderiafacil.app.data.sync.SyncQueueStore
import com.ganaderiafacil.app.domain.model.AnimalSex
import com.ganaderiafacil.app.domain.model.AnimalStatus
import com.ganaderiafacil.app.domain.model.OperationType
import com.ganaderiafacil.app.domain.model.PhotoSyncStatus
import com.ganaderiafacil.app.domain.model.PricingMode
import com.ganaderiafacil.app.domain.model.PurchaseDestination
import com.ganaderiafacil.app.domain.model.SyncQueueEntityType
import com.ganaderiafacil.app.domain.model.SyncStatus
import com.google.gson.Gson
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class SyncPriorityAndUpsertTest {

    private val gson = Gson()

    private class FakeSyncStore : SyncQueueStore {
        val queue = linkedMapOf<String, SyncQueueEntity>()
        val syncedEntities = mutableListOf<Pair<SyncQueueEntityType, String>>()
        val syncedPhotos = mutableMapOf<String, String>()
        var lastSyncTime: Long? = null

        fun enqueue(item: SyncQueueEntity) {
            queue[item.queueKey] = item
        }

        override suspend fun getPendingByPriority(priority: Int): List<SyncQueueEntity> =
            queue.values
                .filter { it.priority == priority && (it.status == SyncStatus.PENDING || it.status == SyncStatus.FAILED) }
                .sortedBy { it.createdAt }

        override suspend fun markStatusBatch(queueKeys: List<String>, status: SyncStatus) {
            queueKeys.forEach { k -> queue[k]?.let { queue[k] = it.copy(status = status) } }
        }

        override suspend fun removeAll(queueKeys: List<String>) {
            queueKeys.forEach { queue.remove(it) }
        }

        override suspend fun remove(queueKey: String) {
            queue.remove(queueKey)
        }

        override suspend fun markFailed(queueKey: String, error: String?) {
            queue[queueKey]?.let {
                queue[queueKey] = it.copy(status = SyncStatus.FAILED, retryCount = it.retryCount + 1, lastError = error)
            }
        }

        override suspend fun markEntitySynced(entityType: SyncQueueEntityType, entityId: String) {
            syncedEntities.add(entityType to entityId)
        }

        override suspend fun markPhotoSynced(animalId: String, driveUrl: String) {
            syncedPhotos[animalId] = driveUrl
        }

        override suspend fun markPhotoFailed(animalId: String) = Unit

        override suspend fun readPhotoBase64(localPhotoPath: String): String = "RkFLRV9KUEVH"

        override suspend fun getEndpointConfig(): Pair<String, String> =
            "https://script.google.com/macros/s/test/exec" to "secret123"

        override suspend fun recordSuccessfulSync(epochMillis: Long) {
            lastSyncTime = epochMillis
        }
    }

    @Test
    fun `sync engine always uploads text rows before background photos`() = runTest {
        val store = FakeSyncStore()
        val callLog = mutableListOf<String>()

        // Enqueue photo FIRST (earlier timestamp) and text SECOND to verify priority overrides arrival time
        store.enqueue(
            SyncQueueEntity(
                queueKey = SyncQueueEntity.keyFor(SyncQueueEntityType.ANIMAL_PHOTO, "ANM-1"),
                entityType = SyncQueueEntityType.ANIMAL_PHOTO,
                entityId = "ANM-1",
                priority = SyncQueueEntity.PRIORITY_PHOTO,
                payloadJson = gson.toJson(PhotoQueuePayload("ANM-1", "/tmp/a.jpg")),
                createdAt = 100L,
                updatedAt = 100L
            )
        )
        store.enqueue(
            SyncQueueEntity(
                queueKey = SyncQueueEntity.keyFor(SyncQueueEntityType.PURCHASE_OPERATION, "OP-1"),
                entityType = SyncQueueEntityType.PURCHASE_OPERATION,
                entityId = "OP-1",
                priority = SyncQueueEntity.PRIORITY_TEXT,
                payloadJson = gson.toJson(
                    listOf(
                        SheetRowUpsert("Compras", "ID_Fila", "OP-1#ANM-1", mapOf("ID_Fila" to "OP-1#ANM-1"))
                    )
                ),
                createdAt = 200L,
                updatedAt = 200L
            )
        )

        val transport = object : SyncTransport {
            override suspend fun syncTextRows(
                endpointUrl: String,
                secret: String,
                rows: List<SheetRowUpsert>
            ): Result<TextSyncBatchResponse> {
                callLog.add("TEXT:${rows.size}")
                return Result.success(TextSyncBatchResponse(ok = true, upserted = rows.size))
            }

            override suspend fun uploadPhoto(
                endpointUrl: String,
                secret: String,
                animalId: String,
                fileName: String,
                base64Data: String
            ): Result<PhotoUploadResponse> {
                callLog.add("PHOTO:$animalId")
                return Result.success(PhotoUploadResponse(ok = true, driveUrl = "https://drive.google.com/file/d/123"))
            }
        }

        val engine = SyncEngine(store, transport, gson) { 9999L }
        val result = engine.runSync()

        assertTrue(result.isFullySuccessful)
        assertEquals(listOf("TEXT:1", "PHOTO:ANM-1"), callLog)
        assertEquals("https://drive.google.com/file/d/123", store.syncedPhotos["ANM-1"])
        assertEquals(9999L, store.lastSyncTime)
        assertTrue(store.queue.isEmpty())
    }

    @Test
    fun `when text sync fails photos are deferred and not uploaded`() = runTest {
        val store = FakeSyncStore()
        var photoAttempted = false

        store.enqueue(
            SyncQueueEntity(
                queueKey = SyncQueueEntity.keyFor(SyncQueueEntityType.PURCHASE_OPERATION, "OP-2"),
                entityType = SyncQueueEntityType.PURCHASE_OPERATION,
                entityId = "OP-2",
                priority = SyncQueueEntity.PRIORITY_TEXT,
                payloadJson = gson.toJson(
                    listOf(SheetRowUpsert("Compras", "ID_Fila", "OP-2#ANM-2", mapOf("ID_Fila" to "OP-2#ANM-2")))
                ),
                createdAt = 100L,
                updatedAt = 100L
            )
        )
        store.enqueue(
            SyncQueueEntity(
                queueKey = SyncQueueEntity.keyFor(SyncQueueEntityType.ANIMAL_PHOTO, "ANM-2"),
                entityType = SyncQueueEntityType.ANIMAL_PHOTO,
                entityId = "ANM-2",
                priority = SyncQueueEntity.PRIORITY_PHOTO,
                payloadJson = gson.toJson(PhotoQueuePayload("ANM-2", "/tmp/b.jpg")),
                createdAt = 101L,
                updatedAt = 101L
            )
        )

        val transport = object : SyncTransport {
            override suspend fun syncTextRows(
                endpointUrl: String,
                secret: String,
                rows: List<SheetRowUpsert>
            ): Result<TextSyncBatchResponse> = Result.failure(IOException("Sin señal"))

            override suspend fun uploadPhoto(
                endpointUrl: String,
                secret: String,
                animalId: String,
                fileName: String,
                base64Data: String
            ): Result<PhotoUploadResponse> {
                photoAttempted = true
                return Result.success(PhotoUploadResponse(ok = true, driveUrl = "https://drive.google.com/x"))
            }
        }

        val engine = SyncEngine(store, transport, gson)
        val result = engine.runSync()

        assertTrue(result.textFailed)
        assertFalse(photoAttempted)
        assertEquals(2, store.queue.size)
    }

    @Test
    fun `editing same operation keeps deterministic queue key and upsert ID without duplicates`() {
        val key1 = SyncQueueEntity.keyFor(SyncQueueEntityType.PURCHASE_OPERATION, "OP-20270101-ABC123")
        val key2 = SyncQueueEntity.keyFor(SyncQueueEntityType.PURCHASE_OPERATION, "OP-20270101-ABC123")
        assertEquals(key1, key2)

        val op = OperationEntity(
            id = "OP-20270101-ABC123",
            type = OperationType.PURCHASE,
            date = "2027-01-01",
            counterpartyName = "Don Pedro",
            destination = PurchaseDestination.CORRAL,
            corralId = "COR-1",
            animalCount = 1,
            totalAmount = 22320.0,
            paidAmount = 10000.0,
            remainingAmount = 12320.0,
            createdAt = 1000L,
            updatedAt = 2000L
        )
        val animal = AnimalEntity(
            id = "ANM-20270101-XYZ999",
            sex = AnimalSex.MACHO,
            earTag = "405",
            identifyingMark = "Pinto de la cara",
            photoSyncStatus = PhotoSyncStatus.NONE,
            status = AnimalStatus.IN_CORRAL,
            corralId = "COR-1",
            purchaseOperationId = op.id,
            purchaseDate = op.date,
            purchaseSeller = op.counterpartyName,
            purchasePricingMode = PricingMode.BY_WEIGHT,
            purchaseWeightKg = 400.0,
            purchasePricePerKg = 60.0,
            purchaseCost = 22320.0,
            createdAt = 1000L,
            updatedAt = 2000L
        )
        val line = OperationAnimalEntity(
            id = "${op.id}#${animal.id}",
            operationId = op.id,
            animalId = animal.id,
            pricingMode = PricingMode.BY_WEIGHT,
            weightKg = 400.0,
            pricePerKg = 60.0,
            lineTotal = 22320.0
        )

        val mapped = SheetRowMapper.mapPurchaseRow(op, line, animal, "Corral 1")
        assertEquals("Compras", mapped.sheet)
        assertEquals("ID_Fila", mapped.idColumn)
        assertEquals("OP-20270101-ABC123#ANM-20270101-XYZ999", mapped.recordId)
        assertEquals(12320.0, mapped.data["Falta_Pagar"])
    }
}
