package com.ganaderiafacil.app

import com.ganaderiafacil.app.domain.calc.LivestockCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class BalanceAndDailySummaryTest {

    @Test
    fun `remaining balance computes Total minus Abonado accurately`() {
        // Compra de $45,000, abonó $20,000 -> faltan $25,000
        assertEquals(25000.0, LivestockCalculator.calculateRemainingBalance(45000.0, 20000.0), 0.001)

        // Pago completo -> 0
        assertEquals(0.0, LivestockCalculator.calculateRemainingBalance(45000.0, 45000.0), 0.001)

        // Pago mayor al total -> clamped to 0 (no deuda negativa)
        assertEquals(0.0, LivestockCalculator.calculateRemainingBalance(45000.0, 50000.0), 0.001)

        // Abono en 0 -> deuda completa
        assertEquals(18750.50, LivestockCalculator.calculateRemainingBalance(18750.50, 0.0), 0.001)
    }

    @Test
    fun `cumulative prior balance sums multiple pending balances cleanly`() {
        val prior = listOf(12000.25, 0.0, 8500.75, -50.0, 3000.00)
        assertEquals(23501.00, LivestockCalculator.calculateCumulativeBalance(prior), 0.001)
    }

    @Test
    fun `daily closing summary aggregates purchased sold rented and pending amounts`() {
        val summary = LivestockCalculator.buildDailySummary(
            dateIso = "2027-01-01",
            todaysPurchasedAnimalCount = 5,
            todaysPurchaseRemainingAmounts = listOf(15000.0, 4250.50),
            todaysSoldAnimalCount = 3,
            todaysSaleRemainingAmounts = listOf(8000.0, 0.0, 1200.25),
            todaysRentedCount = 2
        )

        assertEquals("2027-01-01", summary.dateIso)
        assertEquals(5, summary.purchasedCount)
        assertEquals(19250.50, summary.purchasedPendingToPay, 0.001)
        assertEquals(3, summary.soldCount)
        assertEquals(9200.25, summary.soldPendingToCollect, 0.001)
        assertEquals(2, summary.rentedCount)
    }
}
