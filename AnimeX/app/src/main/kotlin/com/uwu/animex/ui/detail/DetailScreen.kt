@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.uwu.animex.ui.detail

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.core.storage.PrefKeys
import com.uwu.animex.data.anilist.AniList
import com.uwu.animex.data.anilist.AniListLibrary
import com.uwu.animex.data.api.TitleNoise
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.Bookmarks
import com.uwu.animex.data.local.EpisodeAlerts
import com.uwu.animex.data.local.WatchStatus
import com.uwu.animex.data.local.statusOf
import com.uwu.animex.data.mal.Mal
import com.uwu.animex.data.mal.MalLibrary
import com.uwu.animex.data.tracker.SyncSource
import com.uwu.animex.data.tracker.SyncSourcePref
import com.uwu.animex.data.user.UserApi
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.data.user.AnimeinExtraApi
import com.uwu.animex.data.user.PosterQueueItem
import com.uwu.animex.data.user.UserSearchResult
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.sync.SyncResult
import com.uwu.animex.sync.SyncWatchType
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedNavIcon
import com.uwu.animex.ui.common.AppBadgedBox
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.DetailPlaceholder
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingTabBarHeight
import com.uwu.animex.ui.common.FloatingTabBarMargin
import com.uwu.animex.ui.common.FloatingTabBarOverlay
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalMiniPlayerInset
import com.uwu.animex.ui.common.UiState
import com.uwu.animex.ui.common.UiStateContent
import com.uwu.animex.ui.common.floatingTabBarSpace
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.icon
import com.uwu.animex.ui.common.isLandscape
import com.uwu.animex.ui.common.label
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.navigation.NotificationRouter
import com.uwu.animex.ui.onboarding.needsNotificationSetup
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.tracker.TrackerEditSheet
import com.uwu.animex.ui.viewmodel.DetailViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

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
    LaunchedEffect(source, id) {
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

    var tab by rememberSaveable(id) { mutableIntStateOf(0) }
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
    val alerts by EpisodeAlerts.alerts.collectAsStateWithLifecycle()
    var contribDialog by remember(id) { mutableStateOf(false) }
    var contribLoading by remember(id) { mutableStateOf(false) }
    var contributors by remember(id) { mutableStateOf<List<UserSearchResult>>(emptyList()) }
    var posterQueue by remember(id) { mutableStateOf<List<PosterQueueItem>>(emptyList()) }
    var editSuggestion by remember(id) { mutableStateOf("") }
    var editSubmitting by remember(id) { mutableStateOf(false) }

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
    val infoUp = isScrollingUp(infoState)
    val episodeUp = isScrollingUp(episodeState)
    val seasonUp = isScrollingUp(seasonState)
    val characterUp = isScrollingUp(characterState)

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
                AniList.preload(withId)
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

    val landscape = isLandscape()
    val detailTabs =
        remember {
            listOf(
                DetailTab("Info", Icons.Outlined.Info, Icons.Filled.Info, 0),
                DetailTab(
                    AppStrings.get(R.string.str_episode),
                    Icons.Outlined.VideoLibrary,
                    Icons.Filled.VideoLibrary,
                    1,
                ),
                DetailTab(AppStrings.get(R.string.str_season), Icons.Outlined.Layers, Icons.Filled.Layers, 2),
                DetailTab(AppStrings.get(R.string.str_characters), Icons.Outlined.People, Icons.Filled.People, 3),
            )
        }
    LaunchedEffect(detailTabs.size) {
        if (tab !in detailTabs.indices) tab = 0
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
                            onClick = hapticClick { if (state is UiState.Ready) tab = index },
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
        Scaffold(
            modifier = Modifier.weight(1f),
            containerColor = screenContainerColor(),
            contentColor = MaterialTheme.colorScheme.onBackground,
            snackbarHost = { FloatingBulletinHost(snackbar, backdrop = backdrop) },
            topBar = {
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
                        val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
                        DetailActionButton(
                            enabled = ready,
                            onClick = hapticClick { if (movie != null) shareAnime(ctx, movie) },
                        ) {
                            Icon(
                                Icons.Outlined.Share,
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
                                    Icons.Outlined.Forum,
                                    contentDescription = AppStrings.get(R.string.str_discussions),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            DetailActionButton(
                                enabled = ready,
                                onClick = hapticClick {
                                    if (movie != null) {
                                        contribDialog = true
                                        contribLoading = true
                                        snackScope.launch {
                                            contributors = runCatching { AnimeinExtraApi.movieContributors(movieId) }.getOrDefault(emptyList())
                                            posterQueue = runCatching { AnimeinExtraApi.posterQueue(movieId) }.getOrDefault(emptyList())
                                            contribLoading = false
                                        }
                                    }
                                },
                            ) {
                                Icon(
                                    Icons.Outlined.Group,
                                    contentDescription = AppStrings.get(R.string.str_contributors),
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
                                if (alertOn) Icons.Filled.Notifications else Icons.Filled.NotificationsNone,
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
                                        if (f) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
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
            },
            floatingActionButton = {
                AnimatedVisibility(
                    visible = movie != null,
                    enter = AppMotion.popEnter(),
                    exit = AppMotion.popExit(),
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
                                        contentDescription = AppStrings.get(R.string.str_sort_episodes),
                                    )
                                }
                            }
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
                                            if (rw) Icons.Outlined.Repeat else s?.icon ?: Icons.Outlined.BookmarkBorder,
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
                    }
                }
            },
        ) { pad ->

            val showBar = state !is UiState.Error && !landscape
            val contentPad =
                if (showBar) {
                    PaddingValues(top = pad.calculateTopPadding(), bottom = floatingTabBarSpace() + 8.dp)
                } else {
                    pad
                }
            Box(Modifier.fillMaxSize()) {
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
                                viewModel = viewModel,
                                modifier = Modifier,
                                snackbar = snackbar,
                                tab = tab,
                                isWaitingStatus = isWaitingStatus,
                                infoState = infoState,
                                episodeState = episodeState,
                                seasonState = seasonState,
                                characterState = characterState,
                                episodeSort = episodeSort,
                                onEpisodeSortChange = { setSort(it) },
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
                                onPlay = onPlay,
                            )
                        }
                    }
                }
                if (showBar) {
                    FloatingTabBarOverlay(
                        items = detailTabs,
                        selectedIndex = { tab },
                        onSelected = { if (state is UiState.Ready) tab = it },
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
    }

    if (showSortSheet) {
        EpisodeSortSheet(
            current = episodeSort,
            onDismiss = { showSortSheet = false },
            onSelect = {
                setSort(it)
                showSortSheet = false
            },
        )
    }

    if (contribDialog && movie != null) {
        AppDialog(
            icon = Icons.Outlined.Group,
            title = AppStrings.get(R.string.str_contributors),
            onDismiss = { contribDialog = false },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (contribLoading) {
                        Text(AppStrings.get(R.string.settings_loading_wait))
                    } else {
                        if (contributors.isEmpty()) {
                            Text("—")
                        } else {
                            contributors.take(6).forEach { c ->
                                Text("• ${c.username}${if (!c.subtitle.isNullOrBlank()) " (${c.subtitle})" else ""}")
                            }
                        }
                        Text("${AppStrings.get(R.string.str_poster_queue)}: ${posterQueue.size}", fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(
                            value = editSuggestion,
                            onValueChange = { editSuggestion = it },
                            label = { Text(AppStrings.get(R.string.str_suggest_edit)) },
                            maxLines = 3,
                            enabled = !editSubmitting,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !editSubmitting && editSuggestion.isNotBlank() && UserSession.isLoggedIn(),
                    onClick = hapticClick {
                        editSubmitting = true
                        snackScope.launch {
                            runCatching {
                                AnimeinExtraApi.submitMovieEdit(movieId, "sinopsis", editSuggestion)
                            }.onSuccess {
                                editSuggestion = ""
                                contribDialog = false
                                snackbar.show(snackScope, AppStrings.get(R.string.str_report_sent))
                            }.onFailure {
                                snackbar.show(snackScope, it.toUserMessage())
                            }
                            editSubmitting = false
                        }
                    },
                ) { Text(AppStrings.get(R.string.str_send)) }
            },
            dismissButton = { DialogCancelButton(AppStrings.get(R.string.str_close)) { contribDialog = false } },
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

@Composable
internal fun DetailActionButton(
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
