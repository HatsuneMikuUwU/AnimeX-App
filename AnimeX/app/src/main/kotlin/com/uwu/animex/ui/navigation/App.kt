package com.uwu.animex.ui.navigation

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.core.network.ConnectivityMonitor
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.api.CuplixFeed
import com.uwu.animex.data.api.cuplixKey
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.local.Onboarding
import com.uwu.animex.data.local.PlayerPrefs
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.model.toEpisodeIndex
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.service.PlaybackSessions
import com.uwu.animex.ui.anilist.AniListProfileScreen
import com.uwu.animex.ui.auth.GoogleWebLoginScreen
import com.uwu.animex.ui.auth.LoginScreen
import com.uwu.animex.ui.background.AnimatedBackground
import com.uwu.animex.ui.background.BackgroundType
import com.uwu.animex.ui.background.LocalAnimatedBackgroundActive
import com.uwu.animex.ui.background.rememberActiveBackground
import com.uwu.animex.ui.battle.MiniBattleArenaScreen
import com.uwu.animex.ui.battle.MiniBattleLobbyScreen
import com.uwu.animex.ui.chat.GlobalChatScreen
import com.uwu.animex.ui.common.LocalMiniPlayerInset
import com.uwu.animex.ui.common.LocalOpenStatusSheet
import com.uwu.animex.ui.common.OfflineBanner
import com.uwu.animex.ui.crash.CrashLogsScreen
import com.uwu.animex.ui.cuplix.CuplixAllScreen
import com.uwu.animex.ui.cuplix.CuplixHistoryScreen
import com.uwu.animex.ui.cuplix.CuplixSavedScreen
import com.uwu.animex.ui.cuplix.CuplixShortsScreen
import com.uwu.animex.ui.cuplix.MovieCuplixScreen
import com.uwu.animex.ui.cuplix.clipStartTimeMs
import com.uwu.animex.ui.detail.DetailScreen
import com.uwu.animex.ui.detail.MovieContributorScreen
import com.uwu.animex.ui.detail.MovieEditInfoScreen
import com.uwu.animex.ui.discussion.DiscussionScreen
import com.uwu.animex.ui.download.DownloadsPage
import com.uwu.animex.ui.gallery.CoverGalleryScreen
import com.uwu.animex.ui.gallery.PosterGalleryScreen
import com.uwu.animex.ui.list.FilterListScreen
import com.uwu.animex.ui.list.ListScreen
import com.uwu.animex.ui.main.MainScreen
import com.uwu.animex.ui.mal.MalProfileScreen
import com.uwu.animex.ui.manra.ManraCastScreen
import com.uwu.animex.ui.manra.ManraDetailScreen
import com.uwu.animex.ui.manra.ManraListScreen
import com.uwu.animex.ui.manra.ManraPlayScreen
import com.uwu.animex.ui.notifications.AdminNotifyScreen
import com.uwu.animex.ui.notifications.NotificationCenterScreen
import com.uwu.animex.ui.onboarding.OnboardingScreen
import com.uwu.animex.ui.player.MiniPlayerController
import com.uwu.animex.ui.player.MiniPlayerDockedSpace
import com.uwu.animex.ui.player.PipHelper
import com.uwu.animex.ui.player.PlayerHost
import com.uwu.animex.ui.profile.AboutScreen
import com.uwu.animex.ui.profile.AnimeinFavoritesScreen
import com.uwu.animex.ui.profile.AnimeinHistoryScreen
import com.uwu.animex.ui.profile.AnimeinMyCuplixScreen
import com.uwu.animex.ui.profile.AnimeinProfileScreen
import com.uwu.animex.ui.profile.AnimeinUserFavoritesScreen
import com.uwu.animex.ui.profile.AnimeinUserProfileScreen
import com.uwu.animex.ui.profile.WaifuScreen
import com.uwu.animex.ui.search.CategoryScreen
import com.uwu.animex.ui.search.CharacterScreen
import com.uwu.animex.ui.search.ExploreCharTalkScreen
import com.uwu.animex.ui.search.StudioScreen
import com.uwu.animex.ui.search.TypeScreen
import com.uwu.animex.ui.search.YearScreen
import com.uwu.animex.ui.settings.SettingsSheet
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.tracker.TrackerEditSheet
import com.uwu.animex.ui.tv.NobarScreen
import com.uwu.animex.ui.update.UpdateCheckerHost
import com.uwu.animex.ui.update.UpdateScreen
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.nav.core.NavCornerClipMode
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection

@Composable
fun App() {
    val startRoute = remember { if (Onboarding.done.value) Route.Main() else Route.Onboarding() }
    val backStack = rememberNavBackStack<Route>(startRoute)
    val nav = remember(backStack) { Navigator(backStack) }
    val top = backStack.lastOrNull() as? Route
    val loggedIn by UserSession.loggedIn.collectAsStateWithLifecycle()

    LaunchedEffect(loggedIn) {
        if (loggedIn) {
            val _ = runSuspendCatching { UserApi.refreshCurrentProfile() }
        }
    }

    LaunchedEffect(backStack) {
        snapshotFlow { backStack.toList() }.collect { stack ->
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
    val openAnimeinLogin: () -> Unit =
        remember {
            {
                if (AnimeinAccountPrefs.enabled.value) {
                    nav.push(Route.Login())
                }
            }
        }
    val openAnimeinProfile: (String, String?, String?) -> Unit =
        remember {
            { uid, uname, av ->
                if (AnimeinAccountPrefs.enabled.value && UserSession.isLoggedIn() && uid == UserSession.userId()) {
                    nav.push(Route.Animein())
                } else {
                    nav.push(Route.AnimeinUser(uid, uname.orEmpty(), av.orEmpty()))
                }
            }
        }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var statusTarget by remember { mutableStateOf<Movie?>(null) }
    val openStatusSheet = remember { { m: Movie -> statusTarget = m } }

    val openPlayer: (String, String, String?, String?, Long?) -> Unit =
        remember {
            { epId, title, movieId, epIndex, startAtMs ->
                showSettings = false
                MiniPlayerController.open(
                    epId = epId,
                    title = title,
                    movieId = movieId,
                    epIndex = epIndex,
                    startAtMs = startAtMs,
                )
            }
        }

    val pendingDetail by NotificationRouter.pendingDetail.collectAsStateWithLifecycle()
    LaunchedEffect(pendingDetail) {
        val id = pendingDetail ?: return@LaunchedEffect
        NotificationRouter.pendingDetail.value = null
        showSettings = false
        if (MiniPlayerController.expanded) MiniPlayerController.minimize()
        nav.push(Route.Detail(id))
    }

    val pendingEpisode by NotificationRouter.pendingEpisode.collectAsStateWithLifecycle()
    LaunchedEffect(pendingEpisode) {
        val link = pendingEpisode ?: return@LaunchedEffect
        NotificationRouter.pendingEpisode.value = null
        openPlayer(link.epId, link.title, link.movieId, link.epIndex, link.startAtMs)
    }

    val pendingUpdate by NotificationRouter.pendingOpenUpdate.collectAsStateWithLifecycle()
    LaunchedEffect(pendingUpdate) {
        if (!pendingUpdate) return@LaunchedEffect
        NotificationRouter.pendingOpenUpdate.value = false
        showSettings = false
        if (MiniPlayerController.expanded) MiniPlayerController.minimize()
        nav.push(Route.Update())
    }

    val pendingCenter by NotificationRouter.pendingOpenCenter.collectAsStateWithLifecycle()
    LaunchedEffect(pendingCenter) {
        if (!pendingCenter) return@LaunchedEffect
        NotificationRouter.pendingOpenCenter.value = false
        showSettings = false
        if (MiniPlayerController.expanded) MiniPlayerController.minimize()
        nav.push(Route.Notifications())
    }

    val pendingSetup by NotificationRouter.pendingOpenSetup.collectAsStateWithLifecycle()
    LaunchedEffect(pendingSetup) {
        if (!pendingSetup) return@LaunchedEffect
        NotificationRouter.pendingOpenSetup.value = false
        if (MiniPlayerController.expanded) MiniPlayerController.minimize()
        nav.push(Route.NotificationSetup())
    }

    val pendingGlobalChat by NotificationRouter.pendingOpenGlobalChat.collectAsStateWithLifecycle()
    LaunchedEffect(pendingGlobalChat) {
        if (!pendingGlobalChat) return@LaunchedEffect
        NotificationRouter.pendingOpenGlobalChat.value = false
        if (!AnimeinAccountPrefs.enabled.value) return@LaunchedEffect
        showSettings = false
        if (MiniPlayerController.expanded) MiniPlayerController.minimize()
        nav.push(Route.GlobalChat())
    }

    val pendingDiscussion by NotificationRouter.pendingDiscussion.collectAsStateWithLifecycle()
    LaunchedEffect(pendingDiscussion) {
        val link = pendingDiscussion ?: return@LaunchedEffect
        NotificationRouter.pendingDiscussion.value = null
        if (!AnimeinAccountPrefs.enabled.value) return@LaunchedEffect
        showSettings = false
        if (MiniPlayerController.expanded) MiniPlayerController.minimize()
        val title = link.title.orEmpty()
        val comment = link.targetCommentId.orEmpty()
        when (link.scope) {
            com.uwu.animex.ui.viewmodel.DiscussionScope.Episode ->
                nav.push(Route.EpisodeComment(link.targetId, title, comment, link.parentCommentId.orEmpty()))
            else -> nav.push(Route.Discussion(link.targetId, title, comment))
        }
    }

    UpdateCheckerHost()

    fun openFilter(
        kind: String,
        id: String,
        title: String,
    ) {
        nav.push(Route.Filter(kind, id, title))
    }

    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    val miniFloating by PlayerPrefs.miniPlayerFloating.collectAsStateWithLifecycle()
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val playerInPip by PipHelper.inPip.collectAsStateWithLifecycle()
    val playerActive = MiniPlayerController.request != null
    val playerExpanded = MiniPlayerController.expanded
    val playerFullscreen = playerActive && playerExpanded && (isLandscape || playerInPip)

    val onboarding = top is Route.Onboarding
    val hidePlayerOverlay =
        onboarding || top is Route.Cuplix || top is Route.Nobar
    val hasFloatingBottomBar =
        !isLandscape &&
            (
                top is Route.Main ||
                    top is Route.Detail ||
                    top is Route.Mal ||
                    top is Route.AniList
            )

    val miniPlayerInset =
        if (playerActive && !playerExpanded && !miniFloating && !hidePlayerOverlay) {
            MiniPlayerDockedSpace
        } else {
            0.dp
        }

    val backgroundActive =
        appearance.backgroundType != BackgroundType.NONE &&
            !onboarding &&
            !playerFullscreen
    val screenHandlesBlurBg =
        !isLandscape &&
            appearance.blur &&
            isRuntimeShaderSupported()

    CompositionLocalProvider(
        LocalOpenStatusSheet provides openStatusSheet,
        LocalMiniPlayerInset provides miniPlayerInset,
        LocalAnimatedBackgroundActive provides backgroundActive,
        LocalContentColor provides MaterialTheme.colorScheme.onBackground,
    ) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            val pages = rememberPageScope(backStack)
            val pageBackground: @Composable () -> Unit = {
                if (backgroundActive && !screenHandlesBlurBg) {
                    AnimatedBackground(
                        type = rememberActiveBackground(),
                        enableParallax = appearance.backgroundParallax,
                    )
                }
            }
            val online by ConnectivityMonitor.online.collectAsStateWithLifecycle()
            val suppressOfflineBanner =
                (playerActive && playerExpanded) ||
                    playerInPip ||
                    onboarding ||
                    top is Route.Cuplix ||
                    top is Route.Nobar ||
                    top is Route.ManraPlay ||
                    top is Route.MiniBattleArena
            val playerBackdrop =
                rememberBlurBackdrop(
                    enabled =
                        (playerActive && !playerExpanded && !hidePlayerOverlay) || (!online && !suppressOfflineBanner),
                )
            val backdropColor = MaterialTheme.colorScheme.background
            val systemCornerRadius = rememberNavSystemCornerRadius()
            val effects =
                remember(backdropColor, systemCornerRadius) {
                    NavDisplayEffects(
                        enableCornerClip = true,
                        cornerClipRadius = systemCornerRadius,
                        cornerClipMode = NavCornerClipMode.All,
                        dimAmount = 0.5f,
                        backdropColor = backdropColor,
                        blockInputDuringTransition = true,
                    )
                }
            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (playerBackdrop != null) Modifier.layerBackdrop(playerBackdrop) else Modifier),
            ) {
                CompositionLocalProvider(LocalPageBackground provides pageBackground) {
                    NavDisplay(
                        backStack = backStack,
                        onBack = { nav.pop() },
                        transition = AppNavTransition,
                        effects = effects,
                    ) {
                        entry<Route.Onboarding>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                OnboardingScreen(
                                    onFinish = {
                                        Onboarding.complete()
                                        nav.replaceTop(Route.Main())
                                    },
                                )
                            }
                        }
                        entry<Route.Notifications>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                NotificationCenterScreen(
                                    onBack = { nav.pop() },
                                    onOpen = { nav.push(Route.Detail(it)) },
                                    onOpenGlobalChat = { nav.push(Route.GlobalChat()) },
                                )
                            }
                        }
                        entry<Route.GlobalChat>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                GlobalChatScreen(
                                    onBack = { nav.pop() },
                                    onOpenDetail = { nav.push(Route.Detail(it)) },
                                    onOpenProfile = openAnimeinProfile,
                                    onNeedLogin = openAnimeinLogin,
                                )
                            }
                        }
                        entry<Route.Nobar>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                NobarScreen(
                                    onBack = { nav.pop() },
                                    onOpenDetail = { nav.push(Route.Detail(it)) },
                                    onOpenProfile = openAnimeinProfile,
                                    onNeedLogin = openAnimeinLogin,
                                )
                            }
                        }
                        entry<Route.NotificationSetup>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                OnboardingScreen(onFinish = { nav.pop() }, permissionsOnly = true)
                            }
                        }
                        entry<Route.Update>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                UpdateScreen(onBack = { nav.pop() })
                            }
                        }
                        entry<Route.Main>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                MainScreen(
                                    onOpenUpdate = { nav.push(Route.Update()) },
                                    onOpen = { nav.push(Route.Detail(it)) },
                                    onMore = {
                                        when (it) {
                                            "cuplix" -> nav.push(Route.Clips())
                                            "manra" -> nav.push(Route.ManraList())
                                            else -> nav.push(Route.Listing(it))
                                        }
                                    },
                                    onFilter = { kind, id, title -> openFilter(kind, id, title) },
                                    onOpenCategory = { nav.push(Route.Category()) },
                                    onOpenStudio = { nav.push(Route.Studio()) },
                                    onOpenYear = { nav.push(Route.Year()) },
                                    onOpenType = { nav.push(Route.Type()) },
                                    onOpenExploreChar = { nav.push(Route.ExploreChar()) },
                                    onOpenCharTalk = { npcId, npcName, npcImage ->
                                        nav.push(Route.ExploreCharTalk(npcId, npcName, npcImage))
                                    },
                                    onPlay = { epId, title, movieId, epIndex ->
                                        openPlayer(epId, title, movieId, epIndex, null)
                                    },
                                    onPlayCuplix = { clip ->
                                        CuplixFeed.start(clip)
                                        nav.push(Route.Cuplix(cuplixKey(clip)))
                                    },
                                    onOpenManra = { nav.push(Route.ManraDetail(it)) },
                                    onOpenMiniBattle = { nav.push(Route.MiniBattleLobby()) },
                                    onOpenProfile = { showSettings = true },
                                    onOpenNotifications = { nav.push(Route.Notifications()) },
                                    onOpenGlobalChat = { nav.push(Route.GlobalChat()) },
                                    onOpenNobar = {
                                        if (MiniPlayerController.expanded) MiniPlayerController.minimize()
                                        nav.push(Route.Nobar())
                                    },
                                )
                            }
                        }
                        entry<Route.Mal>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                MalProfileScreen(
                                    onBack = { nav.pop() },
                                    onOpenDetail = { nav.push(Route.Detail(it)) },
                                )
                            }
                        }
                        entry<Route.AniList>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                AniListProfileScreen(
                                    onBack = { nav.pop() },
                                    onOpenDetail = { nav.push(Route.Detail(it)) },
                                )
                            }
                        }
                        entry<Route.Animein>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                AnimeinProfileScreen(
                                    onBack = { nav.pop() },
                                    onLogin = openAnimeinLogin,
                                    onOpenFavorites = { nav.push(Route.AnimeinFavorites()) },
                                    onOpenHistory = { nav.push(Route.AnimeinHistory()) },
                                    onOpenCuplix = { nav.push(Route.AnimeinCuplix()) },
                                    onOpenWaifu = { nav.push(Route.Waifu()) },
                                )
                            }
                        }
                        entry<Route.AnimeinFavorites>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                AnimeinFavoritesScreen(
                                    onBack = { nav.pop() },
                                    onOpenDetail = { nav.push(Route.Detail(it)) },
                                )
                            }
                        }
                        entry<Route.AnimeinHistory>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                AnimeinHistoryScreen(
                                    onBack = { nav.pop() },
                                    onOpenDetail = { nav.push(Route.Detail(it)) },
                                    onPlay = { epId, title, movieId, epIndex ->
                                        openPlayer(epId, title, movieId, epIndex, null)
                                    },
                                )
                            }
                        }
                        entry<Route.AnimeinCuplix>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                AnimeinMyCuplixScreen(
                                    onBack = { nav.pop() },
                                    onPlayCuplix = { clip ->
                                        CuplixFeed.start(clip)
                                        nav.push(Route.Cuplix(cuplixKey(clip)))
                                    },
                                )
                            }
                        }
                        entry<Route.AnimeinUser>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                AnimeinUserProfileScreen(
                                    userId = key.userId,
                                    initialUsername = key.username.ifBlank { null },
                                    initialAvatar = key.avatar.ifBlank { null },
                                    onBack = { nav.pop() },
                                    onOpenDetail = { nav.push(Route.Detail(it)) },
                                    onOpenFavorites = { uid, uname ->
                                        nav.push(Route.AnimeinUserFavorites(uid, uname))
                                    },
                                    onOpenWaifu = { uid, uname -> nav.push(Route.Waifu(uid, uname)) },
                                    onNeedLogin = openAnimeinLogin,
                                )
                            }
                        }
                        entry<Route.AnimeinUserFavorites>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                AnimeinUserFavoritesScreen(
                                    userId = key.userId,
                                    username = key.username,
                                    onBack = { nav.pop() },
                                    onOpenDetail = { nav.push(Route.Detail(it)) },
                                )
                            }
                        }
                        entry<Route.Waifu>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                WaifuScreen(
                                    userId = key.userId,
                                    username = key.username,
                                    onBack = { nav.pop() },
                                    onOpenCharacterTalk = { npcId, npcName, npcImage ->
                                        nav.push(Route.ExploreCharTalk(npcId, npcName, npcImage))
                                    },
                                )
                            }
                        }
                        entry<Route.ExploreChar>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                CharacterScreen(
                                    onBack = { nav.pop() },
                                    onOpenTalk = { npcId, npcName, npcImage ->
                                        nav.push(Route.ExploreCharTalk(npcId, npcName, npcImage))
                                    },
                                )
                            }
                        }
                        entry<Route.ManraList>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                ManraListScreen(
                                    onBack = { nav.pop() },
                                    onOpenDetail = { nav.push(Route.ManraDetail(it)) },
                                )
                            }
                        }
                        entry<Route.ManraDetail>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                ManraDetailScreen(
                                    manraId = key.manraId,
                                    onBack = { nav.pop() },
                                    onNeedLogin = openAnimeinLogin,
                                    onPlayChapter = { mId, cId, mTitle, cTitle, cIds, cIdx, fromStart ->
                                        nav.push(
                                            Route.ManraPlay(
                                                manraId = mId,
                                                chapterId = cId,
                                                manraTitle = mTitle,
                                                chapterTitle = cTitle,
                                                chapterIds = cIds,
                                                chapterIndex = cIdx,
                                                startFromBeginning = fromStart,
                                            ),
                                        )
                                    },
                                    onOpenCast = { castId, npcId, castName, castImage ->
                                        nav.push(Route.ManraCast(castId, npcId, castName, castImage))
                                    },
                                )
                            }
                        }
                        entry<Route.ManraPlay>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                ManraPlayScreen(
                                    manraId = key.manraId,
                                    initialChapterId = key.chapterId,
                                    manraTitle = key.manraTitle,
                                    initialChapterTitle = key.chapterTitle,
                                    chapterIds = key.chapterIds,
                                    initialChapterIndex = key.chapterIndex,
                                    startFromBeginning = key.startFromBeginning,
                                    onBack = { nav.pop() },
                                    onNeedLogin = openAnimeinLogin,
                                    onOpenUserProfile = { uid, uname -> openAnimeinProfile(uid, uname, null) },
                                )
                            }
                        }
                        entry<Route.ManraCast>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                ManraCastScreen(
                                    castId = key.castId,
                                    initialNpcId = key.npcId,
                                    initialName = key.castName,
                                    initialImage = key.castImage,
                                    onBack = { nav.pop() },
                                    onNeedLogin = openAnimeinLogin,
                                    onOpenUserProfile = { uid, uname -> openAnimeinProfile(uid, uname, null) },
                                )
                            }
                        }
                        entry<Route.MiniBattleLobby>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                MiniBattleLobbyScreen(
                                    onBack = { nav.pop() },
                                    onOpenLogin = openAnimeinLogin,
                                    onEnterArena = { roomId, mode ->
                                        nav.push(Route.MiniBattleArena(roomId, mode.wireValue))
                                    },
                                )
                            }
                        }
                        entry<Route.MiniBattleArena>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                MiniBattleArenaScreen(
                                    roomId = key.roomId,
                                    modeWire = key.mode,
                                    onExit = { nav.pop() },
                                )
                            }
                        }
                        entry<Route.ExploreCharTalk>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                ExploreCharTalkScreen(
                                    npcId = key.npcId,
                                    npcName = key.npcName,
                                    npcImage = key.npcImage,
                                    onBack = { nav.pop() },
                                    onNeedLogin = openAnimeinLogin,
                                    onOpenUserProfile = { uid, uname -> openAnimeinProfile(uid, uname, null) },
                                )
                            }
                        }
                        entry<Route.About>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                AboutScreen(
                                    onBack = { nav.pop() },
                                    onOpenUpdate = { nav.push(Route.Update()) },
                                )
                            }
                        }
                        entry<Route.CrashLogs>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                CrashLogsScreen(
                                    onBack = { nav.pop() },
                                )
                            }
                        }
                        entry<Route.AdminNotify>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                AdminNotifyScreen(
                                    onBack = { nav.pop() },
                                )
                            }
                        }
                        entry<Route.Downloads>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                DownloadsPage(
                                    onBack = { nav.pop() },
                                    onOpen = { nav.push(Route.Detail(it)) },
                                    onPlay = { epId, title, movieId, epIndex ->
                                        openPlayer(epId, title, movieId, epIndex, null)
                                    },
                                )
                            }
                        }
                        entry<Route.Category>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                CategoryScreen(
                                    onBack = { nav.pop() },
                                    onFilter = { kind, id, title -> openFilter(kind, id, title) },
                                )
                            }
                        }
                        entry<Route.Studio>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                StudioScreen(
                                    onBack = { nav.pop() },
                                    onFilter = { kind, id, title -> openFilter(kind, id, title) },
                                )
                            }
                        }
                        entry<Route.Year>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                YearScreen(
                                    onBack = { nav.pop() },
                                    onFilter = { kind, id, title -> openFilter(kind, id, title) },
                                )
                            }
                        }
                        entry<Route.Type>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                TypeScreen(
                                    onBack = { nav.pop() },
                                    onFilter = { kind, id, title -> openFilter(kind, id, title) },
                                )
                            }
                        }
                        entry<Route.Listing>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                ListScreen(
                                    key = key.key,
                                    onBack = { nav.pop() },
                                    onOpen = { nav.push(Route.Detail(it)) },
                                    onPlay = { epId, title, movieId, epIndex ->
                                        openPlayer(epId, title, movieId, epIndex, null)
                                    },
                                )
                            }
                        }
                        entry<Route.Filter>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                val kind = key.kind
                                val id = key.id
                                val title = key.title
                                    .ifBlank { id }
                                FilterListScreen(
                                    kind = kind,
                                    id = id,
                                    title = title,
                                    onBack = { nav.pop() },
                                    onOpen = { nav.push(Route.Detail(it)) },
                                )
                            }
                        }
                        entry<Route.Detail>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                DetailScreen(
                                    id = key.id,
                                    onBack = { nav.pop() },
                                    onOpen = { seasonId -> nav.push(Route.Detail(seasonId)) },
                                    onOpenDiscussion = { movieId, title ->
                                        nav.push(Route.Discussion(movieId, title.orEmpty()))
                                    },
                                    onOpenEpisodeComment = { episodeId, title ->
                                        nav.push(Route.EpisodeComment(episodeId, title.orEmpty()))
                                    },
                                    onOpenPosterGallery = { movieId, title, image ->
                                        nav.push(Route.PosterGallery(movieId, title.orEmpty(), image.orEmpty()))
                                    },
                                    onOpenCoverGallery = { movieId, title, image ->
                                        nav.push(Route.CoverGallery(movieId, title.orEmpty(), image.orEmpty()))
                                    },
                                    onOpenMovieCuplix = { movieId, title ->
                                        nav.push(Route.MovieCuplix(movieId, title.orEmpty()))
                                    },
                                    onOpenMovieContributors = { movieId, title ->
                                        nav.push(Route.MovieContributors(movieId, title.orEmpty()))
                                    },
                                    onOpenMovieEditInfo = { movieId, title ->
                                        nav.push(Route.MovieEditInfo(movieId, title.orEmpty()))
                                    },
                                    onNeedLogin = openAnimeinLogin,
                                    onPlay = { epId, title, movieId, epIndex ->
                                        openPlayer(epId, title, movieId, epIndex, null)
                                    },
                                )
                            }
                        }
                        entry<Route.PosterGallery>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                PosterGalleryScreen(
                                    movieId = key.id,
                                    movieTitle = key.title.ifBlank { null },
                                    currentPosterUrl = key.currentImage.ifBlank { null },
                                    onBack = { nav.pop() },
                                    onNeedLogin = openAnimeinLogin,
                                    onOpenProfile = openAnimeinProfile,
                                )
                            }
                        }
                        entry<Route.CoverGallery>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                CoverGalleryScreen(
                                    movieId = key.id,
                                    movieTitle = key.title.ifBlank { null },
                                    currentCoverUrl = key.currentImage.ifBlank { null },
                                    onBack = { nav.pop() },
                                    onNeedLogin = openAnimeinLogin,
                                    onOpenProfile = openAnimeinProfile,
                                )
                            }
                        }
                        entry<Route.MovieCuplix>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                MovieCuplixScreen(
                                    movieId = key.id,
                                    movieTitle = key.title.ifBlank { null },
                                    onBack = { nav.pop() },
                                    onPlay = { clip ->
                                        CuplixFeed.start(clip)
                                        nav.push(Route.Cuplix(cuplixKey(clip)))
                                    },
                                    onOpenProfile = openAnimeinProfile,
                                )
                            }
                        }
                        entry<Route.MovieContributors>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                MovieContributorScreen(
                                    movieId = key.id,
                                    movieTitle = key.title.ifBlank { null },
                                    onBack = { nav.pop() },
                                    onOpenProfile = openAnimeinProfile,
                                )
                            }
                        }
                        entry<Route.MovieEditInfo>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                MovieEditInfoScreen(
                                    movieId = key.id,
                                    movieTitle = key.title.ifBlank { null },
                                    onBack = { nav.pop() },
                                )
                            }
                        }
                        entry<Route.Discussion>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                DiscussionScreen(
                                    movieId = key.id,
                                    movieTitle = key.title
                                        .ifBlank { null },
                                    targetCommentId = key.commentId
                                        .ifBlank { null },
                                    onBack = { nav.pop() },
                                    onNeedLogin = openAnimeinLogin,
                                    onOpenProfile = openAnimeinProfile,
                                )
                            }
                        }
                        entry<Route.EpisodeComment>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                DiscussionScreen(
                                    movieId = key.id,
                                    movieTitle = key.title
                                        .ifBlank { null },
                                    scope = com.uwu.animex.ui.viewmodel.DiscussionScope.Episode,
                                    targetCommentId = key.commentId
                                        .ifBlank { null },
                                    targetParentId = key.parentId
                                        .ifBlank { null },
                                    onBack = { nav.pop() },
                                    onNeedLogin = openAnimeinLogin,
                                    onOpenProfile = openAnimeinProfile,
                                )
                            }
                        }
                        entry<Route.Login>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                LoginScreen(
                                    onBack = { nav.pop() },
                                    onLoggedIn = { nav.pop() },
                                    onGoogleLogin = { nav.push(Route.GoogleLogin()) },
                                )
                            }
                        }
                        entry<Route.GoogleLogin>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                GoogleWebLoginScreen(
                                    onBack = { nav.pop() },
                                    onLoggedIn = {
                                        nav.closeLogin()
                                    },
                                )
                            }
                        }
                        entry<Route.Clips>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                CuplixAllScreen(
                                    onBack = { nav.pop() },
                                    onPlay = { clip ->
                                        CuplixFeed.start(clip)
                                        nav.push(Route.Cuplix(cuplixKey(clip)))
                                    },
                                    onOpenSaved = { nav.push(Route.ClipsSaved()) },
                                    onOpenHistory = { nav.push(Route.ClipsHistory()) },
                                )
                            }
                        }
                        entry<Route.ClipsSaved>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                CuplixSavedScreen(
                                    onBack = { nav.pop() },
                                    onPlay = { clip ->
                                        CuplixFeed.start(clip)
                                        nav.push(Route.Cuplix(cuplixKey(clip)))
                                    },
                                )
                            }
                        }
                        entry<Route.ClipsHistory>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                CuplixHistoryScreen(
                                    onBack = { nav.pop() },
                                    onPlay = { clip ->
                                        CuplixFeed.start(clip)
                                        nav.push(Route.Cuplix(cuplixKey(clip)))
                                    },
                                )
                            }
                        }
                        entry<Route.Cuplix>(swipeDismiss = NavSwipeDirection.None) { key ->
                            pages.Page(key) {
                                CuplixShortsScreen(
                                    startClipId = key.clipId,
                                    onBack = { nav.pop() },
                                    onOpenAnime = { animeId -> nav.push(Route.Detail(animeId)) },
                                    onPlayEpisode = { clip ->
                                        nav.pop()
                                        openPlayer(
                                            clip.id_episode.orEmpty(),
                                            clip.anime.orEmpty(),
                                            clip.id_movie?.takeIf { it.isNotBlank() },
                                            clip.episode.toEpisodeIndex(),
                                            clip.clipStartTimeMs(),
                                        )
                                    },
                                    onNeedLogin = openAnimeinLogin,
                                )
                            }
                        }
                    }
                }
            }

            SettingsSheet(
                visible = showSettings && top is Route.Main,
                onDismiss = { showSettings = false },
                onOpenMal = { nav.push(Route.Mal()) },
                onOpenAniList = { nav.push(Route.AniList()) },
                onOpenAnimein = { nav.push(Route.Animein()) },
                onOpenAbout = { nav.push(Route.About()) },
                onOpenCrashLogs = { nav.push(Route.CrashLogs()) },
                onOpenAdminNotify = { nav.push(Route.AdminNotify()) },
                onOpenDownloads = { nav.push(Route.Downloads()) },
            )

            PlayerHost(
                hasFloatingBottomBar = hasFloatingBottomBar,
                hidden = hidePlayerOverlay,
                backdrop = playerBackdrop,
                onOpenAnime = { animeId ->
                    MiniPlayerController.minimize()
                    nav.push(Route.Detail(animeId))
                },
                onNeedLogin = {
                    MiniPlayerController.minimize()
                    nav.push(Route.Login())
                },
                onOpenProfile = { uid, uname, av ->
                    MiniPlayerController.minimize()
                    openAnimeinProfile(uid, uname, av)
                },
            )

            OfflineBanner(
                modifier = Modifier.align(Alignment.TopCenter),
                suppressed = suppressOfflineBanner,
                backdrop = playerBackdrop,
            )

            statusTarget?.let { target ->
                key(target.id) {
                    TrackerEditSheet(
                        movie = target,
                        onDismiss = { statusTarget = null },
                    )
                }
            }
        }
    }
}
