package com.lumi.player.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA899FF),
    onPrimary = Color(0xFF1D1060),
    primaryContainer = Color(0xFF3B2F94),
    onPrimaryContainer = Color(0xFFE6E0FF),
    secondary = Color(0xFF55DCC8),
    onSecondary = Color(0xFF00382F),
    secondaryContainer = Color(0xFF0F4F45),
    onSecondaryContainer = Color(0xFFB4F5E9),
    background = Color(0xFF0F1015),
    onBackground = Color(0xFFE5E1E9),
    surface = Color(0xFF0F1015),
    onSurface = Color(0xFFE5E1E9),
    surfaceVariant = Color(0xFF292B35),
    onSurfaceVariant = Color(0xFFC8C6D2),
    surfaceContainerLow = Color(0xFF15161C),
    surfaceContainer = Color(0xFF1A1B22),
    surfaceContainerHigh = Color(0xFF22232B),
    surfaceContainerHighest = Color(0xFF2B2C35),
    outline = Color(0xFF918F9C),
    outlineVariant = Color(0xFF42434D),
    error = Color(0xFFFFB4AB)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF5B4BDB),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE4DFFF),
    onPrimaryContainer = Color(0xFF170A72),
    secondary = Color(0xFF00796B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFB4F5E9),
    onSecondaryContainer = Color(0xFF00201B),
    background = Color(0xFFF7F7FB),
    onBackground = Color(0xFF1B1B21),
    surface = Color(0xFFF7F7FB),
    onSurface = Color(0xFF1B1B21),
    surfaceVariant = Color(0xFFE4E1EC),
    onSurfaceVariant = Color(0xFF47464F),
    surfaceContainerLow = Color(0xFFF1F0F7),
    surfaceContainer = Color(0xFFEBEAF2),
    surfaceContainerHigh = Color(0xFFE5E4EC),
    surfaceContainerHighest = Color(0xFFDFDEE6),
    outline = Color(0xFF787680),
    outlineVariant = Color(0xFFC8C5D0)
)

private val LumiShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/**
 * @param themeMode 0 theo hệ thống, 1 sáng, 2 tối
 */
@Composable
fun LumiTheme(
    themeMode: Int = 0,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val ctx = LocalContext.current
    val scheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = scheme, shapes = LumiShapes, content = content)
}
