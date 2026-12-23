package com.sobrou.app.ui.expenses

import java.text.Normalizer
import java.time.LocalDate
import java.time.YearMonth

internal enum class Period { Month, Today, Week, ThirtyDays, Custom }

internal data class DayRange(val first: Long, val last: Long) {
    init { require(first <= last) }
}

internal fun periodRange(
    period: Period,
    month: YearMonth,
    today: LocalDate,
    custom: DayRange?,
): DayRange {
    val end = today.toEpochDay()
    return when (period) {
        Period.Month -> DayRange(month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay())
        Period.Today -> DayRange(end, end)
        Period.Week -> DayRange(end - 6, end)
        Period.ThirtyDays -> DayRange(end - 29, end)
        Period.Custom -> requireNotNull(custom)
    }
}

private val accents = Regex("\\p{M}+")

internal fun searchKey(text: String): String =
    Normalizer.normalize(text.trim().lowercase(), Normalizer.Form.NFD).replace(accents, "")
