package com.sobrou.app.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

internal val Context.settings by preferencesDataStore(name = "sobrou_settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class Palette { GREEN, BLUE, VIOLET, CLAY }

enum class LimitView { BAR, CATEGORY, EXPENSE }

class UserPreferences(
    context: Context,
) {
    private val store = context.applicationContext.settings
    private val themeKey = stringPreferencesKey("theme")
    private val paletteKey = stringPreferencesKey("palette")
    private val limitViewKey = stringPreferencesKey("limit_view")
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

    val palette = store.data.map { data ->
        Palette.entries.find { it.name == data[paletteKey] } ?: Palette.GREEN
    }
    val limitView = store.data.map { data ->
        LimitView.entries.find { it.name == data[limitViewKey] } ?: LimitView.BAR
    }

    suspend fun setPalette(palette: Palette) {
        store.edit { it[paletteKey] = palette.name }
    }

    suspend fun setLimitView(view: LimitView) {
        store.edit { it[limitViewKey] = view.name }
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
