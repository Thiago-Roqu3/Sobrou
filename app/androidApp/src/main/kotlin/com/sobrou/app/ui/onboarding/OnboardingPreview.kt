package com.sobrou.app.ui.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.sobrou.app.ui.theme.SobrouTheme

@Preview(name = "Claro", locale = "pt-rBR", widthDp = 360, heightDp = 720)
@Composable
private fun LightPreview() {
    SobrouTheme(darkTheme = false) { OnboardingScreen(SetupState(loading = false)) { } }
}

@Preview(name = "Escuro", locale = "pt-rBR", widthDp = 360, heightDp = 720)
@Composable
private fun DarkPreview() {
    SobrouTheme(darkTheme = true) { OnboardingScreen(SetupState(loading = false)) { } }
}
