package com.sobrou.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val ScreenPadding = 20.dp
val CardGap = 16.dp

private val Light =
    lightColorScheme(
        primary = Color(0xFF00875A),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD6F7E6),
        onPrimaryContainer = Color(0xFF005337),
        tertiaryContainer = Color(0xFFFFEDBB),
        onTertiaryContainer = Color(0xFF624600),
        errorContainer = Color(0xFFFFE2DF),
        onErrorContainer = Color(0xFF8D201C),
        background = Color(0xFFF5F6F8),
        surface = Color.White,
        onBackground = Color(0xFF17211D),
        onSurface = Color(0xFF17211D),
        onSurfaceVariant = Color(0xFF52605A),
    )

private val Dark =
    darkColorScheme(
        primary = Color(0xFF70E2AF),
        onPrimary = Color(0xFF003823),
        primaryContainer = Color(0xFF123F31),
        onPrimaryContainer = Color(0xFF99F3C8),
        tertiaryContainer = Color(0xFF493812),
        onTertiaryContainer = Color(0xFFFFDF84),
        errorContainer = Color(0xFF542321),
        onErrorContainer = Color(0xFFFFB4AB),
        background = Color(0xFF111315),
        surface = Color(0xFF1C1F22),
        onBackground = Color(0xFFF1F5F3),
        onSurface = Color(0xFFF1F5F3),
        onSurfaceVariant = Color(0xFFBAC7C0),
    )

private val Defaults = Typography()
private val SobrouType =
    Typography(
        displaySmall =
            Defaults.displaySmall.copy(
                fontSize = 38.sp,
                lineHeight = 46.sp,
                fontWeight = FontWeight.Bold,
            ),
        titleLarge = Defaults.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = Defaults.labelLarge.copy(fontWeight = FontWeight.Medium),
    )

@Composable
fun SobrouTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) Dark else Light,
        typography = SobrouType,
        shapes = Shapes(large = RoundedCornerShape(24.dp)),
        content = content,
    )
}
