@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.cuplix

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.CuplixCard
import com.uwu.animex.ui.common.CuplixCardPlaceholder
import com.uwu.animex.ui.common.DetailActionButton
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
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.isGridScrollingUp
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.viewmodel.CuplixAllSort
import com.uwu.animex.ui.viewmodel.CuplixAllViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Bookmark
import io.github.wolfeleo2.solaricons.lineduotone.History
import kotlinx.coroutines.launch

private const val LOAD_MORE_THRESHOLD = 4

@Composable
fun CuplixAllScreen(
    onBack: () -> Unit,
    onPlay: (Cuplix) -> Unit,
    onOpenSaved: () -> Unit,
    onOpenHistory: () -> Unit,
    viewModel: CuplixAllViewModel = viewModel(),
) {
    val feed by viewModel.feed.collectAsStateWithLifecycle()
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val clips = feed.clips
    val gridState = rememberLazyGridState()
    val fabExpanded = isGridScrollingUp(gridState)
    val scope = rememberCoroutineScope()
    var showSortSheet by remember { mutableStateOf(false) }

    val nearEnd by remember(gridState) {
        derivedStateOf {
            val info = gridState.layoutInfo
            val total = info.totalItemsCount
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            total > 0 && lastVisible >= total - LOAD_MORE_THRESHOLD
        }
    }
    LaunchedEffect(nearEnd, clips.size, feed.hasMore, feed.loadingMore, feed.loadMoreFailed, feed.clips.size) {
        val starved = clips.isEmpty() && feed.clips.isNotEmpty()
        if ((nearEnd || starved) && feed.hasMore && !feed.loadingMore && !feed.loadMoreFailed) viewModel.loadMore()
    }

    val backdrop = rememberBlurBackdrop()
    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        "Cuplix",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    DetailActionButton(enabled = true, onClick = hapticClick(block = onOpenSaved)) {
                        Icon(
                            SolarIcons.LineDuotone.Bookmark.imageVector,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    DetailActionButton(enabled = true, onClick = hapticClick(block = onOpenHistory)) {
                        Icon(
                            SolarIcons.LineDuotone.History.imageVector,
                            contentDescription = AppStrings.get(R.string.str_cuplix_history),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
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
                animationLabel = "cuplix-all-sort",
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
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        state = gridState,
                        modifier = Modifier.fillMaxSize().appScrollEndHaptic(),
                        contentPadding =
                            PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 16.dp + LocalTopInset.current,
                                bottom = LocalBottomInset.current + fabClearance() + 8.dp,
                            ),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(clips, key = { cuplixKey(it) }, contentType = { "cuplix-card" }) { clip ->
                            CuplixCard(
                                clip = clip,
                                onPlay = onPlay,
                                modifier = Modifier.fillMaxWidth(),
                                badge = ui.sort.cardBadge,
                            )
                        }
                        if (clips.isEmpty() && !feed.loadMoreFailed && (feed.clips.isEmpty() || feed.hasMore)) {
                            items(6) { CuplixCardPlaceholder(Modifier.fillMaxWidth()) }
                        }
                        if (clips.isNotEmpty() && feed.loadingMore && !feed.loadMoreFailed) {
                            items(2) { CuplixCardPlaceholder(Modifier.fillMaxWidth()) }
                        }
                        if (feed.loadMoreFailed) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                if (clips.isEmpty()) {
                                    ErrorState(
                                        message =
                                            feed.loadMoreError?.takeIf { it.isNotBlank() }
                                                ?: AppStrings.get(R.string.str_failed_to_load_cuplix),
                                        onRetry = { viewModel.retryLoadMore() },
                                    )
                                } else {
                                    TextButton(
                                        onClick = { viewModel.retryLoadMore() },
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
            options = CuplixAllSort.entries,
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
