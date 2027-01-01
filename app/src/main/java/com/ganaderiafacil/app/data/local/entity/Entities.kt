package com.ganaderiafacil.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.ganaderiafacil.app.domain.model.AnimalSex
import com.ganaderiafacil.app.domain.model.AnimalStatus
import com.ganaderiafacil.app.domain.model.OperationType
import com.ganaderiafacil.app.domain.model.PhotoSyncStatus
import com.ganaderiafacil.app.domain.model.PricingMode
import com.ganaderiafacil.app.domain.model.PurchaseDestination
import com.ganaderiafacil.app.domain.model.SyncQueueEntityType
import com.ganaderiafacil.app.domain.model.SyncStatus

@Entity(
    tableName = "corrals",
    indices = [Index(value = ["name"], unique = true)]
)
data class CorralEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "sort_order")
    val sortOrder: Int = 0,

    @ColumnInfo(name = "created_at")
    val createdAt: Long
)

@Entity(
    tableName = "animals",
    foreignKeys = [
        ForeignKey(
            entity = CorralEntity::class,
            parentColumns = ["id"],
            childColumns = ["corral_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["corral_id"]),
        Index(value = ["status"]),
        Index(value = ["ear_tag"]),
        Index(value = ["purchase_operation_id"]),
        Index(value = ["sale_operation_id"])
    ]
)
data class AnimalEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String, // ANM-YYYYMMDD-XXXXXX

    @ColumnInfo(name = "sex")
    val sex: AnimalSex,

    @ColumnInfo(name = "ear_tag")
    val earTag: String = "",

    @ColumnInfo(name = "identifying_mark")
    val identifyingMark: String = "", // Seña

    @ColumnInfo(name = "local_photo_path")
    val localPhotoPath: String? = null,

    @ColumnInfo(name = "drive_photo_url")
    val drivePhotoUrl: String? = null,

    @ColumnInfo(name = "photo_sync_status")
    val photoSyncStatus: PhotoSyncStatus = PhotoSyncStatus.NONE,

    @ColumnInfo(name = "status")
    val status: AnimalStatus = AnimalStatus.IN_CORRAL,

    @ColumnInfo(name = "corral_id")
    val corralId: String? = null,

    // Purchase snapshot
    @ColumnInfo(name = "purchase_operation_id")
    val purchaseOperationId: String? = null,

    @ColumnInfo(name = "purchase_date")
    val purchaseDate: String, // ISO yyyy-MM-dd

    @ColumnInfo(name = "purchase_seller")
    val purchaseSeller: String = "",

    @ColumnInfo(name = "purchase_pricing_mode")
    val purchasePricingMode: PricingMode = PricingMode.BY_WEIGHT,

    @ColumnInfo(name = "purchase_weight_kg")
    val purchaseWeightKg: Double? = null,

    @ColumnInfo(name = "purchase_price_per_kg")
    val purchasePricePerKg: Double? = null,

    @ColumnInfo(name = "purchase_cost")
    val purchaseCost: Double = 0.0,

    // Sale / Event sale snapshot
    @ColumnInfo(name = "sale_operation_id")
    val saleOperationId: String? = null,

    @ColumnInfo(name = "sale_date")
    val saleDate: String? = null,

    @ColumnInfo(name = "sale_buyer")
    val saleBuyer: String? = null,

    @ColumnInfo(name = "sale_pricing_mode")
    val salePricingMode: PricingMode? = null,

    @ColumnInfo(name = "sale_weight_kg")
    val saleWeightKg: Double? = null,

    @ColumnInfo(name = "sale_price_per_kg")
    val salePricePerKg: Double? = null,

    @ColumnInfo(name = "sale_total")
    val saleTotal: Double? = null,

    @ColumnInfo(name = "event_rental_id")
    val eventRentalId: String? = null,

    @ColumnInfo(name = "sync_status")
    val syncStatus: SyncStatus = SyncStatus.PENDING,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)

@Entity(
    tableName = "operations",
    indices = [
        Index(value = ["type", "date"]),
        Index(value = ["type", "counterparty_name"]),
        Index(value = ["sync_status"])
    ]
)
data class OperationEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String, // OP-YYYYMMDD-XXXXXX

    @ColumnInfo(name = "type")
    val type: OperationType,

    @ColumnInfo(name = "date")
    val date: String, // ISO yyyy-MM-dd

    @ColumnInfo(name = "counterparty_name")
    val counterpartyName: String, // Vendedor (Compra) o Comprador (Venta)

    @ColumnInfo(name = "destination")
    val destination: PurchaseDestination? = null, // Only for PURCHASE

    @ColumnInfo(name = "corral_id")
    val corralId: String? = null,

    @ColumnInfo(name = "animal_count")
    val animalCount: Int,

    @ColumnInfo(name = "total_amount")
    val totalAmount: Double,

    @ColumnInfo(name = "paid_amount")
    val paidAmount: Double,

    @ColumnInfo(name = "remaining_amount")
    val remainingAmount: Double,

    @ColumnInfo(name = "sync_status")
    val syncStatus: SyncStatus = SyncStatus.PENDING,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)

@Entity(
    tableName = "operation_animals",
    foreignKeys = [
        ForeignKey(
            entity = OperationEntity::class,
            parentColumns = ["id"],
            childColumns = ["operation_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = AnimalEntity::class,
            parentColumns = ["id"],
            childColumns = ["animal_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["operation_id"]),
        Index(value = ["animal_id"])
    ]
)
data class OperationAnimalEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String, // OP-xxx#ANM-xxx for deterministic upsert

    @ColumnInfo(name = "operation_id")
    val operationId: String,

    @ColumnInfo(name = "animal_id")
    val animalId: String,

    @ColumnInfo(name = "pricing_mode")
    val pricingMode: PricingMode,

    @ColumnInfo(name = "weight_kg")
    val weightKg: Double? = null,

    @ColumnInfo(name = "price_per_kg")
    val pricePerKg: Double? = null,

    @ColumnInfo(name = "line_total")
    val lineTotal: Double,

    @ColumnInfo(name = "used_same_day_weight")
    val usedSameDayWeight: Boolean = false
)

@Entity(
    tableName = "rentals",
    foreignKeys = [
        ForeignKey(
            entity = AnimalEntity::class,
            parentColumns = ["id"],
            childColumns = ["animal_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["date"]),
        Index(value = ["animal_id"]),
        Index(value = ["place_name"]),
        Index(value = ["sync_status"])
    ]
)
data class RentalEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String, // RNT-YYYYMMDD-XXXXXX

    @ColumnInfo(name = "date")
    val date: String, // ISO yyyy-MM-dd

    @ColumnInfo(name = "animal_id")
    val animalId: String,

    @ColumnInfo(name = "place_name")
    val placeName: String,

    @ColumnInfo(name = "rental_price")
    val rentalPrice: Double,

    @ColumnInfo(name = "sold_in_event")
    val soldInEvent: Boolean = false,

    @ColumnInfo(name = "event_sale_price")
    val eventSalePrice: Double? = null,

    @ColumnInfo(name = "sync_status")
    val syncStatus: SyncStatus = SyncStatus.PENDING,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)

/**
 * Explicit offline-first sync queue with priority separation:
 * - priority = 1: Text records (Compras, Ventas, Rentas, Resumen_Ganado) -> ALWAYS synced first.
 * - priority = 2: Photos -> Uploaded in background to Google Drive after text queue drains.
 *
 * The queue key is deterministic ("entityType:entityId") so repeated edits to the same record
 * replace/refresh the pending job without creating duplicate sync tasks or duplicate sheet rows.
 */
@Entity(
    tableName = "sync_queue",
    indices = [
        Index(value = ["status", "priority", "created_at"]),
        Index(value = ["entity_type", "entity_id"])
    ]
)
data class SyncQueueEntity(
    @PrimaryKey
    @ColumnInfo(name = "queue_key")
    val queueKey: String,

    @ColumnInfo(name = "entity_type")
    val entityType: SyncQueueEntityType,

    @ColumnInfo(name = "entity_id")
    val entityId: String,

    @ColumnInfo(name = "priority")
    val priority: Int, // 1 = TEXT (high priority), 2 = PHOTO (background)

    @ColumnInfo(name = "payload_json")
    val payloadJson: String,

    @ColumnInfo(name = "status")
    val status: SyncStatus = SyncStatus.PENDING,

    @ColumnInfo(name = "retry_count")
    val retryCount: Int = 0,

    @ColumnInfo(name = "last_error")
    val lastError: String? = null,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
) {
    companion object {
        const val PRIORITY_TEXT = 1
        const val PRIORITY_PHOTO = 2

        fun keyFor(entityType: SyncQueueEntityType, entityId: String): String =
            "${entityType.name}:$entityId"
    }
}
