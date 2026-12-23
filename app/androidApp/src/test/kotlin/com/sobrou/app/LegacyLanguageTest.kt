package com.sobrou.app

import android.content.Context
import androidx.core.content.edit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], application = TestApplication::class)
class LegacyLanguageTest {
    @Test fun regionalPortugueseAndSystemFallback() {
        val base = RuntimeEnvironment.getApplication()
        val preferences = base.getSharedPreferences("language", Context.MODE_PRIVATE)
        for ((tag, title) in listOf("pt-PT" to "Definições", "pt-BR" to "Ajustes", "ko" to "설정", "zh-Hans" to "设置")) {
            preferences.edit { putString("tag", tag) }
            assertEquals(title, withLanguage(base).getString(R.string.settings))
        }
        preferences.edit { putString("tag", "") }
        assertSame(base, withLanguage(base))
    }
}
