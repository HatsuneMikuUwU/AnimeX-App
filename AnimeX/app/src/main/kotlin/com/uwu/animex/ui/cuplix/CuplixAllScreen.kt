@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.cuplix

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.data.api.CuplixAllFeed
import com.uwu.animex.data.api.cuplixKey
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.Cuplix
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.CuplixCard
import com.uwu.animex.ui.common.CuplixCardBadge
import com.uwu.animex.ui.common.CuplixCardPlaceholder
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalMiniPlayerInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.SheetOptionItem
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.fabClearance
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.detail.DetailActionButton
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.util.WindowBlurEffect
import kotlinx.coroutines.launch

private const val LOAD_MORE_THRESHOLD = 4

private enum class CuplixAllSort(
    val apiValue: String,
    val labelRes: Int,
    val icon: ImageVector,
    val cardBadge: CuplixCardBadge,
) {
    Likes("scroll_likes", R.string.str_cuplix_sort_likes, Icons.Outlined.ThumbUp, CuplixCardBadge.Likes),
    Newest("scroll_new", R.string.str_latest, Icons.Outlined.Update, CuplixCardBadge.Views),
    Oldest("scroll_old", R.string.str_oldest, Icons.Outlined.History, CuplixCardBadge.Views),
    ;

    companion object {
        fun fromApi(value: String?): CuplixAllSort =
            entries.firstOrNull { it.apiValue == value } ?: Likes
    }
}

@Composable
private fun isAllCuplixGridScrollingUp(gridState: LazyGridState): Boolean {
    var previousIndex by remember(gridState) { mutableIntStateOf(gridState.firstVisibleItemIndex) }
    var previousOffset by remember(gridState) { mutableIntStateOf(gridState.firstVisibleItemScrollOffset) }
    return remember(gridState) {
        derivedStateOf {
            val up =
                if (previousIndex != gridState.firstVisibleItemIndex) {
                    previousIndex > gridState.firstVisibleItemIndex
                } else {
                    previousOffset >= gridState.firstVisibleItemScrollOffset
                }
            previousIndex = gridState.firstVisibleItemIndex
            previousOffset = gridState.firstVisibleItemScrollOffset
            up
        }
    }.value
}

@Composable
fun CuplixAllScreen(
    onBack: () -> Unit,
    onPlay: (Cuplix) -> Unit,
    onOpenSaved: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    val feed by CuplixAllFeed.state.collectAsStateWithLifecycle()
    val clips = feed.clips
    val gridState = rememberLazyGridState()
    val fabExpanded = isAllCuplixGridScrollingUp(gridState)
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    var sort by remember { mutableStateOf(CuplixAllSort.fromApi(CuplixAllFeed.currentSort())) }
    var showSortSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { CuplixAllFeed.ensureLoaded() }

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
        if ((nearEnd || starved) && feed.hasMore && !feed.loadingMore && !feed.loadMoreFailed) CuplixAllFeed.loadMore()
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
                            Icons.Outlined.BookmarkBorder,
                            contentDescription = AppStrings.get(R.string.str_saved_cuplix),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    DetailActionButton(enabled = true, onClick = hapticClick(block = onOpenHistory)) {
                        Icon(
                            Icons.Outlined.History,
                            contentDescription = AppStrings.get(R.string.str_cuplix_history),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            val motion = MaterialTheme.motionScheme
            ExtendedFloatingActionButton(
                onClick = hapticClick { showSortSheet = true },
                expanded = fabExpanded,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.padding(bottom = LocalMiniPlayerInset.current),
                icon = {
                    AnimatedContent(
                        targetState = sort,
                        transitionSpec = { AppMotion.crossfade(motion) },
                        label = "cuplix-all-sort-icon",
                    ) { s ->
                        Icon(s.icon, contentDescription = null)
                    }
                },
                text = {
                    AnimatedContent(
                        targetState = sort,
                        transitionSpec = { AppMotion.crossfade(motion) },
                        label = "cuplix-all-sort-text",
                    ) { s ->
                        Text(stringResource(s.labelRes))
                    }
                },
            )
        },
        containerColor = screenContainerColor(),
    ) { pad ->
        BlurContentBox(pad, backdrop) {
            ExpressivePullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = {
                    if (!refreshing) {
                        scope.launch {
                            refreshing = true
                            try {
                                CuplixAllFeed.reload()
                            } finally {
                                refreshing = false
                            }
                        }
                    }
                },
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
                            top = 12.dp + LocalTopInset.current,
                            bottom = LocalBottomInset.current + fabClearance() + 8.dp,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(clips, key = { cuplixKey(it) }, contentType = { "cuplix-card" }) { clip ->
                        CuplixCard(
                            clip = clip,
                            onPlay = onPlay,
                            modifier = Modifier.fillMaxWidth(),
                            badge = sort.cardBadge,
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
                            TextButton(
                                onClick = CuplixAllFeed::retryLoadMore,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    if (clips.isEmpty()) {
                                        AppStrings.get(
                                            R.string.str_failed_to_load_cuplix_try_again,
                                        )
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
        CuplixAllSortSheet(
            current = sort,
            onDismiss = { showSortSheet = false },
            onSelect = { selected ->
                showSortSheet = false
                if (selected != sort) {
                    sort = selected
                    scope.launch {
                        gridState.scrollToItem(0)
                        CuplixAllFeed.setSort(selected.apiValue)
                    }
                }
            },
        )
    }
}

@Composable
private fun CuplixAllSortSheet(
    current: CuplixAllSort,
    onDismiss: () -> Unit,
    onSelect: (CuplixAllSort) -> Unit,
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
            val entries = CuplixAllSort.entries
            entries.forEachIndexed { index, sort ->
                SheetOptionItem(
                    index = index,
                    count = entries.size,
                    icon = sort.icon,
                    label = stringResource(sort.labelRes),
                    selected = sort == current,
                    onClick = { onSelect(sort) },
                )
            }
        }
    }
}
