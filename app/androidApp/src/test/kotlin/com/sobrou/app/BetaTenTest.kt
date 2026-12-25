package com.sobrou.app

import com.sobrou.app.data.backup.*
import com.sobrou.app.data.preferences.settings
import androidx.datastore.preferences.core.edit
import androidx.work.testing.TestListenableWorkerBuilder
import org.robolectric.Shadows.shadowOf
import android.app.NotificationManager
import android.app.Notification
import com.sobrou.app.data.local.*
import com.sobrou.app.data.repository.*
import com.sobrou.app.notifications.*
import com.sobrou.app.widget.widgetSnapshot
import java.time.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = TestApplication::class)
class BetaTenTest {
    private val app: TestApplication get() = RuntimeEnvironment.getApplication() as TestApplication
    private val dao get() = app.database.dao()
    private val jan = LocalDate.of(2028, 1, 31)

    @org.junit.After fun closeDatabase() {
        app.database.close()
    }

    @Test fun monthEndAndLeapYear() {
        val plan = Schedule(100, 1, jan.toEpochDay(), 3, null)
        assertEquals(LocalDate.of(2028, 2, 29), plan.date(1))
        assertEquals(LocalDate.of(2028, 3, 31), plan.date(2))
        assertEquals(28, plan.copy(frequency = 4, anchor = plan.date(1).toEpochDay()).date(1).dayOfMonth)
        assertEquals(29, plan.copy(frequency = 1).days(YearMonth.of(2028, 2)).size)
        assertEquals(4, plan.copy(frequency = 2).days(YearMonth.of(2028, 2)).size)
        assertTrue(plan.copy(paused = true).days(YearMonth.from(jan)).isEmpty())
    }

    @Test fun exactInstallmentsAcrossMonths() = runBlocking {
        assertEquals(listOf(33334L, 33333L, 33333L), parts(100000, 3))
        for (n in 2..360) assertEquals(Long.MAX_VALUE, parts(Long.MAX_VALUE, n).sum())
        assertTrue(runCatching { parts(1, 3) }.isFailure)
        Plans(app.database).installments(100000, 3, 1, jan.toEpochDay(), "Curso")
        assertEquals(listOf(31, 29, 31), dao.ledger().map { LocalDate.ofEpochDay(it.dateEpochDay).dayOfMonth })
        assertEquals(100000L, dao.ledger().sumOf { it.amountCents })
    }

    @Test fun installmentRollback() = runBlocking {
        dao.insert(ExpenseEntity(Long.MAX_VALUE, 1, jan.plusMonths(1).toEpochDay()))
        assertTrue(runCatching { Plans(app.database).installments(300, 3, 1, jan.toEpochDay(), "") }.isFailure)
        assertEquals(1, dao.ledger().size)
    }

    @Test fun confirmOnlyOnce() = runBlocking {
        val repo = Plans(app.database)
        repo.change(null, Schedule(250, 1, jan.toEpochDay(), 3, "Curso", jan.plusMonths(1).toEpochDay()))
        val first = dao.plans().first().single()
        assertTrue(dao.ledger().isEmpty())
        assertTrue(runCatching { repo.confirm(first, jan.minusDays(1)) }.isFailure)
        repo.confirm(first, jan)
        assertTrue(runCatching { repo.confirm(first, jan) }.isFailure)
        val second = dao.plans().first().single()
        repo.change(second, second.copy(paused = true))
        assertTrue(runCatching { repo.confirm(second.copy(paused = true), jan.plusMonths(1)) }.isFailure)
        repo.change(second.copy(paused = true), second.copy(cents = 300))
        repo.confirm(second.copy(cents = 300), jan.plusMonths(1))
        assertTrue(dao.plans().first().isEmpty())
        assertEquals(550L, dao.ledger().sumOf { it.amountCents })
    }

    @Test fun authenticatedBackup() {
        val password = "minha senha segura".toCharArray()
        val secret = Archive.material(password)
        val data = "teste de backup".toByteArray()
        val backup = Archive.seal(data, secret)
        assertFalse(backup.contentEquals(Archive.seal(data, secret)))
        assertArrayEquals(data, Archive.open(backup, password))
        assertTrue(runCatching { Archive.open(backup, "outra senha incorreta".toCharArray()) }.isFailure)
        assertTrue(runCatching { Archive.open(backup.copyOf(20), password) }.isFailure)
        backup[backup.lastIndex] = (backup.last().toInt() xor 1).toByte()
        assertTrue(runCatching { Archive.open(backup, password) }.isFailure)
    }

    @Test fun restoreRoundTripAndRollback() = runBlocking {
        val id = dao.insert(ExpenseEntity(490, 2, 1234, "Ação 日本語"))
        app.preferences.toggleFavorite(id)
        dao.saveBudget(MonthlyBudgetEntity("2028-01", 500))
        dao.saveLimit(CategoryLimit("2028-01", 2, 200))
        dao.saveCurrency(CurrencyState("EUR"))
        dao.schedule(Schedule(50, 1, 1234, 2, null))
        val bytes = Archive.snapshot(app)
        dao.clearExpenses()
        Archive.restore(app, bytes)
        assertEquals("EUR", dao.currency())
        assertEquals("Ação 日本語", dao.expenseById(id)?.note)
        assertTrue(id in app.preferences.favorites.first())
        assertTrue(runCatching { Archive.restore(app, bytes.copyOf(bytes.size - 1)) }.isFailure)
        assertArrayEquals(bytes, Archive.snapshot(app))
    }

    @Test fun permissionAndAlertPrivacy() = runBlocking {
        val today = LocalDate.now()
        val manager = app.getSystemService(NotificationManager::class.java)
        val permission = android.Manifest.permission.POST_NOTIFICATIONS
        dao.schedule(Schedule(200, 1, today.toEpochDay(), 3, "private"))
        app.preferences.setLock(true)
        suspend fun runAlerts() {
            val worker = TestListenableWorkerBuilder<AlertsWorker>(app).build()
            assertEquals(androidx.work.ListenableWorker.Result.success(), worker.doWork())
        }
        shadowOf(app).denyPermissions(permission)
        runAlerts()
        assertNull(app.settings.data.first()[Alert.Recurring.stamp])
        shadowOf(app).grantPermissions(permission)
        app.settings.edit { it[Alert.Recurring.key] = false }
        runAlerts()
        assertNull(app.settings.data.first()[Alert.Recurring.stamp])
        app.settings.edit { it[Alert.Recurring.key] = true }
        runAlerts()
        val id = 100 + Alert.Recurring.ordinal
        val item = requireNotNull(shadowOf(manager).getNotification(id))
        assertEquals(Notification.VISIBILITY_SECRET, item.visibility)
        assertEquals(app.getString(R.string.alert_generic), item.extras.getString(Notification.EXTRA_TEXT))
        clearReminders(app)
        assertNull(shadowOf(manager).getNotification(id))
        runAlerts()
        assertNull(shadowOf(manager).getNotification(id))
    }

    @Test fun alertBoundaries() {
        assertNull(threshold(79, 100))
        assertNull(threshold(1, 0))
        assertEquals(Alert.Near, threshold(80, 100))
        assertEquals(Alert.Over, threshold(Long.MAX_VALUE, Long.MAX_VALUE - 1))
    }

    @Test fun widgetCountsOnlyDaysInLeapFebruary() = runBlocking {
        val month = YearMonth.of(2028, 2)
        val start = month.atDay(1).toEpochDay()
        val end = month.atEndOfMonth().toEpochDay() + 1
        val totals = dao.widgetTotals(month.toString(), start, end)
        assertNull(totals.first())
        dao.saveBudget(MonthlyBudgetEntity(month.toString(), 1000))
        assertEquals(0L, totals.first()!!.spent)
        for (day in listOf(start - 1, start, end - 1, end)) {
            dao.insert(ExpenseEntity(125, 1, day))
        }
        assertEquals(250L, totals.first()!!.spent)
        assertEquals(1000L, totals.first()!!.budget)
    }

    @Test fun widgetFollowsRestoredHighlightAndHidesAccounts() = runBlocking {
        val key = androidx.datastore.preferences.core.booleanPreferencesKey("highlight_accounts")
        app.preferences.setBalanceHidden(false)
        app.preferences.setLock(false)
        val repo = FinanceRepository(app.database)
        repo.account("Carteira", 12345)
        app.settings.edit { it[key] = true }
        val backup = Archive.snapshot(app)
        app.settings.edit { it[key] = false }
        Archive.restore(app, backup)
        val shown = requireNotNull(widgetSnapshot(app))
        assertTrue(shown.available)
        assertEquals("12345", shown.balance.filter { it.isDigit() })
        app.preferences.setBalanceHidden(true)
        assertNull(widgetSnapshot(app))
        app.preferences.setBalanceHidden(false)
        app.preferences.setLock(true)
        assertNull(widgetSnapshot(app))
    }

    @Test fun privateWidget() = runBlocking {
        dao.saveBudget(MonthlyBudgetEntity(YearMonth.now().toString(), 1234))
        app.preferences.setBalanceHidden(false)
        app.preferences.setLock(false)
        assertNotNull(widgetSnapshot(app))
        app.preferences.setLock(true)
        assertNull(widgetSnapshot(app))
        app.preferences.setLock(false)
        app.preferences.setBalanceHidden(true)
        assertNull(widgetSnapshot(app))
    }

    @Test fun spreadsheetText() {
        assertEquals("\"'=1+1\"", csvCell("=1+1"))
        assertEquals("\"a\"\"b; c\"", csvCell("a\"b;\nc"))
    }
}
