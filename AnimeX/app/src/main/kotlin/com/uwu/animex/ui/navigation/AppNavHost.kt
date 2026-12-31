package com.uwu.animex.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.local.Onboarding
import com.uwu.animex.data.local.PredictiveBackAnimation
import com.uwu.animex.data.model.toEpisodeIndex
import com.uwu.animex.ui.anilist.AniListProfileScreen
import com.uwu.animex.ui.auth.GoogleWebLoginScreen
import com.uwu.animex.ui.auth.LoginScreen
import com.uwu.animex.ui.chat.GlobalChatScreen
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
import com.uwu.animex.ui.navigation.predictiveback.appNavTransition
import com.uwu.animex.ui.news.AnimeNewsScreen
import com.uwu.animex.ui.notifications.AdminNotifyScreen
import com.uwu.animex.ui.notifications.NotificationCenterScreen
import com.uwu.animex.ui.onboarding.OnboardingScreen
import com.uwu.animex.ui.profile.AboutScreen
import com.uwu.animex.ui.profile.AnimeinFavoritesScreen
import com.uwu.animex.ui.profile.AnimeinHistoryScreen
import com.uwu.animex.ui.profile.AnimeinMyCuplixScreen
import com.uwu.animex.ui.profile.AnimeinProfileScreen
import com.uwu.animex.ui.profile.AnimeinUserFavoritesScreen
import com.uwu.animex.ui.profile.AnimeinUserProfileScreen
import com.uwu.animex.ui.profile.ProfileGalleryScreen
import com.uwu.animex.ui.profile.ProfileLoveScreen
import com.uwu.animex.ui.profile.PokemonBagScreen
import com.uwu.animex.ui.profile.PokemonShopScreen
import com.uwu.animex.ui.profile.PokemonBattleArenaScreen
import com.uwu.animex.ui.profile.PokemonBattleBannedScreen
import com.uwu.animex.ui.profile.PokemonBattleHistoryScreen
import com.uwu.animex.ui.profile.PokemonBattleRankScreen
import com.uwu.animex.ui.profile.PokemonBattleCollectionScreen
import com.uwu.animex.ui.profile.PokemonBattleScreen
import com.uwu.animex.ui.profile.ProfileMedalsScreen
import com.uwu.animex.ui.profile.ProfileOtherPokemonScreen
import com.uwu.animex.ui.profile.WaifuScreen
import com.uwu.animex.ui.search.CategoryScreen
import com.uwu.animex.ui.search.CharacterScreen
import com.uwu.animex.ui.search.ExploreCharTalkScreen
import com.uwu.animex.ui.search.StudioScreen
import com.uwu.animex.ui.search.TypeScreen
import com.uwu.animex.ui.search.YearScreen
import com.uwu.animex.ui.tv.NobarScreen
import com.uwu.animex.ui.update.UpdateScreen
import com.uwu.animex.ui.viewmodel.DiscussionScope
import top.yukonga.miuix.kmp.nav.core.NavCornerClipMode
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection

/** Navigation graph host separating route wiring from the root App shell. */
@Composable
internal fun AppNavHost(
    state: AppState,
    pages: PageScope,
) {
    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    val predictiveBackAnimation = appearance.predictiveBackAnimation
    val predictiveBackExitDirection = appearance.predictiveBackExitDirection
    val nav = state.nav
    val backdropColor = MaterialTheme.colorScheme.background
    val systemCornerRadius = rememberNavSystemCornerRadius()
    val roundAllCorners =
        predictiveBackAnimation == PredictiveBackAnimation.AOSP ||
            predictiveBackAnimation == PredictiveBackAnimation.Scale ||
            predictiveBackAnimation == PredictiveBackAnimation.Classic
    val effects =
        remember(backdropColor, systemCornerRadius, roundAllCorners) {
            NavDisplayEffects(
                enableCornerClip = true,
                cornerClipRadius = if (roundAllCorners && systemCornerRadius <= 0.dp) 32.dp else systemCornerRadius,
                cornerClipMode = if (roundAllCorners) NavCornerClipMode.All else NavCornerClipMode.Leading,
                dimAmount = 0.5f,
                backdropColor = backdropColor,
                blockInputDuringTransition = false,
            )
        }
    val transition =
        remember(predictiveBackAnimation, predictiveBackExitDirection) {
            appNavTransition(
                animation = predictiveBackAnimation,
                exitDirection = predictiveBackExitDirection,
            )
        }
    val onBack = remember(state) { state::pop }
    val swipeBackDirection =
        when (LocalLayoutDirection.current) {
            LayoutDirection.Rtl -> NavSwipeDirection.RightToLeft
            LayoutDirection.Ltr -> NavSwipeDirection.LeftToRight
        }
    val interceptPredictiveBack =
        predictiveBackAnimation == PredictiveBackAnimation.None && state.backStack.size > 1
    val isMainAtRoot = state.backStack.size == 1 && state.backStack.lastOrNull() is Route.Main

    CompositionLocalProvider(
        LocalPredictiveBackInterceptor provides if (interceptPredictiveBack) onBack else null,
    ) {
        NavDisplay(
            backStack = state.backStack,
            modifier = Modifier.fillMaxSize().background(backdropColor),
            onBack = onBack,
            transition = transition,
            effects = effects,
        ) {
            // ── Core & Utility ───────────────────────────────────────────────────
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
            entry<Route.NotificationSetup>(swipeDismiss = NavSwipeDirection.None) { key ->
                pages.Page(key) {
                    OnboardingScreen(onFinish = state::pop, permissionsOnly = true)
                }
            }
            entry<Route.Main>(swipeDismiss = NavSwipeDirection.None) { key ->
                pages.Page(key) {
                    MainScreen(
                        onOpenUpdate = { nav.push(Route.Update()) },
                        onOpen = state::openDetail,
                        onMore = { section ->
                            when (section) {
                                "cuplix" -> nav.push(Route.Clips())
                                "manra" -> nav.push(Route.ManraList())
                                "news" -> nav.push(Route.AnimeNews())
                                else -> nav.push(Route.Listing(section))
                            }
                        },
                        onFilter = state::openFilter,
                        onOpenCategory = { nav.push(Route.Category()) },
                        onOpenStudio = { nav.push(Route.Studio()) },
                        onOpenYear = { nav.push(Route.Year()) },
                        onOpenType = { nav.push(Route.Type()) },
                        onOpenExploreChar = { nav.push(Route.ExploreChar()) },
                        onOpenUser = { uid, uname, avatar ->
                            nav.push(Route.AnimeinUser(uid, uname, avatar))
                        },
                        onOpenCharTalk = { npcId, npcName, npcImage ->
                            nav.push(Route.ExploreCharTalk(npcId, npcName, npcImage))
                        },
                        onPlay = { epId, title, movieId, epIndex ->
                            state.openPlayer(epId, title, movieId, epIndex)
                        },
                        onPlayCuplix = state::openCuplix,
                        onOpenManra = { nav.push(Route.ManraDetail(it)) },
                        onOpenProfile = state::openSettings,
                        onOpenNotifications = { nav.push(Route.Notifications()) },
                        onOpenGlobalChat = { nav.push(Route.GlobalChat()) },
                        onOpenNobar = state::openNobar,
                        isAtRoot = isMainAtRoot,
                    )
                }
            }
            entry<Route.Notifications>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    NotificationCenterScreen(
                        onBack = state::pop,
                        onOpen = state::openDetail,
                        onOpenGlobalChat = { nav.push(Route.GlobalChat()) },
                    )
                }
            }
            entry<Route.GlobalChat>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    GlobalChatScreen(
                        onBack = state::pop,
                        onOpenDetail = state::openDetail,
                        onOpenProfile = state.openAnimeinProfile,
                        onNeedLogin = state.openAnimeinLogin,
                    )
                }
            }
            entry<Route.Nobar>(swipeDismiss = NavSwipeDirection.None) { key ->
                pages.Page(key) {
                    NobarScreen(
                        onBack = state::pop,
                        onOpenDetail = state::openDetail,
                        onOpenProfile = state.openAnimeinProfile,
                        onNeedLogin = state.openAnimeinLogin,
                    )
                }
            }
            entry<Route.Update>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    UpdateScreen(onBack = state::pop)
                }
            }
            entry<Route.About>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    AboutScreen(
                        onBack = state::pop,
                        onOpenUpdate = { nav.push(Route.Update()) },
                    )
                }
            }
            entry<Route.CrashLogs>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    CrashLogsScreen(onBack = state::pop)
                }
            }
            entry<Route.AdminNotify>(swipeDismiss = NavSwipeDirection.None) { key ->
                pages.Page(key) {
                    AdminNotifyScreen(onBack = state::pop)
                }
            }
            entry<Route.Downloads>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    DownloadsPage(
                        onBack = state::pop,
                        onOpen = state::openDetail,
                        onPlay = { epId, title, movieId, epIndex ->
                            state.openPlayer(epId, title, movieId, epIndex)
                        },
                    )
                }
            }

            // ── Profile & Auth ───────────────────────────────────────────────────
            entry<Route.Login>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    LoginScreen(
                        onBack = state::pop,
                        onLoggedIn = state::pop,
                        onGoogleLogin = { nav.push(Route.GoogleLogin()) },
                    )
                }
            }
            entry<Route.GoogleLogin>(swipeDismiss = NavSwipeDirection.None) { key ->
                pages.Page(key) {
                    GoogleWebLoginScreen(
                        onBack = state::pop,
                        onLoggedIn = nav::closeLogin,
                    )
                }
            }
            entry<Route.Mal>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    MalProfileScreen(
                        onBack = state::pop,
                        onOpenDetail = state::openDetail,
                    )
                }
            }
            entry<Route.AniList>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    AniListProfileScreen(
                        onBack = state::pop,
                        onOpenDetail = state::openDetail,
                    )
                }
            }
            entry<Route.Animein>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    AnimeinProfileScreen(
                        onBack = state::pop,
                        onLogin = state.openAnimeinLogin,
                        onOpenFavorites = { nav.push(Route.AnimeinFavorites()) },
                        onOpenHistory = { nav.push(Route.AnimeinHistory()) },
                        onOpenCuplix = { nav.push(Route.AnimeinCuplix()) },
                        onOpenWaifu = { nav.push(Route.Waifu()) },
                        onOpenGallery = { nav.push(Route.ProfileGallery()) },
                        onOpenMedals = { nav.push(Route.ProfileMedals()) },
                        onOpenLove = { nav.push(Route.ProfileLove()) },
                        onOpenBag = { nav.push(Route.ProfileBag()) },
                        onOpenBattle = { nav.push(Route.ProfileBattle()) },
                        onOpenShop = { nav.push(Route.ProfileShop()) },
                    )
                }
            }
            entry<Route.AnimeinFavorites>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    AnimeinFavoritesScreen(
                        onBack = state::pop,
                        onOpenDetail = state::openDetail,
                    )
                }
            }
            entry<Route.AnimeinHistory>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    AnimeinHistoryScreen(
                        onBack = state::pop,
                        onOpenDetail = state::openDetail,
                        onPlay = { epId, title, movieId, epIndex ->
                            state.openPlayer(epId, title, movieId, epIndex)
                        },
                    )
                }
            }
            entry<Route.AnimeinCuplix>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    AnimeinMyCuplixScreen(
                        onBack = state::pop,
                        onPlayCuplix = state::openCuplix,
                    )
                }
            }
            entry<Route.AnimeinUser>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    AnimeinUserProfileScreen(
                        userId = key.userId,
                        initialUsername = key.username.ifBlank { null },
                        initialAvatar = key.avatar.ifBlank { null },
                        onBack = state::pop,
                        onOpenDetail = state::openDetail,
                        onOpenFavorites = { uid, uname -> nav.push(Route.AnimeinUserFavorites(uid, uname)) },
                        onOpenWaifu = { uid, uname -> nav.push(Route.Waifu(uid, uname)) },
                        onOpenGallery = { uid, uname -> nav.push(Route.ProfileGallery(uid, uname)) },
                        onOpenMedals = { uid, uname -> nav.push(Route.ProfileMedals(uid, uname)) },
                        onOpenPokemon = { uid, uname -> nav.push(Route.ProfileOtherPokemon(uid, uname)) },
                        onNeedLogin = state.openAnimeinLogin,
                    )
                }
            }
            entry<Route.AnimeinUserFavorites>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    AnimeinUserFavoritesScreen(
                        userId = key.userId,
                        username = key.username,
                        onBack = state::pop,
                        onOpenDetail = state::openDetail,
                    )
                }
            }
            entry<Route.Waifu>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    WaifuScreen(
                        userId = key.userId,
                        username = key.username,
                        onBack = state::pop,
                        onOpenCharacterTalk = { npcId, npcName, npcImage ->
                            nav.push(Route.ExploreCharTalk(npcId, npcName, npcImage))
                        },
                    )
                }
            }
            entry<Route.ProfileGallery>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    ProfileGalleryScreen(
                        userId = key.userId,
                        username = key.username,
                        onBack = state::pop,
                        onOpenDetail = state::openDetail,
                    )
                }
            }
            entry<Route.ProfileMedals>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    ProfileMedalsScreen(
                        userId = key.userId,
                        username = key.username,
                        onBack = state::pop,
                    )
                }
            }
            entry<Route.ProfileOtherPokemon>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    ProfileOtherPokemonScreen(
                        userId = key.userId,
                        username = key.username,
                        onBack = state::pop,
                    )
                }
            }
            entry<Route.ProfileLove>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    ProfileLoveScreen(
                        onBack = state::pop,
                        onOpenUser = state.openAnimeinProfile,
                    )
                }
            }
            entry<Route.ProfileBag>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    PokemonBagScreen(
                        onBack = state::pop,
                    )
                }
            }
            entry<Route.ProfileShop>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    PokemonShopScreen(
                        onBack = state::pop,
                    )
                }
            }
            entry<Route.ProfileBattle>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    PokemonBattleScreen(
                        onBack = state::pop,
                        onOpenArena = { roomId, mode ->
                            nav.push(Route.ProfileBattleArena(roomId = roomId, mode = mode))
                        },
                        onOpenCollection = { nav.push(Route.ProfileBattleCollection()) },
                        onOpenBanned = { nav.push(Route.ProfileBattleBanned()) },
                        onOpenRank = { nav.push(Route.ProfileBattleRank()) },
                        onOpenHistory = { nav.push(Route.ProfileBattleHistory()) },
                    )
                }
            }
            entry<Route.ProfileBattleArena>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    PokemonBattleArenaScreen(
                        roomId = key.roomId,
                        mode = key.mode,
                        onBack = state::pop,
                    )
                }
            }
            entry<Route.ProfileBattleCollection>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    PokemonBattleCollectionScreen(
                        onBack = state::pop,
                    )
                }
            }
            entry<Route.ProfileBattleBanned>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    PokemonBattleBannedScreen(
                        onBack = state::pop,
                    )
                }
            }
            entry<Route.ProfileBattleRank>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    PokemonBattleRankScreen(
                        onBack = state::pop,
                        onOpenUser = state.openAnimeinProfile,
                    )
                }
            }
            entry<Route.ProfileBattleHistory>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    PokemonBattleHistoryScreen(
                        onBack = state::pop,
                        onOpenUser = state.openAnimeinProfile,
                    )
                }
            }

            // ── Explore Characters & Manra ───────────────────────────────────────
            entry<Route.ExploreChar>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    CharacterScreen(
                        onBack = state::pop,
                        onOpenTalk = { npcId, npcName, npcImage ->
                            nav.push(Route.ExploreCharTalk(npcId, npcName, npcImage))
                        },
                    )
                }
            }
            entry<Route.ExploreCharTalk>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    ExploreCharTalkScreen(
                        npcId = key.npcId,
                        npcName = key.npcName,
                        npcImage = key.npcImage,
                        onBack = state::pop,
                        onNeedLogin = state.openAnimeinLogin,
                        onOpenUserProfile = { uid, uname -> state.openAnimeinProfile(uid, uname, null) },
                    )
                }
            }
            entry<Route.ManraList>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    ManraListScreen(
                        onBack = state::pop,
                        onOpenDetail = { nav.push(Route.ManraDetail(it)) },
                    )
                }
            }
            entry<Route.AnimeNews>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    AnimeNewsScreen(
                        onBack = state::pop,
                    )
                }
            }
            entry<Route.ManraDetail>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    ManraDetailScreen(
                        manraId = key.manraId,
                        onBack = state::pop,
                        onNeedLogin = state.openAnimeinLogin,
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
                        onBack = state::pop,
                        onNeedLogin = state.openAnimeinLogin,
                        onOpenUserProfile = { uid, uname -> state.openAnimeinProfile(uid, uname, null) },
                    )
                }
            }
            entry<Route.ManraCast>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    ManraCastScreen(
                        castId = key.castId,
                        initialNpcId = key.npcId,
                        initialName = key.castName,
                        initialImage = key.castImage,
                        onBack = state::pop,
                        onNeedLogin = state.openAnimeinLogin,
                        onOpenUserProfile = { uid, uname -> state.openAnimeinProfile(uid, uname, null) },
                    )
                }
            }

            // ── Catalog, Detail & Discussions ────────────────────────────────────
            entry<Route.Category>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    CategoryScreen(onBack = state::pop, onFilter = state::openFilter)
                }
            }
            entry<Route.Studio>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    StudioScreen(onBack = state::pop, onFilter = state::openFilter)
                }
            }
            entry<Route.Year>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    YearScreen(onBack = state::pop, onFilter = state::openFilter)
                }
            }
            entry<Route.Type>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    TypeScreen(onBack = state::pop, onFilter = state::openFilter)
                }
            }
            entry<Route.Listing>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    ListScreen(
                        key = key.key,
                        onBack = state::pop,
                        onOpen = state::openDetail,
                        onPlay = { epId, title, movieId, epIndex ->
                            state.openPlayer(epId, title, movieId, epIndex)
                        },
                    )
                }
            }
            entry<Route.Filter>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    FilterListScreen(
                        kind = key.kind,
                        id = key.id,
                        title = key.title.ifBlank { key.id },
                        onBack = state::pop,
                        onOpen = state::openDetail,
                    )
                }
            }
            entry<Route.Detail>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    DetailScreen(
                        id = key.id,
                        onBack = state::pop,
                        onOpen = state::openDetail,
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
                        onNeedLogin = state.openAnimeinLogin,
                        onPlay = { epId, title, movieId, epIndex ->
                            state.openPlayer(epId, title, movieId, epIndex)
                        },
                    )
                }
            }
            entry<Route.PosterGallery>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    PosterGalleryScreen(
                        movieId = key.id,
                        movieTitle = key.title.ifBlank { null },
                        currentPosterUrl = key.currentImage.ifBlank { null },
                        onBack = state::pop,
                        onNeedLogin = state.openAnimeinLogin,
                        onOpenProfile = state.openAnimeinProfile,
                    )
                }
            }
            entry<Route.CoverGallery>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    CoverGalleryScreen(
                        movieId = key.id,
                        movieTitle = key.title.ifBlank { null },
                        currentCoverUrl = key.currentImage.ifBlank { null },
                        onBack = state::pop,
                        onNeedLogin = state.openAnimeinLogin,
                        onOpenProfile = state.openAnimeinProfile,
                    )
                }
            }
            entry<Route.MovieCuplix>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    MovieCuplixScreen(
                        movieId = key.id,
                        movieTitle = key.title.ifBlank { null },
                        onBack = state::pop,
                        onPlay = state::openCuplix,
                        onOpenProfile = state.openAnimeinProfile,
                    )
                }
            }
            entry<Route.MovieContributors>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    MovieContributorScreen(
                        movieId = key.id,
                        movieTitle = key.title.ifBlank { null },
                        onBack = state::pop,
                        onOpenProfile = state.openAnimeinProfile,
                    )
                }
            }
            entry<Route.MovieEditInfo>(swipeDismiss = NavSwipeDirection.None) { key ->
                pages.Page(key) {
                    MovieEditInfoScreen(
                        movieId = key.id,
                        movieTitle = key.title.ifBlank { null },
                        onBack = state::pop,
                    )
                }
            }
            entry<Route.Discussion>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    DiscussionScreen(
                        movieId = key.id,
                        movieTitle = key.title.ifBlank { null },
                        targetCommentId = key.commentId.ifBlank { null },
                        onBack = state::pop,
                        onNeedLogin = state.openAnimeinLogin,
                        onOpenProfile = state.openAnimeinProfile,
                    )
                }
            }
            entry<Route.EpisodeComment>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    DiscussionScreen(
                        movieId = key.id,
                        movieTitle = key.title.ifBlank { null },
                        scope = DiscussionScope.Episode,
                        targetCommentId = key.commentId.ifBlank { null },
                        targetParentId = key.parentId.ifBlank { null },
                        onBack = state::pop,
                        onNeedLogin = state.openAnimeinLogin,
                        onOpenProfile = state.openAnimeinProfile,
                    )
                }
            }

            // ── Cuplix ───────────────────────────────────────────────────────────
            entry<Route.Clips>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    CuplixAllScreen(
                        onBack = state::pop,
                        onPlay = state::openCuplix,
                        onOpenSaved = { nav.push(Route.ClipsSaved()) },
                        onOpenHistory = { nav.push(Route.ClipsHistory()) },
                    )
                }
            }
            entry<Route.ClipsSaved>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    CuplixSavedScreen(
                        onBack = state::pop,
                        onPlay = state::openCuplix,
                    )
                }
            }
            entry<Route.ClipsHistory>(swipeDismiss = swipeBackDirection) { key ->
                pages.Page(key) {
                    CuplixHistoryScreen(
                        onBack = state::pop,
                        onPlay = state::openCuplix,
                    )
                }
            }
            entry<Route.Cuplix>(swipeDismiss = NavSwipeDirection.None) { key ->
                pages.Page(key) {
                    CuplixShortsScreen(
                        startClipId = key.clipId,
                        onBack = state::pop,
                        onOpenAnime = state::openDetail,
                        onPlayEpisode = { clip ->
                            state.pop()
                            state.openPlayer(
                                epId = clip.id_episode.orEmpty(),
                                title = clip.anime.orEmpty(),
                                movieId = clip.id_movie?.takeIf { it.isNotBlank() },
                                epIndex = clip.episode.toEpisodeIndex(),
                                startAtMs = clip.clipStartTimeMs(),
                            )
                        },
                        onNeedLogin = state.openAnimeinLogin,
                    )
                }
            }
        }
    }
}
