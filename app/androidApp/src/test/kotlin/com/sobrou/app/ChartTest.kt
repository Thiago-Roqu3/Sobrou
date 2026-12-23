package com.sobrou.app

import com.sobrou.app.data.local.ExpenseEntity
import com.sobrou.app.data.preferences.LimitView
import com.sobrou.app.ui.home.FULL_RING
import com.sobrou.app.ui.home.buildChart
import org.junit.Assert.*
import org.junit.Test

class ChartTest {
    private val rows = listOf(
        ExpenseEntity(100, 2, 10, id = 9),
        ExpenseEntity(200, 1, 9, id = 7),
        ExpenseEntity(100, 2, 8, id = 6),
    )

    @Test fun defaultAndZeroLimitDoNotCreateAChart() {
        assertNull(buildChart(LimitView.BAR, rows, 800, 400))
        assertNull(buildChart(LimitView.CATEGORY, rows, 0, 400))
        assertTrue(buildChart(LimitView.EXPENSE, emptyList(), 1, 0)!!.slices.isEmpty())
    }

    @Test fun groupingLeavesTheUnusedHalfFree() {
        val slices = buildChart(LimitView.CATEGORY, rows, 800, 400)!!.slices
        assertEquals(listOf(1L, 2L), slices.map { it.colorKey })
        assertEquals(listOf(200L, 200L), slices.map { it.cents })
        assertEquals(listOf(FULL_RING / 4, FULL_RING / 2), slices.map { it.endUnits })
        assertTrue(slices.all { it.expense == null })
    }

    @Test fun overLimitKeepsEveryExpenseAndStableColorKeys() {
        val slices = buildChart(LimitView.EXPENSE, rows, 1, 400)!!.slices
        assertEquals(rows, slices.map { it.expense })
        assertEquals(listOf(9L, 7L, 6L), slices.map { it.colorKey })
        assertEquals(listOf(FULL_RING / 4, FULL_RING * 3 / 4, FULL_RING), slices.map { it.endUnits })
        val reverse = buildChart(LimitView.EXPENSE, rows.reversed(), 400, 400)!!.slices
        assertEquals(slices.map { it.colorKey }, reverse.reversed().map { it.colorKey })
    }

    @Test fun maximumAmountAndSingleCentRemainExact() {
        val values = listOf(ExpenseEntity(1, 1, 1), ExpenseEntity(Long.MAX_VALUE - 1, 2, 1))
        val slices = buildChart(LimitView.CATEGORY, values, Long.MAX_VALUE, Long.MAX_VALUE)!!.slices
        assertEquals(1L, slices.first().cents)
        assertEquals(Long.MAX_VALUE, slices.sumOf { it.cents })
        assertEquals(FULL_RING, slices.last().endUnits)
    }

    @Test fun manyExpensesDoNotAccumulateRoundingErrors() {
        val values = List(10001) { ExpenseEntity(1, 1, 1, id = it.toLong() + 1) }
        val slices = buildChart(LimitView.EXPENSE, values, 10001, 10001)!!.slices
        assertEquals(FULL_RING, slices.last().endUnits)
        assertTrue(slices.zipWithNext().all { (a, b) -> a.endUnits < b.endUnits })
    }
}
