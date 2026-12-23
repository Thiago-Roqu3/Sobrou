package com.sobrou.app.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

internal val Context.settings by preferencesDataStore(name = "sobrou_settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

class UserPreferences(
    context: Context,
) {
    private val store = context.applicationContext.settings
    private val themeKey = stringPreferencesKey("theme")
    private val setupKey = booleanPreferencesKey("setup_complete")

    private val lockKey = booleanPreferencesKey("require_unlock")
    private val hideKey = booleanPreferencesKey("hide_balance")
    val lockEnabled = store.data.map { it[lockKey] ?: false }
    val balanceHidden = store.data.map { it[hideKey] ?: false }

    suspend fun setLock(enabled: Boolean) {
        store.edit { it[lockKey] = enabled }
    }

    suspend fun setBalanceHidden(hidden: Boolean) {
        store.edit { it[hideKey] = hidden }
    }

    val theme =
        store.data.map { data ->
            ThemeMode.entries.find { it.name == data[themeKey] } ?: ThemeMode.SYSTEM
        }
    val setupComplete = store.data.map { it[setupKey] ?: false }

    suspend fun setTheme(mode: ThemeMode) {
        store.edit { it[themeKey] = mode.name }
    }

    suspend fun finishSetup() {
        store.edit { it[setupKey] = true }
    }
}
