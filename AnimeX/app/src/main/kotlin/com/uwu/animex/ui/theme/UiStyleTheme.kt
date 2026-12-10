package com.uwu.animex.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.uwu.animex.data.local.AccentPalette
import com.uwu.animex.data.local.AppearanceSettings
import com.uwu.animex.data.local.ColorSpec
import com.uwu.animex.data.local.PaletteStyle
import com.uwu.animex.data.local.UiStyle
import com.uwu.animex.data.local.seedColor
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.Colors as MiuixColors
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle
import top.yukonga.miuix.kmp.theme.darkColorScheme as miuixDarkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme as miuixLightColorScheme

val LocalUiStyle = staticCompositionLocalOf { UiStyle.MATERIAL }

@Composable
@ReadOnlyComposable
fun isMiuixUi(): Boolean = LocalUiStyle.current == UiStyle.MIUIX

val MiuixMaterialShapes =
    Shapes(
        extraSmall = RoundedCornerShape(10.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

fun PaletteStyle.toMiuix(): ThemePaletteStyle =
    when (this) {
        PaletteStyle.TonalSpot -> ThemePaletteStyle.TonalSpot
        PaletteStyle.Neutral -> ThemePaletteStyle.Neutral
        PaletteStyle.Vibrant -> ThemePaletteStyle.Vibrant
        PaletteStyle.Expressive -> ThemePaletteStyle.Expressive
        PaletteStyle.Rainbow -> ThemePaletteStyle.Rainbow
        PaletteStyle.FruitSalad -> ThemePaletteStyle.FruitSalad
        PaletteStyle.Monochrome -> ThemePaletteStyle.Monochrome
        PaletteStyle.Fidelity -> ThemePaletteStyle.Fidelity
        PaletteStyle.Content -> ThemePaletteStyle.Content
        PaletteStyle.Cmf -> ThemePaletteStyle.Cmf
    }

fun ColorSpec.toMiuix(): ThemeColorSpec =
    when (this) {
        ColorSpec.SPEC_2021 -> ThemeColorSpec.Spec2021
        ColorSpec.SPEC_2025, ColorSpec.SPEC_2026 -> ThemeColorSpec.Spec2025
    }

@Composable
fun rememberMiuixThemeController(
    settings: AppearanceSettings,
    darkTheme: Boolean,
): ThemeController {
    val useMonet =
        (settings.dynamicColor && DynamicColorSupported) ||
            settings.customSeed != 0 ||
            settings.accent != AccentPalette.DEFAULT
    val mode =
        when {
            useMonet && darkTheme -> ColorSchemeMode.MonetDark
            useMonet -> ColorSchemeMode.MonetLight
            darkTheme -> ColorSchemeMode.Dark
            else -> ColorSchemeMode.Light
        }
    val keyColor =
        when {
            settings.dynamicColor && DynamicColorSupported -> null
            useMonet -> settings.seedColor
            else -> null
        }
    val paletteStyle = settings.paletteStyle.toMiuix()
    val colorSpec = settings.colorSpec.toMiuix()
    return remember(mode, keyColor, paletteStyle, colorSpec, darkTheme) {
        ThemeController(
            colorSchemeMode = mode,
            lightColors = miuixLightColorScheme(),
            darkColors = miuixDarkColorScheme(),
            keyColor = keyColor,
            colorSpec = colorSpec,
            paletteStyle = paletteStyle,
            isDark = darkTheme,
        )
    }
}

fun MiuixColors.toMaterialColorScheme(
    darkTheme: Boolean,
    amoled: Boolean,
    fallback: ColorScheme,
): ColorScheme {
    val bg =
        when {
            darkTheme && amoled -> Color.Black
            else -> surface
        }
    val card =
        when {
            darkTheme && amoled -> Color(0xFF141416)
            else -> surfaceContainer
        }
    val cardHigh =
        when {
            darkTheme && amoled -> Color(0xFF1E1E22)
            else -> surfaceContainerHigh
        }
    val cardHighest =
        when {
            darkTheme && amoled -> Color(0xFF28282C)
            else -> surfaceContainerHighest
        }
    val cardLow =
        when {
            darkTheme && amoled -> Color(0xFF0D0D0F)
            else -> background
        }
    return fallback.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = tertiaryContainer,
        onPrimaryContainer = onTertiaryContainer,
        secondary = secondaryVariant,
        onSecondary = onSecondaryVariant,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryVariant,
        tertiary = primaryVariant,
        onTertiary = onPrimaryVariant,
        tertiaryContainer = tertiaryContainerVariant,
        onTertiaryContainer = onTertiaryContainer,
        background = bg,
        onBackground = onSurface,
        surface = bg,
        onSurface = onSurface,
        surfaceVariant = cardHigh,
        onSurfaceVariant = onSurfaceVariantSummary,
        surfaceContainerLowest = bg,
        surfaceContainerLow = cardLow,
        surfaceContainer = card,
        surfaceContainerHigh = cardHigh,
        surfaceContainerHighest = cardHighest,
        outline = outline,
        outlineVariant = dividerLine,
        error = error,
        onError = onError,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer,
    )
}
