package com.sobrou.app.domain

import java.math.BigInteger
import java.time.LocalDate
import java.time.YearMonth

enum class BudgetStatus { Within, Near, Over }

data class MonthWindow(
    val today: LocalDate,
) {
    private val month = YearMonth.from(today)
    val key = month.toString()
    val startDay = month.atDay(1).toEpochDay()
    val endExclusive = month.plusMonths(1).atDay(1).toEpochDay()
    val daysLeft = (month.lengthOfMonth() - today.dayOfMonth) + 1
}

data class BudgetSummary(
    val spentCents: Long,
    val remainingCents: Long?,
    val dailyCents: Long?,
    val percentUsed: BigInteger?,
    val status: BudgetStatus?,
)

object BudgetCalculator {
    // Recebe os valores do mês consultado no Room. Limite ausente é diferente de zero.
    fun calculate(
        month: MonthWindow,
        limitCents: Long?,
        expenses: Iterable<Long>,
    ): BudgetSummary {
        val spent =
            expenses.fold(0L) { total, amount ->
                require(amount > 0)
                Math.addExact(total, amount)
            }
        if (limitCents == null) return BudgetSummary(spent, null, null, null, null)
        require(limitCents >= 0)
        val balance = limitCents - spent
        val daily = balance.coerceAtLeast(0L) / month.daysLeft

        // A multiplicação para o percentual pode ultrapassar Long mesmo com gastos válidos.
        val scaled = spent.toBigInteger() * 100.toBigInteger()
        val limit = limitCents.toBigInteger()
        val percent = if (limitCents == 0L) null else scaled / limit
        val status =
            when {
                spent > limitCents -> BudgetStatus.Over
                scaled > (limit * 70.toBigInteger()) -> BudgetStatus.Near
                else -> BudgetStatus.Within
            }
        return BudgetSummary(spent, balance, daily, percent, status)
    }
}
