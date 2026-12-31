@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.uwu.animex.ui.detail

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.core.notification.needsNotificationSetup
import com.uwu.animex.core.storage.PrefKeys
import com.uwu.animex.data.anilist.AniList
import com.uwu.animex.data.anilist.AniListLibrary
import com.uwu.animex.data.api.TitleNoise
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.local.Bookmarks
import com.uwu.animex.data.local.EpisodeAlerts
import com.uwu.animex.data.local.WatchStatus
import com.uwu.animex.data.local.statusOf
import com.uwu.animex.data.mal.Mal
import com.uwu.animex.data.mal.MalLibrary
import com.uwu.animex.data.tracker.SyncSource
import com.uwu.animex.data.tracker.SyncSourcePref
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.sync.SyncResult
import com.uwu.animex.sync.SyncWatchType
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedNavIcon
import com.uwu.animex.ui.common.AppBadgedBox
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.DetailActionButton
import com.uwu.animex.ui.common.DetailPlaceholder
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingTabBarHeight
import com.uwu.animex.ui.common.FloatingTabBarMargin
import com.uwu.animex.ui.common.FloatingTabBarOverlay
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalMiniPlayerInset
import com.uwu.animex.ui.common.OptionSelectionSheet
import com.uwu.animex.ui.common.ScrollEdgeButtons
import com.uwu.animex.ui.common.UiState
import com.uwu.animex.ui.common.UiStateContent
import com.uwu.animex.ui.common.floatingTabBarSpace
import com.uwu.animex.ui.common.floatingTopBarSpace
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.icon
import com.uwu.animex.ui.common.isListScrollingUp
import com.uwu.animex.ui.common.label
import com.uwu.animex.ui.common.rememberHapticAction
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.common.stableNavBarBottomPadding
import com.uwu.animex.ui.common.stableStatusBarTopPadding
import com.uwu.animex.ui.navigation.LocalIsTopNavEntry
import com.uwu.animex.ui.navigation.NotificationRouter
import com.uwu.animex.ui.navigation.rememberMainPagerState
import com.uwu.animex.ui.theme.GlassStyle
import com.uwu.animex.ui.theme.LocalWindowLayoutInfo
import com.uwu.animex.ui.theme.barGlass
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.theme.resolveGlassStyle
import com.uwu.animex.ui.tracker.TrackerEditSheet
import com.uwu.animex.ui.viewmodel.DetailViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.ArrowLeft
import io.github.wolfeleo2.solaricons.lineduotone.Bell
import io.github.wolfeleo2.solaricons.lineduotone.Bookmark
import io.github.wolfeleo2.solaricons.lineduotone.CloseCircle
import io.github.wolfeleo2.solaricons.lineduotone.Dialog2
import io.github.wolfeleo2.solaricons.lineduotone.Heart
import io.github.wolfeleo2.solaricons.lineduotone.InfoCircle
import io.github.wolfeleo2.solaricons.lineduotone.Layers
import io.github.wolfeleo2.solaricons.lineduotone.Magnifier
import io.github.wolfeleo2.solaricons.lineduotone.PenNewSquare
import io.github.wolfeleo2.solaricons.lineduotone.Repeat
import io.github.wolfeleo2.solaricons.lineduotone.Share
import io.github.wolfeleo2.solaricons.lineduotone.UsersGroupRounded
import io.github.wolfeleo2.solaricons.lineduotone.VideoLibrary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import io.github.wolfeleo2.solaricons.boldduotone.Bell as BellBold
import io.github.wolfeleo2.solaricons.boldduotone.Heart as HeartBold
import io.github.wolfeleo2.solaricons.boldduotone.InfoCircle as InfoCircleBold
import io.github.wolfeleo2.solaricons.boldduotone.Layers as LayersBold
import io.github.wolfeleo2.solaricons.boldduotone.UsersGroupRounded as UsersGroupRoundedBold
import io.github.wolfeleo2.solaricons.boldduotone.VideoLibrary as VideoLibraryBold

internal data class DetailTab(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    val index: Int,
)

@Composable
fun DetailScreen(
    id: String,
    onBack: () -> Unit,
    onOpen: (String) -> Unit = {},
    onOpenDiscussion: (movieId: String, title: String?) -> Unit = { _, _ -> },
    onOpenEpisodeComment: (episodeId: String, title: String?) -> Unit = { _, _ -> },
    onOpenPosterGallery: (movieId: String, title: String?, image: String?) -> Unit = { _, _, _ -> },
    onOpenCoverGallery: (movieId: String, title: String?, image: String?) -> Unit = { _, _, _ -> },
    onOpenMovieCuplix: (movieId: String, title: String?) -> Unit = { _, _ -> },
    onOpenMovieContributors: (movieId: String, title: String?) -> Unit = { _, _ -> },
    onOpenMovieEditInfo: (movieId: String, title: String?) -> Unit = { _, _ -> },
    onNeedLogin: () -> Unit = {},
    onPlay: (episodeId: String, title: String, movieId: String?, epIndex: String?) -> Unit,
    viewModel: DetailViewModel = viewModel(factory = DetailViewModel.factory(id), key = id),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val payload = (state as? UiState.Ready)?.value
    val movie = payload?.movie
    val seasons = payload?.seasons.orEmpty()
    val movieId = movie?.id ?: id
    val malLoggedIn by Mal.loggedIn.collectAsStateWithLifecycle()
    val aniLoggedIn by AniList.loggedIn.collectAsStateWithLifecycle()
    val animeinLoggedIn by UserSession.loggedIn.collectAsStateWithLifecycle()
    val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
    val sourcePref by SyncSourcePref.source.collectAsStateWithLifecycle()
    val source = SyncSourcePref.effective(sourcePref, malLoggedIn, aniLoggedIn)
    val loggedIn = source != SyncSource.LOCAL
    val bookmarks by Bookmarks.entries.collectAsStateWithLifecycle()
    val malLibItems by MalLibrary.items.collectAsStateWithLifecycle()
    val aniLibItems by AniListLibrary.items.collectAsStateWithLifecycle()
    val malLinkMap by Mal.links.collectAsStateWithLifecycle()
    val aniLinkMap by AniList.links.collectAsStateWithLifecycle()
    val aniFavorites by AniList.favorites.collectAsStateWithLifecycle()
    val animeinFavoriteCache by UserApi.favoriteCache.collectAsStateWithLifecycle()

    var favOverride by remember(id) { mutableStateOf<Boolean?>(null) }
    val animeinFavOverride by viewModel.animeinFavOverride.collectAsStateWithLifecycle()
    var favBusy by remember(id) { mutableStateOf(false) }
    var wasAnimeinLoggedIn by remember(id) { mutableStateOf(animeinLoggedIn) }
    LaunchedEffect(animeinLoggedIn) {
        if (wasAnimeinLoggedIn != animeinLoggedIn) {
            viewModel.clearAnimeinFavoriteOverride()
            viewModel.refresh()
        }
        wasAnimeinLoggedIn = animeinLoggedIn
    }
    LaunchedEffect(source) {
        if (source == SyncSource.ANILIST) {
            val _ = runCatching { AniList.refreshFavorites() }
        }
    }
    val malItems = if (source == SyncSource.ANILIST) aniLibItems else malLibItems
    val malLinks = if (source == SyncSource.ANILIST) aniLinkMap else malLinkMap
    var malPreloaded by remember(id, source) { mutableStateOf<SyncResult?>(null) }
    var preloadSettled by remember(id, source) { mutableStateOf(false) }
    val titleMatch =
        remember(loggedIn, malItems, movie?.title) {
            if (!loggedIn) return@remember null

            fun norm(t: String?) = t.orEmpty().lowercase().filter { it.isLetterOrDigit() }
            val raw = movie?.title ?: return@remember null
            val clean =
                raw
                    .replace(TitleNoise.parenBracket, " ")
                    .replace(TitleNoise.subIndo, " ")
            val keys = setOf(norm(raw), norm(clean)).filter { it.length >= 3 }
            if (keys.isEmpty()) return@remember null
            malItems.firstOrNull { item -> (listOf(item.name) + item.synonyms).any { norm(it) in keys } }
        }
    var showStatusSheet by remember(id) { mutableStateOf(false) }
    var preloadTick by remember(id) { mutableIntStateOf(0) }
    var statusRefreshing by remember(id, source) { mutableStateOf(false) }
    var lastStatus by remember(id, source) { mutableStateOf<WatchStatus?>(null) }
    var lastRewatching by remember(id, source) { mutableStateOf(false) }

    val detailTabs =
        remember {
            listOf(
                DetailTab(
                    "Info",
                    SolarIcons.LineDuotone.InfoCircle.imageVector,
                    SolarIcons.BoldDuotone.InfoCircleBold.imageVector,
                    0,
                ),
                DetailTab(
                    AppStrings.get(R.string.str_episode),
                    SolarIcons.LineDuotone.VideoLibrary.imageVector,
                    SolarIcons.BoldDuotone.VideoLibraryBold.imageVector,
                    1,
                ),
                DetailTab(
                    AppStrings.get(R.string.str_season),
                    SolarIcons.LineDuotone.Layers.imageVector,
                    SolarIcons.BoldDuotone.LayersBold.imageVector,
                    2,
                ),
                DetailTab(
                    AppStrings.get(R.string.str_characters),
                    SolarIcons.LineDuotone.UsersGroupRounded.imageVector,
                    SolarIcons.BoldDuotone.UsersGroupRoundedBold.imageVector,
                    3,
                ),
            )
        }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { detailTabs.size })
    val mainPagerState = rememberMainPagerState(pagerState)
    val currentPage = mainPagerState.pagerState.currentPage
    LaunchedEffect(currentPage) {
        mainPagerState.syncPage()
    }
    LaunchedEffect(id) {
        if (pagerState.currentPage != 0) {
            pagerState.scrollToPage(0)
            mainPagerState.syncPage()
        }
    }
    val tab = mainPagerState.selectedPage
    var episodeCount by remember(id) { mutableIntStateOf(0) }
    var unwatchedCount by remember(id) { mutableIntStateOf(0) }
    val ctx = LocalContext.current
    val sortPrefs = remember { ctx.getSharedPreferences(PrefKeys.EpisodeSort.FILE, Context.MODE_PRIVATE) }
    var episodeSort by remember(id) {
        mutableStateOf(
            runCatching {
                EpisodeSort.valueOf(sortPrefs.getString(id, null) ?: "Newest")
            }.getOrDefault(EpisodeSort.Newest),
        )
    }

    fun setSort(s: EpisodeSort) {
        episodeSort = s
        sortPrefs.edit().putString(id, s.name).apply()
    }
    var showSortSheet by remember(id) { mutableStateOf(false) }
    var episodeSearchExpanded by rememberSaveable(id) { mutableStateOf(false) }
    val episodeQueryState = rememberTextFieldState()
    var episodeQuery by rememberSaveable(id) { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val searchExpandHaptic = rememberHapticAction()
    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    val statusBarTop = stableStatusBarTopPadding()

    LaunchedEffect(episodeSearchExpanded) {
        if (episodeSearchExpanded) {
            searchExpandHaptic()
        }
    }
    LaunchedEffect(episodeQueryState) {
        snapshotFlow { episodeQueryState.text.toString() }.collect { episodeQuery = it }
    }

    fun closeEpisodeSearch() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        episodeQueryState.clearText()
        episodeQuery = ""
        episodeSearchExpanded = false
    }

    fun clearEpisodeSearch() {
        episodeQueryState.clearText()
        episodeQuery = ""
    }
    val alerts by EpisodeAlerts.alerts.collectAsStateWithLifecycle()

    LaunchedEffect(episodeCount, alerts) {
        val alert = alerts[movieId] ?: alerts[id] ?: return@LaunchedEffect
        if (episodeCount > alert.lastEpisode) {
            EpisodeAlerts.setLastEpisode(ctx, alert.movieId, episodeCount)
        }
    }
    val snackbar = remember { SnackbarHostState() }
    val snackScope = rememberCoroutineScope()
    val infoState = rememberLazyListState()
    val episodeState = rememberLazyListState()
    val seasonState = rememberLazyListState()
    val characterState = rememberLazyListState()
    val infoUp = isListScrollingUp(infoState)
    val episodeUp = isListScrollingUp(episodeState)
    val seasonUp = isListScrollingUp(seasonState)
    val characterUp = isListScrollingUp(characterState)

    val isWaitingStatus =
        remember(movie?.status) {
            val s = movie?.status?.lowercase().orEmpty()
            s.contains("waiting") ||
                s.contains("upcoming") ||
                s.contains("belum") ||
                s.contains("soon") ||
                s.contains("not yet") ||
                s == "tba" ||
                s.contains("akan datang")
        }
    val fabExpanded =
        when (tab) {
            0 -> infoUp
            1 -> episodeUp
            2 -> seasonUp
            else -> characterUp
        }

    LaunchedEffect(movie?.id, source, preloadTick) {
        val m = movie ?: return@LaunchedEffect
        if (source == SyncSource.LOCAL) {
            statusRefreshing = false
            return@LaunchedEffect
        }
        if (showStatusSheet) return@LaunchedEffect
        val withId = m.copy(id = movieId)
        try {
            if (source == SyncSource.ANILIST) {
                AniList.preload(withId, force = preloadTick > 0)
                malPreloaded = AniList.preloaded(movieId)
            } else {
                Mal.preload(withId)
                malPreloaded = Mal.preloaded(movieId)
            }
            preloadSettled = true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            preloadSettled = true
        } finally {
            statusRefreshing = false
        }
    }

    val malId = if (loggedIn) malLinks[movieId] ?: malPreloaded?.id?.toIntOrNull() else null
    val libItem =
        malId?.let { mid -> malItems.firstOrNull { it.syncId == mid.toString() } }
            ?: titleMatch
    val malKnown = libItem != null || malPreloaded != null
    val statusKnown = !loggedIn || malKnown || preloadSettled
    val computedStatus =
        when {
            !statusKnown -> null
            loggedIn && malKnown -> (libItem?.status ?: malPreloaded?.myStatus?.status)?.toWatchStatus()
            else -> bookmarks.statusOf(movieId)
        }
    val computedRewatching =
        statusKnown &&
            loggedIn &&
            malKnown &&
            (libItem?.rewatching ?: malPreloaded?.myStatus?.isRewatching) == true
    val syncedWatched: Int? =
        when {
            !loggedIn || !malKnown -> null
            (libItem?.status ?: malPreloaded?.myStatus?.status) == SyncWatchType.COMPLETED -> Int.MAX_VALUE
            else -> libItem?.episodesCompleted ?: malPreloaded?.myStatus?.watchedEpisodes
        }
    val badgeStatus: WatchStatus? =
        when {
            !statusKnown -> null
            loggedIn -> if (malKnown) computedStatus else null
            else -> bookmarks.statusOf(movieId)
        }
    val episodeBadge =
        if (badgeStatus == WatchStatus.WATCHING || badgeStatus == WatchStatus.PLAN_TO_WATCH) unwatchedCount else 0

    val landscape = LocalWindowLayoutInfo.current.useNavigationRail
    val isTopEntry = LocalIsTopNavEntry.current
    val tabBackEventState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = tabBackEventState,
        isBackEnabled = isTopEntry && !episodeSearchExpanded && tab != 0,
        onBackCompleted = { mainPagerState.animateToPage(0) },
    )
    BackHandler(enabled = isTopEntry && episodeSearchExpanded) {
        closeEpisodeSearch()
    }

    Row(Modifier.fillMaxSize()) {
        if (landscape && state !is UiState.Error) {
            NavigationRail(containerColor = Color.Transparent) {
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    detailTabs.forEach { (label, icon, selectedIcon, index) ->
                        NavigationRailItem(
                            selected = tab == index,
                            onClick = hapticClick { if (state is UiState.Ready) mainPagerState.animateToPage(index) },
                            icon = {
                                TabBadge(if (index == 1) episodeBadge else 0) {
                                    AnimatedNavIcon(tab == index, icon, label, selectedIcon = selectedIcon)
                                }
                            },
                            label = { Text(label) },
                        )
                    }
                }
            }
        }
        val backdrop = rememberBlurBackdrop()
        val showBar = state !is UiState.Error && !landscape
        val topBarSpace = floatingTopBarSpace()
        val navBottom = stableNavBarBottomPadding()
        val contentPad =
            PaddingValues(
                top = topBarSpace,
                bottom = if (showBar) floatingTabBarSpace() + 8.dp else navBottom,
            )
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(screenContainerColor()),
        ) {
            BlurContentBox(contentPad, backdrop) {
                ExpressivePullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = { viewModel.refreshAll() },
                    errors = viewModel.refreshError,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    UiStateContent(
                        state = state,
                        onRetry = { viewModel.refresh() },
                        loading = { DetailPlaceholder() },
                    ) { payload ->
                        EpisodeListContent(
                            id = id,
                            movie = payload.movie,
                            seasons = seasons,
                            initialEpisodes = payload.episodes,
                            initialFirstEpisode = payload.firstEpisode,
                            initialScores = payload.scores,
                            initialTrailers = payload.trailers,
                            viewModel = viewModel,
                            modifier = Modifier,
                            snackbar = snackbar,
                            tab = tab,
                            pagerState = mainPagerState.pagerState,
                            isWaitingStatus = isWaitingStatus,
                            infoState = infoState,
                            episodeState = episodeState,
                            seasonState = seasonState,
                            characterState = characterState,
                            episodeSort = episodeSort,
                            onEpisodeSortChange = { setSort(it) },
                            episodeSearchExpanded = episodeSearchExpanded,
                            episodeQuery = episodeQuery,
                            onCloseEpisodeSearch = { closeEpisodeSearch() },
                            onEpisodeCount = { episodeCount = it },
                            onUnwatchedCount = { unwatchedCount = it },
                            syncedWatched = syncedWatched,
                            onOpen = onOpen,
                            onOpenEpisodeComment = onOpenEpisodeComment,
                            onOpenPosterGallery = {
                                val m = payload.movie
                                onOpenPosterGallery(m?.id ?: id, m?.title, m?.image_poster)
                            },
                            onOpenCoverGallery = {
                                val m = payload.movie
                                onOpenCoverGallery(m?.id ?: id, m?.title, m?.image_cover ?: m?.image_poster)
                            },
                            onOpenMovieCuplix = {
                                val m = payload.movie
                                onOpenMovieCuplix(m?.id ?: id, m?.title)
                            },
                            onOpenMovieContributors = {
                                val m = payload.movie
                                onOpenMovieContributors(m?.id ?: id, m?.title)
                            },
                            onPlay = onPlay,
                        )
                    }
                }
            }
            if (!episodeSearchExpanded) {
                ScrollEdgeButtons(
                    listState =
                        when (tab) {
                            0 -> infoState
                            1 -> episodeState
                            2 -> seasonState
                            else -> characterState
                        },
                    backdrop = backdrop,
                    bottomPadding = 96.dp + LocalBottomInset.current,
                )
            }
            if (showBar) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = !episodeSearchExpanded,
                    enter =
                        fadeIn(tween(200, delayMillis = 60, easing = LinearOutSlowInEasing)) +
                            slideInVertically(tween(260, easing = AppMotion.EaseOutQuint)) { it / 3 },
                    exit =
                        fadeOut(tween(120, easing = FastOutLinearInEasing)) +
                            slideOutVertically(tween(180, easing = FastOutLinearInEasing)) { it / 3 },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(Modifier.fillMaxSize()) {
                        FloatingTabBarOverlay(
                            items = detailTabs,
                            selectedIndex = { tab },
                            onSelected = { if (state is UiState.Ready) mainPagerState.animateToPage(it) },
                            backdrop = backdrop,
                            label = { it.label },
                            icon = { item, i ->
                                TabBadge(if (i == 1) episodeBadge else 0) {
                                    AnimatedNavIcon(tab == i, item.icon, item.label, selectedIcon = item.selectedIcon)
                                }
                            },
                        )
                    }
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = !episodeSearchExpanded,
                enter =
                    fadeIn(tween(200, delayMillis = 80, easing = LinearOutSlowInEasing)) +
                        scaleIn(tween(260, easing = AppMotion.EaseOutQuint), initialScale = 0.94f),
                exit =
                    fadeOut(tween(120, easing = FastOutLinearInEasing)) +
                        scaleOut(tween(180, easing = FastOutLinearInEasing), targetScale = 0.94f),
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                FloatingTopBar(
                    backdrop = backdrop,
                    onBack = onBack,
                    actions = {
                        val ready = movie != null
                        val alertKey =
                            when {
                                alerts.containsKey(movieId) -> movieId
                                alerts.containsKey(id) -> id
                                else -> null
                            }
                        val alertOn = alertKey != null
                        DetailActionButton(
                            enabled = ready,
                            onClick = hapticClick { if (movie != null) shareAnime(ctx, movie) },
                        ) {
                            Icon(
                                SolarIcons.LineDuotone.Share.imageVector,
                                contentDescription = AppStrings.get(R.string.str_share),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (animeinAccountEnabled) {
                            DetailActionButton(
                                enabled = ready,
                                onClick = hapticClick {
                                    if (movie != null) onOpenDiscussion(movieId, movie.title)
                                },
                            ) {
                                Icon(
                                    SolarIcons.LineDuotone.Dialog2.imageVector,
                                    contentDescription = AppStrings.get(R.string.str_discussions),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        DetailActionButton(
                            enabled = ready,
                            onClick = hapticClick {
                                if (movie == null) return@hapticClick
                                if (alertOn) {
                                    EpisodeAlerts.disable(alertKey)
                                    snackbar.show(
                                        snackScope,
                                        AppStrings.get(R.string.str_new_episode_alerts_turned_off),
                                    )
                                } else {
                                    EpisodeAlerts.enable(movie.copy(id = movieId), episodeCount)
                                    if (needsNotificationSetup(ctx)) NotificationRouter.pendingOpenSetup.value = true
                                    snackbar.show(snackScope, AppStrings.get(R.string.str_you_ll_be_notified_when_a))
                                }
                            },
                        ) {
                            Icon(
                                if (alertOn) SolarIcons.BoldDuotone.BellBold.imageVector else SolarIcons.LineDuotone.Bell.imageVector,
                                contentDescription =
                                    if (alertOn) {
                                        AppStrings.get(
                                            R.string.str_turn_off_new_episode_alerts,
                                        )
                                    } else {
                                        AppStrings.get(R.string.str_new_episode_alerts)
                                    },
                                tint =
                                    if (alertOn) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                            )
                        }
                        val aniFavId = aniLinkMap[movieId]
                        val aniFav = aniFavId != null && aniFavorites.any { it.id == aniFavId }
                        val cachedAnimeinFav =
                            if (animeinLoggedIn) {
                                animeinFavoriteCache[movieId] ?: animeinFavoriteCache[id]
                            } else {
                                null
                            }
                        val animeinFav = animeinFavOverride ?: payload?.isFav ?: (cachedAnimeinFav == true)
                        val fav =
                            favOverride ?: when {
                                source == SyncSource.ANILIST && aniFavId != null -> aniFav
                                source == SyncSource.ANILIST && animeinAccountEnabled -> animeinFav
                                source == SyncSource.ANILIST -> aniFav
                                else -> animeinFav
                            }
                        if (source == SyncSource.ANILIST || animeinAccountEnabled) {
                            DetailActionButton(
                                enabled = ready && !favBusy,
                                onClick = hapticClick {
                                    if (movie == null) return@hapticClick
                                    if (source != SyncSource.ANILIST && !UserSession.isLoggedIn()) {
                                        onNeedLogin()
                                        return@hapticClick
                                    }
                                    val withId = movie.copy(id = movieId)
                                    val target = !fav
                                    favBusy = true
                                    favOverride = target
                                    snackScope.launch {
                                        try {
                                            if (source == SyncSource.ANILIST) {
                                                val (aniRes, animeinRes) =
                                                    coroutineScope {
                                                        val aniJob =
                                                            async {
                                                                runSuspendCatching {
                                                                    AniList.setFavorite(withId, target)
                                                                }
                                                            }
                                                        val animeinJob =
                                                            if (animeinAccountEnabled && UserSession.isLoggedIn()) {
                                                                async {
                                                                    runSuspendCatching {
                                                                        UserApi.setFavorite(movieId, target)
                                                                    }
                                                                }
                                                            } else {
                                                                null
                                                            }
                                                        aniJob.await() to animeinJob?.await()
                                                    }
                                                if (animeinRes?.isSuccess == true) {
                                                    viewModel.setAnimeinFavorite(target)
                                                }
                                                val aniErr = aniRes.exceptionOrNull()
                                                val animeinErr = animeinRes?.exceptionOrNull()
                                                if (aniErr != null) {
                                                    snackbar.show(
                                                        snackScope,
                                                        AppStrings.get(
                                                            R.string.fmt_failed_to_update_favorite_on_anilist,
                                                            aniErr.toUserMessage(),
                                                        ),
                                                    )
                                                } else if (animeinErr != null) {
                                                    snackbar.show(
                                                        snackScope,
                                                        AppStrings.get(
                                                            R.string.fmt_failed_to_update_favorite,
                                                            animeinErr.toUserMessage(),
                                                        ),
                                                    )
                                                }
                                            } else {
                                                UserApi.setFavorite(movieId, target)
                                                viewModel.setAnimeinFavorite(target)
                                            }
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            snackbar.show(
                                                snackScope,
                                                AppStrings.get(
                                                    R.string.fmt_failed_to_update_favorite,
                                                    e.toUserMessage(),
                                                ),
                                            )
                                        } finally {
                                            favOverride = null
                                            favBusy = false
                                        }
                                    }
                                },
                            ) {
                                val motion = MaterialTheme.motionScheme
                                AnimatedContent(
                                    targetState = fav,
                                    transitionSpec = { AppMotion.crossfade(motion) },
                                    label = "detail-fav-icon",
                                ) { f ->
                                    Icon(
                                        if (f) SolarIcons.BoldDuotone.HeartBold.imageVector else SolarIcons.LineDuotone.Heart.imageVector,
                                        contentDescription =
                                            if (f) {
                                                AppStrings.get(
                                                    R.string.str_remove_from_favorites,
                                                )
                                            } else {
                                                AppStrings.get(R.string.str_add_to_favorites)
                                            },
                                        tint =
                                            if (f) {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                    )
                                }
                            }
                        }
                    },
                )
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = episodeSearchExpanded,
                enter =
                    fadeIn(tween(200, delayMillis = 50, easing = LinearOutSlowInEasing)) +
                        scaleIn(tween(260, easing = AppMotion.EaseOutQuint), initialScale = 0.94f),
                exit =
                    fadeOut(tween(120, easing = FastOutLinearInEasing)) +
                        scaleOut(tween(180, easing = FastOutLinearInEasing), targetScale = 0.94f),
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(top = if (landscape) 8.dp else statusBarTop + 8.dp)
                        .padding(horizontal = 16.dp),
            ) {
                val searchFocusRequester = remember { FocusRequester() }
                val searchGlassStyle =
                    if (landscape) GlassStyle.Flat else resolveGlassStyle(backdrop, appearance.barEffect)
                val searchSubmitHaptic = rememberHapticAction()
                LaunchedEffect(Unit) {
                    searchFocusRequester.requestFocus()
                    keyboardController?.show()
                }
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .barGlass(
                                style = searchGlassStyle,
                                backdrop = if (landscape) null else backdrop,
                                shape = CircleShape,
                                container = MaterialTheme.colorScheme.surfaceContainer,
                                drawFlatBackground = true,
                            ).clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                searchFocusRequester.requestFocus()
                                keyboardController?.show()
                            }.padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = hapticClick { closeEpisodeSearch() },
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            SolarIcons.LineDuotone.ArrowLeft.imageVector,
                            contentDescription = AppStrings.get(R.string.str_back),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    BasicTextField(
                        state = episodeQueryState,
                        modifier =
                            Modifier
                                .weight(1f)
                                .padding(start = 4.dp, end = if (episodeQuery.isNotEmpty()) 4.dp else 12.dp)
                                .focusRequester(searchFocusRequester),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        keyboardOptions =
                            KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Search,
                            ),
                        onKeyboardAction = {
                            searchSubmitHaptic()
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                        },
                        lineLimits = TextFieldLineLimits.SingleLine,
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        decorator = { innerTextField ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (episodeQueryState.text.isEmpty()) {
                                    Text(
                                        AppStrings.get(R.string.str_search_episode_hint),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                innerTextField()
                            }
                        },
                    )
                    if (episodeQuery.isNotEmpty()) {
                        IconButton(
                            onClick = hapticClick { clearEpisodeSearch() },
                            shapes = IconButtonDefaults.shapes(),
                        ) {
                            Icon(
                                SolarIcons.LineDuotone.CloseCircle.imageVector,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = movie != null && !episodeSearchExpanded && (tab == 0 || (!isWaitingStatus && tab == 1)),
                enter = AppMotion.popEnter(),
                exit = AppMotion.popExit(),
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = navBottom + 16.dp),
            ) {
                if (movie != null) {
                    SideEffect {
                        if (!statusRefreshing) {
                            lastStatus = computedStatus
                            lastRewatching = computedRewatching
                        }
                    }
                    val status = if (statusRefreshing) lastStatus else computedStatus
                    val rewatching = if (statusRefreshing) lastRewatching else computedRewatching
                    Column(
                        modifier =
                            Modifier.padding(
                                bottom =
                                    (if (!landscape) FloatingTabBarHeight + FloatingTabBarMargin else 0.dp) +
                                        LocalMiniPlayerInset.current,
                            ),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (!isWaitingStatus && tab == 1) {
                            SmallFloatingActionButton(
                                onClick = hapticClick { showSortSheet = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.padding(end = 4.dp),
                            ) {
                                Icon(
                                    episodeSort.icon,
                                    contentDescription = null,
                                )
                            }
                        }
                        if (animeinAccountEnabled && tab == 0) {
                            SmallFloatingActionButton(
                                onClick =
                                    hapticClick {
                                        if (animeinLoggedIn) {
                                            onOpenMovieEditInfo(movieId, movie.title)
                                        } else {
                                            snackbar.show(
                                                snackScope,
                                                AppStrings.get(R.string.str_login_required_to_edit_info),
                                            )
                                            onNeedLogin()
                                        }
                                    },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.padding(end = 4.dp),
                            ) {
                                Icon(
                                    SolarIcons.LineDuotone.PenNewSquare.imageVector,
                                    contentDescription = AppStrings.get(R.string.str_edit_anime_info),
                                )
                            }
                        }
                        if (tab == 0) {
                            ExtendedFloatingActionButton(
                                onClick = hapticClick { showStatusSheet = true },
                                expanded = fabExpanded,
                                shape = RoundedCornerShape(16.dp),
                                icon = {
                                    val motion = MaterialTheme.motionScheme
                                    AnimatedContent(
                                        targetState = status to rewatching,
                                        transitionSpec = { AppMotion.crossfade(motion) },
                                        label = "fab-status-icon",
                                    ) { (s, rw) ->
                                        Icon(
                                            if (rw) {
                                                SolarIcons.LineDuotone.Repeat.imageVector
                                            } else {
                                                s?.icon
                                                    ?: SolarIcons.LineDuotone.Bookmark.imageVector
                                            },
                                            contentDescription = null,
                                        )
                                    }
                                },
                                text = {
                                    val motion = MaterialTheme.motionScheme
                                    AnimatedContent(
                                        targetState = status to rewatching,
                                        transitionSpec = { AppMotion.crossfade(motion) },
                                        label = "fab-status-text",
                                    ) { (s, rw) ->
                                        Text(
                                            if (rw) {
                                                AppStrings.get(R.string.str_rewatching)
                                            } else {
                                                s?.label
                                                    ?: AppStrings.get(R.string.str_set_status)
                                            },
                                        )
                                    }
                                },
                            )
                        }
                        if (!isWaitingStatus && tab == 1) {
                            ExtendedFloatingActionButton(
                                onClick = hapticClick { episodeSearchExpanded = true },
                                expanded = fabExpanded,
                                shape = RoundedCornerShape(16.dp),
                                icon = {
                                    Icon(
                                        SolarIcons.LineDuotone.Magnifier.imageVector,
                                        contentDescription = null,
                                    )
                                },
                                text = { Text(AppStrings.get(R.string.str_search_episode)) },
                            )
                        }
                    }
                }
            }
            FloatingBulletinHost(
                snackbar,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = if (showBar) floatingTabBarSpace() else navBottom),
                backdrop = backdrop,
            )
        }
    }

    if (showSortSheet) {
        OptionSelectionSheet(
            options = EpisodeSort.entries,
            current = episodeSort,
            iconOf = { it.icon },
            labelOf = { it.label },
            onDismiss = { showSortSheet = false },
            onSelect = {
                setSort(it)
                showSortSheet = false
            },
        )
    }

    if (showStatusSheet && movie != null) {
        TrackerEditSheet(
            movie = movie.copy(id = movieId),
            onDismiss = {
                showStatusSheet = false
                statusRefreshing = loggedIn
                malPreloaded = null
                preloadTick++
            },
        )
    }
}

@Composable
private fun TabBadge(
    count: Int,
    content: @Composable () -> Unit,
) {
    AppBadgedBox(count = count) {
        content()
    }
}
