package com.uwu.animex.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.uwu.animex.data.api.CuplixFeed
import com.uwu.animex.data.api.cuplixKey
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.AppearanceSettings
import com.uwu.animex.data.local.Onboarding
import com.uwu.animex.data.model.Cuplix
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.background.BackgroundType
import com.uwu.animex.ui.player.MiniPlayerController
import com.uwu.animex.ui.player.MiniPlayerDockedSpace
import com.uwu.animex.ui.tv.NobarMiniController
import top.yukonga.miuix.kmp.nav.core.NavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack

/**
 * Root Compose state holder for AnimeX following the standard single-activity Compose pattern.
 * Centralizes navigation actions, global sheet visibility, and derived overlay/backdrop flags.
 */
@Stable
class AppState(
    val backStack: NavBackStack,
    val nav: Navigator,
    private val showSettingsState: MutableState<Boolean>,
) {
    var showSettings: Boolean
        get() = showSettingsState.value
        private set(value) {
            showSettingsState.value = value
        }

    var statusTarget: Movie? by mutableStateOf(null)
        private set

    val top: Route?
        get() = backStack.lastOrNull() as? Route

    val isOnboarding: Boolean
        get() = top is Route.Onboarding

    val isPlayerActive: Boolean
        get() = MiniPlayerController.request != null

    val isPlayerExpanded: Boolean
        get() = MiniPlayerController.expanded

    val isNobarActive: Boolean
        get() = NobarMiniController.isActive

    val isNobarExpanded: Boolean
        get() = NobarMiniController.expanded

    val isAnyPlayerActive: Boolean
        get() = isPlayerActive || isNobarActive

    val isAnyPlayerExpanded: Boolean
        get() = isPlayerExpanded || isNobarExpanded

    val hidePlayerOverlay: Boolean
        get() = isOnboarding || top is Route.Cuplix || top is Route.Nobar

    val isSettingsVisible: Boolean
        get() = showSettings && top is Route.Main

    val openStatusSheet: (Movie) -> Unit = { movie ->
        statusTarget = movie
    }

    val openAnimeinLogin: () -> Unit = {
        if (AnimeinAccountPrefs.enabled.value) {
            nav.push(Route.Login())
        }
    }

    val openAnimeinProfile: (String, String?, String?) -> Unit = { uid, uname, avatar ->
        if (AnimeinAccountPrefs.enabled.value && UserSession.isLoggedIn() && uid == UserSession.userId()) {
            nav.push(Route.Animein())
        } else {
            nav.push(Route.AnimeinUser(uid, uname.orEmpty(), avatar.orEmpty()))
        }
    }

    fun isPlayerFullscreen(
        isLandscape: Boolean,
        playerInPip: Boolean,
    ): Boolean =
        (isPlayerActive && isPlayerExpanded && (isLandscape || playerInPip)) ||
            (isNobarActive && isNobarExpanded)

    fun hasFloatingBottomBar(isLandscape: Boolean): Boolean =
        !isLandscape &&
            (
                top is Route.Main ||
                    top is Route.Detail ||
                    top is Route.Mal ||
                    top is Route.AniList
            )

    fun miniPlayerInset(miniFloating: Boolean): Dp =
        if (isAnyPlayerActive && !isAnyPlayerExpanded && !miniFloating && !hidePlayerOverlay) {
            MiniPlayerDockedSpace
        } else {
            0.dp
        }

    fun isBackgroundActive(
        appearance: AppearanceSettings,
        isLandscape: Boolean,
        playerInPip: Boolean,
    ): Boolean =
        appearance.backgroundType != BackgroundType.NONE &&
            !isOnboarding &&
            !isPlayerFullscreen(isLandscape, playerInPip)

    fun suppressOfflineBanner(playerInPip: Boolean): Boolean =
        (isAnyPlayerActive && isAnyPlayerExpanded) ||
            playerInPip ||
            isOnboarding ||
            top is Route.Cuplix ||
            top is Route.Nobar ||
            top is Route.ManraPlay ||
            top is Route.NekopoiPlayer

    fun needsPlayerBackdrop(
        online: Boolean,
        playerInPip: Boolean,
    ): Boolean =
        (isAnyPlayerActive && !isAnyPlayerExpanded && !hidePlayerOverlay) ||
            (!online && !suppressOfflineBanner(playerInPip))

    fun pop() = nav.pop()

    fun openSettings() {
        showSettings = true
    }

    fun dismissSettings() {
        showSettings = false
    }

    fun dismissStatusSheet() {
        statusTarget = null
    }

    fun minimizePlayerIfExpanded() {
        if (MiniPlayerController.expanded) {
            MiniPlayerController.minimize()
        }
        if (NobarMiniController.expanded) {
            NobarMiniController.minimize()
        }
    }

    fun prepareExternalNavigation(closeSettings: Boolean = true) {
        if (closeSettings) showSettings = false
        minimizePlayerIfExpanded()
    }

    fun openDetail(id: String) {
        nav.push(Route.Detail(id))
    }

    fun openFilter(
        kind: String,
        id: String,
        title: String,
    ) {
        nav.push(Route.Filter(kind, id, title))
    }

    fun openPlayer(
        epId: String,
        title: String,
        movieId: String? = null,
        epIndex: String? = null,
        startAtMs: Long? = null,
    ) {
        showSettings = false
        MiniPlayerController.open(
            epId = epId,
            title = title,
            movieId = movieId,
            epIndex = epIndex,
            startAtMs = startAtMs,
        )
    }

    fun openCuplix(clip: Cuplix) {
        CuplixFeed.start(clip)
        nav.push(Route.Cuplix(cuplixKey(clip)))
    }

    fun openNobar() {
        showSettings = false
        NobarMiniController.open()
    }
}

@Composable
fun rememberAppState(): AppState {
    val startRoute = remember { if (Onboarding.done.value) Route.Main() else Route.Onboarding() }
    val backStack = rememberNavBackStack<Route>(startRoute)
    val nav = remember(backStack) { Navigator(backStack) }
    val showSettingsState = rememberSaveable { mutableStateOf(false) }
    return remember(backStack, nav, showSettingsState) {
        AppState(
            backStack = backStack,
            nav = nav,
            showSettingsState = showSettingsState,
        )
    }
}
