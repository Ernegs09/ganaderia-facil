package com.ganaderiafacil.app.data.local

import androidx.room.TypeConverter
import com.ganaderiafacil.app.domain.model.AnimalSex
import com.ganaderiafacil.app.domain.model.AnimalStatus
import com.ganaderiafacil.app.domain.model.OperationType
import com.ganaderiafacil.app.domain.model.PhotoSyncStatus
import com.ganaderiafacil.app.domain.model.PricingMode
import com.ganaderiafacil.app.domain.model.PurchaseDestination
import com.ganaderiafacil.app.domain.model.SyncQueueEntityType
import com.ganaderiafacil.app.domain.model.SyncStatus

class Converters {
    @TypeConverter fun fromAnimalSex(value: AnimalSex): String = value.name
    @TypeConverter fun toAnimalSex(value: String): AnimalSex = AnimalSex.valueOf(value)

    @TypeConverter fun fromPricingMode(value: PricingMode): String = value.name
    @TypeConverter fun toPricingMode(value: String): PricingMode = PricingMode.valueOf(value)

    @TypeConverter fun fromPurchaseDestination(value: PurchaseDestination): String = value.name
    @TypeConverter fun toPurchaseDestination(value: String): PurchaseDestination = PurchaseDestination.valueOf(value)

    @TypeConverter fun fromAnimalStatus(value: AnimalStatus): String = value.name
    @TypeConverter fun toAnimalStatus(value: String): AnimalStatus = AnimalStatus.valueOf(value)

    @TypeConverter fun fromOperationType(value: OperationType): String = value.name
    @TypeConverter fun toOperationType(value: String): OperationType = OperationType.valueOf(value)

    @TypeConverter fun fromSyncStatus(value: SyncStatus): String = value.name
    @TypeConverter fun toSyncStatus(value: String): SyncStatus = SyncStatus.valueOf(value)

    @TypeConverter fun fromPhotoSyncStatus(value: PhotoSyncStatus): String = value.name
    @TypeConverter fun toPhotoSyncStatus(value: String): PhotoSyncStatus = PhotoSyncStatus.valueOf(value)

    @TypeConverter fun fromSyncQueueEntityType(value: SyncQueueEntityType): String = value.name
    @TypeConverter fun toSyncQueueEntityType(value: String): SyncQueueEntityType = SyncQueueEntityType.valueOf(value)
}
