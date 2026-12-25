package com.uwu.animex.ui.navigation

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.core.network.ConnectivityMonitor
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.local.PlayerPrefs
import com.uwu.animex.ui.background.AnimatedBackground
import com.uwu.animex.ui.background.LocalAnimatedBackgroundActive
import com.uwu.animex.ui.background.rememberActiveBackground
import com.uwu.animex.ui.common.LocalMiniPlayerInset
import com.uwu.animex.ui.common.LocalOpenStatusSheet
import com.uwu.animex.ui.common.OfflineBanner
import com.uwu.animex.ui.player.PipHelper
import com.uwu.animex.ui.player.PlayerHost
import com.uwu.animex.ui.settings.SettingsSheet
import com.uwu.animex.ui.theme.LocalWindowLayoutInfo
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.theme.rememberWindowLayoutInfo
import com.uwu.animex.ui.tracker.TrackerEditSheet
import com.uwu.animex.ui.tv.NobarHost
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

@Composable
fun App(state: AppState = rememberAppState()) {
    AppEffects(state)

    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    val miniFloating by PlayerPrefs.miniPlayerFloating.collectAsStateWithLifecycle()
    val playerInPip by PipHelper.inPip.collectAsStateWithLifecycle()
    val online by ConnectivityMonitor.online.collectAsStateWithLifecycle()
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val windowLayoutInfo = rememberWindowLayoutInfo()
    val mainUsesNavRail = windowLayoutInfo.useNavigationRail && state.top is Route.Main
    val screenUsesNavRail =
        windowLayoutInfo.useNavigationRail &&
            (
                state.top is Route.Main ||
                    state.top is Route.Detail ||
                    state.top is Route.Mal ||
                    state.top is Route.AniList ||
                    state.top is Route.ManraDetail
            )

    val backgroundActive = state.isBackgroundActive(appearance, isLandscape, playerInPip)
    val screenHandlesBlurBg = !isLandscape && !mainUsesNavRail && appearance.blur && isRuntimeShaderSupported()
    val suppressOfflineBanner = state.suppressOfflineBanner(playerInPip)

    CompositionLocalProvider(
        LocalWindowLayoutInfo provides windowLayoutInfo,
        LocalOpenStatusSheet provides state.openStatusSheet,
        LocalMiniPlayerInset provides state.miniPlayerInset(miniFloating),
        LocalAnimatedBackgroundActive provides backgroundActive,
        LocalContentColor provides MaterialTheme.colorScheme.onBackground,
    ) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            val pages = rememberPageScope(state.backStack)
            val pageBackground: @Composable () -> Unit = {
                if (backgroundActive && !screenHandlesBlurBg) {
                    AnimatedBackground(
                        type = rememberActiveBackground(),
                        enableParallax = appearance.backgroundParallax,
                    )
                }
            }
            val playerBackdrop = rememberBlurBackdrop(enabled = state.needsPlayerBackdrop(online, playerInPip))

            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (playerBackdrop != null) Modifier.layerBackdrop(playerBackdrop) else Modifier),
            ) {
                CompositionLocalProvider(LocalPageBackground provides pageBackground) {
                    AppNavHost(state = state, pages = pages)
                }
            }

            SettingsSheet(
                visible = state.isSettingsVisible,
                onDismiss = state::dismissSettings,
                onOpenMal = { state.nav.push(Route.Mal()) },
                onOpenAniList = { state.nav.push(Route.AniList()) },
                onOpenAnimein = { state.nav.push(Route.Animein()) },
                onOpenAbout = { state.nav.push(Route.About()) },
                onOpenCrashLogs = { state.nav.push(Route.CrashLogs()) },
                onOpenAdminNotify = { state.nav.push(Route.AdminNotify()) },
                onOpenDownloads = { state.nav.push(Route.Downloads()) },
            )

            PlayerHost(
                hasFloatingBottomBar = state.hasFloatingBottomBar(isLandscape || screenUsesNavRail),
                hidden = state.hidePlayerOverlay,
                backdrop = playerBackdrop,
                onOpenAnime = { animeId ->
                    state.minimizePlayerIfExpanded()
                    state.openDetail(animeId)
                },
                onNeedLogin = {
                    state.minimizePlayerIfExpanded()
                    state.nav.push(Route.Login())
                },
                onOpenProfile = { uid, uname, av ->
                    state.minimizePlayerIfExpanded()
                    state.openAnimeinProfile(uid, uname, av)
                },
            )

            NobarHost(
                hasFloatingBottomBar = state.hasFloatingBottomBar(isLandscape || screenUsesNavRail),
                hidden = state.hidePlayerOverlay,
                backdrop = playerBackdrop,
                onOpenDetail = { animeId ->
                    state.minimizePlayerIfExpanded()
                    state.openDetail(animeId)
                },
                onOpenProfile = { uid, uname, av ->
                    state.minimizePlayerIfExpanded()
                    state.openAnimeinProfile(uid, uname, av)
                },
                onNeedLogin = {
                    state.minimizePlayerIfExpanded()
                    state.openAnimeinLogin()
                },
            )

            OfflineBanner(
                modifier = Modifier.align(Alignment.TopCenter),
                suppressed = suppressOfflineBanner,
                backdrop = playerBackdrop,
            )

            state.statusTarget?.let { target ->
                key(target.id) {
                    TrackerEditSheet(
                        movie = target,
                        onDismiss = state::dismissStatusSheet,
                    )
                }
            }
        }
    }
}
