package com.ganaderiafacil.app

import com.ganaderiafacil.app.domain.calc.LivestockCalculator
import com.ganaderiafacil.app.domain.model.PricingMode
import org.junit.Assert.assertEquals
import org.junit.Test

class LivestockCalculatorTest {

    @Test
    fun `by weight formula applies 0_93 factor accurately`() {
        // 400 kg * $60/kg * 0.93 = 22,320.00
        val total = LivestockCalculator.calculateByWeightTotal(weightKg = 400.0, pricePerKg = 60.0)
        assertEquals(22320.0, total, 0.001)
    }

    @Test
    fun `by weight formula rounds HALF_UP to two decimal places`() {
        // 357.5 kg * 58.25 * 0.93 = 19366.66875 -> 19366.67
        val total1 = LivestockCalculator.calculateByWeightTotal(357.5, 58.25)
        assertEquals(19366.67, total1, 0.001)

        // 100.0 * 55.55 * 0.93 = 5166.15
        val total2 = LivestockCalculator.calculateByWeightTotal(100.0, 55.55)
        assertEquals(5166.15, total2, 0.001)

        // 333.33 * 47.77 * 0.93 = 14808.551913 -> 14808.55
        val total3 = LivestockCalculator.calculateByWeightTotal(333.33, 47.77)
        assertEquals(14808.55, total3, 0.001)
    }

    @Test
    fun `by weight formula returns zero for zero negative or non-finite inputs`() {
        assertEquals(0.0, LivestockCalculator.calculateByWeightTotal(0.0, 60.0), 0.001)
        assertEquals(0.0, LivestockCalculator.calculateByWeightTotal(400.0, 0.0), 0.001)
        assertEquals(0.0, LivestockCalculator.calculateByWeightTotal(-350.0, 60.0), 0.001)
        assertEquals(0.0, LivestockCalculator.calculateByWeightTotal(Double.NaN, 60.0), 0.001)
        assertEquals(0.0, LivestockCalculator.calculateByWeightTotal(300.0, Double.POSITIVE_INFINITY), 0.001)
    }

    @Test
    fun `calculateAnimalTotal respects BY_WEIGHT and LUMP_SUM modes`() {
        val byWeight = LivestockCalculator.calculateAnimalTotal(
            pricingMode = PricingMode.BY_WEIGHT,
            weightKg = 500.0,
            pricePerKg = 50.0,
            lumpSumAmount = 99999.0 // ignored in BY_WEIGHT
        )
        assertEquals(23250.0, byWeight, 0.001)

        val lumpSum = LivestockCalculator.calculateAnimalTotal(
            pricingMode = PricingMode.LUMP_SUM,
            weightKg = 500.0, // ignored in LUMP_SUM
            pricePerKg = 50.0,
            lumpSumAmount = 18500.556
        )
        assertEquals(18500.56, lumpSum, 0.001)
    }

    @Test
    fun `calculateLotTotal sums mixed by-weight and lump-sum animals without drift`() {
        val animal1 = LivestockCalculator.calculateByWeightTotal(420.0, 62.0) // 24217.20
        val animal2 = LivestockCalculator.calculateAnimalTotal(PricingMode.LUMP_SUM, null, null, 19500.0)
        val animal3 = LivestockCalculator.calculateByWeightTotal(385.5, 59.5) // 21331.64

        val lotTotal = LivestockCalculator.calculateLotTotal(listOf(animal1, animal2, animal3))
        assertEquals(65048.84, lotTotal, 0.001)
    }
}
