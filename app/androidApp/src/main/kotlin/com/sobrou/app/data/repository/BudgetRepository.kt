package com.sobrou.app.data.repository

import com.sobrou.app.data.local.MonthlyBudgetEntity
import com.sobrou.app.data.local.SobrouDao
import com.sobrou.app.data.preferences.UserPreferences
import java.time.YearMonth
import kotlinx.coroutines.flow.first

class BudgetRepository(private val dao: SobrouDao, private val preferences: UserPreferences) {
    suspend fun limit(month: YearMonth): Long? {
        val saved = dao.budget(month.toString()).first() ?: return null
        // Recupera uma configuração interrompida após a gravação no Room.
        if (!preferences.setupComplete.first()) preferences.finishSetup()
        return saved.limitCents
    }

    suspend fun save(month: YearMonth, cents: Long) {
        require(cents > 0)
        dao.saveBudget(MonthlyBudgetEntity(month.toString(), cents))
        preferences.finishSetup()
    }
}
