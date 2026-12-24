package com.sobrou.app.ui.summary

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.sobrou.app.SobrouApplication
import com.sobrou.app.data.local.CategoryComparison
import com.sobrou.app.data.local.CategoryTotal
import com.sobrou.app.data.local.SobrouDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import java.time.YearMonth

data class CategorySummary(
    val category: CategoryTotal,
    val tenths: Int,
    val onlyCategory: Boolean,
) {
    val percentage: String
        get() =
            when {
                (tenths == 1000) && !onlyCategory -> "> 99,9%"
                tenths == 0 -> "< 0,1%"
                (tenths % 10) == 0 -> "${tenths / 10}%"
                else -> "${tenths / 10},${tenths % 10}%"
            }
}

data class MonthlySummary(
    val total: Long,
    val rows: List<CategorySummary>,
    val previous: Long = 0,
    val comparisons: List<CategoryComparison> = emptyList(),
)

// Variação absoluta em décimos de ponto percentual. O texto indica a direção.
internal fun changePercent(current: Long, previous: Long): String? {
    if (previous == 0L) return null
    val delta = (current - previous).toBigInteger().abs()
    val base = previous.toBigInteger()
    val tenths = (delta * 1000.toBigInteger() + base.shiftRight(1)) / base
    if (delta.signum() > 0 && tenths.signum() == 0) return "< 0,1"
    val digits = tenths.toString().padStart(2, '0')
    return if (digits.last() == '0') digits.dropLast(1) else digits.dropLast(1) + "," + digits.last()
}

internal fun summarize(totals: List<CategoryTotal>): MonthlySummary {
    val total = totals.fold(0L) { sum, row -> Math.addExact(sum, row.cents) }
    if (total == 0L) return MonthlySummary(0, emptyList())
    // Arredonda para um décimo de ponto percentual sem converter dinheiro em ponto flutuante.
    val divisor = total.toBigInteger()
    val rows =
        totals.map { row ->
            val scaled = row.cents.toBigInteger() * 1000.toBigInteger()
            CategorySummary(row, ((scaled + divisor.shiftRight(1)) / divisor).toInt(), totals.size == 1)
        }
    return MonthlySummary(total, rows)
}

internal fun observeSummary(
    dao: SobrouDao,
    month: YearMonth,
): Flow<MonthlySummary> =
    // Uma única consulta evita duplicar ou perder um gasto movido de um mês para outro.
    dao.categoryComparison(
        month.minusMonths(1).atDay(1).toEpochDay(),
        month.atDay(1).toEpochDay(),
        month.plusMonths(1).atDay(1).toEpochDay(),
    ).map { rows ->
        val current = rows.mapNotNull { it.category.takeIf { category -> category.cents > 0 } }
        val previous = rows.fold(0L) { sum, row -> Math.addExact(sum, row.previousCents) }
        summarize(current).copy(previous = previous, comparisons = rows)
    }

class SummaryViewModel(
    application: Application,
) : AndroidViewModel(application) {
    internal val snapshot = com.sobrou.app.ui.ScreenSnapshot<YearMonth, MonthlySummary>()
    private val dao = (application as SobrouApplication).database.dao()

    internal fun limits(month: YearMonth) = dao.limits(month.toString())

    internal fun spent(today: java.time.LocalDate) =
        dao.spentThrough(today.withDayOfMonth(1).toEpochDay(), today.toEpochDay())

    internal suspend fun setLimit(month: YearMonth, category: Long, cents: Long?) {
        if (cents == null) dao.clearLimit(month.toString(), category)
        else dao.saveLimit(com.sobrou.app.data.local.CategoryLimit(month.toString(), category, cents))
    }

    fun summary(month: YearMonth) =
        observeSummary(dao, month)
            .map { Result.success(it) }
            .catch { emit(Result.failure(it)) }
            .flowOn(Dispatchers.Default)
}
