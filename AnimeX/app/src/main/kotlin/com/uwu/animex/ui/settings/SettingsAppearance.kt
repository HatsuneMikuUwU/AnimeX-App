@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.uwu.animex.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DesignServices
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.SettingsSuggest
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.local.BarEffect
import com.uwu.animex.data.local.PROGRESSIVE_BLUR_RADIUS_MAX
import com.uwu.animex.data.local.PROGRESSIVE_BLUR_RADIUS_MIN
import com.uwu.animex.data.local.PaletteStyle
import com.uwu.animex.data.local.ThemeMode
import com.uwu.animex.data.local.UiStyle
import com.uwu.animex.ui.theme.isMiuixUi
import top.yukonga.miuix.kmp.basic.Slider as MiuixSlider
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
import com.uwu.animex.ui.theme.HOME_CARD_SCALE_MAX
import com.uwu.animex.ui.theme.HOME_CARD_SCALE_MIN
import com.uwu.animex.ui.theme.HOME_CARD_SCALE_STEP
import com.uwu.animex.ui.theme.UI_SCALE_MAX
import com.uwu.animex.ui.theme.UI_SCALE_MIN
import com.uwu.animex.ui.theme.UI_SCALE_STEP
import com.uwu.animex.ui.theme.coerceToFontScale
import com.uwu.animex.ui.theme.coerceToHomeCardScale
import com.uwu.animex.ui.theme.coerceToUiScale
import com.uwu.animex.ui.theme.effectiveSpec
import com.uwu.animex.ui.theme.toHexString
import com.uwu.animex.ui.theme.toUiScalePercent

@Composable
internal fun UiScaleGroup() {
    val cs = MaterialTheme.colorScheme
    val settings by Appearance.settings.collectAsStateWithLifecycle()
    var showDensityDialog by rememberSaveable { mutableStateOf(false) }
    var showFontDialog by rememberSaveable { mutableStateOf(false) }

    SettingGroup(
        icon = Icons.Outlined.ZoomIn,
        title = stringResource(R.string.settings_ui_scale),
        initiallyExpanded = false,
    ) {
        SwitchItem(
            icon = Icons.Outlined.AspectRatio,
            title = AppStrings.get(R.string.str_auto_scale),
            subtitle = AppStrings.get(R.string.str_adjust_ui_size_to_match_your),
            shape = itemShape(0, 3),
            checked = settings.autoScaleUi,
            enabled = true,
            onChange = Appearance::setAutoScaleUi,
        )
        PrefItem(
            icon = Icons.Outlined.ZoomIn,
            title = AppStrings.get(R.string.str_display_scale),
            subtitle =
                if (settings.autoScaleUi) {
                    AppStrings.get(R.string.str_disabled_when_auto_scale_is_active)
                } else {
                    AppStrings.get(R.string.fmt_of_system_default_size, settings.uiScale.toUiScalePercent())
                },
            shape = itemShape(1, 3),
            container = itemContainer(),
            content = cs.onSurface,
            enabled = !settings.autoScaleUi,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showDensityDialog = true },
        )
        PrefItem(
            icon = Icons.Outlined.FormatSize,
            title = AppStrings.get(R.string.str_font_size),
            subtitle =
                if (settings.autoScaleUi) {
                    AppStrings.get(R.string.str_disabled_when_auto_scale_is_active)
                } else {
                    AppStrings.get(R.string.fmt_of_default_size, settings.fontScale.toUiScalePercent())
                },
            shape = itemShape(2, 3),
            container = itemContainer(),
            content = cs.onSurface,
            enabled = !settings.autoScaleUi,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showFontDialog = true },
        )
    }

    if (showDensityDialog) {
        LiveScaleDialog(
            icon = Icons.Outlined.ZoomIn,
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

    if (showFontDialog) {
        LiveScaleDialog(
            icon = Icons.Outlined.FormatSize,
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
}

@Composable
internal fun CustomizationGroup() {
    val cs = MaterialTheme.colorScheme
    val settings by Appearance.settings.collectAsStateWithLifecycle()
    val dynamicActive = settings.dynamicColor && DynamicColorSupported
    val runningSpec = effectiveSpec(settings.paletteStyle, settings.colorSpec)
    val offeredSpecs = settings.paletteStyle.offeredSpecs
    var showAccentSheet by rememberSaveable { mutableStateOf(false) }
    var showStyleDialog by rememberSaveable { mutableStateOf(false) }
    var showSpecDialog by rememberSaveable { mutableStateOf(false) }
    var showCardScaleDialog by rememberSaveable { mutableStateOf(false) }
    var showBarEffectDialog by rememberSaveable { mutableStateOf(false) }
    var showCustomColorSheet by rememberSaveable { mutableStateOf(false) }
    var showContrastDialog by rememberSaveable { mutableStateOf(false) }
    var showRoleSheet by rememberSaveable { mutableStateOf(false) }
    var showColorAnimDialog by rememberSaveable { mutableStateOf(false) }
    var showUiStyleDialog by rememberSaveable { mutableStateOf(false) }
    var showProgressiveRadiusDialog by rememberSaveable { mutableStateOf(false) }
    val itemCount = 19
    val barEffectEnabled = settings.blur && BlurSupported
    val progressiveRadiusEnabled = barEffectEnabled && settings.progressiveBlur

    SettingGroup(
        icon = Icons.Outlined.DesignServices,
        title = stringResource(R.string.settings_customization),
        initiallyExpanded = false,
    ) {
        PrefItem(
            icon = Icons.Outlined.DesignServices,
            title = AppStrings.get(R.string.str_ui_style),
            subtitle = "${settings.uiStyle.label} · ${AppStrings.get(R.string.str_ui_style_desc)}",
            shape = itemShape(0, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showUiStyleDialog = true },
        )
        PrefItem(
            icon = Icons.Outlined.Palette,
            title = AppStrings.get(R.string.str_color_scheme),
            subtitle =
                if (dynamicActive) {
                    AppStrings.get(R.string.str_turn_off_dynamic_color_first_to)
                } else {
                    AppStrings.get(R.string.str_app_theme_will_be_based_on)
                },
            shape = itemShape(1, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            enabled = !dynamicActive,
            onClick = { showAccentSheet = true },
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            end = { ColorSchemePreview() },
        )
        PrefItem(
            icon = Icons.Outlined.Colorize,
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
            shape = itemShape(2, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            enabled = !dynamicActive,
            onClick = { showCustomColorSheet = true },
            badge = cs.primary,
            badgeTint = cs.onPrimary,
        )
        PrefItem(
            icon = Icons.Outlined.Style,
            title = AppStrings.get(R.string.str_palette_style),
            subtitle = settings.paletteStyle.label,
            shape = itemShape(3, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showStyleDialog = true },
        )
        PrefItem(
            icon = Icons.Outlined.Tune,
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
            shape = itemShape(4, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            enabled = !settings.paletteStyle.forcesSpec2026,
            onClick = { showSpecDialog = true },
            badge = cs.primary,
            badgeTint = cs.onPrimary,
        )
        PrefItem(
            icon = Icons.Outlined.Contrast,
            title = AppStrings.get(R.string.str_contrast),
            subtitle = settings.contrast.contrastLabel(),
            shape = itemShape(5, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showContrastDialog = true },
        )
        PrefItem(
            icon = Icons.Outlined.Palette,
            title = AppStrings.get(R.string.str_per_role_colors),
            subtitle =
                if (settings.roleOverrides.isEmpty) {
                    AppStrings.get(R.string.str_lock_primary_secondary_tertiary_and_other)
                } else {
                    AppStrings.get(R.string.fmt_roles_locked, settings.roleOverrides.count)
                },
            shape = itemShape(6, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showRoleSheet = true },
        )
        SwitchItem(
            icon = Icons.Outlined.Animation,
            title = AppStrings.get(R.string.str_animate_color_changes),
            subtitle = AppStrings.get(R.string.str_smoothly_animate_app_colors_when_changing),
            shape = itemShape(7, itemCount),
            checked = settings.animateColorChange,
            enabled = true,
            onChange = Appearance::setAnimateColorChange,
        )
        PrefItem(
            icon = Icons.Outlined.Timer,
            title = AppStrings.get(R.string.str_animation_duration),
            subtitle =
                if (settings.animateColorChange) {
                    "${settings.colorAnimationMs} ms"
                } else {
                    AppStrings.get(R.string.str_enable_animate_color_first)
                },
            shape = itemShape(8, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            enabled = settings.animateColorChange,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showColorAnimDialog = true },
        )
        SwitchItem(
            icon = Icons.Outlined.FormatColorFill,
            title = AppStrings.get(R.string.str_dynamic_colors),
            subtitle =
                if (DynamicColorSupported) {
                    AppStrings.get(R.string.str_when_enabled_app_colors_follow_your)
                } else {
                    AppStrings.get(R.string.str_requires_android_12_or_higher)
                },
            shape = itemShape(9, itemCount),
            checked = dynamicActive,
            enabled = DynamicColorSupported,
            onChange = Appearance::setDynamicColor,
        )
        SwitchItem(
            icon = Icons.Outlined.Contrast,
            title = AppStrings.get(R.string.str_amoled_mode),
            subtitle = AppStrings.get(R.string.str_pure_black_background_in_dark_mode),
            shape = itemShape(10, itemCount),
            checked = settings.amoled,
            enabled = true,
            onChange = Appearance::setAmoled,
        )
        SwitchItem(
            icon = Icons.Outlined.BlurOn,
            title = AppStrings.get(R.string.str_blur_effect),
            subtitle =
                if (BlurSupported) {
                    AppStrings.get(R.string.str_enable_blur_effects_across_the_app)
                } else {
                    AppStrings.get(R.string.str_requires_android_13_or_higher)
                },
            shape = itemShape(11, itemCount),
            checked = settings.blur && BlurSupported,
            enabled = BlurSupported,
            onChange = Appearance::setBlur,
        )
        PrefItem(
            icon = Icons.Outlined.Tab,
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
            shape = itemShape(12, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            enabled = barEffectEnabled,
            onClick = { showBarEffectDialog = true },
            badge = cs.primary,
            badgeTint = cs.onPrimary,
        )
        SwitchItem(
            icon = Icons.Outlined.BlurOn,
            title = AppStrings.get(R.string.str_progressive_blur),
            subtitle =
                when {
                    !BlurSupported -> AppStrings.get(R.string.str_requires_android_13_or_higher)
                    barEffectEnabled -> AppStrings.get(R.string.str_progressive_blur_desc)
                    else -> AppStrings.get(R.string.str_enable_blur_effect_first)
                },
            shape = itemShape(13, itemCount),
            checked = settings.progressiveBlur && barEffectEnabled,
            enabled = barEffectEnabled,
            onChange = Appearance::setProgressiveBlur,
        )
        PrefItem(
            icon = Icons.Outlined.Tune,
            title = AppStrings.get(R.string.str_progressive_blur_radius),
            subtitle =
                when {
                    !BlurSupported -> AppStrings.get(R.string.str_requires_android_13_or_higher)
                    !settings.blur -> AppStrings.get(R.string.str_enable_blur_effect_first)
                    !settings.progressiveBlur -> AppStrings.get(R.string.str_enable_progressive_blur_first)
                    else -> "${settings.progressiveBlurRadius} dp"
                },
            shape = itemShape(14, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            enabled = progressiveRadiusEnabled,
            onClick = { showProgressiveRadiusDialog = true },
            badge = cs.primary,
            badgeTint = cs.onPrimary,
        )
        PrefItem(
            icon = Icons.Outlined.ViewCarousel,
            title = AppStrings.get(R.string.str_poster_size),
            subtitle = AppStrings.get(R.string.fmt_of_default_size, settings.homeCardScale.toUiScalePercent()),
            shape = itemShape(15, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showCardScaleDialog = true },
        )
        SwitchItem(
            icon = Icons.Outlined.Tag,
            title = AppStrings.get(R.string.str_compact_numbers),
            subtitle = AppStrings.get(R.string.str_shorten_view_and_favorite_counts_e),
            shape = itemShape(16, itemCount),
            checked = settings.compactNumbers,
            enabled = true,
            onChange = Appearance::setCompactNumbers,
        )
        SwitchItem(
            icon = Icons.Outlined.VisibilityOff,
            title = AppStrings.get(R.string.str_hide_views_favorites),
            subtitle = AppStrings.get(R.string.str_hide_view_and_favorite_counts_on),
            shape = itemShape(17, itemCount),
            checked = settings.hideStats,
            enabled = true,
            onChange = Appearance::setHideStats,
        )
        SwitchItem(
            icon = Icons.Outlined.TouchApp,
            title = AppStrings.get(R.string.str_haptics),
            subtitle = AppStrings.get(R.string.str_subtle_vibration_when_tapping_buttons_cards),
            shape = itemShape(18, itemCount),
            checked = settings.hapticsEnabled,
            enabled = true,
            onChange = Appearance::setHapticsEnabled,
        )
    }

    if (showCardScaleDialog) {
        LiveScaleDialog(
            icon = Icons.Outlined.ViewCarousel,
            title = AppStrings.get(R.string.str_poster_size),
            description =
                AppStrings.get(R.string.str_adjust_card_width_in_home_rows) +
                    AppStrings.get(R.string.str_changes_preview_live_as_you_drag),
            currentScale = settings.homeCardScale,
            min = HOME_CARD_SCALE_MIN,
            max = HOME_CARD_SCALE_MAX,
            step = HOME_CARD_SCALE_STEP,
            coerce = { it.coerceToHomeCardScale() },
            onApply = Appearance::setHomeCardScale,
            onDismiss = { showCardScaleDialog = false },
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

    if (showUiStyleDialog) {
        OptionDialog(
            icon = Icons.Outlined.DesignServices,
            title = AppStrings.get(R.string.str_ui_style),
            options = UiStyle.entries,
            selected = settings.uiStyle,
            label = { it.label },
            onSelect = Appearance::setUiStyle,
            onDismiss = { showUiStyleDialog = false },
        )
    }

    if (showStyleDialog) {
        OptionDialog(
            icon = Icons.Outlined.Style,
            title = AppStrings.get(R.string.str_palette_style),
            options = PaletteStyle.entries,
            selected = settings.paletteStyle,
            label = { it.label },
            onSelect = Appearance::setPaletteStyle,
            onDismiss = { showStyleDialog = false },
        )
    }

    if (showBarEffectDialog) {
        OptionDialog(
            icon = Icons.Outlined.Tab,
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

    if (showSpecDialog) {
        OptionDialog(
            icon = Icons.Outlined.Tune,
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
private fun LiveScaleDialog(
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
        dismissButton = { DialogCancelButton(label = AppStrings.get(R.string.action_cancel), onClick = cancel) },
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
                if (isMiuixUi()) {
                    MiuixSlider(
                        value = (selected - min) / span,
                        onValueChange = {
                            val snapped = coerce(min + it * span)
                            if (snapped != selected) sliderTick()
                            if (live && snapped != selected) onApply(snapped)
                            selected = snapped
                        },
                        steps = Math.round(span / step) - 1,
                    )
                } else {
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
                }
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
        icon = Icons.Outlined.Animation,
        title = stringResource(R.string.settings_background),
        initiallyExpanded = false,
    ) {
        PrefItem(
            icon = Icons.Outlined.Animation,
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
            icon = Icons.Outlined.Shuffle,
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
            icon = Icons.Outlined.Layers,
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
            icon = Icons.Outlined.Celebration,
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
            icon = Icons.Outlined.Animation,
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
            icon = Icons.Outlined.Shuffle,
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
        icon = Icons.Outlined.BrightnessMedium,
        title = stringResource(R.string.settings_night_mode),
        initiallyExpanded = false,
    ) {
        val options =
            listOf(
                Triple(stringResource(R.string.theme_dark), Icons.Outlined.DarkMode, ThemeMode.DARK),
                Triple(stringResource(R.string.theme_light), Icons.Outlined.LightMode, ThemeMode.LIGHT),
                Triple(stringResource(R.string.theme_system), Icons.Outlined.SettingsSuggest, ThemeMode.SYSTEM),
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
                if (selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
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
        icon = Icons.Outlined.BlurOn,
        title = AppStrings.get(R.string.str_progressive_blur_radius),
        onDismiss = cancel,
        confirmButton = {
            DialogConfirmButton(AppStrings.get(R.string.str_save)) {
                confirmed = true
                onDismiss()
            }
        },
        dismissButton = { DialogCancelButton(label = AppStrings.get(R.string.action_cancel), onClick = cancel) },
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
                if (isMiuixUi()) {
                    MiuixSlider(
                        value = (selected - PROGRESSIVE_BLUR_RADIUS_MIN) / span,
                        onValueChange = {
                            val snapped =
                                (PROGRESSIVE_BLUR_RADIUS_MIN + Math.round(it * span))
                                    .coerceIn(PROGRESSIVE_BLUR_RADIUS_MIN, PROGRESSIVE_BLUR_RADIUS_MAX)
                            if (snapped != selected) {
                                sliderTick()
                                Appearance.setProgressiveBlurRadius(snapped)
                            }
                            selected = snapped
                        },
                    )
                } else {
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
                }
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
