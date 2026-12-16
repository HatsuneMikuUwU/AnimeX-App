@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.uwu.animex.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Memory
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
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.PlaybackBufferSize
import com.uwu.animex.data.local.PlayerButton
import com.uwu.animex.data.local.PlayerOrientation
import com.uwu.animex.data.local.PlayerPrefs
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogCheckRow
import com.uwu.animex.ui.common.DialogConfirmButton
import com.uwu.animex.ui.player.VideoEffectPreset
import com.uwu.animex.ui.player.VideoEffectsSupported

@Composable
internal fun PlayerGroup() {
    val cs = MaterialTheme.colorScheme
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
    val skipFiller by PlayerPrefs.skipFiller.collectAsStateWithLifecycle()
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
    val videoEffectId by PlayerPrefs.videoEffect.collectAsStateWithLifecycle()
    val bufferSize by PlayerPrefs.playbackBufferSize.collectAsStateWithLifecycle()
    val videoEffect = remember(videoEffectId) { VideoEffectPreset.fromId(videoEffectId) }
    var showDialog by rememberSaveable { mutableStateOf(false) }
    var showVideoEffectDialog by rememberSaveable { mutableStateOf(false) }
    var showProgressDialog by rememberSaveable { mutableStateOf(false) }
    var showOrientDialog by rememberSaveable { mutableStateOf(false) }
    var showTimeoutDialog by rememberSaveable { mutableStateOf(false) }
    var showSkipIntroDialog by rememberSaveable { mutableStateOf(false) }
    var showExternalDialog by rememberSaveable { mutableStateOf(false) }
    var showBufferDialog by rememberSaveable { mutableStateOf(false) }

    SettingGroup(
        icon = Icons.Outlined.PlayCircle,
        title = stringResource(R.string.settings_player),
        initiallyExpanded = false,
    ) {
        PrefItem(
            icon = Icons.Outlined.Percent,
            title = AppStrings.get(R.string.str_when_an_episode_counts_as_watched),
            subtitle = "${(progressPref * 100).toInt()}%",
            shape = itemShape(0, 29),
            container = cs.surfaceContainerHighest,
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showProgressDialog = true },
        )
        SwitchItem(
            icon = Icons.Outlined.Sync,
            title = AppStrings.get(R.string.str_switch_quality_on_load_failure),
            subtitle = AppStrings.get(R.string.str_automatically_try_another_quality_if_video),
            shape = itemShape(1, 29),
            checked = switchOnFail,
            enabled = true,
            onChange = PlayerPrefs::setSwitchOnFailure,
        )
        PrefItem(
            icon = Icons.Outlined.ScreenRotation,
            title = AppStrings.get(R.string.str_screen_orientation),
            subtitle = orientation.label,
            shape = itemShape(2, 29),
            container = cs.surfaceContainerHighest,
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showOrientDialog = true },
        )
        PrefItem(
            icon = Icons.Outlined.AutoFixHigh,
            title = AppStrings.get(R.string.str_video_effects),
            subtitle =
                if (VideoEffectsSupported) {
                    videoEffect.label
                } else {
                    AppStrings.get(R.string.str_requires_android_13_or_higher)
                },
            shape = itemShape(3, 29),
            container = cs.surfaceContainerHighest,
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            enabled = VideoEffectsSupported,
            onClick = { showVideoEffectDialog = true },
        )
        SwitchItem(
            icon = Icons.Outlined.HourglassEmpty,
            title = AppStrings.get(R.string.str_show_center_loading_spinner),
            subtitle = AppStrings.get(R.string.str_show_loading_spinner_while_buffering),
            shape = itemShape(4, 29),
            checked = showLoading,
            enabled = true,
            onChange = PlayerPrefs::setShowLoadingCircle,
        )
        SwitchItem(
            icon = Icons.Outlined.BrightnessMedium,
            title = AppStrings.get(R.string.str_remember_last_brightness_volume),
            subtitle = AppStrings.get(R.string.str_restore_previous_brightness_and_volume_when),
            shape = itemShape(5, 29),
            checked = rememberLevels,
            enabled = true,
            onChange = PlayerPrefs::setRememberLevels,
        )
        SwitchItem(
            icon = Icons.Outlined.PlayArrow,
            title = AppStrings.get(R.string.str_autoplay_next_episode),
            subtitle = AppStrings.get(R.string.str_count_down_and_auto_play_the),
            shape = itemShape(6, 29),
            checked = autoplay,
            enabled = true,
            onChange = PlayerPrefs::setAutoplayEnabled,
        )
        SwitchItem(
            icon = Icons.Outlined.Schedule,
            title = AppStrings.get(R.string.str_invert_duration_display),
            subtitle = AppStrings.get(R.string.str_left_remaining_time_right_current_position),
            shape = itemShape(7, 29),
            checked = invertDuration,
            enabled = true,
            onChange = PlayerPrefs::setInvertDuration,
        )
        SwitchItem(
            icon = Icons.Outlined.Fullscreen,
            title = AppStrings.get(R.string.str_fullscreen),
            subtitle = AppStrings.get(R.string.str_hide_status_navigation_bars_while_watching),
            shape = itemShape(8, 29),
            checked = playerFullscreen,
            enabled = true,
            onChange = PlayerPrefs::setPlayerFullscreen,
        )
        SwitchItem(
            icon = Icons.Outlined.SlowMotionVideo,
            title = AppStrings.get(R.string.str_reduce_motion),
            subtitle = AppStrings.get(R.string.str_faster_or_minimal_player_control_animations),
            shape = itemShape(9, 29),
            checked = reduceMotion,
            enabled = true,
            onChange = PlayerPrefs::setReduceMotion,
        )
        SwitchItem(
            icon = Icons.AutoMirrored.Outlined.OpenInNew,
            title = AppStrings.get(R.string.str_always_open_in_external_player),
            subtitle = AppStrings.get(R.string.str_open_direct_streams_immediately_in_vlc),
            shape = itemShape(10, 29),
            checked = alwaysExternal,
            enabled = true,
            onChange = PlayerPrefs::setAlwaysUseExternal,
        )
        PrefItem(
            icon = Icons.Outlined.Apps,
            title = AppStrings.get(R.string.str_favorite_external_player),
            subtitle = if (externalPkg.isBlank()) AppStrings.get(R.string.str_let_the_system_choose) else externalPkg,
            shape = itemShape(11, 29),
            container = cs.surfaceContainerHighest,
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showExternalDialog = true },
        )
        SwitchItem(
            icon = Icons.Outlined.TouchApp,
            title = AppStrings.get(R.string.str_player_gestures),
            subtitle = AppStrings.get(R.string.str_double_tap_hold_for_2x_swipe),
            shape = itemShape(12, 29),
            checked = gesturesEnabled,
            enabled = true,
            onChange = PlayerPrefs::setGesturesEnabled,
        )
        SwitchItem(
            icon = Icons.Outlined.SwapVert,
            title = AppStrings.get(R.string.str_swap_volume_brightness_swipes),
            subtitle =
                if (gesturesEnabled) {
                    AppStrings.get(R.string.str_left_volume_right_brightness_default_is)
                } else {
                    AppStrings.get(R.string.str_enable_gestures_first)
                },
            shape = itemShape(13, 29),
            checked = swapVolBright,
            enabled = gesturesEnabled,
            onChange = PlayerPrefs::setSwapVolumeBrightness,
        )
        SwitchItem(
            icon = Icons.Outlined.SwapVert,
            title = AppStrings.get(R.string.str_swap_indicator_positions),
            subtitle =
                if (gesturesEnabled) {
                    AppStrings.get(R.string.str_show_volume_brightness_indicators_on_opposite)
                } else {
                    AppStrings.get(R.string.str_enable_gestures_first)
                },
            shape = itemShape(14, 29),
            checked = swapIndicator,
            enabled = gesturesEnabled,
            onChange = PlayerPrefs::setSwapIndicator,
        )
        SwitchItem(
            icon = Icons.AutoMirrored.Outlined.VolumeUp,
            title = AppStrings.get(R.string.str_show_volume_brightness_as_percentage),
            subtitle =
                if (gesturesEnabled) {
                    AppStrings.get(R.string.str_volume_or_brightness_swipe_shows_0)
                } else {
                    AppStrings.get(R.string.str_enable_gestures_first)
                },
            shape = itemShape(15, 29),
            checked = displayVolPer,
            enabled = gesturesEnabled,
            onChange = PlayerPrefs::setDisplayVolPer,
        )
        SwitchItem(
            icon = Icons.AutoMirrored.Outlined.VolumeUp,
            title = AppStrings.get(R.string.str_volume_boost),
            subtitle =
                if (gesturesEnabled) {
                    AppStrings.get(R.string.str_swipe_volume_past_100_to_boost)
                } else {
                    AppStrings.get(R.string.str_enable_gestures_first)
                },
            shape = itemShape(16, 29),
            checked = volumeBoost,
            enabled = gesturesEnabled,
            onChange = PlayerPrefs::setVolumeBoost,
        )
        SwitchItem(
            icon = Icons.Outlined.MusicNote,
            title = AppStrings.get(R.string.str_audio_focus),
            subtitle = AppStrings.get(R.string.str_automatically_pause_video_when_another_app),
            shape = itemShape(17, 29),
            checked = audioFocus,
            enabled = true,
            onChange = PlayerPrefs::setAudioFocus,
        )
        SwitchItem(
            icon = Icons.Outlined.Headphones,
            title = AppStrings.get(R.string.str_pause_when_headset_unplugged),
            subtitle = AppStrings.get(R.string.str_prevent_audio_from_suddenly_playing_through),
            shape = itemShape(18, 29),
            checked = pauseOnNoisy,
            enabled = true,
            onChange = PlayerPrefs::setPauseOnNoisy,
        )
        SwitchItem(
            icon = Icons.Outlined.PlayCircle,
            title = AppStrings.get(R.string.str_background_playback),
            subtitle = AppStrings.get(R.string.str_keep_audio_playing_when_the_screen),
            shape = itemShape(19, 29),
            checked = backgroundPlay,
            enabled = true,
            onChange = PlayerPrefs::setBackgroundPlay,
        )
        PrefItem(
            icon = Icons.Outlined.VisibilityOff,
            title = AppStrings.get(R.string.str_hide_buttons),
            subtitle =
                if (hidden.isEmpty()) {
                    AppStrings.get(R.string.str_all_buttons_visible_in_fullscreen)
                } else {
                    AppStrings.get(R.string.str_hidden_in_fullscreen) +
                        PlayerButton.entries.filter { it in hidden }.joinToString { it.label }
                },
            shape = itemShape(20, 29),
            container = cs.surfaceContainerHighest,
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showDialog = true },
        )
        PrefItem(
            icon = Icons.Outlined.Timer,
            title = AppStrings.get(R.string.str_hide_controls_after),
            subtitle = AppStrings.get(R.string.fmt_seconds, controlsTimeout / 1000),
            shape = itemShape(21, 29),
            container = cs.surfaceContainerHighest,
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showTimeoutDialog = true },
        )
        PrefItem(
            icon = Icons.Outlined.FastForward,
            title = AppStrings.get(R.string.str_intro_skip_duration),
            subtitle = AppStrings.get(R.string.fmt_seconds, skipIntroMs / 1000),
            shape = itemShape(22, 29),
            container = cs.surfaceContainerHighest,
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showSkipIntroDialog = true },
        )
        SwitchItem(
            icon = Icons.Outlined.FastForward,
            title = AppStrings.get(R.string.str_enable_aniskip),
            subtitle = AppStrings.get(R.string.str_show_skip_opening_ending_and_recap),
            shape = itemShape(23, 29),
            checked = aniSkipEnabled,
            enabled = true,
            onChange = PlayerPrefs::setAniSkipEnabled,
        )
        SwitchItem(
            icon = Icons.Outlined.FastForward,
            title = AppStrings.get(R.string.str_auto_skip_opening),
            subtitle =
                if (aniSkipEnabled) {
                    AppStrings.get(R.string.str_automatically_skip_openings_when_aniskip_markers)
                } else {
                    AppStrings.get(R.string.str_enable_aniskip_first)
                },
            shape = itemShape(24, 29),
            checked = autoSkipOp,
            enabled = aniSkipEnabled,
            onChange = PlayerPrefs::setAutoSkipOp,
        )
        SwitchItem(
            icon = Icons.Outlined.FastForward,
            title = AppStrings.get(R.string.str_auto_skip_ending),
            subtitle =
                if (aniSkipEnabled) {
                    AppStrings.get(R.string.str_automatically_skip_endings_when_aniskip_markers)
                } else {
                    AppStrings.get(R.string.str_enable_aniskip_first)
                },
            shape = itemShape(25, 29),
            checked = autoSkipEd,
            enabled = aniSkipEnabled,
            onChange = PlayerPrefs::setAutoSkipEd,
        )
        SwitchItem(
            icon = Icons.Outlined.FastForward,
            title = AppStrings.get(R.string.str_auto_skip_recap),
            subtitle =
                if (aniSkipEnabled) {
                    AppStrings.get(R.string.str_automatically_skip_recaps_when_aniskip_markers)
                } else {
                    AppStrings.get(R.string.str_enable_aniskip_first)
                },
            shape = itemShape(26, 29),
            checked = autoSkipRecap,
            enabled = aniSkipEnabled,
            onChange = PlayerPrefs::setAutoSkipRecap,
        )
        SwitchItem(
            icon = Icons.Outlined.FastForward,
            title = AppStrings.get(R.string.str_auto_skip_filler),
            subtitle = AppStrings.get(R.string.str_automatically_skip_filler_episodes_when_playing_next),
            shape = itemShape(27, 29),
            checked = skipFiller,
            enabled = true,
            onChange = PlayerPrefs::setSkipFiller,
        )
        PrefItem(
            icon = Icons.Outlined.Memory,
            title = AppStrings.get(R.string.str_playback_buffer_size),
            subtitle = bufferSize.label,
            shape = itemShape(28, 29),
            container = cs.surfaceContainerHighest,
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showBufferDialog = true },
        )
    }

    if (showSkipIntroDialog) {
        data class SkipIntroOpt(
            val ms: Int,
            val label: String,
        )
        val options = listOf(
            SkipIntroOpt(60_000, AppStrings.get(R.string.str_60_seconds)),
            SkipIntroOpt(75_000, AppStrings.get(R.string.str_75_seconds)),
            SkipIntroOpt(85_000, AppStrings.get(R.string.str_85_seconds_default)),
            SkipIntroOpt(90_000, AppStrings.get(R.string.str_90_seconds)),
            SkipIntroOpt(105_000, AppStrings.get(R.string.str_105_seconds)),
            SkipIntroOpt(120_000, AppStrings.get(R.string.str_120_seconds)),
        )
        val selected = options.firstOrNull { it.ms == skipIntroMs } ?: options[2]
        OptionDialog(
            icon = Icons.Outlined.FastForward,
            title = AppStrings.get(R.string.str_intro_skip_duration),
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
        val options = listOf(
            TimeoutOpt(2000, AppStrings.get(R.string.str_2_seconds)),
            TimeoutOpt(3000, AppStrings.get(R.string.str_3_seconds)),
            TimeoutOpt(4000, AppStrings.get(R.string.str_4_seconds)),
            TimeoutOpt(5000, AppStrings.get(R.string.str_5_seconds)),
            TimeoutOpt(8000, AppStrings.get(R.string.str_8_seconds)),
            TimeoutOpt(10000, AppStrings.get(R.string.str_10_seconds)),
        )
        val selected = options.firstOrNull { it.ms == controlsTimeout } ?: options[2]
        OptionDialog(
            icon = Icons.Outlined.Timer,
            title = AppStrings.get(R.string.str_hide_controls_after),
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
        val options =
            listOf(ExtOpt("", AppStrings.get(R.string.str_let_the_system_choose))) +
                installed.map { ExtOpt(it.packageName, it.label) }
        val selected = options.firstOrNull { it.pkg == externalPkg } ?: options.first()
        OptionDialog(
            icon = Icons.Outlined.Apps,
            title = AppStrings.get(R.string.str_favorite_external_player),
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
            title = AppStrings.get(R.string.str_when_an_episode_counts_as_watched),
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
            title = AppStrings.get(R.string.str_screen_orientation),
            options = PlayerOrientation.entries,
            selected = orientation,
            label = { it.label },
            onSelect = { choice -> PlayerPrefs.setDefaultOrientation(choice) },
            onDismiss = { showOrientDialog = false },
        )
    }

    if (showBufferDialog) {
        OptionDialog(
            icon = Icons.Outlined.Memory,
            title = AppStrings.get(R.string.str_playback_buffer_size),
            options = PlaybackBufferSize.entries,
            selected = bufferSize,
            label = { it.label },
            onSelect = PlayerPrefs::setPlaybackBufferSize,
            onDismiss = { showBufferDialog = false },
        )
    }

    if (showVideoEffectDialog) {
        OptionDialog(
            icon = Icons.Outlined.AutoFixHigh,
            title = AppStrings.get(R.string.str_video_effects),
            options = VideoEffectPreset.entries,
            selected = videoEffect,
            label = { it.label },
            onSelect = { choice -> PlayerPrefs.setVideoEffect(choice.id) },
            onDismiss = { showVideoEffectDialog = false },
        )
    }

    if (showDialog) {
        var draft by remember { mutableStateOf(hidden) }
        AppDialog(
            icon = Icons.Outlined.VisibilityOff,
            title = AppStrings.get(R.string.str_hide_buttons),
            onDismiss = { showDialog = false },
            confirmButton = {
                DialogConfirmButton("OK") {
                    PlayerPrefs.setHiddenButtons(draft)
                    showDialog = false
                }
            },
            dismissButton = {
                DialogCancelButton(label = AppStrings.get(R.string.action_cancel), onClick = {
                    showDialog =
                        false
                })
            },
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
