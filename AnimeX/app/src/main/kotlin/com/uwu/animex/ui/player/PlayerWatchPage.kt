@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.uwu.animex.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.core.notification.needsNotificationSetup
import com.uwu.animex.data.anilist.AniList
import com.uwu.animex.data.api.AniZip
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.api.Translator
import com.uwu.animex.data.download.Downloads
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.AppLanguagePrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.local.ArtworkOverrides
import com.uwu.animex.data.local.HomeSection
import com.uwu.animex.data.local.HomeSectionPrefs
import com.uwu.animex.data.local.EpisodeAlerts
import com.uwu.animex.data.mal.Mal
import com.uwu.animex.data.model.Episode
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.tracker.SyncSource
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.background.AnimatedBackground
import com.uwu.animex.ui.background.LocalAnimatedBackgroundActive
import com.uwu.animex.ui.background.rememberActiveBackground
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogConfirmButton
import com.uwu.animex.ui.common.DialogDestructiveButton
import com.uwu.animex.ui.common.DialogOptionRow
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.LocalBlurBackdrop
import com.uwu.animex.ui.common.LocalOpenStatusSheet
import com.uwu.animex.ui.common.fmtNum
import com.uwu.animex.ui.common.icon
import com.uwu.animex.ui.common.rememberHideStats
import com.uwu.animex.ui.common.rememberSyncedWatched
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.detail.shareAnime
import com.uwu.animex.ui.detail.shareEpisode
import com.uwu.animex.ui.download.rememberEpisodeDownload
import com.uwu.animex.ui.navigation.NotificationRouter
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.viewmodel.DiscussionViewModel
import com.uwu.animex.ui.viewmodel.PlayerViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.ClapperboardPlay
import io.github.wolfeleo2.solaricons.lineduotone.Flag
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.blur.layerBackdrop
import kotlin.math.roundToInt

internal data class WatchChip(
    val icon: ImageVector,
    val label: String,
    val highlighted: Boolean = false,
    val menu: (@Composable () -> Unit)? = null,
    val onClick: () -> Unit,
)

internal val WATCH_SECTIONS: List<String>
    get() = listOf(AppStrings.get(R.string.str_episode), AppStrings.get(R.string.str_suggestions))

@Composable
internal fun PlayerWatchPage(
    animeTitle: String,
    movieId: String?,
    currentEpId: String,
    currentIndex: String?,
    uploadDate: String? = null,
    playerViewModel: PlayerViewModel,
    commentsViewModel: DiscussionViewModel,
    commentsOpen: Boolean,
    onOpenComments: () -> Unit,
    onCloseComments: () -> Unit,
    descriptionOpen: Boolean = false,
    onOpenDescription: () -> Unit = {},
    onCloseDescription: () -> Unit = {},
    chips: List<WatchChip>,
    onPrev: (() -> Unit)? = null,
    onNext: (() -> Unit)? = null,
    onPickEpisode: (Episode) -> Unit,
    onOpenAnime: (String) -> Unit,
    onNeedLogin: () -> Unit,
    onOpenProfile: (userId: String, username: String?, avatar: String?) -> Unit = { _, _, _ -> },
    currentPositionMs: () -> Long = { 0L },
    durationMs: () -> Long = { 0L },
    onMetadataResolved: (episodeTitle: String, animeTitle: String, poster: String?) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    var section by rememberSaveable { mutableIntStateOf(0) }
    val listState = rememberLazyListState()
    val snackbar = remember { SnackbarHostState() }
    val snackScope = rememberCoroutineScope()
    val bottomPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp
    val episodeList by playerViewModel.episodeList.collectAsStateWithLifecycle()
    val aniZip by playerViewModel.aniZip.collectAsStateWithLifecycle()
    val episodeFlags by playerViewModel.episodeFlags.collectAsStateWithLifecycle()
    val commentsState by commentsViewModel.state.collectAsStateWithLifecycle()
    val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
    val alerts by EpisodeAlerts.alerts.collectAsStateWithLifecycle()
    val synced = rememberSyncedWatched(movieId)
    val hideStats = rememberHideStats()
    val ctx = LocalContext.current
    val openStatus = LocalOpenStatusSheet.current
    var movie by remember(movieId) { mutableStateOf<Movie?>(null) }
    var similar by remember(movieId) { mutableStateOf<List<com.uwu.animex.data.api.SimilarMovie>>(emptyList()) }
    var similarLoading by remember(movieId) { mutableStateOf(false) }
    var reportEpisodeDialog by remember { mutableStateOf(false) }
    var reportEpisodeReasonIndex by remember { mutableIntStateOf(0) }
    var reportEpisodeCustomReason by remember { mutableStateOf("") }
    var reportEpisodeBusy by remember { mutableStateOf(false) }
    val homeLayout by HomeSectionPrefs.layout.collectAsStateWithLifecycle()
    val cuplixEnabled = homeLayout.isVisible(HomeSection.Cuplix)
    var cuplixDialog by remember { mutableStateOf(false) }
    var cuplixStartText by remember { mutableStateOf("00:00") }
    var cuplixEndText by remember { mutableStateOf("00:15") }
    var cuplixCaption by remember { mutableStateOf("") }
    var cuplixTimeError by remember { mutableStateOf(false) }
    var cuplixSaving by remember { mutableStateOf(false) }

    fun resetCuplixTimes() {
        val pos = currentPositionMs().coerceAtLeast(0L)
        val dur = durationMs().coerceAtLeast(0L)
        val end =
            if (dur > 0L) {
                (pos + 15_000L).coerceAtMost(dur).coerceAtLeast((pos + 1_000L).coerceAtMost(dur))
            } else {
                pos + 15_000L
            }
        cuplixStartText = formatCuplixTimeMs(pos)
        cuplixEndText = formatCuplixTimeMs(end)
        cuplixTimeError = false
    }

    LaunchedEffect(movieId) {
        if (movieId == null) return@LaunchedEffect
        playerViewModel.openEpisodeList(movieId, currentIndex)
        playerViewModel.loadAniZip(movieId)
        playerViewModel.loadEpisodeFlags(movieId)
        movie = runSuspendCatching { Api.detail(movieId) }.getOrNull()
    }
    LaunchedEffect(movie?.id, movieId, synced.source) {
        val m = movie ?: return@LaunchedEffect
        if (movieId == null) return@LaunchedEffect
        val withId = m.copy(id = movieId)
        runCatching {
            when (synced.source) {
                SyncSource.ANILIST -> AniList.preload(withId)
                SyncSource.MAL -> Mal.preload(withId)
                else -> Unit
            }
        }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
    }
    LaunchedEffect(movieId, currentIndex) {
        if (movieId == null) return@LaunchedEffect
        playerViewModel.pinEpisode(movieId, currentIndex)
    }
    LaunchedEffect(movieId) {
        if (movieId == null) return@LaunchedEffect
        similarLoading = true
        similar = runSuspendCatching {
            com.uwu.animex.data.api.SimilarRepo
                .loadById(movieId)
        }.getOrDefault(emptyList())
        similarLoading = false
    }

    val download = rememberEpisodeDownload(animeTitle, movieId, movie, snackbar)
    val nearEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && last >= total - 4
        }
    }
    LaunchedEffect(
        nearEnd,
        section,
        episodeList.hasMore,
        episodeList.loadingMore,
        episodeList.loading,
        episodeList.moreError,
    ) {
        if (section == 0 &&
            nearEnd &&
            episodeList.hasMore &&
            !episodeList.loadingMore &&
            !episodeList.loading &&
            !episodeList.moreError
        ) {
            playerViewModel.loadMoreEpisodes()
        }
    }

    val artworkOverrides by ArtworkOverrides.overrides.collectAsStateWithLifecycle()
    val artworkOverride = (movie?.id ?: movieId)?.trim()?.takeIf { it.isNotEmpty() }?.let { artworkOverrides[it] }
    val fallbackImage =
        artworkOverride?.cover?.takeIf { it.isNotBlank() }
            ?: movie?.image_cover?.takeIf { it.isNotBlank() }
            ?: artworkOverride?.poster?.takeIf { it.isNotBlank() }
            ?: movie?.image_poster?.takeIf { it.isNotBlank() }

    val curEpisodeObj =
        remember(episodeList.episodes, episodeList.pinned, currentEpId, currentIndex) {
            episodeList.episodes.firstOrNull { it.id == currentEpId }
                ?: episodeList.pinned?.takeIf { it.id == currentEpId }
                ?: Episode(id = currentEpId, index = currentIndex)
        }

    val epNumber = currentIndex?.trim()?.takeIf { it.isNotBlank() }
    val epMeta = epNumber?.toIntOrNull()?.let { aniZip?.episodes?.get(it) }
    val rawEpTitle =
        epMeta?.title?.trim()?.takeIf { it.isNotBlank() } ?: curEpisodeObj.title?.trim()?.takeIf { it.isNotBlank() }
    val epTitle = rememberAutoTranslatedText(rawEpTitle, debounceMs = 0L)
    val resolvedAnimeTitle = movie?.title?.takeIf { it.isNotBlank() } ?: animeTitle
    val headerTitle =
        when {
            epTitle != null -> epTitle
            epNumber != null -> "$resolvedAnimeTitle — Episode $epNumber"
            else -> resolvedAnimeTitle
        }
    val miniEpisodeLabel =
        when {
            epNumber != null && epTitle != null -> "Ep $epNumber • $epTitle"
            epNumber != null -> "Episode $epNumber"
            else -> headerTitle
        }
    val posterUrl =
        artworkOverride?.poster?.takeIf { it.isNotBlank() }
            ?: movie?.image_poster?.takeIf { it.isNotBlank() }
            ?: artworkOverride?.cover?.takeIf { it.isNotBlank() }
            ?: movie?.image_cover?.takeIf { it.isNotBlank() }

    LaunchedEffect(miniEpisodeLabel, resolvedAnimeTitle, posterUrl) {
        onMetadataResolved(miniEpisodeLabel, resolvedAnimeTitle, posterUrl)
    }

    val currentDownload by remember(currentEpId) { Downloads.itemFlow(currentEpId) }
        .collectAsStateWithLifecycle(initialValue = Downloads.item(currentEpId))

    val rawViews =
        if (hideStats) {
            null
        } else {
            curEpisodeObj.views?.takeIf { it.isNotBlank() } ?: movie?.views?.takeIf { it.isNotBlank() }
        }
    val viewsDisplay = rawViews?.let { AppStrings.get(R.string.fmt_views, fmtNum(it)) }
    val dateDisplay = AniZip.formatDate(epMeta?.airDate) ?: uploadDate?.takeIf { it.isNotBlank() }
    val genreTags =
        remember(movie?.genre) {
            movie
                ?.genre
                ?.split(',', '/', '•')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.take(3)
                .orEmpty()
        }

    val alertActive = movieId != null && alerts.containsKey(movieId)

    val animatedBgActive = LocalAnimatedBackgroundActive.current
    val appearance by Appearance.settings.collectAsStateWithLifecycle()

    val watchBackdrop = rememberBlurBackdrop(background = cs.background)
    CompositionLocalProvider(LocalBlurBackdrop provides watchBackdrop) {
        Box(modifier.background(cs.background)) {
            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (watchBackdrop != null) Modifier.layerBackdrop(watchBackdrop) else Modifier),
            ) {
                if (animatedBgActive) {
                    AnimatedBackground(
                        type = rememberActiveBackground(),
                        enableParallax = appearance.backgroundParallax,
                    )
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomPad),
                ) {
                    item(key = "yt-header") {
                        val curEpNum = epNumber?.toIntOrNull()
                        YouTubeWatchHeader(
                            title = headerTitle,
                            viewsText = viewsDisplay,
                            dateText = dateDisplay,
                            ratingText = (
                                epMeta?.rating?.takeIf {
                                    it.isNotBlank()
                                } ?: movie?.score?.takeIf { it.isNotBlank() }
                            )?.let { AppStrings.get(R.string.fmt_score, it.replace('.', ',')) },
                            runtimeText = epMeta?.runtime?.let { "${it}m" },
                            isFiller = episodeFlags.isFiller(curEpNum),
                            isRecap = episodeFlags.isRecap(curEpNum),
                            hashtags = genreTags,
                            onClick = onOpenDescription,
                        )
                    }

                    item(key = "yt-channel") {
                        YouTubeChannelBar(
                            poster = posterUrl,
                            animeTitle = resolvedAnimeTitle,
                            subtitle =
                                listOfNotNull(
                                    movie?.studio?.takeIf { it.isNotBlank() }
                                        ?: movie?.type?.takeIf { it.isNotBlank() }?.let(AppStrings::animeType),
                                    movie
                                        ?.favorites
                                        ?.takeIf { it.isNotBlank() && !hideStats }
                                        ?.let { AppStrings.get(R.string.fmt_favorites, fmtNum(it)) },
                                ).joinToString(" • "),
                            alertActive = alertActive,
                            alertEnabled = movie != null && movieId != null,
                            onToggleAlert = {
                                val m = movie ?: return@YouTubeChannelBar
                                val id = movieId ?: return@YouTubeChannelBar
                                if (alertActive) {
                                    EpisodeAlerts.disable(id)
                                    snackbar.show(
                                        snackScope,
                                        AppStrings.get(R.string.str_new_episode_notifications_disabled),
                                    )
                                } else {
                                    EpisodeAlerts.enable(m.copy(id = id), episodeList.episodes.size)
                                    if (needsNotificationSetup(ctx)) NotificationRouter.pendingOpenSetup.value = true
                                    snackbar.show(
                                        snackScope,
                                        AppStrings.get(R.string.str_new_episode_notifications_enabled),
                                    )
                                }
                            },
                            onOpenAnime = movieId?.let { id -> { onOpenAnime(id) } },
                        )
                    }

                    item(key = "yt-actions") {
                        YouTubeActionPillsRow(
                            onPrev = onPrev,
                            onNext = onNext,
                            status = synced.status,
                            rewatching = synced.rewatching,
                            statusEnabled = movie != null && movieId != null,
                            onStatusClick = { movie?.let { openStatus(it.copy(id = movieId)) } },
                            onShare = {
                                if (movieId != null) {
                                    shareEpisode(
                                        ctx,
                                        resolvedAnimeTitle,
                                        movieId,
                                        currentEpId,
                                        currentIndex,
                                    )
                                } else {
                                    shareAnime(ctx, Movie(id = movieId, title = animeTitle))
                                }
                            },
                            currentDownload = currentDownload,
                            onStartDownload = { download(curEpisodeObj) },
                            chips = chips,
                            onReportEpisode =
                                if (animeinAccountEnabled && currentEpId.isNotBlank()) {
                                    {
                                        if (!UserSession.isLoggedIn()) {
                                            onNeedLogin()
                                        } else {
                                            reportEpisodeReasonIndex = 0
                                            reportEpisodeCustomReason = ""
                                            reportEpisodeDialog = true
                                        }
                                    }
                                } else {
                                    null
                                },
                            onCreateCuplix =
                                if (animeinAccountEnabled && cuplixEnabled && currentEpId.isNotBlank()) {
                                    {
                                        if (!UserSession.isLoggedIn()) {
                                            onNeedLogin()
                                        } else {
                                            resetCuplixTimes()
                                            cuplixCaption = ""
                                            cuplixDialog = true
                                        }
                                    }
                                } else {
                                    null
                                },
                        )
                    }

                    if (animeinAccountEnabled) {
                        item(key = "yt-comments-teaser") {
                            CommentsPreviewCard(
                                state = commentsState,
                                onClick = onOpenComments,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }

                    item(key = "yt-filter-chips") {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            YouTubeFilterChipsRow(
                                labels = WATCH_SECTIONS,
                                selected = section,
                                onSelect = { section = it },
                                modifier = Modifier.weight(1f),
                            )
                            if (section == 0 && movieId != null) {
                                Spacer(Modifier.width(8.dp))
                                WatchSortButton(
                                    newestFirst = episodeList.newestFirst,
                                    onClick = { playerViewModel.setEpisodeOrder(movieId, !episodeList.newestFirst) },
                                )
                            }
                        }
                    }

                    when (section) {
                        0 -> {
                            watchEpisodeItems(
                                movieId = movieId,
                                list = episodeList,
                                currentEpId = currentEpId,
                                fallbackImage = fallbackImage,
                                malWatched = synced.watched,
                                aniZip = aniZip,
                                episodeFlags = episodeFlags,
                                onRetry = {
                                    movieId?.let {
                                        playerViewModel.openEpisodeList(
                                            it,
                                            currentIndex,
                                            force = true,
                                        )
                                    }
                                },
                                onLoadMore = playerViewModel::loadMoreEpisodes,
                                onDownload = download,
                                onPick = onPickEpisode,
                            )
                        }
                        else -> {
                            watchSimilarFeedItems(
                                similar = similar,
                                loading = similarLoading,
                                onOpenAnime = onOpenAnime,
                            )
                        }
                    }
                }
            }

            FloatingBulletinHost(
                hostState = snackbar,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = bottomPad),
                backdrop = watchBackdrop,
            )

            AnimatedVisibility(
                visible = descriptionOpen,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxSize(),
                enter = slideInVertically(tween(280, easing = FastOutSlowInEasing)) { it },
                exit = slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it },
            ) {
                YouTubeDescriptionSheetPanel(
                    headerTitle = headerTitle,
                    animeTitle = resolvedAnimeTitle,
                    epNumber = epNumber,
                    epMeta = epMeta,
                    movie = movie,
                    viewsText = viewsDisplay,
                    dateText = dateDisplay,
                    hideStats = hideStats,
                    onOpenAnime = movieId?.let { id -> { onOpenAnime(id) } },
                    onClose = onCloseDescription,
                )
            }

            AnimatedVisibility(
                visible = commentsOpen && animeinAccountEnabled,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxSize(),
                enter = slideInVertically(tween(300, easing = FastOutSlowInEasing)) { it },
                exit = slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it },
            ) {
                var dragY by remember { mutableFloatStateOf(0f) }
                val dismissPx = with(LocalDensity.current) { 96.dp.toPx() }
                Surface(
                    color = cs.background,
                    shape = RectangleShape,
                    shadowElevation = 8.dp,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .offset { IntOffset(0, dragY.roundToInt().coerceAtLeast(0)) },
                ) {
                    Column(Modifier.fillMaxSize()) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(28.dp)
                                .pointerInput(Unit) {
                                    detectVerticalDragGestures(
                                        onDragEnd = {
                                            val close = dragY > dismissPx
                                            dragY = 0f
                                            if (close) onCloseComments()
                                        },
                                        onDragCancel = { dragY = 0f },
                                    ) { _, delta -> dragY += delta }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier
                                    .width(36.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(cs.onSurfaceVariant.copy(alpha = 0.4f)),
                            )
                        }
                        EpisodeCommentsPanel(
                            viewModel = commentsViewModel,
                            onClose = onCloseComments,
                            onNeedLogin = onNeedLogin,
                            onOpenProfile = onOpenProfile,
                            modifier = Modifier.fillMaxWidth().weight(1f),
                        )
                    }
                }
            }
        }
    }

    if (reportEpisodeDialog) {
        val reportReasons =
            listOf(
                AppStrings.get(R.string.str_report_episode_broken_video),
                AppStrings.get(R.string.str_report_episode_audio_sub),
                AppStrings.get(R.string.str_report_episode_wrong),
                AppStrings.get(R.string.str_report_reason_other),
            )
        val isOther = reportEpisodeReasonIndex == reportReasons.lastIndex
        AppDialog(
            icon = SolarIcons.LineDuotone.Flag.imageVector,
            title = AppStrings.get(R.string.str_report_episode_title),
            onDismiss = { if (!reportEpisodeBusy) reportEpisodeDialog = false },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    reportReasons.forEachIndexed { index, label ->
                        DialogOptionRow(
                            label = label,
                            selected = reportEpisodeReasonIndex == index,
                            onClick = { if (!reportEpisodeBusy) reportEpisodeReasonIndex = index },
                        )
                    }
                    if (isOther) {
                        val reasonState = rememberTextFieldState(initialText = reportEpisodeCustomReason)
                        LaunchedEffect(reasonState) {
                            snapshotFlow { reasonState.text.toString() }.collect { reportEpisodeCustomReason = it }
                        }
                        OutlinedTextField(
                            state = reasonState,
                            placeholder = { Text(AppStrings.get(R.string.str_report_episode_hint)) },
                            lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 3),
                            enabled = !reportEpisodeBusy,
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        )
                    }
                }
            },
            confirmButton = {
                DialogDestructiveButton(AppStrings.get(R.string.str_report)) {
                    if (reportEpisodeBusy) return@DialogDestructiveButton
                    val message =
                        if (isOther) {
                            reportEpisodeCustomReason.trim().ifEmpty { reportReasons[reportEpisodeReasonIndex] }
                        } else {
                            reportReasons[reportEpisodeReasonIndex]
                        }
                    reportEpisodeBusy = true
                    snackScope.launch {
                        try {
                            UserApi.reportEpisode(currentEpId, message)
                            reportEpisodeDialog = false
                            snackbar.show(snackScope, AppStrings.get(R.string.str_report_sent))
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            snackbar.show(snackScope, e.toUserMessage())
                        } finally {
                            reportEpisodeBusy = false
                        }
                    }
                }
            },
            dismissButton = { DialogCancelButton { if (!reportEpisodeBusy) reportEpisodeDialog = false } },
        )
    }

    if (cuplixDialog) {
        val dur = durationMs().coerceAtLeast(0L)
        AppDialog(
            icon = SolarIcons.LineDuotone.ClapperboardPlay.imageVector,
            title = AppStrings.get(R.string.str_cuplix_create_title),
            onDismiss = { if (!cuplixSaving) cuplixDialog = false },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val captionState = rememberTextFieldState(initialText = cuplixCaption)
                    val startState = rememberTextFieldState(initialText = cuplixStartText)
                    val endState = rememberTextFieldState(initialText = cuplixEndText)
                    LaunchedEffect(captionState) {
                        snapshotFlow { captionState.text.toString() }.collect { cuplixCaption = it }
                    }
                    LaunchedEffect(cuplixStartText) {
                        if (startState.text.toString() != cuplixStartText) {
                            startState.setTextAndPlaceCursorAtEnd(cuplixStartText)
                        }
                    }
                    LaunchedEffect(startState) {
                        snapshotFlow { startState.text.toString() }.collect { current ->
                            if (current != cuplixStartText) {
                                cuplixStartText = current
                                cuplixTimeError = false
                            }
                        }
                    }
                    LaunchedEffect(cuplixEndText) {
                        if (endState.text.toString() != cuplixEndText) {
                            endState.setTextAndPlaceCursorAtEnd(cuplixEndText)
                        }
                    }
                    LaunchedEffect(endState) {
                        snapshotFlow { endState.text.toString() }.collect { current ->
                            if (current != cuplixEndText) {
                                cuplixEndText = current
                                cuplixTimeError = false
                            }
                        }
                    }
                    OutlinedTextField(
                        state = captionState,
                        label = { Text(AppStrings.get(R.string.str_cuplix_caption)) },
                        placeholder = { Text(AppStrings.get(R.string.str_cuplix_caption_hint)) },
                        lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 3),
                        enabled = !cuplixSaving,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            state = startState,
                            label = { Text(AppStrings.get(R.string.str_cuplix_start)) },
                            placeholder = { Text("00:00") },
                            lineLimits = TextFieldLineLimits.SingleLine,
                            isError = cuplixTimeError,
                            enabled = !cuplixSaving,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            state = endState,
                            label = { Text(AppStrings.get(R.string.str_cuplix_end)) },
                            placeholder = { Text("00:15") },
                            lineLimits = TextFieldLineLimits.SingleLine,
                            isError = cuplixTimeError,
                            enabled = !cuplixSaving,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text =
                                if (cuplixTimeError) {
                                    AppStrings.get(R.string.str_cuplix_invalid_time)
                                } else {
                                    "mm:ss"
                                },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (cuplixTimeError) cs.error else cs.onSurfaceVariant,
                        )
                        TextButton(
                            onClick = { resetCuplixTimes() },
                            shapes = ButtonDefaults.shapes(),
                            enabled = !cuplixSaving,
                            contentPadding = PaddingValues(horizontal = 10.dp),
                        ) {
                            Text(AppStrings.get(R.string.action_reset))
                        }
                    }
                }
            },
            confirmButton = {
                DialogConfirmButton(AppStrings.get(R.string.str_save)) {
                    if (cuplixSaving || cuplixCaption.isBlank()) return@DialogConfirmButton
                    val startMs = parseCuplixTimeMs(cuplixStartText)
                    val rawEndMs = parseCuplixTimeMs(cuplixEndText)
                    val endMs =
                        if (rawEndMs != null && dur > 0L) {
                            rawEndMs.coerceAtMost(dur)
                        } else {
                            rawEndMs
                        }
                    if (startMs == null || endMs == null || endMs <= startMs || (dur > 0L && startMs >= dur)) {
                        cuplixTimeError = true
                        return@DialogConfirmButton
                    }
                    cuplixSaving = true
                    snackScope.launch {
                        try {
                            val thumbUrl = curEpisodeObj.image?.takeIf { it.isNotBlank() } ?: movie?.image_poster
                            val thumbBytes = loadCuplixThumbnailBytes(thumbUrl)
                            UserApi.userCuplixSave(
                                episodeId = currentEpId,
                                startMs = startMs,
                                endMs = endMs,
                                caption = cuplixCaption,
                                thumbnailBytes = thumbBytes,
                            )
                            cuplixCaption = ""
                            cuplixDialog = false
                            snackbar.show(snackScope, AppStrings.get(R.string.str_cuplix_saved_server))
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            snackbar.show(snackScope, e.toUserMessage())
                        } finally {
                            cuplixSaving = false
                        }
                    }
                }
            },
            dismissButton = { DialogCancelButton { if (!cuplixSaving) cuplixDialog = false } },
        )
    }
}

private fun parseCuplixTimeMs(raw: String): Long? {
    val clean = raw.trim()
    if (clean.isEmpty()) return null
    val parts = clean.split(":")
    val totalSeconds =
        when (parts.size) {
            1 -> parts[0].toLongOrNull()
            2 -> {
                val mins = parts[0].toLongOrNull() ?: return null
                val secs = parts[1].toLongOrNull() ?: return null
                if (mins < 0L || secs !in 0L..59L) return null
                mins * 60L + secs
            }
            3 -> {
                val hrs = parts[0].toLongOrNull() ?: return null
                val mins = parts[1].toLongOrNull() ?: return null
                val secs = parts[2].toLongOrNull() ?: return null
                if (hrs < 0L || mins !in 0L..59L || secs !in 0L..59L) return null
                hrs * 3600L + mins * 60L + secs
            }
            else -> return null
        } ?: return null
    return if (totalSeconds < 0L) null else totalSeconds * 1_000L
}

private fun formatCuplixTimeMs(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1_000L).toInt()
    val mins = totalSec / 60
    val secs = totalSec % 60
    return "%02d:%02d".format(mins, secs)
}

private suspend fun loadCuplixThumbnailBytes(url: String?): ByteArray =
    withContext(Dispatchers.IO) {
        val fallbackPng =
            byteArrayOf(
                0x89.toByte(),
                0x50,
                0x4E,
                0x47,
                0x0D,
                0x0A,
                0x1A,
                0x0A,
                0x00,
                0x00,
                0x00,
                0x0D,
                0x49,
                0x48,
                0x44,
                0x52,
                0x00,
                0x00,
                0x00,
                0x01,
                0x00,
                0x00,
                0x00,
                0x01,
                0x08,
                0x06,
                0x00,
                0x00,
                0x00,
                0x1F,
                0x15,
                0xC4.toByte(),
                0x89.toByte(),
                0x00,
                0x00,
                0x00,
                0x0A,
                0x49,
                0x44,
                0x41,
                0x54,
                0x78,
                0x9C.toByte(),
                0x63,
                0x00,
                0x01,
                0x00,
                0x00,
                0x05,
                0x00,
                0x01,
                0x0D,
                0x0A,
                0x2D,
                0xB4.toByte(),
                0x00,
                0x00,
                0x00,
                0x00,
                0x49,
                0x45,
                0x4E,
                0x44,
                0xAE.toByte(),
                0x42,
                0x60,
                0x82.toByte(),
            )
        val cleanUrl = url?.trim()?.takeIf { it.startsWith("http") } ?: return@withContext fallbackPng
        runCatching {
            val conn = java.net.URL(cleanUrl).openConnection()
            conn.connectTimeout = 5000
            conn.readTimeout = 5000
            val raw = conn.getInputStream().use { it.readBytes() }
            val bmp = android.graphics.BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return@runCatching fallbackPng
            val out = java.io.ByteArrayOutputStream()
            bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 90, out)
            bmp.recycle()
            out.toByteArray().takeIf { it.isNotEmpty() } ?: fallbackPng
        }.getOrDefault(fallbackPng)
    }

@Composable
internal fun rememberAutoTranslatedText(
    text: String?,
    debounceMs: Long = 250L,
): String? {
    val autoTranslate by AppLanguagePrefs.autoTranslate.collectAsStateWithLifecycle()
    val normalized = text?.trim()?.takeIf { it.isNotEmpty() }
    var translated by remember(normalized) { mutableStateOf(normalized?.let { Translator.cached(it) }) }

    LaunchedEffect(autoTranslate, normalized) {
        if (!autoTranslate || normalized == null) return@LaunchedEffect
        val cached = Translator.cached(normalized)
        if (cached != null) {
            translated = cached
            return@LaunchedEffect
        }
        if (translated != null) return@LaunchedEffect
        if (debounceMs > 0L) {
            delay(debounceMs)
        }
        val result = Translator.toIndonesian(normalized, skipRecentlyFailed = true)
        if (result != null) {
            translated = result
        }
    }

    return if (autoTranslate) translated ?: normalized else normalized
}
