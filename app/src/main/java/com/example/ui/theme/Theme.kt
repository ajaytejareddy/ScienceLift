package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM
}

@Immutable
data class ScienceLiftExtendedColors(
    val emerald: Color,
    val emeraldSurface: Color,
    val emeraldBorder: Color,
    val prGold: Color,
    val prGoldSurface: Color,
    val prGoldBorder: Color,
    val cardBorder: Color,
    val activeBorder: Color,
    val effortEasy: Color,
    val effortModerate: Color,
    val effortHard: Color,
    val effortFailure: Color,
    val surfaceElevated: Color
)

private val DarkExtendedColors = ScienceLiftExtendedColors(
    emerald = HypertrophyEmerald,
    emeraldSurface = EmeraldTintBg,
    emeraldBorder = EmeraldBorder,
    prGold = PrGold,
    prGoldSurface = PrGoldBg,
    prGoldBorder = PrGoldBorder,
    cardBorder = SlateBorder,
    activeBorder = ElectricCobalt,
    effortEasy = EffortEasy,
    effortModerate = EffortModerate,
    effortHard = EffortHard,
    effortFailure = EffortFailure,
    surfaceElevated = SlateSurfaceElevated
)

private val LightExtendedColors = ScienceLiftExtendedColors(
    emerald = EmeraldLight,
    emeraldSurface = EmeraldTintLight,
    emeraldBorder = EmeraldBorderLight,
    prGold = PrGoldLight,
    prGoldSurface = PrGoldBgLight,
    prGoldBorder = PrGoldBorderLight,
    cardBorder = LabBorderLight,
    activeBorder = CobaltLight,
    effortEasy = Color(0xFF0D9488),
    effortModerate = Color(0xFFD97706),
    effortHard = Color(0xFFEA580C),
    effortFailure = Color(0xFFDC2626),
    surfaceElevated = LabSurfaceVariantLight
)

val LocalScienceLiftColors = staticCompositionLocalOf { DarkExtendedColors }

private val DarkColorScheme = darkColorScheme(
    primary = ElectricCobalt,
    onPrimary = OnCobaltDark,
    primaryContainer = ElectricCobaltContainer,
    onPrimaryContainer = Color(0xFFD6E6FF),
    secondary = HypertrophyEmerald,
    onSecondary = Color(0xFF042218),
    secondaryContainer = EmeraldTintBg,
    onSecondaryContainer = HypertrophyEmerald,
    tertiary = PrGold,
    onTertiary = Color(0xFF281900),
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = SlateSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    outline = SlateBorder,
    outlineVariant = Color(0xFF1F2937),
    inverseSurface = SlateSurfaceElevated,
    inverseOnSurface = TextPrimaryDark,
    inversePrimary = ElectricCobalt,
    error = EffortFailure,
    onError = Color(0xFF2B0707)
)

private val LightColorScheme = lightColorScheme(
    primary = CobaltLight,
    onPrimary = Color.White,
    primaryContainer = CobaltContainerLight,
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = EmeraldLight,
    onSecondary = Color.White,
    secondaryContainer = EmeraldTintLight,
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = PrGoldLight,
    onTertiary = Color.White,
    background = LabBgLight,
    onBackground = TextPrimaryLight,
    surface = LabSurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = LabSurfaceVariantLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = LabBorderLight,
    outlineVariant = Color(0xFFE2E8F0),
    inverseSurface = Color(0xFF182234),
    inverseOnSurface = Color(0xFFF8FAFC),
    inversePrimary = ElectricCobalt,
    error = Color(0xFFDC2626),
    onError = Color.White
)

@Composable
fun ScienceLiftTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDarkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (useDarkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalScienceLiftColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
