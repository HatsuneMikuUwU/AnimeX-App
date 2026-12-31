@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.uwu.animex.ui.detail

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.data.anilist.AniListTracker
import com.uwu.animex.data.api.AniZipInfo
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.api.TenraiEpisodeFlags
import com.uwu.animex.data.download.Downloads
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.ArtworkOverrides
import com.uwu.animex.data.local.Bookmarks
import com.uwu.animex.data.local.History
import com.uwu.animex.data.local.HomeSection
import com.uwu.animex.data.local.HomeSectionPrefs
import com.uwu.animex.data.local.Progress
import com.uwu.animex.data.local.WatchStatus
import com.uwu.animex.data.mal.MalTracker
import com.uwu.animex.data.model.Episode
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.model.Trailer
import com.uwu.animex.data.tracker.SyncSource
import com.uwu.animex.ui.character.CharacterListTab
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.EpisodeRowPlaceholder
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.fabClearance
import com.uwu.animex.ui.common.isLandscape
import com.uwu.animex.ui.common.rememberSyncedWatched
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.download.rememberEpisodeDownload
import com.uwu.animex.ui.player.ExternalPlayer
import com.uwu.animex.ui.player.rememberExternalLauncher
import com.uwu.animex.ui.viewmodel.AnimeScoreInfo
import com.uwu.animex.ui.viewmodel.DetailViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.MagnifierSlash
import io.github.wolfeleo2.solaricons.lineduotone.RefreshSquare
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import io.github.wolfeleo2.solaricons.lineduotone.History as HistoryLine

internal enum class EpisodeSort(
    private val labelProvider: () -> String,
    val icon: ImageVector,
) {
    Newest({ AppStrings.get(R.string.str_newest_episodes) }, SolarIcons.LineDuotone.RefreshSquare.imageVector),
    Oldest({ AppStrings.get(R.string.str_oldest_episodes) }, SolarIcons.LineDuotone.HistoryLine.imageVector),

    ;

    val label: String
        get() = labelProvider()
}

internal enum class PlayKind { Play, Resume, ContinueNext }

internal data class PlayTarget(
    val episode: Episode,
    val kind: PlayKind,
)

@Composable
internal fun EpisodeListContent(
    id: String,
    movie: Movie?,
    seasons: List<Movie>,
    initialEpisodes: List<Episode>,
    initialFirstEpisode: Episode? = null,
    initialScores: AnimeScoreInfo = AnimeScoreInfo(),
    initialTrailers: List<Trailer> = emptyList(),
    viewModel: DetailViewModel,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState,
    tab: Int,
    pagerState: PagerState,
    isWaitingStatus: Boolean = false,
    infoState: LazyListState,
    episodeState: LazyListState,
    seasonState: LazyListState,
    characterState: LazyListState,
    episodeSort: EpisodeSort,
    onEpisodeSortChange: (EpisodeSort) -> Unit,
    episodeSearchExpanded: Boolean = false,
    episodeQuery: String = "",
    onCloseEpisodeSearch: () -> Unit = {},
    onEpisodeCount: (Int) -> Unit,
    onUnwatchedCount: (Int) -> Unit = {},
    syncedWatched: Int? = null,
    onOpen: (String) -> Unit,
    onOpenEpisodeComment: (episodeId: String, title: String?) -> Unit = { _, _ -> },
    onOpenPosterGallery: () -> Unit = {},
    onOpenCoverGallery: () -> Unit = {},
    onOpenMovieCuplix: () -> Unit = {},
    onOpenMovieContributors: () -> Unit = {},
    onPlay: (episodeId: String, title: String, movieId: String?, epIndex: String?) -> Unit,
) {
    val title = movie?.title.orEmpty()
    val episodeUi by viewModel.episodeList.collectAsStateWithLifecycle()
    val sideUi by viewModel.side.collectAsStateWithLifecycle()
    val aniZip by viewModel.aniZip.collectAsStateWithLifecycle()
    val episodeFlags by viewModel.episodeFlags.collectAsStateWithLifecycle()
    val vmScores by viewModel.scores.collectAsStateWithLifecycle()
    val scores =
        if (vmScores.malLoaded ||
            vmScores.aniListLoaded ||
            vmScores.malScore != null ||
            vmScores.aniListScore != null
        ) {
            vmScores
        } else {
            initialScores
        }
    LaunchedEffect(movie?.id) {
        viewModel.loadAniZip(movie?.id)
        viewModel.loadEpisodeFlags(movie?.id)
    }
    val artworkOverrides by ArtworkOverrides.overrides.collectAsStateWithLifecycle()
    val logoMode = artworkOverrides[movie?.id]?.clearLogoMode ?: com.uwu.animex.data.local.ClearLogoMode.OFF
    val clearLogoUrl by viewModel.clearLogoUrl.collectAsStateWithLifecycle()
    LaunchedEffect(movie?.id, logoMode) {
        viewModel.ensureClearLogo()
    }
    val homeLayout by HomeSectionPrefs.layout.collectAsStateWithLifecycle()
    val cuplixEnabled = homeLayout.isVisible(HomeSection.Cuplix)
    val episodes = episodeUi.episodes.ifEmpty { initialEpisodes }
    val loadingMore = episodeUi.loadingMore
    val hasMore = episodeUi.hasMore
    val oldestEps = episodeUi.oldestEps
    val oldestHasMore = episodeUi.oldestHasMore
    val oldestLoading = episodeUi.oldestLoading
    val latestNow = episodeUi.latestNow
    val characters = sideUi.characters
    val charactersLoading = sideUi.charactersLoading
    val trailers = sideUi.trailers.ifEmpty { initialTrailers }
    val trailersLoading = sideUi.trailersLoading
    val themes = sideUi.themes
    val themesLoading = sideUi.themesLoading
    val oldest = episodeSort == EpisodeSort.Oldest
    val synced = rememberSyncedWatched(id, movie?.id)
    val source = synced.source
    LaunchedEffect(movie?.id, source, aniZip?.mappings?.malId, aniZip?.mappings?.aniListId) {
        viewModel.loadScores(movie?.id ?: id, source)
    }
    val malWatched = synced.watched
    val history by History.items.collectAsStateWithLifecycle()
    val histIdx =
        remember(history, id, movie?.id) {
            history.firstOrNull { it.id == id || it.id == movie?.id }?.episode_index
        }
    val histEpId =
        remember(history, id, movie?.id) {
            history.firstOrNull { it.id == id || it.id == movie?.id }?.episode_id
        }
    val histDone by remember(histEpId) {
        Progress.watchFlow(histEpId).map { Progress.isDoneWatch(it) }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = Progress.isDone(histEpId))
    val totalEps = episodes.mapNotNull { it.index?.toIntOrNull() }.maxOrNull() ?: episodes.size
    LaunchedEffect(totalEps) { onEpisodeCount(totalEps) }
    val watches by Progress.watches.collectAsStateWithLifecycle()
    val unwatchedCount =
        remember(episodes, oldestEps, initialEpisodes, watches, source, syncedWatched) {
            val local = source == SyncSource.LOCAL
            (episodes + oldestEps + initialEpisodes)
                .filter { it.id != null }
                .distinctBy { it.id }
                .count { ep ->
                    val done =
                        if (local) {
                            Progress.isDoneWatch(watches[ep.id])
                        } else {
                            syncedWatched != null &&
                                (
                                    ep.index
                                        ?.trim()
                                        ?.toIntOrNull()
                                        ?.let { it <= syncedWatched } ?: false
                                )
                        }
                    !done
                }
        }
    LaunchedEffect(unwatchedCount) { onUnwatchedCount(unwatchedCount) }

    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current

    fun episodeByIndex(
        list: List<Episode>,
        index: String?,
    ): Episode? {
        if (index.isNullOrBlank()) return null
        return list.firstOrNull { it.index == index }
    }

    fun firstInList(list: List<Episode>): Episode? =
        list
            .minByOrNull { it.index?.toDoubleOrNull() ?: Double.MAX_VALUE }
            ?.takeIf { (it.index?.toDoubleOrNull() ?: Double.MAX_VALUE) <= 1.0 }

    fun nextIndexOf(index: String?): String? = index?.toIntOrNull()?.plus(1)?.toString()

    val localPlay =
        remember(
            id,
            episodes,
            initialEpisodes,
            oldestEps,
            initialFirstEpisode,
            histIdx,
            histEpId,
            histDone,
            malWatched,
        ) {
            val pool = if (episodes.isNotEmpty()) episodes else initialEpisodes
            val first = firstInList(pool) ?: firstInList(oldestEps) ?: initialFirstEpisode
            val resume =
                episodeByIndex(pool, histIdx)
                    ?: histEpId?.let { eid -> pool.firstOrNull { it.id == eid } }

            val malNextIdx =
                malWatched
                    ?.takeIf { it in 1 until Int.MAX_VALUE }
                    ?.plus(1)
                    ?.toString()
            val malNext = episodeByIndex(pool, malNextIdx)

            val resumeDone =
                resume != null &&
                    (
                        Progress.isDone(resume.id) || histDone
                    )
            val continueIdx = if (malNext == null && resumeDone) nextIndexOf(histIdx ?: resume.index) else null
            val continueNext = episodeByIndex(pool, continueIdx)

            when {
                malNext != null ->
                    PlayTarget(malNext, kind = PlayKind.ContinueNext)

                continueNext != null ->
                    PlayTarget(continueNext, kind = PlayKind.ContinueNext)

                resume != null && !resumeDone ->
                    PlayTarget(resume, kind = PlayKind.Resume)

                first != null ->
                    PlayTarget(first, kind = PlayKind.Play)
                else -> null
            }
        }

    val currentPool = if (episodes.isNotEmpty()) episodes else initialEpisodes
    val hasAnyEpisode = currentPool.isNotEmpty() || oldestEps.isNotEmpty() || initialFirstEpisode != null
    val needIdx: String? =
        remember(hasAnyEpisode, currentPool, malWatched, histIdx, histDone) {
            if (!hasAnyEpisode) {
                null
            } else {
                when {
                    malWatched != null &&
                        malWatched in 1 until Int.MAX_VALUE &&
                        episodeByIndex(currentPool, (malWatched + 1).toString()) == null ->
                        (malWatched + 1).toString()
                    histIdx != null && episodeByIndex(currentPool, histIdx) == null -> histIdx
                    histIdx != null && histDone && episodeByIndex(currentPool, nextIndexOf(histIdx)) == null ->
                        nextIndexOf(histIdx)
                    else -> null
                }
            }
        }

    var enrichedPlay by remember(id) { mutableStateOf<PlayTarget?>(null) }
    var enriching by remember(id) { mutableStateOf(false) }

    var enrichDone by remember(id, needIdx) { mutableStateOf(needIdx == null) }

    LaunchedEffect(id, needIdx, histIdx, histEpId, histDone, malWatched, localPlay?.episode?.id) {
        val pool = currentPool

        if (needIdx == null) {
            enrichedPlay = null
            enriching = false
            enrichDone = true
            return@LaunchedEffect
        }
        if (localPlay != null && episodeByIndex(pool, needIdx) != null) {
            enrichedPlay = null
            enriching = false
            enrichDone = true
            return@LaunchedEffect
        }

        enriching = true
        try {
            val found =
                runCatching {
                    when (
                        val lookup =
                            Api.lookupNextEpisode(
                                id,
                                needIdx.toIntOrNull()?.minus(1)?.toString() ?: needIdx,
                                requireServers = false,
                            )
                    ) {
                        is Api.NextEpisodeLookup.Exists -> lookup.episode
                        else -> {
                            if (episodeByIndex(pool, needIdx) == null) {
                                Api.findEpisode(id, needIdx)
                            } else {
                                null
                            }
                        }
                    }
                }.getOrNull()

            if (found != null) {
                viewModel.appendEpisodeIfMissing(found)
                val kind =
                    when {
                        malWatched != null &&
                            malWatched in 1 until Int.MAX_VALUE &&
                            found.index?.toIntOrNull() == malWatched + 1 -> PlayKind.ContinueNext
                        histIdx != null && found.index != null && found.index != histIdx -> PlayKind.ContinueNext

                        histIdx != null && found.index == histIdx && !histDone -> PlayKind.Resume
                        else -> PlayKind.Play
                    }
                enrichedPlay = PlayTarget(found, kind)
            } else {
                enrichedPlay = null
            }
        } finally {
            enriching = false
            enrichDone = true
        }
    }

    val playTargetState = enrichedPlay ?: localPlay
    val playTarget = playTargetState?.episode
    val isResumeTarget = playTargetState?.kind == PlayKind.Resume
    val isContinueNext = playTargetState?.kind == PlayKind.ContinueNext

    val hasProgress = histIdx != null || (malWatched != null && malWatched > 0)
    val playResolving =
        playTarget == null &&
            hasAnyEpisode &&
            hasProgress &&
            needIdx != null &&
            (enriching || !enrichDone)

    var actionEp by remember { mutableStateOf<Episode?>(null) }
    var externalEpId by rememberSaveable { mutableStateOf<String?>(null) }
    val externalLauncher =
        rememberExternalLauncher { data ->
            externalEpId?.let { ExternalPlayer.record(it, data) }
            externalEpId = null
        }

    fun isEpisodeDone(ep: Episode): Boolean {
        val doneInSync =
            malWatched != null &&
                (
                    ep.index
                        ?.trim()
                        ?.toIntOrNull()
                        ?.let { it <= malWatched } ?: false
                )
        return Progress.isDoneWatch(Progress.watchOf(ep.id)) || doneInSync
    }

    fun hasUnwatchedBefore(ep: Episode): Boolean {
        val target = ep.index?.trim()?.toDoubleOrNull() ?: return false
        val previous =
            (episodes + oldestEps + initialEpisodes)
                .mapNotNull { e ->
                    e.index
                        ?.trim()
                        ?.toDoubleOrNull()
                        ?.takeIf { it < target }
                        ?.let { it to e }
                }.maxByOrNull { it.first }
                ?.second
        if (previous != null) return !isEpisodeDone(previous)
        return target > 1.0
    }

    fun episodeLabel(ep: Episode) = "Episode ${ep.index.orEmpty()}".trim()

    fun syncWatched(episode: Int) {
        val m = movie?.let { it.copy(id = it.id ?: id) } ?: return
        if (Bookmarks.status(m.id) != WatchStatus.COMPLETED) {
            Bookmarks.setStatus(m, WatchStatus.WATCHING)
        }
        MalTracker.episodeWatched(m, episode)
        AniListTracker.episodeWatched(m, episode)
    }

    fun openInBrowser(ep: Episode) {
        val epId = ep.id ?: return
        scope.launch {
            runSuspendCatching { Api.servers(epId) }
                .onSuccess { all ->
                    val link = all.browserLink()
                    if (link == null) {
                        snackbar.show(scope, AppStrings.get(R.string.str_no_server_available_to_open_in))
                    } else {
                        runCatching {
                            ctx.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }.onFailure { snackbar.show(scope, AppStrings.get(R.string.str_no_browser_found_to_open_the)) }
                    }
                }.onFailure {
                    snackbar.show(scope, AppStrings.get(R.string.fmt_failed_to_load_servers, it.toUserMessage()))
                }
        }
    }

    fun openInExternal(ep: Episode) {
        val epId = ep.id ?: return
        scope.launch {
            runSuspendCatching { Api.servers(epId) }
                .onSuccess { all ->
                    val link = all.bestDirect()?.link
                    if (link == null) {
                        snackbar.show(scope, AppStrings.get(R.string.str_no_server_available_for_external_player))
                    } else {
                        movie?.let { History.stage(it.copy(id = it.id ?: id), ep.index, epId) }
                        externalEpId = epId
                        ExternalPlayer.open(ctx, externalLauncher, epId, link, "$title - Ep ${ep.index.orEmpty()}")
                    }
                }.onFailure {
                    snackbar.show(scope, AppStrings.get(R.string.fmt_failed_to_load_servers, it.toUserMessage()))
                }
        }
    }

    fun advanceContinueWatching(
        ep: Episode,
        maxIndex: Double,
    ) {
        val entry = history.firstOrNull { it.id == id || it.id == movie?.id } ?: return
        val entryId = entry.id ?: return
        val covered =
            entry.episode_id == ep.id ||
                (
                    entry.episode_index
                        ?.trim()
                        ?.toDoubleOrNull()
                        ?.let { it <= maxIndex } ?: false
                )
        if (!covered) return
        scope.launch {
            when (val next = Api.lookupNextEpisode(entryId, ep.index)) {
                is Api.NextEpisodeLookup.Exists ->
                    History.record(Movie(id = entryId), next.episode.index, next.episode.id)
                Api.NextEpisodeLookup.NoNext -> History.remove(entryId)
                Api.NextEpisodeLookup.Unknown -> Unit
            }
        }
    }

    fun toggleWatched(
        ep: Episode,
        watched: Boolean,
    ) {
        val epId = ep.id ?: return
        if (watched) {
            Progress.markUnwatched(epId)
            snackbar.show(scope, AppStrings.get(R.string.fmt_marked_as_unwatched, episodeLabel(ep)))
        } else {
            Progress.markDone(listOf(epId))
            advanceContinueWatching(ep, ep.index?.trim()?.toDoubleOrNull() ?: return)
            ep.index
                .trim()
                .toIntOrNull()
                ?.let(::syncWatched)
            snackbar.show(scope, AppStrings.get(R.string.fmt_marked_as_watched, episodeLabel(ep)))
        }
    }

    fun markWatchedUpTo(ep: Episode) {
        val target = ep.index?.trim()?.toDoubleOrNull() ?: return
        scope.launch {
            val fetched = runSuspendCatching { Api.allEpisodes(id) }.getOrDefault(emptyList())
            val pool =
                (fetched + episodes + oldestEps + initialEpisodes + ep)
                    .distinctBy { it.id ?: "${it.index}-${it.title}" }
            val ids =
                pool.mapNotNull { e ->
                    val epId = e.id ?: return@mapNotNull null
                    val idx = e.index?.trim()?.toDoubleOrNull() ?: return@mapNotNull null
                    epId.takeIf { idx <= target }
                }
            Progress.markDone(ids)
            advanceContinueWatching(ep, target)
            ep.index
                .trim()
                .toIntOrNull()
                ?.let(::syncWatched)
            snackbar.show(scope, AppStrings.get(R.string.fmt_marked_as_watched_up_to, episodeLabel(ep)))
        }
    }

    actionEp?.let { ep ->
        EpisodeActionSheet(
            watched = isEpisodeDone(ep),
            canUnwatch = source == SyncSource.LOCAL,
            canMarkUpTo = hasUnwatchedBefore(ep),
            onDismiss = { actionEp = null },
            onBrowser = {
                actionEp = null
                openInBrowser(ep)
            },
            onExternal = {
                actionEp = null
                openInExternal(ep)
            },
            onToggleWatched = {
                actionEp = null
                toggleWatched(ep, isEpisodeDone(ep))
            },
            onWatchedUpTo = {
                actionEp = null
                markWatchedUpTo(ep)
            },
            onDiscussion =
                if (AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle().value) {
                    {
                        val epId = ep.id
                        actionEp = null
                        if (!epId.isNullOrBlank()) {
                            onOpenEpisodeComment(epId, episodeLabel(ep))
                        }
                    }
                } else {
                    null
                },
        )
    }

    val download =
        rememberEpisodeDownload(
            animeTitle = title,
            movieId = id,
            movie = movie,
            snackbar = snackbar,
        )

    val play: (Episode) -> Unit = { ep ->
        ep.id?.let { epId ->
            movie?.let { History.stage(it.copy(id = it.id ?: id), ep.index, epId) }
            onPlay(epId, "$title - Ep ${ep.index.orEmpty()}", id, ep.index)
        }
    }

    fun loadMore() {
        viewModel.loadMoreEpisodes()
    }

    fun loadMoreOldest() {
        if (oldestLoading || !oldestHasMore) return
        scope.launch {
            val ok = viewModel.loadMoreOldest()
            if (!ok &&
                viewModel.episodeList.value.oldestEps
                    .isEmpty()
            ) {
                onEpisodeSortChange(EpisodeSort.Newest)
                snackbar.show(scope, AppStrings.get(R.string.str_failed_to_load_oldest_episodes_please))
            }
        }
    }

    LaunchedEffect(id, latestNow, oldestHasMore, oldestEps.size) {
        viewModel.mergeNewerIntoOldest(initialEpisodes)
    }

    LaunchedEffect(oldest) {
        episodeState.scrollToItem(0)
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val info = episodeState.layoutInfo
            val total = info.totalItemsCount
            if (total == 0) return@derivedStateOf false
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= total - 4
        }
    }
    LaunchedEffect(
        oldest,
        tab,
        isWaitingStatus,
        shouldLoadMore,
        hasMore,
        loadingMore,
        oldestHasMore,
        oldestLoading,
        oldestEps.size,
    ) {
        if (oldest) {
            if (oldestEps.isEmpty() && !oldestHasMore && !oldestLoading) {
                onEpisodeSortChange(EpisodeSort.Newest)
            } else if (!isWaitingStatus && tab == 1 && (oldestEps.isEmpty() || shouldLoadMore)) {
                loadMoreOldest()
            }
        } else if (!isWaitingStatus && shouldLoadMore && hasMore && !loadingMore) {
            loadMore()
        }
    }

    LaunchedEffect(movie?.id, movie?.title) {
        if (movie != null) {
            viewModel.loadCharacters(movie)
            viewModel.loadThemes(movie)
        }
    }

    val episodeFallbackImage =
        movie?.image_cover?.takeIf { it.isNotBlank() } ?: movie?.image_poster?.takeIf { it.isNotBlank() }
    Box(modifier = modifier.fillMaxSize()) {
        androidx.compose.animation.AnimatedVisibility(
            visible = !episodeSearchExpanded,
            enter =
                fadeIn(tween(220, delayMillis = 60, easing = LinearOutSlowInEasing)) +
                    scaleIn(tween(280, easing = AppMotion.EaseOutQuint), initialScale = 0.96f),
            exit =
                fadeOut(tween(110, easing = FastOutLinearInEasing)) +
                    scaleOut(tween(180, easing = FastOutLinearInEasing), targetScale = 0.96f),
            modifier = Modifier.fillMaxSize(),
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = true,
                overscrollEffect = null,
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxSize(),
            ) { currentTab ->
                when (currentTab) {
                    0 ->
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().appScrollEndHaptic(),
                            state = infoState,
                            contentPadding =
                                androidx.compose.foundation.layout.PaddingValues(
                                    top = (if (isLandscape()) 0.dp else 8.dp) + LocalTopInset.current,
                                    bottom = LocalBottomInset.current,
                                ),
                        ) {
                            item(key = "header", contentType = "header") {
                                Header(
                                    id = id,
                                    movie,
                                    episodes,
                                    playTarget = playTarget,
                                    isResume = isResumeTarget,
                                    isContinueNext = isContinueNext,
                                    resolving = playResolving,
                                    histIdx = histIdx,
                                    onPlay = play,
                                    isWaiting = isWaitingStatus,
                                    onOpenPosters = onOpenPosterGallery,
                                    onOpenCovers = onOpenCoverGallery,
                                    cuplixEnabled = cuplixEnabled,
                                    onOpenMovieCuplix = onOpenMovieCuplix,
                                    onOpenMovieContributors = onOpenMovieContributors,
                                    scores = scores,
                                    syncSource = source,
                                    clearLogoUrl = clearLogoUrl,
                                    onOpen = onOpen,
                                    snackbar = snackbar,
                                )
                            }
                            item(key = "themes", contentType = "themes") {
                                DetailThemesSection(
                                    movie = movie,
                                    themes = themes,
                                    loading = themesLoading,
                                )
                            }
                            item(key = "trailers", contentType = "trailers") {
                                TrailerRow(trailers = trailers, loading = trailersLoading)
                            }
                            item(key = "header-spacer") {
                                val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
                                Spacer(
                                    Modifier.height(
                                        fabClearance(stacked = if (animeinAccountEnabled) 52.dp else 0.dp),
                                    ),
                                )
                            }
                        }
                    1 ->
                        if (isWaitingStatus) {
                            EpisodesNotAiredTab(Modifier.fillMaxSize())
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize().appScrollEndHaptic(),
                                state = episodeState,
                                contentPadding =
                                    androidx.compose.foundation.layout.PaddingValues(
                                        top = 12.dp + LocalTopInset.current,
                                        bottom = fabClearance(stacked = 52.dp) + LocalBottomInset.current,
                                    ),
                            ) {
                                items(
                                    if (oldest) oldestEps else episodes,
                                    key = { it.id ?: "${it.index}-${it.title}" },
                                    contentType = { "episode" },
                                ) { ep ->
                                    val epNum = ep.index?.trim()?.toIntOrNull()
                                    val epDownload by remember(ep.id) { Downloads.itemFlow(ep.id) }
                                        .collectAsStateWithLifecycle(initialValue = Downloads.item(ep.id))
                                    EpisodeRow(
                                        ep,
                                        fallbackImage = episodeFallbackImage,
                                        download = epDownload,
                                        malWatched = malWatched,
                                        onDownload = { download(ep) },
                                        onLongClick = { actionEp = ep },
                                        meta = epNum?.let { aniZip?.episodes?.get(it) },
                                        isFiller = episodeFlags.isFiller(epNum),
                                        isRecap = episodeFlags.isRecap(epNum),
                                        modifier = Modifier,
                                    ) { play(ep) }
                                }
                                if (if (oldest) oldestLoading else loadingMore) {
                                    items(
                                        count = 12,
                                        key = { "episode-placeholder-$it" },
                                        contentType = { "episodePlaceholder" },
                                    ) { EpisodeRowPlaceholder() }
                                }
                            }
                        }
                    2 ->
                        SeasonListTab(
                            seasons = seasons,
                            currentId = movie?.id ?: id,
                            listState = seasonState,
                            modifier = Modifier.fillMaxSize(),
                            onOpen = onOpen,
                        )
                    else ->
                        CharacterListTab(
                            characters = characters,
                            loading = charactersLoading,
                            listState = characterState,
                            modifier = Modifier.fillMaxSize(),
                        )
                }
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = episodeSearchExpanded,
            enter =
                fadeIn(tween(220, delayMillis = 50, easing = LinearOutSlowInEasing)) +
                    slideInVertically(tween(280, easing = AppMotion.EaseOutQuint)) { it / 16 },
            exit =
                fadeOut(tween(110, easing = FastOutLinearInEasing)) +
                    slideOutVertically(tween(180, easing = FastOutLinearInEasing)) { it / 16 },
            modifier = Modifier.fillMaxSize(),
        ) {
            val allLoadedEpisodes =
                remember(episodes, oldestEps) {
                    (episodes + oldestEps).distinctBy { it.id ?: "${it.index}-${it.title}" }
                }
            EpisodeSearchBody(
                movieId = movie?.id ?: id,
                query = episodeQuery,
                episodes = allLoadedEpisodes,
                aniZip = aniZip,
                episodeFlags = episodeFlags,
                episodeFallbackImage = episodeFallbackImage,
                malWatched = malWatched,
                onDownload = { download(it) },
                onLongClick = { ep -> actionEp = ep },
                onPlay = { ep ->
                    onCloseEpisodeSearch()
                    play(ep)
                },
            )
        }
    }
}

@Composable
private fun EpisodeSearchBody(
    movieId: String,
    query: String,
    episodes: List<Episode>,
    aniZip: AniZipInfo?,
    episodeFlags: TenraiEpisodeFlags,
    episodeFallbackImage: String?,
    malWatched: Int?,
    onDownload: (Episode) -> Unit,
    onLongClick: (Episode) -> Unit,
    onPlay: (Episode) -> Unit,
) {
    var remoteMatch by remember(movieId) { mutableStateOf<Episode?>(null) }
    var searchingRemote by remember(movieId) { mutableStateOf(false) }

    val localMatches =
        remember(episodes, query) {
            val q = query.trim()
            if (q.isEmpty()) {
                episodes
            } else {
                val exact = mutableListOf<Episode>()
                val partial = mutableListOf<Episode>()
                for (ep in episodes) {
                    val idx = ep.index?.trim().orEmpty()
                    when {
                        idx.equals(q, ignoreCase = true) -> exact += ep
                        idx.contains(q, ignoreCase = true) -> partial += ep
                    }
                }
                exact + partial
            }
        }

    val hasExactLocal =
        remember(localMatches, query) {
            val q = query.trim()
            q.isNotEmpty() && localMatches.any { it.index?.trim().equals(q, ignoreCase = true) }
        }

    LaunchedEffect(movieId, query, hasExactLocal) {
        val q = query.trim()
        remoteMatch = null
        if (q.isBlank() || hasExactLocal || q.toDoubleOrNull() == null) {
            searchingRemote = false
            return@LaunchedEffect
        }
        searchingRemote = true
        delay(300L)
        remoteMatch = runSuspendCatching { Api.findEpisode(movieId, q) }.getOrNull()
        searchingRemote = false
    }

    val results =
        remember(localMatches, remoteMatch) {
            val r = remoteMatch
            if (r != null && localMatches.none { it.id == r.id }) {
                listOf(r) + localMatches
            } else {
                localMatches
            }
        }

    val bottomInset =
        WindowInsets.navigationBars
            .union(WindowInsets.ime)
            .asPaddingValues()
            .calculateBottomPadding()
    val barBottom = if (isLandscape()) 64.dp else LocalTopInset.current
    val topInset = barBottom + 16.dp
    // EpisodeRow already has 4.dp vertical padding, so 12.dp + 4.dp = 16.dp visual gap
    val listTopInset = barBottom + 12.dp

    when {
        searchingRemote && results.isEmpty() -> {
            Box(
                modifier = Modifier.fillMaxSize().padding(top = topInset, bottom = bottomInset),
                contentAlignment = Alignment.Center,
            ) {
                AppLoadingIndicator()
            }
        }
        results.isEmpty() -> {
            AnimatedEmptyState(
                icon = SolarIcons.LineDuotone.MagnifierSlash.imageVector,
                title = AppStrings.get(R.string.str_search_episode_empty),
                modifier = Modifier.fillMaxSize().padding(top = topInset, bottom = bottomInset),
            )
        }
        else -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize().appScrollEndHaptic(),
                contentPadding = PaddingValues(top = listTopInset, bottom = bottomInset + 12.dp),
            ) {
                items(
                    results,
                    key = { it.id ?: "${it.index}-${it.title}" },
                    contentType = { "episode-search" },
                ) { ep ->
                    val epNum = ep.index?.trim()?.toIntOrNull()
                    val epDownload by remember(ep.id) { Downloads.itemFlow(ep.id) }
                        .collectAsStateWithLifecycle(initialValue = Downloads.item(ep.id))
                    EpisodeRow(
                        ep,
                        fallbackImage = episodeFallbackImage,
                        download = epDownload,
                        malWatched = malWatched,
                        onDownload = { onDownload(ep) },
                        onLongClick = { onLongClick(ep) },
                        meta = epNum?.let { aniZip?.episodes?.get(it) },
                        isFiller = episodeFlags.isFiller(epNum),
                        isRecap = episodeFlags.isRecap(epNum),
                        modifier = Modifier,
                    ) { onPlay(ep) }
                }
            }
        }
    }
}
