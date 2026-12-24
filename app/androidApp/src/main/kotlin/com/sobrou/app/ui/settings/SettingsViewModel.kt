package com.sobrou.app.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sobrou.app.SobrouApplication
import com.sobrou.app.data.preferences.*
import com.sobrou.app.data.repository.BudgetRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.YearMonth

enum class SettingsDialog { Limit, Theme, PaletteChoice, ChartChoice }

enum class SettingsError { Save, MonthChanged }

data class SettingsState(
    val dialog: SettingsDialog? = null,
    val saving: Boolean = false,
    val error: SettingsError? = null,
)

class SettingsViewModel(
    application: Application,
) : AndroidViewModel(application) {
    internal val snapshot = com.sobrou.app.ui.ScreenSnapshot<YearMonth, Long>()
    private val app = application as SobrouApplication
    private val budgets by lazy { BudgetRepository(app.database.dao(), app.preferences) }
    private val state = MutableStateFlow(SettingsState())
    val ui = state.asStateFlow()
    private fun <T> Flow<T>.preference(default: T) =
        catch { error -> if (error is IOException) emit(default) else throw error }
            .stateIn(viewModelScope, SharingStarted.Eagerly, default)

    val theme = app.preferences.theme.preference(ThemeMode.SYSTEM)
    val palette = app.preferences.palette.preference(Palette.GREEN)
    val limitView = app.preferences.limitView.preference(LimitView.BAR)

    fun changePalette(value: Palette) = save { app.preferences.setPalette(value) }

    fun changeLimitView(value: LimitView) = save { app.preferences.setLimitView(value) }

    fun limit(month: YearMonth) =
        app.database
            .dao()
            .budget(month.toString())
            .map { Result.success(requireNotNull(it).limitCents) }
            .catch { emit(Result.failure(it)) }

    fun show(dialog: SettingsDialog?) {
        if (!state.value.saving) state.value = SettingsState(dialog)
    }

    fun changeTheme(mode: ThemeMode) = save { app.preferences.setTheme(mode) }

    fun changeLimit(
        month: YearMonth,
        cents: Long,
    ) {
        if (month != YearMonth.now()) {
            state.value = state.value.copy(error = SettingsError.MonthChanged)
            return
        }
        if (cents > 0) save { budgets.save(month, cents) }
    }

    private fun save(write: suspend () -> Unit) {
        if (state.value.saving) return
        state.value = state.value.copy(saving = true, error = null)
        viewModelScope.launch {
            try {
                write()
                state.value = SettingsState()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                state.value = state.value.copy(saving = false, error = SettingsError.Save)
            }
        }
    }
}
