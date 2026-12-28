@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.uwu.animex.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.data.local.AppFontFamily
import com.uwu.animex.data.local.AppIconManager
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.local.BarEffect
import com.uwu.animex.data.local.NavigationBarStyle
import com.uwu.animex.data.local.PROGRESSIVE_BLUR_RADIUS_MAX
import com.uwu.animex.data.local.PROGRESSIVE_BLUR_RADIUS_MIN
import com.uwu.animex.data.local.PaletteStyle
import com.uwu.animex.data.local.PredictiveBackAnimation
import com.uwu.animex.data.local.PredictiveBackExitDirection
import com.uwu.animex.data.local.ThemeMode
import com.uwu.animex.data.local.contrastLabel
import com.uwu.animex.data.local.seedColor
import com.uwu.animex.ui.background.BackgroundType
import com.uwu.animex.ui.background.RandomInterval
import com.uwu.animex.ui.background.SeasonalEvent
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogConfirmButton
import com.uwu.animex.ui.common.rememberStableHapticAction
import com.uwu.animex.ui.theme.DynamicColorSupported
import com.uwu.animex.ui.theme.FONT_SCALE_MAX
import com.uwu.animex.ui.theme.FONT_SCALE_MIN
import com.uwu.animex.ui.theme.FONT_SCALE_STEP
import com.uwu.animex.ui.theme.UI_SCALE_MAX
import com.uwu.animex.ui.theme.UI_SCALE_MIN
import com.uwu.animex.ui.theme.UI_SCALE_STEP
import com.uwu.animex.ui.theme.coerceToFontScale
import com.uwu.animex.ui.theme.coerceToUiScale
import com.uwu.animex.ui.theme.effectiveSpec
import com.uwu.animex.ui.theme.toHexString
import com.uwu.animex.ui.theme.toUiScalePercent
import com.uwu.animex.ui.util.DisplayRefreshRate
import com.uwu.animex.ui.util.RefreshRateType
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.Circle
import io.github.wolfeleo2.solaricons.lineduotone.Confetti
import io.github.wolfeleo2.solaricons.lineduotone.Contrast
import io.github.wolfeleo2.solaricons.lineduotone.CursorClick
import io.github.wolfeleo2.solaricons.lineduotone.Layers
import io.github.wolfeleo2.solaricons.lineduotone.MagicWand2
import io.github.wolfeleo2.solaricons.lineduotone.MagnifierZoomIn
import io.github.wolfeleo2.solaricons.lineduotone.MaximizeSquare2
import io.github.wolfeleo2.solaricons.lineduotone.Moon
import io.github.wolfeleo2.solaricons.lineduotone.PaintBucket
import io.github.wolfeleo2.solaricons.lineduotone.Palette2
import io.github.wolfeleo2.solaricons.lineduotone.PaletteRound
import io.github.wolfeleo2.solaricons.lineduotone.PanelBottom
import io.github.wolfeleo2.solaricons.lineduotone.Pipette
import io.github.wolfeleo2.solaricons.lineduotone.PlayStream
import io.github.wolfeleo2.solaricons.lineduotone.RadialBlur
import io.github.wolfeleo2.solaricons.lineduotone.SettingsMinimalistic
import io.github.wolfeleo2.solaricons.lineduotone.Shuffle
import io.github.wolfeleo2.solaricons.lineduotone.SpeedometerMiddle
import io.github.wolfeleo2.solaricons.lineduotone.Stopwatch
import io.github.wolfeleo2.solaricons.lineduotone.Sun
import io.github.wolfeleo2.solaricons.lineduotone.Sun2
import io.github.wolfeleo2.solaricons.lineduotone.TextFormat
import io.github.wolfeleo2.solaricons.lineduotone.TextHeading
import io.github.wolfeleo2.solaricons.lineduotone.TransferHorizontal
import io.github.wolfeleo2.solaricons.lineduotone.Tuning2
import io.github.wolfeleo2.solaricons.lineduotone.Widget2

@Composable
internal fun ThemeColorGroup() {
    val cs = MaterialTheme.colorScheme
    val settings by Appearance.settings.collectAsStateWithLifecycle()
    val dynamicActive = settings.dynamicColor && DynamicColorSupported
    val runningSpec = effectiveSpec(settings.paletteStyle, settings.colorSpec)
    val offeredSpecs = settings.paletteStyle.offeredSpecs
    var showAccentSheet by rememberSaveable { mutableStateOf(false) }
    var showCustomColorSheet by rememberSaveable { mutableStateOf(false) }
    var showStyleDialog by rememberSaveable { mutableStateOf(false) }
    var showSpecDialog by rememberSaveable { mutableStateOf(false) }
    var showContrastDialog by rememberSaveable { mutableStateOf(false) }
    var showRoleSheet by rememberSaveable { mutableStateOf(false) }
    var showColorAnimDialog by rememberSaveable { mutableStateOf(false) }
    val itemCount = 10

    SettingGroup(
        icon = SolarIcons.LineDuotone.Palette2.imageVector,
        title = stringResource(R.string.settings_theme_colors),
        initiallyExpanded = false,
    ) {
        PrefItem(
            icon = SolarIcons.LineDuotone.Palette2.imageVector,
            title = AppStrings.get(R.string.str_color_scheme),
            subtitle =
                if (dynamicActive) {
                    AppStrings.get(R.string.str_turn_off_dynamic_color_first_to)
                } else {
                    AppStrings.get(R.string.str_app_theme_will_be_based_on)
                },
            shape = itemShape(0, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            enabled = !dynamicActive,
            onClick = { showAccentSheet = true },
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            end = { ColorSchemePreview() },
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.Pipette.imageVector,
            title = AppStrings.get(R.string.str_custom_color),
            subtitle =
                when {
                    dynamicActive -> AppStrings.get(R.string.str_turn_off_dynamic_color_first_to_2)
                    settings.customSeed != 0 -> AppStrings.get(
                        R.string.fmt_active_color,
                        settings.seedColor.toHexString(),
                    )
                    else -> AppStrings.get(R.string.str_pick_your_own_color_or_extract)
                },
            shape = itemShape(1, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            enabled = !dynamicActive,
            onClick = { showCustomColorSheet = true },
            badge = cs.primary,
            badgeTint = cs.onPrimary,
        )
        SwitchItem(
            icon = SolarIcons.LineDuotone.PaintBucket.imageVector,
            title = AppStrings.get(R.string.str_dynamic_colors),
            subtitle =
                if (DynamicColorSupported) {
                    AppStrings.get(R.string.str_when_enabled_app_colors_follow_your)
                } else {
                    AppStrings.get(R.string.str_requires_android_12_or_higher)
                },
            shape = itemShape(2, itemCount),
            checked = dynamicActive,
            enabled = DynamicColorSupported,
            onChange = Appearance::setDynamicColor,
        )
        SwitchItem(
            icon = SolarIcons.LineDuotone.Contrast.imageVector,
            title = AppStrings.get(R.string.str_amoled_mode),
            subtitle = AppStrings.get(R.string.str_pure_black_background_in_dark_mode),
            shape = itemShape(3, itemCount),
            checked = settings.amoled,
            enabled = true,
            onChange = Appearance::setAmoled,
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.PaletteRound.imageVector,
            title = AppStrings.get(R.string.str_palette_style),
            subtitle = settings.paletteStyle.label,
            shape = itemShape(4, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showStyleDialog = true },
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.Tuning2.imageVector,
            title = AppStrings.get(R.string.str_color_spec),
            subtitle =
                if (settings.paletteStyle.forcesSpec2026) {
                    AppStrings.get(R.string.str_expressive_2026_automatic_for_cmf_style)
                } else if (runningSpec != settings.colorSpec) {
                    AppStrings.get(
                        R.string.fmt_running_as_in_style,
                        settings.colorSpec.label,
                        runningSpec.label,
                        settings.paletteStyle.label,
                    )
                } else {
                    settings.colorSpec.label
                },
            shape = itemShape(5, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            enabled = !settings.paletteStyle.forcesSpec2026,
            onClick = { showSpecDialog = true },
            badge = cs.primary,
            badgeTint = cs.onPrimary,
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.Contrast.imageVector,
            title = AppStrings.get(R.string.str_contrast),
            subtitle = settings.contrast.contrastLabel(),
            shape = itemShape(6, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showContrastDialog = true },
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.Palette2.imageVector,
            title = AppStrings.get(R.string.str_per_role_colors),
            subtitle =
                if (settings.roleOverrides.isEmpty) {
                    AppStrings.get(R.string.str_lock_primary_secondary_tertiary_and_other)
                } else {
                    AppStrings.get(R.string.fmt_roles_locked, settings.roleOverrides.count)
                },
            shape = itemShape(7, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showRoleSheet = true },
        )
        SwitchItem(
            icon = SolarIcons.LineDuotone.PlayStream.imageVector,
            title = AppStrings.get(R.string.str_animate_color_changes),
            subtitle = AppStrings.get(R.string.str_smoothly_animate_app_colors_when_changing),
            shape = itemShape(8, itemCount),
            checked = settings.animateColorChange,
            enabled = true,
            onChange = Appearance::setAnimateColorChange,
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.Stopwatch.imageVector,
            title = AppStrings.get(R.string.str_animation_duration),
            subtitle =
                if (settings.animateColorChange) {
                    "${settings.colorAnimationMs} ms"
                } else {
                    AppStrings.get(R.string.str_enable_animate_color_first)
                },
            shape = itemShape(9, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            enabled = settings.animateColorChange,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showColorAnimDialog = true },
        )
    }

    if (showCustomColorSheet) {
        CustomColorSheet(onDismiss = { showCustomColorSheet = false })
    }

    if (showContrastDialog) {
        ContrastDialog(onDismiss = { showContrastDialog = false })
    }

    if (showColorAnimDialog && settings.animateColorChange) {
        ColorAnimationDialog(onDismiss = { showColorAnimDialog = false })
    }

    if (showRoleSheet) {
        RoleOverrideSheet(onDismiss = { showRoleSheet = false })
    }

    if (showAccentSheet) {
        AccentSheet(
            selected = settings.accent,
            onSelect = {
                Appearance.setCustomSeed(0)
                Appearance.setAccent(it)
            },
            onDismiss = { showAccentSheet = false },
        )
    }

    if (showStyleDialog) {
        OptionDialog(
            icon = SolarIcons.LineDuotone.PaletteRound.imageVector,
            title = AppStrings.get(R.string.str_palette_style),
            options = PaletteStyle.entries,
            selected = settings.paletteStyle,
            label = { it.label },
            onSelect = Appearance::setPaletteStyle,
            onDismiss = { showStyleDialog = false },
        )
    }

    if (showSpecDialog) {
        OptionDialog(
            icon = SolarIcons.LineDuotone.Tuning2.imageVector,
            title = AppStrings.get(R.string.str_color_spec),
            options = offeredSpecs,
            selected = if (settings.colorSpec in offeredSpecs) settings.colorSpec else runningSpec,
            label = { it.label },
            onSelect = Appearance::setColorSpec,
            onDismiss = { showSpecDialog = false },
        )
    }
}

@Composable
internal fun VisualEffectsGroup() {
    val cs = MaterialTheme.colorScheme
    val settings by Appearance.settings.collectAsStateWithLifecycle()
    var showBarEffectDialog by rememberSaveable { mutableStateOf(false) }
    var showProgressiveRadiusDialog by rememberSaveable { mutableStateOf(false) }
    val itemCount = 4
    val barEffectEnabled = settings.blur && BlurSupported
    val progressiveRadiusEnabled = barEffectEnabled && settings.progressiveBlur

    SettingGroup(
        icon = SolarIcons.LineDuotone.RadialBlur.imageVector,
        title = stringResource(R.string.settings_visual_effects),
        initiallyExpanded = false,
    ) {
        SwitchItem(
            icon = SolarIcons.LineDuotone.RadialBlur.imageVector,
            title = AppStrings.get(R.string.str_blur_effect),
            subtitle =
                if (BlurSupported) {
                    AppStrings.get(R.string.str_enable_blur_effects_across_the_app)
                } else {
                    AppStrings.get(R.string.str_requires_android_13_or_higher)
                },
            shape = itemShape(0, itemCount),
            checked = settings.blur && BlurSupported,
            enabled = BlurSupported,
            onChange = Appearance::setBlur,
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.PanelBottom.imageVector,
            title = AppStrings.get(R.string.str_bar_effect),
            subtitle =
                when {
                    !BlurSupported -> AppStrings.get(R.string.str_requires_android_13_or_higher)
                    barEffectEnabled -> AppStrings.get(
                        R.string.fmt_for_tab_bar_toolbar_and_search,
                        settings.barEffect.label,
                    )
                    else -> AppStrings.get(R.string.str_enable_blur_effect_first)
                },
            shape = itemShape(1, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            enabled = barEffectEnabled,
            onClick = { showBarEffectDialog = true },
            badge = cs.primary,
            badgeTint = cs.onPrimary,
        )
        SwitchItem(
            icon = SolarIcons.LineDuotone.RadialBlur.imageVector,
            title = AppStrings.get(R.string.str_progressive_blur),
            subtitle =
                when {
                    !BlurSupported -> AppStrings.get(R.string.str_requires_android_13_or_higher)
                    barEffectEnabled -> AppStrings.get(R.string.str_progressive_blur_desc)
                    else -> AppStrings.get(R.string.str_enable_blur_effect_first)
                },
            shape = itemShape(2, itemCount),
            checked = settings.progressiveBlur && barEffectEnabled,
            enabled = barEffectEnabled,
            onChange = Appearance::setProgressiveBlur,
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.Tuning2.imageVector,
            title = AppStrings.get(R.string.str_progressive_blur_radius),
            subtitle =
                when {
                    !BlurSupported -> AppStrings.get(R.string.str_requires_android_13_or_higher)
                    !settings.blur -> AppStrings.get(R.string.str_enable_blur_effect_first)
                    !settings.progressiveBlur -> AppStrings.get(R.string.str_enable_progressive_blur_first)
                    else -> "${settings.progressiveBlurRadius} dp"
                },
            shape = itemShape(3, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            enabled = progressiveRadiusEnabled,
            onClick = { showProgressiveRadiusDialog = true },
            badge = cs.primary,
            badgeTint = cs.onPrimary,
        )
    }

    if (showBarEffectDialog) {
        OptionDialog(
            icon = SolarIcons.LineDuotone.PanelBottom.imageVector,
            title = AppStrings.get(R.string.str_bar_effect),
            options = BarEffect.entries,
            selected = settings.barEffect,
            label = { it.label },
            onSelect = Appearance::setBarEffect,
            onDismiss = { showBarEffectDialog = false },
        )
    }

    if (showProgressiveRadiusDialog && progressiveRadiusEnabled) {
        ProgressiveBlurRadiusDialog(
            currentRadius = settings.progressiveBlurRadius,
            onDismiss = { showProgressiveRadiusDialog = false },
        )
    }
}

@Composable
internal fun DisplayGroup() {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val settings by Appearance.settings.collectAsStateWithLifecycle()
    val supportedRefreshRates = remember(context) { DisplayRefreshRate.supportedRates(context) }
    val refreshRateSupported = supportedRefreshRates.size > 1
    var showNavBarStyleDialog by rememberSaveable { mutableStateOf(false) }
    var showRefreshRateDialog by rememberSaveable { mutableStateOf(false) }
    var showRefreshRateTypeDialog by rememberSaveable { mutableStateOf(false) }
    var showDensityDialog by rememberSaveable { mutableStateOf(false) }
    val selectedAppIcon by AppIconManager.selected.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { AppIconManager.syncFromSystem(context) }
    var showFontFamilySheet by rememberSaveable { mutableStateOf(false) }
    var showAppIconSheet by rememberSaveable { mutableStateOf(false) }
    var showFontDialog by rememberSaveable { mutableStateOf(false) }
    var showPredictiveBackAnimationDialog by rememberSaveable { mutableStateOf(false) }
    var showPredictiveBackExitDirectionDialog by rememberSaveable { mutableStateOf(false) }
    val predictiveBackSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
    val exitDirectionEnabled =
        predictiveBackSupported && settings.predictiveBackAnimation == PredictiveBackAnimation.Scale
    val itemCount = 11

    SettingGroup(
        icon = SolarIcons.LineDuotone.MaximizeSquare2.imageVector,
        title = stringResource(R.string.settings_display_interaction),
        initiallyExpanded = false,
    ) {
        PrefItem(
            icon = SolarIcons.LineDuotone.PanelBottom.imageVector,
            title = AppStrings.get(R.string.str_nav_bar_style),
            subtitle = settings.navigationBarStyle.label,
            shape = itemShape(0, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showNavBarStyleDialog = true },
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.SpeedometerMiddle.imageVector,
            title = AppStrings.get(R.string.str_refresh_rate),
            subtitle =
                when {
                    !refreshRateSupported ->
                        AppStrings.get(
                            R.string.fmt_refresh_rate_single,
                            supportedRefreshRates.firstOrNull() ?: 60,
                        )
                    settings.refreshRateHz <= 0 -> AppStrings.get(R.string.str_refresh_rate_auto)
                    else -> "${settings.refreshRateHz} Hz"
                },
            shape = itemShape(1, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            enabled = refreshRateSupported,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showRefreshRateDialog = true },
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.SpeedometerMiddle.imageVector,
            title = AppStrings.get(R.string.str_refresh_rate_type),
            subtitle = settings.refreshRateType.label,
            shape = itemShape(2, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            enabled = refreshRateSupported && settings.refreshRateHz > 0,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showRefreshRateTypeDialog = true },
        )
        SwitchItem(
            icon = SolarIcons.LineDuotone.MaximizeSquare2.imageVector,
            title = AppStrings.get(R.string.str_auto_scale),
            subtitle = AppStrings.get(R.string.str_adjust_ui_size_to_match_your),
            shape = itemShape(3, itemCount),
            checked = settings.autoScaleUi,
            enabled = true,
            onChange = Appearance::setAutoScaleUi,
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.MagnifierZoomIn.imageVector,
            title = AppStrings.get(R.string.str_display_scale),
            subtitle =
                if (settings.autoScaleUi) {
                    AppStrings.get(R.string.str_disabled_when_auto_scale_is_active)
                } else {
                    AppStrings.get(R.string.fmt_of_system_default_size, settings.uiScale.toUiScalePercent())
                },
            shape = itemShape(4, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            enabled = !settings.autoScaleUi,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showDensityDialog = true },
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.TextFormat.imageVector,
            title = AppStrings.get(R.string.str_font_size),
            subtitle =
                if (settings.autoScaleUi) {
                    AppStrings.get(R.string.str_disabled_when_auto_scale_is_active)
                } else {
                    AppStrings.get(R.string.fmt_of_default_size, settings.fontScale.toUiScalePercent())
                },
            shape = itemShape(5, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            enabled = !settings.autoScaleUi,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showFontDialog = true },
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.TextHeading.imageVector,
            title = AppStrings.get(R.string.str_app_font),
            subtitle =
                if (settings.appFontFamily == AppFontFamily.CUSTOM && settings.customFontName.isNotBlank()) {
                    AppStrings.get(R.string.fmt_font_custom_active, settings.customFontName)
                } else {
                    settings.appFontFamily.label
                },
            shape = itemShape(6, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showFontFamilySheet = true },
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.Widget2.imageVector,
            title = AppStrings.get(R.string.str_app_icon),
            subtitle = selectedAppIcon.label,
            shape = itemShape(7, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showAppIconSheet = true },
            end = { AppIconPreview(icon = selectedAppIcon, size = 40.dp, cornerRadius = 11.dp) },
        )
        SwitchItem(
            icon = SolarIcons.LineDuotone.CursorClick.imageVector,
            title = AppStrings.get(R.string.str_haptics),
            subtitle = AppStrings.get(R.string.str_subtle_vibration_when_tapping_buttons_cards),
            shape = itemShape(8, itemCount),
            checked = settings.hapticsEnabled,
            enabled = true,
            onChange = Appearance::setHapticsEnabled,
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.MagicWand2.imageVector,
            title = AppStrings.get(R.string.str_predictive_back_animation),
            subtitle =
                if (predictiveBackSupported) {
                    settings.predictiveBackAnimation.label
                } else {
                    AppStrings.get(R.string.str_requires_android_14_or_higher)
                },
            shape = itemShape(9, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            enabled = predictiveBackSupported,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showPredictiveBackAnimationDialog = true },
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.TransferHorizontal.imageVector,
            title = AppStrings.get(R.string.str_predictive_back_exit_direction),
            subtitle =
                when {
                    !predictiveBackSupported -> AppStrings.get(R.string.str_requires_android_14_or_higher)
                    exitDirectionEnabled -> settings.predictiveBackExitDirection.label
                    else -> AppStrings.get(R.string.str_select_scale_animation_first)
                },
            shape = itemShape(10, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            enabled = exitDirectionEnabled,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showPredictiveBackExitDirectionDialog = true },
        )
    }

    if (showNavBarStyleDialog) {
        OptionDialog(
            icon = SolarIcons.LineDuotone.PanelBottom.imageVector,
            title = AppStrings.get(R.string.str_nav_bar_style),
            options = NavigationBarStyle.entries,
            selected = settings.navigationBarStyle,
            label = { it.label },
            onSelect = Appearance::setNavigationBarStyle,
            onDismiss = { showNavBarStyleDialog = false },
        )
    }

    if (showRefreshRateDialog && refreshRateSupported) {
        val refreshOptions = remember(supportedRefreshRates) { listOf(0) + supportedRefreshRates }
        val selectedRate =
            if (settings.refreshRateHz in supportedRefreshRates) settings.refreshRateHz else 0
        OptionDialog(
            icon = SolarIcons.LineDuotone.SpeedometerMiddle.imageVector,
            title = AppStrings.get(R.string.str_refresh_rate),
            options = refreshOptions,
            selected = selectedRate,
            label = { if (it <= 0) AppStrings.get(R.string.str_refresh_rate_auto) else "$it Hz" },
            onSelect = Appearance::setRefreshRateHz,
            onDismiss = { showRefreshRateDialog = false },
        )
    }

    if (showRefreshRateTypeDialog && refreshRateSupported && settings.refreshRateHz > 0) {
        OptionDialog(
            icon = SolarIcons.LineDuotone.SpeedometerMiddle.imageVector,
            title = AppStrings.get(R.string.str_refresh_rate_type),
            options = RefreshRateType.entries,
            selected = settings.refreshRateType,
            label = { it.label },
            onSelect = Appearance::setRefreshRateType,
            onDismiss = { showRefreshRateTypeDialog = false },
        )
    }

    if (showDensityDialog) {
        LiveScaleDialog(
            icon = SolarIcons.LineDuotone.MagnifierZoomIn.imageVector,
            title = AppStrings.get(R.string.str_display_scale),
            description =
                AppStrings.get(R.string.str_scales_the_entire_app_ui_elements) +
                    AppStrings.get(R.string.str_applied_after_apply),
            currentScale = settings.uiScale,
            min = UI_SCALE_MIN,
            max = UI_SCALE_MAX,
            step = UI_SCALE_STEP,
            coerce = { it.coerceToUiScale() },
            onApply = Appearance::setUiScale,
            live = false,
            onDismiss = { showDensityDialog = false },
        )
    }

    if (showFontFamilySheet) {
        FontSelectionSheet(onDismiss = { showFontFamilySheet = false })
    }

    if (showAppIconSheet) {
        AppIconSelectionSheet(onDismiss = { showAppIconSheet = false })
    }

    if (showFontDialog) {
        LiveScaleDialog(
            icon = SolarIcons.LineDuotone.TextFormat.imageVector,
            title = AppStrings.get(R.string.str_font_size),
            description =
                AppStrings.get(R.string.str_adjusts_text_size_only_on_top) +
                    AppStrings.get(R.string.str_applied_after_apply),
            currentScale = settings.fontScale,
            min = FONT_SCALE_MIN,
            max = FONT_SCALE_MAX,
            step = FONT_SCALE_STEP,
            coerce = { it.coerceToFontScale() },
            onApply = Appearance::setFontScale,
            live = false,
            onDismiss = { showFontDialog = false },
        )
    }

    if (showPredictiveBackAnimationDialog && predictiveBackSupported) {
        OptionDialog(
            icon = SolarIcons.LineDuotone.MagicWand2.imageVector,
            title = AppStrings.get(R.string.str_predictive_back_animation),
            options = PredictiveBackAnimation.entries,
            selected = settings.predictiveBackAnimation,
            label = { it.label },
            onSelect = Appearance::setPredictiveBackAnimation,
            onDismiss = { showPredictiveBackAnimationDialog = false },
        )
    }

    if (showPredictiveBackExitDirectionDialog && exitDirectionEnabled) {
        OptionDialog(
            icon = SolarIcons.LineDuotone.TransferHorizontal.imageVector,
            title = AppStrings.get(R.string.str_predictive_back_exit_direction),
            options = PredictiveBackExitDirection.entries,
            selected = settings.predictiveBackExitDirection,
            label = { it.label },
            onSelect = Appearance::setPredictiveBackExitDirection,
            onDismiss = { showPredictiveBackExitDirectionDialog = false },
        )
    }
}

@Composable
internal fun LiveScaleDialog(
    icon: ImageVector,
    title: String,
    description: String,
    currentScale: Float,
    min: Float,
    max: Float,
    step: Float,
    coerce: (Float) -> Float,
    onApply: (Float) -> Unit,
    onDismiss: () -> Unit,
    live: Boolean = true,
    onSaved: () -> Unit = {},
) {
    val original = rememberSaveable { coerce(currentScale) }
    var selected by rememberSaveable { mutableFloatStateOf(original) }
    var confirmed by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) { if (confirmed) onDismiss() }
    val cancel = {
        if (live && !confirmed) onApply(original)
        onDismiss()
    }
    val span = max - min
    val sliderTick = rememberStableHapticAction(HapticFeedbackType.SegmentTick)
    val sliderState =
        rememberSliderState(
            value = (selected - min) / span,
            steps = Math.round(span / step) - 1,
        )

    AppDialog(
        icon = icon,
        title = title,
        onDismiss = cancel,
        confirmButton = {
            DialogConfirmButton(if (live) AppStrings.get(R.string.str_save) else AppStrings.get(R.string.str_apply)) {
                confirmed = true
                if (!live && selected != original) onApply(selected)
                onDismiss()
                if (selected != original) onSaved()
            }
        },
        dismissButton = { DialogCancelButton(label = AppStrings.get(R.string.str_cancel), onClick = cancel) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "${selected.toUiScalePercent()}%",
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.headlineMedium,
                )
                Slider(
                    state = sliderState,
                    onValueChange = {
                        val snapped = coerce(min + it * span)
                        if (snapped != selected) sliderTick()
                        if (live && snapped != selected) onApply(snapped)
                        selected = snapped
                        sliderState.value = (snapped - min) / span
                    },
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "${min.toUiScalePercent()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "${max.toUiScalePercent()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}

@Composable
internal fun BackgroundGroup() {
    val cs = MaterialTheme.colorScheme
    val settings by Appearance.settings.collectAsStateWithLifecycle()
    val event = remember { SeasonalEvent.on() }
    var showPicker by rememberSaveable { mutableStateOf(false) }
    var showIntervalDialog by rememberSaveable { mutableStateOf(false) }
    val none = settings.backgroundType == BackgroundType.NONE
    val random = settings.backgroundType == BackgroundType.RANDOM
    val count = 4
    val types = remember { BackgroundType.entries.filter { it !in BackgroundType.SEASONAL } }

    SettingGroup(
        icon = SolarIcons.LineDuotone.PlayStream.imageVector,
        title = stringResource(R.string.settings_background),
        initiallyExpanded = false,
    ) {
        PrefItem(
            icon = SolarIcons.LineDuotone.PlayStream.imageVector,
            title = AppStrings.get(R.string.str_choose_background),
            subtitle = "${settings.backgroundType.label}: ${settings.backgroundType.description}",
            shape = itemShape(0, count),
            container = itemContainer(),
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showPicker = true },
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.Shuffle.imageVector,
            title = AppStrings.get(R.string.str_change_random_background),
            subtitle =
                if (random) {
                    settings.randomInterval.label
                } else {
                    AppStrings.get(R.string.str_select_random_bg_first)
                },
            shape = itemShape(1, count),
            container = itemContainer(),
            content = cs.onSurface,
            enabled = random,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showIntervalDialog = true },
        )
        SwitchItem(
            icon = SolarIcons.LineDuotone.Layers.imageVector,
            title = AppStrings.get(R.string.str_background_parallax),
            subtitle =
                if (none) {
                    AppStrings.get(R.string.str_choose_an_animated_background_first)
                } else {
                    AppStrings.get(R.string.str_background_shifts_smoothly_as_you_tilt)
                },
            shape = itemShape(count - 2, count),
            checked = settings.backgroundParallax,
            enabled = !none,
            onChange = Appearance::setBackgroundParallax,
        )
        SwitchItem(
            icon = SolarIcons.LineDuotone.Confetti.imageVector,
            title = AppStrings.get(R.string.str_seasonal_themes),
            subtitle =
                when {
                    none -> AppStrings.get(R.string.str_choose_an_animated_background_first)
                    event != null -> AppStrings.get(
                        R.string.fmt_it_s_season_special_background_active,
                        event.label,
                        event.endLabel,
                    )
                    else -> AppStrings.get(R.string.str_special_backgrounds_for_halloween_christmas_and)
                },
            shape = itemShape(count - 1, count),
            checked = settings.seasonalThemes,
            enabled = !none,
            onChange = Appearance::setSeasonalThemes,
        )
    }

    if (showPicker) {
        OptionDialog(
            icon = SolarIcons.LineDuotone.PlayStream.imageVector,
            title = AppStrings.get(R.string.settings_background),
            options = types,
            selected = settings.backgroundType,
            label = { it.label },
            onSelect = Appearance::setBackgroundType,
            onDismiss = { showPicker = false },
        )
    }
    if (showIntervalDialog) {
        OptionDialog(
            icon = SolarIcons.LineDuotone.Shuffle.imageVector,
            title = AppStrings.get(R.string.str_change_random_background),
            options = RandomInterval.entries,
            selected = settings.randomInterval,
            label = { it.label },
            onSelect = Appearance::setRandomInterval,
            onDismiss = { showIntervalDialog = false },
        )
    }
}

@Composable
internal fun NightModeGroup() {
    val settings by Appearance.settings.collectAsStateWithLifecycle()
    SettingGroup(
        icon = SolarIcons.LineDuotone.Sun.imageVector,
        title = stringResource(R.string.settings_night_mode),
        initiallyExpanded = false,
    ) {
        val options =
            listOf(
                Triple(stringResource(R.string.theme_dark), SolarIcons.LineDuotone.Moon.imageVector, ThemeMode.DARK),
                Triple(stringResource(R.string.theme_light), SolarIcons.LineDuotone.Sun2.imageVector, ThemeMode.LIGHT),
                Triple(
                    stringResource(R.string.theme_system),
                    SolarIcons.LineDuotone.SettingsMinimalistic.imageVector,
                    ThemeMode.SYSTEM,
                ),
            )
        options.forEachIndexed { index, (label, icon, mode) ->
            NightModeItem(
                title = label,
                icon = icon,
                selected = settings.mode == mode,
                shape = itemShape(index, options.size),
                onClick = { Appearance.setMode(mode) },
            )
        }
    }
}

@Composable
internal fun NightModeItem(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    shape: Shape,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    PrefItem(
        icon = icon,
        title = title,
        subtitle = null,
        shape = shape,
        container = if (selected) cs.primaryContainer else itemContainer(),
        content = if (selected) cs.onPrimaryContainer else cs.onSurface,
        onClick = onClick,
        badge = if (selected) cs.onSecondaryContainer else cs.primary,
        badgeTint = if (selected) cs.secondaryContainer else cs.onPrimary,
        end = {
            Icon(
                if (selected) SolarIcons.LineDuotone.CheckCircle.imageVector else SolarIcons.LineDuotone.Circle.imageVector,
                contentDescription = null,
                modifier = Modifier.padding(end = 8.dp),
            )
        },
    )
}

@Composable
private fun ProgressiveBlurRadiusDialog(
    currentRadius: Int,
    onDismiss: () -> Unit,
) {
    val original =
        rememberSaveable {
            currentRadius.coerceIn(PROGRESSIVE_BLUR_RADIUS_MIN, PROGRESSIVE_BLUR_RADIUS_MAX)
        }
    var selected by rememberSaveable { mutableIntStateOf(original) }
    var confirmed by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) { if (confirmed) onDismiss() }
    val cancel = {
        if (!confirmed) Appearance.setProgressiveBlurRadius(original)
        onDismiss()
    }
    val span = (PROGRESSIVE_BLUR_RADIUS_MAX - PROGRESSIVE_BLUR_RADIUS_MIN).toFloat()
    val sliderTick = rememberStableHapticAction(HapticFeedbackType.SegmentTick)
    val sliderState =
        rememberSliderState(
            value = (selected - PROGRESSIVE_BLUR_RADIUS_MIN) / span,
        )

    AppDialog(
        icon = SolarIcons.LineDuotone.RadialBlur.imageVector,
        title = AppStrings.get(R.string.str_progressive_blur_radius),
        onDismiss = cancel,
        confirmButton = {
            DialogConfirmButton(AppStrings.get(R.string.str_save)) {
                confirmed = true
                onDismiss()
            }
        },
        dismissButton = { DialogCancelButton(label = AppStrings.get(R.string.str_cancel), onClick = cancel) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "$selected dp",
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.headlineMedium,
                )
                Slider(
                    state = sliderState,
                    onValueChange = {
                        val snapped =
                            (PROGRESSIVE_BLUR_RADIUS_MIN + Math.round(it * span))
                                .coerceIn(PROGRESSIVE_BLUR_RADIUS_MIN, PROGRESSIVE_BLUR_RADIUS_MAX)
                        if (snapped != selected) {
                            sliderTick()
                            Appearance.setProgressiveBlurRadius(snapped)
                        }
                        selected = snapped
                        sliderState.value = (snapped - PROGRESSIVE_BLUR_RADIUS_MIN) / span
                    },
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "$PROGRESSIVE_BLUR_RADIUS_MIN dp",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "$PROGRESSIVE_BLUR_RADIUS_MAX dp",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    AppStrings.get(R.string.str_progressive_blur_radius_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}
