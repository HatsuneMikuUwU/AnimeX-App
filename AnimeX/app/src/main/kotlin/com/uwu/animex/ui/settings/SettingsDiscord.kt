@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.settings

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.data.discord.DiscordRpcManager
import com.uwu.animex.data.discord.DiscordRpcPrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogConfirmButton
import com.uwu.animex.ui.common.DialogDestructiveButton
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.ClockCircle
import io.github.wolfeleo2.solaricons.lineduotone.Dialog2
import io.github.wolfeleo2.solaricons.lineduotone.GalleryMinimalistic
import io.github.wolfeleo2.solaricons.lineduotone.Subtitles
import io.github.wolfeleo2.solaricons.lineduotone.UserCircle

@Composable
internal fun DiscordRpcGroup() {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val cfg by DiscordRpcPrefs.settings.collectAsStateWithLifecycle()
    val isLoggingIn by DiscordRpcManager.isLoggingIn.collectAsStateWithLifecycle()
    var showLoginDialog by rememberSaveable { mutableStateOf(false) }
    var showLogoutDialog by rememberSaveable { mutableStateOf(false) }
    val itemCount = 5

    SettingGroup(
        icon = SolarIcons.LineDuotone.Dialog2.imageVector,
        title = stringResource(R.string.str_discord_rpc),
        initiallyExpanded = false,
    ) {
        SwitchItem(
            icon = SolarIcons.LineDuotone.Dialog2.imageVector,
            title = AppStrings.get(R.string.str_discord_rpc_enable),
            subtitle =
                if (!cfg.isLoggedIn) {
                    AppStrings.get(R.string.str_discord_rpc_login_required)
                } else {
                    AppStrings.get(R.string.str_discord_rpc_enable_desc)
                },
            shape = itemShape(0, itemCount),
            checked = cfg.enabled,
            enabled = true,
            onChange = { on ->
                if (on && !cfg.isLoggedIn) {
                    showLoginDialog = true
                } else {
                    DiscordRpcPrefs.setEnabled(on)
                }
            },
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.UserCircle.imageVector,
            title = AppStrings.get(R.string.str_discord_rpc_account),
            subtitle =
                when {
                    isLoggingIn -> AppStrings.get(R.string.str_discord_rpc_connecting)
                    cfg.isLoggedIn -> cfg.username.ifBlank { AppStrings.get(R.string.str_discord_rpc_connected) }
                    else -> AppStrings.get(R.string.str_discord_rpc_not_connected)
                },
            shape = itemShape(1, itemCount),
            container = if (cfg.isLoggedIn) cs.primaryContainer else itemContainer(),
            content = if (cfg.isLoggedIn) cs.onPrimaryContainer else cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = {
                if (!isLoggingIn) {
                    if (cfg.isLoggedIn) {
                        showLogoutDialog = true
                    } else {
                        showLoginDialog = true
                    }
                }
            },
        )
        SwitchItem(
            icon = SolarIcons.LineDuotone.ClockCircle.imageVector,
            title = AppStrings.get(R.string.str_discord_rpc_timestamps),
            subtitle = AppStrings.get(R.string.str_discord_rpc_timestamps_desc),
            shape = itemShape(2, itemCount),
            checked = cfg.showTimestamps,
            enabled = cfg.enabled,
            onChange = DiscordRpcPrefs::setShowTimestamps,
        )
        SwitchItem(
            icon = SolarIcons.LineDuotone.GalleryMinimalistic.imageVector,
            title = AppStrings.get(R.string.str_discord_rpc_artwork),
            subtitle = AppStrings.get(R.string.str_discord_rpc_artwork_desc),
            shape = itemShape(3, itemCount),
            checked = cfg.showArtwork,
            enabled = cfg.enabled,
            onChange = DiscordRpcPrefs::setShowArtwork,
        )
        SwitchItem(
            icon = SolarIcons.LineDuotone.Subtitles.imageVector,
            title = AppStrings.get(R.string.str_discord_rpc_episode_title),
            subtitle = AppStrings.get(R.string.str_discord_rpc_episode_title_desc),
            shape = itemShape(4, itemCount),
            checked = cfg.showEpisodeTitle,
            enabled = cfg.enabled,
            onChange = DiscordRpcPrefs::setShowEpisodeTitle,
        )
    }

    if (showLoginDialog) {
        AppDialog(
            icon = SolarIcons.LineDuotone.Dialog2.imageVector,
            title = AppStrings.get(R.string.str_discord_rpc_login_title),
            onDismiss = { showLoginDialog = false },
            confirmButton = {
                DialogConfirmButton(label = AppStrings.get(R.string.str_discord_rpc_login_oauth)) {
                    showLoginDialog = false
                    DiscordRpcManager.startOAuthLogin(ctx)
                }
            },
            dismissButton = {
                DialogCancelButton(
                    label = AppStrings.get(R.string.str_cancel),
                    onClick = { showLoginDialog = false },
                )
            },
            text = {
                Text(
                    text = AppStrings.get(R.string.str_discord_rpc_login_desc),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
        )
    }

    if (showLogoutDialog) {
        AppDialog(
            icon = SolarIcons.LineDuotone.UserCircle.imageVector,
            title = AppStrings.get(R.string.str_discord_rpc_logout_title),
            onDismiss = { showLogoutDialog = false },
            confirmButton = {
                DialogDestructiveButton(label = AppStrings.get(R.string.str_discord_rpc_logout)) {
                    DiscordRpcPrefs.clearCredentials()
                    showLogoutDialog = false
                }
            },
            dismissButton = {
                DialogCancelButton(
                    label = AppStrings.get(R.string.str_cancel),
                    onClick = { showLogoutDialog = false },
                )
            },
            text = {
                Text(
                    text =
                        AppStrings.get(
                            R.string.fmt_discord_rpc_logout_desc,
                            cfg.username.ifBlank { "Discord" },
                        ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
        )
    }
}
