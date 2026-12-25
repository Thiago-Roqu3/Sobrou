package com.sobrou.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.datastore.preferences.core.edit
import com.sobrou.app.data.preferences.settings
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sobrou.app.data.repository.BudgetRepository
import com.sobrou.app.data.preferences.ThemeMode
import com.sobrou.app.util.money
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class HistoryJourneyTest {
    @org.junit.Before fun prepareExistingUser() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        if (context.packageName.endsWith(".isolatedtests")) runBlocking {
            context.settings.edit { it[androidx.datastore.preferences.core.booleanPreferencesKey("asked_notifications")] = true }
        }
    }

    @get:Rule val compose = createEmptyComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun label(id: Int) = context.getString(id)

    private fun awaitNode(matcher: SemanticsMatcher, timeout: Long = 12000) {
        compose.waitUntil(timeout) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun createPersonalizedPrimaryAccount() {
        assumeTrue(context.packageName.endsWith(".isolatedtests"))
        val app = context.applicationContext as SobrouApplication
        val dao = app.database.dao()
        val marker = "Wallet-" + System.nanoTime()
        val backup = runBlocking {
            app.preferences.setLock(false)
            app.preferences.setBalanceHidden(false)
            BudgetRepository(dao, app.preferences).save(YearMonth.now(), 10000)
            com.sobrou.app.data.backup.Archive.snapshot(app)
        }
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                val manage = hasText(label(R.string.fin_manage)) and hasClickAction()
                awaitNode(manage)
                compose.onNode(manage).performScrollTo().performClick()
                val add = hasText("+ " + label(R.string.fin_account))
                awaitNode(add)
                compose.onNode(add).performClick()
                val name = hasSetTextAction() and hasText(label(R.string.fin_name))
                awaitNode(name)
                compose.onNode(name).performTextReplacement(marker)
                compose.onNode(hasSetTextAction() and hasText(label(R.string.fin_initial))).performTextReplacement("8765")
                val labels = context.resources.getStringArray(R.array.account_options)
                for (i in listOf(2, 13, 6)) {
                    compose.onNode(hasText(labels[i]) and hasClickAction()).performScrollTo().performClick()
                }
                compose.onNodeWithText(label(R.string.save_changes)).performClick()
                compose.waitUntil(12000) { runBlocking { dao.accounts().first().any { it.name == marker } } }
                val saved = runBlocking { dao.accounts().first().single { it.name == marker } }
                assertEquals(8765L, saved.initialCents)
                assertEquals("purple", saved.colorKey)
                assertEquals("savings", saved.kind)
                assertEquals(saved.id, runBlocking { dao.primaryAccount() })
            }
        } finally {
            runBlocking { com.sobrou.app.data.backup.Archive.restore(app, backup) }
        }
    }

    @Test fun addSalaryAndOpenCashFlow() {
        assumeTrue(context.packageName.endsWith(".isolatedtests"))
        val app = context.applicationContext as SobrouApplication
        val dao = app.database.dao()
        val marker = "Salary-" + System.nanoTime()
        val backup = runBlocking {
            app.preferences.setLock(false)
            app.preferences.setBalanceHidden(false)
            BudgetRepository(dao, app.preferences).save(YearMonth.now(), 10000)
            com.sobrou.app.data.backup.Archive.snapshot(app)
        }
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                val manage = hasText(label(R.string.fin_manage)) and hasClickAction()
                awaitNode(manage)
                compose.onNode(manage).performScrollTo().performClick()
                val add = hasText("+ " + label(R.string.fin_income))
                awaitNode(add)
                compose.onNode(add).performClick()
                val source = hasSetTextAction() and hasText(label(R.string.fin_source))
                awaitNode(source)
                compose.onNode(source).performTextReplacement(marker)
                compose.onNode(hasSetTextAction() and hasText(label(R.string.fin_amount))).performTextReplacement("12345")
                compose.onNodeWithText(label(R.string.monthly)).performScrollTo().performClick()
                compose.onNodeWithText(label(R.string.save_changes)).performClick()
                compose.waitUntil(12000) { runBlocking { dao.incomes().any { it.title == marker } } }
                assertEquals(12345L, runBlocking { dao.incomes().single { it.title == marker }.amountCents })
                fun ledgerAction(id: Int) {
                    val action = hasText(label(id)) and hasClickAction()
                    awaitNode(hasScrollToIndexAction())
                    compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(action)
                    compose.onNode(action).assertIsDisplayed().performClick()
                }
                ledgerAction(R.string.fin_edit)
                awaitNode(source)
                compose.onNode(hasSetTextAction() and hasText(label(R.string.fin_amount))).performTextReplacement("23456")
                compose.onNodeWithText(label(R.string.save_changes)).performClick()
                compose.waitUntil(12000) { runBlocking { dao.incomes().any { it.title == marker && it.amountCents == 23456L } } }
                ledgerAction(R.string.fin_delete)
                awaitNode(hasText(label(R.string.undo_delete)))
                assertEquals(0, runBlocking { dao.incomes().count { it.title == marker } })
                compose.onNodeWithText(label(R.string.undo_delete)).performClick()
                compose.waitUntil(12000) { runBlocking { dao.incomes().any { it.title == marker && it.amountCents == 23456L } } }
                val ok = hasText(label(android.R.string.ok))
                awaitNode(ok)
                compose.onNode(ok).performClick()
                val tab = (hasText(label(R.string.summary)) or hasContentDescription(label(R.string.summary))) and hasClickAction()
                awaitNode(tab)
                compose.onNode(tab).performClick()
                val chart = hasText(label(R.string.fin_net), substring = true)
                awaitNode(chart)
                compose.onNode(chart).performScrollTo().assertIsDisplayed()
            }
        } finally {
            runBlocking { com.sobrou.app.data.backup.Archive.restore(app, backup) }
        }
    }

    @Test fun calendarConfirmsOnceAndKeepsNextMonthPending() {
        assumeTrue(context.packageName.endsWith(".isolatedtests"))
        val app = context.applicationContext as SobrouApplication
        val dao = app.database.dao()
        val today = LocalDate.now()
        val note = "Plan-" + System.nanoTime()
        fun rows() = runBlocking { dao.ledger().filter { it.note == note } }
        runBlocking {
            app.preferences.setLock(false)
            BudgetRepository(dao, app.preferences).save(YearMonth.now(), 10000)
        }
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                val plus = hasContentDescription(label(R.string.add_expense))
                awaitNode(plus)
                compose.onNode(plus).performClick()
                val value = hasSetTextAction() and hasText(label(R.string.expense_value))
                awaitNode(value)
                compose.onNode(value).performTextReplacement("1234")
                compose.onNode(hasText(label(R.string.cat_food)) and isNotSelected()).performScrollTo().performClick()
                val memo = hasSetTextAction() and hasText(label(R.string.note))
                awaitNode(memo)
                compose.onNode(memo).performScrollTo().performTextReplacement(note)
                compose.onNodeWithText(label(R.string.once)).performScrollTo().performClick()
                awaitNode(hasText(label(R.string.monthly)))
                compose.onNodeWithText(label(R.string.monthly)).performClick()
                compose.onNodeWithText(label(R.string.save_expense)).performClick()
                compose.waitUntil(10000) { runBlocking { dao.plans().first().any { it.note == note } } }
                assertEquals(0, rows().size)
                val title = label(R.string.expenses)
                val tab = (hasText(title) or hasContentDescription(title)) and hasClickAction()
                awaitNode(tab)
                compose.onNode(tab).performClick()
                awaitNode(hasContentDescription(label(R.string.calendar)))
                compose.onNodeWithContentDescription(label(R.string.calendar)).performClick()
                val confirm = hasText(label(R.string.confirm_payment))
                awaitNode(hasScrollToIndexAction())
                compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(confirm)
                compose.onNode(confirm).performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
                compose.waitUntil(10000) { rows().size == 1 }
                assertEquals(1234L, rows().single().amountCents)
                assertEquals(today.plusMonths(1), runBlocking { dao.plans().first().single { it.note == note }.date() })
            }
        } finally {
            runBlocking {
                dao.plans().first().filter { it.note == note }.forEach { dao.cancel(it) }
                rows().forEach { dao.delete(it) }
            }
        }
    }

    @Test fun updateCanBeSkippedAcrossRecreation() {
        assumeTrue(context.packageName.endsWith(".isolatedtests"))
        val app = context.applicationContext as SobrouApplication
        val tag = "v99.0.0-beta"
        val title = context.getString(R.string.update_found, tag.drop(1))
        runBlocking {
            app.preferences.setLock(false)
            app.settings.edit {
                it[UpdateCheck.enabled] = true
                it.remove(UpdateCheck.dismissed)
                it[UpdateCheck.available] = tag
            }
        }
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                awaitNode(hasText(title))
                compose.onNodeWithText(label(R.string.skip_version)).performClick()
                compose.waitUntil(10000) { compose.onAllNodesWithText(title).fetchSemanticsNodes().isEmpty() }
                assertEquals(tag, runBlocking { app.settings.data.first()[UpdateCheck.dismissed] })
                scenario.recreate()
                awaitNode(hasContentDescription(label(R.string.add_expense)) or hasText(label(R.string.start)))
                compose.onNodeWithText(title).assertDoesNotExist()
            }
        } finally {
            runBlocking {
                app.settings.edit {
                    it.remove(UpdateCheck.available)
                    it.remove(UpdateCheck.dismissed)
                    it.remove(UpdateCheck.enabled)
                }
            }
        }
    }

    @Test fun favoriteAddsTodayAndSurvivesBackground() {
        assumeTrue(context.packageName.endsWith(".isolatedtests"))
        val app = context.applicationContext as SobrouApplication
        val dao = app.database.dao()
        val day = LocalDate.now().toEpochDay()
        val unique = "Fav-" + System.nanoTime()
        fun rows() = runBlocking { dao.expenses(day, day + 1).first().filter { it.note == unique } }
        val id = runBlocking {
            app.preferences.setLock(false)
            app.preferences.setBalanceHidden(false)
            BudgetRepository(dao, app.preferences).save(YearMonth.now(), 10000)
            dao.insert(com.sobrou.app.data.local.ExpenseEntity(1234, 2, day, unique))
        }
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                fun tab(id: Int) {
                    val title = label(id)
                    val item = (hasText(title) or hasContentDescription(title)) and hasClickAction()
                    awaitNode(item)
                    compose.onNode(item).performClick()
                }
                tab(R.string.expenses)
                awaitNode(hasSetTextAction())
                compose.onNode(hasSetTextAction()).performTextReplacement(unique)
                val add = hasContentDescription(label(R.string.fav_add))
                awaitNode(hasScrollToIndexAction())
                compose.waitForIdle()
                compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(hasText(unique) and hasClickAction() and hasSetTextAction().not())
                awaitNode(add)
                compose.onNode(add).performScrollTo().performClick()
                awaitNode(hasContentDescription(label(R.string.fav_remove)))
                scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
                scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
                awaitNode(hasContentDescription(label(R.string.fav_remove)))
                tab(R.string.home)
                val button = hasText("+ $unique", substring = true)
                awaitNode(button)
                compose.onNode(button).performScrollTo().performClick()
                awaitNode(hasText(label(R.string.copied_today)))
                assertEquals(2, rows().size)
                compose.onNodeWithText(label(R.string.undo_delete)).performClick()
                compose.waitUntil(10000) { rows().size == 1 }
            }
        } finally {
            runBlocking {
                if (id in app.preferences.favorites.first()) app.preferences.toggleFavorite(id)
                rows().forEach { dao.delete(it) }
            }
        }
    }

    @Test fun planCategoryAndRemoveLimit() {
        assumeTrue(context.packageName.endsWith(".isolatedtests"))
        val app = context.applicationContext as SobrouApplication
        val dao = app.database.dao()
        val month = YearMonth.now()
        fun cap() = runBlocking { dao.limits(month.toString()).first().find { it.categoryId == 1L } }
        val prior = cap()
        runBlocking {
            app.preferences.setLock(false)
            BudgetRepository(dao, app.preferences).save(month, 10000)
            dao.clearLimit(month.toString(), 1)
        }
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                val title = label(R.string.summary)
                val tab = (hasText(title) or hasContentDescription(title)) and hasClickAction()
                awaitNode(tab)
                compose.onNode(tab).performClick()
                awaitNode(hasText(label(R.string.forecast_title)))
                fun choose() {
                    compose.onNodeWithText(label(R.string.cap_choose)).performScrollTo().performClick()
                    val option = hasText(label(R.string.cat_food)) and hasAnyAncestor(isDialog())
                    awaitNode(option)
                    compose.onNode(option).performClick()
                    awaitNode(hasSetTextAction())
                }
                choose()
                compose.onNode(hasSetTextAction()).performTextReplacement("4521")
                compose.onNodeWithText(label(android.R.string.ok)).performClick()
                compose.waitUntil(8000) { cap()?.cents == 4521L }
                compose.waitForIdle()
                choose()
                compose.onNodeWithText(label(R.string.cap_remove)).performScrollTo().performClick()
                compose.waitUntil(8000) { cap() == null }
            }
        } finally {
            runBlocking {
                dao.clearLimit(month.toString(), 1)
                if (prior != null) dao.saveLimit(prior)
            }
        }
    }

    @Test fun duplicateOnceAndUndo() {
        assumeTrue(context.packageName.endsWith(".isolatedtests"))
        val app = context.applicationContext as SobrouApplication
        val dao = app.database.dao()
        val day = LocalDate.now().toEpochDay()
        val unique = "Teste-006-" + System.nanoTime()
        fun rows() = runBlocking { dao.expenses(day, day + 1).first().filter { it.note == unique } }
        val id = runBlocking {
            app.preferences.setLock(enabled = false)
            BudgetRepository(dao, app.preferences).save(YearMonth.now(), 10000)
            dao.insert(com.sobrou.app.data.local.ExpenseEntity(4321, 1, day, unique))
        }
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                val title = label(R.string.expenses)
                val tab = (hasText(title) or hasContentDescription(title)) and hasClickAction()
                awaitNode(tab)
                compose.onNode(tab).performClick()
                awaitNode(hasSetTextAction())
                compose.onNode(hasSetTextAction()).performTextReplacement(unique)
                awaitNode(hasScrollToIndexAction())
                val copy = hasText(label(R.string.duplicate_today))
                compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(hasText(unique) and hasClickAction() and hasSetTextAction().not())
                compose.onNode(copy).performScrollTo().performTouchInput { doubleClick() }
                awaitNode(hasText(label(R.string.copied_today)))
                assertEquals(2, rows().size)
                scenario.recreate()
                val undo = hasText(label(R.string.undo_delete))
                awaitNode(undo)
                compose.onNode(undo).performClick()
                compose.waitUntil(10000) { rows().size == 1 }
                assertEquals(id, rows().single().id)
            }
        } finally {
            rows().forEach { runBlocking { dao.delete(it) } }
        }
    }

    @Test fun changeLimitAndThemeThenReturnHome() {
        assumeTrue(context.packageName.endsWith(".isolatedtests"))
        val app = context.applicationContext as SobrouApplication
        val prefs = app.preferences
        val budgets = BudgetRepository(app.database.dao(), prefs)
        val month = YearMonth.now()
        val theme = runBlocking { prefs.theme.first() }
        val locale = context.resources.configuration.locales[0]
        fun tab(id: Int) = (hasText(label(id)) or hasContentDescription(label(id))) and hasClickAction()
        runBlocking {
            prefs.setLock(enabled = false)
            prefs.setBalanceHidden(hidden = false)
            prefs.setTheme(ThemeMode.LIGHT)
            budgets.save(month, 10000)
        }
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                awaitNode(tab(R.string.settings))
                compose.onNode(tab(R.string.settings)).performClick()
                val limit = hasText(money(10000, locale))
                awaitNode(limit)
                compose.onNode(limit).performClick()
                val save = compose.onNodeWithText(label(R.string.save_changes))
                awaitNode(hasSetTextAction())
                val field = compose.onNode(hasSetTextAction())
                field.performTextReplacement("0")
                save.assertIsNotEnabled()
                field.performTextReplacement("19999")
                save.assertIsEnabled().performClick()
                awaitNode(hasText(money(19999, locale)))
                compose.onNodeWithText(label(R.string.theme_title)).performScrollTo().performClick()
                awaitNode(hasText(label(R.string.theme_dark)))
                compose.onNodeWithText(label(R.string.theme_dark)).performClick()
                compose.waitUntil(8000) { compose.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
                compose.onNode(tab(R.string.home)).performClick()
                awaitNode(hasText(money(19999, locale), substring = true))
                scenario.recreate()
                awaitNode(hasText(money(19999, locale), substring = true))
                assertEquals(ThemeMode.DARK, runBlocking { prefs.theme.first() })
                assertEquals(19999L, runBlocking { budgets.limit(month) })
            }
        } finally {
            runBlocking {
                prefs.setTheme(theme)
                budgets.save(month, 10000)
            }
        }
    }

    @Test fun createFilterRecreateEditDeleteAndUndo() {
        assumeTrue(context.packageName.endsWith(".isolatedtests"))
        val app = context.applicationContext as SobrouApplication
        val dao = app.database.dao()
        val day = LocalDate.now().toEpochDay()
        val note = "Café teste 005"
        fun entries() = runBlocking { dao.expenses(day, day + 1).first().filter { it.note == note } }
        fun clean() = entries().forEach { runBlocking { dao.delete(it) } }
        runBlocking {
            app.preferences.setLock(enabled = false)
            BudgetRepository(dao, app.preferences).save(YearMonth.now(), 10000)
        }
        clean()
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                val add = hasContentDescription(label(R.string.add_expense))
                awaitNode(add)
                compose.onNode(add).performClick()
                val save = hasText(label(R.string.save_expense))
                awaitNode(save)
                compose.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("1234")
                compose.onNode(hasText(label(R.string.cat_food)) and isNotSelected()).performScrollTo().performClick()
                val noteField = hasSetTextAction() and hasText(label(R.string.note))
                awaitNode(noteField)
                compose.onNode(noteField).performScrollTo().performTextReplacement(note)
                compose.onNode(save).assertIsEnabled().performClick()
                compose.waitUntil(10000) { entries().size == 1 }
                assertEquals(1234L, entries().single().amountCents)
                val title = label(R.string.expenses)
                val tab = (hasText(title) or hasContentDescription(title)) and hasClickAction()
                compose.onNode(tab).performClick()
                val choose = hasText(label(R.string.choose_period))
                awaitNode(choose)
                compose.onNode(choose).performClick()
                val week = hasText(label(R.string.last_week_days))
                awaitNode(week)
                compose.onNode(week).performClick()
                awaitNode(hasSetTextAction())
                compose.onNode(hasSetTextAction()).performTextReplacement("cafe teste")
                scenario.recreate()
                awaitNode(week)
                compose.onNode(hasSetTextAction()).assertTextContains("cafe teste")
                fun openExpense() {
                    compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(hasText(note))
                    compose.onNode(hasText(note) and hasClickAction()).performScrollTo().assertIsDisplayed()
                        .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
                    awaitNode(hasText(label(R.string.save_changes)))
                }
                openExpense()
                val amount = hasSetTextAction() and hasText(label(R.string.expense_value))
                compose.onAllNodes(amount).onFirst().performTextReplacement("5432")
                val changes = compose.onNodeWithText(label(R.string.save_changes))
                changes.assertIsEnabled().assertIsDisplayed()
                changes.performClick()
                compose.waitUntil(10000) {
                    compose.onAllNodesWithText(label(R.string.save_changes)).fetchSemanticsNodes().isEmpty() ||
                        compose.onAllNodesWithText(label(R.string.save_failed)).fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNodeWithText(label(R.string.save_failed)).assertDoesNotExist()
                assertEquals(5432L, entries().single().amountCents)
                openExpense()
                compose.onNodeWithText(label(R.string.delete_expense)).performScrollTo().performClick()
                compose.waitUntil(10000) { entries().isEmpty() }
                val undo = hasText(label(R.string.undo_delete))
                awaitNode(undo, 20000)
                compose.onNode(undo).performClick()
                compose.waitUntil(10000) { entries().size == 1 }
                assertEquals(5432L, entries().single().amountCents)
            }
        } finally {
            clean()
        }
    }
}
