package com.sobrou.app.data.repository

import androidx.room.withTransaction
import com.sobrou.app.data.local.ExpenseEntity
import com.sobrou.app.data.local.SobrouDatabase
import com.sobrou.app.domain.MonthWindow
import java.time.LocalDate
import kotlinx.coroutines.flow.first

class ExpenseRepository(private val database: SobrouDatabase) {
    private val dao = database.dao()
    private fun cleanNote(note: String): String? {
        require(note.length <= 500)
        return note.trim().ifEmpty { null }
    }

    val categories = dao.categories()

    suspend fun add(cents: Long, category: Long, day: Long, note: String): Long =
        insert(ExpenseEntity(cents, category, day, cleanNote(note)))

    suspend fun edit(original: ExpenseEntity, cents: Long, category: Long, day: Long, note: String) {
        val updated = original.copy(
            amountCents = cents, categoryId = category, dateEpochDay = day,
            note = if (note == original.note) original.note else cleanNote(note)
        )
        database.withTransaction {
            checkTotal(updated)
            check(dao.update(updated) == 1)
        }
    }

    suspend fun delete(expense: ExpenseEntity) {
        check(dao.delete(expense) == 1)
    }

    suspend fun restore(expense: ExpenseEntity) = insert(expense)

    private suspend fun insert(expense: ExpenseEntity): Long = database.withTransaction {
        checkTotal(expense)
        dao.insert(expense)
    }

    private suspend fun checkTotal(expense: ExpenseEntity) {
        val month = MonthWindow(LocalDate.ofEpochDay(expense.dateEpochDay))
        // Na edição, o novo valor substitui o anterior.
        dao.expenses(month.startDay, month.endExclusive).first()
            .filterNot { it.id == expense.id }
            .fold(expense.amountCents) { total, item -> Math.addExact(total, item.amountCents) }
    }
}
