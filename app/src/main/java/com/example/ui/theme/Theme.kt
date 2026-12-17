package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = CapeEmerald,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD2EBE9),
    onPrimaryContainer = CapeEmerald,
    secondary = ProteaGold,
    onSecondary = Color.White,
    secondaryContainer = ProteaGoldSoft,
    onSecondaryContainer = Color(0xFF4A2E06),
    tertiary = SavannaTerracotta,
    onTertiary = Color.White,
    tertiaryContainer = SavannaTerracottaSoft,
    onTertiaryContainer = Color(0xFF5A1F10),
    background = IvoryBackground,
    onBackground = CharcoalInk,
    surface = CrispWhiteCard,
    onSurface = CharcoalInk,
    surfaceVariant = WarmSandSurface,
    onSurfaceVariant = MutedSlate,
    outline = HairlineSand,
    error = WarningCrimson,
    onError = Color.White,
    errorContainer = WarningCrimsonContainer,
    onErrorContainer = WarningCrimson
)

private val DarkColorScheme = darkColorScheme(
    primary = CoastalMint,
    onPrimary = Color(0xFF062527),
    primaryContainer = Color(0xFF174548),
    onPrimaryContainer = CoastalMint,
    secondary = WarmAmberDark,
    onSecondary = Color(0xFF332005),
    secondaryContainer = Color(0xFF4C3311),
    onSecondaryContainer = WarmAmberDark,
    tertiary = CoralTerraDark,
    onTertiary = Color(0xFF3B1308),
    tertiaryContainer = Color(0xFF5B2315),
    onTertiaryContainer = CoralTerraDark,
    background = KarooNightBackground,
    onBackground = IvoryTextDark,
    surface = KarooSurface,
    onSurface = IvoryTextDark,
    surfaceVariant = KarooSurfaceHigh,
    onSurfaceVariant = MutedStoneDark,
    outline = Color(0xFF2B4143),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SaTravelConciergeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
