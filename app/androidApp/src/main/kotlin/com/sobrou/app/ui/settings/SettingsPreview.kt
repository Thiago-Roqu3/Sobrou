package com.sobrou.app.ui.settings

import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.sobrou.app.data.preferences.ThemeMode
import com.sobrou.app.ui.theme.SobrouTheme
import java.time.YearMonth

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun LightSettingsPreview() = Example(dark = false)

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun DarkSettingsPreview() = Example(dark = true)

@Composable
private fun Example(dark: Boolean) {
    SobrouTheme(darkTheme = dark) {
        Surface(Modifier.safeDrawingPadding(), color = MaterialTheme.colorScheme.background) {
            SettingsScreen(YearMonth.of(2027, 3), 200000, if (dark) ThemeMode.DARK else ThemeMode.SYSTEM, "1.0") {}
        }
    }
}
