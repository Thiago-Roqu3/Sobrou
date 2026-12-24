package com.sobrou.app.ui.home

import android.app.Application
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import androidx.lifecycle.AndroidViewModel
import com.sobrou.app.SobrouApplication
import com.sobrou.app.data.local.SobrouDao
import com.sobrou.app.domain.*
import com.sobrou.app.data.preferences.LimitView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import java.time.LocalDate
import kotlin.time.Duration.Companion.seconds

data class RecentExpense(
    val category: String,
    val expense: com.sobrou.app.data.local.ExpenseEntity,
) {
    val day get() = expense.dateEpochDay
    val cents get() = expense.amountCents
}

sealed interface HomeState {
    data object Loading : HomeState

    data object Failed : HomeState

    data class Ready(
        val month: MonthWindow,
        val limit: Long,
        val summary: BudgetSummary,
        val recent: List<RecentExpense>,
        val chart: ChartData? = null,
    ) : HomeState
}

internal fun observeHome(
    dao: SobrouDao,
    today: LocalDate,
    mode: Flow<LimitView> = flowOf(LimitView.BAR),
): Flow<HomeState> {
    val month = MonthWindow(today)
    return combine(
        dao.budget(month.key),
        dao.expenses(month.startDay, month.endExclusive),
        dao.categories(),
        mode.distinctUntilChanged(),
    ) { budget, expenses, categories, view ->
        if (budget == null) return@combine HomeState.Loading
        val totals = BudgetCalculator.calculate(month, budget.limitCents, expenses.map { it.amountCents })
        val names = categories.associateBy({ it.id }) { it.name }
        val recent =
            expenses
                .asSequence()
                .take(3)
                .map {
                    RecentExpense(names.getValue(it.categoryId), it)
                }.toList()
        val chart = buildChart(view, expenses, budget.limitCents, totals.spentCents)
        HomeState.Ready(month, budget.limitCents, totals, recent, chart)
    }
}

class HomeViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val refresh = MutableStateFlow(0)
    private val days =
        flow {
            while (true) {
                emit(LocalDate.now())
                delay(60.seconds)
            }
        }.distinctUntilChanged()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val state =
        refresh
            .flatMapLatest {
                days
                    .flatMapLatest { today ->
                        val app = application as SobrouApplication
                        observeHome(app.database.dao(), today, app.preferences.limitView)
                    }.catch { emit(HomeState.Failed) }
            }.flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeState.Loading)

    fun retry() {
        refresh.update { it + 1 }
    }
}
