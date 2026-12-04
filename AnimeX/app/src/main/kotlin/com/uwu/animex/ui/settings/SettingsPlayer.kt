@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.uwu.animex.ui.settings

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Percent
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.SlowMotionVideo
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.data.local.PlayerButton
import com.uwu.animex.data.local.PlayerOrientation
import com.uwu.animex.data.local.PlayerPrefs
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogCheckRow
import com.uwu.animex.ui.common.DialogConfirmButton

@Composable
internal fun PlayerGroup() {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val hidden by PlayerPrefs.hiddenButtons.collectAsStateWithLifecycle()
    val gesturesEnabled by PlayerPrefs.gesturesEnabled.collectAsStateWithLifecycle()
    val progressPref by PlayerPrefs.progressPreference.collectAsStateWithLifecycle()
    val switchOnFail by PlayerPrefs.switchOnFailure.collectAsStateWithLifecycle()
    val orientation by PlayerPrefs.defaultOrientation.collectAsStateWithLifecycle()
    val showLoading by PlayerPrefs.showLoadingCircle.collectAsStateWithLifecycle()
    val rememberLevels by PlayerPrefs.rememberLevels.collectAsStateWithLifecycle()
    val enablePip by PlayerPrefs.enablePip.collectAsStateWithLifecycle()
    val autoplay by PlayerPrefs.autoplayEnabled.collectAsStateWithLifecycle()
    val controlsTimeout by PlayerPrefs.controlsTimeoutMs.collectAsStateWithLifecycle()
    val skipIntroMs by PlayerPrefs.skipIntroMs.collectAsStateWithLifecycle()
    val aniSkipEnabled by PlayerPrefs.aniSkipEnabled.collectAsStateWithLifecycle()
    val autoSkipOp by PlayerPrefs.autoSkipOp.collectAsStateWithLifecycle()
    val autoSkipEd by PlayerPrefs.autoSkipEd.collectAsStateWithLifecycle()
    val autoSkipRecap by PlayerPrefs.autoSkipRecap.collectAsStateWithLifecycle()
    val displayVolPer by PlayerPrefs.displayVolPer.collectAsStateWithLifecycle()
    val invertDuration by PlayerPrefs.invertDuration.collectAsStateWithLifecycle()
    val playerFullscreen by PlayerPrefs.playerFullscreen.collectAsStateWithLifecycle()
    val reduceMotion by PlayerPrefs.reduceMotion.collectAsStateWithLifecycle()
    val alwaysExternal by PlayerPrefs.alwaysUseExternal.collectAsStateWithLifecycle()
    val swapVolBright by PlayerPrefs.swapVolumeBrightness.collectAsStateWithLifecycle()
    val swapIndicator by PlayerPrefs.swapIndicator.collectAsStateWithLifecycle()
    val externalPkg by PlayerPrefs.externalPackage.collectAsStateWithLifecycle()
    val volumeBoost by PlayerPrefs.volumeBoost.collectAsStateWithLifecycle()
    val audioFocus by PlayerPrefs.audioFocus.collectAsStateWithLifecycle()
    val pauseOnNoisy by PlayerPrefs.pauseOnNoisy.collectAsStateWithLifecycle()
    val backgroundPlay by PlayerPrefs.backgroundPlay.collectAsStateWithLifecycle()
    var showDialog by rememberSaveable { mutableStateOf(false) }
    var showProgressDialog by rememberSaveable { mutableStateOf(false) }
    var showOrientDialog by rememberSaveable { mutableStateOf(false) }
    var showTimeoutDialog by rememberSaveable { mutableStateOf(false) }
    var showSkipIntroDialog by rememberSaveable { mutableStateOf(false) }
    var showExternalDialog by rememberSaveable { mutableStateOf(false) }

    SettingGroup(icon = Icons.Outlined.PlayCircle, title = stringResource(R.string.settings_player), initiallyExpanded = false) {
        PrefItem(
            icon = Icons.Outlined.Percent,
            title = stringResource(R.string.settings_watched_threshold),
            subtitle = "${(progressPref * 100).toInt()}%",
            shape = itemShape(0, 26),
            container = cs.surfaceContainerHighest,
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showProgressDialog = true },
        )
        SwitchItem(
            icon = Icons.Outlined.Sync,
            title = stringResource(R.string.settings_switch_quality_on_fail),
            subtitle = stringResource(R.string.settings_switch_quality_on_fail_desc),
            shape = itemShape(1, 26),
            checked = switchOnFail,
            enabled = true,
            onChange = PlayerPrefs::setSwitchOnFailure,
        )
        PrefItem(
            icon = Icons.Outlined.ScreenRotation,
            title = stringResource(R.string.settings_screen_orientation),
            subtitle = orientation.label,
            shape = itemShape(2, 26),
            container = cs.surfaceContainerHighest,
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showOrientDialog = true },
        )
        SwitchItem(
            icon = Icons.Outlined.HourglassEmpty,
            title = stringResource(R.string.settings_show_loading),
            subtitle = stringResource(R.string.settings_show_loading_desc),
            shape = itemShape(3, 26),
            checked = showLoading,
            enabled = true,
            onChange = PlayerPrefs::setShowLoadingCircle,
        )
        SwitchItem(
            icon = Icons.Outlined.BrightnessMedium,
            title = stringResource(R.string.settings_remember_levels),
            subtitle = stringResource(R.string.settings_remember_levels_desc),
            shape = itemShape(4, 26),
            checked = rememberLevels,
            enabled = true,
            onChange = PlayerPrefs::setRememberLevels,
        )
        SwitchItem(
            icon = Icons.Outlined.PlayArrow,
            title = stringResource(R.string.settings_autoplay),
            subtitle = stringResource(R.string.settings_autoplay_desc),
            shape = itemShape(5, 26),
            checked = autoplay,
            enabled = true,
            onChange = PlayerPrefs::setAutoplayEnabled,
        )
        SwitchItem(
            icon = Icons.Outlined.Schedule,
            title = stringResource(R.string.settings_invert_duration),
            subtitle = stringResource(R.string.settings_invert_duration_desc),
            shape = itemShape(6, 26),
            checked = invertDuration,
            enabled = true,
            onChange = PlayerPrefs::setInvertDuration,
        )
        SwitchItem(
            icon = Icons.Outlined.Fullscreen,
            title = stringResource(R.string.settings_fullscreen),
            subtitle = stringResource(R.string.settings_fullscreen_desc),
            shape = itemShape(7, 26),
            checked = playerFullscreen,
            enabled = true,
            onChange = PlayerPrefs::setPlayerFullscreen,
        )
        SwitchItem(
            icon = Icons.Outlined.SlowMotionVideo,
            title = stringResource(R.string.settings_reduce_motion),
            subtitle = stringResource(R.string.settings_reduce_motion_desc),
            shape = itemShape(8, 26),
            checked = reduceMotion,
            enabled = true,
            onChange = PlayerPrefs::setReduceMotion,
        )
        SwitchItem(
            icon = Icons.AutoMirrored.Outlined.OpenInNew,
            title = stringResource(R.string.settings_always_external),
            subtitle = stringResource(R.string.settings_always_external_desc),
            shape = itemShape(9, 26),
            checked = alwaysExternal,
            enabled = true,
            onChange = PlayerPrefs::setAlwaysUseExternal,
        )
        PrefItem(
            icon = Icons.Outlined.Apps,
            title = stringResource(R.string.settings_external_player),
            subtitle = if (externalPkg.isBlank()) stringResource(R.string.settings_external_auto) else externalPkg,
            shape = itemShape(10, 26),
            container = cs.surfaceContainerHighest,
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showExternalDialog = true },
        )
        SwitchItem(
            icon = Icons.Outlined.TouchApp,
            title = stringResource(R.string.settings_player_gestures),
            subtitle = stringResource(R.string.settings_player_gestures_desc),
            shape = itemShape(11, 26),
            checked = gesturesEnabled,
            enabled = true,
            onChange = PlayerPrefs::setGesturesEnabled,
        )
        SwitchItem(
            icon = Icons.Outlined.SwapVert,
            title = stringResource(R.string.settings_swap_volume_brightness),
            subtitle = stringResource(R.string.settings_swap_volume_brightness_desc),
            shape = itemShape(12, 26),
            checked = swapVolBright,
            enabled = gesturesEnabled,
            onChange = PlayerPrefs::setSwapVolumeBrightness,
        )
        SwitchItem(
            icon = Icons.Outlined.SwapVert,
            title = stringResource(R.string.settings_swap_indicator),
            subtitle = stringResource(R.string.settings_swap_indicator_desc),
            shape = itemShape(13, 26),
            checked = swapIndicator,
            enabled = gesturesEnabled,
            onChange = PlayerPrefs::setSwapIndicator,
        )
        SwitchItem(
            icon = Icons.AutoMirrored.Outlined.VolumeUp,
            title = stringResource(R.string.settings_percent_indicator),
            subtitle = stringResource(R.string.settings_percent_indicator_desc),
            shape = itemShape(14, 26),
            checked = displayVolPer,
            enabled = gesturesEnabled,
            onChange = PlayerPrefs::setDisplayVolPer,
        )
        SwitchItem(
            icon = Icons.AutoMirrored.Outlined.VolumeUp,
            title = stringResource(R.string.settings_volume_boost),
            subtitle = stringResource(R.string.settings_volume_boost_desc),
            shape = itemShape(15, 26),
            checked = volumeBoost,
            enabled = gesturesEnabled,
            onChange = PlayerPrefs::setVolumeBoost,
        )
        SwitchItem(
            icon = Icons.Outlined.MusicNote,
            title = stringResource(R.string.settings_audio_focus),
            subtitle = stringResource(R.string.settings_audio_focus_desc),
            shape = itemShape(16, 26),
            checked = audioFocus,
            enabled = true,
            onChange = PlayerPrefs::setAudioFocus,
        )
        SwitchItem(
            icon = Icons.Outlined.Headphones,
            title = stringResource(R.string.settings_pause_headset),
            subtitle = stringResource(R.string.settings_pause_headset_desc),
            shape = itemShape(17, 26),
            checked = pauseOnNoisy,
            enabled = true,
            onChange = PlayerPrefs::setPauseOnNoisy,
        )
        SwitchItem(
            icon = Icons.Outlined.PlayCircle,
            title = stringResource(R.string.settings_background_play),
            subtitle = stringResource(R.string.settings_background_play_desc),
            shape = itemShape(18, 26),
            checked = backgroundPlay,
            enabled = true,
            onChange = PlayerPrefs::setBackgroundPlay,
        )
        PrefItem(
            icon = Icons.Outlined.VisibilityOff,
            title = stringResource(R.string.settings_hide_buttons),
            subtitle =
                if (hidden.isEmpty()) {
                    stringResource(R.string.settings_hide_buttons_none)
                } else {
                    stringResource(
                        R.string.settings_hide_buttons_list,
                        PlayerButton.entries.filter { it in hidden }.joinToString { it.label },
                    )
                },
            shape = itemShape(19, 26),
            container = cs.surfaceContainerHighest,
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showDialog = true },
        )
        PrefItem(
            icon = Icons.Outlined.Timer,
            title = stringResource(R.string.settings_controls_timeout),
            subtitle = stringResource(R.string.settings_seconds, controlsTimeout / 1000),
            shape = itemShape(20, 26),
            container = cs.surfaceContainerHighest,
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showTimeoutDialog = true },
        )
        PrefItem(
            icon = Icons.Outlined.FastForward,
            title = stringResource(R.string.settings_skip_intro_length),
            subtitle = stringResource(R.string.settings_seconds, skipIntroMs / 1000),
            shape = itemShape(21, 26),
            container = cs.surfaceContainerHighest,
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showSkipIntroDialog = true },
        )
        SwitchItem(
            icon = Icons.Outlined.FastForward,
            title = stringResource(R.string.settings_enable_aniskip),
            subtitle = stringResource(R.string.settings_enable_aniskip_desc),
            shape = itemShape(22, 26),
            checked = aniSkipEnabled,
            enabled = true,
            onChange = PlayerPrefs::setAniSkipEnabled,
        )
        SwitchItem(
            icon = Icons.Outlined.FastForward,
            title = stringResource(R.string.settings_auto_skip_op),
            subtitle = stringResource(R.string.settings_auto_skip_desc),
            shape = itemShape(23, 26),
            checked = autoSkipOp,
            enabled = aniSkipEnabled,
            onChange = PlayerPrefs::setAutoSkipOp,
        )
        SwitchItem(
            icon = Icons.Outlined.FastForward,
            title = stringResource(R.string.settings_auto_skip_ed),
            subtitle = stringResource(R.string.settings_auto_skip_desc),
            shape = itemShape(24, 26),
            checked = autoSkipEd,
            enabled = aniSkipEnabled,
            onChange = PlayerPrefs::setAutoSkipEd,
        )
        SwitchItem(
            icon = Icons.Outlined.FastForward,
            title = stringResource(R.string.settings_auto_skip_recap),
            subtitle = stringResource(R.string.settings_auto_skip_desc),
            shape = itemShape(25, 26),
            checked = autoSkipRecap,
            enabled = aniSkipEnabled,
            onChange = PlayerPrefs::setAutoSkipRecap,
        )
    }

    if (showSkipIntroDialog) {
        data class SkipIntroOpt(
            val ms: Int,
            val label: String,
        )
        val options =
            listOf(
                SkipIntroOpt(60_000, durationLabel(ctx, 60)),
                SkipIntroOpt(75_000, durationLabel(ctx, 75)),
                SkipIntroOpt(85_000, durationLabel(ctx, 85, default = true)),
                SkipIntroOpt(90_000, durationLabel(ctx, 90)),
                SkipIntroOpt(105_000, durationLabel(ctx, 105)),
                SkipIntroOpt(120_000, durationLabel(ctx, 120)),
            )
        val selected = options.firstOrNull { it.ms == skipIntroMs } ?: options[2]
        OptionDialog(
            icon = Icons.Outlined.FastForward,
            title = stringResource(R.string.settings_skip_intro_length),
            options = options,
            selected = selected,
            label = { it.label },
            onSelect = { choice -> PlayerPrefs.setSkipIntroMs(choice.ms) },
            onDismiss = { showSkipIntroDialog = false },
        )
    }

    if (showTimeoutDialog) {
        data class TimeoutOpt(
            val ms: Int,
            val label: String,
        )
        val options =
            listOf(
                TimeoutOpt(2000, durationLabel(ctx, 2)),
                TimeoutOpt(3000, durationLabel(ctx, 3)),
                TimeoutOpt(4000, durationLabel(ctx, 4)),
                TimeoutOpt(5000, durationLabel(ctx, 5)),
                TimeoutOpt(8000, durationLabel(ctx, 8)),
                TimeoutOpt(10000, durationLabel(ctx, 10)),
            )
        val selected = options.firstOrNull { it.ms == controlsTimeout } ?: options[2]
        OptionDialog(
            icon = Icons.Outlined.Timer,
            title = stringResource(R.string.settings_controls_timeout),
            options = options,
            selected = selected,
            label = { it.label },
            onSelect = { choice -> PlayerPrefs.setControlsTimeoutMs(choice.ms) },
            onDismiss = { showTimeoutDialog = false },
        )
    }

    if (showExternalDialog) {
        val ctx = LocalContext.current
        val installed = remember {
            com.uwu.animex.ui.player.ExternalPlayer
                .installed(ctx)
        }

        data class ExtOpt(
            val pkg: String,
            val label: String,
        )
        val options = listOf(ExtOpt("", stringResource(R.string.settings_external_auto))) + installed.map { ExtOpt(it.packageName, it.label) }
        val selected = options.firstOrNull { it.pkg == externalPkg } ?: options.first()
        OptionDialog(
            icon = Icons.Outlined.Apps,
            title = stringResource(R.string.settings_external_player),
            options = options,
            selected = selected,
            label = { it.label },
            onSelect = { choice -> PlayerPrefs.setExternalPackage(choice.pkg) },
            onDismiss = { showExternalDialog = false },
        )
    }

    if (showProgressDialog) {
        data class ProgressOpt(
            val value: Float,
            val label: String,
        )
        val options = listOf(
            ProgressOpt(1.00f, "100%"),
            ProgressOpt(0.95f, "95%"),
            ProgressOpt(0.90f, "90%"),
            ProgressOpt(0.85f, "85%"),
            ProgressOpt(0.80f, "80%"),
            ProgressOpt(0.75f, "75%"),
            ProgressOpt(0.70f, "70%"),
        )
        val selected = options.firstOrNull { it.value == progressPref } ?: options[3]
        OptionDialog(
            icon = Icons.Outlined.Percent,
            title = stringResource(R.string.settings_watched_threshold),
            options = options,
            selected = selected,
            label = { it.label },
            onSelect = { choice -> PlayerPrefs.setProgressPreference(choice.value) },
            onDismiss = { showProgressDialog = false },
        )
    }

    if (showOrientDialog) {
        OptionDialog(
            icon = Icons.Outlined.ScreenRotation,
            title = stringResource(R.string.settings_screen_orientation),
            options = PlayerOrientation.entries,
            selected = orientation,
            label = { it.label },
            onSelect = { choice -> PlayerPrefs.setDefaultOrientation(choice) },
            onDismiss = { showOrientDialog = false },
        )
    }

    if (showDialog) {
        var draft by remember { mutableStateOf(hidden) }
        AppDialog(
            icon = Icons.Outlined.VisibilityOff,
            title = stringResource(R.string.settings_hide_buttons),
            onDismiss = { showDialog = false },
            confirmButton = {
                DialogConfirmButton(stringResource(R.string.action_ok)) {
                    PlayerPrefs.setHiddenButtons(draft)
                    showDialog = false
                }
            },
            dismissButton = { DialogCancelButton(label = stringResource(R.string.common_never_mind), onClick = { showDialog = false }) },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PlayerButton.entries.forEach { button ->
                        DialogCheckRow(
                            label = button.label,
                            checked = button in draft,
                            onClick = { draft = if (button in draft) draft - button else draft + button },
                        )
                    }
                }
            },
        )
    }
}

@Composable
private fun durationLabel(
    context: Context,
    seconds: Int,
    default: Boolean = false,
): String =
    if (default) {
        context.getString(R.string.settings_seconds_default, seconds)
    } else {
        context.getString(R.string.settings_seconds, seconds)
    }
