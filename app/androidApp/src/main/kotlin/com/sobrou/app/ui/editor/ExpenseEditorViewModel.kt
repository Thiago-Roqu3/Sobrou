package com.sobrou.app.ui.editor

import android.app.Application
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sobrou.app.SobrouApplication
import com.sobrou.app.data.local.CategoryEntity
import com.sobrou.app.data.local.ExpenseEntity
import com.sobrou.app.data.repository.ExpenseRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class SaveState { Idle, Saving, Failed, DeleteFailed }

class ExpenseEditorViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val repository = ExpenseRepository((application as SobrouApplication).database)
    val categories: Flow<List<CategoryEntity>> = repository.categories.catch { emit(emptyList()) }
    private val state = MutableStateFlow(SaveState.Idle)
    val result = state.asStateFlow()

    var accountId by mutableLongStateOf(1L)
    var visible by mutableStateOf(value = false)
        private set
    var original by mutableStateOf<ExpenseEntity?>(null)
        private set

    class Notice(
        val deleted: ExpenseEntity? = null,
        val duplicate: ExpenseEntity? = null,
        val failed: Boolean = false,
        val pending: Boolean = false,
        val restoreFailed: Boolean = false,
    )

    private val queue = mutableStateListOf<Notice>()
    val notice get() = queue.firstOrNull()

    fun open(expense: ExpenseEntity? = null) {
        if (visible) return
        accountId = expense?.accountId ?: 0L
        original = expense
        state.value = SaveState.Idle
        visible = true
    }

    fun dismiss() {
        if (state.value != SaveState.Saving) visible = false
    }

    private suspend fun selectedAccount() = accountId.takeIf { it > 0 }
        ?: getApplication<SobrouApplication>().database.dao().primaryAccount()

    fun schedule(cents: Long, category: Long, day: Long, note: String, mode: Int, count: Int, end: Long?) {
        if (original != null) return
        val plans = com.sobrou.app.data.repository.Plans(getApplication<SobrouApplication>().database)
        submit(null, pending = mode != 5) {
            val accountId = selectedAccount()
            if (mode == 5) plans.installments(cents, count, category, day, note, accountId)
            else plans.change(null, com.sobrou.app.data.local.Schedule(cents, category, day, mode, note.trim().ifEmpty { null }, end, accountId = accountId))
        }
    }

    fun save(
        cents: Long,
        category: Long,
        day: Long,
        note: String,
    ) {
        if (cents <= 0) return
        val item = original
        submit(null) {
            val accountId = selectedAccount()
            if (item == null) {
                repository.add(cents, category, day, note, accountId)
            } else {
                repository.edit(item, cents, category, day, note, accountId)
            }
        }
    }

    private var copying = false
    private var lastCopyAt: Long? = null

    fun duplicate(item: ExpenseEntity) {
        val now = android.os.SystemClock.elapsedRealtime()
        if (visible || copying || lastCopyAt?.let { now - it < 700L } == true) return
        copying = true
        lastCopyAt = now
        viewModelScope.launch {
            try {
                queue.add(Notice(duplicate = repository.duplicate(item)))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                queue.add(Notice(failed = true))
            } finally {
                copying = false
            }
        }
    }

    fun delete() {
        val item = original ?: return
        submit(item) { repository.delete(item) }
    }

    private fun submit(
        deleted: ExpenseEntity?,
        pending: Boolean = false,
        action: suspend () -> Unit,
    ) {
        if (!visible || (state.value == SaveState.Saving)) return
        state.value = SaveState.Saving
        viewModelScope.launch {
            try {
                action()
                visible = false
                state.value = SaveState.Idle
                queue.add(Notice(deleted, pending = pending))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                state.value = if (deleted == null) SaveState.Failed else SaveState.DeleteFailed
            }
        }
    }

    fun finishNotice(
        message: Notice,
        undo: Boolean,
    ) {
        if (notice !== message) return
        queue.removeAt(0)
        val item = message.deleted ?: message.duplicate ?: return
        if (undo) {
            viewModelScope.launch {
                try {
                    if (message.duplicate != null) repository.delete(item) else repository.restore(item)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    if (message.duplicate != null) {
                        queue.add(Notice(duplicate = item, restoreFailed = true))
                    } else {
                        queue.add(Notice(item, restoreFailed = true))
                    }
                }
            }
        }
    }
}
