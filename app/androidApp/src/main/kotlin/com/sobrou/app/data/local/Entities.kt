package com.sobrou.app.data.local

import androidx.room.*

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: Long,
    val name: String,
    val iconKey: String,
    val colorKey: String,
    val sortOrder: Int,
)

@Entity(
    tableName = "expenses",
    foreignKeys = [
        ForeignKey(AccountEntity::class, ["id"], ["accountId"]),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
        ),
    ],
    indices = [Index("accountId"), Index("categoryId"), Index("dateEpochDay")],
)
data class ExpenseEntity(
    val amountCents: Long,
    val categoryId: Long,
    val dateEpochDay: Long,
    val note: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val accountId: Long = MAIN_ACCOUNT_ID,
) {
    init {
        require(amountCents > 0)
    }
}

@Entity(tableName = "monthly_budgets")
data class MonthlyBudgetEntity(
    @PrimaryKey val yearMonth: String,
    val limitCents: Long,
) {
    init {
        require(yearMonth.matches(Regex("[0-9]{4}-(0[1-9]|1[0-2])")))
        require(limitCents >= 0)
    }
}

@Entity(tableName = "category_limits", primaryKeys = ["month", "categoryId"])
data class CategoryLimit(val month: String, val categoryId: Long, val cents: Long) {
    init { require(cents > 0) }
}

@Entity(tableName = "currency_state")
data class CurrencyState(val code: String, @PrimaryKey val id: Int = 1)

@Entity(
    tableName = "schedules",
    foreignKeys = [ForeignKey(AccountEntity::class, ["id"], ["accountId"])],
    indices = [Index("accountId")],
)
data class Schedule(
    val cents: Long,
    val category: Long,
    val anchor: Long,
    val frequency: Int,
    val note: String?,
    val untilDay: Long? = null,
    val occurrence: Int = 0,
    val paused: Boolean = false,
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "1") val accountId: Long = MAIN_ACCOUNT_ID,
) {
    init {
        require(cents > 0 && frequency in 1..4 && occurrence >= 0)
        require(untilDay == null || untilDay >= anchor)
    }

    fun date(index: Int = occurrence): java.time.LocalDate {
        val start = java.time.LocalDate.ofEpochDay(anchor)
        return when (frequency) {
            1 -> start.plusDays(index.toLong())
            2 -> start.plusWeeks(index.toLong())
            3 -> start.plusMonths(index.toLong())
            else -> start.plusYears(index.toLong())
        }
    }
}
