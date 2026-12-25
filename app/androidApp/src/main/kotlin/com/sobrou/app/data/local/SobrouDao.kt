package com.sobrou.app.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

data class CategoryTotal(
    val id: Long,
    val name: String,
    val cents: Long,
)

data class CategoryComparison(
    @Embedded val category: CategoryTotal,
    val previousCents: Long,
)

data class WidgetTotals(val budget: Long, val spent: Long, val code: String?)

data class Debit(val accountId: Long, val amountCents: Long, val dateEpochDay: Long)

@Dao
interface SobrouDao {
    @Query("SELECT EXISTS(SELECT 1 FROM accounts WHERE id = :id AND archived = 0)")
    suspend fun activeAccount(id: Long): Boolean
    @Query("SELECT * FROM expenses WHERE accountId = :id ORDER BY dateEpochDay DESC, id DESC")
    fun accountExpenses(id: Long): Flow<List<ExpenseEntity>>
    @Query("SELECT id FROM accounts WHERE primarySlot = 1 AND archived = 0") suspend fun primaryAccount(): Long
    @Query("SELECT * FROM accounts ORDER BY id") fun accounts(): Flow<List<AccountEntity>>
    @Query("SELECT * FROM incomes ORDER BY dateEpochDay DESC, id DESC") suspend fun incomes(): List<IncomeEntity>
    @Query("SELECT * FROM transfers ORDER BY dateEpochDay DESC, id DESC") suspend fun transfers(): List<TransferEntity>
    @Query("SELECT * FROM income_rules ORDER BY id") suspend fun rules(): List<IncomeRuleEntity>
    @Query("SELECT accountId, amountCents, dateEpochDay FROM expenses WHERE dateEpochDay <= :day")
    suspend fun debits(day: Long): List<Debit>
    @Query("DELETE FROM transfers") suspend fun clearTransfers()
    @Query("DELETE FROM incomes") suspend fun clearIncomes()
    @Query("DELETE FROM income_rules") suspend fun clearRules()
    @Query("DELETE FROM accounts") suspend fun clearAccounts()
    @Update suspend fun updateAccount(row: AccountEntity): Int
    @Query("SELECT * FROM incomes WHERE id = :id") suspend fun incomeById(id: Long): IncomeEntity?
    @Query("SELECT * FROM transfers WHERE id = :id") suspend fun transferById(id: Long): TransferEntity?
    @Query("SELECT * FROM income_rules WHERE id = :id") suspend fun incomeRule(id: Long): IncomeRuleEntity?
    @Delete suspend fun deleteIncome(row: IncomeEntity): Int
    @Delete suspend fun deleteTransfer(row: TransferEntity): Int
    @Update suspend fun updateIncome(row: IncomeEntity): Int
    @Update suspend fun updateRule(row: IncomeRuleEntity): Int
    @Update suspend fun updateTransfer(row: TransferEntity): Int
    @Query("UPDATE incomes SET received = 1, dateEpochDay = :day WHERE id = :id AND received = 0 AND dateEpochDay <= :day")
    suspend fun receive(id: Long, day: Long): Int
    @Query("SELECT MAX(dueDay) FROM incomes WHERE ruleId = :id")
    suspend fun lastDue(id: Long): Long?
    @Insert suspend fun insertAccount(account: AccountEntity): Long
    @Insert suspend fun insertIncomeRule(rule: IncomeRuleEntity): Long
    @Insert suspend fun insertIncome(income: IncomeEntity): Long
    @Insert suspend fun insertTransfer(transfer: TransferEntity): Long

    @Query(
        """
        SELECT b.limitCents AS budget,
            (SELECT COALESCE(SUM(amountCents), 0) FROM expenses
                WHERE dateEpochDay >= :start AND dateEpochDay < :endExclusive) AS spent,
            (SELECT code FROM currency_state WHERE id = 1) AS code
        FROM monthly_budgets b WHERE b.yearMonth = :month
        """,
    )
    fun widgetTotals(month: String, start: Long, endExclusive: Long): Flow<WidgetTotals?>


    @Insert suspend fun schedule(plan: Schedule): Long
    @Update suspend fun updatePlan(plan: Schedule): Int
    @Delete suspend fun cancel(plan: Schedule): Int
    @Query("SELECT * FROM schedules ORDER BY id") fun plans(): Flow<List<Schedule>>
    @Query("SELECT * FROM schedules WHERE id = :id") suspend fun plan(id: Long): Schedule?
    @Query("DELETE FROM schedules") suspend fun clearPlans()
    @Query("DELETE FROM expenses") suspend fun clearExpenses()
    @Query("DELETE FROM monthly_budgets") suspend fun clearBudgets()
    @Query("DELETE FROM category_limits") suspend fun clearLimits()
    @Query("DELETE FROM categories") suspend fun clearCategories()
    @Query("SELECT * FROM expenses ORDER BY dateEpochDay, id") suspend fun ledger(): List<ExpenseEntity>

    @Query("SELECT COALESCE(SUM(amountCents), 0) FROM expenses WHERE dateEpochDay BETWEEN :start AND :today")
    fun spentThrough(start: Long, today: Long): Flow<Long>

    @Upsert suspend fun saveCurrency(state: CurrencyState)
    @Query("SELECT code FROM currency_state WHERE id = 1")
    suspend fun currency(): String?

    @Upsert suspend fun saveLimit(limit: CategoryLimit)
    @Query("SELECT * FROM category_limits WHERE month = :month")
    fun limits(month: String): Flow<List<CategoryLimit>>
    @Query("DELETE FROM category_limits WHERE month = :month AND categoryId = :id")
    suspend fun clearLimit(month: String, id: Long)

    @Query("SELECT * FROM expenses WHERE id > :after ORDER BY id LIMIT 500")
    suspend fun batch(after: Long): List<ExpenseEntity>
    @Query("SELECT * FROM category_limits")
    suspend fun allLimits(): List<CategoryLimit>
    @Query("SELECT * FROM monthly_budgets")
    suspend fun allBudgets(): List<MonthlyBudgetEntity>

    @Insert
    suspend fun insertCategory(category: CategoryEntity)

    @Query("SELECT * FROM expenses WHERE id IN (:ids) ORDER BY id DESC")
    fun favorites(ids: List<Long>): Flow<List<ExpenseEntity>>


    @Query("SELECT * FROM categories ORDER BY sortOrder")
    fun categories(): Flow<List<CategoryEntity>>

    @Query(
        """
        SELECT c.id, c.name,
               SUM(CASE WHEN e.dateEpochDay >= :startDay THEN e.amountCents ELSE 0 END) AS cents,
               SUM(CASE WHEN e.dateEpochDay < :startDay THEN e.amountCents ELSE 0 END) AS previousCents
        FROM expenses e JOIN categories c ON c.id = e.categoryId
        WHERE e.dateEpochDay >= :previousStart AND e.dateEpochDay < :endExclusive
        GROUP BY c.id, c.name, c.sortOrder
        ORDER BY cents DESC, c.sortOrder ASC
    """,
    )
    fun categoryComparison(
        previousStart: Long,
        startDay: Long,
        endExclusive: Long,
    ): Flow<List<CategoryComparison>>

    @Upsert
    suspend fun saveBudget(budget: MonthlyBudgetEntity)

    @Query("SELECT * FROM monthly_budgets WHERE yearMonth = :month")
    fun budget(month: String): Flow<MonthlyBudgetEntity?>

    @Insert
    suspend fun insert(expense: ExpenseEntity): Long

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun expenseById(id: Long): ExpenseEntity?

    @Update
    suspend fun update(expense: ExpenseEntity): Int

    @Delete
    suspend fun delete(expense: ExpenseEntity): Int

    @Query(
        """
        SELECT * FROM expenses
        WHERE dateEpochDay >= :startDay AND dateEpochDay < :endExclusive
          AND (:categoryId IS NULL OR categoryId = :categoryId)
        ORDER BY dateEpochDay DESC, createdAt DESC, id DESC
    """,
    )
    fun expenses(
        startDay: Long,
        endExclusive: Long,
        categoryId: Long? = null,
    ): Flow<List<ExpenseEntity>>
}
