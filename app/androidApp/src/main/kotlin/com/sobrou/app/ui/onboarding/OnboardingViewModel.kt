package com.sobrou.app.ui.onboarding

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sobrou.app.SobrouApplication
import com.sobrou.app.data.repository.BudgetRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.YearMonth

data class SetupState(
    val month: YearMonth = YearMonth.now(),
    val limit: Long? = null,
    val loading: Boolean = true,
    val saving: Boolean = false,
    val failed: Boolean = false,
)

class OnboardingViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val app = application as SobrouApplication
    private val budgets by lazy { BudgetRepository(app.database.dao(), app.preferences) }
    private val state = MutableStateFlow(SetupState())
    val ui = state.asStateFlow()

    init {
        load(YearMonth.now())
    }

    fun checkMonth() {
        val now = YearMonth.now()
        if ((now != state.value.month) && !state.value.saving) load(now)
    }

    fun retry() = load(YearMonth.now())

    private var readJob: kotlinx.coroutines.Job? = null

    private fun load(month: YearMonth) {
        readJob?.cancel()
        state.value = SetupState(month)
        readJob =
            viewModelScope.launch {
                try {
                    state.value = SetupState(month, budgets.limit(month), loading = false)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    state.value = SetupState(month, failed = true)
                }
            }
    }

    fun save(
        month: YearMonth,
        cents: Long,
    ) {
        val current = state.value
        if ((cents <= 0) || current.loading || current.saving) return
        if ((current.limit != null) || (month != current.month)) return
        if (month != YearMonth.now()) return checkMonth()
        state.value = current.copy(saving = true, failed = false)
        viewModelScope.launch {
            try {
                budgets.save(month, cents)
                state.value = SetupState(month, cents, loading = false)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                state.value = current.copy(failed = true)
            }
            checkMonth()
        }
    }
}
