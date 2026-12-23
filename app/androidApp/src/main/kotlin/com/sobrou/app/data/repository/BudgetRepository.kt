package com.sobrou.app.data.repository

import com.sobrou.app.data.local.MonthlyBudgetEntity
import com.sobrou.app.data.local.SobrouDao
import com.sobrou.app.data.preferences.UserPreferences
import kotlinx.coroutines.flow.first
import java.time.YearMonth

class BudgetRepository(
    private val dao: SobrouDao,
    private val preferences: UserPreferences,
) {
    suspend fun limit(month: YearMonth): Long? {
        val limit = dao.budget(month.toString()).first()?.limitCents ?: return null
        // Recupera uma configuração interrompida após a gravação no Room.
        if (!preferences.setupComplete.first()) preferences.finishSetup()
        return limit
    }

    suspend fun save(
        month: YearMonth,
        cents: Long,
    ) {
        require(cents > 0)
        dao.saveBudget(MonthlyBudgetEntity(month.toString(), cents))
        preferences.finishSetup()
    }
}
