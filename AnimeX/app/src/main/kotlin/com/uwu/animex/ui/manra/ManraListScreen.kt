@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.manra

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.manra.ManraApi
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.GridPlaceholder
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.contentTopPadding
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import kotlinx.coroutines.launch

@Composable
fun ManraListScreen(
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val backdrop = rememberBlurBackdrop()
    val gridState = rememberLazyGridState()

    var items by remember { mutableStateOf(ManraApi.peekList().orEmpty()) }
    var loading by remember { mutableStateOf(items.isEmpty()) }
    var refreshing by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(true) }
    var page by remember { mutableIntStateOf(1) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load(
        reset: Boolean,
        force: Boolean = false,
    ) {
        scope.launch {
            if (reset) {
                if (items.isEmpty()) loading = true else refreshing = true
                error = null
            } else {
                if (loadingMore || !hasMore) return@launch
                loadingMore = true
            }
            val targetPage = if (reset) 1 else page + 1
            runSuspendCatching { ManraApi.list(page = targetPage, force = force) }
                .onSuccess { fetched ->
                    if (reset) {
                        items = fetched
                        page = 1
                    } else {
                        val existing = items.mapTo(HashSet()) { it.id }
                        items = items + fetched.filter { existing.add(it.id) }
                        page = targetPage
                    }
                    hasMore = fetched.size >= 15
                    error = null
                }.onFailure { err ->
                    if (items.isEmpty()) {
                        error = err.message ?: AppStrings.get(R.string.str_manra_list_load_failed)
                    }
                    hasMore = false
                }
            loading = false
            refreshing = false
            loadingMore = false
        }
    }

    LaunchedEffect(Unit) {
        load(reset = true)
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = gridState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 4 && hasMore && !loading && !loadingMore
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) load(reset = false)
    }

    Scaffold(
        containerColor = screenContainerColor(),
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        text = stringResource(R.string.str_manra),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        },
    ) { pad ->
        BlurContentBox(pad, backdrop) {
            ExpressivePullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { load(reset = true, force = true) },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    loading && items.isEmpty() -> {
                        GridPlaceholder()
                    }
                    error != null && items.isEmpty() -> {
                        ErrorState(
                            message = error ?: stringResource(R.string.str_manra_load_failed),
                            onRetry = { load(reset = true, force = true) },
                        )
                    }
                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(100.dp),
                            state = gridState,
                            modifier = Modifier.fillMaxSize().appScrollEndHaptic(),
                            contentPadding =
                                PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = contentTopPadding(),
                                    bottom = 20.dp + LocalBottomInset.current,
                                ),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (items.isEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "empty") {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        AnimatedEmptyState(
                                            icon = Icons.Outlined.AutoStories,
                                            title = stringResource(R.string.str_manra_empty_title),
                                            message = stringResource(R.string.str_manra_empty_subtitle),
                                        )
                                    }
                                }
                            } else {
                                items(items, key = { it.id }, contentType = { "manra-portrait" }) { item ->
                                    ManraPosterCard(
                                        item = item,
                                        onClick = { onOpenDetail(item.id) },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                            if (loadingMore) {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "loading-more") {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        ContainedLoadingIndicator(Modifier.size(36.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
