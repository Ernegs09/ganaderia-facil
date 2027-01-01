package com.ganaderiafacil.app.domain.calc

import com.ganaderiafacil.app.domain.model.AnimalStatus
import com.ganaderiafacil.app.domain.model.DailySummary
import com.ganaderiafacil.app.domain.model.PricingMode
import com.ganaderiafacil.app.domain.model.WeightDifference
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.max

/**
 * Pure domain calculation engine for Ganadería Fácil.
 * Uses BigDecimal with HALF_UP rounding to avoid floating-point drift in money and weight totals.
 */
object LivestockCalculator {

    /** Standard shrinkage factor (7% merma): Total = Peso × Precio × 0.93 */
    val SHRINKAGE_FACTOR: BigDecimal = BigDecimal("0.93")

    fun roundMoney(amount: Double): Double {
        if (!amount.isFinite()) return 0.0
        return BigDecimal.valueOf(amount)
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun roundWeight(weightKg: Double): Double {
        if (!weightKg.isFinite()) return 0.0
        return BigDecimal.valueOf(weightKg)
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()
    }

    /**
     * Formula: Total = Peso (kg) × Precio por kg × 0.93
     */
    fun calculateByWeightTotal(weightKg: Double, pricePerKg: Double): Double {
        if (!weightKg.isFinite() || !pricePerKg.isFinite()) return 0.0
        if (weightKg <= 0.0 || pricePerKg <= 0.0) return 0.0

        return BigDecimal.valueOf(weightKg)
            .multiply(BigDecimal.valueOf(pricePerKg))
            .multiply(SHRINKAGE_FACTOR)
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun calculateAnimalTotal(
        pricingMode: PricingMode,
        weightKg: Double?,
        pricePerKg: Double?,
        lumpSumAmount: Double?
    ): Double {
        return when (pricingMode) {
            PricingMode.BY_WEIGHT -> calculateByWeightTotal(
                weightKg = weightKg ?: 0.0,
                pricePerKg = pricePerKg ?: 0.0
            )
            PricingMode.LUMP_SUM -> {
                val raw = lumpSumAmount ?: 0.0
                if (!raw.isFinite() || raw <= 0.0) 0.0 else roundMoney(raw)
            }
        }
    }

    fun calculateLotTotal(animalTotals: List<Double>): Double {
        val sum = animalTotals.fold(BigDecimal.ZERO) { acc, value ->
            if (!value.isFinite() || value <= 0.0) acc else acc.add(BigDecimal.valueOf(value))
        }
        return sum.setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    /**
     * Calculates remaining debt ("Falta por pagar" or "Falta por cobrar"):
     * max(0.0, Total - Abonado).
     */
    fun calculateRemainingBalance(total: Double, paid: Double): Double {
        val safeTotal = if (!total.isFinite() || total < 0.0) BigDecimal.ZERO else BigDecimal.valueOf(total)
        val safePaid = if (!paid.isFinite() || paid < 0.0) BigDecimal.ZERO else BigDecimal.valueOf(paid)
        val diff = safeTotal.subtract(safePaid)
        return if (diff < BigDecimal.ZERO) {
            0.0
        } else {
            diff.setScale(2, RoundingMode.HALF_UP).toDouble()
        }
    }

    /**
     * Sums prior unpaid balances with a given seller or buyer.
     */
    fun calculateCumulativeBalance(priorRemainingBalances: List<Double>): Double {
        val sum = priorRemainingBalances.fold(BigDecimal.ZERO) { acc, balance ->
            if (!balance.isFinite() || balance <= 0.0) acc else acc.add(BigDecimal.valueOf(balance))
        }
        return sum.setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    /**
     * Days in corral = referenceDate - purchaseDate (clamped to >= 0).
     */
    fun calculateDaysInCorral(purchaseDateIso: String, referenceDateIso: String): Int {
        return try {
            val start = LocalDate.parse(purchaseDateIso)
            val end = LocalDate.parse(referenceDateIso)
            max(0, ChronoUnit.DAYS.between(start, end).toInt())
        } catch (_: Exception) {
            0
        }
    }

    /**
     * Weight difference between sale and purchase.
     * If either side was priced "A bulto" (or weight is absent), returns WeightDifference.LumpSum.
     */
    fun calculateWeightDifference(
        purchasePricingMode: PricingMode,
        purchaseWeightKg: Double?,
        salePricingMode: PricingMode,
        saleWeightKg: Double?
    ): WeightDifference {
        if (purchasePricingMode != PricingMode.BY_WEIGHT || salePricingMode != PricingMode.BY_WEIGHT) {
            return WeightDifference.LumpSum
        }
        if (purchaseWeightKg == null || saleWeightKg == null ||
            !purchaseWeightKg.isFinite() || !saleWeightKg.isFinite()
        ) {
            return WeightDifference.LumpSum
        }
        val delta = BigDecimal.valueOf(saleWeightKg)
            .subtract(BigDecimal.valueOf(purchaseWeightKg))
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()
        return WeightDifference.Measured(delta)
    }

    /**
     * Money difference = Sale amount - Purchase cost.
     * Positive indicates profit; negative indicates loss.
     */
    fun calculateMoneyDifference(purchaseCost: Double, saleTotal: Double): Double {
        val cost = if (purchaseCost.isFinite()) BigDecimal.valueOf(purchaseCost) else BigDecimal.ZERO
        val sale = if (saleTotal.isFinite()) BigDecimal.valueOf(saleTotal) else BigDecimal.ZERO
        return sale.subtract(cost).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    /**
     * "Mismo peso del día" rule:
     * Default ON if the animal was bought today OR comes from Venta directa / Sin corral (IN_TRANSIT).
     */
    fun shouldDefaultSamePurchaseWeight(
        purchaseDateIso: String,
        saleDateIso: String,
        animalStatus: AnimalStatus
    ): Boolean {
        return purchaseDateIso == saleDateIso || animalStatus == AnimalStatus.IN_TRANSIT
    }

    /**
     * Computes daily closing card metrics for a given ISO date.
     */
    fun buildDailySummary(
        dateIso: String,
        todaysPurchasedAnimalCount: Int,
        todaysPurchaseRemainingAmounts: List<Double>,
        todaysSoldAnimalCount: Int,
        todaysSaleRemainingAmounts: List<Double>,
        todaysRentedCount: Int
    ): DailySummary {
        return DailySummary(
            dateIso = dateIso,
            purchasedCount = max(0, todaysPurchasedAnimalCount),
            purchasedPendingToPay = calculateCumulativeBalance(todaysPurchaseRemainingAmounts),
            soldCount = max(0, todaysSoldAnimalCount),
            soldPendingToCollect = calculateCumulativeBalance(todaysSaleRemainingAmounts),
            rentedCount = max(0, todaysRentedCount)
        )
    }
}
