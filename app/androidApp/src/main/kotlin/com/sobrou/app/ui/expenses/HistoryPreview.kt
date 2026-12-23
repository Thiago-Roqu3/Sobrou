package com.sobrou.app.ui.expenses

import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.sobrou.app.data.local.CategoryEntity
import com.sobrou.app.data.local.ExpenseEntity
import com.sobrou.app.ui.theme.SobrouTheme
import java.time.YearMonth

@Preview(widthDp = 360, heightDp = 740)
@Composable
private fun HistoryPreview() = Example(empty = false)

@Preview(widthDp = 360, heightDp = 740)
@Composable
private fun FilterPreview() = Example(empty = true)

@Composable
private fun Example(empty: Boolean) {
    val month = YearMonth.of(2028, 2)
    val day = month.atEndOfMonth().toEpochDay()
    val categories =
        listOf("Alimentação", "Mercado", "Saúde").mapIndexed { i, name ->
            CategoryEntity(i + 1L, name, "", "", i)
        }
    val rows = listOf(ExpenseEntity(2590, 1, day, "Almoço", id = 1), ExpenseEntity(1000, 2, day, id = 2))
    val history =
        if (empty) {
            History(categories, emptyList(), 0)
        } else {
            History(categories, listOf(ExpenseDay(day, 3590, rows)), 3590)
        }
    SobrouTheme(darkTheme = empty) {
        Surface(Modifier.safeDrawingPadding()) {
            ExpensesScreen(history, month, if (empty) 3L else null, {}, {})
        }
    }
}
