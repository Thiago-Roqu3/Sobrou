package com.sobrou.app.ui.home

import com.sobrou.app.data.local.ExpenseEntity
import com.sobrou.app.data.preferences.LimitView

data class ChartSlice(
    val categoryId: Long,
    val cents: Long,
    val expense: ExpenseEntity?,
    val endUnits: Int,
) {
    val colorKey get() = expense?.id ?: categoryId
}

data class ChartData(val mode: LimitView, val slices: List<ChartSlice>)

// Unidades de desenho, não dinheiro. Somente a renderização converte os ângulos para Float.
internal const val FULL_RING = 3_600_000

internal fun buildChart(
    view: LimitView,
    expenses: List<ExpenseEntity>,
    limit: Long,
    spent: Long,
): ChartData? {
    if (view == LimitView.BAR || limit <= 0) return null
    // Acima do limite, o círculo inteiro representa o gasto real, sem cortar as últimas fatias.
    val denominator = maxOf(limit, spent).toBigInteger()
    val scale = FULL_RING.toBigInteger()
    var cumulative = 0L
    fun slice(category: Long, cents: Long, expense: ExpenseEntity?): ChartSlice {
        cumulative = Math.addExact(cumulative, cents)
        val end = (cumulative.toBigInteger() * scale / denominator).toInt()
        return ChartSlice(category, cents, expense, end)
    }
    val slices = if (view == LimitView.CATEGORY) {
        expenses.groupingBy { it.categoryId }
            .fold(0L) { total, row -> Math.addExact(total, row.amountCents) }
            .toSortedMap()
            .map { (id, cents) -> slice(id, cents, null) }
    } else {
        expenses.map { slice(it.categoryId, it.amountCents, it) }
    }
    check(cumulative == spent)
    return ChartData(view, slices)
}
