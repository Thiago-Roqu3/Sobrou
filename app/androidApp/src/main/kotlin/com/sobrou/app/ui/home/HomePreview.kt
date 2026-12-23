package com.sobrou.app.ui.home

import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.sobrou.app.data.local.ExpenseEntity
import com.sobrou.app.data.preferences.LimitView
import com.sobrou.app.data.preferences.Palette
import com.sobrou.app.domain.BudgetCalculator
import com.sobrou.app.domain.MonthWindow
import com.sobrou.app.ui.theme.SobrouTheme
import java.time.LocalDate

@Preview(name = "Sem gastos", widthDp = 360, heightDp = 740)
@Composable
private fun EmptyPreview() = Example(dark = false)

@Preview(name = "Com gastos", widthDp = 360, heightDp = 740)
@Composable
private fun ExpensesPreview() = Example(dark = true)

@Preview(name = "Por categoria", widthDp = 360, heightDp = 1100)
@Composable
private fun CategoryPreview() = Example(dark = false, mode = LimitView.CATEGORY)

@Preview(name = "Por gasto", widthDp = 360, heightDp = 1100)
@Composable
private fun IndividualPreview() = Example(dark = true, mode = LimitView.EXPENSE)

@Composable
private fun Example(dark: Boolean, mode: LimitView = LimitView.BAR) {
    val month = MonthWindow(LocalDate.of(2027, 3, 12))
    val recent =
        if (dark || mode != LimitView.BAR) {
            listOf(
                RecentExpense("Mercado", ExpenseEntity(45000, 2, month.today.toEpochDay(), id = 2)),
                RecentExpense("Contas", ExpenseEntity(30000, 6, month.startDay, id = 6)),
            )
        } else {
            emptyList()
        }
    val summary = BudgetCalculator.calculate(month, 200000, recent.map { it.cents })
    val chart = buildChart(mode, recent.map { it.expense }, 200000, summary.spentCents)
    SobrouTheme(darkTheme = dark, palette = if (dark) Palette.VIOLET else Palette.BLUE) {
        Surface(Modifier.safeDrawingPadding(), color = MaterialTheme.colorScheme.background) {
            HomeScreen(HomeState.Ready(month, 200000, summary, recent, chart)) {}
        }
    }
}
