@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.api.CuplixFeedState
import com.uwu.animex.data.api.CuplixHomeFeed
import com.uwu.animex.data.api.isCuplixPlayable
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.CuplixPrefs
import com.uwu.animex.data.local.History
import com.uwu.animex.data.local.HomeSection
import com.uwu.animex.data.local.HomeSectionLayout
import com.uwu.animex.data.local.HomeSectionPrefs
import com.uwu.animex.data.local.NekopoiPrefs
import com.uwu.animex.data.manra.ManraApi
import com.uwu.animex.data.manra.ManraSummary
import com.uwu.animex.data.nekopoi.NekopoiApi
import com.uwu.animex.data.nekopoi.NekopoiCategorySection
import com.uwu.animex.data.nekopoi.NekopoiItem
import com.uwu.animex.data.model.Cuplix
import com.uwu.animex.data.model.HomeData
import com.uwu.animex.data.model.Movie
import com.uwu.animex.ui.common.ContinueWatchingRow
import com.uwu.animex.ui.common.CuplixRow
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.HomePlaceholder
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.NewTitleRow
import com.uwu.animex.ui.common.PortraitRow
import com.uwu.animex.ui.common.SectionHeader
import com.uwu.animex.ui.common.UiState
import com.uwu.animex.ui.common.UiStateContent
import com.uwu.animex.ui.common.WaitingRow
import com.uwu.animex.ui.common.animateItemExpressive
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.rememberContinueWatching
import com.uwu.animex.ui.manra.ManraRow
import com.uwu.animex.ui.nekopoi.NekopoiRow
import com.uwu.animex.ui.schedule.DAYS
import com.uwu.animex.ui.viewmodel.HomeViewModel
import com.uwu.animex.ui.viewmodel.ScheduleViewModel
import java.util.Calendar

@Composable
fun HomeScreen(
    onOpen: (String) -> Unit,
    onMore: (String) -> Unit,
    onPlay: (episodeId: String, title: String, movieId: String?, epIndex: String?) -> Unit = { _, _, _, _ -> },
    onPlayCuplix: (Cuplix) -> Unit = {},
    onOpenManra: (String) -> Unit = {},
    onOpenNekopoi: (NekopoiItem) -> Unit = {},
    viewModel: HomeViewModel = viewModel(),
    scheduleViewModel: ScheduleViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val scheduleState by scheduleViewModel.state.collectAsStateWithLifecycle()
    val layout by HomeSectionPrefs.layout.collectAsStateWithLifecycle()
    val needsTodaySchedule = HomeSection.Today in layout.order
    val displayState =
        if (state is UiState.Ready && needsTodaySchedule && scheduleState is UiState.Loading) {
            UiState.Loading
        } else {
            state
        }
    val listState = rememberLazyListState()
    var nekopoiRefreshTick by remember { mutableIntStateOf(0) }
    ExpressivePullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            previewCache = null
            CuplixHomeFeed.markStale()
            nekopoiRefreshTick++
            viewModel.refresh()
            if (needsTodaySchedule) scheduleViewModel.refresh()
        },
        errors = viewModel.refreshError,
        modifier = Modifier.fillMaxSize(),
    ) {
        UiStateContent(
            state = displayState,
            onRetry = {
                nekopoiRefreshTick++
                viewModel.refresh()
                if (needsTodaySchedule && scheduleState is UiState.Error) scheduleViewModel.refresh()
            },
            loading = { HomePlaceholder() },
        ) { data ->
            HomeContent(
                data,
                layout,
                scheduleState,
                listState,
                nekopoiRefreshTick,
                onOpen,
                onMore,
                onPlay,
                onPlayCuplix,
                onOpenManra,
                onOpenNekopoi,
            )
        }
    }
}

@Composable
private fun HomeContent(
    h: HomeData,
    layout: HomeSectionLayout,
    scheduleState: UiState<List<Movie>>,
    listState: LazyListState,
    nekopoiRefreshTick: Int,
    onOpen: (String) -> Unit,
    onMore: (String) -> Unit,
    onPlay: (episodeId: String, title: String, movieId: String?, epIndex: String?) -> Unit,
    onPlayCuplix: (Cuplix) -> Unit,
    onOpenManra: (String) -> Unit,
    onOpenNekopoi: (NekopoiItem) -> Unit,
) {
    val localHistory by History.items.collectAsStateWithLifecycle()
    val continueWatching = rememberContinueWatching(localHistory)
    val cuplixFeed by CuplixHomeFeed.state.collectAsStateWithLifecycle()
    val cuplixEnabled by CuplixPrefs.enabled.collectAsStateWithLifecycle()
    val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
    val nekopoiEnabled by NekopoiPrefs.enabled.collectAsStateWithLifecycle()
    val cuplixSeeded = cuplixFeed.baseToken == h.cuplixToken
    val cuplixView =
        if (cuplixSeeded || cuplixFeed.clips.isNotEmpty()) {
            cuplixFeed
        } else {
            CuplixFeedState(clips = h.cuplix.filter(::isCuplixPlayable), hasMore = false)
        }
    val cuplixClips = if (cuplixEnabled) cuplixView.clips else emptyList()
    LaunchedEffect(h.cuplixToken, cuplixFeed.baseToken) {
        if (CuplixHomeFeed.state.value.baseToken != h.cuplixToken) {
            CuplixHomeFeed.seed(h.cuplix, h.cuplixNext, h.cuplixToken, appendToExisting = true)
        }
    }
    val needsInitialCuplix = cuplixEnabled && cuplixView.clips.isEmpty()
    LaunchedEffect(needsInitialCuplix) {
        if (needsInitialCuplix) CuplixHomeFeed.ensureLoaded()
    }
    var fallbackManra by remember { mutableStateOf<List<ManraSummary>>(emptyList()) }
    val manraItems = h.manra.ifEmpty { fallbackManra }
    val needsInitialManra = animeinAccountEnabled && manraItems.isEmpty()
    LaunchedEffect(needsInitialManra) {
        if (needsInitialManra) {
            runSuspendCatching { ManraApi.list(page = 1) }
                .onSuccess { if (it.isNotEmpty()) fallbackManra = it }
        }
    }
    var nekopoiSections by remember {
        mutableStateOf(
            NekopoiApi.peekRecent()?.let { cached ->
                cached.sections.ifEmpty {
                    if (cached.featured.isNotEmpty()) {
                        listOf(NekopoiCategorySection("Nekopoi", cached.featured))
                    } else {
                        emptyList()
                    }
                }
            }.orEmpty(),
        )
    }
    var nekopoiLoading by remember { mutableStateOf(false) }
    var nekopoiError by remember { mutableStateOf<String?>(null) }
    var nekopoiRetryTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(nekopoiEnabled, nekopoiRefreshTick, nekopoiRetryTick) {
        if (!nekopoiEnabled) return@LaunchedEffect
        val force = nekopoiRefreshTick > 0 || nekopoiRetryTick > 0
        if (!force && nekopoiSections.isNotEmpty()) return@LaunchedEffect
        nekopoiLoading = true
        nekopoiError = null
        runSuspendCatching { NekopoiApi.recent(force = force) }
            .onSuccess { recent ->
                val resolved =
                    recent.sections.ifEmpty {
                        if (recent.featured.isNotEmpty()) {
                            listOf(NekopoiCategorySection("Nekopoi", recent.featured))
                        } else {
                            emptyList()
                        }
                    }
                nekopoiSections = resolved
                if (resolved.isEmpty()) {
                    nekopoiError = "Empty Nekopoi feed"
                }
            }.onFailure { err ->
                nekopoiError = err.message ?: err.javaClass.simpleName
            }
        nekopoiLoading = false
    }
    val todayLabel = remember { DAYS[(Calendar.getInstance().get(Calendar.DAY_OF_WEEK) + 5) % 7] }
    val today =
        (scheduleState as? UiState.Ready)
            ?.value
            ?.filter { it.day.equals(todayLabel, true) }
            .orEmpty()

    LazyColumn(
        Modifier.fillMaxSize().appScrollEndHaptic(),
        state = listState,
        contentPadding = PaddingValues(top = 16.dp + LocalTopInset.current, bottom = 8.dp + LocalBottomInset.current),
    ) {
        val previewSource = h.random
            .ifEmpty { h.hot }
            .ifEmpty { h.new }
        if (previewSource.isNotEmpty()) {
            item(key = "preview") {
                val previewList = remember(previewSource) { cachedPreviewList(previewSource) }
                RandomPreviewPager(previewList, onOpen, onPlay)
            }
        }
        layout.order.forEach { entry ->
            when (entry) {
                HomeSection.Cuplix ->
                    if (cuplixEnabled &&
                        (cuplixClips.isNotEmpty() || cuplixView.loadingMore || cuplixView.loadMoreFailed)
                    ) {
                        item(key = "header:Cuplix") {
                            Box(animateItemExpressive()) {
                                SectionHeader("Cuplix", { onMore("cuplix") }, icon = entry.icon)
                            }
                        }
                        item(key = "content:Cuplix") {
                            Box(animateItemExpressive()) {
                                CuplixRow(
                                    clips = cuplixClips,
                                    onPlay = onPlayCuplix,
                                    hasMore = cuplixView.hasMore,
                                    loadingMore = cuplixView.loadingMore,
                                    loadMoreFailed = cuplixView.loadMoreFailed,
                                    onLoadMore = CuplixHomeFeed::loadMore,
                                    onRetryLoadMore = CuplixHomeFeed::retryLoadMore,
                                )
                            }
                        }
                    }

                HomeSection.Manra ->
                    if (animeinAccountEnabled && manraItems.isNotEmpty()) {
                        item(key = "header:Manra") {
                            Box(animateItemExpressive()) {
                                SectionHeader(entry.title, { onMore("manra") }, icon = entry.icon)
                            }
                        }
                        item(key = "content:Manra") {
                            Box(animateItemExpressive()) {
                                ManraRow(manraItems, onOpenManra)
                            }
                        }
                    }

                HomeSection.ContinueWatching ->
                    section(
                        entry.title,
                        entry.icon,
                        continueWatching,
                        { onMore("history") },
                        keepSlot = true,
                    ) {
                        ContinueWatchingRow(
                            continueWatching,
                            onOpen,
                            onPlay,
                        ) { movie -> movie.id?.let(History::remove) }
                    }

                HomeSection.NewEpisodes ->
                    section(entry.title, entry.icon, h.update, { onMore("update") }) {
                        PortraitRow(h.update, onOpen, genreAsChip = true)
                    }

                HomeSection.Hot ->
                    section(entry.title, entry.icon, h.hot, { onMore("hot") }) { HotBlock(h.hot, onOpen) }

                HomeSection.NewTitles ->
                    section(entry.title, entry.icon, h.new, { onMore("new") }) { NewTitleRow(h.new, onOpen) }

                HomeSection.Today ->
                    section(entry.title, entry.icon, today, { onMore("today") }, keepSlot = true) {
                        PortraitRow(today, onOpen, showTime = true)
                    }

                HomeSection.Waiting ->
                    section(entry.title, entry.icon, h.waiting, { onMore("waiting") }) { WaitingRow(h.waiting, onOpen) }

                HomeSection.Popular ->
                    section(
                        entry.title,
                        entry.icon,
                        h.popular,
                        { onMore("popular") },
                    ) { PopularBlock(h.popular, onOpen) }

                HomeSection.Nekopoi ->
                    if (nekopoiEnabled) {
                        if (nekopoiSections.isNotEmpty()) {
                            nekopoiSections.forEach { catSection: NekopoiCategorySection ->
                                item(key = "header:Nekopoi:${catSection.category}") {
                                    Box(animateItemExpressive()) {
                                        SectionHeader(
                                            title = catSection.category,
                                            onMore = {
                                                if (catSection.category.equals("Nekopoi", ignoreCase = true)) {
                                                    onMore("nekopoi")
                                                } else {
                                                    onMore("nekopoi:${catSection.category}")
                                                }
                                            },
                                            icon = entry.icon,
                                        )
                                    }
                                }
                                item(key = "content:Nekopoi:${catSection.category}") {
                                    Box(animateItemExpressive()) {
                                        NekopoiRow(catSection.items, onOpenNekopoi)
                                    }
                                }
                            }
                        } else {
                            item(key = "header:Nekopoi:status") {
                                Box(animateItemExpressive()) {
                                    SectionHeader(
                                        title = entry.title,
                                        onMore = { onMore("nekopoi") },
                                        icon = entry.icon,
                                    )
                                }
                            }
                            item(key = "content:Nekopoi:status") {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(20.dp),
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        if (nekopoiLoading) {
                                            ContainedLoadingIndicator()
                                            Text(
                                                text = entry.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        } else {
                                            Text(
                                                text = nekopoiError ?: "Failed to load Nekopoi",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.weight(1f),
                                            )
                                            OutlinedButton(
                                                onClick = { nekopoiRetryTick++ },
                                                shapes = ButtonDefaults.shapes(),
                                            ) {
                                                Text(text = "Retry")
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
}

private fun LazyListScope.section(
    title: String,
    icon: ImageVector,
    list: List<Movie>,
    onMoreClick: (() -> Unit)?,
    keepSlot: Boolean = false,
    content: @Composable () -> Unit,
) {
    if (list.isEmpty()) {
        if (keepSlot) {
            item(key = "header:$title") { Spacer(Modifier.height(0.dp)) }
            item(key = "content:$title") { Spacer(Modifier.height(0.dp)) }
        }
        return
    }
    item(key = "header:$title") { Box(animateItemExpressive()) { SectionHeader(title, onMoreClick, icon = icon) } }
    item(key = "content:$title") { Box(animateItemExpressive()) { content() } }
}

private var previewCache: List<Movie>? = null

private fun cachedPreviewList(source: List<Movie>): List<Movie> =
    previewCache ?: source.shuffled().also { previewCache = it }
