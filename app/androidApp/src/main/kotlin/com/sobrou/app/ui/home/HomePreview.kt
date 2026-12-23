package com.sobrou.app.ui.home

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.sobrou.app.data.local.ExpenseEntity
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

@Composable
private fun Example(dark: Boolean) {
    val month = MonthWindow(LocalDate.of(2027, 3, 12))
    val recent =
        if (dark) {
            listOf(
                RecentExpense("Mercado", ExpenseEntity(45000, 2, month.today.toEpochDay())),
                RecentExpense("Contas", ExpenseEntity(30000, 6, month.startDay)),
            )
        } else {
            emptyList()
        }
    val summary = BudgetCalculator.calculate(month, 200000, recent.map { it.cents })
    SobrouTheme(darkTheme = dark) {
        Surface(color = MaterialTheme.colorScheme.background) {
            HomeScreen(HomeState.Ready(month, 200000, summary, recent)) {}
        }
    }
}
