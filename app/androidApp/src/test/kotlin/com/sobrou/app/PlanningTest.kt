package com.sobrou.app

import com.sobrou.app.data.local.*
import com.sobrou.app.data.repository.Exchange
import com.sobrou.app.data.repository.Quote
import com.sobrou.app.ui.summary.forecast
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = TestApplication::class)
class PlanningTest {
    @Test fun projectionUsesCalendarDays() {
        val leap = LocalDate.of(2028, 2, 10)
        assertEquals(2900.toBigInteger(), forecast(1000, leap))
        assertEquals(1000.toBigInteger(), forecast(1000, leap.withDayOfMonth(29)))
        assertEquals(0.toBigInteger(), forecast(0, leap))
        assertEquals(Long.MAX_VALUE.toBigInteger() * 29.toBigInteger(), forecast(Long.MAX_VALUE, leap.withDayOfMonth(1)))
    }

    @Test fun crossCurrencyAndStaleRates() {
        val now = Instant.now().epochSecond
        val json = JSONObject("""{"USDBRL":{"code":"USD","codein":"BRL","timestamp":$now,"bid":"5","ask":"5"},
            "EURUSD":{"code":"EUR","codein":"USD","timestamp":$now,"bid":"1.25","ask":"1.25"}}""")
        assertEquals(20L, Exchange.parse(json, "BRL", "USD").convert(100))
        assertEquals(16L, Exchange.parse(json, "BRL", "EUR").convert(100))
        assertEquals(625L, Exchange.parse(json, "EUR", "BRL").convert(100))
        json.getJSONObject("USDBRL").put("timestamp", now - 172800)
        assertTrue(runCatching { Exchange.parse(json, "BRL", "USD") }.isFailure)
    }

    @Test fun rollbackAndIndependentMonths() = runBlocking {
        val db = testDatabase(RuntimeEnvironment.getApplication())
        try {
            val dao = db.dao()
            val id = dao.insert(ExpenseEntity(100, 1, 100))
            val tiny = dao.insert(ExpenseEntity(1, 1, 101))
            dao.saveBudget(MonthlyBudgetEntity("2028-02", 10000))
            dao.saveLimit(CategoryLimit("2028-02", 1, 4000))
            dao.saveLimit(CategoryLimit("2028-03", 1, 3000))
            val quote = Quote("BRL", "USD", "0.15".toBigDecimal(), Instant.now())
            assertTrue(runCatching { Exchange.apply(db, quote, "BRL") }.isFailure)
            assertNull(dao.currency())
            assertEquals(100L, dao.expenseById(id)?.amountCents)
            dao.delete(requireNotNull(dao.expenseById(tiny)))
            Exchange.apply(db, quote, "BRL")
            assertEquals("USD", dao.currency())
            assertEquals(15L, dao.expenseById(id)?.amountCents)
            assertEquals(1500L, dao.budget("2028-02").first()?.limitCents)
            assertEquals(600L, dao.limits("2028-02").first().single().cents)
            dao.clearLimit("2028-02", 1)
            assertTrue(dao.limits("2028-02").first().isEmpty())
            assertEquals(450L, dao.limits("2028-03").first().single().cents)
            assertTrue(runCatching { Exchange.apply(db, quote, "BRL") }.isFailure)
        } finally {
            db.close()
        }
    }
}
