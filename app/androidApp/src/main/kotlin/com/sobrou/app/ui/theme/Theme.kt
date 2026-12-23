package com.sobrou.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sobrou.app.data.preferences.Palette

val ScreenPadding = 20.dp
val CardGap = 16.dp

private val Light =
    lightColorScheme(
        primary = Color(0xFF00764F),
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

internal fun paletteScheme(palette: Palette, dark: Boolean): ColorScheme {
    val base = if (dark) Dark else Light
    val accents = when (palette) {
        Palette.BLUE -> Accent(0xFF1858A8, 0xFFDDEBFF, 0xFF102F57, 0xFFABCFFF)
        Palette.VIOLET -> Accent(0xFF6741AC, 0xFFEDE2FF, 0xFF39215F, 0xFFD7BDFF)
        Palette.CLAY -> Accent(0xFF994127, 0xFFFFE4D8, 0xFF542514, 0xFFFFB699)
        Palette.GREEN -> return base
    }
    val primary = if (dark) Color(accents.bright) else Color(accents.deep)
    val container = if (dark) Color(accents.shade) else Color(accents.tint)
    val ink = if (dark) Color(accents.tint) else Color(accents.shade)
    return base.copy(
        primary = primary,
        onPrimary = if (dark) Color(accents.shade) else Color.White,
        primaryContainer = container,
        onPrimaryContainer = ink,
        secondaryContainer = container,
        onSecondaryContainer = ink,
        surfaceTint = primary,
    )
}

private class Accent(val deep: Long, val tint: Long, val shade: Long, val bright: Long)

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
    palette: Palette = Palette.GREEN,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = androidx.compose.runtime.remember(palette, darkTheme) { paletteScheme(palette, darkTheme) },
        typography = SobrouType,
        shapes = Shapes(large = RoundedCornerShape(24.dp)),
        content = content,
    )
}
