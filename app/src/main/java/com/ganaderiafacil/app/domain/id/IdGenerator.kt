package com.ganaderiafacil.app.domain.id

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

/**
 * Generates readable, globally unique IDs used across Room and Google Sheets for duplicate-free upserts:
 * - Animals: ANM-YYYYMMDD-XXXXXX
 * - Operations (Compras / Ventas): OP-YYYYMMDD-XXXXXX
 * - Rentals: RNT-YYYYMMDD-XXXXXX
 * - Corrals: COR-XXXXXX
 */
object IdGenerator {
    private val compactDateFormatter = DateTimeFormatter.BASIC_ISO_DATE

    fun newAnimalId(date: LocalDate = LocalDate.now()): String =
        "ANM-${date.format(compactDateFormatter)}-${shortToken()}"

    fun newOperationId(date: LocalDate = LocalDate.now()): String =
        "OP-${date.format(compactDateFormatter)}-${shortToken()}"

    fun newRentalId(date: LocalDate = LocalDate.now()): String =
        "RNT-${date.format(compactDateFormatter)}-${shortToken()}"

    fun newCorralId(): String =
        "COR-${shortToken()}"

    fun operationLineId(operationId: String, animalId: String): String =
        "$operationId#$animalId"

    private fun shortToken(): String =
        UUID.randomUUID().toString().replace("-", "").take(6).uppercase()
}
