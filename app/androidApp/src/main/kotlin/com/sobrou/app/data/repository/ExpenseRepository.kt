package com.sobrou.app.data.repository

import androidx.room.withTransaction
import com.sobrou.app.data.local.ExpenseEntity
import com.sobrou.app.data.local.SobrouDatabase
import com.sobrou.app.domain.MonthWindow
import kotlinx.coroutines.flow.first
import java.time.LocalDate

class ExpenseRepository(
    private val database: SobrouDatabase,
) {
    private val dao = database.dao()

    private fun cleanNote(note: String): String? {
        require(note.length <= 500)
        return note.trim().ifEmpty { null }
    }

    val categories = dao.categories()

    suspend fun add(
        cents: Long,
        category: Long,
        day: Long,
        note: String,
        accountId: Long = com.sobrou.app.data.local.MAIN_ACCOUNT_ID,
    ): Long = insert(ExpenseEntity(cents, category, day, cleanNote(note), accountId = accountId))

    suspend fun duplicate(original: ExpenseEntity, today: LocalDate = LocalDate.now()): ExpenseEntity =
        database.withTransaction {
            check(dao.expenseById(original.id) == original)
            check(dao.activeAccount(original.accountId))
            val copy = ExpenseEntity(original.amountCents, original.categoryId, today.toEpochDay(), original.note, accountId = original.accountId)
            checkTotal(copy)
            copy.copy(id = dao.insert(copy))
        }

    suspend fun edit(
        original: ExpenseEntity,
        cents: Long,
        category: Long,
        day: Long,
        note: String,
        accountId: Long = original.accountId,
    ) {
        val updated =
            original.copy(
                accountId = accountId,
                amountCents = cents,
                categoryId = category,
                dateEpochDay = day,
                note = if (note == original.note) original.note else cleanNote(note),
            )
        database.withTransaction {
            check(dao.expenseById(original.id) == original)
            if (original.accountId != updated.accountId) check(dao.activeAccount(updated.accountId))
            checkTotal(updated)
            check(dao.update(updated) == 1)
        }
    }

    suspend fun delete(expense: ExpenseEntity) {
        database.withTransaction {
            check(dao.expenseById(expense.id) == expense)
            check(dao.delete(expense) == 1)
        }
    }

    suspend fun restore(expense: ExpenseEntity) = insert(expense)

    private suspend fun insert(expense: ExpenseEntity): Long =
        database.withTransaction {
            if (expense.id == 0L) check(dao.activeAccount(expense.accountId))
            checkTotal(expense)
            dao.insert(expense)
        }

    private suspend fun checkTotal(expense: ExpenseEntity) {
        val month = MonthWindow(LocalDate.ofEpochDay(expense.dateEpochDay))
        // Na edição, o novo valor substitui o anterior.
        var total = expense.amountCents
        for (row in dao.expenses(month.startDay, month.endExclusive).first()) {
            if (row.id != expense.id) total = Math.addExact(total, row.amountCents)
        }
    }
}
