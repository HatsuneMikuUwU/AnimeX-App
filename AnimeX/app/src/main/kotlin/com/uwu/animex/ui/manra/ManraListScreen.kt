@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.manra

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.manra.ManraApi
import com.uwu.animex.data.manra.ManraMode
import com.uwu.animex.data.manra.ManraSummary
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
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import kotlinx.coroutines.launch

private enum class ManraListFilter {
    ALL,
    STORY,
    CHOICE,
}

@Composable
fun ManraListScreen(
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val backdrop = rememberBlurBackdrop()
    val gridState = rememberLazyGridState()

    var items by remember { mutableStateOf<List<ManraSummary>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(true) }
    var page by remember { mutableIntStateOf(1) }
    var error by remember { mutableStateOf<String?>(null) }
    var filter by rememberSaveable { mutableStateOf(ManraListFilter.ALL) }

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
                        error = err.message ?: "Gagal memuat daftar Manra"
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

    val filtered =
        remember(items, filter) {
            when (filter) {
                ManraListFilter.ALL -> items
                ManraListFilter.STORY -> items.filter { it.mode == ManraMode.STORY }
                ManraListFilter.CHOICE -> items.filter { it.mode == ManraMode.CHOICE }
            }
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
                            item(span = { GridItemSpan(maxLineSpan) }, key = "filters") {
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(bottom = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FilterChip(
                                        selected = filter == ManraListFilter.ALL,
                                        onClick = hapticClick { filter = ManraListFilter.ALL },
                                        label = { Text(stringResource(R.string.str_all)) },
                                    )
                                    FilterChip(
                                        selected = filter == ManraListFilter.STORY,
                                        onClick = hapticClick { filter = ManraListFilter.STORY },
                                        label = { Text(stringResource(R.string.str_manra_mode_story)) },
                                    )
                                    FilterChip(
                                        selected = filter == ManraListFilter.CHOICE,
                                        onClick = hapticClick { filter = ManraListFilter.CHOICE },
                                        label = { Text(stringResource(R.string.str_manra_mode_choice)) },
                                    )
                                }
                            }
                            if (filtered.isEmpty()) {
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
                                items(filtered, key = { it.id }, contentType = { "manra-portrait" }) { item ->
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
