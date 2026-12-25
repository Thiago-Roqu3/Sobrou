package com.sobrou.app

import com.sobrou.app.data.backup.Archive
import com.sobrou.app.data.local.*
import com.sobrou.app.data.repository.*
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
class FinanceTest {
    private val app get() = RuntimeEnvironment.getApplication() as TestApplication
    private val db get() = app.database
    private val dao get() = db.dao()
    private val repo get() = FinanceRepository(db)
    private val today = LocalDate.now()
    private val day = today.toEpochDay()

    @Test fun deletingLastReceiptSurvivesSyncAndBackup() = runBlocking {
        repo.income(1, "Salary", 500, day, IncomeFrequency.MONTHLY, true)
        val row = dao.incomes().single()
        val receipt = row.copy(title = "Correction", amountCents = 700)
        repo.editIncome(row, receipt)
        assertTrue(runCatching { repo.editIncome(row, receipt) }.isFailure)
        val deleted = repo.remove(MovementRecord.Income(receipt))
        repo.sync(today)
        assertTrue(dao.incomes().isEmpty())
        repo.undo(deleted)
        assertTrue(runCatching { repo.undo(deleted) }.isFailure)
        assertEquals(receipt, dao.incomes().single())
        repo.remove(MovementRecord.Income(receipt))
        val archive = Archive.snapshot(app)
        Archive.restore(app, archive)
        repo.sync(today.plusMonths(1))
        assertEquals(500L, dao.incomes().single().amountCents)
        assertEquals(today.plusMonths(1).toEpochDay(), dao.incomes().single().dueDay)
    }

    @Test fun transferCorrectionAndUndoAreAtomic() = runBlocking {
        val wallet = repo.account("Other", 2000)
        repo.transfer(wallet, 1, 100, day)
        val row = dao.transfers().single()
        val reversed = row.copy(sourceId = 1, targetId = wallet, amountCents = 900)
        repo.editTransfer(row, reversed)
        assertTrue(runCatching { repo.remove(MovementRecord.Transfer(row)) }.isFailure)
        val before = repo.observe(day).first()
        assertEquals(2900.toBigInteger(), before.balances[wallet])
        val deleted = repo.remove(MovementRecord.Transfer(reversed))
        assertEquals(2000.toBigInteger(), repo.observe(day).first().balances[wallet])
        repo.undo(deleted)
        assertEquals(before.balances, repo.observe(day).first().balances)
        assertEquals(2000.toBigInteger(), before.available)
        val again = repo.remove(MovementRecord.Transfer(reversed))
        dao.saveCurrency(CurrencyState("EUR"))
        assertTrue(runCatching { repo.undo(again) }.isFailure)
        assertTrue(dao.transfers().isEmpty())
    }

    @Test fun pauseResumeAndChangeFutureReceipts() = runBlocking {
        val anchor = today.minusWeeks(4)
        repo.income(1, "Old", 100, anchor.toEpochDay(), IncomeFrequency.WEEKLY, true, anchor)
        val rule = dao.rules().single()
        repo.changeRule(rule, rule.copy(paused = true))
        repo.sync(today)
        assertEquals(1, dao.incomes().size)
        val paused = dao.rules().single()
        repo.changeRule(paused, paused.copy(title = "New", paused = false, amountCents = 300))
        repeat(3) { repo.sync(today) }
        assertEquals(listOf(300L, 100L), dao.incomes().map { it.amountCents })
    }

    @Test fun versionOneFinanceBackupAndRejectedDuplicatePrimary() = runBlocking {
        fun fixture(version: Int): ByteArray {
            val buffer = java.io.ByteArrayOutputStream()
            java.io.DataOutputStream(buffer).use { out ->
                fun text(s: String) { val bytes = s.toByteArray(); out.writeInt(bytes.size); out.write(bytes) }
                text("finance-v$version")
                if (version == 2) out.writeBoolean(true)
                text("BRL")
                out.writeInt(2)
                for (id in 1..2) {
                    out.writeLong(id.toLong())
                    text("A$id"); text("wallet"); text("green"); text("wallet")
                    out.writeLong(id * 100L); out.writeBoolean(true); out.writeBoolean(false)
                    if (version == 2) out.writeBoolean(true)
                }
                repeat(3) { out.writeInt(0) }
                out.writeInt(8)
                for (id in 1..8) {
                    out.writeLong(id.toLong()); text("C$id"); text("icon"); text("color"); out.writeInt(id)
                }
                repeat(4) { out.writeInt(0) }
            }
            return buffer.toByteArray()
        }
        Archive.restore(app, fixture(1))
        assertEquals(1L, dao.primaryAccount())
        assertEquals(300.toBigInteger(), repo.observe(day).first().available)
        val saved = Archive.snapshot(app)
        assertTrue(runCatching { Archive.restore(app, fixture(2)) }.isFailure)
        assertArrayEquals(saved, Archive.snapshot(app))
    }

    @Test fun switchPrimaryAndRestorePersonalization() = runBlocking {
        val row = AccountEntity("Poupança", "savings", "purple", "bank", 4500, primarySlot = 1)
        repo.saveAccount(null, row)
        val chosen = dao.primaryAccount()
        assertNotEquals(1L, chosen)
        val primary = dao.accounts().first().single { it.id == chosen }
        assertEquals(row.copy(id = chosen), primary)
        val snapshot = Archive.snapshot(app)
        repo.saveAccount(primary, primary.copy(name = "Outra", included = false))
        assertEquals(0.toBigInteger(), repo.observe(day).first().available)
        assertTrue(runCatching { repo.saveAccount(primary, primary.copy(name = "Antiga")) }.isFailure)
        Archive.restore(app, snapshot)
        assertEquals(chosen, dao.primaryAccount())
        assertArrayEquals(snapshot, Archive.snapshot(app))
        assertEquals(4500.toBigInteger(), repo.observe(day).first().available)
    }

    @Test fun archivePreservesHistoryAndRejectsNewSpending() = runBlocking {
        val id = repo.account("Viagem", 1000)
        val row = dao.accounts().first().single { it.id == id }
        val expenses = ExpenseRepository(db)
        expenses.add(250, 1, day, "Táxi", id)
        repo.saveAccount(row, row.copy(archived = true))
        assertEquals(0.toBigInteger(), repo.observe(day).first().available)
        assertTrue(runCatching { expenses.add(200, 1, day, "Outro", id) }.isFailure)
        assertEquals(250L, dao.accountExpenses(id).first().single().amountCents)
        repo.saveAccount(row.copy(archived = true), row)
        assertEquals(750.toBigInteger(), repo.observe(day).first().available)
        repo.income(id, "Receber", 500, day, null, false)
        assertTrue(runCatching { repo.saveAccount(row, row.copy(archived = true)) }.isFailure)
    }

    @Test fun transfersPreserveTotalAndPendingIsExcluded() = runBlocking {
        val wallet = repo.account("Carteira", 1000)
        repo.income(1, "Salário", 3000, day, null, true)
        repo.income(wallet, "Extra", 200, day, null, false)
        repo.income(wallet, "Futuro", 500, day + 1, null, true)
        repo.transfer(wallet, 1, 1200, day)
        ExpenseRepository(db).add(50, 1, day, "", 1)
        val data = repo.observe(day).first()
        assertEquals((-200).toBigInteger(), data.balances[wallet])
        assertEquals(4150.toBigInteger(), data.balances[1L])
        assertEquals(3950.toBigInteger(), data.available)
        assertEquals(3000.toBigInteger() to 50.toBigInteger(), data.totals(YearMonth.now()))
        val id = data.incomes.single { !it.received }.id
        repo.receive(id)
        assertTrue(runCatching { repo.receive(id) }.isFailure)
        assertEquals(4150.toBigInteger(), repo.observe(day).first().available)
        assertTrue(runCatching { repo.transfer(1, 1, 5, day) }.isFailure)
        assertEquals(1, dao.transfers().size)
    }

    @Test fun balancesDoNotOverflowAndExpenseChangesAccount() = runBlocking {
        val wallet = repo.account("Wallet", Long.MAX_VALUE)
        repo.income(1, "Extra", 50, day, null, true)
        val expenses = ExpenseRepository(db)
        val id = expenses.add(10, 1, day, "Item", wallet)
        val before = repo.observe(day).first()
        assertEquals(Long.MAX_VALUE.toBigInteger() + 40.toBigInteger(), before.available)
        expenses.edit(requireNotNull(dao.expenseById(id)), 10, 1, day, "Item", 1)
        val after = repo.observe(day).first()
        assertEquals(before.available, after.available)
        assertEquals(Long.MAX_VALUE.toBigInteger(), after.balances[wallet])
        assertEquals(40.toBigInteger(), after.balances[1L])
    }

    @Test fun leapMonthAndRepeatedSync() = runBlocking {
        val start = LocalDate.of(2024, 1, 31)
        val end = LocalDate.of(2024, 3, 31)
        repo.income(1, "Mensal", 100, start.toEpochDay(), IncomeFrequency.MONTHLY, true, end)
        repeat(3) { repo.sync(end) }
        assertEquals(listOf(31, 29, 31), dao.incomes().map { LocalDate.ofEpochDay(it.dateEpochDay).dayOfMonth })
        repo.stop(dao.rules().single())
        repo.sync(end.plusYears(1))
        assertEquals(3, dao.incomes().size)
    }

    @Test fun manualRulesAndOtherIntervals() = runBlocking {
        for ((index, freq) in listOf(IncomeFrequency.WEEKLY, IncomeFrequency.FORTNIGHTLY, IncomeFrequency.YEARLY).withIndex()) {
            repo.income(1, "R$index", 50, day - 28, freq, false)
        }
        val data = repo.observe(day).first()
        assertEquals(9, data.incomes.size)
        assertEquals(0.toBigInteger(), data.available)
        assertTrue(data.incomes.none { it.received })
    }

    @Test fun restoresBothFormatsAndConvertsAccounts() = runBlocking {
        val wallet = repo.account("Conta", -150)
        repo.income(wallet, "Salário", 500, day, IncomeFrequency.MONTHLY, true)
        repo.transfer(wallet, 1, 25, day)
        val backup = Archive.snapshot(app)
        Exchange.apply(db, Quote("BRL", "USD", 2.toBigDecimal(), Instant.now()), "BRL")
        assertEquals(700.toBigInteger(), repo.observe(day).first().available)
        assertEquals(50L, dao.transfers().single().amountCents)
        assertEquals(1000L, dao.rules().single().amountCents)
        Archive.restore(app, backup)
        assertArrayEquals(backup, Archive.snapshot(app))
        val old = java.io.ByteArrayOutputStream()
        java.io.DataOutputStream(old).use { out ->
            fun text(s: String) { val bytes = s.toByteArray(); out.writeInt(bytes.size); out.write(bytes) }
            text("BRL")
            out.writeInt(8)
            for (i in 1..8) {
                out.writeLong(i.toLong()); text("C$i"); text("icon"); text("color"); out.writeInt(i)
            }
            repeat(4) { out.writeInt(0) }
        }
        Archive.restore(app, old.toByteArray())
        assertEquals(1, dao.accounts().first().size)
        assertTrue(dao.incomes().isEmpty())
    }
}
