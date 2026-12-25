package com.uwu.animex.data.local

import android.content.Context
import androidx.compose.ui.graphics.Color
import com.uwu.animex.R
import com.uwu.animex.core.storage.PrefKeys
import com.uwu.animex.ui.background.BackgroundType
import com.uwu.animex.ui.background.RandomInterval
import com.uwu.animex.ui.theme.COLOR_ANIM_DEFAULT_MS
import com.uwu.animex.ui.theme.FONT_SCALE_DEFAULT
import com.uwu.animex.ui.theme.HOME_CARD_SCALE_DEFAULT
import com.uwu.animex.ui.theme.UI_SCALE_DEFAULT
import com.uwu.animex.ui.theme.coerceToColorAnimMs
import com.uwu.animex.ui.theme.coerceToFontScale
import com.uwu.animex.ui.theme.coerceToHomeCardScale
import com.uwu.animex.ui.theme.coerceToUiScale
import com.uwu.animex.ui.util.RefreshRateType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(
    private val labelProvider: () -> String,
) {
    SYSTEM({ AppStrings.get(R.string.theme_system) }),
    LIGHT({ AppStrings.get(R.string.theme_light) }),
    DARK({ AppStrings.get(R.string.theme_dark) }),

    ;

    val label: String
        get() = labelProvider()
}

enum class AccentPalette(
    private val labelProvider: () -> String,
    val seed: Color,
) {
    DEFAULT({ AppStrings.get(R.string.str_default) }, Color(0xFF415F91)),
    OLIVE({ AppStrings.get(R.string.str_olive) }, Color(0xFF4A672D)),
    PINK({ "Pink" }, Color(0xFFB94073)),
    RED({ AppStrings.get(R.string.str_red) }, Color(0xFFBA1A1A)),
    ORANGE({ AppStrings.get(R.string.str_orange) }, Color(0xFF944A00)),
    AMBER({ "Amber" }, Color(0xFF8C5300)),
    YELLOW({ AppStrings.get(R.string.str_yellow) }, Color(0xFF795900)),
    LIME({ "Lemon" }, Color(0xFF5E6400)),
    GREEN({ AppStrings.get(R.string.str_green) }, Color(0xFF006D39)),
    CYAN({ AppStrings.get(R.string.str_cyan) }, Color(0xFF006A64)),
    TEAL({ "Teal" }, Color(0xFF006874)),
    LIGHT_BLUE({ AppStrings.get(R.string.str_light_blue) }, Color(0xFF00639B)),
    BLUE({ AppStrings.get(R.string.str_blue) }, Color(0xFF335BBC)),
    INDIGO({ "Indigo" }, Color(0xFF5355A9)),
    PURPLE({ AppStrings.get(R.string.str_purple) }, Color(0xFF6750A4)),
    DEEP_PURPLE({ AppStrings.get(R.string.str_deep_purple) }, Color(0xFF7E42A4)),
    BLUE_GREY({ AppStrings.get(R.string.str_blue_grey) }, Color(0xFF575D7E)),
    BROWN({ AppStrings.get(R.string.str_brown) }, Color(0xFF7D524A)),
    GREY({ AppStrings.get(R.string.str_grey) }, Color(0xFF5F6162)),

    ;

    val label: String
        get() = labelProvider()
}

enum class PaletteStyle(
    val label: String,
) {
    TonalSpot("Tonal Spot"),
    Neutral("Neutral"),
    Vibrant("Vibrant"),
    Expressive("Expressive"),
    Rainbow("Rainbow"),
    FruitSalad("Fruit Salad"),
    Monochrome("Monochrome"),
    Fidelity("Fidelity"),
    Content("Content"),
    Cmf("CMF"),
    ;

    val supportsSpec2025: Boolean
        get() = this == TonalSpot || this == Neutral || this == Vibrant || this == Expressive

    val forcesSpec2026: Boolean
        get() = this == Cmf

    val offeredSpecs: List<ColorSpec>
        get() =
            when {
                forcesSpec2026 -> listOf(ColorSpec.SPEC_2026)
                supportsSpec2025 -> listOf(ColorSpec.SPEC_2021, ColorSpec.SPEC_2025, ColorSpec.SPEC_2026)
                else -> listOf(ColorSpec.SPEC_2021, ColorSpec.SPEC_2026)
            }
}

enum class BarEffect(
    val label: String,
) {
    BLUR("Blur"),
    LIQUID_GLASS("Liquid glass"),
}

enum class NavigationBarStyle(
    private val labelProvider: () -> String,
) {
    FLOATING({ AppStrings.get(R.string.str_nav_bar_floating) }),
    MATERIAL({ AppStrings.get(R.string.str_nav_bar_material) }),

    ;

    val label: String
        get() = labelProvider()
}

enum class PredictiveBackAnimation(
    val value: String,
    private val labelProvider: () -> String,
) {
    None("none", { AppStrings.get(R.string.str_predictive_back_none) }),
    AOSP("aosp", { AppStrings.get(R.string.str_predictive_back_aosp) }),
    MIUIX("miuix", { AppStrings.get(R.string.str_predictive_back_miuix) }),
    Scale("scale", { AppStrings.get(R.string.str_predictive_back_scale) }),
    Classic("ksu_classic", { AppStrings.get(R.string.str_predictive_back_classic) }),

    ;

    val label: String
        get() = labelProvider()

    companion object {
        fun fromValueOrDefault(value: String): PredictiveBackAnimation =
            entries.find { it.value == value || it.name == value } ?: MIUIX
    }
}

enum class PredictiveBackExitDirection(
    val value: String,
    private val labelProvider: () -> String,
) {
    FOLLOW_GESTURE("follow_gesture", { AppStrings.get(R.string.str_predictive_back_exit_follow_gesture) }),
    ALWAYS_RIGHT("always_right", { AppStrings.get(R.string.str_predictive_back_exit_always_right) }),
    ALWAYS_LEFT("always_left", { AppStrings.get(R.string.str_predictive_back_exit_always_left) }),

    ;

    val label: String
        get() = labelProvider()

    companion object {
        fun fromValueOrDefault(value: String): PredictiveBackExitDirection =
            entries.find { it.value == value || it.name == value } ?: ALWAYS_RIGHT
    }
}

enum class AppFontFamily(
    private val labelProvider: () -> String,
) {
    GOOGLE_SANS_FLEX({ "Google Sans Flex" }),
    SYSTEM({ AppStrings.get(R.string.str_font_system) }),
    SANS_SERIF({ "Sans Serif" }),
    SERIF({ "Serif" }),
    MONOSPACE({ "Monospace" }),
    CUSTOM({ AppStrings.get(R.string.str_font_custom) }),

    ;

    val label: String
        get() = labelProvider()
}

enum class ColorSpec(
    val label: String,
) {
    SPEC_2021("Material 3 (2021)"),
    SPEC_2025("Expressive (2025)"),
    SPEC_2026("Expressive (2026)"),
}

data class RoleOverrides(
    val primary: Int = 0,
    val secondary: Int = 0,
    val tertiary: Int = 0,
    val neutral: Int = 0,
    val neutralVariant: Int = 0,
    val error: Int = 0,
) {
    val isEmpty: Boolean
        get() = primary == 0 && secondary == 0 && tertiary == 0 && neutral == 0 && neutralVariant == 0 && error == 0

    val count: Int
        get() = listOf(primary, secondary, tertiary, neutral, neutralVariant, error).count { it != 0 }
}

enum class PaletteRole(
    val label: String,
) {
    PRIMARY("Primary"),
    SECONDARY("Secondary"),
    TERTIARY("Tertiary"),
    NEUTRAL("Neutral"),
    NEUTRAL_VARIANT("Neutral variant"),
    ERROR("Error"),
}

fun RoleOverrides.get(role: PaletteRole): Int =
    when (role) {
        PaletteRole.PRIMARY -> primary
        PaletteRole.SECONDARY -> secondary
        PaletteRole.TERTIARY -> tertiary
        PaletteRole.NEUTRAL -> neutral
        PaletteRole.NEUTRAL_VARIANT -> neutralVariant
        PaletteRole.ERROR -> error
    }

fun RoleOverrides.withRole(
    role: PaletteRole,
    argb: Int,
): RoleOverrides =
    when (role) {
        PaletteRole.PRIMARY -> copy(primary = argb)
        PaletteRole.SECONDARY -> copy(secondary = argb)
        PaletteRole.TERTIARY -> copy(tertiary = argb)
        PaletteRole.NEUTRAL -> copy(neutral = argb)
        PaletteRole.NEUTRAL_VARIANT -> copy(neutralVariant = argb)
        PaletteRole.ERROR -> copy(error = argb)
    }

enum class ContrastPreset(
    private val labelProvider: () -> String,
    val value: Float,
) {
    REDUCED({ AppStrings.get(R.string.str_low) }, -1f),
    STANDARD({ AppStrings.get(R.string.str_standard) }, 0f),
    MEDIUM({ AppStrings.get(R.string.str_medium) }, 0.5f),
    HIGH({ AppStrings.get(R.string.str_high) }, 1f),

    ;

    val label: String
        get() = labelProvider()
}

const val PROGRESSIVE_BLUR_RADIUS_MIN = 0
const val PROGRESSIVE_BLUR_RADIUS_MAX = 60
const val PROGRESSIVE_BLUR_RADIUS_DEFAULT = 25

const val CONTRAST_MIN = -1f
const val CONTRAST_MAX = 1f
const val CONTRAST_STEP = 0.1f

fun Float.coerceToContrast(): Float =
    (Math.round(coerceIn(CONTRAST_MIN, CONTRAST_MAX) / CONTRAST_STEP) * CONTRAST_STEP).let {
        if (kotlin.math.abs(it) < 0.01f) 0f else it
    }

fun Float.contrastLabel(): String {
    ContrastPreset.entries.firstOrNull { kotlin.math.abs(it.value - this) < 0.01f }?.let { return it.label }
    return String.format(java.util.Locale.US, "%+.1f", this)
}

data class AppearanceSettings(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val accent: AccentPalette = AccentPalette.DEFAULT,
    val amoled: Boolean = false,
    val blur: Boolean = false,
    val barEffect: BarEffect = BarEffect.BLUR,
    val navigationBarStyle: NavigationBarStyle = NavigationBarStyle.FLOATING,
    val progressiveBlur: Boolean = false,
    val progressiveBlurRadius: Int = PROGRESSIVE_BLUR_RADIUS_DEFAULT,
    val paletteStyle: PaletteStyle = PaletteStyle.TonalSpot,
    val colorSpec: ColorSpec = ColorSpec.SPEC_2021,
    val contrast: Float = 0f,
    val customSeed: Int = 0,
    val cmfTertiarySeed: Int = 0,
    val roleOverrides: RoleOverrides = RoleOverrides(),
    val animateColorChange: Boolean = false,
    val colorAnimationMs: Int = COLOR_ANIM_DEFAULT_MS,
    val uiScale: Float = UI_SCALE_DEFAULT,
    val fontScale: Float = FONT_SCALE_DEFAULT,
    val autoScaleUi: Boolean = false,
    val homeCardScale: Float = HOME_CARD_SCALE_DEFAULT,
    val compactNumbers: Boolean = false,
    val hideStats: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val refreshRateHz: Int = 0,
    val refreshRateType: RefreshRateType = RefreshRateType.ALWAYS,
    val backgroundType: BackgroundType = BackgroundType.NONE,
    val backgroundParallax: Boolean = true,
    val randomInterval: RandomInterval = RandomInterval.ON_LAUNCH,
    val seasonalThemes: Boolean = true,
    val predictiveBackAnimation: PredictiveBackAnimation = PredictiveBackAnimation.MIUIX,
    val predictiveBackExitDirection: PredictiveBackExitDirection = PredictiveBackExitDirection.ALWAYS_RIGHT,
    val appFontFamily: AppFontFamily = AppFontFamily.GOOGLE_SANS_FLEX,
    val customFontFile: String = "",
    val customFontName: String = "",
)

val AppearanceSettings.seedColor: Color
    get() = if (customSeed != 0) Color(customSeed) else accent.seed

object Appearance {
    private lateinit var appContext: Context

    private val _settings = MutableStateFlow(AppearanceSettings())
    val settings: StateFlow<AppearanceSettings> = _settings.asStateFlow()

    fun init(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        val p = appContext.getSharedPreferences(PrefKeys.Appearance.FILE, Context.MODE_PRIVATE)
        val d = AppearanceSettings()
        _settings.value =
            AppearanceSettings(
                mode =
                    runCatching { ThemeMode.valueOf(p.getString(PrefKeys.Appearance.MODE, null).orEmpty()) }
                        .getOrDefault(d.mode),
                dynamicColor = p.getBoolean(PrefKeys.Appearance.DYNAMIC, d.dynamicColor),
                accent =
                    runCatching { AccentPalette.valueOf(p.getString(PrefKeys.Appearance.ACCENT, null).orEmpty()) }
                        .getOrDefault(d.accent),
                amoled = p.getBoolean(PrefKeys.Appearance.AMOLED, d.amoled),
                blur = p.getBoolean(PrefKeys.Appearance.BLUR, d.blur),
                barEffect =
                    runCatching { BarEffect.valueOf(p.getString(PrefKeys.Appearance.BAR_EFFECT, null).orEmpty()) }
                        .getOrDefault(d.barEffect),
                navigationBarStyle =
                    runCatching {
                        NavigationBarStyle.valueOf(p.getString(PrefKeys.Appearance.NAV_BAR_STYLE, null).orEmpty())
                    }.getOrDefault(d.navigationBarStyle),
                progressiveBlur = p.getBoolean(PrefKeys.Appearance.PROGRESSIVE_BLUR, d.progressiveBlur),
                progressiveBlurRadius =
                    p
                        .getInt(PrefKeys.Appearance.PROGRESSIVE_BLUR_RADIUS, d.progressiveBlurRadius)
                        .coerceIn(PROGRESSIVE_BLUR_RADIUS_MIN, PROGRESSIVE_BLUR_RADIUS_MAX),
                paletteStyle =
                    runCatching { PaletteStyle.valueOf(p.getString(PrefKeys.Appearance.PALETTE_STYLE, null).orEmpty()) }
                        .getOrDefault(d.paletteStyle),
                colorSpec =
                    runCatching { ColorSpec.valueOf(p.getString(PrefKeys.Appearance.COLOR_SPEC, null).orEmpty()) }
                        .getOrDefault(d.colorSpec),
                contrast = p.getFloat(PrefKeys.Appearance.CONTRAST, d.contrast).coerceToContrast(),
                customSeed = p.getInt(PrefKeys.Appearance.CUSTOM_SEED, d.customSeed),
                cmfTertiarySeed = p.getInt(PrefKeys.Appearance.CMF_TERTIARY, d.cmfTertiarySeed),
                roleOverrides =
                    RoleOverrides(
                        primary = p.getInt(PrefKeys.Appearance.ROLE_PRIMARY, 0),
                        secondary = p.getInt(PrefKeys.Appearance.ROLE_SECONDARY, 0),
                        tertiary = p.getInt(PrefKeys.Appearance.ROLE_TERTIARY, 0),
                        neutral = p.getInt(PrefKeys.Appearance.ROLE_NEUTRAL, 0),
                        neutralVariant = p.getInt(PrefKeys.Appearance.ROLE_NEUTRAL_VARIANT, 0),
                        error = p.getInt(PrefKeys.Appearance.ROLE_ERROR, 0),
                    ),
                animateColorChange = p.getBoolean(PrefKeys.Appearance.ANIMATE_COLOR, d.animateColorChange),
                colorAnimationMs =
                    p.getInt(PrefKeys.Appearance.COLOR_ANIM_MS, d.colorAnimationMs).coerceToColorAnimMs(),
                uiScale = p.getFloat(PrefKeys.Appearance.UI_SCALE, d.uiScale).coerceToUiScale(),
                fontScale = p.getFloat(PrefKeys.Appearance.FONT_SCALE, d.fontScale).coerceToFontScale(),
                autoScaleUi = p.getBoolean(PrefKeys.Appearance.AUTO_SCALE_UI, d.autoScaleUi),
                homeCardScale =
                    p.getFloat(PrefKeys.Appearance.HOME_CARD_SCALE, d.homeCardScale).coerceToHomeCardScale(),
                compactNumbers = p.getBoolean(PrefKeys.Appearance.COMPACT_NUMBERS, d.compactNumbers),
                hideStats = p.getBoolean(PrefKeys.Appearance.HIDE_STATS, d.hideStats),
                hapticsEnabled = p.getBoolean(PrefKeys.Appearance.HAPTICS, d.hapticsEnabled),
                refreshRateHz = p.getInt(PrefKeys.Appearance.REFRESH_RATE, d.refreshRateHz).coerceAtLeast(0),
                refreshRateType =
                    runCatching {
                        RefreshRateType.valueOf(p.getString(PrefKeys.Appearance.REFRESH_RATE_TYPE, null).orEmpty())
                    }.getOrDefault(d.refreshRateType),
                backgroundType =
                    runCatching {
                        BackgroundType.valueOf(p.getString(PrefKeys.Appearance.BACKGROUND_TYPE, null).orEmpty())
                    }.getOrDefault(d.backgroundType),
                backgroundParallax = p.getBoolean(PrefKeys.Appearance.BACKGROUND_PARALLAX, d.backgroundParallax),
                randomInterval =
                    runCatching {
                        RandomInterval.valueOf(p.getString(PrefKeys.Appearance.RANDOM_INTERVAL, null).orEmpty())
                    }.getOrDefault(d.randomInterval),
                seasonalThemes = p.getBoolean(PrefKeys.Appearance.SEASONAL_THEMES, d.seasonalThemes),
                predictiveBackAnimation =
                    PredictiveBackAnimation.fromValueOrDefault(
                        p.getString(PrefKeys.Appearance.PREDICTIVE_BACK_ANIMATION, null)
                            ?: d.predictiveBackAnimation.value,
                    ),
                predictiveBackExitDirection =
                    PredictiveBackExitDirection.fromValueOrDefault(
                        p.getString(PrefKeys.Appearance.PREDICTIVE_BACK_EXIT_DIRECTION, null)
                            ?: d.predictiveBackExitDirection.value,
                    ),
                appFontFamily =
                    runCatching {
                        AppFontFamily.valueOf(p.getString(PrefKeys.Appearance.APP_FONT_FAMILY, null).orEmpty())
                    }.getOrDefault(d.appFontFamily),
                customFontFile = p.getString(PrefKeys.Appearance.CUSTOM_FONT_FILE, null).orEmpty(),
                customFontName = p.getString(PrefKeys.Appearance.CUSTOM_FONT_NAME, null).orEmpty(),
            )
    }

    fun setMode(mode: ThemeMode) = update { it.copy(mode = mode) }

    fun setDynamicColor(enabled: Boolean) = update { it.copy(dynamicColor = enabled) }

    fun setAccent(accent: AccentPalette) = update { it.copy(accent = accent) }

    fun setAmoled(enabled: Boolean) = update { it.copy(amoled = enabled) }

    fun setBlur(enabled: Boolean) = update { it.copy(blur = enabled) }

    fun setBarEffect(effect: BarEffect) = update { it.copy(barEffect = effect) }

    fun setNavigationBarStyle(style: NavigationBarStyle) = update { it.copy(navigationBarStyle = style) }

    fun setProgressiveBlur(enabled: Boolean) = update { it.copy(progressiveBlur = enabled) }

    fun setProgressiveBlurRadius(radius: Int) =
        update {
            it.copy(
                progressiveBlurRadius = radius.coerceIn(PROGRESSIVE_BLUR_RADIUS_MIN, PROGRESSIVE_BLUR_RADIUS_MAX),
            )
        }

    fun setPaletteStyle(style: PaletteStyle) = update { it.copy(paletteStyle = style) }

    fun setColorSpec(spec: ColorSpec) = update { it.copy(colorSpec = spec) }

    fun setContrast(level: Float) = update { it.copy(contrast = level.coerceToContrast()) }

    fun setCustomSeed(argb: Int) = update { it.copy(customSeed = argb) }

    fun setCmfTertiarySeed(argb: Int) = update { it.copy(cmfTertiarySeed = argb) }

    fun setRoleOverride(
        role: PaletteRole,
        argb: Int,
    ) = update { it.copy(roleOverrides = it.roleOverrides.withRole(role, argb)) }

    fun clearRoleOverrides() = update { it.copy(roleOverrides = RoleOverrides()) }

    fun setAnimateColorChange(enabled: Boolean) = update { it.copy(animateColorChange = enabled) }

    fun setColorAnimationMs(ms: Int) = update { it.copy(colorAnimationMs = ms.coerceToColorAnimMs()) }

    fun setUiScale(scale: Float) = update { it.copy(uiScale = scale.coerceToUiScale()) }

    fun setFontScale(scale: Float) = update { it.copy(fontScale = scale.coerceToFontScale()) }

    fun setAutoScaleUi(enabled: Boolean) = update { it.copy(autoScaleUi = enabled) }

    fun setHomeCardScale(scale: Float) = update { it.copy(homeCardScale = scale.coerceToHomeCardScale()) }

    fun setCompactNumbers(enabled: Boolean) = update { it.copy(compactNumbers = enabled) }

    fun setHideStats(enabled: Boolean) = update { it.copy(hideStats = enabled) }

    fun setHapticsEnabled(enabled: Boolean) = update { it.copy(hapticsEnabled = enabled) }

    fun setRefreshRateHz(hz: Int) = update { it.copy(refreshRateHz = hz.coerceAtLeast(0)) }

    fun setRefreshRateType(type: RefreshRateType) = update { it.copy(refreshRateType = type) }

    fun setBackgroundType(type: BackgroundType) = update { it.copy(backgroundType = type) }

    fun setBackgroundParallax(enabled: Boolean) = update { it.copy(backgroundParallax = enabled) }

    fun setRandomInterval(interval: RandomInterval) = update { it.copy(randomInterval = interval) }

    fun setSeasonalThemes(enabled: Boolean) = update { it.copy(seasonalThemes = enabled) }

    fun setPredictiveBackAnimation(animation: PredictiveBackAnimation) =
        update { it.copy(predictiveBackAnimation = animation) }

    fun setPredictiveBackExitDirection(direction: PredictiveBackExitDirection) =
        update { it.copy(predictiveBackExitDirection = direction) }

    fun setAppFontFamily(family: AppFontFamily) =
        update { it.copy(appFontFamily = family) }

    fun setCustomFont(
        fileName: String,
        displayName: String,
    ) = update {
        it.copy(
            appFontFamily = AppFontFamily.CUSTOM,
            customFontFile = fileName,
            customFontName = displayName,
        )
    }

    fun clearCustomFont() =
        update {
            it.copy(
                appFontFamily =
                    if (it.appFontFamily == AppFontFamily.CUSTOM) {
                        AppFontFamily.GOOGLE_SANS_FLEX
                    } else {
                        it.appFontFamily
                    },
                customFontFile = "",
                customFontName = "",
            )
        }

    fun lastRandomBackground(): String? =
        if (::appContext.isInitialized) {
            appContext
                .getSharedPreferences(PrefKeys.Appearance.FILE, Context.MODE_PRIVATE)
                .getString(PrefKeys.Appearance.LAST_RANDOM, null)
        } else {
            null
        }

    fun setLastRandomBackground(name: String) {
        if (!::appContext.isInitialized) return
        appContext
            .getSharedPreferences(PrefKeys.Appearance.FILE, Context.MODE_PRIVATE)
            .edit()
            .putString(PrefKeys.Appearance.LAST_RANDOM, name)
            .apply()
    }

    fun restore(settings: AppearanceSettings) =
        update {
            settings.copy(
                uiScale = it.uiScale,
                fontScale = it.fontScale,
                autoScaleUi = it.autoScaleUi,
                customFontFile = it.customFontFile,
                customFontName = it.customFontName,
                appFontFamily =
                    if (settings.appFontFamily == AppFontFamily.CUSTOM && it.customFontFile.isBlank()) {
                        AppFontFamily.GOOGLE_SANS_FLEX
                    } else {
                        settings.appFontFamily
                    },
            )
        }

    private fun update(block: (AppearanceSettings) -> AppearanceSettings) {
        val next = block(_settings.value)
        _settings.value = next
        if (!::appContext.isInitialized) return
        appContext
            .getSharedPreferences(PrefKeys.Appearance.FILE, Context.MODE_PRIVATE)
            .edit()
            .putString(PrefKeys.Appearance.MODE, next.mode.name)
            .putBoolean(PrefKeys.Appearance.DYNAMIC, next.dynamicColor)
            .putString(PrefKeys.Appearance.ACCENT, next.accent.name)
            .putBoolean(PrefKeys.Appearance.AMOLED, next.amoled)
            .putBoolean(PrefKeys.Appearance.BLUR, next.blur)
            .putString(PrefKeys.Appearance.BAR_EFFECT, next.barEffect.name)
            .putString(PrefKeys.Appearance.NAV_BAR_STYLE, next.navigationBarStyle.name)
            .putBoolean(PrefKeys.Appearance.PROGRESSIVE_BLUR, next.progressiveBlur)
            .putInt(PrefKeys.Appearance.PROGRESSIVE_BLUR_RADIUS, next.progressiveBlurRadius)
            .putString(PrefKeys.Appearance.PALETTE_STYLE, next.paletteStyle.name)
            .putString(PrefKeys.Appearance.COLOR_SPEC, next.colorSpec.name)
            .putFloat(PrefKeys.Appearance.CONTRAST, next.contrast)
            .putInt(PrefKeys.Appearance.CUSTOM_SEED, next.customSeed)
            .putInt(PrefKeys.Appearance.CMF_TERTIARY, next.cmfTertiarySeed)
            .putInt(PrefKeys.Appearance.ROLE_PRIMARY, next.roleOverrides.primary)
            .putInt(PrefKeys.Appearance.ROLE_SECONDARY, next.roleOverrides.secondary)
            .putInt(PrefKeys.Appearance.ROLE_TERTIARY, next.roleOverrides.tertiary)
            .putInt(PrefKeys.Appearance.ROLE_NEUTRAL, next.roleOverrides.neutral)
            .putInt(PrefKeys.Appearance.ROLE_NEUTRAL_VARIANT, next.roleOverrides.neutralVariant)
            .putInt(PrefKeys.Appearance.ROLE_ERROR, next.roleOverrides.error)
            .putBoolean(PrefKeys.Appearance.ANIMATE_COLOR, next.animateColorChange)
            .putInt(PrefKeys.Appearance.COLOR_ANIM_MS, next.colorAnimationMs)
            .putFloat(PrefKeys.Appearance.UI_SCALE, next.uiScale)
            .putFloat(PrefKeys.Appearance.FONT_SCALE, next.fontScale)
            .putBoolean(PrefKeys.Appearance.AUTO_SCALE_UI, next.autoScaleUi)
            .putFloat(PrefKeys.Appearance.HOME_CARD_SCALE, next.homeCardScale)
            .putBoolean(PrefKeys.Appearance.COMPACT_NUMBERS, next.compactNumbers)
            .putBoolean(PrefKeys.Appearance.HIDE_STATS, next.hideStats)
            .putBoolean(PrefKeys.Appearance.HAPTICS, next.hapticsEnabled)
            .putInt(PrefKeys.Appearance.REFRESH_RATE, next.refreshRateHz)
            .putString(PrefKeys.Appearance.REFRESH_RATE_TYPE, next.refreshRateType.name)
            .putString(PrefKeys.Appearance.BACKGROUND_TYPE, next.backgroundType.name)
            .putBoolean(PrefKeys.Appearance.BACKGROUND_PARALLAX, next.backgroundParallax)
            .putString(PrefKeys.Appearance.RANDOM_INTERVAL, next.randomInterval.name)
            .putBoolean(PrefKeys.Appearance.SEASONAL_THEMES, next.seasonalThemes)
            .putString(PrefKeys.Appearance.PREDICTIVE_BACK_ANIMATION, next.predictiveBackAnimation.value)
            .putString(PrefKeys.Appearance.PREDICTIVE_BACK_EXIT_DIRECTION, next.predictiveBackExitDirection.value)
            .putString(PrefKeys.Appearance.APP_FONT_FAMILY, next.appFontFamily.name)
            .putString(PrefKeys.Appearance.CUSTOM_FONT_FILE, next.customFontFile)
            .putString(PrefKeys.Appearance.CUSTOM_FONT_NAME, next.customFontName)
            .apply()
    }
}
