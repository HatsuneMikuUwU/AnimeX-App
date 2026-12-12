@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.data.api.AnimeQuote
import com.uwu.animex.data.api.AnimechanApi
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.animateItemExpressive
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import kotlinx.coroutines.launch

private enum class QuoteFilterMode {
    Random,
    Anime,
    Character,
}

@Composable
fun QuotesScreen(onBack: () -> Unit) {
    val backdrop = rememberBlurBackdrop()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var mode by rememberSaveable { mutableStateOf(QuoteFilterMode.Random) }
    var query by rememberSaveable { mutableStateOf("") }
    var activeQuery by rememberSaveable { mutableStateOf("") }

    var items by remember {
        mutableStateOf(listOfNotNull(AnimechanApi.cachedRandomQuote()))
    }
    var page by remember { mutableIntStateOf(1) }
    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(true) }
    var loadedOnce by remember { mutableStateOf(false) }

    fun mergeUnique(
        base: List<AnimeQuote>,
        extra: List<AnimeQuote>,
    ): List<AnimeQuote> {
        if (extra.isEmpty()) return base
        val seen = base.mapTo(HashSet(base.size + extra.size)) { it.content }
        val out = ArrayList<AnimeQuote>(base.size + extra.size)
        out.addAll(base)
        for (q in extra) {
            if (seen.add(q.content)) out.add(q)
        }
        return out
    }

    suspend fun fetch(
        targetMode: QuoteFilterMode,
        targetQuery: String,
        targetPage: Int,
        append: Boolean,
        isRefresh: Boolean,
    ) {
        if (targetMode != QuoteFilterMode.Random && targetQuery.isBlank()) {
            items = emptyList()
            hasMore = false
            loadedOnce = true
            return
        }
        when {
            append -> loadingMore = true
            isRefresh -> refreshing = true
            else -> loading = true
        }
        try {
            val fetched =
                when (targetMode) {
                    QuoteFilterMode.Random -> AnimechanApi.quotes()
                    QuoteFilterMode.Anime -> AnimechanApi.quotes(anime = targetQuery, page = targetPage)
                    QuoteFilterMode.Character -> AnimechanApi.quotes(character = targetQuery, page = targetPage)
                }
            if (append) {
                items = mergeUnique(items, fetched)
            } else if (targetMode == QuoteFilterMode.Random && !isRefresh && !loadedOnce) {
                items = mergeUnique(items, fetched)
            } else if (fetched.isNotEmpty() || !isRefresh) {
                items = fetched.distinctBy { it.content }
            }
            page = targetPage
            hasMore =
                when (targetMode) {
                    QuoteFilterMode.Random -> true
                    else -> fetched.size >= 5
                }
            loadedOnce = true
        } finally {
            loading = false
            loadingMore = false
            refreshing = false
        }
    }

    LaunchedEffect(Unit) {
        fetch(QuoteFilterMode.Random, "", 1, append = false, isRefresh = false)
    }

    fun submitSearch() {
        focusManager.clearFocus()
        val trimmed = query.trim()
        activeQuery = trimmed
        scope.launch {
            fetch(mode, trimmed, 1, append = false, isRefresh = false)
        }
    }

    Scaffold(
        containerColor = screenContainerColor(),
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        AppStrings.get(R.string.str_anime_quote),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingIcon = Icons.Outlined.Refresh,
                trailingDescription = AppStrings.get(R.string.str_new_quote),
                onTrailingClick = {
                    if (!refreshing && !loading) {
                        scope.launch {
                            fetch(mode, activeQuery, 1, append = false, isRefresh = true)
                        }
                    }
                },
            )
        },
    ) { pad ->
        BlurContentBox(pad, backdrop) {
            ExpressivePullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = {
                    scope.launch {
                        fetch(mode, activeQuery, 1, append = false, isRefresh = true)
                    }
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().appScrollEndHaptic(),
                    contentPadding =
                        PaddingValues(
                            top = 12.dp + LocalTopInset.current,
                            bottom = 24.dp + LocalBottomInset.current,
                        ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "filters") {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = mode == QuoteFilterMode.Random,
                                    onClick =
                                        hapticClick {
                                            if (mode != QuoteFilterMode.Random) {
                                                mode = QuoteFilterMode.Random
                                                activeQuery = ""
                                                scope.launch {
                                                    fetch(QuoteFilterMode.Random, "", 1, append = false, isRefresh = false)
                                                }
                                            }
                                        },
                                    label = { Text(AppStrings.get(R.string.str_quote_filter_random)) },
                                )
                                FilterChip(
                                    selected = mode == QuoteFilterMode.Anime,
                                    onClick =
                                        hapticClick {
                                            if (mode != QuoteFilterMode.Anime) {
                                                mode = QuoteFilterMode.Anime
                                                if (query.isNotBlank()) {
                                                    submitSearch()
                                                } else {
                                                    items = emptyList()
                                                    hasMore = false
                                                }
                                            }
                                        },
                                    label = { Text(AppStrings.get(R.string.str_quote_filter_anime)) },
                                )
                                FilterChip(
                                    selected = mode == QuoteFilterMode.Character,
                                    onClick =
                                        hapticClick {
                                            if (mode != QuoteFilterMode.Character) {
                                                mode = QuoteFilterMode.Character
                                                if (query.isNotBlank()) {
                                                    submitSearch()
                                                } else {
                                                    items = emptyList()
                                                    hasMore = false
                                                }
                                            }
                                        },
                                    label = { Text(AppStrings.get(R.string.str_quote_filter_character)) },
                                )
                            }

                            if (mode != QuoteFilterMode.Random) {
                                OutlinedTextField(
                                    value = query,
                                    onValueChange = { query = it },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    placeholder = {
                                        Text(
                                            if (mode == QuoteFilterMode.Anime) {
                                                AppStrings.get(R.string.str_quote_search_anime_hint)
                                            } else {
                                                AppStrings.get(R.string.str_quote_search_character_hint)
                                            },
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.Search, contentDescription = null)
                                    },
                                    trailingIcon = {
                                        if (query.isNotEmpty()) {
                                            IconButton(
                                                onClick =
                                                    hapticClick {
                                                        query = ""
                                                        activeQuery = ""
                                                        items = emptyList()
                                                        hasMore = false
                                                    },
                                            ) {
                                                Icon(Icons.Outlined.Close, contentDescription = null)
                                            }
                                        }
                                    },
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(onSearch = { submitSearch() }),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    if (loading && items.isEmpty()) {
                        item(key = "loading") {
                            Box(
                                Modifier.fillMaxWidth().padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                AppLoadingIndicator(Modifier.size(36.dp))
                            }
                        }
                    } else if (items.isEmpty() && loadedOnce) {
                        item(key = "empty") {
                            Box(Modifier.fillMaxWidth().padding(top = 32.dp)) {
                                AnimatedEmptyState(
                                    icon = Icons.Outlined.FormatQuote,
                                    title = AppStrings.get(R.string.str_quote_empty_title),
                                    message =
                                        if (mode == QuoteFilterMode.Random) {
                                            AppStrings.get(R.string.str_quote_empty_random_msg)
                                        } else {
                                            AppStrings.get(R.string.str_quote_empty_search_msg)
                                        },
                                )
                            }
                        }
                    } else {
                        items(items, key = { it.content }) { quote ->
                            Box(animateItemExpressive()) {
                                QuoteCard(quote = quote)
                            }
                        }

                        if (hasMore && items.isNotEmpty()) {
                            item(key = "load-more") {
                                Box(
                                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    FilledTonalButton(
                                        onClick =
                                            hapticClick {
                                                if (!loadingMore) {
                                                    scope.launch {
                                                        val nextPage = if (mode == QuoteFilterMode.Random) 1 else page + 1
                                                        fetch(mode, activeQuery, nextPage, append = true, isRefresh = false)
                                                    }
                                                }
                                            },
                                        enabled = !loadingMore,
                                        shapes = ButtonDefaults.shapes(),
                                    ) {
                                        if (loadingMore) {
                                            AppLoadingIndicator(Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                        }
                                        Text(AppStrings.get(R.string.str_load_more_quotes))
                                    }
                                }
                            }
                        }
                    }

                    item(key = "spacer") { Spacer(Modifier.height(4.dp)) }
                }
            }
        }
    }
}
