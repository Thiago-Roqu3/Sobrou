package com.sobrou.app.data.repository

import androidx.room.withTransaction
import com.sobrou.app.data.local.*
import java.time.LocalDate
import java.time.YearMonth

internal fun parts(total: Long, count: Int): List<Long> {
    require(count in 2..360 && total >= count)
    return List(count) { total / count + if (it < total % count) 1L else 0L }
}

internal class Plans(private val db: SobrouDatabase) {
    private val dao = db.dao()
    private val expenses = ExpenseRepository(db)

    suspend fun installments(total: Long, count: Int, category: Long, day: Long, note: String, accountId: Long = MAIN_ACCOUNT_ID) =
        db.withTransaction {
            val start = LocalDate.ofEpochDay(day)
            parts(total, count).forEachIndexed { index, value ->
                val date = start.plusMonths(index.toLong())
                require(date.year in 1..9999)
                val label = "[${index + 1}/$count] " + note.trim()
                expenses.add(value, category, date.toEpochDay(), label.trim(), accountId)
            }
        }

    suspend fun change(original: Schedule?, next: Schedule?) {
        db.withTransaction {
            if (original != null) check(dao.plan(original.id) == original)
            if (next == null) {
                check(dao.cancel(requireNotNull(original)) == 1)
            } else {
                if (!next.paused) check(dao.activeAccount(next.accountId))
                require(next.note.orEmpty().length <= 500 && next.date().year in 1..9999)
                require(next.untilDay == null || next.date().toEpochDay() <= next.untilDay)
                if (original == null) dao.schedule(next) else check(dao.updatePlan(next) == 1)
            }
        }
    }

    suspend fun confirm(plan: Schedule, today: LocalDate = LocalDate.now()) {
        db.withTransaction {
            check(dao.plan(plan.id) == plan && !plan.paused && !plan.date().isAfter(today))
            val day = plan.date().toEpochDay()
            check(plan.untilDay == null || day <= plan.untilDay)
            expenses.add(plan.cents, plan.category, day, plan.note.orEmpty(), plan.accountId)
            val next = plan.copy(occurrence = Math.addExact(plan.occurrence, 1))
            if (next.date().year > 9999 || (plan.untilDay != null && next.date().toEpochDay() > plan.untilDay)) {
                check(dao.cancel(plan) == 1)
            } else check(dao.updatePlan(next) == 1)
        }
    }
}

internal fun Schedule.days(month: YearMonth): List<Long> {
    if (paused) return emptyList()
    val first = month.atDay(1)
    val start = LocalDate.ofEpochDay(anchor)
    val estimate = when (frequency) {
        1 -> first.toEpochDay() - anchor
        2 -> (first.toEpochDay() - anchor) / 7
        3 -> java.time.temporal.ChronoUnit.MONTHS.between(YearMonth.from(start), month)
        else -> (month.year - start.year).toLong()
    }
    var i = maxOf(occurrence, estimate.toInt())
    return buildList {
        while (true) {
            val date = date(i++)
            if (date > month.atEndOfMonth() || (untilDay != null && date.toEpochDay() > untilDay)) break
            if (date >= first) add(date.toEpochDay())
        }
    }
}
