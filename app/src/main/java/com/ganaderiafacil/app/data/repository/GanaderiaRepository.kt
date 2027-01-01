package com.ganaderiafacil.app.data.repository

import androidx.room.withTransaction
import com.ganaderiafacil.app.data.local.GanaderiaDatabase
import com.ganaderiafacil.app.data.local.entity.AnimalEntity
import com.ganaderiafacil.app.data.local.entity.CorralEntity
import com.ganaderiafacil.app.data.local.entity.OperationAnimalEntity
import com.ganaderiafacil.app.data.local.entity.OperationEntity
import com.ganaderiafacil.app.data.local.entity.RentalEntity
import com.ganaderiafacil.app.data.local.entity.SyncQueueEntity
import com.ganaderiafacil.app.data.local.prefs.AppPreferences
import com.ganaderiafacil.app.data.remote.PhotoQueuePayload
import com.ganaderiafacil.app.data.remote.SheetRowUpsert
import com.ganaderiafacil.app.data.sync.SheetRowMapper
import com.ganaderiafacil.app.data.sync.SyncEngine
import com.ganaderiafacil.app.data.sync.SyncRunResult
import com.ganaderiafacil.app.data.sync.SyncScheduler
import com.ganaderiafacil.app.domain.calc.LivestockCalculator
import com.ganaderiafacil.app.domain.id.IdGenerator
import com.ganaderiafacil.app.domain.model.AnimalSex
import com.ganaderiafacil.app.domain.model.AnimalStatus
import com.ganaderiafacil.app.domain.model.DailySummary
import com.ganaderiafacil.app.domain.model.LastEditableRecord
import com.ganaderiafacil.app.domain.model.OperationType
import com.ganaderiafacil.app.domain.model.PhotoSyncStatus
import com.ganaderiafacil.app.domain.model.PricingMode
import com.ganaderiafacil.app.domain.model.PurchaseDestination
import com.ganaderiafacil.app.domain.model.RecordKind
import com.ganaderiafacil.app.domain.model.SyncOverview
import com.ganaderiafacil.app.domain.model.SyncQueueEntityType
import com.ganaderiafacil.app.domain.model.SyncStatus
import com.google.gson.Gson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate

data class PurchaseAnimalInput(
    val existingAnimalId: String? = null,
    val sex: AnimalSex = AnimalSex.MACHO,
    val pricingMode: PricingMode = PricingMode.BY_WEIGHT,
    val weightKg: Double? = null,
    val pricePerKg: Double? = null,
    val lumpSumAmount: Double? = null,
    val earTag: String = "",
    val identifyingMark: String = "",
    val localPhotoPath: String? = null
)

data class SaleAnimalInput(
    val animalId: String,
    val usedSameDayWeight: Boolean,
    val pricingMode: PricingMode,
    val weightKg: Double?,
    val pricePerKg: Double?,
    val lumpSumAmount: Double?
)

data class PurchaseOperationDetails(
    val operation: OperationEntity,
    val items: List<OperationAnimalEntity>,
    val animals: List<AnimalEntity>
)

data class SaleOperationDetails(
    val operation: OperationEntity,
    val items: List<OperationAnimalEntity>,
    val animals: List<AnimalEntity>
)

data class RentalWithAnimal(
    val rental: RentalEntity,
    val animal: AnimalEntity?
)

class GanaderiaRepository(
    private val db: GanaderiaDatabase,
    private val prefs: AppPreferences,
    private val syncEngine: SyncEngine,
    private val syncScheduler: SyncScheduler,
    private val gson: Gson = Gson()
) {
    // --- OBSERVABLE STREAMS ---

    val handsBusyMode: Flow<Boolean> = prefs.handsBusyMode
    val lastEditableRecord: Flow<LastEditableRecord?> = prefs.lastEditableRecord
    val corrals: Flow<List<CorralEntity>> = db.corralDao().observeAll()
    val allAnimals: Flow<List<AnimalEntity>> = db.animalDao().observeAll()
    val activeAnimals: Flow<List<AnimalEntity>> = db.animalDao().observeActive()
    val soldAnimals: Flow<List<AnimalEntity>> = db.animalDao().observeSold()
    val sellerNames: Flow<List<String>> = db.operationDao().observeCounterpartyNames(OperationType.PURCHASE)
    val buyerNames: Flow<List<String>> = db.operationDao().observeCounterpartyNames(OperationType.SALE)
    val rentalPlaceNames: Flow<List<String>> = db.rentalDao().observePlaceNames()

    val rentalsWithAnimal: Flow<List<RentalWithAnimal>> = combine(
        db.rentalDao().observeAll(),
        db.animalDao().observeAll()
    ) { rentals, animals ->
        val byId = animals.associateBy { it.id }
        rentals.map { RentalWithAnimal(it, byId[it.animalId]) }
    }

    val syncOverview: Flow<SyncOverview> = combine(
        db.syncQueueDao().observePendingTextCount(),
        db.syncQueueDao().observePendingPhotoCount(),
        db.syncQueueDao().observeFailedCount(),
        prefs.lastSyncEpochMillis,
        db.syncQueueDao().observeLatestError(),
        prefs.appsScriptUrl
    ) { values ->
        SyncOverview(
            pendingTextCount = values[0] as Int,
            pendingPhotoCount = values[1] as Int,
            failedCount = values[2] as Int,
            lastSyncEpochMillis = values[3] as Long?,
            lastError = values[4] as String?,
            appsScriptUrl = values[5] as String
        )
    }

    fun observeDailySummary(dateIso: String = LocalDate.now().toString()): Flow<DailySummary> =
        combine(
            db.operationDao().observeByDate(dateIso),
            db.rentalDao().observeByDate(dateIso)
        ) { ops, rentals ->
            val purchases = ops.filter { it.type == OperationType.PURCHASE }
            val sales = ops.filter { it.type == OperationType.SALE }
            val eventSalesCount = rentals.count { it.soldInEvent }
            LivestockCalculator.buildDailySummary(
                dateIso = dateIso,
                todaysPurchasedAnimalCount = purchases.sumOf { it.animalCount },
                todaysPurchaseRemainingAmounts = purchases.map { it.remainingAmount },
                todaysSoldAnimalCount = sales.sumOf { it.animalCount } + eventSalesCount,
                todaysSaleRemainingAmounts = sales.map { it.remainingAmount },
                todaysRentedCount = rentals.size
            )
        }

    // --- PREFERENCES & CONFIG ---

    suspend fun setHandsBusyMode(enabled: Boolean) = prefs.setHandsBusyMode(enabled)

    suspend fun saveSyncConfig(url: String, secret: String) {
        prefs.setSyncEndpoint(url, secret)
        if (url.isNotBlank()) {
            syncScheduler.scheduleImmediateSync()
        }
    }

    suspend fun getSyncSecretOnce(): String = prefs.getSyncSecretOnce()

    suspend fun triggerManualSync(): SyncRunResult = syncEngine.runSync()

    // --- CORRAL MANAGEMENT ---

    suspend fun createCorral(name: String): CorralEntity {
        val clean = name.trim()
        val existing = db.corralDao().findByName(clean)
        if (existing != null) return existing

        val all = db.corralDao().getAll()
        val entity = CorralEntity(
            id = IdGenerator.newCorralId(),
            name = clean,
            sortOrder = (all.maxOfOrNull { it.sortOrder } ?: 0) + 1,
            createdAt = System.currentTimeMillis()
        )
        db.corralDao().upsert(entity)
        return entity
    }

    suspend fun renameCorral(corralId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        db.withTransaction {
            db.corralDao().rename(corralId, clean)
            val animalsInCorral = db.animalDao().getInCorral(corralId)
            for (animal in animalsInCorral) {
                enqueueAnimalSummarySync(animal, clean)
            }
        }
        syncScheduler.scheduleImmediateSync()
    }

    /**
     * Deletes a corral block and safely moves any animals currently in it to "En tránsito / Sin corral"
     * so no animal data is ever lost.
     */
    suspend fun deleteCorral(corralId: String) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val displacedAnimals = db.animalDao().getInCorral(corralId)
            db.animalDao().moveCorralAnimalsToTransit(corralId, now)
            db.corralDao().deleteById(corralId)
            for (animal in displacedAnimals) {
                val updated = animal.copy(
                    corralId = null,
                    status = AnimalStatus.IN_TRANSIT,
                    syncStatus = SyncStatus.PENDING,
                    updatedAt = now
                )
                enqueueAnimalSummarySync(updated, null)
            }
        }
        syncScheduler.scheduleImmediateSync()
    }

    suspend fun moveAnimalToCorral(animalId: String, targetCorralId: String?) {
        val now = System.currentTimeMillis()
        val targetStatus = if (targetCorralId != null) AnimalStatus.IN_CORRAL else AnimalStatus.IN_TRANSIT
        db.withTransaction {
            val current = db.animalDao().getById(animalId) ?: return@withTransaction
            db.animalDao().moveAnimal(animalId, targetCorralId, targetStatus, SyncStatus.PENDING, now)
            val corralName = targetCorralId?.let { db.corralDao().getById(it)?.name }
            val updated = current.copy(
                corralId = targetCorralId,
                status = targetStatus,
                syncStatus = SyncStatus.PENDING,
                updatedAt = now
            )
            enqueueAnimalSummarySync(updated, corralName)
        }
        syncScheduler.scheduleImmediateSync()
    }

    // --- BALANCES ---

    suspend fun getPriorSellerBalance(sellerName: String, excludeOperationId: String? = null): Double {
        if (sellerName.isBlank()) return 0.0
        val remaining = db.operationDao().getPriorRemainingAmounts(
            type = OperationType.PURCHASE,
            name = sellerName,
            excludeOperationId = excludeOperationId
        )
        return LivestockCalculator.calculateCumulativeBalance(remaining)
    }

    suspend fun getPriorBuyerBalance(buyerName: String, excludeOperationId: String? = null): Double {
        if (buyerName.isBlank()) return 0.0
        val remaining = db.operationDao().getPriorRemainingAmounts(
            type = OperationType.SALE,
            name = buyerName,
            excludeOperationId = excludeOperationId
        )
        return LivestockCalculator.calculateCumulativeBalance(remaining)
    }

    // --- PURCHASE (COMPRA) ---

    suspend fun loadPurchaseDetails(operationId: String): PurchaseOperationDetails? {
        val op = db.operationDao().getById(operationId) ?: return null
        if (op.type != OperationType.PURCHASE) return null
        val items = db.operationDao().getItemsForOperation(operationId)
        val animals = db.animalDao().getByIds(items.map { it.animalId })
        val animalMap = animals.associateBy { it.id }
        val orderedAnimals = items.mapNotNull { animalMap[it.animalId] }
        return PurchaseOperationDetails(op, items, orderedAnimals)
    }

    /**
     * Saves a new purchase OR edits an existing one (preserving the exact OP-xxx and ANM-xxx IDs
     * for duplicate-free upsert in Google Sheets).
     */
    suspend fun savePurchase(
        editingOperationId: String? = null,
        dateIso: String = LocalDate.now().toString(),
        sellerName: String,
        destination: PurchaseDestination,
        corralId: String?,
        animalsInput: List<PurchaseAnimalInput>,
        paidAmount: Double
    ): String {
        require(animalsInput.isNotEmpty()) { "Agrega al menos un animal" }
        val now = System.currentTimeMillis()
        val operationId = editingOperationId ?: IdGenerator.newOperationId(LocalDate.parse(dateIso))
        val effectiveCorralId = if (destination == PurchaseDestination.CORRAL) corralId else null
        val animalStatus = if (destination == PurchaseDestination.CORRAL) {
            AnimalStatus.IN_CORRAL
        } else {
            AnimalStatus.IN_TRANSIT
        }

        val lineTotals = animalsInput.map { input ->
            LivestockCalculator.calculateAnimalTotal(
                pricingMode = input.pricingMode,
                weightKg = input.weightKg,
                pricePerKg = input.pricePerKg,
                lumpSumAmount = input.lumpSumAmount
            )
        }
        val totalAmount = LivestockCalculator.calculateLotTotal(lineTotals)
        val cleanPaid = LivestockCalculator.roundMoney(paidAmount.coerceAtLeast(0.0))
        val remaining = LivestockCalculator.calculateRemainingBalance(totalAmount, cleanPaid)

        db.withTransaction {
            val corralName = effectiveCorralId?.let { db.corralDao().getById(it)?.name }
            val existingOp = editingOperationId?.let { db.operationDao().getById(it) }
            val priorAnimalIds = if (editingOperationId != null) {
                db.operationDao().getItemsForOperation(editingOperationId).map { it.animalId }.toSet()
            } else {
                emptySet()
            }

            val opEntity = OperationEntity(
                id = operationId,
                type = OperationType.PURCHASE,
                date = dateIso,
                counterpartyName = sellerName.trim(),
                destination = destination,
                corralId = effectiveCorralId,
                animalCount = animalsInput.size,
                totalAmount = totalAmount,
                paidAmount = cleanPaid,
                remainingAmount = remaining,
                syncStatus = SyncStatus.PENDING,
                createdAt = existingOp?.createdAt ?: now,
                updatedAt = now
            )

            val savedAnimals = mutableListOf<AnimalEntity>()
            val savedLines = mutableListOf<OperationAnimalEntity>()
            val newAnimalIds = mutableSetOf<String>()

            animalsInput.forEachIndexed { idx, input ->
                val animalId = input.existingAnimalId ?: IdGenerator.newAnimalId(LocalDate.parse(dateIso))
                newAnimalIds.add(animalId)
                val existingAnimal = input.existingAnimalId?.let { db.animalDao().getById(it) }
                val lineTotal = lineTotals[idx]

                val photoChanged = input.localPhotoPath != existingAnimal?.localPhotoPath
                val photoSyncStatus = when {
                    input.localPhotoPath.isNullOrBlank() -> PhotoSyncStatus.NONE
                    photoChanged -> PhotoSyncStatus.PENDING
                    else -> existingAnimal?.photoSyncStatus ?: PhotoSyncStatus.PENDING
                }

                // Preserve SOLD status if user edits a purchase of an animal already sold
                val resolvedStatus = when (existingAnimal?.status) {
                    AnimalStatus.SOLD, AnimalStatus.SOLD_IN_EVENT -> existingAnimal.status
                    else -> animalStatus
                }

                val animalEntity = AnimalEntity(
                    id = animalId,
                    sex = input.sex,
                    earTag = input.earTag.trim(),
                    identifyingMark = input.identifyingMark.trim(),
                    localPhotoPath = input.localPhotoPath,
                    drivePhotoUrl = if (photoChanged) null else existingAnimal?.drivePhotoUrl,
                    photoSyncStatus = photoSyncStatus,
                    status = resolvedStatus,
                    corralId = if (resolvedStatus == AnimalStatus.IN_CORRAL) effectiveCorralId else existingAnimal?.corralId,
                    purchaseOperationId = operationId,
                    purchaseDate = dateIso,
                    purchaseSeller = sellerName.trim(),
                    purchasePricingMode = input.pricingMode,
                    purchaseWeightKg = if (input.pricingMode == PricingMode.BY_WEIGHT) input.weightKg else null,
                    purchasePricePerKg = if (input.pricingMode == PricingMode.BY_WEIGHT) input.pricePerKg else null,
                    purchaseCost = lineTotal,
                    saleOperationId = existingAnimal?.saleOperationId,
                    saleDate = existingAnimal?.saleDate,
                    saleBuyer = existingAnimal?.saleBuyer,
                    salePricingMode = existingAnimal?.salePricingMode,
                    saleWeightKg = existingAnimal?.saleWeightKg,
                    salePricePerKg = existingAnimal?.salePricePerKg,
                    saleTotal = existingAnimal?.saleTotal,
                    eventRentalId = existingAnimal?.eventRentalId,
                    syncStatus = SyncStatus.PENDING,
                    createdAt = existingAnimal?.createdAt ?: (now + idx),
                    updatedAt = now
                )
                savedAnimals.add(animalEntity)

                savedLines.add(
                    OperationAnimalEntity(
                        id = IdGenerator.operationLineId(operationId, animalId),
                        operationId = operationId,
                        animalId = animalId,
                        pricingMode = input.pricingMode,
                        weightKg = if (input.pricingMode == PricingMode.BY_WEIGHT) input.weightKg else null,
                        pricePerKg = if (input.pricingMode == PricingMode.BY_WEIGHT) input.pricePerKg else null,
                        lineTotal = lineTotal,
                        usedSameDayWeight = false
                    )
                )
            }

            // If editing and an unsold animal was removed from this lot, delete it cleanly
            if (editingOperationId != null) {
                val removedIds = priorAnimalIds - newAnimalIds
                for (removedId in removedIds) {
                    val removedAnimal = db.animalDao().getById(removedId)
                    if (removedAnimal != null && removedAnimal.saleOperationId == null) {
                        db.animalDao().deleteById(removedId)
                    }
                }
                db.operationDao().deleteItemsForOperation(operationId)
            }

            db.operationDao().upsertOperation(opEntity)
            db.animalDao().upsertAll(savedAnimals)
            db.operationDao().upsertItems(savedLines)

            // Enqueue Priority 1 TEXT rows (Compras + Resumen_Ganado)
            val purchaseRows = savedLines.zip(savedAnimals).map { (line, animal) ->
                SheetRowMapper.mapPurchaseRow(opEntity, line, animal, corralName)
            }
            enqueueTextRows(
                entityType = SyncQueueEntityType.PURCHASE_OPERATION,
                entityId = operationId,
                rows = purchaseRows,
                now = now
            )

            for (animal in savedAnimals) {
                enqueueAnimalSummarySync(animal, corralName, now)
                if (!animal.localPhotoPath.isNullOrBlank() && animal.photoSyncStatus == PhotoSyncStatus.PENDING) {
                    enqueuePhotoSync(animal.id, animal.localPhotoPath, now)
                }
            }
        }

        prefs.setLastEditableRecord(RecordKind.PURCHASE, operationId)
        syncScheduler.scheduleImmediateSync()
        return operationId
    }

    // --- SALE (VENTA) ---

    suspend fun loadSaleDetails(operationId: String): SaleOperationDetails? {
        val op = db.operationDao().getById(operationId) ?: return null
        if (op.type != OperationType.SALE) return null
        val items = db.operationDao().getItemsForOperation(operationId)
        val animals = db.animalDao().getByIds(items.map { it.animalId })
        val animalMap = animals.associateBy { it.id }
        val orderedAnimals = items.mapNotNull { animalMap[it.animalId] }
        return SaleOperationDetails(op, items, orderedAnimals)
    }

    suspend fun saveSale(
        editingOperationId: String? = null,
        dateIso: String = LocalDate.now().toString(),
        buyerName: String,
        animalsInput: List<SaleAnimalInput>,
        paidAmount: Double
    ): String {
        require(animalsInput.isNotEmpty()) { "Elige al menos un animal para vender" }
        val now = System.currentTimeMillis()
        val operationId = editingOperationId ?: IdGenerator.newOperationId(LocalDate.parse(dateIso))

        val lineTotals = animalsInput.map { input ->
            LivestockCalculator.calculateAnimalTotal(
                pricingMode = input.pricingMode,
                weightKg = input.weightKg,
                pricePerKg = input.pricePerKg,
                lumpSumAmount = input.lumpSumAmount
            )
        }
        val totalAmount = LivestockCalculator.calculateLotTotal(lineTotals)
        val cleanPaid = LivestockCalculator.roundMoney(paidAmount.coerceAtLeast(0.0))
        val remaining = LivestockCalculator.calculateRemainingBalance(totalAmount, cleanPaid)

        db.withTransaction {
            val existingOp = editingOperationId?.let { db.operationDao().getById(it) }
            val priorAnimalIds = if (editingOperationId != null) {
                db.operationDao().getItemsForOperation(editingOperationId).map { it.animalId }.toSet()
            } else {
                emptySet()
            }
            val newAnimalIds = animalsInput.map { it.animalId }.toSet()

            // Restore any animal removed from this sale during "Corregir último registro"
            if (editingOperationId != null) {
                val restoredIds = priorAnimalIds - newAnimalIds
                for (restoredId in restoredIds) {
                    val existing = db.animalDao().getById(restoredId) ?: continue
                    val restoredStatus = if (existing.corralId != null) {
                        AnimalStatus.IN_CORRAL
                    } else {
                        AnimalStatus.IN_TRANSIT
                    }
                    val restored = existing.copy(
                        status = restoredStatus,
                        saleOperationId = null,
                        saleDate = null,
                        saleBuyer = null,
                        salePricingMode = null,
                        saleWeightKg = null,
                        salePricePerKg = null,
                        saleTotal = null,
                        syncStatus = SyncStatus.PENDING,
                        updatedAt = now
                    )
                    db.animalDao().upsert(restored)
                    val corralName = restored.corralId?.let { db.corralDao().getById(it)?.name }
                    enqueueAnimalSummarySync(restored, corralName, now)
                }
                db.operationDao().deleteItemsForOperation(operationId)
            }

            val opEntity = OperationEntity(
                id = operationId,
                type = OperationType.SALE,
                date = dateIso,
                counterpartyName = buyerName.trim(),
                destination = null,
                corralId = null,
                animalCount = animalsInput.size,
                totalAmount = totalAmount,
                paidAmount = cleanPaid,
                remainingAmount = remaining,
                syncStatus = SyncStatus.PENDING,
                createdAt = existingOp?.createdAt ?: now,
                updatedAt = now
            )

            val savedLines = mutableListOf<OperationAnimalEntity>()
            val updatedAnimals = mutableListOf<AnimalEntity>()

            animalsInput.forEachIndexed { idx, input ->
                val animal = db.animalDao().getById(input.animalId)
                    ?: error("Animal no encontrado: ${input.animalId}")
                val lineTotal = lineTotals[idx]

                val updatedAnimal = animal.copy(
                    status = AnimalStatus.SOLD,
                    saleOperationId = operationId,
                    saleDate = dateIso,
                    saleBuyer = buyerName.trim(),
                    salePricingMode = input.pricingMode,
                    saleWeightKg = if (input.pricingMode == PricingMode.BY_WEIGHT) input.weightKg else null,
                    salePricePerKg = if (input.pricingMode == PricingMode.BY_WEIGHT) input.pricePerKg else null,
                    saleTotal = lineTotal,
                    syncStatus = SyncStatus.PENDING,
                    updatedAt = now
                )
                updatedAnimals.add(updatedAnimal)

                savedLines.add(
                    OperationAnimalEntity(
                        id = IdGenerator.operationLineId(operationId, animal.id),
                        operationId = operationId,
                        animalId = animal.id,
                        pricingMode = input.pricingMode,
                        weightKg = if (input.pricingMode == PricingMode.BY_WEIGHT) input.weightKg else null,
                        pricePerKg = if (input.pricingMode == PricingMode.BY_WEIGHT) input.pricePerKg else null,
                        lineTotal = lineTotal,
                        usedSameDayWeight = input.usedSameDayWeight
                    )
                )
            }

            db.operationDao().upsertOperation(opEntity)
            db.animalDao().upsertAll(updatedAnimals)
            db.operationDao().upsertItems(savedLines)

            val saleRows = savedLines.zip(updatedAnimals).map { (line, animal) ->
                SheetRowMapper.mapSaleRow(opEntity, line, animal)
            }
            enqueueTextRows(
                entityType = SyncQueueEntityType.SALE_OPERATION,
                entityId = operationId,
                rows = saleRows,
                now = now
            )
            for (animal in updatedAnimals) {
                val corralName = animal.corralId?.let { db.corralDao().getById(it)?.name }
                enqueueAnimalSummarySync(animal, corralName, now)
            }
        }

        prefs.setLastEditableRecord(RecordKind.SALE, operationId)
        syncScheduler.scheduleImmediateSync()
        return operationId
    }

    // --- RENTAL (RENTA) ---

    suspend fun loadRental(rentalId: String): RentalWithAnimal? {
        val rental = db.rentalDao().getById(rentalId) ?: return null
        val animal = db.animalDao().getById(rental.animalId)
        return RentalWithAnimal(rental, animal)
    }

    /**
     * Registers or updates a rental (with optional quick-add animal and optional "Se vendió / se quebró en el evento").
     */
    suspend fun saveRental(
        editingRentalId: String? = null,
        dateIso: String = LocalDate.now().toString(),
        selectedAnimalId: String?,
        quickAddSex: AnimalSex = AnimalSex.MACHO,
        quickAddEarTag: String = "",
        quickAddMark: String = "",
        quickAddPhotoPath: String? = null,
        placeName: String,
        rentalPrice: Double,
        soldInEvent: Boolean,
        eventSalePrice: Double?
    ): String {
        val now = System.currentTimeMillis()
        val rentalId = editingRentalId ?: IdGenerator.newRentalId(LocalDate.parse(dateIso))
        val cleanRentalPrice = LivestockCalculator.roundMoney(rentalPrice.coerceAtLeast(0.0))
        val cleanEventSalePrice = if (soldInEvent) {
            LivestockCalculator.roundMoney((eventSalePrice ?: 0.0).coerceAtLeast(0.0))
        } else {
            null
        }

        db.withTransaction {
            val existingRental = editingRentalId?.let { db.rentalDao().getById(it) }

            // Resolve existing or quick-add animal
            var animal = selectedAnimalId?.let { db.animalDao().getById(it) }
            if (animal == null) {
                val newAnimalId = IdGenerator.newAnimalId(LocalDate.parse(dateIso))
                val hasPhoto = !quickAddPhotoPath.isNullOrBlank()
                animal = AnimalEntity(
                    id = newAnimalId,
                    sex = quickAddSex,
                    earTag = quickAddEarTag.trim(),
                    identifyingMark = quickAddMark.trim(),
                    localPhotoPath = quickAddPhotoPath,
                    photoSyncStatus = if (hasPhoto) PhotoSyncStatus.PENDING else PhotoSyncStatus.NONE,
                    status = AnimalStatus.IN_TRANSIT,
                    corralId = null,
                    purchaseDate = dateIso,
                    purchaseSeller = "Alta rápida (Renta)",
                    purchasePricingMode = PricingMode.LUMP_SUM,
                    purchaseCost = 0.0,
                    syncStatus = SyncStatus.PENDING,
                    createdAt = now,
                    updatedAt = now
                )
                db.animalDao().upsert(animal)
                if (!quickAddPhotoPath.isNullOrBlank()) {
                    enqueuePhotoSync(animal.id, quickAddPhotoPath, now)
                }
            }

            // If editing a rental that previously marked another animal or this animal as SOLD_IN_EVENT
            if (existingRental != null && existingRental.soldInEvent &&
                (!soldInEvent || existingRental.animalId != animal.id)
            ) {
                val prevAnimal = db.animalDao().getById(existingRental.animalId)
                if (prevAnimal != null && prevAnimal.eventRentalId == rentalId) {
                    val restoredStatus = if (prevAnimal.corralId != null) AnimalStatus.IN_CORRAL else AnimalStatus.IN_TRANSIT
                    val restored = prevAnimal.copy(
                        status = restoredStatus,
                        saleDate = null,
                        saleBuyer = null,
                        salePricingMode = null,
                        saleTotal = null,
                        eventRentalId = null,
                        syncStatus = SyncStatus.PENDING,
                        updatedAt = now
                    )
                    db.animalDao().upsert(restored)
                    val corralName = restored.corralId?.let { db.corralDao().getById(it)?.name }
                    enqueueAnimalSummarySync(restored, corralName, now)
                    if (animal.id == restored.id) animal = restored
                }
            }

            val updatedAnimal = if (soldInEvent) {
                animal.copy(
                    status = AnimalStatus.SOLD_IN_EVENT,
                    saleDate = dateIso,
                    saleBuyer = "Evento: ${placeName.trim()}",
                    salePricingMode = PricingMode.LUMP_SUM,
                    saleWeightKg = null,
                    salePricePerKg = null,
                    saleTotal = cleanEventSalePrice,
                    eventRentalId = rentalId,
                    syncStatus = SyncStatus.PENDING,
                    updatedAt = now
                )
            } else {
                animal
            }
            db.animalDao().upsert(updatedAnimal)

            val rentalEntity = RentalEntity(
                id = rentalId,
                date = dateIso,
                animalId = updatedAnimal.id,
                placeName = placeName.trim(),
                rentalPrice = cleanRentalPrice,
                soldInEvent = soldInEvent,
                eventSalePrice = cleanEventSalePrice,
                syncStatus = SyncStatus.PENDING,
                createdAt = existingRental?.createdAt ?: now,
                updatedAt = now
            )
            db.rentalDao().upsert(rentalEntity)

            // Enqueue Priority 1 TEXT sync: Rentas (+ Ventas if sold in event) + Resumen_Ganado
            val rows = mutableListOf(SheetRowMapper.mapRentalRow(rentalEntity, updatedAnimal))
            if (soldInEvent) {
                rows.add(SheetRowMapper.mapEventSaleRow(rentalEntity, updatedAnimal))
            }
            enqueueTextRows(
                entityType = SyncQueueEntityType.RENTAL,
                entityId = rentalId,
                rows = rows,
                now = now
            )

            val corralName = updatedAnimal.corralId?.let { db.corralDao().getById(it)?.name }
            enqueueAnimalSummarySync(updatedAnimal, corralName, now)
        }

        prefs.setLastEditableRecord(RecordKind.RENTAL, rentalId)
        syncScheduler.scheduleImmediateSync()
        return rentalId
    }

    // --- SYNC QUEUE HELPERS ---

    private suspend fun enqueueTextRows(
        entityType: SyncQueueEntityType,
        entityId: String,
        rows: List<SheetRowUpsert>,
        now: Long = System.currentTimeMillis()
    ) {
        val queueItem = SyncQueueEntity(
            queueKey = SyncQueueEntity.keyFor(entityType, entityId),
            entityType = entityType,
            entityId = entityId,
            priority = SyncQueueEntity.PRIORITY_TEXT,
            payloadJson = gson.toJson(rows),
            status = SyncStatus.PENDING,
            retryCount = 0,
            lastError = null,
            createdAt = now,
            updatedAt = now
        )
        db.syncQueueDao().enqueue(queueItem)
    }

    private suspend fun enqueueAnimalSummarySync(
        animal: AnimalEntity,
        corralName: String?,
        now: Long = System.currentTimeMillis()
    ) {
        val row = SheetRowMapper.mapAnimalSummaryRow(animal, corralName)
        enqueueTextRows(
            entityType = SyncQueueEntityType.ANIMAL_SUMMARY,
            entityId = animal.id,
            rows = listOf(row),
            now = now
        )
    }

    private suspend fun enqueuePhotoSync(
        animalId: String,
        localPhotoPath: String,
        now: Long = System.currentTimeMillis()
    ) {
        val payload = PhotoQueuePayload(animalId = animalId, localPhotoPath = localPhotoPath)
        val queueItem = SyncQueueEntity(
            queueKey = SyncQueueEntity.keyFor(SyncQueueEntityType.ANIMAL_PHOTO, animalId),
            entityType = SyncQueueEntityType.ANIMAL_PHOTO,
            entityId = animalId,
            priority = SyncQueueEntity.PRIORITY_PHOTO,
            payloadJson = gson.toJson(payload),
            status = SyncStatus.PENDING,
            retryCount = 0,
            lastError = null,
            createdAt = now,
            updatedAt = now
        )
        db.syncQueueDao().enqueue(queueItem)
    }
}
