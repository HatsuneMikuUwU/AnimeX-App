@file:OptIn(ExperimentalMaterial3Api::class)

package com.uwu.animex.ui.bookmark

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uwu.animex.R
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.data.anilist.AniFavorite
import com.uwu.animex.data.anilist.AniList
import com.uwu.animex.data.anilist.AniListLibrary
import com.uwu.animex.data.api.TitleMatcher
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.BookmarkEntry
import com.uwu.animex.data.local.Bookmarks
import com.uwu.animex.data.local.WatchStatus
import com.uwu.animex.data.local.byStatus
import com.uwu.animex.data.mal.Mal
import com.uwu.animex.data.mal.MalLibrary
import com.uwu.animex.data.mal.countIn
import com.uwu.animex.data.mal.countRewatching
import com.uwu.animex.data.mal.inRewatching
import com.uwu.animex.data.mal.inStatus
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.tracker.SyncSource
import com.uwu.animex.data.tracker.SyncSourcePref
import com.uwu.animex.sync.LibraryItem
import com.uwu.animex.sync.ListSorting
import com.uwu.animex.sync.SyncWatchType
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.CenterText
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.GridPlaceholder
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalOpenStatusSheet
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.ProgressPosterCard
import com.uwu.animex.ui.common.SheetOptionItem
import com.uwu.animex.ui.common.fabBottomInset
import com.uwu.animex.ui.common.fabClearance
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.icon
import com.uwu.animex.ui.common.invalidateTotalEpisodes
import com.uwu.animex.ui.common.label
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.list.isGridScrollingUp
import com.uwu.animex.ui.local.LocalBookmarkList
import com.uwu.animex.ui.local.LocalProgressCard
import com.uwu.animex.ui.util.WindowBlurEffect
import androidx.compose.foundation.background
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.clip
import com.uwu.animex.ui.theme.isMiuixUi
import com.uwu.animex.ui.viewmodel.BookmarkViewModel
import top.yukonga.miuix.kmp.basic.TabRowWithContour as MiuixTabRowWithContour
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private enum class BookmarkFilter(
    private val labelProvider: () -> String,
    val status: WatchStatus?,
    val icon: ImageVector,
) {
    WATCHING({ WatchStatus.WATCHING.label }, WatchStatus.WATCHING, WatchStatus.WATCHING.icon),
    COMPLETED({ WatchStatus.COMPLETED.label }, WatchStatus.COMPLETED, WatchStatus.COMPLETED.icon),
    ON_HOLD({ WatchStatus.ON_HOLD.label }, WatchStatus.ON_HOLD, WatchStatus.ON_HOLD.icon),
    DROPPED({ WatchStatus.DROPPED.label }, WatchStatus.DROPPED, WatchStatus.DROPPED.icon),
    PLAN_TO_WATCH({ WatchStatus.PLAN_TO_WATCH.label }, WatchStatus.PLAN_TO_WATCH, WatchStatus.PLAN_TO_WATCH.icon),
    REWATCHING({ AppStrings.get(R.string.str_rewatching) }, null, Icons.Outlined.Repeat),
    FAVORITE({ AppStrings.get(R.string.str_favorites) }, null, Icons.Outlined.FavoriteBorder),
    ;

    val label: String
        get() = labelProvider()
}

@Composable
fun BookmarkScreen(
    onOpen: (String) -> Unit,
    viewModel: BookmarkViewModel = viewModel(),
) {
    val malLoggedIn by Mal.loggedIn.collectAsStateWithLifecycle()
    val aniLoggedIn by AniList.loggedIn.collectAsStateWithLifecycle()
    val pref by SyncSourcePref.source.collectAsStateWithLifecycle()
    val source = SyncSourcePref.effective(pref, malLoggedIn, aniLoggedIn)
    val loggedIn = source != SyncSource.LOCAL
    val entries by Bookmarks.entries.collectAsStateWithLifecycle()
    val malLibItems by MalLibrary.items.collectAsStateWithLifecycle()
    val aniLibItems by AniListLibrary.items.collectAsStateWithLifecycle()
    val aniFavorites by AniList.favorites.collectAsStateWithLifecycle()
    val malItems = if (source == SyncSource.ANILIST) aniLibItems else malLibItems
    val sorting by MalLibrary.sorting.collectAsStateWithLifecycle()
    val supportedSorting by MalLibrary.supportedSorting.collectAsStateWithLifecycle()
    val malRefreshing by MalLibrary.refreshing.collectAsStateWithLifecycle()
    val aniRefreshing by AniListLibrary.refreshing.collectAsStateWithLifecycle()
    val refreshing = if (source == SyncSource.ANILIST) aniRefreshing else malRefreshing
    val malLibError by MalLibrary.error.collectAsStateWithLifecycle()
    val aniError by AniListLibrary.error.collectAsStateWithLifecycle()
    val malError = if (source == SyncSource.ANILIST) aniError else malLibError
    val sourceName = source.label
    var filterState by rememberSaveable { mutableStateOf(BookmarkFilter.WATCHING) }

    val filter =
        if ((filterState == BookmarkFilter.FAVORITE && source != SyncSource.ANILIST) ||
            (filterState == BookmarkFilter.REWATCHING && !loggedIn)
        ) {
            BookmarkFilter.WATCHING
        } else {
            filterState
        }
    var showSort by remember { mutableStateOf(false) }
    var showFilter by remember { mutableStateOf(false) }
    val gridState = key(filter, sorting) { rememberLazyGridState() }
    val fabExpanded = isGridScrollingUp(gridState)
    val miuix = isMiuixUi()
    val fabClear = if (miuix) 16.dp else fabClearance(if (loggedIn && filter != BookmarkFilter.FAVORITE) 52.dp else 0.dp)
    val snackbar = remember { SnackbarHostState() }
    var localTick by remember { mutableStateOf(0) }
    var favRefreshing by remember { mutableStateOf(false) }
    val availableFilters =
        remember(source, loggedIn) {
            BookmarkFilter.entries.filter {
                when (it) {
                    BookmarkFilter.FAVORITE -> source == SyncSource.ANILIST
                    BookmarkFilter.REWATCHING -> loggedIn
                    else -> true
                }
            }
        }
    val showSortFab = loggedIn && filter != BookmarkFilter.FAVORITE

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (miuix) {
                val miuixColors = MiuixTheme.colorScheme
                val tabLabels =
                    availableFilters.map { f ->
                        val c = countOf(f, source, entries, malItems, aniFavorites)
                        if (c > 0) "${f.label} ($c)" else f.label
                    }
                val selectedIdx = availableFilters.indexOf(filter).coerceAtLeast(0)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = LocalTopInset.current + 6.dp, start = 16.dp, end = 16.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        MiuixTabRowWithContour(
                            tabs = tabLabels,
                            selectedTabIndex = selectedIdx,
                            onTabSelected = { idx ->
                                availableFilters.getOrNull(idx)?.let { filterState = it }
                            },
                        )
                    }
                    if (showSortFab) {
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(miuixColors.surfaceContainerHigh)
                                .clickable(onClick = hapticClick { showSort = true }),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                sorting.icon,
                                contentDescription = AppStrings.get(R.string.str_sort),
                                modifier = Modifier.size(20.dp),
                                tint = miuixColors.onSurface,
                            )
                        }
                    }
                }
            }
            val scope = rememberCoroutineScope()
            var picking by remember { mutableStateOf<Pair<LibraryItem, List<Movie>>?>(null) }
            var resolving by remember { mutableStateOf<Int?>(null) }
            val openStatus = LocalOpenStatusSheet.current

            LaunchedEffect(source) {
                viewModel.refresh()
            }

            fun movieIdOf(remoteId: Int): String? =
                if (source == SyncSource.ANILIST) AniList.movieIdFor(remoteId) else Mal.movieIdFor(remoteId)

            fun movieIdOfEntry(entry: LibraryItem): String? {
                movieIdOf(entry.malId)?.let { return it }
                if (source != SyncSource.ANILIST) return null
                val viaMal = entry.crossMalId?.let { Mal.movieIdFor(it) } ?: return null
                AniList.link(viaMal, entry.malId)
                return viaMal
            }

            fun linkRemote(
                movieId: String,
                remoteId: Int,
            ) = if (source == SyncSource.ANILIST) AniList.link(movieId, remoteId) else Mal.link(movieId, remoteId)

            fun localRemoteId(movieId: String?): Int? =
                if (source == SyncSource.ANILIST) AniList.aniListIdFor(movieId) else Mal.malIdFor(movieId)

            fun openMal(entry: LibraryItem) {
                movieIdOfEntry(entry)?.let {
                    onOpen(it)
                    return
                }
                if (resolving != null) return
                resolving = entry.malId
                scope.launch {
                    try {
                        val found = findInSource(entry)
                        when {
                            found.exact != null -> {
                                linkRemote(found.exact.id.orEmpty(), entry.malId)
                                onOpen(found.exact.id.orEmpty())
                            }
                            found.candidates.isNotEmpty() -> picking = entry to found.candidates
                            else -> snackbar.show(
                                scope,
                                AppStrings.get(R.string.fmt_was_not_found_on_animex_source, entry.name),
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        snackbar.show(scope, AppStrings.get(R.string.fmt_search_failed, e.toUserMessage()))
                    } finally {
                        resolving = null
                    }
                }
            }

            fun statusMal(entry: LibraryItem) {
                movieIdOfEntry(entry)?.let {
                    openStatus(Movie(id = it, title = entry.name, image_poster = entry.posterUrl))
                    return
                }
                if (resolving != null) return
                resolving = entry.malId
                scope.launch {
                    try {
                        val exact = findInSource(entry).exact
                        val id = exact?.id
                        if (exact != null && id != null) {
                            linkRemote(id, entry.malId)
                            openStatus(exact)
                        } else {
                            snackbar.show(
                                scope,
                                AppStrings.get(R.string.fmt_was_not_found_on_animex_source_2, entry.name),
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        snackbar.show(scope, AppStrings.get(R.string.fmt_search_failed, e.toUserMessage()))
                    } finally {
                        resolving = null
                    }
                }
            }

            picking?.let { (entry, candidates) ->
                AppDialog(
                    icon = Icons.Outlined.Link,
                    onDismiss = { picking = null },
                    title = AppStrings.get(R.string.str_pick_the_best_match),
                    text = {
                        Column {
                            Text(
                                entry.name,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                            candidates.take(8).forEach { m ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable(
                                            onClick = hapticClick {
                                                val id = m.id ?: return@hapticClick
                                                linkRemote(id, entry.malId)
                                                picking = null
                                                onOpen(id)
                                            },
                                        ).padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Poster(m.image_poster, Modifier.size(40.dp, 56.dp), 8.dp)
                                    Text(
                                        m.title.orEmpty(),
                                        modifier = Modifier.padding(start = 12.dp),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = { DialogCancelButton(AppStrings.get(R.string.action_cancel)) { picking = null } },
                )
            }

            if (filter == BookmarkFilter.FAVORITE && source == SyncSource.ANILIST) {
                val favItems =
                    remember(aniFavorites, aniLibItems) {
                        val byId = aniLibItems.associateBy { it.syncId }
                        aniFavorites.map { it.toLibraryItem(byId[it.id.toString()]) }
                    }
                ExpressivePullToRefreshBox(
                    isRefreshing = favRefreshing,
                    onRefresh = {
                        scope.launch {
                            favRefreshing = true
                            val _ = runCatching { AniList.refreshFavorites() }
                            favRefreshing = false
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (favItems.isEmpty()) {
                        BookmarkEmptyState(filter.label)
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(100.dp),
                            state = gridState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding =
                                PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = if (miuix) 8.dp else 16.dp + LocalTopInset.current,
                                    bottom = fabClear + LocalBottomInset.current,
                                ),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(favItems, key = { "anifav${it.malId}" }, contentType = { "mal" }) { e ->
                                MalCard(e, Modifier, onLongClick = { statusMal(e) }) { openMal(e) }
                            }
                        }
                    }
                }
            } else if (filter == BookmarkFilter.REWATCHING) {
                val rewatchList = remember(malItems, sorting) { malItems.inRewatching(sorting) }
                ExpressivePullToRefreshBox(
                    isRefreshing = refreshing && rewatchList.isNotEmpty(),
                    onRefresh = {
                        invalidateTotalEpisodes()
                        localTick++
                        scope.launch {
                            if (source == SyncSource.ANILIST) {
                                AniListLibrary.refresh(force = true)
                            } else {
                                MalLibrary.refresh(force = true)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    when {
                        refreshing && rewatchList.isEmpty() ->
                            GridPlaceholder(
                                topPadding = if (miuix) 8.dp else 16.dp + LocalTopInset.current,
                                bottomPadding = fabClear,
                            )
                        rewatchList.isEmpty() ->
                            if (malError != null) {
                                CenterText(AppStrings.get(R.string.fmt_failed_to_load_list, sourceName, malError))
                            } else {
                                BookmarkEmptyState(filter.label)
                            }
                        else ->
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(100.dp),
                                state = gridState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding =
                                    PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = if (miuix) 8.dp else 16.dp + LocalTopInset.current,
                                        bottom = fabClear + LocalBottomInset.current,
                                    ),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(rewatchList, key = { "rew${it.malId}" }, contentType = { "mal" }) { e ->
                                    MalCard(e, Modifier, onLongClick = { statusMal(e) }) { openMal(e) }
                                }
                            }
                    }
                }
            } else if (!loggedIn) {
                val status = filter.status ?: WatchStatus.WATCHING
                CompositionLocalProvider(LocalTopInset provides if (miuix) 0.dp else LocalTopInset.current) {
                LocalBookmarkList(
                    list = entries.byStatus(status),
                    status = status,
                    emptyContent = { BookmarkEmptyState(filter.label) },
                    gridState = gridState,
                    fabClear = fabClear,
                    refreshTick = localTick,
                    onRefresh = { localTick++ },
                    onOpen = onOpen,
                )
                }
            } else {
                val status = filter.status ?: WatchStatus.WATCHING
                val malList = remember(malItems, status, sorting) { malItems.inStatus(status, sorting) }
                val inMal = remember(malItems) { malItems.map { it.malId }.toSet() }

                val localOnly =
                    remember(entries, inMal, status) {
                        entries.byStatus(status).filter { localRemoteId(it.id) !in inMal }
                    }

                ExpressivePullToRefreshBox(
                    isRefreshing = refreshing && malList.isNotEmpty(),
                    onRefresh = {
                        invalidateTotalEpisodes()
                        localTick++
                        scope.launch {
                            if (source == SyncSource.ANILIST) {
                                AniListLibrary.refresh(force = true)
                            } else {
                                MalLibrary.refresh(force = true)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    when {
                        refreshing && malList.isEmpty() && localOnly.isEmpty() ->
                            GridPlaceholder(
                                topPadding = if (miuix) 8.dp else 16.dp + LocalTopInset.current,
                                bottomPadding = fabClear,
                            )
                        malList.isEmpty() && localOnly.isEmpty() ->
                            if (malError != null) {
                                CenterText(AppStrings.get(R.string.fmt_failed_to_load_list, sourceName, malError))
                            } else {
                                BookmarkEmptyState(filter.label)
                            }
                        else ->
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(100.dp),
                                state = gridState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding =
                                    PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = if (miuix) 8.dp else 16.dp + LocalTopInset.current,
                                        bottom =
                                            fabClear + LocalBottomInset.current,
                                    ),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(malList, key = { "mal${it.malId}" }, contentType = { "mal" }) { e ->
                                    MalCard(e, Modifier, onLongClick = { statusMal(e) }) { openMal(e) }
                                }
                                items(localOnly, key = { "loc${it.id}" }, contentType = { "local" }) { m ->
                                    LocalProgressCard(
                                        m,
                                        status,
                                        Modifier.fillMaxWidth(),
                                        refreshTick = localTick,
                                    ) { m.id?.let(onOpen) }
                                }
                            }
                    }
                }
            }
        }

        if (!miuix) {
            Column(
                Modifier.align(Alignment.BottomEnd).padding(16.dp).padding(bottom = fabBottomInset()),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (showSortFab) {
                    SmallFloatingActionButton(
                        onClick = hapticClick { showSort = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.padding(end = 4.dp),
                    ) {
                        Icon(sorting.icon, contentDescription = AppStrings.get(R.string.str_sort))
                    }
                }
                ExtendedFloatingActionButton(
                    onClick = hapticClick { showFilter = true },
                    expanded = fabExpanded,
                    shape = RoundedCornerShape(16.dp),
                    icon = { Icon(filter.icon, contentDescription = AppStrings.get(R.string.str_status_filter)) },
                    text = { Text(filter.label) },
                )
            }
        }
        SnackbarHost(
            snackbar,
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = (if (showSortFab) 140.dp else 88.dp) + LocalBottomInset.current),
        )
    }

    if (showFilter) {
        FilterBottomSheet(
            current = filter,
            filters =
                BookmarkFilter.entries.filter {
                    when (it) {
                        BookmarkFilter.FAVORITE -> source == SyncSource.ANILIST
                        BookmarkFilter.REWATCHING -> loggedIn
                        else -> true
                    }
                },
            countOf = { countOf(it, source, entries, malItems, aniFavorites) },
            onDismiss = { showFilter = false },
            onSelect = {
                filterState = it
                showFilter = false
            },
        )
    }

    if (showSort) {
        SortBottomSheet(
            current = sorting,
            options = supportedSorting,
            onDismiss = { showSort = false },
            onSelect = {
                MalLibrary.setSorting(it)
                showSort = false
            },
        )
    }
}

private val ListSorting.icon: ImageVector
    get() =
        when (this) {
            ListSorting.UpdatedNew -> Icons.Outlined.Update
            ListSorting.UpdatedOld -> Icons.Outlined.History
            ListSorting.AlphabeticalA -> Icons.Outlined.SortByAlpha
            ListSorting.AlphabeticalZ -> Icons.AutoMirrored.Outlined.Sort
            ListSorting.RatingHigh -> Icons.Outlined.Star
            ListSorting.RatingLow -> Icons.Outlined.StarBorder
            ListSorting.ReleaseDateNew -> Icons.Outlined.CalendarMonth
            ListSorting.ReleaseDateOld -> Icons.Outlined.CalendarToday
        }

private val LibraryItem.malId: Int get() = syncId.toIntOrNull() ?: 0

private fun AniFavorite.toLibraryItem(entry: LibraryItem?) =
    LibraryItem(
        name = name,
        url = "https://anilist.co/anime/$id",
        syncId = id.toString(),
        status = entry?.status ?: SyncWatchType.NONE,
        episodesCompleted = entry?.episodesCompleted,
        episodesTotal = entry?.episodesTotal,
        personalRating = entry?.personalRating,
        lastUpdatedUnixTime = entry?.lastUpdatedUnixTime,
        posterUrl = posterUrl,
        releaseDate = entry?.releaseDate,
        synonyms = synonyms.orEmpty(),
        startDate = entry?.startDate,
        finishDate = entry?.finishDate,
    )

private fun countOf(
    f: BookmarkFilter,
    source: SyncSource,
    entries: Map<String, BookmarkEntry>,
    malItems: List<LibraryItem>,
    aniFavorites: List<AniFavorite>,
): Int {
    if (f == BookmarkFilter.REWATCHING) return malItems.countRewatching()
    val status = f.status ?: return aniFavorites.size
    if (source == SyncSource.LOCAL) return entries.byStatus(status).size
    val inMal = malItems.map { it.malId }.toSet()
    val localOnly =
        entries.byStatus(status).count {
            val id = if (source == SyncSource.ANILIST) AniList.aniListIdFor(it.id) else Mal.malIdFor(it.id)
            id !in inMal
        }
    return malItems.countIn(status) + localOnly
}

@Composable
private fun FilterBottomSheet(
    current: BookmarkFilter,
    filters: List<BookmarkFilter>,
    countOf: (BookmarkFilter) -> Int,
    onDismiss: () -> Unit,
    onSelect: (BookmarkFilter) -> Unit,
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
            filters.forEachIndexed { index, f ->
                val selected = f == current
                SheetOptionItem(
                    index = index,
                    count = filters.size,
                    icon = f.icon,
                    label = f.label,
                    selected = selected,
                    onClick = { onSelect(f) },
                    trailing = {
                        Text(
                            "${countOf(f)}",
                            style = MaterialTheme.typography.titleMedium,
                            color =
                                if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun SortBottomSheet(
    current: ListSorting,
    options: List<ListSorting>,
    onDismiss: () -> Unit,
    onSelect: (ListSorting) -> Unit,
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
            options.forEachIndexed { index, method ->
                SheetOptionItem(
                    index = index,
                    count = options.size,
                    icon = method.icon,
                    label = method.label,
                    selected = method == current,
                    onClick = { onSelect(method) },
                )
            }
        }
    }
}

private class SourceMatch(
    val exact: Movie?,
    val candidates: List<Movie>,
)

private suspend fun findInSource(entry: LibraryItem): SourceMatch {
    val m = TitleMatcher.find(listOf(entry.name) + entry.synonyms, wantedType = entry.mediaType)
    return SourceMatch(m.best, m.ranked)
}

@Composable
private fun MalCard(
    e: LibraryItem,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    ProgressPosterCard(
        posterUrl = e.posterUrl,
        title = e.name,
        watched = e.episodesCompleted ?: 0,
        total = e.episodesTotal ?: 0,
        rating = e.personalRating,
        rewatchCount = e.rewatchCount,
        modifier = modifier,
        onLongClick = onLongClick,
        onClick = onClick,
    )
}

@Composable
internal fun BookmarkEmptyState(filterLabel: String) =
    AnimatedEmptyState(
        icon = Icons.Outlined.BookmarkBorder,
        title = AppStrings.get(R.string.fmt_no_anime_in_yet, filterLabel),
        message = AppStrings.get(R.string.str_save_your_favorite_anime_here_so),
    )
