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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uwu.animex.R
import com.uwu.animex.data.api.cuplixKey
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.Cuplix
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.CuplixCard
import com.uwu.animex.ui.common.CuplixCardPlaceholder
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.OptionSelectionSheet
import com.uwu.animex.ui.common.ScrollEdgeButtons
import com.uwu.animex.ui.common.SortFloatingActionButton
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.fabClearance
import com.uwu.animex.ui.common.isGridScrollingUp
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.viewmodel.MovieCuplixSort
import com.uwu.animex.ui.viewmodel.MovieCuplixViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.ClapperboardPlay
import kotlinx.coroutines.launch

private const val MOVIE_CUPLIX_LOAD_MORE_THRESHOLD = 4

@Composable
fun MovieCuplixScreen(
    movieId: String,
    movieTitle: String? = null,
    onBack: () -> Unit,
    onPlay: (Cuplix) -> Unit,
    onOpenProfile: (userId: String, username: String?, avatar: String?) -> Unit = { _, _, _ -> },
    viewModel: MovieCuplixViewModel =
        viewModel(
            factory = MovieCuplixViewModel.factory(movieId),
            key = movieId,
        ),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    var showSortSheet by remember { mutableStateOf(false) }

    val gridState = rememberLazyGridState()
    val fabExpanded = isGridScrollingUp(gridState)
    val scope = rememberCoroutineScope()

    val nearEnd by remember(gridState) {
        derivedStateOf {
            val info = gridState.layoutInfo
            val total = info.totalItemsCount
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            total > 0 && lastVisible >= total - MOVIE_CUPLIX_LOAD_MORE_THRESHOLD
        }
    }
    LaunchedEffect(nearEnd, ui.clips.size, ui.hasMore, ui.loading, ui.loadingMore, ui.loadFailed) {
        if (nearEnd) {
            viewModel.loadMore()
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
                current = ui.sort,
                expanded = fabExpanded,
                iconOf = { it.icon },
                labelOf = { stringResource(it.labelRes) },
                onClick = { showSortSheet = true },
                animationLabel = "movie-cuplix-sort",
            )
        },
        containerColor = screenContainerColor(),
    ) { pad ->
        Box(Modifier.fillMaxSize()) {
            BlurContentBox(pad, backdrop) {
                ExpressivePullToRefreshBox(
                    isRefreshing = ui.refreshing,
                    onRefresh = { viewModel.refresh() },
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
                        if (ui.loading && ui.clips.isEmpty()) {
                            items(6) { CuplixCardPlaceholder(Modifier.fillMaxWidth()) }
                        } else if (ui.clips.isEmpty() && !ui.loadFailed) {
                            item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(top = 64.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AnimatedEmptyState(
                                        icon = SolarIcons.LineDuotone.ClapperboardPlay.imageVector,
                                        title = stringResource(R.string.str_cuplix_anime_empty_title),
                                        message = stringResource(R.string.str_cuplix_anime_empty_desc),
                                    )
                                }
                            }
                        } else {
                            items(ui.clips, key = { cuplixKey(it) }, contentType = { "cuplix-card" }) { clip ->
                                CuplixCard(
                                    clip = clip,
                                    onPlay = onPlay,
                                    modifier = Modifier.fillMaxWidth(),
                                    showUploader = true,
                                    onOpenProfile = onOpenProfile,
                                    badge = ui.sort.cardBadge,
                                )
                            }
                            if (ui.loadingMore && !ui.loadFailed) {
                                items(2) { CuplixCardPlaceholder(Modifier.fillMaxWidth()) }
                            }
                        }

                        if (ui.loadFailed) {
                            item(key = "retry", span = { GridItemSpan(maxLineSpan) }) {
                                if (ui.clips.isEmpty()) {
                                    ErrorState(
                                        message =
                                            ui.loadError?.takeIf { it.isNotBlank() }
                                                ?: AppStrings.get(R.string.str_failed_to_load_cuplix),
                                        onRetry = { viewModel.retry() },
                                    )
                                } else {
                                    TextButton(
                                        onClick = { viewModel.retry() },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(AppStrings.get(R.string.str_failed_to_load_more_try_again))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            ScrollEdgeButtons(
                gridState = gridState,
                backdrop = backdrop,
                bottomPadding =
                    16.dp + LocalBottomInset.current,
            )
        }
    }

    if (showSortSheet) {
        OptionSelectionSheet(
            options = MovieCuplixSort.entries,
            current = ui.sort,
            iconOf = { it.icon },
            labelOf = { stringResource(it.labelRes) },
            onDismiss = { showSortSheet = false },
            onSelect = { selected ->
                showSortSheet = false
                if (selected != ui.sort) {
                    viewModel.setSort(selected)
                    scope.launch { gridState.scrollToItem(0) }
                }
            },
        )
    }
}
