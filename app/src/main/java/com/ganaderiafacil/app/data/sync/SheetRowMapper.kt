package com.ganaderiafacil.app.data.sync

import com.ganaderiafacil.app.data.local.entity.AnimalEntity
import com.ganaderiafacil.app.data.local.entity.OperationAnimalEntity
import com.ganaderiafacil.app.data.local.entity.OperationEntity
import com.ganaderiafacil.app.data.local.entity.RentalEntity
import com.ganaderiafacil.app.data.remote.SheetRowUpsert
import com.ganaderiafacil.app.domain.calc.LivestockCalculator
import com.ganaderiafacil.app.domain.model.AnimalStatus
import com.ganaderiafacil.app.domain.model.PricingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Maps local Room entities into Google Sheets upsert rows for tabs:
 * Compras, Ventas, Rentas, Resumen_Ganado.
 */
object SheetRowMapper {
    const val SHEET_COMPRAS = "Compras"
    const val SHEET_VENTAS = "Ventas"
    const val SHEET_RENTAS = "Rentas"
    const val SHEET_RESUMEN = "Resumen_Ganado"

    private val timestampFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    private fun formatTimestamp(epochMillis: Long): String =
        Instant.ofEpochMilli(epochMillis)
            .atZone(ZoneId.systemDefault())
            .format(timestampFormatter)

    fun mapPurchaseRow(
        operation: OperationEntity,
        line: OperationAnimalEntity,
        animal: AnimalEntity,
        corralName: String?
    ): SheetRowUpsert {
        val data = linkedMapOf<String, Any?>(
            "ID_Fila" to line.id,
            "ID_Operacion" to operation.id,
            "Fecha" to operation.date,
            "Vendedor" to operation.counterpartyName,
            "Destino" to (operation.destination?.label ?: "A corral"),
            "Corral" to (corralName ?: "Sin corral / En tránsito"),
            "ID_Animal" to animal.id,
            "Sexo" to animal.sex.label,
            "Arete" to animal.earTag,
            "Sena" to animal.identifyingMark,
            "Modo_Precio" to line.pricingMode.label,
            "Peso_Kg" to (line.weightKg ?: ""),
            "Precio_Kg" to (line.pricePerKg ?: ""),
            "Total_Animal" to line.lineTotal,
            "Total_Operacion" to operation.totalAmount,
            "Abono_Hoy" to operation.paidAmount,
            "Falta_Pagar" to operation.remainingAmount,
            "Foto_Drive_URL" to (animal.drivePhotoUrl ?: ""),
            "Actualizado" to formatTimestamp(operation.updatedAt)
        )
        return SheetRowUpsert(
            sheet = SHEET_COMPRAS,
            idColumn = "ID_Fila",
            recordId = line.id,
            data = data
        )
    }

    fun mapSaleRow(
        operation: OperationEntity,
        line: OperationAnimalEntity,
        animal: AnimalEntity
    ): SheetRowUpsert {
        val daysInCorral = LivestockCalculator.calculateDaysInCorral(animal.purchaseDate, operation.date)
        val weightDiff = LivestockCalculator.calculateWeightDifference(
            purchasePricingMode = animal.purchasePricingMode,
            purchaseWeightKg = animal.purchaseWeightKg,
            salePricingMode = line.pricingMode,
            saleWeightKg = line.weightKg
        )
        val moneyDiff = LivestockCalculator.calculateMoneyDifference(animal.purchaseCost, line.lineTotal)

        val data = linkedMapOf<String, Any?>(
            "ID_Fila" to line.id,
            "ID_Operacion" to operation.id,
            "Fecha" to operation.date,
            "Comprador" to operation.counterpartyName,
            "Tipo_Venta" to "Normal",
            "ID_Animal" to animal.id,
            "Sexo" to animal.sex.label,
            "Arete" to animal.earTag,
            "Sena" to animal.identifyingMark,
            "Mismo_Peso_Compra" to if (line.usedSameDayWeight) "Sí" else "No",
            "Modo_Precio" to line.pricingMode.label,
            "Peso_Kg" to (line.weightKg ?: ""),
            "Precio_Kg" to (line.pricePerKg ?: ""),
            "Total_Animal" to line.lineTotal,
            "Costo_Compra" to animal.purchaseCost,
            "Dias_En_Corral" to daysInCorral,
            "Diferencia_Kg" to weightDiff.formatDisplay(),
            "Diferencia_Dinero" to moneyDiff,
            "Total_Operacion" to operation.totalAmount,
            "Abono_Recibido" to operation.paidAmount,
            "Falta_Cobrar" to operation.remainingAmount,
            "Actualizado" to formatTimestamp(operation.updatedAt)
        )
        return SheetRowUpsert(
            sheet = SHEET_VENTAS,
            idColumn = "ID_Fila",
            recordId = line.id,
            data = data
        )
    }

    fun mapEventSaleRow(
        rental: RentalEntity,
        animal: AnimalEntity
    ): SheetRowUpsert {
        val salePrice = rental.eventSalePrice ?: 0.0
        val daysInCorral = LivestockCalculator.calculateDaysInCorral(animal.purchaseDate, rental.date)
        val moneyDiff = LivestockCalculator.calculateMoneyDifference(animal.purchaseCost, salePrice)
        val rowId = "${rental.id}#${animal.id}"

        val data = linkedMapOf<String, Any?>(
            "ID_Fila" to rowId,
            "ID_Operacion" to rental.id,
            "Fecha" to rental.date,
            "Comprador" to "Evento: ${rental.placeName}",
            "Tipo_Venta" to "Evento",
            "ID_Animal" to animal.id,
            "Sexo" to animal.sex.label,
            "Arete" to animal.earTag,
            "Sena" to animal.identifyingMark,
            "Mismo_Peso_Compra" to "No",
            "Modo_Precio" to PricingMode.LUMP_SUM.label,
            "Peso_Kg" to "",
            "Precio_Kg" to "",
            "Total_Animal" to salePrice,
            "Costo_Compra" to animal.purchaseCost,
            "Dias_En_Corral" to daysInCorral,
            "Diferencia_Kg" to "A bulto",
            "Diferencia_Dinero" to moneyDiff,
            "Total_Operacion" to salePrice,
            "Abono_Recibido" to salePrice,
            "Falta_Cobrar" to 0.0,
            "Actualizado" to formatTimestamp(rental.updatedAt)
        )
        return SheetRowUpsert(
            sheet = SHEET_VENTAS,
            idColumn = "ID_Fila",
            recordId = rowId,
            data = data
        )
    }

    fun mapRentalRow(
        rental: RentalEntity,
        animal: AnimalEntity
    ): SheetRowUpsert {
        val data = linkedMapOf<String, Any?>(
            "ID_Renta" to rental.id,
            "Fecha" to rental.date,
            "ID_Animal" to animal.id,
            "Arete" to animal.earTag,
            "Sena" to animal.identifyingMark,
            "Lugar_Renta" to rental.placeName,
            "Precio_Renta" to rental.rentalPrice,
            "Vendido_En_Evento" to if (rental.soldInEvent) "Sí" else "No",
            "Precio_Venta_Evento" to (rental.eventSalePrice ?: ""),
            "Actualizado" to formatTimestamp(rental.updatedAt)
        )
        return SheetRowUpsert(
            sheet = SHEET_RENTAS,
            idColumn = "ID_Renta",
            recordId = rental.id,
            data = data
        )
    }

    fun mapAnimalSummaryRow(
        animal: AnimalEntity,
        corralName: String?,
        todayIso: String = LocalDate.now().toString()
    ): SheetRowUpsert {
        val refDate = animal.saleDate ?: todayIso
        val daysInCorral = LivestockCalculator.calculateDaysInCorral(animal.purchaseDate, refDate)
        val isSold = animal.status == AnimalStatus.SOLD || animal.status == AnimalStatus.SOLD_IN_EVENT
        val weightDiffStr = if (isSold && animal.salePricingMode != null) {
            LivestockCalculator.calculateWeightDifference(
                purchasePricingMode = animal.purchasePricingMode,
                purchaseWeightKg = animal.purchaseWeightKg,
                salePricingMode = animal.salePricingMode,
                saleWeightKg = animal.saleWeightKg
            ).formatDisplay()
        } else {
            ""
        }
        val moneyDiff: Any = if (isSold && animal.saleTotal != null) {
            LivestockCalculator.calculateMoneyDifference(animal.purchaseCost, animal.saleTotal)
        } else {
            ""
        }

        val data = linkedMapOf<String, Any?>(
            "ID_Animal" to animal.id,
            "Estado" to animal.status.label,
            "Corral" to (corralName ?: if (animal.status == AnimalStatus.IN_TRANSIT) "En tránsito / Sin corral" else ""),
            "Sexo" to animal.sex.label,
            "Arete" to animal.earTag,
            "Sena" to animal.identifyingMark,
            "Fecha_Compra" to animal.purchaseDate,
            "Vendedor" to animal.purchaseSeller,
            "Modo_Compra" to animal.purchasePricingMode.label,
            "Peso_Compra_Kg" to (animal.purchaseWeightKg ?: ""),
            "Costo_Compra" to animal.purchaseCost,
            "Fecha_Venta" to (animal.saleDate ?: ""),
            "Comprador_Evento" to (animal.saleBuyer ?: ""),
            "Modo_Venta" to (animal.salePricingMode?.label ?: ""),
            "Peso_Venta_Kg" to (animal.saleWeightKg ?: ""),
            "Total_Venta" to (animal.saleTotal ?: ""),
            "Dias_En_Corral" to daysInCorral,
            "Diferencia_Kg" to weightDiffStr,
            "Diferencia_Dinero" to moneyDiff,
            "Foto_Drive_URL" to (animal.drivePhotoUrl ?: ""),
            "Actualizado" to formatTimestamp(animal.updatedAt)
        )
        return SheetRowUpsert(
            sheet = SHEET_RESUMEN,
            idColumn = "ID_Animal",
            recordId = animal.id,
            data = data
        )
    }
}
