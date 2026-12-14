@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.uwu.animex.ui.detail

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.core.notification.BatteryOptimization
import com.uwu.animex.data.anilist.AniListTracker
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.download.Downloads
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.Bookmarks
import com.uwu.animex.data.local.CuplixPrefs
import com.uwu.animex.data.local.History
import com.uwu.animex.data.local.Progress
import com.uwu.animex.data.local.WatchStatus
import com.uwu.animex.data.mal.MalTracker
import com.uwu.animex.data.model.Cuplix
import com.uwu.animex.data.model.Episode
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.model.Server
import com.uwu.animex.data.tracker.SyncSource
import com.uwu.animex.ui.character.CharacterListTab
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.BatteryOptimizationDialog
import com.uwu.animex.ui.common.CuplixCardPlaceholder
import com.uwu.animex.ui.common.CuplixRow
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogOptionRow
import com.uwu.animex.ui.common.EpisodeRowPlaceholder
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.SheetOptionItem
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.fabClearance
import com.uwu.animex.ui.common.icon
import com.uwu.animex.ui.common.isLandscape
import com.uwu.animex.ui.common.label
import com.uwu.animex.ui.common.rememberHomeCardScale
import com.uwu.animex.ui.common.rememberSyncedWatched
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.player.ExternalPlayer
import com.uwu.animex.ui.player.rememberExternalLauncher
import com.uwu.animex.ui.util.WindowBlurEffect
import com.uwu.animex.ui.viewmodel.DetailViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import androidx.compose.material.icons.outlined.History as HistoryIcon

internal enum class EpisodeSort(
    private val labelProvider: () -> String,
    val icon: ImageVector,
) {
    Newest({ AppStrings.get(R.string.str_newest_episodes) }, Icons.Outlined.Update),
    Oldest({ AppStrings.get(R.string.str_oldest_episodes) }, Icons.Outlined.HistoryIcon),

    ;

    val label: String
        get() = labelProvider()
}

@Composable
internal fun EpisodeSortSheet(
    current: EpisodeSort,
    onDismiss: () -> Unit,
    onSelect: (EpisodeSort) -> Unit,
) {
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    AppModalBottomSheet(
        modifier = Modifier.statusBarsPadding(),
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        WindowBlurEffect()
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            val entries = EpisodeSort.entries
            entries.forEachIndexed { index, sort ->
                SheetOptionItem(
                    index = index,
                    count = entries.size,
                    icon = sort.icon,
                    label = sort.label,
                    selected = sort == current,
                    onClick = { onSelect(sort) },
                )
            }
        }
    }
}

@Composable
internal fun isScrollingUp(listState: LazyListState): Boolean {
    var previousIndex by remember(listState) { mutableIntStateOf(listState.firstVisibleItemIndex) }
    var previousOffset by remember(listState) { mutableIntStateOf(listState.firstVisibleItemScrollOffset) }
    return remember(listState) {
        derivedStateOf {
            val up =
                if (previousIndex != listState.firstVisibleItemIndex) {
                    previousIndex > listState.firstVisibleItemIndex
                } else {
                    previousOffset >= listState.firstVisibleItemScrollOffset
                }
            previousIndex = listState.firstVisibleItemIndex
            previousOffset = listState.firstVisibleItemScrollOffset
            up
        }
    }.value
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
    viewModel: DetailViewModel,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState,
    tab: Int,
    isWaitingStatus: Boolean = false,
    infoState: LazyListState,
    episodeState: LazyListState,
    seasonState: LazyListState,
    characterState: LazyListState,
    episodeSort: EpisodeSort,
    onEpisodeSortChange: (EpisodeSort) -> Unit,
    onEpisodeCount: (Int) -> Unit,
    onUnwatchedCount: (Int) -> Unit = {},
    syncedWatched: Int? = null,
    onOpen: (String) -> Unit,
    onOpenEpisodeComment: (episodeId: String, title: String?) -> Unit = { _, _ -> },
    onOpenPosterGallery: () -> Unit = {},
    onOpenCoverGallery: () -> Unit = {},
    onPlayCuplix: (Cuplix) -> Unit = {},
    onPlay: (episodeId: String, title: String, movieId: String?, epIndex: String?) -> Unit,
) {
    val title = movie?.title.orEmpty()
    val episodeUi by viewModel.episodeList.collectAsStateWithLifecycle()
    val sideUi by viewModel.side.collectAsStateWithLifecycle()
    val aniZip by viewModel.aniZip.collectAsStateWithLifecycle()
    val episodeFlags by viewModel.episodeFlags.collectAsStateWithLifecycle()
    LaunchedEffect(movie?.id) {
        viewModel.loadAniZip(movie?.id)
        viewModel.loadEpisodeFlags(movie?.id)
    }
    val cuplixEnabled by CuplixPrefs.enabled.collectAsStateWithLifecycle()
    var cuplixSort by rememberSaveable(id) { mutableStateOf("NEW") }
    var movieCuplix by remember(id) { mutableStateOf<List<Cuplix>>(emptyList()) }
    var movieCuplixLoading by remember(id) { mutableStateOf(false) }
    var movieCuplixLoaded by remember(id) { mutableStateOf(false) }
    val resolvedMovieId = movie?.id?.takeIf { it.isNotBlank() } ?: id
    LaunchedEffect(resolvedMovieId, cuplixSort, cuplixEnabled) {
        if (!cuplixEnabled) {
            movieCuplix = emptyList()
            movieCuplixLoading = false
            return@LaunchedEffect
        }
        movieCuplixLoading = true
        movieCuplix = runSuspendCatching { Api.movieCuplix(resolvedMovieId, page = 1, type = cuplixSort) }.getOrDefault(emptyList())
        movieCuplixLoading = false
        movieCuplixLoaded = true
    }
    val episodes = episodeUi.episodes.ifEmpty { initialEpisodes }
    val loadingMore = episodeUi.loadingMore
    val hasMore = episodeUi.hasMore
    val oldestEps = episodeUi.oldestEps
    val oldestHasMore = episodeUi.oldestHasMore
    val oldestLoading = episodeUi.oldestLoading
    val latestNow = episodeUi.latestNow
    val characters = sideUi.characters
    val charactersLoading = sideUi.charactersLoading
    val trailers = sideUi.trailers
    val trailersLoading = sideUi.trailersLoading
    val oldest = episodeSort == EpisodeSort.Oldest
    val synced = rememberSyncedWatched(id, movie?.id)
    val source = synced.source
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
    var pendingEp by remember { mutableStateOf<Episode?>(null) }
    var pick by remember { mutableStateOf<Pair<Episode, List<Server>>?>(null) }
    var showBatteryDialog by remember { mutableStateOf(false) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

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

    var enrichedPlay by remember(id) { mutableStateOf<PlayTarget?>(null) }
    var enriching by remember(id) { mutableStateOf(false) }

    var enrichDone by remember(id, histIdx, malWatched) { mutableStateOf(false) }

    LaunchedEffect(id, histIdx, histEpId, histDone, malWatched, localPlay?.episode?.id) {
        val pool = if (episodes.isNotEmpty()) episodes else initialEpisodes

        val needIdx: String? =
            when {
                malWatched != null &&
                    malWatched in 1 until Int.MAX_VALUE &&
                    episodeByIndex(pool, (malWatched + 1).toString()) == null ->
                    (malWatched + 1).toString()
                histIdx != null && episodeByIndex(pool, histIdx) == null -> histIdx
                histIdx != null && histDone && episodeByIndex(pool, nextIndexOf(histIdx)) == null ->
                    nextIndexOf(histIdx)
                else -> null
            }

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

    val hasProgress = histIdx != null || malWatched != null
    val playResolving = playTarget == null && hasProgress && (enriching || !enrichDone)

    fun startDownload(
        ep: Episode,
        server: Server,
    ) {
        val epId = ep.id ?: return
        val link = server.link ?: return
        Downloads.enqueue(
            ctx,
            epId,
            link,
            Downloads.Meta(
                movieId = movie?.id ?: id,
                movieTitle = title,
                epIndex = ep.index,
                epTitle = ep.title,
                image = movie?.image_poster,
                quality = server.quality,
                views = movie?.views,
                favorites = movie?.favorites,
            ),
        )
        snackbar.show(scope, AppStrings.get(R.string.fmt_downloading_episode, ep.index.orEmpty()))
        if (BatteryOptimization.shouldPrompt(ctx)) showBatteryDialog = true
    }

    fun loadServers(ep: Episode) {
        val epId = ep.id ?: return
        scope.launch {
            runSuspendCatching { Api.servers(epId) }
                .onSuccess { all ->
                    val direct =
                        all
                            .filter { it.isDirect && !it.link.isNullOrBlank() }
                            .sortedByDescending { it.qualityValue }
                    when {
                        direct.isEmpty() ->
                            snackbar.show(scope, AppStrings.get(R.string.str_no_server_available_for_download))
                        direct.size == 1 -> startDownload(ep, direct.first())
                        else -> pick = ep to direct
                    }
                }.onFailure {
                    snackbar.show(scope, AppStrings.get(R.string.fmt_failed_to_load_servers, it.toUserMessage()))
                }
        }
    }

    fun proceedDownload(ep: Episode) {
        if (!asked &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            asked = true
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        loadServers(ep)
    }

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

    val folderPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            val ep = pendingEp
            pendingEp = null
            if (uri == null) return@rememberLauncherForActivityResult
            Downloads.setFolder(ctx, uri)
            if (ep != null) proceedDownload(ep)
        }

    if (showBatteryDialog) {
        BatteryOptimizationDialog(
            onDismiss = { showBatteryDialog = false },
            title = AppStrings.get(R.string.str_keep_downloads_running_smoothly),
            message =
                AppStrings.get(R.string.str_battery_saver_may_interrupt_animex_downloads) +
                    AppStrings.get(R.string.str_disable_battery_restrictions_for_animex_so_2),
        )
    }

    pick?.let { (ep, servers) ->
        AppDialog(
            icon = Icons.Outlined.Download,
            onDismiss = { pick = null },
            title = AppStrings.get(R.string.str_which_quality_do_you_prefer),
            text = {
                Column {
                    servers.forEach { sv ->
                        DialogOptionRow(
                            label =
                                sv.quality?.takeIf { it.isNotBlank() } ?: sv.name?.takeIf { it.isNotBlank() }
                                    ?: AppStrings.get(R.string.str_default),
                            selected = false,
                        ) {
                            pick = null
                            startDownload(ep, sv)
                        }
                    }
                }
            },
            confirmButton = { DialogCancelButton(AppStrings.get(R.string.action_cancel)) { pick = null } },
        )
    }

    val download: (Episode) -> Unit = { ep ->
        val folderOk =
            Downloads.folderUri.value?.let { u ->
                runCatching {
                    DocumentFile.fromTreeUri(ctx, Uri.parse(u))?.canWrite() == true
                }.getOrDefault(false)
            } == true
        if (folderOk) {
            proceedDownload(ep)
        } else {
            pendingEp = ep
            folderPicker.launch(Downloads.folderUri.value?.let(Uri::parse))
        }
    }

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
        if (movie != null) viewModel.loadCharacters(movie)
    }

    LaunchedEffect(movie?.id) {
        viewModel.loadTrailers(movie?.id)
    }

    val episodeFallbackImage =
        movie?.image_cover?.takeIf { it.isNotBlank() } ?: movie?.image_poster?.takeIf { it.isNotBlank() }
    AnimatedContent(
        targetState = tab,
        modifier = modifier.fillMaxSize(),
        transitionSpec = { AppMotion.fadeThrough() },
        label = "detail-tab",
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
                        )
                    }
                    item(key = "gallery", contentType = "gallery") {
                        GalleryEntryRow(
                            onOpenPosters = onOpenPosterGallery,
                            onOpenCovers = onOpenCoverGallery,
                        )
                    }
                    item(key = "trailers", contentType = "trailers") {
                        TrailerRow(trailers = trailers, loading = trailersLoading)
                    }
                    if (cuplixEnabled && (movieCuplixLoading || movieCuplix.isNotEmpty())) {
                        item(key = "movie-cuplix", contentType = "cuplix") {
                            MovieCuplixSection(
                                clips = movieCuplix,
                                loading = movieCuplixLoading && !movieCuplixLoaded,
                                sort = cuplixSort,
                                onSortChange = { cuplixSort = it },
                                onPlay = onPlayCuplix,
                            )
                        }
                    }
                    item(key = "header-spacer") { Spacer(Modifier.height(fabClearance())) }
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
                                bottom = fabClearance(stacked = 52.dp) - 4.dp + LocalBottomInset.current,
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


@Composable
private fun MovieCuplixSection(
    clips: List<Cuplix>,
    loading: Boolean,
    sort: String,
    onSortChange: (String) -> Unit,
    onPlay: (Cuplix) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Text(
                text = AppStrings.get(R.string.str_cuplix),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = sort == "NEW",
                    onClick = { onSortChange("NEW") },
                    label = { Text(AppStrings.get(R.string.str_latest)) },
                )
                FilterChip(
                    selected = sort == "likes",
                    onClick = { onSortChange("likes") },
                    label = { Text(AppStrings.get(R.string.str_cuplix_popular)) },
                )
            }
        }
        if (loading) {
            val scale = rememberHomeCardScale()
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                userScrollEnabled = false,
            ) {
                items(4) {
                    CuplixCardPlaceholder(Modifier.width(154.dp * scale))
                }
            }
        } else if (clips.isNotEmpty()) {
            CuplixRow(clips = clips, onPlay = onPlay)
        }
    }
}
