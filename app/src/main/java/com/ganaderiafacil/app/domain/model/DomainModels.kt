package com.ganaderiafacil.app.domain.model

enum class AnimalSex(val label: String) {
    MACHO("Macho"),
    HEMBRA("Hembra"),
    OTRO("Otro")
}

enum class PricingMode(val label: String) {
    BY_WEIGHT("Por kilo"),
    LUMP_SUM("A bulto")
}

enum class PurchaseDestination(val label: String) {
    CORRAL("A corral"),
    DIRECT_SALE("Venta directa / Sin corral")
}

enum class AnimalStatus(val label: String) {
    IN_CORRAL("En corral"),
    IN_TRANSIT("En tránsito"),
    SOLD("Vendido"),
    SOLD_IN_EVENT("Vendido en evento")
}

enum class OperationType(val label: String) {
    PURCHASE("Compra"),
    SALE("Venta")
}

enum class RecordKind {
    PURCHASE,
    SALE,
    RENTAL
}

enum class SyncStatus(val label: String) {
    PENDING("Pendiente"),
    SYNCING("Subiendo"),
    SYNCED("Guardado"),
    FAILED("Error al subir")
}

enum class PhotoSyncStatus(val label: String) {
    NONE("Sin foto"),
    PENDING("Foto pendiente"),
    SYNCED("Foto respaldada"),
    FAILED("Error en foto")
}

enum class SyncQueueEntityType {
    PURCHASE_OPERATION,
    SALE_OPERATION,
    RENTAL,
    ANIMAL_SUMMARY,
    ANIMAL_PHOTO
}

sealed class WeightDifference {
    data class Measured(val deltaKg: Double) : WeightDifference()
    data object LumpSum : WeightDifference()

    fun formatDisplay(): String = when (this) {
        is Measured -> {
            val sign = if (deltaKg > 0) "+" else ""
            String.format(java.util.Locale.US, "%s%.1f kg", sign, deltaKg)
        }
        LumpSum -> "A bulto"
    }
}

data class DailySummary(
    val dateIso: String,
    val purchasedCount: Int = 0,
    val purchasedPendingToPay: Double = 0.0,
    val soldCount: Int = 0,
    val soldPendingToCollect: Double = 0.0,
    val rentedCount: Int = 0
)

data class SyncOverview(
    val pendingTextCount: Int = 0,
    val pendingPhotoCount: Int = 0,
    val failedCount: Int = 0,
    val lastSyncEpochMillis: Long? = null,
    val lastError: String? = null,
    val appsScriptUrl: String = ""
) {
    val hasPendingWork: Boolean
        get() = pendingTextCount > 0 || pendingPhotoCount > 0 || failedCount > 0
}

data class LastEditableRecord(
    val kind: RecordKind,
    val recordId: String
)
