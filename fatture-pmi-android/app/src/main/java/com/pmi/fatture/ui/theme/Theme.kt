package com.pmi.fatture.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val BrandBlue = Color(0xFF007AFF)
val BrandBlueDark = Color(0xFF0063D6)
val BrandNavy = Color(0xFF1D1D1F)
val BrandText = Color(0xFF1D1D1F)
val BrandMuted = Color(0xFF6E6E73)
val BrandCanvas = Color(0xFFF6F6F6)
val BrandSidebar = Color(0xFFECECF0)
val BrandSidebarHover = Color(0xFFE2E2E7)
val BrandBorder = Color(0xFFD2D2D7)
val BrandSeparator = Color(0xFFE5E5EA)
val StatBlue = Color(0xFFE8F2FF)
val StatGreen = Color(0xFFE5FAF0)
val StatPurple = Color(0xFFF6E9FB)
val StatAmber = Color(0xFFFFF7DE)
val StatGreenText = Color(0xFF248A3D)
val StatPurpleText = Color(0xFF891CA6)
val StatAmberText = Color(0xFFC47000)
val BestRevenueColor = Color(0xFF007AFF)
val WorstRevenueColor = Color(0xFF64D2FF)
val BestPayerColor = Color(0xFF34C759)
val WorstPayerColor = Color(0xFFFF3B30)
val NeutralCustomerColor = Color(0xFFCBD5E1)

private val AppColorScheme = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE1EAFE),
    onPrimaryContainer = BrandBlueDark,
    secondary = BrandBlueDark,
    onSecondary = Color.White,
    background = BrandCanvas,
    onBackground = BrandText,
    surface = Color.White,
    onSurface = BrandText,
    surfaceVariant = BrandSidebar,
    onSurfaceVariant = BrandMuted,
    outline = BrandBorder,
    error = Color(0xFFFF3B30)
)

@Composable
fun FattureTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppColorScheme,
        shapes = Shapes(
            small = RoundedCornerShape(6.dp),
            medium = RoundedCornerShape(10.dp),
            large = RoundedCornerShape(12.dp)
        ),
        content = content
    )
}
