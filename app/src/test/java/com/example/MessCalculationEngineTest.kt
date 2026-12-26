package com.example

import com.example.data.local.BazarEntryEntity
import com.example.data.local.DepositEntity
import com.example.data.local.MealEntryEntity
import com.example.data.local.MemberEntity
import com.example.domain.AppLanguage
import com.example.domain.MessCalculationEngine
import com.example.domain.MessFormatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MessCalculationEngineTest {

    @Test
    fun zeroMealsSafelyReturnsZeroMealRate() {
        val members = listOf(MemberEntity(id = 1, name = "Tanvir"))
        val bazars = listOf(
            BazarEntryEntity(id = 1, monthKey = "2026-12", date = "2026-12-01", shopperId = 1, shopperName = "Tanvir", amount = 1500.0)
        )
        val deposits = listOf(
            DepositEntity(id = 1, monthKey = "2026-12", date = "2026-12-01", memberId = 1, amount = 2000.0)
        )

        val summary = MessCalculationEngine.calculateMonthlySummary(
            monthKey = "2026-12",
            members = members,
            meals = emptyList(),
            bazars = bazars,
            deposits = deposits
        )

        assertEquals(0.0, summary.totalMeals, 0.001)
        assertEquals(0.0, summary.mealRate, 0.001)
        assertEquals(1500.0, summary.totalBazarCost, 0.001)
        assertEquals(2000.0, summary.totalDeposits, 0.001)
        assertEquals(500.0, summary.cashInHand, 0.001)
        assertEquals(2000.0, summary.settlements[0].balance, 0.001)
        assertTrue(summary.settlements[0].isReceivable)
    }

    @Test
    fun accurateSettlementAndMonthIsolation() {
        val members = listOf(
            MemberEntity(id = 1, name = "Tanvir"),
            MemberEntity(id = 2, name = "Rakib")
        )
        val meals = listOf(
            // Dec 2026: Tanvir = 2.5 meals, Rakib = 1.5 meals -> Total = 4.0 meals
            MealEntryEntity(id = 1, monthKey = "2026-12", date = "2026-12-01", memberId = 1, lunch = 1.0, dinner = 1.5),
            MealEntryEntity(id = 2, monthKey = "2026-12", date = "2026-12-01", memberId = 2, lunch = 0.5, dinner = 1.0),
            // Nov 2026 entry must NOT affect Dec 2026
            MealEntryEntity(id = 3, monthKey = "2026-11", date = "2026-11-30", memberId = 1, lunch = 10.0, dinner = 10.0)
        )
        val bazars = listOf(
            BazarEntryEntity(id = 1, monthKey = "2026-12", date = "2026-12-01", shopperId = 1, shopperName = "Tanvir", amount = 250.0),
            BazarEntryEntity(id = 2, monthKey = "2026-11", date = "2026-11-30", shopperId = 1, shopperName = "Tanvir", amount = 9999.0)
        )
        val deposits = listOf(
            DepositEntity(id = 1, monthKey = "2026-12", date = "2026-12-01", memberId = 1, amount = 200.0),
            DepositEntity(id = 2, monthKey = "2026-12", date = "2026-12-01", memberId = 2, amount = 50.0),
            DepositEntity(id = 3, monthKey = "2026-11", date = "2026-11-30", memberId = 2, amount = 5000.0)
        )

        val summary = MessCalculationEngine.calculateMonthlySummary(
            monthKey = "2026-12",
            members = members,
            meals = meals,
            bazars = bazars,
            deposits = deposits
        )

        // Meal Rate = 250 / 4.0 = 62.50
        assertEquals(250.0, summary.totalBazarCost, 0.001)
        assertEquals(250.0, summary.totalDeposits, 0.001)
        assertEquals(0.0, summary.cashInHand, 0.001)
        assertEquals(4.0, summary.totalMeals, 0.001)
        assertEquals(62.50, summary.mealRate, 0.001)

        // Tanvir: 2.5 * 62.5 = 156.25 cost, 200 deposit -> +43.75 Pabe
        val tanvir = summary.settlements[0]
        assertEquals(2.5, tanvir.totalMeals, 0.001)
        assertEquals(156.25, tanvir.mealCost, 0.001)
        assertEquals(43.75, tanvir.balance, 0.001)
        assertTrue(tanvir.isReceivable)

        // Rakib: 1.5 * 62.5 = 93.75 cost, 50 deposit -> -43.75 Dibe
        val rakib = summary.settlements[1]
        assertEquals(1.5, rakib.totalMeals, 0.001)
        assertEquals(93.75, rakib.mealCost, 0.001)
        assertEquals(-43.75, rakib.balance, 0.001)
        assertFalse(rakib.isReceivable)

        val whatsappEn = MessCalculationEngine.generateWhatsAppSummary(summary, AppLanguage.ENGLISH)
        assertTrue(whatsappEn.contains("Meal Rate: ৳62.50 / meal"))
        assertTrue(whatsappEn.contains("Pabe: *+৳43.75*"))
        assertTrue(whatsappEn.contains("Dibe: *-৳43.75*"))
    }

    @Test
    fun inputValidationRejectsNegativeZeroAndNaN() {
        assertNull(MessFormatters.parseSafePositiveAmount("-100"))
        assertNull(MessFormatters.parseSafePositiveAmount("0"))
        assertNull(MessFormatters.parseSafePositiveAmount("abc"))
        assertNull(MessFormatters.parseSafePositiveAmount(""))
        assertEquals(1250.5, MessFormatters.parseSafePositiveAmount("1,250.50")!!, 0.001)
        assertEquals(0.0, MessFormatters.sanitizeMealValue(-2.0), 0.001)
        assertEquals(0.0, MessFormatters.sanitizeMealValue(Double.NaN), 0.001)
        assertEquals(1.5, MessFormatters.sanitizeMealValue(1.4), 0.001)
    }

    @Test
    fun individualSlipContainsPersonalBreakdown() {
        val members = listOf(
            MemberEntity(id = 1, name = "Dipu"),
            MemberEntity(id = 2, name = "Bayzid")
        )
        val meals = listOf(
            MealEntryEntity(id = 1, monthKey = "2026-12", date = "2026-12-01", memberId = 1, lunch = 1.0, dinner = 1.0),
            MealEntryEntity(id = 2, monthKey = "2026-12", date = "2026-12-01", memberId = 2, lunch = 1.0, dinner = 1.0)
        )
        val bazars = listOf(
            BazarEntryEntity(id = 1, monthKey = "2026-12", date = "2026-12-01", shopperId = 1, shopperName = "Dipu", amount = 240.0)
        )
        val deposits = listOf(
            DepositEntity(id = 1, monthKey = "2026-12", date = "2026-12-01", memberId = 1, amount = 200.0, note = "bKash")
        )
        val summary = MessCalculationEngine.calculateMonthlySummary("2026-12", members, meals, bazars, deposits)
        val dipuSlip = MessCalculationEngine.generateIndividualMemberSummary(
            settlement = summary.settlements[0],
            summary = summary,
            memberDeposits = deposits,
            memberBazars = bazars,
            language = AppLanguage.ENGLISH
        )
        assertTrue(dipuSlip.contains("Dipu — Individual Mess Hisab"))
        assertTrue(dipuSlip.contains("Meal Rate: ৳60.00 / meal"))
        assertTrue(dipuSlip.contains("Meal Cost: ৳120.00"))
        assertTrue(dipuSlip.contains("+৳80.00"))
    }
}
