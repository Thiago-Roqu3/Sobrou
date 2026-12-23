package com.sobrou.app.ui.expenses

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.sobrou.app.SobrouApplication
import com.sobrou.app.data.local.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import java.time.YearMonth

data class ExpenseDay(
    val day: Long,
    val total: Long,
    val entries: List<ExpenseEntity>,
)

data class History(
    val categories: List<CategoryEntity>,
    val days: List<ExpenseDay>,
    val total: Long,
)

internal fun observeHistory(
    dao: SobrouDao,
    month: YearMonth,
    categoryId: Long?,
): Flow<History> {
    val start = month.atDay(1).toEpochDay()
    val end = month.plusMonths(1).atDay(1).toEpochDay()
    return combine(dao.categories(), dao.expenses(start, end, categoryId)) { categories, rows ->
        // A consulta já ordena por dia e horário de cadastro, do mais recente ao mais antigo.
        val days =
            rows.groupBy { it.dateEpochDay }.map { group ->
                val entries = group.value
                ExpenseDay(group.key, entries.fold(0L) { sum, row -> Math.addExact(sum, row.amountCents) }, entries)
            }
        History(categories, days, days.fold(0L) { sum, day -> Math.addExact(sum, day.total) })
    }
}

class ExpensesViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val dao = (application as SobrouApplication).database.dao()

    fun history(
        month: YearMonth,
        categoryId: Long?,
    ) = observeHistory(dao, month, categoryId)
        .map { Result.success(it) }
        .catch { emit(Result.failure(it)) }
        .flowOn(Dispatchers.Default)
}
