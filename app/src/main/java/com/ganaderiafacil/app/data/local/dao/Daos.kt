package com.ganaderiafacil.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ganaderiafacil.app.data.local.entity.AnimalEntity
import com.ganaderiafacil.app.data.local.entity.CorralEntity
import com.ganaderiafacil.app.data.local.entity.OperationAnimalEntity
import com.ganaderiafacil.app.data.local.entity.OperationEntity
import com.ganaderiafacil.app.data.local.entity.RentalEntity
import com.ganaderiafacil.app.data.local.entity.SyncQueueEntity
import com.ganaderiafacil.app.domain.model.AnimalStatus
import com.ganaderiafacil.app.domain.model.OperationType
import com.ganaderiafacil.app.domain.model.PhotoSyncStatus
import com.ganaderiafacil.app.domain.model.SyncStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface CorralDao {
    @Query("SELECT * FROM corrals ORDER BY sort_order ASC, name ASC")
    fun observeAll(): Flow<List<CorralEntity>>

    @Query("SELECT * FROM corrals ORDER BY sort_order ASC, name ASC")
    suspend fun getAll(): List<CorralEntity>

    @Query("SELECT * FROM corrals WHERE id = :id")
    suspend fun getById(id: String): CorralEntity?

    @Query("SELECT * FROM corrals WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name)) LIMIT 1")
    suspend fun findByName(name: String): CorralEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(corral: CorralEntity)

    @Query("UPDATE corrals SET name = :newName WHERE id = :id")
    suspend fun rename(id: String, newName: String)

    @Query("DELETE FROM corrals WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface AnimalDao {
    @Query("SELECT * FROM animals ORDER BY created_at DESC")
    fun observeAll(): Flow<List<AnimalEntity>>

    @Query("SELECT * FROM animals WHERE status IN ('IN_CORRAL', 'IN_TRANSIT') ORDER BY created_at DESC")
    fun observeActive(): Flow<List<AnimalEntity>>

    @Query("SELECT * FROM animals WHERE status IN ('SOLD', 'SOLD_IN_EVENT') ORDER BY sale_date DESC, updated_at DESC")
    fun observeSold(): Flow<List<AnimalEntity>>

    @Query("SELECT * FROM animals WHERE id = :id")
    suspend fun getById(id: String): AnimalEntity?

    @Query("SELECT * FROM animals WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<String>): List<AnimalEntity>

    @Query("SELECT * FROM animals WHERE purchase_operation_id = :operationId ORDER BY created_at ASC")
    suspend fun getByPurchaseOperationId(operationId: String): List<AnimalEntity>

    @Query("SELECT * FROM animals WHERE corral_id = :corralId AND status = 'IN_CORRAL'")
    suspend fun getInCorral(corralId: String): List<AnimalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(animal: AnimalEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(animals: List<AnimalEntity>)

    @Query(
        "UPDATE animals SET corral_id = :corralId, status = :status, sync_status = :syncStatus, updated_at = :updatedAt WHERE id = :animalId"
    )
    suspend fun moveAnimal(
        animalId: String,
        corralId: String?,
        status: AnimalStatus,
        syncStatus: SyncStatus,
        updatedAt: Long
    )

    @Query(
        "UPDATE animals SET corral_id = NULL, status = 'IN_TRANSIT', sync_status = 'PENDING', updated_at = :updatedAt WHERE corral_id = :corralId AND status = 'IN_CORRAL'"
    )
    suspend fun moveCorralAnimalsToTransit(corralId: String, updatedAt: Long)

    @Query("UPDATE animals SET sync_status = :status, updated_at = :updatedAt WHERE id = :animalId")
    suspend fun updateSyncStatus(animalId: String, status: SyncStatus, updatedAt: Long)

    @Query(
        "UPDATE animals SET drive_photo_url = :driveUrl, photo_sync_status = :photoStatus, updated_at = :updatedAt WHERE id = :animalId"
    )
    suspend fun updatePhotoSync(
        animalId: String,
        driveUrl: String?,
        photoStatus: PhotoSyncStatus,
        updatedAt: Long
    )

    @Query("DELETE FROM animals WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface OperationDao {
    @Query("SELECT * FROM operations ORDER BY created_at DESC")
    fun observeAll(): Flow<List<OperationEntity>>

    @Query("SELECT * FROM operations WHERE date = :dateIso")
    fun observeByDate(dateIso: String): Flow<List<OperationEntity>>

    @Query("SELECT * FROM operations WHERE id = :id")
    suspend fun getById(id: String): OperationEntity?

    @Query("SELECT * FROM operation_animals WHERE operation_id = :operationId")
    suspend fun getItemsForOperation(operationId: String): List<OperationAnimalEntity>

    @Query(
        "SELECT DISTINCT counterparty_name FROM operations WHERE type = :type AND TRIM(counterparty_name) != '' ORDER BY counterparty_name ASC"
    )
    fun observeCounterpartyNames(type: OperationType): Flow<List<String>>

    @Query(
        """
        SELECT remaining_amount FROM operations
        WHERE type = :type
          AND LOWER(TRIM(counterparty_name)) = LOWER(TRIM(:name))
          AND (:excludeOperationId IS NULL OR id != :excludeOperationId)
          AND remaining_amount > 0
        """
    )
    suspend fun getPriorRemainingAmounts(
        type: OperationType,
        name: String,
        excludeOperationId: String? = null
    ): List<Double>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOperation(operation: OperationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(items: List<OperationAnimalEntity>)

    @Query("DELETE FROM operation_animals WHERE operation_id = :operationId")
    suspend fun deleteItemsForOperation(operationId: String)

    @Query("UPDATE operations SET sync_status = :status, updated_at = :updatedAt WHERE id = :operationId")
    suspend fun updateSyncStatus(operationId: String, status: SyncStatus, updatedAt: Long)
}

@Dao
interface RentalDao {
    @Query("SELECT * FROM rentals ORDER BY date DESC, created_at DESC")
    fun observeAll(): Flow<List<RentalEntity>>

    @Query("SELECT * FROM rentals WHERE date = :dateIso")
    fun observeByDate(dateIso: String): Flow<List<RentalEntity>>

    @Query("SELECT * FROM rentals WHERE id = :id")
    suspend fun getById(id: String): RentalEntity?

    @Query("SELECT DISTINCT place_name FROM rentals WHERE TRIM(place_name) != '' ORDER BY place_name ASC")
    fun observePlaceNames(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rental: RentalEntity)

    @Query("UPDATE rentals SET sync_status = :status, updated_at = :updatedAt WHERE id = :rentalId")
    suspend fun updateSyncStatus(rentalId: String, status: SyncStatus, updatedAt: Long)
}

@Dao
interface SyncQueueDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(item: SyncQueueEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueAll(items: List<SyncQueueEntity>)

    @Query(
        """
        SELECT * FROM sync_queue
        WHERE status IN ('PENDING', 'FAILED') AND priority = :priority
        ORDER BY created_at ASC
        """
    )
    suspend fun getPendingByPriority(priority: Int): List<SyncQueueEntity>

    @Query("SELECT * FROM sync_queue WHERE status IN ('PENDING', 'FAILED') ORDER BY priority ASC, created_at ASC")
    suspend fun getAllPendingOrdered(): List<SyncQueueEntity>

    @Query("SELECT COUNT(*) FROM sync_queue WHERE status IN ('PENDING', 'SYNCING', 'FAILED') AND priority = 1")
    fun observePendingTextCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM sync_queue WHERE status IN ('PENDING', 'SYNCING', 'FAILED') AND priority = 2")
    fun observePendingPhotoCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM sync_queue WHERE status = 'FAILED'")
    fun observeFailedCount(): Flow<Int>

    @Query("SELECT last_error FROM sync_queue WHERE status = 'FAILED' AND last_error IS NOT NULL ORDER BY updated_at DESC LIMIT 1")
    fun observeLatestError(): Flow<String?>

    @Query("DELETE FROM sync_queue WHERE queue_key = :queueKey")
    suspend fun remove(queueKey: String)

    @Query("DELETE FROM sync_queue WHERE queue_key IN (:queueKeys)")
    suspend fun removeAll(queueKeys: List<String>)

    @Query(
        "UPDATE sync_queue SET status = :status, retry_count = retry_count + 1, last_error = :error, updated_at = :updatedAt WHERE queue_key = :queueKey"
    )
    suspend fun markFailed(queueKey: String, status: SyncStatus = SyncStatus.FAILED, error: String?, updatedAt: Long)

    @Query("UPDATE sync_queue SET status = :status, updated_at = :updatedAt WHERE queue_key IN (:queueKeys)")
    suspend fun markStatusBatch(queueKeys: List<String>, status: SyncStatus, updatedAt: Long)
}
