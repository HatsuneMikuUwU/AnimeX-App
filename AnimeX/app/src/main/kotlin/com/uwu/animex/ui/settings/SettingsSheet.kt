@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.uwu.animex.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.uwu.animex.BuildConfig
import com.uwu.animex.R
import com.uwu.animex.core.cache.AppCache
import com.uwu.animex.core.crash.CrashLogManager
import com.uwu.animex.core.network.DohProvider
import com.uwu.animex.core.network.DohSettings
import com.uwu.animex.core.notification.AdminFcmSender
import com.uwu.animex.core.notification.AppNotifier
import com.uwu.animex.core.notification.BackgroundNotifications
import com.uwu.animex.core.notification.NotificationPrefs
import com.uwu.animex.core.notification.NotificationSettings
import com.uwu.animex.data.anilist.AniList
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.api.ApiDomainChannel
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.AppLanguage
import com.uwu.animex.data.local.AppLanguagePrefs
import com.uwu.animex.data.local.DataBackup
import com.uwu.animex.data.mal.Mal
import com.uwu.animex.data.tracker.SyncSource
import com.uwu.animex.data.tracker.SyncSourcePref
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogConfirmButton
import com.uwu.animex.ui.common.DialogDestructiveButton
import com.uwu.animex.ui.common.clearLoadCache
import com.uwu.animex.ui.common.stableStatusBarTopPadding
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Bell
import io.github.wolfeleo2.solaricons.lineduotone.BellRing
import io.github.wolfeleo2.solaricons.lineduotone.Broom
import io.github.wolfeleo2.solaricons.lineduotone.Bug
import io.github.wolfeleo2.solaricons.lineduotone.Cloud
import io.github.wolfeleo2.solaricons.lineduotone.CloudUpload
import io.github.wolfeleo2.solaricons.lineduotone.Database
import io.github.wolfeleo2.solaricons.lineduotone.Dialog2
import io.github.wolfeleo2.solaricons.lineduotone.Download
import io.github.wolfeleo2.solaricons.lineduotone.Flask
import io.github.wolfeleo2.solaricons.lineduotone.Forward
import io.github.wolfeleo2.solaricons.lineduotone.Global
import io.github.wolfeleo2.solaricons.lineduotone.Heart
import io.github.wolfeleo2.solaricons.lineduotone.History2
import io.github.wolfeleo2.solaricons.lineduotone.InfoCircle
import io.github.wolfeleo2.solaricons.lineduotone.Megaphone
import io.github.wolfeleo2.solaricons.lineduotone.Programming
import io.github.wolfeleo2.solaricons.lineduotone.RefreshCircle
import io.github.wolfeleo2.solaricons.lineduotone.RefreshSquare
import io.github.wolfeleo2.solaricons.lineduotone.Settings
import io.github.wolfeleo2.solaricons.lineduotone.SettingsMinimalistic
import io.github.wolfeleo2.solaricons.lineduotone.Smartphone2
import io.github.wolfeleo2.solaricons.lineduotone.Translate
import io.github.wolfeleo2.solaricons.lineduotone.UserCircle
import io.github.wolfeleo2.solaricons.lineduotone.UserId
import kotlinx.coroutines.launch

private const val TELEGRAM_URL = "https://t.me/uwuowoumuchannel"
private const val SUPPORT_DEV_URL = "https://t.me/HatsuneMikuUwU"

@Composable
fun SettingsSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    onOpenMal: () -> Unit,
    onOpenAniList: () -> Unit,
    onOpenAnimein: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenCrashLogs: () -> Unit,
    onOpenAdminNotify: () -> Unit,
    onOpenDownloads: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    BackHandler(enabled = visible, onBack = onDismiss)

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = visible, enter = AppMotion.fadeEnter(), exit = AppMotion.fadeExit()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
            )
        }
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.CenterEnd),
            enter = AppMotion.slideInEnd(),
            exit = AppMotion.slideOutEnd(),
        ) {
            Surface(
                modifier =
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.85f)
                        .widthIn(max = 480.dp),
                shape = RoundedCornerShape(topStart = GroupCorner, bottomStart = GroupCorner),
                color = cs.background,
            ) {
                Column(Modifier.fillMaxSize()) {
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(
                                start = 10.dp,
                                end = 10.dp,
                                bottom = 10.dp,
                                top = stableStatusBarTopPadding() + 4.dp,
                            ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AccountsGroup(
                            onOpenMal = onOpenMal,
                            onOpenAniList = onOpenAniList,
                            onOpenAnimein = onOpenAnimein,
                        )
                        SyncSourceGroup()
                        DiscordRpcGroup()
                        NightModeGroup()
                        ThemeColorGroup()
                        VisualEffectsGroup()
                        BackgroundGroup()
                        DisplayGroup()
                        HomeGroup()
                        PlayerGroup()
                        NotificationsGroup()
                        LanguageGroup()
                        NetworkGroup()
                        StorageGroup(onOpenDownloads = onOpenDownloads)
                        AboutGroup(onOpenAbout = onOpenAbout)
                        DeveloperGroup(
                            onOpenCrashLogs = onOpenCrashLogs,
                            onOpenAdminNotify = onOpenAdminNotify,
                        )
                        Spacer(Modifier.height(8.dp))
                        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguageGroup() {
    val ctx = LocalContext.current
    val selected by AppLanguagePrefs.language.collectAsStateWithLifecycle()
    SettingGroup(
        icon = SolarIcons.LineDuotone.Translate.imageVector,
        title = stringResource(R.string.settings_language),
        initiallyExpanded = false,
    ) {
        val options =
            listOf(
                Triple(
                    stringResource(R.string.language_system),
                    SolarIcons.LineDuotone.SettingsMinimalistic.imageVector,
                    AppLanguage.SYSTEM,
                ),
                Triple(
                    stringResource(R.string.language_english),
                    SolarIcons.LineDuotone.Global.imageVector,
                    AppLanguage.ENGLISH,
                ),
                Triple(
                    stringResource(R.string.language_indonesian),
                    SolarIcons.LineDuotone.Global.imageVector,
                    AppLanguage.INDONESIAN,
                ),
            )
        options.forEachIndexed { index, (label, icon, lang) ->
            NightModeItem(
                title = label,
                icon = icon,
                selected = selected == lang,
                shape = itemShape(index, options.size),
                onClick = { AppLanguagePrefs.set(ctx, lang) },
            )
        }
    }
}

@Composable
private fun NotificationsGroup() {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val s by NotificationPrefs.state.collectAsStateWithLifecycle()
    val session by UserSession.user.collectAsStateWithLifecycle()
    val loggedIn = session?.isAuthenticated == true
    val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
    val itemCount = 6
    val systemAllowed = AppNotifier.canPost(ctx)
    val fcmActive = remember { BackgroundNotifications.isFcmActive(ctx) }

    fun change(transform: NotificationSettings.() -> NotificationSettings) {
        NotificationPrefs.update(transform)
        BackgroundNotifications.sync(ctx)
    }

    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                change { copy(enabled = true) }
            } else {
                Toast.makeText(ctx, ctx.getString(R.string.settings_notif_permission_denied), Toast.LENGTH_LONG).show()
                AppNotifier.openSystemSettings(ctx)
            }
        }

    fun setMaster(on: Boolean) {
        val needsPermission =
            on &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            change { copy(enabled = on) }
        }
    }

    SettingGroup(
        icon = SolarIcons.LineDuotone.Bell.imageVector,
        title = stringResource(R.string.nav_notifications),
        initiallyExpanded = false,
    ) {
        SwitchItem(
            icon = SolarIcons.LineDuotone.BellRing.imageVector,
            title = stringResource(R.string.settings_notif_background),
            subtitle =
                when {
                    !systemAllowed -> stringResource(R.string.settings_notif_system_disabled)
                    fcmActive -> stringResource(R.string.settings_notif_fcm_subtitle)
                    else -> stringResource(R.string.settings_notif_no_fcm_subtitle)
                },
            shape = itemShape(0, itemCount),
            checked = s.enabled,
            enabled = true,
            onChange = ::setMaster,
        )
        SwitchItem(
            icon = SolarIcons.LineDuotone.RefreshSquare.imageVector,
            title = stringResource(R.string.update_channel_name),
            subtitle =
                if (s.enabled) {
                    stringResource(R.string.update_channel_description)
                } else {
                    stringResource(R.string.str_enable_bg_notif_first)
                },
            shape = itemShape(1, itemCount),
            checked = s.appUpdates,
            enabled = s.enabled,
            onChange = { change { copy(appUpdates = it) } },
        )
        SwitchItem(
            icon = SolarIcons.LineDuotone.Flask.imageVector,
            title = stringResource(R.string.settings_notif_prereleases),
            subtitle =
                when {
                    !s.enabled -> stringResource(R.string.str_enable_bg_notif_first)
                    !s.appUpdates -> stringResource(R.string.str_enable_app_updates_first)
                    else -> stringResource(R.string.settings_notif_prereleases_subtitle)
                },
            shape = itemShape(2, itemCount),
            checked = s.prereleases,
            enabled = s.enabled && s.appUpdates,
            onChange = { change { copy(prereleases = it) } },
        )
        SwitchItem(
            icon = SolarIcons.LineDuotone.Bell.imageVector,
            title = stringResource(R.string.episode_channel_name),
            subtitle =
                if (s.enabled) {
                    stringResource(R.string.settings_notif_new_episodes_subtitle)
                } else {
                    stringResource(R.string.str_enable_bg_notif_first)
                },
            shape = itemShape(3, itemCount),
            checked = s.episodes,
            enabled = s.enabled,
            onChange = { change { copy(episodes = it) } },
        )
        SwitchItem(
            icon = SolarIcons.LineDuotone.BellRing.imageVector,
            title = stringResource(R.string.discussion_channel_name),
            subtitle =
                when {
                    !animeinAccountEnabled -> stringResource(R.string.str_animein_account_disabled_reason)
                    !loggedIn -> stringResource(R.string.str_login_for_discussion_notif)
                    !s.enabled -> stringResource(R.string.str_enable_bg_notif_first)
                    else -> stringResource(R.string.settings_notif_discussions_subtitle)
                },
            shape = itemShape(4, itemCount),
            checked = s.discussions && animeinAccountEnabled && loggedIn,
            enabled = s.enabled && loggedIn && animeinAccountEnabled,
            onChange = { change { copy(discussions = it) } },
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.Settings.imageVector,
            title = stringResource(R.string.settings_notif_system_settings),
            subtitle = stringResource(R.string.settings_notif_system_settings_subtitle),
            shape = itemShape(itemCount - 1, itemCount),
            container = cs.secondaryContainer,
            content = cs.onSecondaryContainer,
            onClick = { AppNotifier.openSystemSettings(ctx) },
        )
    }
}

@Composable
private fun NetworkGroup() {
    val cs = MaterialTheme.colorScheme
    val selected by DohSettings.selected.collectAsStateWithLifecycle()
    val domainChannel by Api.domainChannel.collectAsStateWithLifecycle()
    var showDomainDialog by rememberSaveable { mutableStateOf(false) }
    var showDnsDialog by rememberSaveable { mutableStateOf(false) }

    val standardLabel = stringResource(R.string.str_standard)
    val standardDesc = stringResource(R.string.str_api_domain_standard_desc)
    val alphaLabel = stringResource(R.string.str_api_domain_alpha)
    val alphaDesc = stringResource(R.string.str_api_domain_alpha_desc)

    fun domainTitle(channel: ApiDomainChannel): String =
        when (channel) {
            ApiDomainChannel.STANDARD -> standardLabel
            ApiDomainChannel.ALPHA -> alphaLabel
        }

    fun domainDetail(channel: ApiDomainChannel): String =
        Api.domainHostFor(channel)
            ?: when (channel) {
                ApiDomainChannel.STANDARD -> standardDesc
                ApiDomainChannel.ALPHA -> alphaDesc
            }

    SettingGroup(
        icon = SolarIcons.LineDuotone.Cloud.imageVector,
        title = stringResource(R.string.settings_network),
        initiallyExpanded = false,
    ) {
        PrefItem(
            icon = SolarIcons.LineDuotone.Global.imageVector,
            title = stringResource(R.string.str_api_domain),
            subtitle = "${domainTitle(domainChannel)} · ${domainDetail(domainChannel)}",
            shape = itemShape(0, 2),
            container = cs.surfaceContainerHighest,
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showDomainDialog = true },
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.Cloud.imageVector,
            title = stringResource(R.string.str_dns_over_https),
            subtitle = "${selected.label} · ${selected.description}",
            shape = itemShape(1, 2),
            container = cs.surfaceContainerHighest,
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = { showDnsDialog = true },
        )
    }

    if (showDomainDialog) {
        OptionDialog(
            icon = SolarIcons.LineDuotone.Global.imageVector,
            title = stringResource(R.string.str_api_domain),
            options = ApiDomainChannel.entries,
            selected = domainChannel,
            label = { "${domainTitle(it)} — ${domainDetail(it)}" },
            onSelect = Api::setDomainChannel,
            onDismiss = { showDomainDialog = false },
        )
    }

    if (showDnsDialog) {
        OptionDialog(
            icon = SolarIcons.LineDuotone.Cloud.imageVector,
            title = stringResource(R.string.str_dns_over_https),
            options = DohProvider.entries,
            selected = selected,
            label = { "${it.label} — ${it.description}" },
            onSelect = DohSettings::setProvider,
            onDismiss = { showDnsDialog = false },
        )
    }
}

@Composable
private fun AboutGroup(onOpenAbout: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val uri = LocalUriHandler.current

    SettingGroup(
        icon = SolarIcons.LineDuotone.Dialog2.imageVector,
        title = stringResource(R.string.settings_about),
        initiallyExpanded = false,
    ) {
        PrefItem(
            icon = SolarIcons.LineDuotone.InfoCircle.imageVector,
            title = stringResource(R.string.settings_about_animex),
            subtitle = stringResource(R.string.settings_about_animex_subtitle, BuildConfig.VERSION_NAME),
            shape = itemShape(0, 3),
            container = cs.primaryContainer,
            content = cs.onPrimaryContainer,
            onClick = onOpenAbout,
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.Forward.imageVector,
            title = "MikuDayo",
            subtitle = stringResource(R.string.settings_telegram_subtitle),
            shape = itemShape(1, 3),
            container = cs.secondaryContainer,
            content = cs.onSecondaryContainer,
            onClick = { uri.openUri(TELEGRAM_URL) },
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.Heart.imageVector,
            title = stringResource(R.string.settings_support_dev),
            subtitle = stringResource(R.string.settings_support_dev_subtitle),
            shape = itemShape(2, 3),
            container = cs.tertiaryContainer,
            content = cs.onTertiaryContainer,
            onClick = { uri.openUri(SUPPORT_DEV_URL) },
        )
    }
}

@Composable
private fun DeveloperGroup(
    onOpenCrashLogs: () -> Unit,
    onOpenAdminNotify: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val crashCount = remember(ctx) { CrashLogManager.listLogs(ctx).size }
    val adminReady = remember(ctx) { AdminFcmSender.isConfigured(ctx) }

    SettingGroup(
        icon = SolarIcons.LineDuotone.Programming.imageVector,
        title = stringResource(R.string.settings_developer),
        initiallyExpanded = false,
    ) {
        PrefItem(
            icon = SolarIcons.LineDuotone.Bug.imageVector,
            title = stringResource(R.string.settings_crash_logs),
            subtitle =
                if (crashCount > 0) {
                    stringResource(R.string.settings_crash_logs_count, crashCount)
                } else {
                    stringResource(R.string.settings_crash_logs_empty)
                },
            shape = itemShape(0, 2),
            container = itemContainer(),
            content = cs.onSurface,
            badge = cs.error,
            badgeTint = cs.onError,
            onClick = onOpenCrashLogs,
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.Megaphone.imageVector,
            title = stringResource(R.string.admin_notify_title),
            subtitle =
                stringResource(
                    if (adminReady) {
                        R.string.settings_admin_notify_ready_subtitle
                    } else {
                        R.string.settings_admin_notify_subtitle
                    },
                ),
            shape = itemShape(1, 2),
            container = itemContainer(),
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = onOpenAdminNotify,
        )
    }
}

@Composable
private fun AccountsGroup(
    onOpenMal: () -> Unit,
    onOpenAniList: () -> Unit,
    onOpenAnimein: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val loggedIn by Mal.loggedIn.collectAsStateWithLifecycle()
    val user by Mal.user.collectAsStateWithLifecycle()
    val aniListLoggedIn by AniList.loggedIn.collectAsStateWithLifecycle()
    val aniListUser by AniList.user.collectAsStateWithLifecycle()
    val animeinLoggedIn by UserSession.loggedIn.collectAsStateWithLifecycle()
    val animeinUser by UserSession.user.collectAsStateWithLifecycle()
    val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
    val accountCount = if (animeinAccountEnabled) 3 else 2
    val pic = user?.picture

    SettingGroup(icon = SolarIcons.LineDuotone.UserId.imageVector, title = stringResource(R.string.settings_accounts)) {
        PrefItem(
            icon = SolarIcons.LineDuotone.UserCircle.imageVector,
            title = if (loggedIn) {
                user?.name ?: stringResource(
                    R.string.settings_loading_wait,
                )
            } else {
                stringResource(R.string.settings_mal_login)
            },
            subtitle =
                stringResource(
                    if (loggedIn) R.string.settings_mal_profile_subtitle else R.string.settings_mal_connect_subtitle,
                ),
            shape = itemShape(0, accountCount),
            container = cs.secondaryContainer,
            content = cs.onSecondaryContainer,
            onClick = onOpenMal,
            end = {
                Box(
                    Modifier
                        .padding(end = 4.dp)
                        .size(72.dp)
                        .clip(MaterialShapes.Cookie9Sided.toShape())
                        .background(cs.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    if (loggedIn && !pic.isNullOrBlank()) {
                        AsyncImage(
                            model = pic,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            SolarIcons.LineDuotone.UserCircle.imageVector,
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                            tint = cs.onPrimary,
                        )
                    }
                }
            },
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.UserCircle.imageVector,
            title = if (aniListLoggedIn) {
                aniListUser?.name ?: stringResource(
                    R.string.settings_loading_wait,
                )
            } else {
                stringResource(R.string.settings_anilist_login)
            },
            subtitle =
                stringResource(
                    if (aniListLoggedIn) {
                        R.string.settings_anilist_profile_subtitle
                    } else {
                        R.string.settings_anilist_connect_subtitle
                    },
                ),
            shape = itemShape(1, accountCount),
            container = cs.primaryContainer,
            content = cs.onPrimaryContainer,
            onClick = onOpenAniList,
            end = {
                Box(
                    Modifier
                        .padding(end = 4.dp)
                        .size(72.dp)
                        .clip(MaterialShapes.Cookie9Sided.toShape())
                        .background(cs.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    if (aniListLoggedIn && !aniListUser?.avatar.isNullOrBlank()) {
                        AsyncImage(
                            model = aniListUser?.avatar,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            SolarIcons.LineDuotone.UserCircle.imageVector,
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                            tint = cs.onPrimary,
                        )
                    }
                }
            },
        )
        if (animeinAccountEnabled) {
            PrefItem(
                icon = SolarIcons.LineDuotone.UserCircle.imageVector,
                title = if (animeinLoggedIn) {
                    animeinUser?.username ?: stringResource(
                        R.string.settings_loading_wait,
                    )
                } else {
                    stringResource(R.string.settings_animein_login)
                },
                subtitle =
                    stringResource(
                        if (animeinLoggedIn) {
                            R.string.settings_animein_profile_subtitle
                        } else {
                            R.string.settings_animein_connect_subtitle
                        },
                    ),
                shape = itemShape(2, accountCount),
                container = cs.tertiaryContainer,
                content = cs.onTertiaryContainer,
                onClick = onOpenAnimein,
                end = {
                    Box(
                        Modifier
                            .padding(end = 4.dp)
                            .size(72.dp)
                            .clip(MaterialShapes.Cookie9Sided.toShape())
                            .background(cs.tertiary),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (animeinLoggedIn && !animeinUser?.image.isNullOrBlank()) {
                            AsyncImage(
                                model = animeinUser?.image,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                SolarIcons.LineDuotone.UserCircle.imageVector,
                                contentDescription = null,
                                modifier = Modifier.size(32.dp),
                                tint = cs.onTertiary,
                            )
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun SyncSourceGroup() {
    val pref by SyncSourcePref.source.collectAsStateWithLifecycle()
    val malLoggedIn by Mal.loggedIn.collectAsStateWithLifecycle()
    val aniListLoggedIn by AniList.loggedIn.collectAsStateWithLifecycle()

    if (!malLoggedIn && !aniListLoggedIn) return
    val current = SyncSourcePref.effective(pref, malLoggedIn, aniListLoggedIn)
    SettingGroup(
        icon = SolarIcons.LineDuotone.RefreshCircle.imageVector,
        title = stringResource(R.string.settings_sync_source),
        initiallyExpanded = false,
    ) {
        val localLabel = stringResource(R.string.settings_sync_local)
        val options =
            buildList {
                add(Triple(localLabel, SolarIcons.LineDuotone.Smartphone2.imageVector, SyncSource.LOCAL))
                if (malLoggedIn) add(Triple("MyAnimeList", SolarIcons.LineDuotone.Cloud.imageVector, SyncSource.MAL))
                if (aniListLoggedIn) {
                    add(
                        Triple("AniList", SolarIcons.LineDuotone.Cloud.imageVector, SyncSource.ANILIST),
                    )
                }
            }
        options.forEachIndexed { index, (label, icon, source) ->
            NightModeItem(
                title = label,
                icon = icon,
                selected = current == source,
                shape = itemShape(index, options.size),
                onClick = { SyncSourcePref.set(source) },
            )
        }
    }
}

@Composable
private fun StorageGroup(onOpenDownloads: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var breakdown by remember { mutableStateOf<AppCache.StorageBreakdown?>(null) }
    val sizeBytes = breakdown?.totalBytes
    var clearing by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }

    var working by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(Unit) { breakdown = AppCache.breakdown(ctx) }

    val backupLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json"),
        ) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            working = true
            scope.launch {
                val result = runCatching { DataBackup.export(ctx, uri) }
                working = false
                val msg =
                    result.fold(
                        onSuccess = { ctx.getString(R.string.settings_backup_done, it.total) },
                        onFailure = {
                            ctx.getString(
                                R.string.settings_backup_failed,
                                it.message ?: ctx.getString(R.string.settings_unknown_error),
                            )
                        },
                    )
                Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
            }
        }
    val restoreLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument(),
        ) { uri -> if (uri != null) pendingRestore = uri }

    SettingGroup(
        icon = SolarIcons.LineDuotone.Database.imageVector,
        title = stringResource(R.string.settings_storage),
        initiallyExpanded = false,
    ) {
        val cs = MaterialTheme.colorScheme
        val currentBreakdown = breakdown
        StorageHistogram(
            segments =
                listOf(
                    StorageSegment(
                        key = "images",
                        label = stringResource(R.string.settings_storage_images),
                        bytes = currentBreakdown?.imageBytes ?: 0L,
                        color = cs.primary,
                    ),
                    StorageSegment(
                        key = "api",
                        label = stringResource(R.string.settings_storage_api),
                        bytes = currentBreakdown?.apiAndOtherBytes ?: 0L,
                        color = cs.tertiary,
                    ),
                    StorageSegment(
                        key = "clips",
                        label = stringResource(R.string.settings_storage_clips),
                        bytes = currentBreakdown?.clipBytes ?: 0L,
                        color = cs.secondary,
                    ),
                    StorageSegment(
                        key = "updates",
                        label = stringResource(R.string.settings_storage_updates),
                        bytes = currentBreakdown?.updateBytes ?: 0L,
                        color = cs.error,
                    ),
                ),
            shape = itemShape(0, 5),
            container = itemContainer(),
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.Download.imageVector,
            title = stringResource(R.string.download_channel_name),
            subtitle = stringResource(R.string.settings_downloads_subtitle),
            shape = itemShape(1, 5),
            container = itemContainer(),
            content = MaterialTheme.colorScheme.onSurface,
            badge = MaterialTheme.colorScheme.primary,
            badgeTint = MaterialTheme.colorScheme.onPrimary,
            onClick = onOpenDownloads,
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.CloudUpload.imageVector,
            title = stringResource(R.string.settings_backup),
            subtitle =
                stringResource(
                    if (working) R.string.settings_backup_processing else R.string.settings_backup_subtitle,
                ),
            shape = itemShape(2, 5),
            container = itemContainer(),
            content = MaterialTheme.colorScheme.onSurface,
            badge = MaterialTheme.colorScheme.primary,
            badgeTint = MaterialTheme.colorScheme.onPrimary,
            enabled = !working,
            onClick = { backupLauncher.launch(DataBackup.suggestedFileName()) },
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.History2.imageVector,
            title = stringResource(R.string.settings_restore),
            subtitle = stringResource(R.string.settings_restore_subtitle),
            shape = itemShape(3, 5),
            container = itemContainer(),
            content = MaterialTheme.colorScheme.onSurface,
            badge = MaterialTheme.colorScheme.primary,
            badgeTint = MaterialTheme.colorScheme.onPrimary,
            enabled = !working,
            onClick = { restoreLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
        )
        PrefItem(
            icon = SolarIcons.LineDuotone.Broom.imageVector,
            title = stringResource(R.string.settings_clear_cache),
            subtitle =
                when {
                    clearing -> stringResource(R.string.settings_clear_cache_clearing)
                    sizeBytes != null ->
                        stringResource(
                            R.string.settings_clear_cache_size_subtitle,
                            Formatter.formatShortFileSize(ctx, sizeBytes ?: 0L),
                        )
                    else -> stringResource(R.string.settings_clear_cache_subtitle)
                },
            shape = itemShape(4, 5),
            container = itemContainer(),
            content = MaterialTheme.colorScheme.onSurface,
            badge = MaterialTheme.colorScheme.primary,
            badgeTint = MaterialTheme.colorScheme.onPrimary,
            enabled = !clearing,
            onClick = { confirm = true },
        )
    }

    pendingRestore?.let { uri ->
        AppDialog(
            icon = SolarIcons.LineDuotone.History2.imageVector,
            onDismiss = { pendingRestore = null },
            title = stringResource(R.string.settings_restore_dialog_title),
            text = { Text(stringResource(R.string.settings_restore_dialog_body)) },
            confirmButton = {
                DialogConfirmButton(stringResource(R.string.action_restore)) {
                    pendingRestore = null
                    working = true
                    scope.launch {
                        val result = runCatching { DataBackup.restore(ctx, uri) }
                        working = false
                        val msg =
                            result.fold(
                                onSuccess = { ctx.getString(R.string.settings_restore_done, it.total) },
                                onFailure = {
                                    ctx.getString(
                                        R.string.settings_restore_failed,
                                        it.message ?: ctx.getString(R.string.settings_unknown_error),
                                    )
                                },
                            )
                        Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                        result.getOrNull()?.restoredLanguage?.let { lang ->
                            AppLanguagePrefs.set(ctx, lang)
                        }
                    }
                }
            },
            dismissButton = { DialogCancelButton { pendingRestore = null } },
        )
    }

    if (confirm) {
        AppDialog(
            icon = SolarIcons.LineDuotone.Broom.imageVector,
            onDismiss = { confirm = false },
            title = stringResource(R.string.settings_clear_cache_dialog_title),
            text = { Text(stringResource(R.string.settings_clear_cache_dialog_body)) },
            confirmButton = {
                DialogDestructiveButton(stringResource(R.string.action_delete)) {
                    confirm = false
                    clearing = true
                    scope.launch {
                        val freed = runCatching { AppCache.clearAll(ctx) }.getOrNull()
                        clearLoadCache()
                        breakdown = AppCache.breakdown(ctx)
                        clearing = false
                        Toast
                            .makeText(
                                ctx,
                                if (freed != null) {
                                    ctx.getString(
                                        R.string.settings_clear_cache_done,
                                        Formatter.formatShortFileSize(ctx, freed),
                                    )
                                } else {
                                    ctx.getString(R.string.settings_clear_cache_failed)
                                },
                                Toast.LENGTH_SHORT,
                            ).show()
                    }
                }
            },
            dismissButton = { DialogCancelButton { confirm = false } },
        )
    }
}
