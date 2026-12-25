package com.sobrou.app.data.repository

import androidx.room.withTransaction
import com.sobrou.app.data.local.*
import java.math.BigInteger
import java.time.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*

internal data class Finance(
    val today: Long,
    val accounts: List<AccountEntity>,
    val incomes: List<IncomeEntity>,
    val transfers: List<TransferEntity>,
    val rules: List<IncomeRuleEntity>,
    val debits: List<Debit>,
    val scheduledAccounts: Set<Long> = emptySet(),
) {
    val balances = accounts.associate { it.id to it.initialCents.toBigInteger() }.toMutableMap().apply {
        fun change(id: Long, cents: Long) { this[id] = getValue(id) + cents.toBigInteger() }
        for (entry in incomes) if (entry.received && entry.dateEpochDay <= today) change(entry.accountId, entry.amountCents)
        for (entry in debits) change(entry.accountId, -entry.amountCents)
        for (entry in transfers) if (entry.dateEpochDay <= today) {
            change(entry.sourceId, -entry.amountCents)
            change(entry.targetId, entry.amountCents)
        }
    }.toMap()
    val available = accounts.filter { it.included && !it.archived }.sumOf { balances.getValue(it.id) }

    fun totals(month: YearMonth): Pair<BigInteger, BigInteger> {
        val days = month.atDay(1).toEpochDay()..minOf(today, month.atEndOfMonth().toEpochDay())
        return incomes.filter { it.received && it.dateEpochDay in days }.sumOf { it.amountCents.toBigInteger() } to
            debits.filter { it.dateEpochDay in days }.sumOf { it.amountCents.toBigInteger() }
    }
}

internal sealed interface MovementRecord {
    data class Income(val row: IncomeEntity) : MovementRecord
    data class Transfer(val row: TransferEntity) : MovementRecord
}

internal data class RemovedMovement(val record: MovementRecord, val currency: String?)

internal class FinanceRepository(private val db: SobrouDatabase) {
    private val dao = db.dao()

    fun observe(day: Long) = db.invalidationTracker.createFlow(
        "accounts", "incomes", "income_rules", "transfers", "expenses", "schedules",
    ).map {
        db.withTransaction {
            Finance(day, dao.accounts().first(), dao.incomes(), dao.transfers(), dao.rules(), dao.debits(day),
                dao.plans().first().filterNot { it.paused }.map { it.accountId }.toSet())
        }
    }.flowOn(Dispatchers.IO)

    suspend fun account(name: String, initial: Long) = db.withTransaction {
        require(name.trim().length in 1..60)
        check(dao.accounts().first().none { it.name.equals(name.trim(), true) })
        dao.insertAccount(AccountEntity(name.trim(), initialCents = initial))
    }

    suspend fun saveAccount(original: AccountEntity?, next: AccountEntity) = db.withTransaction {
        val rows = dao.accounts().first()
        require(next.id == (original?.id ?: 0L))
        check(original == null || original in rows)
        require(rows.none { it.id != next.id && it.name != null && it.name.equals(next.name, true) })
        require(next.kind in accountKinds && next.iconKey in accountIcons && next.colorKey in accountColors)
        val current = rows.single { it.primarySlot == 1 }
        if (next.archived) {
            require(next.id != current.id)
            check(dao.rules().none { it.accountId == next.id && !it.paused })
            check(dao.plans().first().none { it.accountId == next.id && !it.paused })
            check(dao.incomes().none { it.accountId == next.id && !it.received })
        }
        if (next.primarySlot == 1 && current.id != next.id) {
            check(dao.updateAccount(current.copy(primarySlot = null)) == 1)
        } else if (current.id == next.id) require(next.primarySlot == 1)
        if (original == null) dao.insertAccount(next) else check(dao.updateAccount(next) == 1)
        Unit
    }

    suspend fun transfer(from: Long, to: Long, cents: Long, day: Long) = db.withTransaction {
        require(day <= LocalDate.now().toEpochDay())
        val ids = dao.accounts().first().filterNot { it.archived }.map { it.id }
        require(from in ids && to in ids)
        dao.insertTransfer(TransferEntity(from, to, cents, day))
    }

    suspend fun income(account: Long, title: String, amount: Long, start: Long, frequency: IncomeFrequency?,
                       auto: Boolean, today: LocalDate = LocalDate.now()) = db.withTransaction {
        require(title.trim().length in 1..80 && LocalDate.ofEpochDay(start).year in 1..9999)
        check(dao.accounts().first().any { it.id == account && !it.archived })
        if (frequency == null) {
            dao.insertIncome(IncomeEntity(account, title.trim(), amount, start, auto))
        } else {
            dao.insertIncomeRule(IncomeRuleEntity(account, title.trim(), amount, start, frequency, auto))
            sync(today)
        }
        Unit
    }

    suspend fun receive(id: Long) { check(dao.receive(id, LocalDate.now().toEpochDay()) == 1) }
    suspend fun stop(rule: IncomeRuleEntity) = db.withTransaction {
        check(dao.rules().contains(rule))
        check(dao.updateRule(rule.copy(paused = true)) == 1)
    }

    suspend fun changeRule(before: IncomeRuleEntity, next: IncomeRuleEntity) = db.withTransaction {
        check(dao.incomeRule(before.id) == before)
        require(next.id == before.id && next.startDay == before.startDay && next.title.length <= 80)
        check(dao.activeAccount(next.accountId))
        // A retomada não gera recebimentos durante a pausa.
        val cutoff = if (before.paused && !next.paused) LocalDate.now().minusDays(1).toEpochDay() else null
        val processed = listOfNotNull(before.processedThrough, cutoff).maxOrNull()
        check(dao.updateRule(next.copy(processedThrough = processed)) == 1)
    }

    suspend fun editIncome(before: IncomeEntity, next: IncomeEntity) = db.withTransaction {
        check(dao.incomeById(before.id) == before)
        require(next.id == before.id && next.ruleId == before.ruleId && next.dueDay == before.dueDay)
        require(next.title.length <= 80 && LocalDate.ofEpochDay(next.dateEpochDay).year in 1..9999)
        check(dao.activeAccount(next.accountId))
        check(dao.updateIncome(next) == 1)
    }

    suspend fun editTransfer(before: TransferEntity, next: TransferEntity) = db.withTransaction {
        check(dao.transferById(before.id) == before)
        require(next.id == before.id && next.dateEpochDay <= LocalDate.now().toEpochDay())
        require(LocalDate.ofEpochDay(next.dateEpochDay).year in 1..9999)
        check(dao.activeAccount(next.sourceId) && dao.activeAccount(next.targetId))
        check(dao.updateTransfer(next) == 1)
    }

    suspend fun remove(record: MovementRecord): RemovedMovement = db.withTransaction {
        when (record) {
            is MovementRecord.Income -> {
                val row = record.row
                check(dao.incomeById(row.id) == row)
                row.ruleId?.let { id ->
                    val rule = checkNotNull(dao.incomeRule(id))
                    val through = maxOf(rule.processedThrough ?: Long.MIN_VALUE, checkNotNull(row.dueDay))
                    check(dao.updateRule(rule.copy(processedThrough = through)) == 1)
                }
                check(dao.deleteIncome(row) == 1)
            }
            is MovementRecord.Transfer -> {
                check(dao.transferById(record.row.id) == record.row)
                check(dao.deleteTransfer(record.row) == 1)
            }
        }
        RemovedMovement(record, dao.currency())
    }

    suspend fun undo(removed: RemovedMovement) = db.withTransaction {
        check(dao.currency() == removed.currency)
        when (val record = removed.record) {
            is MovementRecord.Income -> dao.insertIncome(record.row)
            is MovementRecord.Transfer -> dao.insertTransfer(record.row)
        }
        Unit
    }

    suspend fun sync(today: LocalDate) = db.withTransaction {
        for (rule in dao.rules().filterNot { it.paused }) {
            val anchor = LocalDate.ofEpochDay(rule.startDay)
            require(anchor.year in 1..9999)
            val last = listOfNotNull(dao.lastDue(rule.id), rule.processedThrough).maxOrNull()
                ?.takeIf { it >= rule.startDay }?.let(LocalDate::ofEpochDay)
            val days = if (last == null) 0L else last.toEpochDay() - rule.startDay
            var n = if (last == null) 0L else when (rule.frequency) {
                IncomeFrequency.WEEKLY -> days / 7
                IncomeFrequency.FORTNIGHTLY -> days / 14
                IncomeFrequency.MONTHLY -> java.time.temporal.ChronoUnit.MONTHS.between(YearMonth.from(anchor), YearMonth.from(last))
                IncomeFrequency.YEARLY -> (last.year - anchor.year).toLong()
            }
            while (true) {
                val due = when (rule.frequency) {
                    IncomeFrequency.WEEKLY -> anchor.plusWeeks(n)
                    IncomeFrequency.FORTNIGHTLY -> anchor.plusWeeks(2 * n)
                    IncomeFrequency.MONTHLY -> anchor.plusMonths(n)
                    IncomeFrequency.YEARLY -> anchor.plusYears(n)
                }
                if (due > today) break
                if (last != null && due <= last) { n++; continue }
                val day = due.toEpochDay()
                dao.insertIncome(IncomeEntity(rule.accountId, rule.title, rule.amountCents, day, rule.automatic, rule.id, day))
                n++
            }
        }
    }
}
