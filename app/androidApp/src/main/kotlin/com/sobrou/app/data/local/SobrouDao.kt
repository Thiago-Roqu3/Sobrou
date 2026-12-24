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

@Dao
interface SobrouDao {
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
