package com.sobrou.app

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.core.content.edit
import java.util.Locale

internal val languages = linkedMapOf(
    "pt-BR" to "Português (Brasil)",
    "pt-PT" to "Português (Portugal)",
    "en" to "English",
    "es" to "Español",
    "fr" to "Français",
    "it" to "Italiano",
    "de" to "Deutsch",
    "ja" to "日本語",
    "ko" to "한국어",
    "zh-Hans" to "简体中文",
)

private fun Context.languageStore() = getSharedPreferences("language", Context.MODE_PRIVATE)

internal fun Context.languageTag(): String {
    if (Build.VERSION.SDK_INT >= 33) {
        val locales = getSystemService(LocaleManager::class.java).applicationLocales
        if (locales.isEmpty) return ""
        val locale = locales[0]
        return languages.keys.firstOrNull { it == locale.toLanguageTag() }
            ?: languages.keys.firstOrNull { it.substringBefore('-') == locale.language }.orEmpty()
    }
    return languageStore().getString("tag", "").orEmpty().takeIf { it in languages }.orEmpty()
}

internal fun withLanguage(base: Context): Context {
    if (Build.VERSION.SDK_INT >= 33) return base
    val tag = base.languageTag()
    if (tag.isEmpty()) return base
    val config = Configuration(base.resources.configuration)
    config.setLocale(Locale.forLanguageTag(tag))
    return base.createConfigurationContext(config)
}

internal fun MainActivity.selectLanguage(tag: String) {
    require(tag.isEmpty() || tag in languages)
    if (tag == languageTag()) return
    if (Build.VERSION.SDK_INT >= 33) {
        getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tag)
    } else {
        languageStore().edit { putString("tag", tag) }
        recreate()
    }
}
