@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.cuplix

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.api.cuplixKey
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.Cuplix
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.CuplixCard
import com.uwu.animex.ui.common.CuplixCardBadge
import com.uwu.animex.ui.common.CuplixCardPlaceholder
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.OptionSelectionSheet
import com.uwu.animex.ui.common.SortFloatingActionButton
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.fabClearance
import com.uwu.animex.ui.common.isGridScrollingUp
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val MOVIE_CUPLIX_LOAD_MORE_THRESHOLD = 4

private enum class MovieCuplixSort(
    val apiValue: String,
    val labelRes: Int,
    val icon: ImageVector,
    val cardBadge: CuplixCardBadge,
) {
    Newest("NEW", R.string.str_latest, Icons.Outlined.Update, CuplixCardBadge.Views),
    Likes("likes", R.string.str_cuplix_sort_likes, Icons.Outlined.ThumbUp, CuplixCardBadge.Likes),
    Views("views", R.string.str_cuplix_sort_views, Icons.Outlined.Visibility, CuplixCardBadge.Views),
    Episode("episode", R.string.str_episode, Icons.Outlined.FormatListNumbered, CuplixCardBadge.Episode),
}

@Composable
fun MovieCuplixScreen(
    movieId: String,
    movieTitle: String? = null,
    onBack: () -> Unit,
    onPlay: (Cuplix) -> Unit,
    onOpenProfile: (userId: String, username: String?, avatar: String?) -> Unit = { _, _, _ -> },
) {
    var sort by rememberSaveable(movieId) { mutableStateOf(MovieCuplixSort.Newest) }
    var showSortSheet by remember { mutableStateOf(false) }

    var clips by remember(movieId, sort) { mutableStateOf<List<Cuplix>>(emptyList()) }
    var page by remember(movieId, sort) { mutableIntStateOf(0) }
    var loading by remember(movieId, sort) { mutableStateOf(true) }
    var loadingMore by remember(movieId, sort) { mutableStateOf(false) }
    var refreshing by remember(movieId, sort) { mutableStateOf(false) }
    var hasMore by remember(movieId, sort) { mutableStateOf(true) }
    var loadFailed by remember(movieId, sort) { mutableStateOf(false) }

    val gridState = rememberLazyGridState()
    val fabExpanded = isGridScrollingUp(gridState)
    val scope = rememberCoroutineScope()
    var activeJob by remember(movieId, sort) { mutableStateOf<Job?>(null) }

    fun loadPage(
        targetPage: Int,
        reset: Boolean,
        isRefresh: Boolean = false,
    ) {
        if (!reset && !isRefresh && (loading || loadingMore || refreshing)) return
        if (reset || isRefresh) {
            activeJob?.cancel()
        }
        activeJob =
            scope.launch {
                if (isRefresh) {
                    refreshing = true
                } else if (reset) {
                    loading = true
                } else {
                    loadingMore = true
                }
                loadFailed = false
                val fetched =
                    runSuspendCatching {
                        Api.movieCuplix(
                            movieId = movieId,
                            page = targetPage,
                            type = sort.apiValue,
                            force = isRefresh,
                        )
                    }
                if (!isActive) return@launch
                fetched
                    .onSuccess { list ->
                        if (reset) {
                            clips = list.distinctBy { cuplixKey(it) }
                        } else {
                            val existing = clips.mapTo(HashSet()) { cuplixKey(it) }
                            val merged = clips + list.filter { existing.add(cuplixKey(it)) }
                            clips = merged
                        }
                        page = targetPage
                        hasMore = list.isNotEmpty()
                    }.onFailure {
                        loadFailed = true
                    }
                loading = false
                loadingMore = false
                refreshing = false
            }
    }

    LaunchedEffect(movieId, sort) {
        loadPage(targetPage = 1, reset = true)
    }

    val nearEnd by remember(gridState) {
        derivedStateOf {
            val info = gridState.layoutInfo
            val total = info.totalItemsCount
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            total > 0 && lastVisible >= total - MOVIE_CUPLIX_LOAD_MORE_THRESHOLD
        }
    }
    LaunchedEffect(nearEnd, clips.size, hasMore, loading, loadingMore, loadFailed) {
        if (nearEnd && hasMore && !loading && !loadingMore && !loadFailed && page >= 1) {
            loadPage(targetPage = page + 1, reset = false)
        }
    }

    val backdrop = rememberBlurBackdrop()
    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        text = movieTitle?.takeIf { it.isNotBlank() } ?: AppStrings.get(R.string.str_cuplix),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        },
        floatingActionButton = {
            SortFloatingActionButton(
                current = sort,
                expanded = fabExpanded,
                iconOf = { it.icon },
                labelOf = { stringResource(it.labelRes) },
                onClick = { showSortSheet = true },
                animationLabel = "movie-cuplix-sort",
            )
        },
        containerColor = screenContainerColor(),
    ) { pad ->
        BlurContentBox(pad, backdrop) {
            ExpressivePullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = {
                    if (!refreshing) loadPage(targetPage = 1, reset = true, isRefresh = true)
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                val topInset = LocalTopInset.current
                val bottomInset = LocalBottomInset.current
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    state = gridState,
                    modifier = Modifier.fillMaxSize().appScrollEndHaptic(),
                    contentPadding =
                        PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 16.dp + topInset,
                            bottom = bottomInset + fabClearance() + 8.dp,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (loading && clips.isEmpty()) {
                        items(6) { CuplixCardPlaceholder(Modifier.fillMaxWidth()) }
                    } else if (clips.isEmpty() && !loadFailed) {
                        item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(top = 64.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                AnimatedEmptyState(
                                    icon = Icons.Outlined.Movie,
                                    title = stringResource(R.string.str_cuplix_anime_empty_title),
                                    message = stringResource(R.string.str_cuplix_anime_empty_desc),
                                )
                            }
                        }
                    } else {
                        items(clips, key = { cuplixKey(it) }, contentType = { "cuplix-card" }) { clip ->
                            CuplixCard(
                                clip = clip,
                                onPlay = onPlay,
                                modifier = Modifier.fillMaxWidth(),
                                showUploader = true,
                                onOpenProfile = onOpenProfile,
                                badge = sort.cardBadge,
                            )
                        }
                        if (loadingMore && !loadFailed) {
                            items(2) { CuplixCardPlaceholder(Modifier.fillMaxWidth()) }
                        }
                    }

                    if (loadFailed) {
                        item(key = "retry", span = { GridItemSpan(maxLineSpan) }) {
                            TextButton(
                                onClick = {
                                    loadPage(
                                        targetPage = if (clips.isEmpty()) 1 else page + 1,
                                        reset = clips.isEmpty(),
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    if (clips.isEmpty()) {
                                        AppStrings.get(R.string.str_failed_to_load_cuplix_try_again)
                                    } else {
                                        AppStrings.get(R.string.str_failed_to_load_more_try_again)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSortSheet) {
        OptionSelectionSheet(
            options = MovieCuplixSort.entries,
            current = sort,
            iconOf = { it.icon },
            labelOf = { stringResource(it.labelRes) },
            onDismiss = { showSortSheet = false },
            onSelect = { selected ->
                showSortSheet = false
                if (selected != sort) {
                    sort = selected
                    scope.launch { gridState.scrollToItem(0) }
                }
            },
        )
    }
}
