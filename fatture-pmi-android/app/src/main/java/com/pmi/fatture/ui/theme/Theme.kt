package com.pmi.fatture.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val BrandBlue = Color(0xFF1E5AEF)
val BrandBlueDark = Color(0xFF1646C7)
val BrandNavy = Color(0xFF0B1526)
val BrandInk = Color(0xFF122033)
val BrandText = Color(0xFF152033)
val BrandMuted = Color(0xFF64748B)
val BrandCanvas = Color(0xFFE8EEF6)
val BrandBorder = Color(0xFFD5DEEA)
val BrandTeal = Color(0xFF0D8A78)
val BrandGlow = Color(0xFF3D7CFF)

val StatBlue = Color(0xFFDCE8FF)
val StatGreen = Color(0xFFD8F5EC)
val StatPurple = Color(0xFFE8EEFF)
val StatAmber = Color(0xFFFFF1D6)
val StatGreenText = Color(0xFF0F7A63)
val StatPurpleText = Color(0xFF3557C8)
val StatAmberText = Color(0xFFA86B10)

val LoginGradient = Brush.verticalGradient(
    colors = listOf(
        Color(0xFF0B1526),
        Color(0xFF132844),
        Color(0xFF1A3A6E),
        Color(0xFF1E5AEF)
    )
)

val SoftCanvasGradient = Brush.verticalGradient(
    colors = listOf(
        Color(0xFFF3F6FB),
        BrandCanvas,
        Color(0xFFE3EAF5)
    )
)

private val LightColorScheme = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE8FF),
    onPrimaryContainer = BrandBlueDark,
    secondary = BrandTeal,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5F3EC),
    onSecondaryContainer = Color(0xFF065F52),
    tertiary = BrandGlow,
    background = BrandCanvas,
    onBackground = BrandText,
    surface = Color.White,
    onSurface = BrandText,
    surfaceVariant = Color(0xFFEDF2F8),
    onSurfaceVariant = BrandMuted,
    outline = BrandBorder,
    error = Color(0xFFC43B44),
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF8AB4FF),
    onPrimary = Color(0xFF002B75),
    primaryContainer = Color(0xFF1E3A67),
    onPrimaryContainer = Color(0xFFDCE8FF),
    secondary = Color(0xFF5EE0C8),
    onSecondary = Color(0xFF00382F),
    secondaryContainer = Color(0xFF0F3D36),
    onSecondaryContainer = Color(0xFFD5F3EC),
    tertiary = BrandGlow,
    background = Color(0xFF0B1526),
    onBackground = Color(0xFFE8EEF6),
    surface = Color(0xFF122033),
    onSurface = Color(0xFFE8EEF6),
    surfaceVariant = Color(0xFF1A2A40),
    onSurfaceVariant = Color(0xFFA9BAD4),
    outline = Color(0xFF3A4A63),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

@Composable
fun FattureTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = AppTypography,
        shapes = Shapes(
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(22.dp)
        ),
        content = content
    )
}
