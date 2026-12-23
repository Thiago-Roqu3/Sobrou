package com.sobrou.app

import com.sobrou.app.ui.expenses.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ExpenseFiltersTest {
    private val today = LocalDate.of(2024, 3, 1)
    private val month = YearMonth.from(today)
    private val day = today.toEpochDay()

    @Test fun rollingPeriodsIncludeTodayAndLeapDay() {
        assertEquals(DayRange(day, day), periodRange(Period.Today, month, today, null))
        assertEquals(DayRange(day - 6, day), periodRange(Period.Week, month, today, null))
        assertEquals(DayRange(day - 29, day), periodRange(Period.ThirtyDays, month, today, null))
        assertEquals(DayRange(day - 29, day - 1), periodRange(Period.Month, month.minusMonths(1), today, null))
    }

    @Test fun customRangeAcrossYearsAndInvalidOrder() {
        val range = DayRange(day - 100, day)
        assertEquals(range, periodRange(Period.Custom, month, today, range))
        assertThrows(IllegalArgumentException::class.java) { DayRange(day, day - 1) }
    }

    @Test fun searchIsLiteralAndAccentInsensitive() {
        assertEquals("cafe 100%_+", searchKey("  CAFÉ 100%_+ "))
        assertEquals("almoco", searchKey("Almoço"))
        assertEquals("cafe", searchKey("cafe\u0301"))
        assertEquals("", searchKey("   "))
    }
}
