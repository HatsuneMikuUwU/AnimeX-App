@file:OptIn(ExperimentalMaterial3Api::class)

package com.uwu.animex.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.api.AnimeChanApi
import com.uwu.animex.data.api.AnimeNewsApi
import com.uwu.animex.data.api.AnimeQuote
import com.uwu.animex.data.api.AnimeNewsArticle
import com.uwu.animex.data.api.CuplixFeedState
import com.uwu.animex.data.api.CuplixHomeFeed
import com.uwu.animex.data.api.isCuplixPlayable
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.History
import com.uwu.animex.data.local.HomeSection
import com.uwu.animex.data.local.HomeSectionLayout
import com.uwu.animex.data.local.HomeSectionPrefs
import com.uwu.animex.data.manra.ManraApi
import com.uwu.animex.data.manra.ManraSummary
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
import com.uwu.animex.ui.news.AnimeNewsDetailSheet
import com.uwu.animex.ui.news.AnimeNewsHomeRow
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
    viewModel: HomeViewModel = viewModel(),
    scheduleViewModel: ScheduleViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val scheduleState by scheduleViewModel.state.collectAsStateWithLifecycle()
    val layout by HomeSectionPrefs.layout.collectAsStateWithLifecycle()
    val needsTodaySchedule = layout.isVisible(HomeSection.Today)
    val displayState =
        if (state is UiState.Ready && needsTodaySchedule && scheduleState is UiState.Loading) {
            UiState.Loading
        } else {
            state
        }
    val listState = rememberLazyListState()
    var newsRefreshTick by remember { mutableStateOf(0) }
    ExpressivePullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            previewCache = null
            CuplixHomeFeed.markStale()
            newsRefreshTick++
            viewModel.refresh()
            if (needsTodaySchedule) scheduleViewModel.refresh()
        },
        errors = viewModel.refreshError,
        modifier = Modifier.fillMaxSize(),
    ) {
        UiStateContent(
            state = displayState,
            onRetry = {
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
                newsRefreshTick,
                onOpen,
                onMore,
                onPlay,
                onPlayCuplix,
                onOpenManra,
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
    newsRefreshTick: Int,
    onOpen: (String) -> Unit,
    onMore: (String) -> Unit,
    onPlay: (episodeId: String, title: String, movieId: String?, epIndex: String?) -> Unit,
    onPlayCuplix: (Cuplix) -> Unit,
    onOpenManra: (String) -> Unit,
) {
    val localHistory by History.items.collectAsStateWithLifecycle()
    val continueWatching = rememberContinueWatching(localHistory)
    val cuplixFeed by CuplixHomeFeed.state.collectAsStateWithLifecycle()
    val cuplixEnabled = layout.isVisible(HomeSection.Cuplix)
    val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
    val manraVisible = animeinAccountEnabled && layout.isVisible(HomeSection.Manra)
    val newsVisible = layout.isVisible(HomeSection.News)
    val quoteVisible = layout.isVisible(HomeSection.Quote)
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
    val needsInitialManra = manraVisible && manraItems.isEmpty()
    LaunchedEffect(needsInitialManra) {
        if (needsInitialManra) {
            runSuspendCatching { ManraApi.list(page = 1) }
                .onSuccess { if (it.isNotEmpty()) fallbackManra = it }
        }
    }
    val liveNewsArticles by AnimeNewsApi.articles.collectAsStateWithLifecycle()
    val newsArticles = liveNewsArticles.ifEmpty { remember { AnimeNewsApi.peek().orEmpty() } }
    var activeNewsArticle by remember { mutableStateOf<AnimeNewsArticle?>(null) }
    LaunchedEffect(newsVisible, newsRefreshTick) {
        if (!newsVisible) return@LaunchedEffect
        val _ = runSuspendCatching { AnimeNewsApi.load(force = newsRefreshTick > 0) }
    }
    val liveQuote by AnimeChanApi.quote.collectAsStateWithLifecycle()
    val animeQuote = liveQuote ?: remember { AnimeChanApi.peek() }
    var activeQuote by remember { mutableStateOf<Pair<AnimeQuote, String>?>(null) }
    LaunchedEffect(quoteVisible, newsRefreshTick) {
        if (!quoteVisible) return@LaunchedEffect
        val _ = runSuspendCatching { AnimeChanApi.load(force = newsRefreshTick > 0) }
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
        if (previewSource.isNotEmpty()) {
            item(key = "preview") {
                val previewList = remember(previewSource) { cachedPreviewList(previewSource) }
                RandomPreviewPager(previewList, onOpen, onPlay)
            }
        }
        if (quoteVisible) {
            animeQuote?.let { quote ->
                item(key = "anime_quote") {
                Box(animateItemExpressive()) {
                    AnimeQuoteCard(
                        quote = quote,
                        onClick = { displayQuote -> activeQuote = quote to displayQuote },
                    )
                }
            }
            }
        }
        layout.order.filter(layout::isVisible).forEach { entry ->
            when (entry) {
                HomeSection.Quote -> Unit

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
                    if (manraVisible && manraItems.isNotEmpty()) {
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

                HomeSection.News ->
                    if (newsArticles.isNotEmpty()) {
                        item(key = "header:News") {
                            Box(animateItemExpressive()) {
                                SectionHeader(entry.title, { onMore("news") }, icon = entry.icon)
                            }
                        }
                        item(key = "content:News") {
                            Box(animateItemExpressive()) {
                                AnimeNewsHomeRow(
                                    articles = newsArticles,
                                    onOpenArticle = { activeNewsArticle = it },
                                )
                            }
                        }
                    }
            }
        }
    }

    activeNewsArticle?.let { article ->
        AnimeNewsDetailSheet(
            article = article,
            onDismiss = { activeNewsArticle = null },
        )
    }

    activeQuote?.let { (quote, displayQuote) ->
        AnimeQuoteSheet(
            quote = quote,
            displayQuote = displayQuote,
            onDismiss = { activeQuote = null },
        )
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

private const val RANDOM_PREVIEW_LIMIT = 5
private var previewCache: List<Movie>? = null

private fun cachedPreviewList(source: List<Movie>): List<Movie> =
    previewCache ?: source.distinctBy { it.id ?: it }.shuffled().take(RANDOM_PREVIEW_LIMIT).also { previewCache = it }
