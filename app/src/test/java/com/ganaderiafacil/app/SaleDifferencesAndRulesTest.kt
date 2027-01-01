package com.ganaderiafacil.app

import com.ganaderiafacil.app.domain.calc.LivestockCalculator
import com.ganaderiafacil.app.domain.model.AnimalStatus
import com.ganaderiafacil.app.domain.model.PricingMode
import com.ganaderiafacil.app.domain.model.WeightDifference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SaleDifferencesAndRulesTest {

    @Test
    fun `days in corral calculates elapsed calendar days and clamps negative values`() {
        assertEquals(0, LivestockCalculator.calculateDaysInCorral("2027-01-01", "2027-01-01"))
        assertEquals(14, LivestockCalculator.calculateDaysInCorral("2026-12-18", "2027-01-01"))
        assertEquals(0, LivestockCalculator.calculateDaysInCorral("2027-01-10", "2027-01-01"))
    }

    @Test
    fun `weight difference measures gain or loss when both sides are by weight`() {
        val gain = LivestockCalculator.calculateWeightDifference(
            purchasePricingMode = PricingMode.BY_WEIGHT,
            purchaseWeightKg = 380.0,
            salePricingMode = PricingMode.BY_WEIGHT,
            saleWeightKg = 415.5
        )
        assertEquals(WeightDifference.Measured(35.5), gain)
        assertEquals("+35.5 kg", gain.formatDisplay())

        val loss = LivestockCalculator.calculateWeightDifference(
            purchasePricingMode = PricingMode.BY_WEIGHT,
            purchaseWeightKg = 410.0,
            salePricingMode = PricingMode.BY_WEIGHT,
            saleWeightKg = 402.0
        )
        assertEquals(WeightDifference.Measured(-8.0), loss)
        assertEquals("-8.0 kg", loss.formatDisplay())
    }

    @Test
    fun `weight difference returns A bulto when purchase or sale was lump sum`() {
        val purchasedLump = LivestockCalculator.calculateWeightDifference(
            purchasePricingMode = PricingMode.LUMP_SUM,
            purchaseWeightKg = null,
            salePricingMode = PricingMode.BY_WEIGHT,
            saleWeightKg = 420.0
        )
        assertEquals(WeightDifference.LumpSum, purchasedLump)
        assertEquals("A bulto", purchasedLump.formatDisplay())

        val soldLump = LivestockCalculator.calculateWeightDifference(
            purchasePricingMode = PricingMode.BY_WEIGHT,
            purchaseWeightKg = 400.0,
            salePricingMode = PricingMode.LUMP_SUM,
            saleWeightKg = null
        )
        assertEquals(WeightDifference.LumpSum, soldLump)
        assertEquals("A bulto", soldLump.formatDisplay())
    }

    @Test
    fun `money difference calculates profit and loss accurately`() {
        // Compra $22,320 -> Venta $25,110 => ganancia +$2,790
        assertEquals(2790.0, LivestockCalculator.calculateMoneyDifference(22320.0, 25110.0), 0.001)

        // Compra $22,320 -> Venta evento $18,000 => pérdida -$4,320
        assertEquals(-4320.0, LivestockCalculator.calculateMoneyDifference(22320.0, 18000.0), 0.001)
    }

    @Test
    fun `same purchase weight defaults ON for animals bought today or in transit`() {
        // Bought today in corral -> ON
        assertTrue(
            LivestockCalculator.shouldDefaultSamePurchaseWeight(
                purchaseDateIso = "2027-01-01",
                saleDateIso = "2027-01-01",
                animalStatus = AnimalStatus.IN_CORRAL
            )
        )

        // Bought earlier, but still Venta directa / Sin corral (IN_TRANSIT) -> ON
        assertTrue(
            LivestockCalculator.shouldDefaultSamePurchaseWeight(
                purchaseDateIso = "2026-12-30",
                saleDateIso = "2027-01-01",
                animalStatus = AnimalStatus.IN_TRANSIT
            )
        )

        // Bought earlier and placed in corral -> OFF
        assertFalse(
            LivestockCalculator.shouldDefaultSamePurchaseWeight(
                purchaseDateIso = "2026-12-20",
                saleDateIso = "2027-01-01",
                animalStatus = AnimalStatus.IN_CORRAL
            )
        )
    }
}
