package com.sobrou.app

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.sobrou.app.data.local.*
import com.sobrou.app.data.preferences.*
import com.sobrou.app.data.repository.BudgetRepository
import com.sobrou.app.data.repository.ExpenseRepository
import com.sobrou.app.ui.expenses.DayRange
import com.sobrou.app.ui.expenses.observeHistory
import kotlinx.coroutines.flow.flowOf
import com.sobrou.app.ui.home.HomeState
import com.sobrou.app.ui.home.observeHome
import com.sobrou.app.ui.summary.observeSummary
import com.sobrou.app.ui.summary.summarize
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = TestApplication::class)
class StorageTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Test fun currencyAndFavoritesKeepOriginalAmounts() = runBlocking {
        val db = testDatabase(context)
        try {
            val preferences = UserPreferences(context)
            val dao = db.dao()
            val category = CategoryEntity(9, "Curso", "2", "3", 9)
            dao.insertCategory(category)
            assertEquals(category, dao.categories().first().last())
            val repo = ExpenseRepository(db)
            val id = repo.add(1250, 9, LocalDate.now().toEpochDay(), "Livro")
            preferences.toggleFavorite(id)
            val original = dao.favorites(preferences.favorites.first()).first().single()
            for (code in UserPreferences.currencies) {
                preferences.setCurrency(code)
                assertEquals(code, preferences.currency.first())
                assertEquals(original, dao.expenseById(id))
                val formatted = com.sobrou.app.util.money(original.amountCents, java.util.Locale.US, code)
                assertTrue(formatted.contains("12.50"))
                assertTrue(formatted.contains(java.util.Currency.getInstance(code).getSymbol(java.util.Locale.US)))
            }
            assertTrue(runCatching { preferences.setCurrency("invalid") }.isFailure)
            repo.delete(original)
            assertTrue(dao.favorites(listOf(id)).first().isEmpty())
            repo.restore(original)
            assertEquals(original, dao.favorites(listOf(id)).first().single())
            preferences.toggleFavorite(id)
            assertFalse(id in preferences.favorites.first())
        } finally {
            db.close()
        }
    }

    @Test fun duplicateIsIndependentAndUndoChecksChanges() = runBlocking {
        val db = testDatabase(context)
        try {
            val repo = ExpenseRepository(db)
            val today = LocalDate.of(2027, 1, 1)
            val id = repo.add(1234, 1, today.minusDays(1).toEpochDay(), "Café")
            val original = requireNotNull(db.dao().expenseById(id))
            val copy = repo.duplicate(original, today)
            assertNotEquals(id, copy.id)
            assertEquals(original.copy(id = copy.id, createdAt = copy.createdAt, dateEpochDay = today.toEpochDay()), copy)
            val summary = observeSummary(db.dao(), YearMonth.from(today)).first()
            assertEquals(1234L, summary.comparisons.single().previousCents)
            assertEquals(1234L, summary.total)
            repo.delete(copy)
            assertNull(db.dao().expenseById(copy.id))
            assertEquals(original, db.dao().expenseById(id))
            repo.edit(original, 1, 1, original.dateEpochDay, "")
            assertTrue(runCatching { repo.duplicate(original, today) }.isFailure)
            val noNote = repo.duplicate(requireNotNull(db.dao().expenseById(id)), today)
            assertNull(noNote.note)
            repo.edit(noNote, 2, 1, noNote.dateEpochDay, "")
            assertTrue(runCatching { repo.delete(noNote) }.isFailure)
            assertEquals(2L, db.dao().expenseById(noNote.id)?.amountCents)
        } finally {
            db.close()
        }
    }

    @Test fun copyCannotOverflowMonth() = runBlocking {
        val db = testDatabase(context)
        try {
            val repo = ExpenseRepository(db)
            val today = LocalDate.now()
            val id = repo.add(Long.MAX_VALUE, 1, today.toEpochDay(), "")
            val original = requireNotNull(db.dao().expenseById(id))
            assertTrue(runCatching { repo.duplicate(original, today) }.exceptionOrNull() is ArithmeticException)
            assertEquals(Long.MAX_VALUE, observeSummary(db.dao(), YearMonth.from(today)).first().total)
        } finally {
            db.close()
        }
    }

    @Before
    fun clearTestPreferences() {
        runBlocking { context.applicationContext.settings.edit { it.clear() } }
    }

    @Test
    fun setupSurvivesReopeningAndNewMonth() =
        runBlocking {
            val december = YearMonth.of(2026, 12)
            val january = december.plusMonths(1)
            val settings = UserPreferences(context)
            val db = testDatabase(context)
            try {
                val budgets = BudgetRepository(db.dao(), settings)
                assertNull(budgets.limit(december))
                kotlin.test.assertFailsWith<IllegalArgumentException> { budgets.save(december, 0L) }
                assertNull(budgets.limit(december))
                budgets.save(december, 125000L)
                assertTrue(settings.setupComplete.first())
            } finally {
                db.close()
            }
            val reopened = testDatabase(context)
            try {
                val budgets = BudgetRepository(reopened.dao(), settings)
                assertEquals(125000L, budgets.limit(december))
                assertNull(budgets.limit(january))
                budgets.save(january, 2590L)
                assertEquals(2590L, budgets.limit(january))
                assertEquals(125000L, budgets.limit(december))
            } finally {
                reopened.close()
            }
        }

    @Test
    fun registerExpenseAndCheckBalance() =
        runBlocking {
            val db = testDatabase(context)
            try {
                val repository = ExpenseRepository(db)
                val date = LocalDate.of(2027, 3, 12)
                val day = date.toEpochDay()
                db.dao().saveBudget(MonthlyBudgetEntity("2027-03", 10000))
                repository.add(2590, 1, day, "  Almoço  ")
                val home = observeHome(db.dao(), date).first() as HomeState.Ready
                assertEquals(7410L, home.summary.remainingCents)
                assertEquals("Alimentação", home.recent.single().category)
                assertEquals(
                    "Almoço",
                    db
                        .dao()
                        .expenses(day, day + 1)
                        .first()
                        .single()
                        .note,
                )
                repository.add(100, 2, day - 1, "  ")
                assertNull(
                    db
                        .dao()
                        .expenses(day - 1, day)
                        .first()
                        .single()
                        .note,
                )
                kotlin.test.assertFailsWith<IllegalArgumentException> { repository.add(0, 1, day, "") }
                kotlin.test.assertFailsWith<ArithmeticException> { repository.add(Long.MAX_VALUE, 1, day, "") }
                assertEquals(
                    2,
                    db
                        .dao()
                        .expenses(day - 1, day + 1)
                        .first()
                        .size,
                )
            } finally {
                db.close()
            }
        }

    @Test
    fun moveDeleteAndUndoExpense() =
        runBlocking {
            val db = testDatabase(context)
            try {
                val dao = db.dao()
                val repo = ExpenseRepository(db)
                val march = YearMonth.of(2027, 3)
                val april = march.plusMonths(1)
                val date = april.atDay(1)
                dao.saveBudget(MonthlyBudgetEntity(april.toString(), 10000))
                repo.add(2590, 1, date.minusDays(1).toEpochDay(), "Almoço")
                val old =
                    observeHistory(dao, march, null)
                        .first()
                        .days
                        .single()
                        .entries
                        .single()
                repo.edit(old, 3300, 2, date.toEpochDay(), "  Feira  ")
                assertEquals(0L, observeHistory(dao, march, null).first().total)
                val query = observeHistory(dao, april, 2)
                val edited =
                    query
                        .first()
                        .days
                        .single()
                        .entries
                        .single()
                assertEquals(old.copy(amountCents = 3300, categoryId = 2, dateEpochDay = date.toEpochDay(), note = "Feira"), edited)
                val home = observeHome(dao, date)
                assertEquals(6700L, (home.first() as HomeState.Ready).summary.remainingCents)
                repo.delete(edited)
                assertTrue(query.first().days.isEmpty())
                assertEquals(10000L, (home.first() as HomeState.Ready).summary.remainingCents)
                repo.restore(edited)
                assertEquals(
                    edited,
                    query
                        .first()
                        .days
                        .single()
                        .entries
                        .single(),
                )
                assertEquals(6700L, (home.first() as HomeState.Ready).summary.remainingCents)
                repo.edit(edited, Long.MAX_VALUE, 2, date.toEpochDay(), "")
                assertEquals(Long.MAX_VALUE, query.first().total)
            } finally {
                db.close()
            }
        }

    @Test
    fun summaryByCategory() =
        runBlocking {
            val db = testDatabase(context)
            try {
                val dao = db.dao()
                val repo = ExpenseRepository(db)
                val month = YearMonth.of(2028, 2)
                val query = observeSummary(dao, month)
                val day = month.atEndOfMonth().toEpochDay()
                repo.add(999, 3, day + 1, "")
                assertTrue(query.first().rows.isEmpty())
                repo.add(1000, 2, day, "")
                repo.add(2000, 2, day - 1, "")
                repo.add(5000, 1, day, "")
                val result = query.first()
                assertEquals(8000L, result.total)
                assertEquals(listOf("Alimentação", "Mercado"), result.rows.map { it.category.name })
                assertEquals(listOf("62,5%", "37,5%"), result.rows.map { it.percentage })
                val item = dao.expenses(day, day + 1, 1).first().single()
                repo.edit(item, 3000, 2, day, "")
                assertEquals(
                    "100%",
                    query
                        .first()
                        .rows
                        .single()
                        .percentage,
                )
                val changed = dao.expenses(day, day + 1).first().first { it.id == item.id }
                repo.delete(changed)
                assertEquals(3000L, query.first().total)
                repo.restore(changed)
                assertEquals(6000L, query.first().total)
            } finally {
                db.close()
            }
        }

    @Test
    fun summaryPrecision() {
        val large = summarize(listOf(CategoryTotal(1, "A", Long.MAX_VALUE - 1), CategoryTotal(2, "B", 1)))
        assertEquals(Long.MAX_VALUE, large.total)
        assertEquals("> 99,9%", large.rows.first().percentage)
        assertEquals("< 0,1%", large.rows.last().percentage)
        assertEquals(0L, summarize(emptyList()).total)
        val third = summarize(listOf(CategoryTotal(1, "A", 2), CategoryTotal(2, "B", 1)))
        assertEquals(listOf("66,7%", "33,3%"), third.rows.map { it.percentage })
    }

    @Test
    fun historyByDayAndCategory() =
        runBlocking {
            val db = testDatabase(context)
            try {
                val dao = db.dao()
                val month = YearMonth.of(2028, 2)
                val last = month.atEndOfMonth().toEpochDay()
                dao.insert(ExpenseEntity(700, 1, last - 1))
                dao.insert(ExpenseEntity(100, 1, last, "Café", createdAt = 1))
                dao.insert(ExpenseEntity(250, 2, last, createdAt = 2))
                dao.insert(ExpenseEntity(900, 2, last + 1))
                val all = observeHistory(dao, month, null).first()
                assertEquals(1050L, all.total)
                assertEquals(listOf(last, last - 1), all.days.map { it.day })
                assertEquals(listOf(350L, 700L), all.days.map { it.total })
                assertEquals(
                    listOf(250L, 100L),
                    all.days
                        .first()
                        .entries
                        .map { it.amountCents },
                )
                val filtered = observeHistory(dao, month, 1).first()
                assertEquals(800L, filtered.total)
                assertEquals(100L, filtered.days.first().total)
                assertEquals(
                    "Café",
                    filtered.days
                        .first()
                        .entries
                        .single()
                        .note,
                )
                assertTrue(observeHistory(dao, month, 3).first().days.isEmpty())
                assertEquals(900L, observeHistory(dao, month.plusMonths(1), null).first().total)
            } finally {
                db.close()
            }
        }

    @Test
    fun homeSummaryAndRecentExpenses() =
        runBlocking {
            val db = testDatabase(context)
            try {
                val dao = db.dao()
                val today = LocalDate.of(2027, 3, 12)
                val home = observeHome(dao, today)
                dao.saveBudget(MonthlyBudgetEntity("2027-03", 200000))
                val empty = home.first() as HomeState.Ready
                assertTrue(empty.recent.isEmpty())
                assertEquals(10000L, empty.summary.dailyCents)
                dao.insert(ExpenseEntity(500, 1, today.minusMonths(1).toEpochDay()))
                for (i in 1L..4L) dao.insert(ExpenseEntity(i * 7500, 2, today.minusDays(4 - i).toEpochDay()))
                val result = home.first() as HomeState.Ready
                assertEquals(75000L, result.summary.spentCents)
                assertEquals(125000L, result.summary.remainingCents)
                assertEquals(6250L, result.summary.dailyCents)
                assertEquals(listOf(30000L, 22500L, 15000L), result.recent.map { it.cents })
                assertEquals("Mercado", result.recent.first().category)
            } finally {
                db.close()
            }
        }

    @Test
    fun reopenDatabase() =
        runBlocking {
            val amount = 3_000_000_001L
            val db = testDatabase(context)
            val dao = db.dao()
            assertEquals(8, dao.categories().first().size)
            dao.saveBudget(MonthlyBudgetEntity("2026-12", amount))
            val item = ExpenseEntity(2590L, 1, 100L)
            val id = dao.insert(item)
            db.close()

            val reopened = testDatabase(context)
            try {
                val saved = reopened.dao()
                assertEquals(8, saved.categories().first().size)
                assertEquals(amount, saved.budget("2026-12").first()?.limitCents)
                assertNull(saved.budget("2027-01").first())
                val row = saved.expenses(100, 101, 1).first().single()
                assertEquals(item.copy(id = id), row)
                assertTrue(saved.expenses(99, 100).first().isEmpty())
                assertTrue(saved.expenses(100, 101, 2).first().isEmpty())
                val edited = row.copy(amountCents = 1990L, note = "Almoço")
                saved.update(edited)
                assertEquals(edited, saved.expenses(100, 101).first().single())
                saved.delete(edited)
                assertTrue(saved.expenses(100, 101).first().isEmpty())
                saved.insert(edited)
                assertEquals(edited, saved.expenses(100, 101).first().single())
            } finally {
                reopened.close()
            }
        }

    @Test
    fun updateOnlyCurrentBudgetAndReopen() =
        runBlocking {
            val month = YearMonth.of(2027, 3)
            val settings = UserPreferences(context)
            val db = testDatabase(context)
            try {
                val repo = BudgetRepository(db.dao(), settings)
                repo.save(month.minusMonths(1), 30000L)
                repo.save(month, 20000L)
                db.dao().insert(ExpenseEntity(2590, 1, month.atDay(1).toEpochDay()))
                repo.save(month, 15000L)
                kotlin.test.assertFailsWith<IllegalArgumentException> { repo.save(month, 0) }
                val home = observeHome(db.dao(), month.atDay(2)).first() as HomeState.Ready
                assertEquals(12410L, home.summary.remainingCents)
                assertEquals(2590L, home.summary.spentCents)
            } finally {
                db.close()
            }
            val reopened = testDatabase(context)
            try {
                val repo = BudgetRepository(reopened.dao(), settings)
                assertEquals(15000L, repo.limit(month))
                assertEquals(30000L, repo.limit(month.minusMonths(1)))
            } finally {
                reopened.close()
            }
        }

    @Test
    fun preferences() =
        runBlocking {
            val settings = UserPreferences(context)
            assertEquals(ThemeMode.SYSTEM, settings.theme.first())
            assertFalse(settings.setupComplete.first())
            settings.setLock(enabled = true)
            settings.setBalanceHidden(hidden = true)
            settings.setTheme(ThemeMode.DARK)
            settings.finishSetup()
            val restored = UserPreferences(context)
            assertEquals(ThemeMode.DARK, restored.theme.first())
            assertTrue(restored.setupComplete.first())
            assertTrue(restored.lockEnabled.first())
            assertTrue(restored.balanceHidden.first())
            for (mode in ThemeMode.entries) {
                restored.setTheme(mode)
                assertEquals(mode, UserPreferences(context).theme.first())
            }
        }

    @Test fun combinedFiltersAndStaleEdits() = runBlocking {
        val db = testDatabase(context)
        try {
            val dao = db.dao()
            val repo = ExpenseRepository(db)
            val first = LocalDate.of(2024, 12, 31).toEpochDay()
            val range = DayRange(first, first + 1)
            repo.add(1, 1, first - 1, "Café")
            repo.add(20, 1, first, "CAFÉ 100%")
            repo.add(30, 1, first + 1, "cafe")
            repo.add(40, 2, first + 1, "Café")
            repo.add(50, 1, first + 1, "")
            repo.add(60, 1, first + 2, "Café")
            suspend fun find(term: String) = observeHistory(dao, range, 1L, flowOf(term)).first()
            val result = find(" cafe ")
            assertEquals(2, result.count)
            assertEquals(50L, result.total)
            assertEquals(listOf(first + 1, first), result.days.map { it.day })
            assertEquals(20L, find("%").total)
            assertEquals(0, find("_").count)
            assertEquals(100L, find(" ").total)
            val old = result.days.first().entries.single()
            repo.edit(old, 99, 1, first, "Chá")
            kotlin.test.assertFailsWith<IllegalStateException> { repo.edit(old, 88, 1, first, "") }
            kotlin.test.assertFailsWith<IllegalStateException> { repo.delete(old) }
            assertEquals(99L, find("cha").total)
            assertEquals(20L, find("café").total)
        } finally {
            db.close()
        }
    }

    @Test fun multipleMonthsKeepExactCents() = runBlocking {
        val db = testDatabase(context)
        try {
            val repo = ExpenseRepository(db)
            repo.add(Long.MAX_VALUE, 1, 0, "")
            repo.add(1, 1, 31, "")
            val result = observeHistory(db.dao(), DayRange(0, 31), null, flowOf("")).first()
            assertEquals("9223372036854775808", result.exactTotal.toString())
        } finally {
            db.close()
        }
    }

    @Test fun appearanceDefaultsAndUnknownValuesKeepPrivacySettings() = runBlocking {
        val prefs = UserPreferences(context)
        assertEquals(LimitView.BAR, prefs.limitView.first())
        assertEquals(Palette.GREEN, prefs.palette.first())
        prefs.setLock(enabled = true)
        prefs.setBalanceHidden(hidden = true)
        prefs.setTheme(ThemeMode.DARK)
        prefs.setPalette(Palette.VIOLET)
        prefs.setLimitView(LimitView.EXPENSE)
        val reopened = UserPreferences(context)
        assertEquals(Palette.VIOLET, reopened.palette.first())
        assertEquals(LimitView.EXPENSE, reopened.limitView.first())
        context.settings.edit {
            it[stringPreferencesKey("palette")] = "unknown"
            it[stringPreferencesKey("limit_view")] = "unknown"
        }
        assertEquals(Palette.GREEN, reopened.palette.first())
        assertEquals(LimitView.BAR, reopened.limitView.first())
        assertEquals(ThemeMode.DARK, reopened.theme.first())
        assertTrue(reopened.lockEnabled.first())
        assertTrue(reopened.balanceHidden.first())
    }

    @Test fun comparisonAcrossYearsTracksEditsAndEmptyMonths() = runBlocking {
        val db = testDatabase(context)
        try {
            val dao = db.dao()
            val january = YearMonth.of(2027, 1)
            val start = january.atDay(1).toEpochDay()
            val summary = observeSummary(dao, january)
            assertEquals(0L, summary.first().previous)
            val id = dao.insert(ExpenseEntity(100, 1, start - 1))
            dao.insert(ExpenseEntity(45, 2, start))
            dao.insert(ExpenseEntity(90, 2, start + 31))
            assertEquals(100L, summary.first().previous)
            assertEquals(45L, summary.first().total)
            assertEquals(listOf(2L), summary.first().rows.map { it.category.id })
            assertEquals(mapOf(1L to 100L, 2L to 0L), summary.first().comparisons.associate { it.category.id to it.previousCents })
            val december = observeSummary(dao, january.minusMonths(1)).first()
            assertEquals(100L, december.total)
            assertEquals(0L, december.previous)
            val expense = requireNotNull(dao.expenseById(id))
            dao.update(expense.copy(amountCents = 45))
            assertEquals(summary.first().total, summary.first().previous)
            dao.update(expense.copy(dateEpochDay = start + 1))
            val moved = summary.first()
            assertEquals(0L, moved.previous)
            assertEquals(145L, moved.total)
            assertEquals(listOf(1L, 2L), moved.rows.map { it.category.id })
            dao.delete(expense)
            assertEquals(45L, summary.first().total)
        } finally {
            db.close()
        }
    }
}
