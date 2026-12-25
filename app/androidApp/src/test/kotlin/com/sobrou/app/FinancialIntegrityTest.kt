package com.sobrou.app

import androidx.room.Room
import com.sobrou.app.data.local.*
import com.sobrou.app.data.repository.ExpenseRepository
import com.sobrou.app.domain.*
import com.sobrou.app.ui.expenses.observeHistory
import com.sobrou.app.ui.home.*
import com.sobrou.app.ui.summary.observeSummary
import com.sobrou.app.util.MoneyFormatter
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth
import kotlin.random.Random
import kotlin.test.*
import kotlin.time.Duration.Companion.seconds

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = TestApplication::class)
class FinancialIntegrityTest {
    private fun isolated(block: suspend (SobrouDao, ExpenseRepository) -> Unit) =
        runBlocking {
            val db =
                Room
                    .inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), SobrouDatabase::class.java)
                    .addCallback(SobrouDatabase.seedCategories)
                    .build()
            try {
                withTimeout(30.seconds) { block(db.dao(), ExpenseRepository(db)) }
            } finally {
                db.close()
            }
        }

    @Test fun accountsAndRecurringIncomeIntegrity() = isolated { dao, expenses ->
        assertEquals(AccountEntity(id = MAIN_ACCOUNT_ID), dao.accounts().first().single())
        val wallet = dao.insertAccount(AccountEntity("Carteira", initialCents = -100))
        val id = expenses.add(999, 1, 20000, "Café", wallet)
        assertEquals(wallet, expenses.duplicate(requireNotNull(dao.expenseById(id))).accountId)
        val rule = dao.insertIncomeRule(IncomeRuleEntity(wallet, "Salário", 150000, 20000, IncomeFrequency.MONTHLY, true))
        val salary = IncomeEntity(wallet, "Salário", 150000, 20000, true, rule, 20000)
        dao.insertIncome(salary)
        assertFailsWith<android.database.sqlite.SQLiteConstraintException> {
            dao.insertIncome(salary.copy(dateEpochDay = 20001))
        }
        dao.insertIncome(salary.copy(dueDay = 20031, dateEpochDay = 20031))
        assertFailsWith<IllegalArgumentException> { TransferEntity(wallet, wallet, 50, 20000) }
        assertFailsWith<android.database.sqlite.SQLiteConstraintException> {
            dao.insertTransfer(TransferEntity(wallet, 99999, 50, 20000))
        }
        dao.insertTransfer(TransferEntity(wallet, MAIN_ACCOUNT_ID, 50, 20000))
        assertEquals(2, dao.ledger().size)
    }

    @Test fun exactAmountsAcrossTenThousandCases() {
        val random = Random(1511)
        repeat(10000) {
            val date = LocalDate.ofEpochDay(random.nextLong(11000, 40000))
            val limit = random.nextLong(1, Long.MAX_VALUE)
            val spent = random.nextLong(1, Long.MAX_VALUE)
            val result = BudgetCalculator.calculate(MonthWindow(date), limit, listOf(spent))
            val balance = limit - spent
            val days = date.withDayOfMonth(1).plusMonths(1).toEpochDay() - date.toEpochDay()
            assertEquals(balance, result.remainingCents)
            assertEquals(balance.coerceAtLeast(0L) / days, result.dailyCents)
            val expected =
                when {
                    spent > limit -> BudgetStatus.Over
                    spent.toBigDecimal() > limit.toBigDecimal().multiply("0.70".toBigDecimal()) -> BudgetStatus.Near
                    else -> BudgetStatus.Within
                }
            assertEquals(expected, result.status)
            assertEquals(spent, MoneyFormatter.parseDigits(MoneyFormatter.format(spent).filter { c -> c.isDigit() }))
        }
    }

    @Test fun simultaneousEntriesKeepAllThreeScreensConsistent() =
        isolated { dao, repo ->
            val date = LocalDate.of(2028, 2, 29)
            val month = YearMonth.from(date)
            dao.saveBudget(MonthlyBudgetEntity(month.toString(), 20000L))
            val ids =
                coroutineScope {
                    (1L..100L)
                        .map { i ->
                            async(Dispatchers.Default) { repo.add(i, (i % 8) + 1, date.toEpochDay() - (i % 29), "Item $i") }
                        }.awaitAll()
                }
            assertEquals(100, ids.distinct().size)
            val history = observeHistory(dao, month, null).first()
            val summary = observeSummary(dao, month).first()
            val home = observeHome(dao, date).first() as HomeState.Ready
            assertEquals(5050L, history.total)
            assertEquals(100, history.days.sumOf { it.entries.size })
            assertEquals(29, history.days.size)
            assertEquals(8, summary.rows.size)
            assertEquals(history.total, summary.total)
            assertEquals(summary.total, home.summary.spentCents)
            assertEquals(14950L, home.summary.remainingCents)
            for (row in summary.rows) {
                assertEquals(row.category.cents, observeHistory(dao, month, row.category.id).first().total)
            }
        }

    @Test fun simultaneousWritesRespectMonthlyMaximum() =
        isolated { dao, repo ->
            repo.add(Long.MAX_VALUE - 1, 1, 100, "")
            val accepted =
                coroutineScope {
                    List(2) {
                        async(Dispatchers.Default) {
                            try {
                                repo.add(1, 2, 100, "")
                                true
                            } catch (_: ArithmeticException) {
                                false
                            }
                        }
                    }.awaitAll()
                }
            assertEquals(1, accepted.count { it })
            assertEquals(Long.MAX_VALUE, dao.expenses(100, 101).first().sumOf { it.amountCents })
        }
}
