package com.sobrou.app

import com.sobrou.app.domain.*
import java.time.LocalDate
import kotlin.test.*

class BudgetCalculatorTest {
    private val march = MonthWindow(LocalDate.of(2027, 3, 12))

    @Test fun monthlyExample() {
        val result = BudgetCalculator.calculate(march, 200000, listOf(50000L, 25000L))
        assertEquals(20, march.daysLeft)
        assertEquals(75000L, result.spentCents)
        assertEquals(125000L, result.remainingCents)
        assertEquals(6250L, result.dailyCents)
        assertEquals(37.toBigInteger(), result.percentUsed)
    }

    @Test fun thresholds() {
        fun status(amount: Long) = BudgetCalculator.calculate(march, 10000, listOf(amount)).status
        assertEquals(BudgetStatus.Within, status(7000))
        assertEquals(BudgetStatus.Near, status(7001))
        assertEquals(BudgetStatus.Near, status(10000))
        assertEquals(BudgetStatus.Over, status(10001))
    }

    @Test fun noLimitAndZeroLimit() {
        val missing = BudgetCalculator.calculate(march, null, listOf(1L))
        assertNull(missing.remainingCents)
        assertNull(missing.dailyCents)
        assertNull(missing.status)
        assertEquals(1L, missing.spentCents)
        val zero = BudgetCalculator.calculate(march, 0, listOf(1L))
        assertNull(zero.percentUsed)
        assertEquals(-1L, zero.remainingCents)
        assertEquals(0L, zero.dailyCents)
        assertEquals(BudgetStatus.Over, zero.status)
    }

    @Test fun datesAndRemainders() {
        val feb = MonthWindow(LocalDate.of(2028, 2, 27))
        assertEquals(3, feb.daysLeft)
        assertEquals(33L, BudgetCalculator.calculate(feb, 101, emptyList()).dailyCents)
        val last = MonthWindow(LocalDate.of(2026, 12, 31))
        assertEquals(1, last.daysLeft)
        assertEquals("2026-12", last.key)
        val next = MonthWindow(last.today.plusDays(1))
        assertEquals("2027-01", next.key)
        assertEquals(last.endExclusive, next.startDay)
        assertEquals(31, next.daysLeft)
    }

    @Test fun largeAmounts() {
        val full = BudgetCalculator.calculate(march, Long.MAX_VALUE, listOf(Long.MAX_VALUE))
        assertEquals(100.toBigInteger(), full.percentUsed)
        assertFailsWith<ArithmeticException> {
            BudgetCalculator.calculate(march, 1, listOf(Long.MAX_VALUE, 1L))
        }
    }
}
