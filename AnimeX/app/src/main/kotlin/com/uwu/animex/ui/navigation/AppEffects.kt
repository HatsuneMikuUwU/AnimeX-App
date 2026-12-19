package com.uwu.animex.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.service.PlaybackSessions
import com.uwu.animex.ui.player.MiniPlayerController
import com.uwu.animex.ui.update.UpdateCheckerHost
import com.uwu.animex.ui.viewmodel.DiscussionScope

/** Hosts root-level side effects: session refresh, playback cleanup, pending notification/deep-link routes, and update checks. */
@Composable
internal fun AppEffects(state: AppState) {
    val loggedIn by UserSession.loggedIn.collectAsStateWithLifecycle()
    LaunchedEffect(loggedIn) {
        if (loggedIn) {
            val _ = runSuspendCatching { UserApi.refreshCurrentProfile() }
        }
    }

    LaunchedEffect(state.backStack) {
        snapshotFlow { state.backStack.toList() }.collect { stack ->
            val inCuplix =
                stack.any {
                    it is Route.Cuplix ||
                        it is Route.Clips ||
                        it is Route.ClipsSaved ||
                        it is Route.ClipsHistory ||
                        it is Route.MovieCuplix
                }
            if (!inCuplix && !MiniPlayerController.isActive && PlaybackSessions.current != null) {
                PlaybackSessions.stop()
            }
        }
    }

    PendingRouteEffects(state)
    UpdateCheckerHost()
}

@Composable
private fun PendingRouteEffects(state: AppState) {
    val pendingDetail by NotificationRouter.pendingDetail.collectAsStateWithLifecycle()
    LaunchedEffect(pendingDetail) {
        val id = pendingDetail ?: return@LaunchedEffect
        NotificationRouter.pendingDetail.value = null
        state.prepareExternalNavigation()
        state.openDetail(id)
    }

    val pendingEpisode by NotificationRouter.pendingEpisode.collectAsStateWithLifecycle()
    LaunchedEffect(pendingEpisode) {
        val link = pendingEpisode ?: return@LaunchedEffect
        NotificationRouter.pendingEpisode.value = null
        state.openPlayer(link.epId, link.title, link.movieId, link.epIndex, link.startAtMs)
    }

    val pendingUpdate by NotificationRouter.pendingOpenUpdate.collectAsStateWithLifecycle()
    LaunchedEffect(pendingUpdate) {
        if (!pendingUpdate) return@LaunchedEffect
        NotificationRouter.pendingOpenUpdate.value = false
        state.prepareExternalNavigation()
        state.nav.push(Route.Update())
    }

    val pendingCenter by NotificationRouter.pendingOpenCenter.collectAsStateWithLifecycle()
    LaunchedEffect(pendingCenter) {
        if (!pendingCenter) return@LaunchedEffect
        NotificationRouter.pendingOpenCenter.value = false
        state.prepareExternalNavigation()
        state.nav.push(Route.Notifications())
    }

    val pendingSetup by NotificationRouter.pendingOpenSetup.collectAsStateWithLifecycle()
    LaunchedEffect(pendingSetup) {
        if (!pendingSetup) return@LaunchedEffect
        NotificationRouter.pendingOpenSetup.value = false
        state.minimizePlayerIfExpanded()
        state.nav.push(Route.NotificationSetup())
    }

    val pendingGlobalChat by NotificationRouter.pendingOpenGlobalChat.collectAsStateWithLifecycle()
    LaunchedEffect(pendingGlobalChat) {
        if (!pendingGlobalChat) return@LaunchedEffect
        NotificationRouter.pendingOpenGlobalChat.value = false
        if (!AnimeinAccountPrefs.enabled.value) return@LaunchedEffect
        state.prepareExternalNavigation()
        state.nav.push(Route.GlobalChat())
    }

    val pendingDiscussion by NotificationRouter.pendingDiscussion.collectAsStateWithLifecycle()
    LaunchedEffect(pendingDiscussion) {
        val link = pendingDiscussion ?: return@LaunchedEffect
        NotificationRouter.pendingDiscussion.value = null
        if (!AnimeinAccountPrefs.enabled.value) return@LaunchedEffect
        state.prepareExternalNavigation()
        val title = link.title.orEmpty()
        val comment = link.targetCommentId.orEmpty()
        when (link.scope) {
            DiscussionScope.Episode ->
                state.nav.push(Route.EpisodeComment(link.targetId, title, comment, link.parentCommentId.orEmpty()))
            else ->
                state.nav.push(Route.Discussion(link.targetId, title, comment))
        }
    }
}
