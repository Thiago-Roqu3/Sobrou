package com.sobrou.app.data.local

import androidx.room.*

const val MAIN_ACCOUNT_ID = 1L

@Entity(tableName = "accounts", indices = [Index(value = ["primarySlot"], unique = true)])
data class AccountEntity(
    // Null uses the localized name of the original account.
    val name: String? = null,
    val kind: String = "wallet",
    val colorKey: String = "green",
    val iconKey: String = "wallet",
    val initialCents: Long = 0,
    val included: Boolean = true,
    val archived: Boolean = false,
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val primarySlot: Int? = if (id == MAIN_ACCOUNT_ID) 1 else null,
) {
    init {
        require(name?.let { it.isNotBlank() && it.length <= 60 } ?: (id == MAIN_ACCOUNT_ID))
        require(primarySlot == null || (primarySlot == 1 && !archived))
    }
}

enum class IncomeFrequency { WEEKLY, FORTNIGHTLY, MONTHLY, YEARLY }

@Entity(
    tableName = "income_rules",
    foreignKeys = [ForeignKey(AccountEntity::class, ["id"], ["accountId"])],
    indices = [Index("accountId")],
)
data class IncomeRuleEntity(
    val accountId: Long,
    val title: String,
    val amountCents: Long,
    val startDay: Long,
    val frequency: IncomeFrequency,
    val automatic: Boolean,
    val paused: Boolean = false,
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val processedThrough: Long? = null,
) {
    init { require(title.isNotBlank() && amountCents > 0) }
}

@Entity(
    tableName = "incomes",
    foreignKeys = [
        ForeignKey(AccountEntity::class, ["id"], ["accountId"]),
        ForeignKey(IncomeRuleEntity::class, ["id"], ["ruleId"]),
    ],
    indices = [Index("accountId"), Index("dateEpochDay"), Index(value = ["ruleId", "dueDay"], unique = true)],
)
data class IncomeEntity(
    val accountId: Long,
    val title: String,
    val amountCents: Long,
    val dateEpochDay: Long,
    val received: Boolean,
    val ruleId: Long? = null,
    val dueDay: Long? = null,
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
) {
    init {
        require(title.isNotBlank() && amountCents > 0)
        require((ruleId == null) == (dueDay == null))
    }
}

@Entity(
    tableName = "transfers",
    foreignKeys = [
        ForeignKey(AccountEntity::class, ["id"], ["sourceId"]),
        ForeignKey(AccountEntity::class, ["id"], ["targetId"]),
    ],
    indices = [Index("sourceId"), Index("targetId"), Index("dateEpochDay")],
)
data class TransferEntity(
    val sourceId: Long,
    val targetId: Long,
    val amountCents: Long,
    val dateEpochDay: Long,
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
) {
    init { require(sourceId != targetId && amountCents > 0) }
}

internal val accountKinds = listOf("wallet", "checking", "savings", "digital", "investment", "other")
internal val accountIcons = listOf("wallet", "bank", "card", "star", "home", "heart")
internal val accountColors = listOf("green", "blue", "purple", "orange", "pink", "gray")
