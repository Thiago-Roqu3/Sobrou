package com.sobrou.app.ui.finance

import android.app.Application
import androidx.compose.runtime.*
import androidx.datastore.preferences.core.*
import androidx.lifecycle.*
import com.sobrou.app.SobrouApplication
import com.sobrou.app.data.preferences.settings
import com.sobrou.app.data.repository.*
import java.time.LocalDate
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

internal val LocalFinance = compositionLocalOf<FinanceViewModel?> { null }

internal class FinanceViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SobrouApplication
    private val repo = FinanceRepository(app.database)
    fun expenses(id: Long) = app.database.dao().accountExpenses(id)
    val accounts = app.database.dao().accounts().distinctUntilChanged().catch { failed = true }
    private val key = booleanPreferencesKey("highlight_accounts")
    val highlight = app.settings.data.map { it[key] ?: false }.distinctUntilChanged()
    fun changeHighlight(value: Boolean) = submit { app.settings.edit { it[key] = value } }
    var busy by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set
    private val retry = MutableStateFlow(0)
    fun refresh() { retry.value++ }

    @OptIn(ExperimentalCoroutinesApi::class)
    val data = retry.flatMapLatest {
        flow {
            while (true) {
                emit(LocalDate.now())
                delay(30000)
            }
        }.distinctUntilChanged().flatMapLatest { date ->
            app.database.invalidationTracker.createFlow("income_rules").flatMapLatest {
                repo.sync(date)
                repo.observe(date.toEpochDay()).map<Finance, Finance?> { it }
            }
        }.catch { failed = true; emit(null) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000, 0), null)

    fun submit(done: () -> Unit = {}, action: suspend FinanceRepository.() -> Unit) {
        if (busy) return
        busy = true
        failed = false
        viewModelScope.launch {
            try {
                repo.action()
                com.sobrou.app.widget.refresh(app)
                done()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            } finally {
                busy = false
            }
        }
    }
}
