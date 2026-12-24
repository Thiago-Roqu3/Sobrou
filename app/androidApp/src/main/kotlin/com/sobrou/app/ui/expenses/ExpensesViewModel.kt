package com.sobrou.app.ui.expenses

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.sobrou.app.SobrouApplication
import com.sobrou.app.data.local.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import java.math.BigInteger
import java.time.YearMonth

data class ExpenseDay(
    val day: Long,
    val total: Long,
    val entries: List<ExpenseEntity>,
)

data class History(
    val categories: List<CategoryEntity>,
    val days: List<ExpenseDay>,
    val exactTotal: BigInteger,
) {
    constructor(categories: List<CategoryEntity>, days: List<ExpenseDay>, total: Long) :
        this(categories, days, total.toBigInteger())

    val total: Long get() = exactTotal.longValueExact()
    val count = days.sumOf { it.entries.size }
}

internal fun observeHistory(
    dao: SobrouDao,
    month: YearMonth,
    categoryId: Long?,
): Flow<History> = observeHistory(
    dao, periodRange(Period.Month, month, month.atDay(1), null), categoryId, flowOf(""),
)

internal fun observeHistory(
    dao: SobrouDao,
    range: DayRange,
    categoryId: Long?,
    query: Flow<String>,
): Flow<History> {
    val rows = dao.expenses(range.first, range.last + 1, categoryId)
    return combine(dao.categories(), rows, query.map(::searchKey).distinctUntilChanged()) { categories, expenses, term ->
        val matches = if (term.isEmpty()) expenses else expenses.filter {
            it.note?.let { note -> searchKey(note).contains(term) } == true
        }
        val days = matches.groupBy { it.dateEpochDay }.map { (day, entries) ->
            ExpenseDay(day, entries.fold(0L) { sum, row -> Math.addExact(sum, row.amountCents) }, entries)
        }
        // Cada mês cabe em Long, mas um intervalo pode somar vários meses.
        History(categories, days, days.fold(BigInteger.ZERO) { sum, day -> sum + day.total.toBigInteger() })
    }
}

class ExpensesViewModel(
    application: Application,
) : AndroidViewModel(application) {
    internal val snapshot = com.sobrou.app.ui.ScreenSnapshot<Triple<DayRange, Long?, String>, History>()
    // Mantém a busca em memória durante a rotação, sem gravar notas no estado salvo.
    internal val filters = HistoryFilters()
    private val dao = (application as SobrouApplication).database.dao()

    internal fun history(
        range: DayRange,
        categoryId: Long?,
        query: Flow<String>,
    ) = observeHistory(dao, range, categoryId, query)
        .map { Result.success(it) }
        .catch { emit(Result.failure(it)) }
        .flowOn(Dispatchers.Default)
}
