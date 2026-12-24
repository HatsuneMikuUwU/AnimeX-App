package com.uwu.animex.ui.theme

import android.os.Build
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.uwu.animex.R

private fun googleSansFlexFamily(
    roundness: Float,
    opticalSize: Float,
): FontFamily {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
        return FontFamily.SansSerif
    }
    val weights =
        listOf(
            FontWeight.Normal,
            FontWeight.Medium,
            FontWeight.SemiBold,
            FontWeight.Bold,
            FontWeight.ExtraBold,
            FontWeight.Black,
        )
    return FontFamily(
        weights.map { weight ->
            Font(
                resId = R.font.google_sans_flex,
                weight = weight,
                variationSettings =
                    FontVariation.Settings(
                        FontVariation.weight(weight.weight),
                        FontVariation.Setting("ROND", roundness),
                        FontVariation.Setting("opsz", opticalSize),
                    ),
            )
        },
    )
}

/** Rounded, optical-display Google Sans Flex for Material 3 Expressive headlines & emphasized titles. */
val ExpressiveDisplayFontFamily: FontFamily =
    googleSansFlexFamily(
        roundness = 100f,
        opticalSize = 36f,
    )

/** Clean, subtly softened Google Sans Flex for body prose, metadata, and UI labels. */
val ExpressiveBodyFontFamily: FontFamily =
    googleSansFlexFamily(
        roundness = 25f,
        opticalSize = 16f,
    )

private val CenteredLineHeightStyle =
    LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None,
    )

private fun m3Style(
    fontFamily: FontFamily,
    fontSize: Float,
    lineHeight: Float,
    fontWeight: FontWeight,
    letterSpacing: Float,
): TextStyle =
    TextStyle(
        fontFamily = fontFamily,
        fontSize = fontSize.sp,
        lineHeight = lineHeight.sp,
        fontWeight = fontWeight,
        letterSpacing = letterSpacing.sp,
        lineHeightStyle = CenteredLineHeightStyle,
    )

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val AppTypography =
    Typography(
        // Baseline Material 3 scale
        displayLarge = m3Style(ExpressiveDisplayFontFamily, 57f, 64f, FontWeight.Normal, -0.25f),
        displayMedium = m3Style(ExpressiveDisplayFontFamily, 45f, 52f, FontWeight.Normal, 0f),
        displaySmall = m3Style(ExpressiveDisplayFontFamily, 36f, 44f, FontWeight.Normal, 0f),
        headlineLarge = m3Style(ExpressiveDisplayFontFamily, 32f, 40f, FontWeight.Medium, -0.2f),
        headlineMedium = m3Style(ExpressiveDisplayFontFamily, 28f, 36f, FontWeight.Medium, -0.15f),
        headlineSmall = m3Style(ExpressiveDisplayFontFamily, 24f, 32f, FontWeight.SemiBold, -0.1f),
        titleLarge = m3Style(ExpressiveDisplayFontFamily, 22f, 28f, FontWeight.SemiBold, -0.1f),
        titleMedium = m3Style(ExpressiveBodyFontFamily, 16f, 24f, FontWeight.SemiBold, 0.1f),
        titleSmall = m3Style(ExpressiveBodyFontFamily, 14f, 20f, FontWeight.SemiBold, 0.1f),
        bodyLarge = m3Style(ExpressiveBodyFontFamily, 16f, 24f, FontWeight.Normal, 0.2f),
        bodyMedium = m3Style(ExpressiveBodyFontFamily, 14f, 20f, FontWeight.Normal, 0.15f),
        bodySmall = m3Style(ExpressiveBodyFontFamily, 12f, 16f, FontWeight.Normal, 0.25f),
        labelLarge = m3Style(ExpressiveBodyFontFamily, 14f, 20f, FontWeight.SemiBold, 0.1f),
        labelMedium = m3Style(ExpressiveBodyFontFamily, 12f, 16f, FontWeight.SemiBold, 0.35f),
        labelSmall = m3Style(ExpressiveBodyFontFamily, 11f, 16f, FontWeight.SemiBold, 0.4f),
        // Material 3 Expressive Emphasized scale
        displayLargeEmphasized = m3Style(ExpressiveDisplayFontFamily, 57f, 64f, FontWeight.Bold, -0.5f),
        displayMediumEmphasized = m3Style(ExpressiveDisplayFontFamily, 45f, 52f, FontWeight.Bold, -0.4f),
        displaySmallEmphasized = m3Style(ExpressiveDisplayFontFamily, 36f, 44f, FontWeight.Bold, -0.3f),
        headlineLargeEmphasized = m3Style(ExpressiveDisplayFontFamily, 32f, 40f, FontWeight.Bold, -0.3f),
        headlineMediumEmphasized = m3Style(ExpressiveDisplayFontFamily, 28f, 36f, FontWeight.Bold, -0.25f),
        headlineSmallEmphasized = m3Style(ExpressiveDisplayFontFamily, 24f, 32f, FontWeight.Bold, -0.2f),
        titleLargeEmphasized = m3Style(ExpressiveDisplayFontFamily, 22f, 28f, FontWeight.Bold, -0.15f),
        titleMediumEmphasized = m3Style(ExpressiveDisplayFontFamily, 16f, 24f, FontWeight.Bold, 0f),
        titleSmallEmphasized = m3Style(ExpressiveDisplayFontFamily, 14f, 20f, FontWeight.Bold, 0.1f),
        bodyLargeEmphasized = m3Style(ExpressiveBodyFontFamily, 16f, 24f, FontWeight.Medium, 0.15f),
        bodyMediumEmphasized = m3Style(ExpressiveBodyFontFamily, 14f, 20f, FontWeight.Medium, 0.15f),
        bodySmallEmphasized = m3Style(ExpressiveBodyFontFamily, 12f, 16f, FontWeight.Medium, 0.25f),
        labelLargeEmphasized = m3Style(ExpressiveBodyFontFamily, 14f, 20f, FontWeight.Bold, 0.1f),
        labelMediumEmphasized = m3Style(ExpressiveBodyFontFamily, 12f, 16f, FontWeight.Bold, 0.35f),
        labelSmallEmphasized = m3Style(ExpressiveBodyFontFamily, 11f, 16f, FontWeight.Bold, 0.4f),
    )
