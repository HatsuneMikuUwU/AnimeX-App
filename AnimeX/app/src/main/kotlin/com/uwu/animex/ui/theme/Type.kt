package com.uwu.animex.ui.theme

import android.content.Context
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
import com.uwu.animex.data.local.AppFontFamily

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
fun createAppTypography(
    displayFamily: FontFamily,
    bodyFamily: FontFamily = displayFamily,
): Typography =
    Typography(
        // Baseline Material 3 scale
        displayLarge = m3Style(displayFamily, 57f, 64f, FontWeight.Normal, -0.25f),
        displayMedium = m3Style(displayFamily, 45f, 52f, FontWeight.Normal, 0f),
        displaySmall = m3Style(displayFamily, 36f, 44f, FontWeight.Normal, 0f),
        headlineLarge = m3Style(displayFamily, 32f, 40f, FontWeight.Medium, -0.2f),
        headlineMedium = m3Style(displayFamily, 28f, 36f, FontWeight.Medium, -0.15f),
        headlineSmall = m3Style(displayFamily, 24f, 32f, FontWeight.SemiBold, -0.1f),
        titleLarge = m3Style(displayFamily, 22f, 28f, FontWeight.SemiBold, -0.1f),
        titleMedium = m3Style(bodyFamily, 16f, 24f, FontWeight.SemiBold, 0.1f),
        titleSmall = m3Style(bodyFamily, 14f, 20f, FontWeight.SemiBold, 0.1f),
        bodyLarge = m3Style(bodyFamily, 16f, 24f, FontWeight.Normal, 0.2f),
        bodyMedium = m3Style(bodyFamily, 14f, 20f, FontWeight.Normal, 0.15f),
        bodySmall = m3Style(bodyFamily, 12f, 16f, FontWeight.Normal, 0.25f),
        labelLarge = m3Style(bodyFamily, 14f, 20f, FontWeight.SemiBold, 0.1f),
        labelMedium = m3Style(bodyFamily, 12f, 16f, FontWeight.SemiBold, 0.35f),
        labelSmall = m3Style(bodyFamily, 11f, 16f, FontWeight.SemiBold, 0.4f),
        // Material 3 Expressive Emphasized scale
        displayLargeEmphasized = m3Style(displayFamily, 57f, 64f, FontWeight.Bold, -0.5f),
        displayMediumEmphasized = m3Style(displayFamily, 45f, 52f, FontWeight.Bold, -0.4f),
        displaySmallEmphasized = m3Style(displayFamily, 36f, 44f, FontWeight.Bold, -0.3f),
        headlineLargeEmphasized = m3Style(displayFamily, 32f, 40f, FontWeight.Bold, -0.3f),
        headlineMediumEmphasized = m3Style(displayFamily, 28f, 36f, FontWeight.Bold, -0.25f),
        headlineSmallEmphasized = m3Style(displayFamily, 24f, 32f, FontWeight.Bold, -0.2f),
        titleLargeEmphasized = m3Style(displayFamily, 22f, 28f, FontWeight.Bold, -0.15f),
        titleMediumEmphasized = m3Style(displayFamily, 16f, 24f, FontWeight.Bold, 0f),
        titleSmallEmphasized = m3Style(displayFamily, 14f, 20f, FontWeight.Bold, 0.1f),
        bodyLargeEmphasized = m3Style(bodyFamily, 16f, 24f, FontWeight.Medium, 0.15f),
        bodyMediumEmphasized = m3Style(bodyFamily, 14f, 20f, FontWeight.Medium, 0.15f),
        bodySmallEmphasized = m3Style(bodyFamily, 12f, 16f, FontWeight.Medium, 0.25f),
        labelLargeEmphasized = m3Style(bodyFamily, 14f, 20f, FontWeight.Bold, 0.1f),
        labelMediumEmphasized = m3Style(bodyFamily, 12f, 16f, FontWeight.Bold, 0.35f),
        labelSmallEmphasized = m3Style(bodyFamily, 11f, 16f, FontWeight.Bold, 0.4f),
    )

val AppTypography: Typography =
    createAppTypography(
        displayFamily = ExpressiveDisplayFontFamily,
        bodyFamily = ExpressiveBodyFontFamily,
    )

private val SystemTypography: Typography by lazy { createAppTypography(FontFamily.Default) }
private val SansSerifTypography: Typography by lazy { createAppTypography(FontFamily.SansSerif) }
private val SerifTypography: Typography by lazy { createAppTypography(FontFamily.Serif) }
private val MonospaceTypography: Typography by lazy { createAppTypography(FontFamily.Monospace) }

fun resolveAppTypography(
    context: Context,
    fontFamily: AppFontFamily,
    customFontFile: String,
): Typography =
    when (fontFamily) {
        AppFontFamily.GOOGLE_SANS_FLEX -> AppTypography
        AppFontFamily.SYSTEM -> SystemTypography
        AppFontFamily.SANS_SERIF -> SansSerifTypography
        AppFontFamily.SERIF -> SerifTypography
        AppFontFamily.MONOSPACE -> MonospaceTypography
        AppFontFamily.CUSTOM ->
            CustomFontManager
                .loadComposeFontFamily(context, customFontFile)
                ?.let { createAppTypography(it) }
                ?: AppTypography
    }
